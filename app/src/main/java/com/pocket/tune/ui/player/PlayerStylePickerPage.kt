package com.pocket.tune.ui.player

import android.os.Build

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.PaddingValues
import com.pocket.tune.ui.player.styles.PlayerProgressRow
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import com.pocket.tune.ui.player.flow.LocalPreviewFlowFrameCache
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.hakim.liquify.backdrops.layerBackdrop
import com.pocket.tune.ui.components.edgeBlur
import com.pocket.tune.ui.player.styles.lyricsEdgeFeather
import com.pocket.tune.ui.home.pressSpringScale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import com.pocket.tune.PlayPauseMorphIcon
import com.pocket.tune.R
import com.pocket.tune.SequentialIcon
import com.pocket.tune.ui.player.styles.PlayerStyleAppleMusic
import com.pocket.tune.ui.player.styles.PlayerStyleHalcyon
import com.pocket.tune.ui.player.styles.PlayerStyleImmersiveLyrics
import com.pocket.tune.ui.profile.PageHeader
import com.pocket.tune.ui.theme.aospCjkFontFamily

/**
 * 「播放器样式」二级页（从播放页三点菜单进入）。
 *
 * 2026-10-22 重做：
 * - 页头直接复用「我的」里六个二级页共用的 [PageHeader]（同一枚液态玻璃返回键），
 *   不再是自己搓的灰色圆形按钮 —— 之前那枚和全局玻璃控件不是同一个材质来源。
 * - 两张预览卡改成**竖屏手机比例**的示意图，内容照着真实播放页的层级画：
 *   经典 = 顶栏 / 五张封面墙 / 底部「时间·进度·时间·播放·模式」；
 *   视频 = 顶栏 / 3:4 视频窗 / 进度 / 同名控制行。
 *   旧版是 132dp 高的横向长条，和竖屏的播放页完全对不上。
 *
 * 2026-10-23：
 * - 「经典」预览不再手绘，直接铺用户定稿的播放页截图（drawable-nodpi/player_style_classic_preview.webp，
 *   720×1560，正好是 9:19.5，和卡片预览框同比例，不裁切）。「视频」预览暂不动，等用户新稿。
 * - 删掉页头下方那行「选一个播放页的样子，点『确定』后生效」小字。
 *
 * 2026-10-31（本轮，用户：进样式页不要瞬跳，要像首页进播放页那样淡出淡入）：
 * - 不再铺纯色页底 —— 样式页**透明地**盖在播放页自己的背景上（静止模糊封面 / 根层流光 /
 *   绚丽歌词都继续活着），歌曲自动切下一首时背景照常按既有链路交叉淡切，样式页不管这件事。
 * - 页面内容用 [reveal] 驱动淡入：沿用播放页内容层的同一套「晚 28% 才出现」映射
 *   （(reveal - 0.28) / 0.72，照搬 PlayerScreen.contentAlpha），出现时长由调用方的
 *   260ms 动画决定，与首页 → 播放页完全同拍。
 * - 手势屏蔽升级为整段消费（按下→移动→抬起全部吃掉）：页面透明化后，横滑/竖滑会漏到
 *   底下播放页 —— 封面墙左右滑切歌、双击暂停会被隔空触发。页面自己的控件（返回键/
 *   样式卡/确定）在树里更深、事件先到，不受影响。
 *
 * @param reveal 样式页内容出现度（0 隐藏 → 1 完全出现），由 PlayerScreen 的 260ms 动画驱动。
 */
