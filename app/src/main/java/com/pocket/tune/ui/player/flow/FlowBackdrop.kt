package com.pocket.tune.ui.player.flow

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.pocket.tune.data.repo.AppAppearanceSettings
import com.pocket.tune.ui.player.LocalStylePreviewBackgroundReady
import com.pocket.tune.ui.player.LocalStylePreviewPlayback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.pocket.tune.ui.components.CoverBitmapCache
import com.pocket.tune.ui.components.defaultCoverCount
import com.pocket.tune.ui.components.defaultCoverGradient
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/**
 * 实时接收首页苹果流光渲染帧底部区域感知亮度（0f=纯黑, 1f=纯白），
 * 供底部悬浮导航栏/音乐胶囊/定位圆钮自适应加深灰色图标对比度。
 */
internal val LocalFlowBottomLumaSink = compositionLocalOf<((Float) -> Unit)?> { null }

/**
 * 采样位图指定矩形区（归一化 0..1 坐标）的平均 Rec.709 感知亮度（0f..1f）。
 * 在小网格上仅采样 ~48~80 个像素，耗时 < 0.05ms，可在后台线程安全调用。
 */
internal fun sampleBitmapRegionLuma(
    bitmap: Bitmap,
    startXFrac: Float = 0f,
    endXFrac: Float = 1f,
    startYFrac: Float = 0.72f,
    endYFrac: Float = 1f
): Float {
    if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return 0.5f
    val readable = if (bitmap.config == Bitmap.Config.HARDWARE) {
        runCatching { bitmap.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return 0.5f
    } else bitmap
    val w = readable.width
    val h = readable.height
    val x0 = (startXFrac.coerceIn(0f, 1f) * (w - 1)).roundToInt().coerceIn(0, w - 1)
    val x1 = (endXFrac.coerceIn(0f, 1f) * (w - 1)).roundToInt().coerceIn(x0, w - 1)
    val y0 = (startYFrac.coerceIn(0f, 1f) * (h - 1)).roundToInt().coerceIn(0, h - 1)
    val y1 = (endYFrac.coerceIn(0f, 1f) * (h - 1)).roundToInt().coerceIn(y0, h - 1)
    val stepX = ((x1 - x0 + 1) / 10).coerceAtLeast(1)
    val stepY = ((y1 - y0 + 1) / 6).coerceAtLeast(1)
    var sum = 0.0
    var count = 0
    var y = y0
    while (y <= y1) {
        var x = x0
        while (x <= x1) {
            val px = readable.getPixel(x, y)
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            sum += (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
            count++
            x += stepX
        }
        y += stepY
    }
    if (readable !== bitmap) readable.recycle()
    return if (count > 0) (sum / count).toFloat().coerceIn(0f, 1f) else 0.5f
}

private data class FlowArtwork(val path: String, val bitmap: Bitmap, val style: Int) {
    val key: Pair<String, Int> get() = path to style
}

/** One phase for the home, profile, and player surfaces. Each frame advances at most once. */
private object SharedFlowClock {
    var appleMs by mutableLongStateOf(0L)
        private set
    var beautifulMs by mutableLongStateOf(0L)
        private set
    private var lastNanos = 0L
    private var appleRemainder = 0.0
    private var beautifulRemainder = 0.0
    fun resume(now: Long) { if (now > lastNanos) lastNanos = now }
    fun advance(now: Long, appleSpeed: Double) {
        if (now <= lastNanos) return
        if (lastNanos != 0L) {
            val delta = (now - lastNanos).coerceAtMost(100_000_000L) / 1_000_000.0
            appleRemainder += delta * appleSpeed
            beautifulRemainder += delta
            val appleWhole = appleRemainder.toLong()
            val beautifulWhole = beautifulRemainder.toLong()
            appleRemainder -= appleWhole
            beautifulRemainder -= beautifulWhole
            appleMs += appleWhole
            beautifulMs += beautifulWhole
        }
        lastNanos = now
    }
}

/** Halcyon background renderers, crossfaded only after the new real cover is decoded. */
@Composable
fun FlowBackdrop(path: String?, settings: AppAppearanceSettings, style: Int, isPlaying: Boolean,
                 positionMs: Long = 0L, light: Boolean = false,
                 // 用户 2026-10-30：没播音乐（默认封面）时也要适配流光/歌词。
                 // >= 0 表示把「defaultCoverVariant 号默认封面渐变」渲染成一张位图，
                 // 伪装成封面喂给同一套渲染管线 —— 取色 / 3 封面旋转 / 光斑全跟真封面一致；
                 // variant 变化走现有 crossfade（伪路径 default:<variant> 自然区分）。
                 defaultCoverVariant: Int = -1,
                 lowCostBlur: Boolean = false,
                 // 2026-11-07（丙5 任务5）：两条速度滑杆拆成「首页与我的 / 播放器页面」各一套，
                 // 这里按调用方所在域显式传入，组件内部不再读共享字段。
                 appleSpeed: Int = 10,
                 beautifulSpeed: Int = 25,
                 // 2026-11-07（丙5 任务2）：true = 首个 base 也要等渲染器产出第一帧（onReady）
                 // 才淡入 —— 播放页换样式新组合的实例在苹果渲染器预热期（frameBitmap 未产出）
                 // 会先显示「静态模糊源封面」，与底下根层的动态流光瞬时互换造成闪断；
                 // 门控后预热期整层透明，第一帧到位才淡入。首页冷启动的实例保持默认
                 // （首个 base 直接在场），首帧观感不变。
                 waitRendererReady: Boolean = false,
                 paused: Boolean = false,
                 appleFrameIntervalMs: Long = 32L,
                 beautifulFrameIntervalMs: Long = 0L,
                 modifier: Modifier = Modifier) {
    val previewReady = LocalStylePreviewBackgroundReady.current
    if (previewReady != null && style in 1..2) {
        PreviewFlowBackdrop(
            path, settings, style, isPlaying, positionMs, light, defaultCoverVariant,
            beautifulSpeed, previewReady, modifier
        )
        return
    }
    val context = LocalContext.current.applicationContext
    val latestPath by rememberUpdatedState(path?.takeIf { it.isNotBlank() })
    val latestVariant by rememberUpdatedState(defaultCoverVariant)
    val latestStyle by rememberUpdatedState(style.coerceIn(0, 2))
    // defaultCoverGradient 是 @Composable（内部读 LocalCatalogColors），remember 块里不能调；
    // 所以在组合顶层先把颜色取出来，再交给普通函数生成位图。
    val defaultGradientColors = if (latestVariant >= 0)
        defaultCoverGradient(Math.floorMod(latestVariant, defaultCoverCount)) else emptyList()
    val defaultCoverBitmap = remember(defaultGradientColors, latestVariant) {
        if (latestVariant >= 0 && defaultGradientColors.size >= 2) defaultCoverArtworkBitmap(defaultGradientColors) else null
    }
    val currentDefaultCoverBitmap by rememberUpdatedState(defaultCoverBitmap)
    var base by remember {
        val initialPath = path?.takeIf { it.isNotBlank() }
        val initialCover = initialPath?.let { p ->
            CoverBitmapCache.get(p)?.asAndroidBitmap()?.let { src ->
                if (src.config == Bitmap.Config.HARDWARE) src.copy(Bitmap.Config.ARGB_8888, false) else src
            }
        }
        val initialStyle = style.coerceIn(0, 2)
        // A default bitmap must retain its own identity while the real artwork loads.
        // Otherwise the collector sees the real path already installed and never replaces it.
        val initialArtwork = when {
            initialStyle !in 1..2 -> null
            initialCover != null -> FlowArtwork(initialPath!!, initialCover, initialStyle)
            // 2026-11-07（丙5 任务1/2 根因）：真实封面路径存在、但位图缓存未命中
            // （CoverBitmapCache 是字节预算 LRU，首页封面墙一浏览就把当前歌挤出去了，
            // 新组合的实例 get() 系统性未命中）时，绝不能用默认封面位图顶上 ——
            // 默认封面是蓝绿渐变，进场/换样式的一瞬间就会先渲染一段默认色流光，
            // 等真实位图异步到位再 crossfade 回来（用户实测的蓝绿色闪烁）。
            // 现在只有「真的没有封面路径」时才用默认位图；有路径就等真实位图，
            // 这层先保持透明，底下还有首页/根层背景托着。
            initialPath == null && defaultCoverVariant >= 0 && defaultCoverBitmap != null ->
                FlowArtwork("default:$defaultCoverVariant", defaultCoverBitmap, initialStyle)
            else -> null
        }
        mutableStateOf(initialArtwork)
    }
    var incoming by remember { mutableStateOf<FlowArtwork?>(null) }
    val crossfade = remember { Animatable(0f) }
    val ready = remember {
        val map = mutableStateMapOf<Pair<String, Int>, Boolean>()
        if (!waitRendererReady) base?.let { map[it.key] = true }
        map
    }
    LaunchedEffect(context) {
        snapshotFlow { Triple(latestPath, latestStyle, latestVariant) }.conflate().collect { (coverPath, requestedStyle, variant) ->
            val targetPath = coverPath ?: "default:$variant"
            if (requestedStyle == 0 ||
                (targetPath == base?.path && requestedStyle == base?.style)) return@collect
            val bitmap = if (coverPath != null) {
                val source = CoverBitmapCache.load(context, coverPath)?.asAndroidBitmap() ?: return@collect
                if (source.config == Bitmap.Config.HARDWARE)
                    source.copy(Bitmap.Config.ARGB_8888, false) ?: return@collect else source
            } else if (variant >= 0) {
                currentDefaultCoverBitmap ?: return@collect
            } else {
                return@collect
            }
            if (coverPath != latestPath || requestedStyle != latestStyle || variant != latestVariant) return@collect
            val next = FlowArtwork(coverPath ?: "default:$variant", bitmap, requestedStyle)
            // A previously displayed style/path can have been disposed; its new renderer must
            // produce a fresh frame before we reveal it again.
            ready.remove(next.key)
            if (base == null) {
                // 首次上屏：先等两帧再让它淡进来，否则第一帧渲染内容是空的，
                // 看起来像"背景直接跳出来"而不是淡入（用户 2026-10-30：背景切换要淡出淡入）。
                repeat(2) { withFrameNanos { } }
                base = next
            } else {
                incoming = next
                crossfade.snapTo(0f)
                snapshotFlow { ready[next.key] == true }.first { it }
                // onReady 只是"渲染器已产出第一帧"的信号，真正画到屏幕上还要一帧；
                // 不等这一帧就直接开始淡入，淡入的前几帧新层还是空白，观感等于硬切。
                repeat(2) { withFrameNanos { } }
                crossfade.animateTo(1f, tween(700))
                base = next
                incoming = null
                crossfade.snapTo(0f)
            }
        }
    }
    val showFlow = latestPath != null || (latestVariant >= 0 && defaultCoverBitmap != null)
    val opacity by animateFloatAsState(
        targetValue = if (latestStyle != 0 && showFlow && base != null && ready[base?.key] == true) 1f else 0f,
        animationSpec = tween(700), label = "flowBackdropVisibility"
    )
    val animate = settings.flowEnabled && latestStyle != 0 && showFlow && !paused && (!settings.flowPauseWithMusic || isPlaying)
    LaunchedEffect(animate, appleSpeed) {
        if (!animate) return@LaunchedEffect
        var first = true
        while (true) {
            val now = withFrameNanos { it }
            // On resume, do not count time spent paused or hidden.
            if (first) { first = false; SharedFlowClock.resume(now); continue }
            SharedFlowClock.advance(now, appleSpeed / 10.0)
        }
    }
    // 苹果流光的时钟由渲染器观察，不让每个显示帧都重组整个背景组件。
    val appleTime = remember { { SharedFlowClock.appleMs } }
    val lastBeautifulMs = remember { LongArray(1) { SharedFlowClock.beautifulMs } }
    val latestPaused by rememberUpdatedState(paused)
    val latestBeautifulInterval by rememberUpdatedState(beautifulFrameIntervalMs)
    val beautifulTime = remember {
        {
            if (latestPaused) {
                lastBeautifulMs[0]
            } else {
                val raw = SharedFlowClock.beautifulMs
                val step = latestBeautifulInterval
                val now = if (step > 1L) (raw / step) * step else raw
                lastBeautifulMs[0] = now
                now
            }
        }
    }
    Box(modifier.graphicsLayer { alpha = opacity }) {
        listOfNotNull(base, incoming).forEachIndexed { index, artwork ->
            key(artwork.key) {
                FlowArtworkLayer(artwork.path, artwork.bitmap, artwork.style, settings, isPlaying, positionMs, light, lowCostBlur,
                    appleTime, beautifulSpeed,
                    onReady = { ready[artwork.key] = true },
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (index == 0) 1f else crossfade.value },
                    beautifulTime = beautifulTime,
                    appleFrameIntervalMs = appleFrameIntervalMs,
                    paused = paused)
            }
        }
    }
}

/** The card controls visibility. Renderer warm-up happens while the card is still transparent. */
@Composable
private fun PreviewFlowBackdrop(
    path: String?,
    settings: AppAppearanceSettings,
    style: Int,
    isPlaying: Boolean,
    positionMs: Long,
    light: Boolean,
    variant: Int,
    beautifulSpeed: Int,
    onReady: () -> Unit,
    modifier: Modifier
) {
    val context = LocalContext.current.applicationContext
    val gradient = defaultCoverGradient(variant.coerceAtLeast(0))
    val previewCache = LocalPreviewFlowFrameCache.current
    val artwork by produceState<FlowArtwork?>(null, path, gradient, style, previewCache) {
        val load: suspend () -> PreviewArtwork = {
            val cover = path?.takeIf { it.isNotBlank() }?.let { CoverBitmapCache.load(context, it)?.asAndroidBitmap() }
            val bitmap = withContext(Dispatchers.Default) {
                val readable = if (cover?.config == Bitmap.Config.HARDWARE) cover.copy(Bitmap.Config.ARGB_8888, false) else cover
                (readable ?: defaultCoverArtworkBitmap(gradient)).scaledForFlowSource()
            }
            PreviewArtwork(if (cover == null) "default:$variant" else path.orEmpty(), bitmap)
        }
        val shared = previewCache?.artwork(path?.takeIf { it.isNotBlank() } ?: "default:$variant:${gradient.hashCode()}", load) ?: load()
        value = FlowArtwork(shared.path, shared.bitmap, style)
    }
    var base by remember { mutableStateOf<FlowArtwork?>(null) }
    var incoming by remember { mutableStateOf<FlowArtwork?>(null) }
    val ready = remember { mutableStateMapOf<Pair<String, Int>, Boolean>() }
    val fade = remember { Animatable(0f) }
    val latestArtwork by rememberUpdatedState(artwork)
    LaunchedEffect(Unit) {
        snapshotFlow { latestArtwork }.conflate().collect { next ->
            if (next == null || base?.key == next.key) return@collect
            ready.remove(next.key)
            if (base == null) base = next else {
                incoming = next
                fade.snapTo(0f)
                snapshotFlow { ready[next.key] == true }.first { it }
                withFrameNanos { }
                fade.animateTo(1f, tween(700))
                base = next
                incoming = null
                fade.snapTo(0f)
                ready.keys.retainAll(setOf(next.key))
            }
        }
    }
    val clock = LocalStylePreviewPlayback.current?.position
    val previewActive = com.pocket.tune.ui.player.LocalStylePreviewActive.current
    val latestPreviewActive by rememberUpdatedState(previewActive)
    val lastSample by rememberUpdatedState(positionMs)
    val frozenPreviewTime = remember { LongArray(1) }
    val flowTime = remember(clock, settings.flowEnabled) {
        {
            if (!settings.flowEnabled) 0L
            else if (!latestPreviewActive) frozenPreviewTime[0]
            else {
                val raw = clock?.longValue ?: lastSample
                val quantized = (raw / 120L) * 120L
                frozenPreviewTime[0] = quantized
                quantized
            }
        }
    }
    val appleTime = remember(flowTime, settings.flowPlayerAppleSpeed) {
        { flowTime() * settings.flowPlayerAppleSpeed / 10L }
    }
    Box(modifier) {
        listOfNotNull(base, incoming).forEachIndexed { index, frame ->
            key(frame.key) {
                FlowArtworkLayer(
                    frame.path, frame.bitmap, frame.style, settings, isPlaying, positionMs, light,
                    lowCostBlur = true, appleTime = appleTime, beautifulSpeed = beautifulSpeed,
                    beautifulTime = flowTime,
                    onReady = { ready[frame.key] = true; onReady() },
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (index == 0) 1f else fade.value },
                    appleFrameIntervalMs = 120L,
                    paused = !previewActive
                )
            }
        }
    }
}

