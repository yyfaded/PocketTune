package com.pocket.tune.ui.home

import com.pocket.tune.auth.MusicAccount
import com.pocket.tune.auth.MusicAccountKey
import com.pocket.tune.auth.MusicPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoveryAccountLocationTest {
    private val qq = MusicAccount(
        platform = MusicPlatform.QQ_MUSIC, userId = "00123", nickname = "同名",
        avatarUrl = "", token = "fixture", loginTimeMs = 100L
    )
    private val kg = qq.copy(platform = MusicPlatform.KUGOU, userId = "123")

    private fun route(
        account: MusicAccount = qq, song: Long? = -10L, localPlaylist: Long? = null,
        kind: String? = "discovery", title: String = "大家都在听", search: Boolean = false,
        contains: Boolean = true
    ) = discoveryReturnKey(account.key, song, localPlaylist, kind, title, search, contains)

    @Test fun sameDisplayNameOrNumericIdNeverSubstitutesForAnAccountKey() {
        val otherQq = qq.copy(userId = "00222")
        assertEquals(MusicAccountKey(MusicPlatform.QQ_MUSIC, "123"), route(qq))
        assertEquals(kg.key, route(kg, kind = "radio"))
        assertFalse(qq.sameHomeLogin(kg))
        assertFalse(qq.sameHomeLogin(otherQq))
        assertTrue(qq.sameHomeLogin(qq.copy(userId = "123", nickname = "改名", token = "refreshed")))
        assertTrue(kg.sameHomeLogin(kg.copy(extra = mapOf("kugou_app_flavor" to "concept"))))
    }

    @Test fun logoutAndNewSessionsInvalidateTheRetainedSource() {
        assertFalse(qq.sameHomeLogin(null))
        assertFalse(qq.sameHomeLogin(qq.copy(loginTimeMs = 101L)))
        assertNull(route(contains = false))
        assertNull(route(song = null))
    }

    @Test fun searchAndPlaylistsDoNotSwitchTheActiveHome() {
        assertNull(route(search = true))
        assertNull(route(kind = "playlist"))
        assertNull(route(kind = "mixed"))
        assertNull(route(title = "全部音乐"))
        assertNull(route(localPlaylist = 7L))
        assertNull(route(song = 907L))
        assertNull(route(account = qq.copy(platform = MusicPlatform.NETEASE)))
        assertNull(route(account = qq.copy(platform = MusicPlatform.QISHUI)))
    }

    @Test fun waterfallCorrectsSettledCardHeightInsteadOfAligningToTheFadeBand() {
        val waterfall = SongLocation(
            songId = -21L, page = 0, itemKey = "qq:waterfall:grid", itemIndex = 8,
            scrollIndex = 8, scrollOffset = 750, tapTopPx = 451, highlightCardId = "song:21",
            isSourceOpen = { true }, restoreSource = {}
        )
        assertEquals(0, waterfall.tapCorrectionPx(-750, 1201))
        assertEquals(35, waterfall.tapCorrectionPx(-750, 1236))
        assertEquals(0, waterfall.tapCorrectionPx(-785, 1236))
        assertEquals(-51, waterfall.tapCorrectionPx(-750, 1150))
    }

    @Test fun aPartiallyVisibleSecondColumnKeepsItsOriginalHorizontalViewport() {
        val navigation = HomeScrollNavigation()
        var songIndex = 13
        val original = SongLocation(
            songId = -7L, page = 0, itemKey = "qq:three", itemIndex = 4,
            scrollIndex = 1, scrollOffset = 92, rowHeight = 64, rowOffset = 64,
            horizontalIndex = 3, horizontalOffset = 190, horizontalItemIndex = 4,
            tapTopPx = 695, currentSourceIndex = { songIndex },
            fallbackWhenMissing = { error("the song is still present") },
            isSourceOpen = { false }, restoreSource = {}
        )
        navigation.location = original
        val restored = requireNotNull(navigation.resolveLocation(-7L))
        assertEquals(3, restored.horizontalIndex)
        assertEquals(190, restored.horizontalOffset)
        assertEquals(4, restored.horizontalItemIndex)
        assertEquals(0, restored.tapCorrectionPx(631, restored.rowOffset))
        songIndex = 17
        val moved = requireNotNull(navigation.resolveLocation(-7L))
        assertEquals(5, moved.horizontalIndex)
        assertEquals(0, moved.horizontalOffset)
        assertEquals(64, moved.tapCorrectionPx(631, moved.rowOffset))
    }

    @Test fun resolvingAnUnrelatedTrackDoesNotOverwriteTheTappedViewport() {
        val navigation = HomeScrollNavigation()
        val tapped = SongLocation(
            songId = -7L, page = 0, itemKey = "discover:detail", itemIndex = 3,
            scrollIndex = 1, scrollOffset = 88, isSourceOpen = { true }, restoreSource = {}
        )
        navigation.location = tapped
        navigation.locationResolver = { tapped.copy(songId = it, scrollOffset = 0) }
        assertEquals(0, navigation.resolveLocation(-8L)?.scrollOffset)
        assertEquals(88, navigation.resolveLocation(-7L)?.scrollOffset)
    }
}