@Composable
internal fun PlayerStylePickerPage(
    current: Int,
    state: com.pocket.tune.player.PlayerState,
    vm: PlayerViewModel,
    videoSize: androidx.media3.common.VideoSize?,
    appearance: com.pocket.tune.data.repo.AppAppearanceSettings,
    defaultCoverVariant: Int,
    playlistName: String?,
    queueTitle: String?,
    onAttachPreviewVideo: (Any, android.view.TextureView?) -> Unit,
    reveal: Float = 1f,
    /**
     * 滚动位置由 PlayerScreen 持有（2026-11-05 修「点使用该样式后页面突然置顶」）。
     *
     * 根因：点确认会把播放器样式换掉，PlayerScreen 随即走进另一个分支（经典 / 视频 /
     * Halcyon…），样式页在组合树里的位置就变了 —— 里面 `remember` 出来的 ScrollState
     * 全部重建，滚动位置归零，看起来就是「啪一下跳回顶部」。提到 PlayerScreen 这一层
     * 之后，换样式只换内容，滚动位置跟着这个 state 走，不会复位。
     */
    scrollState: LazyListState = rememberLazyListState(),
    onBack: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var selected by remember { mutableIntStateOf(current) }
    var appliedStyle by remember(current) { mutableIntStateOf(current) }
    var category by remember { mutableIntStateOf(if (isLandscapePlayerStyle(current)) 1 else 0) }
    var visibleCategory by remember { mutableIntStateOf(category) }
    val tabStart = remember { Animatable(category.toFloat()) }
    val tabEnd = remember { Animatable(category.toFloat()) }
    val categoryAlpha = remember { Animatable(1f) }
    LaunchedEffect(category) {
        val switchingPage = visibleCategory != category
        val goal = category.toFloat()
        val leadingEdge = if (category == 1) tabEnd else tabStart
        val trailingEdge = if (category == 1) tabStart else tabEnd
        coroutineScope {
            launch {
                leadingEdge.animateTo(goal, tween(285, easing = CubicBezierEasing(0.28f, 0f, 0.20f, 1f)))
            }
            launch {
                trailingEdge.animateTo(goal, tween(325, easing = CubicBezierEasing(0.55f, 0f, 0.34f, 1f)))
            }
            launch { categoryAlpha.animateTo(if (switchingPage) 0f else 1f, tween(265)) }
        }
        if (switchingPage) {
            // Present the finished underline before composing the next set of live players.
            withFrameNanos { }
            visibleCategory = category
            categoryAlpha.snapTo(1f)
        }
    }
    val previewConfiguration = LocalConfiguration.current
    // Song changes stay inside the real renderers, preserving their cover crossfade.
    val previewGeneration = remember(visibleCategory, previewConfiguration.screenWidthDp,
        previewConfiguration.screenHeightDp) { Any() }
    val backgroundBackdrop = rememberLayerBackdrop()
    val previewLyrics = rememberLyricLines(state.songId, state.title, state.artist, state.durationMs)
    val previewFlowCache = remember {
        com.pocket.tune.ui.player.flow.PreviewFlowFrameCache()
    }
    // The full player layouts only need transport/queue changes. Time labels and lyric
    // renderers observe the samples or the interpolated clock at their own call sites.
    val previewState = remember(state.copy(positionMs = 0L)) { state }
    val sample = rememberUpdatedState(state.positionMs)
    val options = remember(visibleCategory) { playerStyleOptions(visibleCategory) }
    val portraitRows = remember(options) { options.chunked(3) }
    val listBusy = scrollState.isScrollInProgress || visibleCategory != category
    val hasActivePreview = !listBusy && options.any { it.id == selected }
    val position = rememberInterpolatedPlaybackPosition(
        key = previewState.songId,
        positionMs = state.positionMs,
        durationMs = previewState.durationMs,
        isPlaying = previewState.isPlaying,
        active = hasActivePreview
    )
    val playingState = rememberUpdatedState(previewState.isPlaying)
    var bottomScrubMs by remember(previewState.songId) { mutableStateOf<Long?>(null) }
    val bottomScrubState = rememberUpdatedState(bottomScrubMs)
    val playback = remember(position, sample, bottomScrubState) {
        StylePreviewPlayback(position, sample, playingState, bottomScrubState)
    }
    val previewBattery = if (visibleCategory == 1) rememberClockBattery().value else null
    val revealedCards = remember(previewGeneration) { mutableSetOf<Int>() }
    var mountedCount by remember(previewGeneration) { mutableIntStateOf(0) }
    val startPreviews = reveal >= 0.28f
    LaunchedEffect(previewGeneration, startPreviews) {
        if (startPreviews) {
            // Mount one real player per frame so their first layouts do not all block the tab transition.
            while (mountedCount < options.size) {
                withFrameNanos { }
                mountedCount++
            }
        }
    }
    val livePreview = remember(
        previewGeneration, previewFlowCache, previewBattery, previewState,
        playback, vm, videoSize, appearance, defaultCoverVariant,
        playlistName, queueTitle, previewLyrics, onAttachPreviewVideo, mountedCount
    ) {
        @Composable { style: Int, index: Int, isSelected: Boolean ->
            CompositionLocalProvider(
                LocalPreviewFlowFrameCache provides previewFlowCache,
                LocalLandscapePreviewBattery provides previewBattery
            ) {
                key(previewGeneration, style) {
                    PlayerStyleLivePreview(
                        style = style, state = previewState, playback = playback, vm = vm, videoSize = videoSize,
                        appearance = appearance, defaultCoverVariant = defaultCoverVariant,
                        playlistName = playlistName, queueTitle = queueTitle, lyrics = previewLyrics,
                        onAttachVideo = onAttachPreviewVideo, enabled = index < mountedCount,
                        isSelected = isSelected
                    )
                }
            }
        }
    }

    BackHandler(enabled = true) { onBack() }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listTop = topInset + 54.dp
    val tabTop = 10.dp
    val tabHeight = 44.dp
    val tabBottom = listTop + tabTop + tabHeight
    val topFadeExtent = topInset + 150.dp
    val bottomFadeExtent = bottomInset + 88.dp
    val fadeDistance = with(LocalDensity.current) { topFadeExtent.toPx() }
    val listBackdrop = rememberLayerBackdrop()

    Box(Modifier.fillMaxSize()) {
        PlayerPlaybackBackdrop(
            state = previewState,
            appearance = appearance,
            defaultCoverVariant = defaultCoverVariant,
            backgroundProgress = 1f,
            clockStyle = false,
            backdrop = backgroundBackdrop,
            paused = listBusy,
            captureBackdrop = true,
            appleFrameIntervalMs = 50L,
            beautifulFrameIntervalMs = 33L,
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = reveal.coerceIn(0f, 1f) }
        )
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = ((reveal - 0.28f) / 0.72f).coerceIn(0f, 1f) }
                .pointerInput(Unit) { detectTapGestures(onTap = {}) }
        ) {
            LazyColumn(
                state = scrollState,
                // The list scrolls behind the fixed header and tabs, as on the theme page.
                modifier = Modifier.fillMaxSize().layerBackdrop(
                    listBackdrop,
                    captureEnabled = {
                        scrollState.firstVisibleItemIndex > 0 || scrollState.firstVisibleItemScrollOffset > 0
                    },
                    reuseRecordedLayer = true
                ).then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Modifier.edgeBlur(
                            horizontal = false, extent = bottomFadeExtent, topExtent = topFadeExtent,
                            topStrength = {
                                if (scrollState.firstVisibleItemIndex > 0) 1f
                                else (scrollState.firstVisibleItemScrollOffset / fadeDistance).coerceIn(0f, 1f)
                            },
                            bottomStrength = { if (scrollState.canScrollForward) 1f else 0f },
                            edgeFeather = tabBottom
                        )
                    } else {
                        Modifier.lyricsEdgeFeather(
                            topEdgeHeight = tabBottom, bottomEdgeHeight = bottomFadeExtent, blurRadius = 6.dp
                        )
                    }
                ),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = tabBottom + 12.dp,
                    bottom = bottomInset + if (visibleCategory == 0) 128.dp else 148.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (visibleCategory == 0) {
                    itemsIndexed(portraitRows, key = { index, _ -> "portraitRow$index" }) { rowIndex, row ->
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val cardWidth = (maxWidth - 24.dp) / 3
                            Row(
                                Modifier.fillMaxWidth().graphicsLayer { alpha = categoryAlpha.value },
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.Start)
                            ) {
                                row.forEachIndexed { column, option ->
                                    val index = rowIndex * 3 + column
                                    val isSelected = selected == option.id
                                    PreviewCard(index, previewGeneration, revealedCards, active = !listBusy && isSelected, Modifier.width(cardWidth)) {
                                        StyleOptionCard(
                                            option.name,
                                            isSelected,
                                            { selected = option.id },
                                            Modifier.fillMaxWidth(),
                                            portraitGridCard = true
                                        ) {
                                            livePreview(option.id, index, isSelected)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(options, key = { _, option -> option.id }) { index, option ->
                        val isSelected = selected == option.id
                        PreviewCard(index, previewGeneration, revealedCards, active = !listBusy && isSelected,
                            Modifier.fillMaxWidth().graphicsLayer { alpha = categoryAlpha.value }) {
                            StyleOptionCard(option.name, isSelected, { selected = option.id }, Modifier.fillMaxWidth()) {
                                livePreview(option.id, index, isSelected)
                            }
                        }
                    }
                }
            }
            PlayerStyleCategoryTabs(
                selected = category,
                startPosition = { tabStart.value },
                endPosition = { tabEnd.value },
                onSelect = { category = it },
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = listTop + tabTop),
                height = tabHeight
            )
            PageHeader(
                title = "播放器样式",
                top = topInset,
                onBack = onBack,
                contentBackdrop = listBackdrop,
                bgBackdrop = backgroundBackdrop,
                contentColor = Color.White
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = bottomInset + 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PickerBottomProgressBar(
                        sample = sample,
                        durationMs = previewState.durationMs,
                        songKey = previewState.songId ?: 0L,
                        backdrop = backgroundBackdrop,
                        onSeek = vm::seekTo,
                        onScrubStart = vm::beginScrub,
                        onScrubEnd = vm::endScrub,
                        onScrubPosition = { bottomScrubMs = it },
                        modifier = Modifier.weight(1f)
                    )
                    FlClashElasticPress(modifier = Modifier.size(40.dp), onClick = vm::previous) {
                        PlayerSkipGlyph(true, Color.White, 14.5.dp, Modifier.size(24.dp))
                    }
                    FlClashElasticPress(modifier = Modifier.size(40.dp), onClick = vm::toggle) {
                        FlClashPlayPauseGlyph(isPlaying = previewState.isPlaying, color = Color.White,
                            contentDescription = if (previewState.isPlaying) "暂停" else "播放", modifier = Modifier.size(22.dp))
                    }
                    FlClashElasticPress(modifier = Modifier.size(40.dp), onClick = vm::next) {
                        PlayerSkipGlyph(false, Color.White, 14.5.dp, Modifier.size(24.dp))
                    }
                }

                Spacer(Modifier.height(12.dp))

                val isApplied = selected == appliedStyle
                Box(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(colors.primary)
                        .pressSpringScale()
                        .clickable {
                            onConfirm(selected)
                            appliedStyle = selected
                        },
                    contentAlignment = Alignment.Center
                ) {
                // 用户 2026-11-05：点「使用该样式」后「已应用」会先偏左再瞬间回正。
                // 原因是 Crossfade 的容器按内容宽度包住，交叉淡入的那 200ms 里两段文字
                // （5 字 / 3 字）同时在场，容器取较宽的那个，短的「已应用」被摆到左上角，
                // 等旧文案撤掉才重新居中 —— 看上去就是「跳了一下」。
                // 现在两段文字共用同一个铺满胶囊的 Box、各自只动透明度，宽度恒定、永不位移。
                val labelSwitch by animateFloatAsState(
                    targetValue = if (isApplied) 1f else 0f,
                    animationSpec = tween(durationMillis = 200),
                    label = "applyLabel"
                )
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (labelSwitch < 0.999f) {
                        Text(
                            text = "使用该样式",
                            color = colors.onPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.graphicsLayer { alpha = 1f - labelSwitch }
                        )
                    }
                    if (labelSwitch > 0.001f) {
                        Text(
                            text = "已应用",
                            color = colors.onPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.graphicsLayer { alpha = labelSwitch }
                        )
                    }
                }
            }
        }

        }
    }
}

