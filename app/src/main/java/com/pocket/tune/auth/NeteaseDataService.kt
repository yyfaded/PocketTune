package com.pocket.tune.auth

import java.net.URI
import java.net.URLEncoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * 网易云音乐数据提取服务
 */
class NeteaseDataService {

    /**
     * 1. 提取用户的个人歌单（第一项恒为「我喜欢的音乐」，后面为自建与收藏歌单）
     */
    suspend fun fetchUserPlaylists(account: MusicAccount): Result<List<RemotePlaylist>> = withContext(Dispatchers.IO) {
        neteaseResult {
            val headers = accountHeaders(account)
            val list = linkedMapOf<String, RemotePlaylist>()
            val seenPages = mutableSetOf<List<Long?>>()
            var offset = 0
            repeat(500) {
                currentCoroutineContext().ensureActive()
                val url = "https://music.163.com/api/user/playlist?uid=${account.userId}&limit=$NETEASE_PLAYLIST_PAGE_SIZE&offset=$offset&includeVideo=true"
                val response = HttpHelper.get(url, headers)
                val json = JSONObject(response.body)
                check(response.code in 200..299 && json.optInt("code") == 200) { "网易云音乐歌单读取失败" }
                val rows = json.getJSONArray("playlist")
                if (rows.length() != 0) {
                    val pageIds = (0 until rows.length()).map { index ->
                        neteaseId(rows.optJSONObject(index)?.opt("id"))
                    }
                    check(seenPages.add(pageIds)) { "网易云音乐返回了重复歌单分页" }
                    for (i in pageIds.indices) {
                        val id = pageIds[i]?.toString() ?: continue
                        val item = rows.getJSONObject(i)
                        val name = item.optString("name")
                        val isOwner = item.optString("userId", account.userId) == account.userId
                        val favorite = isOwner && (item.optInt("specialType") == 5 ||
                            (offset + i == 0 && name.contains("我喜欢")))
                        list.putIfAbsent(id, RemotePlaylist(
                            platform = MusicPlatform.NETEASE, playlistId = id,
                            name = if (favorite) "我喜欢的音乐" else name,
                            coverUrl = item.optString("coverImgUrl").replace("http://", "https://").ifBlank { null },
                            songCount = item.optInt("trackCount"),
                            playCount = item.optLong("playCount"),
                            isFavoriteList = favorite, type = if (isOwner) 0 else 1
                        ))
                    }
                }
                if (!neteasePlaylistHasNextPage(json, rows.length())) return@neteaseResult list.values.toList()
                check(rows.length() > 0) { "网易云音乐歌单分页未返回数据" }
                // The server's offset counts raw rows, including overlaps and non-music records.
                offset += rows.length()
            }
            error("网易云音乐歌单超出分页上限")
        }
    }

