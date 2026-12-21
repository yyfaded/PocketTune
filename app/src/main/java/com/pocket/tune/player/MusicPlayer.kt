package com.pocket.tune.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.TextureView
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.RemoteSongRegistry
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.VideoSize
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.pocket.tune.data.db.Song
import com.pocket.tune.data.repo.QueueStore
import com.pocket.tune.data.repo.SettingsStore
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

internal const val QUEUE_PLAYLIST_ID_KEY = "com.pocket.tune.queue_playlist_id"

/** 队列里一行的展示数据（封面墙 + 视频版播放列表共用）。 */
data class QueueCover(
    val songId: Long,
    val title: String,
    val artworkPath: String?,
    val artist: String = "",
    val durationMs: Long = 0L
)

data class PlayerState(
    val hasQueue: Boolean = false,
    val queuePlaylistId: Long? = null,
    val songId: Long? = null,
    val title: String = "",
    val artist: String = "",
    val artworkPath: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val mode: PlayMode = PlayMode.SEQUENTIAL,
    val modeRequestId: Long = 0L,
    val error: String? = null,
    val queueCovers: List<QueueCover> = emptyList(),
    internal val isActuallyPlaying: Boolean = false,
    internal val isPlaybackSessionConnected: Boolean = false
)

/**
 * 「UI 摘要」——只含底栏和首页卡片真正用到的字段，**去掉了 [PlayerState.positionMs]**。
 *
 * 为什么要单开一个：播放时 `positionJob` 每 300ms 就 `_state.update { copy(positionMs = …) }`，
 * 于是整棵 [PlayerState] 每 300ms 换一个新对象。凡是 `collectAsStateWithLifecycle()` 订阅了
 * 整个 state 的地方（底栏 AppRoot、首页 HomeScreen 的 LazyColumn）都会被**整体重组**一遍 ——
 * 和切页动画叠在一起，就是用户反馈的"点一下发涩/卡"。
 *
 * 这里把"纯进度"的变化过滤掉：只有换歌、播放/暂停、模式变化这类真事件才会通知 UI。
 * 需要进度的地方（播放页进度条）继续直接订阅 [PlayerState]。
 */
data class PlayerUiState(
    val hasQueue: Boolean = false,
    val queuePlaylistId: Long? = null,
    val songId: Long? = null,
    val title: String = "",
    val artist: String = "",
    val artworkPath: String? = null,
    val isPlaying: Boolean = false,
    val mode: PlayMode = PlayMode.SEQUENTIAL,
    val queueCovers: List<QueueCover> = emptyList()
)

/**
 * UI 与 MusicService 之间的唯一桥梁。
 * 页面观察 [state]，操作通过 MediaController 发送到服务，不在 UI 层持有播放器。
 */
