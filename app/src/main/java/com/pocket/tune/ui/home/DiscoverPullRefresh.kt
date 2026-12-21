package com.pocket.tune.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket.tune.ui.theme.aospCjkFontFamily
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * 按钮按下弹簧缩放修饰符：
 * 按下时缩小到 96%；松手时用弹簧动画先放大到略超过原尺寸 (约 103.5%)，再平滑弹回 100%。
 */
fun Modifier.pressSpringScale(
    pressedScale: Float = 0.96f,
    overshootScale: Float = 1.035f
): Modifier = composed {
    var isPressed by remember { mutableStateOf(false) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(isPressed) {
        if (isPressed) {
            scale.animateTo(pressedScale, tween(90, easing = FastOutLinearInEasing))
        } else {
            scale.animateTo(
                targetValue = overshootScale,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f)
            )
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.75f, stiffness = 520f)
            )
        }
    }
    this
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                isPressed = true
                waitForUpOrCancellation()
                isPressed = false
            }
        }
}

/**
 * 下拉刷新的阻尼曲线。
 *
 * 和首页液态玻璃控件（下载 / 搜索圆钮、毛玻璃卡）同一套手感：`tanh` 位移 ——
 * 起手几乎 1:1 跟手，越拉越沉，永远拉不到尽头（只是增长越来越慢），
 * 而不是旧版那种线性减速、到 130dp 直接顶死的硬墙。
 */
internal fun rubberBandPull(raw: Float, maxVisualPx: Float): Float {
    if (raw <= 0f || maxVisualPx <= 0f) return 0f
    return maxVisualPx * tanh(RUBBER_K * raw / maxVisualPx)
}

private const val RUBBER_K = 0.78f

/**
 * 下拖的最大展示位移（2026-11-05 用户重定）：**一行歌的高度**。
 * 旧版放到 150dp，手指稍稍一拉就把整页推下去两三百 dp，观感很失控；
 * 现在最远只走一行（封面 44 + 上下留白 ≈ 72dp），到顶也只是「顶住」不会更远。
 */
private val MaxPullDp = 72.dp

/**
 * 触发阈值 = 最大位移的 83%。
 *
 * 2026-11-05 用户第二次反馈：75% 太容易误触发 —— 翻到列表底部快速往上带一下，
 * 惯性回弹的余量就够点亮刷新。现在改成必须把六线抽满（dragProgress 到 1）才认，
 * 配合更沉的 tanh 曲线，手指实际要走 110dp 左右才触发，正常浏览不会误刷。
 */
private val RefreshTriggerDp = 60.dp

/** 松手回位：与液态玻璃控件松手回弹同一条弹簧（略带 Q 弹，不晃）。 */
private val PullBackSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 320f)

/**
 * 为你推荐下拉刷新状态与动画控制器
 */
class DiscoverPullRefreshState(
    val onRefresh: suspend () -> Unit
) {
    /** 手指累计位移（无上限），阻尼曲线只作用在展示值上。 */
    var rawPull by mutableFloatStateOf(0f)

    /** 阻尼后的展示位移，同时就是列表的 translationY。 */
    var pullDistance by mutableFloatStateOf(0f)

    /** 触发刷新那一刻的展示位移：刷新动画从这一高度开始收线。 */
    var frozenPull by mutableFloatStateOf(0f)

    var isRefreshing by mutableStateOf(false)

    /**
     * 刷新期间用户继续滑动页面时的累计位移（≤0，向上为负）。
     * 指示器本身不在列表里，靠它跟着内容一起上滑，不会「钉死在背景上」。
     */
    var contentShift by mutableFloatStateOf(0f)

    /**
     * 回弹动画的版本号。
     *
     * 旧版这里是 `Animatable` + `scope.launch { snapTo(...) }`：拖动时每一帧都排一个
     * snapTo 协程，松手那一帧再排一个 animateTo(0)。两者会在 MutatorMutex 上互相取消，
     * `snapTo` 优先级更高 —— 于是出现「松手后位移卡在半路、六点一直保持拉开、模块停在
     * 半空、必须再点一下才恢复」。现在拖动只同步写 [pullDistance]，动画协程每帧先校验
     * 版本号，被新的拖动接管就自动作废，不存在抢锁。
     */
    var animToken by mutableIntStateOf(0)

    /** 动画阶段：0=无/下拉中，1=收线→6点聚拢变形，2=三层圆圈旋转，3=圈缩散、Pocket/Tune 合拢。 */
    var animStage by mutableStateOf(0)
    var finishProgress by mutableFloatStateOf(0f)

    /**
     * 手指是否还按在屏幕上（用户输入正在拖动）。
     *
     * `onPreFling` 一定会随着一次拖动结束被调用，所以它是最可靠的「松手」信号。
     * 兜底动画靠它判断「现在没人拖着，位移却还停在半空」= 动画半路死掉了。
     */
    var dragging by mutableStateOf(false)
}

