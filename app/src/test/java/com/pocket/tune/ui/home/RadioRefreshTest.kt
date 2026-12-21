package com.pocket.tune.ui.home

import com.pocket.tune.auth.KugouRadioFeed
import com.pocket.tune.auth.MusicAccount
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.RadioCursor
import com.pocket.tune.auth.RadioPage
import com.pocket.tune.auth.RemoteSong
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class RadioRefreshTest {
    private val red = RadioMode.RED_HEART
    private val hot = RadioMode.HOT
    private val kg = MusicAccount(MusicPlatform.KUGOU, "1", "User", "", token = "fixture", loginTimeMs = 1L)
    private fun track(id: String) = RemoteSong(
        MusicPlatform.KUGOU, id, "Song $id", "Artist", hash = "hash$id", coverUrl = "https://example.invalid/$id"
    )

    @Test fun repeatedPanelPicksAlwaysFetchButPressingPlayUsesTheShownMix() = runBlocking {
        val calls = mutableListOf<RadioMode>()
        val previews = KugouRadioPreviews(this, { _, mode ->
            calls += mode
            listOf(track("mix" + calls.size))
        }, {})
        previews.activate(kg, red)
        val cold = requireNotNull(previews.pending(kg, red))
        assertSame(cold, previews.pending(kg, red))
        var playing = cold.cardState(null).songId
        for (mode in listOf(red, hot, hot, red, red)) {
            val next = previews.refresh(kg, mode, playing)
            assertEquals("mix" + calls.size, next.single().songId)
            assertNotEquals(playing, next.single().transientId())
            previews.accept(kg, mode, next)
            yield()
            playing = requireNotNull(previews.visible(kg.key, mode)).cardState(null).songId
        }
        assertEquals(listOf(red, red, hot, hot, red, red), calls)
    }

    @Test fun failedRefreshOrOnlyCurrentRecordingDoesNotReplaceTheOldStation() = runBlocking {
        val previews = KugouRadioPreviews(this, { _, mode ->
            if (mode == hot) throw java.io.IOException("offline")
            listOf(track("only"))
        }, {})
        previews.activate(kg, red)
        val old = requireNotNull(previews.pending(kg, red))
        val playing = old.cardState(null).songId
        assertTrue(previews.refresh(kg, hot, playing).isEmpty())
        assertTrue(previews.refresh(kg, red, playing).isEmpty())
        assertSame(old, previews.visible(kg.key, red))
        assertNull(previews.visible(kg.key, hot))
    }

    @Test fun repeatedPagePrefersUnseenRecordingAndThenAnotherChoiceOverRestarting() = runBlocking {
        var calls = 0
        val previews = KugouRadioPreviews(this, { _, _ ->
            when (++calls) {
                1 -> listOf(track("a"), track("b"))
                else -> listOf(track("a"), track("b"), track("c"))
            }
        }, {})
        previews.activate(kg, red)
        val first = requireNotNull(previews.pending(kg, red))
        val next = previews.refresh(kg, red, first.cardState(null).songId)
        assertEquals("c", next.first().songId)
        previews.accept(kg, red, next)
        yield()
        assertNotEquals("c", previews.refresh(kg, red, next.first().transientId()).first().songId)
    }

    @Test fun continuePersonalAndSceneIndependentlyAcrossStationSwitches() = runBlocking {
        val feed = KugouRadioFeed()
        feed.next(kg, red) { assertEquals(RadioCursor(), it); RadioPage(listOf(track("a")), "p2", "history") }
        feed.next(kg, hot) { assertEquals(RadioCursor(), it); RadioPage(listOf(track("b"))) }
        val red2 = feed.next(kg, red) {
            assertEquals(RadioCursor("p2", "history"), it)
            RadioPage(listOf(track("a"), track("c")), "p3")
        }
        assertEquals("c", red2.first().songId)
        feed.next(kg, hot) {
            assertEquals(listOf("hashb"), it.seenHashes)
            RadioPage(listOf(track("d")), end = true)
        }
        feed.next(kg, hot) { assertTrue(it.seenHashes.isEmpty()); RadioPage(listOf(track("e"))) }
        Unit
    }

    @Test fun continuationDoesNotCrossAccountOrLoginOrSurviveLogout() = runBlocking {
        val feed = KugouRadioFeed()
        for (user in listOf(kg, kg.copy(userId = "2"), kg.copy(loginTimeMs = 2L))) {
            feed.next(user, red) {
                assertEquals(RadioCursor(), it)
                RadioPage(listOf(track("a")), "account-only")
            }
        }
        feed.forget(kg.key)
        feed.next(kg, red) { assertEquals(RadioCursor(), it); RadioPage(listOf(track("b"))) }
        Unit
    }

    @Test fun staleRequestCannotReplaceNewerPageOrDisplayInAnotherAccount() = runBlocking {
        val feed = KugouRadioFeed()
        val gate = CompletableDeferred<Unit>()
        val old = async {
            feed.next(kg, red) { gate.await(); RadioPage(listOf(track("a")), "stale") }
        }
        yield()
        feed.next(kg, red) { RadioPage(listOf(track("b")), "newer") }
        gate.complete(Unit)
        old.await()
        feed.next(kg, red) { assertEquals("newer", it.mark); RadioPage(listOf(track("c"))) }
        val other = kg.copy(userId = "2")
        val previews = KugouRadioPreviews(this, { _, _ -> listOf(track("a")) }, {})
        previews.activate(other, red)
        previews.accept(kg, hot, listOf(track("foreign")))
        assertTrue(previews.refresh(kg, hot, null).isEmpty())
        assertNull(previews.visible(kg.key, hot))
    }

    @Test fun fullyRepeatedPageCanAdvanceOnceWithoutAnInfiniteLoop() = runBlocking {
        val feed = KugouRadioFeed()
        feed.next(kg, red) { RadioPage(listOf(track("a")), "p2") }
        var calls = 0
        val next = feed.next(kg, red) {
            calls++
            if (it.mark == "p2") RadioPage(listOf(track("a")), "p3")
            else RadioPage(listOf(track("b")), "p4")
        }
        assertEquals(2, calls)
        assertEquals("b", next.first().songId)
    }
}
