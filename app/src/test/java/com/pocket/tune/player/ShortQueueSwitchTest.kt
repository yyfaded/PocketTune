package com.pocket.tune.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortQueueSwitchTest {
    @Test fun circularNeighboursNeverMoveOnPrefetch() {
        for (count in 2..4) {
            for (anchor in 0 until count) {
                val next = (anchor + 1) % count
                assertNull(remoteQueueMoveDestination(count, anchor, next))
            }
        }
    }

    @Test fun nonNeighbourCanBePlacedAfterAnchor() {
        assertEquals(1, remoteQueueMoveDestination(4, 0, 2))
        assertEquals(2, remoteQueueMoveDestination(4, 2, 0))
    }

    @Test fun twoSongRailAlwaysUsesVisibleNextOccurrence() {
        for (slot in -8..8) {
            val nextIndex = Math.floorMod(slot + 1, 2)
            val selected = coverRailSelection(2, slot, slot.toFloat(), nextIndex)
            assertEquals(slot + 1, selected.slot)
            assertTrue(selected.adjacent)
        }
    }

    @Test fun threeAndFourSongRailWrapsBothWays() {
        for (count in 3..4) {
            for (slot in -8..8) {
                val next = coverRailSelection(count, slot, slot.toFloat(), Math.floorMod(slot + 1, count))
                val previous = coverRailSelection(count, slot, slot.toFloat(), Math.floorMod(slot - 1, count))
                assertEquals(slot + 1, next.slot)
                assertEquals(slot - 1, previous.slot)
                assertTrue(next.adjacent)
                assertTrue(previous.adjacent)
            }
        }
    }

    @Test fun distantSelectionsStillUseFade() {
        assertFalse(coverRailSelection(4, 0, 0f, 2).adjacent)
        assertFalse(coverRailSelection(8, 0, 0f, 3).adjacent)
    }

    @Test fun repeatedArtworkDoesNotInheritTheCurrentOccurrencesClock() {
        for (count in 2..4) {
            for (settled in -6..6) {
                assertTrue(coverOccurrenceOwnsClock(settled, settled))
                assertFalse(coverOccurrenceOwnsClock(settled + count, settled))
                assertFalse(coverOccurrenceOwnsClock(settled - count, settled))
            }
        }
    }
}