@Composable
fun rememberDiscoverPullRefreshState(onRefresh: suspend () -> Unit): DiscoverPullRefreshState {
    val latestRefresh by rememberUpdatedState(onRefresh)
    return remember { DiscoverPullRefreshState { latestRefresh() } }
}

/**
 * 下拉刷新嵌套滚动连接：只在列表置顶且非详情页/非搜索态时接管下拉位移
 */
@Composable
fun rememberDiscoverPullRefreshConnection(
    state: DiscoverPullRefreshState,
    maxPullDp: Dp = MaxPullDp,
    refreshTriggerDp: Dp = RefreshTriggerDp,
    enabled: () -> Boolean
): NestedScrollConnection {
    val latestEnabled by rememberUpdatedState(enabled)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val maxPullPx = with(density) { maxPullDp.toPx() }
    val triggerPx = with(density) { refreshTriggerDp.toPx() }

    // 兜底：拖动被打断（系统回收手势 / 页面切换）时 onPreFling 可能不回调，
    // 位移会孤零零停在半路 —— 六点一直淡淡地挂在屏幕上（用户 2026-11-05 复现的那条）。
    // 这里每 400ms 巡一次：没人拖着、也没在刷新，却还有位移，就补一次回弹。
    LaunchedEffect(state) {
        var lastSeen = -1f
        while (true) {
            delay(400)
            val distance = state.pullDistance
            // 连着两次巡到同一个值 = 回弹动画已经死了（还活着的话每帧都在变），
            // 这时候才补一次。否则会在正常回弹途中反复重启，看着像一顿一顿的。
            if (!state.isRefreshing && !state.dragging &&
                distance > 0.5f && distance == lastSeen
            ) {
                springBack(state, scope)
            }
            lastSeen = distance
        }
    }

    return remember(state, maxPullPx, triggerPx, scope) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (state.isRefreshing) return Offset.Zero
                // 只认「手指输入」。惯性 / 侧效应（Fling）绝不能喂进下拉量：
                // 旧版把它们也累加进 rawPull，一次快甩就能在一帧里把六根线直接抽满，
                // 看起来就是「根本没有阻尼、啪一下就能刷新」。
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                // 向上推且处于下拉状态：先按原始累计量回吐，回吐完才把余量交还给列表。
                if (available.y < 0f && state.rawPull > 0f) {
                    val consume = available.y.coerceAtLeast(-state.rawPull)
                    // 拖动接管：把还在跑的回弹动画作废，避免它继续写值。
                    state.animToken++
                    state.dragging = true
                    state.rawPull = (state.rawPull + consume).coerceAtLeast(0f)
                    state.pullDistance = rubberBandPull(state.rawPull, maxPullPx)
                    return Offset(0f, consume)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // 刷新中：不接管位移，但把列表真实滚动的量记下来，让指示器跟着内容走。
                // ⚠️ 这一段必须排在 enabled 判断**前面**：刷新时用户一往下翻，列表就离开
                //    顶部，enabled 立刻变 false —— 旧版从这里直接 return，指示器就钉死在
                //    背景上不动了（用户 2026-11-05 第二次反馈）。
                if (state.isRefreshing) {
                    state.contentShift = (state.contentShift + consumed.y).coerceIn(-2400f, 0f)
                    return Offset.Zero
                }
                if (!latestEnabled()) return Offset.Zero
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                // 向下拉且列表已到顶无法继续滚动：累计原始位移，展示值走 tanh 阻尼。
                if (available.y > 0f) {
                    state.animToken++
                    state.dragging = true
                    state.rawPull += available.y
                    state.pullDistance = rubberBandPull(state.rawPull, maxPullPx)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (state.isRefreshing) return Velocity.Zero
                // 一次拖动正常结束一定会走到这里 —— 这是最可靠的「松手」信号。
                state.dragging = false
                if (!latestEnabled()) {
                    if (state.pullDistance > 0f || state.rawPull > 0f) {
                        state.rawPull = 0f
                        springBack(state, scope)
                    }
                    return Velocity.Zero
                }
                if (state.pullDistance >= triggerPx) {
                    startRefresh(state, scope, triggerPx)
                    return Velocity(0f, available.y)
                } else if (state.rawPull > 0f || state.pullDistance > 0f) {
                    // 未达触发阈值，弹性回缩至顶部
                    state.rawPull = 0f
                    springBack(state, scope)
                }
                return Velocity.Zero
            }
        }
    }
}

