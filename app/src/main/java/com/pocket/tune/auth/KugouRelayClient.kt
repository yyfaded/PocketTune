package com.pocket.tune.auth

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * KA Music 中转服务器客户端（https://music.api.hoilai.cn）。
 *
 * 来源：KA Music / kgka_Music_hl（Flutter 酷狗客户端，README 标注 MIT、作者声明仅供
 * 学习交流勿商用 —— 本项目按非商用学习用途对接其公开服务器接口，已注明出处，
 * 见《已采用开源项目名单》第 16 项）。
 *
 * 架构：该服务器把酷狗官方协议（登录态/签名/播放直链解析）全部做在服务端，
 * 客户端只走干净的 REST。PocketTune 自己登录拿到官方 token 后，
 * 用 `POST /login/token?token=&userid=` 一次性换取中转会话即可。
 *
 * 用途（用户 2026-10-31）：歌单列表与歌曲直链的**首选来源**，
 * 失败时回落到 PocketTune 自有的酷狗官方网关（两层兜底）。
 */
object KugouRelayClient {

    private const val BASE = "https://music.api.hoilai.cn"
    private const val CONNECT_TIMEOUT = 8000
    private const val READ_TIMEOUT = 15000

    @Volatile
    private var appContext: Context? = null

    /** 在 Application.onCreate 里调用一次（存 ApplicationContext）。 */
    fun init(context: Context) {
        appContext = context.applicationContext
        // Retire the single shared relay credential left by older versions.
        context.getSharedPreferences("kugou_relay_session", Context.MODE_PRIVATE).edit().clear().apply()
    }

    /** 中转歌单（/user/playlist 条目）。type 已编码分区：0 自建 / 1 收藏歌单 / 2 收藏专辑 / 3 我喜欢。 */
    data class RelayPlaylist(
        val id: String,
        val globalCollectionId: String?,
        val listId: String?,
        val name: String,
        val coverUrl: String?,
        val songCount: Int,
        val type: Int,
        val isLiked: Boolean
    )

    /** 中转歌曲（/playlist/track/all 条目）。 */
    data class RelayTrack(
        val hash: String,
        val albumAudioId: String,
        val name: String,
        val singer: String,
        val albumId: String?,
        val coverUrl: String?,
        val durationMs: Long
    )

    /** 会话换取结果。 */
    private class RelaySession(
        val token: String,
        val userId: String,
        val t1: String?,
        @Volatile var sessionId: String? = null,
        val renewedAt: Long = 0L
    )

    private class AccountRelaySession {
        val mutex = Mutex()
        var sourceToken: String? = null
        var session: RelaySession? = null
        var rejectedSession: RelaySession? = null
        var lastAttempt = 0L
    }

    private val sessions = java.util.concurrent.ConcurrentHashMap<MusicAccountKey, AccountRelaySession>()
    private val sessionStoreLock = Any()
    @Volatile private var audioVerificationUntil = 0L

    private fun storedSessions() =
        appContext?.getSharedPreferences("pocket_tune_kugou_relay_accounts", Context.MODE_PRIVATE)

    private fun tokenFingerprint(token: String): String =
        MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun encodeStoredSession(sourceToken: String, session: RelaySession): String = JSONObject()
        .put("renewedAt", session.renewedAt)
        .put("source", tokenFingerprint(sourceToken))
        .put("userid", session.userId)
        .put("token", session.token)
        .put("t1", session.t1)
        .put("sessionId", session.sessionId)
        .toString()

    private fun decodeStoredSession(raw: String, account: MusicAccount): RelaySession? = runCatching {
        val json = JSONObject(raw)
        if (json.optString("source") != tokenFingerprint(account.token) ||
            json.optString("userid") != account.userId) return@runCatching null
        val token = json.optString("token").takeIf { it.isNotBlank() && it != "null" }
            ?: return@runCatching null
        RelaySession(
            token, account.userId,
            json.optString("t1").takeIf { it.isNotBlank() && it != "null" },
            json.optString("sessionId").takeIf { it.isNotBlank() && it != "null" },
            json.optLong("renewedAt", 0L)
        )
    }.getOrNull()

