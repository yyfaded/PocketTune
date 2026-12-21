package com.pocket.tune.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigInteger
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

enum class QQSceneCategory { CORE, STYLE, LIFE }

/**
 * QQ 音乐「猜你喜欢」听歌场景/风格模式定义（对齐 QQ 音乐 v21 顶部 3 基础 + 12 音乐风格 + 12 生活场景）。
 */
data class QQSceneMode(
    val id: String,
    val name: String,
    val category: QQSceneCategory,
    val qqCategoryId: Int = 10000000,
    val poolId: String = "",
    val iconUrl: String? = null
)

object QQSceneCatalog {
    val DEFAULT = QQSceneMode("default", "默认", QQSceneCategory.CORE, qqCategoryId = 10000000)
    val EXPLORE = QQSceneMode("explore", "探索", QQSceneCategory.CORE, qqCategoryId = 218)
    val FAMILIAR = QQSceneMode("familiar", "熟悉", QQSceneCategory.CORE, qqCategoryId = 136)

    val coreModes: List<QQSceneMode> = listOf(DEFAULT, EXPLORE, FAMILIAR)

    val styleModes: List<QQSceneMode> = listOf(
        QQSceneMode("hot", "热门", QQSceneCategory.STYLE, qqCategoryId = 10000000),
        QQSceneMode("cantonese", "粤语", QQSceneCategory.STYLE, qqCategoryId = 166),
        QQSceneMode("niche", "小众宝藏", QQSceneCategory.STYLE, qqCategoryId = 218),
        QQSceneMode("dj", "动感DJ", QQSceneCategory.STYLE, qqCategoryId = 14),
        QQSceneMode("new_song", "新歌", QQSceneCategory.STYLE, qqCategoryId = 6),
        QQSceneMode("kpop", "K-POP", QQSceneCategory.STYLE, qqCategoryId = 168),
        QQSceneMode("rnb", "R&B", QQSceneCategory.STYLE, qqCategoryId = 8),
        QQSceneMode("era_classic", "年代金曲", QQSceneCategory.STYLE, qqCategoryId = 136),
        QQSceneMode("lofi", "Lo-Fi音乐", QQSceneCategory.STYLE, qqCategoryId = 15),
        QQSceneMode("music_video", "音乐视频", QQSceneCategory.STYLE, qqCategoryId = 133),
        QQSceneMode("ai_sing", "AI唱将", QQSceneCategory.STYLE, qqCategoryId = 146),
        QQSceneMode("classic_reborn", "经典再译", QQSceneCategory.STYLE, qqCategoryId = 197)
    )

    val lifeModes: List<QQSceneMode> = listOf(
        QQSceneMode("vacation", "放假", QQSceneCategory.LIFE, qqCategoryId = 117),
        QQSceneMode("sleep", "助眠", QQSceneCategory.LIFE, qqCategoryId = 78),
        QQSceneMode("workout", "暴汗时刻", QQSceneCategory.LIFE, qqCategoryId = 99),
        QQSceneMode("focus", "专注", QQSceneCategory.LIFE, qqCategoryId = 101),
        QQSceneMode("walk", "散步", QQSceneCategory.LIFE, qqCategoryId = 122),
        QQSceneMode("travel", "旅行", QQSceneCategory.LIFE, qqCategoryId = 81),
        QQSceneMode("home", "宅家", QQSceneCategory.LIFE, qqCategoryId = 223),
        QQSceneMode("wakeup", "起床", QQSceneCategory.LIFE, qqCategoryId = 125),
        QQSceneMode("late_night_emo", "深夜emo", QQSceneCategory.LIFE, qqCategoryId = 52),
        QQSceneMode("commute", "通勤", QQSceneCategory.LIFE, qqCategoryId = 85),
        QQSceneMode("refresh", "提神", QQSceneCategory.LIFE, qqCategoryId = 103),
        QQSceneMode("relax", "放松", QQSceneCategory.LIFE, qqCategoryId = 116)
    )

    val allModes: List<QQSceneMode> = coreModes + styleModes + lifeModes

    /** 展开态默认展示的 3 个快捷模式（对齐截图 4/5） */
    val defaultQuickIds: List<String> = listOf("default", "niche", "familiar")

    fun findById(id: String?): QQSceneMode =
        allModes.firstOrNull { it.id == id } ?: DEFAULT
}

data class QQV21ShelfCardMeta(
    val cardId: String = "",
    val title: String = "",
    val subTitle: String = "",
    val coverUrl: String? = null,
    val videoUrl: String? = null,
    val style: Int = -1,
    val subType: Int = -1,
    val dirId: Long = 0L,
    val recomUgc: String = ""
)

data class QQV21ShelfBundle(
    val daily30: QQV21ShelfCardMeta? = null,
    val topFav: QQV21ShelfCardMeta? = null,
    val starMix: QQV21ShelfCardMeta? = null,
    val newSongs: QQV21ShelfCardMeta? = null
)

data class QQRawFeedCard(
    val id: String,
    val style: Int,
    val svrType: Int,
    val subType: Int,
    val title: String,
    val subTitle: String,
    val coverUrl: String?,
    val playCount: Long,
    val tags: List<String>,
    val reason: String,
    val feedKey: String,
    val song: RemoteSong? = null,
    val playlist: RemotePlaylist? = null,
    val groupSongs: List<RemoteSong> = emptyList(),
    val typeTag: String = "",
    val favCountText: String = ""
)

data class QQRawFeedShelf(
    val shelfId: Int,
    val style: Int,
    val nicheStyle: Int,
    val titleTemplate: String,
    val titleContent: String,
    val renderedTitle: String,
    val cards: List<QQRawFeedCard>
)

data class QQRawRecommendFeed(
    val shelves: List<QQRawFeedShelf>,
    val loadMark: Int = 0
)

/**
 * QQ 音乐数据提取服务
 */
class QQMusicDataService {

    private val songIntroCache = ConcurrentHashMap<String, String>()

    // 稳定进程级合成安卓设备标识（移植自 yakult-green-tea/qq-music-api MIT `androidDevice.ts`）
    private val syntheticOpenUdid: String by lazy {
        val hex = "0123456789abcdef"
        val rnd = java.security.SecureRandom()
        buildString(32) { repeat(32) { append(hex[rnd.nextInt(16)]) } }
    }
    private val syntheticAndroidId: String by lazy { syntheticOpenUdid.take(16) }
    private val syntheticRomDigits: String by lazy {
        val rnd = java.security.SecureRandom()
        buildString(7) { repeat(7) { append('0' + rnd.nextInt(10)) } }
    }