@Composable
private fun PickerBottomProgressBar(
    sample: State<Long>,
    durationMs: Long,
    songKey: Long,
    backdrop: com.hakim.liquify.Backdrop,
    onSeek: (Long) -> Unit,
    onScrubStart: () -> Unit,
    onScrubEnd: () -> Unit,
    onScrubPosition: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    PlayerProgressRow(
        positionMs = sample.value,
        durationMs = durationMs,
        accent = Color.White,
        contentColor = Color.White,
        backdrop = backdrop,
        onSeek = onSeek,
        onScrubStart = onScrubStart,
        onScrubEnd = onScrubEnd,
        onScrubPosition = onScrubPosition,
        songKey = songKey,
        showTimes = false,
        touchHeight = 40.dp,
        modifier = modifier
    )
}

/** The equal-width tabs stay in place while the underline moves on its own drawing layer. */
@Composable
private fun PlayerStyleCategoryTabs(
    selected: Int,
    startPosition: () -> Float,
    endPosition: () -> Float,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
    height: Dp
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().height(height).drawBehind {
            val anchor = size.width * 0.25f
            val travel = size.width * 0.5f
            val halfWidth = 22.dp.toPx()
            val logicalStart = anchor + travel * startPosition().coerceIn(0f, 1f) - halfWidth
            val logicalEnd = anchor + travel * endPosition().coerceIn(0f, 1f) + halfWidth
            val left = if (layoutDirection == LayoutDirection.Ltr) logicalStart else size.width - logicalEnd
            val height = 2.8.dp.toPx()
            drawRoundRect(
                color = colors.primary,
                topLeft = Offset(left, 29.dp.toPx()),
                size = Size(logicalEnd - logicalStart, height),
                cornerRadius = CornerRadius(height / 2f)
            )
        }
    ) {
        listOf("竖屏播放器", "横屏播放器").forEachIndexed { index, title ->
            val active = selected == index
            val color by androidx.compose.animation.animateColorAsState(
                Color.White.copy(alpha = if (active) 1f else 0.72f),
                tween(200), label = "styleTabColor"
            )
            Box(
                Modifier.weight(1f).height(36.dp)
                    .semantics { this.selected = active }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab
                    ) { onSelect(index) },
                contentAlignment = Alignment.TopCenter
            ) {
                Text(title, fontSize = 15.5.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight(500),
                    fontFamily = aospCjkFontFamily(), color = color, maxLines = 1)
            }
        }
    }
}

