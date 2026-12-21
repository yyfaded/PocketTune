package com.pocket.tune.ui.navigation

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.hakim.liquify.Backdrop
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberCombinedBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.hakim.liquify.catalog.ui.LocalCatalogColors
import com.hakim.liquify.effects.blur
import com.hakim.liquify.effects.lens
import com.hakim.liquify.effects.prepareLens
import com.hakim.liquify.effects.tint
import com.hakim.liquify.effects.vibrancy
import com.hakim.liquify.highlight.Highlight
import com.hakim.liquify.interaction.DampedDragAnimation
import com.hakim.liquify.interaction.InteractiveHighlight
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.liquify
import com.hakim.liquify.material.GlassMaterial
import com.hakim.liquify.material.LocalGlassMaterial
import com.hakim.liquify.material.material
import com.hakim.liquify.shadow.InnerShadow
import com.hakim.liquify.shadow.Shadow
import com.kyant.shapes.Capsule
import com.pocket.tune.ContainerSourceSpec
import com.pocket.tune.CoverNoteBadge
import com.pocket.tune.R
import com.pocket.tune.RadioSongTitle
import com.pocket.tune.SoundWaveIcon
import com.pocket.tune.UserIcon
import com.pocket.tune.player.CoverRotationState
import com.pocket.tune.player.PlayerUiState
import com.pocket.tune.ui.components.CoverImage
import com.pocket.tune.ui.player.FlClashElasticPress
import com.pocket.tune.ui.player.FlClashPlayPauseGlyph
import com.pocket.tune.ui.player.PlayerSkipGlyph
import com.pocket.tune.ui.theme.aospCjkFontFamily
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.tanh

private val ExpandedBarHeight = 60.dp
private val ClassicBarHeight = 66.dp
private val ExpandedLocateCircleDiameter = 56.dp
private val CompactCircleDiameter = 54.dp
private val ExpandedCapsuleHeight = 60.dp
private val DockHorizontalGap = 10.dp
private val ExpandedCapsuleGap = 10.dp

/**
 * Halcyon 导航栏「歌单」图标（源自 Miuix HyperOS `Notes.Regular`，Apache-2.0）。
 * 保持与原版一致的 1220.4 坐标系与圆角文档三行横线轮廓。
 */
private val HalcyonPlaylistIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "HalcyonPlaylistNotes",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 1220.4f,
        viewportHeight = 1220.4f
    ).apply {
        group(scaleY = -1f, translationY = 1220.4f) {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(932.7f, 123.7f)
                quadTo(986.7f, 151.7f, 1011.7f, 202.7f)
                quadTo(1026.7f, 231.7f, 1030.2f, 272.7f)
                quadTo(1033.7f, 313.7f, 1033.7f, 409.7f)
                verticalLineTo(964.7f)
                quadTo(1033.7f, 1012.7f, 1032.2f, 1033.2f)
                quadTo(1030.7f, 1053.7f, 1023.7f, 1067.7f)
                quadTo(1010.7f, 1093.7f, 983.7f, 1107.7f)
                quadTo(969.7f, 1115.7f, 949.2f, 1117.2f)
                quadTo(928.7f, 1118.7f, 880.7f, 1118.7f)
                horizontalLineTo(493.7f)
                quadTo(398.7f, 1118.7f, 357.7f, 1115.2f)
                quadTo(316.7f, 1111.7f, 286.7f, 1096.7f)
                quadTo(233.7f, 1067.7f, 208.7f, 1017.7f)
                quadTo(193.7f, 988.7f, 190.2f, 947.7f)
                quadTo(186.7f, 906.7f, 186.7f, 810.7f)
                verticalLineTo(255.7f)
                quadTo(186.7f, 207.7f, 188.2f, 187.2f)
                quadTo(189.7f, 166.7f, 196.7f, 152.7f)
                quadTo(209.7f, 126.7f, 236.7f, 112.7f)
                quadTo(250.7f, 104.7f, 271.2f, 103.2f)
                quadTo(291.7f, 101.7f, 339.7f, 101.7f)
                horizontalLineTo(725.7f)
                quadTo(821.7f, 101.7f, 862.7f, 105.2f)
                quadTo(903.7f, 108.7f, 932.7f, 123.7f)
                close()

                moveTo(271.7f, 228.7f)
                verticalLineTo(855.7f)
                quadTo(271.7f, 910.7f, 273.7f, 934.7f)
                quadTo(275.7f, 958.7f, 283.7f, 974.7f)
                quadTo(299.7f, 1004.7f, 329.7f, 1020.7f)
                quadTo(346.7f, 1028.7f, 370.2f, 1030.7f)
                quadTo(393.7f, 1032.7f, 449.7f, 1032.7f)
                horizontalLineTo(908.7f)
                quadTo(933.7f, 1032.7f, 941.2f, 1024.7f)
                quadTo(948.7f, 1016.7f, 948.7f, 990.7f)
                verticalLineTo(363.7f)
                quadTo(948.7f, 309.7f, 946.7f, 285.7f)
                quadTo(944.7f, 261.7f, 935.7f, 245.7f)
                quadTo(921.7f, 216.7f, 889.7f, 199.7f)
                quadTo(873.7f, 191.7f, 850.2f, 189.7f)
                quadTo(826.7f, 187.7f, 770.7f, 187.7f)
                horizontalLineTo(302.7f)
                quadTo(285.7f, 187.7f, 278.7f, 196.7f)
                quadTo(271.7f, 205.7f, 271.7f, 228.7f)
                close()

                moveTo(677.7f, 382.7f)
                verticalLineTo(407.7f)
                quadTo(677.7f, 423.7f, 669.2f, 430.2f)
                quadTo(660.7f, 436.7f, 643.7f, 436.7f)
                horizontalLineTo(424.7f)
                quadTo(406.7f, 436.7f, 398.7f, 430.2f)
                quadTo(390.7f, 423.7f, 390.7f, 405.7f)
                verticalLineTo(382.7f)
                quadTo(390.7f, 365.7f, 398.7f, 358.7f)
                quadTo(406.7f, 351.7f, 424.7f, 351.7f)
                horizontalLineTo(643.7f)
                quadTo(661.7f, 351.7f, 669.7f, 358.7f)
                quadTo(677.7f, 365.7f, 677.7f, 382.7f)
                close()

                moveTo(829.7f, 814.7f)
                verticalLineTo(839.7f)
                quadTo(829.7f, 855.7f, 821.7f, 862.2f)
                quadTo(813.7f, 868.7f, 796.7f, 868.7f)
                horizontalLineTo(422.7f)
                quadTo(406.7f, 868.7f, 398.7f, 861.7f)
                quadTo(390.7f, 854.7f, 390.7f, 839.7f)
                verticalLineTo(814.7f)
                quadTo(390.7f, 797.7f, 399.2f, 790.7f)
                quadTo(407.7f, 783.7f, 422.7f, 783.7f)
                horizontalLineTo(796.7f)
                quadTo(813.7f, 783.7f, 821.7f, 790.7f)
                quadTo(829.7f, 797.7f, 829.7f, 814.7f)
                close()

                moveTo(829.7f, 597.7f)
                verticalLineTo(622.7f)
                quadTo(829.7f, 638.7f, 821.7f, 645.2f)
                quadTo(813.7f, 651.7f, 796.7f, 651.7f)
                horizontalLineTo(422.7f)
                quadTo(406.7f, 651.7f, 398.7f, 644.7f)
                quadTo(390.7f, 637.7f, 390.7f, 622.7f)
                verticalLineTo(597.7f)
                quadTo(390.7f, 580.7f, 399.2f, 573.7f)
                quadTo(407.7f, 566.7f, 422.7f, 566.7f)
                horizontalLineTo(796.7f)
                quadTo(813.7f, 566.7f, 821.7f, 573.7f)
                quadTo(829.7f, 580.7f, 829.7f, 597.7f)
                close()
            }
        }
    }.build()
}

/**
 * 双弹簧滚动收展控制器：
 * - 向下滚动收起时：横向（导航栏左缩、音乐胶囊收窄、隐藏上下曲）先行，纵向（音乐胶囊下沉入槽）紧随，零重叠；
 * - 向上滚动或点击左侧圆钮展开时：纵向（音乐胶囊上浮离槽）先行，横向（胶囊向两侧展宽、导航栏向右延展）紧随；
 * - 当前没有音乐胶囊时（`lockedExpanded = true`），保持导航栏稳定展开不塌缩。
 */
@Stable
internal class FloatingDockScrollMotion(
    private val scope: CoroutineScope,
    private val density: Float,
    private val atTop: () -> Boolean,
    private val lockedExpanded: () -> Boolean,
    private val autoCollapseEnabled: () -> Boolean,
    private val onVerticalUserScroll: (Float, Long) -> Unit
) {
    private val horizontal = Animatable(0f)
    private val vertical = Animatable(0f)
    private var horizontalJob: Job? = null
    private var verticalJob: Job? = null
    private var compactGoal = false
    private var direction = 0f
    private var distance = 0f
    private var filteredSpeed = 0f
    private var lastSampleNanos = 0L
    private var held = false
    private var heldHorizontalSpeed = 0f
    private var heldVerticalSpeed = 0f
    private var suppressScrollDepth = 0

    fun horizontalProgress(): Float = horizontal.value.coerceIn(-0.04f, 1.04f)
    fun verticalProgress(): Float = vertical.value.coerceIn(-0.04f, 1.04f)
    val isCompactTarget: Boolean get() = compactGoal

    fun beginNestedScrollSuppression() {
        if (suppressScrollDepth++ == 0) resetScrollGesture()
    }

    fun endNestedScrollSuppression() {
        suppressScrollDepth = (suppressScrollDepth - 1).coerceAtLeast(0)
    }

    fun hold() {
        if (held) return
        heldHorizontalSpeed = horizontal.velocity
        heldVerticalSpeed = vertical.velocity
        held = true
        horizontalJob?.cancel()
        verticalJob?.cancel()
    }

    fun releaseHold(resumeMotion: Boolean = true) {
        if (!held) return
        held = false
        val targetCompact = compactGoal && !lockedExpanded()
        val destination = if (targetCompact) 1f else 0f
        if (targetCompact != compactGoal || horizontal.value != destination || vertical.value != destination) {
            moveTo(
                compact = targetCompact,
                force = true,
                horizontalInitial = if (resumeMotion) heldHorizontalSpeed else 0f,
                verticalInitial = if (resumeMotion) heldVerticalSpeed else 0f
            )
        }
        heldHorizontalSpeed = 0f
        heldVerticalSpeed = 0f
    }

    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            if (suppressScrollDepth > 0 || source != NestedScrollSource.UserInput ||
                abs(consumed.x) > abs(consumed.y)
            ) return Offset.Zero

            val deltaDp = dockConsumedScrollDp(consumed.x, consumed.y, density)
            if (deltaDp == 0f) return Offset.Zero
            val now = System.nanoTime()
            onVerticalUserScroll(deltaDp, now)
            if (!lockedExpanded() && autoCollapseEnabled()) consumeScroll(deltaDp, now)
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            resetScrollGesture()
            return Velocity.Zero
        }
    }

    private fun consumeScroll(deltaDp: Float, nowNanos: Long) {
        if (held || lockedExpanded() || !autoCollapseEnabled()) return
        if (atTop() && deltaDp < 0f) {
            reveal()
            return
        }
        if (abs(deltaDp) < 0.01f) return
        val elapsed = if (lastSampleNanos == 0L) 1f / 60f
        else ((nowNanos - lastSampleNanos) / 1_000_000_000f).coerceAtLeast(0.001f)
        lastSampleNanos = nowNanos
        val nextDirection = sign(deltaDp)
        if (direction != nextDirection || elapsed > 0.14f) {
            direction = nextDirection
            distance = 0f
            filteredSpeed = 0f
        }
        distance += abs(deltaDp)
        val dt = elapsed.coerceAtMost(0.064f)
        val weight = 1f - exp(-dt / 0.045f)
        filteredSpeed += (abs(deltaDp) / dt - filteredSpeed) * weight

        val hide = direction > 0f &&
            ((distance >= 16f && filteredSpeed >= 100f) || distance >= 38f)
        val show = direction < 0f && distance >= 9f
        if (hide) moveTo(compact = true)
        else if (show) moveTo(compact = false)
    }

    fun resetScrollGesture() {
        direction = 0f
        distance = 0f
        filteredSpeed = 0f
        lastSampleNanos = 0L
    }

    fun reveal() {
        resetScrollGesture()
        moveTo(compact = false)
    }

    fun collapse() {
        if (lockedExpanded()) return
        resetScrollGesture()
        moveTo(compact = true)
    }

    private fun moveTo(
        compact: Boolean,
        force: Boolean = false,
        horizontalInitial: Float? = null,
        verticalInitial: Float? = null
    ) {
        val effectiveCompact = compact && !lockedExpanded()
        val destination = if (effectiveCompact) 1f else 0f
        if (compactGoal == effectiveCompact && !force && (held ||
                ((horizontalJob?.isActive == true || horizontal.value == destination) &&
                    (verticalJob?.isActive == true || vertical.value == destination)))
        ) {
            return
        }
        compactGoal = effectiveCompact
        if (held) return
        val hSpeed = horizontalInitial ?: horizontal.velocity
        val vSpeed = verticalInitial ?: vertical.velocity
        horizontalJob?.cancel()
        verticalJob?.cancel()
        val damping = 0.94f
        val hStiffness = if (effectiveCompact) 960f else 380f
        val vStiffness = if (effectiveCompact) 280f else 920f
        horizontalJob = scope.launch {
            horizontal.animateTo(
                targetValue = destination,
                animationSpec = spring(
                    dampingRatio = damping,
                    stiffness = hStiffness,
                    visibilityThreshold = 0.0015f
                ),
                initialVelocity = hSpeed
            )
            Unit
        }
        verticalJob = scope.launch {
            vertical.animateTo(
                targetValue = destination,
                animationSpec = spring(
                    dampingRatio = damping,
                    stiffness = vStiffness,
                    visibilityThreshold = 0.0015f
                ),
                initialVelocity = vSpeed
            )
            Unit
        }
    }

    fun cancel() {
        horizontalJob?.cancel()
        verticalJob?.cancel()
    }
}

