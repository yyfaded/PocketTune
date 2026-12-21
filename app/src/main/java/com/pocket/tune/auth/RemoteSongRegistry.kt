package com.pocket.tune.auth

/**
 * 远端歌曲登记表（进程内）。
 *
 * 播放器队列里只留 [com.pocket.tune.data.Song]，云端歌曲转成临时 Song 时 id 是负数、
 * 拿不到原来的 hash / 平台 id，歌词、音质这些需要「原始信息」的功能就断了。
 * 这里在解析直链时顺手登记一份，按临时 id 和「歌名|歌手」两条索引都能查回来。
 *
 * 只存元数据（几 KB），进程被杀后丢失 —— 恢复的队列退化成按歌名搜歌词，仍然能用。
 */
object RemoteSongRegistry {

    private val byTransientId = HashMap<Long, RemoteSong>()
    private val byName = HashMap<String, RemoteSong>()

    private fun nameKey(title: String, artist: String): String =
        title.trim().lowercase() + "|" + artist.trim().lowercase()

    @Synchronized
    fun register(transientId: Long, song: RemoteSong) {
        byTransientId[transientId] = song
        if (song.title.isNotBlank()) {
            byName[nameKey(song.title, song.artist)] = song
        }
    }

    @Synchronized
    fun forTransientId(id: Long?): RemoteSong? {
        if (id == null) return null
        return byTransientId[id]
    }

    @Synchronized
    fun forName(title: String, artist: String): RemoteSong? {
        if (title.isBlank()) return null
        byName[nameKey(title, artist)]?.let { return it }
        // 歌手对不上（"A / B" vs "A、B"）时退化成只按歌名找。
        val t = title.trim().lowercase()
        return byName.entries.firstOrNull { it.key.startsWith("$t|") }?.value
    }
}
