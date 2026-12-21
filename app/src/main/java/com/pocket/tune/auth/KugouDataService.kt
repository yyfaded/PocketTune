package com.pocket.tune.auth

import com.pocket.tune.ui.home.RadioMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * 酷狗音乐数据提取服务
 */
class KugouDataService {

    private val fmMarks = java.util.concurrent.ConcurrentHashMap<String, Int>()
    @Volatile private var sceneCatalog: Triple<String, Long, JSONArray>? = null

    private suspend fun <T> sourceResult(block: suspend () -> T): Result<T> = withContext(Dispatchers.IO) {
        try {
            currentCoroutineContext().ensureActive()
            val value = block()
            currentCoroutineContext().ensureActive()
            Result.success(value)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    /** Log source/status/count only. Never log URLs, tokens, raw bodies or tracker credentials. */
    private fun gateway(
        source: String,
        path: String,
        account: MusicAccount?,
        extra: Map<String, String> = emptyMap(),
        body: String? = null,
        router: String? = null,
        ua: String? = null,
        // 2026-10-24：频道接口在 youth.kugou.com（反编译 `channel/protocol/p1.java` / `c0.java`），
        // 不是 gateway.kugou.com；签名方式相同（同一个 `com.kugou.common.network.y.e`），只换主机。
        host: String = "https://gateway.kugou.com"
    ): JSONObject {
        if (account != null && account.platform != MusicPlatform.KUGOU) {
            throw KugouSourceException(source, "WRONG_ACCOUNT")
        }
        val params = accountParams(account, extra)
        val headers = accountHeaders(params).toMutableMap()
        // 概念版发现页接口认 DiscoveryDRADProtocol 这个 UA，普通账号 UA 会 403/空数据。
        if (ua != null) headers["User-Agent"] = ua
        if (router != null) headers["x-router"] = router
        val response = try {
            val url = signedUrl("$host/$path", params, body.orEmpty())
            if (body == null) HttpHelper.get(url, headers, 10000)
            else HttpHelper.post(url, body, "application/json;charset=utf-8", headers, 10000)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            android.util.Log.w("KugouData", "source=$source transport=${error.javaClass.simpleName}")
            throw KugouSourceException(source, "NETWORK")
        }
        if (response.headers.any { (key, values) -> key.equals("ssa-code", true) && values.any(String::isNotBlank) }) {
            throw KugouSourceException(source, "VERIFICATION_REQUIRED")
        }
        if (response.code !in 200..299) throw KugouSourceException(source, "HTTP_${response.code}")
        val root = try { JSONObject(response.body) } catch (_: Exception) {
            throw KugouSourceException(source, "INVALID_RESPONSE")
        }
        val code = root.optInt("error_code", root.optInt("errcode", 0))
        if (root.optInt("status", 1) == 0 || code != 0) {
            android.util.Log.w("KugouData", "source=$source api_code=$code")
            throw KugouSourceException(source, "API_$code")
        }
        return root
    }

    private fun sourceSongs(root: JSONObject, source: String): List<RemoteSong> {
        val songs = KugouSongParser.list(root, source)
        android.util.Log.i("KugouData", "source=$source songs=${songs.size}")
        if (songs.isEmpty()) throw KugouSourceException(source, "EMPTY")
        return songs
    }

    /**
     * 1. 提取用户的个人歌单体系（包含“我喜欢”、用户自建歌单、收藏的歌单）
     */
    suspend fun fetchUserPlaylists(account: MusicAccount): Result<List<RemotePlaylist>> = withContext(Dispatchers.IO) {
        runCatching {
            // 用户 2026-10-23：按《PocketTune歌单接口修复文档》重写。
            // 官方协议 CloudMusicGetAllListProtocol：body 必须带
            // userid/token/total_ver/page/pagesize/type/support_*，Query 只签 plat。
            // 旧实现失败后会回退到已废弃的 /v3/user/playlist（502），把真实错误全吞成空列表，
            // 现在不做任何兜底：失败就是失败，交给上层显示「请先登录 / 加载失败」。
            val lists = linkedMapOf<String, RemotePlaylist>()
            val pageSize = 30
            for (page in 1..500) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val body = JSONObject()
                    .put("userid", account.userId?.toLongOrNull() ?: 0L)
                    .put("token", account.token)
                    .put("total_ver", 0)
                    .put("page", page)
                    .put("pagesize", pageSize)
                    .put("type", 2)
                    .put("support_per", 1)
                    .put("support_theme", 1)
                    .put("support_pub", 1)
                    .put("support_set", 1)
                    .toString()
                val root = gateway(
                    source = "cloudlist",
                    path = "/cloudlist.service/v8/get_all_list",
                    account = account,
                    extra = mapOf("plat" to "1"),
                    body = body,
                    ua = KUGOU_UA
                )
                val data = root.getJSONObject("data")
                val total = data.optInt("list_count", -1)
                val info = data.optJSONArray("info")
                    ?: if (total == 0) JSONArray() else throw KugouSourceException("cloudlist", "EMPTY_RESPONSE")
                val previousSize = lists.size
                for (i in 0 until info.length()) {
                    val item = info.optJSONObject(i) ?: continue
                    val listId = firstText(item, "listid", "list_create_listid")
                    if (listId.isBlank()) continue
                    val name = firstText(item, "name").ifBlank { "我的歌单" }
                    // 用户 2026-10-23：type=1 是「我收藏的歌单」，type=2 才是自建（含「我喜欢」）。
                    // 旧写法把所有收藏歌单都改名成「我喜欢」，歌单轨因此出现两个同名项。
                    // 现在只认名字恰好是「我喜欢」的那一个，收藏歌单保留原名。
                    val isFavorite = name == "我喜欢"
                    // 拉歌单歌曲要用 global_collection_id（collection_3_<uid>_<listid>_0），
                    // listid 不再是可用入参；收藏歌单可能不带该字段，按 create_* 兜底拼一次。
                    val collectionId = firstText(item, "global_collection_id").ifBlank {
                        val owner = firstText(item, "list_create_userid", "create_userid", "userid")
                        val created = firstText(item, "list_create_listid", "create_listid")
                        if (owner.isNotBlank() && created.isNotBlank()) "collection_3_${owner}_${created}_0" else ""
                    }
                    val pic = firstText(item, "pic")
                    lists.putIfAbsent(
                        listId, RemotePlaylist(
                            platform = MusicPlatform.KUGOU,
                            playlistId = listId,
                            collectionId = collectionId.ifBlank { null },
                            name = if (isFavorite) "我喜欢" else name,
                            coverUrl = pic.replace("{size}", "400").ifBlank { null },
                            songCount = item.optInt("count", 0),
                            isFavoriteList = isFavorite,
                            type = item.optInt("type", -1).takeIf { it >= 0 },
                            sourceGid = firstText(item, "list_create_gid").takeIf { it.isNotEmpty() }
                        )
                    )
                }
                if (info.length() < pageSize && (total <= lists.size || info.length() == 0) ||
                    page > 1 && total > pageSize && lists.size >= total) return@runCatching lists.values.toList()
                check(lists.size > previousSize) { "酷狗音乐返回了重复歌单分页" }
            }
            error("酷狗歌单超出分页上限")
        }
    }

    /**
     * 用户的「听歌排行」（酷狗 listen 数据，按播放次数）。
     *
     * 参数按文档：listenservice/v1/get_listen_data，p = md5(clienttime + token)。
     * 返回体结构不像歌曲列表那么规整，先走通用解析器，再兜一层 data.list/data.songs。
     */
    suspend fun fetchListenRank(account: MusicAccount, size: Int = 30): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val clienttime = (System.currentTimeMillis() / 1000L).toString()
            val p = md5(clienttime + account.token)
            val body = "{\"userid\":\"${account.userId}\",\"token\":\"${account.token}\",\"type\":0,\"p\":\"$p\"}"
            val root = gateway(
                source = "listen_rank",
                path = "/listenservice/v1/get_listen_data",
                account = account,
                extra = mapOf("type" to "0"),
                body = body,
                ua = KUGOU_UA
            )
            val songs = songsFromResponse(root.toString())
            android.util.Log.i("KugouData", "listen_rank songs=${songs.size}")
            if (songs.isEmpty()) throw KugouSourceException("listen_rank", "EMPTY")
            songs.take(size)
        }
    }

    /**
     * 2. 提取指定歌单内的全部歌曲列表
     *
     * 用户 2026-10-23：旧接口 `v3/playlist/song` 已废弃（实测直连恒 502），点任何云端歌单
     * 都会拿到空列表 → 界面弹「同步失败」。换官方 `pubsongs/v2/get_other_list_file_nofilt`，
     * 入参是 global_collection_id（不是 listid），登录态走 accountParams 签名。
     */
    suspend fun fetchPlaylistSongs(
        playlistId: String,
        account: MusicAccount? = null,
        page: Int = 1,
        pageSize: Int = 300
    ): Result<List<RemoteSong>> = sourceResult {
        require(page >= 1 && pageSize > 0)
        val all = linkedMapOf<String, RemoteSong>()
        var offset = (page - 1) * pageSize
        while (true) {
            currentCoroutineContext().ensureActive()
            val root = gateway(
                source = "playlist_songs",
                path = "pubsongs/v2/get_other_list_file_nofilt",
                account = account,
                extra = mapOf(
                    "global_collection_id" to playlistId,
                    "begin_idx" to offset.toString(),
                    "pagesize" to pageSize.toString(),
                    "type" to "1",
                    "mode" to "1",
                    "area_code" to "1",
                    "personal_switch" to "1",
                    "extend_fields" to "abtags,hot_cmt,popularization"
                )
            )
            val data = root.optJSONObject("data") ?: root
            val rows = listOf("songs", "info", "list", "song_list").firstNotNullOfOrNull { data.optJSONArray(it) }
                ?: root.optJSONArray("data")
                ?: throw KugouSourceException("playlist_songs", "EMPTY_RESPONSE")
            if (rows.length() == 0) break
            val previousSize = all.size
            for (song in parseKugouSongList(rows)) all.putIfAbsent(song.recordingKey(), song)
            check(all.size > previousSize) { "酷狗未返回有效的歌单分页" }
            offset += rows.length()
            if (rows.length() < pageSize || offset >= data.optInt("count", Int.MAX_VALUE)) break
        }
        all.values.toList()
    }

    /** Daily and discovery cards are separate upstream feeds; never replace one with a chart. */
    suspend fun fetchDailyRecommendSongs(account: MusicAccount): Result<List<RemoteSong>> = sourceResult {
        sourceSongs(
            gateway("daily", "everyday_song_recommend", account,
                mapOf("platform" to "android"), body = "", router = "everydayrec.service.kugou.com"),
            "daily"
        )
    }

    suspend fun fetchPrivateFmSongs(account: MusicAccount): Result<List<RemoteSong>> = sourceResult {
        requestPersonalFm(account, "normal")
    }

    private fun requestPersonalFm(account: MusicAccount?, mode: String): List<RemoteSong> {
        val cursorKey = "${account?.userId}:${account?.token?.hashCode()}:$mode"
        val mark = fmMarks[cursorKey]
        val now = System.currentTimeMillis() / 1000
        val body = JSONObject().apply {
            put("appid", KUGOU_APPID.toInt())
            put("clientver", KUGOU_CLIENTVER.toInt())
            put("clienttime", now)
            put("mid", clientMid(account))
            put("key", md5(KUGOU_APPID + KUGOU_SALT + KUGOU_CLIENTVER + now))
            put("action", if (mark == null) "login" else "play")
            put("mode", mode)
            put("platform", "ios")
            put("area_code", 1)
            put("remain_songcnt", 0)
            put("recommend_source_locked", 0)
            put("song_pool_id", 0)
            put("callerid", 0)
            put("m_type", 1)
            put("is_overplay", 0)
            if (mark != null) put("cur_mark", mark)
            if (account != null) {
                put("userid", account.userId)
                put("kguid", account.userId)
                put("token", account.token)
                put("vip_type", account.vipType)
            }
        }.toString()
        val root = gateway("fm:$mode", "v2/personal_recommend", account, body = body, router = "persnfm.service.kugou.com")
        val songs = sourceSongs(root, "fm:$mode")
        root.optJSONObject("data")?.takeIf { it.has("cur_mark") }?.let { fmMarks[cursorKey] = it.optInt("cur_mark") }
        return songs
    }

    /** Source ids: upstream KuGouMusicApi module/top_card_youth.js. */
    private fun requestYouthCard(account: MusicAccount?, cardId: Int): List<RemoteSong> {
        val source = "youth_card:$cardId"
        val body = JSONObject().put("tagid", "").put("u_info", "").put("source_mixsong", "").toString()
        return sourceSongs(gateway(source, "youth/v1/song/single_card_recommend", account,
            mapOf("card_id" to cardId.toString(), "area_code" to "1", "platform" to "ios",
                "module_id" to "1", "ver" to "v2", "pagesize" to "30", "clientver" to "11490"), body), source)
    }

    suspend fun fetchCollectionSongs(id: String, account: MusicAccount): Result<List<RemoteSong>> = sourceResult {
        when (id) {
            "private_fm" -> requestYouthCard(account, 3001)
            "niche" -> requestYouthCard(account, 3004)
            // 用户 2026-10-23：3005 实测是王力宏/周杰伦那一批老歌池，根本不是「潮流尝鲜」。
            // 5 = 华语新歌池（歌单同步失败修复文档 Bug A：要的不是“5”，是 card_id=3 的华语新歌池）。
            "trend" -> requestYouthCard(account, 3)
            "pure" -> requestScene(account, listOf("工作学习", "学习"), listOf("纯音乐"))
            "free" -> sourceSongs(gateway("free", "concepts/v1/ai/recommend_song", account,
                body = JSONObject().put("apiver", 2).put("source", 2).put("pagesize", 30).put("page", 1).toString()), "free")
            else -> throw KugouSourceException(id, "UNKNOWN_SOURCE")
        }
    }

    /** Resolve current scene/module/tag ids from the catalogue instead of guessing chart ids. */
    private fun requestScene(account: MusicAccount?, sceneNames: List<String>, tags: List<String> = emptyList()): List<RemoteSong> {
        val key = "${account?.userId}:${account?.token?.hashCode()}"
        val cached = sceneCatalog
        val catalog = if (cached != null && cached.first == key && System.currentTimeMillis() - cached.second < 3600000L) cached.third
        else {
            val root = gateway("scene_catalog", "scene/v1/scene/list", account)
            val rows = root.optJSONObject("data")?.optJSONArray("list") ?: throw KugouSourceException("scene_catalog", "EMPTY")
            sceneCatalog = Triple(key, System.currentTimeMillis(), rows)
            rows
        }
        val scenes = (0 until catalog.length()).mapNotNull { catalog.optJSONObject(it) }
        val scene = sceneNames.firstNotNullOfOrNull { name -> scenes.firstOrNull { it.optString("title").contains(name) } }
            ?: throw KugouSourceException("scene", "SOURCE_UNAVAILABLE")
        val sceneId = scene.optInt("scene_id")
        if (sceneId <= 0) throw KugouSourceException("scene", "SOURCE_UNAVAILABLE")
        if (tags.isEmpty()) {
            val source = "scene:$sceneId"
            return sourceSongs(gateway(source, "genesisapi/v1/scene_music/rec_music", account,
                mapOf("scene_id" to sceneId.toString(), "page" to "1", "pagesize" to "30"),
                JSONObject().put("exposure", JSONArray()).toString()), source)
        }
        val module = scene.optJSONObject("music_tag") ?: throw KugouSourceException("scene:$sceneId", "SOURCE_UNAVAILABLE")
        val tagList = module.optJSONArray("module_extra") ?: JSONArray()
        val entries = (0 until tagList.length()).mapNotNull { tagList.optJSONObject(it) }
        val tag = tags.firstNotNullOfOrNull { name -> entries.firstOrNull { it.optString("tag_name") == name } }
            ?: throw KugouSourceException("scene:$sceneId", "SOURCE_UNAVAILABLE")
        val tagId = tag.optInt("tag_id")
        val moduleId = module.optInt("module_id")
        if (tagId <= 0 || moduleId <= 0) throw KugouSourceException("scene:$sceneId", "SOURCE_UNAVAILABLE")
        val source = "scene:$sceneId/tag:$tagId"
        val body = JSONObject().put("appid", KUGOU_APPID.toInt()).put("clientver", KUGOU_CLIENTVER.toInt())
            .put("userid", account?.userId ?: "0").put("token", account?.token.orEmpty()).toString()
        return sourceSongs(gateway(source, "scene/v1/scene/audio_list", account,
            mapOf("scene_id" to sceneId.toString(), "module_id" to moduleId.toString(), "tag" to tagId.toString(),
                "page" to "1", "page_size" to "30"), body), source)
    }

    /**
     * 4.1 「我喜欢的音乐」（红心）：登录态里最准的口味信号。
     * v2 不通就退 v1；两个都不通返回空，上层继续用别的来源。
     */
    suspend fun fetchFavoriteSongs(account: MusicAccount): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val params = accountParams(
                account,
                mapOf("page" to "1", "pagesize" to "300", "type" to "0")
            )
            val bases = listOf(
                "https://gateway.kugou.com/v2/get_all_favorite_songs",
                "https://gateway.kugou.com/v1/get_all_favorite_songs"
            )
            var songs: List<RemoteSong> = emptyList()
            for (base in bases) {
                val response = runCatching {
                    HttpHelper.get(signedUrl(base, params), accountHeaders(params), 8000)
                }.getOrNull() ?: continue
                songs = songsFromResponse(response.body)
                if (songs.isNotEmpty()) break
            }
            songs
        }
    }

    /** 4.2 最近播放（听歌历史）：给「热门」场景和去重提供近期口味。 */
    suspend fun fetchPlayHistory(account: MusicAccount): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val params = accountParams(account, mapOf("page" to "1", "pagesize" to "200"))
            val bases = listOf(
                "https://gateway.kugou.com/v1/play_history",
                "https://gateway.kugou.com/v1/get_history"
            )
            var songs: List<RemoteSong> = emptyList()
            for (base in bases) {
                val response = runCatching {
                    HttpHelper.get(signedUrl(base, params), accountHeaders(params), 8000)
                }.getOrNull() ?: continue
                songs = songsFromResponse(response.body)
                if (songs.isNotEmpty()) break
            }
            songs
        }
    }

    /** 网关通用参数：appid/clientver/设备指纹/登录凭据；额外参数直接并进来一起签名。 */
    private fun accountParams(
        account: MusicAccount?,
        extra: Map<String, String> = emptyMap()
    ): LinkedHashMap<String, String> {
        val params = linkedMapOf(
            "appid" to KUGOU_APPID,
            "clientver" to KUGOU_CLIENTVER,
            "clienttime" to (System.currentTimeMillis() / 1000).toString(),
            "dfid" to clientDfid(account),
            "mid" to clientMid(account),
            "userid" to (account?.userId ?: "0"),
            "token" to account?.token.orEmpty(),
            "uuid" to clientUuid(account)
        )
        params.putAll(extra)
        return params
    }

    /** 签名请求必须带的头：mid / clienttime 必须与参与签名的那一份完全一致。 */
    private fun accountHeaders(params: Map<String, String>): Map<String, String> = mapOf(
        "User-Agent" to KUGOU_UA,
        "mid" to params["mid"].orEmpty(),
        "dfid" to params["dfid"].orEmpty(),
        "clienttime" to params["clienttime"].orEmpty()
    )

    /**
     * 账号接口的返回结构并不统一：list / songs / info / song_list，
     * 个别接口的 data 直接就是数组。这里按可能性逐个试，解析不出就返回空。
     */
    private fun songsFromResponse(body: String): List<RemoteSong> = KugouSongParser.list(JSONObject(body))

    /**
     * 5. 提取酷狗官方排行榜（总榜 TOP500: 8888, 飙升榜: 6666, 新歌榜: 31308）
     */
    suspend fun fetchTopList(rankId: String = "8888", page: Int = 1, pageSize: Int = 100): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "http://mobilecdnbj.kugou.com/api/v3/rank/song?rankid=$rankId&page=$page&pagesize=$pageSize&plat=1"
            val response = HttpHelper.get(
                urlStr = url,
                headers = mapOf("User-Agent" to "Android712-AndroidPhone-11451-376-0-NetMusic-wifi")
            )
            val json = JSONObject(response.body)
            val data = json.optJSONObject("data") ?: JSONObject()
            val info = data.optJSONArray("info") ?: JSONArray()

            parseKugouSongList(info)
        }
    }

    /** Search uses the current mobile gateway and preserves all versions and album editions. */
    suspend fun searchSongs(keyword: String, limit: Int = 60): Result<List<RemoteSong>> =
        searchSongPage(keyword, pageSize = limit.coerceIn(1, 100)).map { it.songs }

    suspend fun searchSongPage(keyword: String, page: Int = 1, pageSize: Int = 50, account: MusicAccount? = null): Result<SongSearchPage> = sourceResult {
        val q = keyword.trim()
        require(page > 0 && pageSize in 1..100)
        if (q.isEmpty()) return@sourceResult SongSearchPage(emptyList(), page, pageSize, 0, 0)
        val root = gateway("search:$page", "v2/search/song", account,
            mapOf("keyword" to q, "page" to page.toString(), "pagesize" to pageSize.toString(),
                "platform" to "AndroidFilter", "iscorrection" to "1", "privilegefilter" to "0",
                "area_code" to "1", "dopicfull" to "1", "clientver" to "201"),
            router = "complexsearch.kugou.com")
        val data = root.optJSONObject("data") ?: throw KugouSourceException("search", "INVALID_RESPONSE")
        val rows = data.optJSONArray("lists") ?: throw KugouSourceException("search", "INVALID_RESPONSE")
        val returnedPage = data.optInt("page", page)
        if (returnedPage != page) throw KugouSourceException("search", "PAGINATION_STALLED")
        val total = data.optInt("total", -1).takeIf { it >= 0 }
        val songs = KugouSongParser.rows(rows, "search", expandVersions = true)
        if (rows.length() > 0 && songs.isEmpty()) throw KugouSourceException("search", "INVALID_RESPONSE")
        android.util.Log.i("KugouData", "source=search page=$page rows=${rows.length()} songs=${songs.size} total=$total")
        SongSearchPage(songs, page, data.optInt("pagesize", pageSize).coerceAtLeast(1), rows.length(), total)
    }

    /**
     * 6. 提取首页推荐歌单广场列表（公开免登录）
     */
    suspend fun fetchRecommendPlaylistSquare(page: Int = 1, pageSize: Int = 30): Result<List<RemotePlaylist>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "http://mobilecdnbj.kugou.com/api/v3/tag/specialList?page=$page&pagesize=$pageSize&plat=1"
            val response = HttpHelper.get(url)
            val json = JSONObject(response.body)
            val data = json.optJSONObject("data") ?: JSONObject()
            val info = data.optJSONArray("info") ?: JSONArray()

            val list = mutableListOf<RemotePlaylist>()
            for (i in 0 until info.length()) {
                val item = info.optJSONObject(i) ?: continue
                val id = item.optString("specialid")
                val name = item.optString("specialname")
                val cover = item.optString("imgurl", "").replace("{size}", "400")
                val songCount = item.optInt("songcount", 0)
                val playCount = item.optLong("playcount", 0L)
                val intro = item.optString("intro", "")

                list.add(
                    RemotePlaylist(
                        platform = MusicPlatform.KUGOU,
                        playlistId = id,
                        name = name,
                        coverUrl = cover.ifBlank { null },
                        songCount = songCount,
                        playCount = playCount,
                        description = intro
                    )
                )
            }
            list
        }
    }

    /**
     * 7. 提取首页运营海报 Banner
     */
    suspend fun fetchBanners(): Result<List<BannerItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "http://mobilecdnbj.kugou.com/api/v3/focus/banner?plat=1"
            val response = HttpHelper.get(url)
            val json = JSONObject(response.body)
            val data = json.optJSONObject("data") ?: JSONObject()
            val info = data.optJSONArray("info") ?: JSONArray()

            val list = mutableListOf<BannerItem>()
            for (i in 0 until info.length()) {
                val item = info.optJSONObject(i) ?: continue
                val id = item.optString("id")
                val img = item.optString("imgurl", "").replace("{size}", "750")
                val title = item.optString("title", "")
                val extra = item.optString("extra", "")

                list.add(BannerItem(id = id, picUrl = img, title = title, targetUrl = extra))
            }
            list
        }
    }

    // A single page per request; the next selection/refill continues the same station.
    internal val radioFeed = KugouRadioFeed()

    private fun sceneTagOf(mode: RadioMode): String = when (mode) {
        RadioMode.HOT -> "88104"
        RadioMode.FOCUS -> "112807"
        RadioMode.SPORT -> "112815"
        RadioMode.SLEEP -> "112806"
        RadioMode.TRIP -> "112816"
        RadioMode.HOME -> "112817"
        else -> "88104"
    }

    suspend fun fetchRadioSongs(mode: RadioMode, account: MusicAccount?): Result<List<RemoteSong>> = sourceResult {
        val songs = radioFeed.next(account, mode) { cursor ->
            when (mode) {
                RadioMode.RED_HEART -> personalRadioPage("normal", account, cursor)
                RadioMode.NICHE -> personalRadioPage("small", account, cursor)
                else -> sceneRadioPage(sceneTagOf(mode), account, cursor)
            }
        }
        if (songs.isEmpty()) throw KugouSourceException("radio.${mode.name}", "EMPTY")
        songs
    }

    private fun sceneRadioPage(tagid: String, account: MusicAccount?, cursor: RadioCursor): RadioPage {
        val body = JSONObject()
            .put("filter_list", JSONArray(cursor.seenHashes))
            .put("pagesize", 20)
            .put("recall_type", "song")
            .toString()
        val root = runCatching {
            gateway(
                source = "radio.scene.$tagid",
                path = "concepts/v1/scene/concept_scene_song",
                account = account,
                extra = mapOf("tagid" to tagid, "platform" to "android"),
                body = body,
                ua = DISCOVERY_UA
            )
        }.getOrNull() ?: return RadioPage(emptyList())
        val data = root.optJSONObject("data") ?: return RadioPage(emptyList())
        val rows = KugouSongParser.rows(data.optJSONArray("list") ?: JSONArray(), "radio.scene.$tagid")
        return RadioPage(rows, end = data.optBoolean("is_end") || data.optInt("is_end") == 1)
    }

    private fun personalRadioPage(mode: String, account: MusicAccount?, cursor: RadioCursor): RadioPage {
        val clienttime = (System.currentTimeMillis() / 1000).toString()
        // 拿不到登录态时退回匿名（userid=0），至少还有大众池，不会整条流空掉。
        val effective = account
        val params = accountParams(
            effective,
            mapOf(
                "appid" to KUGOU_APPID,
                "clientver" to KUGOU_CLIENTVER,
                "clienttime" to clienttime
            )
        )
        val mid = params["mid"] ?: clientMid(null)
        val body = JSONObject()
            .put("action", if (cursor.mark.isBlank()) "login" else "play")
            .put("active_swtich", "off")
            .put("appid", KUGOU_APPID)
            .put("area_code", "1")
            .put("callerid", "0")
            .put("clienttime", clienttime)
            .put("clientver", KUGOU_CLIENTVER)
            .put("device", "Android")
            .put("fakem", "0")
            .put("hash_like_list", "")
            // key = md5(appid + SALT + clientver + clienttime)
            .put("key", md5(KUGOU_APPID + KUGOU_SALT + KUGOU_CLIENTVER + clienttime))
            .put("mark_list", cursor.marks)
            .apply { if (cursor.mark.isNotBlank()) put("cur_mark", cursor.mark) }
            .put("mid", mid)
            .put("mode", mode)
            .put("platform", "android")
            .put("playlist_ver", 2)
            .put("song_pool_id", 303)
            .put("userid", effective?.userId?.toLongOrNull() ?: 0L)
            .put("uuid", "-")
            .toString()
        val url = signedUrl(
            "https://gateway.kugou.com/persnfm.service/v2/personal_recommend",
            params,
            body
        )
        val headers = accountHeaders(params) + mapOf(
            "Content-Type" to "application/json;charset=utf-8",
            "Content-Encoding" to "gzip"
        )
        val response = runCatching {
            HttpHelper.postBytes(
                urlStr = url,
                body = gzipBytes(body.toByteArray(Charsets.UTF_8)),
                contentType = "application/json;charset=utf-8",
                headers = headers,
                timeoutMs = 12000
            )
        }.getOrNull() ?: return RadioPage(emptyList())
        if (response.code !in 200..299) {
            android.util.Log.w("KugouData", "source=radio.personal.$mode http=${response.code}")
            return RadioPage(emptyList())
        }
        val root = runCatching { JSONObject(response.body) }.getOrNull() ?: return RadioPage(emptyList())
        val data = root.optJSONObject("data")
        val list = data?.optJSONArray("song_list") ?: JSONArray()
        val parsed = KugouSongParser.rows(list, "radio.personal.$mode")
        return RadioPage(
            parsed,
            mark = data?.optString("cur_mark").orEmpty().takeUnless { it == "null" }.orEmpty(),
            marks = data?.opt("mark_list")?.takeUnless { it == JSONObject.NULL }?.toString().orEmpty()
        )
    }

    private fun gzipBytes(bytes: ByteArray): ByteArray {
        val buffer = java.io.ByteArrayOutputStream()
        java.util.zip.GZIPOutputStream(buffer).use { it.write(bytes) }
        return buffer.toByteArray()
    }

    /**
     * 8. 换取歌曲真实音频流播放 URL（MP3/FLAC 直链）
     *
     * 2026-10-22 修复：`gateway.kugou.com/v5/url` 是**签名接口**，旧代码只带
     * album_audio_id + hash，没有 signature/mid/clienttime，也没有登录的 userid/token，
     * 于是不是 502 就是空 play_url —— 用户看到的「音源获取失败」就是这个原因。
     * 现在按酷狗网关规则签名，并带上账号凭据；仍然失败时依次退回 m.kugou.com 与
     * trackercdn 两个老接口（免费曲目能出直链）。
     */
    suspend fun fetchSongAudioUrl(
        hash: String,
        albumAudioId: Long,
        account: MusicAccount? = null,
        failedStream: String? = null,
        albumId: String? = null
    ): Result<String> = sourceResult {
            val mid = clientMid(account)
            val clienttime = (System.currentTimeMillis() / 1000).toString()
            val userId = account?.userId ?: "0"
            val params = linkedMapOf(
                "album_audio_id" to albumAudioId.toString(),
                "album_id" to (albumId?.takeIf { (it.toLongOrNull() ?: 0L) > 0L } ?: "0"),
                "appid" to KUGOU_APPID,
                "clientver" to KUGOU_CLIENTVER,
                "clienttime" to clienttime,
                "dfid" to clientDfid(account),
                "hash" to hash.lowercase(),
                "mid" to mid,
                "uuid" to clientUuid(account),
                "userid" to userId,
                "token" to (account?.token ?: ""),
                "area_code" to "1",
                "behavior" to "play",
                "cmd" to "26",
                "pid" to "411",
                "pidversion" to "3001",
                "page_id" to "967177915",
                "ppage_id" to "356753938,823673182,967485191",
                "version" to "11430",
                "quality" to "128",
                "ssa_flag" to "is_fromtrack",
                "IsFreePart" to "0",
                "cdnBackup" to "1",
                "module" to ""
            )
            // /v5/url 额外要求 key，并且 key 也参与签名
            params["key"] = md5(hash.lowercase() + KUGOU_V5_KEY_SUFFIX + KUGOU_APPID + mid + userId)

            var diagnostic: AudioSourceException? = null
            val primary = try {
                val response = HttpHelper.get(
                    urlStr = signedUrl("https://gateway.kugou.com/v5/url", params),
                    headers = mapOf(
                        "User-Agent" to KUGOU_UA,
                        "x-router" to "trackercdn.kugou.com",
                        "mid" to mid,
                        "clienttime" to clienttime
                    ),
                    timeoutMs = 3000
                )
                val root = runCatching { JSONObject(response.body) }.getOrNull()
                val error = kugouPlaybackFailure(root, response.code)
                if (response.code !in 200..299 || error.stopFallback) throw error
                val found = root?.let { kugouStreamUrl(it, failedStream) }
                if (found == null) diagnostic = error
                found
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                diagnostic = error as? AudioSourceException
                    ?: AudioSourceException("酷狗音源请求失败\n请检查网络后重试")
                null
            }
            currentCoroutineContext().ensureActive()

            diagnostic?.takeIf { it.stopFallback }?.let { throw it }
            primary?.takeIf { it.isNotBlank() }
                ?: mobileSongInfoUrl(hash)?.takeUnless { it == failedStream }
                ?: trackerCdnUrl(hash, mid)?.takeUnless { it == failedStream }
                ?: throw (diagnostic ?: AudioSourceException("酷狗未返回可播放音源"))
    }

    /** 老接口 1：m.kugou.com 的 playInfo，免费曲目会直接给 url。 */
    private fun mobileSongInfoUrl(hash: String): String? = runCatching {
        val response = HttpHelper.get(
            urlStr = "https://m.kugou.com/app/i/getSongInfo.php?cmd=playInfo&hash=$hash",
            headers = mapOf("User-Agent" to KUGOU_UA),
            timeoutMs = 4000
        )
        JSONObject(response.body).optString("url").takeIf { it.startsWith("http") }
    }.getOrNull()

    /** 老接口 2：trackercdn，返回 { "url": [ ... ] }。 */
    private fun trackerCdnUrl(hash: String, mid: String): String? = runCatching {
        val response = HttpHelper.get(
            urlStr = "http://trackercdn.kugou.com/i/v2/?cmd=23&pid=1&behavior=play&hash=$hash&mid=$mid",
            headers = mapOf("User-Agent" to KUGOU_UA),
            timeoutMs = 3000
        )
        val array = JSONObject(response.body).optJSONArray("url")
        if (array != null && array.length() > 0) array.optString(0) else null
    }.getOrNull()

    private fun parseKugouSongList(info: JSONArray): List<RemoteSong> = KugouSongParser.rows(info)

    // ────────────────────────── 发现页（为你推荐）──────────────────────────
    // 来源：酷狗概念版 5.3.1 反编译 + 2026-10-23 直连实测（桌面《酷狗概念版8分类接口文档.txt》）。
    // 这四个接口匿名即可用，跟账号无关 —— 登录后拉只是让首页更满，不登录也不会空。

    /** 频道推荐卡片（CHANNEL-K 那种带频道图的大卡）。 */
    data class KugouChannel(
        /** 频道自己的 channel_id：进详情要用它调 channel_list_by_id。 */
        val channelId: String,
        val id: String,
        val name: String,
        val cover: String,
        val desc: String,
        /** 用户 2026-10-24：频道卡底部的「1179订阅」，官方卡片自带这个数。 */
        val subscribers: String = "",
        /** 2026-11-06：「我的」tab 竖排行的「1.2w 投稿」（原版截图样式）。 */
        val submissions: String = "",
        /** 该频道随卡片一起下发的推荐歌曲；用户点卡片进详情时直接用它，避免再等一次网络。 */
        val songs: List<RemoteSong> = emptyList()
    )

    /** 曲风盲盒标签卡。 */
    data class KugouStyleTag(
        val id: String,
        val name: String,
        val desc: String,
        val cover: String,
        /** 用户 2026-10-23：官方 `tag_card_recommend` 每个标签自带 `song_list`，点进去就该显示这批歌。 */
        val songs: List<RemoteSong> = emptyList()
    )

    /**
     * 宝藏音乐故事 / 「喜欢这首歌的TA也喜欢」的一条内容。
     *
     * 用户 2026-10-23 截图里的「MUSIC STORY001 + 挽歌 + 歌手 + 一段推荐语 + 推荐人头像」
     * 来自 `specialrec.service/special_recommend`（必须登录，匿名返回空 data）。
     */
    data class KugouStory(
        val song: RemoteSong,
        val storyTitle: String,
        val quote: String,
        val recommender: String,
        val recommenderAvatar: String
    )

    /**
     * 宝藏音乐故事：需登录态。
     *
     * 2026-10-23 按反编译 `SpecialSubProtocol.java` 对齐了 body：真机带
     * `special_recommend{withtag,sort,ugc,categoryid,is_selected}` 子对象 +
     * platform/module_id/page/pagesize/req_multi/return_min/return_special_flag。
     * 返回结构是 `data.specialItems[]`，每项自带 `songs[]` / `specialName` / `imgUrl` /
     * `selectedReason` / `userAvatar` —— 旧代码去 `data.song_list` 找，必然解析为空。
     */
    suspend fun fetchSpecialRecommend(account: MusicAccount, pageSize: Int = 12): Result<List<KugouStory>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = JSONObject()
                    .put("platform", "android")
                    .put("module_id", "1")
                    .put("page", 1)
                    .put("pagesize", pageSize.coerceAtLeast(12))
                    .put("req_multi", 1)
                    .put("return_min", 5)
                    .put("return_special_flag", 1)
                    .put(
                        "special_recommend",
                        JSONObject()
                            .put("withtag", 1)
                            .put("sort", 3)
                            .put("ugc", 1)
                            .put("categoryid", "")
                            .put("is_selected", 0)
                    )
                    .toString()
                val root = gateway(
                    source = "discover.story",
                    path = "specialrec.service/special_recommend",
                    account = account,
                    extra = mapOf("platform" to "android", "apiver" to "1"),
                    body = body,
                    ua = DISCOVERY_UA
                )
                val data = root.optJSONObject("data") ?: JSONObject()
                val items = data.optJSONArray("specialItems")
                    ?: data.optJSONArray("special_items")
                if (items != null && items.length() > 0) {
                    buildList {
                        for (i in 0 until items.length()) {
                            val item = items.optJSONObject(i) ?: continue
                            // 用户 2026-10-23（歌单同步失败修复文档 Bug E）：真机下 `songs`
                            // 偶尔给的是单个对象而不是数组，旧代码直接 continue 掉整条，
                            // 结果「小众宝藏佳作」整块消失。这里两种形态都认。
                            val songsArray = item.optJSONArray("songs")
                                ?: item.optJSONObject("songs")?.let { JSONArray().put(it) }
                                ?: item.optJSONObject("song")?.let { JSONArray().put(it) }
                                ?: item.optJSONArray("song_list")
                                ?: continue
                            val song = KugouSongParser.rows(songsArray, "discover.story").firstOrNull()
                                ?: continue
                            add(
                                KugouStory(
                                    song = song,
                                    storyTitle = firstText(
                                        item, "specialName", "special_name", "story_title"
                                    ).ifBlank { "MUSIC STORY" },
                                    quote = firstText(
                                        item, "selectedReason", "selected_reason", "reason", "desc"
                                    ),
                                    recommender = firstText(item, "userName", "user_name", "nickname"),
                                    recommenderAvatar = firstText(
                                        item, "userAvatar", "user_avatar", "userPic", "user_pic"
                                    )
                                )
                            )
                        }
                    }
                } else {
                    // 兼容旧的扁平结构（song_list / list / songs），字段同 KGSong。
                    val array = data.optJSONArray("song_list")
                        ?: data.optJSONArray("list")
                        ?: data.optJSONArray("songs")
                        ?: JSONArray()
                    val songs = KugouSongParser.rows(array, "discover.story")
                    songs.mapIndexed { index, song ->
                        val item = array.optJSONObject(index) ?: JSONObject()
                        KugouStory(
                            song = song,
                            storyTitle = firstText(
                                item, "story_title", "story_name", "m_story_title", "rec_title", "title"
                            ).ifBlank { "MUSIC STORY" },
                            quote = firstText(
                                item, "recommend_reason", "rec_reason", "reason", "story_desc", "quote", "remark"
                            ),
                            recommender = firstText(
                                item, "user_name", "nickname", "recommend_user", "rec_user", "user_nick"
                            ),
                            recommenderAvatar = firstText(
                                item, "user_pic", "avatar", "recommend_user_pic", "user_avatar"
                            )
                        )
                    }
                }
            }
        }

    /**
     * 私人专属好歌 / 单卡推荐：接口 5.4。
     *
     * 用户 2026-10-23：以前这里固定 `account = null`，服务端拿不到登录态就不做个性化，
     * 只会回大众混合老歌池，和酷狗 App 里「懂你」的推荐完全不一样。现在把登录态传进来。
     */
    suspend fun fetchCardRecommend(
        cardId: Int = 1,
        pageSize: Int = 20,
        account: MusicAccount? = null
    ): Result<List<RemoteSong>> = sourceResult {
        val body = JSONObject()
            .put("source_mixsong", "")
            .put("tagid", "")
            .put("u_info", "")
            .toString()
        val root = gateway(
            source = "discover.card_$cardId",
            path = "youth/v1/song/single_card_recommend",
            account = account,
            extra = mapOf(
                "card_id" to cardId.toString(),
                "area_code" to "1",
                // 红线：平台字段保持原样不动机（文档 Bug 3 明确要求「别乱改平台字段，先只加 account」）。
                "platform" to "android",
                "module_id" to "1",
                "pagesize" to pageSize.toString(),
                "ver" to "v2"
            ),
            body = body,
            ua = DISCOVERY_UA
        )
        KugouSongParser.list(root, "discover.card_$cardId")
    }

    /**
     * 发现页单卡：官方 `DiscoveryCardDetailProtocol` 的完整返回（卡片标题 + 日期区间 + 歌曲）。
     *
     * 用户 2026-10-23：官方「发现」页每一块都是这张卡，只是 card_id 不同：
     * 3001 私人专属好歌、3004 小众宝藏佳作、3005 潮流尝鲜、3006 VIP专属推荐、
     * 3101 概念er新推（标题自带日期区间）。以前我们拿每日推荐/新歌池硬凑，内容当然对不上。
     */
    data class DiscoveryCard(
        val cardId: Int,
        val title: String,
        val startDay: String,
        val endDay: String,
        val songs: List<RemoteSong>
    )

    suspend fun fetchDiscoveryCard(
        cardId: Int,
        pageSize: Int = 30,
        account: MusicAccount? = null,
        /**
         * 用户 2026-10-24：「喜欢这首歌的TA也喜欢」在官方是「以某首歌为种子」的卡片。
         * 反编译 `DiscoveryCardDetailProtocol` 后确认：这类卡片把种子放在请求体的
         * `source_mixsong`（格式 `<MixSongID>:1` 表示最近播放、`:0` 表示最近收藏），
         * 不带种子服务端只回标题、`song_list` 为空 —— 匿名探测 3007/3014/3032 全是 0 首就是这个原因。
         */
        seed: String = ""
    ): Result<DiscoveryCard> = sourceResult {
        val body = JSONObject()
            .put("source_mixsong", seed)
            .put("tagid", "")
            .put("u_info", "")
            .toString()
        val root = gateway(
            source = "discover.card_$cardId",
            path = "youth/v1/song/single_card_recommend",
            account = account,
            extra = mapOf(
                "card_id" to cardId.toString(),
                "area_code" to "1",
                "platform" to "android",
                "module_id" to "1",
                "pagesize" to pageSize.toString(),
                "ver" to "v2"
            ),
            body = body,
            ua = DISCOVERY_UA
        )
        val info = root.optJSONObject("data")?.optJSONObject("card_info")
        DiscoveryCard(
            cardId = cardId,
            title = firstText(info, "card_title"),
            startDay = firstText(info, "start_day"),
            endDay = firstText(info, "end_day"),
            songs = KugouSongParser.list(root, "discover.card_$cardId")
        )
    }

    /**
     * 用户 2026-10-24：「喜欢这首歌的TA也喜欢」。
     *
     * 官方 `DiscoveryCardInfo.getCardId` 里这张卡是 `y_song_module_7` / `y_song_module_14` /
     * `y_song_module_32`，对应 card_id 3007 / 3014 / 3032；`DiscoveryRecSongOPManager.d()`
     * 给出的种子是 `"<MixSongID>:1"`（最近播放）或 `"<MixSongID>:0"`（最近收藏）。
     * 三张卡在服务端是同一套推荐的不同入口，任何一张回空就换下一张。
     */
    suspend fun fetchSimilarTasteSongs(
        mixSongId: Long,
        account: MusicAccount? = null
    ): Result<List<RemoteSong>> {
        if (mixSongId <= 0L) return Result.success(emptyList())
        val songs = linkedMapOf<String, RemoteSong>()
        for (cardId in intArrayOf(3007, 3014, 3032)) {
            // fetchDiscoveryCard 自己已经把网络/接口异常吞成 Result.failure，
            // 这里换卡重试只需要看有没有歌。
            val card = fetchDiscoveryCard(cardId, 30, account, seed = "$mixSongId:1").getOrNull()
            card?.songs.orEmpty().forEach { songs.putIfAbsent(it.recordingKey(), it) }
            if (songs.size >= 30) break
        }
        return Result.success(songs.values.take(30))
    }

    /** 频道推荐：接口 5.1（反编译 `channel/protocol/z0.java`），pagesize 服务端限制 [5, 20]。 */
    suspend fun fetchChannelRecommend(
        pageSize: Int = 8,
        page: Int = 1,
        account: MusicAccount? = null
    ): Result<List<KugouChannel>> = sourceResult {
        val safePageSize = pageSize.coerceIn(5, 20)
        val body = JSONObject().put("data", JSONArray()).toString()
        val root = gateway(
            source = "discover.channel",
            path = "youth/api/channel/v10/recommend_list",
            account = account,
            extra = mapOf(
                "page" to page.coerceAtLeast(1).toString(),
                "pagesize" to safePageSize.toString(),
                "platform" to "android",
                "fill_last_one" to "0",
                "source" to "0"
            ),
            body = body,
            ua = DISCOVERY_UA
        )
        val dataObj = root.optJSONObject("data")
        val array = dataObj?.optJSONArray("list")
            ?: dataObj?.optJSONArray("info")
            ?: root.optJSONArray("list")
            ?: JSONArray()
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val channel = item.optJSONObject("channel_info") ?: item.optJSONObject("channel") ?: item
                val name = firstText(channel, "channel_name", "name", "title")
                // 官方解析用的是 `pic`（频道封面），channel_cover/channel_avatar 是另外两张图；
                // 先抢 channel_pic 会拿到和频道名对不上的图。
                val cover = firstText(channel, "pic", "channel_pic", "channel_cover", "img", "cover", "cover_pic")
                // 用户 2026-10-23：没名字的频道卡被统一兜底成「频道推荐」，一屏里出现两个
                // 同名卡片，看着像 bug。没有名字的直接丢掉，宁可少一张也不重名。
                if (name.isBlank()) continue
                if (cover.isBlank()) continue
                // 频道卡里同时带着一首推荐歌（data.list[] 是「歌 + channel_info」的混排），
                // 顺手解出来，点进频道时拿来铺详情页第一屏。
                val channelSongs = runCatching {
                    val songJson = item.optJSONObject("song")
                    when {
                        songJson != null -> KugouSongParser.rows(
                            JSONArray().put(songJson),
                            "discover.channel.song"
                        )
                        item.has("filename") || item.has("songname") -> KugouSongParser.rows(
                            JSONArray().put(item),
                            "discover.channel.song"
                        )
                        else -> emptyList()
                    }
                }.getOrDefault(emptyList())
                add(
                    KugouChannel(
                        // 反编译 `channel/utils/b.java#b()`：实体 id 先取 list_create_gid，
                        // 有值就覆盖 global_collection_id。顺序写反会拿到别人的频道，
                        // 表现就是「名字是纯音乐古风、点进去全是老山歌」。
                        channelId = firstText(
                            channel, "list_create_gid", "global_collection_id", "channel_id", "id"
                        ),
                        id = firstText(channel, "global_collection_id", "channel_id", "id").ifBlank { name },
                        name = name,
                        cover = cover.replace("http://", "https://"),
                        desc = firstText(channel, "intro", "rec_info", "desc", "description")
                            .ifBlank { firstText(item, "rec_info", "desc") },
                        subscribers = formatSubscribers(
                            firstText(channel, "subscribe_count", "subscriber_count", "subscribers", "fans_count")
                        ),
                        submissions = formatSubmissions(
                            firstText(
                                channel,
                                "mv_count", "video_count", "works_count", "song_count",
                                "program_count", "submission_count", "audio_count"
                            )
                        ),
                        songs = channelSongs
                    )
                )
            }
        }
    }

    /**
     * 频道广场「推荐」tab：反编译 `ChannelListFragment.java#he()` + `ChannelRecListProtocolV2.java` + `hb/a.java` + `y0.java`：
     * `POST https://youth.kugou.com/v1/channel/search_recommend_list`，query 签 `label` 与 `bi_index`，
     * 返回 `data.list[]`，每项由 `channel/utils/b.java#b()` 解析为 ChannelEntity。
     * 同时兜底聚合 `v10/recommend_list`（单页最多 20 条，避免原先传 pagesize=60 触发服务端 20002 空列表）。
     */
    suspend fun fetchChannelSearchRecommend(
        account: MusicAccount?,
        page: Int = 1
    ): Result<List<KugouChannel>> = sourceResult {
        val merged = LinkedHashMap<String, KugouChannel>()
        val biIndex = ((page - 1).coerceAtLeast(0) * 20).toString()
        runCatching {
            val nowSec = System.currentTimeMillis() / 1000L
            val uid = account?.userId?.takeIf { it.isNotBlank() }?.toLongOrNull() ?: 0L
            val body = JSONObject()
                .put("appid", KUGOU_APPID)
                .put("clientver", KUGOU_CLIENTVER.toInt())
                .put("platform", "android")
                .put("userid", uid)
                .put("mid", clientMid(account))
                .put("uuid", clientUuid(account))
                .put("dfid", clientDfid(account))
                .put("clienttime", nowSec)
                .put("action", "login")
                .put("module_id", "2")
                .put("playlist_ver", 2)
                .put("area_code", "1")
                .put("login", "2")
                .toString()
            val root = gateway(
                source = "channel.search_rec",
                path = "v1/channel/search_recommend_list",
                account = account,
                extra = mapOf(
                    "label" to "",
                    "bi_index" to biIndex
                ),
                body = body,
                ua = DISCOVERY_UA,
                host = "https://youth.kugou.com"
            )
            val data = root.optJSONObject("data")
            val array = data?.optJSONArray("list") ?: data?.optJSONArray("info") ?: JSONArray()
            for (ch in parseChannelRows(array, "channel.search_rec")) {
                merged.putIfAbsent(ch.channelId.ifBlank { ch.name }, ch)
            }
        }
        if (merged.size < 12) {
            fetchChannelRecommend(pageSize = 20, page = page, account = account)
                .getOrNull()
                .orEmpty()
                .forEach { ch ->
                    merged.putIfAbsent(ch.channelId.ifBlank { ch.name }, ch)
                }
        }
        val parsed = merged.values.toList()
        android.util.Log.i("KugouData", "source=channel.recommend_tab page=$page channels=${parsed.size}")
        if (parsed.isEmpty()) throw KugouSourceException("channel.recommend_tab", "EMPTY")
        parsed
    }

    /**
     * 频道页顶部 tab，**照抄**反编译 `com/kugou/android/app/home/channel/protocol/p1.java#c()`：
     * `GET https://youth.kugou.com/v1/channel/tab_list?source=1&get_ai=1`，
     * 返回 `data.list[]`，每项 `{tab_id, tab_name, data_type, fm_id, animation}`
     * （见 `channel/utils/b.java#c()`）。之前猜的 gateway 域名是错的，所以永远是空列表。
     *
     * 2026-11-06 用户实测（点「私藏」跳到「国风」）：服务器返回的 tab_id **会重复** ——
     * 实测 tab_list 里「私藏」和「国风」的 tab_id 都是 5，仅靠 data_type（tab/label）区分。
     * 所以 tab 的唯一身份是 [key]（id+data_type+name 复合键），选择态/下划线/加载
     * 一律用 key 定位，绝不能裸用 tab_id 当唯一键。
     */
    data class ChannelTab(val id: String, val name: String, val dataType: String) {
        val key: String get() = "$id|$dataType|$name"
    }

    /** 原版频道页固定的前置本地 tab：我的 / 推荐（服务器 tab_list 不返回这两个，见实现进度文档）。 */
    private val LOCAL_CHANNEL_TABS = listOf(
        ChannelTab(id = "local_mine", name = "我的", dataType = "mine"),
        ChannelTab(id = "local_recommend", name = "推荐", dataType = "recommend")
    )

    suspend fun fetchChannelTabs(account: MusicAccount): Result<List<ChannelTab>> = sourceResult {
        val root = gateway(
            source = "channel.tabs",
            path = "v1/channel/tab_list",
            account = account,
            extra = mapOf("source" to "1", "get_ai" to "1"),
            ua = DISCOVERY_UA,
            host = "https://youth.kugou.com"
        )
        val data = root.optJSONObject("data")
        val array = data?.optJSONArray("list") ?: data?.optJSONArray("info")
        val tabs = ArrayList<ChannelTab>()
        if (array != null) {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val id = item.optString("tab_id")
                val name = item.optString("tab_name")
                if (id.isNotBlank() && name.isNotBlank()) {
                    tabs += ChannelTab(id, name, item.optString("data_type", "1"))
                }
            }
        }
        android.util.Log.i("KugouData", "source=channel.tabs tabs=${tabs.size}")
        if (tabs.isEmpty()) throw KugouSourceException("channel.tabs", "EMPTY")
        // 2026-11-06 用户：原版频道页有 10 个 tab，服务器 tab_list 只回 8 个 ——
        // 「我的」「推荐」是原版的本地 tab，这里固定补在最前面。
        LOCAL_CHANNEL_TABS + tabs
    }

    /**
     * 频道广场：反编译 `channel/protocol/c0.java` → `v1/channel/get_channel_list_by_tab`，
     * query 只有 `tab_id / data_type / page`，每一项就是 `channel_list_by_id` 里那个 ChannelEntity。
     */
    suspend fun fetchChannelList(
        account: MusicAccount,
        tabId: String,
        dataType: String = "1",
        page: Int = 1
    ): Result<List<KugouChannel>> = sourceResult {
        // 反编译 `channel/protocol/c0.java#f()`：GET youth.kugou.com/v1/channel/get_channel_list_by_tab
        // query 只签 tab_id / data_type / page（官方没有 pagesize），返回 data.info[] + data.is_end。
        val root = gateway(
            source = "channel.list",
            path = "v1/channel/get_channel_list_by_tab",
            account = account,
            extra = mapOf(
                "tab_id" to tabId,
                "data_type" to dataType,
                "page" to page.toString()
            ),
            ua = DISCOVERY_UA,
            host = "https://youth.kugou.com"
        )
        val array = root.optJSONObject("data")?.optJSONArray("info") ?: JSONArray()
        val parsed = buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val name = firstText(item, "name", "channel_name", "title")
                val cover = firstText(item, "pic", "channel_pic", "cover")
                if (name.isBlank() || cover.isBlank()) continue
                val gid = firstText(item, "global_collection_id", "list_create_gid", "channel_id")
                add(
                    KugouChannel(
                        channelId = gid,
                        id = gid.ifBlank { name },
                        name = name,
                        cover = cover.replace("http://", "https://"),
                        desc = firstText(item, "intro", "desc", "description"),
                        subscribers = formatSubscribers(item.optString("subscribe_count")),
                        submissions = formatSubmissions(
                            firstText(
                                item,
                                "mv_count", "video_count", "works_count", "song_count",
                                "program_count", "submission_count", "audio_count"
                            )
                        )
                    )
                )
            }
        }
        android.util.Log.i("KugouData", "source=channel.list page=$page channels=${parsed.size}")
        if (parsed.isEmpty()) throw KugouSourceException("channel.list", "EMPTY")
        parsed
    }

    /** 频道卡实体 → KugouChannel 的公共解析（week_rank / AI / 我的 / 推荐 四个 tab 专用，字段集同 c0 / b.java#b 协议）。 */
    private fun parseChannelRows(array: JSONArray, source: String): List<KugouChannel> = buildList {
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val channel = item.optJSONObject("channel_info") ?: item.optJSONObject("channel") ?: item
            val name = firstText(channel, "name", "channel_name", "title")
            val cover = firstText(channel, "pic", "channel_pic", "channel_cover", "img", "cover", "cover_pic")
            if (name.isBlank() || cover.isBlank()) continue
            val gid = firstText(channel, "list_create_gid", "global_collection_id", "channel_id", "id")
            val id = firstText(channel, "global_collection_id", "list_create_gid", "channel_id", "id").ifBlank { name }
            add(
                KugouChannel(
                    channelId = gid,
                    id = id,
                    name = name,
                    cover = cover.replace("http://", "https://"),
                    desc = firstText(channel, "intro", "rec_info", "desc", "description"),
                    subscribers = formatSubscribers(
                        firstText(channel, "subscribe_count", "subscriber_count", "subscribers", "fans_count")
                    ),
                    submissions = formatSubmissions(
                        firstText(
                            channel,
                            "mv_count", "video_count", "works_count", "song_count",
                            "program_count", "submission_count", "audio_count"
                        )
                    )
                )
            )
        }
    }

    /**
     * AI tab（data_type=ai_tab）：反编译 `channel/protocol/t2.java#f()` →
     * `GET gateway.kugou.com/youth/v1/channel/get_ai_channel_list`，业务参数只有 page。
     * 之前把 ai_tab 硬塞进 get_channel_list_by_tab（error 20002），AI tab 永远空。
     */
    suspend fun fetchAiChannels(account: MusicAccount?, page: Int = 1): Result<List<KugouChannel>> = sourceResult {
        val root = gateway(
            source = "channel.ai_list",
            path = "youth/v1/channel/get_ai_channel_list",
            account = account,
            extra = mapOf("page" to page.toString()),
            ua = DISCOVERY_UA
        )
        val data = root.optJSONObject("data")
        val array = data?.optJSONArray("list") ?: data?.optJSONArray("info") ?: JSONArray()
        val parsed = parseChannelRows(array, "channel.ai_list")
        android.util.Log.i("KugouData", "source=channel.ai_list page=$page channels=${parsed.size}")
        if (parsed.isEmpty()) throw KugouSourceException("channel.ai_list", "EMPTY")
        parsed
    }

    /**
     * 周榜 tab（tab_id=0）：反编译 `channel/protocol/q1.java` →
     * `GET youth.kugou.com/api/channel/v1/week_rank`，参数 page / page_size=20。
     * 之前把 week_rank 塞进 get_channel_list_by_tab（error 20002），周榜永远空。
     */
    suspend fun fetchWeekRankChannels(account: MusicAccount?, page: Int = 1): Result<List<KugouChannel>> = sourceResult {
        val root = gateway(
            source = "channel.week_rank",
            path = "api/channel/v1/week_rank",
            account = account,
            extra = mapOf("page" to page.toString(), "page_size" to "20"),
            ua = DISCOVERY_UA,
            host = "https://youth.kugou.com"
        )
        val data = root.optJSONObject("data")
        val array = data?.optJSONArray("list") ?: data?.optJSONArray("info") ?: JSONArray()
        val parsed = parseChannelRows(array, "channel.week_rank")
        android.util.Log.i("KugouData", "source=channel.week_rank page=$page channels=${parsed.size}")
        if (parsed.isEmpty()) throw KugouSourceException("channel.week_rank", "EMPTY")
        parsed
    }

    /**
     * 「我的」tab：反编译 `channel/protocol/m.java` →
     * `GET gateway.kugou.com/youth/v2/channel/channel_all_list`，参数 type(0/1) / page /
     * pagesize=30 / new_version=0。需要酷狗登录态；匿名返回 51002，由上层回退到推荐流。
     * type 0/1 的语义在源码里未注释，这里两档都拉一份合并去重， whichever 非空都用。
     */
    suspend fun fetchSubscribedChannels(account: MusicAccount?, page: Int = 1): Result<List<KugouChannel>> = sourceResult {
        val merged = LinkedHashMap<String, KugouChannel>()
        for (type in listOf("1", "0")) {
            val root = gateway(
                source = "channel.mine",
                path = "youth/v2/channel/channel_all_list",
                account = account,
                extra = mapOf(
                    "type" to type,
                    "page" to page.toString(),
                    "pagesize" to "30",
                    "new_version" to "0"
                ),
                ua = DISCOVERY_UA
            )
            val data = root.optJSONObject("data")
            val array = data?.optJSONArray("list") ?: data?.optJSONArray("info") ?: JSONArray()
            for (c in parseChannelRows(array, "channel.mine")) {
                merged.putIfAbsent(c.channelId.ifBlank { c.name }, c)
            }
        }
        val parsed = merged.values.toList()
        android.util.Log.i("KugouData", "source=channel.mine page=$page channels=${parsed.size}")
        if (parsed.isEmpty()) throw KugouSourceException("channel.mine", "EMPTY")
        parsed
    }

    /**
     * 频道详情：`channel_list_by_id`（文档 Bug D，反编译 `channel/protocol/k0.java`）。
     *
     * 入参不是 channel_id，而是频道卡的 `global_collection_id`，body 形如
     * `{"data":[{"global_collection_id": "..."}], "allow_type": "1,2,3,4,5,6"}`；
     * 返回 `data[]` 是 ChannelEntity 数组，歌曲在每项的 `song_list` / `songs` 里。
     */
    suspend fun fetchChannelSongs(
        channelId: String,
        account: MusicAccount? = null,
        pageSize: Int = 100
    ): Result<List<RemoteSong>> = sourceResult {
        if (channelId.isBlank()) throw KugouSourceException("channel_songs", "EMPTY_CHANNEL_ID")
        val root = gateway(
            source = "discover.channel_songs",
            path = "youth/api/channel/v1/channel_get_song_list",
            account = account,
            extra = mapOf(
                "channel_id" to channelId,
                "global_collection_id" to channelId,
                "types" to "2",
                "is_filter" to "0",
                "apiver" to "3",
                "page" to "1",
                "pagesize" to pageSize.toString(),
                "platform" to "android"
            ),
            ua = DISCOVERY_UA
        )
        val data = root.optJSONObject("data")
        val list = data?.optJSONArray("info")
            ?: data?.optJSONArray("song_list")
            ?: data?.optJSONArray("songs")
            ?: root.optJSONArray("data")
            ?: JSONArray()
        val songs = KugouSongParser.rows(list, "discover.channel_songs")
        if (songs.isEmpty()) throw KugouSourceException("channel_songs", "EMPTY")
        songs.distinctBy { it.recordingKey() }
    }

    /** 曲风盲盒：接口 5.3，返回风格标签 + 封面。 */
    suspend fun fetchStyleTags(account: MusicAccount? = null): Result<List<KugouStyleTag>> = sourceResult {
        val body = JSONObject()
            .put("source_mixsong", "")
            .put("tagid", "")
            .put("u_info", "")
            .toString()
        val root = gateway(
            source = "discover.tags",
            path = "youth/v1/song/tag_card_recommend",
            // 用户 2026-10-23：匿名请求回来的 tag_list 只有封面没有歌曲，点进去只能拿大众池凑数
            // （所以「二次元」里全是无关的歌）。带登录态服务端才会下发每个标签的 song_list。
            account = account,
            extra = mapOf(
                "area_code" to "1",
                "platform" to "android",
                "module_id" to "1",
                "ver" to "v2"
            ),
            body = body,
            ua = DISCOVERY_UA
        )
        val array = root.optJSONObject("data")?.optJSONArray("tag_list") ?: JSONArray()
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val name = firstText(item, "label_name", "name", "tag_name")
                if (name.isBlank()) continue
                val labelId = firstText(item, "label_id", "tagid", "id")
                add(
                    KugouStyleTag(
                        id = labelId,
                        name = name,
                        desc = firstText(item, "label_desc", "desc", "label_slogan"),
                        cover = firstText(item, "cover_pic", "top_cover_pic", "pic")
                            .replace("http://", "https://"),
                        songs = item.optJSONArray("song_list")?.let { songs ->
                            KugouSongParser.rows(songs, "discover.tag_$labelId")
                        }.orEmpty()
                    )
                )
            }
        }
    }

    /**
     * 曲风盲盒点进去：按 label_id 拉该风格的歌曲。
     *
     * 文档 5.4：拿到 `label_id` 后配合 single_card_recommend 的 `tagid` 参数即可，
     * 所以复用同一个 anonymous 接口，只把 tagid 从空串换成具体标签。
     */
    suspend fun fetchTagSongs(
        tagId: String,
        account: MusicAccount? = null,
        pageSize: Int = 40
    ): Result<List<RemoteSong>> = sourceResult {
        if (tagId.isBlank()) throw IllegalStateException("风格标签缺少 id")
        val body = JSONObject()
            .put("source_mixsong", "")
            .put("tagid", tagId)
            .put("u_info", "")
            .toString()
        val root = gateway(
            source = "discover.tag_$tagId",
            path = "youth/v1/song/single_card_recommend",
            account = account,
            extra = mapOf(
                "card_id" to "3103",
                "tagid" to tagId,
                "area_code" to "1",
                "platform" to "android",
                "module_id" to "1",
                "pagesize" to pageSize.toString(),
                "ver" to "v2"
            ),
            body = body,
            ua = DISCOVERY_UA
        )
        val data = root.optJSONObject("data") ?: throw KugouSourceException("tag", "EMPTY")
        val array = data.optJSONArray("song_list") ?: JSONArray()
        val songs = KugouSongParser.rows(array, "discover.tag_$tagId")
        if (songs.isEmpty()) throw KugouSourceException("tag", "EMPTY")
        songs.distinctBy { it.recordingKey() }
    }

    suspend fun fetchTagSongsByCard(
        tagId: String,
        account: MusicAccount? = null,
        pageSize: Int = 40
    ): Result<List<RemoteSong>> = fetchTagSongs(tagId, account, pageSize)

    /** 概念er新推 / 新歌推荐：接口 5.2，匿名可用。 */
    /**
     * 概念er新推：`newsong/api/v1/recommend/index_v3`。
     *
     * 2026-10-23 按反编译 `NewSongProtocol.java` 补齐参数：真机带登录态 +
     * `from=all_tab` / `pagesize` / `req_multi` / `return_min`，并带一组按播放历史去重的
     * tab 数组（p/d/c/dp/s/cm/mp）。匿名且不传这些时，服务器只会回大众固定老歌池。
     * 这里把登录态传进去，去重数组用空数组占位（不影响签名，服务器会当作"没有历史"）。
     */
    suspend fun fetchNewSongRecommend(
        pageSize: Int = 20,
        account: MusicAccount? = null
    ): Result<List<RemoteSong>> = sourceResult {
        val tabs = JSONArray()
        listOf("p", "d", "c", "dp", "s", "cm", "mp").forEach { tab ->
            tabs.put(
                JSONObject()
                    .put("t", tab)
                    .put("h", JSONArray())
                    .put("i", JSONArray())
            )
        }
        val body = JSONObject()
            .put("platform", "android")
            .put("module_id", "1")
            .put("page", 1)
            .put("pagesize", pageSize)
            .put("from", "all_tab")
            .put("req_multi", 1)
            .put("return_min", 5)
            .put("history", tabs)
            .toString()
        val root = gateway(
            source = "discover.newsong",
            path = "newsong/api/v1/recommend/index_v3",
            account = account,
            extra = mapOf("from" to "all_tab"),
            body = body,
            ua = DISCOVERY_UA
        )
        KugouSongParser.list(root, "discover.newsong")
    }

    private fun firstText(obj: JSONObject?, vararg keys: String): String =
        keys.firstNotNullOfOrNull { key ->
            obj?.opt(key)?.takeUnless { it == JSONObject.NULL }?.toString()
                ?.trim()?.takeIf { text -> text.isNotEmpty() && text != "null" }
        }.orEmpty()

    private companion object {
        /** 酷狗 Lite 版网关签名盐值（appid 3116 / clientver 11440）。 */
        const val KUGOU_SALT = "LnT6xpN3khm36zse0QzvmgTZ3waWdRSA"
        const val KUGOU_APPID = "3116"
        const val KUGOU_CLIENTVER = "11440"
        const val KUGOU_V5_KEY_SUFFIX = "185672dd44712f60bb1736df5a377e82"
        const val KUGOU_UA = "Android712-AndroidPhone-11451-376-0-NetMusic-wifi"

        /** 发现页 / 卡片流接口要求的概念版 UA（见《酷狗概念版8分类接口文档.txt》第三节）。 */
        const val DISCOVERY_UA = "Android15-1070-11083-46-0-DiscoveryDRADProtocol-wifi"

        fun md5(input: String): String = MessageDigest.getInstance("MD5")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        /** 设备指纹：按账号固定，避免每次请求换设备号被风控。 */
        fun clientDfid(account: MusicAccount?): String =
            account?.extra?.get("dfid")?.takeIf { it.isNotBlank() } ?: "-"

        /** 网关要求的 mid 是 md5(dfid) 的十进制大整数形式，不是 32 位 hex。 */
        fun clientMid(account: MusicAccount?): String =
            account?.extra?.get("mid")?.takeIf { it.isNotBlank() }
                ?: java.math.BigInteger(md5("pocket_tune_" + (account?.userId ?: "guest")), 16).toString()

        /** uuid = md5(dfid + mid)。 */
        fun clientUuid(account: MusicAccount?): String =
            account?.extra?.get("uuid")?.takeIf { it.isNotBlank() } ?: "-"

        /**
         * 酷狗网关签名：参数按 key 排序拼成 `k=v`（无分隔符），有请求体时把原始
         * JSON 原样接在后面，再前后各加一次盐取 md5。
         */
        fun signedUrl(baseUrl: String, params: Map<String, String>, body: String = ""): String {
            val sorted = params.toSortedMap().entries.joinToString("") { "${it.key}=${it.value}" }
            val signature = md5(KUGOU_SALT + sorted + body + KUGOU_SALT)
            val withSign = params.toMutableMap().apply { put("signature", signature) }
            val query = withSign.entries.joinToString("&") { (k, v) ->
                "$k=${URLEncoder.encode(v, "UTF-8")}"
            }
            return "$baseUrl?$query"
        }
    }
}

