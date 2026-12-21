package com.pocket.tune.ui.home

import androidx.compose.foundation.lazy.LazyListState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SongLocationTest {
    @Test fun arrowChangesDirectionAroundTheViewport() {
        assertEquals(-1, rowVisibilityDirection(-60, 0, 0, 600))
        assertEquals(1, rowVisibilityDirection(600, 660, 0, 600))
    }

    @Test fun partiallyVisibleRowsDoNotOfferAJump() {
        assertEquals(0, rowVisibilityDirection(-59, 1, 0, 600))
        assertEquals(0, rowVisibilityDirection(599, 659, 0, 600))
        assertEquals(0, rowVisibilityDirection(100, 160, 0, 600))
    }

    @Test fun topPositionUsesTheHomeHeaderTolerance() {
        assertTrue(isHomeListAtTop(0, 0))
        assertTrue(isHomeListAtTop(0, 120))
        assertFalse(isHomeListAtTop(0, 121))
        assertFalse(isHomeListAtTop(1, 0))
    }

    @Test fun onlyTopToTopReturnKeepsTheHeader() {
        assertTrue(keepHeaderForPlayingJump(sourceAtTop = true, destinationAtTop = true))
        assertFalse(keepHeaderForPlayingJump(sourceAtTop = false, destinationAtTop = true))
        assertFalse(keepHeaderForPlayingJump(sourceAtTop = true, destinationAtTop = false))
        assertFalse(keepHeaderForPlayingJump(sourceAtTop = false, destinationAtTop = false))
    }

    @Test fun searchViewportTracksTheTapAndRebasesAfterInsertions() {
        val center = SearchViewportAnchor("search-remote:qq-song", 17, 440, 10, 38)
        assertEquals(10, center.restoredFirstVisibleIndex(17))
        assertEquals(13, center.restoredFirstVisibleIndex(20))
        assertEquals(0, center.restoredFirstVisibleIndex(3))
        assertTrue(center.matchesRow(440))
        assertFalse(center.matchesRow(120))

        val lowerHalf = center.copy(rowTopPx = 690, itemIndex = 22)
        assertTrue(lowerHalf.matchesRow(690))
        assertFalse(lowerHalf.matchesRow(440))
    }

    @Test fun recordedTopSelectionCanRestoreTopEvenIfTheOtherPageWasScrolled() {
        val navigation = HomeScrollNavigation()
        val destination = LazyListState(firstVisibleItemIndex = 4)
        val selection = SongLocation(
            songId = 1L, page = 0, itemKey = "discover:free", itemIndex = 5,
            scrollIndex = 0, scrollOffset = 0, isSourceOpen = { false }, restoreSource = {}
        )
        assertTrue(navigation.canRestoreAtTop(selection, destination))
        assertFalse(navigation.canRestoreAtTop(selection.copy(scrollIndex = 1), destination))
        assertTrue(navigation.canRestoreAtTop(selection.copy(scrollIndex = 1, itemIndex = 4), destination))
    }
}
