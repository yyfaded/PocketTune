package com.pocket.tune.ui.components

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import kotlin.math.abs

/** Convert the anchor's root-space movement to movement inside the menu overlay. */
internal fun menuFollowOffset(
    baseAnchor: Rect,
    currentAnchor: Rect,
    baseOrigin: Offset,
    currentOrigin: Offset
): Offset = Offset(
    (currentAnchor.right - currentOrigin.x) - (baseAnchor.right - baseOrigin.x),
    (currentAnchor.top - currentOrigin.y) - (baseAnchor.top - baseOrigin.y)
)

/** Delegates scroll ownership to the list while reporting its actual consumed distance. */
internal class MenuTrackingScrollState(
    private val listState: ScrollableState,
    private val follow: (Float, (Float) -> Float) -> Float
) : ScrollableState by listState {
    override suspend fun scroll(
        scrollPriority: androidx.compose.foundation.MutatePriority,
        block: suspend androidx.compose.foundation.gestures.ScrollScope.() -> Unit
    ) {
        listState.scroll(scrollPriority) {
            val listScope = this
            block(object : androidx.compose.foundation.gestures.ScrollScope {
                override fun scrollBy(pixels: Float): Float = follow(pixels, listScope::scrollBy)
            })
        }
    }
}

/** Use the same native drag and fling behavior as a normal vertically scrolling list. */
@Composable
internal fun Modifier.forwardMenuDrag(
    onScroll: ((Float) -> Float)?,
    sharedScrollState: ScrollableState?,
    onHorizontalScroll: ((Float) -> Unit)?,
    onHorizontalDragEnd: (() -> Unit)?,
    onGestureActive: ((Boolean) -> Unit)?,
    overscrollEffect: androidx.compose.foundation.OverscrollEffect? = null
): Modifier {
    val latestScroll by rememberUpdatedState(onScroll)
    val fallbackState = rememberScrollableState { delta -> -(latestScroll?.invoke(-delta) ?: 0f) }
    return this.pointerInput(onHorizontalScroll, onHorizontalDragEnd, onGestureActive) {
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            onGestureActive?.invoke(true)
            var xAccum = 0f
            var yAccum = 0f
            var axis = 0
            var forwarded = false
            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    if (change.isConsumed) continue
                    val movement = change.positionChange()
                    var dx = movement.x
                    if (axis == 0) {
                        xAccum += dx
                        yAccum += movement.y
                        val distance = Offset(xAccum, yAccum).getDistance()
                        if (distance <= slop) continue
                        axis = if (abs(xAccum) > abs(yAccum)) 2 else 1
                        dx = xAccum * ((distance - slop) / distance)
                    }
                    if (axis == 2 && onHorizontalScroll != null && dx != 0f) {
                        change.consume()
                        forwarded = true
                        onHorizontalScroll(dx)
                    }
                }
                if (forwarded) onHorizontalDragEnd?.invoke()
            } finally {
                onGestureActive?.invoke(false)
            }
        }
    }.scrollable(
        state = sharedScrollState ?: fallbackState,
        orientation = Orientation.Vertical,
        overscrollEffect = overscrollEffect,
        reverseDirection = true,
        enabled = onScroll != null
    )
}
