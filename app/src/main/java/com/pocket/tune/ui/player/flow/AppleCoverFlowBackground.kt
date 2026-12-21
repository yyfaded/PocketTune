// Adapted from Halcyon (https://github.com/Kifranei/Halcyon), Apache License 2.0.
// Modified for PocketTune settings, cover loading, and playback-aware timing.
package com.pocket.tune.ui.player.flow

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.pocket.tune.ui.player.LocalStylePreviewScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Apple-Music-style "flowing" cover background, ported from LunaBeat's dynamic background.
 *
 * The key difference from a naive Compose-Canvas flow effect (which recomputes full-screen gradients
 * and blur on the UI thread every frame) is that all pixel work happens **off the UI thread on a
 * tiny downsampled bitmap**, throttled to ~24 fps, and the UI thread merely blits + upscales the
 * result via [Image]. That is what keeps it both good-looking and low-power:
 *
 *  - the frame bitmap is rendered at ~1/16 (1/24 on high-dpi) of viewport size — pixel cost ≈ 1/256;
 *  - three slowly counter-rotating, over-saturated copies of the cover are blended, then box-blurred,
 *    producing an organic "aurora" flow with very cheap, long-period motion (70 s / 90 s / 120 s);
 *  - regeneration is quantized to [FRAME_INTERVAL_MS] buckets and runs on [Dispatchers.Default];
 *  - the animation clock freezes while the player surface is hidden (via [LocalPlayerSurfaceActive]).
 */
private const val FRAME_INTERVAL_MS = 32L

/** Per-worker scratch storage for the tiny CPU renderer. The renderer runs on Dispatchers.Default,
 * so thread-local buffers avoid reallocating two pixel arrays and three Matrix/Paint helpers on
 * every 24 fps frame without sharing mutable Android graphics objects across workers. */
private class AppleFlowBlurScratch {
    var pixels = IntArray(0)
    var temp = IntArray(0)
    var workBitmap: Bitmap? = null
    var workCanvas: Canvas? = null
    val matrix = Matrix()

    fun ensure(size: Int) {
        if (pixels.size < size) pixels = IntArray(size)
        if (temp.size < size) temp = IntArray(size)
    }

    fun obtainWorkCanvas(w: Int, h: Int): Pair<Bitmap, Canvas> {
        val existing = workBitmap
        if (existing != null && !existing.isRecycled && existing.width == w && existing.height == h) {
            return existing to (workCanvas ?: Canvas(existing).also { workCanvas = it })
        }
        existing?.recycle()
        val created = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(created)
        workBitmap = created
        workCanvas = canvas
        return created to canvas
    }
}

private val appleFlowBlurScratch = object : ThreadLocal<AppleFlowBlurScratch>() {
    override fun initialValue(): AppleFlowBlurScratch = AppleFlowBlurScratch()
}

private val appleFlowPaint = object : ThreadLocal<Paint>() {
    override fun initialValue(): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = true
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(2.5f) })
    }
}