class MusicPlayer(
    context: Context,
    private val scope: CoroutineScope,
    private val queueStore: QueueStore,
    private val settingsStore: SettingsStore
) {
    private val app = context.applicationContext as PocketTuneApp

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()
    private val modeRequestCounter = AtomicLong(0L)

    /**
     * 用户 2026-10-24：从「发现」的专区里点歌播放时，播放页顶栏一直显示「全部音乐」——
     * 因为云端队列不落库，[PlayerState.queuePlaylistId] 是 null，界面就退化到默认歌单名。
     * 这里记住一个「这批歌是谁带来的」的临时标题，播放页优先用它。
     */
    private val _queueTitle = MutableStateFlow<String?>(null)
    val queueTitle: StateFlow<String?> = _queueTitle.asStateFlow()

    fun setQueueTitle(title: String?) {
        _queueTitle.value = title?.takeIf { it.isNotBlank() }
    }

    val coverRotation = CoverRotationState()

    /**
     * 「不需要进度」的界面用的轻量订阅源（底栏圆盘、首页正在播放卡）。
     * 见 [PlayerUiState] 的注释：过滤掉每 300ms 的 positionMs 抖动。
     *
     * ⚠️ 2026-10-06：改为**常热 StateFlow**（Eagerly + 同步派生的初始值）——
     * 旧版是冷 Flow，订阅方 collectAsStateWithLifecycle 只能拿「空 PlayerUiState」当
     * 初始值：从播放页返回首页的第一两帧是空状态，卡片光晕先闪主题色、
     * 再用 700ms 动画回封面色（用户反馈"退回首页光晕闪一下紫色"）。
     * 现在任何时刻订阅都**立刻拿到当前真值**，不存在"空状态首帧"。
     */
    val uiState: StateFlow<PlayerUiState> = _state
        .map { it.toUiState() }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, _state.value.toUiState())

    private fun PlayerState.toUiState() = PlayerUiState(
        hasQueue = hasQueue,
        queuePlaylistId = queuePlaylistId,
        songId = songId,
        title = title,
        artist = artist,
        artworkPath = artworkPath,
        isPlaying = isPlaying,
        mode = mode,
        queueCovers = queueCovers
    )

    @Volatile
    private var controller: MediaController? = null

    /** Resolved audio URI/path of the currently loaded MediaItem (thread-safe snapshot). */
    @Volatile
    var currentAudioPath: String? = null
        private set

    // ---- 视频输出（2026-10-22 竖屏视频播放器样式） ----
    // ExoPlayer 在 MediaSession 那一侧（同进程），画面要由 UI 把 TextureView 交过去。
    // MediaController.setVideoTextureView 会经 IMediaSession 转发给服务端的 ExoPlayer。
    private val _videoSize = MutableStateFlow<VideoSize?>(null)

    /**
     * 当前曲目的视频尺寸；null = 这首没有画面（纯音频）。
     * UI 用它判断"窗口里放视频还是放封面"，以及视频的宽高比。
     */
    val videoSize: StateFlow<VideoSize?> = _videoSize.asStateFlow()

    @Volatile
    private var videoOutput: TextureView? = null

    /**
     * 把视频版播放页的 TextureView 交给播放器；传 null 解除。
     *
     * ⚠️ 必须在主线程调用（MediaController 的所有方法都要求主线程，
     *    见本文件 onPlayerError 附近的注释），Compose 的 AndroidView / DisposableEffect 都在主线程。
     * ⚠️ 传同一个实例重复调用会被忽略，否则每次重组都重新 setVideoTextureView 会让画面闪一下。
     */
    fun attachVideoOutput(view: TextureView?) {
        if (view === videoOutput) return
        videoOutput = view
        val c = controller ?: return
        runCatching {
            if (view == null) c.clearVideoSurface() else c.setVideoTextureView(view)
        }
    }

    /** 当前是否真的能出画面（有视频轨）。 */
    fun hasVideo(): Boolean = (_videoSize.value?.width ?: 0) > 0

    data class SongSwitchFailure(val songId: Long, val seq: Long)

    private val _songSwitchFailure = MutableStateFlow<SongSwitchFailure?>(null)
    val songSwitchFailure: StateFlow<SongSwitchFailure?> = _songSwitchFailure.asStateFlow()

    fun notifySongSwitchFailed(songId: Long) {
        if (songId == 0L || songId == -1L) return
        _songSwitchFailure.update { prev ->
            SongSwitchFailure(songId, (prev?.seq ?: 0L) + 1L)
        }
    }

    var playbackRequestRevision: Long = 0
        private set

    /** Reserve a selection before its remote URL has finished resolving. */
    fun beginPlaybackRequest(): Long = ++playbackRequestRevision

    var onPlayPendingRemoteSong: ((Long, Boolean) -> Unit)? = null
    @Volatile private var externalQueueCovers: List<QueueCover>? = null

    fun canReuseMediaItem(songId: Long): Boolean {
        val c = controller ?: return false
        val targetId = songId.toString()
        for (i in 0 until c.mediaItemCount) {
            val item = c.getMediaItemAt(i)
            if (item.mediaId != targetId) continue
            if (songId >= 0L || RemoteSongRegistry.forTransientId(songId)?.platform != MusicPlatform.KUGOU) return true
            if (c.playerError != null && i == c.currentMediaItemIndex) return false
            val resolvedAt = item.mediaMetadata.extras?.getLong(REMOTE_RESOLVED_AT) ?: 0L
            return reusableKugouStream(resolvedAt, SystemClock.elapsedRealtime())
        }
        return false
    }

    // MediaController events often describe playback state without changing the queue.
    // Keep the same cover list until the timeline or its metadata actually changes.
    private var cachedQueueCovers: List<QueueCover> = emptyList()
    private var cachedMediaItemCount = -1
    private var queueCoversDirty = true
    private var builtQueueContentRevision = PlaybackOrderBus.queueContentRevision.value
    private var pendingQueueContentTimeline = false

    private var logoutFadeJob: Job? = null
    private var fadeInAfterLogout = false
    private var positionJob: Job? = null
    private var restored = false
    private data class PendingSeek(val songId: Long?, val positionMs: Long, val issuedAtMs: Long)
    @Volatile private var pendingSeek: PendingSeek? = null

    /** Keep optimistic seek feedback visible until the controller reports the seeked position. */
    private fun positionForUi(c: Player): Long {
        val actual = c.currentPosition.coerceAtLeast(0L)
        val pending = pendingSeek ?: return actual
        val currentSongId = c.currentMediaItem?.mediaId?.toLongOrNull()
        if (currentSongId != pending.songId) {
            pendingSeek = null
            return actual
        }
        val elapsed = SystemClock.elapsedRealtime() - pending.issuedAtMs
        if (abs(actual - pending.positionMs) <= 600L || elapsed >= 2_000L) {
            pendingSeek = null
            return actual
        }
        return pending.positionMs
    }

    // 会话连接失败（个别 ROM 权限限制、服务未注册等）绝不能在主线程组合期抛异常导致闪退
    private val future: ListenableFuture<MediaController>? = runCatching {
        MediaController.Builder(
            context,
            SessionToken(context, ComponentName(context, MusicService::class.java))
        ).setListener(object : MediaController.Listener {
            override fun onDisconnected(controller: MediaController) {
                if (this@MusicPlayer.controller === controller) {
                    _state.update { it.copy(isActuallyPlaying = false, isPlaybackSessionConnected = false) }
                }
            }
        }).buildAsync()
    }.getOrNull()

    init {
        scope.launch(Dispatchers.Main.immediate) {
            PlaybackOrderBus.queueContentRevision.collect { revision ->
                if (revision != builtQueueContentRevision) {
                    // The service revision and MediaController timeline can arrive in either
                    // order. Rebuild now if the controller is ready, then rebuild once more on
                    // the matching timeline event if it arrives later.
                    pendingQueueContentTimeline = true
                    queueCoversDirty = true
                    syncFromController()
                }
            }
        }
        future?.let { f ->
            f.addListener({
                runCatching { f.get() }.onSuccess { c ->
                    controller = c
                    // 视频版播放页可能在控制器连上之前就已经组合好了，这里补一次挂载。
                    videoOutput?.let { view -> runCatching { c.setVideoTextureView(view) } }
                    c.addListener(object : Player.Listener {
                        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                            if (pendingQueueContentTimeline ||
                                builtQueueContentRevision != PlaybackOrderBus.queueContentRevision.value ||
                                cachedMediaItemCount != c.mediaItemCount
                            ) {
                                queueCoversDirty = true
                                pendingQueueContentTimeline = false
                                syncFromController()
                            }
                        }

                        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                            val index = c.currentMediaItemIndex
                            val id = c.currentMediaItem?.mediaId?.toLongOrNull() ?: return
                            val cached = cachedQueueCovers.getOrNull(index)
                            val art = mediaMetadata.artworkUri?.let {
                                if (it.scheme == "file") it.path else it.toString()
                            }
                            if (cached == null || cached.songId != id ||
                                cached.title != mediaMetadata.title?.toString().orEmpty() ||
                                cached.artworkPath != art
                            ) {
                                queueCoversDirty = true
                            }
                        }

                        override fun onVideoSizeChanged(videoSize: VideoSize) {
                            // width/height 为 0 = 这首没有视频轨（VideoSize.UNKNOWN）。
                            // 千万不要把 0×0 往下发：窗口那边会用 0/0 算出 NaN 比例，
                            // Modifier.size(NaN.dp) 会直接抛异常闪退。
                            _videoSize.value =
                                if (videoSize.width > 0 && videoSize.height > 0) videoSize else null
                        }

                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            // 换歌先清空：上一首是视频、这一首是纯音频时，窗口要退回封面。
                            // （换了视频后新尺寸由随后的 onVideoSizeChanged 补上）
                            _videoSize.value = null
                        }

                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            if (isPlaying && fadeInAfterLogout) {
                                fadeInAfterLogout = false
                                val targetVolume = c.volume
                                c.volume = 0f
                                logoutFadeJob = scope.launch(Dispatchers.Main.immediate) {
                                    try {
                                        for (step in 1..20) {
                                            delay(25)
                                            c.volume = targetVolume * step / 20f
                                        }
                                    } finally {
                                        c.volume = targetVolume
                                    }
                                }
                            }
                        }

                        override fun onEvents(player: Player, events: Player.Events) { syncFromController() }
                        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                            _state.update { it.copy(error = playbackError(c.currentMediaItem, error.errorCodeName)) }
                        }
                    })
                    positionJob = scope.launch(Dispatchers.Main.immediate) { positionLoop() }
                    // 冷启动刚进应用：如果当前后台没有正在播放音乐，彻底清空残留媒体项，
                    // 确保进入纯净的“3张默认装饰封面 + 原版纯色背景”模式；绝不在启动时静默恢复历史队列覆盖装饰封面！
                    if (c.isPlaying) {
                        syncFromController()
                    } else {
                        c.clearMediaItems()
                        syncFromController()
                    }
                }
            }, MoreExecutors.directExecutor())
        }
    }

    private suspend fun positionLoop() {
        while (scope.isActive) {
            runCatching {
                val c = controller ?: return@runCatching
                if (app.hasVisibleActivity && c.isPlaying) {
                    val positionMs = positionForUi(c)
                    _state.update { it.copy(positionMs = positionMs) }
                }
            }
            delay(if (app.hasVisibleActivity) 300 else 1500)
        }
    }

    private fun syncFromController() {
        val c = controller ?: return
        val item = c.currentMediaItem
        currentAudioPath = item?.localConfiguration?.uri?.let {
            if (it.scheme == "file") it.path else it.toString()
        }
        val count = c.mediaItemCount
        if (queueCoversDirty || cachedMediaItemCount != count) {
            cachedQueueCovers = buildList {
                for (i in 0 until count) {
                    val mi = c.getMediaItemAt(i)
                    val id = mi.mediaId.toLongOrNull() ?: continue
                    val art = mi.mediaMetadata.artworkUri?.let {
                        if (it.scheme == "file") it.path else it.toString()
                    }
                    add(
                        QueueCover(
                            songId = id,
                            title = mi.mediaMetadata.title?.toString().orEmpty(),
                            artworkPath = art,
                            artist = mi.mediaMetadata.artist?.toString().orEmpty(),
                            durationMs = mi.mediaMetadata.durationMs ?: 0L
                        )
                    )
                }
            }
            cachedMediaItemCount = count
            queueCoversDirty = false
            builtQueueContentRevision = PlaybackOrderBus.queueContentRevision.value
        }
        val currentExternal = externalQueueCovers
        val covers = if (!currentExternal.isNullOrEmpty() && c.mediaItemCount > 0) {
            val currentSongId = item?.mediaId?.toLongOrNull()
            if (currentSongId == null || currentExternal.any { it.songId == currentSongId }) {
                currentExternal
            } else {
                externalQueueCovers = null
                cachedQueueCovers
            }
        } else {
            cachedQueueCovers
        }
        val playing = c.isPlaying || (c.playWhenReady && c.mediaItemCount > 0 && c.playbackState != Player.STATE_ENDED)
        val positionMs = positionForUi(c)
        _state.update { current ->
            current.copy(
                hasQueue = c.mediaItemCount > 0,
                queuePlaylistId = item?.mediaMetadata?.extras
                    ?.getLong(QUEUE_PLAYLIST_ID_KEY, 0L)
                    ?.takeIf { it > 0L },
                songId = item?.mediaId?.toLongOrNull(),
                title = item?.mediaMetadata?.title?.toString().orEmpty(),
                artist = item?.mediaMetadata?.artist?.toString().orEmpty(),
                artworkPath = item?.mediaMetadata?.artworkUri?.let { if (it.scheme == "file") it.path else it.toString() },
                positionMs = positionMs,
                durationMs = c.duration.takeIf { it > 0 } ?: item?.mediaMetadata?.durationMs ?: 0L,
                isPlaying = playing,
                isActuallyPlaying = c.isConnected && c.isPlaying,
                isPlaybackSessionConnected = c.isConnected,
                error = c.playerError?.let { playbackError(item, it.errorCodeName) },
                queueCovers = covers
            )
        }
    }

    // ---------- 对 UI 暴露的操作 ----------

    fun refreshState() = syncFromController()

    fun playQueue(songs: List<Song>, startIndex: Int, playlistId: Long? = null, previewCovers: List<QueueCover>? = null) {
        playbackRequestRevision++
        val c = controller ?: return
        if (songs.isEmpty()) return
        setQueueTitle(null)
        PlaybackOrderBus.publishRemotePlan(emptyList())
        externalQueueCovers = previewCovers
        val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
        val items = songs.map { it.toMediaItem(playlistId) }
        restored = true
        queueCoversDirty = true
        c.setMediaItems(items, safeIndex, 0L)
        setModeInternal(c, _state.value.mode)
        c.prepare()
        c.play()
        syncFromController()
    }

    /**
     * 把队列装进播放器但【不开始播放】（用户 2026-10-05：首页选歌单后只要封面就绪，
     * 不能自己响起来）。prepare() 后 currentMediaItem = [startIndex] 那首，
     * 封面/歌名/队列封面全部就绪（isPlaying=false），按播放键才出声。
     */
    fun loadQueue(songs: List<Song>, startIndex: Int, playlistId: Long? = null, previewCovers: List<QueueCover>? = null) {
        playbackRequestRevision++
        val c = controller ?: return
        if (songs.isEmpty()) return
        setQueueTitle(null)
        PlaybackOrderBus.publishRemotePlan(emptyList())
        externalQueueCovers = previewCovers
        val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
        val items = songs.map { it.toMediaItem(playlistId) }
        restored = true
        queueCoversDirty = true
        c.setMediaItems(items, safeIndex, 0L)
        setModeInternal(c, _state.value.mode)
        c.prepare()
        c.playWhenReady = false
        syncFromController()
    }

    /** Refresh just the chosen remote item; keep the rest of its queue and cover positions. */
    fun updateRemoteSongAndPlay(song: Song, preservePause: Boolean = false) {
        playbackRequestRevision++
        val c = controller ?: return
        if (song.id == 0L || song.audioPath.isBlank()) return
        queueCoversDirty = true
        // The service adds/replaces and seeks in one operation, after resolving the ID on
        // its own timeline. A controller-side add followed by seek can race asynchronous
        // MediaSession item resolution and seek to an index that does not exist yet.
        val args = remoteSongArgs(song).apply { putBoolean(MusicService.EXTRA_PRESERVE_PAUSE, preservePause) }
        c.sendCustomCommand(SessionCommand(MusicService.CMD_PLAY_RESOLVED_REMOTE, Bundle.EMPTY), args)
    }

    private fun remoteSongArgs(song: Song): Bundle = Bundle().apply {
        putLong(MusicService.EXTRA_SONG_ID, song.id)
        putString(MusicService.EXTRA_REMOTE_TITLE, song.title)
        putString(MusicService.EXTRA_REMOTE_ARTIST, song.artist)
        putString(MusicService.EXTRA_REMOTE_ARTWORK, song.artworkPath)
        putString(MusicService.EXTRA_REMOTE_AUDIO, song.audioPath)
        putLong(MusicService.EXTRA_REMOTE_DURATION, song.durationMs)
    }

    fun playSingle(song: Song) = playQueue(listOf(song), 0)

    /**
     * 把新入库 / 新加入歌单的歌追加到【当前实时队列】末尾（0.9.121）。
     * 修"导入新歌后直接进播放页，队列里没有它"：队列是装载时的快照，之后导入的
     * 歌不会自己进去。仓库经 PocketTuneApp 发追加请求到这里；已存在的歌去重跳过。
     * ⚠️ 队列为空时不动（restoreIfNeeded 稍后会装载上次的队列，别用追加把它顶掉）。
     * ⚠️ MediaController 方法必须主线程；本方法从仓库事件（后台线程）进来，这里换主线程。
     */
    fun appendToQueue(songIds: List<Long>) {
        if (songIds.isEmpty()) return
        scope.launch(Dispatchers.Main.immediate) {
            val c = controller ?: return@launch
            if (c.mediaItemCount == 0) return@launch
            val existing = buildSet {
                for (i in 0 until c.mediaItemCount) add(c.getMediaItemAt(i).mediaId)
            }
            val fresh = songIds.filter { it > 0 && it.toString() !in existing }
            if (fresh.isEmpty()) return@launch
            val playlistId = _state.value.queuePlaylistId
            queueCoversDirty = true
            c.addMediaItems(fresh.map { id ->
                val metadata = MediaMetadata.Builder().apply {
                    if (playlistId != null) setExtras(Bundle().apply { putLong(QUEUE_PLAYLIST_ID_KEY, playlistId) })
                }.build()
                MediaItem.Builder().setMediaId(id.toString()).setMediaMetadata(metadata).build()
            })
            syncFromController()
        }
    }

    /**
     * 把已经解析好直链的歌曲追加到当前队列末尾（云端整页播放用）。
     * 与 [appendToQueue] 的区别：这里直接带 audioPath 建 MediaItem，不查数据库。
     */
    fun appendSongs(songs: List<Song>, expectedQueueSongId: Long? = null) {
        if (songs.isEmpty()) return
        scope.launch(Dispatchers.Main.immediate) {
            val c = controller ?: return@launch
            if (c.mediaItemCount == 0) return@launch
            if (expectedQueueSongId != null && (0 until c.mediaItemCount).none {
                c.getMediaItemAt(it).mediaId == expectedQueueSongId.toString()
            }) return@launch
            val existing = buildSet {
                for (i in 0 until c.mediaItemCount) add(c.getMediaItemAt(i).mediaId)
            }
            val fresh = songs.filter { it.audioPath.isNotBlank() && it.id.toString() !in existing }
            if (fresh.isEmpty()) return@launch
            queueCoversDirty = true
            c.addMediaItems(fresh.map { it.toMediaItem(null) })
            val ext = externalQueueCovers
            if (ext != null && c.mediaItemCount >= ext.size) {
                externalQueueCovers = null
            }
            syncFromController()
        }
    }

    /** Queue a prefetched song on the service timeline, guarding against stale playback. */
    fun placeRemoteSongAfter(songId: Long, prepared: Song?, anchorSongId: Long, expectedCurrentId: Long): Boolean {
        val c = controller ?: return false
        if (songId == anchorSongId || songId == expectedCurrentId) return false
        if (prepared != null && (prepared.id != songId || prepared.audioPath.isBlank())) return false
        val args = (prepared?.let(::remoteSongArgs) ?: Bundle().apply {
            putLong(MusicService.EXTRA_SONG_ID, songId)
        }).apply {
            putLong(MusicService.EXTRA_REMOTE_ANCHOR, anchorSongId)
            putLong(MusicService.EXTRA_REMOTE_EXPECTED_CURRENT, expectedCurrentId)
        }
        c.sendCustomCommand(SessionCommand(MusicService.CMD_PLACE_REMOTE_AFTER, Bundle.EMPTY), args)
        return true
    }

    fun togglePlayPause(): Boolean {
        val c = controller ?: return false
        val failedId = c.currentMediaItem?.mediaId?.toLongOrNull()
        if (c.playerError != null && failedId != null && onPlayPendingRemoteSong != null &&
            RemoteSongRegistry.forTransientId(failedId)?.platform == MusicPlatform.KUGOU
        ) {
            playFromQueue(failedId)
            return true
        }
        if (c.isPlaying || c.playWhenReady) {
            c.pause()
            syncFromController()
            return true
        }
        if (c.playbackState == Player.STATE_IDLE || c.mediaItemCount == 0) {
            if (c.mediaItemCount > 0) {
                c.prepare()
            } else {
                // ⚠️ 必须主线程：restoreIfNeeded 里全是 MediaController 方法，
                //    裸 scope（后台线程）调用会抛 IllegalStateException 闪退
                //    （2026-10-04 新用户无音乐点播放必崩的根因）。
                scope.launch(Dispatchers.Main.immediate) { restoreIfNeeded(forcePlay = true) }
                return false
            }
        }
        c.play()
        syncFromController()
        return true
    }

    fun next() {
        playbackRequestRevision++
        controller?.sendCustomCommand(SessionCommand(MusicService.CMD_NEXT_CYCLE, Bundle.EMPTY), Bundle.EMPTY)
    }

    /** Explicit track skip. The service resolves the previous item after any queued next command. */
    fun previousTrack() {
        playbackRequestRevision++
        controller?.sendCustomCommand(SessionCommand(MusicService.CMD_PREV_CYCLE, Bundle.EMPTY), Bundle.EMPTY)
    }

    /**
     * 封面墙「点哪张、放哪张」专用：直接播放队列里指定的这首歌。
     *
     * ⚠️ 不能走 [previous]/next：previous 带"播过 3 秒就重播本曲"的上一首按钮习惯，
     * next 在随机轮尾会开新一轮 —— 都是**按钮**的边界规则。点卡切歌必须不歧义：
     * 点的是哪张卡，放出来的就是哪首（2026-10-06 修"点蓝卡又弹回红卡"）。
     *
     * @param preservePause 2026-11-07 用户：暂停状态下的切歌手势（视频页上下滑、封面墙
     * 滑动/点卡、首页封面轨拖动）严禁自动起播 —— true 时命令只换歌，播放/暂停状态原样保留；
     * 用户主动点歌（播放列表点选、云端点播）仍走默认 false = 照常播放。
     */
    fun playFromQueue(
        songId: Long,
        shuffleSlot: Int? = null,
        shuffleEpoch: Long? = null,
        preservePause: Boolean = false
    ) {
        playbackRequestRevision++
        if (songId == 0L) return
        val c = controller ?: return
        if (!canReuseMediaItem(songId)) {
            val handler = onPlayPendingRemoteSong
            if (handler != null) {
                handler.invoke(songId, preservePause)
                return
            }
        }
        val args = Bundle().apply {
            putLong(MusicService.EXTRA_SONG_ID, songId)
            if (shuffleSlot != null && shuffleEpoch != null) {
                putInt(MusicService.EXTRA_SHUFFLE_SLOT, shuffleSlot)
                putLong(MusicService.EXTRA_SHUFFLE_EPOCH, shuffleEpoch)
            }
            putBoolean(MusicService.EXTRA_PRESERVE_PAUSE, preservePause)
        }
        c.sendCustomCommand(SessionCommand(MusicService.CMD_PLAY_SONG, Bundle.EMPTY), args)
        // The service seeks and plays in CMD_PLAY_SONG. Calling play/sync here races that
        // asynchronous command and republishes the old song as if the tap had done nothing.
    }

    /** 歌曲被删除时同步移出播放队列，避免"删了还在响"。 */
    fun removeFromQueue(songId: Long) {
        val c = controller ?: return
        queueCoversDirty = true
        for (i in c.mediaItemCount - 1 downTo 0) {
            if (c.getMediaItemAt(i).mediaId == songId.toString()) c.removeMediaItem(i)
        }
        syncFromController()
    }

    /**
     * 退出登录（账号全空）后清空整个播放队列：暂停 + 清掉所有条目。
     * 用户 2026-10-31：登出了首页毛玻璃卡和封面轨就不能再挂着歌 —— 清空后
     * hasQueue=false、artworkPath=null，首页自动回落到默认封面空态。
     * 控制器直接清 MediaItem 会穿透到服务的 ExoPlayer，服务侧的持久化监听
     * 会把空队列写回 QueueStore（queue_size 标记同步归零），重启后不会再冒出歌来。
     */
    /** Fade the current audio before clearing the last account's queue. */
    fun fadeOutAndClearQueue(shouldClear: () -> Boolean) {
        logoutFadeJob?.cancel()
        val revision = ++playbackRequestRevision
        logoutFadeJob = scope.launch(Dispatchers.Main.immediate) {
            val c = controller
            if (c == null) {
                if (shouldClear()) clearQueue()
                return@launch
            }
            val originalVolume = c.volume
            try {
                if (c.isPlaying) {
                    for (step in 1..20) {
                        delay(25)
                        if (playbackRequestRevision != revision || !shouldClear()) return@launch
                        c.volume = originalVolume * (20 - step) / 20f
                    }
                }
                if (playbackRequestRevision == revision && shouldClear()) {
                    clearQueue()
                    fadeInAfterLogout = true
                }
            } finally {
                c.volume = originalVolume
            }
        }
    }

    fun clearQueue() {
        setQueueTitle(null)
        playbackRequestRevision++
        val c = controller ?: return
        PlaybackOrderBus.publishRemotePlan(emptyList())
        externalQueueCovers = null
        restored = true
        queueCoversDirty = true
        c.pause()
        c.clearMediaItems()
        syncFromController()
    }

    /** 上一首：播放超过 3 秒时先回到本曲开头，符合常见听歌习惯。
     *  ⚠️ 否则发 CMD_PREV_CYCLE 让服务沿整轮顺序走 —— 随机模式下 seekToPreviousMediaItem
     *     不沿当前随机轮次，会切错（2026-10-04 反馈"点上一首方向乱"）。 */
    fun previous() {
        val c = controller ?: return
        if (c.currentPosition > 3000) {
            playbackRequestRevision++
            c.seekTo(0L)
            syncFromController()
        } else {
            previousTrack()
        }
    }

    /**
     * 按住进度条期间的临时暂停 —— 和 [togglePlayPause] 分开：
     * 那个是「用户改主意」，必须翻转状态；这个只是手势的中间态，
     * 所以返回「到底有没有真的暂停」，UI 只恢复本来在播的情况。
     *
     * ⚠️ `playWhenReady` 也要一起判：缓冲中（isPlaying=false、playWhenReady=true）时
     * 只按 isPlaying 判断会漏掉暂停，松手后音频会自己冒出来。
     */
    fun pauseForSeek(): Boolean {
        val c = controller ?: return false
        if (!c.isPlaying && !c.playWhenReady) return false
        c.pause()
        syncFromController()
        return true
    }

    /** [pauseForSeek] 的配对操作：松手后恢复播放。 */
    fun resumeAfterSeek() {
        val c = controller ?: return
        if (c.playbackState == Player.STATE_IDLE) {
            if (c.mediaItemCount == 0) return
            c.prepare()
        }
        c.play()
        syncFromController()
    }

    fun seekTo(positionMs: Long) {
        playbackRequestRevision++
        val target = positionMs.coerceAtLeast(0L)
        val c = controller
        if (c != null) {
            pendingSeek = PendingSeek(
                songId = c.currentMediaItem?.mediaId?.toLongOrNull(),
                positionMs = target,
                issuedAtMs = SystemClock.elapsedRealtime()
            )
            c.seekTo(target)
        }
        _state.update { it.copy(positionMs = target) }
    }

    /**
     * 「切到同一首」= 从头播。
     *
     * 队列只有一首时，封面墙左右滑动/点两侧卡片在音乐侧**没有**任何可发的换歌命令：
     * songId 不变，MediaSession 不会发 onMediaItemTransition，播放位置当然也停在原处，
     * 于是出现「卡片滚了一格、歌却接着往下放」。这里补上显式重播：位置归 0 + 封面盘归零，
     * 播放/暂停状态保持不变（暂停时滑卡仍停在 0，不会偷偷响起来）。
     */
    fun restartTrack() {
        playbackRequestRevision++
        val c = controller ?: return
        coverRotation.restartWithNewDisc(c.currentMediaItem?.mediaId?.toLongOrNull())
        seekTo(0L)
    }

    fun setMode(mode: PlayMode) {
        if (mode != PlayMode.SHUFFLE) PlaybackOrderBus.publishRemotePlan(emptyList())
        val requestId = modeRequestCounter.incrementAndGet()
        _state.update { it.copy(mode = mode, modeRequestId = requestId) }
        val c = controller
        if (c != null) setModeInternal(c, mode, requestId)
    }

    /** 歌曲被编辑后通知服务刷新对应 MediaItem 的元数据。 */
    fun refreshMetadata(songId: Long) {
        val c = controller ?: return
        val args = Bundle().apply { putLong(MusicService.EXTRA_SONG_ID, songId) }
        c.sendCustomCommand(SessionCommand(MusicService.CMD_REFRESH_METADATA, Bundle.EMPTY), args)
    }

    // ---------- 队列恢复 ----------

    private suspend fun restoreIfNeeded(forcePlay: Boolean = false) {
        if (!forcePlay && restored) return
        val c = controller ?: return
        // ⚠️ MediaController 的方法只能在主线程调用（否则 IllegalStateException 闪退）。
        //    withContext(Main.immediate)：调用方已是主线程时零切换开销；后台线程调用也能兜住。
        withContext(Dispatchers.Main.immediate) {
            val playbackBeforeRestore = playbackRequestRevision
            val modeRequestBeforeRestore = modeRequestCounter.get()
            if (c.mediaItemCount > 0) {
                restored = true
                syncFromController()
                if (forcePlay) c.play()
                return@withContext
            }
            val snapshot = queueStore.current()
            if ((!forcePlay && restored) || c.mediaItemCount > 0 || playbackRequestRevision != playbackBeforeRestore) return@withContext
            if (snapshot.songIds.isEmpty()) return@withContext
            restored = true
            val requestItems = snapshot.songIds.map { id ->
                val metadata = MediaMetadata.Builder().apply {
                    snapshot.playlistId?.let { playlistId ->
                        setExtras(Bundle().apply { putLong(QUEUE_PLAYLIST_ID_KEY, playlistId) })
                    }
                }.build()
                MediaItem.Builder().setMediaId(id.toString()).setMediaMetadata(metadata).build()
            }
            queueCoversDirty = true
            c.setMediaItems(requestItems)
            c.prepare()
            // onAddMediaItems 解析为完整条目是异步的，等时间线就绪后再定位到上次进度。
            var waited = 0
            // Large restored queues can take longer than three seconds to resolve from Room.
            // Keep waiting asynchronously so their saved song and position are still restored.
            while (c.mediaItemCount == 0 && waited < 30_000 && playbackRequestRevision == playbackBeforeRestore) {
                delay(80)
                waited += 80
            }
            if (c.mediaItemCount == 0 || playbackRequestRevision != playbackBeforeRestore) return@withContext
            val targetId = snapshot.songIds.getOrNull(snapshot.index)
            val index = (0 until c.mediaItemCount).firstOrNull {
                c.getMediaItemAt(it).mediaId.toLongOrNull() == targetId
            } ?: 0
            c.seekTo(index, snapshot.positionMs.coerceAtLeast(0L))
            // 进入软件的播放模式按「我的 → 默认播放模式」的设置来（默认顺序），
            // 不沿用上次会话的模式。恢复期间若用户已手动切模式，保留其最新选择。
            val defaultMode = PlayMode.fromOrdinal(settingsStore.settings.first().defaultPlayMode)
            if (playbackRequestRevision != playbackBeforeRestore) return@withContext
            if (modeRequestCounter.get() == modeRequestBeforeRestore) {
                val requestId = modeRequestCounter.incrementAndGet()
                _state.update { it.copy(mode = defaultMode, modeRequestId = requestId) }
                setModeInternal(c, defaultMode, requestId)
            } else {
                val requested = _state.value
                setModeInternal(c, requested.mode, requested.modeRequestId)
            }
            syncFromController()
            if (forcePlay) c.play()
        }
    }

    private fun setModeInternal(
        c: MediaController,
        mode: PlayMode,
        requestId: Long = _state.value.modeRequestId
    ) {
        val args = Bundle().apply {
            putInt(MusicService.EXTRA_MODE, mode.ordinal)
            putLong(MusicService.EXTRA_MODE_REQUEST_ID, requestId)
        }
        c.sendCustomCommand(SessionCommand(MusicService.CMD_SET_MODE, Bundle.EMPTY), args)
    }

    fun release() {
        positionJob?.cancel()
        future?.let { MediaController.releaseFuture(it) }
    }
}

