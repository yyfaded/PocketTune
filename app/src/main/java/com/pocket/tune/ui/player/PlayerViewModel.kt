package com.pocket.tune.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import android.view.TextureView
import androidx.media3.common.VideoSize
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.data.db.PlaylistWithCount
import com.pocket.tune.data.db.Song
import com.pocket.tune.data.repo.MusicRepository
import com.pocket.tune.player.MusicPlayer
import com.pocket.tune.player.PlayMode
import com.pocket.tune.player.PlayerState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModel(
    private val player: MusicPlayer,
    private val repo: MusicRepository,
    private val settingsStore: com.pocket.tune.data.repo.SettingsStore
) : ViewModel() {

    val state: StateFlow<PlayerState> = player.state
    val songSwitchFailure: StateFlow<MusicPlayer.SongSwitchFailure?> = player.songSwitchFailure

    /** 「我的」页的开关：进入播放页时是否自动开始播放。 */
    val autoPlayOnOpen: StateFlow<Boolean> = settingsStore.settings
        .map { it.autoPlayOnOpen }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    /**
     * 进入播放页时读取自动播放开关的**真实值**。
     *
     * ⚠️ 不要用 [autoPlayOnOpen] 的当前值判断：它是 `stateIn` 缓存，
     * 初始占位值是 `true`，而 DataStore 的真实值（比如用户关掉的 `false`）是**异步**发射的。
     * 每次退出播放页再进来时 ViewModel 重建，[LaunchedEffect] 很可能在真实值到达之前
     * 就读到占位值 true → 用户关掉开关后照样自动播放（2026-10-04 实测抓到）。
     * `settings.first()` 会挂起等待 DataStore 真正从磁盘读出值，不会拿占位值。
     */
    suspend fun shouldAutoPlayOnOpen(): Boolean =
        settingsStore.settings.first().autoPlayOnOpen

    val song: StateFlow<Song?> = player.state
        .map { Triple(it.songId, it.title, it.artworkPath) to it }
        .distinctUntilChanged()
        .flatMapLatest { (_, s) ->
            val id = s.songId
            when {
                id == null -> flowOf(null)
                id < 0 -> flowOf(
                    Song(
                        id = id,
                        title = s.title,
                        artist = s.artist,
                        artworkPath = s.artworkPath,
                        audioPath = "",
                        durationMs = s.durationMs
                    )
                )
                else -> repo.observeSong(id)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val playlists: StateFlow<List<PlaylistWithCount>> = repo.observeAllPlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 用户 2026-10-24：云端专区队列的临时标题（不落库时顶栏不再显示「全部音乐」）。 */
    val queueTitle: StateFlow<String?> = player.queueTitle

    /** The active queue's source playlist is stable across songs shared by multiple playlists. */
    val playlistName: StateFlow<String?> = player.state
        .map { it.queuePlaylistId to it.songId }
        .distinctUntilChanged()
        .flatMapLatest { (playlistId, songId) ->
            when {
                playlistId != null -> repo.observePlaylist(playlistId).map { it?.name }
                songId != null -> repo.observePlaylistNameOfSong(songId)
                else -> flowOf(null)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Queue origin drives the switcher selection; membership is only a fallback for ad-hoc queues. */
    val currentPlaylistId: StateFlow<Long?> = player.state
        .map { it.queuePlaylistId to it.songId }
        .distinctUntilChanged()
        .flatMapLatest { (playlistId, songId) ->
            when {
                playlistId != null -> flowOf(playlistId)
                songId != null -> repo.observePlaylistIdOfSong(songId)
                else -> flowOf(null)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun refreshState() = player.refreshState()
    fun toggle() = player.togglePlayPause()
    fun next() = player.next()
    fun previous() = player.previous()
    fun previousTrack() = player.previousTrack()

    /**
     * 播放页顶栏三角按钮「切换歌单」（0.9.122）：用所选歌单重建队列并从第一首开始播
     * （播放模式保持当前设置）。队列整体替换 → 服务端 epoch+1 → 播放页封面墙走既有的
     * 「糊一下」交叉淡化换排列，绝不让封面直接变。空歌单回调 [onEmpty] 由 UI 提示。
     */
    fun switchToPlaylist(playlistId: Long, onEmpty: () -> Unit) {
        viewModelScope.launch {
            val songs = repo.getPlaylistSongs(playlistId)
            if (songs.isEmpty()) {
                onEmpty()
                return@launch
            }
            player.playQueue(songs, 0, playlistId)
        }
    }

    /** 封面墙点卡切歌：直接播放指定这首歌（不走上一首/下一首的边界规则，见 MusicPlayer.playFromQueue）。 */
    fun playFromQueue(
        songId: Long,
        shuffleSlot: Int? = null,
        shuffleEpoch: Long? = null,
        preservePause: Boolean = false
    ) = player.playFromQueue(songId, shuffleSlot, shuffleEpoch, preservePause)
    fun seekTo(ms: Long) = player.seekTo(ms)

    /** 单曲队列「换卡 = 换歌」：同一首也要从头播（见 MusicPlayer.restartTrack）。 */
    fun restartTrack() = player.restartTrack()

    /**
     * 按住进度条 = 暂停，松手（拇指变回白色椭球）= 继续播放。
     *
     * 记录的是「按住之前到底有没有在响」：[MusicPlayer.pauseForSeek] 返回 false 时
     * （本来就是暂停 / 没有队列）松手什么都不做，绝不把用户暂停的歌偷偷放起来。
     */
    private var resumeAfterScrub = false

    fun beginScrub() {
        resumeAfterScrub = player.pauseForSeek()
    }

    fun endScrub() {
        if (!resumeAfterScrub) return
        resumeAfterScrub = false
        player.resumeAfterSeek()
    }

    fun setMode(mode: PlayMode) = player.setMode(mode)

    /**
     * 切换播放模式。
     *
     * 用户 2026-10-23：只在**视频播放页**保留「倒序」这一档，经典播放页的四档循环里
     * 去掉倒序（顺序 → 单曲循环 → 随机 → 顺序）。带 [includeReverse] = false 调用时，
     * 当前若正好是倒序，则落到顺序，避免按钮停在一个用户已经想去掉的状态上。
     */
    fun cycleMode(includeReverse: Boolean = true) {
        val current = player.state.value.mode
        if (includeReverse) {
            player.setMode(current.next())
            return
        }
        player.setMode(
            when (current) {
                PlayMode.SEQUENTIAL -> PlayMode.REPEAT_ONE
                PlayMode.REVERSE -> PlayMode.SEQUENTIAL
                PlayMode.REPEAT_ONE -> PlayMode.SHUFFLE
                PlayMode.SHUFFLE -> PlayMode.SEQUENTIAL
            }
        )
    }

    /** null means DataStore has not loaded yet, not that the classic style is selected. */
    val playerStyle: StateFlow<Int?> = settingsStore.settings.playerStyleState(viewModelScope)

    /** 写入播放器样式；写完后 [playerStyle] 自己会发射新值，播放页据此重排。 */
    fun setPlayerStyle(style: Int) {
        viewModelScope.launch { settingsStore.setPlayerStyle(style) }
    }

    // ---- 视频版播放器（2026-10-22） ----

    /** 当前曲目的画面尺寸；null 或宽高为 0 = 纯音频（窗口里改为显示封面）。 */
    val videoSize: StateFlow<VideoSize?> = player.videoSize

    /** 把视频窗口的 TextureView 交给播放器；离开视频版时传 null 解除。 */
    fun attachVideoOutput(view: TextureView?) = player.attachVideoOutput(view)

    fun toggleFavorite(song: Song) {
        viewModelScope.launch { repo.setFavorite(song, !song.favorite) }
    }

    private val _actionBusy = kotlinx.coroutines.flow.MutableStateFlow(false)
    val actionBusy: StateFlow<Boolean> = _actionBusy
    private val _actionError = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError
    fun clearActionError() { _actionError.value = null }
    private fun action(block: suspend () -> Unit) {
        if (_actionBusy.value) return
        _actionBusy.value = true
        _actionError.value = null
        viewModelScope.launch {
            try { block() }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { _actionError.value = e.message ?: "操作失败，请重试" }
            finally { _actionBusy.value = false }
        }
    }
    fun addToPlaylist(playlistId: Long, songId: Long, onDone: () -> Unit) = action {
        repo.addSongToPlaylist(playlistId, songId)
        onDone()
    }
    suspend fun defaultPlaylistId(): Long = repo.defaultPlaylistId()

    fun addToPlaylists(playlistIds: List<Long>, songId: Long, onDone: () -> Unit) = action {
        repo.addSongToPlaylists(playlistIds, songId)
        onDone()
    }
    fun createPlaylistAndAdd(name: String, coverUri: android.net.Uri?, songId: Long, onDone: () -> Unit) = action {
        val playlistId = repo.createPlaylistWithCover(name, coverUri)
        repo.addSongToPlaylist(playlistId, songId)
        onDone()
    }

    fun deleteCurrent(song: Song, onDeleted: () -> Unit) {
        viewModelScope.launch {
            player.removeFromQueue(song.id)
            repo.deleteSong(song)
            onDeleted()
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[AndroidViewModelFactory.APPLICATION_KEY] as PocketTuneApp
                PlayerViewModel(app.musicPlayer, app.repository, app.settingsStore)
            }
        }
    }
}