    suspend fun fetchPlaylistSongs(playlistId: String, account: MusicAccount?): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        neteaseResult {
            val headers = accountHeaders(account)
            val id = requireNotNull(neteaseId(playlistId)) { "网易云音乐歌单 ID 无效" }
            val response = HttpHelper.get("https://music.163.com/api/v6/playlist/detail?id=$id", headers)
            val json = JSONObject(response.body)
            check(response.code in 200..299 && json.optInt("code") == 200) { "网易云音乐未返回此歌单的曲目" }
            val playlist = json.getJSONObject("playlist")
            if (account == null) {
                // Keep the existing public-chart behavior: no batch fetch for guest views.
                parseNeteaseTracks(playlist.optJSONArray("tracks") ?: JSONArray())
            } else {
                completeNeteasePlaylist(playlist) { batch ->
                    val entries = JSONArray()
                    batch.forEach { entries.put(JSONObject().put("id", it)) }
                    val query = URLEncoder.encode(entries.toString(), "UTF-8")
                    val reply = HttpHelper.get("https://music.163.com/api/v3/song/detail?c=$query", headers)
                    val body = JSONObject(reply.body)
                    check(reply.code in 200..299 && body.optInt("code") == 200) { "网易云音乐曲目详情读取失败" }
                    body.getJSONArray("songs")
                }
            }
        }
    }

    private fun accountHeaders(account: MusicAccount?): Map<String, String> = buildMap {
        put("Referer", "https://music.163.com/")
        if (account != null) {
            val pairs = account.extra.toMutableMap().apply { putIfAbsent("os", "pc") }
            put("Cookie", pairs.entries.joinToString("; ") { "${it.key}=${it.value}" })
        }
    }

    /**
     * 3. 提取网易云每日推荐 30 首歌曲（需登录凭据）
     */
    internal suspend fun fetchDiscoveryPlaylists(): Result<List<RemotePlaylist>> = withContext(Dispatchers.IO) {
        runCatching {
            val response = HttpHelper.get(
                "https://music.163.com/api/personalized/playlist?limit=12",
                accountHeaders(null),
                timeoutMs = 5000
            )
            val json = JSONObject(response.body)
            check(response.code in 200..299 && json.optInt("code") == 200) { "网易云音乐推荐歌单读取失败" }
            val rows = json.getJSONArray("result")
            (0 until rows.length()).mapNotNull { index ->
                val row = rows.optJSONObject(index) ?: return@mapNotNull null
                val id = row.optLong("id").takeIf { it > 0 } ?: return@mapNotNull null
                val title = row.optString("name").takeIf(String::isNotBlank) ?: return@mapNotNull null
                RemotePlaylist(
                    platform = MusicPlatform.NETEASE,
                    playlistId = id.toString(),
                    name = title,
                    coverUrl = row.optString("picUrl").replace("http://", "https://").ifBlank { null },
                    songCount = row.optInt("trackCount"),
                    playCount = row.optDouble("playCount", 0.0).toLong()
                )
            }.distinctBy { it.playlistId }
        }
    }

    internal suspend fun fetchDiscoveryNewSongs(limit: Int = 18): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val response = HttpHelper.get(
                "https://music.163.com/api/personalized/newsong?limit=$limit",
                accountHeaders(null),
                timeoutMs = 5000
            )
            val json = JSONObject(response.body)
            check(response.code in 200..299 && json.optInt("code") == 200) { "网易云音乐新歌速递读取失败" }
            val rows = json.optJSONArray("result") ?: JSONArray()
            val list = mutableListOf<RemoteSong>()
            for (i in 0 until rows.length()) {
                val entry = rows.optJSONObject(i) ?: continue
                val song = entry.optJSONObject("song") ?: continue
                val id = song.optLong("id").takeIf { it > 0 }?.toString() ?: continue
                val name = song.optString("name").ifBlank { entry.optString("name", "未知歌曲") }
                val dt = song.optLong("duration", song.optLong("dt", 0L))
                val artistsArr = song.optJSONArray("artists") ?: song.optJSONArray("ar")
                val artists = buildList {
                    if (artistsArr != null) {
                        for (a in 0 until artistsArr.length()) {
                            artistsArr.optJSONObject(a)?.optString("name")?.takeIf(String::isNotBlank)?.let(::add)
                        }
                    }
                }.joinToString(" / ").ifBlank { "群星" }
                val album = song.optJSONObject("album") ?: song.optJSONObject("al")
                val albumName = album?.optString("name").orEmpty()
                val picUrl = (entry.optString("picUrl").ifBlank { album?.optString("picUrl").orEmpty() })
                    .replace("http://", "https://").ifBlank { null }
                list.add(
                    RemoteSong(
                        platform = MusicPlatform.NETEASE,
                        songId = id,
                        title = name,
                        artist = artists,
                        album = albumName,
                        durationMs = dt,
                        coverUrl = picUrl
                    )
                )
            }
            list.distinctBy { it.songId }
        }
    }

    suspend fun fetchDailyRecommendSongs(
        account: MusicAccount,
        fallbackToTopList: Boolean = true
    ): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://music.163.com/api/v3/discovery/recommend/songs"
            val cookieHeader = account.extra.entries.joinToString("; ") { "${it.key}=${it.value}" }

            val response = HttpHelper.post(
                urlStr = url,
                headers = mapOf(
                    "Cookie" to cookieHeader,
                    "Referer" to "https://music.163.com/"
                )
            )

            val json = JSONObject(response.body)
            val data = json.optJSONObject("data") ?: JSONObject()
            val dailySongs = data.optJSONArray("dailySongs") ?: JSONArray()

            val parsed = parseNeteaseTracks(dailySongs)
            if (parsed.isNotEmpty() || !fallbackToTopList) {
                parsed
            } else {
                // 未登录 / 接口限流时用热歌榜兜底，避免「为你推荐」整页空白
                fetchTopList("3778678").getOrNull().orEmpty().take(30)
            }
        }
    }

    /**
     * 4. 提取网易云私人 FM 音乐流
     */
    suspend fun fetchPrivateFmSongs(account: MusicAccount): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://music.163.com/api/v1/radio/get"
            val cookieHeader = account.extra.entries.joinToString("; ") { "${it.key}=${it.value}" }

            val response = HttpHelper.post(
                urlStr = url,
                headers = mapOf(
                    "Cookie" to cookieHeader,
                    "Referer" to "https://music.163.com/"
                )
            )

            val json = JSONObject(response.body)
            val data = json.optJSONArray("data") ?: JSONArray()

            parseNeteaseTracks(data)
        }
    }

    /**
     * 5. 提取网易云官方排行榜（热歌榜: 3778678, 飙升榜: 19723756, 新歌榜: 3779629）
     */
    suspend fun fetchTopList(topId: String = "3778678"): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        fetchPlaylistSongs(topId, null)
    }

