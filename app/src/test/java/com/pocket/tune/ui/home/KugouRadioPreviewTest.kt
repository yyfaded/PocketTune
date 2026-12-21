package com.pocket.tune.ui.home

import com.pocket.tune.auth.MusicAccount
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.RemoteSong
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import com.pocket.tune.player.PlayerUiState
import org.junit.Test

class KugouRadioPreviewTest {
    private val red = RadioMode.RED_HEART
    private fun session(user: String = "one", flavor: String = "concept") = MusicAccount(
        MusicPlatform.KUGOU, user, user, "", token = "fixture-token",
        extra = mapOf("kugou_app_flavor" to flavor), loginTimeMs = 100
    )

    private fun track(id: String, art: String? = "https://example.invalid/$id") =
        RemoteSong(MusicPlatform.KUGOU, id, "Song $id", "Artist", coverUrl = art)

    @Test fun foreignQueueAllowsPreviewButLocalAndCurrentQueueKeepTheirControls() {
        assertTrue(canShowRadioPreview(PlayerUiState(), false))
        val qq = PlayerUiState(hasQueue = true, songId = -88L, isPlaying = true)
        assertTrue(canShowRadioPreview(qq, false))
        assertFalse(canShowRadioPreview(qq, true))
        assertFalse(canShowRadioPreview(qq.copy(songId = 31L), false))
        assertFalse(canShowRadioPreview(qq.copy(queuePlaylistId = 12L), false))
    }

    @Test fun cardResetsAfterSwitchAndAfterTaskRecreationWithLivePlayer() = runBlocking {
        val kg = session()
        val previews = KugouRadioPreviews(this, { _, mode ->
            assertEquals(red, mode)
            listOf(track("default"))
        }, {})
        previews.beginVisit(kg)
        previews.awaitLaunchArtwork()
        assertEquals(red, previews.cardMode(kg.key))
        previews.accept(kg, RadioMode.SLEEP, listOf(track("sleep")))
        assertEquals(RadioMode.SLEEP, previews.cardMode(kg.key))
        val first = previews.visit
        previews.beginVisit(null)
        previews.beginVisit(kg)
        assertNotEquals(first, previews.visit)
        assertEquals(red, previews.cardMode(kg.key))
        previews.awaitLaunchArtwork()
        previews.accept(kg, RadioMode.FOCUS, listOf(track("focus")))
        assertEquals(RadioMode.FOCUS, previews.cardMode(kg.key))
        previews.beginVisit(kg)
        assertEquals(red, previews.cardMode(kg.key))
        previews.awaitLaunchArtwork()
        assertEquals("default", previews.visible(kg.key, red)?.songs?.first()?.songId)
    }

    @Test fun coldStartHomeRouting() {
        assertEquals(0, MusicPlatform.QQ_MUSIC.homePageFor(0))
        assertEquals(0, MusicPlatform.KUGOU.homePageFor(0))
        assertEquals(0, null.homePageFor(0))
        for (provider in listOf(MusicPlatform.NETEASE, MusicPlatform.QISHUI)) {
            assertFalse(provider.hasHomeRecommendations)
            assertEquals(1, provider.homePageFor(0))
            assertEquals(1, provider.homePageFor(1))
            assertEquals(2, provider.homePageFor(2))
        }
    }

    @Test fun coldStartPublishesTwoCoversWithoutPlaybackAndSharesOneBatch() = runBlocking {
        val account = session()
        val gate = CompletableDeferred<Unit>()
        val warmed = mutableListOf<String>()
        var count = 0
        val previews = KugouRadioPreviews(this, { _, mode ->
            assertEquals(red, mode)
            count++
            gate.await()
            listOf(track("no-cover", null), track("a"), track("b"), track("b"), track("c"))
        }, { warmed.add(it) })
        previews.activate(account, red)
        previews.activate(account, red)
        gate.complete(Unit)
        val preview = requireNotNull(previews.pending(account, red))
        yield()
        assertEquals(1, count)
        assertEquals(listOf("a","b","no-cover","c"), preview.songs.map { it.songId })
        assertEquals(listOf(track("a").coverUrl, track("b").coverUrl), warmed)
        val ui = preview.cardState(null)
        assertEquals("Song a", ui.title)
        assertEquals(4, ui.queueCovers.size)
        assertFalse(ui.isPlaying)
        val next = preview.cardState(ui.queueCovers[1].songId)
        assertEquals("Song b", next.title)
        assertFalse(next.isPlaying)
        assertEquals(next.songId, preview.songs[1].transientId())
        assertSame(preview, previews.visible(account.key, red))
    }

