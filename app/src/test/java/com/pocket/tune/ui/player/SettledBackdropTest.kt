package com.pocket.tune.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettledBackdropTest {
    @Test fun edgeTapSkipsIntermediateSongInBothDirections() {
        for (direction in listOf(-1, 1)) {
            val backdrop = SettledBackdrop("current")
            backdrop.update("neighbor$direction", moving = true)
            assertEquals("current", backdrop.path)
            backdrop.update("edge$direction", moving = true)
            assertEquals("current", backdrop.path)
            backdrop.update("edge$direction", moving = false)
            assertEquals("edge$direction", backdrop.path)
        }
    }

    @Test fun rapidRetargetAndReverseOnlyPublishFinalSelection() {
        val backdrop = SettledBackdrop("a")
        for (path in listOf("b", "c", "d", "c", "b")) {
            backdrop.update(path, moving = true)
            assertEquals("a", backdrop.path)
        }
        backdrop.update("b", moving = false)
        assertEquals("b", backdrop.path)
    }

    @Test fun externalSelectionAndQueueRemovalUpdateWhenSettled() {
        val backdrop = SettledBackdrop("a")
        backdrop.update("external", moving = false)
        assertEquals("external", backdrop.path)
        backdrop.update(null, moving = false)
        assertNull(backdrop.path)
    }
}
