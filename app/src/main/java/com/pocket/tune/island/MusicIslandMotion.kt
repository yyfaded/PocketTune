package com.pocket.tune.island

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// The stretch keyframes are the ones used by Liquid Island's c5.c.c animation.
internal fun musicIslandSquash(elapsedMs: Long, durationMs: Int, peak: Float, initial: Float): Float {
    val progress = (elapsedMs.toFloat() / durationMs.coerceAtLeast(1)).coerceIn(0f, 1f)
    val rebound = 2f - peak
    val settle = 1f + (peak - 1f) * 0.2f
    return when {
        progress < 0.25f -> interpolateIsland(initial, peak, progress * 4f)
        progress < 0.50f -> interpolateIsland(peak, rebound, FastOutSlowInEasing.transform(progress * 4f - 1f))
        progress < 0.75f -> interpolateIsland(rebound, settle, FastOutSlowInEasing.transform(progress * 4f - 2f))
        else -> interpolateIsland(settle, 1f, FastOutSlowInEasing.transform(progress * 4f - 3f))
    }
}

internal fun interpolateIsland(start: Float, end: Float, progress: Float): Float = start + (end - start) * progress

// The reference feeds Dp.value directly to k5.f.k0. The resulting radius is in pixels.
internal fun islandMotionBlurRadius(deltaDp: Float): Float = (abs(deltaDp) * .8f).coerceAtMost(14f)

internal data class IslandBlurRadii(val x: Float, val y: Float)

internal class IslandBlurSampler(private var previousWidth: Float, private var previousHeight: Float) {
    fun recordFrame(width: Float, height: Float) {
        previousWidth = width
        previousHeight = height
    }

    fun radii(width: Float, height: Float): IslandBlurRadii? {
        val x = islandMotionBlurRadius(width - previousWidth)
        val y = islandMotionBlurRadius(height - previousHeight)
        return if (x > .5f || y > .5f) IslandBlurRadii(x.coerceAtLeast(.1f), y.coerceAtLeast(.1f)) else null
    }
}

internal data class IslandFrame(
    val shape: Float,
    val content: Float = shape,
    val corner: Float = shape,
    val header: Float = shape,
    val squash: Float = 1f,
    val height: Float = shape
) {
    // Liquid Island applies the squash keyframes as a uniform scale around the island's
    // own center (j5.j case 0: scaleX = scaleY = squash), not by stretching the layout
    // box. Keep the frame bounds symmetric and let MusicIslandCard draw the scale.
    fun bounds(geometry: IslandGeometry, window: IslandBounds): IslandBounds =
        geometry.animatedBounds(shape, 1f, window, positionProgress = header, heightProgress = height)
}

// g0.a.O selects the width and height springs independently from their target sizes.
internal class IslandSizeMotion(
    settings: MusicIslandSettings,
    geometry: IslandGeometry,
    expanded: Boolean,
    initial: IslandFrame,
    velocities: FloatArray
) {
    private val target = if (expanded) geometry.expanded else geometry.compact
    private val end = if (expanded) 1f else 0f
    private val expandStiffness = settings[IslandNumber.EXPAND_STIFFNESS]
    private val collapseStiffness = settings[IslandNumber.COLLAPSE_STIFFNESS]
    private val expandDamping = settings[IslandNumber.EXPAND_DAMPING]
    private val collapseDamping = settings[IslandNumber.COLLAPSE_DAMPING]

    private fun dimension(start: Float, velocity: Float, distanceDp: Float, expandSpring: Boolean) =
        TargetBasedAnimation(
            spring<Float>(
                dampingRatio = if (expandSpring) expandDamping else collapseDamping,
                stiffness = if (expandSpring) expandStiffness else collapseStiffness,
                // Frames store progress, while the reference spring settles in Dp units.
                visibilityThreshold = .01f / abs(distanceDp).coerceAtLeast(.01f)
            ),
            Float.VectorConverter, start, end, velocity
        )

    val width = dimension(initial.shape, velocities[0], geometry.expanded.width - geometry.compact.width, target.width > 100f)
    val height = dimension(initial.height, velocities[1], geometry.expanded.height - geometry.compact.height, target.height > 60f)
    val corner = dimension(initial.corner, velocities[2],
        settings[IslandNumber.EXPANDED_RADIUS] - geometry.compactCorner(settings),
        target.height > 60f)
}

