package com.pocket.tune.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * 汽水音乐云端歌单与音频播放解析服务。
 *
 * - 歌单与曲库协议参考 GSQZ/qishui-music-api（MIT License）；
 * - 2026-12 `/media/mget/` 缺失 `player_info` 时的 `/search/` 找回策略参考 3027375259-prog/folia-qishui-fix（MIT License）；
 * - `beta-luna.douyin.com/luna/h5/seo_track` 明文直链与分享页兜底参考 guowenye/qishui-api（MIT License）；
 * - `spade_a` / CENC MP4 本地解密播放见 [QishuiAudioDecryptor]（520Qiuyu/qishui-decrypt-tool + guowenye/qishui-api，MIT License）。
 */
internal class QishuiDataService(
    private val libraryReader: ((String, JSONObject, MusicAccount) -> JSONObject)? = null
) {
    private val auth = QishuiAuthService()
    private val clientTokenLock = Mutex()
    private val clientTokens = mutableMapOf<String, String>()

    private data class CachedPlayer(val playerInfo: JSONObject, val cachedAtMs: Long)
    private val playerInfoCache = ConcurrentHashMap<String, CachedPlayer>()

    private fun accountData(path: String, body: JSONObject, account: MusicAccount): JSONObject =
        libraryReader?.invoke(path, body, account) ?: library(path, body, account)

    suspend fun fetchUserPlaylists(account: MusicAccount): Result<List<RemotePlaylist>> = qishuiResult {
        val created = readQishuiPages(
            "", listOf("playlists", "playlist_list", "system_playlists", "special_playlists", "user_playlists", "created_playlists", "items"),
            listOf("favorite_playlist", "my_favorite_playlist", "liked_playlist", "douyin_collect_playlist")
        ) { cursor ->
            accountData("/me/playlist/", JSONObject().put("count", 100).put("cursor", cursor), account)
        }
        val collected = readQishuiPages(
            "", listOf("mixed_collections", "collections", "playlists", "playlist_list", "items")
        ) { cursor ->
            accountData(
                "/me/collection/mixed/",
                JSONObject().put("count", 100).put("cursor", cursor)
                    .put("item_types", JSONArray().put("playlist")),
                account
            )
        }
        val lists = linkedMapOf<String, RemotePlaylist>()
        val errors = mutableMapOf<Int, Exception>()
        for ((kind, page) in listOf(created, collected).withIndex()) {
            page.failure?.let { errors[kind] = it }
            for (row in page.rows) {
                val item = parsePlaylist(row, account, owned = kind == 0)
                if (item == null) {
                    errors.putIfAbsent(kind, IllegalStateException("汽水部分歌单缺少名称或标识"))
                    continue
                }
                val old = lists[item.playlistId]
                lists[item.playlistId] = old?.copy(
                    coverUrl = old.coverUrl ?: item.coverUrl,
                    songCount = maxOf(old.songCount, item.songCount),
                    sourceGid = old.sourceGid ?: item.sourceGid,
                    remoteOwnerId = old.remoteOwnerId ?: item.remoteOwnerId
                ) ?: item
            }
        }
        val fresh = lists.values.toList()
        if (errors.isNotEmpty()) throw QishuiPartialLibrary(account.key, fresh, errors.keys, errors.values.first())
        fresh
    }

    suspend fun fetchPlaylistSongs(
        playlistId: String,
        account: MusicAccount,
        ownerId: String?,
        favorite: Boolean,
        qishuiType: Int? = null
    ): Result<List<RemoteSong>> = qishuiResult {
        if (playlistId.startsWith(RADIO_PREFIX)) {
            return@qishuiResult fetchDiscoveryRadioTracks(
                radioId = playlistId.removePrefix(RADIO_PREFIX),
                batches = 3
            ).getOrThrow()
        }
        val preferredType: Any = qishuiType?.takeIf { it > 0 } ?: if (favorite) 1 else JSONObject.NULL
        val primaryStart = if (favorite || preferredType != JSONObject.NULL) "" else "0"
        suspend fun page(start: String, requestType: Any) = readQishuiPages(start, qishuiMediaArrays) { cursor ->
            // A public summary must never overwrite a signed-in account's full playlist.
            val request = JSONObject()
                .put("playlist_id", playlistId)
                .put("owner_id", ownerId.orEmpty())
                .put("count", 100)
                .put("cursor", cursor)
                .put("type", requestType)
            accountData("/playlist/detail/", request, account)
        }

        var detail = page(primaryStart, preferredType)
        // Keep the existing alternate initial cursor for genuine empty system playlist responses.
        if (detail.failure == null && detail.rows.isEmpty() && preferredType != JSONObject.NULL && preferredType != 1) {
            detail = page("", JSONObject.NULL)
        }
        if (detail.failure == null && detail.rows.isEmpty()) {
            detail = page(if (primaryStart.isEmpty()) "0" else "", preferredType)
        }
        collectLibrarySongs(detail, account)
    }

    private suspend fun collectLibrarySongs(detail: QishuiPageRows, account: MusicAccount): List<RemoteSong> {
        val order = linkedMapOf<String, QishuiMedia>()
        val songs = mutableMapOf<String, RemoteSong>()
        val sources = mutableMapOf<String, QishuiLibraryAudio>()
        var error = detail.failure
        fun accept(media: QishuiMedia) {
            val key = media.key
            val source = libraryAudio(media)
            if (!source.isEmpty) sources[key] = sources[key]?.merge(source) ?: source
            val song = parseTrack(media) ?: return
            val old = songs[key]
            songs[key] = old?.copy(
                artist = old.artist.takeUnless { it.isBlank() || it == "未知歌手" } ?: song.artist,
                album = old.album.ifBlank { song.album },
                coverUrl = old.coverUrl ?: song.coverUrl,
                durationMs = old.durationMs.takeIf { it > 0L } ?: song.durationMs
            ) ?: song.copy(
                songId = key, accountKey = account.key, extra = qishuiPlaylistExtras(media.type)
            )
        }
        for (row in detail.rows) {
            currentCoroutineContext().ensureActive()
            val media = qishuiMedia(row)
            if (media == null) {
                if (error == null) error = IllegalStateException("汽水部分曲目缺少标识")
                continue
            }
            order.putIfAbsent(media.key, media)
            accept(media)
        }
        // Hydrate ID-only rows in small batches, matching by both media type and ID, never array index.
        val missing = order.filterKeys { it !in songs }
        for (batch in missing.values.chunked(30)) {
            currentCoroutineContext().ensureActive()
            val wanted = batch.associateBy { it.key }
            val result = qishuiResult { getLibraryMedia(batch.map { it.asRequest() }, account) }
            result.getOrNull()?.forEach { item -> if (item.key in wanted) accept(item) }
            if (result.isFailure) {
                if (error == null) error = IllegalStateException("汽水曲目资料补全失败", result.exceptionOrNull())
                break
            }
        }
        currentCoroutineContext().ensureActive()
        val ordered = order.keys.mapNotNull(songs::get)
        libraryAudioCache.record(account, sources)
        if (error != null || ordered.size != order.size) {
            throw QishuiPartialSongs(account.key, ordered, error ?: IllegalStateException("汽水未返回完整的曲目资料"))
        }
        return ordered
    }

    private fun getLibraryMedia(requests: List<JSONObject>, account: MusicAccount): List<QishuiMedia> {
        val body = JSONObject().put("media_list", JSONArray(requests)).put("card_context", JSONObject())
        return qishuiMediaRows(accountData("/media/mget/", body, account)).mapNotNull(::qishuiMedia)
    }

    private val libraryAudioCache = QishuiLibraryAudioCache()

    private fun libraryAudio(media: QishuiMedia) = media.authorizedAudio(::trustedMediaUrl)

    private fun readPlainManifest(url: String): List<String> {
        val reply = JSONObject(auth.httpGet(url))
        val list = reply.optJSONObject("Result")?.optJSONObject("Data")?.optJSONArray("PlayInfoList")
            ?: reply.optJSONObject("data")?.optJSONArray("PlayInfoList")
            ?: reply.optJSONArray("PlayInfoList")
        return qishuiPlainUrls(list, ::trustedMediaUrl)
    }

    private suspend fun libraryPlayback(song: RemoteSong, account: MusicAccount, failed: String?): Result<String> =
        qishuiResult {
            if (song.platform != MusicPlatform.QISHUI || account.platform != MusicPlatform.QISHUI ||
                song.accountKey != account.key || song.extra["qishui_library"] != "1"
            ) throw AudioSourceException("请使用该歌单所属的汽水音乐账号", stopFallback = true)
            val type = song.extra["media_type"] ?: "track"
            val id = if (type == "track") song.songId else song.songId.removePrefix("$type:")
            val cached = libraryAudioCache.read(account, song.songId, refresh = failed != null)
            if (cached != null) {
                try {
                    cached.select(failed, ::readPlainManifest)?.let { return@qishuiResult it }
                } catch (e: AudioSourceException) {
                    throw e
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // A cached manifest can expire before the actual media stream.
                }
            }
            currentCoroutineContext().ensureActive()
            val request = JSONObject().put("id", id).put("type", type)
            val source = try {
                getLibraryMedia(listOf(request), account)
                    .filter { it.id == id && it.type == type }
                    .map(::libraryAudio).reduceOrNull(QishuiLibraryAudio::merge)
                    ?: QishuiLibraryAudio()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                throw AudioSourceException("汽水音乐播放信息获取失败，请稍后重试", stopFallback = true)
            }
            currentCoroutineContext().ensureActive()
            val result = source.select(failed, ::readPlainManifest)
                ?: throw AudioSourceException("汽水音乐暂未提供这首歌的完整可播音源", stopFallback = true)
            libraryAudioCache.record(account, mapOf(song.songId to source.copy(urls = listOf(result))))
            result
        }

    suspend fun fetchSongAudioUrl(songId: String, account: MusicAccount): Result<String> =
        fetchSongAudioUrl(
            song = RemoteSong(platform = MusicPlatform.QISHUI, songId = songId, title = "", artist = ""),
            account = account,
            cacheDir = null
        )

    suspend fun fetchSongAudioUrl(
        song: RemoteSong,
        account: MusicAccount,
        cacheDir: File? = null,
        failedStream: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        if (song.extra["qishui_library"] == "1" || failedStream != null) {
            return@withContext libraryPlayback(song, account, failedStream)
        }
        runCatching {
            val songId = song.songId
            val mediaType = song.extra["media_type"].orEmpty().ifBlank { "track" }

            // 第 0 层：已解密的本地缓存音频 / 歌单行自带的明文直链
            findCachedDecryptedFile(cacheDir, songId)?.let { return@runCatching it.absolutePath }
            trustedMediaUrl(song.audioUrl)?.let { return@runCatching it }

            var previewFallback: String? = null

            // 第 1 层：beta-luna.douyin.com/luna/h5/seo_track（256kbps 明文 M4A，非 VIP 曲目直接给完整版）
            if (mediaType == "track") {
                val seo = fetchSeoTrackAudio(songId, song.durationMs)
                if (seo != null) {
                    if (seo.isFullLength) return@runCatching seo.url
                    previewFallback = seo.url
                }
            }

            // 第 2 层：player_info（详情缓存 → /media/mget/ → /search/ 找回），支持明文直链与 CENC 本地解密
            var canonicalTitle = song.title
            var canonicalArtist = song.artist
            var playerInfo = getCachedPlayer(songId)

            if (playerInfo == null) {
                val mget = fetchMediaMget(songId, mediaType, account)
                if (mget != null) {
                    if (mget.title.isNotBlank()) canonicalTitle = mget.title
                    if (mget.artist.isNotBlank()) canonicalArtist = mget.artist
                    if (mget.directUrl != null) return@runCatching mget.directUrl
                    if (mget.playerInfo != null) {
                        playerInfo = mget.playerInfo
                        cachePlayer(songId, mget.playerInfo)
                    }
                }
            }

            if (playerInfo == null && mediaType == "track" && canonicalTitle.isNotBlank()) {
                playerInfo = recoverPlayerInfoViaSearch(songId, canonicalTitle, canonicalArtist, account)
                if (playerInfo != null) {
                    cachePlayer(songId, playerInfo)
                }
            }

            if (playerInfo != null) {
                // 先尝试 full（完整音频：明文优先，其次本地解密 CENC）
                resolvePlayerVariant(playerInfo.optJSONObject("full"), songId, cacheDir)?.let {
                    return@runCatching it
                }
                // 再尝试 preview
                resolvePlayerVariant(playerInfo.optJSONObject("preview"), songId, cacheDir)?.let { previewUrl ->
                    if (previewFallback == null) previewFallback = previewUrl
                }
            }

            // 第 3 层：高码率试听兜底 / 汽水分享页兜底
            if (previewFallback != null) return@runCatching previewFallback
            if (mediaType == "track") {
                fetchSharePageAudioUrl(songId)?.let { return@runCatching it }
            }

            error("该歌曲暂无可用的汽水音乐播放地址")
        }
    }

    private data class SeoAudioResult(val url: String, val isFullLength: Boolean)

    private fun fetchSeoTrackAudio(songId: String, expectedDurationMs: Long): SeoAudioResult? = runCatching {
        val url = "https://beta-luna.douyin.com/luna/h5/seo_track?track_id=${URLEncoder.encode(songId, "UTF-8")}&device_platform=web"
        val resp = HttpHelper.get(
            urlStr = url,
            headers = mapOf(
                "User-Agent" to WEB_UA,
                "Referer" to "https://music.douyin.com/"
            ),
            timeoutMs = 8_000
        )
        if (resp.code !in 200..299 || resp.body.isBlank()) return@runCatching null
        val root = JSONObject(resp.body)
        val player = root.optJSONObject("track_player")
            ?: root.optJSONObject("data")?.optJSONObject("track_player")
            ?: return@runCatching null
        val model = parseJsonObjectField(player.opt("video_model"))
        val videoDurationSec = model?.optDouble("video_duration", 0.0)
            ?.takeIf { !it.isNaN() && it > 0.0 }
            ?: player.optDouble("duration", 0.0).takeIf { !it.isNaN() && it > 0.0 }
            ?: 0.0
        val trackDurationMs = root.optJSONObject("seo_track")?.optLong("duration", 0L)
            ?.takeIf { it > 0L } ?: expectedDurationMs
        val candidateUrl = pickBestPlainAudio(model?.opt("video_list"), "main_url", "backup_url")
            ?: fetchPlainFromUrlPlayerInfo(player.text("url_player_info"))
            ?: return@runCatching null
        val actualMs = (videoDurationSec * 1000.0).toLong()
        val isFull = when {
            actualMs <= 0L -> trackDurationMs <= 0L
            trackDurationMs > 0L -> actualMs >= trackDurationMs - 12_000L
            else -> actualMs > 65_000L
        }
        SeoAudioResult(candidateUrl, isFull)
    }.getOrNull()

    private data class MgetResult(
        val playerInfo: JSONObject?,
        val directUrl: String?,
        val title: String,
        val artist: String
    )

    private suspend fun fetchMediaMget(songId: String, mediaType: String, account: MusicAccount): MgetResult? = runCatching {
        val payload = JSONObject()
            .put("media_list", JSONArray().put(JSONObject().put("id", songId).put("type", mediaType)))
            .put("card_context", JSONObject())
        val data = try {
            library("/media/mget/", payload, account)
        } catch (_: Exception) {
            catalog("/media/mget/", payload, account)
        }
        val rows = data.optJSONArray("media_list") ?: data.optJSONArray("media_entities") ?: return@runCatching null
        for (row in objects(rows)) {
            val entity = extractPrimaryMediaObject(row) ?: continue
            val base = entity.optJSONObject("base_info") ?: entity
            val id = base.text("id") ?: entity.text("id") ?: row.text("id")
            if (id != null && id != songId && rows.length() > 1) continue
            val playerInfo = entity.optJSONObject("player_info") ?: row.optJSONObject("player_info")
            val directUrl = extractDirectMediaUrl(entity) ?: extractDirectMediaUrl(row)
            val title = base.text("name") ?: base.text("title") ?: base.text("desc").orEmpty()
            val related = entity.optJSONObject("related_info")
            val artist = objects(related?.optJSONArray("artist_links")).mapNotNull { it.text("name") }
                .joinToString(" / ")
            return@runCatching MgetResult(playerInfo, directUrl, title, artist)
        }
        null
    }.getOrNull()

    /**
     * 2026-12 汽水服务端移除 `/media/mget/` 中的 `player_info` 后，
     * 按歌名+歌手请求 `/search/` 找回同 ID 曲目的 `player_info`（参考 3027375259-prog/folia-qishui-fix，MIT）。
     */
    private suspend fun recoverPlayerInfoViaSearch(
        songId: String,
        title: String,
        artist: String,
        account: MusicAccount
    ): JSONObject? {
        val queries = linkedSetOf<String>()
        val combined = "$title $artist".trim()
        if (combined.isNotBlank()) queries.add(combined)
        if (title.isNotBlank()) queries.add(title.trim())

        for (query in queries) {
            var cursor = "0"
            repeat(3) {
                currentCoroutineContext().ensureActive()
                val body = JSONObject()
                    .put("q", query)
                    .put("search_type", "track")
                    .put("cursor", cursor)
                    .put("search_id", "")
                    .put("from_search_id", "")
                    .put("search_method", "input")
                    .put("search_scene", "normal")
                    .put("scene_name", "search")
                    .put("ab_param", "")
                    .put("last_viewed_media", JSONObject())
                val data = runCatching {
                    try {
                        library("/search/", body, account)
                    } catch (_: Exception) {
                        catalog("/search/", body, account)
                    }
                }.getOrNull() ?: return@repeat

                findPlayerInfoById(data, songId)?.let { return it }

                val hasMore = data.optBoolean("has_more", false) || data.optInt("has_more", 0) == 1
                val next = data.text("next_cursor") ?: data.text("cursor")
                if (!hasMore || next == null || next == cursor) return@repeat
                cursor = next
            }
        }
        return null
    }

    private fun findPlayerInfoById(node: Any?, songId: String): JSONObject? {
        when (node) {
            is JSONObject -> {
                val directId = node.text("id") ?: node.optJSONObject("base_info")?.text("id")
                val player = node.optJSONObject("player_info")
                if (directId == songId && player != null) return player
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key == "player_info") continue
                    findPlayerInfoById(node.opt(key), songId)?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findPlayerInfoById(node.opt(i), songId)?.let { return it }
                }
            }
        }
        return null
    }

    private data class EncryptedCandidate(
        val url: String,
        val spadeA: String,
        val bitrate: Int
    )

    private fun resolvePlayerVariant(
        variantObj: JSONObject?,
        songId: String,
        cacheDir: File?
    ): String? {
        if (variantObj == null) return null
        val info = variantObj.optJSONObject("video_model_info") ?: variantObj
        val model = parseJsonObjectField(info.opt("video_model"))
        val videoListRaw = model?.opt("video_list")

        // 1) 优先取 video_model 里的明文高码率音频
        pickBestPlainAudio(videoListRaw, "main_url", "backup_url")?.let { return it }

        // 2) 拉取 url_player_info，优先取明文 PlayInfoList
        var playInfoList: JSONArray? = null
        val infoUrl = trustedMediaUrl(info.text("url_player_info"))
        if (infoUrl != null) {
            runCatching {
                val reply = JSONObject(auth.httpGet(infoUrl))
                playInfoList = reply.optJSONObject("Result")?.optJSONObject("Data")?.optJSONArray("PlayInfoList")
                    ?: reply.optJSONObject("data")?.optJSONArray("PlayInfoList")
                    ?: reply.optJSONArray("PlayInfoList")
            }
            pickBestPlainAudio(playInfoList, "MainPlayUrl", "BackupPlayUrl")?.let { return it }
        }

        // 3) 若仅提供 CENC 加密音频（spade_a / PlayAuth），下载并本地解密为明文 .m4a / .flac 后交给 ExoPlayer 播放
        if (cacheDir != null) {
            val candidates = mutableListOf<EncryptedCandidate>()
            candidates.addAll(collectEncryptedCandidates(videoListRaw, "main_url", "backup_url", "spade_a"))
            candidates.addAll(collectEncryptedCandidates(playInfoList, "MainPlayUrl", "BackupPlayUrl", "PlayAuth"))
            for (cand in candidates.sortedByDescending { it.bitrate }) {
                val decryptedFile = downloadAndDecryptCenc(songId, cand, cacheDir)
                if (decryptedFile != null) return decryptedFile.absolutePath
            }
        }
        return null
    }

    private fun fetchPlainFromUrlPlayerInfo(rawUrl: String?): String? {
        val infoUrl = trustedMediaUrl(rawUrl) ?: return null
        return runCatching {
            val reply = JSONObject(auth.httpGet(infoUrl))
            val list = reply.optJSONObject("Result")?.optJSONObject("Data")?.optJSONArray("PlayInfoList")
                ?: reply.optJSONObject("data")?.optJSONArray("PlayInfoList")
                ?: reply.optJSONArray("PlayInfoList")
            pickBestPlainAudio(list, "MainPlayUrl", "BackupPlayUrl")
        }.getOrNull()
    }

    private fun collectEncryptedCandidates(
        rows: Any?,
        primaryField: String,
        backupField: String,
        authField: String
    ): List<EncryptedCandidate> = videoEntries(rows).mapNotNull { row ->
        val url = trustedMediaUrl(row.text(primaryField))
            ?: trustedMediaUrl(row.text(backupField))
            ?: trustedMediaUrl(row.text("backup_url_1"))
            ?: return@mapNotNull null
        val encObj = row.optJSONObject("encrypt_info")
        val spade = encObj?.text("spade_a")
            ?: row.text(authField)
            ?: row.text("spade_a")
            ?: row.text("PlayAuth")
            ?: return@mapNotNull null
        val bitrate = extractBitrate(row)
        EncryptedCandidate(url, spade, bitrate)
    }

    private fun downloadAndDecryptCenc(
        songId: String,
        candidate: EncryptedCandidate,
        cacheDir: File
    ): File? = runCatching {
        val key = QishuiAudioDecryptor.decodeSpadeA(candidate.spadeA) ?: return@runCatching null
        val encryptedBytes = downloadBytes(candidate.url) ?: return@runCatching null
        val decrypted = QishuiAudioDecryptor.decryptCencMp4(encryptedBytes, key)
        if (decrypted.bytes.size < 4096) return@runCatching null

        val dir = File(cacheDir, AUDIO_CACHE_DIR).apply { mkdirs() }
        pruneAudioCache(dir)
        val safeName = songId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val target = File(dir, "$safeName${decrypted.extension}")
        val temp = File(dir, "$safeName${decrypted.extension}.tmp")
        temp.writeBytes(decrypted.bytes)
        if (!temp.renameTo(target)) {
            target.writeBytes(decrypted.bytes)
            temp.delete()
        }
        target
    }.getOrNull()

    private fun downloadBytes(urlStr: String): ByteArray? {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        try {
            conn.instanceFollowRedirects = true
            conn.connectTimeout = 15_000
            conn.readTimeout = 25_000
            conn.setRequestProperty("User-Agent", WEB_UA)
            if (conn.responseCode !in 200..299) return null
            val contentLength = conn.contentLengthLong
            if (contentLength > MAX_DECRYPT_BYTES) return null
            conn.inputStream.use { input ->
                val out = ByteArrayOutputStream(if (contentLength > 0) contentLength.toInt() else 512 * 1024)
                val buf = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_DECRYPT_BYTES) return null
                    out.write(buf, 0, read)
                }
                return out.toByteArray()
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun findCachedDecryptedFile(cacheDir: File?, songId: String): File? {
        if (cacheDir == null) return null
        val dir = File(cacheDir, AUDIO_CACHE_DIR)
        if (!dir.isDirectory) return null
        val safeName = songId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        for (ext in listOf(".flac", ".m4a")) {
            val file = File(dir, "$safeName$ext")
            if (file.isFile && file.length() > 4096L) {
                file.setLastModified(System.currentTimeMillis())
                return file
            }
        }
        return null
    }

    private fun pruneAudioCache(dir: File) {
        val files = dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") } ?: return
        if (files.size <= MAX_CACHED_AUDIO_FILES) return
        files.sortedBy { it.lastModified() }
            .take(files.size - MAX_CACHED_AUDIO_FILES + 5)
            .forEach { it.delete() }
    }

    private fun fetchSharePageAudioUrl(songId: String): String? = runCatching {
        val url = "https://music.douyin.com/qishui/share/track?track_id=${URLEncoder.encode(songId, "UTF-8")}"
        val resp = HttpHelper.get(
            urlStr = url,
            headers = mapOf("User-Agent" to WEB_UA),
            timeoutMs = 8_000
        )
        if (resp.code !in 200..299 || resp.body.isBlank()) return@runCatching null
        val marker = "_ROUTER_DATA"
        val markerIdx = resp.body.indexOf(marker)
        if (markerIdx < 0) return@runCatching null
        val eqIdx = resp.body.indexOf('=', markerIdx)
        if (eqIdx < 0) return@runCatching null
        val braceStart = resp.body.indexOf('{', eqIdx)
        val scriptEnd = resp.body.indexOf("</script>", braceStart)
        if (braceStart < 0 || scriptEnd <= braceStart) return@runCatching null
        val rawJson = resp.body.substring(braceStart, scriptEnd).trim().trimEnd(';')
        val root = JSONObject(rawJson)
        findShareAudioUrl(root)
    }.getOrNull()

    private fun findShareAudioUrl(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                val opt = node.optJSONObject("audioWithLyricsOption")
                if (opt != null) {
                    trustedMediaUrl(opt.text("url"))?.let { return it }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findShareAudioUrl(node.opt(keys.next()))?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findShareAudioUrl(node.opt(i))?.let { return it }
                }
            }
        }
        return null
    }

    private fun getCachedPlayer(songId: String): JSONObject? {
        val entry = playerInfoCache[songId] ?: return null
        return if (System.currentTimeMillis() - entry.cachedAtMs <= PLAYER_CACHE_TTL_MS) {
            entry.playerInfo
        } else {
            playerInfoCache.remove(songId)
            null
        }
    }

    private fun cachePlayer(songId: String, playerInfo: JSONObject) {
        if (playerInfoCache.size > 500) playerInfoCache.clear()
        playerInfoCache[songId] = CachedPlayer(playerInfo, System.currentTimeMillis())
    }

    private fun library(path: String, body: JSONObject, account: MusicAccount): JSONObject =
        request(path, body, account, auth.authorizedHeaders(account, path))

    private suspend fun catalog(path: String, body: JSONObject, account: MusicAccount): JSONObject {
        val device = account.extra.getValue("device_id")
        val token = clientToken(device)
        return try {
            request(path, body, account, mapOf("access-token" to token))
        } catch (e: QishuiResponseException) {
            if (e.code != 28001008) throw e
            clientTokenLock.withLock { if (clientTokens[device] == token) clientTokens.remove(device) }
            request(path, body, account, mapOf("access-token" to clientToken(device)))
        }
    }

    private suspend fun clientToken(device: String): String = clientTokenLock.withLock {
        clientTokens.getOrPut(device) {
            val url = "https://open.qishui.com${QishuiAuthService.PREFIX}/client/token/get/?" +
                auth.lunaParams(device) + "&trigger_type=cold_start"
            requireNotNull(qishuiResponseData(JSONObject(auth.httpGet(url))).text("client_token")) { "汽水音乐未返回目录凭证" }
        }
    }

    private fun request(
        path: String, body: JSONObject, account: MusicAccount, headers: Map<String, String>
    ): JSONObject {
        val device = account.extra.getValue("device_id")
        body.put("common_params", JSONObject().put("user_id", account.userId))
        val url = "https://open.douyin.com${QishuiAuthService.PREFIX}$path?${auth.lunaParams(device)}"
        return qishuiResponseData(JSONObject(auth.httpPostJson(url, body.toString(), headers)))
    }

    internal fun parsePlaylist(row: JSONObject, account: MusicAccount, owned: Boolean): RemotePlaylist? {
        val entity = row.optJSONObject("entity")
        val nested = entity?.optJSONObject("playlist_wrapper") ?: row.optJSONObject("playlist_wrapper")
        val playlist = row.optJSONObject("playlist")
            ?: row.optJSONObject("playlist_entity")
            ?: entity?.optJSONObject("playlist")
            ?: entity?.optJSONObject("playlist_entity")
            ?: nested?.optJSONObject("playlist")
            ?: row.optJSONObject("playlist_info")
            ?: entity?.takeIf { it.has("base_info") || it.has("playlist_id") }
            ?: row
        val base = playlist.optJSONObject("base_info") ?: playlist
        val id = base.qsText("playlist_id") ?: base.qsText("id") ?: playlist.qsText("playlist_id") ?: playlist.qsText("id")
            ?: return null
        val qishuiType = base.optInt("type", playlist.optInt("type", 0))
        val favorite = owned && qishuiType == 1
        // 汽水线上返回的是 base_info.title（旧代码只读 name，导致「我喜欢的音乐」变「我喜欢」，「抖音收藏的音乐」与自建歌单全部被丢弃）
        val title = base.text("title")
            ?: base.text("name")
            ?: playlist.text("title")
            ?: playlist.text("name")
            ?: if (favorite) "我喜欢的音乐" else return null

        val resourceCnt = playlist.optJSONObject("resource_cnt") ?: base.optJSONObject("resource_cnt")
        val computedCount = if (resourceCnt != null) {
            val mediaCnt = resourceCnt.optInt("media_count", 0)
            if (mediaCnt > 0) mediaCnt else {
                resourceCnt.optInt("track_cnt", 0) +
                    resourceCnt.optInt("douyin_like_video_cnt", 0) +
                    resourceCnt.optInt("ugc_video_cnt", 0) +
                    resourceCnt.optInt("mv_cnt", 0)
            }
        } else 0
        val songCount = computedCount.takeIf { it > 0 }
            ?: base.optInt("track_count", 0).takeIf { it > 0 }
            ?: base.optInt("media_count", 0).takeIf { it > 0 }
            ?: base.optInt("song_count", 0).takeIf { it > 0 }
            ?: playlist.optInt("count_tracks", 0)

        return RemotePlaylist(
            platform = MusicPlatform.QISHUI,
            playlistId = id,
            name = title,
            coverUrl = cover(playlist.optJSONObject("display_info")) ?: extractImageFromObj(playlist),
            songCount = songCount,
            isFavoriteList = favorite,
            type = if (owned) 0 else 1,
            sourceGid = if (qishuiType > 0) "$QISHUI_TYPE_PREFIX$qishuiType" else null,
            accountKey = account.key,
            remoteOwnerId = base.text("owner_id") ?: playlist.text("owner_id")
                ?: playlist.optJSONObject("owner")?.text("id")
                ?: account.userId.takeIf { owned }
        )
    }

    internal fun parseTrack(row: JSONObject): RemoteSong? = qishuiMedia(row)?.let { parseTrack(it) }

    private fun parseTrack(media: QishuiMedia): RemoteSong? {
        val target = media.entity
        val row = media.layers.last()
        val base = target.optJSONObject("base_info") ?: target
        val related = target.optJSONObject("related_info")
        val embedded = target.optJSONObject("track")
            ?: target.optJSONObject("original_track")
            ?: target.optJSONObject("music")
        val embeddedTrack = embedded?.optJSONObject("base_info") ?: embedded
        val videoObj = target.takeIf { media.type != "track" }
        val mediaType = media.type
        val id = media.id

        val artist = objects(related?.optJSONArray("artist_links")).mapNotNull { it.text("name") }
            .ifEmpty { objects(target.optJSONArray("artists")).mapNotNull { it.text("name") } }
            .ifEmpty { objects(embeddedTrack?.optJSONArray("artists")).mapNotNull { it.text("name") } }
            .joinToString(" / ")
            .ifBlank {
                target.optJSONObject("author")?.let { it.text("nickname") ?: it.text("name") }
                    ?: target.optJSONObject("owner")?.let { it.text("nickname") ?: it.text("name") }
                    ?: target.optJSONObject("creator")?.let { it.text("nickname") ?: it.text("name") }
                    ?: base.text("author_name")
                    ?: related?.optJSONObject("author_link")?.text("name")
                    ?: ""
            }

        val title = base.text("name")
            ?: base.text("title")
            ?: base.text("desc")
            ?: target.text("name")
            ?: target.text("title")
            ?: target.text("desc")
            ?: embeddedTrack?.text("name")
            ?: embeddedTrack?.text("title")
            ?: if (videoObj != null && artist.isNotBlank()) "${artist}的抖音收藏" else return null

        val album = related?.optJSONObject("album_link")?.text("name")
            ?: target.optJSONObject("album")?.text("name")
            ?: embeddedTrack?.optJSONObject("album")?.text("name")
            ?: ""

        val timing = listOfNotNull(base, target, target.optJSONObject("video_info"), embeddedTrack)
        val durationMs = timing.firstNotNullOfOrNull { it.optLong("duration_ms").takeIf { ms -> ms > 0L } }
            ?: timing.firstNotNullOfOrNull { it.optLong("duration").takeIf { d -> d > 0L } }
                ?.let { if (it < 10_000L) it * 1000L else it } ?: 0L

        val coverUrl = cover(target.optJSONObject("display_info"))
            ?: extractImageFromObj(target)
            ?: cover(row.optJSONObject("display_info"))
            ?: extractImageFromObj(embeddedTrack)

        return RemoteSong(
            platform = MusicPlatform.QISHUI,
            songId = id,
            title = title,
            artist = artist.ifBlank { "未知歌手" },
            album = album,
            durationMs = durationMs,
            coverUrl = coverUrl,
            extra = mapOf("media_type" to mediaType)
        )
    }

    private fun extractPrimaryMediaObject(row: JSONObject): JSONObject? {
        val entity = row.optJSONObject("entity")
        val media = entity?.optJSONObject("media")
        return row.optJSONObject("track_entity")
            ?: row.optJSONObject("ugc_video_entity")
            ?: row.optJSONObject("video_entity")
            ?: row.optJSONObject("mv_entity")
            ?: media?.optJSONObject("track_entity")
            ?: media?.optJSONObject("ugc_video_entity")
            ?: media?.optJSONObject("video_entity")
            ?: entity?.optJSONObject("track")
            ?: entity?.optJSONObject("ugc_video")
            ?: entity?.optJSONObject("video")
            ?: row
    }

    private fun extractDirectMediaUrl(obj: JSONObject?): String? {
        if (obj == null) return null
        for (key in listOf("audio_url", "play_url", "main_url")) {
            trustedMediaUrl(obj.text(key))?.let { return it }
        }
        val playAddr = obj.optJSONObject("play_addr") ?: obj.optJSONObject("video_info")?.optJSONObject("play_addr")
        if (playAddr != null) {
            val urls = playAddr.optJSONArray("url_list") ?: playAddr.optJSONArray("urls")
            if (urls != null) {
                for (i in 0 until urls.length()) {
                    trustedMediaUrl(urls.optString(i, ""))?.let { return it }
                }
            }
        }
        return null
    }

    /**
     * 汽水音乐官方发现页「为你推荐，每天来点新模式」电台列表（POST api.qishui.com/luna/pc/discover）。
     * 点击任一电台卡片可通过 [fetchDiscoveryRadioTracks] 获取完整可播单曲流。
     */
    internal suspend fun fetchDiscoveryRadios(): Result<List<RemotePlaylist>> = withContext(Dispatchers.IO) {
        runCatching {
            val response = HttpHelper.post(
                urlStr = "https://api.qishui.com/luna/pc/discover",
                bodyStr = "{}",
                contentType = "application/json",
                timeoutMs = 6000
            )
            check(response.code in 200..299) { "汽水音乐发现页读取失败" }
            val blocks = JSONObject(response.body).optJSONArray("blocks") ?: JSONArray()
            val radios = mutableListOf<RemotePlaylist>()
            for (b in 0 until blocks.length()) {
                val inner = blocks.optJSONObject(b)?.optJSONArray("inner_block") ?: continue
                for (i in 0 until inner.length()) {
                    val item = inner.optJSONObject(i) ?: continue
                    val resource = item.optJSONArray("resources")?.optJSONObject(0)
                    val style = resource?.optJSONObject("style")
                    val id = resource?.text("resource_id") ?: item.text("inner_block_id") ?: continue
                    val title = style?.text("title") ?: item.text("title") ?: continue
                    val desc = style?.text("desc")
                    val coverObj = style?.optJSONArray("cover_url_list")?.optJSONObject(0)
                    radios.add(
                        RemotePlaylist(
                            platform = MusicPlatform.QISHUI,
                            playlistId = "$RADIO_PREFIX$id",
                            name = title,
                            coverUrl = pcCover(coverObj),
                            songCount = 0,
                            remoteOwnerId = desc,
                            type = 0
                        )
                    )
                }
            }
            radios.distinctBy { it.playlistId }
        }
    }

    /**
     * 汽水音乐电台曲目流（POST api.qishui.com/luna/pc/feed/radio/tracks）。
     * 单次返回约 6 首，拉取 [batches] 批去重后约 12~18 首。
     */
    internal suspend fun fetchDiscoveryRadioTracks(
        radioId: String,
        batches: Int = 2
    ): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val collected = linkedMapOf<String, RemoteSong>()
            repeat(batches.coerceIn(1, 4)) {
                currentCoroutineContext().ensureActive()
                val body = JSONObject().put("radio_id", radioId).put("count", 15).toString()
                val response = HttpHelper.post(
                    urlStr = "https://api.qishui.com/luna/pc/feed/radio/tracks",
                    bodyStr = body,
                    contentType = "application/json",
                    timeoutMs = 6000
                )
                if (response.code !in 200..299) return@repeat
                val items = JSONObject(response.body).optJSONArray("items") ?: return@repeat
                for (i in 0 until items.length()) {
                    parsePcTrack(items.optJSONObject(i) ?: continue)?.let { song ->
                        collected.putIfAbsent(song.songId, song)
                    }
                }
            }
            collected.values.toList()
        }
    }

    private fun parsePcTrack(row: JSONObject): RemoteSong? {
        val track = row.optJSONObject("entity")
            ?.optJSONObject("track_wrapper")
            ?.optJSONObject("track")
            ?: return null
        val id = track.text("id") ?: return null
        val name = track.text("name") ?: return null
        val artists = objects(track.optJSONArray("artists"))
            .mapNotNull { it.text("name") }
            .joinToString(" / ")
            .ifBlank { "未知歌手" }
        val album = track.optJSONObject("album")
        return RemoteSong(
            platform = MusicPlatform.QISHUI,
            songId = id,
            title = name,
            artist = artists,
            album = album?.text("name").orEmpty(),
            durationMs = track.optLong("duration", 0L),
            coverUrl = pcCover(album?.optJSONObject("url_cover"))
        )
    }

    private fun pcCover(image: JSONObject?): String? = QishuiAuthService.extractQishuiImageUrl(image)

    private fun cover(display: JSONObject?): String? {
        if (display == null) return null
        for (key in listOf("url_cover", "cover_url", "cover", "poster_url", "url_poster", "thumb_url")) {
            QishuiAuthService.extractQishuiImageUrl(display.opt(key))?.let { return it }
        }
        return null
    }

    private fun extractImageFromObj(obj: JSONObject?): String? {
        if (obj == null) return null
        for (key in listOf("url_cover", "cover_url", "cover", "poster", "origin_cover", "dynamic_cover")) {
            QishuiAuthService.extractQishuiImageUrl(obj.opt(key))?.let { return it }
        }
        obj.optJSONObject("album")?.let { album ->
            for (key in listOf("url_cover", "cover_url", "cover")) {
                QishuiAuthService.extractQishuiImageUrl(album.opt(key))?.let { return it }
            }
        }
        return null
    }

    private fun parseJsonObjectField(raw: Any?): JSONObject? = when (raw) {
        is JSONObject -> raw
        is String -> raw.trim().takeIf { it.startsWith("{") }?.let { runCatching { JSONObject(it) }.getOrNull() }
        else -> null
    }

    private fun videoEntries(raw: Any?): List<JSONObject> = when (raw) {
        is JSONArray -> objects(raw)
        is JSONObject -> buildList {
            val keys = raw.keys()
            while (keys.hasNext()) {
                raw.optJSONObject(keys.next())?.let(::add)
            }
        }
        else -> emptyList()
    }

    private fun extractBitrate(row: JSONObject): Int {
        val meta = row.optJSONObject("video_meta")
        return row.optInt("bitrate", 0).takeIf { it > 0 }
            ?: row.optInt("Bitrate", 0).takeIf { it > 0 }
            ?: meta?.optInt("bitrate", 0)?.takeIf { it > 0 }
            ?: meta?.optInt("real_bitrate", 0)?.takeIf { it > 0 }
            ?: 0
    }

    private fun pickBestPlainAudio(rows: Any?, primaryField: String, backupField: String): String? {
        val candidates = videoEntries(rows).mapNotNull { row ->
            val encryption = row.optJSONObject("encrypt_info")
            val encMethod = row.text("EncryptionMethod").orEmpty()
            val protected = encryption?.optBoolean("encrypt") == true ||
                (encryption?.optInt("encrypt") ?: 0) != 0 ||
                encryption?.text("spade_a") != null ||
                row.text("spade_a") != null ||
                row.text("PlayAuth") != null ||
                row.optInt("Encrypt", 0) != 0 ||
                encMethod.isNotBlank()
            if (protected) return@mapNotNull null
            val url = trustedMediaUrl(row.text(primaryField))
                ?: trustedMediaUrl(row.text(backupField))
                ?: trustedMediaUrl(row.text("backup_url_1"))
                ?: return@mapNotNull null
            extractBitrate(row) to url
        }
        return candidates.maxByOrNull { it.first }?.second
    }

    private fun trustedMediaUrl(value: String?): String? {
        val raw = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val normalized = if (raw.startsWith("http://")) "https://" + raw.removePrefix("http://") else raw
        val uri = runCatching { URI(normalized) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        return normalized.takeIf {
            uri.scheme == "https" && uri.userInfo == null && (uri.port == -1 || uri.port == 443) &&
                mediaHosts.any { domain -> host == domain || host.endsWith(".$domain") }
        }
    }

    private fun objects(array: JSONArray?): List<JSONObject> =
        if (array == null) emptyList() else (0 until array.length()).mapNotNull(array::optJSONObject)

    private fun JSONObject.text(key: String): String? = optString(key, "").takeIf { it.isNotBlank() && it != "null" }

    internal companion object {
        const val RADIO_PREFIX = "radio:"
        const val QISHUI_TYPE_PREFIX = "qishui_type:"
        private const val AUDIO_CACHE_DIR = "qishui_audio"
        private const val MAX_CACHED_AUDIO_FILES = 40
        private const val MAX_DECRYPT_BYTES = 60L * 1024L * 1024L
        private const val PLAYER_CACHE_TTL_MS = 30L * 60L * 1000L
        private const val WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        val mediaHosts = setOf(
            "365yg.com", "douyinvod.com", "douyinscdn.com", "douyinpic.com",
            "bytefcdn.com", "bytecdn.cn", "bytecdntp.com", "byteicdn.com",
            "bytevod.com", "bytedanceapi.com", "ibytedtos.com", "pstatp.com",
            "snssdk.com", "bytedance.com", "bytetos.com", "volcvideo.com",
            "volccdn.com", "volces.com", "volcengineapi.com", "douyin.com",
            "iesdouyin.com", "amemv.com", "qishui.com", "zijieapi.com",
            "zjcdn.com", "vlabvod.com"
        )
    }
}
