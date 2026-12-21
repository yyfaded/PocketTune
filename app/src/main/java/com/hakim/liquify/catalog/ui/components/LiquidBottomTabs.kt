package com.hakim.liquify.catalog.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.hakim.liquify.Backdrop
import com.hakim.liquify.BackdropEffectScope
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberCombinedBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.hakim.liquify.catalog.ui.LocalCatalogColors
import com.hakim.liquify.effects.blur
import com.hakim.liquify.effects.lens
import com.hakim.liquify.effects.merge
import com.hakim.liquify.effects.tint
import com.hakim.liquify.effects.vibrancy
import com.hakim.liquify.highlight.Highlight
import com.hakim.liquify.interaction.DampedDragAnimation
import com.hakim.liquify.interaction.InteractiveHighlight
import com.hakim.liquify.liquify
import com.hakim.liquify.shadow.InnerShadow
import com.hakim.liquify.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

internal val LocalLiquidBottomTabScale = staticCompositionLocalOf { { 1f } }
private val LocalLiquidBottomTabInteractive = staticCompositionLocalOf { true }

/** Registers the bar as the group's glass pane. */
internal fun dockEdgeMergeEffects(radius: Dp): BackdropEffectScope.() -> Unit = { merge(radius) }

/**
 * 官方原版 LiquidBottomTabs（v1.1.0），保留四处定制：
 * 1. 悬浮↔经典双模式形变（dockProgress/dockMergeRadius/bottomCornerRadius/isFloating/barHeight）
 * 2. 灰色指示器四边统一留白（indicatorInset），可调指示器大小
 * 3. 中间封面圆：按压 1.1 倍（2026-11-03）；液态玻璃经过时收到原尺寸 0.95 倍（2026-11-05，绝对值非乘法）
 * 4. onGlassEngagedChange：玻璃态接通（按住指示器 / 点击切换滑行中）回调，宿主提升底栏层级
 * 其余（按压、滑动、阻尼、折射染色）全部为官方原版行为。
 */
