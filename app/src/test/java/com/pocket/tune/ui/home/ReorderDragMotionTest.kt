package com.pocket.tune.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReorderDragMotionTest {
    @Test
    fun reversingInsideEitherEdgeStopsWithoutRestartingInTheMiddle() {
        val drag = ReorderDragMotion(150f, 120f, 66f, 0, 0..13, 1.5f, 0f)

        drag.moveTo(580f)
        assertEquals(1, drag.edgeDirection(0f, 600f, 44f))
        drag.moveTo(577f)
        assertEquals(0, drag.edgeDirection(0f, 600f, 44f))
        drag.moveTo(240f)
        drag.moveTo(246f)
        assertEquals(0, drag.edgeDirection(0f, 600f, 44f))

        drag.moveTo(24f)
        assertEquals(-1, drag.edgeDirection(0f, 600f, 44f))
        drag.moveTo(27f)
        assertEquals(0, drag.edgeDirection(0f, 600f, 44f))
    }

    @Test
    fun heldSongFollowsFingerAfterSourceSlotLeavesTheViewport() {
        val drag = ReorderDragMotion(150f, 120f, 66f, 0, 0..13, 1.5f, 0f)
        drag.moveTo(583f)
        drag.scrollBy(480f)
        // Lazy layout may place a retained source row near the visible items.
        val offscreenPlacement = -66f
        assertEquals(553f, offscreenPlacement + drag.translation(offscreenPlacement), 0.01f)
        assertEquals(13, drag.target)
        drag.moveTo(264f)
        assertEquals(234f, offscreenPlacement + drag.translation(offscreenPlacement), 0.01f)
        assertEquals(9, drag.target)
    }

    @Test
    fun scrollingCannotPushUnpinnedPlaylistAcrossItsAllowedSlots() {
        val drag = ReorderDragMotion(350f, 320f, 74f, 5, 2..7, 1.5f, 36f)
        drag.moveTo(18f)
        drag.scrollBy(-150f)
        assertEquals(2, drag.target)
        assertTrue(drag.drawnDistance in -258f..-222f)

        val limit = drag.drawnDistance
        drag.moveTo(25f)
        assertEquals(0, drag.edgeDirection(0f, 600f, 44f))
        assertTrue(drag.drawnDistance > limit)
        drag.moveTo(165f)
        assertEquals(4, drag.target)
    }
}
