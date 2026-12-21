package com.pocket.tune.auth

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.security.MessageDigest

val MusicPlatform.isShortVideo: Boolean get() = this == MusicPlatform.DOUYIN || this == MusicPlatform.KUAISHOU

enum class WebCollectionKind(val key: String) {
    OWN("own"), FOLLOWED("followed"), MUSIC("music");

    fun title(platform: MusicPlatform): String = when (this) {
        OWN -> "我的收藏夹"
        FOLLOWED -> "关注收藏夹"
        MUSIC -> if (platform == MusicPlatform.DOUYIN) "抖音音乐收藏" else "快手音乐收藏"
    }

    companion object {
        fun forPlatform(platform: MusicPlatform) = entries.filter { it != FOLLOWED || platform == MusicPlatform.DOUYIN }
    }
}

/** Parse only responses to collection reads. Recommendation/profile responses never become songs. */
object ShortVideoCollectionParser {
    fun isCollectionRead(platform: MusicPlatform, url: String, operation: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        val domain = if (platform == MusicPlatform.DOUYIN) "douyin.com" else "kuaishou.com"
        val host = uri.host.orEmpty().lowercase()
        if (uri.scheme != "https" || !(host == domain || host.endsWith(".$domain"))) return false
        val path = uri.path.orEmpty().lowercase()
        val name = operation.lowercase()
        if (Regex("(delete|remove|cancel|create|update|add|mutation)").containsMatchIn(name)) return false
        if (Regex("(delete|remove|cancel|create|update|add|mutation)").containsMatchIn(path)) return false
        if (platform == MusicPlatform.DOUYIN && path == "/aweme/v1/web/aweme/favorite/") return false
        return if (platform == MusicPlatform.DOUYIN) {
            path.contains("collection") || path.contains("favorite") || path.contains("collect") ||
            path in setOf(
                "/aweme/v1/web/aweme/listcollection/", "/aweme/v1/web/collects/video/list/",
                "/aweme/v1/web/collects/list/", "/aweme/v1/web/music/listcollection/",
                "/aweme/v1/web/aweme/favorite/"
            )
        } else {
            val collection = Regex("(collect|favorite)")
            (path.endsWith("graphql") && collection.containsMatchIn(name)) ||
                (collection.containsMatchIn(path) && Regex("(list|feed)").containsMatchIn(path) &&
                    !Regex("(delete|remove|cancel|create|update|add)").containsMatchIn(path))
        }
    }

    fun parse(platform: MusicPlatform, kind: WebCollectionKind, body: String): List<RemoteSong> {
        val root = JSONObject(body)
        if (root.has("status_code") && root.optInt("status_code") != 0) return emptyList()
        if (root.has("result") && root.optInt("result") != 1) return emptyList()
        if (root.has("errors")) return emptyList()
        val songs = linkedMapOf<String, RemoteSong>()
        fun visit(value: Any?, depth: Int) {
            if (depth > 14 || songs.size >= 2000) return
            when (value) {
                is JSONArray -> for (i in 0 until value.length()) visit(value.opt(i), depth + 1)
                is JSONObject -> {
                    val song = if (platform == MusicPlatform.DOUYIN) douyin(value, kind) else kuaishou(value, kind)
                    if (song != null) songs[song.songId] = song
                    else value.keys().forEach { key ->
                        // A video's background music and its author are not separate collection entries.
                        if (key !in setOf("author", "user", "music", "cover", "video", "photo")) visit(value.opt(key), depth + 1)
                        else if (key == "photo" && platform == MusicPlatform.KUAISHOU) visit(value.opt(key), depth + 1)
                    }
                }
            }
        }
        visit(root, 0)
        return songs.values.toList()
    }

    private fun douyin(item: JSONObject, kind: WebCollectionKind): RemoteSong? {
        if (kind == WebCollectionKind.MUSIC) {
            val music = item.optJSONObject("music") ?: item
            val id = music.text("id_str", "id", "mid")
            val audio = url(music.opt("play_url")) ?: return null
            val title = music.text("title", "music_name")
            if (id.isBlank() || title.isBlank() || item.has("aweme_id")) return null
            // F2 documents mc_list entries with cover_hd and owner_nickname.
            // Only accept an explicit play_url; a metadata-only item is not a playable track.
            return RemoteSong(MusicPlatform.DOUYIN, "music:$id", title, music.text("author", "author_name", "owner_nickname"),
                durationMs = music.optLong("duration") * 1000,
                coverUrl = url(music.opt("cover_hd")) ?: url(music.opt("cover_large")), audioUrl = audio)
        }
        val id = item.text("aweme_id")
        val video = item.optJSONObject("video") ?: return null
        if (id.isBlank()) return null
        val audio = url(video.opt("play_addr")) ?: return null
        return RemoteSong(MusicPlatform.DOUYIN, "video:$id", item.text("desc").ifBlank { "收藏作品 $id" },
            item.optJSONObject("author")?.text("nickname").orEmpty(), durationMs = video.optLong("duration"),
            coverUrl = url(video.opt("cover")), audioUrl = audio,
            extra = mapOf("sourceUrl" to "https://www.douyin.com/video/$id"))
    }