    @Test fun firstPlaybackReusesArtworkAndSceneChangesKeepOfflineDefault() = runBlocking {
        val account = session()
        val saved = mutableListOf<RadioMode>()
        val warmed = mutableListOf<String>()
        val previews = KugouRadioPreviews(this, { _, _ -> listOf(track("a")) },
            { warmed += it }, save = { _, batch -> saved += batch.mode })
        previews.beginVisit(account)
        val shown = requireNotNull(previews.pending(account, red))
        previews.awaitLaunchArtwork()
        previews.accept(account, red, shown.songs)
        yield()
        assertSame(shown, previews.visible(account.key, red))
        assertEquals(1, warmed.size)
        previews.accept(account, RadioMode.NICHE, listOf(track("b")))
        yield()
        assertEquals(RadioMode.NICHE, previews.cardMode(account.key))
        assertEquals(listOf(red), saved)
    }

    @Test fun switchingFromQqOnlyRequestsKugouAndBothFlavorsShareAnIdentity() = runBlocking {
        val kg = session()
        val qq = kg.copy(platform = MusicPlatform.QQ_MUSIC)
        val music = session(flavor = "music")
        assertEquals(kg.key, music.key)
        var calls = 0
        val previews = KugouRadioPreviews(this, { _, _ -> calls++; listOf(track("a")) }, {})
        previews.activate(qq, red)
        assertNull(previews.visible(qq.key, red))
        assertNull(previews.pending(qq, red))
        previews.activate(kg, red)
        val original = requireNotNull(previews.pending(kg, red))
        assertEquals(1, calls)
        previews.activate(qq, red)
        assertNull(previews.visible(kg.key, red))
        previews.activate(music, red)
        assertSame(original, previews.visible(music.key, red))
        assertNull(previews.visible(music.key, RadioMode.SLEEP))
        assertNull(previews.visible(qq.key, red))
    }

    @Test fun lateFetchLogoutAndForeignSongsCannotCrossAccounts() = runBlocking {
        val a = session("one")
        val b = session("two")
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val previews = KugouRadioPreviews(this, { session, _ ->
            if (session.key == a.key) { started.complete(Unit); gate.await() }
            listOf(track(session.userId), track("foreign").copy(accountKey = a.key),
                track("qq").copy(platform = MusicPlatform.QQ_MUSIC))
        }, {})
        previews.activate(a, red)
        started.await()
        previews.activate(b, red)
        gate.complete(Unit)
        val preview = requireNotNull(previews.pending(b, red))
        assertEquals(listOf("two"), preview.songs.map { it.songId })
        assertEquals(b.key, preview.songs.single().accountKey)
        assertNull(previews.visible(a.key, red))
        previews.forget(b.key)
        assertNull(previews.visible(b.key, red))
        assertNull(previews.pending(b, red))
    }

    @Test fun cachedCoversAppearWhileOfflineAndNeverContainStreamOrCredentials() = runBlocking {
        val account = session()
        val secret = track("cached").copy(audioUrl = "private-stream", extra = mapOf("auth" to "secret"))
        val json = encodeRadioPreview(account.loginTimeMs, KugouRadioPreview(account.key, red, listOf(secret)))
        assertFalse(json.contains("private-stream"))
        assertFalse(json.contains("secret"))
        assertFalse(json.contains(account.token))
        assertTrue(decodeRadioPreview(session("different"), red, json).isEmpty())
        assertTrue(decodeRadioPreview(account, RadioMode.TRIP, json).isEmpty())
        assertTrue(decodeRadioPreview(account.copy(loginTimeMs = 101), red, json).isEmpty())
        assertTrue(decodeRadioPreview(account, red, "{broken").isEmpty())
        val previews = KugouRadioPreviews(this, { _, _ -> throw java.io.IOException("offline") }, {},
            restore = { user, mode -> decodeRadioPreview(user, mode, json) })
        previews.activate(account, red)
        val result = requireNotNull(previews.pending(account, red))
        assertEquals("Song cached", result.cardState(null).title)
        assertEquals(account.key, result.songs.single().accountKey)
    }
}
