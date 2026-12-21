package com.pocket.tune.auth

import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NeteasePlaylistPlaybackTest {
    @Test fun shortAndFullPagesRespectExplicitServerContinuation() {
        assertTrue(neteasePlaylistHasNextPage(JSONObject().put("more", true), 23))
        assertFalse(neteasePlaylistHasNextPage(JSONObject().put("more", false), 100))
        assertTrue(neteasePlaylistHasNextPage(JSONObject(), 100))
        assertFalse(neteasePlaylistHasNextPage(JSONObject(), 52))
    }

    @Test fun equalLengthTrackListsStillRecoverMissingIdsInOriginalOrder() = runBlocking {
        val playlist = JSONObject()
            .put("trackCount", 3)
            .put("trackIds", JSONArray().put(31).put(JSONObject().put("id", "32")).put("33"))
            .put("tracks", JSONArray().put(song(33)).put(song(31)).put(song(99)))
        val expectedBatches = mutableListOf<List<Long>>()
        val result = completeNeteasePlaylist(playlist) { ids ->
            expectedBatches += ids
            JSONArray().put(song(55)).put(song(32))
        }

        assertEquals(listOf(listOf(32L)), expectedBatches)
        assertEquals(listOf("31", "32", "33"), result.map { it.songId })
        assertEquals(listOf("track-31", "track-32", "track-33"), result.map { it.title })
    }

    @Test fun partialBatchRetriesOnlyMissingIdsAndKeepsKnownUnavailableSlots() = runBlocking {
        val ids = (1L..83L).toList()
        val apiCalls = mutableListOf<List<Long>>()
        val tallies = mutableMapOf<Long, Int>()
        val playlist = JSONObject().put("trackCount", ids.size)
            .put("trackIds", JSONArray(ids).put("0").put("invalid").put(JSONObject().put("id", 3)))
        val result = completeNeteasePlaylist(playlist) { batch ->
            apiCalls += batch
            val returned = batch.reversed().filter { id ->
                val attempt = (tallies[id] ?: 0) + 1
                tallies[id] = attempt
                id != 83L && (id % 4L != 0L || attempt == 2)
            }
            JSONArray(returned.map(::song))
        }

        assertEquals(listOf(40, 40, 3, 12, 9), apiCalls.map { it.size })
        assertEquals(ids.map(Long::toString), result.map { it.songId })
        assertEquals("track-80", result[79].title)
        assertEquals("暂未取得曲目信息", result[82].title)
        assertEquals(2, tallies[83L])
        assertEquals(1, tallies[81L])
    }

    @Test fun preservesEmbeddedSongsIfProviderSendsFewerIdsThanCount() = runBlocking {
        val playlist = JSONObject().put("trackCount", 3)
            .put("trackIds", JSONArray().put(3))
            .put("tracks", JSONArray().put(song(2)).put(song(1)).put(song(3)))
        val result = completeNeteasePlaylist(playlist) { error("All known IDs are already embedded") }

        assertEquals(listOf("3", "2", "1"), result.map { it.songId })
    }

    @Test fun transportFailureIsNotMistakenForAnEmptySuccessfulPlaylist() {
        val playlist = JSONObject().put("trackCount", 1).put("trackIds", JSONArray().put(99))
        assertThrows(IllegalStateException::class.java) {
            runBlocking {
                completeNeteasePlaylist(playlist) { error("request failed") }
            }
        }
    }

    @Test fun onlyFullStreamsForTheRequestedSongCanBePlayed() {
        val wrongSong = audio(88, "https://media.example.invalid/another.mp3")
        val preview = audio(7, "https://media.example.invalid/preview.mp3")
            .put("freeTrialInfo", JSONObject().put("start", 0).put("end", 30))
        val expected = "http://media.example.invalid/full.mp3?sig=cert%2bvalue"
        val full = audio(7, expected).put("freeTrialInfo", JSONObject.NULL)
        assertEquals(NeteaseStreamReply.TryOtherQuality, neteaseStreamReply(200, response(wrongSong, preview), 7))
        assertEquals(NeteaseStreamReply.Playable(expected), neteaseStreamReply(200, response(wrongSong, preview, full), 7))
    }

    @Test fun explicitRestrictionsAndInvalidUrlsCannotPlay() {
        val inaccurateUrl = "https://media.example.invalid/not-authorized.mp3"
        val denied = audio(4, inaccurateUrl).put("code", 403)
        assertTrue(neteaseStreamReply(200, response(denied), 4) is NeteaseStreamReply.Blocked)
        assertTrue(neteaseStreamReply(401, "", 4) is NeteaseStreamReply.Blocked)
        assertTrue(neteaseStreamReply(200, JSONObject().put("code", 451).toString(), 4) is NeteaseStreamReply.Blocked)
        val badUrls = arrayOf(audio(4, "file:///private/music.mp3"), audio(4, "http:///no-host"), audio(4, "null"))
        assertEquals(NeteaseStreamReply.TryOtherQuality, neteaseStreamReply(200, response(*badUrls), 4))
    }

    @Test fun expiringStreamCanOnlyBeReplacedWithAnotherUrlForTheSameTrack() {
        val old = "https://media.example.invalid/full.mp3?id=7&token=expired"
        val fresh = "https://media.example.invalid/full.mp3?id=7&token=fresh"
        assertEquals(NeteaseStreamReply.TryOtherQuality, neteaseStreamReply(200, response(audio(7, old)), 7, old))
        assertEquals(
            NeteaseStreamReply.Playable(fresh),
            neteaseStreamReply(200, response(audio(7, old), audio(8, fresh), audio(7, fresh)), 7, old)
        )
    }

    private fun song(id: Long) = JSONObject().put("id", id).put("name", "track-$id")
    private fun audio(id: Long, url: String) = JSONObject().put("id", id).put("code", 200).put("url", url)
    private fun response(vararg rows: JSONObject): String =
        JSONObject().put("code", 200).put("data", JSONArray(rows.toList())).toString()
}