    private fun kuaishou(item: JSONObject, kind: WebCollectionKind): RemoteSong? {
        val photo = item.optJSONObject("photo") ?: item
        val music = item.optJSONObject("music") ?: item
        val target = if (kind == WebCollectionKind.MUSIC) music else photo
        if (kind == WebCollectionKind.MUSIC && (item.has("photo") || item.has("photoId"))) return null
        val id = if (kind == WebCollectionKind.MUSIC) target.text("musicId", "music_id", "id") else target.text("photoId", "id")
        val title = if (kind == WebCollectionKind.MUSIC) target.text("musicName", "name", "title") else target.text("caption", "title")
        val media = if (kind == WebCollectionKind.MUSIC) {
            url(target.opt("musicUrl")) ?: url(target.opt("audioUrl")) ?: url(target.opt("playUrl"))
        } else url(target.opt("photoUrl")) ?: url(target.opt("playUrl")) ?: url(target.opt("videoResource"))
        if (id.isBlank() || media == null) return null
        val artist = item.optJSONObject("author")?.text("name", "userName")
            ?: target.text("artist", "artistName", "authorName", "userName")
        return RemoteSong(MusicPlatform.KUAISHOU, "${if (kind == WebCollectionKind.MUSIC) "music" else "video"}:$id",
            title.ifBlank { "收藏作品 $id" }, artist, durationMs = target.optLong("duration"),
            coverUrl = url(target.opt("coverUrl")) ?: url(target.opt("poster")), audioUrl = media,
            extra = if (kind == WebCollectionKind.MUSIC) emptyMap() else mapOf("sourceUrl" to "https://www.kuaishou.com/short-video/$id"))
    }

    private fun JSONObject.text(vararg keys: String): String = keys.firstNotNullOfOrNull { key ->
        opt(key)?.takeUnless { it == JSONObject.NULL || it is JSONObject || it is JSONArray }?.toString()?.takeIf { it.isNotBlank() }
    }.orEmpty()

    private fun url(value: Any?, depth: Int = 0): String? {
        if (depth > 8) return null
        return when (value) {
            is String -> value.takeIf { it.startsWith("https://") || it.startsWith("http://") }
            is JSONArray -> (0 until value.length()).firstNotNullOfOrNull { url(value.opt(it), depth + 1) }
            is JSONObject -> listOf("url_list", "url", "playUrl", "play_url", "adaptationSet", "representation").firstNotNullOfOrNull { url(value.opt(it), depth + 1) }
            else -> null
        }
    }
}

/** Collection snapshots are account-scoped; cookies remain in WebView's private cookie store. */
class ShortVideoCollectionStore(context: Context) {
    private val directory = File(context.filesDir, "web_collections")

    private fun file(account: MusicAccount): File {
        val key = accountKey(account)
        return File(directory, "${account.platform.id}_$key.json")
    }

    private fun accountKey(account: MusicAccount) = MessageDigest.getInstance("SHA-256")
        .digest(account.userId.toByteArray()).joinToString("") { "%02x".format(it) }

    fun playlists(account: MusicAccount): List<RemotePlaylist> {
        val data = read(account)
        return WebCollectionKind.forPlatform(account.platform).mapNotNull { kind ->
            val values = data.optJSONArray(kind.key) ?: return@mapNotNull null
            val songs = (0 until values.length()).mapNotNull { index ->
                values.optJSONObject(index)?.let { song ->
                    RemoteSong(account.platform, song.getString("id"), song.getString("title"), song.optString("artist"),
                        durationMs = song.optLong("duration"), coverUrl = song.optString("cover").ifBlank { null },
                        audioUrl = song.optString("audio").ifBlank { null },
                        extra = mapOf("sourceUrl" to song.optString("source")))
                }
            }
            RemotePlaylist(account.platform, "${account.platform.id}:${accountKey(account)}:${kind.key}", name = kind.title(account.platform), songCount = songs.size,
                coverUrl = songs.firstOrNull()?.coverUrl, songs = songs, description = "从官网已读取的收藏；打开官网可继续更新")
        }
    }

    @Synchronized
    fun merge(account: MusicAccount, batches: Map<WebCollectionKind, List<RemoteSong>>) {
        val data = read(account)
        val existing = playlists(account).associateBy { it.playlistId.substringAfterLast(':') }
        batches.forEach { (kind, songs) ->
            if (songs.isEmpty()) return@forEach
            val merged = linkedMapOf<String, RemoteSong>()
            existing[kind.key]?.songs?.forEach { merged[it.songId] = it }
            songs.forEach { merged[it.songId] = it }
            data.put(kind.key, JSONArray().apply {
                merged.values.forEach { song -> put(JSONObject().apply {
                    put("id", song.songId); put("title", song.title); put("artist", song.artist)
                    put("duration", song.durationMs); put("cover", song.coverUrl.orEmpty()); put("audio", song.audioUrl.orEmpty())
                    put("source", song.extra["sourceUrl"].orEmpty())
                }) }
            })
        }
        directory.mkdirs()
        val output = android.util.AtomicFile(file(account))
        val stream = output.startWrite()
        try {
            stream.write(data.toString().toByteArray(Charsets.UTF_8))
            output.finishWrite(stream)
        } catch (error: Throwable) {
            output.failWrite(stream)
            throw error
        }
    }

    private fun read(account: MusicAccount): JSONObject = runCatching {
        android.util.AtomicFile(file(account)).openRead().bufferedReader().use { JSONObject(it.readText()) }
    }.getOrDefault(JSONObject())
}
