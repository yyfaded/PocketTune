package com.pocket.tune.ui.profile

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** The two-shape signed-distance bridge used by FlClash's gooPairOutline. */
internal object FlClashGooOutline {
    fun pair(a: Rect, radius: Float, b: Rect, blend: Float, coarse: Boolean, density: Float): Path {
        val platter = rounded(a, radius)
        if (b.width <= 0f || b.height <= 0f) return platter
        val pillRadius = min(b.width, b.height) / 2f
        val pill = rounded(b, pillRadius)
        if (depth(a, radius, b, blend) >= 0f) return platter
        if (depth(b, pillRadius, a, blend) >= 0f) return pill
        val bridge = bridge(a, radius, b, blend,
            turns = if (coarse) 64 else 128,
            tolerance = (if (coarse) 0.15f else 0.05f) * density)
        val joined = Path().apply { op(platter, pill, PathOperation.Union) }
        return if (bridge == null) joined else Path().apply { op(joined, bridge, PathOperation.Union) }
    }

    private fun rounded(rect: Rect, radius: Float): Path {
        val r = radius.coerceIn(0f, min(rect.width, rect.height).coerceAtLeast(0f) / 2f)
        return Path().apply { addRoundRect(RoundRect(rect, CornerRadius(r))) }
    }

    private fun depth(a: Rect, radius: Float, b: Rect, blend: Float): Float {
        val outermost = maxOf(
            distance(a, radius, Offset(b.left, b.top)),
            distance(a, radius, Offset(b.right, b.top)),
            distance(a, radius, Offset(b.left, b.bottom)),
            distance(a, radius, Offset(b.right, b.bottom))
        )
        return -outermost - blend
    }

    private fun distance(rect: Rect, radius: Float, point: Offset): Float {
        val r = min(radius, min(rect.width, rect.height) / 2f)
        val qx = abs(point.x - rect.center.x) - rect.width / 2f + r
        val qy = abs(point.y - rect.center.y) - rect.height / 2f + r
        return sqrt(max(qx, 0f) * max(qx, 0f) + max(qy, 0f) * max(qy, 0f)) +
            min(max(qx, qy), 0f) - r
    }

    private fun smoothMin(a: Float, b: Float, blend: Float): Float {
        if (blend <= 0f) return min(a, b)
        val h = (0.5f + 0.5f * (b - a) / blend).coerceIn(0f, 1f)
        return b + (a - b) * h - blend * h * (1f - h)
    }

    private enum class Reach { Deep, Flowing, Clear }

    private fun bridge(a: Rect, radius: Float, b: Rect, blend: Float, turns: Int, tolerance: Float): Path? {
        if (blend <= 0f) return null
        fun toA(point: Offset) = distance(a, radius, point)
        fun field(point: Offset) = smoothMin(toA(point), distance(b, min(b.width, b.height) / 2f, point), blend)
        val center = b.center
        val limit = max(b.width, b.height) / 2f + max(a.width, a.height) + blend

        fun reach(direction: Offset): Offset {
            var inside = 0f
            var travel = 0f
            while (travel < limit) {
                val point = center + direction * travel
                val platter = toA(point)
                if (platter < -blend) return point
                val d = field(point)
                if (d >= 0f) {
                    var outside = travel
                    repeat(4) {
                        val middle = (inside + outside) / 2f
                        if (field(center + direction * middle) < 0f) inside = middle else outside = middle
                    }
                    break
                }
                inside = travel
                travel += max(0.5f, min(-d, platter + blend))
            }
            return center + direction * inside
        }

        val ends = arrayOfNulls<Offset>(turns)
        val depths = FloatArray(turns)
        fun reachOf(turn: Int): Reach {
            val d = depths[turn % turns]
            return when {
                d < -blend -> Reach.Deep
                d < blend -> Reach.Flowing
                else -> Reach.Clear
            }
        }
        fun cast(turn: Int) {
            val angle = turn.toFloat() / turns * (2.0 * PI).toFloat()
            val end = reach(Offset(cos(angle), sin(angle)))
            ends[turn % turns] = end
            depths[turn % turns] = toA(end)
        }
        fun skip(from: Int, to: Int) {
            for (turn in from + 1 until to) {
                if (ends[turn % turns] == null) depths[turn % turns] = depths[from % turns]
            }
        }
        fun refine(from: Int, to: Int) {
            if (to - from < 2) return
            val alike = reachOf(from) == reachOf(to)
            if (alike && reachOf(from) != Reach.Flowing) {
                skip(from, to)
                return
            }
            val middle = (from + to) / 2
            cast(middle)
            if (alike && reachOf(middle) == reachOf(from) &&
                offChord(ends[from % turns]!!, ends[to % turns]!!, ends[middle % turns]!!) <= tolerance
            ) {
                skip(from, to)
                return
            }
            refine(from, middle)
            refine(middle, to)
        }

        for (turn in 0 until turns step 4) cast(turn)
        for (turn in 0 until turns step 4) refine(turn, turn + 4)
        val flows = BooleanArray(turns) { depths[it] < blend }
        if (flows.none { it }) return null
        fun deep(turn: Int) = depths[turn] < -blend
        val first = flows.indexOfFirst { !it }.let { if (it < 0) 0 else it }
        val result = Path()
        val fan = mutableListOf<Int>()
        fun closeFan() {
            if (fan.size > 1) {
                val rim = fan.mapIndexedNotNull { index, turn ->
                    val end = ends[turn]
                    if (end != null && (index == 0 || index == fan.lastIndex ||
                                !deep(fan[index - 1]) || !deep(turn) || !deep(fan[index + 1]))) end else null
                }
                val polygon = listOf(center) + simplify(rim, tolerance)
                if (polygon.size >= 3) {
                    result.moveTo(polygon[0].x, polygon[0].y)
                    polygon.drop(1).forEach { result.lineTo(it.x, it.y) }
                    result.close()
                }
            }
            fan.clear()
        }
        for (index in 0..turns) {
            val turn = (first + index) % turns
            if (flows[turn]) fan.add(turn) else closeFan()
        }
        closeFan()
        return result
    }

    private fun offChord(from: Offset, to: Offset, point: Offset): Float {
        val chord = to - from
        val length = chord.getDistance()
        val offset = point - from
        return if (length == 0f) offset.getDistance()
        else abs(offset.x * chord.y - offset.y * chord.x) / length
    }

    private fun simplify(points: List<Offset>, tolerance: Float): List<Offset> {
        if (points.size < 3) return points
        val kept = BooleanArray(points.size)
        kept[0] = true
        kept[points.lastIndex] = true
        fun split(from: Int, to: Int) {
            var farthest = 0f
            var at = -1
            for (index in from + 1 until to) {
                val off = offChord(points[from], points[to], points[index])
                if (off > farthest) { farthest = off; at = index }
            }
            if (at >= 0 && farthest > tolerance) {
                kept[at] = true
                split(from, at)
                split(at, to)
            }
        }
        split(0, points.lastIndex)
        return points.filterIndexed { index, _ -> kept[index] }
    }
}