@Composable
internal fun AppleCoverFlowBackground(
    coverBitmap: Bitmap?,
    backgroundColor: Color,
    isDark: Boolean,
    timeMs: () -> Long,
    blur: Float = 60f,
    lowCostBlur: Boolean = false,
    onReady: () -> Unit = {},
    modifier: Modifier = Modifier,
    previewArtworkKey: String = "",
    frameIntervalMs: Long = FRAME_INTERVAL_MS,
    paused: Boolean = false
) {
    val context = LocalContext.current
    val densityDpi = context.resources.displayMetrics.densityDpi
    val previewFrameCache = LocalPreviewFlowFrameCache.current
    val previewScale = LocalStylePreviewScale.current ?: 1f
    val sourceBitmap = remember(coverBitmap) { coverBitmap?.scaledForFlowSource() }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    val normalizedBlur = blur.coerceIn(30f, 100f)
    val washPrimary = remember(backgroundColor, isDark) {
        if (isDark) {
            blendColors(backgroundColor, Color.Black, 0.28f).copy(alpha = 0.34f)
        } else {
            blendColors(backgroundColor, Color.White, 0.22f).copy(alpha = 0.26f)
        }
    }.toArgb()
    val washSecondary = remember(isDark) {
        if (isDark) Color.Black.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.14f)
    }.toArgb()

    // Keep the last completed frame while the next one is rendered off-thread.
    // Retaining frameBitmap across song changes prevents briefly falling back to the
    // single-layer blurred cover (issue #621), keeping the 3-layer fluid flow seamless.
    var frameBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val previewActive by rememberUpdatedState(com.pocket.tune.ui.player.LocalStylePreviewActive.current)
    val latestPaused by rememberUpdatedState(paused)
    val latestTime by rememberUpdatedState(timeMs)
    val latestOnReady by rememberUpdatedState(onReady)
    val latestBottomLumaSink by rememberUpdatedState(LocalFlowBottomLumaSink.current)
    val effectiveIntervalMs = frameIntervalMs.coerceAtLeast(16L)
    LaunchedEffect(sourceBitmap, viewportSize, normalizedBlur, densityDpi, washPrimary, washSecondary, effectiveIntervalMs, isDark) {
        val cover = sourceBitmap ?: return@LaunchedEffect
        val w = viewportSize.width
        val h = viewportSize.height
        if (w <= 0 || h <= 0) return@LaunchedEffect
        // Limit actual frame generation by elapsed time, not the speed-scaled animation
        // phase. Higher flow speeds still advance the phase faster without creating and
        // uploading a new bitmap on every display refresh.
        var lastFrameStarted = 0L
        var lastRenderedTime: Long? = null
        var renderedForCurrentSource = false
        var lastReportedLuma = -1f
        val bottomVignetteRetention = 1f - if (isDark) 0.55f else 0.25f
        snapshotFlow {
            if ((!latestPaused && previewActive) || !renderedForCurrentSource) latestTime() else null
        }.conflate().collect { phaseTime ->
            if (phaseTime == null) return@collect
            val waitMs = effectiveIntervalMs - (SystemClock.uptimeMillis() - lastFrameStarted)
            if (waitMs > 0) delay(waitMs)
            val time = latestTime()
            if (renderedForCurrentSource && time == lastRenderedTime) return@collect
            lastFrameStarted = SystemClock.uptimeMillis()
            var measuredBottomLuma = -1f
            val next = if (previewFrameCache != null) {
                val keyW = ((w + 8) and 0xFFFFFFF0.toInt()).coerceAtLeast(16)
                val keyH = ((h + 8) and 0xFFFFFFF0.toInt()).coerceAtLeast(16)
                val phase = time / effectiveIntervalMs
                val key = PreviewFlowFrameKey(previewArtworkKey, keyW, keyH, phase, densityDpi, normalizedBlur, previewScale, washPrimary, washSecondary)
                previewFrameCache.frame(key) {
                    createAppleFlowFrameBitmap(cover, keyW, keyH, phase * effectiveIntervalMs, densityDpi, normalizedBlur, washPrimary, washSecondary, previewScale)
                }
            } else withContext(Dispatchers.Default) {
                val bmp = createAppleFlowFrameBitmap(cover, w, h, time, densityDpi, normalizedBlur, washPrimary, washSecondary)
                if (latestBottomLumaSink != null) {
                    val rawBottom = sampleBitmapRegionLuma(bmp, startYFrac = 0.76f, endYFrac = 1f)
                    measuredBottomLuma = (rawBottom * bottomVignetteRetention).coerceIn(0f, 1f)
                }
                bmp
            }
            lastRenderedTime = time
            renderedForCurrentSource = true
            frameBitmap = next
            if (measuredBottomLuma >= 0f) {
                val quantized = (measuredBottomLuma * 50f).roundToInt() / 50f
                if (lastReportedLuma < 0f || kotlin.math.abs(quantized - lastReportedLuma) >= 0.02f) {
                    lastReportedLuma = quantized
                    latestBottomLumaSink?.invoke(quantized)
                }
            }
            latestOnReady()
        }
    }

    val frame = frameBitmap
    val source = sourceBitmap
    val frameImage = remember(frame) { frame?.asImageBitmap() }
    val sourceImage = remember(source) { source?.asImageBitmap() }
    Box(modifier = modifier.background(backgroundColor)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .onSizeChanged { viewportSize = it }
        ) {
            when {
                frameImage != null -> Image(
                    bitmap = frameImage,
                    contentDescription = null,
                    // Halcyon 的成品帧已在后台模糊；按原比例铺满，避免重复模糊和额外混色。
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds
                )
                sourceImage != null -> Image(
                    bitmap = sourceImage,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur((normalizedBlur * 0.45f).dp),
                    contentScale = ContentScale.Crop,
                    alpha = 0.72f
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (isDark) 0.35f else 0.12f),
                            Color.Transparent,
                            Color.Black.copy(alpha = if (isDark) 0.55f else 0.25f)
                        )
                    )
                )
        )
    }
}

