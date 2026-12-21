// Adapted from Halcyon ReferenceLyricMotion.kt (Apache-2.0).
package com.pocket.tune.ui.player.styles

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.*

/** Closed-form spring, adapted from Flamingo t7.B0/A0. Carries velocity across retargets. */
internal class ReferenceLyricSpring(
    private val start: Float, private val initialVelocity: Float, private val target: Float,
    mass: Float = .9f, damping: Float = 15f, stiffness: Float = 90f
) {
    private val omega = sqrt(stiffness / mass)
    private val decay = -damping / (2f * mass)
    private val frequency = sqrt(max(0f, stiffness / mass - decay * decay))
    private val delta = target - start
    fun position(seconds: Float): Float {
        if (seconds <= 0f) return start
        if (frequency < .0001f) return target - (delta + (omega * delta - initialVelocity) * seconds) * exp(-omega * seconds)
        val b = (-decay * delta - initialVelocity) / frequency
        return target - (delta * cos(frequency * seconds) + b * sin(frequency * seconds)) * exp(decay * seconds)
    }
    fun velocity(seconds: Float): Float {
        val t = seconds.coerceAtLeast(0f)
        if (frequency < .0001f) {
            val b = omega * delta - initialVelocity
            return (omega * (delta + b * t) - b) * exp(-omega * t)
        }
        val b = (-decay * delta - initialVelocity) / frequency
        val c = cos(frequency * t); val s = sin(frequency * t)
        return (delta * frequency * s - b * frequency * c - decay * (delta * c + b * s)) * exp(decay * t)
    }
}

/**
 * The most recent automatic list jump. Rows that enter the viewport because of that jump have no
 * previous on-screen position; they start from where the jump moved them from (target + delta),
 * so they spring in with the rest instead of popping in at their final spot.
 */
internal class LyricAutoScrollShift {
    private var deltaPx = 0f
    private var atNanos = 0L
    fun record(delta: Float) { deltaPx = delta; atNanos = System.nanoTime() }
    /** Delta of a jump made within the last [windowMs]; 0 otherwise (manual scroll, restore). */
    fun recent(windowMs: Long = 250L): Float =
        if (atNanos != 0L && System.nanoTime() - atNanos <= windowMs * 1_000_000L) deltaPx else 0f
}

/** Per-row follower: read layout offsets without feeding the animated transform into measurement. */
internal fun Modifier.referenceLyricRowMotion(
    targetY: () -> Float?, enabled: Boolean, distance: Int, maxTravelPx: Float,
    enterShift: LyricAutoScrollShift? = null
): Modifier = composed {
    var position by remember { mutableFloatStateOf(Float.NaN) }
    var velocity by remember { mutableFloatStateOf(0f) }
    val latestTarget by rememberUpdatedState(targetY)
    val latestDistance by rememberUpdatedState(distance)
    val latestMaxTravel by rememberUpdatedState(maxTravelPx)
    LaunchedEffect(enabled) {
        snapshotFlow { latestTarget() }.collectLatest { target ->
            if (target == null) return@collectLatest
            if (enabled && !position.isFinite()) {
                // Newly visible row: begin from its pre-jump position if an auto-scroll just moved it in.
                val shift = enterShift?.recent() ?: 0f
                if (shift != 0f && abs(shift) <= latestMaxTravel) {
                    position = target + shift; velocity = 0f
                }
            }
            if (!enabled || !position.isFinite() || abs(target - position) > latestMaxTravel) {
                position = target; velocity = 0f; return@collectLatest
            }
            if (abs(target - position) < .1f && abs(velocity) < .1f) return@collectLatest
            // Subsequent rows follow the focus line in a wave; manual scroll skips this entirely.
            delay(latestDistance.coerceIn(0, 6) * 30L)
            val motion = ReferenceLyricSpring(position, velocity, target)
            val start = withFrameNanos { it }
            do {
                val elapsed = withFrameNanos { (it - start) / 1_000_000_000f }
                position = motion.position(elapsed)
                velocity = motion.velocity(elapsed)
            } while (abs(position - target) > .1f || abs(velocity) > .1f)
            position = target; velocity = 0f
        }
    }
    graphicsLayer {
        val target = latestTarget()
        // A newly composed row has not received its pre-scroll position yet. Do not flash it
        // at the destination for one frame before its delayed spring starts.
        alpha = if (target == null || (enabled && !position.isFinite())) 0f else 1f
        translationY = if (enabled && target != null && position.isFinite() && abs(position - target) <= maxTravelPx)
            position - target else 0f
    }
}