// A pull on a non-scrollable page contributes zero, even when overscroll moves pixels.
internal fun dockConsumedScrollDp(x: Float, y: Float, density: Float): Float =
    if (abs(y) >= abs(x) && abs(y) > 0.01f) -y / density else 0f

@Composable
internal fun rememberFloatingDockScrollMotion(
    resetKey: Any?,
    atTop: () -> Boolean,
    lockedExpanded: Boolean,
    autoCollapseEnabled: Boolean = true,
    onVerticalUserScroll: (Float, Long) -> Unit = { _, _ -> }
): FloatingDockScrollMotion {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    val currentAtTop by rememberUpdatedState(atTop)
    val currentLocked by rememberUpdatedState(lockedExpanded)
    val currentAutoCollapse by rememberUpdatedState(autoCollapseEnabled)
    val currentOnVerticalUserScroll by rememberUpdatedState(onVerticalUserScroll)
    val motion = remember(scope, density) {
        FloatingDockScrollMotion(
            scope = scope,
            density = density,
            atTop = { currentAtTop() },
            lockedExpanded = { currentLocked },
            autoCollapseEnabled = { currentAutoCollapse },
            onVerticalUserScroll = { delta, now -> currentOnVerticalUserScroll(delta, now) }
        )
    }
    LaunchedEffect(motion, resetKey, autoCollapseEnabled) {
        motion.resetScrollGesture()
        Unit
    }
    LaunchedEffect(motion, lockedExpanded, autoCollapseEnabled) {
        if (lockedExpanded || !autoCollapseEnabled) motion.reveal()
        Unit
    }
    DisposableEffect(motion) {
        onDispose { motion.cancel() }
    }
    return motion
}

internal val LocalDockScrollMotion = staticCompositionLocalOf<FloatingDockScrollMotion?> { null }
internal val LocalDockOccupiedHeight = staticCompositionLocalOf<() -> Dp> { { 0.dp } }

/**
 * 抑制内部局部滚动容器（如专属乐流三行曲目卡内嵌列表、「包含歌单」子菜单、灵动岛设置抽屉）
 * 将滚动事件冒泡至主页面的底栏收展控制器，避免滑动子列表时误触发导航栏收缩或展开。
 */
internal fun Modifier.suppressDockScrollCollapse(
    enabled: Boolean = true,
    scrollState: ScrollableState? = null
): Modifier = composed {
    val motion = LocalDockScrollMotion.current
    if (motion == null || !enabled) return@composed this

    // 覆盖惯性滑行（fling）期间：只要内层列表还在滚动就持续抑制底栏联动
    if (scrollState != null) {
        LaunchedEffect(motion, scrollState) {
            var suppressed = false
            try {
                snapshotFlow { scrollState.isScrollInProgress }.collect { scrolling ->
                    if (scrolling && !suppressed) {
                        suppressed = true
                        motion.beginNestedScrollSuppression()
                    } else if (!scrolling && suppressed) {
                        suppressed = false
                        motion.endNestedScrollSuppression()
                    }
                }
            } finally {
                if (suppressed) motion.endNestedScrollSuppression()
            }
            Unit
        }
    }

    // 覆盖手指按住拖动全过程（Initial 阶段先于子列表消费前立即加锁，抬手立即释放）
    val latestMotion by rememberUpdatedState(motion)
    this.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val m = latestMotion
            m.beginNestedScrollSuppression()
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                } while (event.changes.any { it.pressed })
            } finally {
                m.endNestedScrollSuppression()
            }
        }
    }
}

/**
 * 供整屏抽屉/浮层使用的持续抑制：只要抽屉或浮层挂载期间，禁止其内部滚动影响底部导航栏状态。
 */
@Composable
internal fun SuppressDockScrollWhileMounted(active: Boolean = true) {
    val motion = LocalDockScrollMotion.current
    DisposableEffect(motion, active) {
        if (motion != null && active) {
            motion.beginNestedScrollSuppression()
            onDispose { motion.endNestedScrollSuppression() }
        } else {
            onDispose { }
        }
    }
}

/**
 * 底部双层液态玻璃悬浮导航栏 + 上方独立音乐胶囊：
 * - 底层左侧三槽导航栏：`[ 首页（为你推荐） | 歌单（我的歌单） | 用户 ]`
 *   · 按住/长按/拖动灰色胶囊指示器放大为包裹导航栏的全折射液态玻璃透镜并可在三页间滑选；
 *   · 双击或连续多次点击当前所在页签即可触发置顶返回列表顶部（首页、我的歌单、用户页均支持）。
 * - 底层右侧独立圆形液态玻璃「返回定位」按钮（展开态 56dp 视觉等高对齐 60dp 导航栏，无按压泛白）。
 * - 上层悬浮音乐胶囊（展开态高度 60dp）：仅在当前存在音乐队列时显示（无音乐时自动隐藏）；
 *   · 左侧旋转圆形封面 + 中间双行不遮首字淡化走马灯 + 右侧与导航栏同款灰色的上一首/形变播放暂停/下一首（无黑色圆底）。
 * - 列表下滑收起时：左侧导航栏缩为当前页签圆钮（54dp），音乐胶囊收窄隐去上下曲并落入底行中央（54dp）；点击左侧圆钮或上滑丝滑展开。
 */
