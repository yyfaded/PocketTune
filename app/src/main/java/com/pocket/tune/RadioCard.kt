package com.pocket.tune

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import com.pocket.tune.ui.components.rememberCoverAccentColor
import com.pocket.tune.ui.components.rememberSettledColor
import com.pocket.tune.ui.player.FlClashElasticPress
import com.pocket.tune.ui.player.FlClashPlayPauseGlyph
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.toSize
import com.hakim.liquify.Backdrop
import com.hakim.liquify.catalog.ui.LocalCatalogColors
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.liquify
import com.hakim.liquify.material.GlassMaterial
import com.hakim.liquify.material.LocalGlassMaterial
import com.pocket.tune.player.PlayerUiState
import com.pocket.tune.player.SpectrumBus
import com.pocket.tune.ui.components.CoverBitmapCache
import com.pocket.tune.ui.components.edgeBlur
import com.pocket.tune.ui.components.softVerticalEdges
import com.pocket.tune.ui.home.RadioMode
import com.pocket.tune.ui.home.RadioModeIcon
import com.pocket.tune.ui.theme.aospCjkFontFamily
import com.pocket.tune.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt
import kotlin.math.sin

private val GlassCardSize = 152.dp

/**
 * 首页左上角玻璃卡（RadioNowPlayingCard，采用 Liquify Regular 玻璃材质）：
 *
 * 状态逻辑：
 * 1. 空状态（未导入任何音乐 / 队列为空）：
 *    - 显示"在右上角\n添加音乐呦~" + 黄色提示表情包。
 *    - 底部律动条隐藏。
 * 2. 有音乐状态（导入并装载了音乐）：
 *    - 顶部显示歌单名称（"全部音乐"或当前歌单名）+ 竖向平滑滑入滑出的歌名（无切换歌单按钮）。
 *    - 底部左侧显示 9 根随 ExoPlayer FFT 跳动的真频谱律动条（Waveform）。
 *    - 底部右侧为播放/暂停圆形按钮（2026-11-04 起为 FlClashPlayPauseGlyph + FlClashElasticPress，
 *      与 HALCYON 竖屏页同款动画；外层 accent 圆底保留，作封面主题色联动的一部分）。
 *
 * 联动色彩机制：
 * - 播放按钮底色、卡片底部光晕（RadioGlow）、律动条（Waveform）三者共用从当前封面提取的主题色（HSV 校正平均色）。
 * - 封面切换时带有 700ms 丝滑颜色渐变过渡。
 */
