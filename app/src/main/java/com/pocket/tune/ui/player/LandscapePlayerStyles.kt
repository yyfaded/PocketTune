package com.pocket.tune.ui.player

import com.pocket.tune.ui.player.styles.AppleMusicLyricsView
import com.pocket.tune.ui.player.styles.FadeThroughSongMeta
import com.pocket.tune.ui.player.styles.lyricIndexAt
import com.pocket.tune.ui.player.styles.rememberSongSwitchProgress

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.BatteryManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.State
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.PathEffect
import com.pocket.tune.ui.components.edgeBlur
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.res.painterResource
import com.pocket.tune.R
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.hakim.liquify.Backdrop
import com.hakim.liquify.backdrops.LayerBackdrop
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.pocket.tune.data.repo.AppAppearanceSettings
import com.pocket.tune.data.repo.playerFlowKind
import com.pocket.tune.player.PlayerState
import com.pocket.tune.ui.player.styles.PlayerGlassCircleButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.compositionLocalOf
import com.pocket.tune.ui.components.CoverBitmapCache
import com.pocket.tune.ui.components.CoverImage
import com.pocket.tune.ui.components.coverPlaceholderVariant
import com.pocket.tune.ui.components.defaultCoverGradient
import com.pocket.tune.ui.player.flow.FlowBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 横屏播放器样式（用户 2026-10-31：从 Halcyon 参考工程移植，手动切换）。
 * 编号沿用 SettingsStore 的既有预案（0 经典 / 1 视频 / 2 Halcyon / 3 Apple Music / 4 沉浸歌词）：
 *
 *  2 = Halcyon 横屏、3 = Apple Music 横屏、4 = 沉浸歌词横屏 —— 这三档就是「自适应播放页」
 *      对三个竖屏页出的横屏版，其中两版完全一样；按用户要求**只保留一版**（沉浸歌词），
 *      选择页只露出 4，2/3 不再提供入口；万一历史数据存了 2/3，也按同一套横屏渲染。
 *  5 = CoverFlow 封面墙（源自 Halcyon LandscapeCoverPlaybackOverlay，五张封面与镜面舞台）
 *  6 = MV 沉浸歌词（照搬「隐藏邻格封面」的专注布局：右侧歌词 + 左下角迷你正在播；
 *      本地有视频时铺全屏视频，没有时回落到流光/静止背景 —— 与 Halcyon「没有 MV 也不
 *      变成死黑」的行为一致）
 *  7 = 经典分栏（照搬 ClassicSplitLandscapePlayer：左侧封面融进背景 + 右侧歌词；
 *      走马灯换成播放页同款淡化带 —— 原版 basicMarquee 两端是硬切边）
 *  8 = 封面时钟（布局按用户截图重做：时:分:秒 大钟 + 左下封面/歌名/电量 + 右下上一首/
 *      播放/下一首，不要爱心；背景接播放器三档背景 —— 静止档改为封面双色渐变）
 *
 * 切换只在「播放器样式」选择页手动进行，横屏不随手机旋转自动切换；选横屏样式时
 * Activity 锁横屏（见 PlayerScreen 的方向效果），选回竖屏样式即恢复竖屏。
 */
internal const val PlayerStyleHalcyonLandscape = 2
internal const val PlayerStyleAppleMusicLandscape = 3
internal const val PlayerStyleImmersiveLandscape = 4
internal const val PlayerStyleCoverFlow = 5
internal const val PlayerStyleMusicVideo = 6
internal const val PlayerStyleClassicSplit = 7
internal const val PlayerStyleCoverClock = 8

internal fun isLandscapePlayerStyle(style: Int): Boolean =
    style in PlayerStyleHalcyonLandscape..PlayerStyleCoverClock

/**
 * 横屏样式宿主：背景层（跟随播放器三档背景，不参与淡出）+ 各样式内容层（进样式
 * 选择页时随 [contentAlpha] 淡出，与竖屏页同一套转场）。
 */
