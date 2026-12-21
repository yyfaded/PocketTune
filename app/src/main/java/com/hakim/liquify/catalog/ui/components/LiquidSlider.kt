package com.hakim.liquify.catalog.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import com.hakim.liquify.Backdrop
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberBackdrop
import com.hakim.liquify.backdrops.rememberCombinedBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.hakim.liquify.catalog.ui.LocalCatalogColors
import com.hakim.liquify.effects.blur
import com.hakim.liquify.effects.lens
import com.hakim.liquify.highlight.Highlight
import com.hakim.liquify.interaction.DampedDragAnimation
import com.hakim.liquify.liquify
import com.hakim.liquify.shadow.InnerShadow
import com.hakim.liquify.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 手指落下后停留多久才把这次触摸当成「按住」。
 * 取 120ms：比 tap 的常见时长略长，点一下跳转不会误暂停；真正的按住/拖动远超这个值。
 */
private const val HoldToPauseMillis = 120L

/**
 * A slider whose thumb turns into a lens while you hold it.
 *
 * Resting, the thumb is frosted. Pressed, the blur gives way to refraction with chromatic
 * aberration and the thumb swells — so the filled track is magnified through it and you can read
 * the value precisely at the exact moment you are setting it.
 */
@Composable
fun LiquidSlider(
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    updateWhileDragging: Boolean = false,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    visibilityThreshold: Float = 0.001f,
    /**
     * 可选的填充层绘制。给了就不再铺纯色 [accentColor]，改由调用方画（渐变 / 波浪 / 颗粒）。
     * 画布尺寸就是当前已填充的那一段（width = 进度对应宽度，height = 6dp），
     * 第三个参数是实时进度，便于按进度调整密度。
     */
    fill: (DrawScope.(width: Float, height: Float, progress: Float) -> Unit)? = null,
    /**
     * 按住 / 松开的回调，播放页用来做「按住先暂停、松手白球回位后再继续播放」。
     *
     * 不是按下就立刻触发：手指落下后要停留 [HoldToPauseMillis]，避免「点一下进度条跳转」
     * 也被当成按住而把正在播的歌掐一下。拖动自然远超这个时长，感觉不到延迟。
     * [onScrubEnd] 也不是抬手那一帧，而是等按压动画完全回落（拇指重新变成白色椭球）
     * 才触发，所以音乐不会在液态玻璃还鼓着的时候就响起来。
     */
    onScrubStart: () -> Unit = {},
    onScrubEnd: () -> Unit = {},
    /**
     * 是否把所有方向的拖动都算作本控件的手势。
     *
     * 默认 `false`：横向控件要把明显的纵向滑动让给外层滚动容器（列表里的滑块不能拦列表）。
     * 播放页的进度条外面没有任何滚动容器，必须传 `true` —— 否则手指往下一拉，
     * 纵向位移一超过 touchSlop 就被判成 `Yielded` 并立刻 `release()`，表现就是
     * 「往下一拉就松开，得先左右拉一下再往下拉才不断」（2026-10-22 用户反馈）。
     */
    thumbWidth: androidx.compose.ui.unit.Dp = 18.dp,
    thumbHeight: androidx.compose.ui.unit.Dp = 14.dp,
    pressedScale: Float = 1.15f,
    claimVerticalDrag: Boolean = false,
    // Color controls use the gradient across the whole track.
    trackBrush: Brush? = null
) {
    val colors = LocalCatalogColors.current
    val accentColor = colors.accent
    val trackColor = colors.track

    val trackBackdrop = rememberLayerBackdrop()

    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        val trackWidth = constraints.maxWidth

        // 已播放段的裁剪路径：绘制期每帧只 reset + addRoundRect，不分配新对象。
        val fillPath = remember { Path() }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var didDrag by remember { mutableStateOf(false) }

        // 「按住」状态机（2026-10-22）：
        //  - pressToken 用来作废「指头已经抬起、但延迟启动还没跑完」的那一次；
        //  - scrubHeld 表示已经真的把「按住」通知出去了，松手后才需要配对恢复；
        //  - scrubArmed 表示按压动画已经鼓起来过，之后才允许按回落判定结束。
        var pressToken by remember { mutableIntStateOf(0) }
        var scrubHeld by remember { mutableStateOf(false) }
        var scrubArmed by remember { mutableStateOf(false) }
        val currentValueChange by rememberUpdatedState(onValueChange)
        val currentTrackWidth by rememberUpdatedState(trackWidth)
        val currentRange by rememberUpdatedState(valueRange)
        val currentIsLtr by rememberUpdatedState(isLtr)
        val currentUpdateWhileDragging by rememberUpdatedState(updateWhileDragging)
        val currentScrubStart by rememberUpdatedState(onScrubStart)
        val currentScrubEnd by rememberUpdatedState(onScrubEnd)

        val dampedDragAnimation = remember(animationScope) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = value(),
                valueRange = valueRange,
                visibilityThreshold = visibilityThreshold,
                initialScale = 1f,
                pressedScale = pressedScale,
                // 播放页没有外层滚动容器：纵向/斜向拖动也必须继续归本控件，不能一拉就放开。
                orientation = if (claimVerticalDrag) null else Orientation.Horizontal,
                onDragStarted = {
                    pressToken++
                    scrubHeld = false
                    scrubArmed = false
                    val token = pressToken
                    // 手指落满 HoldToPauseMillis 才算「按住」：只是点一下跳转时不能掐歌。
                    animationScope.launch {
                        delay(HoldToPauseMillis)
                        if (pressToken == token && !scrubHeld) {
                            scrubHeld = true
                            currentScrubStart()
                        }
                    }
                },
                onDragStopped = {
                    // 抬手时作废还没走完的延迟启动（短促点击不会暂停），
                    // 已经按住的保持 scrubHeld，等动画回落后再走恢复。
                    pressToken++
                    if (didDrag) currentValueChange(targetValue)
                },
                onDrag = { _, dragAmount ->
                    if (!didDrag) didDrag = dragAmount.x != 0f
                    val span = currentRange.endInclusive - currentRange.start
                    val delta = span * (dragAmount.x / currentTrackWidth.coerceAtLeast(1))
                    val next = (if (currentIsLtr) (targetValue + delta) else (targetValue - delta)).coerceIn(currentRange)
                    // ⚠️ 2026-10-22 修复「拖动进度条发卡」：
                    // 这里原来每帧还调一次 `onValueChange(next)`，而播放页把它接到了
                    // `vm.seekTo(...)` 上 —— 也就是手指每移动一帧就向 ExoPlayer 发一次
                    // seek，一秒钟几十次。播放器不断重定位解码位置，UI 线程等它，表现
                    // 出来就是"拖着很粘、一卡一卡"。
                    //
                    // 现在拖动期间只更新视觉值（updateValue 走弹簧，纯 UI 无 IO），
                    // 真正的 seek 交给 `onDragStopped`（松手时提交一次），这也是各家
                    // 播放器的通行做法。
                    updateValue(next)
                    if (currentUpdateWhileDragging) currentValueChange(next)
                }
            )
        }
        // ⚠️ 2026-10-22 修复「播放时进度条不自己往右走」。
        //
        // 旧写法是 `LaunchedEffect(dampedDragAnimation) { snapshotFlow { value() } }`，
        // 这里的 `value` 是**参数里的 lambda**：effect 只启动一次，协程闭包里抓到的是
        // 首次组合时那个 lambda 实例，而 lambda 捕获的是首次组合算出来的进度（0）。
        // 之后播放位置每 300ms 更新一次、LiquidSlider 确实在重组，但这个协程始终执行
        // **旧 lambda**；同时 lambda 内部读的都是普通 Float（不是快照状态），snapshotFlow
        // 没有任何可观察的依赖，于是只发射一次初始值就永远安静了。
        // 结果：圆点和已播放段只能被手指拖着走，播放时停在原地。
        //
        // 现在把外部进度值本身作为 key：值一变就同步一次，弹簧动画（stiffness 970，
        // 临界阻尼）会把它追上去，看上去是连续前进而不是每 300ms 跳一格。
        // 按住/拖动中（pressProgress > 0）仍然跳过，否则手指会被播放位置实时拉回去。
        val externalValue = value()
        LaunchedEffect(dampedDragAnimation, externalValue) {
            if (dampedDragAnimation.pressProgress <= 0f &&
                dampedDragAnimation.targetValue != externalValue
            ) {
                dampedDragAnimation.updateValue(externalValue)
            }
        }

        // 松手后恢复播放的时机（2026-10-22 用户要求）：
        // 必须等按压动画彻底回落 —— 也就是拇指从「液态玻璃透镜」重新变回那颗白色椭球 ——
        // 才通知外部继续播放。若在抬手那一帧就恢复，会看到玻璃还鼓着、歌已经在响。
        //
        // 用 pressProgress 而不是手指抬起事件，是因为松手后它还带着一段回弹；
        // 反过来，只有真的「按住」过（scrubHeld）才需要配对结束，短促点击不会误触发。
        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { dampedDragAnimation.pressProgress }.collect { p ->
                if (!scrubHeld) return@collect
                if (p >= 0.5f) {
                    scrubArmed = true
                } else if (scrubArmed && p <= 0.02f) {
                    scrubHeld = false
                    scrubArmed = false
                    currentScrubEnd()
                }
            }
        }

        Box(Modifier.layerBackdrop(trackBackdrop)) {
            Box(
                Modifier
                    .clip(Capsule())
                    .background(trackBrush ?: SolidColor(trackColor))
                    .pointerInput(animationScope, enabled) {
                        if (enabled) {
                            detectTapGestures { position ->
                                val range = currentRange
                                val span = range.endInclusive - range.start
                                val delta = span * (position.x / currentTrackWidth.coerceAtLeast(1))
                                val target =
                                    (if (currentIsLtr) range.start + delta
                                    else range.endInclusive - delta).coerceIn(range)
                                dampedDragAnimation.animateToValue(target)
                                currentValueChange(target)
                            }
                        }
                    }
                    .height(6f.dp)
                    .fillMaxWidth()
            )

            // ⚠️ 2026-10-22 修复「播放时左边已播放段整条消失」。
            //
            // 上一版把填充内容做成了这个 Box 的**唯一子项**（Canvas + matchParentSize），
            // 由 `layout {}` 把 Box 的宽度压成 progress × 轨道宽。问题在于：`layout` 只改
            // 它自己上报给父级的大小，**不改子项测量时拿到的约束** —— 而这个 Box 除了
            // matchParentSize 子项之外没有任何确定尺寸的来源，于是 Box 内容宽度被算成 0，
            // Canvas 拿到 0×0，`fill` 里第一行 `if (width <= 0.5f) return` 直接退出。
            // 表现就是：蓝色没了、波浪与碎光一颗都看不见，圆点却还在走。
            //
            // 现在改回「Box 永远占满整条轨道，只在绘制期把左段裁出来」：
            //  - 布局与进度彻底解耦，不存在 0 尺寸的可能；
            //  - 绘制期读 progress → 只触发重绘，不触发重排，还省掉每帧 layout；
            //  - 圆角用一条缓存 Path 裁，右端仍然是胶囊圆头（和原来 clip(Capsule()) 一致）。
            Box(
                Modifier
                    .height(6f.dp)
                    .fillMaxWidth()
                    .drawBehind {
                        if (trackBrush != null) return@drawBehind
                        val p = dampedDragAnimation.progress.coerceIn(0f, 1f)
                        val w = size.width * p
                        if (w <= 0.5f || size.height <= 0f) return@drawBehind
                        val r = size.height / 2f
                        fillPath.reset()
                        fillPath.addRoundRect(
                            RoundRect(0f, 0f, w, size.height, r, r)
                        )
                        val drawFill = fill
                        if (drawFill != null) {
                            clipPath(fillPath) { drawFill(w, size.height, p) }
                        } else {
                            drawPath(fillPath, accentColor)
                        }
                    }
            )
        }

        Box(
            Modifier
                .graphicsLayer {
                    translationX =
                        (-size.width / 2f + trackWidth * dampedDragAnimation.progress)
                            .fastCoerceIn(-size.width / 4f, trackWidth - size.width * 3f / 4f) *
                            if (isLtr) 1f else -1f
                }
                .then(
                    if (enabled) {
                        dampedDragAnimation.modifier
                    } else {
                        Modifier.pointerInput(dampedDragAnimation) {
                            detectTapGestures(
                                onPress = {
                                    dampedDragAnimation.press()
                                    try {
                                        tryAwaitRelease()
                                    } finally {
                                        dampedDragAnimation.release()
                                    }
                                }
                            )
                        }
                    }
                )
                .liquify(
                    shape = { Capsule() },
                    backdrop = rememberCombinedBackdrop(
                        backdrop,
                        rememberBackdrop(trackBackdrop) { drawBackdrop ->
                            val progress = dampedDragAnimation.pressProgress
                            scale(lerp(2f / 3f, 1f, progress), lerp(0f, 1f, progress)) {
                                drawBackdrop()
                            }
                        }
                    ),
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        blur(6f.dp.toPx() * (1f - progress))
                        lens(
                            8f.dp.toPx() * progress,
                            10f.dp.toPx() * progress,
                            chromaticAberration = true
                        )
                    },
                    highlight = {
                        val progress = dampedDragAnimation.pressProgress
                        Highlight.Ambient.copy(
                            width = Highlight.Ambient.width / 1.5f,
                            blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                            alpha = progress
                        )
                    },
                    shadow = { Shadow(radius = 4f.dp, color = colors.controlShadow) },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(radius = 4f.dp * progress, alpha = progress)
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        drawRect(colors.knob.copy(alpha = 1f - dampedDragAnimation.pressProgress))
                    }
                )
                .size(thumbWidth, thumbHeight)
        )
    }
}