/** Fetch a fresh full-length stream for this song through the existing provider endpoint. */
    suspend fun fetchSongAudioUrl(
        songId: String,
        account: MusicAccount?,
        failedStream: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        neteaseResult {
            val id = requireNotNull(neteaseId(songId)) { "网易云音乐曲目 ID 无效" }
            val url = "https://music.163.com/api/song/enhance/player/url/v1"
            val headers = accountHeaders(account)
            for ((level, format) in listOf("exhigh" to "flac", "higher" to "mp3", "standard" to "mp3")) {
                currentCoroutineContext().ensureActive()
                val body = "ids=%5B%22$id%22%5D&level=$level&encodeType=$format"
                val response = HttpHelper.post(url, bodyStr = body, headers = headers)
                when (val reply = neteaseStreamReply(response.code, response.body, id, failedStream)) {
                    is NeteaseStreamReply.Playable -> return@neteaseResult reply.url
                    is NeteaseStreamReply.Blocked -> throw AudioSourceException(reply.message, stopFallback = true)
                    NeteaseStreamReply.TryOtherQuality -> Unit
                }
            }
            throw AudioSourceException("网易云音乐未提供这首歌的完整播放音源", stopFallback = true)
        }
    }
}

private const val NETEASE_PLAYLIST_PAGE_SIZE = 100

private fun neteaseId(value: Any?): Long? =
    value?.toString()?.toLongOrNull()?.takeIf { it > 0 }

private inline fun <T> neteaseResult(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failure: Exception) {
    Result.failure(failure)
}

internal fun neteasePlaylistHasNextPage(root: JSONObject, rawPageSize: Int): Boolean =
    root.optBoolean("more", rawPageSize >= NETEASE_PLAYLIST_PAGE_SIZE)

internal suspend fun completeNeteasePlaylist(
    playlist: JSONObject,
    loadDetails: suspend (List<Long>) -> JSONArray
): List<RemoteSong> {
    val trackRows = playlist.optJSONArray("tracks")
    val embedded = parseNeteaseTracks(trackRows ?: JSONArray())
    val knownIds = playlist.optJSONArray("trackIds")?.let { rows ->
        (0 until rows.length()).mapNotNull { i ->
            val row = rows.opt(i)
            neteaseId(if (row is JSONObject) row.opt("id") else row)
        }.distinct()
    }.orEmpty()
    if (knownIds.isEmpty()) {
        check(embedded.isNotEmpty() || (trackRows != null && trackRows.length() == 0 && playlist.optInt("trackCount") <= 0)) {
            "网易云音乐未返回此歌单的曲目标识"
        }
        return embedded.distinctBy { it.songId }
    }

    val byId = embedded.associateByTo(mutableMapOf()) { it.songId.toLong() }
    suspend fun fillMissing(batchSize: Int) {
        val missing = knownIds.filterNot { it in byId }
        for (batch in missing.chunked(batchSize)) {
            currentCoroutineContext().ensureActive()
            val requested = batch.toHashSet()
            for (song in parseNeteaseTracks(loadDetails(batch))) {
                val id = song.songId.toLong()
                if (id in requested) byId.putIfAbsent(id, song)
            }
        }
    }
    // Keep encoded GET requests short even with large 64-bit IDs. A successful but
    // incomplete detail response gets a smaller, bounded retry for only missing IDs.
    fillMissing(40)
    fillMissing(12)

    val ordered = knownIds.map { id ->
        byId[id] ?: RemoteSong(
            platform = MusicPlatform.NETEASE,
            songId = id.toString(),
            title = "暂未取得曲目信息",
            artist = "网易云音乐"
        )
    }
    // Some rows can have valid embedded metadata but no matching entry in a partial ID list.
    // Only retain these genuine detail rows if the advertised complete ID count isn't present.
    val reportedCount = playlist.optInt("trackCount", -1)
    if (reportedCount > ordered.size) {
        val ids = knownIds.toHashSet()
        return ordered + embedded.filterNot { it.songId.toLong() in ids }.distinctBy { it.songId }
    }
    return ordered
}