@Composable
internal fun LandscapePlayerHost(
    style: Int,
    state: PlayerState,
    appearance: AppAppearanceSettings,
    vm: PlayerViewModel,
    videoSize: androidx.media3.common.VideoSize?,
    onClose: () -> Unit,
    onOpenStylePage: () -> Unit,
    contentAlpha: Float,
    backgroundProgress: Float,
    defaultCoverVariant: Int,
    backgroundBackdrop: LayerBackdrop,
    onAttachVideo: (android.view.TextureView?) -> Unit = vm::attachVideoOutput,
    previewOnly: Boolean = false,
    backgroundPaused: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bgBackdrop = backgroundBackdrop
    var chromeVisible by remember { mutableStateOf(false) }
    var chromeActivity by remember { mutableStateOf(0) }
    val chromeEnabled by rememberUpdatedState(!previewOnly && contentAlpha > 0.99f)
    LaunchedEffect(chromeVisible, chromeActivity) {
        if (chromeVisible) {
            delay(2000)
            chromeVisible = false
        }
    }
    Box(modifier.fillMaxSize().pointerInput(previewOnly) {
        if (previewOnly) return@pointerInput
        // Observe taps without consuming them: artwork drags and transport buttons keep their gestures.
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val start = down.position
            var moved = false
            var consumed = false
            do {
                val event = awaitPointerEvent(PointerEventPass.Final)
                event.changes.forEach {
                    if ((it.position - start).getDistance() > viewConfiguration.touchSlop) moved = true
                    if (it.isConsumed) consumed = true
                }
            } while (event.changes.any { it.pressed })
            if (!moved && !consumed && chromeEnabled) {
                chromeVisible = !chromeVisible
                if (chromeVisible) chromeActivity++
            }
        }
    }) {
        PlayerPlaybackBackdrop(
            state = state,
            appearance = appearance,
            defaultCoverVariant = defaultCoverVariant,
            backgroundProgress = backgroundProgress,
            clockStyle = style == PlayerStyleCoverClock,
            backdrop = bgBackdrop,
            paused = backgroundPaused,
            captureBackdrop = !previewOnly && chromeVisible,
            modifier = Modifier.fillMaxSize()
        )
        if (contentAlpha > 0f) Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = contentAlpha.coerceIn(0f, 1f) }
        ) {
            when (style) {
                // 2/3 与 4 是同一版横屏（自适应三变体去重后只留沉浸歌词这一版）
                PlayerStyleHalcyonLandscape,
                PlayerStyleAppleMusicLandscape,
                PlayerStyleImmersiveLandscape -> ImmersiveLandscapeContent(state, vm, bgBackdrop)
                PlayerStyleCoverFlow -> LandscapeCoverFlow(state, vm, previewOnly)
                PlayerStyleMusicVideo -> MusicVideoContent(state, vm, videoSize, onAttachVideo, previewOnly)
                PlayerStyleClassicSplit -> ClassicSplitContent(state, vm)
                PlayerStyleCoverClock -> CoverClockContent(state, vm)
            }
        }
        val batteryOnLeft = style in PlayerStyleHalcyonLandscape..PlayerStyleImmersiveLandscape ||
            style == PlayerStyleClassicSplit
        LandscapeBatteryIndicator(
            visible = !chromeVisible && contentAlpha > 0.01f,
            previewOnly = previewOnly,
            modifier = Modifier.align(if (batteryOnLeft) Alignment.TopStart else Alignment.TopEnd)
                .windowInsetsPadding(previewScaledInsets(WindowInsets.safeDrawing))
                .padding(start = if (batteryOnLeft) 30.dp else 0.dp,
                    end = if (batteryOnLeft) 0.dp else 30.dp, top = 12.dp)
                .graphicsLayer { alpha = contentAlpha.coerceIn(0f, 1f) }
        )
        AnimatedVisibility(
            visible = chromeVisible && contentAlpha > 0.99f,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn(tween(280)) + slideInVertically(tween(280, easing = FastOutSlowInEasing)) { -it },
            exit = fadeOut(tween(320)) + slideOutVertically(tween(320, easing = FastOutSlowInEasing)) { -it }
        ) {
            Box {
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = if (style == PlayerStyleCoverFlow) 0.24f else 0.20f),
                            0.6f to Color.Black.copy(alpha = if (style == PlayerStyleCoverFlow) 0.10f else 0.08f),
                            1f to Color.Transparent
                        )
                    )
                )
                Row(
                    Modifier.fillMaxWidth()
                        .windowInsetsPadding(previewScaledInsets(WindowInsets.safeDrawing))
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PlayerGlassCircleButton(bgBackdrop, onClick = onClose) {
                        Icon(
                            Icons.Rounded.KeyboardArrowLeft,
                            contentDescription = "返回",
                            modifier = Modifier.size(24.dp),
                            tint = Color.White
                        )
                    }
                    PlayerGlassCircleButton(bgBackdrop, onClick = { chromeVisible = false; onOpenStylePage() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_player_style_clothes),
                            contentDescription = "播放器样式",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

    }
}

