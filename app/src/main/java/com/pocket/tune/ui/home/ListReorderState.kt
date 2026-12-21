package com.pocket.tune.ui.home

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.tanh

private const val NeighborMoveMillis = 155

/** Finger and viewport positions use root coordinates; distance and target use list coordinates. */
internal class ReorderDragMotion(
    private val startFingerY: Float,
    private val startRowY: Float,
    private val stride: Float,
    private val origin: Int,
    private val range: IntRange,
    private val reversalThreshold: Float,
    private val rubberBand: Float
) {
    private var fingerY by mutableFloatStateOf(startFingerY)
    private var scrolled by mutableFloatStateOf(0f)
    private var resistedDistance by mutableFloatStateOf(0f)
    private var direction = 0
    private var extremeY = startFingerY

    fun moveTo(y: Float) {
        moveResistedDistance(y - fingerY)
        fingerY = y
        val delta = y - extremeY
        when {
            delta >= reversalThreshold || (direction > 0 && delta > 0f) -> {
                direction = 1
                extremeY = y
            }
            delta <= -reversalThreshold || (direction < 0 && delta < 0f) -> {
                direction = -1
                extremeY = y
            }
        }
    }

    fun edgeDirection(top: Float, bottom: Float, edge: Float): Int = when {
        direction < 0 && fingerY <= top + edge -> -1
        direction > 0 && fingerY >= bottom - edge -> 1
        else -> 0
    }

    fun scrollBy(consumed: Float) {
        scrolled += consumed
        moveResistedDistance(consumed)
    }

    private fun moveResistedDistance(delta: Float) {
        if (rubberBand == 0f || delta == 0f) return
        val raw = resistedDistance + delta
        val inRange = raw.coerceIn((range.first - origin) * stride, (range.last - origin) * stride)
        resistedDistance = inRange + rubberBand * tanh((raw - inRange) / (rubberBand * 1.5f))
    }

    val drawnDistance: Float
        get() = if (rubberBand == 0f) fingerY - startFingerY + scrolled else resistedDistance

    val target get() = (origin + (drawnDistance / stride).roundToInt()).coerceIn(range)

    fun translation(rowY: Float, settleDelta: Float = 0f): Float =
        startRowY - scrolled - rowY + drawnDistance + settleDelta
}

@Composable
internal fun rememberListReorderState(
    list: LazyListState,
    stride: Float,
    rubberBand: Float = 0f,
    owner: Any? = null
): ListReorderState {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val state = remember(list, stride, rubberBand, density, owner) {
        with(density) {
            ListReorderState(list, scope, stride, rubberBand, 1.5.dp.toPx(), 44.dp.toPx(), 430.dp.toPx())
        }
    }
    LaunchedEffect(state, state.key, state.settling) {
        if (state.key != null && !state.settling) state.autoScroll()
    }
    return state
}