@Composable
fun RadioCard(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    onOpenPlayer: (ContainerSourceSpec) -> Unit = {},
    state: PlayerUiState = PlayerUiState(),
    playlistName: String = "全部音乐",
    isPlaying: Boolean = state.isPlaying,
    onTogglePlayPause: () -> Unit = {},
    activeSourceId: String? = null,
    transitionProgress: Float = 0f,
    onToggleSwitchMode: () -> Unit = {},
    isSwitchMode: Boolean = false,
    /** 当前电台模式；非空时卡片头改成「红心」+图标 / 「Radio」+切换按钮 两行式。 */
    activeRadioMode: RadioMode? = null,
    /**
     * 上次退出时队列里还有歌 —— 队列是异步恢复的，这一瞬间 hasMusic 必然是 false。
     * 用户 2026-10-23：真·空库要第一眼就看到提示，有歌时又不能闪一下空态。
     */
    expectQueueRestore: Boolean = false,
    /**
     * 用户 2026-10-24：冷启动正在装电台（红心/上次模式）时，队列还没到第一首的
     * 这段时间也不许闪「添加音乐」空态 —— 保持纯玻璃卡面等歌到位。
     */
    radioLoading: Boolean = false,
    defaultAccent: androidx.compose.runtime.State<Color>? = null,
    switchPanelEnabled: Boolean = false
) {
    val fallbackAccent = defaultCoverAccentColor()
    // animate = false：卡片自己在下面统一做一次 520ms 过渡。
    // 以前这里和卡片各做一层补间，默认槽位色 → 真取色会套两次动画。
    val coverAccent = rememberCoverAccentColor(
        artworkPath = state.artworkPath,
        fallbackColor = fallbackAccent,
        animate = false
    )
    // 有封面就用真取色；没有封面（云端歌 coverUrl 为空时封面轨画的是默认封面）就退回
    // 槽位淡色 —— 否则整张卡会一直停在"默认蓝"，滑封面完全没有颜色变化。
    val accentTarget = if (state.artworkPath.isNullOrBlank()) {
        defaultAccent?.value ?: coverAccent
    } else {
        coverAccent
    }
    // 用户 2026-10-28：冷启动那一秒里，队列恢复 / 封面陆续落盘 / 位置归位会连着
    // 改好几次目标色，直接追着动画跑就是"蓝 → 粉 → 绿黄 → 粉"。先让目标色稳定
    // 320ms 再采纳，整段启动最多只发生一次颜色过渡。
    val settledAccent by rememberSettledColor(accentTarget, settleMs = 320L)
    val accent by animateColorAsState(
        targetValue = settledAccent,
        animationSpec = tween(520),
        label = "cardAccent"
    )
    // 暂停钮配色（两处调用共用）：默认封面阶段固定白图标 + 底色压深，真实封面照旧按亮度取反。
    val noRealArtwork = state.artworkPath.isNullOrBlank()
    val pauseGlyphColor = Color.White
    val pauseButtonColor = if (noRealArtwork && accent.luminance() > 0.5f) {
        androidx.compose.ui.graphics.lerp(accent, Color.Black, 0.10f)
    } else {
        accent
    }
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    var cardBounds by remember { mutableStateOf<Rect?>(null) }

    // 播放/暂停钮动画已并入 FlClashPlayPauseGlyph（450ms easeOutBack 自驱动形变），
    // 不再需要外部 progress —— 与 HALCYON 竖屏页同一套源码（2026-11-04）。

    val hasMusic = state.hasQueue && (state.songId != null || state.queueCovers.isNotEmpty())
    val radioTitle = state.title
    // 用户 2026-10-29：封面轨只剩默认封面时，歌名那行原本是空的。改成固定的
    // 「根据你的听歌口味推荐」——它跟着默认封面走，默认封面互相切换时这行不动；
    // 一旦换成真歌（hasMusic + 有歌名），targetState 变掉，由既有转场往上滑走。
    // 2026-11-05 用户：刚进软件还没有任何音乐时，暂停钮在浅色默认封面上取了黑图标，
    // 看着像一块黑色按钮。默认封面阶段（还没有真实封面）统一用白图标，
    // 底色同时压深 10%，保证白图标在浅天青底上仍然看得清（见上 pauseGlyphColor）。
    val tasteHint = stringResource(R.string.radio_taste_hint)
    val defaultCoversOnly = state.queueCovers.isEmpty()
    // 换台时保留已量好的行距，直到新字形真正排版，避免 Radio 和按钮先跳回默认位置。
    val hasStation = activeRadioMode != null
    var modeInk by remember { mutableStateOf<TextInkMetrics?>(null) }
    var radioInk by remember { mutableStateOf<TextInkMetrics?>(null) }
    var songInk by remember { mutableStateOf<TextInkMetrics?>(null) }
    var playlistInk by remember(playlistName) { mutableStateOf<TextInkMetrics?>(null) }

    // 固定 2dp 的布局空隙看起来并不相等：模式名是中文回退字形，Radio 是自带拉丁字体，
    // 歌名又是另一套字号。用实际字形边界补偿第一处间距，使原先两处可见字形间隔一致；
    // 按用户要求，再把 Radio 和歌名相对“小众”整体上移 1dp。
    val modeToRadioGap = remember(
        hasStation, modeInk, radioInk, songInk, density
    ) {
        val modeMetrics = modeInk
        val radioMetrics = radioInk
        val titleMetrics = songInk
        if (!hasStation || modeMetrics == null || radioMetrics == null || titleMetrics == null) {
            1.dp
        } else {
            val modeRowHeight = maxOf(modeMetrics.heightPx, with(density) { 19.dp.toPx() })
            val radioRowHeight = maxOf(radioMetrics.heightPx, with(density) { 21.dp.toPx() })
            val modeRowOffset = (modeRowHeight - modeMetrics.heightPx) / 2f
            val radioRowOffset = (radioRowHeight - radioMetrics.heightPx) / 2f
            val modeBottomSpace = modeRowOffset + modeMetrics.heightPx - modeMetrics.bottomPx
            val radioTopSpace = radioRowOffset + radioMetrics.topPx
            val radioBottomSpace = radioRowOffset + radioRowHeight - radioMetrics.bottomPx
            val titleTopSpace = titleMetrics.topPx
            val lowerVisibleGap = with(density) { 2.dp.toPx() } + radioBottomSpace + titleTopSpace
            with(density) {
                (lowerVisibleGap - modeBottomSpace - radioTopSpace - 1.dp.toPx())
                    .coerceAtLeast(0f)
                    .toDp()
            }
        }
    }

    // 用真实字形边界来对齐顶部：小众的可见字形上沿距毛玻璃卡片顶边 14dp，
    // 与文字组左侧 14dp 内边距相等。正常歌单卡仍沿用原来的 9dp 顶边距。
    val modeHeaderTopInset = remember(hasStation, modeInk, playlistInk, density) {
        if (!hasStation) {
            // 用户 2026-10-31：普通歌单卡头部从 9dp 下移到 14dp —— 与「红心 Radio」头部
            // 同一顶边距，"全部音乐"那行不再顶着卡片上沿。
            val metrics = playlistInk
            if (metrics == null) 14.dp else with(density) {
                val rowHeightPx = maxOf(metrics.heightPx, 24.dp.toPx())
                (14.dp.toPx() - (rowHeightPx - metrics.heightPx) / 2f - metrics.topPx)
                    .coerceAtLeast(0f).toDp()
            }
        } else {
            val metrics = modeInk
            if (metrics == null) {
                14.dp
            } else {
                val rowHeightPx = maxOf(metrics.heightPx, with(density) { 19.dp.toPx() })
                val textRowOffsetPx = (rowHeightPx - metrics.heightPx) / 2f
                with(density) {
                    (14.dp.toPx() - textRowOffsetPx - metrics.topPx)
                        .coerceAtLeast(0f)
                        .toDp()
                }
            }
        }
    }

    // 冷启动时播放器服务还没把队列交回来（通常 200~500ms），这一瞬间 hasMusic 是 false，
    // 卡片会先闪一张「在右上角添加音乐呦~」的空态 —— 用户明确反馈过这是 bug。
    // 给一段静默期：期内按正常卡面画，过了静默期确实没歌，才允许出空态提示。
    var settleOver by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1100)
        settleOver = true
    }
    val isLoggedOrRadio = switchPanelEnabled || activeRadioMode != null
    val showEmptyState = !isLoggedOrRadio && !hasMusic && (!expectQueueRestore || settleOver) && !radioLoading

    // 用户 2026-10-23：卡片"按不动、拖不动"了 —— liquify 只有在拿到 interaction
    // 时才会建触摸对象，scaleOnPress 才会真正生效（Liquify.kt: touch = interaction ?: …）。
    // 这里同时恢复按压回弹与液态拖动；consumesDrag = true 让按在卡片上的左右拖动
    // 由卡片自己吃掉，不再传给右边封面轨去翻页（用户 2026-10-23 第二个反馈）。
    // interactiveHighlight = false：手势照旧（gestureModifier 一直挂），但不再画
    // 指尖下的那团泛光 —— 用户说这套泛光他从没要求过。
    val pressInteraction = rememberInteractiveHighlight()

    Box(
        modifier
            .size(GlassCardSize)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                cardBounds = Rect(pos, coords.size.toSize())
            }
            .graphicsLayer {
                if (activeSourceId == "glass_card" && transitionProgress > 0f) {
                    alpha = (1f - (transitionProgress / 0.15f)).coerceIn(0f, 1f)
                }
            }
            .liquify(
                shape = RoundedCornerShape(24.dp),
                material = LocalGlassMaterial.current,
                backdrop = backdrop,
                shadow = null,
                interaction = pressInteraction,
                dragging = true,
                // 用户 2026-10-29：形变参数对齐 2026-10-16 快照 —— dragging=true +
                // stretching=true（按压均匀鼓起 + 沿拖动方向拉伸，松手弹簧回弹）。
                // scaleOnPress 必须保持 false：它会在 applyDragTransform 之后用均匀
                // dragScale 整体覆盖 scaleX/scaleY，把方向性拉伸盖掉 —— 之前
                // 「stretching=false + scaleOnPress=true」的组合就是「按得动、拖得动，
                // 但永远没有形变」的原因。形变期间玻璃背景层保持一次录制不再逐帧重录
                // （见 LiquifyNode 内注释），折射随玻璃刚性变形，不再透明闪烁。
                stretching = true,
                scaleOnPress = false,
                interactiveHighlight = false,
                consumesDrag = true,
                tracksConsumedDrags = false
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = true,
                onClick = {
                    val bounds = cardBounds ?: run {
                        val sizePx = with(density) { GlassCardSize.toPx() }
                        Rect(0f, 0f, sizePx, sizePx)
                    }
                    onOpenPlayer(
                        ContainerSourceSpec(
                            bounds = bounds,
                            cornerRadiusDp = 24.dp,
                            isCircle = false,
                            sourceId = "glass_card"
                        )
                    )
                }
            )
    ) {
        // 色韵波浪（照酷狗「电台色韵」的原版几何复刻：两张手绘波的形状在运行时生成，
        // 双色斜向叠层、7 秒一循环、播放推进/暂停冻结；颜色用 PocketTune 自己的封面取色）。
        // 彻底移除旧版杂乱的圆形光晕 RadioGlow，无论播放还是空状态均统一由波浪色韵纯粹呈现。
        ColorRhythmWave(
            accent = accent,
            isPlaying = isPlaying && !reduceMotion,
            modifier = Modifier.fillMaxSize()
        )

        if (showEmptyState) {
            // ----- 空状态：只提示添加音乐（避免与口味推荐文案重叠） -----
            // 用户 2026-10-23：空态里不要再出现「全部音乐」和它右边的切换符号 ——
            // 一首歌都没有的时候，歌单名和场景切换都没有意义，只剩提示和表情。
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 30.dp, end = 67.dp)
                    .height(44.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = "在右上角\n添加音乐呦~",
                    color = Color.Black,
                    fontSize = 12.5.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = aospCjkFontFamily(),
                    textAlign = TextAlign.Start
                )
            }
            Image(
                painter = painterResource(R.drawable.music_prompt_emoji),
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 30.dp, end = 4.dp)
                    .size(44.dp)
                    .offset(x = (-10).dp)
            )

            // 底部行（保留播放按钮）
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.Bottom
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Waveform(
                        isPlaying = isPlaying,
                        color = accent,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(width = 44.dp, height = 38.dp)
                            .clip(CircleShape)
                            .background(pauseButtonColor),
                        contentAlignment = Alignment.Center
                    ) {
                        val tint = pauseGlyphColor
                        // 2026-11-04：与 HALCYON 竖屏页的暂停钮百分百同一套源码 ——
                        // FlClashElasticPress 弹性按压（stiffness=311 / ratio=0.593，
                        // growth=min(0.25, 16/边长)，轻点先鼓到 0.975 再回弹）+
                        // FlClashPlayPauseGlyph 450ms easeOutBack 三角⇄双竖条形变（过冲回转）。
                        // 唯一差别是尺寸（这里 16dp / HALCYON 页 30dp）；点击由弹性层接管，
                        // 原外层 clickable 已随之移除（避免双击事件源）。
                        FlClashElasticPress(modifier = Modifier.fillMaxSize(), onClick = { onTogglePlayPause() }) {
                            FlClashPlayPauseGlyph(
                                isPlaying = isPlaying,
                                color = tint,
                                contentDescription = if (isPlaying) "暂停" else "播放",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        } else {
            // ----- 正常卡面：歌单名 / 电台模式 / 律动条 / 播放钮，第一帧就画 -----
            // 用户 2026-10-28：以前静默期（队列还没恢复，hasMusic=false）这里什么都不画，
            // 冷启动头一秒是一张**没有字的空玻璃**。那是这张卡最不该缺的东西 ——
            // 歌单名、模式名、按钮都是本地参数，根本不需要等网络/队列。
            // 现在只有「歌名」这一行在没歌时换成同高度占位条，其余全部照常显示。
            Column(
                Modifier
                    .fillMaxSize()
                    // 电台模式按可见字形把“小众”上沿放在距卡片顶边 14dp；
                    // 普通歌单头图仍使用 9dp。底部律动条保持原位不跟着动。
                    .padding(start = 14.dp, end = 14.dp, top = modeHeaderTopInset, bottom = 13.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // 顶部：歌单名称/电台模式 + 切换按钮与竖向切歌歌名
                Column {
                    if (activeRadioMode != null) {
                        // 电台模式（用户 2026-10-22 指定版式，照酷狗原版）：
                        // 两行都用偏粗的圆体（Geource Sans）；「红心」后面紧跟模式图标，
                        // 「Radio」后面紧跟切换按钮——不是被 weight 推到最右边；
                        // 行距压紧（行高 = 字号 + 2），避免「红心 / Radio / 歌名」三行距离过大。
                        RadioModeHeading(activeRadioMode, reduceMotion) { metrics ->
                            if (modeInk != metrics) modeInk = metrics
                        }
                        // 用户 2026-10-23：模式名底边 → Radio 顶边，要等于
                        // Radio 底边 → 歌名顶边的间距。歌名那边是 Spacer(1dp) + padding top 1dp，
                        // 所以这里也放 2dp，两段一模一样。
                        Spacer(Modifier.height(modeToRadioGap))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            // 用户 2026-10-23：Radio、右边符号、下面的歌名三样整体再上移 2dp，
                            // 红心那一行保持不动。
                            modifier = Modifier.fillMaxWidth().offset(y = (-2).dp)
                        ) {
                            Text(
                                text = "Radio",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 20.sp,
                                    lineHeight = 22.sp,
                                    fontFamily = aospCjkFontFamily()
                                ),
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.2.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                onTextLayout = {
                                    val next = it.inkMetrics("Radio")
                                    if (radioInk != next) radioInk = next
                                }
                            )
                            // 用户 2026-10-23：符号要贴近「Radio」的 O。
                            Spacer(Modifier.width(2.dp))
                            RadioSwitchButton(
                                isSwitchMode = isSwitchMode,
                                onClick = onToggleSwitchMode,
                                // 跟 20sp 的「Radio」同高，箭头才不会显小。
                                size = 21.dp,
                                enabled = switchPanelEnabled
                            )
                        }
                    } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = playlistName.ifBlank { stringResource(R.string.home_all_music) },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 14.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = {
                                val next = it.inkMetrics(it.layoutInput.text.text)
                                if (playlistInk != next) playlistInk = next
                            },
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(6.dp))
                        RadioSwitchButton(
                            isSwitchMode = isSwitchMode,
                            onClick = onToggleSwitchMode,
                            size = 24.dp,
                            enabled = switchPanelEnabled
                        )
                    }
                    }
                    // 用户 2026-10-31：歌名行下移到「红心 Radio」版式里歌名所在的同一档
                    // （模式行+Radio 行两行的位置，普通卡没有第二行，用 18dp 空档补齐：
                    // 14 + 名行19 + 18 + 标题padding4 ≈ Radio 的 14+19+2+21-2+1 = 55dp）。
                    Spacer(Modifier.height(if (activeRadioMode != null) 1.dp else 18.dp))
                    AnimatedContent(
                        // 跟随上面 Radio 行一起上移 2dp（电台模式），普通歌单卡不动。
                        modifier = Modifier
                            .offset(y = if (activeRadioMode != null) (-2).dp else 0.dp),
                        // 空队列显示默认封面时，这一行显示「根据你的听歌口味推荐」；
                        // 有歌曲时暂停也保留歌名（用户 2026-10-29）。
                        targetState = when {
                            hasMusic && radioTitle.isNotBlank() -> radioTitle
                            // 用户 2026-10-29：只要现在没有真实封面图（默认封面）就显示口味提示，
                            // 不再死认"队列为空"——有队列但整批都没有封面时，这行以前是空的。
                            state.artworkPath.isNullOrBlank() || defaultCoversOnly -> tasteHint
                            else -> null
                        },
                        transitionSpec = {
                            val inDuration = if (reduceMotion) 0 else 280
                            val outDuration = if (reduceMotion) 0 else 260
                            ((slideInVertically(tween(inDuration)) { it } + fadeIn(tween(inDuration))) togetherWith
                                (slideOutVertically(tween(outDuration)) { -it } + fadeOut(tween(outDuration))))
                                .using(SizeTransform(clip = false))
                        },
                        label = "radioSongTitle"
                    ) { titleText ->
                        if (titleText == null) {
                            return@AnimatedContent
                        }
                        // 用户 2026-10-29：默认封面的口味提示固定显示，不再走马灯；
                        // 真歌名照旧按需跑马灯（每轮先停 2 秒）。
                        val isTasteHint = titleText == tasteHint
                        RadioSongTitle(
                            text = titleText,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight(500)),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            // 用户 2026-10-29：走马灯统一节奏 —— 每滚完一轮先停 2 秒再滚下一轮
                            // （原来只有口味提示会停，普通长歌名是一直不停地滚）。
                            holdMs = 2000L,
                            fixed = isTasteHint,
                            scrolling = isPlaying && !reduceMotion,
                            finishCycleOnPause = true,
                            // 用户 2026-10-30：视口向左扩出的缓冲带宽度，与上面的节点加宽值一致。
                            marqueeGutter = 8.dp,
                            onTextLayout = { result ->
                                // 口味提示不参与「Radio ↔ 歌名」的字形对齐，避免把既有行距带动。
                                if (!isTasteHint && titleText == radioTitle) {
                                    val next = result.inkMetrics(radioTitle)
                                    if (songInk != next) songInk = next
                                }
                            },
                            // 电台模式下把歌名上下留白收到很小：
                            // 用户 2026-10-22/23 觉得「Radio」和歌名之间太松，但要留一点缝。
                            modifier = Modifier.padding(
                                top = if (activeRadioMode != null) 1.dp else 4.dp,
                                bottom = if (activeRadioMode != null) 2.dp else 4.dp
                            )
                        )
                    }
                }

                // 底部：9 根跳动音律条 + 播放/暂停圆钮
                Row(verticalAlignment = Alignment.Bottom) {
                    Waveform(
                        isPlaying = isPlaying,
                        color = accent,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(width = 44.dp, height = 38.dp)
                            .clip(CircleShape)
                            .background(pauseButtonColor),
                        contentAlignment = Alignment.Center
                    ) {
                        val tint = pauseGlyphColor
                        // 2026-11-04：与 HALCYON 竖屏页的暂停钮百分百同一套源码 ——
                        // FlClashElasticPress 弹性按压（stiffness=311 / ratio=0.593，
                        // growth=min(0.25, 16/边长)，轻点先鼓到 0.975 再回弹）+
                        // FlClashPlayPauseGlyph 450ms easeOutBack 三角⇄双竖条形变（过冲回转）。
                        // 唯一差别是尺寸（这里 16dp / HALCYON 页 30dp）；点击由弹性层接管，
                        // 原外层 clickable 已随之移除（避免双击事件源）。
                        FlClashElasticPress(modifier = Modifier.fillMaxSize(), onClick = { onTogglePlayPause() }) {
                            FlClashPlayPauseGlyph(
                                isPlaying = isPlaying,
                                color = tint,
                                contentDescription = if (isPlaying) "暂停" else "播放",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 9 根随 ExoPlayer FFT 跳动的真音频律动条（源自 ShiYin Waveform）：
 * - 连接 SpectrumBus.levels 实时音频幅度。
 * - 播放时起伏跳跃，暂停时平滑衰减归零。
 * - 颜色与封面主色调联动。
 */
/** False when Home header is scrolled offscreen or covered by the full-screen Player. */
internal val LocalHomeHeaderActive = compositionLocalOf { true }

@Composable
private fun Waveform(isPlaying: Boolean, color: Color, modifier: Modifier = Modifier) {
    val barCount = 9
    val headerActive = LocalHomeHeaderActive.current
    val display = remember { FloatArray(barCount) }
    val redrawTick = remember { mutableFloatStateOf(0f) }
    var visible by remember { mutableStateOf(isPlaying) }
    val playing by rememberUpdatedState(isPlaying)

    LaunchedEffect(visible, headerActive) {
        if (!visible || !headerActive) return@LaunchedEffect
        while (true) {
            withFrameNanos { redrawTick.floatValue += 1f }
            if (!playing && display.all { it < 0.01f }) {
                visible = false
            }
        }
    }

    val reveal = remember { Animatable(1f) }
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(isPlaying) {
        if (!started) {
            started = true
            return@LaunchedEffect
        }
        if (isPlaying) {
            reveal.snapTo(0f)
            visible = true
            reveal.animateTo(1f, tween(400, easing = FastOutSlowInEasing))
        }
    }

    if (!visible) {
        Row(modifier.height(22.dp)) {}
        return
    }

    // An FFT burst must not invalidate the whole glass card or schedule a second draw
    // between display frames. A single isolated layer samples the latest 48 bins once.
    Spacer(
        modifier.height(22.dp).graphicsLayer().drawBehind {
            @Suppress("UNUSED_EXPRESSION")
            redrawTick.floatValue
            val levels = SpectrumBus.levels.value
            val revealFraction = reveal.value
            val barW = 4.dp.roundToPx().toFloat()
            val step = barW + 3.dp.roundToPx()
            val corner = CornerRadius(barW / 2f, barW / 2f)
            val rtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
            for (i in 0 until barCount) {
                var peak = 0f
                if (isPlaying && headerActive) {
                    for (bin in i * levels.size / barCount until (i + 1) * levels.size / barCount) {
                        peak = maxOf(peak, levels[bin])
                    }
                }
                val target = peak.coerceIn(0f, 1f)
                val k = if (target > display[i]) 0.5f else if (isPlaying) 0.18f else 0.12f
                display[i] += (target - display[i]) * k
                val v = display[i]
                val barDp = (2f + 20f * kotlin.math.sqrt(v.coerceIn(0f, 1f))) * revealFraction
                val height = size.height * (barDp / 22f).coerceIn(0f, 1f)
                drawRoundRect(
                    color = color.copy(alpha = if (isPlaying) 0.9f * revealFraction
                        else 0.45f * (v * 20f).coerceIn(0f, 1f)),
                    topLeft = Offset(if (rtl) size.width - barW - i * step else i * step, size.height - height),
                    size = Size(barW, height),
                    cornerRadius = corner
                )
            }
        }
    )
}

/**
 * 默认封面主题色（未添加音乐/无封面时使用）：
 * 由品牌默认渐变封面（亮色：#E5DEFF 浅粉 -> #9CF1F1 浅青蓝；暗色：#433587 深紫蓝 -> #004F51 深青）
 * 经与真实封面相同的 HSV 规则提取出清新天青（亮色）与深邃青蓝（暗色）。
 * 保证新用户刚进去时，卡片底部的光晕、波浪、播放/暂停圆钮以及旋律条均与默认封面完全呼应，绝不呈现突兀黑色。
 */
@Composable
internal fun defaultCoverAccentColor(): Color {
    val isLight = LocalCatalogColors.current.isLight
    return remember(isLight) {
        val hsv = FloatArray(3)
        if (isLight) {
            // 亮色默认封面（#E5DEFF 浅粉紫 -> #9CF1F1 浅青蓝）：提取出清新明朗的浅天青色
            android.graphics.Color.colorToHSV(android.graphics.Color.rgb(192, 231, 248), hsv)
            hsv[1] = 0.38f
            hsv[2] = 0.95f
        } else {
            // 暗色默认封面（#433587 深紫蓝 -> #004F51 深青）：提取出深邃有光泽的青蓝色
            android.graphics.Color.colorToHSV(android.graphics.Color.rgb(33, 66, 108), hsv)
            hsv[1] = 0.62f
            hsv[2] = 0.78f
        }
        Color(android.graphics.Color.HSVToColor(hsv))
    }
}

/**
 * 播放/暂停形变图标（三角形 ↔ 双暂停条）。
 */
@Composable
internal fun PlayPauseMorphIcon(progress: Float, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val t = progress.coerceIn(-0.04f, 1.04f)
        val unitX = size.width / 24f
        val unitY = size.height / 24f
        val playStrokeWidth = 3f
        val pauseStrokeWidth = 3f
        val strokeWidth = (playStrokeWidth + (pauseStrokeWidth - playStrokeWidth) * t) * unitX

        fun x(from: Float, to: Float) = (from + (to - from) * t) * unitX
        fun y(from: Float, to: Float) = (from + (to - from) * t) * unitY

        val leftBar = Path().apply {
            moveTo(x(6f, 8.25f), y(3.3f, 5.25f))
            lineTo(x(21f, 8.25f), y(12f, 12f))
            lineTo(x(6f, 8.25f), y(20.7f, 18.75f))
        }
        val rightBar = Path().apply {
            moveTo(x(6f, 15.75f), y(20.7f, 18.75f))
            lineTo(x(6f, 15.75f), y(12f, 12f))
            lineTo(x(6f, 15.75f), y(3.3f, 5.25f))
        }
        val stroke = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        drawPath(leftBar, color, style = stroke)
        drawPath(rightBar, color, style = stroke)
    }
}

/**
 * 光晕：两团重叠柔光，播放时随相位缓慢流动呼吸；暂停时冻结相位。
 */
@Composable
private fun RadioGlow(color: Color, playing: Boolean, modifier: Modifier = Modifier) {
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var previous = withFrameNanos { it }
        while (isActive) {
            withFrameNanos { now ->
                phase.floatValue = (phase.floatValue + (now - previous) / 1_000_000_000f * 0.40f) % (2f * PI.toFloat())
                previous = now
            }
        }
    }
    Canvas(
        modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.Transparent, 0.42f to Color.Transparent,
                        0.65f to Color.White, 1f to Color.White
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
    ) {
        val p = phase.floatValue
        val h = size.height
        val w = size.width
        drawRect(
            Brush.verticalGradient(
                listOf(Color.Transparent, color.copy(alpha = 0.13f)),
                startY = h * 0.48f,
                endY = h
            )
        )
        for (i in 0..1) {
            val t = p + i * 2.4f
            val center = Offset(w * (0.38f + 0.25f * sin(t)), h * (0.82f + 0.08f * sin(t + 1.1f)))
            scale(scaleX = 1.65f, scaleY = 0.72f, pivot = center) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(color.copy(alpha = if (i == 0) 0.46f else 0.26f), Color.Transparent),
                        center = center,
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = center
                )
            }
        }
    }
}