/** Entrance copied from the supplied earliest source: 18dp rise, 300ms fade, 50ms stagger. */
@Composable
private fun PreviewCard(index: Int, generation: Any, revealedCards: MutableSet<Int>, active: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    val risePx = with(LocalDensity.current) { 18.dp.toPx() }
    val progress = remember(generation, index) { Animatable(if (index in revealedCards) 1f else 0f) }
    val ready = remember(generation, index) { mutableStateOf(false) }
    val markReady = remember(ready) { { ready.value = true } }
    LaunchedEffect(ready) {
        if (progress.value == 1f) return@LaunchedEffect
        snapshotFlow { ready.value }.first { it }
        withFrameNanos { }
        progress.animateTo(1f, tween(durationMillis = 300, delayMillis = index * 50))
        revealedCards.add(index)
    }
    var visible by remember { mutableStateOf(true) }
    Box(modifier.onGloballyPositioned { coordinates ->
        // Window clipping also handles insets, short windows and partially visible landscape cards.
        visible = !coordinates.boundsInWindow().isEmpty
    }.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * risePx
    }) {
        CompositionLocalProvider(LocalStylePreviewBackgroundReady provides markReady,
            LocalStylePreviewActive provides (visible && active)) { content() }
    }
}

/** Live style card with a solid white selection frame. */
@Composable
private fun StyleOptionCard(
    name: String,
    picked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    portraitGridCard: Boolean = false,
    preview: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val windowShape = RoundedCornerShape(14.dp)
    // 选中框切换淡入淡出（380ms 柔和过渡，平滑切换）
    val frameAlpha by animateFloatAsState(
        targetValue = if (picked) 1f else 0f,
        animationSpec = tween(durationMillis = 380, easing = LinearOutSlowInEasing),
        label = "pickedFrameAlpha"
    )
    Column(
        modifier = modifier
            // 白底+描边已删（上一版用户指控），这里透明底、无边框、无阴影；框只贴预览窗口。
            .clip(RoundedCornerShape(22.dp))
            .background(Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(horizontal = if (portraitGridCard) 0.dp else 4.dp, vertical = 4.dp)
    ) {
        Box(Modifier.fillMaxWidth()) {
            preview()
            // 预览只读；透明的点击层把点击交给卡片，避免播放页内部控件收到事件。
            // 2026-11-08（用户）：这层不能带默认 ripple —— 框形 ripple 会以窗口等大的
            // **直角矩形**扩散出浅灰色，和 14.dp 圆角窗口完全不贴合，四个角全是硬角。
            // 这里与卡片本体同款 indication = null：点击反馈只靠选中框的淡入淡出。
            Box(Modifier.matchParentSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick))
            Box(Modifier.matchParentSize().graphicsLayer { alpha = frameAlpha }
                .border(2.dp, Color.White, windowShape))
        }
        Text(
            text = name,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                .height(if (portraitGridCard) 28.dp else 36.dp),
            color = colors.onSurface,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            maxLines = 2,
            textAlign = TextAlign.Center
        )
    }
}

