package com.pocket.tune.auth

import org.json.JSONArray
import org.json.JSONObject

/** Field mappings verified against search, personal FM, youth cards and scene responses. */
internal object KugouSongParser {
    fun list(root: JSONObject, source: String = ""): List<RemoteSong> {
        val data = root.optJSONObject("data")
        val array = listOf("song_list", "list", "songs", "info")
            .firstNotNullOfOrNull { data?.optJSONArray(it) ?: root.optJSONArray(it) }
            ?: root.optJSONArray("data") ?: JSONArray()
        return rows(array, source)
    }

    fun rows(array: JSONArray, source: String = "", expandVersions: Boolean = false): List<RemoteSong> {
        val out = mutableListOf<RemoteSong>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            song(item, source)?.let(out::add)
            if (expandVersions) {
                item.optJSONArray("Grp")?.let { out += rows(it, source, true) }
            }
        }
        return out.distinctBy { it.recordingKey() }
    }

    private fun text(obj: JSONObject?, vararg keys: String): String = keys.firstNotNullOfOrNull { key ->
        obj?.opt(key)?.takeUnless { it == JSONObject.NULL }?.toString()
            ?.trim()?.takeIf { it.isNotEmpty() && it != "null" }
    }.orEmpty()

    private fun positive(obj: JSONObject?, vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key -> text(obj, key).takeIf { (it.toLongOrNull() ?: 0L) > 0L } }

    internal fun albumId(item: JSONObject): String? =
        positive(item, "album_id", "AlbumID", "albumId")
            ?: positive(item.optJSONObject("album_info"), "album_id", "AlbumID")
            ?: positive(item.optJSONObject("albuminfo"), "album_id", "AlbumID")

    internal fun audioId(item: JSONObject): String? =
        positive(item, "album_audio_id", "mixsongid", "MixSongID", "albumAudioId")
            ?: positive(item.optJSONObject("audio_info"), "album_audio_id", "mixsongid")
            ?: positive(item, "audio_id")

    internal fun fileHash(item: JSONObject): String? {
        fun read(obj: JSONObject?, vararg keys: String): String? =
            keys.firstNotNullOfOrNull { key -> text(obj, key).takeIf { it.isNotBlank() && it != "0" } }
        return read(item.optJSONObject("audio_info"), "hash", "hash_128")
            ?: read(item, "hash", "FileHash", "filehash", "hash_128")
            ?: read(item.optJSONObject("audio_info"), "hash_320")
            ?: read(item, "HQFileHash", "hash_320")
    }

    private val recordingHash = Regex("[0-9A-Fa-f]{32}")

    /** Older playlist caches used the file hash itself as the song ID. */
    internal fun cachedHash(song: RemoteSong): String? =
        song.hash.trim().takeUnless { it.isBlank() || it == "0" || it.equals("null", ignoreCase = true) }
            ?: song.songId.trim().takeIf { recordingHash.matches(it) }

    private fun clean(value: String): String = value.replace(Regex("</?em>", RegexOption.IGNORE_CASE), "")
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").trim()

    private fun song(wrapper: JSONObject, source: String): RemoteSong? {
        val item = wrapper.optJSONObject("song") ?: wrapper.optJSONObject("song_info") ?: wrapper
        val audio = item.optJSONObject("audio_info")
        val album = item.optJSONObject("album_info") ?: item.optJSONObject("albuminfo")
        val trans = audio?.optJSONObject("trans_param") ?: item.optJSONObject("trans_param")
        val hash = fileHash(item).orEmpty().uppercase()
        val id = (audioId(item) ?: positive(item, "ID"))?.toLongOrNull() ?: 0L
        if (hash.isBlank() && id <= 0L) return null

        val filename = clean(text(item, "FileName", "filename", "name"))
        var title = clean(text(item, "SongName", "songname", "ori_audio_name", "audio_name", "song_name"))
        if (title.isBlank()) title = filename.substringAfter(" - ", filename).trim()
        if (title.isBlank()) return null
        val suffix = clean(text(item, "Suffix", "suffix_audio_name").ifBlank { text(trans, "songname_suffix") })
        if (suffix.isNotBlank() && !title.contains(suffix, ignoreCase = true)) title += " $suffix"

        var artist = clean(text(item, "SingerName", "singername", "author_name", "singer_name"))
        if (artist.isBlank() || artist.all { it.isDigit() }) {
            val authors = item.optJSONArray("authors") ?: item.optJSONArray("singerinfo") ?: item.optJSONArray("Singers")
            if (authors != null) artist = (0 until authors.length()).mapNotNull {
                text(authors.optJSONObject(it), "author_name", "name", "Name").takeIf(String::isNotBlank)
            }.filterNot { it.all(Char::isDigit) }.distinct().joinToString("、")
        }
        if ((artist.isBlank() || artist.all { it.isDigit() }) && filename.contains(" - ")) {
            artist = filename.substringBefore(" - ").trim()
        }
        if (artist.all { it.isDigit() }) artist = ""

        val millis = text(audio, "timelength", "timelength_128").toLongOrNull()
            ?: text(item, "timelen", "timelength").toLongOrNull()
        val duration = millis ?: ((text(item, "Duration", "duration", "time_length").toLongOrNull() ?: 0L) * 1000L)
        val cover = (
            listOf(
                text(album, "sizable_cover"), text(trans, "union_cover"),
                text(item, "Image", "AlbumImage", "album_sizable_cover", "album_cover", "cover", "album_img", "img", "imgUrl", "cover_pic", "pic")
            ) + item.optJSONArray("authors")?.let { authors ->
                (0 until authors.length()).mapNotNull { index ->
                    text(authors.optJSONObject(index), "sizable_avatar", "avatar", "img")
                }
            }.orEmpty()
            ).firstOrNull { url ->
                url.startsWith("http") && isValidCoverUrl(url.replace("{size}", "240"))
            }?.replace("{size}", "240")?.replace("http://", "https://")
        val tracker = item.optJSONObject("tracker_info")
        return RemoteSong(
            platform = MusicPlatform.KUGOU,
            songId = if (id > 0L) id.toString() else hash,
            title = title,
            artist = artist,
            album = clean(text(item, "AlbumName", "album_name").ifBlank { text(album, "album_name") }),
            durationMs = duration,
            coverUrl = cover,
            hash = hash,
            albumAudioId = id,
            extra = mapOf(
                "source" to source,
                "albumId" to albumId(item).orEmpty(),
                "payType" to text(audio, "pay_type").ifBlank { text(item, "PayType", "pay_type") },
                "trackerAuth" to text(tracker, "auth"),
                "trackerOpenTime" to text(tracker, "open_time"),
                "trackerModuleId" to text(tracker, "module_id"),
                // 用户 2026-10-23（发现页对齐官方）：酷狗「发现」的单卡接口里，每首歌都自带
                // 「推荐语 rec_info」和「推荐人昵称 nick_name」，官方 UI 把它们画在歌名下面。
                // 以前这里只取歌名/歌手，这两条信息直接丢了，故事卡只能拿假文案顶。
                "recComment" to text(item, "rec_info", "recInfo", "recommend_reason"),
                "recUser" to text(item, "nick_name", "nickname", "user_name", "recommend_user")
            )
        )
    }
}

