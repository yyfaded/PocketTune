package com.pocket.tune.ui.player.styles

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.pocket.tune.R
import com.pocket.tune.auth.LyricLine
import com.pocket.tune.data.repo.AppAppearanceSettings
import com.pocket.tune.player.PlayerState
import com.pocket.tune.ui.components.CoverImage
import com.pocket.tune.ui.components.rememberCoverAccentColor
import com.pocket.tune.ui.player.FlClashElasticPress
import com.pocket.tune.ui.player.FlClashPlayPauseGlyph
import com.pocket.tune.ui.player.PlayerSkipButton
import com.pocket.tune.ui.player.GlassModeButton
import com.pocket.tune.ui.player.GlassPlayButton
import com.pocket.tune.ui.player.PlaylistSheet
import com.pocket.tune.ui.player.rememberLyricLines
import com.pocket.tune.ui.player.previewScaledInsets
import com.pocket.tune.ui.player.rememberOrderedQueue

/**
 * HALCYON 播放页（竖屏）—— 从参考项目 Halcyon（Apache-2.0）的
 * `PLAYER_PAGE_STYLE_HALCYON` 封面页移植，并按用户 2026-10-31 的要求做了删改：
 *
 * 已删除（用户明确不要）：
 *  · 歌名右侧的爱心（收藏）/ 评论 / 三个点 三枚按钮；
 *  · 进度行中间的音质徽章（极高 / MP3 / 无损……，长按挂的输出设备「扬声器」入口也随之消失）；
 *  · 底部的 4 个快捷捷径按钮（歌曲信息 / 分享 / 睡眠定时器 / 编辑标签）与更多按钮；
 *  · 「顺序播放」状态那枚双右箭头图标按钮（它就是播放模式按钮的顺序档，由本页
 *    第一格 PocketTune 自己的循环/单曲/随机玻璃模式钮取代）。
 *
 * 保留并改造：
 *  · 底部 5 个控件全部换成 PocketTune 的液态玻璃圆钮：
 *    [播放模式（我的）] [上一曲] [播放/暂停] [下一曲] [播放列表]；
 *  · 歌名/歌手走马灯 = 经典页 ScrollingNameLine（两端 16dp 淡化带）；
 *  · 进度行 = 经典页 LiquidSlider 同配方（按住暂停、松手回位继续）。
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun HalcyonPlayerPage(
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
    val accent = rememberCoverAccentColor(state.artworkPath, MaterialTheme.colorScheme.primaryContainer)
    val lyrics = rememberLyricLines(state.songId, state.title, state.artist, state.durationMs)
    var showPlaylist by remember { mutableStateOf(false) }


    // The home page remains composed underneath. Claim otherwise-unhandled taps here so
    // touching artwork or empty space cannot hit the home cover carousel behind the player.
    BoxWithConstraints(Modifier.fillMaxSize().clickable(
        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
        indication = null, onClick = {}
    )) {
        val coverHeight = maxWidth
        val density = androidx.compose.ui.platform.LocalDensity.current
        val statusInsets = previewScaledInsets(WindowInsets.statusBarsIgnoringVisibility)
        val topInset = with(density) { statusInsets.getTop(density).toDp() }

        // 用户 2026-11-05：抽屉打开时「背后缩到 0.92 + 圆角」的特效整段取消，背后保持不动。
        // 它同时也是闪退根因：cornerRadius 是 spring 动画，关闭抽屉回弹时会插值出负 Dp
        // （崩溃日志 -0.3715632dp），RoundedCornerShape 拒绝负值 → graphicsLayer 提交圆角
        // 轮廓时抛 IllegalArgumentException: Corner size in Px can't be negative。
        Box(Modifier.fillMaxSize()) {
            // ⚠️ 玻璃自采样红线（ProfileHubScreen 详情页卡死事故同款）：layerBackdrop 只能挂
            // 在**只装背景**的这层 Box 上，玻璃控件画在它的兄弟层 —— 若把录制层挂整页根 Box，
            // 玻璃会把画着它自己的图层当布景采样，同一帧既 record 又 draw → 进页即卡死/闪退。
            Box(
                Modifier
                    .fillMaxSize()
                    .layerBackdrop(
                        pageBackdrop,
                        captureEnabled = { !backgroundPaused },
                        reuseRecordedLayer = true
                    )
            ) {
                // 背景：与经典页同一份「封面模糊铺满 + 压暗」，流光档同样让位/补画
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
                // Halcyon 的沉浸封面：全屏宽方形封面下缘渐隐到同一张流光背景。
                CoverImage(
                    path = state.artworkPath,
                    contentDescription = state.title,
                    corner = 0.dp,
                    placeholderVariant = defaultCoverVariant,
                    noteSize = 44.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            alpha = contentAlpha
                        }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                // 淡化带长度对齐 Halcyon 原版（PlayerCoverPage.kt 静态封面）：
                                // 封面下缘 0.70 才开始渐隐，1.00 归零。2026-11-05 用户要求缩短。
                                brush = Brush.verticalGradient(
                                    0.00f to Color.White,
                                    0.70f to Color.White,
                                    0.88f to Color.White.copy(alpha = 0.55f),
                                    1.00f to Color.Transparent
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                )
            }

        if (contentAlpha > 0.001f) Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = contentAlpha }
                .windowInsetsPadding(previewScaledInsets(WindowInsets.statusBarsIgnoringVisibility))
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

            // 顶栏叠在封面上，正文从方形封面的下缘开始。
            Spacer(Modifier.height((coverHeight - topInset - 58.dp).coerceAtLeast(0.dp)))

            // ---- 歌名/歌手（右侧三枚按钮已删：爱心 / 评论 / 三个点） ----
            Spacer(Modifier.height(4.dp))
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 28.dp)) {
                StyleMetaText(
                    title = state.title,
                    artist = state.artist,
                    viewport = maxWidth,
                    contentColor = contentColor,
                    titleFontSize = 22,
                    artistFontSize = 14,
                    artistAlpha = 0.54f,
                    align = Alignment.CenterStart,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val currentLineIndex = remember(lyrics, state.positionMs) {
                lyricIndexAt(lyrics, state.positionMs)
            }
            if (lyrics.isNotEmpty()) {
                AppleMusicLyricsView(
                    lines = lyrics,
                    currentIndex = currentLineIndex.coerceAtLeast(0),
                    focusFirstBeforeStart = true,
                    positionMs = state.positionMs,
                    isPlaying = state.isPlaying,
                    isPaused = !state.isPlaying,
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp),
                    focusOffsetRatio = 0.12f,
                    primaryTextSize = 17.48f,
                    secondaryTextSize = 12.88f,
                    lineSpacing = 4.dp,
                    userScrollEnabled = false,
                    onLineClick = { onSeek(it.startTimeMs) },
                    // 双击暂停/播放已按用户 2026-11-04 要求去掉：不再注册 onDoubleTap，
                    // 单击行立即跳转（不等待双击判定窗口）。
                    activeColor = Color.White,
                    inactiveColor = Color.White.copy(alpha = 0.45f),
                    translationColor = Color.White.copy(alpha = 0.60f)
                )
            } else {
                Spacer(Modifier.weight(1f))
            }

            // ---- 进度行（中间的音质徽章已删） ----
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

            // ---- 控件行：5 个液态玻璃圆钮（Halcyon 的 4 个快捷捷径按钮已删） ----
            // 左1 = 播放模式（PocketTune 自己的循环/单曲/随机玻璃钮，顺序档就是
            // Halcyon 那枚"双右箭头"图标 —— 同一个按钮的三种状态，不是独立按钮）。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .padding(top = 8.dp, bottom = 10.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassModeButton(
                    mode = state.mode,
                    showBackground = false,
                    onClick = onCycleMode,
                    modifier = Modifier.size(44.dp),
                    contentColor = contentColor
                )
                PlayerSkipButton(
                    previous = true,
                    tint = contentColor,
                    iconSize = 24.dp,
                    glyphHeight = 18.dp,
                    modifier = Modifier.size(44.dp),
                    onClick = onPrevious
                )
                PlainPlayButton(
                    isPlaying = state.isPlaying,
                    onClick = onToggle,
                    modifier = Modifier.size(64.dp),
                    contentColor = contentColor,
                    iconSize = 30.dp
                )
                PlayerSkipButton(
                    previous = false,
                    tint = contentColor,
                    iconSize = 24.dp,
                    glyphHeight = 18.dp,
                    modifier = Modifier.size(44.dp),
                    onClick = onNext
                )
                PlainControlButton(
                    iconRes = R.drawable.ic_playlist,
                    contentDescription = "播放列表",
                    onClick = { showPlaylist = true },
                    modifier = Modifier.size(44.dp),
                    // ic_playlist 的 viewport 是 44×44、内容只占中间 18 格：按 24dp 渲染时
                    // 视觉只有约 10dp，比最左的模式钮（内容占 640 视口的八成）小一半多。
                    // 放大到 44dp（正好铺满按钮盒）后视觉约 18dp，与模式钮基本一致
                    // （用户 2026-11-04：切换播放列表的按钮太小）。
                    iconSize = 44.dp,
                    contentColor = contentColor
                )
            }

            // 用户 2026-11-05：这里原来在抽屉打开时插了一个 fillMaxSize 的压暗 Box，
            // 它是 Column（Weight 分配）里的一个非 weight 子项 —— 一出现就吃掉整屏高度，
            // 歌词（Modifier.weight(1f)）分不到任何空间被挤没，下面 5 个控件被推到屏幕外。
            // 抽屉本身是独立窗口（Dialog），跟本页布局无关，这里不再画任何压暗层。
        }

        // ---- 播放列表（与视频页同一张 Sheet：模式胶囊 + 按真实播放顺序的队列） ----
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

/** 当前播放位置对应的歌词行下标（最后一行 startTimeMs <= positionMs；没有则 -1）。 */
internal fun lyricIndexAt(lines: List<LyricLine>, positionMs: Long): Int {
    var low = 0
    var high = lines.size
    while (low < high) {
        val middle = low + (high - low) / 2
        if (lines[middle].startTimeMs <= positionMs) low = middle + 1 else high = middle
    }
    return low - 1
}

