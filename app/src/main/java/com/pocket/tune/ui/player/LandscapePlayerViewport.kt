package com.pocket.tune.ui.player

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Keep the player landscape while the system window is changing orientation. */
@Composable
internal fun LandscapePlayerViewport(onBack: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val latestBack by rememberUpdatedState(onBack)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rotate = maxHeight > maxWidth
        val configuration = LocalConfiguration.current
        val width = if (rotate) maxHeight else maxWidth
        val height = if (rotate) maxWidth else maxHeight
        val landscapeConfiguration = remember(configuration, width, height) {
            Configuration(configuration).apply {
                orientation = Configuration.ORIENTATION_LANDSCAPE
                screenWidthDp = width.value.toInt()
                screenHeightDp = height.value.toInt()
            }
        }
        CompositionLocalProvider(
            LocalConfiguration provides landscapeConfiguration,
            LocalPlayerCanvasRotated provides rotate
        ) {
            Layout(content = {
                Box(Modifier.fillMaxSize().pointerInput(onBack != null, rotate) {
                    if (onBack == null || !rotate) return@pointerInput
                    // Only bridge the brief portrait-window transition. In a real landscape
                    // window Android owns the back, home and status-bar gestures.
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val fromLeft = down.position.x <= 24.dp.toPx()
                        val fromRight = down.position.x >= size.width - 24.dp.toPx()
                        if (!fromLeft && !fromRight) return@awaitEachGesture
                        var claimed = false
                        var completed = false
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.count { it.pressed } > 1) break
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val delta = change.position - down.position
                            val inward = if (fromLeft) delta.x else -delta.x
                            if (!claimed && abs(delta.y) > viewConfiguration.touchSlop && abs(delta.y) > inward) break
                            if (inward > viewConfiguration.touchSlop && inward > abs(delta.y) * 1.4f) claimed = true
                            if (claimed) change.consume()
                            if (!change.pressed) {
                                completed = claimed && landscapeBackSwipeCompletes(inward, delta.y, 64.dp.toPx())
                                break
                            }
                        } while (true)
                        if (completed) latestBack?.invoke()
                    }
                }) { content() }
            }, modifier = Modifier.fillMaxSize()) { children, constraints ->
                val w = constraints.maxWidth
                val h = constraints.maxHeight
                val child = children.single().measure(
                    Constraints.fixed(if (rotate) h else w, if (rotate) w else h)
                )
                layout(w, h) {
                    child.placeWithLayer((w - child.width) / 2, (h - child.height) / 2) {
                        rotationZ = if (rotate) 90f else 0f
                    }
                }
            }
        }
    }
}

internal fun landscapeBackSwipeCompletes(inward: Float, vertical: Float, threshold: Float): Boolean =
    inward >= threshold && inward > abs(vertical) * 1.4f
