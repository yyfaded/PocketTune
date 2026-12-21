package com.pocket.tune.auth

import org.junit.Assert.*
import org.junit.Test

class ShortVideoCollectionParserTest {
    @Test fun rejectsUnrelatedEndpointsAndLookalikeHosts() {
        assertFalse(ShortVideoCollectionParser.isCollectionRead(MusicPlatform.DOUYIN,
            "https://www.douyin.com/aweme/v1/web/aweme/feed/", ""))
        assertFalse(ShortVideoCollectionParser.isCollectionRead(MusicPlatform.DOUYIN,
            "https://douyin.com.evil.test/aweme/v1/web/music/listcollection/", ""))
        assertFalse(ShortVideoCollectionParser.isCollectionRead(MusicPlatform.DOUYIN,
            "https://www.douyin.com/aweme/v1/web/aweme/favorite/", ""))
        assertFalse(ShortVideoCollectionParser.isCollectionRead(MusicPlatform.DOUYIN,
            "https://www.douyin.com/aweme/v1/web/collects/delete/", ""))
        assertFalse(ShortVideoCollectionParser.isCollectionRead(MusicPlatform.KUAISHOU,
            "https://www.kuaishou.com/graphql", "visionDeleteCollection"))
        assertTrue(ShortVideoCollectionParser.isCollectionRead(MusicPlatform.KUAISHOU,
            "https://www.kuaishou.com/graphql", "visionProfileCollectPhotoList"))
    }

    @Test fun douyinVideoKeepsVideoAudioAndDoesNotInventMusicFavorites() {
        val json = """{"status_code":0,"aweme_list":[{"aweme_id":"v1","desc":"作品原声","author":{"nickname":"作者"},
            "video":{"duration":23000,"play_addr":{"url_list":["https://media.test/v1.mp4"]}},
            "music":{"id":777,"title":"配乐","play_url":{"url_list":["https://media.test/m.mp3"]}}}]}"""
        val songs = ShortVideoCollectionParser.parse(MusicPlatform.DOUYIN, WebCollectionKind.OWN, json)
        assertEquals(1, songs.size)
        assertEquals("https://media.test/v1.mp4", songs.single().audioUrl)
        assertEquals(23000L, songs.single().durationMs)
        assertTrue(ShortVideoCollectionParser.parse(MusicPlatform.DOUYIN, WebCollectionKind.MUSIC, json).isEmpty())
    }

    @Test fun douyinMusicSupportsWrappersAndDeduplicatesIds() {
        val music = """{"id_str":"1234567890123456789","title":"收藏音乐","author":"歌手","duration":90,
            "play_url":{"url_list":["https://media.test/music.mp3"]}}"""
        val json = """{"status_code":0,"music_list":[{"music":$music},$music]}"""
        val songs = ShortVideoCollectionParser.parse(MusicPlatform.DOUYIN, WebCollectionKind.MUSIC, json)
        assertEquals(1, songs.size)
        assertEquals("music:1234567890123456789", songs.single().songId)
        assertEquals(90000L, songs.single().durationMs)
    }

    @Test fun douyinMusicCollectionUsesF2DocumentedFields() {
        val json = """{"status_code":0,"mc_list":[{"id":"42","title":"收藏音乐","owner_nickname":"原作者",
            "duration":80,"cover_hd":{"url_list":["https://media.test/cover.jpg"]},
            "play_url":{"url_list":["https://media.test/music.mp3"]}}]}"""
        val song = ShortVideoCollectionParser.parse(MusicPlatform.DOUYIN, WebCollectionKind.MUSIC, json).single()
        assertEquals("music:42", song.songId)
        assertEquals("原作者", song.artist)
        assertEquals("https://media.test/cover.jpg", song.coverUrl)
        assertEquals("https://media.test/music.mp3", song.audioUrl)
        assertEquals(80000L, song.durationMs)
    }

    @Test fun errorsFoldersAndUnavailableMediaAreNotSuccessfulTracks() {
        for (json in listOf(
            """{"status_code":8,"aweme_list":[]}""",
            """{"collects_list":[{"id":1,"name":"收藏夹"}]}""",
            """{"aweme_list":[{"aweme_id":"v1","desc":"失效作品","video":{}}]}"""
        )) assertTrue(ShortVideoCollectionParser.parse(MusicPlatform.DOUYIN, WebCollectionKind.OWN, json).isEmpty())
        assertTrue(ShortVideoCollectionParser.parse(MusicPlatform.KUAISHOU, WebCollectionKind.OWN,
            """{"errors":[{"message":"login required"}]}""").isEmpty())
    }

    @Test fun kuaishouGraphqlVideoAndMusicRemainSeparate() {
        val video = """{"data":{"visionProfileCollectPhotoList":{"feeds":[{"author":{"name":"作者"},
            "photo":{"id":"p1","caption":"收藏作品","photoUrl":"https://media.test/video.mp4","duration":42000}}]}}}"""
        val songs = ShortVideoCollectionParser.parse(MusicPlatform.KUAISHOU, WebCollectionKind.OWN, video)
        assertEquals("作者", songs.single().artist)
        assertEquals("video:p1", songs.single().songId)
        assertTrue(ShortVideoCollectionParser.parse(MusicPlatform.KUAISHOU, WebCollectionKind.MUSIC, video).isEmpty())
        val music = """{"data":{"musicCollectList":{"list":[{"musicId":"m1","musicName":"歌名","musicUrl":"https://media.test/song.mp3"}]}}}"""
        assertEquals("music:m1", ShortVideoCollectionParser.parse(MusicPlatform.KUAISHOU, WebCollectionKind.MUSIC, music).single().songId)
    }

    @Test fun platformCategoryNamesMatchRequestedPlaylists() {
        assertEquals(listOf("我的收藏夹", "关注收藏夹", "抖音音乐收藏"),
            WebCollectionKind.forPlatform(MusicPlatform.DOUYIN).map { it.title(MusicPlatform.DOUYIN) })
        assertEquals(listOf("我的收藏夹", "快手音乐收藏"),
            WebCollectionKind.forPlatform(MusicPlatform.KUAISHOU).map { it.title(MusicPlatform.KUAISHOU) })
    }
}
