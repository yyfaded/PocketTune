package com.pocket.tune.ui.player

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Log
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pocket.tune.ui.components.CoverBitmapCache
import com.pocket.tune.ui.components.RemoteCoverStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

/**
 * ★★★ 播放页「动态氛围背景」可调参数（唯一真源）★★★
 *
 * 想改背景的**模糊程度 / 压暗程度 / 换歌过渡快慢**，只改下面这几个数。
 *
 * 背景只接收最终落位的歌曲。预先加载目标图，旧图保持不透明，新图在其上淡入。
 * 淡化过程中不替换可见图层；快速切换只保留最新待处理目标，整体只模糊一次。
 */
object PlayerBackdropSpec {

    /** 封面模糊半径。**越大越糊成纯色**；用户要求"更模糊一点"，这里取 100dp（原版 90dp）。 */
    val BLUR_RADIUS = 100.dp

    /** 顶部压暗（状态栏/顶栏文字可读）。 */
    const val SCRIM_TOP_ALPHA = 0.30f

    /** 底部压暗（律动条/控件区可读）。 */
    const val SCRIM_BOTTOM_ALPHA = 0.35f

    /** 换歌时新旧封面交叉淡化的时长（毫秒）。 */
    const val CROSSFADE_MS = 700
}

private const val BACKDROP_TAG = "PocketTuneBackdrop"

private var lastRenderedBackdropBitmap: ImageBitmap? = null
private var lastRenderedPreblurredBackdropBitmap: ImageBitmap? = null

/**
 * 软件模糊位图缓存（专为 Android 10/11 等 API < 31 设备提供超快、丝滑的高斯级背景氛围模糊）
 *
 * 2026-10-22 修：以前借道 `CoverBitmapCache`（1024px 大图）再缩到 64px，等于为了做一张 16KB
 * 的糊图先解码一张 4MB 的封面。低端机（尤其 Android 10 老设备）上这条链路一旦 OOM 或超时，
 * 背景就永远停在默认封面渐变上。现在改为**直接从文件解码到 64px**，不经过封面墙缓存。
 */