/**
 * 酷狗部分条目给的是模板占位封面：`imge.kugou.com/stdmusic/240/567`（只有数字、没有日期路径），
 * 渲染出来就是一张写着数字的图。这种地址一律当成"没有封面"，让 UI 去画默认封面 / 歌手头像。
 */
private fun isValidCoverUrl(url: String): Boolean =
    Regex("""imge\.kugou\.com/stdmusic/\d+/\d+$""").find(url) == null

/** Recording IDs preserve different albums/editions from the same artist. Never dedupe by title. */internal fun RemoteSong.recordingKey(): String = "${platform.id}:" + when {
    albumAudioId > 0L -> "id:$albumAudioId"
    songId.isNotBlank() -> "id:${songId.uppercase()}"
    else -> "hash:${hash.uppercase()}"
}

internal fun withoutRepeatedRecordings(candidates: List<RemoteSong>, existing: List<RemoteSong>): List<RemoteSong> {
    val ids = existing.map { it.recordingKey() }.toHashSet()
    val hashes = existing.mapNotNull { it.hash.takeIf(String::isNotBlank)?.uppercase() }.toHashSet()
    return candidates.filter { candidate ->
        candidate.recordingKey() !in ids && (candidate.hash.isBlank() || candidate.hash.uppercase() !in hashes)
    }.distinctBy { it.recordingKey() }
}

data class SongSearchPage(
    val songs: List<RemoteSong>,
    val page: Int,
    val pageSize: Int,
    val rawCount: Int,
    val total: Int?
) {
    val hasMore: Boolean get() = rawCount > 0 && (total?.let { page.toLong() * pageSize < it } ?: (rawCount >= pageSize))
}

data class SongSearchProgress(val songs: List<RemoteSong>, val total: Int?, val complete: Boolean)

internal class KugouSourceException(val source: String, val code: String) : Exception("$source:$code")