/** 「1179订阅」/「1.3万订阅」：官方频道卡底部那行订阅数。 */
private fun formatSubscribers(raw: String): String {
    val count = raw.toLongOrNull() ?: return raw
    return when {
        count >= 10000 -> String.format("%.1f万订阅", count / 10000.0)
        count > 0 -> "${count}订阅"
        else -> ""
    }
}

/** 「1.2万投稿」：「我的」tab 竖排频道行的投稿数（原版截图样式），空数返回空串。 */
private fun formatSubmissions(raw: String): String {
    val count = raw.toLongOrNull() ?: return ""
    return when {
        count >= 10000 -> String.format("%.1f万投稿", count / 10000.0)
        count > 0 -> "${count}投稿"
        else -> ""
    }
}

internal class AudioSourceException(
    message: String,
    val suggestsKugouRelogin: Boolean = false,
    val accountActionRequired: Boolean = suggestsKugouRelogin,
    val stopFallback: Boolean = accountActionRequired
) : Exception(message)

/** Classify missing streams without treating status 2 by itself as an expired account. */
internal fun kugouPlaybackFailure(root: JSONObject?, http: Int = 200): AudioSourceException {
    val data = root?.optJSONObject("data")
    val levels = listOfNotNull(root, data)
    val codes = levels.flatMap { obj -> listOf("error_code", "errcode", "code").map { obj.optInt(it) } }
    val status = data?.optInt("status", root.optInt("status")) ?: root?.optInt("status") ?: 0
    val code = codes.firstOrNull { it != 0 && it != 200 } ?: 0
    val detail = if (code == 0) "状态 $status" else "状态 $status，错误码 $code"
    return when {
        20028 in codes -> AudioSourceException(
            "请先在酷狗音乐完成账号验证（20028）\n再返回随听重试", accountActionRequired = true
        )
        http == 401 || (root != null && KugouRelayClient.loginExpired(root)) -> AudioSourceException(
            "酷狗登录已失效，请在「我的」重新登录酷狗", suggestsKugouRelogin = true
        )
        http == 403 || 403 in codes || levels.any { obj ->
            listOf("msg", "message", "error", "error_msg", "errmsg").any { field ->
                val message = obj.optString(field, "")
                message.contains("无权限") || message.contains("没有权限") || message.contains("未授权") ||
                    message.contains("无版权") || message.contains("付费购买")
            }
        } -> AudioSourceException("酷狗暂未授权播放这首歌（${if (http == 403) "HTTP 403" else detail}）", stopFallback = true)
        http !in 200..299 -> AudioSourceException("酷狗音源服务暂时不可用（HTTP $http）\n请稍后重试")
        root == null -> AudioSourceException("酷狗音源响应异常，请稍后重试")
        else -> AudioSourceException("酷狗未返回可播放地址（$detail）\n请稍后重试")
    }
}

internal fun kugouStreamUrl(root: JSONObject, failedStream: String? = null): String? {
    fun usable(value: String): String? = value.trim().takeIf {
        it != failedStream && (it.startsWith("https://") || it.startsWith("http://"))
    }
    for (obj in listOfNotNull(root.optJSONObject("data"), root)) {
        for (key in listOf("url", "play_url", "backupUrl", "backup_url")) {
            when (val value = obj.opt(key)) {
                is String -> usable(value)?.let { return it }
                is JSONArray -> for (i in 0 until value.length()) {
                    usable(value.optString(i))?.let { return it }
                }
            }
        }
    }
    return null
}
