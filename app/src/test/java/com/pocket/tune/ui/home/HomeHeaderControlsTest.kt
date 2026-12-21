package com.pocket.tune.ui.home

import androidx.compose.runtime.mutableFloatStateOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeHeaderControlsTest {
    @Test fun repeatedShortDragsReturnToExactOriginWithoutHidingSearch() {
        val exit = mutableFloatStateOf(0f)
        val collapse = mutableFloatStateOf(0f)
        val controls = HomeHeaderControls(exit, collapse, 58f, 185f, 70f)
        repeat(6) {
            for (offset in listOf(0, 1, 10, 39, 77, 78, 83, 78, 39, 1, 0)) {
                exit.floatValue = offset.toFloat()
                collapse.floatValue = (offset / 78f).coerceAtMost(1f)
                assertEquals(offset + 58f * collapse.floatValue, controls.shiftPx, 0.0001f)
                assertEquals(1f, controls.alpha, 0f)
                assertFalse(controls.hidden)
            }
        }
    }

    @Test fun bothHeroSizesFadeThenRemoveInvisibleHitTargetAndRestoreOnReturn() {
        val exit = mutableFloatStateOf(0f)
        val collapse = mutableFloatStateOf(0f)
        for (extra in listOf(0f, 48f)) {
            val controls = HomeHeaderControls(exit, collapse, 58f, 185f + extra, 70f)
            assertFalse(controls.hidden)
            collapse.floatValue = 1f
            exit.floatValue = 162f + extra
            assertEquals(0.5f, controls.alpha, 0.0001f)
            assertFalse(controls.hidden)
            exit.floatValue = 200.6f + extra
            assertEquals(0f, controls.alpha, 0f)
            assertTrue(controls.hidden)
            exit.floatValue = 0f
            collapse.floatValue = 0f
            assertFalse(controls.hidden)
            assertEquals(0f, controls.shiftPx, 0f)
        }
    }

    @Test fun switchingFromKugouToTallerQQHeroUsesItsOwnThreshold() {
        val exit = mutableFloatStateOf(200f)
        val collapse = mutableFloatStateOf(1f)
        val kugou = HomeHeaderControls(exit, collapse, 58f, 185f, 70f)
        val qq = HomeHeaderControls(exit, collapse, 58f, 233f, 70f)
        assertTrue(kugou.hidden)
        assertFalse(qq.hidden)
        exit.floatValue = 248f
        assertTrue(qq.hidden)
    }
}
