package com.pocket.tune.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MusicAccountKeyTest {
    @Test
    fun kugouEditionsShareOneIdentity() {
        val regular = account(MusicPlatform.KUGOU, "123").copy(extra = mapOf("kugou_app_flavor" to "music"))
        val concept = regular.copy(token = "renewed", extra = mapOf("kugou_app_flavor" to "concept"))

        assertEquals(regular.key, concept.key)
        assertEquals(1, listOf(regular, concept).associateBy { it.key }.size)
    }

    @Test
    fun playlistIdentityIncludesTheOwnerAndPlatform() {
        val first = account(MusicPlatform.KUGOU, "123")
        val second = account(MusicPlatform.KUGOU, "456")
        val qq = account(MusicPlatform.QQ_MUSIC, "123")
        val keys = listOf(first, second, qq).map {
            RemotePlaylist(it.platform, "201", name = "Favorites", accountKey = it.key).homeKey
        }

        assertEquals(3, keys.toSet().size)
        assertEquals("cloud:KUGOU:123:201", keys[0])
        assertNotEquals(
            RemotePlaylist(MusicPlatform.QISHUI, "b:c", name = "Mix", accountKey = MusicAccountKey(MusicPlatform.QISHUI, "a")).homeKey,
            RemotePlaylist(MusicPlatform.QISHUI, "c", name = "Mix", accountKey = MusicAccountKey(MusicPlatform.QISHUI, "a:b")).homeKey
        )
    }

    @Test
    fun qqLegacyPaddedUserIdMatchesTheCanonicalId() {
        assertEquals(account(MusicPlatform.QQ_MUSIC, "00123").key, account(MusicPlatform.QQ_MUSIC, "123").key)
    }

    private fun account(platform: MusicPlatform, userId: String) =
        MusicAccount(platform, userId, nickname = "Listener", avatarUrl = "", token = "fixture")
}
