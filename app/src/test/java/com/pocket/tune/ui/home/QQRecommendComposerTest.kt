package com.pocket.tune.ui.home

import com.pocket.tune.auth.MusicAccountKey
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.RemotePlaylist
import com.pocket.tune.auth.RemoteSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QQRecommendComposerTest {

    @Test fun waterfallComposesOnlyASmallBufferOnEntryAndCoversEveryVisiblePixel() {
        assertTrue(waterfallWindow(0, 1800, null).second <= 300)
        assertTrue(waterfallWindow(0, 1800, 1799).second <= 600)
        for (offset in 1799 downTo -24000 step 37) {
            val (top, bottom) = waterfallWindow(-90, 1800, offset)
            assertTrue(top >= 0 && top <= maxOf(0, -90 - offset))
            assertTrue(bottom >= 1800 - offset)
            assertTrue(bottom - top <= 1890 * 2)
        }
        assertEquals(waterfallWindow(0, 1800, -6), waterfallWindow(0, 1800, -254))
    }

    private val accountKey = MusicAccountKey(MusicPlatform.QQ_MUSIC, "10086")

    private fun samplePlaylists(count: Int): List<RemotePlaylist> = (1..count).map { i ->
        RemotePlaylist(
            platform = MusicPlatform.QQ_MUSIC,
            playlistId = "${10000 + i}",
            name = "精选歌单 $i",
            coverUrl = "https://example.com/p$i.jpg",
            playCount = (i * 18_500L),
            description = if (i % 2 == 0) "精选推荐歌单描述第 $i 条" else "",
            creatorNickname = "达人$i",
            accountKey = accountKey
        )
    }

    private fun sampleSongs(prefix: String, count: Int): List<RemoteSong> = (1..count).map { i ->
        RemoteSong(
            platform = MusicPlatform.QQ_MUSIC,
            songId = "${prefix}_mid_$i",
            title = "${prefix}歌曲$i",
            artist = "歌手${(i % 6) + 1}",
            album = "专辑$i",
            coverUrl = "https://example.com/s_${prefix}_$i.jpg",
            accountKey = accountKey
        )
    }

    @Test
    fun formatPlayCountUsesUppercaseWAndYi() {
        assertEquals("", QQRecommendComposer.formatPlayCount(0L))
        assertEquals("9876", QQRecommendComposer.formatPlayCount(9876L))
        assertEquals("1.2W", QQRecommendComposer.formatPlayCount(12_000L))
        assertEquals("150W", QQRecommendComposer.formatPlayCount(1_500_000L))
        assertEquals("1.2亿", QQRecommendComposer.formatPlayCount(120_000_000L))
        assertEquals("668", QQRecommendComposer.formatFavCount(668L))
        assertEquals("5k+", QQRecommendComposer.formatFavCount(5_400L))
        assertEquals("5w+", QQRecommendComposer.formatFavCount(50_000L))
        assertEquals("160w+", QQRecommendComposer.formatFavCount(1_600_000L))
    }

    @Test
    fun composeFollowsSquareSlotProbabilityAndDedupRules() {
        val playlists = samplePlaylists(32)
        val everyone = sampleSongs("ev", 20)
        val melody = sampleSongs("me", 20)
        val like = sampleSongs("lk", 20)
        val singer = sampleSongs("sg", 20)
        val wfExtra = sampleSongs("wf", 20)

        var slot0Count = 0
        var slot1Count = 0
        var fourModuleCount = 0
        var threeModuleCount = 0
        var sawHeartEmojis = mutableSetOf<String>()
        var sawAlsoListenShelf = false
        var sawSongGroupInWaterfall = false

        val rng = Random(20261210)
        var prevTitle: String? = null
        repeat(400) { iter ->
            val state = QQRecommendComposer.compose(
                accountKey = accountKey,
                rawFeed = null,
                hotPlaylists = playlists.take(16),
                categoryPlaylists = playlists.drop(16),
                everyoneSongs = everyone,
                melodySongs = melody,
                likeSeedSong = everyone.first(),
                likeRelatedSongs = like,
                singerSeedName = "筷子兄弟",
                singerRelatedSongs = singer,
                waterfallExtraSongs = wfExtra,
                previousSquareTitle = prevTitle,
                refreshRevision = iter + 1,
                random = rng
            )

            assertTrue("Expected 3 or 4 middle modules, got ${state.modules.size}", state.modules.size in 3..4)
            if (state.modules.size == 4) fourModuleCount++ else threeModuleCount++

            val squareIndices = state.modules.mapIndexedNotNull { idx, mod ->
                if (mod is QQRecommendModule.SquarePlaylists) idx else null
            }
            assertEquals("Exactly 1 square shelf expected", 1, squareIndices.size)
            val sqIdx = squareIndices.first()
            assertTrue("Square shelf should be at slot 0 or 1, was $sqIdx", sqIdx in 0..1)
            if (sqIdx == 0) slot0Count++ else slot1Count++

            val squareMod = state.modules[sqIdx] as QQRecommendModule.SquarePlaylists
            assertEquals(12, squareMod.cards.size)
            assertEquals(12, squareMod.cards.map { it.playlist.playlistId }.distinct().size)
            if (prevTitle != null) {
                assertNotEquals("Square title should rotate on refresh", prevTitle, squareMod.title)
            }
            prevTitle = squareMod.title

            val threeRows = state.modules.filterIsInstance<QQRecommendModule.ThreeRowSongs>()
            val allRailSongIds = threeRows.flatMap { it.songs.map { s -> s.songId } }
            assertEquals("No duplicate songs across 3-row rails", allRailSongIds.size, allRailSongIds.distinct().size)
            threeRows.forEach { mod ->
                if (!mod.heartEmoji.isNullOrBlank()) {
                    assertEquals("听", mod.prefix)
                    assertEquals("也会喜欢", mod.suffix)
                    assertTrue(!mod.bracketed.isNullOrBlank())
                    assertTrue(mod.heartEmoji in QQRecommendComposer.likeHeartEmojis)
                    sawHeartEmojis.add(mod.heartEmoji!!)
                }
                if (mod.suffix == "也在听") {
                    assertEquals("听", mod.prefix)
                    assertTrue(!mod.bracketed.isNullOrBlank())
                    sawAlsoListenShelf = true
                }
            }

            assertTrue("Waterfall should be populated", state.waterfallItems.size >= 12)
            val wfPlaylists = state.waterfallItems.filterIsInstance<QQWaterfallCard.Playlist>()
            wfPlaylists.forEach { plCard ->
                assertTrue("Playlist typeTag must be 歌单 or 智能歌单", plCard.typeTag == "歌单" || plCard.typeTag == "智能歌单")
            }
            val wfSongGroups = state.waterfallItems.filterIsInstance<QQWaterfallCard.SongGroup>()
            if (wfSongGroups.isNotEmpty()) {
                sawSongGroupInWaterfall = true
                wfSongGroups.forEach { grp ->
                    assertEquals("SongGroup card should carry 15 real songs for playback queue", 15, grp.songs.size)
                    assertEquals("SongGroup songs should be distinct", 15, grp.songs.map { it.songId }.distinct().size)
                }
            }
            val squareIds = squareMod.cards.map { it.playlist.playlistId }.toSet()
            val wfPlaylistIds = wfPlaylists.map { it.playlist.playlistId }
            assertTrue("Waterfall playlists should not duplicate square shelf", wfPlaylistIds.none { it in squareIds })
        }

        assertEquals(400, slot0Count + slot1Count)
        assertTrue("Expected about 25% in slot 1, got $slot1Count/400", slot1Count in 75..125)
        assertTrue("4 modules should appear more often than 3 (4=$fourModuleCount, 3=$threeModuleCount)", fourModuleCount > threeModuleCount)
        assertTrue("3 modules should also appear occasionally (3=$threeModuleCount)", threeModuleCount > 0)
        assertEquals("All 4 random heart emojis should appear across refreshes", 4, sawHeartEmojis.size)
        assertTrue(sawAlsoListenShelf)
        assertTrue("3-song group cards should appear in waterfall", sawSongGroupInWaterfall)
    }
}