/**
 * 电台模式切换按钮（⇄）。
 *
 * 用户 2026-10-22：不要按钮底下那圈灰黑色圆形「阴影」，所以常态完全不铺底色，
 * 只有面板展开时才给一层很淡的主色高亮；点击热区仍按 size 撑满。
 */
@Composable
private fun RadioSwitchButton(
    isSwitchMode: Boolean,
    onClick: () -> Unit,
    size: Dp,
    enabled: Boolean = true
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            // 用户 2026-10-31：面板展开时不再给按钮铺那层主色圆底 —— 用户看到的就是
            // 「点一下底下冒出一个蓝圈」。常态与展开态都不铺色（2026-10-22 的老规矩）。
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // 用户 2026-10-23：符号「颜色深浅不一」，深的那几处就是箭头和杆重叠的
        // 半透明像素叠加。这里改成永远不透明（亮色主题纯黑 / 暗色主题纯白）。
        val glyphColor = if (LocalCatalogColors.current.isLight) Color.Black else Color.White
        // 用户 2026-10-23 给的图标：Font Awesome 7「arrow-right-arrow-left」实心版，
        // viewBox 640×640。之前手绘的两条杆+箭头他嫌丑，这里直接按原 path 数据渲染，
        // 不再自己调笔宽/箭头比例。
        val glyphPath = remember { swapArrowsGlyphPath() }
        Canvas(Modifier.size(size * 0.72f)) {
            val glyphScale = this.size.width / 640f
            withTransform({ scale(glyphScale, glyphScale, pivot = Offset.Zero) }) {
                drawPath(glyphPath, glyphColor)
            }
        }
    }
}