/** 手机比例的示意框（9:19.5），里面按真实播放页的层级摆件。 */
@Composable
private fun PhoneMock(
    background: Brush,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(PhoneAspect)
            .clip(RoundedCornerShape(14.dp))
            .background(background),
        content = content
    )
}

/** 经典样式：直接展示真实播放页的截图（用户 2026-10-23 给的定稿，替换掉原来手绘的示意稿）。 */
@Composable
private fun ClassicStylePreview() {
    Image(
        painter = painterResource(R.drawable.player_style_classic_preview),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(PhoneAspect)
            .clip(RoundedCornerShape(14.dp))
    )
}

/** 视频样式：1:1 对标真实视频播放页（顶栏两件套 + 3:4 竖屏视频窗含左下歌名压黑 + 底部单行控制行）。 */
@Composable
private fun VideoStylePreview() {
    val colors = MaterialTheme.colorScheme
    PhoneMock(
        Brush.verticalGradient(listOf(colors.surface, colors.surfaceContainerLowest))
    ) {
        // 顶栏：收起圆钮 / 三点圆钮（无歌单名胶囊，对齐真实 VideoPlayerScreen）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(colors.onSurface.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowLeft,
                    contentDescription = null,
                    tint = colors.onSurface.copy(alpha = 0.85f),
                    modifier = Modifier.size(11.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(colors.onSurface.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(1.5.dp)) {
                    repeat(3) {
                        Box(Modifier.size(2.dp).clip(CircleShape).background(colors.onSurface.copy(alpha = 0.85f)))
                    }
                }
            }
        }

        // 3:4 竖屏视频窗（居中偏上，带有圆角与底部黑色渐变叠字）
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 14.dp)
                .fillMaxWidth(0.80f)
                .aspectRatio(VideoWindowAspect)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF232A37), Color(0xFF141923), Color(0xFF0C0E13))
                    )
                )
        ) {
            // 中心视频占位图标
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                PlayPauseMorphIcon(
                    progress = 0f,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(12.dp)
                )
            }

            // 窗口左下角：歌名 + 作者（下压黑色渐变，完全对标 VideoPlayerScreen 布局）
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.72f)
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 7.dp)
            ) {
                Column {
                    MockBar(42.dp, 4.5.dp, Color.White.copy(alpha = 0.95f))
                    Spacer(Modifier.height(3.dp))
                    MockBar(24.dp, 3.dp, Color.White.copy(alpha = 0.65f))
                }
            }
        }

        // 底部单行控制行（完全对标 VideoPlayerScreen 行结构：时间 · 进度条 · 时间 · 播放键 · 模式键）
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 9.dp)
                .padding(bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "00:45",
                fontSize = 6.5.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface.copy(alpha = 0.70f)
            )
            Spacer(Modifier.width(5.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(colors.onSurface.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.36f)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(colors.primary)
                )
            }
            Spacer(Modifier.width(5.dp))
            Text(
                text = "02:50",
                fontSize = 6.5.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface.copy(alpha = 0.70f)
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
                contentAlignment = Alignment.Center
            ) {
                PlayPauseMorphIcon(
                    progress = 0f,
                    color = colors.onPrimary,
                    modifier = Modifier.size(10.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(colors.onSurface.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SequentialIcon,
                    contentDescription = null,
                    tint = colors.onSurface.copy(alpha = 0.75f),
                    modifier = Modifier.size(9.dp)
                )
            }
        }
    }
}

