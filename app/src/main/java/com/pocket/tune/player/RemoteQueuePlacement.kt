package com.pocket.tune.player

/** Destination for moving an existing item directly after an anchor in a circular queue.
 * A null result means it is already the next item, including the last-to-first boundary.
 */
internal fun remoteQueueMoveDestination(count: Int, anchor: Int, existing: Int): Int? {
    require(count > 1 && anchor in 0 until count && existing in 0 until count && anchor != existing)
    if (existing == (anchor + 1) % count) return null
    return if (existing < anchor) anchor else anchor + 1
}
