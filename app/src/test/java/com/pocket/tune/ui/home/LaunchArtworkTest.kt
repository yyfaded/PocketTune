package com.pocket.tune.ui.home

import com.pocket.tune.auth.MusicAccount
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.RemotePlaylist
import com.pocket.tune.auth.RemoteSong
import com.pocket.tune.radioCoverSlots
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class LaunchArtworkTest {
    private val kg = MusicAccount(MusicPlatform.KUGOU, "u", "u", "", token = "test", loginTimeMs = 1L)
    private fun track(id: Int, platform: MusicPlatform = MusicPlatform.KUGOU) =
        RemoteSong(platform, "$id", "Track $id", "Artist", coverUrl = "https://example.invalid/$id")

    @Test fun restoredPairUnblocksLaunchBeforeRefreshAndSurvivesCancelledWaiter() = runBlocking {
        withTimeout(4000L) {
            val network = CompletableDeferred<Unit>()
            val decoded = listOf(CompletableDeferred<Unit>(), CompletableDeferred<Unit>())
            val started = mutableListOf<Int>()
            val previews = KugouRadioPreviews(this, { _, _ ->
                network.await()
                emptyList()
            }, { url ->
                val i = url.substringAfterLast('/').toInt()
                started += i
                decoded[i].await()
            }, restore = { _, _ -> List(1200) { track(it) } })
            previews.activate(kg, RadioMode.RED_HEART)
            val abandoned = async { previews.awaitLaunchArtwork() }
            val ready = async { previews.awaitLaunchArtwork() }
            yield()
            abandoned.cancelAndJoin()
            decoded[0].complete(Unit)
            yield()
            assertFalse(ready.isCompleted)
            decoded[1].complete(Unit)
            ready.await()
            assertFalse(network.isCompleted)
            assertEquals(listOf(0, 1), started)
            network.complete(Unit)
        }
        Unit
    }

    @Test fun emptyAndOfflinePreviewDoNotHangLaunch() = runBlocking {
        withTimeout(4000L) {
            val previews = KugouRadioPreviews(this, { _, _ -> error("offline") }, { fail() })
            previews.awaitLaunchArtwork()
            previews.activate(kg, RadioMode.RED_HEART)
            previews.awaitLaunchArtwork()
        }
        Unit
    }

    @Test fun railAtRestOnlyComposesVisibleArtworkWhileMotionHasBuffers() {
        for (center in -60..60) {
            assertEquals(center..(center + 1), radioCoverSlots(center, 1.89f, false))
            assertEquals(center..(center + 2), radioCoverSlots(center, 2.01f, false))
            val moving = radioCoverSlots(center, 2.01f, true)
            assertTrue(center - 1 in moving && center + 3 in moving)
        }
    }

    @Test fun qqPrefetchUsesActualLeadingModuleNotHiddenWaterfall() {
        val qq = MusicPlatform.QQ_MUSIC
        val rows = QQRecommendModule.ThreeRowSongs("row", "", songs = List(1200) { track(it, qq) })
        val squares = QQRecommendModule.SquarePlaylists("squares", "", List(30) {
            QQSquarePlaylistCard(RemotePlaylist(qq, "$it", name = "p$it", coverUrl = "https://example.invalid/p$it"))
        })
        val feed = QQRecommendFeedState(
            modules = listOf(rows, squares),
            waterfallItems = List(84) { QQWaterfallCard.Song("deep$it", track(it + 5000, qq)) }
        )
        assertEquals(List(6) { LaunchCover("https://example.invalid/$it", false) }, launchCovers(feed))
        assertEquals(List(4) { LaunchCover("https://example.invalid/p$it", true) },
            launchCovers(feed.copy(modules = listOf(squares, rows))))
        assertTrue(launchCovers(feed.copy(modules = emptyList())).isEmpty())
    }
}