/** 松手回弹：从当前展示位移弹回 0。拖动会通过 [DiscoverPullRefreshState.animToken] 把它作废。 */
private fun springBack(
    state: DiscoverPullRefreshState,
    scope: kotlinx.coroutines.CoroutineScope
) {
    val token = ++state.animToken
    val from = state.pullDistance
    if (from <= 0.5f) {
        state.pullDistance = 0f
        return
    }
    scope.launch {
        animate(
            initialValue = from,
            targetValue = 0f,
            animationSpec = PullBackSpring
        ) { value, _ ->
            if (state.animToken == token) state.pullDistance = value
        }
        // 弹簧的 visibilityThreshold 会让它停在 0.0x 这种「几乎看不见但还在」的值上。
        // 六点之所以会一直淡淡地挂着，就是差这最后一下清零（用户 2026-11-05）。
        if (state.animToken == token) state.pullDistance = 0f
    }
}

/**
 * 触发刷新：
 * 1. 列表先立刻弹回正常位置（不再像旧版那样卡在半截）；
 * 2. 指示器留在标题行上方那片空白里，从「六根线」收成「六个点」再变形成三层圆圈；
 * 3. 转圈结束后圆圈缩小，POCKET / TUNE 从左右合拢成应用英文名，停留一拍后淡出。
 */
private fun startRefresh(
    state: DiscoverPullRefreshState,
    scope: kotlinx.coroutines.CoroutineScope,
    triggerPx: Float
) {
    if (state.isRefreshing) return
    state.isRefreshing = true
    state.dragging = false
    state.animStage = 1
    state.finishProgress = 0f
    state.frozenPull = state.pullDistance.coerceAtLeast(triggerPx)
    state.rawPull = 0f
    state.contentShift = 0f
    // 关键修复：内容立即归位，刷新动画在它上方的标题行里跑，不再把列表按在半路。
    springBack(state, scope)
    scope.launch {
        try {
            val work = launch {
                try {
                    withTimeoutOrNull(15_000L) { state.onRefresh() }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    android.util.Log.w("DiscoverRefresh", "Recommendation refresh failed: ${error.javaClass.simpleName}")
                }
            }
            // 阶段 1：六根线收成六个点，再飞散成三层圆弧（见 Header 的 morph）。
            delay(620)
            state.animStage = 2
            delay(900)
            work.join()
            state.animStage = 3
            animate(0f, 1f, animationSpec = tween(1160, easing = LinearEasing)) { value, _ ->
                state.finishProgress = value
            }
        } finally {
            state.animStage = 0
            state.isRefreshing = false
            state.frozenPull = 0f
            state.rawPull = 0f
            state.pullDistance = 0f
            state.contentShift = 0f
            state.finishProgress = 0f
            state.animToken++
            // 2026-11-05 用户：收尾时不再做整页「淡化淡入」——数据在转圈阶段就已换完，
            // 收尾动画结束时再把整页压暗一回，肉眼看就是内容「突然消失又出现」的闪烁。
        }
    }
}

private val BarHeights = floatArrayOf(0.306f, 0.681f, 1f, 0.493f, 0.772f, 0.306f)
private val SegRadiusDp = floatArrayOf(17f, 11.5f, 6f, 0f, 11.5f, 17f)
private val SegStartDeg = floatArrayOf(-95f, 135f, 250f, 0f, 265f, 15f)
private val SegSweepDeg = floatArrayOf(78f, 105f, 140f, 0f, 95f, 125f)
private val SegAlpha = floatArrayOf(1f, 0.72f, 0.6f, 1f, 0.9f, 1f)
private val SegRing = intArrayOf(0, 1, 2, -1, 1, 0)

internal const val RefreshRingCycleDegrees = 3600f
internal const val RefreshRingCycleMillis = 10500

internal fun ringSpeed(ring: Int): Float = when (ring) {
    0 -> 1f
    1 -> -0.7f
    2 -> 1.3f
    else -> 0f
}

/** smoothstep：两端斜率为 0，用来做淡入 / 淡出，不会在起止处突跳。 */
private fun smooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun cosDeg(deg: Float): Float = cos(deg * PI.toFloat() / 180f)
private fun sinDeg(deg: Float): Float = sin(deg * PI.toFloat() / 180f)