    private suspend fun sessionFor(account: MusicAccount, rejected: RelaySession? = null): RelaySession? {
        if (appContext == null || account.platform != MusicPlatform.KUGOU || account.token.isBlank()) return null
        val state = sessions.computeIfAbsent(account.key) { AccountRelaySession() }
        return state.mutex.withLock {
            if (sessions[account.key] !== state) return@withLock null
            if (rejected != null && state.sourceToken != account.token) return@withLock null
            if (state.sourceToken != account.token) {
                synchronized(sessionStoreLock) {
                    if (sessions[account.key] !== state) return@withLock null
                    state.sourceToken = account.token
                    state.session = storedSessions()?.getString(account.userId, null)
                        ?.let { decodeStoredSession(it, account) }
                }
                state.rejectedSession = null
                state.lastAttempt = 0L
            }
            val current = state.session
            if (rejected != null && current === rejected) state.rejectedSession = rejected
            // Revalidate older sessions on demand, including those saved by older builds.
            // A network outage must not discard an otherwise usable login.
            val usable = current?.takeUnless { it === state.rejectedSession }
            if (usable != null && isFresh(usable.renewedAt, System.currentTimeMillis())) {
                return@withLock usable
            }
            val now = SystemClock.elapsedRealtime()
            if (state.lastAttempt != 0L && now - state.lastAttempt < 60_000L) return@withLock usable
            state.lastAttempt = now
            val fresh = runCatching {
                // Reuse a still-valid login only for scheduled refresh. Explicitly
                // rejected relay state must not be sent again on the next login.
                exchangeSession(account, usable)
            }.onFailure { error ->
                val reason = if (error is RelayHttpException) "HTTP " + error.code else error.javaClass.simpleName
                android.util.Log.w("KugouRelay", "session exchange failed: " + reason)
            }.getOrNull() ?: return@withLock usable

            synchronized(sessionStoreLock) {
                if (sessions[account.key] !== state) return@withLock null
                state.session = fresh
                state.rejectedSession = null
                if (current == null) state.lastAttempt = 0L
                // Persist the returned credentials before playback uses them. Killing the
                // process must not fall back to the original login token on the next launch.
                if (storedSessions()?.edit()
                        ?.putString(account.userId, encodeStoredSession(account.token, fresh))
                        ?.commit() == false) {
                    android.util.Log.w("KugouRelay", "session could not be saved")
                }
                fresh
            }
        }
    }

    internal fun isFresh(renewedAt: Long, now: Long): Boolean =
        renewedAt > 0L && now - renewedAt in 0L until 12 * 60 * 60_000L

    private fun exchangeSession(account: MusicAccount, previous: RelaySession?): RelaySession {
        val token = previous?.token ?: account.token
        val query = "token=" + URLEncoder.encode(token, "UTF-8") +
            "&userid=" + URLEncoder.encode(account.userId, "UTF-8")
        var sessionId: String? = null
        val root = postJson("/login/token", query, null, previous) { sessionId = it }
        check(!loginExpired(root) && root.optInt("status", 1) != 0 && root.optInt("error_code") == 0) {
            "Relay login not accepted"
        }
        val data = root.optJSONObject("data") ?: root
        val freshToken = data.optString("token").ifBlank { root.optString("token") }
        check(freshToken.isNotBlank() && freshToken != "null") { "Relay login did not return a token" }
        val userId = data.optString("userid").ifBlank { root.optString("userid", account.userId) }
        check(userId == account.userId) { "Relay login returned a different account" }
        return RelaySession(
            token = freshToken,
            userId = userId,
            t1 = data.optString("t1").ifBlank { root.optString("t1") }.takeIf { it.isNotBlank() && it != "null" }
                ?: previous?.t1,
            sessionId = sessionId?.takeIf { it.isNotBlank() } ?: previous?.sessionId,
            renewedAt = System.currentTimeMillis()
        )
    }

    // Retry a failed request only on explicit expiry, never for an empty list,
    // verification, missing rights or a network error.
    internal fun loginExpired(json: JSONObject): Boolean {
        val data = json.optJSONObject("data")
        val levels = listOfNotNull(json, data)
        if (levels.any { it.optInt("error_code") == 20028 || it.optInt("errcode") == 20028 || it.optInt("code") == 20028 }) return false
        return levels.any { obj ->
            listOf("code", "status", "errcode", "error_code").any { obj.optInt(it) == 401 } ||
                listOf("msg", "message", "error", "error_msg", "errmsg").any { key ->
                    val reason = obj.optString(key, "").lowercase()
                    reason.contains("登录状态已过期") || reason.contains("登录状态已失效") ||
                        reason.contains("登录状态过期") || reason.contains("登录失效") ||
                        reason.contains("未登录") || reason.contains("登录已过期") || reason.contains("登录已失效") ||
                        reason.contains("登录状态失效") || reason.contains("登录过期") ||
                        reason.contains("请重新登录") || reason.contains("token expired") ||
                        reason.contains("session expired") || reason.contains("token已过期")
                }
        }
    }