@Composable
fun LiquidBottomTabs(
    selectedTabIndex: () -> Int,
    onTabSelected: (index: Int) -> Unit,
    backdrop: Backdrop,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    dockProgress: Float = 0f,
    dockMergeRadius: Dp = 22.dp,
    bottomCornerRadius: Dp = 32.dp,
    isFloating: Boolean = true,
    // 四边统一留白：同时控制灰色指示器的大小（官方原版为 4.dp）
    indicatorInset: Dp = 4.dp,
    // 中间封面圆的直径：指示器宽度 = (导航栏宽 − 圆 − 4×留白)÷2，
    // 保证指示器与圆、与左右边缘的留白完全一致（调 indicatorInset 即可同时调 4 个边）。
    centerBadgeSize: Dp = 48.dp,
    // 中间封面圆：独立画在所有层最上面（不进指示器的折射捕获层，滑动经过不变色），
    // 并且随按压同步放大（用户 2026-11-03 定 1.1 倍；图标为 1.2 倍）。
    centerBadgeContent: (@Composable () -> Unit)? = null,
    // 用户 2026-11-05：中间封面圆的「玻璃副本」。只画盘面本身（没有点击、没有布局上报），
    // 被录进单独一层，供液态玻璃指示器在采样时用略小的比例重绘 —— 于是玻璃压过一半时
    // 会出现「被压住的那半小一圈、没压住的那半保持原样」的两层效果，而不是整个圆一起缩放。
    centerBadgeGlassContent: (@Composable () -> Unit)? = null,
    // 用户 2026-11-05：玻璃态接通回调 —— 按住指示器（灰变液态玻璃）或点击切换（指示器
    // 滑行中，含压过封面圆的短暂全程）都算接通；宿主据此把底栏层级提到左右悬浮跳转钮上。
    onGlassEngagedChange: (Boolean) -> Unit = {},
    // 0 = original PocketTune glass, 1 = solid dock, 2 = FlClash standard glass.
    materialMode: Int = 0,
    content: @Composable RowScope.() -> Unit
) {
    val colors = LocalCatalogColors.current
    val containerColor = colors.tabContainer
    val glassEnabled = materialMode != 1
    val standardMaterial = materialMode == 2
    val standardSaturation = if (colors.isLight) 2.1f else 1.925f

    val tabsBackdrop = rememberLayerBackdrop()
    // 中间封面圆的玻璃采样层：录的是「比原图略小的副本」，玻璃只采样它，
    // 所以玻璃覆盖到的那部分才会缩小；不覆盖的部分仍由下面那枚原尺寸封面显示。
    val badgeGlassBackdrop = rememberLayerBackdrop()
    val indicatorBackdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop, badgeGlassBackdrop)
    val dockMergeEffects = remember(dockMergeRadius) {
        dockEdgeMergeEffects(dockMergeRadius)
    }

    BoxWithConstraints(
        modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val barHeight = lerp(64f, 70f, dockProgress).dp
        val insetPx = with(density) { indicatorInset.toPx() }
        val fullBarWidthPx = constraints.maxWidth.toFloat()
        val fullBarWidthDp = maxWidth
        // 指示器宽度 = (导航栏宽 − 圆 − 4×留白)÷2：指示器与圆、与左右边缘的留白完全一致。
        // 最小 56dp 保证小屏仍是椭圆；最大 140dp 防止平板过宽。
        val indicatorInsetPx = with(density) { indicatorInset.toPx() }
        val centerBadgeSizePx = with(density) { centerBadgeSize.toPx() }
        val minIndicatorWidthPx = with(density) { 56.dp.toPx() }
        val maxIndicatorWidthPx = with(density) { 140.dp.toPx() }
        val indicatorWidthPx =
            ((constraints.maxWidth.toFloat() - centerBadgeSizePx - 4f * indicatorInsetPx) / 2f)
                .coerceIn(minIndicatorWidthPx, maxIndicatorWidthPx)
        // 指示器从一格滑到另一格的步长 = 指示器宽 + 圆 + 2×留白
        val tabStep = indicatorWidthPx + centerBadgeSizePx + 2f * indicatorInsetPx
        val indicatorWidth = with(density) { indicatorWidthPx.toDp() }
        val indicatorHeightPx = with(density) { (barHeight - indicatorInset * 2f).toPx() }
        val noneIndicatorGrowthPx = with(density) { 16.dp.toPx() }

        val offsetAnimation = remember { Animatable(0f) }
        val maxWidthPx = constraints.maxWidth.coerceAtLeast(1)
        val maxDragShiftPx = with(density) { 4f.dp.toPx() }

        val animationScope = rememberCoroutineScope()
        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val currentOnTabSelected by rememberUpdatedState(onTabSelected)
        var currentIndex by remember {
            mutableIntStateOf(selectedTabIndex())
        }
        // 图标/圆的按压缩放只跟随"手指按住指示器拖动"（onDragStarted/onDragStopped），
        // 点击切换（animateToValue）不会触发这两个回调 → 图标在切换时不再闪动放大。
        val iconPress = remember { Animatable(0f) }
        val dampedDragAnimation = remember(animationScope) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedTabIndex().toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 78f / 56f,
                onDragStarted = {
                    animationScope.launch {
                        iconPress.animateTo(1f, spring(1f, 1000f, 0.001f))
                    }
                },
                onDragStopped = {
                    val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                    currentIndex = targetIndex
                    animateToValue(targetIndex.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(
                            0f,
                            spring(1f, 300f, 0.5f)
                        )
                    }
                    animationScope.launch {
                        iconPress.animateTo(0f, spring(1f, 1000f, 0.001f))
                    }
                },
                onDrag = { _, dragAmount ->
                    updateValue(
                        (targetValue + dragAmount.x / tabStep * if (isLtr) 1f else -1f)
                            .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                }
            )
        }

        LaunchedEffect(Unit) {
            snapshotFlow { selectedTabIndex() }
                .collectLatest { index ->
                    currentIndex = index
                }
        }
        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { currentIndex }
                .drop(1)
                .collectLatest { index ->
                    dampedDragAnimation.animateToValue(index.toFloat())
                    currentOnTabSelected(index)
                }
        }

        // 悬浮时才参与拖动回弹；固定模式指示器独立移动。
        val floatingFraction = (1f - dockProgress).fastCoerceIn(0f, 1f)
        val panelDragOffsetPx: () -> Float = {
            val fraction = (offsetAnimation.value / maxWidthPx).fastCoerceIn(-1f, 1f)
            maxDragShiftPx * fraction.sign * EaseOut.transform(abs(fraction)) * floatingFraction
        }
        // 按压放大只作用于悬浮态（dock 后不再液态玻璃放大）
        val pressProvider: () -> Float = { dampedDragAnimation.pressProgress * floatingFraction }

        // 用户 2026-11-05：玻璃态接通信号。按住指示器（pressProgress 抬起，灰胶囊变液态
        // 玻璃）或指示器还在滑行（value 未追上 targetValue —— 点击切换就是这一段，虽然
        // 很短暂但全程算接通）都算接通；悬浮态专属，吸底后没有指示器也不存在玻璃态。
        // snapshotFlow 只在真假翻转时回调，宿主拿它切换底栏与左右悬浮跳转钮的层级。
        val currentEngagedCallback by rememberUpdatedState(onGlassEngagedChange)
        LaunchedEffect(glassEnabled, floatingFraction > 0.001f) {
            if (!glassEnabled || floatingFraction <= 0.001f) {
                currentEngagedCallback(false)
                return@LaunchedEffect
            }
            snapshotFlow {
                dampedDragAnimation.pressProgress > 0.001f ||
                    abs(dampedDragAnimation.value - dampedDragAnimation.targetValue) > 5e-3f
            }.collect { currentEngagedCallback(it) }
        }
        // 顶部圆角随吸附进度软化，但最小停在 5dp（不会太直）
        val topCorner = lerp(32f, 5f, dockProgress).dp

        val interactiveHighlight = remember(animationScope) {
            InteractiveHighlight(
                animationScope = animationScope,
                // The indicator's own drag gesture consumes the movement so the page cannot scroll
                // with it; without this the illumination would give up as soon as the indicator
                // starts sliding between tabs.
                tracksConsumedDrags = true,
                position = { size, _ ->
                    // 指示器中心 = 左留白 + 当前格×步长 + 指示器半宽（新布局：格宽=tabStep）
                    Offset(
                        if (isLtr) {
                            indicatorInsetPx + dampedDragAnimation.value * tabStep + indicatorWidthPx / 2f + panelDragOffsetPx()
                        } else {
                            size.width - indicatorInsetPx - dampedDragAnimation.value * tabStep - indicatorWidthPx / 2f + panelDragOffsetPx()
                        },
                        size.height / 2f
                    )
                }
            )
        }

        // ---- 主面板（官方样式 + 双模式形变）----
        if (!glassEnabled) {
            val mainShape = RoundedCornerShape(
                topStart = topCorner,
                topEnd = topCorner,
                bottomStart = bottomCornerRadius,
                bottomEnd = bottomCornerRadius
            )
            // 纯色底栏：主面板只绘制底栏背景与阴影，不直接在底层画图标
            Box(
                Modifier
                    .graphicsLayer {
                        translationX = panelDragOffsetPx()
                        val scale = lerp(1f, 1f + 16f.dp.toPx() / size.width.coerceAtLeast(1f), pressProvider())
                        scaleX = scale
                        scaleY = scale
                    }
                    .shadow(
                        elevation = if (colors.isLight) 8.dp else 12.dp,
                        shape = mainShape,
                        ambientColor = Color.Black.copy(alpha = if (colors.isLight) 0.04f else 0.12f),
                        spotColor = Color.Black.copy(alpha = if (colors.isLight) 0.08f else 0.24f)
                    )
                    .clip(mainShape)
                    .background(containerColor)
                    .height(barHeight)
                    .fillMaxWidth()
            )
        } else {
            Row(
                Modifier
                    .graphicsLayer {
                        translationX = panelDragOffsetPx()
                    }
                    .liquify(
                        backdrop = backdrop,
                        shape = {
                            RoundedCornerShape(
                                topStart = topCorner,
                                topEnd = topCorner,
                                bottomStart = bottomCornerRadius,
                                bottomEnd = bottomCornerRadius
                            )
                        },
                        effects = {
                            if (standardMaterial) {
                                vibrancy(standardSaturation)
                                tint(containerColor)
                                blur(15.6f.dp.toPx())
                                // 与 MainActivity 的 navGlassEffects 保持同一组参数：
                                // 标准档的折射位移 60 → 54，让折射出的导航栏副本略大一点。
                                lens(
                                    20f.dp.toPx() * (1f - dockProgress),
                                    54f.dp.toPx() * (1f - dockProgress)
                                )
                            } else {
                                vibrancy()
                                blur(4f.dp.toPx())
                                lens(
                                    24f.dp.toPx() * (1f - dockProgress),
                                    24f.dp.toPx() * (1f - dockProgress)
                                )
                            }
                        },
                        layerBlock = {
                            val progress = pressProvider()
                            val scale = lerp(1f, 1f + 16f.dp.toPx() / size.width.coerceAtLeast(1f), progress)
                            scaleX = scale
                            scaleY = scale
                        },
                        highlight = {
                            if (standardMaterial) {
                                Highlight.Default.copy(alpha = 0.18f)
                            } else {
                                Highlight.Default.copy(alpha = 0.40f)
                            }
                        },
                        shadow = {
                            if (standardMaterial) null else Shadow.Default
                        },
                        onDrawSurface = {
                            if (!standardMaterial) drawRect(containerColor)
                        }
                    )
                    .then(interactiveHighlight.modifier)
                    .height(barHeight)
                    .fillMaxWidth()
                    .padding(indicatorInset),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }

        // ---- 纯色模式：灰色图标接收点击；选中指示器在它上面接收按压和拖动 ----
        if (!glassEnabled) {
            CompositionLocalProvider(
                LocalLiquidBottomTabScale provides {
                    lerp(1f, 1.2f, pressProvider())
                }
            ) {
                Row(
                    Modifier
                        .graphicsLayer {
                            translationX = panelDragOffsetPx()
                        }
                        .height(barHeight)
                        .fillMaxWidth()
                        .padding(indicatorInset),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }
        }

        if (!glassEnabled && floatingFraction > 0.001f) {
            Box(
                Modifier
                    .graphicsLayer {
                        val indicatorX = if (isLtr) {
                            indicatorInsetPx + dampedDragAnimation.value * tabStep + panelDragOffsetPx()
                        } else {
                            fullBarWidthPx - indicatorInsetPx - indicatorWidthPx - dampedDragAnimation.value * tabStep + panelDragOffsetPx()
                        }
                        val press = pressProvider()
                        translationX = indicatorX
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                        alpha = floatingFraction
                        shadowElevation = 2.dp.toPx() * press
                        shape = Capsule()
                        ambientShadowColor = Color.Black.copy(alpha = 0.05f * press)
                        spotShadowColor = Color.Black.copy(alpha = 0.10f * press)
                    }
                    .then(interactiveHighlight.gestureModifier)
                    .then(dampedDragAnimation.modifier)
                    .clip(Capsule())
                    .background(colors.tabIndicator)
                    .height(barHeight - indicatorInset * 2f)
                    .width(indicatorWidth)
            )
        }

        // ---- 纯色模式：顶层黑色图标（裁切至指示器胶囊范围，平滑经过变黑、移出变灰）----
        if (!glassEnabled && floatingFraction > 0.001f) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .clearAndSetSemantics {}
                    .graphicsLayer {
                        translationX = panelDragOffsetPx()
                        val currentScaleX = dampedDragAnimation.scaleX
                        val currentScaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 10f
                        val finalScaleX = currentScaleX / (1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f))
                        val finalScaleY = currentScaleY * (1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f))
                        val currentW = indicatorWidthPx * finalScaleX
                        val currentH = indicatorHeightPx * finalScaleY
                        val centerX = if (isLtr) {
                            indicatorInsetPx + dampedDragAnimation.value * tabStep + indicatorWidthPx / 2f
                        } else {
                            size.width - indicatorInsetPx - dampedDragAnimation.value * tabStep - indicatorWidthPx / 2f
                        }
                        val left = centerX - currentW / 2f
                        val top = (size.height - currentH) / 2f
                        val radius = CornerRadius(currentH / 2f, currentH / 2f)
                        shape = object : Shape {
                            override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
                                return Outline.Rounded(
                                    RoundRect(
                                        left = left,
                                        top = top,
                                        right = left + currentW,
                                        bottom = top + currentH,
                                        cornerRadius = radius
                                    )
                                )
                            }
                        }
                        clip = true
                    }
            ) {
                CompositionLocalProvider(
                    LocalLiquidBottomTabInteractive provides false,
                    LocalLiquidBottomTabScale provides {
                        lerp(1f, 1.2f, pressProvider())
                    }
                ) {
                    Row(
                        Modifier
                            .fillMaxSize()
                            .padding(indicatorInset)
                            .graphicsLayer(colorFilter = ColorFilter.tint(if (colors.isLight) Color.Black else Color.White)),
                        verticalAlignment = Alignment.CenterVertically,
                        content = content
                    )
                }
            }
        }

        // ---- 透明捕获层（官方：为指示器提供折射底图，四边留白一致）----
        if (glassEnabled) {
            CompositionLocalProvider(
                LocalLiquidBottomTabScale provides {
                    lerp(1f, 1.2f, pressProvider())
                }
            ) {
                Row(
                    Modifier
                        .clearAndSetSemantics {}
                        .alpha(0f)
                        .layerBackdrop(tabsBackdrop)
                        .graphicsLayer {
                            translationX = panelDragOffsetPx()
                        }
                        .liquify(
                            backdrop = backdrop,
                            shape = {
                                RoundedCornerShape(
                                    topStart = topCorner,
                                    topEnd = topCorner,
                                    bottomStart = bottomCornerRadius,
                                    bottomEnd = bottomCornerRadius
                                )
                            },
                            effects = {
                                val progress = pressProvider()
                                vibrancy()
                                blur(8f.dp.toPx())
                                lens(
                                    24f.dp.toPx() * progress,
                                    24f.dp.toPx() * progress
                                )
                            },
                            highlight = {
                                val progress = pressProvider()
                                Highlight.Default.copy(alpha = progress)
                            },
                            onDrawSurface = { drawRect(containerColor) }
                        )
                        .then(interactiveHighlight.modifier)
                        .height(barHeight - indicatorInset * 2f)
                        .fillMaxWidth()
                        .padding(horizontal = indicatorInset)
                        .graphicsLayer(colorFilter = ColorFilter.tint(if (colors.isLight) Color.Black else Color.White)),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }
        }

        // 中间封面圆：画在透明层之后、指示器之前。
        // 用户 2026-11-05：这里不再按覆盖度对整枚圆做缩放。旧版把「真封面 + 玻璃里的副本」
        // 一起缩，两半永远同尺寸，所以看着是一整块在变大变小，和两侧图标的「两层」效果不一致。
        // 现在真封面只跟随按压放大（1.1），玻璃盖不到的地方始终原尺寸；
        // 被玻璃压住的那一半由下面那枚透明小副本负责 —— 才是真正的两层。
        if (centerBadgeContent != null) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        translationX = panelDragOffsetPx()
                        // 用户 2026-11-03：封面圆随按压同步放大 1.1 倍（与图标 1.2 倍同一条
                        // press 驱动、悬浮态专属，极致/标准两档共用）。缩放在这层外层容器上，
                        // 旋转在内容里层的 rotationZ —— 两层独立合成，放大不影响盘面旋转。
                        val pressScale = lerp(1f, 1.1f, pressProvider())
                        scaleX = pressScale
                        scaleY = pressScale
                    }
            ) {
                centerBadgeContent()
            }
        }

        // 封面圆的玻璃副本：alpha(0) 只是不上屏，图层里录到的仍是完整盘面。
        // 它比真封面小 10%，且跟着同一条 press 曲线一起放大 —— 玻璃压过去时，
        // 覆盖到的那半圈会「陷下去一点」，没覆盖的那半保持原尺寸，边缘一条清晰的错位。
        // 错位量对齐两侧图标：图标是原尺寸 / 玻璃里 1.2 倍的差，这里是原尺寸 / 0.9 倍的差。
        if (glassEnabled && centerBadgeGlassContent != null) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .alpha(0f)
                    .layerBackdrop(badgeGlassBackdrop)
                    .graphicsLayer {
                        translationX = panelDragOffsetPx()
                        val glassScale = lerp(1f, 1.1f, pressProvider()) * 0.9f
                        scaleX = glassScale
                        scaleY = glassScale
                    }
            ) {
                centerBadgeGlassContent()
            }
        }

        // ---- 指示器 ----
        if (glassEnabled && floatingFraction > 0.001f) {
            Box(
                Modifier
                    .graphicsLayer {
                        translationX =
                            if (isLtr) indicatorInsetPx + dampedDragAnimation.value * tabStep + panelDragOffsetPx()
                            else size.width - indicatorInsetPx - indicatorWidthPx - dampedDragAnimation.value * tabStep + panelDragOffsetPx()
                        alpha = floatingFraction
                    }
                    .then(interactiveHighlight.gestureModifier)
                    .then(dampedDragAnimation.modifier)
                    .liquify(
                        backdrop = indicatorBackdrop,
                        shape = { Capsule() },
                        effects = {
                            val progress = pressProvider()
                            if (standardMaterial) {
                                // 标准档按压时指示器变成液态玻璃，它折射的是底下那层导航栏。
                                // 只稍微加宽标准档的折射带，让玻璃下的导航栏略大一点。
                                lens(
                                    9.9f.dp.toPx() * progress,
                                    8.0f.dp.toPx() * progress,
                                    depthEffect = true,
                                    chromaticAberration = true
                                )
                            } else {
                                // 极致档按压时指示器变成液态玻璃，折射带里会重画一遍底下的
                                // 图标，看着像一条迷你导航栏。2026-10-22 用户要求把这条副本
                                // 的高度从 11dp 收到 10dp：位移按同一比例 15 → 13.6 跟着缩，
                                // 压缩比仍是 15/11 − 1 = 0.36，所以副本里的图标大小、形状、
                                // 位置全都不变，只有那圈带子薄了 1dp。
                                lens(
                                    10f.dp.toPx() * progress,
                                    13.6f.dp.toPx() * progress
                                )
                            }
                        },
                        highlight = {
                            val progress = pressProvider()
                            val rimAlpha = if (standardMaterial) {
                                if (colors.isLight) 0.32f else 0.16f
                            } else 1.0f
                            Highlight.Default.copy(alpha = progress * rimAlpha)
                        },
                        shadow = {
                            val progress = pressProvider()
                            if (standardMaterial) {
                                Shadow(
                                    radius = 5.dp,
                                    offset = DpOffset(0.dp, 8.dp),
                                    color = Color.Black.copy(alpha = if (colors.isLight) 0.055f else 0.165f),
                                    alpha = progress
                                )
                            } else {
                                Shadow(alpha = progress)
                            }
                        },
                        innerShadow = {
                            val progress = pressProvider()
                            InnerShadow(
                                radius = (if (standardMaterial) 1.5f else 8f).dp * progress,
                                alpha = progress * (if (standardMaterial) 0.35f else 1f)
                            )
                        },
                        layerBlock = {
                            scaleX = dampedDragAnimation.scaleX
                            scaleY = dampedDragAnimation.scaleY
                            val velocity = dampedDragAnimation.velocity / 10f
                            scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                            scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                        },
                        onDrawSurface = {
                            val progress = pressProvider()
                            drawRect(colors.tabIndicator, alpha = 1f - progress)
                            drawRect(Color.Black.copy(alpha = 0.03f * progress))
                        }
                    )
                    .height(barHeight - indicatorInset * 2f)
                    .width(indicatorWidth)
            )
        }
    }
}

@Composable
fun RowScope.LiquidBottomTab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val scale = LocalLiquidBottomTabScale.current
    val interactive = LocalLiquidBottomTabInteractive.current
    Column(
        modifier
            .clip(Capsule())
            .then(
                if (interactive) Modifier.clickable(
                    interactionSource = null,
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick
                ) else Modifier
            )
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                val scale = scale()
                scaleX = scale
                scaleY = scale
            },
        verticalArrangement = Arrangement.spacedBy(2f.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}