/**
 * 下拉刷新视觉指示器（2026-11-05 重做）。
 *
 * 下拉：不出现任何文字，只有 6 个点浮出，并**以各自线段的顶部为锚点向下**抽成 6 根线。
 *      六根线的长度比取自首页 / 导航栏那枚六线图标的同一组数（0.306 / 0.681 / 1 /
 *      0.493 / 0.772 / 0.306），每根以自身中心对齐 —— 所以顶边、底边都不齐平，
 *      抽满时和图标一模一样（不是六根等高的平行线）。
 * 松手：线先缩回点，6 个点不消失，直接飞向三层圆环各自的起点并扫成圆弧 ——
 *      全程几何变形，没有淡出淡入。
 * 刷新：三层圆弧差速旋转。
 * 收尾：圆环缩小，POCKET 从左、TUNE 从右滑入，圆环消失的同一刻拼成 POCKETTUNE，
 *      停一拍后整体淡出。
 */
@Composable
fun DiscoverPullRefreshHeader(
    state: DiscoverPullRefreshState,
    tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val offset = state.pullDistance
    if (!state.isRefreshing && offset <= 0.5f) return

    val density = LocalDensity.current
    val triggerPx = with(density) { RefreshTriggerDp.toPx() }
    val flyPx = with(density) { 34.dp.toPx() }

    val dragProgress = (offset / triggerPx).coerceIn(0f, 1f)
    val releaseProgress = (state.frozenPull / triggerPx).coerceIn(0f, 1f)
    val stretchProgress = if (state.isRefreshing) releaseProgress else dragProgress

    // 收线 / 飞散 / 扫弧：一条 0..1 的 morph 贯穿整个「六点变圆圈」过程。
    val morph = remember { Animatable(0f) }
    // 三层圆环的差速旋转角。
    val ringRotation = remember { Animatable(0f) }
    LaunchedEffect(state.animStage) {
        when (state.animStage) {
            0 -> morph.snapTo(0f)
            1 -> morph.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
            else -> morph.snapTo(1f)
        }
    }
    // 旋转从「按下刷新」那一刻就开始跑（不是等 morph 走完再启动）。
    // 画弧时角度乘 sweep：没成弧之前不受影响，成弧那一刻已经带着速度在转，
    // 所以不会再出现「刚拼成圆 → 停一下 → 才开始转圈」。
    // 转速 2026-11-05 三调：4 圈/秒太快 → 0.625 圈/秒又太慢（用户说像停住了）；
    // 速度保持 1050ms/圈；10 圈后才循环，使三层分别完整转过 10、-7、13 圈，循环处不跳。
    LaunchedEffect(state.isRefreshing) {
        if (state.isRefreshing) {
            ringRotation.snapTo(0f)
            ringRotation.animateTo(
                targetValue = RefreshRingCycleDegrees,
                animationSpec = infiniteRepeatable(animation = tween(RefreshRingCycleMillis, easing = LinearEasing))
            )
        } else {
            ringRotation.snapTo(0f)
        }
    }

    val appear = (offset / with(density) { 34.dp.toPx() }).coerceIn(0f, 1f)
    val headerAlpha = if (state.isRefreshing) 1f else appear

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .graphicsLayer { alpha = headerAlpha },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val shrink = FastOutSlowInEasing.transform((state.finishProgress / 0.30f).coerceIn(0f, 1f))
            val ringScale = 1f - shrink
            if (ringScale > 0f) {
                scale(ringScale, ringScale) {
                    translate(size.width / 2f, size.height / 2f) {
                        drawPullMorph(
                            tint = tint,
                            stretchProgress = stretchProgress,
                            morph = morph.value,
                            ringRotation = ringRotation.value
                        )
                    }
                }
            }
        }

        if (state.animStage == 3) {
            Row(
                modifier = Modifier.graphicsLayer { alpha = refreshWordmarkAlpha(state.finishProgress) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pocket",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = aospCjkFontFamily(),
                    color = tint.copy(alpha = 0.78f),
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.offset {
                        val textSplit = refreshWordmarkSplit(state.finishProgress)
                        IntOffset((-textSplit * flyPx).roundToInt(), 0)
                    }
                )
                Text(
                    text = "Tune",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = aospCjkFontFamily(),
                    color = tint,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.offset {
                        val textSplit = refreshWordmarkSplit(state.finishProgress)
                        IntOffset((textSplit * flyPx).roundToInt(), 0)
                    }
                )
            }
        }
    }
}

