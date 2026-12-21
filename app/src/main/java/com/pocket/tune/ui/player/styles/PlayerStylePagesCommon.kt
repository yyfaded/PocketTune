package com.pocket.tune.ui.player.styles

import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.composed
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hakim.liquify.Backdrop
import com.hakim.liquify.catalog.ui.LocalCatalogColors
import com.hakim.liquify.catalog.ui.components.LiquidSlider
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.liquify
import com.hakim.liquify.material.GlassMaterial
import com.hakim.liquify.material.LocalGlassMaterial
import com.kyant.shapes.Capsule
import com.pocket.tune.RadioSongTitle
import com.pocket.tune.data.repo.AppAppearanceSettings
import com.pocket.tune.data.repo.playerFlowKind
import com.pocket.tune.ui.components.defaultCoverGradient
import com.pocket.tune.ui.components.formatTime
import com.pocket.tune.ui.player.PlayerMoreMenuButton
import com.pocket.tune.ui.player.LocalStylePreviewPlayback
import com.pocket.tune.ui.player.LocalStylePreviewBackgroundReady
import com.pocket.tune.ui.player.LocalStylePreviewScale
import com.pocket.tune.ui.player.ScrollingNameLine
import com.pocket.tune.ui.player.flow.FlowBackdrop
import com.pocket.tune.ui.player.PlayerAmbientBackdrop
import com.pocket.tune.ui.theme.aospCjkFontFamily

/**
 * 三个从 Halcyon（Apache-2.0，参考项目源码\Halcyon）移植的**竖屏**播放页样式共用的小组件。
 *
 * 样式取值（与 SettingsStore.playerStyle 对齐）：
 *   0 经典封面墙 / 1 竖屏视频（见 PlayerStylePickerPage.kt）
 *   2-8 横屏样式（LandscapePlayerStyles.kt，另一个 AI 维护 —— 取值必须避开）
 *   9 HALCYON / 10 Apple Music / 11 沉浸歌词（本包三个页面文件，均为竖屏）
 */

internal const val PlayerStyleHalcyon = 9
internal const val PlayerStyleAppleMusic = 10
internal const val PlayerStyleImmersiveLyrics = 11

/** 三个竖屏移植样式统一判断（PlayerScreen 的分支与方向锁定用）。 */
internal fun isPortraitHalcyonStyle(style: Int): Boolean =
    style == PlayerStyleHalcyon || style == PlayerStyleAppleMusic || style == PlayerStyleImmersiveLyrics

/**
 * 新样式页的内容墨色：与经典页顶栏同一套判断 ——
 * 「标准卡片」材质（无模糊无折射）在浅色目录底上用深墨，其余（模糊封面暗底）用白。
 */
@Composable
internal fun stylePageContentColor(): Color {
    val material = LocalGlassMaterial.current
    val isCardMode = material.blurRadius == 0.dp && material.refractionHeight == 0.dp
    return if (isCardMode && LocalCatalogColors.current.isLight) Color(0xFF1C1B1F) else Color.White
}

/**
 * 圆形液态玻璃图标按钮：配方与经典页 [GlassPlayButton] 完全一致
 * （liquify 圆形 + 按压膨大 1.15 + shadow = null，白底可见度靠折射高光，绝不加黑阴影）。
 */
