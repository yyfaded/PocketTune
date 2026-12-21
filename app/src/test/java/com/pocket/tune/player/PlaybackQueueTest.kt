package com.pocket.tune.player

import org.junit.Assert.*
import org.junit.Test

class PlaybackQueueTest {
    @Test fun emptyAndSingleTrackAreStable() {
        assertArrayEquals(intArrayOf(), PlaybackQueue.nextCycle(0, 0))
        assertArrayEquals(intArrayOf(0), PlaybackQueue.nextCycle(1, 0))
    }
    @Test fun eachCycleContainsEveryTrackExactlyOnce() {
        for (size in 2..40) {
            var previous = 0
            repeat(60) {
                val cycle = PlaybackQueue.nextCycle(size, previous)
                assertEquals(size, cycle.size)
                assertEquals((0 until size).toSet(), cycle.toSet())
                assertNotEquals(previous, cycle.first())
                previous = cycle.last()
            }
        }
    }
    @Test fun selectedSongStartsInitialShuffle() {
        for (index in 0 until 8) {
            val order = PlaybackQueue.shuffled(8, index)
            assertEquals(index, order.first())
            assertEquals((0 until 8).toSet(), order.toSet())
        }
    }
    @Test fun largeShuffleIsACompletePermutationWithoutRepeats() {
        val size = 50_000
        val first = 12_345
        val initial = PlaybackQueue.shuffled(size, first)
        assertEquals(first, initial.first())
        assertEquals(size, initial.toSet().size)
        assertEquals(0, initial.minOrNull())
        assertEquals(size - 1, initial.maxOrNull())

        val next = PlaybackQueue.nextCycle(size, initial.last())
        assertEquals(size, next.toSet().size)
        assertNotEquals(initial.last(), next.first())
    }
    @Test fun orderedModesHavePredictableOrder() {
        assertArrayEquals(intArrayOf(0, 1, 2, 3), PlaybackQueue.buildOrder(4, PlayMode.SEQUENTIAL, 2))
        // 单曲循环：排列与顺序一致（同一首播完原地重播；手动切歌沿队列走）
        assertArrayEquals(intArrayOf(0, 1, 2, 3), PlaybackQueue.buildOrder(4, PlayMode.REPEAT_ONE, 2))
        assertTrue(PlaybackQueue.isLastOfCycle(intArrayOf(2, 0, 1), 1))
        assertFalse(PlaybackQueue.isLastOfCycle(intArrayOf(), 1))
    }
}