@Composable
internal fun FloatingDockAndMusicCapsule(
    activeDockTab: Int,
    onSelectDockTab: (Int) -> Unit,
    onScrollTop: () -> Unit,
    onLocatePlaying: () -> Unit,
    hasMusicCapsule: Boolean,
    playerState: PlayerUiState,
    defaultCoverVariant: Int,
    coverRotation: CoverRotationState?,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenPlayer: (ContainerSourceSpec) -> Unit,
    onBottomBadgeBoundsChanged: (Rect) -> Unit,
    activeSourceSpec: ContainerSourceSpec?,
    transitionProgress: Float,
    isPlayerActive: Boolean,
    backdrop: Backdrop,
    containerColor: Color,
    indicatorColor: Color,
    glassEnabled: Boolean,
    dockProgress: Float,
    bottomInset: Dp,
    bottomCornerRadius: Dp,
    scrollMotion: FloatingDockScrollMotion,
    onGlassEngagedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    dockGlassMaterial: GlassMaterial = LocalGlassMaterial.current,
    dockHighlight: Highlight? = Highlight.Default,
    dockCornerRadiusOverride: Dp? = null,
    dockStretching: Boolean = false,
    dockSolidShadowProgress: Float = 0f,
    solidShadowElevationOverride: Dp? = null,
    backdropLuma: Float = if (LocalCatalogColors.current.isLight) 0.95f else 0.08f,
    horizontalMargin: Dp = 16.dp,
    openPlayerOnTap: Boolean = true
) {
    val density = LocalDensity.current
    val catalogColors = LocalCatalogColors.current
    val currentMotion by rememberUpdatedState(scrollMotion)
    var navGlassEngaged by remember { mutableStateOf(false) }
    var navCompactDragging by remember { mutableStateOf(false) }
    var locateDragging by remember { mutableStateOf(false) }

    // 针对 7 处灰色图标（导航栏未选中三图标 + 收缩态静止圆钮 + 定位静止图标 + 音乐胶囊上/下曲与播放暂停）：
    // 根据底栏背后实际背景感知亮度自适应调节灰阶深度（浅色模式下背景越偏暗灰/黑灰，图标灰色越深越趋近黑，
    // 始终保持清晰可辨；选中态纯黑/暗色纯白保持不变）。
    val targetAdaptiveGray = resolveAdaptiveDockGray(
        backdropLuma = backdropLuma,
        isLight = catalogColors.isLight,
        overlayTint = if (glassEnabled) dockGlassMaterial.tint else containerColor
    )
    val adaptiveRestGray = animateColorAsState(
        targetValue = targetAdaptiveGray,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "dockAdaptiveRestGray"
    )
    val resolvedSolidElevation = solidShadowElevationOverride ?: if (catalogColors.isLight) 8.dp else 12.dp
    val transitionCardShadow: Shadow? = remember(dockSolidShadowProgress, catalogColors.isLight, resolvedSolidElevation) {
        val p = dockSolidShadowProgress.coerceIn(0f, 1f)
        if (p <= 0.005f || resolvedSolidElevation <= 0.dp) {
            null
        } else {
            Shadow(
                radius = resolvedSolidElevation,
                offset = DpOffset(0.dp, (resolvedSolidElevation.value * 0.25f).dp),
                color = Color.Black.copy(alpha = (if (catalogColors.isLight) 0.09f else 0.22f) * p)
            )
        }
    }

    // 仅挂在三个真实玻璃实体上，避免拦截收缩态上方空白区域的手势。
    val holdOnVisibleSurface = remember {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                currentMotion.hold()
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                } finally {
                    currentMotion.releaseHold()
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.BottomCenter
    ) {
        val safeWidth = maxWidth
        val outerSidePadding = lerpDp(horizontalMargin, 8.dp, dockProgress)
        val rowWidth = (safeWidth - outerSidePadding * 2f)
            .coerceAtMost(lerpDp(500.dp, safeWidth, dockProgress))
            .coerceAtLeast(CompactCircleDiameter * 3f + DockHorizontalGap * 2f)
        val rowWidthPx = with(density) { rowWidth.toPx() }
        val expandedBarH = lerpDp(ExpandedBarHeight, ClassicBarHeight, dockProgress)
        val expandedBarHPx = with(density) { expandedBarH.toPx() }
        val expandedLocateDiaPx = with(density) {
            lerpDp(ExpandedLocateCircleDiameter, ClassicBarHeight - 4.dp, dockProgress).toPx()
        }
        val compactDiaPx = with(density) { CompactCircleDiameter.toPx() }
        val gapPx = with(density) { DockHorizontalGap.toPx() }
        val expandedNavWidthPx = (rowWidthPx - expandedLocateDiaPx - gapPx).coerceAtLeast(compactDiaPx)
        val expandedCapsuleHPx = with(density) { ExpandedCapsuleHeight.toPx() }
        val miniGapPx = with(density) { ExpandedCapsuleGap.toPx() }

        Box(
            modifier = Modifier
                .padding(bottom = bottomInset)
                .width(rowWidth)
                .height(expandedBarH + ExpandedCapsuleGap + ExpandedCapsuleHeight + 12.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            // ── 底层：左侧三槽悬浮导航栏（首页 | 歌单 | 用户，双击当前页签置顶） + 右侧独立圆形返回定位钮 ──
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .zIndex(if (navGlassEngaged || navCompactDragging || locateDragging) 10f else 1f)
                    .layout { measurable, constraints ->
                        val v = scrollMotion.verticalProgress().coerceIn(0f, 1f)
                        val rowH = lerp(expandedBarHPx, compactDiaPx, v).roundToInt().coerceAtLeast(1)
                        val child = measurable.measure(
                            Constraints.fixed(constraints.maxWidth.coerceAtLeast(1), rowH)
                        )
                        layout(child.width, rowH) {
                            child.place(0, 0)
                        }
                    }
            ) {
                NavDockCapsule(
                    activeDockTab = activeDockTab,
                    onSelectDockTab = onSelectDockTab,
                    onScrollTop = onScrollTop,
                    onReveal = { scrollMotion.reveal() },
                    horizontalProgress = { scrollMotion.horizontalProgress() },
                    verticalProgress = { scrollMotion.verticalProgress() },
                    expandedWidthPx = expandedNavWidthPx,
                    compactDiameterPx = compactDiaPx,
                    expandedHeightPx = expandedBarHPx,
                    backdrop = backdrop,
                    containerColor = containerColor,
                    indicatorColor = indicatorColor,
                    glassEnabled = glassEnabled,
                    dockGlassMaterial = dockGlassMaterial,
                    dockHighlight = dockHighlight,
                    dockCornerRadiusOverride = dockCornerRadiusOverride,
                    dockStretching = dockStretching,
                    dockCardShadow = transitionCardShadow,
                    solidShadowElevation = resolvedSolidElevation,
                    adaptiveRestGray = adaptiveRestGray,
                    dockProgress = dockProgress,
                    bottomCornerRadius = bottomCornerRadius,
                    onGlassEngagedChange = { engaged ->
                        navGlassEngaged = engaged
                        onGlassEngagedChange(engaged)
                    },
                    onCompactDragActiveChange = { navCompactDragging = it },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .zIndex(if (navGlassEngaged || navCompactDragging) 12f else 0f)
                        .then(holdOnVisibleSurface)
                )

                DockLocateCircleButton(
                    backdrop = backdrop,
                    containerColor = containerColor,
                    glassEnabled = glassEnabled,
                    dockGlassMaterial = dockGlassMaterial,
                    dockHighlight = dockHighlight,
                    dockCornerRadiusOverride = dockCornerRadiusOverride,
                    dockStretching = dockStretching,
                    dockCardShadow = transitionCardShadow,
                    solidShadowElevation = resolvedSolidElevation,
                    restIconTint = adaptiveRestGray,
                    diameterPx = {
                        val v = scrollMotion.verticalProgress().coerceIn(0f, 1f)
                        lerp(expandedLocateDiaPx, compactDiaPx, v).roundToInt().coerceAtLeast(1)
                    },
                    onDragActiveChange = { locateDragging = it },
                    onClick = onLocatePlaying,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .zIndex(if (locateDragging) 12f else 1f)
                        .then(holdOnVisibleSurface)
                )
            }

            // ── 上层（仅存在音乐时展示；展开态比底行窄 10dp；支持跟手上下拖动零卡顿收展）：悬浮音乐胶囊 ──
            AnimatedVisibility(
                visible = hasMusicCapsule,
                enter = fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                    scaleIn(tween(260, easing = FastOutSlowInEasing), initialScale = 0.92f),
                exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                    scaleOut(tween(180, easing = FastOutSlowInEasing), targetScale = 0.92f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(2f)
                    .layout { measurable, _ ->
                        val hClamped = scrollMotion.horizontalProgress().coerceIn(0f, 1f)
                        val vRaw = scrollMotion.verticalProgress()
                        val vClamped = vRaw.coerceIn(0f, 1f)
                        // 展开态左右各内缩 5dp（总宽度缩短 10dp），收起态无缝对齐中间槽位
                        val expandedSideInsetPx = 5.dp.toPx()
                        val compactSideInsetPx = compactDiaPx + gapPx
                        val sideInsetPx = lerp(expandedSideInsetPx, compactSideInsetPx, hClamped)
                        val capsuleW = (rowWidthPx - 2f * sideInsetPx)
                            .roundToInt()
                            .coerceAtLeast(compactDiaPx.roundToInt())
                        val capsuleH = lerp(expandedCapsuleHPx, compactDiaPx, vClamped)
                            .roundToInt()
                            .coerceAtLeast(1)
                        val child = measurable.measure(Constraints.fixed(capsuleW, capsuleH))
                        val liftPx = ((expandedBarHPx + miniGapPx) * (1f - vRaw)).roundToInt()
                        layout(capsuleW, capsuleH) {
                            child.place(0, -liftPx)
                        }
                    }
            ) {
                FloatingMusicCapsule(
                    playerState = playerState,
                    defaultCoverVariant = defaultCoverVariant,
                    coverRotation = coverRotation,
                    scrollMotion = scrollMotion,
                    backdrop = backdrop,
                    containerColor = containerColor,
                    glassEnabled = glassEnabled,
                    dockGlassMaterial = dockGlassMaterial,
                    dockHighlight = dockHighlight,
                    dockCornerRadiusOverride = dockCornerRadiusOverride,
                    dockCardShadow = transitionCardShadow,
                    solidShadowElevation = resolvedSolidElevation,
                    adaptiveControlGray = adaptiveRestGray,
                    openPlayerOnTap = openPlayerOnTap,
                    onTogglePlayPause = onTogglePlayPause,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onOpenPlayer = onOpenPlayer,
                    onBottomBadgeBoundsChanged = onBottomBadgeBoundsChanged,
                    activeSourceSpec = activeSourceSpec,
                    transitionProgress = transitionProgress,
                    isPlayerActive = isPlayerActive,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/**
 * 左侧悬浮导航栏：
 * - 展开态三槽：`[ 首页 (0) | 歌单 (1) | 用户 (2) ]`；
 * - 完整复刻原版 LiquidBottomTabs：灰胶囊指示器在 3 槽布局下宽度 ~95dp、高度 52dp，
 *   按住/长按/拖动时按 78/56（~1.39x）放大至 ~132dp × 72.4dp，上下包住 60dp 导航栏并化为全折射液态玻璃透镜；
 * - 双击或连续多次点击当前所在页签图标即可平滑置顶（首页、我的歌单、用户页均支持）；
 * - 收起态：向左缩为 54dp 圆钮并显示当前激活页签图标，点击即展开。
 */
@Composable
private fun NavDockCapsule(
    activeDockTab: Int,
    onSelectDockTab: (Int) -> Unit,
    onScrollTop: () -> Unit,
    onReveal: () -> Unit,
    horizontalProgress: () -> Float,
    verticalProgress: () -> Float,
    expandedWidthPx: Float,
    compactDiameterPx: Float,
    expandedHeightPx: Float,
    backdrop: Backdrop,
    containerColor: Color,
    indicatorColor: Color,
    glassEnabled: Boolean,
    dockGlassMaterial: GlassMaterial,
    dockHighlight: Highlight?,
    dockCornerRadiusOverride: Dp?,
    dockStretching: Boolean,
    dockCardShadow: Shadow?,
    solidShadowElevation: Dp,
    adaptiveRestGray: State<Color>,
    dockProgress: Float,
    bottomCornerRadius: Dp,
    onGlassEngagedChange: (Boolean) -> Unit,
    onCompactDragActiveChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCatalogColors.current
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val uiGlassMaterial = dockGlassMaterial
    val floatingFraction = (1f - dockProgress).fastCoerceIn(0f, 1f)

    // 未选中与收缩静止图标采用背景感知自适应灰色；选中态（灰色指示器下）永远保持纯黑 / 暗色纯白不变。
    val selectedIconColor = if (colors.isLight) Color.Black else Color.White

    // 4dp 四边统一留白 + 精确净距映射：
    // 顶/底净距维持 4.5dp，液态玻璃最左到最右总宽微缩 0.1dp（左右各 4.45dp），静止灰色指示器尺寸完全不变。
    val insetDp = 4.dp
    val insetPx = with(density) { insetDp.toPx() }
    val cellW = ((expandedWidthPx - 2f * insetPx) / 3f).coerceAtLeast(1f)
    val indicatorHeightPx = (expandedHeightPx - 2f * insetPx).coerceAtLeast(1f)
    val indicatorHeightDp = with(density) { indicatorHeightPx.toDp() }
    val compactInnerSizePx = (compactDiameterPx - 2f * insetPx).coerceAtLeast(1f)
    val barExpandPx = with(density) { 16.dp.toPx() }
    val targetVerticalMarginPx = with(density) { 4.5.dp.toPx() }
    val targetHorizontalMarginPx = with(density) { 4.45.dp.toPx() }
    val barVerticalGrowEachSidePx = expandedHeightPx * (barExpandPx * 0.5f) / expandedWidthPx.coerceAtLeast(1f)
    val targetGlassHeightPx = expandedHeightPx + 2f * (barVerticalGrowEachSidePx + targetVerticalMarginPx)
    val targetPressedScaleY = (targetGlassHeightPx / indicatorHeightPx).coerceIn(1.20f, 1.65f)
    // 左侧：指示器静止左缘 +insetPx，导航栏按压左缘 -barExpandPx/2，目标玻璃左缘 -(barExpandPx/2 + 4.45dp)
    val targetHorizontalHalfGrowPx = insetPx + barExpandPx * 0.5f + targetHorizontalMarginPx
    val targetPressedScaleX = (1f + 2f * targetHorizontalHalfGrowPx / cellW).coerceIn(1.18f, 1.65f)
    val basePressedScale = 78f / 56f
    val maxDragShiftPx = with(density) { 4.dp.toPx() }
    val tapSlopPx = with(density) { 10.dp.toPx() }

    val animationScope = rememberCoroutineScope()
    val latestCellW by rememberUpdatedState(cellW)
    val latestIsLtr by rememberUpdatedState(isLtr)
    val latestActiveTab by rememberUpdatedState(activeDockTab.coerceIn(0, 2))
    val currentOnSelectTab by rememberUpdatedState(onSelectDockTab)
    val currentOnScrollTop by rememberUpdatedState(onScrollTop)
    val currentOnReveal by rememberUpdatedState(onReveal)
    val currentEngagedCallback by rememberUpdatedState(onGlassEngagedChange)

    // 双击/多次点击当前页签置顶计时状态（支持双击及连续多次点击置顶）
    val lastActiveTapState = remember { longArrayOf(0L, -1L) } // [0]=timestampMs, [1]=tabIndex
    val handleTabTapOrMultiTop: (Int) -> Unit = remember {
        { tabIndex ->
            if (tabIndex == latestActiveTab) {
                val now = SystemClock.uptimeMillis()
                val prevTime = lastActiveTapState[0]
                val prevTab = lastActiveTapState[1].toInt()
                lastActiveTapState[0] = now
                lastActiveTapState[1] = tabIndex.toLong()
                if (prevTab == tabIndex && now - prevTime in 1L..450L) {
                    currentOnScrollTop()
                }
            } else {
                lastActiveTapState[0] = 0L
                lastActiveTapState[1] = -1L
                currentOnSelectTab(tabIndex)
            }
        }
    }

    val dragTravelPx = remember { floatArrayOf(0f) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var dragOffsetReturn by remember { mutableStateOf<Job?>(null) }
    val dampedDragAnimation = remember(animationScope) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = activeDockTab.coerceIn(0, 2).toFloat(),
            valueRange = 0f..2f,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 78f / 56f,
            onDragStarted = {
                dragTravelPx[0] = 0f
                dragOffsetReturn?.cancel()
            },
            onDragStopped = {
                val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, 2)
                val wasTapWithoutDrag = dragTravelPx[0] < tapSlopPx && targetIndex == latestActiveTab
                if (abs(targetValue - targetIndex.toFloat()) > 0.001f) {
                    animateToValue(targetIndex.toFloat())
                }
                if (wasTapWithoutDrag) {
                    handleTabTapOrMultiTop(targetIndex)
                } else {
                    lastActiveTapState[0] = 0L
                    lastActiveTapState[1] = -1L
                    currentOnSelectTab(targetIndex)
                }
                if (dragOffsetPx != 0f) {
                    dragOffsetReturn = animationScope.launch {
                        animate(dragOffsetPx, 0f, animationSpec = spring(1f, 300f, 0.5f)) { value, _ ->
                            dragOffsetPx = value
                        }
                    }
                }
            },
            onDrag = { _, dragAmount ->
                dragTravelPx[0] += abs(dragAmount.x)
                val step = latestCellW.coerceAtLeast(1f)
                updateValue(
                    (targetValue + dragAmount.x / step * if (latestIsLtr) 1f else -1f)
                        .fastCoerceIn(0f, 2f)
                )
                dragOffsetPx += dragAmount.x
            }
        )
    }

    // 仅在页签真实变更且非拖拽刚落位时触发指示器滑行动画（冷启动首帧静止不弹跳，拖拽松手不二次回弹）
    LaunchedEffect(dampedDragAnimation) {
        snapshotFlow { latestActiveTab }
            .drop(1)
            .collect { tab ->
                if (abs(dampedDragAnimation.targetValue - tab.toFloat()) > 0.01f) {
                    dampedDragAnimation.animateToValue(tab.toFloat())
                }
            }
        Unit
    }

    val expandedInteractionWeight: () -> Float = {
        val h = horizontalProgress().coerceIn(0f, 1f)
        (1f - h / 0.25f).coerceIn(0f, 1f) * floatingFraction
    }
    val pressProvider: () -> Float = { dampedDragAnimation.pressProgress * expandedInteractionWeight() }
    val panelDragOffsetPx: () -> Float = {
        val fraction = (dragOffsetPx / expandedWidthPx.coerceAtLeast(1f)).fastCoerceIn(-1f, 1f)
        maxDragShiftPx * fraction.sign * EaseOut.transform(abs(fraction)) * expandedInteractionWeight()
    }

    val interactiveHighlight = remember(animationScope) {
        InteractiveHighlight(
            animationScope = animationScope,
            tracksConsumedDrags = true,
            position = { size, _ ->
                val step = latestCellW
                Offset(
                    if (latestIsLtr) {
                        insetPx + dampedDragAnimation.value * step + step * 0.5f + panelDragOffsetPx()
                    } else {
                        size.width - insetPx - dampedDragAnimation.value * step - step * 0.5f + panelDragOffsetPx()
                    },
                    size.height / 2f
                )
            }
        )
    }

    // 收缩圆钮按压放大 + 丝滑变色 + 上下左右四向弹性拖动（与右侧定位圆钮完全同款物理手感，无泛白）
    val compactPressProgress = remember { Animatable(0f) }
    val compactInkProgress = remember { Animatable(0f) }
    val compactDragOffset = remember {
        Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)
    }
    val currentCompactDragActive by rememberUpdatedState(onCompactDragActiveChange)

    LaunchedEffect(compactPressProgress, compactDragOffset) {
        snapshotFlow {
            compactPressProgress.value > 0.005f || compactDragOffset.value.getDistance() > 0.5f
        }.collect { active ->
            currentCompactDragActive(active)
        }
        Unit
    }

    val applyCompactTransform: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit = {
        val compactWeight = ((horizontalProgress().coerceIn(0f, 1f) - 0.35f) / 0.65f).coerceIn(0f, 1f)
        if (compactWeight > 0.001f && size.width > 0f && size.height > 0f) {
            val rawOffset = compactDragOffset.value
            val maxOffset = size.minDimension
            if (maxOffset > 0f && (rawOffset.x != 0f || rawOffset.y != 0f)) {
                translationX += maxOffset * tanh(0.15f * rawOffset.x / maxOffset) * compactWeight
                translationY += maxOffset * tanh(0.15f * rawOffset.y / maxOffset) * compactWeight
            }
            val growth = maxOf(4.dp.toPx(), size.minDimension * 0.06f)
            val baseScale = 1f + (growth / size.height.coerceAtLeast(1f)) * compactPressProgress.value * compactWeight
            if (dockStretching && (rawOffset.x != 0f || rawOffset.y != 0f)) {
                val maxDragScale = (growth / size.height.coerceAtLeast(1f)) * compactWeight
                val angle = atan2(rawOffset.y, rawOffset.x)
                val stretchX = maxDragScale * abs(cos(angle) * rawOffset.x / size.maxDimension) *
                    (size.width / size.height).coerceAtMost(1f)
                val stretchY = maxDragScale * abs(sin(angle) * rawOffset.y / size.maxDimension) *
                    (size.height / size.width).coerceAtMost(1f)
                scaleX *= baseScale + stretchX
                scaleY *= baseScale + stretchY
            } else {
                scaleX *= baseScale
                scaleY *= baseScale
            }
        }
    }

    LaunchedEffect(glassEnabled, floatingFraction > 0.001f) {
        if (!glassEnabled || floatingFraction <= 0.001f) {
            currentEngagedCallback(false)
            return@LaunchedEffect
        }
        snapshotFlow {
            val h = horizontalProgress().coerceIn(0f, 1f)
            h < 0.08f && (
                dampedDragAnimation.pressProgress > 0.001f ||
                    abs(dampedDragAnimation.value - dampedDragAnimation.targetValue) > 5e-3f
                )
        }.collect { engaged ->
            currentEngagedCallback(engaged)
        }
        Unit
    }

    val tabsBackdrop = rememberLayerBackdrop()
    val indicatorBackdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop)
    val backdropFadePaint = remember { Paint() }
    val capsuleShapeProvider: () -> Shape = remember { { Capsule() } }
    val topCorner = lerpDp(30.dp, 8.dp, dockProgress)
    val barShapeProvider: () -> Shape = remember(dockCornerRadiusOverride, dockProgress, topCorner, bottomCornerRadius) {
        if (dockCornerRadiusOverride != null) {
            { RoundedCornerShape(dockCornerRadiusOverride) }
        } else if (dockProgress <= 0.01f) {
            capsuleShapeProvider
        } else {
            {
                RoundedCornerShape(
                    topStart = topCorner,
                    topEnd = topCorner,
                    bottomStart = bottomCornerRadius,
                    bottomEnd = bottomCornerRadius
                )
            }
        }
    }

    val showIndicator by remember(horizontalProgress) { derivedStateOf { horizontalProgress() < 0.88f } }
    val expandedInteractive by remember(horizontalProgress) { derivedStateOf { horizontalProgress() < 0.38f } }
    val showCompactControl by remember(horizontalProgress) { derivedStateOf { horizontalProgress() > 0.45f } }
    // 指示器跟随收缩全程缩短并同步淡出淡入（在 h < 0.88 保持挂载，确保展开初段灰色→黑色平滑过渡无跳变）
    val showExpandedIndicator = floatingFraction > 0.001f && showIndicator

    Box(
        modifier = modifier
            .layout { measurable, _ ->
                val h = horizontalProgress().coerceIn(0f, 1f)
                val v = verticalProgress().coerceIn(0f, 1f)
                val w = lerp(expandedWidthPx, compactDiameterPx, h).roundToInt().coerceAtLeast(1)
                val barH = lerp(expandedHeightPx, compactDiameterPx, v).roundToInt().coerceAtLeast(1)
                val child = measurable.measure(Constraints.fixed(w, barH))
                layout(w, barH) {
                    child.place(0, 0)
                }
            }
            .graphicsLayer {
                translationX = panelDragOffsetPx()
            }
    ) {
        // 1. 导航栏液态玻璃 / 纯色本体层
        val surfaceModifier = if (!glassEnabled) {
            val shape = barShapeProvider()
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = lerp(1f, 1f + 16.dp.toPx() / size.width.coerceAtLeast(1f), pressProvider())
                    scaleX = scale
                    scaleY = scale
                    applyCompactTransform()
                }
                .shadow(
                    elevation = solidShadowElevation,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = if (colors.isLight) 0.05f else 0.14f),
                    spotColor = Color.Black.copy(alpha = if (colors.isLight) 0.09f else 0.24f)
                )
                .clip(shape)
                .background(containerColor)
        } else {
            // 统一跟随导航栏 UI 材质 + 玻璃态无外阴影（向标准卡片 380ms 过渡时平滑浮现卡片投影）+ 完整高光；
            // 收缩圆钮的四向拖动与放大直接写在 layerBlock 内，使液态玻璃实时逆变换折射底图。
            Modifier
                .fillMaxSize()
                .liquify(
                    shape = barShapeProvider,
                    material = uiGlassMaterial,
                    backdrop = backdrop,
                    highlight = dockHighlight,
                    shadow = dockCardShadow,
                    layerBlock = {
                        val scale = lerp(1f, 1f + 16.dp.toPx() / size.width.coerceAtLeast(1f), pressProvider())
                        scaleX = scale
                        scaleY = scale
                        applyCompactTransform()
                    }
                )
                .then(interactiveHighlight.modifier)
        }

        Box(surfaceModifier)

        // 2. 基础图标层（首页 | 歌单 | 用户）
        // 常态图标微放大至 27dp，按压倍率按 30/27 换算，保证长按放大后维持原 30dp 视觉尺寸不变！
        val iconPressScale: () -> Float = { lerp(1f, 30f / 27f, pressProvider()) }
        NavDockIconsLayer(
            activeDockTab = activeDockTab.coerceIn(0, 2),
            horizontalProgress = horizontalProgress,
            compactPressProgress = { compactInkProgress.value.coerceIn(0f, 1f) },
            expandedWidthPx = expandedWidthPx,
            compactDiameterPx = compactDiameterPx,
            insetPx = insetPx,
            cellW = cellW,
            isLtr = isLtr,
            baseIconColor = { adaptiveRestGray.value },
            activeIconColor = selectedIconColor,
            dockProgress = dockProgress,
            pressScaleProvider = iconPressScale,
            interactive = expandedInteractive,
            forceSelectedTint = false,
            onSelectTab = handleTabTapOrMultiTop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { applyCompactTransform() }
        )

        // 3. 玻璃折射捕获层（高度严格对齐指示器内高 barHeight - 2*inset，与原版 LiquidBottomTabs 一致，
        //    令放大后的液态玻璃透镜边缘清晰折射出导航栏内轮廓高光与放大图标）
        // Alpha zero only suppresses pixels: it still measures three icons and a glass
        // surface on every spring tick. Build the refraction copy only for a real press.
        val lensPressed by remember(dampedDragAnimation) {
            derivedStateOf { dampedDragAnimation.pressProgress > 0.001f }
        }
        if (glassEnabled && showExpandedIndicator && lensPressed) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(indicatorHeightDp)
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .drawWithContent { if (pressProvider() > 0.001f) drawContent() }
                    .layerBackdrop(tabsBackdrop, reuseRecordedLayer = true)
                    .liquify(
                        backdrop = backdrop,
                        shape = barShapeProvider,
                        effects = {
                            material(uiGlassMaterial)
                        },
                        highlight = { dockHighlight },
                        shadow = { null }
                    )
                    .then(interactiveHighlight.modifier)
                    .graphicsLayer(colorFilter = ColorFilter.tint(selectedIconColor))
            ) {
                NavDockIconsLayer(
                    activeDockTab = activeDockTab.coerceIn(0, 2),
                    horizontalProgress = horizontalProgress,
                    compactPressProgress = { 0f },
                    expandedWidthPx = expandedWidthPx,
                    compactDiameterPx = compactDiameterPx,
                    insetPx = insetPx,
                    cellW = cellW,
                    isLtr = isLtr,
                    baseIconColor = { selectedIconColor },
                    activeIconColor = selectedIconColor,
                    dockProgress = dockProgress,
                    pressScaleProvider = iconPressScale,
                    interactive = false,
                    forceSelectedTint = true,
                    onSelectTab = {},
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // 4. 滑动选中指示器：随导航栏收缩平滑缩短宽度并紧跟激活图标中心同步滑行淡出/淡入，绝不越出栏框；
        //    使用 drawRoundRect 保底圆角，杜绝展开中途快速点击页签时出现一帧直角长方形！
        if (showExpandedIndicator) {
            val liveIndicatorCenterX: (Float) -> Float = { h ->
                val expandedCenter = if (isLtr) {
                    insetPx + (dampedDragAnimation.value + 0.5f) * cellW
                } else {
                    expandedWidthPx - insetPx - (dampedDragAnimation.value + 0.5f) * cellW
                }
                lerp(expandedCenter, compactDiameterPx * 0.5f, h)
            }
            val liveIndicatorWidthPx: (Float) -> Float = { h ->
                lerp(cellW, compactInnerSizePx, h).coerceAtLeast(1f)
            }
            val liveIndicatorHeightPx: (Float) -> Float = { v ->
                lerp(indicatorHeightPx, compactInnerSizePx, v).coerceAtLeast(1f)
            }
            val indicatorFadeAlpha: (Float) -> Float = { h ->
                val raw = (1f - h / 0.78f).coerceIn(0f, 1f)
                // 平滑缓出：收缩时先伴随缩窄自然淡去（激活图标黑→灰），展开时随栏宽拉长柔润浮现（灰→黑）
                raw * raw * (3f - 2f * raw) * floatingFraction
            }
            val mappedScaleX: () -> Float = {
                val norm = (dampedDragAnimation.scaleX - 1f) / (basePressedScale - 1f)
                1f + norm * (targetPressedScaleX - 1f)
            }
            val mappedScaleY: () -> Float = {
                val norm = (dampedDragAnimation.scaleY - 1f) / (basePressedScale - 1f)
                1f + norm * (targetPressedScaleY - 1f)
            }
            if (!glassEnabled) {
                Box(
                    Modifier
                        .layout { measurable, constraints ->
                            val h = horizontalProgress().coerceIn(0f, 1f)
                            val v = verticalProgress().coerceIn(0f, 1f)
                            val parentW = constraints.maxWidth.coerceAtLeast(1)
                            val parentH = constraints.maxHeight.coerceAtLeast(1)
                            val indW = liveIndicatorWidthPx(h).roundToInt().coerceAtLeast(1)
                            val indH = liveIndicatorHeightPx(v).roundToInt().coerceAtLeast(1)
                            val child = measurable.measure(Constraints.fixed(indW, indH))
                            val leftX = (liveIndicatorCenterX(h) - indW * 0.5f).roundToInt()
                            val topY = ((parentH - indH) * 0.5f).roundToInt()
                            layout(parentW, parentH) {
                                child.place(leftX, topY)
                            }
                        }
                        .graphicsLayer {
                            val h = horizontalProgress().coerceIn(0f, 1f)
                            val press = pressProvider()
                            scaleX = mappedScaleX()
                            scaleY = mappedScaleY()
                            val vel = dampedDragAnimation.velocity / 10f
                            scaleX /= 1f - (vel * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                            scaleY *= 1f - (vel * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                            alpha = indicatorFadeAlpha(h)
                            shadowElevation = 2.dp.toPx() * press
                            shape = Capsule()
                            ambientShadowColor = Color.Black.copy(alpha = 0.05f * press)
                            spotShadowColor = Color.Black.copy(alpha = 0.10f * press)
                        }
                        .then(interactiveHighlight.gestureModifier)
                        .then(dampedDragAnimation.modifier)
                        .clip(Capsule())
                        .background(indicatorColor)
                )
            } else {
                // 液态玻璃折射透镜指示器：随导航栏收缩平滑缩窄并紧跟激活图标；
                // 稳定 ShapeProvider + 静态修饰链 + 常态跳过矩形 backdrop + drawRoundRect 保底圆角，彻底杜绝展开中途快速点页签闪直角矩形！
                Box(
                    Modifier
                        .layout { measurable, constraints ->
                            val h = horizontalProgress().coerceIn(0f, 1f)
                            val v = verticalProgress().coerceIn(0f, 1f)
                            val parentW = constraints.maxWidth.coerceAtLeast(1)
                            val parentH = constraints.maxHeight.coerceAtLeast(1)
                            val indW = liveIndicatorWidthPx(h).roundToInt().coerceAtLeast(1)
                            val indH = liveIndicatorHeightPx(v).roundToInt().coerceAtLeast(1)
                            val child = measurable.measure(Constraints.fixed(indW, indH))
                            val leftX = (liveIndicatorCenterX(h) - indW * 0.5f).roundToInt()
                            val topY = ((parentH - indH) * 0.5f).roundToInt()
                            layout(parentW, parentH) {
                                child.place(leftX, topY)
                            }
                        }
                        .then(interactiveHighlight.gestureModifier)
                        .then(dampedDragAnimation.modifier)
                        .liquify(
                            backdrop = indicatorBackdrop,
                            shape = capsuleShapeProvider,
                            effects = {
                                val p = pressProvider()
                                if (uiGlassMaterial.refractionAmount.value > 0f) {
                                    if (p > 0f) {
                                        lens(
                                            10.dp.toPx() * p,
                                            13.6.dp.toPx() * p,
                                            depthEffect = uiGlassMaterial.depthEffect,
                                            chromaticAberration = uiGlassMaterial.chromaticAberration
                                        )
                                    } else {
                                        prepareLens(uiGlassMaterial.chromaticAberration)
                                    }
                                }
                            },
                            highlight = {
                                val p = pressProvider()
                                dockHighlight?.copy(alpha = p)
                            },
                            shadow = {
                                val p = pressProvider()
                                Shadow(alpha = p * 0.45f)
                            },
                            innerShadow = {
                                val p = pressProvider()
                                InnerShadow(
                                    radius = 8.dp * p,
                                    alpha = p
                                )
                            },
                            layerBlock = {
                                val h = horizontalProgress().coerceIn(0f, 1f)
                                alpha = indicatorFadeAlpha(h)
                                scaleX = mappedScaleX()
                                scaleY = mappedScaleY()
                                val vel = dampedDragAnimation.velocity / 10f
                                scaleX /= 1f - (vel * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                                scaleY *= 1f - (vel * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                            },
                            onDrawBackdrop = { drawBackdrop ->
                                val p = pressProvider().coerceIn(0f, 1f)
                                if (p >= 0.45f) {
                                    drawBackdrop()
                                } else if (p > 0.001f) {
                                    val t = (p / 0.45f).coerceIn(0f, 1f)
                                    val fade = t * t * (3f - 2f * t)
                                    backdropFadePaint.alpha = fade
                                    val margin = maxOf(size.width, size.height) * 0.35f
                                    val canvas = drawContext.canvas
                                    canvas.saveLayer(
                                        Rect(-margin, -margin, size.width, size.height),
                                        backdropFadePaint
                                    )
                                    drawBackdrop()
                                    canvas.restore()
                                }
                            },
                            onDrawSurface = {
                                val p = pressProvider()
                                val r = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                                drawRoundRect(color = indicatorColor, cornerRadius = r, alpha = 1f - p)
                                drawRoundRect(color = Color.Black.copy(alpha = 0.03f * p), cornerRadius = r)
                            }
                        )
                )
            }

            // 指示器裁切选中色图标层（液态玻璃常态 + 纯色模式共用）：
            // 保证展开态灰色指示器停留在哪里，哪里的图标就是纯黑（深色纯白）；
            // 收展期间随 indicatorFadeAlpha 平滑淡出/淡入（黑↔灰），按压/松手时与折射底图按精确互补曲线无缝交棒。
            Box(
                Modifier
                    .fillMaxSize()
                    .clearAndSetSemantics {}
                    .graphicsLayer {
                        val h = horizontalProgress().coerceIn(0f, 1f)
                        val v = verticalProgress().coerceIn(0f, 1f)
                        val glassHandoff = if (glassEnabled) {
                            val t = (pressProvider().coerceIn(0f, 1f) / 0.45f).coerceIn(0f, 1f)
                            1f - t * t * (3f - 2f * t)
                        } else {
                            1f
                        }
                        val overlayAlpha = indicatorFadeAlpha(h) * glassHandoff
                        alpha = overlayAlpha
                        if (overlayAlpha <= 0.001f) {
                            clip = false
                            return@graphicsLayer
                        }
                        val vel = dampedDragAnimation.velocity / 10f
                        val finalSX = mappedScaleX() / (1f - (vel * 0.75f).fastCoerceIn(-0.2f, 0.2f))
                        val finalSY = mappedScaleY() * (1f - (vel * 0.25f).fastCoerceIn(-0.2f, 0.2f))
                        val curW = liveIndicatorWidthPx(h) * finalSX
                        val curH = liveIndicatorHeightPx(v) * finalSY
                        val centerX = liveIndicatorCenterX(h)
                        val left = centerX - curW * 0.5f
                        val top = (size.height - curH) * 0.5f
                        val r = CornerRadius(curH * 0.5f, curH * 0.5f)
                        shape = object : Shape {
                            override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
                                return Outline.Rounded(RoundRect(left, top, left + curW, top + curH, r))
                            }
                        }
                        clip = true
                    }
            ) {
                NavDockIconsLayer(
                    activeDockTab = activeDockTab.coerceIn(0, 2),
                    horizontalProgress = horizontalProgress,
                    compactPressProgress = { 0f },
                    expandedWidthPx = expandedWidthPx,
                    compactDiameterPx = compactDiameterPx,
                    insetPx = insetPx,
                    cellW = cellW,
                    isLtr = isLtr,
                    baseIconColor = { selectedIconColor },
                    activeIconColor = selectedIconColor,
                    dockProgress = dockProgress,
                    pressScaleProvider = iconPressScale,
                    interactive = false,
                    forceSelectedTint = true,
                    onSelectTab = {},
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // 5. 收起态专属按压/四向弹性拖动/点击交互层：仅在收起后（h > 0.45f）挂载，展开态绝不阻挡指示器长按/拖动命中！
        //    - 静止态：图标为灰色；
        //    - 按住并上下左右拖动（或长按）：圆钮像右侧定位钮一样跟手弹性微胀并四向柔顺位移、图标平滑缓转为黑色，
        //      松手后回弹归位且图标柔顺回灰、保持收起不误展开；
        //    - 轻点一下：平滑展开导航栏，图标由灰平滑变为黑色并由展开态灰色指示器无缝接管。
        if (showCompactControl) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        val swellSpec = spring<Float>(0.5f, 300f, 0.001f)
                        val dragReturnSpec = spring<Offset>(0.5f, 300f, Offset.VisibilityThreshold)
                        val inkPressSpec = spring<Float>(1f, 95f, 0.001f)
                        val inkReleaseSpec = spring<Float>(1f, 85f, 0.001f)
                        var swellJob: Job? = null
                        var inkJob: Job? = null
                        var dragJob: Job? = null
                        var releaseJob: Job? = null
                        val slop = viewConfiguration.touchSlop
                        val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis.coerceAtLeast(350L)
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            down.consume()
                            val downId = down.id
                            val downPos = down.position
                            val downTimeMs = SystemClock.uptimeMillis()
                            var moved = false
                            var released = false
                            releaseJob?.cancel()
                            swellJob?.cancel()
                            inkJob?.cancel()
                            dragJob?.cancel()
                            swellJob = animationScope.launch {
                                compactPressProgress.animateTo(1f, swellSpec)
                                Unit
                            }
                            inkJob = animationScope.launch {
                                compactInkProgress.animateTo(1f, inkPressSpec)
                                Unit
                            }
                            dragJob = animationScope.launch {
                                compactDragOffset.snapTo(Offset.Zero)
                                Unit
                            }
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val pressedCount = event.changes.count { it.pressed }
                                    val primary = event.changes.firstOrNull { it.id == downId }
                                    if (pressedCount >= 2) {
                                        // 多指触控（如预览页双指缩放壁纸）主动让出并回弹
                                        break
                                    }
                                    if (primary != null && primary.pressed && !primary.isConsumed) {
                                        val delta = primary.position - downPos
                                        if (!moved && delta.getDistance() > slop) {
                                            moved = true
                                        }
                                        if (moved) {
                                            primary.consume()
                                        }
                                        dragJob?.cancel()
                                        dragJob = animationScope.launch {
                                            compactDragOffset.snapTo(delta)
                                            Unit
                                        }
                                    }
                                    if (primary == null || !primary.pressed || pressedCount == 0) {
                                        released = true
                                        val heldMs = SystemClock.uptimeMillis() - downTimeMs
                                        val isTap = primary != null && !moved && heldMs < longPressTimeoutMs
                                        if (isTap) {
                                            primary.consume()
                                            currentOnReveal()
                                            handleTabTapOrMultiTop(latestActiveTab)
                                        }
                                        val remainingMs = if (isTap) (180L - heldMs).coerceAtLeast(0L) else 0L
                                        releaseJob?.cancel()
                                        releaseJob = animationScope.launch {
                                            dragJob?.cancel()
                                            launch {
                                                compactDragOffset.animateTo(Offset.Zero, dragReturnSpec)
                                                Unit
                                            }
                                            if (remainingMs > 0L) delay(remainingMs)
                                            swellJob?.cancel()
                                            inkJob?.cancel()
                                            launch {
                                                compactPressProgress.animateTo(0f, swellSpec)
                                                Unit
                                            }
                                            launch {
                                                compactInkProgress.animateTo(0f, inkReleaseSpec)
                                                Unit
                                            }
                                            Unit
                                        }
                                        break
                                    }
                                }
                            } finally {
                                if (!released) {
                                    swellJob?.cancel()
                                    inkJob?.cancel()
                                    dragJob?.cancel()
                                    releaseJob?.cancel()
                                    releaseJob = animationScope.launch {
                                        launch {
                                            compactDragOffset.animateTo(Offset.Zero, dragReturnSpec)
                                            Unit
                                        }
                                        launch {
                                            compactPressProgress.animateTo(0f, swellSpec)
                                            Unit
                                        }
                                        launch {
                                            compactInkProgress.animateTo(0f, inkReleaseSpec)
                                            Unit
                                        }
                                        Unit
                                    }
                                }
                            }
                        }
                    }
            )
        }
    }
}

@Composable
private fun NavDockIconsLayer(
    activeDockTab: Int,
    horizontalProgress: () -> Float,
    compactPressProgress: () -> Float,
    expandedWidthPx: Float,
    compactDiameterPx: Float,
    insetPx: Float,
    cellW: Float,
    isLtr: Boolean,
    baseIconColor: () -> Color,
    activeIconColor: Color,
    dockProgress: Float,
    pressScaleProvider: () -> Float,
    interactive: Boolean,
    forceSelectedTint: Boolean,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val slotExpandedCenter: (Int) -> Float = { slot ->
        if (isLtr) insetPx + (slot + 0.5f) * cellW
        else expandedWidthPx - insetPx - (slot + 0.5f) * cellW
    }
    val compactCenter = compactDiameterPx * 0.5f

    Box(modifier) {
        // 槽位 0：首页（为你推荐，声波图标）
        val homeActive = activeDockTab == 0
        NavTabSlot(
            slotIndex = 0,
            isActive = homeActive,
            horizontalProgress = horizontalProgress,
            slotExpandedCenter = slotExpandedCenter,
            compactCenter = compactCenter,
            cellW = cellW,
            pressScaleProvider = pressScaleProvider,
            interactive = interactive,
            onClick = { onSelectTab(0) }
        ) {
            val tint = resolveNavIconTint(
                isActive = homeActive,
                compactPress = compactPressProgress(),
                forceSelectedTint = forceSelectedTint,
                baseIconColor = baseIconColor(),
                activeIconColor = activeIconColor
            )
            SoundWaveIcon(
                tint = tint,
                modifier = Modifier.size(lerpDp(27.dp, 29.dp, dockProgress))
            )
        }

        // 槽位 1：歌单（我的歌单，Halcyon 同款歌单图标）
        val playlistActive = activeDockTab == 1
        NavTabSlot(
            slotIndex = 1,
            isActive = playlistActive,
            horizontalProgress = horizontalProgress,
            slotExpandedCenter = slotExpandedCenter,
            compactCenter = compactCenter,
            cellW = cellW,
            pressScaleProvider = pressScaleProvider,
            interactive = interactive,
            onClick = { onSelectTab(1) }
        ) {
            val tint = resolveNavIconTint(
                isActive = playlistActive,
                compactPress = compactPressProgress(),
                forceSelectedTint = forceSelectedTint,
                baseIconColor = baseIconColor(),
                activeIconColor = activeIconColor
            )
            Icon(
                imageVector = HalcyonPlaylistIcon,
                contentDescription = stringResource(R.string.home_playlist_section),
                tint = tint,
                modifier = Modifier.size(lerpDp(26.5.dp, 28.5.dp, dockProgress))
            )
        }

        // 槽位 2：用户（我的，人形图标）
        val profileActive = activeDockTab == 2
        NavTabSlot(
            slotIndex = 2,
            isActive = profileActive,
            horizontalProgress = horizontalProgress,
            slotExpandedCenter = slotExpandedCenter,
            compactCenter = compactCenter,
            cellW = cellW,
            pressScaleProvider = pressScaleProvider,
            interactive = interactive,
            onClick = { onSelectTab(2) }
        ) {
            val tint = resolveNavIconTint(
                isActive = profileActive,
                compactPress = compactPressProgress(),
                forceSelectedTint = forceSelectedTint,
                baseIconColor = baseIconColor(),
                activeIconColor = activeIconColor
            )
            Icon(
                imageVector = UserIcon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(lerpDp(27.dp, 29.dp, dockProgress))
            )
        }
    }
}

@Composable
private fun NavTabSlot(
    slotIndex: Int,
    isActive: Boolean,
    horizontalProgress: () -> Float,
    slotExpandedCenter: (Int) -> Float,
    compactCenter: Float,
    cellW: Float,
    pressScaleProvider: () -> Float,
    interactive: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    // The tint and refraction copies have no touch target. Keep their icon cells
    // fixed-size and translate the layer instead of remeasuring the glyphs per pixel.
    androidx.compose.ui.layout.Layout(
        content = {
            Box(
                modifier = if (interactive) Modifier.clickable(
                    interactionSource = null, indication = null, role = Role.Tab, onClick = onClick
                ) else Modifier,
                contentAlignment = Alignment.Center
            ) { content() }
        }
    ) { children, constraints ->
        val parentW = constraints.maxWidth.coerceAtLeast(1)
        val parentH = constraints.maxHeight.coerceAtLeast(1)
        val fixed = (compactCenter * 2f).roundToInt().coerceAtLeast(1)
        val width = if (interactive) {
            lerp(cellW, compactCenter * 2f, horizontalProgress().coerceIn(0f, 1f))
                .roundToInt().coerceAtLeast(1)
        } else fixed
        val child = children.single().measure(Constraints.fixed(width, if (interactive) parentH else fixed))
        layout(parentW, parentH) {
            val h = horizontalProgress().coerceIn(0f, 1f)
            val cx = lerp(slotExpandedCenter(slotIndex), compactCenter, h)
            child.placeWithLayer((cx - width * 0.5f).roundToInt(), (parentH - child.height) / 2) {
                alpha = if (isActive) 1f else (1f - h / 0.32f).coerceIn(0f, 1f)
                val scale = lerp(1f, if (isActive) 0.96f else 0.78f, h) * pressScaleProvider()
                scaleX = scale
                scaleY = scale
            }
        }
    }
}

private fun resolveNavIconTint(
    isActive: Boolean,
    compactPress: Float,
    forceSelectedTint: Boolean,
    baseIconColor: Color,
    activeIconColor: Color
): Color = when {
    forceSelectedTint -> activeIconColor
    isActive && compactPress > 0.001f -> lerpColor(baseIconColor, activeIconColor, compactPress.coerceIn(0f, 1f))
    else -> baseIconColor
}

/**
 * 右侧独立圆形液态玻璃「返回定位」按钮：
 * - 与导航栏共享同一套材质（极致/标准液态玻璃/纯色）；
 * - 完整恢复原版长按自由拖动跟随与回弹（与搜索/下载/加号控件一致），且保持无按压泛白高光。
 */
@Composable
private fun DockLocateCircleButton(
    backdrop: Backdrop,
    containerColor: Color,
    glassEnabled: Boolean,
    dockGlassMaterial: GlassMaterial,
    dockHighlight: Highlight?,
    dockCornerRadiusOverride: Dp?,
    dockStretching: Boolean,
    dockCardShadow: Shadow?,
    solidShadowElevation: Dp,
    restIconTint: State<Color>,
    diameterPx: () -> Int,
    onDragActiveChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCatalogColors.current
    val activeInk = if (colors.isLight) Color.Black else Color.White
    val actionLabel = stringResource(R.string.scroll_to_playing_song)

    val pressInteraction = rememberInteractiveHighlight()
    val pressScaleProgress = remember { Animatable(0f) }
    val inkProgress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val currentClick by rememberUpdatedState(onClick)
    val currentDragActive by rememberUpdatedState(onDragActiveChange)

    LaunchedEffect(pressScaleProgress, pressInteraction) {
        snapshotFlow {
            pressScaleProgress.value > 0.005f || pressInteraction.offset.getDistance() > 0.5f
        }.collect { active -> currentDragActive(active) }
        Unit
    }

    val locateShape = if (dockCornerRadiusOverride != null) {
        RoundedCornerShape(dockCornerRadiusOverride)
    } else {
        CircleShape
    }
    val surfaceModifier = if (!glassEnabled) {
        Modifier
            .graphicsLayer {
                val translation = pressInteraction.dragTranslation(size)
                translationX = translation.x
                translationY = translation.y
                val growth = maxOf(4.dp.toPx(), size.minDimension * 0.06f)
                val s = 1f + (growth / size.height.coerceAtLeast(1f)) * pressScaleProgress.value
                scaleX = s
                scaleY = s
            }
            .then(pressInteraction.gestureModifier)
            .shadow(
                elevation = solidShadowElevation,
                shape = locateShape,
                ambientColor = Color.Black.copy(alpha = if (colors.isLight) 0.05f else 0.14f),
                spotColor = Color.Black.copy(alpha = if (colors.isLight) 0.09f else 0.24f)
            )
            .clip(locateShape)
            .background(containerColor)
    } else {
        // 与旧版 ScrollJumpButton 100% 同款：导航栏 UI 材质 + 玻璃态无阴影（切标准卡片时平滑过渡）+ 完整高光细边
        Modifier.liquify(
            shape = locateShape,
            backdrop = backdrop,
            material = dockGlassMaterial,
            highlight = dockHighlight,
            interaction = pressInteraction,
            shadow = dockCardShadow,
            dragging = true,
            stretching = dockStretching,
            interactiveHighlight = false,
            scaleOnPress = false,
            layerBlock = {
                val growth = maxOf(4.dp.toPx(), size.minDimension * 0.06f)
                val s = 1f + (growth / size.height.coerceAtLeast(1f)) * pressScaleProgress.value
                scaleX = s
                scaleY = s
            }
        )
    }

    Box(
        modifier = modifier
            .layout { measurable, _ ->
                val d = diameterPx().coerceAtLeast(1)
                val child = measurable.measure(Constraints.fixed(d, d))
                layout(d, d) { child.place(0, 0) }
            }
            .pointerInput(Unit) {
                val swellSpec = spring<Float>(0.5f, 300f, 0.001f)
                val inkPressSpec = spring<Float>(1f, 95f, 0.001f)
                val inkReleaseSpec = spring<Float>(1f, 85f, 0.001f)
                var swellJob: Job? = null
                var inkJob: Job? = null
                var releaseJob: Job? = null
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val downId = down.id
                    val downTimeMs = SystemClock.uptimeMillis()
                    var released = false
                    releaseJob?.cancel()
                    swellJob?.cancel()
                    inkJob?.cancel()
                    swellJob = scope.launch {
                        pressScaleProgress.animateTo(1f, swellSpec)
                        Unit
                    }
                    inkJob = scope.launch {
                        inkProgress.animateTo(1f, inkPressSpec)
                        Unit
                    }
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val primary = event.changes.firstOrNull { it.id == downId }
                            if (primary == null || !primary.pressed || event.changes.none { it.pressed }) {
                                released = true
                                val heldMs = SystemClock.uptimeMillis() - downTimeMs
                                val remainingMs = (200L - heldMs).coerceAtLeast(0L)
                                releaseJob?.cancel()
                                releaseJob = scope.launch {
                                    if (remainingMs > 0L) delay(remainingMs)
                                    swellJob?.cancel()
                                    inkJob?.cancel()
                                    launch {
                                        pressScaleProgress.animateTo(0f, swellSpec)
                                        Unit
                                    }
                                    launch {
                                        inkProgress.animateTo(0f, inkReleaseSpec)
                                        Unit
                                    }
                                    Unit
                                }
                                break
                            }
                        }
                    } finally {
                        if (!released) {
                            swellJob?.cancel()
                            inkJob?.cancel()
                            releaseJob?.cancel()
                            releaseJob = scope.launch {
                                launch {
                                    pressScaleProgress.animateTo(0f, swellSpec)
                                    Unit
                                }
                                launch {
                                    inkProgress.animateTo(0f, inkReleaseSpec)
                                    Unit
                                }
                                Unit
                            }
                        }
                    }
                }
            }
            .then(surfaceModifier)
            .clickable(interactionSource = null, indication = null, onClick = { currentClick() })
            .semantics { contentDescription = actionLabel },
        contentAlignment = Alignment.Center
    ) {
        val animatedInk = lerpColor(restIconTint.value, activeInk, inkProgress.value.coerceIn(0f, 1f))
        DockLocateIcon(tint = animatedInk, modifier = Modifier.size(25.dp))
    }
}

