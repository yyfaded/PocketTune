package com.pocket.tune.ui.home

import com.pocket.tune.player.PlayerState
import com.pocket.tune.player.QueueCover
import org.junit.Assert.*
import org.junit.Test

class RadioTailGateTest {
    private fun frame(id: Long, playing: Boolean, vararg ids: Long) = PlayerState(
        songId = id,
        isPlaying = true,
        isActuallyPlaying = playing,
        queueCovers = ids.map { QueueCover(it, it.toString(), null) }
    )

    @Test fun bufferingPauseAndQueueUpdatesDoNotRestartTheSameRefill() {
        val gate = RadioTailGate(setOf(1L, 2L, 3L))
        assertFalse(gate.take(frame(99, true, 99)))
        assertFalse(gate.take(frame(1, false, 1, 2, 3)))
        var attempts = 0
        repeat(1200) { tick ->
            val state = frame(1, tick % 3 != 0, 1, 2, 3)
            if (gate.take(state.copy(positionMs = tick * 50L))) attempts++
        }
        assertEquals(1, attempts)
        assertFalse(gate.take(frame(1, true, 1, 2, 3, 4)))
        assertFalse(gate.take(frame(1, true, 1, 2)))
        assertTrue(gate.take(frame(2, true, 1, 2, 3)))
    }

    @Test fun waitsForRealQueueTailAndContinuesBeyondTheOriginalPreview() {
        val gate = RadioTailGate(setOf(1L, 2L, 3L, 4L))
        assertFalse(gate.take(frame(1, true, 1, 2, 3, 4)))
        assertFalse(gate.take(frame(2, true)))
        assertTrue(gate.take(frame(2, true, 1, 2, 3, 4)))
        assertFalse(gate.take(frame(3, true, 1, 2, 3, 4, 5, 6)))
        assertTrue(gate.take(frame(5, true, 1, 2, 3, 4, 5, 6)))
        assertFalse(gate.take(frame(5, true, 4, 5, 6)))
    }
}