object BackdropBlurCache {
    private const val MAX_ENTRIES = 32
    private const val BACKDROP_MAX_DIM = 64
    private val cache = object : LruCache<String, ImageBitmap>(MAX_ENTRIES) {}

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bmp: ImageBitmap) { cache.put(key, bmp) }

    suspend fun loadBlurred(context: android.content.Context, path: String): ImageBitmap? {
        get(path)?.let { return it }
        val resolvedPath = if (path.startsWith("http://") || path.startsWith("https://")) {
            RemoteCoverStore.cached(context, path)
                ?: RemoteCoverStore.fetch(context, path)
                ?: path
        } else path
        return withContext(Dispatchers.IO) {
            get(resolvedPath) ?: runCatching {
                val small = decodeSmall(context, resolvedPath, BACKDROP_MAX_DIM) ?: return@runCatching null
                try {
                    val blurred = createBlurredBackdropBitmap(small) ?: return@runCatching null
                    blurred.asImageBitmap().also {
                        put(resolvedPath, it)
                        if (resolvedPath != path) put(path, it)
                    }
                } finally {
                    runCatching { small.recycle() }
                }
            }.onFailure { Log.w(BACKDROP_TAG, "loadBlurred failed: $resolvedPath", it) }.getOrNull()
        }
    }

    /**
     * 用 inSampleSize 直接把文件解码到 `maxDim` 附近（再缩到精确尺寸）。
     * 解码 64px 比解码 1024px 快一个数量级，内存从 ~4MB 降到 ~16KB。
     */
    private fun decodeSmall(
        context: android.content.Context,
        path: String,
        maxDim: Int
    ): Bitmap? {
        return try {
            val uri = if (path.startsWith("content://")) Uri.parse(path) else null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (uri != null) {
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
            } else {
                BitmapFactory.decodeFile(path, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            if (uri != null) {
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            } else {
                BitmapFactory.decodeFile(path, opts)
            }
        } catch (e: Throwable) {
            Log.w(BACKDROP_TAG, "decodeSmall failed: $path", e)
            null
        }
    }

    /** 把 [src] 缩到 64px 并做 3 轮 box blur。**不回收入参**，由调用方负责。 */
    private fun createBlurredBackdropBitmap(src: Bitmap): Bitmap? {
        return try {
            val w = src.width
            val h = src.height
            if (w <= 0 || h <= 0) return null
            val scale = BACKDROP_MAX_DIM.toFloat() / maxOf(w, h).coerceAtLeast(1)
            val dstW = (w * scale).toInt().coerceAtLeast(8)
            val dstH = (h * scale).toInt().coerceAtLeast(8)
            val small = if (w == dstW && h == dstH) src else Bitmap.createScaledBitmap(src, dstW, dstH, true)

            val pixels = IntArray(dstW * dstH)
            small.getPixels(pixels, 0, dstW, 0, 0, dstW, dstH)
            fastBoxBlur(pixels, dstW, dstH, radius = 8)
            val outBmp = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
            outBmp.setPixels(pixels, 0, dstW, 0, 0, dstW, dstH)
            if (small !== src) small.recycle()
            outBmp
        } catch (e: Throwable) {
            // 模糊环节出问题也必须给出一张能显示的图：宁可"没糊够"，也不能退回默认封面。
            Log.w(BACKDROP_TAG, "blur failed, fallback to plain scale", e)
            runCatching {
                val scale = BACKDROP_MAX_DIM.toFloat() / maxOf(src.width, src.height).coerceAtLeast(1)
                val w = (src.width * scale).toInt().coerceAtLeast(8)
                val h = (src.height * scale).toInt().coerceAtLeast(8)
                if (w == src.width && h == src.height) {
                    src.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    Bitmap.createScaledBitmap(src, w, h, true)
                }
            }.getOrNull()
        }
    }

    private fun fastBoxBlur(pixels: IntArray, width: Int, height: Int, radius: Int) {
        val size = width * height
        val scratch = IntArray(size)

        // Premultiply alpha
        for (i in 0 until size) {
            val p = pixels[i]
            val a = p ushr 24
            if (a < 255) {
                val r = (((p ushr 16) and 255) * a) / 255
                val g = (((p ushr 8) and 255) * a) / 255
                val b = ((p and 255) * a) / 255
                pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        fun pass(src: IntArray, dst: IntArray, horizontal: Boolean) {
            val length = if (horizontal) width else height
            val lines = if (horizontal) height else width
            val r = radius.coerceIn(1, (length - 1) / 2)
            val div = r * 2 + 1

            fun idx(line: Int, pos: Int) = if (horizontal) line * width + pos else pos * width + line

            for (line in 0 until lines) {
                var a = 0
                var red = 0
                var green = 0
                var blue = 0

                fun add(pos: Int, sign: Int) {
                    val p = src[idx(line, pos.coerceIn(0, length - 1))]
                    a += (p ushr 24) * sign
                    red += ((p ushr 16) and 255) * sign
                    green += ((p ushr 8) and 255) * sign
                    blue += (p and 255) * sign
                }

                for (p in -r..r) add(p, 1)
                for (p in 0 until length) {
                    dst[idx(line, p)] = ((a / div) shl 24) or
                        (((red / div) and 255) shl 16) or
                        (((green / div) and 255) shl 8) or
                        ((blue / div) and 255)
                    add(p - r, -1)
                    add(p + r + 1, 1)
                }
            }
        }

        // 3 passes (horizontal + vertical) = true Gaussian distribution
        repeat(3) {
            pass(pixels, scratch, true)
            pass(scratch, pixels, false)
        }

        // Un-premultiply alpha
        for (i in 0 until size) {
            val p = pixels[i]
            val a = p ushr 24
            if (a in 1..254) {
                val r = ((((p ushr 16) and 255) * 255) / a).coerceAtMost(255)
                val g = ((((p ushr 8) and 255) * 255) / a).coerceAtMost(255)
                val b = (((p and 255) * 255) / a).coerceAtMost(255)
                pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }
}

/**
 * 播放页动态氛围背景：模糊封面铺满 + 压暗，换歌平滑过渡（位图共享版）。
 *
 * @param artworkPath 视觉中心封面文件路径（可为空，空则显示 [fallbackBase] 色场 / [emptyGradient]）
 * @param fallbackBase 没有封面时的兜底底色（深色，避免加载空档期闪奶白/闪黑）
 * @param emptyGradient 空队列（一首歌都没有）时的背景渐变 —— 和"默认封面"同款
 * @param blurSupported 是否允许真实模糊（API 31+ 硬件模糊，API < 31 自动回退极速软件模糊）
 */
@Composable
fun PlayerAmbientBackdrop(
    artworkPath: String?,
    fallbackBase: Color,
    modifier: Modifier = Modifier,
    blurSupported: Boolean = true,
    emptyGradient: List<Color>? = null,
    preblurForSampling: Boolean = false
) {
    val previewReady = LocalStylePreviewBackgroundReady.current
    if (previewReady != null) {
        PreviewAmbientBackdrop(artworkPath, fallbackBase, emptyGradient, previewReady, modifier)
        return
    }
    val context = LocalContext.current.applicationContext
    // Home glass samples this background repeatedly. A cached blurred bitmap avoids
    // re-running a full-screen RenderEffect in every sampled layer.
    val isHardwareBlurSupported = blurSupported && Build.VERSION.SDK_INT >= 31 && !preblurForSampling
    val latestPath by rememberUpdatedState(artworkPath)
    var base by remember {
        val resolved = artworkPath?.let {
            if (it.startsWith("http://") || it.startsWith("https://")) {
                RemoteCoverStore.cached(context, it) ?: it
            } else it
        }
        val initialBmp = resolved?.let {
            if (isHardwareBlurSupported) CoverBitmapCache.get(it) ?: CoverBitmapCache.get(artworkPath)
            else BackdropBlurCache.get(it) ?: BackdropBlurCache.get(artworkPath)
        } ?: if (isHardwareBlurSupported) lastRenderedBackdropBitmap else lastRenderedPreblurredBackdropBitmap
        mutableStateOf(BackdropArtwork(artworkPath, initialBmp))
    }
    var incoming by remember { mutableStateOf<BackdropArtwork?>(null) }
    val blend = remember { Animatable(0f) }

    var currentGradient by remember { mutableStateOf(emptyGradient) }
    var previousGradient by remember { mutableStateOf<List<Color>?>(null) }
    val gradientBlend = remember { Animatable(1f) }
    LaunchedEffect(emptyGradient) {
        if (emptyGradient == currentGradient) return@LaunchedEffect
        if (currentGradient == null) {
            currentGradient = emptyGradient
            return@LaunchedEffect
        }
        previousGradient = currentGradient
        currentGradient = emptyGradient
        gradientBlend.snapTo(0f)
        gradientBlend.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        previousGradient = null
    }
    LaunchedEffect(isHardwareBlurSupported) {
        // Finish the current blend, then consume only the newest request. Never replace a
        // partially visible image or reset its alpha while a third song is arriving.
        suspend fun commit(next: BackdropArtwork) {
            if (next == base) return
            incoming = next
            blend.snapTo(0f)
            blend.animateTo(1f, tween(PlayerBackdropSpec.CROSSFADE_MS))
            base = next
            if (next.bitmap != null) {
                if (isHardwareBlurSupported) lastRenderedBackdropBitmap = next.bitmap
                else lastRenderedPreblurredBackdropBitmap = next.bitmap
            }
            incoming = null
            blend.snapTo(0f)
        }

        snapshotFlow { latestPath }.conflate().collect { path ->
            // 空队列 / 无封面：默认封面渐变就是目标本身。
            if (path == null) {
                commit(BackdropArtwork(null, null))
                return@collect
            }
            // 有 path 时必须真正拿到位图才算成功。
            var bmp: ImageBitmap? = null
            var attempt = 0
            while (bmp == null && attempt < 2 && path == latestPath) {
                bmp = if (isHardwareBlurSupported) {
                    CoverBitmapCache.load(context, path)
                } else {
                    BackdropBlurCache.loadBlurred(context, path)
                }
                if (bmp == null) {
                    attempt++
                    if (attempt < 2) delay(200L)
                }
            }
            if (path != latestPath) return@collect
            if (bmp == null) {
                Log.w(BACKDROP_TAG, "backdrop unavailable, keep previous: $path")
                return@collect
            }
            commit(BackdropArtwork(path, bmp))
        }
    }
    Box(modifier) {
        // 兜底底色永远垫底：仅在完全没有歌（空队列）时才显示品牌渐变，且切换时淡出淡入
        if (artworkPath == null && ((currentGradient != null && currentGradient!!.size >= 2) || (previousGradient != null && previousGradient!!.size >= 2))) {
            previousGradient?.let { prev ->
                if (prev.size >= 2) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(prev))
                    )
                }
            }
            currentGradient?.let { curr ->
                if (curr.size >= 2) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = if (previousGradient != null) gradientBlend.value else 1f }
                            .background(Brush.verticalGradient(curr))
                    )
                }
            }
        } else {
            Box(Modifier.fillMaxSize().background(fallbackBase))
        }

        // ════════════════════════════════════════════════════════════════════
        // 换歌交叉淡化：稳定不透明底层 + 新图淡入，加载完成才启动
        // API 31+ 使用硬件 RenderEffect blur；API < 31 使用极速超平滑软件模糊位图
        // ════════════════════════════════════════════════════════════════════
        val blurModifier = if (isHardwareBlurSupported) {
            Modifier.fillMaxSize().blur(PlayerBackdropSpec.BLUR_RADIUS)
        } else {
            Modifier.fillMaxSize()
        }
        Box(blurModifier) {
            // Opaque base + incoming alpha t gives (1-t)*old + t*new, with no dark dip.
            BackdropImageLayer(
                artwork = base,
                fallback = fallbackBase,
                previousGradient = previousGradient,
                currentGradient = currentGradient ?: emptyGradient,
                gradientProgress = gradientBlend.value,
                modifier = Modifier.fillMaxSize()
            )
            incoming?.let {
                BackdropImageLayer(
                    artwork = it,
                    fallback = fallbackBase,
                    previousGradient = previousGradient,
                    currentGradient = currentGradient ?: emptyGradient,
                    gradientProgress = gradientBlend.value,
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = blend.value }
                )
            }
        }

        PlayerBackdropScrim()
    }
}

