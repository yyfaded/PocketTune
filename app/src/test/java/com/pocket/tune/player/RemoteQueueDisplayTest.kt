package com.pocket.tune.player

import com.pocket.tune.ui.player.useDarkSpectrumInk
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class RemoteQueueDisplayTest {
    private val covers = (-4L..-1L).map { QueueCover(it, "Song $it", null) }

    @Test fun incompleteServiceWindowUsesTheSamePlanAsPrefetch() {
        val plan = listOf(-4L, -1L, -2L, -3L)
        val service = listOf(-4L, -1L)
        val result = orderedCovers(covers, PlayMode.SHUFFLE, service, plan)
        assertEquals(plan, result.map { it.songId })
        assertEquals(result, orderedCovers(covers, PlayMode.SHUFFLE, plan.take(3), plan))
        assertEquals(covers, orderedCovers(covers, PlayMode.SEQUENTIAL, service, plan))
        assertEquals(covers.reversed(), orderedCovers(covers, PlayMode.REVERSE, service, plan))
    }

    @Test fun stalePlanIsIgnoredAndLocalTracksArePreserved() {
        val service = covers.reversed().map { it.songId }
        val stale = listOf(-99L, -2L, -1L, -4L)
        assertEquals(covers.reversed(), orderedCovers(covers, PlayMode.SHUFFLE, service, stale))
        val duplicate = listOf(-3L, -3L, -2L, -1L)
        assertEquals(covers, orderedCovers(covers, PlayMode.SHUFFLE, duplicate, duplicate))
        val local = QueueCover(33L, "Local", null)
        assertEquals(covers.reversed() + local, orderedCovers(covers + local, PlayMode.SHUFFLE, emptyList(), service))
    }

    @Test fun localPlaybackAndItsDrawerCannotStaySequentialOnThreeOrMoreTracks() {
        for (size in 3..12) for (first in 0 until size) {
            repeat(20) {
                val shuffled = PlaybackQueue.shuffled(size, first)
                assertEquals(first, shuffled.first())
                assertEquals((0 until size).toList(), shuffled.sorted())
                assertTrue(shuffled.indices.any { shuffled[it] != (first + it) % size })
            }
        }
    }

    @Test fun shortShufflePreservesEveryTrackAndAvoidsIdentityOrder() {
        repeat(100) { seed ->
            val songs = listOf(1, 2, 3)
            val shuffled = shuffledNext(songs, Random(seed))
            assertNotEquals(songs, shuffled)
            assertEquals(songs, shuffled.sorted())
        }
        assertEquals(listOf(1), shuffledNext(listOf(1)))
    }

    @Test fun kugouMediaUrlsExpireIndependentlyOfLogin() {
        assertFalse(reusableKugouStream(0L, 1L))
        assertFalse(reusableKugouStream(100L, 99L))
        assertTrue(reusableKugouStream(100L, 600099L))
        assertFalse(reusableKugouStream(100L, 600100L))
    }

    @Test fun spectrumContrastDoesNotFlickerNearTheThreshold() {
        assertTrue(useDarkSpectrumInk(0.9f))
        assertFalse(useDarkSpectrumInk(0.1f))
        assertTrue(useDarkSpectrumInk(0.50f, previous = true))
        assertFalse(useDarkSpectrumInk(0.50f, previous = false))
    }
}