// Both callbacks and gestures run on the UI thread. These coordinates are
// consumed only by input handlers, never by composition, layout or drawing.
private class CapsuleGestureGeometry {
    var originY = 0f
    var badge: Rect? = null
}

/**
 * 悬浮音乐胶囊（参考 Halcyon 音乐胶囊排版 + 随听旋转封面、不遮首字淡化走马灯、竖屏播放器同款控件）：
 * - 展开态（60dp）：`[ 旋转圆形封面 ] [ 歌名 + 作者名(走马灯) ] [ 上一首 ] [ 形变播放/暂停 ] [ 下一首 ]`
 * - 收起态（54dp）：`[ 旋转圆形封面 ] [ 歌名 + 作者名(走马灯) ] [ 形变播放/暂停 ]`
 * - 支持左右轻滑切歌，以及跟手实时驱动的纵向拖拽收起/展开（无停顿卡滞）。
 */
@Composable
private fun FloatingMusicCapsule(
    playerState: PlayerUiState,
    defaultCoverVariant: Int,
    coverRotation: CoverRotationState?,
    scrollMotion: FloatingDockScrollMotion,
    backdrop: Backdrop,
    containerColor: Color,
    glassEnabled: Boolean,
    dockGlassMaterial: GlassMaterial,
    dockHighlight: Highlight?,
    dockCornerRadiusOverride: Dp?,
    dockCardShadow: Shadow?,
    solidShadowElevation: Dp,
    adaptiveControlGray: State<Color>,
    openPlayerOnTap: Boolean,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenPlayer: (ContainerSourceSpec) -> Unit,
    onBottomBadgeBoundsChanged: (Rect) -> Unit,
    activeSourceSpec: ContainerSourceSpec?,
    transitionProgress: Float,
    isPlayerActive: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalCatalogColors.current
    val density = LocalDensity.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val titleColor = if (colors.isLight) Color(0xFF151517) else Color(0xFFF5F5F7)
    val artistColor = if (colors.isLight) Color(0xFF6B6B72) else Color(0xFFA8A8B3)
    val currentOnPrevious by rememberUpdatedState(onPrevious)
    val currentOnNext by rememberUpdatedState(onNext)
    val currentOnToggle by rememberUpdatedState(onTogglePlayPause)
    val currentOnOpenPlayer by rememberUpdatedState(onOpenPlayer)
    val currentMotion by rememberUpdatedState(scrollMotion)

    if (coverRotation != null) {
        LaunchedEffect(coverRotation, playerState.songId) {
            val songId = playerState.songId
            if (!coverRotation.homeAttached && songId != null && songId != 0L) {
                coverRotation.start(songId)
            }
            Unit
        }
    }

    var swipeOffsetPx by remember { mutableFloatStateOf(0f) }
    var swipeSettleJob by remember { mutableStateOf<Job?>(null) }
    val swipeThresholdPx = with(density) { 54.dp.toPx() }
    val maxSwipeTravelPx = with(density) { 42.dp.toPx() }
    val verticalCollapsePx = with(density) { 16.dp.toPx() }
    val verticalExpandPx = with(density) { 14.dp.toPx() }
    val verticalFastCollapsePx = with(density) { 11.dp.toPx() }
    val verticalFastExpandPx = with(density) { 10.dp.toPx() }
    val verticalFastSpeedPx = with(density) { 240.dp.toPx() }
    val verticalFlickMinPx = with(density) { 6.dp.toPx() }
    val verticalFlickVelocityPx = with(density) { 180.dp.toPx() }
    val gestureGeometry = remember { CapsuleGestureGeometry() }

    val fallbackAppTitle = stringResource(R.string.app_title)
    val fallbackSubtitle = stringResource(R.string.home_tagline)
    val displayTitle = playerState.title.takeIf { it.isNotBlank() } ?: fallbackAppTitle
    val displayArtist = playerState.artist.takeIf { it.isNotBlank() }
        ?: if (playerState.hasQueue) fallbackAppTitle else fallbackSubtitle

    val openPlayerFromCapsule: () -> Unit = {
        val coverSize = lerpDp(42.dp, 38.dp, currentMotion.verticalProgress().coerceIn(0f, 1f))
        val bounds = gestureGeometry.badge ?: run {
            val d = density.density
            val sizePx = coverSize.value * d
            val screenH = view.height.toFloat()
            Rect(
                left = 24f * d,
                top = screenH - 130f * d,
                right = 24f * d + sizePx,
                bottom = screenH - 130f * d + sizePx
            )
        }
        currentOnOpenPlayer(
            ContainerSourceSpec(
                bounds = bounds,
                cornerRadiusDp = coverSize / 2f,
                isCircle = true,
                sourceId = "bottom_badge"
            )
        )
    }

    val capsuleSolidShape: Shape = if (dockCornerRadiusOverride != null) {
        RoundedCornerShape(dockCornerRadiusOverride)
    } else {
        Capsule()
    }
    val capsuleSurface = if (!glassEnabled) {
        Modifier
            .shadow(
                elevation = solidShadowElevation,
                shape = capsuleSolidShape,
                ambientColor = Color.Black.copy(alpha = if (colors.isLight) 0.05f else 0.14f),
                spotColor = Color.Black.copy(alpha = if (colors.isLight) 0.09f else 0.24f)
            )
            .clip(capsuleSolidShape)
            .background(containerColor)
    } else {
        val capsuleShapeProvider: () -> Shape = remember(dockCornerRadiusOverride) {
            if (dockCornerRadiusOverride != null) {
                { RoundedCornerShape(dockCornerRadiusOverride) }
            } else {
                { Capsule() }
            }
        }
        Modifier.liquify(
            shape = capsuleShapeProvider,
            material = dockGlassMaterial,
            highlight = dockHighlight,
            backdrop = backdrop,
            shadow = dockCardShadow
        )
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                gestureGeometry.originY = coords.positionInRoot().y
            }
            .then(capsuleSurface)
            .pointerInput(Unit) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downId = down.id
                    val startRootY = gestureGeometry.originY + down.position.y
                    var prevRootY = startRootY
                    var totalDx = 0f
                    var axis = 0 // 0=undecided, 1=horizontal(skip), 2=vertical(continuous natural spring collapse/expand)
                    var passed = false
                    var vDir = 0f
                    var vTravel = 0f
                    var anyVerticalTriggered = false
                    var lastTimeMs = down.uptimeMillis
                    var filteredVyPx = 0f
                    swipeSettleJob?.cancel()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == downId } ?: break
                        val curRootY = gestureGeometry.originY + change.position.y
                        if (!change.pressed) {
                            if (axis == 1) {
                                // 手指向右滑 → 下一首；手指向左滑 → 上一首
                                if (totalDx >= swipeThresholdPx) {
                                    currentOnNext()
                                } else if (totalDx <= -swipeThresholdPx) {
                                    currentOnPrevious()
                                }
                            } else if (axis == 2 && !anyVerticalTriggered) {
                                val dragDy = curRootY - startRootY
                                if (!currentMotion.isCompactTarget && (dragDy >= verticalCollapsePx ||
                                        (dragDy >= verticalFlickMinPx && filteredVyPx >= verticalFlickVelocityPx))
                                ) {
                                    currentMotion.collapse()
                                } else if (currentMotion.isCompactTarget && (dragDy <= -verticalExpandPx ||
                                        (dragDy <= -verticalFlickMinPx && filteredVyPx <= -verticalFlickVelocityPx))
                                ) {
                                    currentMotion.reveal()
                                }
                            }
                            break
                        }
                        val dx = change.position.x - change.previousPosition.x
                        val dyRoot = curRootY - prevRootY
                        prevRootY = curRootY
                        val dtMs = (change.uptimeMillis - lastTimeMs).coerceAtLeast(1L)
                        lastTimeMs = change.uptimeMillis
                        val instVy = dyRoot / (dtMs / 1000f)
                        filteredVyPx = filteredVyPx * 0.55f + instVy * 0.45f
                        totalDx += dx
                        val rawTotalDy = curRootY - startRootY
                        if (axis == 0 && hypot(totalDx, rawTotalDy) > slop) {
                            if (abs(totalDx) >= abs(rawTotalDy)) {
                                axis = 1
                            } else {
                                axis = 2
                                vDir = sign(rawTotalDy)
                                vTravel = abs(rawTotalDy)
                            }
                        }
                        if (axis == 1) {
                            change.consume()
                            swipeOffsetPx = sign(totalDx) * maxSwipeTravelPx *
                                (1f - exp(-abs(totalDx) / (maxSwipeTravelPx * 1.4f)))
                            val nowPassed = abs(totalDx) >= swipeThresholdPx
                            if (nowPassed && !passed) {
                                passed = true
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else if (!nowPassed) {
                                passed = false
                            }
                        } else if (axis == 2) {
                            change.consume()
                            if (abs(dyRoot) > 0.5f) {
                                val stepDir = sign(dyRoot)
                                if (stepDir != vDir) {
                                    vDir = stepDir
                                    vTravel = 0f
                                }
                                vTravel += abs(dyRoot)
                            }
                            if (vDir > 0f && !currentMotion.isCompactTarget) {
                                val threshold = if (filteredVyPx >= verticalFastSpeedPx) {
                                    verticalFastCollapsePx
                                } else {
                                    verticalCollapsePx
                                }
                                if (vTravel >= threshold) {
                                    anyVerticalTriggered = true
                                    vTravel = 0f
                                    currentMotion.collapse()
                                }
                            } else if (vDir < 0f && currentMotion.isCompactTarget) {
                                val threshold = if (filteredVyPx <= -verticalFastSpeedPx) {
                                    verticalFastExpandPx
                                } else {
                                    verticalExpandPx
                                }
                                if (vTravel >= threshold) {
                                    anyVerticalTriggered = true
                                    vTravel = 0f
                                    currentMotion.reveal()
                                }
                            }
                        }
                    }

                    if (swipeOffsetPx != 0f) {
                        val startVal = swipeOffsetPx
                        swipeSettleJob?.cancel()
                        swipeSettleJob = scope.launch {
                            animate(
                                initialValue = startVal,
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
                            ) { v, _ ->
                                swipeOffsetPx = v
                            }
                            swipeOffsetPx = 0f
                            Unit
                        }
                    }
                }
            }
            .then(
                if (openPlayerOnTap) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = openPlayerFromCapsule
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .layout { measurable, constraints ->
                    val progress = scrollMotion.horizontalProgress().coerceIn(0f, 1f)
                    val start = lerpDp(8.dp, 7.dp, progress).roundToPx()
                    val end = lerpDp(10.dp, 8.dp, progress).roundToPx()
                    val width = (constraints.maxWidth - start - end).coerceAtLeast(0)
                    val child = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
                    layout(constraints.maxWidth, child.height) { child.placeRelative(start, 0) }
                }
                .graphicsLayer(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. 左侧旋转圆形封面
            Box(
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val progress = scrollMotion.verticalProgress().coerceIn(0f, 1f)
                        val size = lerpDp(42.dp, 38.dp, progress).roundToPx()
                        val width = constraints.constrainWidth(size)
                        val height = constraints.constrainHeight(size)
                        val child = measurable.measure(Constraints.fixed(width, height))
                        layout(width, height) { child.place(0, 0) }
                    }
                    .graphicsLayer {
                        translationX = swipeOffsetPx * 0.45f
                        val isBottomBadgeSource = activeSourceSpec?.sourceId == "bottom_badge"
                        alpha = if (isPlayerActive) {
                            if (isBottomBadgeSource && transitionProgress > 0f) {
                                (1f - (transitionProgress / 0.15f)).coerceIn(0f, 1f)
                            } else if (!isBottomBadgeSource && transitionProgress > 0f) {
                                (1f - (transitionProgress / 0.3f)).coerceIn(0f, 1f)
                            } else {
                                1f
                            }
                        } else {
                            1f
                        }
                    }
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        val bounds = Rect(pos, coords.size.toSize())
                        if (gestureGeometry.badge != bounds) {
                            gestureGeometry.badge = bounds
                            onBottomBadgeBoundsChanged(bounds)
                        }
                    }
                    // The viewport still reports the animated hit/transition bounds. Only
                    // the artwork stays at 42dp, so its AnimatedContent never remeasures.
                    .layout { measurable, constraints ->
                        val side = 42.dp.roundToPx().coerceAtLeast(1)
                        val child = measurable.measure(Constraints.fixed(side, side))
                        val w = constraints.maxWidth
                        val h = constraints.maxHeight
                        layout(w, h) {
                            child.placeWithLayer((w - side) / 2, (h - side) / 2) {
                                scaleX = w.toFloat() / side
                                scaleY = h.toFloat() / side
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val badgeArtwork = playerState.artworkPath
                val badgeSongId = playerState.songId
                if (!badgeArtwork.isNullOrBlank() && coverRotation != null) {
                    val badgeDisc = coverRotation.current
                    val discArtwork = remember(badgeSongId, badgeArtwork, badgeDisc) {
                        Triple(badgeSongId, badgeArtwork, coverRotation.discFor(badgeSongId))
                    }
                    AnimatedContent(
                        targetState = discArtwork,
                        transitionSpec = {
                            fadeIn(tween(260)) togetherWith fadeOut(tween(260))
                        },
                        label = "capsuleArtwork"
                    ) { frame ->
                        CoverImage(
                            path = frame.second,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { rotationZ = frame.third.degrees },
                            corner = 21.dp,
                            animateSwitch = false,
                            thumbnail = true
                        )
                    }
                } else if (!badgeArtwork.isNullOrBlank()) {
                    CoverImage(
                        path = badgeArtwork,
                        modifier = Modifier.fillMaxSize(),
                        corner = 21.dp,
                        animateSwitch = true,
                        thumbnail = true
                    )
                } else {
                    AnimatedContent(
                        targetState = defaultCoverVariant,
                        transitionSpec = {
                            fadeIn(tween(260)) togetherWith fadeOut(tween(260))
                        },
                        label = "capsuleDefaultCover"
                    ) { targetVariant ->
                        CoverNoteBadge(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val clock = coverRotation?.current
                                    rotationZ = if (badgeSongId != null && clock?.songId == badgeSongId) {
                                        clock.degrees
                                    } else {
                                        0f
                                    }
                                },
                            variant = targetVariant
                        )
                    }
                }
            }

            // 预留 10dp 间距，确保 RadioSongTitle 向左扩出的 8dp 淡化缓冲带绝不遮挡首字！
            Spacer(Modifier.width(10.dp))

            // 2. 中部双行歌名 + 作者名走马灯
            val titleStyle = remember {
                TextStyle(
                    fontSize = 13.5.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                )
            }
            val artistStyle = remember {
                TextStyle(
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Normal,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                )
            }
            val cjkFont = aospCjkFontFamily()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        translationX = swipeOffsetPx * 0.55f
                    },
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
            ) {
                AnimatedContent(
                    targetState = displayTitle,
                    transitionSpec = {
                        (fadeIn(tween(220)) togetherWith fadeOut(tween(180)))
                            .using(SizeTransform(clip = false))
                    },
                    label = "capsuleSongTitle"
                ) { text ->
                    RadioSongTitle(
                        text = text,
                        style = titleStyle.copy(fontFamily = cjkFont),
                        color = titleColor,
                        changingCapsuleWidth = true,
                        holdMs = 2000L,
                        marqueeGutter = 8.dp,
                        softVerticalEdges = false,
                        alwaysActive = true,
                        scrolling = playerState.isPlaying,
                        finishCycleOnPause = true
                    )
                }
                AnimatedContent(
                    targetState = displayArtist,
                    transitionSpec = {
                        (fadeIn(tween(220)) togetherWith fadeOut(tween(180)))
                            .using(SizeTransform(clip = false))
                    },
                    label = "capsuleSongArtist"
                ) { text ->
                    RadioSongTitle(
                        text = text,
                        style = artistStyle.copy(fontFamily = cjkFont),
                        color = artistColor,
                        changingCapsuleWidth = true,
                        holdMs = 2000L,
                        marqueeGutter = 8.dp,
                        softVerticalEdges = false,
                        alwaysActive = true,
                        scrolling = playerState.isPlaying,
                        finishCycleOnPause = true
                    )
                }
            }

            Spacer(Modifier.width(6.dp))

            // 3. 右侧控制区：竖屏播放器同款 上一首 + 形变播放/暂停 + 下一首（无黑色圆底，统一采用导航栏同款灰色）
            val showSkipControls by remember(scrollMotion) {
                derivedStateOf { scrollMotion.skipControlProgress() > 0.01f }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                if (showSkipControls) {
                    CapsuleSkipControl(scrollMotion, true, adaptiveControlGray) { currentOnPrevious() }
                }

                // 无背景圆底：直接呈现实体灰色竖屏播放器同款 FlClash 形变播放/暂停按钮（450ms EaseOutBack + 弹性按压）
                FlClashElasticPress(
                    modifier = Modifier.size(34.dp),
                    onClick = { currentOnToggle() }
                ) {
                    FlClashPlayPauseGlyph(
                        isPlaying = playerState.isPlaying,
                        color = adaptiveControlGray.value,
                        contentDescription = if (playerState.isPlaying) "暂停" else "播放",
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (showSkipControls) {
                    CapsuleSkipControl(scrollMotion, false, adaptiveControlGray) { currentOnNext() }
                }
            }
        }
    }
}

