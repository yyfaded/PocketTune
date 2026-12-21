package com.pocket.tune.ui.home

import com.pocket.tune.auth.MusicAccount
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.RemoteSong
import com.pocket.tune.auth.SongSearchProgress
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSearchStateTest {
    @Test fun bothSourcesLoadOnceAndKeepTheirOwnResults() = runBlocking {
        val qq = account(MusicPlatform.QQ_MUSIC)
        val kugou = account(MusicPlatform.KUGOU)
        val sources = listOf(qq, kugou)
        val calls = mutableListOf<MusicPlatform>()
        val finish = CompletableDeferred<Unit>()
        val state = HomeSearchState(this) { _, account, page ->
            val owner = requireNotNull(account)
            calls += owner.platform
            val songs = listOf(song(owner))
            page(songs)
            finish.await()
            SongSearchProgress(songs, 1, true)
        }

        state.preload("你在不在", sources)
        yield()
        val qqSearch = HomeSearchSource("你在不在", qq.key)
        val kugouSearch = HomeSearchSource("你在不在", kugou.key)
        assertEquals(listOf(MusicPlatform.QQ_MUSIC, MusicPlatform.KUGOU), calls)
        assertEquals(listOf(song(qq)), state.resultsFor(qqSearch)?.songs)
        assertEquals(listOf(song(kugou)), state.resultsFor(kugouSearch)?.songs)
        assertTrue(requireNotNull(state.resultsFor(qqSearch)).loading)

        state.preload("你在不在", sources.reversed())
        finish.complete(Unit)
        yield()
        state.preload("你在不在", sources)
        assertEquals(2, calls.size)
        assertFalse(requireNotNull(state.resultsFor(qqSearch)).loading)
        state.removeSignedOutAccounts(setOf(kugou.key))
        assertNull(state.resultsFor(qqSearch))
        assertEquals(listOf(song(kugou)), state.resultsFor(kugouSearch)?.songs)
    }

    @Test fun reopeningAnEvictedSearchCanRestoreThePlayingQueueWithoutRefetchingIt() = runBlocking {
        val owner = account(MusicPlatform.QQ_MUSIC)
        val state = HomeSearchState(this) { _, _, _ -> error("Restored results should be reused") }
        val source = HomeSearchSource("我的歌", owner.key)
        state.restore(source, listOf(song(owner)))
        repeat(6) { index -> state.restore(HomeSearchSource("other $index", owner.key), listOf(song(owner))) }
        assertNull(state.resultsFor(source))

        state.restore(source, listOf(song(owner)))
        state.preload(source.query, listOf(owner))
        yield()
        val restored = requireNotNull(state.resultsFor(source))
        assertEquals(listOf(song(owner)), restored.songs)
        assertFalse(restored.loading)
        assertFalse(restored.incomplete)
    }

    @Test fun submittingAgainRetriesOnlyUnavailableSources() = runBlocking {
        val qq = account(MusicPlatform.QQ_MUSIC)
        val kugou = account(MusicPlatform.KUGOU)
        val calls = mutableListOf<MusicPlatform>()
        val state = HomeSearchState(this) { _, account, _ ->
            val owner = requireNotNull(account)
            calls += owner.platform
            if (owner == qq && calls.count { it == qq.platform } == 1) {
                SongSearchProgress(emptyList(), null, false)
            } else {
                SongSearchProgress(listOf(song(owner)), 1, true)
            }
        }
        state.preload("歌名", listOf(qq, kugou))
        yield()
        state.preload("歌名", listOf(qq, kugou), retryUnavailable = true)
        yield()
        assertEquals(listOf(qq.platform, kugou.platform, qq.platform), calls)
        assertEquals(listOf(song(qq)), state.resultsFor(HomeSearchSource("歌名", qq.key))?.songs)
    }

    private fun account(platform: MusicPlatform) =
        MusicAccount(platform, userId = "123", nickname = "", avatarUrl = "", token = "")

    private fun song(owner: MusicAccount) =
        RemoteSong(owner.platform, "track", "你在不在", "歌手", accountKey = owner.key)
}
