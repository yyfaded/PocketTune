package com.pocket.tune.auth

import android.content.Context
import android.text.Html
import androidx.room.withTransaction
import com.pocket.tune.auth.KugouRelayClient
import com.pocket.tune.data.db.MusicDatabase
import com.pocket.tune.data.db.Playlist
import com.pocket.tune.data.db.PlaylistSong
import com.pocket.tune.data.db.Song
import com.pocket.tune.data.repo.MusicRepository
import com.pocket.tune.ui.home.RadioMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 云端数据与 PocketTune 本地 Room 数据库同步总仓
 *
 * 核心职责：
 * 1. 协调 KugouDataService、QQMusicDataService、NeteaseDataService 和 LyricsService
 * 2. 将拉取到的云端歌单、我喜欢、每日推荐批量落库到本地 Room 数据库（PlaylistDao、SongDao、PlaylistSongDao）
 * 3. 歌曲解析出音频流后可立即加入本地播放队列进行 Media3 ExoPlayer 实时流式播放
 */
class CloudSyncRepository(
    private val context: Context,
    private val database: MusicDatabase,
    private val repository: MusicRepository
) {
    val kugouService = KugouDataService()
    val qqMusicService = QQMusicDataService()
    val neteaseService = NeteaseDataService()
    internal val qishuiService = QishuiDataService()
    val lyricsService = LyricsService()

    private val playlistDao = database.playlistDao()
    private val songDao = database.songDao()
    private val psDao = database.playlistSongDao()

    /**
     * 1. 获取指定账号下的全部个人歌单（我喜欢、自建、收藏）
     */
    suspend fun fetchListenRank(account: MusicAccount): List<RemoteSong> = withContext(Dispatchers.IO) {
        if (account.platform == MusicPlatform.KUGOU) kugouService.fetchListenRank(account).getOrElse { emptyList() } else emptyList()
    }

    suspend fun fetchAccountPlaylists(account: MusicAccount): Result<List<RemotePlaylist>> = withContext(Dispatchers.IO) {
        when (account.platform) {
            MusicPlatform.KUGOU -> {
                // Keep the native list IDs used for saved order and cover overrides.
                val primary = kugouService.fetchUserPlaylists(account)
                if (primary.isSuccess) primary else {
                    val relay = KugouRelayClient.userPlaylists(account) ?: return@withContext primary
                    Result.success(relay.map { item ->
                        RemotePlaylist(
                            platform = account.platform, playlistId = item.listId ?: item.id,
                            collectionId = item.globalCollectionId ?: item.id, name = item.name,
                            coverUrl = item.coverUrl, songCount = item.songCount,
                            isFavoriteList = item.isLiked, type = item.type, accountKey = account.key
                        )
                    })
                }
            }
            MusicPlatform.QQ_MUSIC -> qqMusicService.fetchUserPlaylists(account)
            MusicPlatform.NETEASE -> neteaseService.fetchUserPlaylists(account)
            MusicPlatform.QISHUI -> qishuiService.fetchUserPlaylists(account)
            MusicPlatform.DOUYIN, MusicPlatform.KUAISHOU -> runCatching { ShortVideoCollectionStore(context).playlists(account) }
        }
    }

    suspend fun fetchPlaylistSongs(playlist: RemotePlaylist, account: MusicAccount, recommended: Boolean = false): Result<List<RemoteSong>> {
        if (!account.canReadCloudItem(playlist.platform, playlist.accountKey)) {
            return Result.failure(IllegalStateException("请登录此歌单所属的账号"))
        }
        val qishuiType = playlist.sourceGid
            ?.takeIf { it.startsWith(QishuiDataService.QISHUI_TYPE_PREFIX) }
            ?.removePrefix(QishuiDataService.QISHUI_TYPE_PREFIX)
            ?.toIntOrNull()
        return fetchPlaylistSongs(
            playlist.platform, playlist.collectionId ?: playlist.playlistId, account,
            playlist.remoteOwnerId, playlist.isFavoriteList, qishuiType, recommended
        ).map { songs -> songs.map { it.copy(accountKey = account.key) } }
    }

    suspend fun fetchPlaylistSongs(
        platform: MusicPlatform,
        playlistId: String,
        account: MusicAccount?,
        ownerId: String? = null,
        favorite: Boolean = false,
        qishuiType: Int? = null,
        recommended: Boolean = false
    ): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        val owner = account?.takeIf { it.platform == platform }
        // 用户 2026-10-31：酷狗歌单歌曲第一层走 KA Music 中转服务器（服务器侧分页 200/条，
        // 2000 首也很快），失败回落自有酷狗网关（第二层）。
        if (platform == MusicPlatform.KUGOU) {
            val relay = KugouRelayClient.playlistTracks(playlistId, owner)
            if (!relay.isNullOrEmpty()) {
                return@withContext Result.success(relay.map { track ->
                    RemoteSong(
                        platform = MusicPlatform.KUGOU,
                        songId = track.albumAudioId.ifBlank { track.hash },
                        title = track.name,
                        artist = track.singer,
                        album = track.albumId.orEmpty(),
                        durationMs = track.durationMs,
                        coverUrl = track.coverUrl,
                        hash = track.hash,
                        albumAudioId = track.albumAudioId.toLongOrNull() ?: 0L,
                        extra = track.albumId?.let { mapOf("albumId" to it) } ?: emptyMap()
                    )
                })
            }
        }
        when (platform) {
            // 用户 2026-10-23：酷狗必须带登录态（个性化 + 私有歌单鉴权），否则只能拉到空。
            MusicPlatform.KUGOU -> kugouService.fetchPlaylistSongs(playlistId, owner)
            MusicPlatform.QQ_MUSIC -> qqMusicService.fetchPlaylistSongs(playlistId, owner, favorite || playlistId == "201", recommended)
            MusicPlatform.NETEASE -> neteaseService.fetchPlaylistSongs(playlistId, owner)
            MusicPlatform.QISHUI -> owner?.let { qishuiService.fetchPlaylistSongs(playlistId, it, ownerId, favorite, qishuiType) }
                ?: Result.failure(IllegalStateException("请先登录汽水音乐"))
            MusicPlatform.DOUYIN, MusicPlatform.KUAISHOU -> runCatching {
                val webAccount = requireNotNull(owner) { "请先登录官网并读取收藏" }
                ShortVideoCollectionStore(context).playlists(webAccount).firstOrNull { it.playlistId == playlistId }?.songs
                    ?: error("请在官网打开此收藏栏目后保存")
            }
        }
    }

    /**
     * 3. 获取每日推荐 30 首歌曲
     */
    suspend fun fetchDailyRecommend(account: MusicAccount): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        when (account.platform) {
            MusicPlatform.KUGOU -> kugouService.fetchDailyRecommendSongs(account)
            MusicPlatform.QQ_MUSIC -> qqMusicService.fetchDailyRecommendSongs(account)
            MusicPlatform.NETEASE -> neteaseService.fetchDailyRecommendSongs(account)
            MusicPlatform.QISHUI -> Result.failure(IllegalStateException("汽水音乐暂不支持在线内容"))
            MusicPlatform.DOUYIN, MusicPlatform.KUAISHOU -> Result.failure(IllegalStateException("请从我的收藏歌单播放"))
        }
    }

    /**
     * 4. 获取官方排行榜单（酷狗 TOP500、QQ 巅峰热歌榜、网易云热歌榜）
     */
    suspend fun fetchRankSongs(platform: MusicPlatform, rankId: String? = null): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        when (platform) {
            MusicPlatform.KUGOU -> kugouService.fetchTopList(rankId ?: "8888")
            MusicPlatform.QQ_MUSIC -> qqMusicService.fetchTopList(rankId?.toIntOrNull() ?: 26)
            MusicPlatform.NETEASE -> neteaseService.fetchTopList(rankId ?: "3778678")
            MusicPlatform.QISHUI -> Result.failure(IllegalStateException("汽水音乐暂不支持在线内容"))
            MusicPlatform.DOUYIN, MusicPlatform.KUAISHOU -> Result.failure(IllegalStateException("请从我的收藏歌单播放"))
        }
    }

    /**
     * 4.5. 获取 8 大场景 Radio 歌曲无线流
     */
    suspend fun fetchRadioSongs(mode: RadioMode, account: MusicAccount?): Result<List<RemoteSong>> = withContext(Dispatchers.IO) {
        val relayMode = when (mode) {
            RadioMode.RED_HEART -> "normal"
            RadioMode.NICHE -> "small"
            else -> null
        }
        if (relayMode != null) {
            KugouRelayClient.personalFm(relayMode, account)?.let { return@withContext Result.success(it) }
        }
        kugouService.fetchRadioSongs(mode, account)
    }

    /**
     * 5. 换取歌曲真实音频流播放 URL（MP3/FLAC 直链）
     */
    suspend fun resolveAudioUrl(
        song: RemoteSong,
        account: MusicAccount?,
        fallbackAccounts: Map<MusicAccountKey, MusicAccount> = emptyMap(),
        failedStream: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        // 用户 2026-10-31：直链第一层 = KA Music 中转服务器（服务器侧解析，成功率最高）；
        // 失败才走自有酷狗网关 + 酷我兜底（下面原逻辑）。
        if (!account.canReadCloudItem(song.platform, song.accountKey)) {
            return@withContext Result.failure(IllegalStateException("请登录此歌曲所属的账号"))
        }
        val owner = account
        val albumId = song.extra["albumId"]?.trim()?.takeIf { (it.toLongOrNull() ?: 0L) > 0L }
        var audioId = song.albumAudioId
        val recordingHash = if (song.platform == MusicPlatform.KUGOU) {
            KugouSongParser.cachedHash(song)
                ?: return@withContext Result.failure(AudioSourceException("这首歌缺少文件标识，请刷新酷狗歌单"))
        } else song.hash
        if (song.platform == MusicPlatform.KUGOU) {
            if (audioId <= 0L) audioId = KugouRelayClient.lookupAudioId(recordingHash) ?: 0L
            val relay = try {
                KugouRelayClient.songUrl(
                    hash = recordingHash,
                    albumAudioId = audioId.takeIf { it > 0L }?.toString(),
                    albumId = albumId,
                    songTitle = song.title,
                    account = owner,
                    failedStream = failedStream
                )
            } catch (error: AudioSourceException) {
                return@withContext Result.failure(error)
            }
            relay?.takeIf { it.isNotBlank() && it != failedStream }
                ?.let { return@withContext Result.success(it) }
        }
        val primary = when (song.platform) {
            MusicPlatform.KUGOU -> kugouService.fetchSongAudioUrl(recordingHash, audioId, owner, failedStream, albumId)
            MusicPlatform.QQ_MUSIC -> qqMusicService.fetchSongAudioUrl(song.songId, owner, song.extra["media_mid"])
            MusicPlatform.NETEASE -> neteaseService.fetchSongAudioUrl(song.songId, owner, failedStream)
            MusicPlatform.QISHUI -> owner?.let { qishuiService.fetchSongAudioUrl(song, it, context.cacheDir, failedStream) }
                ?: Result.failure(IllegalStateException("请先登录汽水音乐"))
            MusicPlatform.DOUYIN, MusicPlatform.KUAISHOU -> runCatching {
                song.audioUrl?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                    ?: error("此条目没有播放地址，请在官网重新读取")
            }
        }
        val url = primary.getOrNull()
        if (!url.isNullOrBlank() && url != failedStream) {
            return@withContext Result.success(url)
        }
        if ((primary.exceptionOrNull() as? AudioSourceException)?.stopFallback == true) return@withContext primary
        // A mid-track retry must stay on the same recording and provider.
        if (failedStream != null) return@withContext Result.failure(
            primary.exceptionOrNull() ?: IllegalStateException("播放地址未更新")
        )
        // Preserve the old same-song fallback for tracks where Kugou grants no direct URL.
        // Require exact normalized title and a matching credited artist so search ranking
        // cannot silently substitute an unrelated live/DJ cover.
        if (song.platform == MusicPlatform.KUGOU) {
            resolveKuwoFallbackUrl(song.title, song.artist)?.let {
                return@withContext Result.success(it)
            }
        }
        if (song.platform == MusicPlatform.QQ_MUSIC) {
            // 若用户同时登录了酷狗账号，先用用户自己的酷狗账号严格同名同歌手匹配完整音源
            val kugouAccount = fallbackAccounts.values.firstOrNull { it.platform == MusicPlatform.KUGOU }
            if (kugouAccount != null) {
                resolveLoggedInKugouFallbackUrl(song.title, song.artist, kugouAccount)?.let {
                    return@withContext Result.success(it)
                }
            }
            // 再回退至 QQ 音乐官方 60 秒试听流（RS02），与 QQ 音乐官方客户端非 VIP 播放 VIP 曲目行为一致
            qqMusicService.fetchSongPreviewUrl(song.songId, owner, song.extra["media_mid"])?.let {
                return@withContext Result.success(it)
            }
        }
        primary
    }

    private suspend fun resolveLoggedInKugouFallbackUrl(
        title: String,
        artist: String,
        kugouAccount: MusicAccount
    ): String? = runCatching {
        if (title.isBlank()) return@runCatching null
        val requestedTitle = normalizeRecordingText(title)
        val requestedArtists = artist.split(Regex("[,，、/&＆]"))
            .map(::normalizeRecordingText)
            .filter { it.length >= 2 }
        if (requestedTitle.isBlank()) return@runCatching null
        val candidates = kugouService.searchSongs("$title $artist".trim()).getOrNull().orEmpty().take(12)
        for (item in candidates) {
            val candTitle = normalizeRecordingText(item.title)
            val candArtist = normalizeRecordingText(item.artist)
            if (candTitle != requestedTitle) continue
            if (requestedArtists.isNotEmpty() && requestedArtists.none { it in candArtist }) continue
            val relayUrl = KugouRelayClient.songUrl(
                hash = item.hash,
                albumAudioId = item.albumAudioId.takeIf { it > 0L }?.toString(),
                albumId = item.extra["albumId"]?.takeIf { it.toLongOrNull()?.let { id -> id > 0 } == true },
                songTitle = item.title,
                account = kugouAccount
            )
            if (!relayUrl.isNullOrBlank()) return@runCatching relayUrl
            val directUrl = kugouService.fetchSongAudioUrl(item.hash, item.albumAudioId, kugouAccount, albumId = item.extra["albumId"]).getOrNull()
            if (!directUrl.isNullOrBlank()) return@runCatching directUrl
        }
        null
    }.getOrNull()

    private fun resolveKuwoFallbackUrl(title: String, artist: String): String? = runCatching {
        if (title.isBlank()) return null
        val query = java.net.URLEncoder.encode("$title $artist".trim(), "UTF-8")
        val searchUrl = "http://search.kuwo.cn/r.s?client=kt&all=$query&pn=0&rn=5&uid=794764845&ver=kwplayer_ar_99.99.99.99&vipver=1&show_copyright_off=1&ft=music&cluster=0&strategy=2012&encoding=utf8&rformat=json"
        val resp = HttpHelper.get(searchUrl, mapOf("User-Agent" to "okhttp/3.10.0"), timeoutMs = 3000)
        val clean = resp.body.replace("'", "\"")
        val json = org.json.JSONObject(clean)
        val list = json.optJSONArray("abslist") ?: return null
        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i) ?: continue
            val candidateTitle = normalizeRecordingText(item.optString("SONGNAME"))
            val candidateArtist = normalizeRecordingText(item.optString("ARTIST"))
            val requestedTitle = normalizeRecordingText(title)
            val requestedArtists = artist.split(Regex("[,，、/&＆]"))
                .map(::normalizeRecordingText).filter { it.length >= 2 }
            if (candidateTitle != requestedTitle || requestedArtists.none { it in candidateArtist }) continue
            val rid = item.optString("MUSICRID", "").replace("MUSIC_", "")
            if (rid.isNotBlank()) {
                val playApi = "http://antiserver.kuwo.cn/anti.s?type=convert_url&rid=$rid&format=mp3&response=url"
                val playResp = HttpHelper.get(playApi, mapOf("User-Agent" to "okhttp/3.10.0"), timeoutMs = 3000)
                val directUrl = playResp.body.trim()
                if (directUrl.startsWith("http://") || directUrl.startsWith("https://")) {
                    // 酷我对版权受限的歌不会报错，而是返回一段"只能在酷我音乐手机端播放"的
                    // 提示音（实测只有 80~200KB）。认出来就别播，交给上层按"无版权"处理。
                    if (isRealAudioFile(directUrl)) return directUrl
                    return null
                }
            }
        }
        null
    }.getOrNull()

    private fun normalizeRecordingText(value: String): String =
        Html.fromHtml(value, Html.FROM_HTML_MODE_LEGACY).toString()
            .lowercase().filter(Char::isLetterOrDigit)

    /**
     * 用 HEAD 的 Content-Length 判断是不是真正的歌曲文件。
     * 拿不到长度时按"可用"放行，避免误伤。
     */
    private fun isRealAudioFile(url: String): Boolean = runCatching {
        val head = HttpHelper.head(url, mapOf("User-Agent" to "okhttp/3.10.0"), timeoutMs = 4000)
        val length = head.headers.entries
            .firstOrNull { it.key.equals("Content-Length", ignoreCase = true) }
            ?.value?.firstOrNull()?.toLongOrNull()
            ?: return@runCatching true
        length > 1_000_000L
    }.getOrDefault(true)

    /**
     * 5.5 全站搜索（目前走酷狗公开搜索，免登录）
     */
    suspend fun searchSongs(keyword: String): List<RemoteSong> = withContext(Dispatchers.IO) {
        kugouService.searchSongs(keyword).getOrElse { emptyList() }
    }

    /**
     * 逐页拉搜索结果，每拉完一页就通过 [onPage] 交出去，UI 可以边收边显示。
     *
     * 用户 2026-10-23：搜「樱花树下的约定」有 400 多首，旧实现把每一页串行拉完才一次性
     * 刷列表 —— 等待期间整页空白，出来以后一屏几百行，滑动直接卡死。
     * 现在默认只拉 [maxPages] 页（300 首封顶），并在每页到达时先刷新一遍列表。
     */
    suspend fun searchAllSongs(
        keyword: String,
        account: MusicAccount? = null,
        maxPages: Int = 3,
        onPage: suspend (songs: List<RemoteSong>, total: Int?) -> Unit = { _, _ -> }
    ): SongSearchProgress = withContext(Dispatchers.IO) {
        val songs = linkedMapOf<String, RemoteSong>()
        var page = 1
        var total: Int? = null
        var previousPage: List<String>? = null
        while (true) {
            val result = if (account?.platform == MusicPlatform.QQ_MUSIC) {
                qqMusicService.searchSongPage(keyword, page, 30, account)
            } else {
                kugouService.searchSongPage(keyword, page, 100, account)
            }
            val current = result.getOrNull() ?: return@withContext SongSearchProgress(songs.values.toList(), total, false)
            total = current.total ?: total
            val keys = current.songs.map { it.recordingKey() }
            if (current.rawCount > 0 && keys.isEmpty()) {
                return@withContext SongSearchProgress(songs.values.toList(), total, false)
            }
            if (keys.isNotEmpty() && keys == previousPage) {
                return@withContext SongSearchProgress(songs.values.toList(), total, false)
            }
            current.songs.forEach { song ->
                songs.putIfAbsent(song.recordingKey(), song.copy(accountKey = account?.key))
            }
            onPage(songs.values.toList(), total)
            if (!current.hasMore) return@withContext SongSearchProgress(songs.values.toList(), total, true)
            if (current.rawCount == 0) return@withContext SongSearchProgress(songs.values.toList(), total, false)
            // 封顶：再往下翻是几十页翻唱/版权替身，加载更慢、列表更长，体验反而更差。
            if (page >= maxPages) {
                return@withContext SongSearchProgress(songs.values.toList(), total, false)
            }
            previousPage = keys
            page++
        }
        @Suppress("UNREACHABLE_CODE")
        SongSearchProgress(songs.values.toList(), total, false)
    }

    /**
     * 6. 获取歌曲双语与逐字动效歌词
     */
    suspend fun fetchLyrics(song: RemoteSong): Result<ParsedLyrics> = withContext(Dispatchers.IO) {
        when (song.platform) {
            MusicPlatform.KUGOU -> lyricsService.fetchKugouLyrics(song.title, song.durationMs, song.hash)
            MusicPlatform.QQ_MUSIC -> lyricsService.fetchQQMusicLyrics(song.songId)
            MusicPlatform.NETEASE -> lyricsService.fetchNeteaseLyrics(song.songId)
            MusicPlatform.QISHUI, MusicPlatform.DOUYIN, MusicPlatform.KUAISHOU -> Result.failure(IllegalStateException("此平台未提供歌词"))
        }
    }

    /**
     * 7. 核心落库：将拉取到的云端歌单及其歌曲批量持久化到本地 Room 数据库中
     *
     * @param remotePlaylist 远端歌单对象
     * @param songs 歌单内的歌曲列表
     * @param syncToDefaultPlaylist 是否同时镜像进全库「全部音乐」
     * @return 本地生成的歌单 ID
     */
    suspend fun syncCloudPlaylistToLocal(
        remotePlaylist: RemotePlaylist,
        songs: List<RemoteSong>,
        syncToDefaultPlaylist: Boolean = true
    ): Long = withContext(Dispatchers.IO) {
        database.withTransaction {
            val prefix = when (remotePlaylist.platform) {
                MusicPlatform.KUGOU -> "[酷狗] "
                MusicPlatform.QQ_MUSIC -> "[QQ] "
                MusicPlatform.NETEASE -> "[网易云] "
                MusicPlatform.QISHUI -> "[汽水] "
                MusicPlatform.DOUYIN -> "[抖音] "
                MusicPlatform.KUAISHOU -> "[快手] "
            }
            val localPlaylistName = if (remotePlaylist.isFavoriteList) {
                "${prefix}我喜欢的音乐"
            } else {
                "$prefix${remotePlaylist.name}"
            }

            // 查找或新建本地对应歌单
            var targetPlaylist = playlistDao.getByName(localPlaylistName)
            val playlistId = if (targetPlaylist != null) {
                targetPlaylist.id
            } else {
                val nextSort = (playlistDao.maxSortOrder() ?: -1) + 1
                playlistDao.insert(
                    Playlist(
                        name = localPlaylistName,
                        coverPath = remotePlaylist.coverUrl,
                        sortOrder = nextSort
                    )
                )
            }

            // 批量将歌曲插入或更新到本地 song 表
            val songIds = mutableListOf<Long>()
            var position = psDao.nextPosition(playlistId)

            for (remote in songs) {
                val audioUrl = remote.audioUrl.orEmpty().ifBlank {
                    // 若尚未预先解析音频直链，可暂存占位符，播放时触发 resolveAudioUrl
                    "cloud://${remote.platform.name}/${remote.songId}"
                }

                val localSong = Song(
                    title = remote.title,
                    artist = remote.artist,
                    artworkPath = remote.coverUrl,
                    audioPath = audioUrl,
                    durationMs = remote.durationMs,
                    favorite = remotePlaylist.isFavoriteList,
                    note = "${remote.platform.name} - ${remote.album}"
                )

                val insertedSongId = songDao.insert(localSong)
                songIds.add(insertedSongId)

                // 关联歌单与歌曲
                psDao.insert(PlaylistSong(playlistId, insertedSongId, position++))
            }

            // 镜像到「全部音乐」
            if (syncToDefaultPlaylist) {
                val defaultPlaylist = playlistDao.getByName(MusicRepository.DEFAULT_PLAYLIST_NAME)
                if (defaultPlaylist != null) {
                    var defPos = psDao.nextPosition(defaultPlaylist.id)
                    for (sid in songIds) {
                        psDao.insert(PlaylistSong(defaultPlaylist.id, sid, defPos++))
                    }
                }
            }

            playlistId
        }
    }
}
