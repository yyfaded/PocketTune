package com.pocket.tune.island

import com.pocket.tune.player.PlayerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicIslandLocalTrackTest {
    private val queued = PlayerState(
        hasQueue = true, songId = 1L, title = "Song", positionMs = 1_000L,
        durationMs = 20_000L, isPlaybackSessionConnected = true
    )

    @Test
    fun emptyQueueAndDisconnectedSessionDoNotCreateAnIslandTrack() {
        assertNull(IslandTrack.local(PlayerState(), "com.pocket.tune", 100L))
        assertNull(IslandTrack.local(queued.copy(hasQueue = false), "com.pocket.tune", 100L))
        assertNull(IslandTrack.local(queued.copy(songId = null), "com.pocket.tune", 100L))
        assertNull(IslandTrack.local(queued.copy(songId = -1L), "com.pocket.tune", 100L))
        assertNull(IslandTrack.local(queued.copy(isPlaybackSessionConnected = false), "com.pocket.tune", 100L))
    }

    @Test
    fun pausingKeepsTheSameSongAndFreezesItsProgress() {
        val track = requireNotNull(
            IslandTrack.local(queued.copy(isPlaying = true, isActuallyPlaying = true), "com.pocket.tune", 100L)
        )
        val paused = requireNotNull(IslandTrack.local(queued, "com.pocket.tune", 200L))
        assertTrue(track.playing)
        assertEquals(1_100L, track.position(200L))
        assertEquals(track.key, paused.key)
        assertFalse(paused.playing)
        assertEquals(1_000L, paused.position(10_200L))
    }

    @Test
    fun aBufferingSongKeepsThePauseButtonAndDoesNotAdvanceProgress() {
        val buffering = requireNotNull(
            IslandTrack.local(queued.copy(isPlaying = true, isActuallyPlaying = false), "com.pocket.tune", 100L)
        )
        assertTrue(buffering.playing)
        assertEquals(1_000L, buffering.position(10_100L))
    }
}
