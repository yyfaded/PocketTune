package com.pocket.tune.auth

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** Fixtures only. No real accounts, file playback, or network requests. */
class QishuiLibraryTest {
    private val owner = MusicAccount(MusicPlatform.QISHUI, "owner", "A", "", token = "fixture", loginTimeMs = 101L)
    private val other = owner.copy(userId = "other")
    private val oldUrl = "https://a.qishui.com/old"
    private val newUrl = "https://a.qishui.com/new"

    private fun row(id: String, name: String = id) = JSONObject().put("id", id).put("title", name)
    private fun page(vararg rows: JSONObject) = JSONObject().put("media_list", JSONArray(rows.toList()))
    private suspend fun QishuiDataService.songs(account: MusicAccount = owner) =
        fetchPlaylistSongs("set", account, account.userId, false)

    @Test fun collatesAllArraysPreservesOrderAndOpaqueCursors() = runBlocking {
        val cursors = mutableListOf<String>()
        val service = QishuiDataService { path, body, account ->
            assertEquals(owner.key, account.key)
            assertEquals("/playlist/detail/", path)
            val cursor = body.getString("cursor")
            cursors.add(cursor)
            when (cursor) {
                "0" -> JSONObject("""{
                  "media_entities":[{"entity":{"media":{"track_entity":{"base_info":{"id":"1","name":"First","duration_ms":8000}}}}}],
                  "media_list":[{"track_id":"2","title":"Second","id":"playlist-entry"}],
                  "page_info":{"has_more":1,"next_cursor":"0097199254740993123"}
                }""")
                "0097199254740993123" -> JSONObject("""{
                   "playlist_detail":{"tracks":[{"track_wrapper":{"track":{"id":"3","title":"Third"}}},
                   {"id":"1","title":"First","artists":[{"name":"Artist"}]}],
                   "pagination":{"next_cursor":"last=="}}}""")
                "last==" -> JSONObject("""{"items":[{"track":{"id":"4","title":"Fourth"}}],"has_more":"0"}""")
                else -> error("unexpected cursor")
            }
        }
        val songs = service.songs().getOrThrow()
        assertEquals(listOf("0", "0097199254740993123", "last=="), cursors)
        assertEquals(listOf("1","2","3","4"), songs.map { it.songId })
        assertEquals(8000L, songs[0].durationMs)
        assertEquals("Artist", songs[0].artist)
        assertTrue(songs.all { it.accountKey == owner.key && it.extra["qishui_library"] == "1" })
    }

    @Test fun batchesMissingMetadataMatchesByIdAndNeverByPosition() = runBlocking {
        val sizes = mutableListOf<Int>()
        val service = QishuiDataService { path, body, _ ->
            if (path == "/playlist/detail/") {
                JSONObject().put("track_ids", JSONArray((1..74).toList()))
            } else {
                assertEquals("/media/mget/", path)
                val items = body.getJSONArray("media_list")
                sizes.add(items.length())
                val results = JSONArray().put(row("other"))
                for (index in items.length() - 1 downTo 0) results.put(row(items.getJSONObject(index).getString("id")))
                JSONObject().put("media_entities", results)
            }
        }
        assertEquals((1..74).map { it.toString() }, service.songs().getOrThrow().map { it.songId })
        assertEquals(listOf(30, 30, 14), sizes)
    }

    @Test fun partialResponseCannotClearOldRowsOrReadOtherAccounts() = runBlocking {
        val service = QishuiDataService { _, body, _ ->
            if (body.getString("cursor") == "next") error("transport error")
            page(row("1", "updated")).put("has_more", true).put("next_cursor", "next")
        }
        val error = service.songs().exceptionOrNull() as QishuiPartialSongs
        val stale = RemoteSong(MusicPlatform.QISHUI, "1", "stale", "", accountKey = owner.key)
        val recovered = error.withCache(listOf(stale, stale.copy(songId = "2"), stale.copy(songId = "3", accountKey = other.key)))
        assertEquals(listOf("1", "2"), recovered.map { it.songId })
        assertEquals("updated", recovered.first().title)
    }

    @Test fun partialCategoriesKeepOnlyFailedOwnersPreviousCategory() = runBlocking {
        val service = QishuiDataService { path, _, _ ->
            if (path == "/me/playlist/") JSONObject("""{"playlists":[{"playlist_entity":{"playlist_id":"new","name":"My list"}}]}""")
            else error("offline")
        }
        val error = service.fetchUserPlaylists(owner).exceptionOrNull() as QishuiPartialLibrary
        val stale = RemotePlaylist(MusicPlatform.QISHUI, "saved", name = "Saved", type = 1, accountKey = owner.key)
        val recovered = error.withCache(listOf(stale, stale.copy(playlistId = "removed", type = 0),
            stale.copy(playlistId = "not-mine", accountKey = other.key)))
        assertEquals(listOf("new", "saved"), recovered.map { it.playlistId })
    }

    @Test fun malformedPayloadAndNonAdvancingCursorAreNotSuccessfulEmptyLists() = runBlocking {
        for (bad in listOf(JSONObject(), page(row("x")).put("has_more", 1),
            page(row("x")).put("has_more", true).put("cursor", "0"))) {
            var requests = 0
            val service = QishuiDataService { _, _, _ -> requests++; bad }
            assertTrue(service.songs().exceptionOrNull() is QishuiPartialSongs)
            assertEquals(1, requests)
        }
        assertTrue(QishuiDataService { _, _, _ -> page() }.songs().getOrThrow().isEmpty())
    }