internal fun Bitmap.scaledForFlowSource(maxDimension: Int = 256): Bitmap {
    val longest = max(width, height)
    if (longest <= maxDimension || longest <= 0) return this
    val scale = maxDimension.toFloat() / longest
    return Bitmap.createScaledBitmap(
        this,
        (width * scale).roundToInt().coerceAtLeast(1),
        (height * scale).roundToInt().coerceAtLeast(1),
        true
    )
}

private fun appleFlowDownsampleFactor(densityDpi: Int): Float = if (densityDpi >= 420) 24f else 16f

/**
 * Renders one flow frame into a tiny bitmap. All heavy work is confined to this ~1/16-scale canvas.
 */
internal fun createAppleFlowFrameBitmap(
    cover: Bitmap,
    viewportW: Int,
    viewportH: Int,
    timeMs: Long,
    densityDpi: Int,
    blur: Float,
    washPrimaryArgb: Int,
    washSecondaryArgb: Int,
    resolutionScale: Float = 1f
): Bitmap {
    val downsample = appleFlowDownsampleFactor(densityDpi)
    val w = ((viewportW * 1.3f) / downsample).roundToInt().coerceAtLeast(1)
    val h = ((viewportH * 1.3f) / downsample).roundToInt().coerceAtLeast(1)
    val scratch = appleFlowBlurScratch.get()!!
    val (frame, canvas) = scratch.obtainWorkCanvas(w, h)
    frame.eraseColor(0)

    // Oversize the drawn cover so rotation never exposes canvas edges; the excess is cropped later.
    val diagonal = (max(w, h) * 1.3f).roundToInt().coerceAtLeast(1).toFloat()
    val coverScale = diagonal / max(cover.height, 1)
    val translateX = -(diagonal - w) / 2f
    val translateY = -(diagonal - h) / 2f
    val rotatePivot = diagonal / 2f
    val centerX = w / 2f
    val centerY = h / 2f

    val paint = appleFlowPaint.get()!!
    val matrix = scratch.matrix

    val rot = (timeMs % 70_000L) / 70_000f * 360f
    drawFlowLayer(
        canvas, cover, paint, matrix, coverScale, rotatePivot, translateX, translateY,
        w.toFloat(), h.toFloat(), centerX, centerY,
        rotation = (timeMs % 120_000L) / 120_000f * -360f, offsetXFactor = 0f, offsetYFactor = 0f, extraRotation = null
    )
    drawFlowLayer(
        canvas, cover, paint, matrix, coverScale, rotatePivot, translateX, translateY,
        w.toFloat(), h.toFloat(), centerX, centerY,
        rotation = (timeMs % 90_000L) / 90_000f * 360f, offsetXFactor = -0.95f, offsetYFactor = -0.7f, extraRotation = null
    )
    drawFlowLayer(
        canvas, cover, paint, matrix, coverScale, rotatePivot, translateX, translateY,
        w.toFloat(), h.toFloat(), centerX, centerY,
        rotation = rot, offsetXFactor = -0.5f, offsetYFactor = 0.7f, extraRotation = rot
    )

    canvas.drawColor(washPrimaryArgb)
    canvas.drawColor(washSecondaryArgb)

    val blurRadius = (((blur.coerceIn(30f, 100f) - 30f) / 70f) * 17f + 8f)
        .times(resolutionScale.coerceIn(0.01f, 1f)).roundToInt().coerceIn(1, 25)
    val pixels = blurBitmapPixelsInPlace(frame, blurRadius, scratch)

    // Center-crop the 1.3x overscan directly into a single final Bitmap.
    val cropW = (w / 1.3f).roundToInt().coerceIn(1, w)
    val cropH = (h / 1.3f).roundToInt().coerceIn(1, h)
    val startX = ((w - cropW) / 2).coerceAtLeast(0)
    val startY = ((h - cropH) / 2).coerceAtLeast(0)
    val result = Bitmap.createBitmap(cropW, cropH, Bitmap.Config.ARGB_8888)
    result.setPixels(pixels, startY * w + startX, w, 0, 0, cropW, cropH)
    return result
}