/** 横屏背景：跟随播放器的三档背景设置（静止 / 苹果流光 / 绚丽歌词）。 */
@Composable
internal fun PlayerPlaybackBackdrop(
    state: PlayerState,
    appearance: AppAppearanceSettings,
    defaultCoverVariant: Int,
    backgroundProgress: Float,
    clockStyle: Boolean,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
    paused: Boolean = false,
    captureBackdrop: Boolean = true,
    appleFrameIntervalMs: Long = 32L,
    beautifulFrameIntervalMs: Long = 0L
) {
    val flowStyle = playerFlowKind(appearance.flowPlayerStyle)
    val playerLight = androidx.compose.material3.MaterialTheme.colorScheme.surface.luminance() >= 0.5f
    Box(
        modifier
            .layerBackdrop(
                backdrop,
                captureEnabled = { captureBackdrop && !paused },
                reuseRecordedLayer = true
            )
            .graphicsLayer { alpha = backgroundProgress.coerceIn(0f, 1f) }
    ) {
        if (flowStyle == 0) {
            if (clockStyle) {
                // 用户 2026-10-31：静止背景在封面时钟里改为「封面双色渐变」——
                // 取封面占幅最多的两种颜色，中间一色、左右两端一色，横向渐变 + 中心柔光。
                ClockTwoToneBackground(state.artworkPath, defaultCoverVariant, Modifier.fillMaxSize())
            } else {
                PlayerAmbientBackdrop(
                    artworkPath = state.artworkPath,
                    fallbackBase = Color(0xFF1C1B1F),
                    emptyGradient = defaultCoverGradient(defaultCoverVariant),
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            // 无论真实播放还是样式预览，底层始终垫「模糊封面」垫层；
            // 流光在它之上淡入透出（waitRendererReady 保证预热期透明露垫层），
            // 切换到横屏预览卡片第一帧有稳定底色，不会出现底板闪烁或裸露白底捉迷藏。
            PlayerAmbientBackdrop(
                artworkPath = state.artworkPath,
                fallbackBase = Color(0xFF1C1B1F),
                emptyGradient = defaultCoverGradient(defaultCoverVariant),
                modifier = Modifier.fillMaxSize()
            )
            FlowBackdrop(
                path = state.artworkPath.takeIf { state.hasQueue },
                settings = appearance,
                style = flowStyle,
                isPlaying = state.isPlaying,
                positionMs = state.positionMs,
                light = playerLight,
                defaultCoverVariant = defaultCoverVariant,
                appleSpeed = appearance.flowPlayerAppleSpeed,
                beautifulSpeed = appearance.flowPlayerBeautifulSpeed,
                // 2026-11-08（丙5 任务2 同口径，用户）：预览/新组合实例等渲染器第一帧才淡入，
                // 预热期整层透明（露出底下模糊封面），不再先显示静态模糊源导致白/色闪烁。
                waitRendererReady = true,
                paused = paused,
                appleFrameIntervalMs = appleFrameIntervalMs,
                beautifulFrameIntervalMs = beautifulFrameIntervalMs,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** 歌词视图仅用于移植的横屏页面，不改变经典播放器的歌词插槽。 */
@Composable
private fun LandscapeLyrics(
    lines: List<com.pocket.tune.auth.LyricLine>,
    positionMs: Long,
    isPlaying: Boolean,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    focusOffsetRatio: Float = 0.12f,
    onToggle: () -> Unit = {}
) {
    if (lines.isEmpty()) return
    val inPreview = LocalStylePreviewScale.current != null
    Box(modifier) {
    AppleMusicLyricsView(
        lines = lines,
        currentIndex = lyricIndexAt(lines, positionMs).coerceAtLeast(0),
        focusFirstBeforeStart = true,
        positionMs = positionMs,
        isPlaying = isPlaying,
        isPaused = !isPlaying,
        modifier = Modifier.fillMaxSize().then(
            if (inPreview) Modifier else Modifier.edgeBlur(horizontal = false, extent = 48.dp, topExtent = 42.dp)
        ),
        focusOffsetRatio = focusOffsetRatio,
        lineSpacing = 16.dp,
        onLineClick = { onSeek(it.startTimeMs) },
        onLineDoubleClick = onToggle
    )
    }
}

/* ========================= 2. 沉浸歌词（横屏自适应页） ========================= */

@Composable
private fun ImmersiveLandscapeContent(state: PlayerState, vm: PlayerViewModel, backdrop: Backdrop) {
    val lines = rememberLyricLines(state.songId, state.title, state.artist, state.durationMs)
    val total = state.durationMs.coerceAtLeast(1L)
    Row(
        Modifier.fillMaxSize().windowInsetsPadding(previewScaledInsets(WindowInsets.safeDrawing)).padding(start = 30.dp, end = 30.dp, top = 24.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            Modifier.weight(0.42f).fillMaxHeight().offset(y = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(Modifier.weight(1f, fill = false).fillMaxWidth(0.64f).widthIn(max = 220.dp).aspectRatio(1f).clip(RoundedCornerShape(22.dp))) {
                CoverImage(state.artworkPath, Modifier.fillMaxSize(), corner = 0.dp,
                    placeholderVariant = coverPlaceholderVariant(0), noteSize = 44.dp)
            }
            Spacer(Modifier.height(10.dp))
            val sample = LocalStylePreviewPlayback.current?.sample?.value ?: state.positionMs
            HalcyonLandscapeSeekBar(
                value = if (state.durationMs > 0) sample.toFloat() / total else 0f,
                onSeek = { vm.seekTo((it * total).toLong()) },
                onScrubStart = vm::beginScrub,
                onScrubEnd = vm::endScrub,
                // 2026-11-07（丙3 任务2）：切歌时横条从原位置平滑归零。
                songKey = state.songId ?: 0L,
                modifier = Modifier.fillMaxWidth(0.86f)
            )
            Row(Modifier.fillMaxWidth(0.86f), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatLandscapeTime(sample), color = Color.White.copy(alpha = 0.76f), fontSize = 12.sp)
                Text(formatLandscapeTime(state.durationMs), color = Color.White.copy(alpha = 0.76f), fontSize = 12.sp)
            }
        }
        Column(Modifier.weight(0.58f).fillMaxHeight().padding(start = 18.dp, end = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // 2026-11-07（丙3 任务1）：切歌时标题淡出→换内容→淡入（本样式只有歌名一行）。
                // weight 属于 Row 作用域，由外层 Box 承载；内部 fillMaxSize 与原布局等宽等高。
                Box(Modifier.weight(1f).height(28.dp)) {
                    FadeThroughSongMeta(key = state.songId, title = state.title, artist = "") { alphaModifier, shownTitle, _ ->
                        FadeMarqueeText(shownTitle, Color.White, 19.sp, FontWeight.ExtraBold,
                            modifier = Modifier.fillMaxSize().then(alphaModifier)
                                )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LandscapeSkipGlyph(true, Color.White, 17.5.dp, Modifier.size(28.dp)) { vm.previous() }
                    LandscapePlayPauseGlyph(state.isPlaying, Color.White, Modifier.size(31.dp)) { vm.toggle() }
                    LandscapeSkipGlyph(false, Color.White, 17.5.dp, Modifier.size(28.dp)) { vm.next() }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = 16.dp).clipToBounds()) {
                LandscapeLyrics(lines, state.positionMs, state.isPlaying, vm::seekTo, Modifier.fillMaxSize(), onToggle = vm::toggle)
            }
        }
    }
}

/** Halcyon GlowSeekBar renderer and gesture handling, adapted to PocketTune's player. */
@Composable
private fun HalcyonLandscapeSeekBar(
    value: Float,
    onSeek: (Float) -> Unit,
    onScrubStart: () -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier,
    // 2026-11-07（丙3 任务2）：切歌时横条从原位置平滑归零（时间数字照旧即时切换）。
    songKey: Long = Long.MIN_VALUE
) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    // 丙3 任务2：归零动画只作用于横条本身。
    val displayedValue = rememberSongSwitchProgress(songKey, value.coerceIn(0f, 1f))
    val density = LocalDensity.current
    val trackHeight by animateDpAsState(
        if (dragging != null) 9.5.dp else 4.5.dp,
        spring(dampingRatio = 0.85f, stiffness = 400f), label = "landscapeSeekHeight"
    )
    Box(modifier.height(36.dp)) {
        if (LocalStylePreviewScale.current != null) {
            com.pocket.tune.ui.player.styles.PreviewSeekTrackCanvas(
                progress = dragging ?: displayedValue,
                trackHeight = trackHeight,
                trackColor = Color.White.copy(alpha = 0.19f),
                fillColor = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AndroidView(
                factory = { context -> GlowGlowProgressBar(context).apply {
                    shaderMode = GlowGlowProgressBar.ShaderMode.HIGH_END
                    trackHorizontalPaddingPx = 0f
                    headGlowAlpha = 1f
                } },
                update = { view ->
                    view.progressFraction = dragging ?: displayedValue
                    view.glowColor = Color.White.toArgb()
                    view.trackColor = Color.White.copy(alpha = 0.19f).toArgb()
                    view.fallbackProgressColor = Color.White.copy(alpha = 0.82f).toArgb()
                    view.trackHeightPx = with(density) { trackHeight.toPx() }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(Modifier.fillMaxSize()
            .pointerInput(onSeek) { detectTapGestures { onSeek((it.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)) } }
            .pointerInput(onSeek) {
                detectDragGestures(
                    onDragStart = { onScrubStart(); dragging = (it.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    onDragEnd = { dragging?.let(onSeek); dragging = null; onScrubEnd() },
                    onDragCancel = { dragging = null; onScrubEnd() }
                ) { change, _ -> dragging = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) }
            })
    }
}

/* ========================= 4. MV 沉浸歌词 ========================= */

@Composable
private fun MusicVideoContent(
    state: PlayerState,
    vm: PlayerViewModel,
    videoSize: androidx.media3.common.VideoSize?,
    onAttachVideo: (android.view.TextureView?) -> Unit,
    previewOnly: Boolean
) {
    val hasVideo = videoSize != null && videoSize.width > 0 && videoSize.height > 0
    val lyricLines = rememberLyricLines(state.songId, state.title, state.artist, state.durationMs)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeThreshold = with(density) { 92.dp.toPx() }
    var rawDrag by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val settle = remember { Animatable(0f) }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(hasVideo, swipeThreshold) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = {
                        dragging = false
                        val travel = rawDrag
                        rawDrag = 0f
                        scope.launch {
                            settle.snapTo(travel)
                            settle.animateTo(0f, tween(240))
                        }
                        when {
                            travel > swipeThreshold -> vm.previous()
                            travel < -swipeThreshold -> vm.next()
                        }
                    },
                    onDragCancel = {
                        dragging = false
                        rawDrag = 0f
                        scope.launch { settle.animateTo(0f, tween(240)) }
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        rawDrag += amount
                    }
                )
            }
    ) {
        // 背景：有视频 → 全屏视频（裁切铺满，拖动时轻微跟手）；没有 → LandscapeBackground 兜底。
        val previewVideoActive = previewOnly && LocalStylePreviewActive.current
        if (hasVideo || previewVideoActive) {
            DisposableEffect(Unit) {
                onDispose { onAttachVideo(null) }
            }
        }
        if (hasVideo && (!previewOnly || previewVideoActive)) {
            BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                // 自检 2026-10-31：旋转瞬间 maxHeight 可能给到 0 —— 除零出 Inf，铺满尺寸算炸。
                val screenAspect = if (maxHeight > 0.dp) maxWidth / maxHeight else 16f / 9f
                val videoAspect = videoSize.width.toFloat() / videoSize.height.toFloat()
                val coverWidth: Dp
                val coverHeight: Dp
                if (videoAspect > screenAspect) {
                    coverHeight = maxHeight
                    coverWidth = maxHeight * videoAspect
                } else {
                    coverWidth = maxWidth
                    coverHeight = maxWidth / videoAspect
                }
                val videoVisual = if (dragging) rawDrag * 0.4f else settle.value * 0.4f
                AndroidView(
                    // 只在创建时绑定一次（照搬 VideoPlayerScreen 的注释：update 里反复
                    // onAttachVideo 会让 Media3 每帧重设 surface）。
                    factory = { context ->
                        android.view.TextureView(context).also { view -> onAttachVideo(view) }
                    },
                    update = { },
                    modifier = Modifier
                        .size(coverWidth, coverHeight)
                        .graphicsLayer { translationX = videoVisual }
                )
            }
            // 视频上的轻压暗，保证右侧歌词可读
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to Color.Transparent,
                            0.45f to Color.Black.copy(alpha = 0.18f),
                            1f to Color.Black.copy(alpha = 0.55f)
                        )
                    )
            )
        } else if (previewVideoActive) {
            // 部分设备必须先有 surface 才会报告视频尺寸，预览也要先绑定一次。
            AndroidView(
                factory = { context -> android.view.TextureView(context).also(onAttachVideo) },
                modifier = Modifier.size(with(density) { 1.toDp() }).graphicsLayer { alpha = 0f }
            )
        }
        // 内容随拖动轻微跟手（松手回弹），背景视频留在原地 —— 轻微视差
        val contentVisual = if (dragging) rawDrag * 0.25f else settle.value * 0.25f
        Box(Modifier.fillMaxSize().graphicsLayer { translationX = contentVisual }) {
            // 右侧歌词（Halcyon 专注布局：右 52%）
            if (lyricLines.isNotEmpty()) {
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxWidth(0.52f)
                        .fillMaxHeight()
                        .windowInsetsPadding(previewScaledInsets(WindowInsets.safeDrawing))
                        .padding(end = 30.dp, top = 24.dp, bottom = 4.dp)
                ) {
                    LandscapeLyrics(
                        lines = lyricLines,
                        positionMs = state.positionMs,
                        isPlaying = state.isPlaying,
                        onSeek = vm::seekTo,
                        modifier = Modifier.fillMaxSize(),
                        focusOffsetRatio = 0.28f,
                        onToggle = vm::toggle
                    )
                }
            }
            // 左下角迷你正在播（68dp 封面 + 歌名淡化带走马灯 + 歌手）
            Row(
                Modifier
                    .align(Alignment.BottomStart)
                    .windowInsetsPadding(previewScaledInsets(WindowInsets.safeDrawing))
                    .padding(start = 26.dp, bottom = 22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(10.dp))
                        
                ) {
                    CoverImage(
                        path = state.artworkPath,
                        modifier = Modifier.fillMaxSize(),
                        corner = 0.dp,
                        placeholderVariant = coverPlaceholderVariant(0),
                        noteSize = 24.dp
                    )
                }
                Column(Modifier.widthIn(max = 210.dp).padding(start = 10.dp)) {
                    // 用户 2026-11-04：歌名/歌手溢出时直接走马灯，两端带模糊淡化带
                    // （FadeMarqueeText 就是播放页同款：edgeBlur + DstIn 渐变收边）。
                    // 2026-11-07（丙3 任务1）：切歌时两行文字淡出→换内容→淡入。
                    FadeThroughSongMeta(key = state.songId, title = state.title, artist = state.artist) { alphaModifier, shownTitle, shownArtist ->
                        FadeMarqueeText(
                            text = shownTitle.ifBlank { "PocketTune" },
                            color = Color.White.copy(alpha = 0.96f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = alphaModifier
                        )
                        FadeMarqueeText(
                            text = shownArtist,
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 12.sp,
                            modifier = alphaModifier
                        )
                    }
                }
                // 用户 2026-11-04：把竖屏「沉浸歌词」行尾那枚浅白 R 角暂停钮原样搬到这里，
                // 落在歌名/歌手右侧（原版 Halcyon 此处没有按钮）。
                // 同日追加：钮内动画换成 HALCYON 竖屏页同款 —— FlClash 弹性按压 +
                // 三角⇄双竖条 easeOutBack 形变（与 HalcyonPlayerPage.PlainPlayButton 同一套源码）。
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center
                ) {
                    FlClashElasticPress(modifier = Modifier.fillMaxSize(), onClick = { vm.toggle() }) {
                        FlClashPlayPauseGlyph(
                            isPlaying = state.isPlaying,
                            color = Color.White,
                            contentDescription = if (state.isPlaying) "暂停" else "播放",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

/* ========================= 5. 经典分栏 ========================= */

@Composable
private fun ClassicSplitContent(state: PlayerState, vm: PlayerViewModel) {
    val compact = LocalConfiguration.current.screenHeightDp < 400
    val lyricLines = rememberLyricLines(state.songId, state.title, state.artist, state.durationMs)
    Box(Modifier.fillMaxSize().clipToBounds()) {
        Row(Modifier.fillMaxSize()) {
            // 左 45%：封面铺满裁切，右缘融进背景（照搬 ClassicSplitLandscapePlayer 的 DstIn 融合）
            Box(
                Modifier
                    .weight(0.45f)
                    .fillMaxHeight()
                    
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.horizontalGradient(
                                0f to Color.White,
                                0.72f to Color.White,
                                0.90f to Color.White.copy(alpha = 0.55f),
                                1f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
            ) {
                CoverImage(
                    path = state.artworkPath,
                    modifier = Modifier.fillMaxSize(),
                    corner = 0.dp,
                    placeholderVariant = coverPlaceholderVariant(0),
                    noteSize = 44.dp
                )
            }
            Column(
                Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .windowInsetsPadding(previewScaledInsets(WindowInsets.safeDrawing))
                    .padding(start = 12.dp, end = 18.dp, top = 20.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    // 用户 2026-10-31：原版 basicMarquee 两端是硬切分割线 —— 换成播放页同款
                    // 左右淡化带走马灯（FadeMarqueeText）。
                    Column(Modifier.weight(1f)) {
                        // 2026-11-07（丙3 任务1）：切歌时两行文字淡出→换内容→淡入。
                        FadeThroughSongMeta(key = state.songId, title = state.title, artist = state.artist) { alphaModifier, shownTitle, shownArtist ->
                            FadeMarqueeText(
                                text = shownTitle,
                                color = Color.White,
                                fontSize = if (compact) 20.sp else 24.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth().then(alphaModifier)
                            )
                            FadeMarqueeText(
                                text = shownArtist,
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 13.sp,
                                modifier = Modifier.fillMaxWidth().then(alphaModifier)
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(19.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 14.dp)
                    ) {
                        LandscapeSkipGlyph(true, Color.White, 22.dp, Modifier.size(34.dp)) { vm.previous() }
                        LandscapePlayPauseGlyph(state.isPlaying, Color.White, Modifier.size(38.dp)) { vm.toggle() }
                        LandscapeSkipGlyph(false, Color.White, 22.dp, Modifier.size(34.dp)) { vm.next() }
                    }
                }
                Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
                    LandscapeLyrics(
                        lines = lyricLines,
                        positionMs = state.positionMs,
                        isPlaying = state.isPlaying,
                        onSeek = vm::seekTo,
                        modifier = Modifier.fillMaxSize(),
                        focusOffsetRatio = 0.18f,
                        onToggle = vm::toggle
                    )
                }
            }
        }
    }
}

/* ========================= 6. 封面时钟（按用户截图重做） ========================= */

@Composable
private fun CoverClockContent(state: PlayerState, vm: PlayerViewModel) {
    val ticking = LocalStylePreviewPlayback.current?.playing != false && LocalStylePreviewActive.current
    val now by produceState(System.currentTimeMillis(), ticking) {
        if (!ticking) return@produceState
        while (true) {
            value = System.currentTimeMillis()
            delay(1000L - value % 1000L)
        }
    }
    val time = remember(now) {
        val c = java.util.Calendar.getInstance()
        String.format(
            java.util.Locale.US, "%02d:%02d:%02d",
            c.get(java.util.Calendar.HOUR_OF_DAY),
            c.get(java.util.Calendar.MINUTE),
            c.get(java.util.Calendar.SECOND)
        )
    }
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val clockStyle = TextStyle(fontSize = 120.sp, fontWeight = FontWeight.Bold)
        val fitted = remember(maxWidth, time) {
            val measured = measurer.measure(AnnotatedString(time), clockStyle, maxLines = 1, softWrap = false)
            val base = 120.sp
            if (measured.size.width <= 0) {
                base
            } else {
                val maxPx = with(density) { (maxWidth * 0.62f).toPx() }
                val scale = (maxPx / measured.size.width).coerceIn(0.35f, 1.4f)
                base * scale
            }
        }
        Text(
            text = time,
            color = Color.White,
            fontSize = fitted,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.align(Alignment.Center).offset(y = (-22).dp)
                
        )

        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(previewScaledInsets(WindowInsets.safeDrawing))
                .padding(start = 30.dp, end = 30.dp, top = 18.dp, bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 2026-11-08（用户）：左下簇底边对齐 —— 封面底边 ≡ 作者名底边。
            // 旧版 CenterVertically + 文字固定高度（22dp/17dp）会把作者名往下压出底
            // （作者名 1/3 字被裁）；这里整体底部对齐、封面 48dp、文字去掉固定高度，
            // 叠字上移 4dp（bottom padding 22→24），底边自然平齐且不裁字。
            Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))) {
                    CoverImage(
                        path = state.artworkPath,
                        modifier = Modifier.fillMaxSize(),
                        corner = 0.dp,
                        placeholderVariant = coverPlaceholderVariant(0),
                        noteSize = 24.dp
                    )
                }
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 16.dp)) {
                    // 2026-11-07（丙3 任务1）：切歌时两行文字淡出→换内容→淡入。
                    FadeThroughSongMeta(key = state.songId, title = state.title, artist = state.artist) { alphaModifier, shownTitle, shownArtist ->
                        FadeMarqueeText(
                            text = shownTitle,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.fillMaxWidth().then(alphaModifier)
                        )
                        Spacer(Modifier.height(4.dp))
                        FadeMarqueeText(
                            text = shownArtist,
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 11.sp,
                            modifier = Modifier.fillMaxWidth().then(alphaModifier)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                LandscapeSkipGlyph(true, Color.White, 25.dp, Modifier.size(36.dp)) { vm.previousTrack() }
                LandscapePlayPauseGlyph(state.isPlaying, Color.White, Modifier.size(42.dp)) { vm.toggle() }
                LandscapeSkipGlyph(false, Color.White, 25.dp, Modifier.size(36.dp)) { vm.next() }
            }
        }
    }
}

@Composable
private fun ClockTwoToneBackground(artworkPath: String?, defaultCoverVariant: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val previewReady = LocalStylePreviewBackgroundReady.current
    val fallback = defaultCoverGradient(defaultCoverVariant)
    val fallbackEdge = fallback.firstOrNull() ?: Color(0xFF3A2F4C)
    val fallbackCenter = fallback.lastOrNull() ?: Color(0xFF6A4E8A)
    val extracted by produceState<Pair<Color, Color>?>(null, artworkPath, fallbackEdge, fallbackCenter) {
        value = extractTwoDominantColors(context, artworkPath) ?: (fallbackEdge to fallbackCenter)
    }
    val edge: Color
    val center: Color
    if (previewReady != null) {
        val resolved = extracted ?: return
        edge = animateColorAsState(resolved.first, tween(600), label = "previewClockEdge").value
        center = animateColorAsState(resolved.second, tween(600), label = "previewClockCenter").value
        androidx.compose.runtime.SideEffect { previewReady() }
    } else {
        // Keep the live player's colour transition when the song changes.
        edge = animateColorAsState(extracted?.first ?: fallbackEdge, tween(600), label = "clockEdge").value
        center = animateColorAsState(extracted?.second ?: fallbackCenter, tween(600), label = "clockCenter").value
    }
    Box(
        modifier.drawBehind {
            // 两端一色、中间一色的横向渐变
            drawRect(
                Brush.horizontalGradient(
                    0f to edge,
                    0.42f to center,
                    0.58f to center,
                    1f to edge
                )
            )
            // 中心柔光 + 底部轻压暗，柔化过渡（“加点模糊”的观感）
            drawRect(
                Brush.radialGradient(
                    colors = listOf(center.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.55f),
                    radius = size.height * 1.05f
                )
            )
            drawRect(
                Brush.verticalGradient(
                    0.62f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.22f)
                )
            )
        }
    )
}

/** 从封面位图统计占幅最多的两种颜色（4×4×4 RGB 量化桶取平均色；两种太接近时取次近的）。 */
private suspend fun extractTwoDominantColors(context: Context, path: String?): Pair<Color, Color>? =
    withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        val source = runCatching { CoverBitmapCache.load(context, path)?.asAndroidBitmap() }.getOrNull()
            ?: return@withContext null
        if (source.isRecycled) return@withContext null
        val small = runCatching { Bitmap.createScaledBitmap(source, 32, 32, true) }.getOrNull()
            ?: return@withContext null
        data class Bin(var count: Int = 0, var r: Long = 0, var g: Long = 0, var b: Long = 0)
        val bins = HashMap<Int, Bin>(128)
        for (y in 0 until small.height) {
            for (x in 0 until small.width) {
                val p = small.getPixel(x, y)
                if ((p ushr 24) and 0xFF < 32) continue
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                val key = ((r shr 6) shl 4) or ((g shr 6) shl 2) or (b shr 6)
                val bin = bins.getOrPut(key) { Bin() }
                bin.count++
                bin.r += r.toLong()
                bin.g += g.toLong()
                bin.b += b.toLong()
            }
        }
        val ranked = bins.values.sortedByDescending { it.count }.take(4)
            .map { bin ->
                Color(
                    red = (bin.r / bin.count) / 255f,
                    green = (bin.g / bin.count) / 255f,
                    blue = (bin.b / bin.count) / 255f
                )
            }
        if (ranked.isEmpty()) return@withContext null
        val first = ranked.first()
        fun distance(a: Color, c: Color): Float =
            sqrt((a.red - c.red) * (a.red - c.red) + (a.green - c.green) * (a.green - c.green) + (a.blue - c.blue) * (a.blue - c.blue))
        val second = ranked.firstOrNull { distance(first, it) > 0.16f } ?: ranked[0]
        first to second
    }

/* ========================= 共用件 ========================= */

/** 电量（照搬 Halcyon 的 ACTION_BATTERY_CHANGED 接收器；图标自绘，不依赖参考工程资源）。 */
internal data class ClockBattery(val percent: Int, val charging: Boolean)
internal val LocalLandscapePreviewBattery = compositionLocalOf<ClockBattery?> { null }

@Composable
private fun LandscapeBatteryIndicator(visible: Boolean, previewOnly: Boolean, modifier: Modifier = Modifier) {
    val reading = (if (previewOnly) LocalLandscapePreviewBattery.current else rememberClockBattery().value) ?: return
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(220)), exit = fadeOut(tween(180))
    ) {
        val tint = Color.White.copy(alpha = 0.60f)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            BatteryGlyph(reading.percent / 100f, reading.charging, tint, Modifier.size(18.dp, 10.dp))
            Text("${reading.percent}%", color = tint, fontSize = 10.sp)
        }
    }
}

@Composable
internal fun rememberClockBattery(): State<ClockBattery?> {
    val battery = remember { mutableStateOf<ClockBattery?>(null) }
    val context = LocalContext.current
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
                val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                battery.value = if (level >= 0 && scale > 0) ClockBattery(
                    (level * 100 / scale).coerceIn(0, 100),
                    status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                ) else null
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return battery
}

/** 自绘电池：外框 + 电量填充 + 充电闪电。 */
@Composable
private fun BatteryGlyph(level: Float, charging: Boolean, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val body = Rect(0f, 0f, size.width * 0.88f, size.height)
        val corner = CornerRadius(size.height * 0.3f)
        // 外框
        drawRoundRect(
            color = tint,
            topLeft = body.topLeft,
            size = body.size,
            cornerRadius = corner,
            style = Stroke(width = size.height * 0.12f)
        )
        // 正极头
        drawRoundRect(
            color = tint,
            topLeft = Offset(body.right + size.width * 0.02f, size.height * 0.28f),
            size = Size(size.width * 0.10f, size.height * 0.44f),
            cornerRadius = CornerRadius(size.width * 0.05f)
        )
        // 电量填充
        val fillWidth = (body.width - size.height * 0.28f) * level.coerceIn(0f, 1f)
        if (fillWidth > 0f) {
            drawRoundRect(
                color = tint,
                topLeft = Offset(body.left + size.height * 0.14f, body.top + size.height * 0.14f),
                size = Size(fillWidth, body.height - size.height * 0.28f),
                cornerRadius = CornerRadius(size.height * 0.16f)
            )
        }
        if (charging) {
            val cx = body.center.x
            val cy = body.center.y
            val w = body.width * 0.30f
            val h = body.height * 0.72f
            val bolt = Path().apply {
                moveTo(cx + w * 0.15f, cy - h * 0.5f)
                lineTo(cx - w * 0.5f, cy + h * 0.08f)
                lineTo(cx - w * 0.02f, cy + h * 0.08f)
                lineTo(cx - w * 0.15f, cy + h * 0.5f)
                lineTo(cx + w * 0.5f, cy - h * 0.10f)
                lineTo(cx + w * 0.02f, cy - h * 0.10f)
                close()
            }
            drawPath(bolt, Color.Black.copy(alpha = 0.85f), style = Fill)
        }
    }
}

/** 上一首 / 下一首实心图标（previous：杆+左三角；next：右三角+杆），对照用户截图。 */
@Composable
private fun LandscapeSkipGlyph(
    previous: Boolean,
    tint: Color,
    glyphHeight: Dp,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawMatchedSkipGlyph(previous, glyphHeight, tint)
        }
    }
}