/** 只替换顶行。名称和图标共用同一个淡出/淡入进度，下面的 Radio 不参与动画。 */
@Composable
private fun RadioModeHeading(
    mode: RadioMode,
    reduceMotion: Boolean,
    onMeasured: (TextInkMetrics) -> Unit
) {
    var displayed by remember(reduceMotion) { mutableStateOf(mode) }
    var transitioning by remember(reduceMotion) { mutableStateOf(false) }
    // 首帧和滚动期间不创建动画、协程或额外图层。连续选台从当前透明度接续，不排队。
    val fade = if (!reduceMotion && (displayed != mode || transitioning)) {
        val opacity = remember { Animatable(1f) }
        LaunchedEffect(mode) {
            transitioning = true
            if (displayed != mode) {
                opacity.animateTo(0f, tween(150, easing = FastOutLinearInEasing))
                displayed = mode
            }
            opacity.animateTo(1f, tween(190, easing = LinearOutSlowInEasing))
            transitioning = false
        }
        Modifier.graphicsLayer { alpha = opacity.value }
    } else Modifier

    val visibleMode = if (reduceMotion) mode else displayed
    val label = remember(visibleMode) { visibleMode.title.removeSuffix("Radio").trim() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().then(fade)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 20.sp,
                lineHeight = 22.sp,
                fontFamily = aospCjkFontFamily()
            ),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { onMeasured(it.inkMetrics(label)) },
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(Modifier.width(3.dp))
        RadioModeIcon(mode = visibleMode, modifier = Modifier.size(19.dp), cardHeader = true)
    }
}

