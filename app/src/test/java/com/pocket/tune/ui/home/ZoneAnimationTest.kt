package com.pocket.tune.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoneAnimationTest {
    @Test fun eachRowStartsHiddenAndEndsVisible() {
        for (count in listOf(1, 3, 10)) {
            for (index in 0 until count) {
                assertEquals(0f, zoneItemVisibility(0f, index, count), 0.0001f)
                assertEquals(1f, zoneItemVisibility(1f, index, count), 0.0001f)
            }
        }
    }

    @Test fun staggerRunsFromTopToBottomAndReversesOnCollapse() {
        val count = 5
        for (step in 0..100) {
            val forward = step / 100f
            val backward = 1f - (100 - step) / 100f
            for (index in 0 until count) {
                assertEquals(zoneItemVisibility(forward, index, count),
                    zoneItemVisibility(backward, index, count), 0.0001f)
                if (index > 0) assertTrue(zoneItemVisibility(forward, index - 1, count) >=
                    zoneItemVisibility(forward, index, count))
            }
        }
    }
}
