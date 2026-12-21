package com.pocket.tune.ui.home

import androidx.compose.foundation.lazy.LazyListState
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayingLocationFallbackTest {
    @Test fun disappearingRecommendationUsesTheHeaderOnlyAfterTheSongIsRemoved() {
        val navigation = HomeScrollNavigation()
        var rail = listOf(10L, 20L, 30L, 40L)
        val fallback = { SongLocation(songId = 20L, page = 0, itemKey = "radio:header", itemIndex = 0,
            scrollIndex = 0, scrollOffset = 0, headerAnchorPx = 240,
            isSourceOpen = { true }, restoreSource = {}) }
        navigation.location = SongLocation(songId = 20L, page = 0, itemKey = "discover:new", itemIndex = 6,
            scrollIndex = 6, scrollOffset = 0, rowHeight = 64, horizontalIndex = 0, horizontalItemIndex = 0,
            currentSourceIndex = { rail.indexOf(20L) }, fallbackWhenMissing = fallback,
            isSourceOpen = { true }, restoreSource = {})
        assertEquals("discover:new", navigation.resolveLocation(20L)?.itemKey)
        rail = listOf(10L, 30L, 40L, 20L)
        assertEquals(1, navigation.resolveLocation(20L)?.horizontalItemIndex)
        rail = listOf(10L, 30L)
        val header = requireNotNull(navigation.resolveLocation(20L))
        assertEquals("radio:header", header.itemKey)
        navigation.sharedHeaderAvailable = true
        navigation.sharedHeaderVisible = true
        assertEquals(0, navigation.direction(0, 20L, LazyListState()))
        assertEquals(0, navigation.direction(1, 20L, LazyListState()))
        navigation.sharedHeaderVisible = false
        assertEquals(-1, navigation.direction(0, 20L, LazyListState(firstVisibleItemIndex = 3)))
        assertEquals(-1, navigation.direction(1, 20L, LazyListState(firstVisibleItemIndex = 3)))
        assertEquals(1, navigation.destinationPage(header, currentPage = 1))
        navigation.sharedHeaderAvailable = false
        assertEquals(0, navigation.destinationPage(header, currentPage = 1))
        assertEquals(0, navigation.resolveLocation(20L)?.scrollIndex)
    }

    @Test fun localPlaylistRemainsThePlaybackTarget() {
        val navigation = HomeScrollNavigation()
        navigation.location = SongLocation(songId = 9L, page = 1, itemKey = "lsong:9", itemIndex = 5,
            scrollIndex = 3, scrollOffset = 0, isSourceOpen = { true }, restoreSource = {})
        assertEquals("lsong:9", navigation.resolveLocation(9L)?.itemKey)
        assertEquals(1, navigation.resolveLocation(9L)?.page)
    }
}