/* ========================= 横屏样式示意卡（16:9） ========================= */

/** 横屏样式卡的示意框（16:9）。 */
@Composable
private fun LandscapeMock(
    background: Brush,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit
) {
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(12.dp))
            .background(background),
        content = content
    )
}

/** 沉浸歌词（横屏自适应页）：左封面 + 右歌名/歌词 + 底部控制。 */
@Composable
private fun ImmersiveLandscapePreview() {
    val colors = MaterialTheme.colorScheme
    LandscapeMock(Brush.verticalGradient(listOf(colors.surface, colors.surfaceContainerLowest))) {
        Row(
            Modifier.fillMaxSize().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .fillMaxHeight(0.8f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.onSurface.copy(alpha = 0.14f))
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                MockBar(58.dp, 5.dp, colors.onSurface.copy(alpha = 0.85f))
                Spacer(Modifier.height(4.dp))
                MockBar(40.dp, 3.dp, colors.onSurface.copy(alpha = 0.35f))
                Spacer(Modifier.height(6.dp))
                MockBar(64.dp, 3.dp, colors.onSurface.copy(alpha = 0.30f))
                Spacer(Modifier.height(3.dp))
                MockBar(52.dp, 3.dp, colors.onSurface.copy(alpha = 0.22f))
                Spacer(Modifier.height(3.dp))
                MockBar(58.dp, 3.dp, colors.onSurface.copy(alpha = 0.26f))
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MockCircle(6.dp, colors.onSurface.copy(alpha = 0.5f))
                    MockCircle(9.dp, colors.onSurface.copy(alpha = 0.7f))
                    MockCircle(6.dp, colors.onSurface.copy(alpha = 0.5f))
                }
            }
        }
    }
}