/**
 * 横屏三档共用的播放/暂停：外形与动画直接照搬 FlClash（三角 ⇄ 两根竖线），
 * 尺寸仍由各调用点传入（自适应 31dp / 经典分栏 38dp / 封面时钟 42dp）。
 */
@Composable
private fun LandscapePlayPauseGlyph(isPlaying: Boolean, tint: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FlClashElasticPress(modifier = modifier, onClick = onClick) {
        FlClashPlayPauseGlyph(
            isPlaying = isPlaying,
            color = tint,
            contentDescription = if (isPlaying) "暂停" else "播放",
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * 播放页同款「左右淡化带走马灯」：不溢出时就是普通文本；溢出时先停 [holdMs] 再向左循环，
 * 两端用 DstIn 淡化带收边（照搬 RadioCard.RadioSongTitle 的机制，替代 Halcyon 的
 * basicMarquee 硬切边 —— 用户 2026-10-31 指定）。
 */
@Composable
internal fun FadeMarqueeText(
    text: String,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    fontWeight: FontWeight? = null,
    modifier: Modifier = Modifier,
    holdMs: Long = 2000L
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val fontFamily = com.pocket.tune.ui.theme.LocalAppFontFamily.current
    val style = TextStyle(fontSize = fontSize, fontWeight = fontWeight ?: FontWeight.Normal, fontFamily = fontFamily)
    val textSize = remember(text, style, measurer) {
        measurer.measure(AnnotatedString(text), style, maxLines = 1, softWrap = false).size
    }
    val textWidthPx = textSize.width.toFloat()
    val inInactivePreview = LocalStylePreviewScale.current != null && !LocalStylePreviewActive.current
    BoxWithConstraints(modifier) {
        val maxWidthPx = with(density) { maxWidth.toPx() }
        if (text.isBlank() || textWidthPx <= maxWidthPx + 1f || inInactivePreview) {
            Text(
                text = text,
                color = color,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = fontFamily,
                maxLines = 1,
                softWrap = false,
                overflow = if (inInactivePreview) TextOverflow.Ellipsis else TextOverflow.Clip
            )
        } else {
            val gapPx = with(density) { 28.dp.toPx() }
            val travelPx = textWidthPx + gapPx
            val speedPx = with(density) { 26.dp.toPx() }
            val durationMs = ((travelPx / speedPx) * 1000f).roundToInt().coerceIn(4000, 24000)
            val totalMs = durationMs + holdMs.toInt()
            val clock = LocalStylePreviewPlayback.current?.position
            val offsetPx by if (clock != null) remember(clock, travelPx, durationMs, holdMs) {
                androidx.compose.runtime.derivedStateOf {
                    val ms = (clock.longValue % totalMs - holdMs).coerceAtLeast(0L)
                    -travelPx * (ms.toFloat() / durationMs)
                }
            } else {
                val transition = rememberInfiniteTransition(label = "landscapeFadeMarquee")
                transition.animateFloat(
                    initialValue = 0f,
                    targetValue = -travelPx,
                    // InfiniteTransition 只吃 InfiniteRepeatableSpec：先停 holdMs 再线性跑完一轮，
                    // 到点瞬间回 0（两份文本首尾相接，回跳帧看不出跳变）—— 与 RadioSongTitle 同款
                    animationSpec = infiniteRepeatable<Float>(
                        animation = keyframes {
                            durationMillis = totalMs
                            0f at 0
                            0f at holdMs.toInt()
                            -travelPx at totalMs using LinearEasing
                        },
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "landscapeFadeMarqueeOffset"
                )
            }
            Box(
                Modifier
                    // A marquee is one text line, not the whole remaining screen height.
                    // Filling height here pushes the MV cover and the split player's
                    // artist/lyric area out of their intended positions for long titles.
                    .fillMaxWidth()
                    .height(with(density) { textSize.height.toDp() })
                    .edgeBlur(horizontal = true, extent = 16.dp)
                    .clipToBounds()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val w = size.width
                        val f = (16.dp.toPx() / w).coerceIn(0.02f, 0.3f)
                        drawRect(
                            Brush.horizontalGradient(
                                0f to Color.Transparent,
                                f to Color.Black,
                                (1f - f) to Color.Black,
                                1f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
            ) {
                // 两份文本首尾相接（自定义 Layout 无约束测量，避免第二份被挤成 0 宽）
                Layout(
                    modifier = Modifier.offset { IntOffset(offsetPx.roundToInt(), 0) },
                    content = {
                        Text(text, color = color, fontSize = fontSize, fontWeight = fontWeight, fontFamily = fontFamily, maxLines = 1, softWrap = false)
                        Spacer(Modifier.width(28.dp))
                        Text(text, color = color, fontSize = fontSize, fontWeight = fontWeight, fontFamily = fontFamily, maxLines = 1, softWrap = false)
                    }
                ) { measurables, constraints ->
                    val placeables = measurables.map { it.measure(Constraints()) }
                    val rowHeight = placeables.maxOfOrNull { it.height } ?: 0
                    layout(constraints.maxWidth, rowHeight) {
                        var x = 0
                        placeables.forEach { placeable ->
                            placeable.placeRelative(x, 0)
                            x += placeable.width
                        }
                    }
                }
            }
        }
    }
}

private fun formatLandscapeTime(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(java.util.Locale.US, totalSeconds / 60L, totalSeconds % 60L)
}
