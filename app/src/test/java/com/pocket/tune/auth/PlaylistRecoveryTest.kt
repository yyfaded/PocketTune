package com.pocket.tune.auth

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PlaylistRecoveryTest {
    @Test fun legacySongIdIsOnlyReusedWhenItIsARecordingHash() {
        val song = RemoteSong(MusicPlatform.KUGOU, "123456789", "Title", "Artist")
        assertNull(KugouSongParser.cachedHash(song))
        val hash = "ab".repeat(16)
        assertEquals(hash, KugouSongParser.cachedHash(song.copy(songId = hash, hash = "null")))
        assertEquals("current", KugouSongParser.cachedHash(song.copy(songId = hash, hash = " current ")))
    }

    @Test fun missingAddressIsNotProofOfLogout() {
        val root = JSONObject().put("status", 2).put("error_code", 321)
        val error = kugouPlaybackFailure(root)
        assertFalse(error.suggestsKugouRelogin)
        assertFalse(error.accountActionRequired)
        assertTrue(error.message.orEmpty().contains("321"))
        assertFalse(error.message.orEmpty().contains("登录"))
        assertFalse(kugouPlaybackFailure(null, 503).suggestsKugouRelogin)
        assertTrue(kugouPlaybackFailure(null, 401).suggestsKugouRelogin)
        assertTrue(kugouPlaybackFailure(JSONObject().put("data", JSONObject().put("msg", "登录状态已失效"))).suggestsKugouRelogin)
    }

    @Test fun stopOnExplicitVerificationOrInsufficientRights() {
        val verification = JSONObject().put("data", JSONObject().put("errcode", 20028).put("msg", "请重新登录"))
        val blocked = kugouPlaybackFailure(verification)
        assertTrue(blocked.stopFallback)
        assertTrue(blocked.accountActionRequired)
        assertFalse(blocked.suggestsKugouRelogin)
        val rights = kugouPlaybackFailure(JSONObject().put("status", 2).put("msg", "没有权限"))
        assertFalse(rights.suggestsKugouRelogin)
        assertFalse(rights.accountActionRequired)
        assertTrue(rights.stopFallback)
        assertTrue(kugouPlaybackFailure(null, 403).stopFallback)
    }

    @Test fun bothSourcesKeepNestedRecordingAndAlbumIds() {
        val row = JSONObject().put("name", "演唱者 - 歌名").put("hash", "0")
            .put("mixsongid", "null").put("album_id", 0).put("audio_id", 123)
            .put("audio_info", JSONObject().put("hash", "AbCd").put("album_audio_id", 789))
            .put("album_info", JSONObject().put("album_id", "567"))
        val relay = KugouRelayClient.parseRelayTrack(row)!!
        val direct = KugouSongParser.rows(JSONArray().put(row)).single()
        assertEquals("AbCd", relay.hash)
        assertEquals("ABCD", direct.hash)
        assertEquals("789", relay.albumAudioId)
        assertEquals(789L, direct.albumAudioId)
        assertEquals("567", relay.albumId)
        assertEquals("567", direct.extra["albumId"])
    }

    @Test fun metadataLookupRequiresExactHashAndPositiveAudioId() {
        val rows = JSONArray()
            .put(JSONObject().put("hash", "different").put("album_audio_id", 451))
            .put(JSONObject().put("hash", "wanted").put("album_audio_id", 0))
            .put(JSONObject().put("hash", "WANTED").put("album_audio_id", 127))
        val json = JSONObject().put("data", rows)
        assertEquals(127L, KugouRelayClient.matchingAudioId(json, "wanted"))
        assertNull(KugouRelayClient.matchingAudioId(json, "missing"))
        assertNull(KugouRelayClient.matchingAudioId(json.put("status", 0), "wanted"))
    }

    @Test fun freshBackupMayBeOutsideTheUrlArray() {
        val data = JSONObject().put("url", JSONArray().put("https://test.invalid/expired").put("null"))
        val root = JSONObject().put("data", data).put("backup_url", "https://test.invalid/fresh")
        assertEquals("https://test.invalid/fresh", kugouStreamUrl(root, "https://test.invalid/expired"))
        assertNull(kugouStreamUrl(JSONObject().put("play_url", "null")))
    }

    @Test fun oldSessionsAreRevalidatedWithoutRefreshingOnEverySong() {
        val start = 90000000L
        assertFalse(KugouRelayClient.isFresh(0, start))
        assertTrue(KugouRelayClient.isFresh(start, start + 60000))
        assertFalse(KugouRelayClient.isFresh(start, start + 43200000))
        assertFalse(KugouRelayClient.isFresh(start, start - 1))
    }

    @Test fun loginExpiryIsDistinctFromEmptyListsAndVerification() {
        val relay = KugouRelayClient
        assertTrue(relay.loginExpired(JSONObject().put("code", 401)))
        assertTrue(relay.loginExpired(JSONObject().put("data", JSONObject().put("message", "登录已过期"))))
        assertTrue(relay.loginExpired(JSONObject().put("msg", "Session expired")))
        assertFalse(relay.loginExpired(JSONObject().put("error_code", 20028).put("msg", "请重新登录")))
        assertFalse(relay.loginExpired(JSONObject().put("status", 2).put("error", "没有权限")))
        assertFalse(relay.loginExpired(JSONObject().put("songs", JSONArray())))
    }

    @Test fun playlistPageAcceptsWrappedAndUnwrappedSongsAndRejectsBadIdentifiers() {
        val songs = JSONArray()
            .put(JSONObject().put("hash", "null").put("FileHash", "recording")
                .put("mixsongid", "bad").put("album_audio_id", "789"))
            .put(JSONObject().put("hash", "null"))
            .put(JSONObject().put("hash", "second").put("mixsongid", 0))
        val page = JSONObject().put("songs", songs)
        val result = KugouRelayClient.parsePlaylistPage(page)!!
        assertEquals(result, KugouRelayClient.parsePlaylistPage(JSONObject().put("data", page)))
        assertEquals(listOf("recording", "second"), result.first.map { it.hash })
        assertEquals(listOf("789", ""), result.first.map { it.albumAudioId })
        assertFalse(result.second)
        assertNull(KugouRelayClient.parsePlaylistPage(JSONObject()))
        assertNull(KugouRelayClient.parsePlaylistPage(page.put("status", 0)))
    }

    @Test fun retrySelectsAnotherAddressForTheSameSong() {
        val expired = "https://example.com/old"
        val fresh = "https://example.com/new"
        val urls = JSONArray().put(expired).put(fresh)
        val result = JSONObject().put("data", JSONObject().put("url", urls))
        assertEquals(expired, KugouRelayClient.extractUrlFromJson(result))
        assertEquals(fresh, KugouRelayClient.extractUrlFromJson(result, expired))
        assertNull(KugouRelayClient.extractUrlFromJson(JSONObject().put("url", expired), expired))
    }

    @Test fun fullPageRequiresContinuation() {
        val rows = JSONArray()
        repeat(200) { rows.put(JSONObject().put("hash", "track-$it")) }
        assertTrue(KugouRelayClient.parsePlaylistPage(JSONObject().put("songs", rows))!!.second)
    }

    @Test fun qqPlaylistPrefersGlobalIdAndIgnoresUnrelatedCards() {
        val service = QQMusicDataService()
        val misc = JSONObject().put("dirid", "99321").put("disstid", "9876543210")
        val card = JSONObject().put("id", "22334").put("style", 1).put("miscellany", misc)
        assertEquals(9876543210L, service.recommendedPlaylistId(card))
        misc.put("disstid", "0").put("dirid", "0")
        assertEquals(22334L, service.recommendedPlaylistId(card))
        assertEquals(67890L, service.recommendedPlaylistId(card.put("jump_id", "67890")))
        assertNull(service.recommendedPlaylistId(card.put("style", 243)))
        assertNull(service.recommendedPlaylistId(JSONObject().put("style", 1).put("id", "201")))
    }
}
