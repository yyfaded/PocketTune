package com.pocket.tune.data.repo

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.RemoteSong
import com.pocket.tune.data.db.Song
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 云端歌曲的本地播放计数。
 *
 * 为什么单独存一份：云端临时曲目用的是负 id（[RemoteSong] → 负 id 的 [Song]），
 * Room 里没有对应行，`markPlayed()` 改了 0 行，于是「我的听歌排行」里所有云端歌
 * 的 playCount 恒为 0，排序退化成库里的原始顺序 —— 用户看到的就是"根本没按次数排"。
 *
 * 这里用 SharedPreferences 存一份轻量账本（标题/歌手/封面貌/直链参数 + 次数 + 最后播放时间），
 * 排行榜页把它和本地歌合并排序；点云端那一行时还能用记下来的 hash 重新解析直链播放。
 */
object RemotePlayStore {

    private const val PREFS = "pocket_tune_remote_plays"
    private const val KEY = "plays"

    /** 每次计数 +1，排行榜页读它来触发重组。 */
    var version by mutableIntStateOf(0)
        private set

    data class Entry(
        val song: RemoteSong,
        val count: Int,
        val lastPlayedAt: Long,
        val coverPath: String? = null
    ) {
        /** 排行榜行用到的负 id（与播放队列里的临时 id 一致）。 */
        val displayId: Long
            get() = -(abs((song.platform.name + song.songId).hashCode().toLong()) + 1L)

        /** 排行榜行只认 [Song]，这里造一个负 id 的展示用对象。 */
        fun toDisplaySong(): Song = Song(
            id = displayId,
            title = song.title,
            artist = song.artist,
            artworkPath = coverPath,
            audioPath = "",
            durationMs = song.durationMs,
            playCount = count,
            lastPlayedAt = lastPlayedAt,
            note = song.album
        )
    }

    suspend fun record(context: Context, song: RemoteSong, coverPath: String? = null) {
        if (song.title.isBlank()) return
        withContext(Dispatchers.IO) { recordOnWorker(context, song, coverPath) }
        version++
    }

    @Synchronized
    private fun recordOnWorker(context: Context, song: RemoteSong, coverPath: String?) {
        if (song.title.isBlank()) return
        val array = readArray(context)
        val platform = song.platform.name
        var index = -1
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (obj.optString("id") == song.songId && obj.optString("platform") == platform) {
                index = i
                break
            }
        }
        val obj = if (index >= 0) array.getJSONObject(index) else JSONObject()
        obj.put("id", song.songId)
        obj.put("platform", platform)
        obj.put("title", song.title)
        obj.put("artist", song.artist)
        obj.put("album", song.album)
        obj.put("duration", song.durationMs)
        song.coverUrl?.let { obj.put("cover", it) }
        if (!coverPath.isNullOrBlank()) obj.put("coverPath", coverPath)
        obj.put("hash", song.hash)
        obj.put("aid", song.albumAudioId)
        obj.put("count", obj.optInt("count", 0) + 1)
        obj.put("last", System.currentTimeMillis())
        if (index >= 0) array.put(index, obj) else array.put(obj)
        prefs(context).edit().putString(KEY, array.toString()).apply()
    }

    fun entries(context: Context): List<Entry> {
        val array = readArray(context)
        val out = ArrayList<Entry>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val title = obj.optString("title")
            if (title.isBlank()) continue
            out += Entry(
                song = RemoteSong(
                    platform = runCatching {
                        MusicPlatform.valueOf(obj.optString("platform"))
                    }.getOrDefault(MusicPlatform.KUGOU),
                    songId = obj.optString("id"),
                    title = title,
                    artist = obj.optString("artist"),
                    album = obj.optString("album"),
                    durationMs = obj.optLong("duration", 0L),
                    coverUrl = obj.optString("cover").takeIf { it.isNotBlank() },
                    hash = obj.optString("hash"),
                    albumAudioId = obj.optLong("aid", 0L)
                ),
                count = obj.optInt("count", 0),
                lastPlayedAt = obj.optLong("last", 0L),
                coverPath = obj.optString("coverPath").takeIf { it.isNotBlank() }
            )
        }
        return out.sortedWith(
            compareByDescending<Entry> { it.count }.thenByDescending { it.lastPlayedAt }
        )
    }

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun readArray(context: Context): JSONArray = runCatching {
        var raw = prefs(context).getString(KEY, "[]") ?: "[]"
        if (raw.isBlank()) raw = "[]"
        JSONArray(raw)
    }.getOrDefault(JSONArray())
}