internal fun refreshWordmarkAlpha(progress: Float): Float =
    smooth((progress - 0.14f) / 0.20f) * (1f - smooth((progress - 0.65f) / 0.35f))

private fun refreshWordmarkSplit(progress: Float): Float =
    1f - FastOutSlowInEasing.transform(((progress - 0.20f) / 0.26f).coerceIn(0f, 1f))

/**
 * 6 个元素的完整状态机：
 * - morph 0.00..0.28：六根线以「顶部不动」的方式缩成六个点；
 * - morph 0.28..0.62：六个点飞向各自圆环的起点；
 * - morph 0.62..1.00：每个点从落点扫出圆弧，组成外 / 中 / 内三层。
 */
private fun DrawScope.drawPullMorph(
    tint: Color,
    stretchProgress: Float,
    morph: Float,
    ringRotation: Float
) {
    val lineW = 3.dp.toPx()
    val gap = 2.4.dp.toPx()
    val centerStep = lineW + gap
    val maxH = 22.dp.toPx()
    val strokeW = 2.2.dp.toPx()
    val totalW = lineW * 6 + gap * 5
    val startX = -totalW / 2f + lineW / 2f

    val collapse = (morph / 0.28f).coerceIn(0f, 1f)
    val flight = FastOutSlowInEasing.transform(((morph - 0.28f) / 0.34f).coerceIn(0f, 1f))
    val sweep = FastOutSlowInEasing.transform(((morph - 0.62f) / 0.38f).coerceIn(0f, 1f))

    for (i in 0 until 6) {
        val ratio = BarHeights[i]
        val x = startX + i * centerStep

        // 每根线的抽取进度按自身长度错开：短的先到顶，第三根（最长）最后长满。
        val local = (stretchProgress / (0.55f + 0.45f * ratio)).coerceIn(0f, 1f)
        val fullH = maxH * ratio
        val barH = lineW + (fullH - lineW) * local
        val collapsedH = barH + (lineW - barH) * collapse
        // 和首页 / 导航栏那枚六线图标同一套几何：每根线以自己的中心对齐。
        // 六根高度本来就不同（0.306 / 0.681 / 1 / 0.493 / 0.772 / 0.306），
        // 所以顶边、底边都不齐平 —— 不是六根一样高的平行线。
        val barTop = -fullH / 2f
        val dotTop = barTop

        if (morph <= 0.28f) {
            // 顶部锚定的圆角线/点：顶边停住，只向下抽长。
            drawRoundRect(
                color = tint,
                topLeft = Offset(x - lineW / 2f, dotTop),
                size = Size(lineW, collapsedH),
                cornerRadius = CornerRadius(lineW / 2f, lineW / 2f)
            )
            continue
        }

        val ringRadius = SegRadiusDp[i].dp.toPx()
        val startAngle = SegStartDeg[i]
        val target = Offset(
            ringRadius * cosDeg(startAngle),
            ringRadius * sinDeg(startAngle)
        )
        val dotStart = Offset(x, dotTop + lineW / 2f)
        val dotRadius = lineW / 2f + (strokeW / 2f - lineW / 2f) * flight
        // 旋转乘 sweep：点还在飞的时候不受影响，开始扫弧的那一刻才把已经积累的
        // 旋转角平滑带进来，落点和弧之间不会跳。
        val angle = startAngle + ringRotation * ringSpeed(SegRing[i]) * sweep
        val arcLeft = Offset(
            ringRadius * cosDeg(angle),
            ringRadius * sinDeg(angle)
        )

        if (morph < 0.62f) {
            val pos = lerp(dotStart, target, flight)
            drawCircle(color = tint, radius = dotRadius, center = pos)
        } else {
            val alpha = 1f + (SegAlpha[i] - 1f) * sweep
            val color = tint.copy(alpha = alpha)
            if (SegSweepDeg[i] <= 0f) {
                // 最内圈的核心点：落位后略微收小。
                drawCircle(
                    color = color,
                    radius = strokeW / 2f + (strokeW / 1.8f - strokeW / 2f) * sweep,
                    center = Offset.Zero
                )
            } else {
                val targetSweep = SegSweepDeg[i] * sweep
                if (targetSweep < 0.6f) {
                    drawCircle(color = color, radius = strokeW / 2f, center = arcLeft)
                } else {
                    drawArc(
                        color = color,
                        startAngle = angle,
                        sweepAngle = targetSweep,
                        useCenter = false,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round),
                        topLeft = Offset(-ringRadius, -ringRadius),
                        size = Size(ringRadius * 2f, ringRadius * 2f)
                    )
                }
            }
        }
    }
}