/** CoverFlow 封面墙：正中一张大封面 + 左右邻格退后。 */
@Composable
private fun CoverFlowPreview() {
    val colors = MaterialTheme.colorScheme
    LandscapeMock(Brush.verticalGradient(listOf(colors.surface, colors.surfaceContainerLowest))) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .fillMaxHeight(0.52f)
                    .aspectRatio(1f)
                    .offset(x = (-20).dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(colors.onSurface.copy(alpha = 0.18f))
            )
            Box(
                Modifier
                    .fillMaxHeight(0.52f)
                    .aspectRatio(1f)
                    .offset(x = 20.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(colors.onSurface.copy(alpha = 0.18f))
            )
            Box(
                Modifier
                    .fillMaxHeight(0.72f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.onSurface.copy(alpha = 0.42f))
            )
        }
    }
}

/** MV 沉浸歌词：左视频窗 + 右歌词 + 左下角迷你正在播。 */
@Composable
private fun MusicVideoPreview() {
    LandscapeMock(Brush.verticalGradient(listOf(Color(0xFF232A37), Color(0xFF141923)))) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight(0.78f)
                .fillMaxWidth(0.52f)
                .padding(start = 8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF3A4356), Color(0xFF1E2431)))),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                PlayPauseMorphIcon(
                    progress = 0f,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(8.dp)
                )
            }
        }
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.Center
        ) {
            MockBar(44.dp, 4.dp, Color.White.copy(alpha = 0.85f))
            Spacer(Modifier.height(4.dp))
            MockBar(34.dp, 3.dp, Color.White.copy(alpha = 0.4f))
            Spacer(Modifier.height(4.dp))
            MockBar(40.dp, 3.dp, Color.White.copy(alpha = 0.3f))
        }
        Row(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.55f)))
            Spacer(Modifier.width(4.dp))
            MockBar(26.dp, 3.dp, Color.White.copy(alpha = 0.6f))
        }
    }
}

/** 经典分栏：左封面融进背景 + 右歌名/歌词。 */
@Composable
private fun ClassicSplitPreview() {
    val colors = MaterialTheme.colorScheme
    LandscapeMock(Brush.verticalGradient(listOf(colors.surface, colors.surfaceContainerLowest))) {
        Row(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.45f)
                    .background(
                        Brush.horizontalGradient(
                            listOf(colors.primary.copy(alpha = 0.55f), colors.primary.copy(alpha = 0f))
                        )
                    )
            )
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 6.dp, end = 8.dp, top = 8.dp, bottom = 6.dp)
            ) {
                MockBar(46.dp, 4.dp, colors.onSurface.copy(alpha = 0.85f))
                Spacer(Modifier.height(3.dp))
                MockBar(30.dp, 3.dp, colors.onSurface.copy(alpha = 0.4f))
                Box(Modifier.weight(1f))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MockCircle(7.dp, colors.onSurface.copy(alpha = 0.5f))
                    MockCircle(9.dp, colors.onSurface.copy(alpha = 0.75f))
                    MockCircle(7.dp, colors.onSurface.copy(alpha = 0.5f))
                }
            }
        }
    }
}

/** 封面时钟：大时:分:秒 + 左下封面/歌名/电量 + 右下控制。 */
@Composable
private fun CoverClockPreview() {
    LandscapeMock(
        Brush.horizontalGradient(
            listOf(Color(0xFF8A3D6E), Color(0xFFB5673F), Color(0xFF8A3D6E))
        )
    ) {
        Text(
            text = "12:34",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.Center)
        )
        Row(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.8f)))
            Spacer(Modifier.width(5.dp))
            Column {
                MockBar(30.dp, 3.dp, Color.White.copy(alpha = 0.95f))
                Spacer(Modifier.height(2.dp))
                MockBar(20.dp, 3.dp, Color.White.copy(alpha = 0.55f))
            }
        }
        Row(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MockCircle(5.dp, Color.White)
            MockCircle(7.dp, Color.White.copy(alpha = 0.95f))
            MockCircle(5.dp, Color.White)
        }
    }
}

/** HALCYON 竖屏页示意：顶栏两点 + 大方封面 + 标题两行 + 进度 + 5 枚玻璃圆钮（模式/上/播/下/列表）。 */
@Composable
private fun HalcyonStylePreview() {
    val colors = MaterialTheme.colorScheme
    PhoneMock(Brush.verticalGradient(listOf(Color(0xFF20242E), Color(0xFF12151C)))) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 26.dp)
                .fillMaxWidth(0.56f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(5.dp))
                .background(Color.White.copy(alpha = 0.82f))
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 9.dp)
                .padding(bottom = 9.dp)
        ) {
            MockBar(52.dp, 3.5.dp, Color.White.copy(alpha = 0.95f))
            Spacer(Modifier.height(3.dp))
            MockBar(30.dp, 2.5.dp, Color.White.copy(alpha = 0.55f))
            Spacer(Modifier.height(7.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.28f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(0.4f)
                        .height(2.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.9f))
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MockCircle(11.dp, Color.White.copy(alpha = 0.34f))
                MockCircle(11.dp, Color.White.copy(alpha = 0.34f))
                MockCircle(16.dp, Color.White.copy(alpha = 0.92f))
                MockCircle(11.dp, Color.White.copy(alpha = 0.34f))
                MockCircle(11.dp, Color.White.copy(alpha = 0.34f))
            }
        }
    }
}