@Composable
internal fun rememberIslandMotion(
    settings: MusicIslandSettings,
    expanded: Boolean,
    animate: Boolean,
    geometry: IslandGeometry,
    demoSquash: Boolean = false,
    fps: Int = 120,
    onSettled: () -> Unit
): State<IslandFrame> {
    val latestSettings by rememberUpdatedState(settings)
    val latestGeometry by rememberUpdatedState(geometry)
    val latestFps by rememberUpdatedState(fps)
    val latestSettled by rememberUpdatedState(onSettled)
    val end = if (expanded) 1f else 0f
    val frame = remember { mutableStateOf(IslandFrame(end)) }
    val speeds = remember { FloatArray(4) }
    if (!animate && (frame.value.shape != end || frame.value.height != end || frame.value.content != end ||
            frame.value.corner != end || frame.value.header != end || frame.value.squash != 1f)) {
        frame.value = IslandFrame(end)
        speeds.fill(0f)
    }
    LaunchedEffect(expanded, animate) {
        if (!animate) {
            frame.value = IslandFrame(end)
            speeds.fill(0f)
            return@LaunchedEffect
        }
        // Carry the displayed frame and sizing velocity into a reversal.
        val initial = frame.value
        val config = latestSettings
        val activeGeometry = latestGeometry
        val dimensions = IslandSizeMotion(config, activeGeometry, expanded, initial, speeds)
        val shape = dimensions.width
        val height = dimensions.height
        val corner = dimensions.corner
        val header = TargetBasedAnimation(spring<Float>(dampingRatio = 1f, stiffness = 200f),
            Float.VectorConverter, initial.header, end, speeds[3])
        // g0.a.j gives the shared cover/header a spring and the expanded text a 300 ms fade.
        val contentFade = 300
        val content = TargetBasedAnimation(
            tween<Float>(contentFade, easing = FastOutSlowInEasing),
            Float.VectorConverter, initial.content, end
        )
        // On the overlay the reference squashStretch has a constant target of 1.
        // The separate tuning demo plays the configured scale keyframes.
        val squashMax = config[if (expanded) IslandNumber.SQUASH_EXPAND else IslandNumber.SQUASH_COLLAPSE]
        val squashMs = config[IslandNumber.SQUASH_DURATION].toInt()
        val peak = interpolateIsland(1f, squashMax, abs(end - initial.shape).coerceAtMost(1f))
        val duration = maxOf(shape.durationNanos, height.durationNanos, content.durationNanos, corner.durationNanos,
            header.durationNanos, if (demoSquash) squashMs * 1_000_000L else 0L)
        val start = withFrameNanos { it }
        val speedScale = config[IslandNumber.ANIM_SPEED].coerceIn(0.50f, 2.00f)
        var elapsed: Long
        var lastEmittedRaw = Long.MIN_VALUE / 2
        do {
            val rawElapsed = withFrameNanos { it - start }
            elapsed = (rawElapsed * speedScale).toLong().coerceAtMost(duration)
            val elapsedMs = elapsed / 1_000_000L
            val frameSquash = if (demoSquash) musicIslandSquash(elapsedMs, squashMs, peak, initial.squash) else 1f
            speeds[0] = shape.getVelocityVectorFromNanos(elapsed).value
            speeds[1] = height.getVelocityVectorFromNanos(elapsed).value
            speeds[2] = corner.getVelocityVectorFromNanos(elapsed).value
            speeds[3] = header.getVelocityVectorFromNanos(elapsed).value
            val stepNanos = if (latestFps in 1..59) 1_000_000_000L / latestFps else 0L
            if (stepNanos <= 0L || rawElapsed - lastEmittedRaw >= stepNanos || elapsed >= duration) {
                lastEmittedRaw = rawElapsed
                frame.value = IslandFrame(
                    shape = shape.getValueFromNanos(elapsed),
                    height = height.getValueFromNanos(elapsed),
                    content = content.getValueFromNanos(elapsed).coerceIn(0f, 1f),
                    corner = corner.getValueFromNanos(elapsed),
                    header = header.getValueFromNanos(elapsed).coerceIn(0f, 1f),
                    squash = frameSquash
                )
            }
        } while (elapsed < duration)
        frame.value = IslandFrame(end)
        speeds.fill(0f)
        latestSettled()
    }
    return frame
}