private fun drawFlowLayer(
    canvas: Canvas,
    cover: Bitmap,
    paint: Paint,
    matrix: Matrix,
    scale: Float,
    rotatePivot: Float,
    translateX: Float,
    translateY: Float,
    viewW: Float,
    viewH: Float,
    centerX: Float,
    centerY: Float,
    rotation: Float,
    offsetXFactor: Float,
    offsetYFactor: Float,
    extraRotation: Float?
) {
    matrix.reset()
    matrix.setScale(scale, scale)
    matrix.postRotate(rotation, rotatePivot, rotatePivot)
    matrix.postTranslate(translateX, translateY)
    if (offsetXFactor != 0f || offsetYFactor != 0f) {
        matrix.postTranslate(viewW * offsetXFactor, viewH * offsetYFactor)
    }
    if (extraRotation != null) {
        matrix.postRotate(extraRotation, centerX, centerY)
    }
    canvas.drawBitmap(cover, matrix, paint)
}

/** Pure-CPU two-pass box blur in-place into [scratch.pixels]; cheap because the input frame is tiny. */
private fun blurBitmapPixelsInPlace(bitmap: Bitmap, radius: Int, scratch: AppleFlowBlurScratch): IntArray {
    val width = bitmap.width
    val height = bitmap.height
    val pixelCount = width * height
    scratch.ensure(pixelCount)
    val pixels = scratch.pixels
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    if (radius <= 0 || width <= 1 || height <= 1) return pixels
    val r = radius.coerceIn(1, 25)
    val window = r * 2 + 1

    // Horizontal pass.
    val temp = scratch.temp
    for (y in 0 until height) {
        val rowStart = y * width
        var a = 0; var red = 0; var green = 0; var blue = 0
        for (k in -r..r) {
            val p = pixels[rowStart + k.coerceIn(0, width - 1)]
            a += (p ushr 24) and 0xff
            red += (p ushr 16) and 0xff
            green += (p ushr 8) and 0xff
            blue += p and 0xff
        }
        for (x in 0 until width) {
            temp[rowStart + x] = ((a / window) shl 24) or ((red / window) shl 16) or ((green / window) shl 8) or (blue / window)
            val outIdx = rowStart + (x - r).coerceIn(0, width - 1)
            val inIdx = rowStart + (x + r + 1).coerceIn(0, width - 1)
            val pOut = pixels[outIdx]
            val pIn = pixels[inIdx]
            a += ((pIn ushr 24) and 0xff) - ((pOut ushr 24) and 0xff)
            red += ((pIn ushr 16) and 0xff) - ((pOut ushr 16) and 0xff)
            green += ((pIn ushr 8) and 0xff) - ((pOut ushr 8) and 0xff)
            blue += (pIn and 0xff) - (pOut and 0xff)
        }
    }

    // Vertical pass.
    for (x in 0 until width) {
        var a = 0; var red = 0; var green = 0; var blue = 0
        for (k in -r..r) {
            val p = temp[k.coerceIn(0, height - 1) * width + x]
            a += (p ushr 24) and 0xff
            red += (p ushr 16) and 0xff
            green += (p ushr 8) and 0xff
            blue += p and 0xff
        }
        for (y in 0 until height) {
            pixels[y * width + x] = ((a / window) shl 24) or ((red / window) shl 16) or ((green / window) shl 8) or (blue / window)
            val outIdx = (y - r).coerceIn(0, height - 1) * width + x
            val inIdx = (y + r + 1).coerceIn(0, height - 1) * width + x
            val pOut = temp[outIdx]
            val pIn = temp[inIdx]
            a += ((pIn ushr 24) and 0xff) - ((pOut ushr 24) and 0xff)
            red += ((pIn ushr 16) and 0xff) - ((pOut ushr 16) and 0xff)
            green += ((pIn ushr 8) and 0xff) - ((pOut ushr 8) and 0xff)
            blue += (pIn and 0xff) - (pOut and 0xff)
        }
    }

    return pixels
}

private fun blendColors(a: Color, b: Color, t: Float): Color {
    val s = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * s,
        green = a.green + (b.green - a.green) * s,
        blue = a.blue + (b.blue - a.blue) * s,
        alpha = a.alpha + (b.alpha - a.alpha) * s
    )
}