@Composable
internal fun GlassIconButton(
    onClick: () -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    contentColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interaction = rememberInteractiveHighlight()
    val glassMaterial = LocalGlassMaterial.current
    val iconColor = contentColor ?: stylePageContentColor()
    Box(
        modifier = modifier
            .liquify(
                shape = CircleShape,
                material = glassMaterial,
                backdrop = backdrop,
                interaction = interaction,
                dragging = true,
                stretching = false,
                interactiveHighlight = false,
                shadow = null,
                layerBlock = {
                    val pressScale = 1f + 0.15f * interaction.pressProgress
                    scaleX = pressScale
                    scaleY = pressScale
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/** 便捷重载：直接放一张资源矢量图标。 */
@Composable
internal fun GlassIconButton(
    iconRes: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    iconSize: Dp = 22.dp,
    contentColor: Color? = null,
    iconAlpha: Float = 0.92f
) {
    val color = contentColor ?: stylePageContentColor()
    GlassIconButton(
        onClick = onClick,
        backdrop = backdrop,
        modifier = modifier
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = color.copy(alpha = iconAlpha),
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * 新样式页统一的进度行：当前时间 ｜ 细进度条（封面主色纯色） ｜ 总时长。
 * 与经典页 GlassDunkBar 的滑条同配方（LiquidSlider + 按住暂停/松手回位继续），
 * **没有** Halcyon 那枚音质徽章（极高/MP3/扬声器，用户 2026-10-31 明确删掉）。
 */
@Composable
internal fun PlayerProgressRow(
    positionMs: Long,
    durationMs: Long,
    accent: Color,
    backdrop: Backdrop,
    onSeek: (Long) -> Unit,
    onScrubStart: () -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = Color.White,
    // 2026-11-07（丙3 任务2）：传 state.songId —— 切歌时横条从原位置平滑滑回 0，
    // 时间数字照旧即时切换。不传（默认）保持旧行为。
    songKey: Long = Long.MIN_VALUE,
    showTimes: Boolean = true,
    touchHeight: Dp = 36.dp,
    onScrubPosition: ((Long?) -> Unit)? = null
) {
    val total = durationMs.coerceAtLeast(1L).toFloat()
    val sample = LocalStylePreviewPlayback.current?.sample?.value ?: positionMs
    val progress = (sample.toFloat() / total).coerceIn(0f, 1f)
    // 丙3 任务2：切歌归零动画只作用于横条；时间数字用原始 progress 即时切换。
    val displayedProgress = rememberSongSwitchProgress(songKey, progress)
    var dragging by remember { mutableStateOf<Float?>(null) }
    val trackHeight by androidx.compose.animation.core.animateDpAsState(
        if (dragging != null) 9.5.dp else 4.5.dp,
        spring(dampingRatio = 0.85f, stiffness = 400f), label = "referenceSeekHeight"
    )
    val inPreview = LocalStylePreviewScale.current != null
    val density = androidx.compose.ui.platform.LocalDensity.current
    val glowColor = contentColor.toArgb()
    val trackColor = contentColor.copy(alpha = 0.19f).toArgb()
    val fillColor = accent.toArgb()
    Column(modifier) {
        Box(Modifier.fillMaxWidth().height(touchHeight)) {
            if (inPreview) {
                PreviewSeekTrackCanvas(
                    progress = dragging ?: displayedProgress,
                    trackHeight = trackHeight,
                    trackColor = contentColor.copy(alpha = 0.19f),
                    fillColor = contentColor.copy(alpha = 0.88f),
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { ctx -> GlowGlowProgressBar(ctx).apply {
                        shaderMode = GlowGlowProgressBar.ShaderMode.HIGH_END
                        trackHorizontalPaddingPx = 0f
                        headGlowAlpha = 1f
                    } },
                    update = { view ->
                        view.progressFraction = dragging ?: displayedProgress
                        view.glowColor = glowColor
                        view.trackColor = trackColor
                        view.fallbackProgressColor = fillColor
                        view.trackHeightPx = with(density) { trackHeight.toPx() }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                Box(Modifier.fillMaxSize().then(
                    if (durationMs > 0L) Modifier.referenceSeekGestures(
                        onStart = onScrubStart,
                        onUpdate = {
                            dragging = it
                            onScrubPosition?.invoke((it * total).toLong())
                        },
                        onFinish = { value ->
                            if (value != null) onSeek((value * total).toLong())
                            dragging = null
                            onScrubPosition?.invoke(null)
                            onScrubEnd()
                        }
                    ) else Modifier
                ))
            }
        }
        if (showTimes) Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween) {
            Text(formatTime(((dragging ?: progress) * total).toLong()), color = contentColor.copy(alpha = 0.72f), fontSize = 14.sp)
            Text(formatTime(durationMs), color = contentColor.copy(alpha = 0.72f), fontSize = 14.sp)
        }
    }
}

/** 预览卡片专用的纯 Compose 进度条（取代 LazyColumn 内的 AndroidView，支持整卡离屏硬件快照复用）。 */
@Composable
internal fun PreviewSeekTrackCanvas(
    progress: Float,
    trackHeight: Dp,
    trackColor: Color,
    fillColor: Color,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val th = trackHeight.toPx().coerceIn(1f, h)
        val top = (h - th) * 0.5f
        val r = androidx.compose.ui.geometry.CornerRadius(th * 0.5f, th * 0.5f)
        drawRoundRect(
            color = trackColor,
            topLeft = androidx.compose.ui.geometry.Offset(0f, top),
            size = androidx.compose.ui.geometry.Size(w, th),
            cornerRadius = r
        )
        val fillW = w * clamped
        if (fillW > 0.5f) {
            drawRoundRect(
                color = fillColor,
                topLeft = androidx.compose.ui.geometry.Offset(0f, top),
                size = androidx.compose.ui.geometry.Size(fillW.coerceAtLeast(th.coerceAtMost(w)), th),
                cornerRadius = r
            )
        }
    }
}

/**
 * 新样式页统一的背景层：封面模糊铺满 + 压暗（与经典页同一份 [PlayerAmbientBackdrop]），
 * 选了流光/绚丽歌词时按经典页同款规则让位并补画 [FlowBackdrop]。
 * 调用方在自己的根 Box 上挂 `.layerBackdrop(...)`，让页面里的玻璃控件采样这张背景。
 */
@Composable
internal fun StylePageBackground(
    artworkPath: String?,
    hasQueue: Boolean,
    defaultCoverVariant: Int,
    appearance: AppAppearanceSettings,
    isPlaying: Boolean,
    positionMs: Long,
    backgroundAlpha: Float,
    lowCostFlow: Boolean = false,
    paused: Boolean = false,
    modifier: Modifier = Modifier
) {
    val playerFlowStyle = playerFlowKind(appearance.flowPlayerStyle)
    val playerLight = MaterialTheme.colorScheme.surface.luminance() >= 0.5f
    if (LocalStylePreviewBackgroundReady.current != null) {
        if (playerFlowStyle == 0) {
            PlayerAmbientBackdrop(
                artworkPath, Color(0xFF1C1B1F), modifier,
                emptyGradient = defaultCoverGradient(defaultCoverVariant)
            )
        } else {
            FlowBackdrop(
                artworkPath.takeIf { hasQueue }, appearance, playerFlowStyle, isPlaying,
                positionMs = positionMs, light = playerLight, defaultCoverVariant = defaultCoverVariant,
                beautifulSpeed = appearance.flowPlayerBeautifulSpeed, modifier = modifier
            )
        }
        return
    }
    // 用户 2026-10-31：进播放页时 5 枚玻璃的高光"先弱后强跳一下"的根因 =
    // 流光层原来只在 backgroundProgress > 0.999f（展开完成的一瞬间）才整层出现 ——
    // 布景中途凭空多了一层内容，玻璃的折射/高光当场跳变。
    // 现在记住 alpha 走向：**进场（上升）从第一帧起就以完整强度铺流光** ——
    // 它与 MainActivity 根层那份像素重合，肉眼无感，但布景从第一帧就是最终状态，
    // 玻璃高光从亮相起就固定不变（页面的淡入淡出由内容层 alpha 负责，不受影响）；
    // **退场（下降）立刻撤掉本地流光**，让根层那份按既有节奏淡出接管 —— 退出观感与经典页一致。
    var lastBackgroundAlpha by remember { mutableStateOf(0f) }
    val entering = backgroundAlpha >= lastBackgroundAlpha
    SideEffect { lastBackgroundAlpha = backgroundAlpha }
    val showFlow = backgroundAlpha > 0f && (entering || backgroundAlpha > 0.999f)
    Box(modifier) {
        PlayerAmbientBackdrop(
            artworkPath = artworkPath,
            fallbackBase = Color(0xFF1C1B1F),
            emptyGradient = defaultCoverGradient(defaultCoverVariant),
            blurSupported = true,
            preblurForSampling = true,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (playerFlowStyle == 0) backgroundAlpha else 0f
                }
        )
        if (showFlow) {
            FlowBackdrop(
                path = artworkPath.takeIf { hasQueue },
                settings = appearance,
                style = playerFlowStyle,
                isPlaying = isPlaying,
                positionMs = positionMs,
                light = playerLight,
                defaultCoverVariant = defaultCoverVariant,
                lowCostBlur = lowCostFlow,
                // 2026-11-07（丙5 任务5）：本组件只服务播放器各样式页，用播放器那套速度。
                appleSpeed = appearance.flowPlayerAppleSpeed,
                beautifulSpeed = appearance.flowPlayerBeautifulSpeed,
                // 2026-11-07（丙5 任务2）：换样式新组合的实例等渲染器第一帧才淡入，
                // 苹果渲染器预热期的静态模糊源不再可见。
                waitRendererReady = true,
                paused = paused,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * 歌名/歌手两行：走马灯直接复用经典页的 [com.pocket.tune.ui.player.ScrollingNameLine]
 * （只有真超宽才循环，两端 16dp 淡化带收边 —— 用户 2026-10-31 要求三个新页面都用这一套）。
 * 标题与歌手共用 30dp/s 的同一速度，走起来整齐。
 */
@Composable
internal fun StyleMetaText(
    title: String,
    artist: String,
    viewport: Dp,
    contentColor: Color,
    titleFontSize: Int,
    artistFontSize: Int,
    artistAlpha: Float,
    align: Alignment = Alignment.Center,
    textAlign: androidx.compose.ui.text.style.TextAlign = androidx.compose.ui.text.style.TextAlign.Center,
    modifier: Modifier = Modifier
) {
    // 2026-11-07（丙3 任务1）：切歌时两行文字淡出→换内容→淡入（HALCYON / Apple Music /
    // 沉浸歌词三个样式共用本组件，一处补齐全覆盖）。alpha 只挂在 Column 上，布局零变化。
    FadeThroughSongMeta(key = "$title\n$artist", title = title, artist = artist) { alphaModifier, shownTitle, shownArtist ->
        Column(modifier = modifier.then(alphaModifier), horizontalAlignment = if (align == Alignment.CenterStart) Alignment.Start else Alignment.CenterHorizontally) {
            ScrollingNameLine(
                text = shownTitle,
                style = TextStyle(fontFamily = com.pocket.tune.ui.theme.LocalAppFontFamily.current, fontSize = titleFontSize.sp, fontWeight = FontWeight.SemiBold, lineHeight = (titleFontSize + 6).sp),
                color = contentColor,
                viewport = viewport,
                contentAlignment = align,
                textAlign = textAlign
            )
            Spacer(Modifier.height(2.dp))
            ScrollingNameLine(
                text = shownArtist.ifBlank { "未知作者" },
                style = TextStyle(fontFamily = com.pocket.tune.ui.theme.LocalAppFontFamily.current, fontSize = artistFontSize.sp, fontWeight = FontWeight.Medium, lineHeight = (artistFontSize + 5).sp),
                color = contentColor.copy(alpha = artistAlpha),
                viewport = viewport,
                contentAlignment = align,
                textAlign = textAlign
            )
        }
    }
}

/** Halcyon 页 / Apple 页顶栏共用的「当前队列名」小胶囊文案（与经典页一致）。 */
/**
 * 顶栏中间那枚玻璃胶囊的文案。
 *
 * 用户 2026-11-05：胶囊里放「概念er新推 10.06-11.04」这种带日期区间的队列名太长，
 * 会把右边的「播放器样式」分裂钮挤到只剩一个「播」字。日期只保留在首页三行歌区的
 * 模块标题上（那一处另有文案），播放页胶囊一律去掉结尾的日期区间。
 */
private val captionDateRange = Regex(
    // 2026-11-05 加宽：全角点 / 全角横线 / 「号」/「至」/ 结尾带「精选」都要吃掉，
    // 之前只认半角，某些模块名（概念er新推10.06-11.04）漏网，胶囊里还带着日期。
    """[\s·|]*\d{1,2}\s*[.．。\-/月]\s*\d{1,2}\s*[日号]?\s*[-–—~～至到－]\s*\d{1,2}\s*[.．。\-/月]\s*\d{1,2}\s*[日号]?\s*(?:新推精选)?\s*$"""
)

internal fun queueCaption(playlistName: String?, queueTitle: String?): String {
    val raw = queueTitle ?: playlistName ?: return "全部音乐"
    return raw.replace(captionDateRange, "").trim().ifBlank { raw }
}

@Composable
internal fun PlayerGlassCircleButton(
    backdrop: Backdrop,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interaction = rememberInteractiveHighlight()
    Box(
        modifier = Modifier
            .size(40.dp)
            .liquify(
                shape = CircleShape,
                material = LocalGlassMaterial.current,
                backdrop = backdrop,
                interaction = interaction,
                dragging = true,
                stretching = false,
                interactiveHighlight = false,
                shadow = null,
                layerBlock = {
                    val pressScale = 1f + 0.15f * interaction.pressProgress
                    scaleX = pressScale
                    scaleY = pressScale
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) { content() }
}

/**
 * 竖屏播放器顶栏中间的当前模块液态玻璃胶囊：
 * - 短/中标题随文本自适应变宽，但宽度上限锁定在 [maxCapsuleWidth]（防挤压左右按钮）；
 * - 超出上限后启用无色透明模糊淡化带走马灯（左淡化带不遮首字），仅在播放中滚动，
 *   播放中途暂停会平滑走完本轮后静止停在起点。
 */
@Composable
internal fun PlayerTopCaptionCapsule(
    caption: String,
    isPlaying: Boolean,
    backdrop: Backdrop,
    contentColor: Color,
    maxCapsuleWidth: Dp,
    modifier: Modifier = Modifier,
    material: GlassMaterial = LocalGlassMaterial.current,
    interactive: Boolean = true
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.titleSmall.copy(
        fontFamily = aospCjkFontFamily(),
        fontWeight = FontWeight.SemiBold
    )
    val maxTextWidthPx = with(density) { (maxCapsuleWidth - 28.dp).coerceAtLeast(32.dp).toPx() }
    val measuredTextWidthPx = remember(caption, textStyle, density) {
        measurer.measure(
            text = AnnotatedString(caption),
            style = textStyle,
            maxLines = 1,
            softWrap = false
        ).size.width.toFloat()
    }
    val overflows = measuredTextWidthPx > maxTextWidthPx + 1f
    val textViewportWidth = with(density) {
        if (overflows) maxTextWidthPx.toDp()
        else (measuredTextWidthPx + 2f).toDp()
    }
    val capsuleInteraction = if (interactive) rememberInteractiveHighlight() else null
    Box(
        modifier = modifier
            .height(36.dp)
            .liquify(
                shape = Capsule(),
                material = material,
                backdrop = backdrop,
                interaction = capsuleInteraction,
                dragging = interactive,
                stretching = false,
                interactiveHighlight = false,
                shadow = null,
                layerBlock = if (capsuleInteraction != null) {
                    {
                        val pressScale = 1f + 0.15f * capsuleInteraction.pressProgress
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                } else null
            )
            // 短/中标题居中保持左右 14dp；超长触发走马灯时左右淡化带外沿均距胶囊边缘 10dp，
            // 标题左缘相应右移至 18dp（10dp + 8dp 走马灯缓冲），确保左淡化带不遮首字且两侧对称。
            .padding(
                start = if (overflows) 18.dp else 14.dp,
                end = if (overflows) 10.dp else 14.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.width(textViewportWidth),
            contentAlignment = Alignment.CenterStart
        ) {
            RadioSongTitle(
                text = caption,
                style = textStyle,
                color = contentColor.copy(alpha = 0.95f),
                holdMs = 2000L,
                marqueeGutter = 8.dp,
                softVerticalEdges = false,
                alwaysActive = true,
                scrolling = isPlaying,
                finishCycleOnPause = true
            )
        }
    }
}

/**
 * 新样式页统一的顶栏：收起圆钮 · 队列名胶囊 · 「播放器样式」三点分裂控件。
 * 三件套的玻璃配方、弹簧参数、分裂让位逻辑全部照搬经典页顶栏（PlayerScreen.kt），
 * 唯一区别是 backdrop 由各新页面自己的录制层提供。
 *
 * @param transitionProgress 播放页进出场进度（经典页顶栏用它做 24dp 落位 + 淡入）。
 */
@Composable
internal fun StylePageTopBar(
    backdrop: Backdrop,
    caption: String,
    contentColor: Color,
    transitionProgress: Float,
    onCollapse: () -> Unit,
    isPlaying: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .graphicsLayer {
                alpha = ((transitionProgress - 0.25f) / 0.75f).coerceIn(0f, 1f)
                translationY = -24.dp.toPx() * (1f - transitionProgress)
            }
    ) {
        PlayerGlassCircleButton(backdrop, onClick = onCollapse) {
            Icon(
                Icons.Rounded.KeyboardArrowLeft,
                contentDescription = "收起播放器",
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
        }

        BoxWithConstraints(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val maxCapsuleWidth = (maxWidth - 24.dp).coerceAtLeast(60.dp).coerceAtMost(208.dp)
            PlayerTopCaptionCapsule(
                caption = caption,
                isPlaying = isPlaying,
                backdrop = backdrop,
                contentColor = contentColor,
                maxCapsuleWidth = maxCapsuleWidth,
                modifier = Modifier.graphicsLayer {
                    alpha = ((transitionProgress - 0.25f) / 0.75f).coerceIn(0f, 1f)
                }
            )
        }

        PlayerMoreMenuButton(backdrop, contentColor)
    }
}

/**
 * 2026-11-07（丙3 任务1）：切歌时两行曲目文字的「淡出 → 换内容 → 淡入」。
 *
 * [key] 传能标识「切歌」的值（songId 或 title+artist 组合串）；内容 lambda 收到的
 * 是**延迟到换的**旧文案 —— 淡出期间画面上还是旧字，落到 0 的瞬间才换成新字再淡入。
 * [alphaModifier] 由调用方挂到自己现有的根节点上（只加 alpha，不动任何布局/字号/位置）。
 * 快速连切时从当前 alpha 继续，不跳变。
 */
private val FadeThroughInitial = Any()

@Composable
internal fun FadeThroughSongMeta(
    key: Any?,
    title: String,
    artist: String,
    content: @Composable (alphaModifier: Modifier, title: String, artist: String) -> Unit
) {
    val liveTitle by androidx.compose.runtime.rememberUpdatedState(title)
    val liveArtist by androidx.compose.runtime.rememberUpdatedState(artist)
    var shownTitle by remember { mutableStateOf(title) }
    var shownArtist by remember { mutableStateOf(artist) }
    val alpha = remember { androidx.compose.animation.core.Animatable(1f) }
    var initedKey by remember { mutableStateOf<Any?>(FadeThroughInitial) }
    LaunchedEffect(key) {
        if (initedKey === FadeThroughInitial) {
            initedKey = key
            return@LaunchedEffect
        }
        if (key == initedKey) return@LaunchedEffect
        initedKey = key
        alpha.animateTo(0f, tween(110, easing = androidx.compose.animation.core.LinearEasing))
        shownTitle = liveTitle
        shownArtist = liveArtist
        alpha.animateTo(1f, tween(150, easing = androidx.compose.animation.core.LinearEasing))
    }
    content(Modifier.graphicsLayer { this.alpha = alpha.value }, shownTitle, shownArtist)
}

/**
 * 2026-11-07（丙3 任务2）：切歌时进度横条的「平滑归零」。[songKey] = state.songId，
 * 切歌瞬间横条从**切歌前显示的位置**滑回 0（260ms，与文字过渡同节奏），归零后恢复
 * 跟随真实进度；期间新歌的位置回报被忽略，不会出现「归零又跳走」。时间数字不受影响，
 * 由调用方照旧即时切换。快速连切时从当前动画位置继续滑向 0。
 */
@Composable
internal fun rememberSongSwitchProgress(songKey: Long, rawFraction: Float): Float {
    var lastFraction by remember { mutableStateOf(rawFraction) }
    var shownKey by remember { mutableStateOf(songKey) }
    var resetting by remember { mutableStateOf(false) }
    val resetAnim = remember { androidx.compose.animation.core.Animatable(0f) }
    if (songKey == shownKey && !resetting) lastFraction = rawFraction
    LaunchedEffect(songKey) {
        if (songKey != shownKey) {
            val wasResetting = resetting
            shownKey = songKey
            resetting = true
            resetAnim.snapTo(if (wasResetting) resetAnim.value else lastFraction)
            resetAnim.animateTo(0f, tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            resetting = false
        }
    }
    return if (resetting) resetAnim.value else rawFraction
}

/** Tap and drag on Halcyon's seek track, balancing scrub start/end even on cancellation.
 *  2026-11-05：视频播放页的 HALCYON 发光进度条也用同一套手势（原为 private）。 */
internal fun Modifier.referenceSeekGestures(
    onStart: () -> Unit,
    onUpdate: (Float) -> Unit,
    onFinish: (Float?) -> Unit
): Modifier = composed {
    val startCallback by androidx.compose.runtime.rememberUpdatedState(onStart)
    val updateCallback by androidx.compose.runtime.rememberUpdatedState(onUpdate)
    val finishCallback by androidx.compose.runtime.rememberUpdatedState(onFinish)
    Modifier.pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        fun at(x: Float) = (x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
        var value = at(down.position.x)
        startCallback()
        updateCallback(value)
        down.consume()
        var released = false
        try {
            do {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                value = at(change.position.x)
                updateCallback(value)
                change.consume()
                if (!change.pressed) { released = true; break }
            } while (true)
        } finally { finishCallback(if (released) value else null) }
    }
    }
}
