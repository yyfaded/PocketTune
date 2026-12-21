package com.pocket.tune

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeLaunchWindowTest {
    @Test fun expensiveFirstCompositionConsumesTheExistingHold() {
        val window = HomeLaunchWindow(scanEndedMs = 1_320, waitForQq = false)
        assertEquals(600L, window.holdRemaining(1_320))
        assertEquals(150L, window.holdRemaining(1_770))
        assertEquals(0L, window.holdRemaining(1_992))
        assertEquals(88L, window.readyRemaining(1_992))
    }

    @Test fun slowRadioOrControllerCannotTurnIntoAnExtraNetworkWait() {
        val window = HomeLaunchWindow(scanEndedMs = 800, waitForQq = false)
        assertEquals(160L, window.readyRemaining(1_400))
        assertEquals(0L, window.readyRemaining(1_560))
        assertEquals(0L, window.readyRemaining(100_000))
    }

    @Test fun qqUsesOneDeadlineForBothHeroAndFeed() {
        val window = HomeLaunchWindow(scanEndedMs = 800, waitForQq = true)
        assertEquals(3_000L, window.readyRemaining(1_400))
        assertEquals(25L, window.readyRemaining(4_375))
        assertEquals(0L, window.readyRemaining(4_400))
        assertEquals(0L, window.readyRemaining(12_000))
    }

    @Test fun squareSplashDoesNotUpsampleOrUndershootPortraitAndLandscapeCrop() {
        assertEquals(1, splashSampleSize(2560, 2560, 1080, 2400))
        assertEquals(1, splashSampleSize(2560, 2560, 3200, 1440))
        assertEquals(2, splashSampleSize(2560, 2560, 1280, 720))
        assertEquals(2, splashSampleSize(2560, 2560, 500, 800))
        assertEquals(4, splashSampleSize(2560, 2560, 360, 640))
    }

    @Test fun missingBoundsAreSafe() {
        assertEquals(1, splashSampleSize(-1, -1, 1080, 2400))
        assertEquals(1, splashSampleSize(2560, 2560, 0, 0))
    }
}
