package com.pocket.tune.player

import kotlin.math.abs

internal data class CoverRailSelection(val slot: Int, val adjacent: Boolean)

/** Repeated artwork represents distinct occurrences; only the settled one owns the clock. */
internal fun coverOccurrenceOwnsClock(slot: Int, settledSlot: Int): Boolean = slot == settledSlot

/** Select the nearest occurrence of a song on a repeating cover rail. */
internal fun coverRailSelection(queueSize: Int, targetSlot: Int, position: Float, songIndex: Int): CoverRailSelection {
    require(queueSize > 1 && songIndex in 0 until queueSize)
    val forward = targetSlot + Math.floorMod(songIndex - targetSlot, queueSize)
    val backward = forward - queueSize
    // With two songs both directions are equally close; the visible next cover wins.
    val slot = if (abs(forward - position) <= abs(backward - position)) forward else backward
    val current = Math.floorMod(targetSlot, queueSize)
    val adjacent = songIndex == Math.floorMod(current + 1, queueSize) ||
        songIndex == Math.floorMod(current - 1, queueSize)
    return CoverRailSelection(slot, adjacent)
}