/** 两行迷你歌词：当前句全亮、下一句 45% 透明度；纯展示，不响应点击。 */
@Composable
private fun MiniLyricsHint(
    current: LyricLine,
    next: LyricLine?,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.layout.Column(modifier = modifier) {
        Text(
            text = current.text,
            color = contentColor.copy(alpha = 0.96f),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
        if (next != null) {
            Text(
                text = next.text,
                color = contentColor.copy(alpha = 0.45f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun PlainControlButton(iconRes: Int, contentDescription: String, onClick: () -> Unit,
    modifier: Modifier, iconSize: androidx.compose.ui.unit.Dp, contentColor: Color) {
    Box(modifier.clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
        indication = null, onClick = onClick), contentAlignment = Alignment.Center) {
        androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(iconRes), contentDescription,
            tint = contentColor, modifier = Modifier.size(iconSize))
    }
}

/** 播放/暂停：外形与动画照搬 FlClash（三角 ⇄ 两根竖线），尺寸沿用原来的 iconSize。 */
@Composable
private fun PlainPlayButton(isPlaying: Boolean, onClick: () -> Unit, modifier: Modifier,
    iconSize: androidx.compose.ui.unit.Dp, contentColor: Color) {
    FlClashElasticPress(modifier = modifier, onClick = onClick) {
        FlClashPlayPauseGlyph(
            isPlaying = isPlaying,
            color = contentColor,
            contentDescription = if (isPlaying) "暂停" else "播放",
            modifier = Modifier.size(iconSize)
        )
    }
}
