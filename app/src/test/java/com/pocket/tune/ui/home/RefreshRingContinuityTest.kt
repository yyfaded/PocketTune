package com.pocket.tune.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RefreshRingContinuityTest {
    @Test fun theWordmarkFadesInHoldsAndFadesAllTheWayOut() {
        assertEquals(0f, refreshWordmarkAlpha(0f), 0f)
        assertTrue(refreshWordmarkAlpha(0.23f) in 0.1f..0.9f)
        assertEquals(1f, refreshWordmarkAlpha(0.58f), 0f)
        assertTrue(refreshWordmarkAlpha(0.82f) in 0.1f..0.9f)
        assertTrue(refreshWordmarkAlpha(0.95f) < refreshWordmarkAlpha(0.82f))
        assertEquals(0f, refreshWordmarkAlpha(1f), 0.000001f)
    }

    @Test fun everyRingFinishesAtItsStartingAngleWhenTheClockRepeats() {
        for (ring in 0..2) {
            val revolutions = RefreshRingCycleDegrees * ringSpeed(ring) / 360f
            assertEquals(revolutions.toInt().toFloat(), revolutions, 0.0001f)
        }
        assertEquals(1050f, RefreshRingCycleMillis / (RefreshRingCycleDegrees / 360f), 0.0001f)
    }
}