internal data class AnimatedIslandGeometry(
    val geometry: IslandGeometry,
    val compactCorner: Float,
    val expandedCorner: Float,
    val isAnimating: Boolean
)

/**
 * Smoothly animates Dynamic Island capsule & expanded dimensions, position offsets, corners,
 * and camera-clearance insets whenever configuration changes (e.g., switching between default
 * preset and front-camera detection or adjusting geometry sliders), preventing abrupt jumps
 * in both the live overlay and the settings preview.
 */
@Composable
internal fun rememberAnimatedIslandGeometry(
    target: IslandGeometry,
    settings: MusicIslandSettings,
    onSettled: () -> Unit = {}
): State<AnimatedIslandGeometry> {
    val targetCompactCorner = target.compactCorner(settings)
    val targetExpandedCorner = settings[IslandNumber.EXPANDED_RADIUS]
    val latestSettled by rememberUpdatedState(onSettled)

    val compactCenterX = remember { Animatable(target.compact.centerX) }
    val compactY = remember { Animatable(target.compact.y) }
    val compactWidth = remember { Animatable(target.compact.width) }
    val compactHeight = remember { Animatable(target.compact.height) }

    val expandedCenterX = remember { Animatable(target.expanded.centerX) }
    val expandedY = remember { Animatable(target.expanded.y) }
    val expandedWidth = remember { Animatable(target.expanded.width) }
    val expandedHeight = remember { Animatable(target.expanded.height) }

    val compactCorner = remember { Animatable(targetCompactCorner) }
    val expandedCorner = remember { Animatable(targetExpandedCorner) }
    val cutoutInset = remember { Animatable(target.cutoutContentInset) }
    val compactGap = remember { Animatable(target.compactGap) }

    val lastDisplay = remember { mutableStateOf(target.display) }
    val animating = remember { mutableStateOf(false) }

    LaunchedEffect(
        target.compact,
        target.expanded,
        targetCompactCorner,
        targetExpandedCorner,
        target.cutoutContentInset,
        target.compactGap,
        target.display
    ) {
        val displayChanged = lastDisplay.value != target.display
        lastDisplay.value = target.display
        if (displayChanged) {
            // Orientation / display size changed: snap immediately to fit new screen coordinate space.
            compactCenterX.snapTo(target.compact.centerX)
            compactY.snapTo(target.compact.y)
            compactWidth.snapTo(target.compact.width)
            compactHeight.snapTo(target.compact.height)
            expandedCenterX.snapTo(target.expanded.centerX)
            expandedY.snapTo(target.expanded.y)
            expandedWidth.snapTo(target.expanded.width)
            expandedHeight.snapTo(target.expanded.height)
            compactCorner.snapTo(targetCompactCorner)
            expandedCorner.snapTo(targetExpandedCorner)
            cutoutInset.snapTo(target.cutoutContentInset)
            compactGap.snapTo(target.compactGap)
            animating.value = false
            return@LaunchedEffect
        }

        val needsAnimation =
            abs(compactCenterX.value - target.compact.centerX) > 0.05f ||
                abs(compactY.value - target.compact.y) > 0.05f ||
                abs(compactWidth.value - target.compact.width) > 0.05f ||
                abs(compactHeight.value - target.compact.height) > 0.05f ||
                abs(expandedCenterX.value - target.expanded.centerX) > 0.05f ||
                abs(expandedY.value - target.expanded.y) > 0.05f ||
                abs(expandedWidth.value - target.expanded.width) > 0.05f ||
                abs(expandedHeight.value - target.expanded.height) > 0.05f ||
                abs(compactCorner.value - targetCompactCorner) > 0.05f ||
                abs(expandedCorner.value - targetExpandedCorner) > 0.05f ||
                abs(cutoutInset.value - target.cutoutContentInset) > 0.05f ||
                abs(compactGap.value - target.compactGap) > 0.05f

        if (!needsAnimation) {
            animating.value = false
            return@LaunchedEffect
        }

        val spec = spring<Float>(dampingRatio = 0.78f, stiffness = 220f, visibilityThreshold = 0.05f)
        animating.value = true
        coroutineScope {
            launch { compactCenterX.animateTo(target.compact.centerX, spec) }
            launch { compactY.animateTo(target.compact.y, spec) }
            launch { compactWidth.animateTo(target.compact.width, spec) }
            launch { compactHeight.animateTo(target.compact.height, spec) }
            launch { expandedCenterX.animateTo(target.expanded.centerX, spec) }
            launch { expandedY.animateTo(target.expanded.y, spec) }
            launch { expandedWidth.animateTo(target.expanded.width, spec) }
            launch { expandedHeight.animateTo(target.expanded.height, spec) }
            launch { compactCorner.animateTo(targetCompactCorner, spec) }
            launch { expandedCorner.animateTo(targetExpandedCorner, spec) }
            launch { cutoutInset.animateTo(target.cutoutContentInset, spec) }
            launch { compactGap.animateTo(target.compactGap, spec) }
        }
        animating.value = false
        latestSettled()
    }

    val latestTarget by rememberUpdatedState(target)
    val latestSettings by rememberUpdatedState(settings)
    return remember {
        derivedStateOf {
            val base = latestTarget
            val cfg = latestSettings
            val cw = compactWidth.value.coerceAtLeast(1f)
            val ch = compactHeight.value.coerceAtLeast(1f)
            val cx = (compactCenterX.value - cw / 2f).coerceIn(0f, max(0f, base.display.width - cw))
            val cy = compactY.value.coerceIn(0f, max(0f, base.display.height - ch))
            val compact = IslandBounds(cx, cy, cw, ch)

            val ew = expandedWidth.value.coerceAtLeast(1f)
            val eh = expandedHeight.value.coerceAtLeast(1f)
            val ex = (expandedCenterX.value - ew / 2f).coerceIn(0f, max(0f, base.display.width - ew))
            val ey = expandedY.value.coerceIn(0f, max(0f, base.display.height - eh))
            val expanded = IslandBounds(ex, ey, ew, eh)

            val stretch = max(
                abs(cfg[IslandNumber.SQUASH_EXPAND] - 1f),
                abs(cfg[IslandNumber.SQUASH_COLLAPSE] - 1f)
            )
            val marginX = max(compact.width, expanded.width) * (stretch + 0.15f) / 2f
            val marginBottom = max(compact.height, expanded.height) * (stretch / (1f - stretch) + 0.18f)
            val left = (min(compact.x, expanded.x) - marginX).coerceAtLeast(0f)
            val top = (min(compact.y, expanded.y) - 8f).coerceAtLeast(0f)
            val right = (max(compact.right, expanded.right) + marginX).coerceAtMost(base.display.width)
            val bottom = (max(compact.bottom, expanded.bottom) + marginBottom).coerceAtMost(base.display.height)
            val animWin = IslandBounds(left, top, (right - left).coerceAtLeast(1f), (bottom - top).coerceAtLeast(1f))

            val geo = base.copy(
                compact = compact,
                expanded = expanded,
                cutoutContentInset = cutoutInset.value.coerceAtLeast(0f),
                compactGap = compactGap.value.coerceAtLeast(0f),
                animationWindow = animWin
            )
            AnimatedIslandGeometry(
                geometry = geo,
                compactCorner = compactCorner.value.coerceAtLeast(0f),
                expandedCorner = expandedCorner.value.coerceAtLeast(0f),
                isAnimating = animating.value
            )
        }
    }
}
