package com.pocket.tune.ui.player.styles

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawWithContent
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.pocket.tune.data.repo.AppAppearanceSettings
import com.pocket.tune.player.PlayerState
import com.pocket.tune.ui.components.CoverImage
import com.pocket.tune.ui.player.FlClashElasticPress
import com.pocket.tune.ui.player.FlClashPlayPauseGlyph
import com.pocket.tune.ui.player.PlaylistSheet
import com.pocket.tune.ui.player.rememberLyricLines
import com.pocket.tune.ui.player.previewScaledInsets
import com.pocket.tune.ui.player.rememberOrderedQueue

/**
 * 沉浸歌词播放页 —— 从参考项目 Halcyon（Apache-2.0）的
 * `PLAYER_PAGE_STYLE_IMMERSIVE_LYRICS` 页移植，并按用户 2026-10-31 的要求做了删改：
 *
 * 已删除（用户明确不要）：
 *  · 歌名右侧的收藏爱心 / 评论 / 三个点 三枚按钮。
 *
 * 保留并改造：
 *  · 暂停按钮往右移到行尾（原先「三个点」所在的位置）；2026-11-04 起钮内动画为
 *    HALCYON 竖屏页同款 FlClash 弹性按压形变（用户要求照搬）；
 *  · 歌词双击暂停/播放仅 HalcyonPlayerPage 移除，本页保持原样（用户未点名本页）。
 *  · 歌名/歌手走马灯 = 经典页 ScrollingNameLine（两端 16dp 淡化带）；
 *  · 顶部保留 PocketTune 统一顶栏（收起 + 队列名 + 样式三点）—— Halcyon 原版无顶栏，
 *    但PocketTune 里用户必须能从本页收起播放器/换样式，否则就是死胡同；
 *  · 封面区/歌词区支持左右滑切歌（原版 immersivePageArtworkSwipeModifier 的等价实现）。
 * 横屏样式由另一个 AI 负责，本页只做竖屏。
 */
@Composable
internal fun ImmersiveLyricsPage(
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
    val pageBackdrop = localBackdrop
    val contentColor = stylePageContentColor()
    val lyrics = rememberLyricLines(state.songId, state.title, state.artist, state.durationMs)
    var showPlaylist by remember { mutableStateOf(false) }

    // 左右滑切歌：累计位移过阈值即触发一次（松手或拖动中结算，防连跳）
    val swipeThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    var dragAccumulated by remember { mutableStateOf(0f) }
    val horizontalSwipe = Modifier.pointerInput(Unit) {
        detectHorizontalDragGestures(
            onDragStart = { dragAccumulated = 0f },
            onHorizontalDrag = { change, amount ->
                dragAccumulated += amount
                change.consume()
            },
            onDragEnd = {
                if (dragAccumulated <= -swipeThresholdPx) onNext()
                else if (dragAccumulated >= swipeThresholdPx) onPrevious()
                dragAccumulated = 0f
            }
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val coverHeight = minOf(maxWidth, maxHeight * 0.5f)
        val topInset = previewScaledInsets(WindowInsets.statusBars).asPaddingValues().calculateTopPadding()
        // ⚠️ 玻璃自采样红线：录制层只包背景，玻璃内容画在兄弟层（同 HalcyonPlayerPage 注释）。
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(
                    pageBackdrop,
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
            CoverImage(
                path = state.artworkPath,
                contentDescription = state.title,
                corner = 0.dp,
                placeholderVariant = defaultCoverVariant,
                noteSize = 44.dp,
                modifier = Modifier.fillMaxWidth().height(coverHeight)
                    .graphicsLayer {
                        alpha = contentAlpha
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            // 淡化带长度对齐 Halcyon 原版（PlayerCoverPage.kt 沉浸页封面）：
                            // 0.70 才开始渐隐，0.88 处 0.55，1.00 归零。2026-11-05 用户要求缩短。
                            brush = Brush.verticalGradient(
                                0.00f to Color.White,
                                0.70f to Color.White,
                                0.88f to Color.White.copy(alpha = 0.55f),
                                1.00f to Color.Transparent
                            ),
                            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
                        )
                    }
            )
        }

        if (contentAlpha > 0.001f) Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = contentAlpha }
                .windowInsetsPadding(previewScaledInsets(WindowInsets.statusBars))
                .windowInsetsPadding(previewScaledInsets(WindowInsets.navigationBars))
        ) {
            StylePageTopBar(
                backdrop = pageBackdrop,
                caption = queueCaption(playlistName, queueTitle),
                contentColor = contentColor,
                transitionProgress = transitionProgress,
                onCollapse = onClose,
                isPlaying = state.isPlaying
            )

            // 封面由背景层绘制，触摸区域仍支持左右切歌。
            Spacer(
                Modifier.fillMaxWidth()
                    .height((coverHeight - topInset - 52.dp).coerceAtLeast(0.dp))
                    .then(horizontalSwipe)
            )

            // ---- 歌名/歌手 + 行尾暂停钮（收藏/评论/三个点已删，暂停移到原「三个点」位置） ----
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)
            ) {
                BoxWithConstraints(Modifier.weight(1f)) {
                    StyleMetaText(
                        title = state.title,
                        artist = state.artist,
                        viewport = maxWidth,
                        contentColor = contentColor,
                        titleFontSize = 22,
                        artistFontSize = 15,
                        artistAlpha = 0.72f,
                        align = Alignment.CenterStart,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.width(16.dp))
                // 2026-11-04：钮内动画换成 HALCYON 竖屏页同款 —— FlClash 弹性按压 +
                // 三角⇄双竖条 easeOutBack 形变（与 HalcyonPlayerPage.PlainPlayButton 同一套源码）。
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(contentColor.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center
                ) {
                    FlClashElasticPress(modifier = Modifier.fillMaxSize(), onClick = onToggle) {
                        FlClashPlayPauseGlyph(
                            isPlaying = state.isPlaying,
                            color = contentColor,
                            contentDescription = if (state.isPlaying) "暂停" else "播放",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // ---- 歌词主体（左右滑切歌） ----
            Box(
                Modifier
                    .weight(1.1f)
                    .fillMaxWidth()
                    .then(horizontalSwipe)
                    .padding(horizontal = 24.dp)
            ) {
                if (lyrics.isEmpty()) {
                    Text(
                        text = "暂无歌词",
                        color = contentColor.copy(alpha = 0.5f),
                        fontSize = 15.sp,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    AppleMusicLyricsView(
                        lines = lyrics,
                        currentIndex = lyricIndexAt(lyrics, state.positionMs),
                        positionMs = state.positionMs,
                        isPlaying = state.isPlaying,
                        isPaused = !state.isPlaying,
                        focusOffsetRatio = 0.12f,
                        onLineClick = { line -> onSeek(line.startTimeMs) },
                        onLineDoubleClick = onToggle,
                        activeColor = contentColor,
                        inactiveColor = contentColor.copy(alpha = 0.38f),
                        translationColor = contentColor.copy(alpha = 0.60f),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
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