private fun FloatingDockScrollMotion.skipControlProgress(): Float =
    (1f - horizontalProgress() / 0.52f).coerceIn(0f, 1f)

@Composable
private fun CapsuleSkipControl(
    motion: FloatingDockScrollMotion,
    previous: Boolean,
    tint: State<Color>,
    onClick: () -> Unit
) {
    val enabled by remember(motion) { derivedStateOf { motion.skipControlProgress() > 0.3f } }
    Box(
        modifier = Modifier
            .layout { measurable, constraints ->
                val progress = motion.skipControlProgress()
                val width = constraints.constrainWidth((30.dp * progress).roundToPx())
                val height = constraints.constrainHeight(34.dp.roundToPx())
                val totalWidth = constraints.constrainWidth(width + (2.dp * progress).roundToPx())
                val child = measurable.measure(Constraints.fixed(width, height))
                layout(totalWidth, height) { child.placeRelative(if (previous) 0 else totalWidth - width, 0) }
            }
            .graphicsLayer {
                val progress = motion.skipControlProgress()
                alpha = progress
                val scale = lerp(0.76f, 1f, progress)
                scaleX = scale
                scaleY = scale
            },
        contentAlignment = Alignment.Center
    ) {
        FlClashElasticPress(enabled = enabled, modifier = Modifier.size(30.dp), onClick = onClick) {
            PlayerSkipGlyph(previous = previous, tint = tint.value, glyphHeight = 14.5.dp, modifier = Modifier.size(20.dp))
        }
    }
}