internal sealed interface NeteaseStreamReply {
    data class Playable(val url: String) : NeteaseStreamReply
    data class Blocked(val message: String) : NeteaseStreamReply
    data object TryOtherQuality : NeteaseStreamReply
}

internal fun neteaseStreamReply(
    httpCode: Int,
    body: String,
    songId: Long,
    failedStream: String? = null
): NeteaseStreamReply {
    fun deny(code: Int): NeteaseStreamReply.Blocked? = when (code) {
        401 -> NeteaseStreamReply.Blocked("网易云音乐登录状态已失效，请重新登录")
        403, 451 -> NeteaseStreamReply.Blocked("网易云音乐不允许当前账号播放这首歌")
        429 -> NeteaseStreamReply.Blocked("网易云音乐请求过于频繁，请稍后重试")
        in 500..599 -> NeteaseStreamReply.Blocked("网易云音乐音源暂时未能加载，请稍后重试")
        else -> null
    }

    deny(httpCode)?.let { return it }
    if (httpCode !in 200..299) return NeteaseStreamReply.TryOtherQuality
    val root = try {
        JSONObject(body)
    } catch (_: org.json.JSONException) {
        return NeteaseStreamReply.Blocked("网易云音乐返回了无效的音源响应")
    }
    val rootCode = root.optInt("code", 200)
    deny(rootCode)?.let { return it }
    if (rootCode != 200) return NeteaseStreamReply.TryOtherQuality
    val rows = root.optJSONArray("data") ?: return NeteaseStreamReply.TryOtherQuality
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        if (neteaseId(row.opt("id")) != songId) continue
        val code = row.optInt("code", 200)
        deny(code)?.let { return it }
        // Do not mistake the provider's audibly truncated trial stream for the full track.
        if (code != 200 || !row.isNull("freeTrialInfo")) continue
        val url = (row.opt("url") as? String)?.trim().orEmpty()
        if (url.isBlank() || url == failedStream) continue
        val uri = runCatching { URI(url) }.getOrNull() ?: continue
        if (uri.scheme?.lowercase() !in listOf("https", "http") || uri.host.isNullOrBlank() || uri.userInfo != null) continue
        // Keep the provider-issued URL intact, including its input scheme and signed query.
        return NeteaseStreamReply.Playable(url)
    }
    return NeteaseStreamReply.TryOtherQuality
}

private fun parseNeteaseTracks(tracks: JSONArray): List<RemoteSong> {
    val list = mutableListOf<RemoteSong>()
    for (i in 0 until tracks.length()) {
        val item = tracks.optJSONObject(i) ?: continue
        val id = neteaseId(item.opt("id"))?.toString() ?: continue
        val name = item.optString("name", "未知歌曲")
        val dt = item.optLong("dt", item.optLong("duration", 0L))

        val arArray = item.optJSONArray("ar") ?: item.optJSONArray("artists")
        val artists = mutableListOf<String>()
        if (arArray != null) {
            for (a in 0 until arArray.length()) {
                artists.add(arArray.optJSONObject(a)?.optString("name", "").orEmpty())
            }
        }
        val artistStr = artists.filter { it.isNotBlank() }.joinToString(" / ").ifBlank { "群星" }

        val al = item.optJSONObject("al") ?: item.optJSONObject("album")
        val albumName = al?.optString("name", "").orEmpty()
        val picUrl = al?.optString("picUrl", "").orEmpty().replace("http://", "https://")

        list.add(
            RemoteSong(
                platform = MusicPlatform.NETEASE,
                songId = id,
                title = name,
                artist = artistStr,
                album = albumName,
                durationMs = dt,
                coverUrl = picUrl.ifBlank { null }
            )
        )
    }
    return list
}
