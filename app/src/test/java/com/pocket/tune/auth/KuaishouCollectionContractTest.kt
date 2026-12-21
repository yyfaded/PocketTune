package com.pocket.tune.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Synthetic fixtures for the web collection response, not captured account data. */
class KuaishouCollectionContractTest {
    @Test fun ownCollectionEndpointAcceptsOnlyTheOfficialDomain() {
        assertTrue(ShortVideoCollectionParser.isCollectionRead(
            MusicPlatform.KUAISHOU, "https://www.kuaishou.com/rest/v/collect/list?caver=2", ""))
        assertFalse(ShortVideoCollectionParser.isCollectionRead(
            MusicPlatform.KUAISHOU, "https://www.kuaishou.com.attacker.invalid/rest/v/collect/list", ""))
        assertFalse(ShortVideoCollectionParser.isCollectionRead(
            MusicPlatform.KUAISHOU, "https://www.kuaishou.com/rest/v/collect/delete", ""))
    }

    @Test fun ownCollectionFeedsRemainVideoAndKeepAuthorAndSource() {
        val payload = """{"result":1,"pcursor":"no_more","feeds":[{"author":{"name":"作者"},"photo":{"id":"3xabc","caption":"收藏作品","duration":31000,"photoUrl":"https://cdn.example/video.mp4","coverUrl":"https://cdn.example/cover.jpg"}}]}"""
        val songs = ShortVideoCollectionParser.parse(MusicPlatform.KUAISHOU, WebCollectionKind.OWN, payload)
        assertEquals(1, songs.size)
        assertEquals("video:3xabc", songs.single().songId)
        assertEquals("作者", songs.single().artist)
        assertEquals("https://www.kuaishou.com/short-video/3xabc", songs.single().extra["sourceUrl"])
        assertTrue(ShortVideoCollectionParser.parse(MusicPlatform.KUAISHOU, WebCollectionKind.MUSIC, payload).isEmpty())
    }

    @Test fun serverFailureDoesNotImportItems() {
        val payload = """{"result":109,"feeds":[{"photo":{"id":"3xabc","photoUrl":"https://cdn.example/video.mp4"}}]}"""
        assertTrue(ShortVideoCollectionParser.parse(MusicPlatform.KUAISHOU, WebCollectionKind.OWN, payload).isEmpty())
    }
}