    private suspend fun <T> withLoginRetry(account: MusicAccount?, request: (RelaySession?) -> T): T? {
        val current = account?.let { sessionFor(it) ?: return null }
        return try {
            request(current)
        } catch (e: RelayHttpException) {
            if (e.code != 401 || account == null || current == null) return null
            val renewed = sessionFor(account, rejected = current) ?: return null
            try {
                request(renewed)
            } catch (_: RelayHttpException) {
                null
            }
        }
    }

    /** KA Music 的私人 FM：仅红心和小众共用此接口，场景电台不使用它。 */
    suspend fun personalFm(mode: String, account: MusicAccount?): List<RemoteSong>? = withContext(Dispatchers.IO) {
        if (appContext == null || account?.platform != MusicPlatform.KUGOU || account.token.isBlank()) return@withContext null
        try {
            val root = withLoginRetry(account) { session ->
                getJson("/personal/fm", mapOf("mode" to mode, "songPoolId" to "0"), session)
            } ?: return@withContext null
            if (root.optInt("status", 1) == 0 || root.optInt("error_code", 0) != 0) return@withContext null
            KugouSongParser.list(root, "radio.relay.$mode").takeIf { it.isNotEmpty() }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    fun clearSession(key: MusicAccountKey) {
        synchronized(sessionStoreLock) {
            sessions.remove(key)
            storedSessions()?.edit()?.remove(key.userId)?.apply()
        }
    }

    /**
     * 拉用户歌单（含自建 + 收藏歌单 + 我喜欢）。失败返回 null（调用方回落自有协议）。
     * type 分区编码：0 自建 / 1 收藏歌单 / 2 收藏专辑 / 3 我喜欢
     * （分类规则照搬 KA Music models/music_models.dart:262-296）。
     */
    suspend fun userPlaylists(account: MusicAccount): List<RelayPlaylist>? = withContext(Dispatchers.IO) {
        val all = linkedMapOf<String, RelayPlaylist>()
        try {
            var page = 1
            while (true) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val root = withLoginRetry(account) { session ->
                    getJson("/user/playlist", mapOf("page" to page.toString(), "pagesize" to "30"), session)
                } ?: return@withContext null
                val json = root.optJSONObject("data") ?: root
                if (json.optInt("status", 1) == 0 || json.optInt("error_code", 0) != 0) return@withContext null
                val currentUserId = json.optString("userid", account.userId)
                if (currentUserId != account.userId) return@withContext null
                val info = json.optJSONArray("info") ?: return@withContext null
                val sizeBefore = all.size
                for (entry in parsePlaylists(info, currentUserId)) all[entry.listId ?: entry.id] = entry
                if (info.length() < 30 || all.size >= json.optInt("list_count", Int.MAX_VALUE)) break
                if (all.size == sizeBefore) return@withContext null
                page++
            }
            all.values.toList().takeIf { it.isNotEmpty() }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun parsePlaylists(info: JSONArray, currentUserId: String): List<RelayPlaylist> {
        fun JSONObject.idOrNull(field: String) = optString(field, "").trim()
            .takeUnless { it.isBlank() || it == "null" || it == "0" }
        val list = mutableListOf<RelayPlaylist>()
        for (i in 0 until info.length()) {
            val item = info.optJSONObject(i) ?: continue
            val name = item.optString("name")
            val isDef = item.optInt("is_def", item.optInt("is_default", -1))
            val rawType = item.optInt("type", -1)
            val sourceGid = item.idOrNull("list_create_gid")
            val sourceListId = item.idOrNull("list_create_listid")
            val createUserId = item.idOrNull("list_create_userid")
            val isLiked = isDef == 2 || name.trim() == "我喜欢"
            val noCollectionSource = sourceGid.isNullOrEmpty() && sourceListId.isNullOrEmpty()
            val isCollectedAlbum = !isLiked && noCollectionSource
            val isCreated = !isCollectedAlbum && (
                rawType == 0 || isDef == 0 || isDef == 1 ||
                    (currentUserId.isNotEmpty() && createUserId == currentUserId)
                )
            val id = item.idOrNull("global_collection_id") ?: sourceGid ?: item.idOrNull("listid") ?: continue
            val zoneType = when {
                isLiked -> 3
                isCollectedAlbum -> 2
                isCreated -> 0
                else -> 1
            }
            list.add(
                RelayPlaylist(
                    id = id,
                    globalCollectionId = item.idOrNull("global_collection_id"),
                    listId = item.idOrNull("listid"),
                    name = name,
                    coverUrl = item.optString("pic").replace("{size}", "400").takeIf { it.isNotEmpty() },
                    songCount = item.optInt("count", 0),
                    type = zoneType,
                    isLiked = isLiked
                )
            )
        }
        return list
    }

    /**
     * 解析单个中转歌曲（对标 KA Music models/music_models.dart:677-707 与 parseArtists）。
     * 1) 优先解析 mixsongid、album_audio_id、audio_id
     * 2) 深度解析 singerinfo / authors 数组，提取真实的歌手姓名（绝对过滤纯数字 ID）
     * 3) 剥离歌名前缀中的歌手名（如 "周杰伦 - 晴天" -> 歌名 "晴天"，歌手 "周杰伦"）
     * 4) 提取完整封面与真实毫秒时长
     */
    fun parseRelayTrack(o: JSONObject): RelayTrack? {
        val hash = KugouSongParser.fileHash(o) ?: return null
        val albumAudioId = KugouSongParser.audioId(o).orEmpty()

        val rawTitle = listOf(
            o.optString("name"),
            o.optString("songname"),
            o.optString("audio_name"),
            o.optString("FileName")
        ).firstOrNull { it.isNotBlank() }.orEmpty()

        // 1. 从 singerinfo / authors / author / singers 数组提取歌手真实姓名（杜绝纯数字作者 ID）
        val artistList = mutableListOf<String>()
        for (key in listOf("singerinfo", "authors", "author", "singers", "Singers")) {
            val arr = o.optJSONArray(key) ?: continue
            for (j in 0 until arr.length()) {
                val item = arr.optJSONObject(j) ?: continue
                val aName = listOf(
                    item.optString("name"),
                    item.optString("author_name"),
                    item.optString("SingerName"),
                    item.optString("singername"),
                    item.optString("singer_name")
                ).firstOrNull { it.isNotBlank() && !it.all(Char::isDigit) }
                if (!aName.isNullOrBlank() && aName !in artistList) {
                    artistList.add(aName)
                }
            }
        }

        var singer = if (artistList.isNotEmpty()) {
            artistList.joinToString(" / ")
        } else {
            listOf(
                o.optString("singername"),
                o.optString("SingerName"),
                o.optString("author_name").takeUnless { it.all(Char::isDigit) }
            ).firstOrNull { !it.isNullOrBlank() }.orEmpty()
        }

        // 2. 若仍为空或纯数字，从 "歌手 - 歌名" 格式提取
        if ((singer.isBlank() || singer.all(Char::isDigit)) && rawTitle.contains(" - ")) {
            singer = rawTitle.substringBefore(" - ").trim()
        }
        if (singer.all(Char::isDigit)) singer = ""

        // 3. 剥离标题前的歌手前缀
        var title = if (singer.isNotBlank() && rawTitle.startsWith("$singer - ", ignoreCase = true)) {
            rawTitle.substring("$singer - ".length).trim()
        } else if (singer.isNotBlank() && rawTitle.startsWith("$singer-", ignoreCase = true)) {
            rawTitle.substring("$singer-".length).trim()
        } else {
            rawTitle
        }
        if (title.isBlank()) title = rawTitle.ifBlank { "未知歌曲" }

        val albumInfo = o.optJSONObject("albuminfo") ?: o.optJSONObject("album_info")
        val albumId = KugouSongParser.albumId(o)

        val rawCover = listOf(
            o.optString("cover"),
            albumInfo?.optString("sizable_cover").orEmpty(),
            albumInfo?.optString("cover").orEmpty(),
            o.optString("pic")
        ).firstOrNull { it.isNotBlank() }

        val coverUrl = rawCover?.replace("{size}", "240")?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        val durationMs = (o.optLong("timelen", 0L).takeIf { it > 0 } ?: (o.optLong("duration", 0L) * 1000L))

        return RelayTrack(
            hash = hash,
            albumAudioId = albumAudioId,
            name = title,
            singer = singer.ifBlank { "未知歌手" },
            albumId = albumId,
            coverUrl = coverUrl,
            durationMs = durationMs
        )
    }

    /** 拉歌单歌曲的**单页**（200/条）。返回 (歌曲, 是否还有下一页)；失败返回 null。 */
    suspend fun playlistTrackPage(id: String, page: Int, account: MusicAccount?): Pair<List<RelayTrack>, Boolean>? =
        withContext(Dispatchers.IO) {
            try {
                val json = withLoginRetry(account) { session ->
                    getJson("/playlist/track/all", mapOf(
                        "id" to id, "page" to page.toString(), "pagesize" to "200"
                    ), session)
                } ?: return@withContext null
                parsePlaylistPage(json)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

    internal fun parsePlaylistPage(json: JSONObject): Pair<List<RelayTrack>, Boolean>? {
        if (json.optInt("status", 1) == 0 || json.optInt("error_code", 0) != 0) return null
        val data = json.optJSONObject("data") ?: json
        if (data.optInt("status", 1) == 0 || data.optInt("error_code", 0) != 0) return null
        val items = data.optJSONArray("songs") ?: json.optJSONArray("songs") ?: return null
        val tracks = (0 until items.length()).mapNotNull { items.optJSONObject(it)?.let(::parseRelayTrack) }
        if (items.length() > 0 && tracks.isEmpty()) return null
        return tracks to (items.length() >= 200)
    }

    /**
     * 分页拉歌单全部歌曲（200/页，循环到空）。失败返回 null。
     * [id] 与 KA Music 一致：global_collection_id 优先（collection_3_<uid>_<listid>_0）。
     */
    suspend fun playlistTracks(id: String, account: MusicAccount?, onProgress: (Int) -> Unit = {}): List<RelayTrack>? =
        withContext(Dispatchers.IO) {
            if (appContext == null) return@withContext null
            val all = mutableListOf<RelayTrack>()
            val seen = HashSet<List<RelayTrack>>()
            var page = 1
            while (true) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val (tracks, more) = playlistTrackPage(id, page, account) ?: return@withContext null
                if (more && !seen.add(tracks)) return@withContext null
                all.addAll(tracks)
                onProgress(all.size)
                if (!more) break
                page++
            }
            all
        }

    internal fun extractUrlFromJson(json: JSONObject, failedStream: String? = null): String? {
        return kugouStreamUrl(json, failedStream)
    }

    /** Fill missing numeric IDs by exact recording hash, never by a title search. */
    internal fun matchingAudioId(json: JSONObject, hash: String): Long? {
        if (hash.isBlank() || json.optInt("status", 1) == 0 || json.optInt("error_code") != 0) return null
        val data = json.optJSONArray("data") ?: return null
        for (i in 0 until data.length()) {
            val row = data.optJSONObject(i) ?: continue
            if (!row.optString("hash").equals(hash, ignoreCase = true)) continue
            val id = row.optLong("album_audio_id")
            if (id > 0L) return id
        }
        return null
    }

    private val audioIds = object : LinkedHashMap<String, Long>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?) = size > 512
    }

    internal suspend fun lookupAudioId(hash: String): Long? = withContext(Dispatchers.IO) {
        if (appContext == null || !hash.matches(Regex("[0-9A-Fa-f]{32}"))) return@withContext null
        val key = hash.uppercase()
        synchronized(audioIds) { audioIds[key] }?.let { return@withContext it }
        val json = try {
            getJson("/privilege/lite", mapOf("hash" to key), null)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            return@withContext null
        }
        matchingAudioId(json, key)?.also { synchronized(audioIds) { audioIds[key] = it } }
    }

    /**
     * 播放直链（中转优先，对标 KA Music / kgka_Music_hl）。
     * 依次尝试：
     *   1) quality="320" + album_audio_id + album_id
     *   2) quality="128" + album_audio_id (KA Music 默认标准音质降级)
     *   3) quality="128" 仅 hash (避免 album_audio_id 不匹配拦截)
     *   4) /user/cloud/url 云盘歌曲兜底 (针对收藏在歌单里的云盘歌曲)
     */
    suspend fun songUrl(
        hash: String,
        albumAudioId: String? = null,
        albumId: String? = null,
        songTitle: String? = null,
        quality: String = "128",
        account: MusicAccount? = null,
        failedStream: String? = null
    ): String? = withContext(Dispatchers.IO) {
        if (appContext == null || hash.isBlank() || android.os.SystemClock.elapsedRealtime() < audioVerificationUntil) {
            android.util.Log.w("KugouRelay", "song URL skipped: " + when {
                appContext == null -> "not_initialized"
                hash.isBlank() -> "missing_hash"
                else -> "cooldown"
            })
            return@withContext null
        }
        withLoginRetry(account) { session ->
            if (failedStream != null) {
                // A second address may already be available in the returned CDN list.
                querySongUrl(session, hash, quality, albumAudioId, albumId, failedStream)
            } else resolveSongUrl(session, hash, albumAudioId, albumId, songTitle, quality)
        }
    }

    private fun resolveSongUrl(
        session: RelaySession?,
        hash: String,
        albumAudioId: String?,
        albumId: String?,
        songTitle: String?,
        quality: String
    ): String? {
        // 1. 优先尝试 128k 标准音质（KA Music 官方默认音质，覆盖率与稳定性最高）
        var directUrl = querySongUrl(session, hash, quality = quality, albumAudioId = albumAudioId, albumId = albumId)

        // 2. 若请求非 320 且标准音质未果，尝试 320k 高品音质
        if (directUrl.isNullOrBlank() && quality != "320" && android.os.SystemClock.elapsedRealtime() >= audioVerificationUntil) {
            directUrl = querySongUrl(session, hash, quality = "320", albumAudioId = albumAudioId, albumId = albumId)
        }

        // 3. 尝试纯 hash 查询（不带 album_audio_id，防止酷狗版本号混淆拦截）
        if (directUrl.isNullOrBlank() && !albumAudioId.isNullOrBlank() && android.os.SystemClock.elapsedRealtime() >= audioVerificationUntil) {
            directUrl = querySongUrl(session, hash, quality = "128", albumAudioId = null, albumId = null)
        }

        // 4. 云盘直链兜底
        if (directUrl.isNullOrBlank() && session != null && android.os.SystemClock.elapsedRealtime() >= audioVerificationUntil) {
            directUrl = queryCloudSongUrl(session, hash, albumAudioId, songTitle)
        }

        android.util.Log.w("KugouRelay", "song URL result: " + if (directUrl.isNullOrBlank()) "empty" else "available")
        return directUrl
    }

    private fun querySongUrl(
        session: RelaySession?,
        hash: String,
        quality: String,
        albumAudioId: String?,
        albumId: String?,
        failedStream: String? = null
    ): String? = runCatching {
        val params = mutableMapOf(
            "hash" to hash,
            "quality" to quality,
            "free_part" to "false"
        )
        if (!albumAudioId.isNullOrBlank() && albumAudioId != "0") {
            params["album_audio_id"] = albumAudioId
        }
        if (!albumId.isNullOrBlank() && albumId != "0") {
            params["album_id"] = albumId
        }
        val json = getJson("/song/url", params, session)
        val url = extractUrlFromJson(json, failedStream)
        if (url == null) kugouPlaybackFailure(json).takeIf { it.stopFallback }?.let { throw it }
        url
    }.onFailure {
        if (it is AudioSourceException) throw it
        if (it is RelayHttpException && it.code == 401 && session != null) throw it
        if (it is RelayHttpException && it.code == 403) throw kugouPlaybackFailure(null, 403)
        if (it is RelayVerificationException) throw kugouPlaybackFailure(JSONObject().put("error_code", 20028))
        // Briefly back off on transient network failure.
        val cooldownMs = when {
            it is java.net.SocketTimeoutException || it is java.net.ConnectException ||
                it is java.net.UnknownHostException || (it is RelayHttpException && it.code >= 500) -> 5_000L
            else -> 0L
        }
        if (cooldownMs > 0L) {
            synchronized(this) {
                audioVerificationUntil = maxOf(audioVerificationUntil, android.os.SystemClock.elapsedRealtime() + cooldownMs)
            }
        }
        android.util.Log.w("KugouRelay", "song URL request failed: ${it.javaClass.simpleName}, cooldown=${cooldownMs}ms")
    }.getOrNull()

    private fun queryCloudSongUrl(
        session: RelaySession,
        hash: String,
        albumAudioId: String?,
        title: String?
    ): String? = runCatching {
        val params = mutableMapOf(
            "hash" to hash,
            "name" to (title ?: "")
        )
        if (!albumAudioId.isNullOrBlank() && albumAudioId != "0") {
            params["album_audio_id"] = albumAudioId
            params["audio_id"] = albumAudioId
        }
        val json = getJson("/user/cloud/url", params, session)
        extractUrlFromJson(json)
    }.onFailure {
        if (it is RelayHttpException && it.code == 401) throw it
    }.getOrNull()

    // ---------- HTTP 底座（HttpURLConnection，无第三方依赖） ----------

    private fun headers(session: RelaySession?): Map<String, String> {
        val h = mutableMapOf(
            "Accept" to "application/json",
            "Content-Type" to "application/json"
        )
        if (session != null) {
            h["X-Kg-Session-Id"] = session.sessionId?.takeIf { it.isNotBlank() } ?: session.token
            session.t1?.let { h["t1"] = it }
        }
        return h
    }

    // Accept a rotated session ID only for the account and login that sent this
    // request. A late response cannot overwrite a newer login or undo logout.
    private fun acceptSessionUpdate(session: RelaySession, sentId: String?, nextId: String?) {
        if (nextId.isNullOrBlank() || nextId == sentId) return
        val key = MusicAccountKey(MusicPlatform.KUGOU, session.userId)
        synchronized(sessionStoreLock) {
            val state = sessions[key] ?: return
            if (state.session !== session || session.sessionId != sentId) return
            val source = state.sourceToken ?: return
            session.sessionId = nextId
            storedSessions()?.edit()?.putString(session.userId, encodeStoredSession(source, session))?.apply()
        }
    }

    private fun getJson(path: String, query: Map<String, String>, session: RelaySession?): JSONObject {
        val qs = query.entries.joinToString("&") { (k, v) ->
            "$k=" + URLEncoder.encode(v, "UTF-8")
        }
        val url = URL("$BASE$path?$qs")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = if (path == "/privilege/lite") 1500 else if (path == "/song/url") 3500 else CONNECT_TIMEOUT
            readTimeout = if (path == "/privilege/lite") 1500 else if (path == "/song/url") 5000 else READ_TIMEOUT
            requestMethod = "GET"
        }
        val sentId = session?.sessionId
        headers(session).forEach { (k, v) -> conn.setRequestProperty(k, v) }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching {
                if (path == "/privilege/lite" && body.trimStart().startsWith("[")) {
                    JSONObject().put("data", JSONArray(body))
                } else JSONObject(body)
            }.getOrNull()
            val nested = json?.optJSONObject("data")
            if (listOfNotNull(json, nested).any { it.optInt("errcode") == 20028 || it.optInt("error_code") == 20028 || it.optInt("code") == 20028 }) {
                throw RelayVerificationException()
            }
            if (code !in 200..299) throw RelayHttpException(code)
            if (session != null && json != null && loginExpired(json)) throw RelayHttpException(401)
            if (json == null) throw java.io.IOException("Invalid relay response")
            if (session != null && json.optInt("status", 1) != 0 && json.optInt("error_code", 0) == 0) {
                acceptSessionUpdate(session, sentId, conn.getHeaderField("X-Kg-Session-Id"))
            }
            return json
        } finally {
            conn.disconnect()
        }
    }

    private fun postJson(path: String, query: String?, body: JSONObject?, session: RelaySession?, onSessionId: (String?) -> Unit = {}): JSONObject {
        val url = if (query.isNullOrBlank()) URL("$BASE$path") else URL("$BASE$path?$query")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT
            readTimeout = READ_TIMEOUT
            requestMethod = "POST"
            doOutput = true
        }
        headers(session).forEach { (name, value) -> conn.setRequestProperty(name, value) }
        if (body != null) {
            conn.setRequestProperty("Content-Type", "application/json")
            val payload = body.toString()
            conn.outputStream.use { out -> out.write(payload.toByteArray()) }
        }
        try {
            val status = conn.responseCode
            if (status !in 200..299) throw RelayHttpException(status)
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            onSessionId(conn.getHeaderField("X-Kg-Session-Id"))
            return JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }

    private class RelayVerificationException : Exception()
    private class RelayHttpException(val code: Int) : java.io.IOException("Relay HTTP $code")
}