/** Apple Music 竖屏页示意：大方封面 + 标题两行 + 3 枚传输圆钮 + 底部 2 枚圆钮。 */
@Composable
private fun AppleMusicStylePreview() {
    PhoneMock(Brush.verticalGradient(listOf(Color(0xFF262A33), Color(0xFF14161C)))) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 34.dp)
                .fillMaxWidth(0.64f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(5.dp))
                .background(Color.White.copy(alpha = 0.82f))
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 9.dp)
                .padding(bottom = 9.dp)
        ) {
            MockBar(56.dp, 3.5.dp, Color.White.copy(alpha = 0.95f))
            Spacer(Modifier.height(3.dp))
            MockBar(34.dp, 2.5.dp, Color.White.copy(alpha = 0.55f))
            Spacer(Modifier.height(7.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.28f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(0.55f)
                        .height(2.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.9f))
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MockCircle(13.dp, Color.White.copy(alpha = 0.34f))
                MockCircle(17.dp, Color.White.copy(alpha = 0.92f))
                MockCircle(13.dp, Color.White.copy(alpha = 0.34f))
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MockCircle(9.dp, Color.White.copy(alpha = 0.30f))
                MockCircle(9.dp, Color.White.copy(alpha = 0.30f))
            }
        }
    }
}

/** 沉浸歌词竖屏页示意：顶部全幅封面（下缘渐隐）+ 标题行 + 数行歌词。 */
@Composable
private fun ImmersiveLyricsStylePreview() {
    PhoneMock(Brush.verticalGradient(listOf(Color(0xFF1B202A), Color(0xFF101319)))) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.40f)
                .background(Color.White.copy(alpha = 0.72f))
        )
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 9.dp)
                .padding(top = 6.dp)
        ) {
            MockBar(46.dp, 3.dp, Color.White.copy(alpha = 0.95f))
            Spacer(Modifier.height(2.dp))
            MockBar(26.dp, 2.dp, Color.White.copy(alpha = 0.6f))
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .padding(bottom = 10.dp)
        ) {
            MockBar(84.dp, 4.dp, Color.White.copy(alpha = 0.95f))
            Spacer(Modifier.height(5.dp))
            MockBar(66.dp, 3.dp, Color.White.copy(alpha = 0.55f))
            Spacer(Modifier.height(5.dp))
            MockBar(74.dp, 3.dp, Color.White.copy(alpha = 0.35f))
            Spacer(Modifier.height(5.dp))
            MockBar(58.dp, 3.dp, Color.White.copy(alpha = 0.22f))
        }
    }
}

@Composable
private fun MockCircle(size: androidx.compose.ui.unit.Dp, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(color))
}

@Composable
private fun MockBar(width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp, color: Color) {
    Box(Modifier.width(width).height(height).clip(CircleShape).background(color))
}

private val PhoneAspect = 9f / 19.5f

/** 播放器样式取值（与 SettingsStore.playerStyle 对齐）。 */
internal const val PlayerStyleClassic = 0
internal const val PlayerStyleVideo = 1

internal data class PlayerStyleOption(val id: Int, val name: String)

internal fun playerStyleOptions(category: Int): List<PlayerStyleOption> = if (category == 0) listOf(
    PlayerStyleOption(PlayerStyleClassic, "经典"),
    PlayerStyleOption(PlayerStyleHalcyon, "一体式"),
    PlayerStyleOption(PlayerStyleAppleMusic, "双页式"),
    PlayerStyleOption(PlayerStyleImmersiveLyrics, "沉浸歌词"),
    PlayerStyleOption(PlayerStyleVideo, "视频")
) else listOf(
    PlayerStyleOption(PlayerStyleCoverClock, "封面时钟"),
    PlayerStyleOption(PlayerStyleImmersiveLandscape, "自适应播放页"),
    PlayerStyleOption(PlayerStyleMusicVideo, "MV 沉浸歌词"),
    PlayerStyleOption(PlayerStyleClassicSplit, "经典分栏"),
    PlayerStyleOption(PlayerStyleCoverFlow, "封面墙")
)
