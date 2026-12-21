package com.pocket.tune.ui.player.styles

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.zIndex
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import kotlin.math.roundToInt
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.hakim.liquify.backdrops.rememberCombinedBackdrop
import com.hakim.liquify.Backdrop
import com.pocket.tune.R
import com.pocket.tune.data.repo.AppAppearanceSettings
import com.pocket.tune.player.PlayerState
import com.pocket.tune.ui.components.CoverImage
import com.pocket.tune.ui.components.rememberCoverAccentColor
import com.pocket.tune.ui.player.FlClashElasticPress
import com.pocket.tune.ui.player.FlClashPlayPauseGlyph
import com.pocket.tune.ui.player.PlayerSkipButton
import com.pocket.tune.ui.player.PlaylistSheet
import com.pocket.tune.ui.player.rememberLyricLines
import com.pocket.tune.ui.player.previewScaledInsets
import com.pocket.tune.ui.player.rememberOrderedQueue

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun AppleMusicPlayerPage(
    state: PlayerState,
    appearance: AppAppearanceSettings,
    defaultCoverVariant: Int,
    backgroundProgress: Float,
    contentAlpha: Float,
    transitionProgress: Float,
    playlistName: String?,
    queueTitle: String?,
    onClose: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onScrubStart: () -> Unit,
    onScrubEnd: () -> Unit,
    onCycleMode: () -> Unit,
    onPlaySong: (Long) -> Unit,
    backgroundBackdrop: com.hakim.liquify.backdrops.LayerBackdrop? = null,
    backgroundPaused: Boolean = false
) {
    val localBackdrop = rememberLayerBackdrop()
    val coverBackdrop = rememberLayerBackdrop()
    val pageBackdrop = rememberCombinedBackdrop(localBackdrop, coverBackdrop)
    val contentColor = stylePageContentColor()
    val accent = rememberCoverAccentColor(state.artworkPath, MaterialTheme.colorScheme.primaryContainer)
    val lyrics = rememberLyricLines(state.songId, state.title, state.artist, state.durationMs)
    var uiState by remember { mutableStateOf(AppleMusicUiState()) }
    val showLyrics = uiState.showLyrics
    val controlsVisible = uiState.controlsVisible
    var showPlaylist by remember { mutableStateOf(false) }
    var showLyricSettings by remember { mutableStateOf(false) }


    // 用户 2026-11-05：抽屉打开时「背后缩到 0.92 + 圆角」的特效整段取消，背后保持不动。
    // 它同时也是闪退根因：cornerRadius 是 spring 动画，关闭抽屉时回弹会插值出负 Dp
    // （崩溃日志 -0.3715632dp），RoundedCornerShape 不接受负值，在 graphicsLayer 提交
    // 圆角轮廓时抛 IllegalArgumentException: Corner size in Px can't be negative。
    // 因此不再把 scale / shape 写进背景层的 graphicsLayer。

    val lyricOptions = rememberAppleLyricOptions()
    fun enterLyrics() { uiState = uiState.enterLyrics() }
    fun leaveLyrics() { uiState = uiState.leaveLyrics() }
    fun toggleControls() { uiState = uiState.toggleControls() }
    fun revealControls() { uiState = uiState.revealControls() }
    val density = LocalDensity.current
    var rootPosition by remember { mutableStateOf(Offset.Zero) }
    var targetCoverBounds by remember { mutableStateOf<Rect?>(null) }
    var coverReady by remember { mutableStateOf(false) }
    val animatedCoverBounds = remember { Animatable(Rect.Zero, Rect.VectorConverter) }
    LaunchedEffect(targetCoverBounds) {
        val target = targetCoverBounds ?: return@LaunchedEffect
        if (!coverReady) {
            animatedCoverBounds.snapTo(target)
            coverReady = true
        } else {
            animatedCoverBounds.animateTo(target, tween(450, easing = FastOutSlowInEasing))
        }
    }
    val coverAnchor = Modifier.onGloballyPositioned { coordinates ->
        val position = coordinates.positionInRoot() - rootPosition
        val next = Rect(position.x, position.y, position.x + coordinates.size.width, position.y + coordinates.size.height)
        if (next.width > 0f && next.height > 0f && targetCoverBounds != next) targetCoverBounds = next
    }

    val coverFeather = animateFloatAsState(if (showLyrics) 0f else 1f, tween(450), label = "coverFeather")
    val coverCorner = animateDpAsState(
        targetValue = if (showLyrics) 12.dp else 0.dp,
        animationSpec = if (showLyrics) tween(130, easing = androidx.compose.animation.core.FastOutLinearInEasing)
                        else tween(200, easing = androidx.compose.animation.core.LinearOutSlowInEasing),
        label = "coverCorner"
    )
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { rootPosition = it.positionInRoot() }
        .pointerInput(showLyrics, controlsVisible, contentAlpha) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                val start = down.position
                var moved = false
                var consumed = false
                do {
                    val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final)
                    event.changes.forEach {
                        if ((it.position - start).getDistance() > viewConfiguration.touchSlop) moved = true
                        if (it.isConsumed) consumed = true
                    }
                } while (event.changes.any { it.pressed })
                if (showLyrics && !moved && !consumed && contentAlpha > 0.99f) toggleControls()
            }
        }) {
        val coverHeight = minOf(maxWidth, maxHeight * 0.55f)

        Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(
                    localBackdrop,
                    captureEnabled = { !backgroundPaused },
                    reuseRecordedLayer = true
                )
        ) {
            StylePageBackground(
                artworkPath = state.artworkPath,
                hasQueue = state.hasQueue,
                defaultCoverVariant = defaultCoverVariant,
                appearance = appearance,
                isPlaying = state.isPlaying,
                positionMs = state.positionMs,
                backgroundAlpha = backgroundProgress,
                paused = backgroundPaused,
                modifier = Modifier.fillMaxSize()
            )
        }
        // Capture the moving cover separately so the toolbar still refracts it,
        // while the visible cover is drawn over the lyrics during both transitions.
        Box(
            Modifier
                .fillMaxSize()
                .zIndex(2f)
                .layerBackdrop(coverBackdrop, captureEnabled = { contentAlpha > 0.001f && !backgroundPaused })
        ) {
        if (coverReady && contentAlpha > 0.001f) {
            val coverBasePx = with(density) { coverHeight.toPx().coerceAtLeast(1f) }
            CoverImage(
                path = state.artworkPath,
                contentDescription = if (showLyrics) "回到封面" else state.title,
                corner = 0.dp,
                placeholderVariant = defaultCoverVariant,
                noteSize = 44.dp,
                modifier = Modifier
                    .size(coverHeight)
                    .graphicsLayer {
                        val bounds = animatedCoverBounds.value
                        val sx = (bounds.width / coverBasePx).coerceAtLeast(0.001f)
                        val sy = (bounds.height / coverBasePx).coerceAtLeast(0.001f)
                        translationX = bounds.left
                        translationY = bounds.top
                        scaleX = sx
                        scaleY = sy
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(coverCorner.value / sx)
                        clip = true
                        alpha = contentAlpha
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .clickable(
                        // 用户 2026-11-04：进入歌词页的触发区不再只有控件区那枚歌词键，
                        // 点封面同样能进（封面在 zIndex 2 单独一层，只有它自己的矩形吃点击，
                        // 底下的流光背景仍然不触发）；歌词页里点封面照旧退出。
                        enabled = true,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { if (showLyrics) leaveLyrics() else enterLyrics() }
                    )
                    .drawWithContent {
                        drawContent()
                        val f = coverFeather.value
                        drawRect(
                            // 淡化带长度对齐 Halcyon 原版：0.70 起渐隐、1.00 归零；
                            // f（封面↔歌词过渡）只调节尾部衰减幅度。2026-11-05 用户要求缩短。
                            brush = Brush.verticalGradient(
                                0.00f to Color.White,
                                0.70f to Color.White,
                                0.80f to Color.White.copy(alpha = 1f - 0.18f * f),
                                0.88f to Color.White.copy(alpha = 1f - 0.55f * f),
                                0.94f to Color.White.copy(alpha = 1f - 0.85f * f),
                                1.00f to Color.White.copy(alpha = 1f - f)
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }

            )
        }

        }

        AnimatedVisibility(visible = !showLyrics, modifier = Modifier.align(Alignment.TopCenter).zIndex(3f).windowInsetsPadding(previewScaledInsets(WindowInsets.statusBarsIgnoringVisibility)).graphicsLayer { alpha = contentAlpha }, enter = fadeIn(tween(300)), exit = fadeOut(tween(260))) {
            StylePageTopBar(
                backdrop = pageBackdrop,
                caption = queueCaption(playlistName, queueTitle),
                contentColor = contentColor,
                transitionProgress = transitionProgress,
                onCollapse = onClose,
                isPlaying = state.isPlaying
            )
            }


        // Immersive cover starts at the screen edge, underneath the floating toolbar.
        if (!showLyrics) {
            Box(Modifier.fillMaxWidth().height(coverHeight).then(coverAnchor))
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .zIndex(1f)
                .graphicsLayer { alpha = contentAlpha }
                .windowInsetsPadding(previewScaledInsets(WindowInsets.statusBarsIgnoringVisibility))
                .windowInsetsPadding(previewScaledInsets(WindowInsets.navigationBars))
        ) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                this@Column.AnimatedVisibility(
                    visible = !showLyrics,
                    modifier = Modifier.fillMaxSize(),
                    enter = fadeIn(tween(300)),
                    exit = fadeOut(tween(300))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Bottom
                    ) {
                        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 28.dp)) {
                            StyleMetaText(
                                title = state.title,
                                artist = state.artist,
                                viewport = maxWidth,
                                contentColor = contentColor,
                                titleFontSize = 25,
                                artistFontSize = 18,
                                artistAlpha = 0.64f,
                                align = Alignment.CenterStart,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                this@Column.AnimatedVisibility(
                    visible = showLyrics,
                    modifier = Modifier.fillMaxSize(),
                    enter = fadeIn(tween(360, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(300))
                ) {
                    Column(Modifier.fillMaxSize()) {
                        // Keep the header mounted through the fade, but only the active
                        // cover anchor is allowed to update the moving cover's destination.
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
                        ) {
                            Box(Modifier.size(56.dp).then(if (showLyrics) coverAnchor else Modifier))
                            Spacer(Modifier.width(14.dp))
                            BoxWithConstraints(Modifier.weight(1f)) {
                                StyleMetaText(
                                    title = state.title,
                                    artist = state.artist,
                                    viewport = maxWidth,
                                    contentColor = contentColor,
                                    titleFontSize = 18,
                                    artistFontSize = 13,
                                    artistAlpha = 0.60f,
                                    align = Alignment.CenterStart,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Box(
                                Modifier.size(44.dp).clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { showLyricSettings = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "歌词显示设置", tint = contentColor)
                            }
                        }
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp)) {
                            // Keep the lyric anchor stable as the transport panel slides.
                            var anchoredFocus by remember { mutableStateOf<Dp?>(null) }
                            LaunchedEffect(maxHeight) {
                                if (anchoredFocus == null && maxHeight > 0.dp) anchoredFocus = maxHeight * 0.22f
                            }
                            AppleMusicLyricsBody(
                                state = state, lyrics = lyrics, contentColor = contentColor,
                                onSeek = onSeek, onToggle = onToggle, options = lyricOptions,
                                focusOffset = anchoredFocus
                            )
                        }
                    }
                }
            }
            // One shared panel avoids recreating the seek bar and transport icons on mode changes.
            // If it was hidden, returning via the artwork reveals it from below as well.
            AnimatedVisibility(
                visible = !showLyrics || controlsVisible,
                enter = fadeIn(tween(260)) +
                    slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it } +
                    expandVertically(tween(300, easing = FastOutSlowInEasing), expandFrom = Alignment.Bottom),
                exit = fadeOut(tween(220)) +
                    slideOutVertically(tween(300, easing = FastOutSlowInEasing)) { it } +
                    shrinkVertically(tween(300, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Bottom)
            ) {
                AppleControlsSection(
                    showLyrics = showLyrics,
                    state = state,
                    accent = accent,
                    pageBackdrop = pageBackdrop,
                    contentColor = contentColor,
                    onSeek = onSeek,
                    onScrubStart = onScrubStart,
                    onScrubEnd = onScrubEnd,
                    onPrevious = onPrevious,
                    onToggle = onToggle,
                    onNext = onNext,
                    onToggleLyrics = { if (showLyrics) leaveLyrics() else enterLyrics() },
                    onOpenPlaylist = { showPlaylist = true }
                )
            }

            // 用户 2026-11-05：抽屉打开时这里原来塞了一个 fillMaxSize 的压暗 Box，
            // 它作为 Column 里的非 weight 子项会占满屏高，把 weight(1f) 的歌词区挤成 0，
            // 进度条与传输控件被挤出屏幕。抽屉自身是独立窗口，本页不再画压暗层。
        }



        if (showLyricSettings) {
            AppleLyricSettingsSheet(lyricOptions, onDismiss = { showLyricSettings = false; revealControls() })
        }
        if (showPlaylist) {
            PlaylistSheet(
                queue = rememberOrderedQueue(state.queueCovers, state.mode),
                currentSongId = state.songId ?: -1L,
                mode = state.mode,
                onCycleMode = onCycleMode,
                onPick = { songId ->
                    showPlaylist = false
                    onPlaySong(songId)
                },
                onDismiss = { showPlaylist = false }
            )
        }
    }
}
}

