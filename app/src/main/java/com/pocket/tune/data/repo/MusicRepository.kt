package com.pocket.tune.data.repo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import com.pocket.tune.data.db.MusicDatabase
import com.pocket.tune.data.db.Playlist
import com.pocket.tune.data.db.PlaylistSong
import com.pocket.tune.data.db.PlaylistWithCount
import com.pocket.tune.data.db.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext

class MusicRepository(
    private val context: Context,
    private val db: MusicDatabase,
    val fileStore: FileStore
) {
    private val songDao = db.songDao()
    private val playlistDao = db.playlistDao()
    private val psDao = db.playlistSongDao()
    private val defaultPlaylistPrefs = context.getSharedPreferences("default_playlist_identity", Context.MODE_PRIVATE)

    private suspend fun findDefaultPlaylist(): Playlist? {
        val id = defaultPlaylistPrefs.getLong("id", 0L)
        if (id > 0L) return playlistDao.getById(id)
        if (defaultPlaylistPrefs.getBoolean("deleted", false)) return null
        return playlistDao.getByName(DEFAULT_PLAYLIST_NAME)?.also {
            defaultPlaylistPrefs.edit().putLong("id", it.id).apply()
        }
    }

    /**
     * 新入库 / 新加入歌单的歌曲 → 实时播放队列的追加请求（0.9.121）。
     * 修"导入一首新歌后直接进播放页，队列里没有它，必须去歌单里点一下才行"：
     * 播放队列是装载时的快照，之后导入的歌不会自己进去。仓库在入库/入单时发这里，
     * PocketTuneApp 收集后调 MusicPlayer.appendToQueue（去重追加到当前队列末尾）。
     */
    private val _liveQueueAppends = MutableSharedFlow<List<Long>>(
        extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val liveQueueAppends: SharedFlow<List<Long>> = _liveQueueAppends.asSharedFlow()

    /**
     * 歌曲被彻底删除 → 实时播放队列同步剔除（0.9.123）。
     *
     * 修"在歌单里删掉音乐，回首页点播放还能响、封面还在"：
     * 播放队列是装载时的 MediaItem 快照，删库不会触达它；更糟的是 ExoPlayer 已经持有
     * 音频文件句柄，文件删了仍能继续播。删除全部走仓库这一条事件，任何入口（歌单详情、
     * 播放页、后续新增的批量删除）都能自动同步，不用每个 UI 调用点各自记得。
     */
    private val _liveQueueRemovals = MutableSharedFlow<Long>(
        extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val liveQueueRemovals: SharedFlow<Long> = _liveQueueRemovals.asSharedFlow()

    // ---------- 观察（UI 自动刷新） ----------

    /**
     * 歌单列表的最近一次快照。
     *
     * 用户 2026-10-23：冷启动第一帧看得到「我的歌单」那一块是空的，等 Room 第一份数据
     * 回来才补上。闪屏有 1.4 秒，这段时间 Application 里已经在预取（见 PocketTuneApp），
     * 所以首帧可以直接拿这份快照当初始值，不用等。
     */
    private val playlistsSnapshot =
        java.util.concurrent.atomic.AtomicReference<List<PlaylistWithCount>?>(null)

    /** 首帧可用的歌单快照；还没预取到时为 null。 */
    fun cachedPlaylists(): List<PlaylistWithCount>? = playlistsSnapshot.get()

    fun observeRecentlyAdded(limit: Int = 10): Flow<List<Song>> = songDao.observeRecentlyAdded(limit)
    fun observeRecentlyPlayed(limit: Int = 10): Flow<List<Song>> = songDao.observeRecentlyPlayed(limit)
    fun observeAllSongs(): Flow<List<Song>> = songDao.observeAllByCreated()
    fun observeFavorites(): Flow<List<Song>> = songDao.observeFavorites()
    fun observeAllPlaylists(): Flow<List<PlaylistWithCount>> =
        playlistDao.observeAllWithCount().onEach { playlistsSnapshot.set(it) }
    fun observePlaylist(id: Long): Flow<Playlist?> = playlistDao.observeById(id)
    fun observePlaylistSongs(id: Long): Flow<List<Song>> = psDao.observeSongs(id)
    fun observeAllPlaylistSongs(): Flow<List<PlaylistSong>> = psDao.observeAllLinks()
    fun observeSong(id: Long): Flow<Song?> = songDao.observeById(id)

    fun observeSongByTitleArtist(title: String, artist: String): Flow<Song?> {
        val cleanTitle = title.trim()
        val cleanArtist = artist.trim()
        return if (cleanArtist.isBlank()) songDao.observeByTitle(cleanTitle)
        else songDao.observeExact(cleanTitle, cleanArtist)
    }

    fun observeIsFavoriteSong(id: Long): Flow<Boolean?> =
        combine(songDao.observeById(id), psDao.observeInFavoritePlaylists(id)) { song, inPlaylist ->
            song?.let { it.favorite || inPlaylist }
        }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeIsFavoriteByTitleArtist(title: String, artist: String): Flow<Boolean?> =
        observeSongByTitleArtist(title, artist).flatMapLatest { song ->
            if (song == null) flowOf(null) else observeIsFavoriteSong(song.id)
        }

    suspend fun isSongFavorited(song: Song): Boolean = withContext(Dispatchers.IO) {
        song.favorite || psDao.isInFavoritePlaylists(song.id)
    }

    /** 当前歌曲所属的歌单名（默认歌单「全部音乐」恒排最后，用户歌单优先），用于播放器顶栏标题。 */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observePlaylistNameOfSong(songId: Long): Flow<String?> =
        psDao.observePlaylistIdOfSong(songId, DEFAULT_PLAYLIST_NAME).flatMapLatest { pid ->
            if (pid == null) flowOf(null) else playlistDao.observeById(pid).map { it?.name }
        }

    /** 当前歌曲所属的歌单 id（播放页顶栏三角按钮切歌单用，排序规则同 [observePlaylistNameOfSong]）。 */
    fun observePlaylistIdOfSong(songId: Long): Flow<Long?> =
        psDao.observePlaylistIdOfSong(songId, DEFAULT_PLAYLIST_NAME)

    // ---------- 查询 ----------

    suspend fun getSong(id: Long): Song? = songDao.getById(id)
    suspend fun findSongByTitleArtist(title: String, artist: String): Song? =
        songDao.findExact(title, artist)

    /** Looser match for media-session metadata, whose artist string often differs. */
    suspend fun findSongByTitle(title: String, artist: String): Song? =
        songDao.findLooseTitle(title, artist)
    suspend fun getSongs(ids: List<Long>): List<Song> = songDao.getByIds(ids)
    suspend fun getPlaylist(id: Long): Playlist? = playlistDao.getById(id)
    suspend fun getPlaylistSongs(id: Long): List<Song> = psDao.getSongs(id)
    suspend fun songCount(): Int = songDao.count()

    // ---------- 歌单 ----------

    suspend fun createPlaylist(name: String): Long = createPlaylistWithCover(name, null)

    suspend fun createPlaylistWithCover(name: String, coverUri: Uri?): Long = withContext(Dispatchers.IO) {
        val validName = validatedPlaylistName(name)
        val cover = coverUri?.let { requireNotNull(compressImageToPrivate(it)) { "无法读取这张图片，请重新选择" } }
        try {
            // 排到手动排序的末尾（max+1）：没拖过序的列表全部 sortOrder=0、按 createdAt 回落，
            // 拖过序的列表新歌单跟在最后（2026-10-05 加入手动排序）。
            val sortOrder = (playlistDao.maxSortOrder() ?: -1) + 1
            playlistDao.insert(Playlist(name = validName, coverPath = cover, sortOrder = sortOrder))
        } catch (e: Exception) {
            fileStore.deleteQuiet(cover)
            throw e
        }
    }

    /**
     * 默认歌单「全部音乐」（用户 2026-10-05 要求）：App 启动时没有同名歌单就自动创建。
     * - **排最上面**（sortOrder = 当前最小值 − 1）
     * - **全库镜像**：创建时把库里已有歌曲全部装进来；之后每首新导入的歌也会自动进它
     *   （见 [addToDefaultPlaylist]），删歌由外键级联自动退出。
     * - 名字不支持修改（编辑弹窗按名字识别锁定），封面支持修改；可长按拖动调位置。
     * 若用户删掉了它，下次启动会再建回来（并把全库歌曲重新装进去）。
     */
    suspend fun ensureDefaultPlaylist() = withContext(Dispatchers.IO) {
        if (!defaultPlaylistPrefs.getBoolean("deleted", false)) ensureDefaultPlaylistInternal()
    }

    /**
     * 不带上下文切换的内部版本 —— 供已经在 Room 事务里的调用方（addToDefaultPlaylist、
     * registerImportedSong）复用。切 Dispatchers.IO 会丢掉事务上下文，所以这里必须朴素。
     */
    private suspend fun ensureDefaultPlaylistInternal() {
        val existing = findDefaultPlaylist()
        val id = if (existing == null) {
            val sortOrder = (playlistDao.minSortOrder() ?: 0) - 1
            val newId = playlistDao.insert(Playlist(name = DEFAULT_PLAYLIST_NAME, coverPath = null, sortOrder = sortOrder))
            defaultPlaylistPrefs.edit().putLong("id", newId).putBoolean("deleted", false).apply()
            newId
        } else {
            existing.id
        }
        val currentSongIds = psDao.getSongs(id).map { it.id }.toSet()
        var position = psDao.nextPosition(id)
        songDao.getAll().forEach { song ->
            if (song.id !in currentSongIds) {
                psDao.insert(PlaylistSong(id, song.id, position++))
            }
        }
    }

    /**
     * 新歌自动进「全部音乐」（默认歌单 = 全库镜像）。
     *
     * 旧实现在默认歌单缺失时静默 `?.let` 跳过：用户删过一次「全部音乐」后，之后导入的歌
     * 就永远不进镜像，必须重启等 ensureDefaultPlaylist 补建才回来。现在缺失时当场补建，
     * 保证"任何入口加进来的歌都在全部音乐里"。
     */
    private suspend fun addToDefaultPlaylist(songId: Long) {
        ensureDefaultPlaylistInternal()
        findDefaultPlaylist()?.let { default ->
            psDao.insert(PlaylistSong(default.id, songId, psDao.nextPosition(default.id)))
        }
    }

    /** 长按拖动排序（选歌单弹窗）：把完整列表按新顺序写回 sortOrder。 */
    suspend fun reorderPlaylists(ordered: List<Playlist>) = withContext(Dispatchers.IO) {
        playlistDao.updateAll(ordered.mapIndexed { index, playlist -> playlist.copy(sortOrder = index) })
    }

    suspend fun updatePlaylistDetails(playlist: Playlist, name: String, coverUri: Uri?): Playlist = withContext(Dispatchers.IO) {
        val validName = validatedPlaylistName(name)
        val current = requireNotNull(playlistDao.getById(playlist.id)) { "歌单已不存在" }
        val cover = coverUri?.let { requireNotNull(compressImageToPrivate(it)) { "无法读取这张图片，请重新选择" } }
        try {
            val updated = current.copy(name = validName, coverPath = cover ?: current.coverPath)
            playlistDao.update(updated)
            if (cover != null) fileStore.deleteQuiet(current.coverPath)
            updated
        } catch (e: Exception) {
            fileStore.deleteQuiet(cover)
            throw e
        }
    }

    suspend fun renamePlaylist(playlist: Playlist, name: String) {
        findDefaultPlaylist() // Migrate the identity before its original name changes.
        val current = requireNotNull(playlistDao.getById(playlist.id)) { "歌单已不存在" }
        playlistDao.update(current.copy(name = validatedPlaylistName(name)))
    }

    suspend fun setPlaylistCover(playlist: Playlist, coverPath: String?) =
        playlistDao.update(playlist.copy(coverPath = coverPath))

    suspend fun clearPlaylistCover(playlist: Playlist) = withContext(Dispatchers.IO) {
        val current = playlistDao.getById(playlist.id) ?: return@withContext
        val oldCover = current.coverPath ?: return@withContext
        playlistDao.update(current.copy(coverPath = null))
        fileStore.deleteQuiet(oldCover)
    }

    suspend fun deletePlaylist(playlist: Playlist): Boolean {
        val isDefault = findDefaultPlaylist()?.id == playlist.id
        playlistDao.delete(playlist)
        if (isDefault) defaultPlaylistPrefs.edit().remove("id").putBoolean("deleted", true).apply()
        fileStore.deleteQuiet(playlist.coverPath)
        return true
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) = addSongsToPlaylist(playlistId, listOf(songId))

    suspend fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>) = db.withTransaction {
        requireNotNull(playlistDao.getById(playlistId)) { "歌单已不存在" }
        val ids = songIds.distinct()
        require(songDao.getByIds(ids).size == ids.size) { "部分歌曲已被删除，请刷新后重试" }
        var position = psDao.nextPosition(playlistId)
        ids.forEach { psDao.insert(PlaylistSong(playlistId, it, position++)) }
        // 「全部音乐」= 全库镜像：从任何入口（播放页/歌曲菜单/批量选择）加进歌单的歌，
        // 都必须同时出现在这里。旧实现只依赖"歌本来就在库里"，一旦默认歌单曾被删除，
        // 这里就永久缺歌（用户 2026-10-21 反馈）。
        ids.forEach { addToDefaultPlaylist(it) }
        _liveQueueAppends.tryEmit(ids)
    }

    /** Add one library song to multiple playlists in one transaction; the library mirror is inserted once. */
    suspend fun addSongToPlaylists(playlistIds: List<Long>, songId: Long) = db.withTransaction {
        require(songId > 0) { "这首云端歌曲尚未保存到本地音乐库，暂时无法加入本地歌单" }
        requireNotNull(songDao.getById(songId)) { "歌曲已被删除，请刷新后重试" }
        val targetIds = playlistIds.distinct()
        targetIds.forEach { requireNotNull(playlistDao.getById(it)) { "歌单已不存在，请刷新后重试" } }
        // This ensures the default exists and inserts every missing library song exactly once.
        ensureDefaultPlaylistInternal()
        val defaultId = requireNotNull(findDefaultPlaylist()).id
        targetIds.filter { it != defaultId }.forEach { id ->
            psDao.insert(PlaylistSong(id, songId, psDao.nextPosition(id)))
        }
        _liveQueueAppends.tryEmit(listOf(songId))
    }

    internal suspend fun addSearchSongToPlaylists(
        playlistIds: List<Long>, remote: com.pocket.tune.auth.RemoteSong, stream: String
    ): Long = db.withTransaction {
        val saved = SavedRemoteSongStore.savedId(context, remote)?.let { songDao.getById(it) }
        val songId = if (saved != null) {
            songDao.update(saved.copy(audioPath = stream, updatedAt = System.currentTimeMillis()))
            saved.id
        } else {
            songDao.insert(Song(
                title = remote.title, artist = remote.artist, artworkPath = remote.coverUrl,
                audioPath = stream, durationMs = remote.durationMs, note = remote.album
            ))
        }
        addSongToPlaylists(playlistIds, songId)
        SavedRemoteSongStore.save(context, songId, remote)
        songId
    }

    private fun validatedPlaylistName(name: String): String {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "请填写歌单名称" }
        require(trimmed.length <= 40) { "歌单名称最多 40 字" }
        return trimmed
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) =
        psDao.delete(playlistId, songId)

    suspend fun reorderPlaylist(playlistId: Long, songIds: List<Long>) =
        psDao.reorder(playlistId, songIds)

    // ---------- 歌曲 ----------

    suspend fun setFavorite(song: Song, favorite: Boolean) =
        songDao.update(song.copy(favorite = favorite, updatedAt = System.currentTimeMillis()))

    /**
     * Ensures a Room library row exists for a currently playing local or cloud track so
     * favorites and playlist additions persist reliably and stay playable.
     */
    suspend fun ensureSongInLibrary(
        title: String,
        artist: String,
        artworkPath: String?,
        audioPath: String,
        durationMs: Long,
        note: String = "",
        preferredId: Long? = null
    ): Song = withContext(Dispatchers.IO) {
        preferredId?.takeIf { it > 0L }?.let { songDao.getById(it) }?.let { return@withContext it }
        val cleanTitle = title.trim().ifBlank { "未命名歌曲" }
        val cleanArtist = artist.trim()
        val existing = findSongByTitleArtist(cleanTitle, cleanArtist)
            ?: if (cleanArtist.isBlank()) findSongByTitle(cleanTitle, cleanArtist) else null
        if (existing != null) {
            val betterAudio = audioPath.takeIf { it.isNotBlank() && existing.audioPath.startsWith("cloud://") }
            val betterArt = artworkPath?.takeIf { it.isNotBlank() && existing.artworkPath.isNullOrBlank() }
            val betterNote = note.takeIf { it.isNotBlank() && existing.note.isBlank() }
            if (betterAudio != null || betterArt != null || betterNote != null) {
                val refreshed = existing.copy(
                    audioPath = betterAudio ?: existing.audioPath,
                    artworkPath = betterArt ?: existing.artworkPath,
                    note = betterNote ?: existing.note,
                    updatedAt = System.currentTimeMillis()
                )
                songDao.update(refreshed)
                return@withContext refreshed
            }
            return@withContext existing
        }
        val now = System.currentTimeMillis()
        val candidate = Song(
            title = cleanTitle,
            artist = cleanArtist,
            artworkPath = artworkPath?.takeIf { it.isNotBlank() },
            audioPath = audioPath,
            durationMs = durationMs.coerceAtLeast(0L),
            note = note,
            createdAt = now,
            updatedAt = now
        )
        val id = songDao.insert(candidate)
        candidate.copy(id = id)
    }

    /**
     * Toggles [Song.favorite] and syncs membership with any local "我喜欢" / "我喜欢的音乐"
     * playlists and cloud favorite playlists (creating a local "我喜欢" playlist if none exist).
     */
    suspend fun setFavoriteWithPlaylists(
        song: Song,
        favorite: Boolean,
        targetCloudFavoriteKeys: List<String>,
        allCloudFavoriteKeys: List<String> = targetCloudFavoriteKeys
    ) = withContext(Dispatchers.IO) {
        val localFavIds = db.withTransaction {
            val now = System.currentTimeMillis()
            songDao.update(song.copy(favorite = favorite, updatedAt = now))
            val favPlaylists = playlistDao.getAll().filter { isFavoritePlaylistName(it.name) }
            if (favorite) {
                addToDefaultPlaylist(song.id)
                if (favPlaylists.isEmpty() && targetCloudFavoriteKeys.isEmpty()) {
                    val sortOrder = (playlistDao.maxSortOrder() ?: -1) + 1
                    val newId = playlistDao.insert(Playlist(name = FAVORITES_PLAYLIST_NAME, coverPath = null, sortOrder = sortOrder))
                    psDao.insert(PlaylistSong(newId, song.id, 0))
                    listOf(newId)
                } else {
                    favPlaylists.forEach { pl ->
                        psDao.insert(PlaylistSong(pl.id, song.id, psDao.nextPosition(pl.id)))
                    }
                    favPlaylists.map { it.id }
                }
            } else {
                favPlaylists.forEach { pl ->
                    psDao.delete(pl.id, song.id)
                }
                emptyList()
            }
        }
        val cloudKeys = if (favorite) targetCloudFavoriteKeys else allCloudFavoriteKeys
        if (cloudKeys.isNotEmpty()) {
            val prefs = context.getSharedPreferences("cloud_playlist_local_songs", Context.MODE_PRIVATE)
            val edit = prefs.edit()
            val idStr = song.id.toString()
            cloudKeys.distinct().forEach { key ->
                val current = prefs.getStringSet(key, emptySet()).orEmpty()
                val updated = if (favorite) current + idStr else current - idStr
                edit.putStringSet(key, updated)
            }
            edit.apply()
        }
        if (favorite && localFavIds.isNotEmpty()) {
            _liveQueueAppends.tryEmit(listOf(song.id))
        }
    }

    private fun isFavoritePlaylistName(name: String): Boolean {
        val trimmed = name.trim()
        return trimmed != DEFAULT_PLAYLIST_NAME &&
            (trimmed == FAVORITES_PLAYLIST_NAME ||
                trimmed == "我喜欢的音乐" ||
                trimmed.endsWith("我喜欢的音乐") ||
                trimmed.endsWith(FAVORITES_PLAYLIST_NAME))
    }

    suspend fun updateSong(song: Song) =
        songDao.update(song.copy(updatedAt = System.currentTimeMillis()))

    /**
     * 彻底删除歌曲：数据库记录 + 私有音频/封面文件一并清理，歌单关联由外键级联删除，
     * 同时发 [liveQueueRemovals] 把这首歌从实时播放队列里剔除 —— 否则"删了还能响"。
     */
    suspend fun deleteSong(song: Song) {
        songDao.delete(song)
        fileStore.deleteQuiet(song.audioPath)
        fileStore.deleteQuiet(song.artworkPath)
        _liveQueueRemovals.tryEmit(song.id)
    }

    suspend fun markPlayed(id: Long) = songDao.markPlayed(id, System.currentTimeMillis())

    // ---------- 导入 ----------

    data class AudioMeta(
        val title: String?,
        val artist: String?,
        val durationMs: Long,
        val artworkPath: String? = null
    )

    data class ImportResult(val ids: List<Long>, val ok: Int, val failed: Int)

    suspend fun importAudioUris(uris: List<Uri>): ImportResult = withContext(Dispatchers.IO) {
        val ids = mutableListOf<Long>()
        var failed = 0
        for (uri in uris) {
            runCatching {
                val displayName = fileStore.queryDisplayName(uri) ?: "audio_${System.currentTimeMillis()}"
                val target = fileStore.newAudioFile(displayName)
                fileStore.copyStream(uri, target)
                val meta = readAudioMeta(target.absolutePath)
                val id = songDao.insert(
                    Song(
                        title = meta.title ?: displayName.substringBeforeLast('.'),
                        artist = meta.artist ?: "",
                        audioPath = target.absolutePath,
                        durationMs = meta.durationMs,
                        artworkPath = meta.artworkPath
                    )
                )
                addToDefaultPlaylist(id)
                ids.add(id)
                _liveQueueAppends.tryEmit(listOf(id))
            }.onFailure { failed++ }
        }
        ImportResult(ids, ids.size, failed)
    }

    /** 从相册/文件选择封面：压缩到合理尺寸后存入私有目录，不再依赖原路径。 */
    suspend fun changeArtwork(song: Song, imageUri: Uri): Song? = withContext(Dispatchers.IO) {
        runCatching {
            val newPath = compressImageToPrivate(imageUri) ?: return@runCatching null
            if (song.artworkPath != newPath) fileStore.deleteQuiet(song.artworkPath)
            val updated = song.copy(artworkPath = newPath, updatedAt = System.currentTimeMillis())
            songDao.update(updated)
            updated
        }.getOrNull()
    }

    /** Save a cover for a locally customized cloud playlist without changing the remote account. */
    suspend fun saveCloudPlaylistCover(imageUri: Uri): String =
        requireNotNull(compressImageToPrivate(imageUri)) { "无法读取这张图片，请重新选择" }

    /** 把任意 Uri 图片压缩成 ≤1024px 的 JPEG 存进私有目录，返回路径。 */
    private suspend fun compressImageToPrivate(imageUri: Uri): String? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(imageUri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1024) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = resolver.openInputStream(imageUri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return@withContext null
        val out = fileStore.newArtFile()
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bitmap.recycle()
        out.absolutePath
    }

    /** 链接导入完成后的落库：文件已在私有目录，直接注册（封面文件可选）。 */
    /**
     * 解析下载完成后**只入库**：写一条 Song 记录（音频/封面文件已经在库里）。
     *
     * 用户 2026-10-21 明确要求：解析完不要把它加到任何地方 —— 既不能进「全部音乐」，
     * 也不能进播放队列（否则首页封面条立刻能看到它、还能点开播放）。
     * 只有用户在"选择歌单"里确认之后，才通过 [addSongsToPlaylist] 正式归入歌单并进队列；
     * 没选就取消的，由调用方 [deleteSongById] 连文件一起清掉。
     */
    suspend fun registerImportedSong(
        file: java.io.File,
        title: String,
        author: String?,
        artworkFile: java.io.File?,
        durationMs: Long
    ): Long = withContext(Dispatchers.IO) {
        require(file.isFile && file.length() > 0 && durationMs > 0) { "音频无效，未保存到音乐库" }
        songDao.insert(
            Song(
                title = title.trim().ifBlank { "未命名音频" },
                artist = author ?: "",
                artworkPath = artworkFile?.absolutePath,
                audioPath = file.absolutePath,
                durationMs = durationMs
            )
        )
    }

    /** 按 id 彻底删除（取消导入时的回滚）：数据库记录 + 音频/封面文件 + 播放队列。 */
    suspend fun deleteSongById(songId: Long) {
        val song = songDao.getById(songId) ?: return
        deleteSong(song)
    }

    /**
     * 导入相册视频到私有目录，提取封面、时长与视频显示宽高比并注册歌曲记录；
     * 不改动 LinkImporter 状态，完成后由首页直接进入歌单多选晃动模式。
     */
    suspend fun importLocalVideo(uri: Uri): Long = withContext(Dispatchers.IO) {
        var pendingFile: java.io.File? = null
        var pendingArt: java.io.File? = null
        try {
            val displayName = fileStore.queryDisplayName(uri)
            val mime = context.contentResolver.getType(uri)
            val mimeExt = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
                ?.takeIf { it.isNotBlank() }
            val nameExt = displayName?.substringAfterLast('.', "")
                ?.lowercase()
                ?.takeIf { it.isNotBlank() && it.length <= 5 }
            val ext = mimeExt ?: nameExt ?: "mp4"
            val rawTitle = displayName?.substringBeforeLast('.')?.trim()?.takeIf { it.isNotBlank() }
            val safeBase = rawTitle?.replace(Regex("[^a-zA-Z0-9._-]"), "_")?.trim('_')
                ?.ifBlank { "gallery_video" }?.take(24) ?: "gallery_video"
            val target = fileStore.newAudioFile("$safeBase.$ext")
            pendingFile = target
            fileStore.copyStream(uri, target)

            val retriever = MediaMetadataRetriever()
            var durationMs = 0L
            var metaTitle: String? = null
            var metaArtist: String? = null
            var aspect: Float? = null
            try {
                retriever.setDataSource(target.absolutePath)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.trim()?.takeIf { it.isNotBlank() }
                metaArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.trim()?.takeIf { it.isNotBlank() }
                    ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                        ?.trim()?.takeIf { it.isNotBlank() }
                val vw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                val vh = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                if (vw != null && vh != null && vw > 0 && vh > 0) {
                    val (dw, dh) = if (rot == 90 || rot == 270) vh to vw else vw to vh
                    if (dw > 0 && dh > 0) aspect = dw.toFloat() / dh.toFloat()
                }
            } finally {
                runCatching { retriever.release() }
            }

            if (durationMs <= 0L) {
                throw IllegalStateException("所选视频无法识别，请换一个")
            }
            val artworkFile = extractVideoCover(target.absolutePath)?.let { java.io.File(it) }
            pendingArt = artworkFile
            val finalTitle = metaTitle ?: rawTitle ?: "相册视频"
            val newSongId = registerImportedSong(
                file = target,
                title = finalTitle,
                author = metaArtist,
                artworkFile = artworkFile,
                durationMs = durationMs
            )
            pendingFile = null
            pendingArt = null
            if (aspect != null) {
                com.pocket.tune.extract.VideoAspectStore.save(context, newSongId, aspect)
            }
            newSongId
        } catch (e: Exception) {
            pendingFile?.delete()
            pendingArt?.delete()
            throw e
        }
    }

    /**
     * 从视频容器里提取**创作者嵌入的默认封面**（不是视频第一帧；抖音/快手等平台的
     * MP4 里通常带封面元数据）。返回保存后的封面路径；没有嵌入封面时返回 null。
     */
    suspend fun extractVideoCover(videoPath: String): String? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoPath)
            val artwork = retriever.embeddedPicture
            if (artwork != null && artwork.isNotEmpty()) {
                val out = fileStore.newArtFile()
                out.outputStream().use { it.write(artwork) }
                out.absolutePath
            } else {
                // 如果没有 embeddedPicture 元数据标签，提取视频第 1 帧/关键帧作为封面兜底
                val frame = retriever.getFrameAtTime(500000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime()
                if (frame != null) {
                    val out = fileStore.newArtFile()
                    out.outputStream().use { fos ->
                        frame.compress(Bitmap.CompressFormat.JPEG, 90, fos)
                    }
                    frame.recycle()
                    out.absolutePath
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** 默认歌单「全部音乐」的 id（不存在则先补建）。链接导入的落点歌单。 */
    suspend fun defaultPlaylistId(): Long = withContext(Dispatchers.IO) {
        ensureDefaultPlaylistInternal()
        requireNotNull(findDefaultPlaylist()) { "默认歌单创建失败" }.id
    }

    private fun readAudioMeta(path: String): AudioMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            val embedded = retriever.embeddedPicture
            val artPath = if (embedded != null && embedded.isNotEmpty()) {
                runCatching {
                    val artFile = fileStore.newArtFile()
                    artFile.outputStream().use { it.write(embedded) }
                    artFile.absolutePath
                }.getOrNull()
            } else null

            AudioMeta(
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST),
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L,
                artworkPath = artPath
            )
        } catch (e: Exception) {
            AudioMeta(null, null, 0L, null)
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * 自动补齐封面：对于已导入但 artworkPath 为空的历史歌曲，尝试从音频内嵌标签中提取封面并更新数据库
     */
    suspend fun healMissingArtworks() = withContext(Dispatchers.IO) {
        runCatching {
            val allSongs = songDao.getAll()
            val missing = allSongs.filter { it.artworkPath.isNullOrBlank() }
            if (missing.isEmpty()) return@runCatching
            val retriever = MediaMetadataRetriever()
            try {
                for (song in missing) {
                    ensureActive() // Returning to the foreground cancels low-priority metadata repair.
                    val file = java.io.File(song.audioPath)
                    if (!file.exists()) continue
                    runCatching {
                        retriever.setDataSource(file.absolutePath)
                        val embedded = retriever.embeddedPicture
                        ensureActive()
                        if (embedded != null && embedded.isNotEmpty()) {
                            val artFile = fileStore.newArtFile()
                            artFile.outputStream().use { it.write(embedded) }
                            songDao.update(
                                song.copy(
                                    artworkPath = artFile.absolutePath,
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                        }
                    }
                }
            } finally {
                runCatching { retriever.release() }
            }
        }
    }

    // ---------- 退出登录：只保留「下载到手」的歌（用户 2026-12-03） ----------

    /**
     * 退出登录时，把某个云端歌单里**下载到本机**的歌（粘贴链接下载的抖音/快手等）转存成本地歌单。
     * 云端串流歌一律不带走；一首可保留的歌都没有就不建歌单，返回 null。
     * [onCreated] 在同一事务里、Room 通知 UI 之前执行（先把首页排序键改好，新卡不跳位）。
     */
    suspend fun keepDownloadedSongsAsPlaylist(
        name: String,
        coverPath: String?,
        songIds: List<Long>,
        onCreated: (Long) -> Unit = {}
    ): Long? = withContext(Dispatchers.IO) {
        db.withTransaction {
            val order = songIds.distinct()
            if (order.isEmpty()) return@withTransaction null
            val byId = songDao.getByIds(order).associateBy { it.id }
            val kept = order.mapNotNull { byId[it] }
                .filter { isDownloadedAudio(it.audioPath) }
                .sortedWith(compareByDescending<Song> { it.createdAt }.thenByDescending { it.id })
            if (kept.isEmpty()) return@withTransaction null
            val sortOrder = (playlistDao.maxSortOrder() ?: -1) + 1
            val newId = playlistDao.insert(
                Playlist(
                    name = name.trim().take(40).ifBlank { "已保存的歌单" },
                    coverPath = coverPath,
                    sortOrder = sortOrder
                )
            )
            kept.forEachIndexed { index, song -> psDao.insert(PlaylistSong(newId, song.id, index)) }
            onCreated(newId)
            newId
        }
    }

    /**
     * 退出登录时删掉该账号「串流入库」的云端歌（不是本机文件的那些），本地下载的歌一首不动；
     * 没有本机下载歌曲的歌单一并移除，「全部音乐」永远保留。
     */
    suspend fun purgeStreamedSongs(
        removeEmptyPlaylists: Boolean = false,
        match: (Song) -> Boolean
    ) = withContext(Dispatchers.IO) {
        val targets = songDao.getAll().filter { !isDownloadedAudio(it.audioPath) && match(it) }
        if (targets.isEmpty() && !removeEmptyPlaylists) return@withContext
        val defaultId = findDefaultPlaylist()?.id
        val candidates = playlistDao.getAll().filter { it.id != defaultId }
        val beforeCounts = candidates.associate { it.id to psDao.getSongs(it.id).size }
        targets.forEach { runCatching { deleteSong(it) } }
        candidates.forEach { playlist ->
            val before = beforeCounts[playlist.id] ?: 0
            val remainingSongs = psDao.getSongs(playlist.id)
            val shouldDelete = if (removeEmptyPlaylists) {
                remainingSongs.none { isDownloadedAudio(it.audioPath) }
            } else {
                before > 0 && remainingSongs.isEmpty()
            }
            if (shouldDelete) {
                runCatching { deletePlaylist(playlist) }
            }
        }
    }

    /** 重新登录后把「退出时转存的本地歌单」并回云端歌单：只删歌单行，封面文件交还调用方。 */
    suspend fun dissolvePlaylistKeepingCover(playlistId: Long): List<Song>? = withContext(Dispatchers.IO) {
        val playlist = playlistDao.getById(playlistId) ?: return@withContext null
        val songs = psDao.getSongs(playlistId)
        playlistDao.delete(playlist)
        songs
    }

    /** 本机音频（下载/导入落盘的文件）；http/https/cloud:// 都算云端串流。 */
    fun isDownloadedAudio(path: String): Boolean {
        val p = path.trim()
        return p.isNotEmpty() && !p.startsWith("http://", true) &&
            !p.startsWith("https://", true) && !p.startsWith("cloud://", true)
    }

    companion object {
        /** 默认歌单名（启动时自动创建；此名字的歌单不允许改名为其它，见编辑弹窗的锁定逻辑）。 */
        const val DEFAULT_PLAYLIST_NAME = "全部音乐"
        const val FAVORITES_PLAYLIST_NAME = "我喜欢"
    }
}