    @Test fun cancellationIsNotConvertedToACompletedPage() {
        assertThrows(CancellationException::class.java) {
            runBlocking {
                QishuiDataService { _, _, _ -> throw CancellationException("cancelled") }.songs()
            }
        }
    }

    @Test fun declaredMediaWinsAndVideoDoesNotAliasItsBackingTrack() = runBlocking {
        val ambiguous = JSONObject().put("id", "item").put("track_entity", row("backing"))
            .put("ugc_video_entity", row("88"))
        assertEquals("ugc_video:88", qishuiMedia(ambiguous)?.key)
        assertEquals("backing", qishuiMedia(JSONObject(ambiguous.toString()).put("media_type", "track"))?.key)
        assertEquals("88", qishuiMedia(JSONObject().put("id", "entry").put("media_id", "88"))?.id)
        val service = QishuiDataService { path, body, _ ->
            if (path == "/playlist/detail/") page(row("88"), ambiguous)
            else {
                val request = body.getJSONArray("media_list").getJSONObject(0)
                assertEquals("88", request.getString("id"))
                assertEquals("ugc_video", request.getString("type"))
                page(row("88").put("audio_url", oldUrl), JSONObject().put("ugc_video_entity", row("88").put("audio_url", newUrl)))
            }
        }
        val songs = service.songs().getOrThrow()
        assertEquals(listOf("88", "ugc_video:88"), songs.map { it.songId })
        assertEquals(newUrl, service.fetchSongAudioUrl(songs.last(), owner).getOrThrow())
    }

    @Test fun sameRecordingDoesNotLeakAcrossAccountsOrLoginSessions() = runBlocking {
        val service = QishuiDataService { path, _, account ->
            val url = when {
                path == "/media/mget/" -> "https://a.qishui.com/renewed"
                account.key == owner.key -> oldUrl
                else -> newUrl
            }
            page(row("same").put("audio_url", url))
        }
        val a = service.songs(owner).getOrThrow().single()
        val b = service.songs(other).getOrThrow().single()
        assertNull(a.audioUrl)
        assertEquals(oldUrl, service.fetchSongAudioUrl(a, owner).getOrThrow())
        assertEquals(newUrl, service.fetchSongAudioUrl(b, other).getOrThrow())
        assertTrue(service.fetchSongAudioUrl(a, other).isFailure)
        assertEquals("https://a.qishui.com/renewed", service.fetchSongAudioUrl(a, owner.copy(loginTimeMs = 102L)).getOrThrow())
    }

    @Test fun expiredPlaybackUsesOnlyFreshFullUrlForSameRecording() = runBlocking {
        var refreshes = 0
        val service = QishuiDataService { path, _, _ ->
            if (path == "/playlist/detail/") page(row("song").put("audio_url", oldUrl))
            else {
                refreshes++
                val variants = JSONArray()
                    .put(JSONObject().put("main_url", oldUrl).put("backup_url", newUrl).put("bitrate", 320000))
                    .put(JSONObject().put("main_url", "https://a.qishui.com/preview").put("is_preview", 1).put("bitrate", 600000))
                val full = JSONObject().put("video_model", JSONObject().put("video_list", variants).toString())
                page(row("wrong").put("audio_url", "https://a.qishui.com/wrong"),
                    row("song").put("player_info", JSONObject().put("full", full)))
            }
        }
        val song = service.songs().getOrThrow().single()
        assertEquals(oldUrl, service.fetchSongAudioUrl(song, owner).getOrThrow())
        assertEquals(newUrl, service.fetchSongAudioUrl(song.copy(audioUrl = oldUrl), owner, failedStream = oldUrl).getOrThrow())
        assertEquals(newUrl, service.fetchSongAudioUrl(song, owner).getOrThrow())
        assertEquals(1, refreshes)
    }

    @Test fun unavailablePreviewOnlyWrongRecordingAndUntrustedUrlsAreRejected() = runBlocking {
        for (row in listOf(
            row("song").put("audio_url", oldUrl).put("can_play", false),
            row("song").put("audio_url", oldUrl).put("is_preview", 1),
            row("song").put("player_info", JSONObject().put("preview", JSONObject().put("audio_url", oldUrl))),
            row("wrong").put("audio_url", newUrl),
            row("song").put("audio_url", "https://qishui.com.invalid/stream")
        )) {
            val service = QishuiDataService { path, _, _ ->
                if (path == "/playlist/detail/") page(row("song")) else page(row)
            }
            val song = service.songs().getOrThrow().single()
            val failure = service.fetchSongAudioUrl(song, owner).exceptionOrNull()
            assertTrue(failure is AudioSourceException && failure.stopFallback)
        }
    }

    @Test fun positiveAndNegativeCacheEntriesAreShortLived() {
        var clock = 1L
        val cache = QishuiLibraryAudioCache { clock }
        cache.record(owner, mapOf("a" to QishuiLibraryAudio(listOf(oldUrl)), "b" to QishuiLibraryAudio(unavailable = true)))
        assertNotNull(cache.read(owner, "a", false))
        assertNull(cache.read(other, "a", false))
        clock += 31_000L
        assertNull(cache.read(owner, "b", false))
        assertNotNull(cache.read(owner, "a", false))
        clock += 150_000L
        assertNull(cache.read(owner, "a", false))
    }
}