private data class TextInkMetrics(
    val heightPx: Float,
    val topPx: Float,
    val bottomPx: Float
)

private fun TextLayoutResult.inkMetrics(text: String): TextInkMetrics {
    val index = text.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
    val lastIndex = text.indexOfLast { !it.isWhitespace() }.coerceAtLeast(0)
    val first = getBoundingBox(index)
    val last = getBoundingBox(lastIndex)
    return TextInkMetrics(size.height.toFloat(), first.top, last.bottom)
}

/**
 * 首页电台卡的歌名：长歌名左右跑马灯。
 *
 * 用户 2026-10-23：长歌名要在左右两条**淡化带**之间滑过去——左边滑到淡化带里就消失，
 * 右边再从淡化带里出来；短的歌名保持静止、不加渐隐。
 * 做法与「我的」页昵称 [com.pocket.tune.ui.profile.MarqueeName] 一致：
 * 先量真实文字宽度判断是否溢出，溢出才跑；两端用 DstIn 渐变做淡化带。
 *
 * 用户 2026-10-29 第一版：默认封面那行「根据你的听歌口味推荐」要先静止 [holdMs] 毫秒再开始滚。
 * 用户 2026-10-29 最终要求：这行改成**固定不动**（不要走马灯），所以改由 [fixed] 控制 ——
 * [fixed] = true 时永不滚动，宽度差一点点就按实测宽度整体微缩，保证整句完整显示。
 */