@Composable
private fun FlowArtworkLayer(artworkPath: String, cover: Bitmap, style: Int, settings: AppAppearanceSettings, isPlaying: Boolean,
    positionMs: Long, light: Boolean, lowCostBlur: Boolean, appleTime: () -> Long, beautifulSpeed: Int,
    onReady: () -> Unit, modifier: Modifier, beautifulTime: () -> Long = { SharedFlowClock.beautifulMs },
    appleFrameIntervalMs: Long = 32L, paused: Boolean = false) {
    val previewCache = LocalPreviewFlowFrameCache.current
    val palette = remember(cover, light, previewCache) { previewCache?.palette(cover, light) ?: PlayerPalette.from(cover, light) }
    if (style == 1) {
        AppleCoverFlowBackground(cover, palette.middle, !light, appleTime, lowCostBlur = lowCostBlur, onReady = onReady,
            modifier = modifier, previewArtworkKey = artworkPath, frameIntervalMs = appleFrameIntervalMs, paused = paused)
    } else {
        SideEffect { onReady() }
        BeautifulLyricsDynamicBackground(palette, cover, positionMs, isPlaying, beautifulTime,
            beautifulSpeed, settings.flowBeautifulBlur, settings.flowBeautifulBrightness, modifier, lowCostBlur)
    }
}

/**
 * 把默认封面渐变颜色列表渲染成一张位图，当作封面喂给流光 / 歌词渲染器。
 * 尺寸取一个适中值（320×427，接近常见封面比例）；渲染器只读它的颜色与构图，不依赖精确像素。
 */
private fun defaultCoverArtworkBitmap(colors: List<Color>, width: Int = 320, height: Int = 427): Bitmap {
    val argb = IntArray(colors.size) { i -> colors[i].toArgb() }
    val shader = LinearGradient(0f, 0f, 0f, height.toFloat(), argb, null, Shader.TileMode.CLAMP)
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        Canvas(this).drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply { this.shader = shader })
    }
}