@Composable
private fun PreviewAmbientBackdrop(
    path: String?,
    fallbackBase: Color,
    gradient: List<Color>?,
    onReady: () -> Unit,
    modifier: Modifier
) {
    val context = LocalContext.current.applicationContext
    val artwork by androidx.compose.runtime.produceState<BackdropArtwork?>(null, path) {
        val bitmap = path?.takeIf { it.isNotBlank() }?.let { BackdropBlurCache.loadBlurred(context, it) }
        value = BackdropArtwork(path.takeIf { bitmap != null }, bitmap)
    }
    var base by remember { mutableStateOf<BackdropArtwork?>(null) }
    var incoming by remember { mutableStateOf<BackdropArtwork?>(null) }
    val blend = remember { Animatable(0f) }
    val latestArtwork by rememberUpdatedState(artwork)
    LaunchedEffect(Unit) {
        snapshotFlow { latestArtwork }.conflate().collect { next ->
            if (next == null || next == base) return@collect
            if (base == null) base = next else {
                incoming = next
                blend.snapTo(0f)
                blend.animateTo(1f, tween(PlayerBackdropSpec.CROSSFADE_MS))
                base = next
                incoming = null
                blend.snapTo(0f)
            }
        }
    }
    val frame = base ?: return
    Box(modifier) {
        BackdropImageLayer(frame, fallbackBase, null, gradient, 1f, Modifier.fillMaxSize())
        incoming?.let { next ->
            BackdropImageLayer(next, fallbackBase, null, gradient, 1f,
                Modifier.fillMaxSize().graphicsLayer { alpha = blend.value })
        }
        PlayerBackdropScrim()
    }
    androidx.compose.runtime.SideEffect { onReady() }
}

