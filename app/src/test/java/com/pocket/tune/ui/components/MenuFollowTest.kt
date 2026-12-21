package com.pocket.tune.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class MenuFollowTest {
    private val anchor = Rect(250f, 400f, 310f, 440f)
    private val origin = Offset(10f, 100f)

    @Test fun collapsingPageDoesNotMoveMenuTwice() {
        val follow = menuFollowOffset(anchor, anchor.translate(Offset(0f, -58f)), origin, origin + Offset(0f, -58f))
        assertEquals(0f, follow.y, 0.001f)
        assertEquals(0f, follow.x, 0.001f)
    }

    @Test fun scrollingWhilePageCollapsesKeepsTheSameAnchorDistance() {
        val movedOrigin = origin + Offset(0f, -58f)
        val movedAnchor = anchor.translate(Offset(0f, -58f - 170f))
        val follow = menuFollowOffset(anchor, movedAnchor, origin, movedOrigin)
        assertEquals(-170f, follow.y, 0.001f)
        val originalGap = (origin.y + 310f) - anchor.top
        val newGap = (movedOrigin.y + 310f + follow.y) - movedAnchor.top
        assertEquals(originalGap, newGap, 0.001f)
    }

    @Test fun scrollingBackAndHorizontalPagerMovementDoNotAccumulateDrift() {
        val movedOrigin = origin + Offset(-120f, -24f)
        val movedAnchor = anchor.translate(Offset(-120f, -24f + 75f))
        val follow = menuFollowOffset(anchor, movedAnchor, origin, movedOrigin)
        assertEquals(0f, follow.x, 0.001f)
        assertEquals(75f, follow.y, 0.001f)
        val returned = menuFollowOffset(anchor, anchor, origin, origin)
        assertEquals(Offset.Zero, returned)
    }
}