internal class ListReorderState(
    private val list: LazyListState,
    private val scope: CoroutineScope,
    private val stride: Float,
    private val rubberBand: Float,
    private val reversalThreshold: Float,
    private val edge: Float,
    private val scrollSpeed: Float
) {
    var viewport: LayoutCoordinates? = null
    var key by mutableStateOf<String?>(null)
        private set
    var settling by mutableStateOf(false)
        private set
    private var origin = 0
    private var activeStride = stride
    private var target by mutableIntStateOf(0)
    private var targetChangedAt = 0L
    private var rowY by mutableFloatStateOf(0f)
    private var motion: ReorderDragMotion? = null
    private val settle = Animatable(0f)
    private var settlingOffsetActive by mutableStateOf(false)

    private fun start(rowKey: String, index: Int, range: IntRange, rowTop: Float, fingerY: Float) {
        if (key != null || index !in range) return
        rowY = rowTop
        origin = index
        activeStride = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == rowKey }
            ?.size?.takeIf { it > 0 }?.toFloat() ?: stride
        target = index
        targetChangedAt = 0L
        motion = ReorderDragMotion(fingerY, rowTop, activeStride, index, range, reversalThreshold, rubberBand)
        key = rowKey
    }

    private fun updateTarget(index: Int) {
        if (target != index) {
            target = index
            targetChangedAt = SystemClock.uptimeMillis()
        }
    }

    suspend fun autoScroll() {
        val drag = motion ?: return
        list.scroll(MutatePriority.UserInput) {
            var previousFrame = withFrameNanos { it }
            while (!settling && motion === drag) {
                val now = withFrameNanos { it }
                val elapsed = (now - previousFrame).coerceIn(0L, 32_000_000L) / 1_000_000_000f
                previousFrame = now
                if (settling || motion !== drag) break
                val bounds = viewport?.takeIf { it.isAttached }?.boundsInRoot() ?: continue
                val direction = drag.edgeDirection(bounds.top, bounds.bottom, edge.coerceAtMost(bounds.height / 4f))
                if (direction == 0) continue
                val consumed = scrollBy(direction * scrollSpeed * elapsed)
                drag.scrollBy(consumed)
                updateTarget(drag.target)
            }
        }
    }

    private fun finish(rowKey: String, commit: Boolean, onDrop: (String, Int, Int) -> Unit) {
        val drag = motion ?: return
        if (key != rowKey || settling) return
        settling = true
        if (!commit) updateTarget(origin)
        val from = origin
        val to = target
        scope.launch {
            try {
                settle.snapTo(0f)
                settlingOffsetActive = true
                val delta = (to - from) * activeStride - drag.drawnDistance
                if (delta != 0f) settle.animateTo(delta, spring(0.85f, 420f, visibilityThreshold = 0.5f))
                delay((NeighborMoveMillis - (SystemClock.uptimeMillis() - targetChangedAt)).coerceAtLeast(0))
                if (commit && to != from) {
                    // Keep the slot at the top of the viewport if the key occupying it moves.
                    list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
                    onDrop(rowKey, from, to)
                }
            } finally {
                key = null
                motion = null
                settlingOffsetActive = false
                settling = false
            }
        }
    }

    @Composable
    fun rowOffset(rowKey: String, index: Int): () -> Float {
        val activeKey = key ?: return { 0f }
        if (activeKey == rowKey) return {
            motion?.translation(rowY, if (settlingOffsetActive) settle.value else 0f) ?: 0f
        }
        val shift = when {
            origin < target && index in (origin + 1)..target -> -activeStride
            origin > target && index in target until origin -> activeStride
            else -> 0f
        }
        val displaced = animateFloatAsState(shift, tween(NeighborMoveMillis), label = "reorderNeighbor")
        return { if (key != null) displaced.value else 0f }
    }

    @Composable
    fun handle(rowKey: String, index: Int, range: IntRange, onDrop: (String, Int, Int) -> Unit): Modifier {
        val latestIndex by rememberUpdatedState(index)
        val latestRange by rememberUpdatedState(range)
        val latestDrop by rememberUpdatedState(onDrop)
        var coordinates by remember(rowKey) { mutableStateOf<LayoutCoordinates?>(null) }
        return Modifier.onPlaced { placed ->
            coordinates = placed
            if (key == rowKey) rowY = placed.positionInRoot().y
        }.pointerInput(this, rowKey) {
            try {
                detectDragGesturesAfterLongPress(
                    onDragStart = { grab ->
                        coordinates?.takeIf { it.isAttached }?.let { placed ->
                            start(rowKey, latestIndex, latestRange, placed.positionInRoot().y, placed.localToRoot(grab).y)
                        }
                    },
                    onDragEnd = { finish(rowKey, commit = true, latestDrop) },
                    onDragCancel = { finish(rowKey, commit = false, latestDrop) }
                ) { change, _ ->
                    val placed = coordinates?.takeIf { it.isAttached }
                    val drag = motion
                    if (placed != null && drag != null && key == rowKey && !settling) {
                        drag.moveTo(placed.localToRoot(change.position).y)
                        updateTarget(drag.target)
                    }
                    change.consume()
                }
            } finally {
                finish(rowKey, commit = false, latestDrop)
            }
        }
    }
}