@Composable
private fun PlayerBackdropScrim() {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color.Black.copy(alpha = PlayerBackdropSpec.SCRIM_TOP_ALPHA),
                        0.25f to Color.Transparent,
                        0.70f to Color.Transparent,
                        1f to Color.Black.copy(alpha = PlayerBackdropSpec.SCRIM_BOTTOM_ALPHA)
                    )
                )
            )
    )
}

/** 已解码的背景图层；包含不透明兜底色，避免透明图片或空封面导致亮度下陷。 */
@Composable
private fun BackdropImageLayer(
    artwork: BackdropArtwork,
    fallback: Color,
    previousGradient: List<Color>?,
    currentGradient: List<Color>?,
    gradientProgress: Float,
    modifier: Modifier
) {
    val bmp = artwork.bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.background(fallback)
        )
    } else if (artwork.path == null) {
        // 只有真正没有歌（空队列）时才显示品牌渐变，且切卡换色时淡入淡出交叉过渡
        val prev = previousGradient
        val curr = currentGradient
        Box(modifier) {
            if (prev != null && prev.size >= 2) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(prev)))
            } else if (curr != null && curr.size >= 2) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(curr)))
            } else {
                Box(Modifier.fillMaxSize().background(fallback))
            }
            if (curr != null && curr.size >= 2 && prev != null) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = gradientProgress }
                        .background(Brush.verticalGradient(curr))
                )
            }
        }
    } else {
        // 有歌但位图还在加载/解码中：展示深色兜底色，绝不闪烁紫色默认品牌渐变！
        Box(modifier.background(fallback))
    }
}

private data class BackdropArtwork(val path: String?, val bitmap: ImageBitmap?)