/** 返回定位矢量图标（四向聚拢箭头 + 居中圆点）。 */
@Composable
private fun DockLocateIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val iconSize = min(w, h) * 0.92f
        val unit = iconSize / 560f
        val sw = (52f * unit).coerceAtLeast(1.5f)

        drawCircle(
            color = tint,
            radius = 35f * unit,
            center = Offset(cx, cy)
        )

        for (angle in listOf(0f, 90f, 180f, 270f)) {
            rotate(degrees = angle, pivot = Offset(cx, cy)) {
                drawLine(
                    color = tint,
                    start = Offset(cx, cy - 253f * unit),
                    end = Offset(cx, cy - 97f * unit),
                    strokeWidth = sw,
                    cap = StrokeCap.Round
                )
                val path = Path().apply {
                    moveTo(cx - 78f * unit, cy - 175f * unit)
                    lineTo(cx, cy - 97f * unit)
                    lineTo(cx + 78f * unit, cy - 175f * unit)
                }
                drawPath(
                    path = path,
                    color = tint,
                    style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

/**
 * 背景感知自适应灰色图标算法：
 * 仅作用于 7 处灰色图标态（导航栏未选中三图标与收起静止态、右下角定位静止态、音乐胶囊上一首/播放暂停/下一首），
 * 不改变已选中的纯黑/纯白高对比态。
 * - 浅色模式下：背景（含玻璃自身叠加色与底部暗角）越偏灰暗/黑灰，灰色自动按平滑曲线加深趋近深墨灰 #141414，
 *   确保在暗色封面苹果流光下依然清晰可辨，同时与纯黑 #000000 选中图标保持视觉层级；
 * - 暗色模式下：背景偏亮时平滑提亮浅灰 #C4C4C4 → #ECECEC，同时保留与纯白 #FFFFFF 选中态的层级。
 */
internal fun resolveAdaptiveDockGray(
    backdropLuma: Float,
    isLight: Boolean,
    overlayTint: Color = Color.Unspecified
): Color {
    val baseLuma = backdropLuma.coerceIn(0f, 1f)
    val effectiveLuma = if (overlayTint.isSpecified && overlayTint.alpha > 0.001f) {
        val tintLuma = (0.299f * overlayTint.red + 0.587f * overlayTint.green + 0.114f * overlayTint.blue)
            .coerceIn(0f, 1f)
        lerp(baseLuma, tintLuma, overlayTint.alpha.coerceIn(0f, 1f))
    } else {
        baseLuma
    }
    return if (isLight) {
        val t = ((0.85f - effectiveLuma) / (0.85f - 0.30f)).coerceIn(0f, 1f)
        val eased = t * t * (3f - 2f * t)
        val ch = lerp(100f / 255f, 20f / 255f, eased)
        Color(ch, ch, ch, 1f)
    } else {
        val t = ((effectiveLuma - 0.28f) / (0.72f - 0.28f)).coerceIn(0f, 1f)
        val eased = t * t * (3f - 2f * t)
        val ch = lerp(196f / 255f, 236f / 255f, eased)
        Color(ch, ch, ch, 1f)
    }
}