@Composable
internal fun RadioSongTitle(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    holdMs: Long = 0L,
    fixed: Boolean = false,
    /**
     * 用户 2026-10-30：走马灯视口向左扩出的「缓冲带」宽度（走马灯场景传 12dp，默认 0）。
     * 扩展与补偿全部在本函数内部完成：视口 Box 左移 gutter、宽度加 gutter，文字用
     * 同值的 start 内边距补回——静止位置与「Radio」标题完全对齐。默认 0 = 旧布局
     * （裁切线贴着第一个字，无左淡化带），另一处 fixed 文案调用不受影响。
     */
    marqueeGutter: Dp = 0.dp,
    softVerticalEdges: Boolean = marqueeGutter > 0.dp,
    alwaysActive: Boolean = false,
    scrolling: Boolean = true,
    finishCycleOnPause: Boolean = false,
    changingCapsuleWidth: Boolean = false,
    onTextLayout: (TextLayoutResult) -> Unit = {}
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val textWidthPx = remember(measurer, text, style) {
        measurer.measure(
            text = AnnotatedString(text),
            style = style,
            maxLines = 1,
            softWrap = false
        ).size.width.toFloat()
    }
    val viewportWidth = remember { mutableIntStateOf(0) }
    val realOverflow by remember(textWidthPx) {
        derivedStateOf {
            val width = viewportWidth.intValue
            width > 0 && textWidthPx > width + 1f
        }
    }
    Box(modifier.fillMaxWidth().onSizeChanged { viewportWidth.intValue = it.width }) {
        // 真实溢出才画两端淡化带 + 才滚动；fixed 的固定文案永远不动。
        val overflow = !fixed && realOverflow
        // 固定文案塞不下时整体等比微缩（最多缩到 0.8），绝不切掉尾巴、更不改回走马灯。
        val displayStyle = if (fixed && realOverflow && textWidthPx > 0f) {
            val scale = (viewportWidth.intValue / textWidthPx).coerceIn(0.8f, 1f)
            style.copy(fontSize = (style.fontSize.value * scale).sp)
        } else {
            style
        }
        val gap = 24.dp
        val travelPx = textWidthPx + with(density) { gap.toPx() }
        val headerActive = alwaysActive || LocalHomeHeaderActive.current
        // Defer the marquee position to placement so scrolling text can reuse its composition.
        val offsetPx: () -> Float = if (!overflow) {
            { 0f }
        } else if (finishCycleOnPause) {
            val latestScrolling by rememberUpdatedState(scrolling)
            // Keep the phase when Home leaves its drawable range, or when an island
            // collapses. Cancelling the job stops frame work without snapping the text.
            val offsetAnim = remember(text, travelPx) { Animatable(0f) }
            LaunchedEffect(headerActive, text, travelPx) {
                if (!headerActive) return@LaunchedEffect
                val speedPx = with(density) { 22.dp.toPx() }
                val wholeLapMs = ((travelPx / speedPx) * 1000f).roundToInt().coerceIn(4500, 20_000)
                var firstLap = true
                while (true) {
                    val lapInProgress = offsetAnim.value < -0.001f
                    if (!latestScrolling && (!lapInProgress || firstLap)) {
                        firstLap = true
                        snapshotFlow { latestScrolling }.first { it }
                    }
                    if (!lapInProgress) {
                        val waitMs = if (firstLap) 400L else holdMs
                        if (waitMs > 0L) {
                            // A pause during the hold cancels that pending lap immediately.
                            val paused = kotlinx.coroutines.withTimeoutOrNull(waitMs) {
                                snapshotFlow { latestScrolling }.first { !it }
                                true
                            } == true
                            if (paused || !latestScrolling) {
                                firstLap = true
                                continue
                            }
                        }
                    }
                    firstLap = false
                    val remaining = (1f + offsetAnim.value / travelPx).coerceIn(0f, 1f)
                    offsetAnim.animateTo(
                        targetValue = -travelPx,
                        animationSpec = tween((wholeLapMs * remaining).roundToInt().coerceAtLeast(1), easing = LinearEasing)
                    )
                    offsetAnim.snapTo(0f)
                }
            }
            offsetAnim::value
        } else if (!headerActive) {
            { 0f }
        } else if (!scrolling) {
            { 0f }
        } else {
            // 速度固定（22dp/s），这样长歌名只是跑得久一点，不会忽快忽慢。
            val speedPx = with(density) { 22.dp.toPx() }
            val durationMs = ((travelPx / speedPx) * 1000f).roundToInt().coerceIn(4500, 20_000)
            val transition = rememberInfiniteTransition(label = "radioSongTitleMarquee")
            val position = transition.animateFloat(
                initialValue = 0f,
                targetValue = -travelPx,
                animationSpec = if (holdMs > 0L) {
                    // 先原地停 holdMs，再用线性速度跑完整段；整轮结束瞬间回到起点（两份文字
                    // 首尾相接，所以重启动那一帧看不出跳变），于是每轮之间都有停顿。
                    val hold = holdMs.toInt()
                    val totalMs = durationMs + hold
                    infiniteRepeatable<Float>(
                        animation = keyframes<Float> {
                            durationMillis = totalMs
                            0f at 0
                            0f at hold
                            -travelPx at totalMs using LinearEasing
                        },
                        repeatMode = RepeatMode.Restart
                    )
                } else {
                    infiniteRepeatable<Float>(
                        animation = tween<Float>(durationMs, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    )
                },
                label = "radioSongTitleOffset"
            )
            position::value
        }
        // 用户 2026-10-30（第三轮，最终实现）：裁切线整体左移 [marqueeGutter]（走马灯场景
        // 传 12dp）—— 视口在本函数内部向左扩一条缓冲带（Box 左移 gutter、宽度加 gutter），
        // 裁切线、左淡化带、边缘模糊全部退进带里；文字用同值的 start 内边距原样补回，
        // 静止位置与「Radio」标题一字不差（-12 与 +12 是本函数内的一对补偿，永不错位）。
        // 滑出去的字在缓冲带里"又淡又糊"地溶解，最后在离字 12dp 处才被裁掉。
        // 右侧淡化带（16dp + 模糊）不动。循环重启的接缝不受影响：两份文字之间有 24dp
        // 空档，重启那一帧第二份的头正好落在第一份头的位置，画面本来就不跳。
        val gutterPx = with(density) { marqueeGutter.toPx() }
        val fadeWidth = 16.dp
        // 竖向淡化带（原挂在 AnimatedContent 上）挪进视口本体，跟着缓冲带一起左移，
        // 几何与原来完全一致；只在走马灯场景启用，固定文案（gutter = 0）保持原样不加。
        val verticalEdges = if (softVerticalEdges) {
            Modifier.softVerticalEdges(edgeHeight = 4.dp, blurRadius = 2.dp)
        } else {
            Modifier
        }
        // 用户 2026-10-30（第二轮）：在淡化带之上叠「私人专属好歌」等横滑轨道同款的
        // 边缘模糊（edgeBlur 横向渐次高斯，API 33+ 生效；旧系统自动跳过）。
        // extent 20dp：在缓冲带（12dp）里强度最高，到文字起笔处（12dp + edgeBlur 内置
        // 9dp 缓冲 = 21dp > 20dp）正好归零，第一个字一点不会被糊到。
        // 短歌名/固定文案没有淡化带，也不叠模糊。
        val marqueeEdgeBlur = if (realOverflow && !fixed) {
            // The capsule changes width on every spring frame. Let Compose own
            // this effect layer rather than recording an extra pair of layers.
            Modifier.edgeBlur(horizontal = true, extent = 16.dp, useManagedLayer = changingCapsuleWidth)
        } else {
            Modifier
        }
        Box(
            Modifier
                .layout { measurable, constraints ->
                    val gutter = gutterPx.roundToInt()
                    val extended = constraints.maxWidth + gutter
                    val child = measurable.measure(constraints.copy(minWidth = extended, maxWidth = extended))
                    layout(constraints.maxWidth, child.height) { child.placeRelative(-gutter, 0) }
                }
                .clipToBounds()
                .then(verticalEdges)
                .then(marqueeEdgeBlur)
                .then(if (overflow) Modifier.graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                } else Modifier)
                .drawWithCache {
                    val mask = if (overflow && size.width > 0f) {
                        val w = size.width
                        val f = (fadeWidth.toPx() / w).coerceIn(0.02f, 0.3f)
                        val stops = mutableListOf<Pair<Float, Color>>()
                        if (gutterPx > 0f) {
                            // 左淡化带：缓冲带里从全透明渐到全清晰。用户 2026-10-30：100% 清晰点
                            // 留 1dp 余量——淡化和模糊在第一个字起笔之前就完全结束，刚好不碰字。
                            val clearAtPx = (gutterPx - 1.dp.toPx()).coerceAtLeast(1f)
                            stops += 0f to Color.Transparent
                            stops += (clearAtPx / w).coerceIn(0.01f, 0.3f) to Color.Black
                        } else {
                            stops += 0f to Color.Black
                        }
                        stops += (1f - f) to Color.Black
                        stops += 1f to Color.Transparent
                        Brush.horizontalGradient(*stops.toTypedArray())
                    } else null
                    onDrawWithContent {
                        drawContent()
                        if (mask != null) drawRect(mask, blendMode = BlendMode.DstIn)
                    }
                }
        ) {
            if (!overflow) {
                Text(
                    text = text,
                    style = displayStyle,
                    color = color,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    onTextLayout = onTextLayout,
                    // Only resize the clipping viewport. Keep the one-line text at
                    // natural width so a spring tick does not reflow its paragraph.
                    modifier = Modifier.padding(start = marqueeGutter).then(
                        if (changingCapsuleWidth) Modifier.wrapContentWidth(Alignment.Start, unbounded = true)
                        else Modifier
                    )
                )
            } else {
                // 关键：父容器只有卡片宽（~124dp）。用 Row 会把第二份文本挤成 0 宽 ——
                // 表现就是歌名滑到左边后先空一段、再从左边「啪」一下冒出来。
                // 自定义 Layout 用无约束测量两份文本，行宽仍是视口宽（外层 clipToBounds 负责裁切），
                // 两份文本首尾相接，才会像正常跑马灯一样从右边连续滑进来。
                Layout(
                    modifier = Modifier.offset { IntOffset(offsetPx().roundToInt() + gutterPx.roundToInt(), 0) },
                    content = {
                        Text(
                            text = text,
                            style = style,
                            color = color,
                            maxLines = 1,
                            softWrap = false,
                            onTextLayout = onTextLayout
                        )
                        Spacer(Modifier.width(gap))
                        Text(
                            text = text,
                            style = style,
                            color = color,
                            maxLines = 1,
                            softWrap = false,
                            onTextLayout = onTextLayout
                        )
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

/**
 * 用户 2026-10-23 提供的图标：Font Awesome 7.3.1「arrow-right-arrow-left」实心版。
 * 源文件 arrow-right-arrow-left-solid-full.svg，viewBox 640×640；
 * 直接保留原始 path 数据（不是手绘近似），缩放到 640 单位坐标系后绘制。
 * License: Font Awesome Free License（图标可免费商用，需保留归属）。
 */
private fun swapArrowsGlyphPath(): Path = PathParser().parsePathString(
    "M566.6 214.6L470.6 310.6C458.1 323.1 437.8 323.1 425.3 310.6C412.8 298.1 " +
        "412.8 277.8 425.3 265.3L466.7 224L96 224C78.3 224 64 209.7 64 192C64 174.3 " +
        "78.3 160 96 160L466.7 160L425.3 118.6C412.8 106.1 412.8 85.8 425.3 73.3C437.8 " +
        "60.8 458.1 60.8 470.6 73.3L566.6 169.3C579.1 181.8 579.1 202.1 566.6 214.6z" +
        "M169.3 566.6L73.3 470.6C60.8 458.1 60.8 437.8 73.3 425.3L169.3 329.3C181.8 " +
        "316.8 202.1 316.8 214.6 329.3C227.1 341.8 227.1 362.1 214.6 374.6L173.3 416L544 " +
        "416C561.7 416 576 430.3 576 448C576 465.7 561.7 480 544 480L173.3 480L214.7 " +
        "521.4C227.2 533.9 227.2 554.2 214.7 566.7C202.2 579.2 181.9 579.2 169.4 566.7z"
).toPath()
