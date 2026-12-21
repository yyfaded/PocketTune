package com.pocket.tune

import com.pocket.tune.player.QueueCover
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioRailTransitionTest {
    private fun covers(vararg ids: Long): List<QueueCover> = ids.map { QueueCover(it, "song $it", null) }

    @Test fun previewCommitCanRotateQueueWithoutChangingTheVisiblePair() {
        val preview = RadioRailLayout(covers(-200L, -201L, -202L, -203L))
        val selectedSlot = 1
        val played = preview.at(selectedSlot)?.songId
        val committed = preview.reanchor(covers(-201L, -202L, -203L, -200L), selectedSlot, played)
        assertEquals(listOf(-200L, -201L, -202L), (0..2).map { committed.at(it)?.songId })
        assertEquals(played, committed.at(selectedSlot)?.songId)
        assertEquals(-202L, committed.at(selectedSlot + 1)?.songId)
    }

    @Test fun queueAppendKeepsCenterEvenAfterSeveralWrapsInEitherDirection() {
        val old = RadioRailLayout(covers(-2L, -3L, -4L))
        for (center in listOf(-38, 22)) {
            val id = old.at(center)?.songId
            val updated = old.reanchor(covers(-2L, -3L, -4L, -5L, -6L), center, id)
            assertEquals(id, updated.at(center)?.songId)
        }
    }

    @Test fun capsuleNextAndPreviousUseAdjacencyInTheLiveVisualFrame() {
        val frame = RadioRailLayout(covers(-102L, -103L, -104L, -101L), origin = -4)
        val center = -5
        assertEquals(-101L, frame.at(center)?.songId)
        val next = frame.selection(frame.indexOf(-102L), center, center.toFloat())
        val previous = frame.selection(frame.indexOf(-104L), center, center.toFloat())
        assertEquals(center + 1, next.slot)
        assertEquals(center - 1, previous.slot)
        assertTrue(next.adjacent && previous.adjacent)
        assertFalse(frame.selection(frame.indexOf(-103L), center, center.toFloat()).adjacent)
    }

    @Test fun fastRepeatedTapsUseVisibleArtworkNotAlreadyReservedDestination() {
        val firstCenter = 156f
        val step = 150f
        assertEquals(1, radioCoverTapSlot(0f, 306f, firstCenter, step))
        assertEquals(1, radioCoverTapSlot(.35f, 306f, firstCenter, step))
        assertEquals(2, radioCoverTapSlot(.72f, 306f, firstCenter, step))
        assertEquals(1, radioCoverTapSlot(.72f, 232f, firstCenter, step))
        assertEquals(0, radioCoverTapSlot(-.72f, 306f, firstCenter, step))
    }

    @Test fun shortRadioRepeatAndNegativeCloudIdsStaySelectable() {
        val A = RadioRailLayout(covers(-9L), origin = -2)
        for (slot in -12..12) assertEquals(-9L, A.at(slot)?.songId)
        val B = RadioRailLayout(covers(-9L, -10L), origin = -2)
        assertEquals(-10L, B.at(-7)?.songId)
        assertEquals(-9L, B.at(-6)?.songId)
        assertEquals(null, RadioRailLayout(emptyList()).at(2))
    }
}