/** Song → MediaItem：兼容私有存储本地文件与网络流媒体 HTTP/HTTPS 直链。 */
private fun playbackError(item: MediaItem?, code: String): String =
    if ((item?.mediaId?.toLongOrNull() ?: 0L) < 0L) "在线播放失败（$code），请重新点播"
    else "音频无法播放（$code），请重新导入"

internal const val REMOTE_RESOLVED_AT = "remote_resolved_at"
// Conservative local reuse window, independent of account lifetime.
internal fun reusableKugouStream(resolvedAt: Long, now: Long): Boolean =
    resolvedAt > 0L && now - resolvedAt in 0L until 10 * 60_000L

fun Song.toMediaItem(playlistId: Long? = null): MediaItem {
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .apply {
            if (durationMs > 0) setDurationMs(durationMs)
            artworkPath?.let { path ->
                val artUri = if (path.startsWith("http://") || path.startsWith("https://")) {
                    Uri.parse(path)
                } else {
                    Uri.fromFile(File(path))
                }
                setArtworkUri(artUri)
            }
            if (playlistId != null || id < 0L) setExtras(Bundle().apply {
                if (playlistId != null) putLong(QUEUE_PLAYLIST_ID_KEY, playlistId)
                if (id < 0L) putLong(REMOTE_RESOLVED_AT, SystemClock.elapsedRealtime())
            })
        }
        .build()

    val audioUri = if (audioPath.startsWith("http://") || audioPath.startsWith("https://")) {
        Uri.parse(audioPath)
    } else {
        Uri.fromFile(File(audioPath))
    }

    return MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(audioUri)
        .setMediaMetadata(metadata)
        .build()
}