@Composable
private fun AppleControlsSection(
    showLyrics: Boolean,
    state: PlayerState,
    accent: Color,
    pageBackdrop: Backdrop,
    contentColor: Color,
    onSeek: (Long) -> Unit,
    onScrubStart: () -> Unit,
    onScrubEnd: () -> Unit,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onToggleLyrics: () -> Unit,
    onOpenPlaylist: () -> Unit
) {
    val topSpacing by animateDpAsState(
        if (showLyrics) 4.dp else 18.dp,
        tween(360, easing = FastOutSlowInEasing),
        label = "appleControlsTopSpacing"
    )
    Column {
        Spacer(Modifier.height(topSpacing))
        PlayerProgressRow(
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            accent = accent,
            backdrop = pageBackdrop,
            onSeek = onSeek,
            onScrubStart = onScrubStart,
            onScrubEnd = onScrubEnd,
            contentColor = contentColor,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            songKey = state.songId ?: 0L
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerSkipButton(
                previous = true,
                tint = contentColor,
                iconSize = 30.dp,
                glyphHeight = 23.dp,
                modifier = Modifier.size(52.dp),
                onClick = onPrevious
            )
            ApplePlayPauseButton(
                isPlaying = state.isPlaying,
                onClick = onToggle,
                modifier = Modifier.size(68.dp),
                iconSize = 36.dp,
                contentColor = contentColor
            )
            PlayerSkipButton(
                previous = false,
                tint = contentColor,
                iconSize = 30.dp,
                glyphHeight = 23.dp,
                modifier = Modifier.size(52.dp),
                onClick = onNext
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .padding(top = 2.dp, bottom = 10.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlainAppleIconButton(
                iconRes = if (showLyrics) R.drawable.ic_nowplaying_lyricson else R.drawable.ic_nowplaying_lyrics,
                contentDescription = "歌词",
                onClick = onToggleLyrics,
                modifier = Modifier.size(48.dp),
                iconSize = 24.dp,
                contentColor = contentColor,
                iconAlpha = if (showLyrics) 0.98f else 0.72f
            )
            PlainAppleIconButton(
                iconRes = R.drawable.ic_nowplaying_queue,
                contentDescription = "播放列表",
                onClick = onOpenPlaylist,
                modifier = Modifier.size(48.dp),
                iconSize = 24.dp,
                contentColor = contentColor,
                iconAlpha = 0.90f
            )
        }
    }
}

/** 播放/暂停：外形与动画照搬 FlClash（三角 ⇄ 两根竖线），尺寸沿用原来的 68dp 钮 / 36dp 图标。 */
@Composable
private fun ApplePlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    iconSize: Dp,
    contentColor: Color
) {
    FlClashElasticPress(modifier = modifier, onClick = onClick) {
        FlClashPlayPauseGlyph(
            isPlaying = isPlaying,
            color = contentColor.copy(alpha = 0.96f),
            contentDescription = if (isPlaying) "暂停" else "播放",
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun PlainAppleIconButton(
    iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp,
    contentColor: Color,
    iconAlpha: Float = 1f
) {
    Box(
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = contentColor.copy(alpha = iconAlpha),
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun AppleMusicLyricsBody(
    state: PlayerState,
    lyrics: List<com.pocket.tune.auth.LyricLine>,
    contentColor: Color,
    onSeek: (Long) -> Unit,
    onToggle: () -> Unit,
    options: AppleLyricOptions,
    focusOffset: Dp? = null
) {
    if (lyrics.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.material3.Text(
                text = "暂无歌词",
                color = contentColor.copy(alpha = 0.5f),
                fontSize = 15.sp
            )
        }
        return
    }
    AppleMusicLyricsView(
        lines = lyrics,
        currentIndex = lyricIndexAt(lyrics, state.positionMs),
        positionMs = state.positionMs,
        isPlaying = state.isPlaying,
        isPaused = !state.isPlaying,
        focusOffsetRatio = 0.22f,
        focusOffset = focusOffset,
        onLineClick = { line -> onSeek(line.startTimeMs) },
        onLineDoubleClick = onToggle,
        activeColor = contentColor,
        inactiveColor = contentColor.copy(alpha = 0.38f),
        translationColor = contentColor.copy(alpha = 0.60f),
        primaryTextSize = options.primarySize,
        secondaryTextSize = options.translationSize,
        showTranslation = options.showTranslation,
        wordLiftEnabled = options.wordLift,
        modifier = Modifier.fillMaxSize()
    )
}