    suspend fun fetchUserPlaylists(account: MusicAccount): Result<List<RemotePlaylist>> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = account.userId
            val headers = accountHeaders(account)
            val created = linkedMapOf<String, RemotePlaylist>()
            val collected = linkedMapOf<String, RemotePlaylist>()
            var favorite: RemotePlaylist? = null
            val pageSize = 100
            for (source in 0..1) {
                var offset = 0
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val url = if (source == 0) {
                        "https://c.y.qq.com/rsc/fcgi-bin/fcg_user_created_diss" +
                            "?ct=24&format=json&platform=yqq.json&uin=$uid&loginUin=$uid&hostuin=$uid&sin=$offset&size=$pageSize"
                    } else {
                        "https://c.y.qq.com/fav/fcgi-bin/fcg_get_profile_order_asset.fcg" +
                            "?ct=20&cid=205360956&userid=$uid&reqtype=3&format=json&sin=$offset&ein=${offset + pageSize - 1}"
                    }
                    val loginUrl = "$url&g_tk=${csrfToken(account)}"
                    val response = JSONObject(stripJsonp(HttpHelper.get(loginUrl, headers).body))
                    check(response.optInt("code", -1) == 0) { "QQ 音乐歌单读取失败" }
                    val data = response.getJSONObject("data")
                    val rows = data.optJSONArray(if (source == 0) "disslist" else "cdlist")
                        ?: if (data.optInt("totaldiss", -1) == 0) JSONArray() else error("QQ 音乐未返回歌单列表")
                    val target = if (source == 0) created else collected
                    val oldSize = target.size
                    for (i in 0 until rows.length()) {
                        val row = rows.optJSONObject(i) ?: continue
                        val id = row.optLong("tid", row.optLong("dissid", row.optLong("diss_id")))
                        val name = row.optString("diss_name").ifBlank { row.optString("dissname") }
                        val count = row.optInt("song_cnt", row.optInt("songnum"))
                        if (source == 0 && row.optInt("dirid") == 201) {
                            favorite = favoritePlaylist(id.takeIf { it > 0 }, count)
                        } else if (id > 0 && name.isNotBlank()) {
                            val cover = row.optString("diss_cover").ifBlank { row.optString("logo") }
                            target.putIfAbsent(id.toString(), RemotePlaylist(
                                platform = MusicPlatform.QQ_MUSIC, playlistId = id.toString(), name = name,
                                coverUrl = cover.replace("http://", "https://").ifBlank { null },
                                songCount = count, type = source
                            ))
                        }
                    }
                    offset += rows.length()
                    val total = data.optInt("totaldiss", data.optInt("total", -1))
                    if (rows.length() == 0 || (total >= 0 && offset >= total) ||
                        (total < 0 && rows.length() < pageSize)) break
                    check(target.size > oldSize) { "QQ 音乐返回了重复分页" }
                }
            }
            (listOf(favorite ?: favoritePlaylist(null, 0)) + created.values + collected.values).distinctBy { it.playlistId }
        }
    }

    private fun favoritePlaylist(id: Long?, count: Int) = RemotePlaylist(
        platform = MusicPlatform.QQ_MUSIC,
        playlistId = "201",
        collectionId = id?.toString(),
        name = "我喜欢",
        coverUrl = "https://y.gtimg.cn/mediastyle/y/img/cover_love_300.jpg",
        songCount = count,
        isFavoriteList = true
    )

    suspend fun fetchPlaylistSongs(
        dissId: String, account: MusicAccount?, favorite: Boolean = false,
        recommended: Boolean = false
    ): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val liked = favorite
            val id = if (liked) 0L else requireNotNull(dissId.toLongOrNull()) { "QQ 音乐歌单 ID 无效" }
            val pageSize = 100
            var offset = 0
            val songs = linkedMapOf<String, RemoteSong>()
            while (true) {
                currentCoroutineContext().ensureActive()
                val parameter = JSONObject()
                    .put("disstid", id).put("dirid", if (liked) 201 else 0).put("tag", true)
                    .put("song_begin", offset).put("song_num", pageSize)
                    .put("userinfo", true).put("orderlist", true).put("onlysonglist", false)
                val commUin: Any = account?.userId?.takeIf { it.isNotBlank() && it.all(Char::isDigit) }
                    ?.let { runCatching { BigInteger(it) }.getOrNull() } ?: 0L
                val payload = JSONObject()
                    .put("comm", JSONObject().put("uin", commUin)
                        .put("ct", 24).put("format", "json").put("g_tk", csrfToken(account)))
                    .put("playlist", JSONObject().put("module", "music.srfDissInfo.DissInfo")
                        .put("method", "CgiGetDiss").put("param", parameter))
                val reply = HttpHelper.post(
                    "https://u.y.qq.com/cgi-bin/musicu.fcg", payload.toString(), "application/json", accountHeaders(account)
                )
                val detail = JSONObject(reply.body).getJSONObject("playlist")
                check(detail.optInt("code", -1) == 0) { "QQ 音乐未返回此歌单的曲目" }
                val data = detail.getJSONObject("data")
                val rows = data.optJSONArray("songlist") ?: JSONArray()
                val oldSize = songs.size
                parseQQSongList(rows).forEach { songs.putIfAbsent(it.songId, it) }
                offset += rows.length()
                val total = data.optInt("total_song_num", -1)
                val more = data.optBoolean("hasmore") || data.optInt("hasmore") == 1
                if (rows.length() == 0 || (!more && (total < 0 || offset >= total))) break
                check(songs.size > oldSize) { "QQ 音乐返回了重复曲目分页" }
            }
            // Some algorithmic playlists return code 0 with no tracks on CgiGetDiss.
            // An empty private playlist, on the other hand, is a valid result.
            check(!recommended || songs.isNotEmpty()) { "推荐歌单没有返回曲目" }
            songs.values.toList()
        }.recoverCatching { error ->
            if (error is kotlinx.coroutines.CancellationException) throw error
            if (favorite && dissId == "201") throw error
            val numericId = dissId.toLongOrNull()
            if (account != null && numericId != null && numericId > 0L) {
                val aiSongs = try {
                    fetchUniformAlgorithmicDissSongs(account, numericId)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    emptyList()
                }
                if (aiSongs.isNotEmpty()) return@recoverCatching aiSongs
                currentCoroutineContext().ensureActive()
            }
            // Retain the legacy detail source for playlists with a real global song list ID.
            val uid = account?.userId ?: "0"
            val url = "https://i.y.qq.com/qzone-music/fcg-bin/fcg_ucc_getcdinfo_byids_cp.fcg" +
                "?type=1&json=1&utf8=1&onlysong=0&nosign=1&disstid=$dissId" +
                "&loginUin=$uid&hostUin=$uid&format=json&platform=yqq&needNewCode=0"
            val response = HttpHelper.get(url, accountHeaders(account))
            val data = JSONObject(stripJsonp(response.body)).getJSONArray("cdlist").getJSONObject(0)
            val legacy = parseQQSongList(data.getJSONArray("songlist"))
            check(!recommended || legacy.isNotEmpty()) { "推荐歌单暂时无法加载" }
            legacy
        }
    }

    private fun csrfToken(account: MusicAccount?): Int {
        val key = account?.extra?.get("qm_keyst") ?: account?.token.orEmpty()
        var hash = 5381
        for (character in key) hash += (hash shl 5) + character.code
        return hash and Int.MAX_VALUE
    }

    private fun accountHeaders(account: MusicAccount?): Map<String, String> = buildMap {
        put("Referer", "https://y.qq.com/")
        if (account != null) put("Cookie", account.extra.entries.joinToString("; ") { "${it.key}=${it.value}" })
    }

    /**
     * 3. 提取 QQ 音乐每日推荐 30 首单曲
     */
    suspend fun fetchDailyRecommendSongs(
        account: MusicAccount,
        fallbackToTopList: Boolean = true
    ): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("comm", JSONObject().apply {
                    put("uin", account.userId)
                    put("format", "json")
                    put("ct", 24)
                    put("cv", 0)
                })
                put("rcmd", JSONObject().apply {
                    put("module", "music.feed.FeedRcmd")
                    put("method", "get_feed_rcmd")
                    put("param", JSONObject().apply {
                        put("uin", account.userId)
                        put("page", 1)
                        put("num", 30)
                    })
                })
            }

            val cookieHeader = account.extra.entries.joinToString("; ") { "${it.key}=${it.value}" }
            val response = HttpHelper.post(
                urlStr = "https://u.y.qq.com/cgi-bin/musicu.fcg",
                bodyStr = payload.toString(),
                contentType = "application/json",
                headers = mapOf(
                    "Cookie" to cookieHeader,
                    "Referer" to "https://y.qq.com/"
                )
            )

            val json = JSONObject(response.body)
            val rcmd = json.optJSONObject("rcmd") ?: JSONObject()
            val data = rcmd.optJSONObject("data") ?: JSONObject()
            val songList = data.optJSONArray("songlist") ?: data.optJSONArray("list") ?: JSONArray()

            val parsed = parseQQSongList(songList)
            if (parsed.isNotEmpty() || !fallbackToTopList) {
                parsed
            } else {
                // 接口没返回内容时用热歌榜兜底，保证「为你推荐」不会整页空白
                fetchTopList(26).getOrNull().orEmpty().take(30)
            }
        }
    }

    /**
     * 4. 提取 QQ 音乐权威榜单（Top 26: 热歌榜, Top 27: 新歌榜, Top 62: 飙升榜, Top 4: 流行指数榜）
     * 统一走官方 musicToplist.ToplistInfoServer.GetDetail（无需日期参数，包含完整 file.media_mid 与 singer.mid）。
     */
    internal suspend fun searchSongPage(
        keyword: String,
        page: Int,
        pageSize: Int,
        account: MusicAccount
    ): Result<SongSearchPage> = withContext(Dispatchers.IO) {
        runCatching {
            val query = URLEncoder.encode(keyword, "UTF-8")
            val response = HttpHelper.get(
                "https://c.y.qq.com/soso/fcgi-bin/client_search_cp" +
                    "?w=$query&p=$page&n=$pageSize&format=json&aggr=1&lossless=1&cr=1&new_json=1",
                headers = mapOf("Referer" to "https://y.qq.com/"),
                timeoutMs = 7000
            )
            val root = JSONObject(response.body)
            check(response.code in 200..299 && root.optInt("code", -1) == 0) { "QQ 音乐搜索请求失败" }
            val data = root.getJSONObject("data").getJSONObject("song")
            val rows = data.optJSONArray("list") ?: JSONArray()
            val total = data.optInt("totalnum", -1).takeIf { it >= 0 }
            SongSearchPage(
                parseQQSongList(rows).map { it.copy(accountKey = account.key) },
                page, pageSize, rows.length(), total
            )
        }
    }

    suspend fun fetchTopList(topId: Int = 26): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val data = publicDiscoveryData(
                module = "musicToplist.ToplistInfoServer",
                method = "GetDetail",
                params = JSONObject().put("topid", topId).put("offset", 0).put("num", 100)
            )
            parseQQSongList(data.optJSONArray("songInfoList") ?: JSONArray())
        }
    }

    /**
     * 5. 换取歌曲真实可播放的完整音频直链（修复 media_mid、单 mid 文件名、authst/g_tk 登录态与 CDN 节点 401 问题）。
     */
    suspend fun fetchSongAudioUrl(
        songMid: String,
        account: MusicAccount?,
        mediaMid: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val guid = qqGuid()
            var resolvedMediaMid = mediaMid?.trim().orEmpty()
            var autoPurl: String? = null
            var autoSips: List<String> = emptyList()

            // 若未携带 media_mid，先无 filename 调一次 CgiGetVkey：既可反解真实 media_mid，若直接有 purl 还可兜底复用
            if (resolvedMediaMid.isBlank()) {
                val probe = requestQQVkeyBatch(songMid, emptyList(), account, guid)
                if (probe != null) {
                    autoSips = probe.sips
                    val entry = probe.entries.firstOrNull()
                    if (entry != null) {
                        extractMediaMidFromFilename(entry.filename)?.let { resolvedMediaMid = it }
                        if (entry.purl.isNotBlank()) autoPurl = entry.purl
                    }
                }
                if (resolvedMediaMid.isBlank()) {
                    resolvedMediaMid = fetchSongMediaMid(songMid, account).orEmpty()
                }
                if (resolvedMediaMid.isBlank()) {
                    resolvedMediaMid = songMid
                }
            }

            // 单次批量向 Vkey 接口请求 M800(320k) / M500(128k) / O600(OGG) / C400(M4A)
            val batchFilenames = listOf(
                "M800$resolvedMediaMid.mp3",
                "M500$resolvedMediaMid.mp3",
                "O600$resolvedMediaMid.ogg",
                "C400$resolvedMediaMid.m4a"
            )
            val batch = requestQQVkeyBatch(songMid, batchFilenames, account, guid)
            if (batch != null) {
                val hosts = prioritizeQQStreamHosts(batch.sips)
                for (entry in batch.entries) {
                    if (entry.purl.isBlank()) continue
                    val verified = pickPlayableQQStreamUrl(hosts, entry.purl)
                    if (verified != null) return@runCatching verified
                }
            }

            // 若批量结果未命中，再尝试无 filename 探测返回的直链
            if (!autoPurl.isNullOrBlank()) {
                val verified = pickPlayableQQStreamUrl(prioritizeQQStreamHosts(autoSips), autoPurl!!)
                if (verified != null) return@runCatching verified
            } else if (!mediaMid.isNullOrBlank()) {
                val auto = requestQQVkeyBatch(songMid, emptyList(), account, guid)
                val purl = auto?.entries?.firstOrNull()?.purl.orEmpty()
                if (purl.isNotBlank()) {
                    val verified = pickPlayableQQStreamUrl(prioritizeQQStreamHosts(auto?.sips.orEmpty()), purl)
                    if (verified != null) return@runCatching verified
                }
            }

            throw IllegalStateException("未获得有效播放链接（可能为 VIP / 付费 / 无版权）")
        }
    }

    /**
     * 5b. 拉取 QQ 音乐官方 60 秒试听音频直链（RS02，用于非 VIP 账号播放 VIP 曲目时的官方兜底，与 QQ 音乐原版一致）。
     */
    suspend fun fetchSongPreviewUrl(
        songMid: String,
        account: MusicAccount?,
        mediaMid: String? = null
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val guid = qqGuid()
            val realMid = mediaMid?.trim()?.takeIf { it.isNotBlank() }
                ?: fetchSongMediaMid(songMid, account)?.takeIf { it.isNotBlank() }
                ?: songMid
            val batch = requestQQVkeyBatch(songMid, listOf("RS02$realMid.mp3"), account, guid)
                ?: return@runCatching null
            val purl = batch.entries.firstOrNull()?.purl.orEmpty()
            if (purl.isBlank()) return@runCatching null
            pickPlayableQQStreamUrl(prioritizeQQStreamHosts(batch.sips), purl)
        }.getOrNull()
    }

    private data class QQVkeyEntry(val filename: String, val purl: String, val result: Int)
    private data class QQVkeyBatch(val sips: List<String>, val entries: List<QQVkeyEntry>)

    private fun requestQQVkeyBatch(
        songMid: String,
        filenames: List<String>,
        account: MusicAccount?,
        guid: String
    ): QQVkeyBatch? {
        val uin = account?.userId?.takeIf { it.isNotBlank() } ?: "0"
        val headers = accountHeaders(account)
        val count = maxOf(filenames.size, 1)
        val midsArr = JSONArray().apply { repeat(count) { put(songMid) } }
        val typesArr = JSONArray().apply { repeat(count) { put(0) } }
        val token = account?.extra?.get("qm_keyst")
            ?: account?.extra?.get("qqmusic_key")
            ?: account?.token.orEmpty()
        val loginType = account?.extra?.get("tmeLoginType")?.toIntOrNull() ?: 0
        val commUin: Any = uin.takeIf { it.all(Char::isDigit) }
            ?.let { runCatching { BigInteger(it) }.getOrNull() } ?: 0L

        val moduleMethods = listOf(
            "vkey.GetVkeyServer" to "CgiGetVkey",
            "music.vkey.GetVkey" to "UrlGetVkey"
        )
        for ((module, method) in moduleMethods) {
            val param = JSONObject().apply {
                put("guid", guid)
                put("songmid", midsArr)
                put("songtype", typesArr)
                put("uin", uin)
                put("loginflag", 1)
                put("platform", "20")
                if (filenames.isNotEmpty()) {
                    put("filename", JSONArray().apply { filenames.forEach { put(it) } })
                }
            }
            val comm = JSONObject().apply {
                put("cv", 21000608)
                put("ct", 24)
                put("format", "json")
                put("inCharset", "utf-8")
                put("outCharset", "utf-8")
                put("notice", 0)
                put("platform", "yqq.json")
                put("needNewCode", 1)
                put("uin", commUin)
                put("g_tk", csrfToken(account))
                if (token.isNotBlank()) put("authst", token)
                if (loginType > 0) put("tmeLoginType", loginType)
            }
            val payload = JSONObject()
                .put("comm", comm)
                .put("req_0", JSONObject().put("module", module).put("method", method).put("param", param))

            val resp = runCatching {
                HttpHelper.post(
                    urlStr = "https://u.y.qq.com/cgi-bin/musicu.fcg",
                    bodyStr = payload.toString(),
                    contentType = "application/json",
                    headers = headers,
                    timeoutMs = 6000
                )
            }.getOrNull() ?: continue

            val req0 = runCatching { JSONObject(resp.body).optJSONObject("req_0") }.getOrNull() ?: continue
            if (req0.optInt("code", -1) != 0) continue
            val data = req0.optJSONObject("data") ?: continue
            val sipArr = data.optJSONArray("sip")
            val sips = buildList {
                if (sipArr != null) {
                    for (i in 0 until sipArr.length()) {
                        val s = sipArr.optString(i, "").trim().replace("http://", "https://")
                        if (s.startsWith("https://")) add(if (s.endsWith("/")) s else "$s/")
                    }
                }
            }
            val infoArr = data.optJSONArray("midurlinfo") ?: continue
            val entries = buildList {
                for (i in 0 until infoArr.length()) {
                    val obj = infoArr.optJSONObject(i) ?: continue
                    add(
                        QQVkeyEntry(
                            filename = obj.optString("filename", ""),
                            purl = obj.optString("purl", "").trim(),
                            result = obj.optInt("result", 0)
                        )
                    )
                }
            }
            if (entries.isNotEmpty()) return QQVkeyBatch(sips, entries)
        }
        return null
    }

    /**
     * 优先选择实测返回 HTTP 200 的 *.stream.qqmusic.qq.com 与 dl.stream.qqmusic.qq.com 节点，
     * 避开对 MP3/OGG 返回 HTTP 401 的 aqqmusic.tc.qq.com / ws.stream / isure.stream 节点。
     */
    private fun prioritizeQQStreamHosts(sips: List<String>): List<String> {
        val preferred = mutableListOf<String>()
        val secondary = mutableListOf<String>()
        val deprioritized = mutableListOf<String>()
        for (raw in sips) {
            val host = raw.replace("http://", "https://").let { if (it.endsWith("/")) it else "$it/" }
            when {
                host.contains(".stream.qqmusic.qq.com") &&
                    !host.contains("ws.stream.") &&
                    !host.contains("isure.stream.") -> preferred.add(host)
                host.contains("aqqmusic.tc.qq.com") -> deprioritized.add(host)
                else -> secondary.add(host)
            }
        }
        val ordered = linkedSetOf<String>()
        ordered.addAll(preferred)
        ordered.add("https://dl.stream.qqmusic.qq.com/")
        ordered.addAll(secondary)
        ordered.addAll(deprioritized)
        return ordered.toList()
    }

    private fun pickPlayableQQStreamUrl(hosts: List<String>, purl: String): String? {
        if (purl.startsWith("http://") || purl.startsWith("https://")) {
            val normalized = purl.replace("http://", "https://")
            val ok = runCatching { HttpHelper.head(normalized, timeoutMs = 2500).code in 200..299 }.getOrDefault(false)
            if (ok) return normalized
        }
        val cleanPurl = purl.trimStart('/')
        for (host in hosts) {
            val fullUrl = host + cleanPurl
            val ok = runCatching {
                val head = HttpHelper.head(fullUrl, timeoutMs = 2500)
                head.code in 200..299
            }.getOrDefault(false)
            if (ok) return fullUrl
        }
        return null
    }

    private fun extractMediaMidFromFilename(filename: String): String? {
        if (filename.length < 18) return null
        val dot = filename.lastIndexOf('.')
        if (dot <= 4) return null
        val core = filename.substring(4, dot)
        return core.takeIf { it.length in 10..20 }
    }

    private fun fetchSongMediaMid(songMid: String, account: MusicAccount?): String? = runCatching {
        val payload = JSONObject()
            .put("comm", musicuComm(account))
            .put(
                "detail",
                JSONObject()
                    .put("module", "music.pf_song_detail_svr")
                    .put("method", "get_song_detail_yqq")
                    .put("param", JSONObject().put("song_mid", songMid))
            )
        val resp = HttpHelper.post(
            "https://u.y.qq.com/cgi-bin/musicu.fcg",
            payload.toString(),
            "application/json",
            accountHeaders(account),
            timeoutMs = 4500
        )
        JSONObject(resp.body)
            .optJSONObject("detail")
            ?.optJSONObject("data")
            ?.optJSONObject("track_info")
            ?.optJSONObject("file")
            ?.optString("media_mid", "")
            ?.takeIf { it.isNotBlank() }
    }.getOrNull()

    internal suspend fun fetchDiscoveryPlaylists(): Result<List<RemotePlaylist>> = withContext(Dispatchers.IO) {
        runCatching {
            val rows = publicDiscoveryData(
                module = "playlist.HotRecommendServer",
                method = "get_hot_recommend",
                params = JSONObject().put("async", 1).put("cmd", 2)
            ).getJSONArray("v_hot")
            (0 until rows.length()).mapNotNull { index ->
                val row = rows.optJSONObject(index) ?: return@mapNotNull null
                val id = row.optLong("content_id").takeIf { it > 0 } ?: return@mapNotNull null
                val title = row.optString("title").takeIf(String::isNotBlank) ?: return@mapNotNull null
                RemotePlaylist(
                    platform = MusicPlatform.QQ_MUSIC,
                    playlistId = id.toString(),
                    name = title,
                    coverUrl = row.optString("cover").replace("http://", "https://").ifBlank { null },
                    playCount = row.optLong("listen_num")
                )
            }.distinctBy { it.playlistId }
        }
    }

    internal suspend fun fetchDiscoveryNewSongs(type: Int = 5): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val data = publicDiscoveryData(
                module = "newsong.NewSongServer",
                method = "get_new_song_info",
                params = JSONObject().put("type", type)
            )
            parseQQSongList(data.optJSONArray("songlist") ?: JSONArray()).take(30)
        }
    }

    internal suspend fun fetchDiscoveryTopList(topId: Int): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val data = publicDiscoveryData(
                module = "musicToplist.ToplistInfoServer",
                method = "GetDetail",
                params = JSONObject().put("topid", topId).put("offset", 0).put("num", 30)
            )
            parseQQSongList(data.getJSONArray("songInfoList"))
        }
    }

    /**
     * 拉取 QQ 音乐「猜你喜欢」电台场景模式配置（若服务端返回实时的 pool_id/名称则合并，否则沿用内置 27 模式目录）。
     */
    suspend fun fetchRadioSceneConfigs(account: MusicAccount): Result<List<QQSceneMode>> = withContext(Dispatchers.IO) {
        runCatching {
            val data = postAndroidMusicu(
                account = account,
                module = "music.startup.RadioConfig",
                method = "GetRadioSceneConfigs",
                param = JSONObject()
            ) ?: return@runCatching QQSceneCatalog.allModes

            val serverByName = linkedMapOf<String, Pair<String, String?>>()
            fun collectArray(arr: JSONArray?) {
                if (arr == null) return
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("Name", obj.optString("name", "")).trim()
                    if (name.isBlank()) continue
                    val ext = obj.optJSONObject("Ext") ?: obj.optJSONObject("ext")
                    val poolId = ext?.optString("pool_id", "").orEmpty()
                        .ifBlank { obj.optString("Id", obj.optString("id", "")) }
                    val pic = obj.optString("Pic", obj.optString("pic", ""))
                        .replace("http://", "https://").ifBlank { null }
                    serverByName[name] = poolId to pic
                }
            }
            collectArray(data.optJSONArray("TopConfigList"))
            collectArray(data.optJSONArray("ConfigList"))
            collectArray(data.optJSONArray("RecConfigList"))
            if (serverByName.isEmpty()) return@runCatching QQSceneCatalog.allModes

            QQSceneCatalog.allModes.map { mode ->
                val hit = serverByName[mode.name]
                    ?: serverByName.entries.firstOrNull { it.key.equals(mode.name, ignoreCase = true) }?.value
                if (hit != null) mode.copy(poolId = hit.first, iconUrl = hit.second ?: mode.iconUrl) else mode
            }
        }
    }

    /**
     * 拉取 QQ 音乐「For You（猜你喜欢）」指定听歌场景/风格模式的歌曲流。
     * 优先走 QQ 原生私人电台接口 `MbTrackRadioSvr.get_radio_track`，不可用或无 poolId 时按模式自动衔接官方分类歌单/榜单/我喜欢。
     */
    suspend fun fetchForYouModeSongs(
        mode: QQSceneMode,
        account: MusicAccount
    ): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val collected = linkedMapOf<String, RemoteSong>()
            fun addAll(items: List<RemoteSong>) {
                for (s in items) {
                    if (s.songId.isNotBlank()) {
                        collected.putIfAbsent(s.songId, s.copy(accountKey = account.key))
                    }
                }
            }

            // 1. 优先尝试 QQ 原生私人电台（默认/探索/熟悉，或带有服务端 poolId 的模式）
            if (mode.category == QQSceneCategory.CORE || mode.poolId.isNotBlank()) {
                val radioSongs = fetchPersonalRadioTracks(account, mode.poolId).getOrNull().orEmpty()
                addAll(radioSongs)
            }

            // 2. 针对特定模式走真实精准音源
            if (collected.size < 8) {
                when (mode.id) {
                    "familiar" -> {
                        val favs = fetchPlaylistSongs("201", account, favorite = true).getOrNull().orEmpty()
                        addAll(favs.shuffled().take(24))
                        if (collected.size < 8) {
                            addAll(fetchCategoryPlaylistSongs(136, account, 24))
                        }
                    }
                    "default" -> {
                        val feedSongs = fetchRecommendFeedShelfSongs(account, wantDaily30 = false)
                        addAll(feedSongs)
                        if (collected.size < 8) {
                            addAll(fetchDailyRecommendSongs(account, fallbackToTopList = true).getOrNull().orEmpty().shuffled())
                        }
                    }
                    "explore" -> {
                        addAll(fetchCategoryPlaylistSongs(218, account, 24))
                        if (collected.size < 8) addAll(fetchCategoryPlaylistSongs(28, account, 24))
                    }
                    "hot" -> {
                        addAll(fetchTopList(26).getOrNull().orEmpty().shuffled().take(24))
                    }
                    "new_song" -> {
                        addAll(fetchDiscoveryNewSongs(5).getOrNull().orEmpty().shuffled())
                        if (collected.size < 8) addAll(fetchTopList(27).getOrNull().orEmpty().shuffled().take(24))
                    }
                    else -> {
                        addAll(fetchCategoryPlaylistSongs(mode.qqCategoryId, account, 24))
                    }
                }
            }

            if (collected.isEmpty()) {
                addAll(fetchTopList(26).getOrNull().orEmpty().shuffled().take(20))
            }
            collected.values.toList()
        }
    }

    /**
     * 拉取 QQ 音乐「Daily 30（每日30首）」真实个性化歌单（移植自 yakult-green-tea/qq-music-api MIT `dailySongs.ts`）：
     * `music.srfDissInfo.aiDissInfo / uniform_get_Dissinfo`（`dirid = 202, optype = 3, tag = 1, userinfo = 0, pic_dpi = 300`）。
     */
    suspend fun fetchDaily30Songs(
        account: MusicAccount,
        shelfMeta: QQV21ShelfCardMeta? = null
    ): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val dirId = shelfMeta?.dirId?.takeIf { it > 0L } ?: 202L
            val personalized = fetchUniformDaily30Songs(account, dirId)
            if (personalized.isNotEmpty()) {
                return@runCatching personalized.take(30).map { it.copy(accountKey = account.key) }
            }

            // 兜底：若用户登录态过期暂无法读目录 202，优先走私人雷达 + 私人电台，绝不退化成固定热歌榜（避免与百万收藏撞歌）
            val merged = linkedMapOf<String, RemoteSong>()
            fun addAll(items: List<RemoteSong>) {
                for (s in items) {
                    if (s.songId.isNotBlank()) merged.putIfAbsent(s.songId, s.copy(accountKey = account.key))
                }
            }
            addAll(fetchRadarSongs(account, page = 1))
            if (merged.size < 20) {
                addAll(fetchRadarSongs(account, page = 2))
            }
            if (merged.size < 20) {
                addAll(fetchPersonalRadioTracks(account, "").getOrNull().orEmpty())
            }
            if (merged.size < 15) {
                addAll(fetchRecommendFeedShelfSongs(account, wantDaily30 = false))
            }
            if (merged.size < 10) {
                addAll(fetchTopList(62).getOrNull().orEmpty().shuffled())
            }
            merged.values.take(30)
        }
    }

    /**
     * 拉取 QQ 音乐首页 V21 Shelf 301 中「每日30首 / 百万收藏 / 歌手漫游 / 新歌推荐」卡片元数据
     * （使用 Android `ct = 11` 协议 `music.recommend.RecommendFeed / get_recommend_feed`）。
     */
    suspend fun fetchV21ShelfCards(account: MusicAccount): Result<QQV21ShelfBundle> = withContext(Dispatchers.IO) {
        runCatching {
            val ext = JSONObject()
                .put("is_20_style", "1")
                .put("is_21_foryou_style", "1")
                .put("has_login", "1")
            val param = JSONObject()
                .put("direction", 0)
                .put("page", 1)
                .put("s_num", 0)
                .put("client_time", System.currentTimeMillis() / 1000L)
                .put("v_cache", JSONArray())
                .put("ext", ext)
            val data = postAndroidMusicu(
                account = account,
                module = "music.recommend.RecommendFeed",
                method = "get_recommend_feed",
                param = param
            ) ?: return@runCatching QQV21ShelfBundle()
            val shelves = data.optJSONArray("v_shelf") ?: return@runCatching QQV21ShelfBundle()

            var daily30: QQV21ShelfCardMeta? = null
            var topFav: QQV21ShelfCardMeta? = null
            var starMix: QQV21ShelfCardMeta? = null
            var newSongs: QQV21ShelfCardMeta? = null

            for (s in 0 until shelves.length()) {
                val shelf = shelves.optJSONObject(s) ?: continue
                if (shelf.optInt("id", -1) != 301) continue
                val niches = shelf.optJSONArray("v_niche") ?: continue
                for (n in 0 until niches.length()) {
                    val cards = niches.optJSONObject(n)?.optJSONArray("v_card") ?: continue
                    for (c in 0 until cards.length()) {
                        val card = cards.optJSONObject(c) ?: continue
                        val misc = card.optJSONObject("miscellany")
                        val title = card.optString("title", "").trim()
                        val subTitle = card.optString("subtitle", card.optString("sub_title", "")).trim()
                        val cardId = card.optString("id", "").ifBlank { card.optString("jump_id", "") }.trim()
                        val style = card.optInt("style", -1)
                        val subType = card.optInt("subtype", card.optInt("sub_type", -1))
                        val dirId = misc?.optString("dirid", "")?.toLongOrNull() ?: 0L
                        val recomUgc = misc?.optString("recomUgc", "").orEmpty().trim()
                        val coverUrl = card.optString("cover", "")
                            .ifBlank { misc?.optString("video_cover", "").orEmpty() }
                            .ifBlank { misc?.optString("cover", "").orEmpty() }
                            .replace("http://", "https://")
                            .trim()
                            .ifBlank { null }
                        val videoUrl = misc?.optString("animated_image", "").orEmpty()
                            .ifBlank { card.optString("animated_image", "") }
                            .replace("http://", "https://")
                            .trim()
                            .ifBlank { null }
                        val meta = QQV21ShelfCardMeta(
                            cardId = cardId,
                            title = title,
                            subTitle = subTitle,
                            coverUrl = coverUrl,
                            videoUrl = videoUrl,
                            style = style,
                            subType = subType,
                            dirId = dirId,
                            recomUgc = recomUgc
                        )
                        val combined = "$title $subTitle"
                        when {
                            daily30 == null && (style == 234 || subType == 510 || combined.contains("每日30") || combined.contains("Daily", ignoreCase = true)) -> {
                                daily30 = meta
                            }
                            topFav == null && (cardId == "211111" || combined.contains("百万") || combined.contains("TOP", ignoreCase = true) || combined.contains("收藏")) -> {
                                topFav = meta
                            }
                            starMix == null && (cardId == "211192" || combined.contains("歌手") || combined.contains("漫游") || combined.contains("Star", ignoreCase = true)) -> {
                                starMix = meta
                            }
                            newSongs == null && (style == 237 || cardId == "211207" || combined.contains("新歌") || combined.contains("New", ignoreCase = true)) -> {
                                newSongs = meta
                            }
                        }
                    }
                }
            }
            QQV21ShelfBundle(daily30 = daily30, topFav = topFav, starMix = starMix, newSongs = newSongs)
        }
    }

    /**
     * 拉取 QQ 音乐首页推荐完整楼层流（Android `ct = 11` 协议 `music.recommend.RecommendFeed / get_recommend_feed`）：
     * - `direction = 0, page = 1, s_num = 0`：首页首刷/下拉刷新，携带 `v_cache` 已展示楼层 ID；
     * - `direction = 1, page >= 2, s_num > 0`：底部「专属乐流」双列瀑布流无限加载，携带 `v_uniq` 已展示 `feedKey` 去重。
     */
    suspend fun fetchRecommendHomeFeed(
        account: MusicAccount,
        page: Int = 1,
        direction: Int = 0,
        shelfNum: Int = 0,
        cachedShelfIds: List<String> = emptyList(),
        cachedFeedKeys: List<String> = emptyList()
    ): Result<QQRawRecommendFeed> = withContext(Dispatchers.IO) {
        runCatching {
            val ext = JSONObject()
                .put("is_20_style", "1")
                .put("is_21_foryou_style", "1")
                .put("has_login", "1")
                .put("first_req_time", if (cachedShelfIds.isEmpty()) "1" else "0")
                .put("client_time_zone", java.util.TimeZone.getDefault().id)
            val param = JSONObject()
                .put("direction", direction)
                .put("page", page)
                .put("s_num", if (direction == 0) 0 else shelfNum)
                .put("client_time", System.currentTimeMillis() / 1000L)
                .put("v_cache", JSONArray().apply { cachedShelfIds.distinct().forEach { put(it) } })
                .put("ext", ext)
            if (cachedFeedKeys.isNotEmpty()) {
                param.put("v_uniq", JSONArray().apply { cachedFeedKeys.takeLast(100).forEach { put(it) } })
            }
            val data = postAndroidMusicu(
                account = account,
                module = "music.recommend.RecommendFeed",
                method = "get_recommend_feed",
                param = param,
                timeoutMs = 3500
            ) ?: return@runCatching QQRawRecommendFeed(emptyList(), loadMark = -1)

            val loadMark = data.optInt("load_mark", 0)
            val shelvesJson = data.optJSONArray("v_shelf") ?: data.optJSONArray("Shelfs") ?: JSONArray()
            val parsedShelves = mutableListOf<QQRawFeedShelf>()

            for (s in 0 until shelvesJson.length()) {
                val shelfObj = shelvesJson.optJSONObject(s) ?: continue
                val shelfId = shelfObj.optInt("id", -1)
                // 301 为首页第一大模块（For You / Daily 30 等 V21 Hero 卡片），不放进下方模块流
                if (shelfId == 301 || shelfId == 1 || shelfId == 3) continue
                val shelfStyle = shelfObj.optInt("style", 0)
                val titleTemplate = shelfObj.optString("title_template", "").trim()
                val titleContent = shelfObj.optString("title_content", "").trim()
                val renderedTitle = when {
                    titleTemplate.isNotBlank() && titleTemplate.contains("{String}") ->
                        titleTemplate.replaceFirst("{String}", titleContent)
                    titleTemplate.isNotBlank() -> titleTemplate
                    else -> titleContent
                }.trim()

                val niches = shelfObj.optJSONArray("v_niche") ?: continue
                var firstNicheStyle = 0
                val cards = mutableListOf<QQRawFeedCard>()
                for (n in 0 until niches.length()) {
                    val nicheObj = niches.optJSONObject(n) ?: continue
                    if (firstNicheStyle == 0) firstNicheStyle = nicheObj.optInt("style", 0)
                    val cardsJson = nicheObj.optJSONArray("v_card") ?: continue
                    for (c in 0 until cardsJson.length()) {
                        val cardObj = cardsJson.optJSONObject(c) ?: continue
                        parseRawFeedCard(cardObj, account)?.let { cards.add(it) }
                    }
                }
                if (cards.isNotEmpty()) {
                    parsedShelves.add(
                        QQRawFeedShelf(
                            shelfId = shelfId,
                            style = shelfStyle,
                            nicheStyle = firstNicheStyle,
                            titleTemplate = titleTemplate,
                            titleContent = titleContent,
                            renderedTitle = renderedTitle,
                            cards = cards
                        )
                    )
                }
            }
            QQRawRecommendFeed(shelves = parsedShelves, loadMark = loadMark)
        }
    }

    internal fun recommendedPlaylistId(card: JSONObject): Long? {
        val misc = card.optJSONObject("miscellany")
        // dirid is an account-local folder. Prefer the global playlist ID, and only
        // accept a general card/jump ID on a recognized playlist card.
        val explicit = sequenceOf("disstid", "dissid", "diss_id", "tid").flatMap { field ->
            sequenceOf(misc?.optString(field), card.optString(field))
        }.mapNotNull { it?.trim()?.toLongOrNull() }.firstOrNull { it >= 1000L }
        if (explicit != null) return explicit
        val playlistCard = card.optInt("style", -1) in setOf(1, 2, 13, 35, 40, 200, 201, 5104, 6170) ||
            card.optInt("type", -1) in setOf(10002, 10014, 10025, 14) || misc?.has("songnum") == true
        if (!playlistCard) return null
        return sequenceOf(card.optString("jump_id"), card.optString("id"), misc?.optString("dirid"))
            .mapNotNull { it?.trim()?.toLongOrNull() }.firstOrNull { it >= 1000L }
    }

    private fun parseRawFeedCard(card: JSONObject, account: MusicAccount): QQRawFeedCard? {
        val misc = card.optJSONObject("miscellany")
        val id = card.optString("id", "").ifBlank { card.optString("jump_id", "") }.trim()
        val style = card.optInt("style", -1)
        val svrType = card.optInt("type", -1)
        val subType = card.optInt("subtype", card.optInt("sub_type", -1))
        val title = card.optString("title", "").trim()
        val subTitle = card.optString("subtitle", card.optString("sub_title", "")).trim()
        val cover = card.optString("cover", "")
            .ifBlank { misc?.optString("cover", "").orEmpty() }
            .replace("http://", "https://")
            .trim()
            .ifBlank { null }
        val playCount = card.optLong("cnt", 0L).takeIf { it > 0L }
            ?: misc?.optString("listen_num", "")?.toLongOrNull()
            ?: misc?.optString("play_cnt", "")?.toLongOrNull()
            ?: 0L
        val feedKey = misc?.optString("feedKey", "").orEmpty()
            .ifBlank { misc?.optString("feed_key", "").orEmpty() }
            .ifBlank { card.optString("feedKey", "") }
            .trim()

        val tagList = mutableListOf<String>()
        val tagsArr = card.optJSONArray("tags")
        if (tagsArr != null) {
            for (i in 0 until tagsArr.length()) {
                val t = tagsArr.optJSONObject(i)
                val label = t?.optString("tag", "").orEmpty()
                    .ifBlank { t?.optString("name", "").orEmpty() }
                    .ifBlank { tagsArr.optString(i, "") }
                    .trim()
                if (label.isNotBlank() && label.length <= 16) tagList.add(label)
            }
        }
        val reason = misc?.optString("rcmd_reason", "").orEmpty()
            .ifBlank { misc?.optString("reason", "").orEmpty() }
            .ifBlank { misc?.optString("recom_reason", "").orEmpty() }
            .trim()
        val favCountText = misc?.optString("song_cnt", "").orEmpty()
            .ifBlank { misc?.optString("fav_num", "").orEmpty() }
            .ifBlank { misc?.optString("fav_cnt", "").orEmpty() }
            .trim()
        val typeTag = misc?.optString("typeTag", "").orEmpty().trim()

        // 0) 解析相似歌曲合集卡（SimilarSongViewHolder: 卡片表面展示 3 首，点击后底层实际携带最多 15 首曲目入队）
        val groupSongsArr = card.optJSONArray("SongList") ?: card.optJSONArray("Tracks")
        val parsedGroupSongs = if (groupSongsArr != null && groupSongsArr.length() >= 3) {
            parseQQSongList(groupSongsArr).take(15).map { it.copy(accountKey = account.key) }
        } else {
            emptyList()
        }

        // 1) 优先尝试解析为单曲
        var parsedSong: RemoteSong? = null
        if (parsedGroupSongs.size < 3) {
            val trackObj = card.optJSONObject("track")
            if (trackObj != null) {
                parsedSong = parseQQSongList(JSONArray().put(trackObj)).firstOrNull()?.copy(accountKey = account.key)
            }
            if (parsedSong == null) {
                val mid = card.optString("songmid", "")
                    .ifBlank { misc?.optString("songmid", "").orEmpty() }
                    .ifBlank { misc?.optString("song_mid", "").orEmpty() }
                    .trim()
                if (mid.isNotBlank() && title.isNotBlank()) {
                    val singerMid = misc?.optString("singermid", "").orEmpty()
                        .ifBlank { misc?.optString("singer_mid", "").orEmpty() }
                    val mediaMid = misc?.optString("media_mid", "").orEmpty()
                        .ifBlank { misc?.optString("strMediaMid", "").orEmpty() }
                    val albumMid = misc?.optString("albummid", "").orEmpty()
                    val resolvedCover = cover ?: albumMid.takeIf { it.isNotBlank() }
                        ?.let { "https://y.gtimg.cn/music/photo_new/T002R500x500M000$it.jpg" }
                    val singerText = misc?.optString("singername", "").orEmpty()
                        .ifBlank { subTitle }
                        .ifBlank { "群星" }
                    parsedSong = RemoteSong(
                        platform = MusicPlatform.QQ_MUSIC,
                        songId = mid,
                        title = title,
                        artist = singerText,
                        album = misc?.optString("albumname", "").orEmpty(),
                        coverUrl = resolvedCover,
                        extra = buildMap {
                            if (id.isNotBlank() && id.all(Char::isDigit)) put("qq_song_id", id)
                            if (singerMid.isNotBlank()) put("singer_mid", singerMid)
                            if (mediaMid.isNotBlank()) put("media_mid", mediaMid)
                            if (reason.length >= 4) put("rec_reason", reason)
                        },
                        accountKey = account.key
                    )
                }
            }
        }

        // 2) 若非单曲且非 3 歌合集，带有效数字歌单 ID 时解析为推荐歌单
        var parsedPlaylist: RemotePlaylist? = null
        if (parsedSong == null && parsedGroupSongs.size < 3) {
            val validDissId = recommendedPlaylistId(card)
            if (validDissId != null && title.isNotBlank()) {
                val creator = misc?.optString("creator", "").orEmpty()
                    .ifBlank { misc?.optString("nick", "").orEmpty() }
                parsedPlaylist = RemotePlaylist(
                    platform = MusicPlatform.QQ_MUSIC,
                    playlistId = validDissId.toString(),
                    name = title,
                    coverUrl = cover,
                    songCount = misc?.optString("songnum", "")?.toIntOrNull() ?: 0,
                    playCount = playCount,
                    description = reason.ifBlank { subTitle },
                    creatorNickname = creator,
                    accountKey = account.key
                )
            }
        }

        if (parsedSong == null && parsedPlaylist == null && parsedGroupSongs.size < 3) return null
        return QQRawFeedCard(
            id = id.ifBlank {
                parsedSong?.songId ?: parsedPlaylist?.playlistId ?: parsedGroupSongs.firstOrNull()?.songId.orEmpty()
            },
            style = style,
            svrType = svrType,
            subType = subType,
            title = title.ifBlank { parsedSong?.title ?: parsedPlaylist?.name.orEmpty() },
            subTitle = subTitle,
            coverUrl = cover ?: parsedSong?.coverUrl ?: parsedPlaylist?.coverUrl,
            playCount = playCount,
            tags = tagList.distinct(),
            reason = reason,
            feedKey = feedKey.ifBlank { "${style}_${id}" },
            song = parsedSong,
            playlist = parsedPlaylist,
            groupSongs = parsedGroupSongs,
            typeTag = typeTag,
            favCountText = favCountText
        )
    }

    /**
     * 按 QQ 音乐官方分类标签拉取真实歌单列表（用于补充「你的歌单宝藏库 / 你的私荐歌单 / 你的歌单补给站」与瀑布流歌单池）。
     */
    suspend fun fetchCategoryPlaylists(
        categoryId: Int,
        account: MusicAccount,
        limit: Int = 20,
        offset: Int = 0
    ): Result<List<RemotePlaylist>> = withContext(Dispatchers.IO) {
        runCatching {
            val end = (offset + limit - 1).coerceAtLeast(offset)
            val url = "https://c.y.qq.com/splcloud/fcgi-bin/fcg_get_diss_by_tag.fcg" +
                "?picmid=1&rnd=${Math.random()}&g_tk=${csrfToken(account)}&loginUin=${account.userId}&hostUin=0&format=json" +
                "&inCharset=utf8&outCharset=utf-8&notice=0&platform=yqq.json&needNewCode=0" +
                "&categoryId=$categoryId&sortId=5&sin=$offset&ein=$end"
            val resp = HttpHelper.get(url, accountHeaders(account), timeoutMs = 5500)
            val list = JSONObject(stripJsonp(resp.body))
                .optJSONObject("data")
                ?.optJSONArray("list")
                ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until list.length()) {
                    val obj = list.optJSONObject(i) ?: continue
                    val dissId = obj.optString("dissid", "").trim()
                    val name = obj.optString("dissname", "").trim()
                    val cover = obj.optString("imgurl", "").replace("http://", "https://").trim().ifBlank { null }
                    if ((dissId.toLongOrNull() ?: 0L) < 1000L || name.isBlank() || cover == null) continue
                    val listenNum = obj.optLong("listennum", 0L)
                    val creator = obj.optJSONObject("creator")?.optString("name", "").orEmpty().trim()
                    val intro = obj.optString("introduction", "").trim()
                    add(
                        RemotePlaylist(
                            platform = MusicPlatform.QQ_MUSIC,
                            playlistId = dissId,
                            name = name,
                            coverUrl = cover,
                            playCount = listenNum,
                            description = intro,
                            creatorNickname = creator,
                            accountKey = account.key
                        )
                    )
                }
            }.distinctBy { it.playlistId }
        }
    }

    suspend fun fetchRadarRecommendSongs(account: MusicAccount, page: Int = 1): Result<List<RemoteSong>> =
        withContext(Dispatchers.IO) {
            runCatching { fetchRadarSongs(account, page).map { it.copy(accountKey = account.key) } }
        }

    suspend fun fetchPersonalRadioSongs(account: MusicAccount): Result<List<RemoteSong>> =
        withContext(Dispatchers.IO) {
            fetchPersonalRadioTracks(account, "")
        }

    suspend fun fetchSingerSongs(singerMid: String, account: MusicAccount): Result<List<RemoteSong>> =
        withContext(Dispatchers.IO) {
            runCatching { fetchSingerHotSongs(singerMid, account).map { it.copy(accountKey = account.key) } }
        }

    /**
     * 拉取 QQ 音乐「TOP Fav（百万收藏）」真实 50 首每日更新个性化歌单（移植自 yakult-green-tea/qq-music-api MIT `authenticatedReads.ts`）：
     * `music.srfDissInfo.aiDissInfo / uniform_get_Dissinfo`（`disstid = 211111`）。
     */
    suspend fun fetchTopFavSongs(
        account: MusicAccount,
        shelfMeta: QQV21ShelfCardMeta? = null
    ): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val dissId = shelfMeta?.cardId?.toLongOrNull()?.takeIf { it > 0L } ?: 211111L
            val fromAi = fetchUniformAlgorithmicDissSongs(account, dissId)
            if (fromAi.isNotEmpty()) {
                return@runCatching fromAi.map { it.copy(accountKey = account.key) }
            }
            // 兜底：若登录态暂不可用，拉取热歌榜/流行指数榜（避免与每日30首完全撞车）
            fetchTopList(4).getOrNull().orEmpty().take(50)
                .ifEmpty { fetchTopList(26).getOrNull().orEmpty().take(50) }
                .map { it.copy(accountKey = account.key) }
        }
    }

    /**
     * 拉取 QQ 音乐「Star MiX（歌手漫游）」真实个性化算法歌单（移植自 yakult-green-tea/qq-music-api MIT `authenticatedReads.ts`）：
     * `music.srfDissInfo.aiDissInfo / uniform_get_Dissinfo`（`disstid = 211192`）。
     */
    suspend fun fetchStarMixSongs(
        account: MusicAccount,
        shelfMeta: QQV21ShelfCardMeta? = null
    ): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val dissId = shelfMeta?.cardId?.toLongOrNull()?.takeIf { it > 0L } ?: 211192L
            val fromAi = fetchUniformAlgorithmicDissSongs(account, dissId)
            if (fromAi.isNotEmpty()) {
                return@runCatching fromAi.map { it.copy(accountKey = account.key) }
            }
            // 兜底：从我喜欢中随机挑选一位歌手拉取热歌流
            val seedSongs = fetchPlaylistSongs("201", account, favorite = true).getOrNull().orEmpty()
                .ifEmpty { fetchTopList(4).getOrNull().orEmpty() }
                .ifEmpty { fetchTopList(26).getOrNull().orEmpty() }
            val seedSingerMid = seedSongs.shuffled().firstNotNullOfOrNull { s ->
                s.extra["singer_mid"]?.takeIf { it.isNotBlank() }
            }
            if (!seedSingerMid.isNullOrBlank()) {
                val singerSongs = fetchSingerHotSongs(seedSingerMid, account)
                if (singerSongs.isNotEmpty()) {
                    return@runCatching singerSongs.map { it.copy(accountKey = account.key) }
                }
            }
            seedSongs.shuffled().take(30).map { it.copy(accountKey = account.key) }
        }
    }

    /**
     * 拉取 QQ 音乐「New Songs（新歌推荐）」真实个性化算法歌单（移植自 yakult-green-tea/qq-music-api MIT `authenticatedReads.ts`）：
     * `music.srfDissInfo.aiDissInfo / uniform_get_Dissinfo`（`disstid = 211207`）。
     */
    suspend fun fetchNewSongsCardSongs(
        account: MusicAccount,
        shelfMeta: QQV21ShelfCardMeta? = null
    ): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val dissId = shelfMeta?.cardId?.toLongOrNull()?.takeIf { it > 0L } ?: 211207L
            val fromAi = fetchUniformAlgorithmicDissSongs(account, dissId)
            if (fromAi.isNotEmpty()) {
                return@runCatching fromAi.map { it.copy(accountKey = account.key) }
            }
            fetchDiscoveryNewSongs(5).getOrNull().orEmpty()
                .ifEmpty { fetchTopList(27).getOrNull().orEmpty().take(30) }
                .map { it.copy(accountKey = account.key) }
        }
    }

    /**
     * 读取 QQ 音乐「每日30首」账号系统目录 202（移植自 yakult-green-tea/qq-music-api MIT `dailySongs.ts`）：
     * `music.srfDissInfo.aiDissInfo / uniform_get_Dissinfo` + `{ dirid: 202, optype: 3, tag: 1, userinfo: 0, pic_dpi: 300 }`。
     */
    private fun fetchUniformDaily30Songs(account: MusicAccount, dirId: Long = 202L): List<RemoteSong> {
        val param = JSONObject()
            .put("dirid", dirId)
            .put("optype", 3)
            .put("tag", 1)
            .put("userinfo", 0)
            .put("pic_dpi", 300)
        val data = postAndroidMusicu(
            account = account,
            module = "music.srfDissInfo.aiDissInfo",
            method = "uniform_get_Dissinfo",
            param = param
        )
        if (data != null && data.optInt("code", 0) == 0) {
            val rows = data.optJSONArray("songlist")
            if (rows != null && rows.length() > 0) {
                val parsed = parseQQSongList(rows)
                if (parsed.isNotEmpty()) return parsed
            }
        }
        // 二次兼容：若服务端要求 CgiGetDiss 读 dirid=202
        val cgiParam = JSONObject()
            .put("disstid", 0L)
            .put("dirid", dirId)
            .put("tag", true)
            .put("song_begin", 0)
            .put("song_num", 30)
            .put("userinfo", true)
            .put("orderlist", true)
            .put("onlysonglist", false)
            .put("enc_host_uin", account.extra["euin"].orEmpty())
        val cgiData = postAndroidMusicu(
            account = account,
            module = "music.srfDissInfo.DissInfo",
            method = "CgiGetDiss",
            param = cgiParam
        )
        if (cgiData != null && cgiData.optInt("code", 0) == 0) {
            val rows = cgiData.optJSONArray("songlist")
            if (rows != null && rows.length() > 0) {
                val parsed = parseQQSongList(rows)
                if (parsed.isNotEmpty()) return parsed
            }
        }
        return emptyList()
    }

    /**
     * 带登录凭据读取 QQ 音乐算法歌单（百万收藏 `211111` / 歌手漫游 `211192` / 新歌推荐 `211207`），
     * 1:1 移植自 yakult-green-tea/qq-music-api MIT `authenticatedReads.ts` `getAuthenticatedSongListDetail`：
     * `music.srfDissInfo.aiDissInfo / uniform_get_Dissinfo`（`disstid`, `userinfo=1`, `tag=1`, `orderlist=1`,
     * `song_begin=0`, `song_num=100`, `onlysonglist=0`, `enc_host_uin=""`）。
     */
    private fun fetchUniformAlgorithmicDissSongs(account: MusicAccount, dissId: Long): List<RemoteSong> {
        val param = JSONObject()
            .put("disstid", dissId)
            .put("userinfo", 1)
            .put("tag", 1)
            .put("orderlist", 1)
            .put("song_begin", 0)
            .put("song_num", 100)
            .put("onlysonglist", 0)
            .put("enc_host_uin", "")
        val data = postAndroidMusicu(
            account = account,
            module = "music.srfDissInfo.aiDissInfo",
            method = "uniform_get_Dissinfo",
            param = param
        ) ?: return emptyList()
        if (data.optInt("code", 0) != 0) return emptyList()
        val rows = data.optJSONArray("songlist") ?: return emptyList()
        return parseQQSongList(rows)
    }

    /**
     * QQ 音乐个性化雷达刷歌（移植自 yakult-green-tea/qq-music-api MIT `radar.ts`）：
     * `music.recommend.TrackRelationServer / GetRadarSong`。
     */
    private fun fetchRadarSongs(account: MusicAccount, page: Int = 1): List<RemoteSong> {
        val param = JSONObject()
            .put("Page", page)
            .put("ReqType", 0)
            .put("FavSongs", JSONArray())
            .put("EntranceSongs", JSONArray())
        val data = postAndroidMusicu(
            account = account,
            module = "music.recommend.TrackRelationServer",
            method = "GetRadarSong",
            param = param
        ) ?: return emptyList()
        val entries = data.optJSONArray("VecSongs") ?: return emptyList()
        val tracks = JSONArray()
        for (i in 0 until entries.length()) {
            val track = entries.optJSONObject(i)?.optJSONObject("Track") ?: continue
            tracks.put(track)
        }
        return parseQQSongList(tracks)
    }

    /**
     * 统一 Android 客户端 `musicu.fcg` RPC 请求器（移植自 yakult-green-tea/qq-music-api MIT `musicuProtocol.ts` + `androidDevice.ts`）：
     * 1) 首选 Android `ct = 11, cv = 14090008` + 规范纯数字 `Cookie` + `QQMusic 14090008(android 10)` UA；
     * 2) 若账号 `tmeLoginType` 为非 1/2（如 MQTT 6）且被拒，自动以 `tmeLoginType = 2` 重试一次；
     * 3) 若仍被拒，以官方网页播放器身份（`ct = 24, cv = 4747474, platform = "yqq.json"` + `g_tk` + `Cookie`）兜底一次。
     */
    private fun postAndroidMusicu(
        account: MusicAccount,
        module: String,
        method: String,
        param: JSONObject,
        timeoutMs: Int = 5500
    ): JSONObject? {
        val rawLoginType = account.extra["tmeLoginType"]?.toIntOrNull()
            ?: if (account.extra.containsKey("wxopenid")) 1 else 2
        val attempts = buildList {
            add(androidMusicuComm(account, rawLoginType) to androidMusicuHeaders(account))
            if (rawLoginType != 1 && rawLoginType != 2) {
                add(androidMusicuComm(account, 2) to androidMusicuHeaders(account))
            }
            add(webPlayerMusicuComm(account) to webPlayerMusicuHeaders(account))
        }
        for ((comm, headers) in attempts) {
            val data = runCatching {
                val payload = JSONObject()
                    .put("comm", comm)
                    .put(
                        "req_0",
                        JSONObject()
                            .put("module", module)
                            .put("method", method)
                            .put("param", param)
                    )
                val resp = HttpHelper.post(
                    "https://u.y.qq.com/cgi-bin/musicu.fcg",
                    payload.toString(),
                    "application/json",
                    headers,
                    timeoutMs = timeoutMs
                )
                val root = JSONObject(resp.body)
                if (root.optInt("code", -1) != 0) return@runCatching null
                val item = root.optJSONObject("req_0") ?: return@runCatching null
                if (item.optInt("code", -1) != 0) return@runCatching null
                if (item.has("subcode") && item.optInt("subcode", 0) != 0) return@runCatching null
                item.optJSONObject("data")
            }.getOrNull()
            if (data != null) return data
        }
        return null
    }

    private fun androidMusicuComm(account: MusicAccount, loginType: Int): JSONObject {
        val rawUid = account.userId.trim().trimStart('o', 'O')
        val token = account.extra["qm_keyst"]
            ?: account.extra["qqmusic_key"]
            ?: account.extra["musickey"]
            ?: account.token
        return JSONObject().apply {
            put("ct", 11)
            put("cv", 14090008)
            put("v", 14090008)
            put("chid", "10003505")
            put("tmeAppID", "qqmusic")
            put("QIMEI", "")
            put("QIMEI36", "")
            put("OpenUDID", syntheticOpenUdid)
            put("udid", syntheticOpenUdid)
            put("OpenUDID2", syntheticOpenUdid)
            put("aid", syntheticAndroidId)
            put("os_ver", "10")
            put("phonetype", "MI 6")
            put("devicelevel", "29")
            put("newdevicelevel", "29")
            put("rom", "xiaomi/iarim/sagit:10/eomam.200122.001/$syntheticRomDigits:user/release-keys")
            if (rawUid.isNotBlank()) put("qq", rawUid)
            if (token.isNotBlank()) put("authst", token)
            if (loginType > 0) put("tmeLoginType", loginType)
        }
    }

    private fun androidMusicuHeaders(account: MusicAccount): Map<String, String> {
        val rawUid = account.userId.trim().trimStart('o', 'O')
        val token = account.extra["qm_keyst"]
            ?: account.extra["qqmusic_key"]
            ?: account.extra["musickey"]
            ?: account.token
        val cookie = buildList {
            if (rawUid.isNotBlank()) {
                add("uin=$rawUid")
                add("qqmusic_uin=$rawUid")
            }
            if (token.isNotBlank()) {
                add("qm_keyst=$token")
                add("qqmusic_key=$token")
            }
        }.joinToString("; ")
        return buildMap {
            put("User-Agent", "QQMusic 14090008(android 10)")
            if (cookie.isNotBlank()) put("Cookie", cookie)
        }
    }

    private fun webPlayerMusicuComm(account: MusicAccount): JSONObject {
        val rawUid = account.userId.trim().trimStart('o', 'O')
        val gtk = csrfToken(account)
        return JSONObject().apply {
            put("ct", 24)
            put("cv", 4747474)
            put("platform", "yqq.json")
            put("format", "json")
            put("inCharset", "utf-8")
            put("outCharset", "utf-8")
            put("notice", 0)
            put("needNewCode", 1)
            put("uin", rawUid.ifBlank { "0" })
            put("g_tk", gtk)
            put("g_tk_new_20200303", gtk)
        }
    }

    private fun webPlayerMusicuHeaders(account: MusicAccount): Map<String, String> {
        val rawUid = account.userId.trim().trimStart('o', 'O')
        val token = account.extra["qm_keyst"]
            ?: account.extra["qqmusic_key"]
            ?: account.extra["musickey"]
            ?: account.token
        val cookie = buildList {
            if (rawUid.isNotBlank()) {
                add("uin=$rawUid")
                add("qqmusic_uin=$rawUid")
            }
            if (token.isNotBlank()) {
                add("qm_keyst=$token")
                add("qqmusic_key=$token")
            }
        }.joinToString("; ")
        return buildMap {
            put("Referer", "https://y.qq.com/")
            put("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            if (cookie.isNotBlank()) put("Cookie", cookie)
        }
    }

    private fun fetchSingerHotSongs(singerMid: String, account: MusicAccount): List<RemoteSong> = runCatching {
        val payload = JSONObject()
            .put("comm", JSONObject().put("ct", 24).put("cv", 0).put("format", "json"))
            .put(
                "singerSongs",
                JSONObject()
                    .put("module", "musichall.song_list_server")
                    .put("method", "GetSingerSongList")
                    .put(
                        "param",
                        JSONObject()
                            .put("singerMid", singerMid)
                            .put("order", 1)
                            .put("begin", 0)
                            .put("num", 25)
                    )
            )
        val resp = HttpHelper.post(
            "https://u.y.qq.com/cgi-bin/musicu.fcg",
            payload.toString(),
            "application/json",
            accountHeaders(account),
            timeoutMs = 5000
        )
        val data = JSONObject(resp.body).optJSONObject("singerSongs")?.optJSONObject("data")
            ?: return@runCatching emptyList()
        val list = data.optJSONArray("songList") ?: return@runCatching emptyList()
        parseQQSongList(list)
    }.getOrDefault(emptyList())

    /**
     * 提取单曲推荐文案/乐评简介（用于「For You」和「Daily 30」展开态双引号下方简介）：
     * 1) 优先取歌曲自带 rec_reason
     * 2) 调用 `music.pf_song_detail_svr / get_song_detail_yqq` 取官方歌曲简介
     * 3) 若简介为空且有数字 songId，回退取 QQ 音乐该曲首条热门评论
     */
    suspend fun fetchSongIntroBlurb(song: RemoteSong, account: MusicAccount? = null): String? = withContext(Dispatchers.IO) {
        if (song.songId.isBlank()) return@withContext null
        songIntroCache[song.songId]?.let { return@withContext it }
        val inline = song.extra["rec_reason"]?.trim()?.takeIf { it.length >= 6 }
        if (inline != null) {
            songIntroCache[song.songId] = inline
            return@withContext inline
        }

        // 1. 官方歌曲详情简介（get_song_detail_yqq）
        val detailIntro = runCatching {
            val payload = JSONObject()
                .put("comm", musicuComm(account))
                .put(
                    "detail",
                    JSONObject()
                        .put("module", "music.pf_song_detail_svr")
                        .put("method", "get_song_detail_yqq")
                        .put("param", JSONObject().put("song_mid", song.songId))
                )
            val resp = HttpHelper.post(
                "https://u.y.qq.com/cgi-bin/musicu.fcg",
                payload.toString(),
                "application/json",
                accountHeaders(account),
                timeoutMs = 5000
            )
            val info = JSONObject(resp.body)
                .optJSONObject("detail")
                ?.optJSONObject("data")
                ?.optJSONObject("info")
            val introArr = info?.optJSONObject("intro")?.optJSONArray("content")
            val raw = introArr?.optJSONObject(0)?.optString("value", "").orEmpty()
            cleanBlurbText(raw)
        }.getOrNull()
        if (!detailIntro.isNullOrBlank()) {
            songIntroCache[song.songId] = detailIntro
            return@withContext detailIntro
        }

        // 2. 热门评论兜底（cover/翻唱曲目常见无官方简介但有高赞乐评）
        val numericId = song.extra["qq_song_id"]?.takeIf { it.isNotBlank() && it.all(Char::isDigit) && it != "0" }
        if (numericId != null) {
            val hotComment = runCatching {
                val url = "https://c.y.qq.com/base/fcgi-bin/fcg_global_comment_h5.fcg" +
                    "?g_tk=5381&loginUin=0&hostUin=0&format=json&inCharset=utf8&outCharset=utf-8" +
                    "&notice=0&platform=yqq.json&needNewCode=0&cid=205360772&reqtype=2&biztype=1" +
                    "&topid=$numericId&cmd=8&needmusiccrit=0&pagenum=0&pagesize=5&domain=qq.com&ct=24&cv=10101010"
                val resp = HttpHelper.get(url, accountHeaders(account), timeoutMs = 4500)
                val root = JSONObject(stripJsonp(resp.body))
                val list = root.optJSONObject("hot_comment")?.optJSONArray("commentlist")
                    ?: root.optJSONObject("comment")?.optJSONArray("commentlist")
                    ?: JSONArray()
                var picked: String? = null
                for (i in 0 until list.length()) {
                    val text = cleanBlurbText(list.optJSONObject(i)?.optString("rootcommentcontent", "").orEmpty())
                    if (text != null && text.length in 10..180) {
                        picked = text
                        break
                    }
                }
                picked
            }.getOrNull()
            if (!hotComment.isNullOrBlank()) {
                songIntroCache[song.songId] = hotComment
                return@withContext hotComment
            }
        }
        null
    }

    private fun cleanBlurbText(raw: String): String? {
        if (raw.isBlank()) return null
        val cleaned = raw
            .replace(Regex("\\[em\\][^\\[]*\\[/em\\]"), "")
            .replace("\\n", " ")
            .replace('\n', ' ')
            .replace('\r', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.takeIf { it.length >= 6 }
    }

    private fun fetchPersonalRadioTracks(account: MusicAccount, poolId: String): Result<List<RemoteSong>> = runCatching {
        val collected = linkedMapOf<String, RemoteSong>()
        // 移植自 yakult-green-tea/qq-music-api MIT `guessYouLike.ts`：单次固定回 5 首，连拉 3 批去重补足 ~15 首个性化电台曲目
        repeat(3) { batch ->
            val param = if (poolId.isNotBlank()) {
                JSONObject()
                    .put("id", 99)
                    .put("num", 5)
                    .put("ext", JSONObject().put("scene_id", poolId))
            } else {
                JSONObject()
                    .put("id", 99)
                    .put("firstplay", if (batch == 0) 1 else 0)
                    .put("num", 15)
            }
            val data = postAndroidMusicu(
                account = account,
                module = "music.radioProxy.MbTrackRadioSvr",
                method = "get_radio_track",
                param = param
            ) ?: return@repeat
            val tracks = data.optJSONArray("tracks") ?: return@repeat
            val extras = data.optJSONArray("extras")
            val parsed = parseQQSongList(tracks)
            if (parsed.isEmpty()) return@repeat
            val enriched = if (extras != null && extras.length() == parsed.size) {
                parsed.mapIndexed { idx, song ->
                    val ex = extras.optJSONObject(idx)
                    val reason = ex?.optString("reason", "").orEmpty()
                        .ifBlank { ex?.optJSONArray("RecReasons")?.optString(0, "").orEmpty() }
                    if (reason.isNotBlank()) song.copy(extra = song.extra + ("rec_reason" to reason)) else song
                }
            } else {
                parsed
            }
            val before = collected.size
            for (s in enriched) {
                if (s.songId.isNotBlank()) collected.putIfAbsent(s.songId, s.copy(accountKey = account.key))
            }
            if (collected.size == before || collected.size >= 15) return@runCatching collected.values.toList()
        }
        collected.values.toList()
    }

    /**
     * 调用 QQ 音乐推荐首页接口 `music.recommend.RecommendFeed / get_recommend_feed`（Android `ct = 11` 协议），
     * 提取 Shelf 301 中「Daily 30」或 Shelf 207「大家都在听」歌曲。
     */
    private suspend fun fetchRecommendFeedShelfSongs(
        account: MusicAccount,
        wantDaily30: Boolean
    ): List<RemoteSong> = runCatching {
        val ext = JSONObject()
            .put("is_20_style", "1")
            .put("is_21_foryou_style", "1")
            .put("has_login", "1")
        val param = JSONObject()
            .put("direction", 0)
            .put("page", 1)
            .put("s_num", 0)
            .put("client_time", System.currentTimeMillis() / 1000L)
            .put("v_cache", JSONArray())
            .put("ext", ext)
        val data = postAndroidMusicu(
            account = account,
            module = "music.recommend.RecommendFeed",
            method = "get_recommend_feed",
            param = param
        ) ?: return@runCatching emptyList()
        val shelves = data.optJSONArray("v_shelf") ?: return@runCatching emptyList()

        val foundSongs = linkedMapOf<String, RemoteSong>()
        var dailyDirId = 202L
        for (s in 0 until shelves.length()) {
            val shelf = shelves.optJSONObject(s) ?: continue
            val shelfId = shelf.optInt("id", -1)
            val niches = shelf.optJSONArray("v_niche") ?: continue
            for (n in 0 until niches.length()) {
                val cards = niches.optJSONObject(n)?.optJSONArray("v_card") ?: continue
                for (c in 0 until cards.length()) {
                    val card = cards.optJSONObject(c) ?: continue
                    val cardStyle = card.optInt("style", -1)
                    val title = card.optString("title", "")
                    if (wantDaily30 && shelfId == 301 && (cardStyle == 234 || title.contains("每日30") || title.contains("Daily"))) {
                        val misc = card.optJSONObject("miscellany")
                        misc?.optString("dirid", "")?.toLongOrNull()?.takeIf { it > 0L }?.let { dailyDirId = it }
                    }
                    if (!wantDaily30 && shelfId == 207) {
                        val mid = card.optString("songmid", "").ifBlank {
                            card.optJSONObject("miscellany")?.optString("songmid", "").orEmpty()
                        }
                        val songTitle = card.optString("title", "")
                        val sub = card.optString("subtitle", card.optString("sub_title", ""))
                        val cover = card.optString("cover", "").replace("http://", "https://").ifBlank { null }
                        val numId = card.optString("id", "")
                        if (mid.isNotBlank() && songTitle.isNotBlank()) {
                            foundSongs.putIfAbsent(
                                mid,
                                RemoteSong(
                                    platform = MusicPlatform.QQ_MUSIC,
                                    songId = mid,
                                    title = songTitle,
                                    artist = sub.ifBlank { "群星" },
                                    coverUrl = cover,
                                    extra = buildMap {
                                        if (numId.isNotBlank()) put("qq_song_id", numId)
                                    },
                                    accountKey = account.key
                                )
                            )
                        }
                    }
                }
            }
        }
        if (wantDaily30) {
            val songs = fetchUniformDaily30Songs(account, dailyDirId)
            if (songs.isNotEmpty()) return@runCatching songs
        }
        foundSongs.values.toList()
    }.getOrDefault(emptyList())

    /**
     * 按 QQ 音乐官方分类标签 ID 拉取歌单并随机抽取歌曲（用于 24 个音乐风格与生活场景模式）。
     */
    private suspend fun fetchCategoryPlaylistSongs(
        categoryId: Int,
        account: MusicAccount,
        limit: Int = 24
    ): List<RemoteSong> = runCatching {
        val url = "https://c.y.qq.com/splcloud/fcgi-bin/fcg_get_diss_by_tag.fcg" +
            "?picmid=1&rnd=${Math.random()}&g_tk=5381&loginUin=0&hostUin=0&format=json" +
            "&inCharset=utf8&outCharset=utf-8&notice=0&platform=yqq.json&needNewCode=0" +
            "&categoryId=$categoryId&sortId=5&sin=0&ein=15"
        val resp = HttpHelper.get(url, accountHeaders(account), timeoutMs = 5000)
        val list = JSONObject(stripJsonp(resp.body))
            .optJSONObject("data")
            ?.optJSONArray("list")
            ?: return@runCatching emptyList()
        val dissIds = mutableListOf<String>()
        for (i in 0 until list.length()) {
            val id = list.optJSONObject(i)?.optString("dissid", "").orEmpty()
            if (id.isNotBlank()) dissIds.add(id)
        }
        if (dissIds.isEmpty()) return@runCatching emptyList()
        val pickedIds = dissIds.shuffled().take(2)
        val out = linkedMapOf<String, RemoteSong>()
        for (dissId in pickedIds) {
            val songs = fetchPlaylistSongs(dissId, account, favorite = false).getOrNull().orEmpty()
            for (s in songs.shuffled()) {
                out.putIfAbsent(s.songId, s.copy(accountKey = account.key))
                if (out.size >= limit) break
            }
            if (out.size >= limit) break
        }
        out.values.toList()
    }.getOrDefault(emptyList())

    private fun musicuComm(account: MusicAccount?, ct: Int = 11): JSONObject {
        val rawUid = account?.userId?.takeIf { it.isNotBlank() && it.all(Char::isDigit) }.orEmpty()
        val commUin: Any = rawUid.takeIf { it.isNotEmpty() }
            ?.let { runCatching { BigInteger(it) }.getOrNull() } ?: 0L
        val token = account?.extra?.get("qm_keyst")
            ?: account?.extra?.get("qqmusic_key")
            ?: account?.token.orEmpty()
        val rawLoginType = account?.extra?.get("tmeLoginType")?.toIntOrNull() ?: 0
        // 1:1 对齐 QQ 音乐 V21 CommonParamsHelper：Android ct=11 传字符串 qq/authst/tmeLoginType("1"微信/"2"QQ)/openid
        val v21LoginType = when {
            rawLoginType == 1 -> "1"
            rawUid.isNotEmpty() || token.isNotBlank() -> "2"
            else -> ""
        }
        return JSONObject().apply {
            put("uin", commUin)
            if (rawUid.isNotEmpty()) put("qq", rawUid)
            if (ct == 11) {
                put("ct", "11")
                put("cv", "21000608")
            } else {
                put("ct", ct)
                put("cv", 0)
            }
            put("format", "json")
            put("tmeAppID", "qqmusic")
            put("g_tk", csrfToken(account))
            put("guid", qqGuid())
            if (token.isNotBlank()) put("authst", token)
            if (v21LoginType.isNotEmpty()) {
                put("tmeLoginType", if (ct == 11) v21LoginType else v21LoginType.toInt())
            }
            account?.extra?.get("wxopenid")?.takeIf { it.isNotBlank() }?.let { put("wxopenid", it) }
            account?.extra?.get("wxrefresh_token")?.takeIf { it.isNotBlank() }?.let { put("wxrefresh_token", it) }
            account?.extra?.get("psrf_qqopenid")?.takeIf { it.isNotBlank() }?.let { put("psrf_qqopenid", it) }
        }
    }

    private fun publicDiscoveryData(module: String, method: String, params: JSONObject): JSONObject {
        val payload = JSONObject()
            .put("comm", JSONObject().put("ct", 24).put("cv", 0).put("format", "json"))
            .put("req_1", JSONObject().put("module", module).put("method", method).put("param", params))
        val query = URLEncoder.encode(payload.toString(), "UTF-8")
        val response = HttpHelper.get(
            "https://u.y.qq.com/cgi-bin/musicu.fcg?data=$query",
            mapOf("Referer" to "https://y.qq.com/"),
            timeoutMs = 5000
        )
        check(response.code in 200..299) { "QQ音乐推荐读取失败" }
        val result = JSONObject(response.body).getJSONObject("req_1")
        check(result.getInt("code") == 0) { "QQ音乐推荐读取失败" }
        return result.getJSONObject("data")
    }

    private fun qqGuid(): String =
        (10_000_000_000L + (System.currentTimeMillis() % 89_999_999_999L)).toString()

    private fun stripJsonp(body: String): String {
        val start = body.indexOf('{')
        val end = body.lastIndexOf('}')
        return if (start >= 0 && end > start) body.substring(start, end + 1) else body
    }

    private fun parseQQSongList(songList: JSONArray): List<RemoteSong> {
        val result = mutableListOf<RemoteSong>()
        for (i in 0 until songList.length()) {
            val raw = songList.optJSONObject(i) ?: continue
            // 旧版接口把歌曲字段包在 data 里
            val item = raw.optJSONObject("track") ?: raw.optJSONObject("songInfo") ?: raw.optJSONObject("data") ?: raw
            val songMid = sequenceOf("mid", "songmid", "song_mid")
                .map { item.optString(it, "").trim() }
                .firstOrNull { it.isNotBlank() && it != "null" && it != "0" } ?: continue
            val numericId = item.optLong("id", item.optLong("songid", 0L))
            val songName = item.optString("name", item.optString("songname", "未知歌曲"))
            val interval = item.optLong("interval", 0L)

            val singers = item.optJSONArray("singer")
            val primarySingerMid = singers?.optJSONObject(0)?.optString("mid", "").orEmpty()
                .ifBlank { item.optString("singermid", "") }
            val artistName = if (singers != null && singers.length() > 0) {
                val names = mutableListOf<String>()
                for (s in 0 until singers.length()) {
                    names.add(singers.optJSONObject(s)?.optString("name", "").orEmpty())
                }
                names.filter { it.isNotBlank() }.joinToString(" / ")
            } else {
                item.optString("singername", "群星")
            }

            val album = item.optJSONObject("album")
            val albumMid = album?.optString("mid") ?: item.optString("albummid", "")
            val albumName = album?.optString("name") ?: item.optString("albumname", "")
            val coverUrl = if (albumMid.isNotBlank()) {
                "https://y.gtimg.cn/music/photo_new/T002R500x500M000$albumMid.jpg"
            } else null

            val mediaMid = item.optJSONObject("file")?.optString("media_mid", "").orEmpty()
                .ifBlank { item.optString("strMediaMid", "") }
                .ifBlank { item.optString("media_mid", "") }

            val inlineReason = raw.optString("reason", "")
                .ifBlank { item.optString("rec_reason", "") }
                .ifBlank { item.optString("subtitle", "") }
                .trim()
            val extraMap = buildMap {
                if (numericId > 0L) put("qq_song_id", numericId.toString())
                if (primarySingerMid.isNotBlank()) put("singer_mid", primarySingerMid)
                if (mediaMid.isNotBlank()) put("media_mid", mediaMid)
                if (inlineReason.length >= 6) put("rec_reason", inlineReason)
            }

            result.add(
                RemoteSong(
                    platform = MusicPlatform.QQ_MUSIC,
                    songId = songMid,
                    title = songName,
                    artist = artistName,
                    album = albumName,
                    durationMs = interval * 1000L,
                    coverUrl = coverUrl,
                    extra = extraMap
                )
            )
        }
        return result
    }
}
