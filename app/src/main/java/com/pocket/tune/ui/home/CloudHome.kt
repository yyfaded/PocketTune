package com.pocket.tune.ui.home

import com.pocket.tune.player.PlaybackOrderBus
import com.pocket.tune.player.PlayMode
import com.pocket.tune.player.shuffledNext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import com.pocket.tune.RoundedPlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hakim.liquify.Backdrop
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.R
import com.pocket.tune.auth.AudioSourceException
import com.pocket.tune.auth.QishuiPartialLibrary
import com.pocket.tune.auth.QishuiPartialSongs
import com.pocket.tune.auth.qishuiPlaylistExtras
import com.pocket.tune.auth.KugouDataService
import com.pocket.tune.auth.MusicAccount
import com.pocket.tune.auth.MusicAccountKey
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.RemotePlaylist
import com.pocket.tune.auth.RemoteSong
import com.pocket.tune.auth.RemoteSongRegistry
import com.pocket.tune.auth.recordingKey
import com.pocket.tune.auth.withoutRepeatedRecordings
import com.pocket.tune.data.db.Song
import com.pocket.tune.data.repo.RemotePlayStore
import com.pocket.tune.player.QueueCover
import com.pocket.tune.ui.components.CoverImage
import com.pocket.tune.ui.components.edgeBlur
import com.pocket.tune.ui.components.RemoteCover
import com.pocket.tune.ui.components.RemoteCoverStore
import com.pocket.tune.ui.theme.aospCjkFontFamily
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import com.pocket.tune.ui.components.CoverBitmapCache
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.abs

sealed interface PlayingSourceOrigin {
    data class QQHeroCard(val card: QQHeroCardType) : PlayingSourceOrigin
    data class DiscoveryDetail(val title: String, val songs: List<RemoteSong>) : PlayingSourceOrigin
    data class QQWaterfall(
        val cardId: String,
        val scrollIndex: Int? = null,
        val scrollOffset: Int = 0,
        val cardTopPx: Int? = null
    ) : PlayingSourceOrigin
    data class HomeRail(val railKey: String, val threeRows: Boolean = true) : PlayingSourceOrigin
    data object Default : PlayingSourceOrigin
}

internal data class SearchPlayingSource(
    val source: HomeSearchSource,
    val viewportAnchor: SearchViewportAnchor? = null
) : PlayingSourceOrigin

/**
 * 首页云端的运行时状态：每日推荐、榜单、歌单同步、点播远端歌曲。
 *
 * 约定：
 * - 一切失败都只是"这块不显示"，绝不把首页变成错误页 —— 没网时首页仍要能听本地歌；
 * - 远端歌曲不进 Room，点一首就解析一首的直链，用临时 [Song]（负 id）装进播放队列，
 *   避免 30 首歌一次性打 30 个音源请求；
 * - 同步歌单是显式动作（点卡片才做），因为它会真的往本地库里写几百首歌。
 */
enum class DiscoverThreeRowKind { PERSONAL, TREND, CONCEPT_NEW }
enum class DiscoverMiddleKind { VIP, CHANNEL, STORY }

/**
 * 曲风盲盒 与 云端电台 之间那两个模块（用户 2026-11-05：谁上谁下每次刷新随机）。
 */
enum class DiscoverTailKind { TASTE, FREE }

@Stable
private val CloudCacheWriteLock = Any()

internal data class PlatformDiscoverySection(
    val key: String,
    val title: String,
    val trailing: String? = null,
    val songs: List<RemoteSong> = emptyList(),
    val playlists: List<RemotePlaylist> = emptyList()
) {
    val hasContent: Boolean get() = songs.isNotEmpty() || playlists.isNotEmpty()
}

internal data class LaunchCover(val url: String, val compact: Boolean)

// The first module can be either a row of squares or a three-row rail. Do not wake
// the whole list (especially the waterfall and its quote API) just to show the hero.
internal fun launchCovers(feed: QQRecommendFeedState): List<LaunchCover> {
    val first = feed.modules.firstOrNull() ?: return emptyList()
    val urls = when (first) {
        is QQRecommendModule.SquarePlaylists -> first.cards.take(4).map { it.playlist.coverUrl }
        is QQRecommendModule.ThreeRowSongs -> first.songs.take(6).map { it.coverUrl }
    }
    return urls.filterNotNull().filter { it.startsWith("http") }.distinct()
        .map { LaunchCover(it, first is QQRecommendModule.SquarePlaylists) }
}

class CloudHomeState internal constructor(
    private val app: PocketTuneApp,
    private val scope: CoroutineScope,
    account: MusicAccount,
    initialAccounts: Map<MusicAccountKey, MusicAccount>
) {
    var account by mutableStateOf(account)
        private set

    /**
     * 队列解析用应用级作用域，不跟首页的组合生命周期。
     * 用户点「播放」后马上切到播放页/别的 Tab 时，首页的 rememberCoroutineScope 会被取消，
     * 剩下 20 多首的直链就再也追加不进队列 —— 听起来就像"只循环点的那一首"。
     */
    private val queueScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var radioJob: Job? = null
    private var playJob: Job? = null
    private var queuePrefetchJob: Job? = null
    private var lookaheadSongId: Long? = null
    private var pendingPlayJob: Job? = null
    private var selectionRevision = 0L

    /**
     * 云端曲目「真的开始播」时才记一次播放次数。
     *
     * 只在 prepare() 里登记「负 id → 远端元数据」，真正计数交给下面的观察者：
     * 点一首歌会预解析后面的十几首，如果在 prepare 里直接计数，次数会按预取量膨胀。
     * Room 的 markPlayed() 对负 id 无效（没有对应行），所以云端歌必须走 RemotePlayStore。
     */
    private val pendingRemote = java.util.concurrent.ConcurrentHashMap<Long, RemoteSong>()
    private var playingCollectionKeys: List<Pair<MusicAccountKey?, String>> = emptyList()
    private var shuffledSource: List<RemoteSong>? = null
    private val remoteShuffleRemaining = mutableListOf<RemoteSong>()
    private val remotePlayed = mutableListOf<Long>()
    private var lastLookaheadWasShuffle = false
    var playingCollectionSongs: List<RemoteSong> = emptyList()
    var playingCollectionTitle by mutableStateOf<String?>(null)
    var playingCollectionKind by mutableStateOf<String?>(null)
    var playingCloudPlaylist: RemotePlaylist? = null

    private fun playPendingRemoteSong(songId: Long, preservePause: Boolean) {
        val target = playingCollectionSongs.firstOrNull { it.transientId() == songId }
            ?: pendingRemote[songId]
            ?: run {
                app.musicPlayer.notifySongSwitchFailed(songId)
                return
            }
        pendingPlayJob?.cancel()
        queuePrefetchJob?.cancel()
        val selection = ++selectionRevision
        val playerRevision = app.musicPlayer.beginPlaybackRequest()
        com.pocket.tune.ui.components.PocketToast.makeText(app, "正在加载播放...", com.pocket.tune.ui.components.PocketToast.LENGTH_SHORT).show()
        pendingPlayJob = queueScope.launch {
            var failure: Throwable? = null
            val tapped = prepare(target) { failure = it }
            currentCoroutineContext().ensureActive()
            if (selection != selectionRevision || playerRevision != app.musicPlayer.playbackRequestRevision) return@launch
            if (tapped == null) {
                showPlaybackFailure(failure)
                app.musicPlayer.notifySongSwitchFailed(songId)
                return@launch
            }
            app.musicPlayer.updateRemoteSongAndPlay(tapped, preservePause)
        }
    }

    private fun showPlaybackFailure(error: Throwable?) {
        val audioError = error as? AudioSourceException
        val message = audioError?.message ?: app.getString(R.string.cloud_audio_failed)
        com.pocket.tune.ui.components.PocketToast.playbackFailure(
            message,
            extendForReading = audioError?.accountActionRequired == true
        ).show()
    }

    /** Keep only a small window of future streams resolved; large playlists stay lazy. */
    private fun prefetchAfter(songId: Long) {
        val songs = playingCollectionSongs
        val shuffle = app.musicPlayer.state.value.mode == PlayMode.SHUFFLE
        // A direct tap and the subsequent Media3 callback refer to the same request.
        // Do not cancel and restart it (including after it has already finished).
        if (lookaheadSongId == songId && shuffledSource === songs &&
            lastLookaheadWasShuffle == shuffle && queuePrefetchJob?.isCancelled == false) return
        queuePrefetchJob?.cancel()
        lookaheadSongId = songId
        val index = songs.indexOfFirst { it.transientId() == songId }
        if (index < 0 || songs.size < 2) return
        if (shuffledSource !== songs || shuffle != lastLookaheadWasShuffle) {
            shuffledSource = songs
            remoteShuffleRemaining.clear()
            remotePlayed.clear()
            lastLookaheadWasShuffle = shuffle
        }
        fun publishPlan() {
            PlaybackOrderBus.publishRemotePlan(remotePlayed + remoteShuffleRemaining.map { it.transientId() })
        }
        val candidates = if (shuffle) {
            remoteShuffleRemaining.removeAll { it.transientId() == songId }
            if (remoteShuffleRemaining.isEmpty()) {
                remotePlayed.clear()
                val rest = (1..songs.lastIndex).map { songs[(index + it) % songs.size] }
                    .distinctBy { it.transientId() }.filter { it.transientId() != songId }
                remoteShuffleRemaining.addAll(shuffledNext(rest))
            }
            remotePlayed.remove(songId)
            remotePlayed.add(songId)
            publishPlan()
            remoteShuffleRemaining.toList().asSequence()
        } else {
            PlaybackOrderBus.publishRemotePlan(emptyList())
            (1..songs.lastIndex).asSequence().map { songs[(index + it) % songs.size] }
        }
        queuePrefetchJob = queueScope.launch {
            // The tapped track has priority over both future stream resolutions.
            app.musicPlayer.state.first { it.songId == songId && it.isActuallyPlaying }
            if (!isPlaybackOwner || playingCollectionSongs !== songs) return@launch
            var anchorId = songId
            var queued = 0
            var failures = 0
            for (song in candidates) {
                val nextId = song.transientId()
                if (nextId == anchorId) continue
                val reuse = app.musicPlayer.canReuseMediaItem(nextId)
                var accountBlocked = false
                val prepared = if (reuse) null else prepare(song) {
                    accountBlocked = (it as? AudioSourceException)?.accountActionRequired == true
                }
                currentCoroutineContext().ensureActive()
                if (playingCollectionSongs !== songs) return@launch
                if (!reuse && prepared == null) {
                    if (accountBlocked) break
                    if (shuffle) {
                        remoteShuffleRemaining.remove(song)
                        remoteShuffleRemaining.add(song)
                        publishPlan()
                    }
                    if (++failures >= 3) break
                    continue
                }
                if (app.musicPlayer.placeRemoteSongAfter(nextId, prepared, anchorId, songId)) {
                    anchorId = nextId
                    if (++queued == 2) break
                }
            }
        }
    }

    var daily by mutableStateOf<List<RemoteSong>>(emptyList())
        private set
    var dailyLoading by mutableStateOf(false)
        private set

    private class AccountLibrary(val key: MusicAccountKey) {
        var playlists by mutableStateOf<List<RemotePlaylist>>(emptyList())
        var songs by mutableStateOf<List<RemoteSong>>(emptyList())
        var playlistSongs by mutableStateOf<Map<String, List<RemoteSong>>>(emptyMap())
        var counts by mutableStateOf<Map<String, Int>>(emptyMap())
        var firstSongCovers by mutableStateOf<Map<String, String>>(emptyMap())
        var summaryRestored = false
        var songsRestored = false
        var loading by mutableStateOf(true)
        var merging by mutableStateOf(false)
        var failed by mutableStateOf(false)
    }

    private val libraries = mutableStateMapOf<MusicAccountKey, AccountLibrary>().apply {
        initialAccounts.keys.forEach { put(it, AccountLibrary(it)) }
    }
    private var accounts by mutableStateOf(initialAccounts)
    private val platformDiscovery = mutableStateMapOf<MusicAccountKey, List<PlatformDiscoverySection>>()
    private val qqRecommendFeeds = mutableStateMapOf<MusicAccountKey, QQRecommendFeedState>()
    private val qqRecommendLoadingAccounts = mutableStateMapOf<MusicAccountKey, Boolean>()
    private val qqWaterfallLoadingAccounts = mutableStateMapOf<MusicAccountKey, Boolean>()

    internal val discoveryAccount: MusicAccount
        get() = accounts[account.key] ?: account

    internal val qqRecommendFeed: QQRecommendFeedState?
        get() = qqRecommendFeeds[discoveryAccount.key]

    internal val qqRecommendLoading: Boolean
        get() {
            val session = discoveryAccount
            if (session.platform != MusicPlatform.QQ_MUSIC) return false
            val feed = qqRecommendFeeds[session.key]
            return feed == null || (!feed.hasContent && qqRecommendLoadingAccounts[session.key] == true)
        }

    internal val qqWaterfallLoadingMore: Boolean
        get() = qqWaterfallLoadingAccounts[discoveryAccount.key] == true

    internal val discoveryPlatforms: List<MusicPlatform>
        get() = listOfNotNull(discoveryAccount.platform.takeIf { it.hasHomeRecommendations })

    internal fun cachedDiscoverySections(owner: MusicAccountKey?): List<PlatformDiscoverySection> =
        owner?.let { platformDiscovery[it] }.orEmpty()

    internal fun selectDiscoveryPlatform(platform: MusicPlatform) {
        // 「为你推荐」严格跟随当前选中的活动账号，不再在推荐页内单独切换平台。
    }

    val orderedAccounts: List<MusicAccount>
        get() = accounts.values.toList().sortedByDescending { it.key == account.key }

    val playlists: List<RemotePlaylist>
        get() = orderedAccounts.flatMap { libraries[it.key]?.playlists.orEmpty() }
    val playlistsLoading: Boolean get() = libraries.values.any { it.loading }
    val failedPlaylistAccounts: List<MusicAccount>
        get() = accounts.values.filter { libraries[it.key]?.failed == true }
    val mergedCloudLoading: Boolean get() = libraries.values.any { it.merging }
    val cloudFetchedCounts: Map<String, Int>
        get() = buildMap { accounts.keys.forEach { libraries[it]?.counts?.let(::putAll) } }
    val cloudFirstSongCovers: Map<String, String>
        get() = buildMap { accounts.keys.forEach { libraries[it]?.firstSongCovers?.let(::putAll) } }
    val cloudPlaylistSongs: Map<String, List<RemoteSong>>
        get() = buildMap { orderedAccounts.forEach { libraries[it.key]?.playlistSongs?.let(::putAll) } }
    fun accountMergedSongs(key: MusicAccountKey): List<RemoteSong> =
        libraries[key]?.songs.orEmpty()
    private var mergedOverride by mutableStateOf<List<RemoteSong>?>(null)
    private val mergedLibrarySongs by androidx.compose.runtime.derivedStateOf {
        val sources = orderedAccounts.mapNotNull { libraries[it.key]?.songs?.takeIf { list -> list.isNotEmpty() } }
        // Each account was already de-duplicated on the worker. Reuse the common
        // single-account result; only rebuild a cross-account union when inputs change.
        sources.singleOrNull() ?: sources.flatten().distinctBy { it.recordingKey() }
    }
    var mergedCloudSongs: List<RemoteSong>
        get() = mergedOverride ?: mergedLibrarySongs
        internal set(value) { mergedOverride = value }

    var openedPlaylistKey by mutableStateOf<String?>(null)
        private set
    private var openedPlaylistOwner: MusicAccountKey? = null
    private var playlistDetailRequest = 0

    internal fun updateAccounts(updated: Map<MusicAccountKey, MusicAccount>) {
        if (accounts == updated) return
        if (accounts.keys != updated.keys) mergedOverride = null
        val removed = accounts.keys - updated.keys
        removed.forEach(libraries::remove)
        val invalidated = removed + updated.keys.filter { key ->
            val preservePlayingFeed = isPlaybackOwner && key == account.key && account.sameHomeLogin(updated[key])
            !preservePlayingFeed && updated[key] != accounts[key]
        }
        updated[account.key]?.let { account = it }
        if (invalidated.isNotEmpty()) discoveryPlaylistSongsCache.clear()
        invalidated.forEach { k ->
            platformDiscovery.remove(k)
            qqRecommendFeeds.remove(k)
            qqRecommendLoadingAccounts.remove(k)
            qqWaterfallLoadingAccounts.remove(k)
        }
        if (openedPlaylistOwner in removed) closeCloudPlaylistDetail()
        for ((key, session) in updated) {
            val library = libraries.getOrPut(key) { AccountLibrary(key) }
            if (session != accounts[key]) {
                library.loading = true
                library.merging = false
                library.failed = false
            }
        }
        accounts = updated
    }

    fun playlistAccount(playlist: RemotePlaylist): MusicAccount? = accounts[playlist.accountKey]

    val playlistPlatforms: Set<MusicPlatform>
        get() = accounts.values.mapTo(linkedSetOf()) { it.platform }

    var discoverSettled by mutableStateOf(false)
        private set

    // Browsing another account must not replace the queue callback or its source page.
    // The session retains only the most recent successful remote queue, not every visited home.
    internal var playbackSession by mutableStateOf<androidx.compose.runtime.MutableState<CloudHomeState?>?>(null)
    internal val playingHome: CloudHomeState? get() = playbackSession?.value
    internal val isPlaybackOwner: Boolean get() = playingHome === this
    internal var playingTap: SongLocation? = null
        private set
    internal var playingHeroScroll: Int? = null
        private set
    private val pendingHandler: (Long, Boolean) -> Unit = ::playPendingRemoteSong

    private fun claimPlayback() {
        val oldOwner = playingHome
        if (oldOwner !== this) oldOwner?.releasePlayback()
        playbackSession?.value = this
        app.musicPlayer.onPlayPendingRemoteSong = pendingHandler
    }

    internal fun releasePlayback() {
        if (app.musicPlayer.onPlayPendingRemoteSong === pendingHandler) {
            app.musicPlayer.onPlayPendingRemoteSong = null
        }
        queuePrefetchJob?.cancel()
        playJob?.cancel()
        pendingPlayJob?.cancel()
        radioRefillJob?.cancel()
        radioJob?.cancel()
        activeRadioMode = null
        playingTap = null
        playingHeroScroll = null
        if (isPlaybackOwner) playbackSession?.value = null
    }

    internal suspend fun observePlayback() {
        app.musicPlayer.uiState
            .map { it.songId to it.mode }
            .distinctUntilChanged()
            .collect { (id, _) ->
                if (!isPlaybackOwner) return@collect
                if (id != null) prefetchAfter(id)
                if (id == null || id >= 0L) return@collect
                val remote = pendingRemote[id] ?: return@collect
                RemotePlayStore.record(app, remote, app.musicPlayer.uiState.value.artworkPath)
            }
    }

    /**
     * 点歌单失败的时刻戳：非 0 时 UI 在标题行右侧显示「同步失败」，2.5 秒后淡出。
     * 用户 2026-10-23：这句提示以前独占一个 56dp 的列表项，一出现就把「全部音乐」顶下去。
     */
    var playlistSyncErrorTick by mutableStateOf(0L)
        private set

    var activeRadioMode by mutableStateOf<RadioMode?>(null)
    var radioLoading by mutableStateOf(false)
        private set

    /**
     * 电台「无限不重样」的续杯器。
     *
     * 用户 2026-10-23：8 个 Radio 只能听三四首就没了，酷狗那边是无限的。
     * 进电台先拉首批；播放位置进到队列末尾 3 首以内时，再拉一批**新的**
     * 推荐（概念版推荐流每次都不一样），解析直链后追加到播放队列 —— 只要还在听，
     * 队列就会一直续下去，而且靠 recordingKey 去重不会重样。
     */
    private var radioRefillJob: Job? = null

    private fun startRadioRefill(mode: RadioMode, initialSongs: Set<Long>) {
        radioRefillJob?.cancel()
        radioRefillJob = queueScope.launch(Dispatchers.Main) {
            val tail = RadioTailGate(initialSongs)
            app.musicPlayer.state.collect { state ->
                if (!isPlaybackOwner || activeRadioMode != mode || radioLoading ||
                    state.songId?.let { pendingRemote[it] }?.accountKey != account.key ||
                    !tail.take(state)) return@collect
                try {
                    val more = app.cloudSyncRepository.kugouService.fetchRadioSongs(mode, account)
                        .getOrNull().orEmpty()
                    val queued = pendingRemote.values.map { it.recordingKey() }.toHashSet()
                    val fresh = radioTracks(account.key, more).filter { it.recordingKey() !in queued }.take(10)
                    val prepared = mutableListOf<Song>()
                    // Resolve a short playable window, not ten expiring links at once.
                    for (song in fresh) {
                        currentCoroutineContext().ensureActive()
                        runCatching { prepare(song) }.getOrNull()?.let { prepared += it }
                        if (prepared.size == 3) break
                    }
                    currentCoroutineContext().ensureActive()
                    if (prepared.isNotEmpty() && activeRadioMode == mode) {
                        app.musicPlayer.appendSongs(prepared, expectedQueueSongId = state.songId)
                    }
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // 续杯失败不影响当前播放，下次切歌再试
                }
            }
        }
    }

    private fun canCommitRadio(session: MusicAccount): Boolean =
        session.platform == MusicPlatform.KUGOU && app.authManager.activeAccountKey.value == session.key &&
            session.sameHomeLogin(app.authManager.loggedInAccounts.value[session.key])

    // Preview requests never own the player. Only this explicit user action may claim a queue.
    internal fun playRadio(
        mode: RadioMode, shown: KugouRadioPreview? = null, selectedId: Long? = null,
        refresh: Boolean = false
    ) {
        val session = account
        val visit = app.radioPreviews.visit
        if (!canCommitRadio(session)) return
        if (shown != null && (shown.owner != session.key || shown.mode != mode)) return
        val revision = app.musicPlayer.beginPlaybackRequest()
        val selection = ++selectionRevision
        radioJob?.cancel()
        radioJob = queueScope.launch {
            radioLoading = true
            try {
                val songs = if (refresh) {
                    app.radioPreviews.refresh(session, mode, app.musicPlayer.uiState.value.songId)
                } else {
                    val batch = shown ?: app.radioPreviews.pending(session, mode)
                    batch?.songs ?: radioTracks(session.key,
                        app.cloudSyncRepository.kugouService.fetchRadioSongs(mode, session).getOrNull().orEmpty())
                }
                currentCoroutineContext().ensureActive()
                if (selection != selectionRevision || revision != app.musicPlayer.playbackRequestRevision ||
                    visit != app.radioPreviews.visit || !canCommitRadio(session)) return@launch
                val index = if (selectedId == null) 0 else songs.indexOfFirst { it.transientId() == selectedId }
                if (index in songs.indices) {
                    play(songs, index, keepRadio = true, title = mode.title, origin = PlayingSourceOrigin.Default)
                } else {
                    val message = if (refresh) "${mode.title} 暂未获取到新歌，请稍后重试"
                        else "获取 ${mode.title} 歌曲失败，请稍后重试"
                    com.pocket.tune.ui.components.PocketToast.makeText(app, message, com.pocket.tune.ui.components.PocketToast.LENGTH_SHORT).show()
                }
            } finally {
                if (radioJob == currentCoroutineContext()[Job] || radioJob?.isActive != true) radioLoading = false
            }
        }
    }

    var openedCollectionTitle by mutableStateOf<String?>(null)
    var openedCollectionSongs by mutableStateOf<List<RemoteSong>>(emptyList())
    var openedCollectionLoading by mutableStateOf(false)
    // 用户 2026-10-25：云端歌单详情也复用这组二级页状态 —— kind 区分「发现页专区」
    // （"discovery"，在「为你推荐」页内渲染）和「云端歌单」（"playlist"，在「我的歌单」
    // 页内渲染）；两个页面各自只认领自己的 kind，避免 0/1 两页同时画出详情。
    var openedCollectionKind by mutableStateOf("discovery")
    var openedFromHeroCard by mutableStateOf(false)
        private set
    private var openedDiscoveryPlaylistId: String? = null
    internal var failedDiscoveryPlaylist by mutableStateOf<RemotePlaylist?>(null)
        private set
    var playingDiscoveryPlaylistId by mutableStateOf<String?>(null)
        private set
    var playingDiscoveryPlaylistSongIds by mutableStateOf<Set<Long>>(emptySet())
        private set
    var playingOrigin by mutableStateOf<PlayingSourceOrigin>(PlayingSourceOrigin.Default)
        private set
    internal var attachedScrollNavigation: HomeScrollNavigation? = null
    private val discoveryPlaylistSongsCache = java.util.concurrent.ConcurrentHashMap<String, List<RemoteSong>>()

    internal fun isDiscoveryPlaylistActive(playlistId: String, currentSongId: Long?): Boolean {
        if (playlistId.isBlank() || playingDiscoveryPlaylistId != playlistId) return false
        if (currentSongId == null) return false
        return playingDiscoveryPlaylistSongIds.isEmpty() || currentSongId in playingDiscoveryPlaylistSongIds
    }

    fun openCollection(id: String, title: String) {
        openedFromHeroCard = false
        openedCollectionKind = "discovery"
        openedCollectionTitle = title
        openedCollectionLoading = true
        openedCollectionSongs = emptyList()
        scope.launch {
            val kugou = app.cloudSyncRepository.kugouService
            val list = when (id) {
                "daily" -> if (daily.isNotEmpty()) daily else
                    app.cloudSyncRepository.fetchDailyRecommend(account).getOrDefault(emptyList())
                "private_fm" -> {
                    val dailySongs = if (daily.isNotEmpty()) daily else
                        app.cloudSyncRepository.fetchDailyRecommend(account).getOrDefault(emptyList())
                    if (daily.isEmpty()) daily = dailySongs
                    val personal = kugou.fetchCollectionSongs(id, account).getOrDefault(emptyList())
                    withoutRepeatedRecordings(personal, dailySongs)
                }
                "niche", "pure", "trend", "free" ->
                    kugou.fetchCollectionSongs(id, account).getOrDefault(emptyList())
                else -> emptyList()
            }
            openedCollectionSongs = list
            openedCollectionLoading = false
        }
    }

    fun closeCollection() {
        failedDiscoveryPlaylist = null
        playlistDetailRequest++
        openedPlaylistOwner = null
        openedPlaylistKey = null
        openedDiscoveryPlaylistId = null
        openedFromHeroCard = false
        openedCollectionTitle = null
        openedCollectionSongs = emptyList()
        openedCollectionLoading = false
        openedCollectionKind = "discovery"
    }

    /**
     * 发现页卡片「点进去」的统一入口。
     *
     * 用户 2026-10-23：频道推荐 / 曲风盲盒 / 私人专属好歌 只有「点了就播」，不能进详情。
     * 详情页复用云端歌单那套 `openedCollection*` 状态，所以点进去看到的就是同一套列表。
     */
    fun openRemoteSongs(title: String, songs: List<RemoteSong>, fromHeroCard: Boolean = false) {
        openedDiscoveryPlaylistId = null
        openedFromHeroCard = fromHeroCard
        openedCollectionKind = "discovery"
        openedCollectionTitle = title
        openedCollectionLoading = false
        openedCollectionSongs = songs.distinctBy { it.recordingKey() }
    }

    internal fun playDiscoveryPlaylist(
        playlist: RemotePlaylist,
        origin: PlayingSourceOrigin? = null
    ) {
        val owner = playlistAccount(playlist) ?: discoveryAccount.takeIf { it.platform == playlist.platform } ?: return
        val cached = discoveryPlaylistSongsCache[playlist.homeKey]
        if (!cached.isNullOrEmpty()) {
            play(cached, 0, title = playlist.name, discoveryPlaylistId = playlist.playlistId, origin = origin)
            return
        }
        com.pocket.tune.ui.components.PocketToast.makeText(
            app, "正在加载歌单...", com.pocket.tune.ui.components.PocketToast.LENGTH_SHORT
        ).show()
        queueScope.launch {
            val songs = app.cloudSyncRepository.fetchPlaylistSongs(playlist, owner, recommended = true).getOrNull().orEmpty()
            if (app.authManager.loggedInAccounts.value[owner.key] != owner) return@launch
            if (songs.isNotEmpty()) {
                discoveryPlaylistSongsCache[playlist.homeKey] = songs
                play(songs, 0, title = playlist.name, discoveryPlaylistId = playlist.playlistId, origin = origin)
            } else {
                com.pocket.tune.ui.components.PocketToast.makeText(
                    app, "暂时没有拿到该歌单曲目", com.pocket.tune.ui.components.PocketToast.LENGTH_SHORT
                ).show()
            }
        }
    }

    internal fun openDiscoveryPlaylist(playlist: RemotePlaylist) {
        val owner = playlistAccount(playlist) ?: discoveryAccount.takeIf { it.platform == playlist.platform } ?: return
        closeCollection()
        val request = playlistDetailRequest
        openedPlaylistOwner = owner.key
        openedDiscoveryPlaylistId = playlist.playlistId
        openedCollectionTitle = playlist.name
        val cached = discoveryPlaylistSongsCache[playlist.homeKey]
        if (!cached.isNullOrEmpty()) {
            openedCollectionSongs = if (playlist.isFavoriteList) {
                com.pocket.tune.data.repo.CloudFavoriteStore.filterVisibleFavoriteSongs(app, cached)
            } else {
                cached
            }
            openedCollectionLoading = false
            return
        }
        openedCollectionLoading = true
        scope.launch {
            var result = app.cloudSyncRepository.fetchPlaylistSongs(playlist, owner, recommended = true)
            currentCoroutineContext().ensureActive()
            val activeOwner = app.authManager.loggedInAccounts.value[owner.key] ?: return@launch
            if (playlistDetailRequest != request || openedCollectionKind != "discovery" ||
                openedCollectionTitle != playlist.name) return@launch
            if (result.isFailure && activeOwner != owner) {
                result = app.cloudSyncRepository.fetchPlaylistSongs(playlist, activeOwner, recommended = true)
                currentCoroutineContext().ensureActive()
                if (playlistDetailRequest != request || openedCollectionKind != "discovery" ||
                    openedCollectionTitle != playlist.name ||
                    owner.key !in app.authManager.loggedInAccounts.value) return@launch
            }
            val songs = result.getOrNull().orEmpty()
            if (songs.isNotEmpty()) {
                discoveryPlaylistSongsCache[playlist.homeKey] = songs
            } else if (playlist.platform == MusicPlatform.QQ_MUSIC) {
                failedDiscoveryPlaylist = playlist
            }
            openedCollectionSongs = if (playlist.isFavoriteList) {
                com.pocket.tune.data.repo.CloudFavoriteStore.filterVisibleFavoriteSongs(app, songs)
            } else {
                songs
            }
            openedCollectionLoading = false
        }
    }

    /** 频道卡进详情：优先走频道自己的歌单接口；实在拉不到再用频道名搜一批，别给空白页。 */
    fun openChannel(channel: KugouDataService.KugouChannel) {
        openedFromHeroCard = false
        openedCollectionKind = "discovery"
        // 用户 2026-10-23（歌单同步失败修复文档 Bug E）：以前只用卡片自带的那一首歌，
        // 或者拿频道名去搜索 —— 搜出来的全是无关歌曲。现在走 channel_list_by_id。
        val cached = channel.songs
        openedCollectionTitle = channel.name
        openedCollectionSongs = cached
        openedCollectionLoading = true
        scope.launch {
            val service = app.cloudSyncRepository.kugouService
            val songs = if (channel.channelId.isNotBlank()) {
                service.fetchChannelSongs(channel.channelId, account, 100).getOrNull().orEmpty()
            } else {
                emptyList()
            }
            val resolved = if (songs.isNotEmpty()) songs else if (cached.isNotEmpty()) cached
            else app.cloudSyncRepository.searchSongs("${channel.name} 音乐").take(40)
            if (openedCollectionTitle == channel.name) {
                openedCollectionSongs = resolved
                openedCollectionLoading = false
            }
        }
    }

    // ---- 发现页专区转场（用户 2026-10-24）----
    // 点「云端每日推荐 / 纯音乐专区 / 曲风盲盒」的标题时，不再直接跳二级页，
    // 而是原地盖一层专区面板：页面淡出、专区内容淡入；退出时反向淡出、回到原来的滚动位置。
    data class DiscoverFocus(
        val kind: String,
        val title: String,
        val songs: List<RemoteSong> = emptyList(),
        val tags: List<KugouDataService.KugouStyleTag> = emptyList(),
        val loading: Boolean = false
    )

    var discoverFocus by mutableStateOf<DiscoverFocus?>(null)
        private set

    fun openDiscoverFocus(kind: String, title: String) {
        when (kind) {
            "daily" -> discoverFocus = DiscoverFocus(
                kind = kind,
                title = title,
                songs = daily,
                loading = daily.isEmpty()
            )
            "pure" -> {
                discoverFocus = DiscoverFocus(kind = kind, title = title, loading = true)
                scope.launch {
                    val songs = app.cloudSyncRepository.kugouService
                        .fetchCollectionSongs("pure", account)
                        .getOrNull()
                        .orEmpty()
                    if (discoverFocus?.kind == kind) {
                        discoverFocus = discoverFocus?.copy(songs = songs, loading = false)
                    }
                }
            }
            "tags" -> discoverFocus = DiscoverFocus(
                kind = kind,
                title = title,
                tags = discoverTags,
                loading = discoverTags.isEmpty()
            )
        }
    }

    fun closeDiscoverFocus() {
        discoverFocus = null
    }

    // ---- 频道广场（用户 2026-10-24：频道推荐右边箭头 → 看到很多很多频道）----
    var showChannelDirectory by mutableStateOf(false)
        private set
    var channelTabs by mutableStateOf<List<KugouDataService.ChannelTab>>(emptyList())
        private set
    var channelDirectoryTabId by mutableStateOf("")
        private set
    var channelDirectoryItems by mutableStateOf<List<KugouDataService.KugouChannel>>(emptyList())
        private set
    var channelDirectoryLoading by mutableStateOf(false)
        private set
    private var channelDirectoryPage = 1

    fun openChannelDirectory() {
        showChannelDirectory = true
        // 2026-11-07 用户（乙3 任务1）：重新进入频道广场必须回到默认起始 tab（推荐），
        // 不记住上一次停留的 tab（旧版停在「周榜」再进还在「周榜」）。首次装载
        // （loadChannelTabs）与这里都用同一套「默认 tab」取法，两次进入表现一致。
        // 已停在默认 tab 时不动（内容原样保留，秒开）。
        val defaultTab = channelTabs.firstOrNull { it.dataType == "recommend" }
            ?: channelTabs.firstOrNull()
        when {
            defaultTab != null && channelDirectoryTabId != defaultTab.key -> {
                channelDirectoryTabId = defaultTab.key
                channelDirectoryItems = emptyList()
                channelDirectoryPage = 0
                loadChannelPage(1, defaultTab)
            }
            channelTabs.isEmpty() -> loadChannelTabs()
            channelDirectoryItems.isEmpty() -> loadChannelPage(1)
        }
    }

    fun closeChannelDirectory() {
        showChannelDirectory = false
    }

    fun selectChannelTab(tab: KugouDataService.ChannelTab) {
        // 2026-11-06：tab 唯一身份是 key（id+data_type+name）—— 服务器会把「私藏」「国风」
        // 都发成 tab_id=5，裸用 id 会导致点私藏停在国风上（用户实测 bug）。
        if (channelDirectoryTabId == tab.key) return
        channelDirectoryTabId = tab.key
        channelDirectoryItems = emptyList()
        channelDirectoryPage = 0
        loadChannelPage(1, tab)
    }

    fun loadMoreChannelDirectory() {
        if (channelDirectoryLoading || channelDirectoryTabId.isBlank()) return
        loadChannelPage(channelDirectoryPage + 1)
    }

    private fun loadChannelTabs() {
        channelDirectoryLoading = true
        scope.launch {
            val service = app.cloudSyncRepository.kugouService
            val tabs = service.fetchChannelTabs(account).getOrNull().orEmpty()
            channelTabs = tabs
            // 2026-11-07 用户（乙3 任务1）：默认起始 tab = 「推荐」（本地 tab），与
            // openChannelDirectory 重进时的取法一致；服务器没有推荐类型时退回首 tab。
            val first = tabs.firstOrNull { it.dataType == "recommend" } ?: tabs.firstOrNull()
            if (first != null) {
                channelDirectoryTabId = first.key
                loadChannelPage(1, first)
            } else {
                channelDirectoryLoading = false
            }
        }
    }

    private fun loadChannelPage(page: Int, tab: KugouDataService.ChannelTab? = null) {
        val current = tab ?: channelTabs.firstOrNull { it.key == channelDirectoryTabId } ?: return
        channelDirectoryLoading = true
        scope.launch {
            val service = app.cloudSyncRepository.kugouService
            // 2026-11-06：按 tab 类型分发数据源（对照酷狗 lite 反编译 ChannelMainFragment.qe()）：
            // 「我的」「推荐」是本地 tab；AI（ai_tab）与周榜（tab_id=0）各有专用接口，
            // 塞进 get_channel_list_by_tab 只会回 20002 永远空；其余 tab 原样成对回传
            // tab_id+data_type（私藏/国风 tab_id 同为 5，绝不能拆开传）。
            val items = when {
                current.dataType == "recommend" ->
                    service.fetchChannelSearchRecommend(account, page).getOrNull().orEmpty()
                current.dataType == "mine" ->
                    // 原版「我的」tab：登录显示订阅的频道；匿名/为空时按原版行为回退到
                    // 「全部」热门频道流（原版截图就是这个样子）。
                    if (page <= 1) {
                        val subscribed = service.fetchSubscribedChannels(account).getOrNull().orEmpty()
                        subscribed.ifEmpty {
                            service.fetchChannelSearchRecommend(account, 1).getOrNull().orEmpty()
                                .ifEmpty { service.fetchChannelRecommend(pageSize = 20, account = account).getOrNull().orEmpty() }
                        }
                    } else emptyList()
                current.dataType == "ai_tab" ->
                    service.fetchAiChannels(account, page).getOrNull().orEmpty()
                current.id == "0" ->
                    service.fetchWeekRankChannels(account, page).getOrNull().orEmpty()
                else ->
                    service.fetchChannelList(account, current.id, current.dataType, page).getOrNull().orEmpty()
            }
            if (channelDirectoryTabId != current.key) return@launch
            channelDirectoryItems = if (page <= 1) items
            else (channelDirectoryItems + items).distinctBy { it.channelId.ifBlank { it.name } }
            channelDirectoryPage = page
            channelDirectoryLoading = false
        }
    }

    /** 曲风盲盒进详情：现场按 label_id 拉 40 首，先显示加载态。 */
    fun openTag(tag: KugouDataService.KugouStyleTag) {
        openedCollectionKind = "discovery"
        openedCollectionTitle = tag.name
        openedCollectionSongs = emptyList()
        openedCollectionLoading = true
        scope.launch {
            // 用户 2026-10-23：卡片自带的 song_list 就是官方这个标签的歌，优先直接用；
            // 只有卡片没带歌时才回头单独请求一次（同样按标签过滤），绝不拿大众池兜底。
            val songs = tag.songs.ifEmpty {
                val service = app.cloudSyncRepository.kugouService
                val first = service.fetchTagSongs(tag.id, account, 40).getOrElse { emptyList() }
                if (first.isNotEmpty()) first
                else service.fetchTagSongsByCard(tag.id, account, 40).getOrElse { emptyList() }
            }
            openedCollectionSongs = songs
            openedCollectionLoading = false
            if (songs.isEmpty()) {
                com.pocket.tune.ui.components.PocketToast
                    .makeText(app, "该风格暂时没有拉到歌曲，请稍后再试", com.pocket.tune.ui.components.PocketToast.LENGTH_SHORT)
                    .show()
            }
        }
    }

    suspend fun refreshRecommendations(
        refreshLibrary: Boolean = true,
        manualRefresh: Boolean = false,
        launchWarmUp: Boolean = false
    ) {
        val session = discoveryAccount
        when (session.platform) {
            MusicPlatform.KUGOU -> coroutineScope {
                launch { loadDaily() }
                loadDiscovery()
            }
            MusicPlatform.QQ_MUSIC -> loadQQRecommendFeed(
                session = session,
                isRefresh = manualRefresh || launchWarmUp,
                launchWarmUp = launchWarmUp
            )
            else -> Unit
        }
    }

    private val qqRecommendLoad = Mutex()
    private val qqWaterfallLoad = Mutex()

    /**
     * 用户 2026-12-10：开屏期由 [PocketTuneApp] 预建的实例会先把推荐页整页拉完，
     * 进首页时置 true —— 页面那一次自动刷新就跳过，避免同一份数据请求两遍。
     */
    internal var skipAutoRefreshOnce: Boolean = false

    /**
     * 开屏期实时刷新是否已落定（仅在网络拉取完成并写入最新一批推荐数据或离线回退后置 true，
     * 绝不因读到上个进程遗留的磁盘缓存而提前放行开屏）。
     */
    internal var qqRecommendLaunchSettled by mutableStateOf(false)

    internal fun isQQRecommendInFlight(key: MusicAccountKey = discoveryAccount.key): Boolean =
        qqRecommendLoadingAccounts[key] == true

    private var qqCoverPrefetch: Job? = null

    private fun prefetchQQFeedCoverFiles(feed: QQRecommendFeedState): Job {
        qqCoverPrefetch?.cancel()
        val tasks = launchCovers(feed)
        return scope.launch(Dispatchers.IO) {
            val gate = Semaphore(2)
            tasks.map { (url, face) ->
                async {
                    gate.withPermit {
                        currentCoroutineContext().ensureActive()
                        val tier = if (face) com.pocket.tune.ui.components.CompactBitmapCache
                            else com.pocket.tune.ui.components.ThumbnailBitmapCache
                        try {
                            tier.load(app, url)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // A failed prefetch must not cancel the rest of the feed.
                        }
                        Unit
                    }
                }
            }.awaitAll()
        }.also { qqCoverPrefetch = it }
    }

    private suspend fun loadQQRecommendFeed(
        session: MusicAccount,
        isRefresh: Boolean,
        launchWarmUp: Boolean = false
    ) = qqRecommendLoad.withLock {
        if (discoveryAccount != session) {
            if (launchWarmUp) Snapshot.withMutableSnapshot { qqRecommendLaunchSettled = true }
            return@withLock
        }
        val service = app.cloudSyncRepository.qqMusicService
        val existing = qqRecommendFeeds[session.key]
        val diskCached = if (existing == null) {
            withContext(Dispatchers.IO) { readQQRecommendCache(session.key) }
        } else {
            null
        }
        // 非开屏预热（例如运行时切账号）可用磁盘缓存先兜底首帧；
        // 开屏冷启预热刻意不把上次杀后台前的旧缓存先摆上屏，等全新网络结果落定后再一次性上屏，
        // 避免进首页先显示旧缓存、片刻后又二次刷新的跳变。
        if (!launchWarmUp && existing == null && diskCached != null && diskCached.hasContent && accounts[session.key] == session) {
            qqRecommendFeeds[session.key] = diskCached
            syncQQPlatformDiscoveryIndex(session.key, diskCached)
        }
        qqRecommendLoadingAccounts[session.key] = true
        try {
            val reference = existing ?: diskCached
            val nextRevision = (reference?.refreshRevision ?: 0) + 1
            val categoryPool = listOf(10000000, 165, 167, 168, 166, 14, 6, 15, 218, 136)
            val chosenCats = categoryPool.shuffled().take(2)
            val catOffset1 = if (isRefresh) ((nextRevision % 4) * 10) else 0
            val catOffset2 = if (isRefresh) (((nextRevision + 1) % 3) * 12) else 0
            val feedTimeoutMs = if (launchWarmUp) 2600L else 5500L
            val auxTimeoutMs = if (launchWarmUp) 2200L else 5000L
            val singerTimeoutMs = if (launchWarmUp) 900L else 2500L

            // The feed composer shuffles, deduplicates and merges several potentially large
            // song lists. Read Compose state on Main, but do that work off the first scroll.
            val librarySongs = libraries[session.key]?.songs.orEmpty()
            val composed = withContext(Dispatchers.Default) {
                val rawFeedDef = async {
                    withTimeoutOrNull(feedTimeoutMs) {
                        service.fetchRecommendHomeFeed(
                            account = session,
                            page = 1,
                            direction = 0,
                            shelfNum = 0,
                            cachedShelfIds = reference?.cachedShelfIds.orEmpty(),
                            cachedFeedKeys = reference?.cachedFeedKeys.orEmpty()
                        ).getOrNull()
                    }
                }
                val hotPlaylistsDef = async {
                    withTimeoutOrNull(auxTimeoutMs) {
                        service.fetchDiscoveryPlaylists().getOrNull().orEmpty()
                            .map { it.copy(accountKey = session.key) }
                    }.orEmpty()
                }
                val catPlaylistsDef1 = async {
                    withTimeoutOrNull(auxTimeoutMs) {
                        service.fetchCategoryPlaylists(chosenCats[0], session, limit = 16, offset = catOffset1)
                            .getOrNull().orEmpty()
                    }.orEmpty()
                }
                val catPlaylistsDef2 = async {
                    withTimeoutOrNull(auxTimeoutMs) {
                        service.fetchCategoryPlaylists(chosenCats[1], session, limit = 16, offset = catOffset2)
                            .getOrNull().orEmpty()
                    }.orEmpty()
                }
                val radarDef = async {
                    withTimeoutOrNull(auxTimeoutMs) {
                        service.fetchRadarRecommendSongs(session, page = (nextRevision % 4) + 1)
                            .getOrNull().orEmpty()
                    }.orEmpty()
                }
                val radioDef = async {
                    withTimeoutOrNull(auxTimeoutMs) {
                        service.fetchPersonalRadioSongs(session).getOrNull().orEmpty()
                    }.orEmpty()
                }
                val hotRankDef = async {
                    withTimeoutOrNull(auxTimeoutMs) {
                        service.fetchTopList(if (nextRevision % 2 == 0) 26 else 4)
                            .getOrNull().orEmpty().map { it.copy(accountKey = session.key) }
                    }.orEmpty()
                }
                val risingRankDef = async {
                    withTimeoutOrNull(auxTimeoutMs) {
                        service.fetchTopList(if (nextRevision % 2 == 0) 62 else 27)
                            .getOrNull().orEmpty().map { it.copy(accountKey = session.key) }
                    }.orEmpty()
                }
                val newSongDef = async {
                    withTimeoutOrNull(auxTimeoutMs) {
                        service.fetchDiscoveryNewSongs(5).getOrNull().orEmpty()
                            .map { it.copy(accountKey = session.key) }
                    }.orEmpty()
                }
                val favDef = async {
                    if (librarySongs.isNotEmpty()) librarySongs
                    else withTimeoutOrNull(auxTimeoutMs) {
                        service.fetchPlaylistSongs("201", session, favorite = true).getOrNull().orEmpty()
                            .map { it.copy(accountKey = session.key) }
                    }.orEmpty()
                }

                val rawFeed = rawFeedDef.await()
                val hotPlaylists = hotPlaylistsDef.await()
                val categoryPlaylists = (catPlaylistsDef1.await() + catPlaylistsDef2.await()).distinctBy { it.playlistId }
                val radarSongs = radarDef.await()
                val radioSongs = radioDef.await()
                val hotRank = hotRankDef.await()
                val risingRank = risingRankDef.await()
                val newSongs = newSongDef.await()
                val favSongs = favDef.await()

                val seedPool = (favSongs.shuffled().take(12) + radarSongs + radioSongs + hotRank.take(15))
                    .filter { it.title.isNotBlank() }
                val likeSeed = seedPool.shuffled().firstOrNull()
                val singerCandidate = seedPool.shuffled().firstOrNull { s ->
                    val name = s.artist.split("/", "、", ",").firstOrNull()?.trim().orEmpty()
                    name.length in 2..12 && name != "群星"
                }
                val singerSeedName = singerCandidate?.artist?.split("/", "、", ",")?.firstOrNull()?.trim()
                val singerMid = singerCandidate?.extra?.get("singer_mid").orEmpty()
                val singerSongs = if (singerMid.isNotBlank()) {
                    withTimeoutOrNull(singerTimeoutMs) {
                        service.fetchSingerSongs(singerMid, session).getOrNull().orEmpty()
                    }.orEmpty()
                } else {
                    emptyList()
                }

                val prevSquarePlaylistIds = reference?.modules.orEmpty()
                    .filterIsInstance<QQRecommendModule.SquarePlaylists>()
                    .flatMap { mod -> mod.cards.map { it.playlist.playlistId } }
                    .toSet()
                val prevWaterfallIds = reference?.waterfallItems.orEmpty()
                    .map { it.id }
                    .toSet()
                val prevThreeRowIds = reference?.modules.orEmpty()
                    .filterIsInstance<QQRecommendModule.ThreeRowSongs>()
                    .mapNotNull { mod ->
                        when {
                            mod.key.contains(":everyone:") -> "everyone"
                            mod.key.contains(":melody:") -> "melody"
                            mod.key.contains(":like:") -> "also_like"
                            mod.key.contains(":also:") -> "also_listen"
                            else -> null
                        }
                    }

                QQRecommendComposer.compose(
                    accountKey = session.key,
                    rawFeed = rawFeed,
                    hotPlaylists = hotPlaylists,
                    categoryPlaylists = categoryPlaylists,
                    everyoneSongs = (hotRank + risingRank).distinctBy { it.recordingKey() },
                    melodySongs = (radarSongs + radioSongs + newSongs).distinctBy { it.recordingKey() },
                    likeSeedSong = likeSeed,
                    likeRelatedSongs = (radioSongs + radarSongs + favSongs.shuffled().take(12) + risingRank).distinctBy { it.recordingKey() },
                    singerSeedName = singerSeedName,
                    singerRelatedSongs = (singerSongs + newSongs + hotRank).distinctBy { it.recordingKey() },
                    waterfallExtraSongs = (newSongs + radarSongs + risingRank + hotRank).distinctBy { it.recordingKey() },
                    previousSquareTitle = reference?.lastSquareTitle,
                    previousSquarePlaylistIds = prevSquarePlaylistIds,
                    previousThreeRowKeys = prevThreeRowIds,
                    previousWaterfallIds = prevWaterfallIds,
                    refreshRevision = nextRevision
                )
            }

            currentCoroutineContext().ensureActive()
            if (accounts[session.key] != session) return@withLock
            if (composed.hasContent) {
                Snapshot.withMutableSnapshot {
                    qqRecommendFeeds[session.key] = composed
                    syncQQPlatformDiscoveryIndex(session.key, composed)
                }
                // Bound only the wait, not the image task. Cancelling a blocking HTTP read
                // would otherwise hold the launch coroutine until its socket timeout.
                val covers = prefetchQQFeedCoverFiles(composed)
                if (launchWarmUp) withTimeoutOrNull(450L) { covers.join() }
                writeQQRecommendCache(session, composed)
            } else if (existing == null && diskCached != null && diskCached.hasContent) {
                // 纯离线或接口异常时再优雅回退到磁盘缓存，保证无网状态仍有内容可读。
                Snapshot.withMutableSnapshot {
                    qqRecommendFeeds[session.key] = diskCached
                    syncQQPlatformDiscoveryIndex(session.key, diskCached)
                }
            } else if (existing == null) {
                qqRecommendFeeds[session.key] = QQRecommendFeedState(waterfallHasMore = false)
            }
        } finally {
            qqRecommendLoadingAccounts[session.key] = false
            if (launchWarmUp) {
                Snapshot.withMutableSnapshot { qqRecommendLaunchSettled = true }
            }
        }
    }

    internal fun loadMoreQQWaterfall() {
        val session = discoveryAccount
        if (session.platform != MusicPlatform.QQ_MUSIC) return
        val current = qqRecommendFeeds[session.key] ?: return
        if (!current.waterfallHasMore || qqWaterfallLoadingAccounts[session.key] == true) return
        if (current.waterfallItems.size >= 84) {
            qqRecommendFeeds[session.key] = current.copy(waterfallHasMore = false)
            return
        }
        scope.launch {
            qqWaterfallLoad.withLock {
                val latest = qqRecommendFeeds[session.key] ?: return@withLock
                if (!latest.waterfallHasMore || accounts[session.key] != session) return@withLock
                qqWaterfallLoadingAccounts[session.key] = true
                try {
                    val service = app.cloudSyncRepository.qqMusicService
                    val nextPage = latest.waterfallPage + 1
                    val categoryPool = listOf(10000000, 165, 167, 168, 166, 14, 6, 15, 218, 136)
                    val catId = categoryPool[(nextPage + latest.refreshRevision) % categoryPool.size]
                    val (rawMore, catMore, songsMore) = coroutineScope {
                        val rawDef = async {
                            service.fetchRecommendHomeFeed(
                                account = session,
                                page = nextPage,
                                direction = 1,
                                shelfNum = latest.cachedShelfIds.size.coerceAtLeast(5),
                                cachedShelfIds = latest.cachedShelfIds,
                                cachedFeedKeys = latest.cachedFeedKeys
                            ).getOrNull()
                        }
                        val catDef = async {
                            service.fetchCategoryPlaylists(catId, session, limit = 14, offset = (nextPage - 1) * 10)
                                .getOrNull().orEmpty()
                        }
                        val songDef = async {
                            val radar = service.fetchRadarRecommendSongs(session, page = nextPage + 1).getOrNull().orEmpty()
                            if (radar.isNotEmpty()) radar
                            else service.fetchTopList(listOf(26, 27, 62, 4)[nextPage % 4]).getOrNull().orEmpty()
                                .map { it.copy(accountKey = session.key) }
                        }
                        Triple(rawDef.await(), catDef.await(), songDef.await())
                    }
                    currentCoroutineContext().ensureActive()
                    if (accounts[session.key] != session) return@withLock
                    val existingIds = latest.waterfallItems.map { it.id }.toSet()
                    val rawCards = rawMore?.shelves.orEmpty().flatMap { it.cards }
                    val seedTitles = latest.modules
                        .filterIsInstance<QQRecommendModule.ThreeRowSongs>()
                        .flatMap { it.songs.take(4) }
                        .map { it.title }
                        .distinct()
                    val queuePool = (songsMore +
                        latest.modules.filterIsInstance<QQRecommendModule.ThreeRowSongs>().flatMap { it.songs } +
                        latest.waterfallItems.filterIsInstance<QQWaterfallCard.Song>().map { it.song }
                        ).distinctBy { it.recordingKey() }
                    val appended = QQRecommendComposer.buildWaterfallBatch(
                        accountKey = session.key,
                        rawCards = rawCards,
                        extraPlaylists = catMore,
                        extraSongs = songsMore.shuffled(),
                        queueSongPool = queuePool,
                        seedSongTitles = seedTitles,
                        existingIds = existingIds,
                        targetCount = 12,
                        batchOffset = latest.waterfallItems.size
                    )
                    val mergedItems = latest.waterfallItems + appended
                    val updated = latest.copy(
                        waterfallItems = mergedItems,
                        cachedFeedKeys = (latest.cachedFeedKeys + appended.map { it.feedKey }).distinct().takeLast(120),
                        waterfallPage = nextPage,
                        waterfallHasMore = appended.isNotEmpty() && mergedItems.size < 84
                    )
                    Snapshot.withMutableSnapshot {
                        qqRecommendFeeds[session.key] = updated
                        syncQQPlatformDiscoveryIndex(session.key, updated)
                    }
                } finally {
                    qqWaterfallLoadingAccounts[session.key] = false
                }
            }
        }
    }

    private var lastQuoteBatch: Triple<MusicAccountKey, Int, Int>? = null

    // The lazy grid is composed on approach (also for locate/deep jumps). Fetch at
    // most once per account, feed and page; a quote update must not trigger itself.
    internal fun requestQQWaterfallQuotes(expectedRevision: Int, count: Int) {
        val session = discoveryAccount
        val liveFeed = qqRecommendFeeds[session.key] ?: return
        if (liveFeed.refreshRevision != expectedRevision || liveFeed.waterfallItems.size != count) return
        val batch = Triple(session.key, expectedRevision, count)
        if (lastQuoteBatch == batch) return
        lastQuoteBatch = batch
        scope.launch {
            val snapshot = qqRecommendFeeds[session.key] ?: return@launch
            if (snapshot.refreshRevision != expectedRevision) return@launch
            val missing = snapshot.waterfallItems
                .filterIsInstance<QQWaterfallCard.Song>()
                .filter { it.quote.isBlank() }
                .take(10)
            if (missing.isEmpty()) return@launch
            val service = app.cloudSyncRepository.qqMusicService
            val sem = kotlinx.coroutines.sync.Semaphore(3)
            val resolved = coroutineScope {
                missing.map { card ->
                    async {
                        sem.withPermit {
                            val blurb = service.fetchSongIntroBlurb(card.song, session)
                                ?.trim()
                                ?.trim('“', '”', '"')
                                ?.takeIf { it.length >= 6 }
                            if (blurb != null) card.id to blurb.take(36) else null
                        }
                    }
                }.awaitAll().filterNotNull().toMap()
            }
            if (resolved.isEmpty() || accounts[session.key] != session) return@launch
            val live = qqRecommendFeeds[session.key] ?: return@launch
            if (live.refreshRevision != expectedRevision) return@launch
            val patched = live.waterfallItems.map { item ->
                if (item is QQWaterfallCard.Song && item.quote.isBlank()) {
                    val q = resolved[item.id]
                    if (q != null) item.copy(quote = q) else item
                } else item
            }
            val updated = live.copy(waterfallItems = patched)
            qqRecommendFeeds[session.key] = updated
            writeQQRecommendCache(session, updated)
        }
    }

    private fun syncQQPlatformDiscoveryIndex(key: MusicAccountKey, feed: QQRecommendFeedState) {
        val sections = buildList {
            feed.modules.forEach { mod ->
                when (mod) {
                    is QQRecommendModule.ThreeRowSongs -> add(
                        PlatformDiscoverySection(
                            key = mod.key,
                            title = mod.fullTitle,
                            songs = mod.songs
                        )
                    )
                    is QQRecommendModule.SquarePlaylists -> add(
                        PlatformDiscoverySection(
                            key = mod.key,
                            title = mod.title,
                            playlists = mod.cards.map { it.playlist }
                        )
                    )
                }
            }
            val wfSongs = buildList {
                feed.waterfallItems.forEach { item ->
                    when (item) {
                        is QQWaterfallCard.Song -> add(item.song)
                        is QQWaterfallCard.SongGroup -> addAll(item.songs)
                        is QQWaterfallCard.Playlist -> Unit
                    }
                }
            }
            if (wfSongs.isNotEmpty()) {
                val nick = accounts[key]?.nickname?.trim().orEmpty().ifBlank { "我" }
                add(
                    PlatformDiscoverySection(
                        key = "qq:waterfall",
                        title = "「$nick」的专属乐流",
                        songs = wfSongs
                    )
                )
            }
        }
        platformDiscovery[key] = sections
    }

    private fun readQQRecommendCache(key: MusicAccountKey): QQRecommendFeedState? = runCatching {
        val file = accountCacheFile(key, "qq_recommend")
        if (!file.exists()) return null
        val root = JSONObject(String(AtomicFile(file).readFully(), Charsets.UTF_8))
        if (root.optInt("schema", 1) < 4) return null
        val modulesArr = root.optJSONArray("modules") ?: JSONArray()
        val modules = buildList {
            for (i in 0 until modulesArr.length()) {
                val o = modulesArr.optJSONObject(i) ?: continue
                when (o.optString("kind")) {
                    "square" -> {
                        val cardsArr = o.optJSONArray("cards") ?: continue
                        val cards = buildList {
                            for (c in 0 until cardsArr.length()) {
                                val co = cardsArr.optJSONObject(c) ?: continue
                                val pl = jsonToQQPlaylist(co.optJSONObject("playlist") ?: continue, key) ?: continue
                                add(QQSquarePlaylistCard(pl, co.optString("badge").takeIf { it.isNotBlank() }))
                            }
                        }
                        if (cards.isNotEmpty()) {
                            add(QQRecommendModule.SquarePlaylists(o.optString("key"), o.optString("title"), cards))
                        }
                    }
                    "three_row" -> {
                        val songsArr = o.optJSONArray("songs") ?: continue
                        val songs = (0 until songsArr.length()).mapNotNull { idx ->
                            jsonToQQSong(songsArr.optJSONObject(idx) ?: return@mapNotNull null, key)
                        }
                        if (songs.isNotEmpty()) {
                            add(
                                QQRecommendModule.ThreeRowSongs(
                                    key = o.optString("key"),
                                    prefix = o.optString("prefix"),
                                    bracketed = o.optString("bracketed").takeIf { it.isNotBlank() },
                                    suffix = o.optString("suffix"),
                                    heartEmoji = o.optString("heartEmoji").takeIf { it.isNotBlank() },
                                    songs = songs
                                )
                            )
                        }
                    }
                }
            }
        }
        val wfArr = root.optJSONArray("waterfall") ?: JSONArray()
        val wfItems = buildList {
            for (i in 0 until wfArr.length()) {
                val o = wfArr.optJSONObject(i) ?: continue
                when (o.optString("kind")) {
                    "pl" -> {
                        val pl = jsonToQQPlaylist(o.optJSONObject("playlist") ?: continue, key) ?: continue
                        add(
                            QQWaterfallCard.Playlist(
                                id = o.optString("id"),
                                playlist = pl,
                                typeTag = o.optString("typeTag", "歌单").ifBlank { "歌单" },
                                subtitle = o.optString("subtitle"),
                                favCountText = o.optString("favCount"),
                                feedKey = o.optString("feedKey")
                            )
                        )
                    }
                    "song" -> {
                        val song = jsonToQQSong(o.optJSONObject("song") ?: continue, key) ?: continue
                        val hotKind = runCatching { QQHotTagKind.valueOf(o.optString("hotKind", "NONE")) }
                            .getOrDefault(QQHotTagKind.NONE)
                        add(
                            QQWaterfallCard.Song(
                                id = o.optString("id"),
                                song = song,
                                quote = o.optString("quote"),
                                artistTag = o.optString("artistTag"),
                                hotTag = o.optString("hotTag"),
                                hotTagKind = hotKind,
                                bottomTag = o.optString("bottomTag"),
                                favCountText = o.optString("favCount"),
                                feedKey = o.optString("feedKey")
                            )
                        )
                    }
                    "group" -> {
                        val songsArr = o.optJSONArray("songs") ?: continue
                        val songs = (0 until songsArr.length()).mapNotNull { idx ->
                            jsonToQQSong(songsArr.optJSONObject(idx) ?: return@mapNotNull null, key)
                        }
                        if (songs.size >= 3) {
                            add(
                                QQWaterfallCard.SongGroup(
                                    id = o.optString("id"),
                                    title = o.optString("title"),
                                    songs = songs.take(15),
                                    feedKey = o.optString("feedKey")
                                )
                            )
                        }
                    }
                }
            }
        }
        if (modules.isEmpty() && wfItems.isEmpty()) return null
        val shelfIds = root.optJSONArray("shelfIds")?.let { arr ->
            (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
        }.orEmpty()
        val feedKeys = root.optJSONArray("feedKeys")?.let { arr ->
            (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
        }.orEmpty()
        QQRecommendFeedState(
            modules = modules,
            waterfallItems = wfItems,
            lastSquareTitle = root.optString("lastSquare").takeIf { it.isNotBlank() },
            cachedShelfIds = shelfIds,
            cachedFeedKeys = feedKeys,
            waterfallPage = 1,
            waterfallHasMore = true,
            refreshRevision = root.optInt("rev", 0)
        )
    }.getOrNull()

    private suspend fun writeQQRecommendCache(session: MusicAccount, feed: QQRecommendFeedState) = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject().apply {
                put("schema", 4)
                put("lastSquare", feed.lastSquareTitle.orEmpty())
                put("rev", feed.refreshRevision)
                put("shelfIds", JSONArray().apply { feed.cachedShelfIds.distinct().take(40).forEach { put(it) } })
                put("feedKeys", JSONArray().apply { feed.cachedFeedKeys.distinct().takeLast(80).forEach { put(it) } })
                put("modules", JSONArray().apply {
                    feed.modules.forEach { mod ->
                        when (mod) {
                            is QQRecommendModule.SquarePlaylists -> put(JSONObject().apply {
                                put("kind", "square")
                                put("key", mod.key)
                                put("title", mod.title)
                                put("cards", JSONArray().apply {
                                    mod.cards.forEach { card ->
                                        put(JSONObject().apply {
                                            put("badge", card.badgeText.orEmpty())
                                            put("playlist", qqPlaylistToJson(card.playlist))
                                        })
                                    }
                                })
                            })
                            is QQRecommendModule.ThreeRowSongs -> put(JSONObject().apply {
                                put("kind", "three_row")
                                put("key", mod.key)
                                put("prefix", mod.prefix)
                                put("bracketed", mod.bracketed.orEmpty())
                                put("suffix", mod.suffix)
                                put("heartEmoji", mod.heartEmoji.orEmpty())
                                put("songs", JSONArray().apply {
                                    mod.songs.forEach { put(qqSongToJson(it)) }
                                })
                            })
                        }
                    }
                })
                put("waterfall", JSONArray().apply {
                    feed.waterfallItems.take(24).forEach { item ->
                        when (item) {
                            is QQWaterfallCard.Playlist -> put(JSONObject().apply {
                                put("kind", "pl")
                                put("id", item.id)
                                put("typeTag", item.typeTag)
                                put("subtitle", item.subtitle)
                                put("favCount", item.favCountText)
                                put("feedKey", item.feedKey)
                                put("playlist", qqPlaylistToJson(item.playlist))
                            })
                            is QQWaterfallCard.Song -> put(JSONObject().apply {
                                put("kind", "song")
                                put("id", item.id)
                                put("quote", item.quote)
                                put("artistTag", item.artistTag)
                                put("hotTag", item.hotTag)
                                put("hotKind", item.hotTagKind.name)
                                put("bottomTag", item.bottomTag)
                                put("favCount", item.favCountText)
                                put("feedKey", item.feedKey)
                                put("song", qqSongToJson(item.song))
                            })
                            is QQWaterfallCard.SongGroup -> put(JSONObject().apply {
                                put("kind", "group")
                                put("id", item.id)
                                put("title", item.title)
                                put("feedKey", item.feedKey)
                                put("songs", JSONArray().apply {
                                    item.songs.take(15).forEach { put(qqSongToJson(it)) }
                                })
                            })
                        }
                    }
                })
            }
            writeAccountCache(session, "qq_recommend", root.toString())
        }
    }

    private fun qqPlaylistToJson(pl: RemotePlaylist): JSONObject = JSONObject().apply {
        put("id", pl.playlistId)
        put("name", pl.name)
        put("cover", pl.coverUrl.orEmpty())
        put("count", pl.songCount)
        put("play", pl.playCount)
        put("desc", pl.description)
        put("creator", pl.creatorNickname)
    }

    private fun jsonToQQPlaylist(o: JSONObject, key: MusicAccountKey): RemotePlaylist? {
        val id = o.optString("id")
        val name = o.optString("name")
        if (id.isBlank() || name.isBlank()) return null
        return RemotePlaylist(
            platform = MusicPlatform.QQ_MUSIC,
            playlistId = id,
            name = name,
            coverUrl = o.optString("cover").takeIf { it.isNotBlank() },
            songCount = o.optInt("count"),
            playCount = o.optLong("play"),
            description = o.optString("desc"),
            creatorNickname = o.optString("creator"),
            accountKey = key
        )
    }

    private fun qqSongToJson(s: RemoteSong): JSONObject = JSONObject().apply {
        put("id", s.songId)
        put("title", s.title)
        put("artist", s.artist)
        put("album", s.album)
        put("duration", s.durationMs)
        put("cover", s.coverUrl.orEmpty())
        put("qqId", s.extra["qq_song_id"].orEmpty())
        put("mediaMid", s.extra["media_mid"].orEmpty())
        put("singerMid", s.extra["singer_mid"].orEmpty())
        put("reason", s.extra["rec_reason"].orEmpty())
    }

    private fun jsonToQQSong(o: JSONObject, key: MusicAccountKey): RemoteSong? {
        val id = o.optString("id")
        val title = o.optString("title")
        if (id.isBlank() || title.isBlank()) return null
        return RemoteSong(
            platform = MusicPlatform.QQ_MUSIC,
            songId = id,
            title = title,
            artist = o.optString("artist"),
            album = o.optString("album"),
            durationMs = o.optLong("duration"),
            coverUrl = o.optString("cover").takeIf { it.isNotBlank() },
            extra = buildMap {
                o.optString("qqId").takeIf { it.isNotBlank() }?.let { put("qq_song_id", it) }
                o.optString("mediaMid").takeIf { it.isNotBlank() }?.let { put("media_mid", it) }
                o.optString("singerMid").takeIf { it.isNotBlank() }?.let { put("singer_mid", it) }
                o.optString("reason").takeIf { it.isNotBlank() }?.let { put("rec_reason", it) }
            },
            accountKey = key
        )
    }

    // ─────────────── 发现页（为你推荐）新内容 ───────────────
    // 用户 2026-10-23：原先「为你推荐」下面就是 6 个一模一样的方块，点进去都是列表，
    // 太丑。这里接上酷狗概念版那套匿名可用的发现接口（频道推荐 / 曲风盲盒 /
    // 私人专属好歌 / 概念er新推），让这一页有真正的卡片和真封面可看。
    var discoverChannels by mutableStateOf<List<KugouDataService.KugouChannel>>(emptyList())
        private set
    var discoverTags by mutableStateOf<List<KugouDataService.KugouStyleTag>>(emptyList())
        private set
    var discoverPersonal by mutableStateOf<List<RemoteSong>>(emptyList())
        private set
    var discoverNewSongs by mutableStateOf<List<RemoteSong>>(emptyList())
        private set
    /** 「潮流尝鲜」：新歌池（card_id=5）。以前只作为云端电台小卡存在，主区看不到。 */
    var discoverTrend by mutableStateOf<List<RemoteSong>>(emptyList())
        private set
    /** 宝藏音乐故事 / 喜欢这首歌的TA也喜欢（special_recommend，需登录）。 */
    var discoverStories by mutableStateOf<List<KugouDataService.KugouStory>>(emptyList())
        private set
    /** VIP 专属推荐（card_id=3006）。 */
    var discoverVip by mutableStateOf<List<RemoteSong>>(emptyList())
        private set
    /**
     * 用户 2026-10-24：「喜欢这首歌的TA也喜欢」——card_id 3007/3014/3032，以私人专属好歌的
     * 第一首为种子（`source_mixsong = "<MixSongID>:1"`）。服务端没有种子 / 未登录时会回空，
     * 空的时候整块不渲染，不拿别的歌硬凑。
     */
    var discoverTaste by mutableStateOf<List<RemoteSong>>(emptyList())
        private set
    /** 用户 2026-10-24：「免费听」区块，走 AI 免费听池 `concepts/v1/ai/recommend_song`。 */
    var discoverFree by mutableStateOf<List<RemoteSong>>(emptyList())
        private set

    var threeRowSlots by mutableStateOf(DiscoverThreeRowKind.entries.shuffled())
        private set
    var middleSlots by mutableStateOf(DiscoverMiddleKind.entries.shuffled())
        private set
    /**
     * 曲风盲盒 与 云端电台 之间那两个模块的上下顺序（用户 2026-11-05）：
     * 「免费听」和「喜欢这首歌的TA也喜欢」每次刷新随机谁在上、谁在下，
     * 两者既不固定也不合并，位置恒定占这两个槽。
     */
    var tailSlots by mutableStateOf(listOf(DiscoverTailKind.FREE, DiscoverTailKind.TASTE))
        private set

    /** 概念er新推的服务端标题（自带日期区间，如「概念er新推09.23-10.22」）。 */
    var discoverNewTitle by mutableStateOf("")
        private set
    private var lastConceptNewCard: KugouDataService.DiscoveryCard? = null
    /** 首块随机标题（私人专属好歌 / 潮流尝鲜 / 概念er新推）。 */
    val discoverFirstTitle: String
        get() = when (threeRowSlots.first()) {
            DiscoverThreeRowKind.TREND -> "潮流尝鲜"
            DiscoverThreeRowKind.CONCEPT_NEW -> discoverNewTitle.ifBlank { "概念er新推" }
            DiscoverThreeRowKind.PERSONAL -> "私人专属好歌"
        }
    val discoverFirstTrailing: String
        get() = when (threeRowSlots.first()) {
            DiscoverThreeRowKind.TREND -> "新歌首发"
            DiscoverThreeRowKind.CONCEPT_NEW -> ""
            DiscoverThreeRowKind.PERSONAL -> "专属雷达"
        }
    var discoverSecondTitle by mutableStateOf("潮流尝鲜")
        private set
    var discoverSecondTrailing by mutableStateOf("新歌首发")
        private set
    val hasDiscoveryContent: Boolean
        get() = discoverPersonal.isNotEmpty() || discoverTrend.isNotEmpty() ||
            discoverNewSongs.isNotEmpty() || discoverChannels.isNotEmpty() || discoverTags.isNotEmpty() ||
            discoverVip.isNotEmpty() || discoverStories.isNotEmpty() || discoverTaste.isNotEmpty() ||
            discoverFree.isNotEmpty()

    private val discoveryLoad = Mutex()
    private val dailyLoad = Mutex()

    private suspend fun loadDiscovery() = discoveryLoad.withLock {
        val service = app.cloudSyncRepository.kugouService
        val initialLoad = !discoverSettled
        val numericConceptDates = kotlin.random.Random.nextBoolean()
        val songOrder = if (initialLoad) threeRowSlots else threeRowSlots.reshuffled()
        try {
            coroutineScope {
                val channels = async {
                    service.fetchChannelRecommend(8).getOrNull()
                        ?.distinctBy { it.id }
                        ?.distinctBy { it.name }
                        ?.also { if (initialLoad) discoverChannels = it }
                }
                val tags = async { service.fetchStyleTags(account).getOrNull() }
                val personal = async {
                    service.fetchDiscoveryCard(3001, 30, account).getOrNull()?.songs
                }
                val vip = async { service.fetchDiscoveryCard(3006, 20, account).getOrNull()?.songs }
                val trend = async { service.fetchDiscoveryCard(3005, 20, account).getOrNull()?.songs }
                val news = async {
                    val fresh = service.fetchDiscoveryCard(3101, 20, account).getOrNull()
                    if (fresh != null) lastConceptNewCard = fresh
                    val title = lastConceptNewCard?.let {
                        conceptNewTitle(it.title, it.startDay, it.endDay, numericConceptDates)
                    }
                    fresh?.songs to title
                }
                val stories = async {
                    service.fetchDiscoveryCard(3004, 24, account).getOrNull()?.songs?.mapNotNull { song ->
                        if (song.coverUrl.isNullOrBlank()) return@mapNotNull null
                        KugouDataService.KugouStory(
                            song = song,
                            storyTitle = "MUSIC STORY",
                            quote = song.extra["recComment"].orEmpty(),
                            recommender = song.extra["recUser"].orEmpty(),
                            recommenderAvatar = ""
                        )
                    }?.also { if (initialLoad) discoverStories = it }
                }
                val freeListen = async { service.fetchCollectionSongs("free", account).getOrNull() }
                val taste = async {
                    val tasteSeed = (personal.await() ?: discoverPersonal)
                        .firstOrNull()?.albumAudioId ?: 0L
                    if (tasteSeed > 0L) service.fetchSimilarTasteSongs(tasteSeed, account).getOrNull()
                    else emptyList()
                }

                val usedIds = HashSet<String>()
                fun List<RemoteSong>.uniqueByOrder() = filter { it.songId.isNotBlank() && usedIds.add(it.songId) }

                // Keep the initial placeholders in their chosen slots. Give each rail its metadata
                // in display order so deduplication does not replace a song after its text appears.
                val songRails = songOrder.associateWith { kind ->
                    val songs = when (kind) {
                        DiscoverThreeRowKind.PERSONAL -> personal.await() ?: discoverPersonal
                        DiscoverThreeRowKind.TREND -> trend.await() ?: discoverTrend
                        DiscoverThreeRowKind.CONCEPT_NEW -> {
                            val (freshSongs, title) = news.await()
                            if (initialLoad && title != null) discoverNewTitle = title
                            freshSongs ?: discoverNewSongs
                        }
                    }.uniqueByOrder()
                    if (initialLoad) publishThreeRow(kind, songs)
                    songs
                }
                val vipSongs = (vip.await() ?: discoverVip).uniqueByOrder()
                if (initialLoad) discoverVip = vipSongs

                val newTitle = news.await().second
                val freshChannels = channels.await()
                val freshTags = tags.await()
                val freshTaste = taste.await()?.distinctBy { it.recordingKey() }
                val freshFree = freeListen.await()
                val freshStories = stories.await()

                // A manual refresh publishes its new ordering and data as one state change.
                Snapshot.withMutableSnapshot {
                    if (!initialLoad) {
                        threeRowSlots = songOrder
                        middleSlots = middleSlots.reshuffled()
                    }
                    tailSlots = tailSlots.reshuffled()
                    discoverChannels = freshChannels ?: discoverChannels
                    discoverTags = freshTags ?: discoverTags
                    discoverNewTitle = newTitle ?: discoverNewTitle
                    songRails.forEach { (kind, songs) -> publishThreeRow(kind, songs) }
                    discoverVip = vipSongs
                    discoverTaste = freshTaste ?: discoverTaste
                    discoverFree = freshFree ?: discoverFree
                    discoverStories = freshStories ?: discoverStories
                    discoverSettled = true
                }
            }
        } finally {
            discoverSettled = true
        }
    }

    private fun publishThreeRow(kind: DiscoverThreeRowKind, songs: List<RemoteSong>) {
        when (kind) {
            DiscoverThreeRowKind.PERSONAL -> discoverPersonal = songs
            DiscoverThreeRowKind.TREND -> discoverTrend = songs
            DiscoverThreeRowKind.CONCEPT_NEW -> discoverNewSongs = songs
        }
    }

    private fun <T> List<T>.reshuffled(): List<T> {
        if (size < 2) return this
        val shuffled = shuffled()
        return if (shuffled == this) drop(1) + first() else shuffled
    }

    /**
     * 曲风盲盒「刷新」：只重拉 tag_card_recommend 的 3 个标签。
     *
     * 2026-10-23 用户要求：接口每次调用都会随机换一批标签（实测 5 次 5 组全不同），
     * 所以加刷新按钮成立。只更新 [discoverTags]，不动其它发现区块，避免整页重载。
     */
    suspend fun refreshStyleTags() {
        val service = app.cloudSyncRepository.kugouService
        val fresh = service.fetchStyleTags(account).getOrNull().orEmpty()
        // 用户 2026-10-23：点刷新时封面和文字会「先整个消失、过一会儿再蹦出来」。
        // 根因是拉取失败/为空时也把列表清空了 —— 列表一空，外层 `if (tags.isNotEmpty())`
        // 连整块（含淡出淡入的容器）一起移出构图，看起来就是硬消失。
        // 现在只在真拿到新数据时替换，失败保留旧数据，淡出→淡入就能连上。
        if (fresh.isNotEmpty()) discoverTags = fresh
    }

    // ── 云端歌单磁盘快照（用户 2026-10-24）──
    // 只缓存「轨上展示要用」的字段（名字/封面/数量/id），不缓存歌曲 —— 这与
    // 「云端歌单不落 Room」的约定不冲突：Room 里存的必须是能播的歌，这里只是
    // 让轨道不用干等网络。platform+userId 写进文件名，账号之间互不串。
    private fun accountCacheFile(key: MusicAccountKey, kind: String): File {
        val user = key.userId
        val isSafe = user.length in 1..120 && user.all { it.isLetterOrDigit() || it == '_' || it == '-' }
        val name = if (isSafe) user else "sha256-" + java.security.MessageDigest.getInstance("SHA-256")
            .digest(user.toByteArray()).joinToString("") { "%02x".format(it) }
        val dir = File(app.filesDir, "cloud_ui_cache").apply { mkdirs() }
        return File(dir, "${kind}_${key.platform.name.lowercase()}_$name.json")
    }

    private fun readPlaylistCache(key: MusicAccountKey): List<RemotePlaylist> = runCatching {
        val file = accountCacheFile(key, "playlists")
        if (!file.exists()) return emptyList()
        val arr = JSONArray(String(AtomicFile(file).readFully(), Charsets.UTF_8))
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            val platform = o.optString("platform", key.platform.id)
            if (platform != key.platform.id) return@mapNotNull null
            RemotePlaylist(
                platform = key.platform,
                playlistId = o.optString("id"),
                collectionId = o.optString("cid").takeIf { it.isNotEmpty() },
                name = o.optString("name"),
                coverUrl = o.optString("cover").takeIf { it.isNotEmpty() },
                songCount = o.optInt("count"),
                playCount = o.optLong("play"),
                description = o.optString("desc"),
                creatorNickname = o.optString("creator"),
                isFavoriteList = o.optBoolean("fav"),
                type = o.optInt("type", -1).takeIf { it >= 0 },
                sourceGid = o.optString("sourceGid").takeIf(String::isNotBlank),
                accountKey = key,
                remoteOwnerId = o.optString("ownerId").takeIf(String::isNotBlank)
            )
        }
    }.getOrDefault(emptyList())

    private suspend fun writePlaylistCache(session: MusicAccount, list: List<RemotePlaylist>) = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray()
            for (playlist in list) {
                arr.put(JSONObject().apply {
                    put("id", playlist.playlistId)
                    put("platform", playlist.platform.id)
                    put("cid", playlist.collectionId.orEmpty())
                    put("name", playlist.name)
                    put("cover", playlist.coverUrl.orEmpty())
                    put("count", playlist.songCount)
                    put("play", playlist.playCount)
                    put("desc", playlist.description)
                    put("creator", playlist.creatorNickname)
                    put("fav", playlist.isFavoriteList)
                    put("type", playlist.type ?: -1)
                    put("sourceGid", playlist.sourceGid.orEmpty())
                    put("ownerId", playlist.remoteOwnerId.orEmpty())
                })
            }
            writeAccountCache(session, "playlists", arr.toString())
        }
    }

    private fun parseCachedRemoteSongs(arr: JSONArray, key: MusicAccountKey): List<RemoteSong> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val platform = o.optString("platform", key.platform.id)
            if (platform != key.platform.id) return@mapNotNull null
            RemoteSong(
                platform = key.platform,
                songId = o.optString("id"),
                title = o.optString("title"),
                artist = o.optString("artist"),
                album = o.optString("album"),
                durationMs = o.optLong("duration"),
                coverUrl = o.optString("cover").takeIf { it.isNotEmpty() },
                audioUrl = o.optString("audio").takeIf { key.platform != MusicPlatform.QISHUI && it.isNotEmpty() },
                hash = o.optString("hash"),
                albumAudioId = o.optLong("albumAudioId"),
                extra = if (key.platform == MusicPlatform.QISHUI) {
                    qishuiPlaylistExtras(o.optString("media_type"))
                } else o.optString("albumId").takeIf(String::isNotBlank)?.let { mapOf("albumId" to it) }.orEmpty(),
                accountKey = key
            )
        }

    private fun serializeCachedRemoteSongs(songs: List<RemoteSong>): JSONArray {
        val arr = JSONArray()
        songs.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.songId)
                    put("platform", s.platform.id)
                    put("title", s.title)
                    put("artist", s.artist)
                    put("album", s.album)
                    put("duration", s.durationMs)
                    put("cover", s.coverUrl.orEmpty())
                    if (s.platform == MusicPlatform.QISHUI) {
                        put("media_type", s.extra["media_type"] ?: "track")
                    } else put("audio", s.audioUrl.orEmpty())
                    put("hash", s.hash)
                    put("albumAudioId", s.albumAudioId)
                    put("albumId", s.extra["albumId"].orEmpty())
                }
            )
        }
        return arr
    }

    private fun readMergedSongsCache(key: MusicAccountKey): List<RemoteSong> = runCatching {
        val file = accountCacheFile(key, "merged_songs")
        if (!file.exists()) return emptyList()
        val arr = JSONArray(String(AtomicFile(file).readFully(), Charsets.UTF_8))
        parseCachedRemoteSongs(arr, key)
    }.getOrDefault(emptyList())

    private suspend fun writeMergedSongsCache(session: MusicAccount, songs: List<RemoteSong>) = withContext(Dispatchers.IO) {
        runCatching {
            writeAccountCache(session, "merged_songs", serializeCachedRemoteSongs(songs).toString())
        }
    }

    private fun readPlaylistSongsCache(key: MusicAccountKey): Map<String, List<RemoteSong>> = runCatching {
        val file = accountCacheFile(key, "playlist_songs")
        if (!file.exists()) return emptyMap()
        val obj = JSONObject(String(AtomicFile(file).readFully(), Charsets.UTF_8))
        buildMap {
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val arr = obj.optJSONArray(k) ?: continue
                put(k, parseCachedRemoteSongs(arr, key))
            }
        }
    }.getOrDefault(emptyMap())

    private suspend fun writePlaylistSongsCache(
        session: MusicAccount,
        playlistSongs: Map<String, List<RemoteSong>>
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val obj = JSONObject()
            playlistSongs.forEach { (k, list) ->
                obj.put(k, serializeCachedRemoteSongs(list))
            }
            writeAccountCache(session, "playlist_songs", obj.toString())
        }
    }

    private fun readFirstCoverCache(key: MusicAccountKey): Map<String, String> = runCatching {
        val file = accountCacheFile(key, "first_covers")
        if (!file.exists()) return emptyMap()
        val obj = JSONObject(String(AtomicFile(file).readFully(), Charsets.UTF_8))
        buildMap {
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k)
                if (v.isNotBlank()) put(k, v)
            }
        }
    }.getOrDefault(emptyMap())

    private suspend fun writeFirstCoverCache(session: MusicAccount, covers: Map<String, String>) = withContext(Dispatchers.IO) {
        runCatching {
            val obj = JSONObject()
            covers.forEach { (k, v) -> if (v.isNotBlank()) obj.put(k, v) }
            writeAccountCache(session, "first_covers", obj.toString())
        }
    }

    private suspend fun writeAccountCache(session: MusicAccount, kind: String, content: String) {
        val coroutine = currentCoroutineContext()
        synchronized(CloudCacheWriteLock) {
            coroutine.ensureActive()
            if (app.authManager.loggedInAccounts.value[session.key] != session) return
            val file = AtomicFile(accountCacheFile(session.key, kind))
            val output = file.startWrite()
            try {
                output.write(content.toByteArray(Charsets.UTF_8))
                file.finishWrite(output)
            } catch (error: Exception) {
                file.failWrite(output)
                throw error
            }
        }
    }

    // The adjacent pager tab is composed at launch even when it is invisible. Keep
    // playlist names/covers available for search, but never hydrate two complete JSON
    // song catalogs or crawl every playlist until there is actual catalog demand.
    private val libraryDemand = CompletableDeferred<Unit>()
    private val songCacheReader = Mutex()

    internal fun requestLibrarySongs() {
        if (!libraryDemand.isCompleted) libraryDemand.complete(Unit)
    }

    private suspend fun restoreLibrarySongs(session: MusicAccount, library: AccountLibrary) {
        if (library.songsRestored) return
        songCacheReader.withLock {
            if (library.songsRestored || !isCurrent(session, library)) return
            val (songs, lists) = withContext(Dispatchers.IO) {
                val merged = readMergedSongsCache(library.key)
                currentCoroutineContext().ensureActive()
                merged to readPlaylistSongsCache(library.key)
            }
            if (!isCurrent(session, library)) return
            library.songs = songs
            library.playlistSongs = lists
            library.songsRestored = true
        }
    }

    internal suspend fun awaitLibraryCache(session: MusicAccount) {
        libraryDemand.await()
        libraries[session.key]?.let { restoreLibrarySongs(session, it) }
    }

    internal suspend fun loadAccountLibrary(session: MusicAccount) {
        val library = libraries[session.key] ?: return
        library.loading = true
        library.failed = false
        try {
            if (!library.summaryRestored) {
                val (playlists, covers) = withContext(Dispatchers.IO) {
                    readPlaylistCache(session.key) to readFirstCoverCache(session.key)
                }
                if (!isCurrent(session, library)) return
                library.playlists = playlists
                library.firstSongCovers = covers + library.firstSongCovers
                library.summaryRestored = true
            }
            val result = app.cloudSyncRepository.fetchAccountPlaylists(session)
            currentCoroutineContext().ensureActive()
            if (!isCurrent(session, library)) return
            result.onSuccess { lists ->
                library.playlists = lists.map { it.copy(accountKey = session.key) }.distinctBy { it.homeKey }
                writePlaylistCache(session, library.playlists)
            }.onFailure { error ->
                if (error is CancellationException) throw error
                if (error is QishuiPartialLibrary && session.platform == MusicPlatform.QISHUI) {
                    library.playlists = error.withCache(library.playlists)
                }
                library.failed = true
                android.util.Log.w("CloudHome", "${session.platform.id} library request failed: ${error.javaClass.simpleName}")
            }
        } finally {
            if (isCurrent(session, library)) library.loading = false
        }
        if (!isCurrent(session, library)) return
        libraryDemand.await()
        restoreLibrarySongs(session, library)
        if (!library.failed || library.songs.isEmpty()) loadMergedAccountSongs(session, library)
    }

    fun retryPlaylistAccount(session: MusicAccount) {
        if (libraries[session.key]?.loading != false) return
        requestLibrarySongs()
        scope.launch { loadAccountLibrary(session) }
    }

    private fun isCurrent(session: MusicAccount, library: AccountLibrary): Boolean =
        app.authManager.loggedInAccounts.value[session.key] == session && libraries[session.key] === library

    private suspend fun loadDaily() = dailyLoad.withLock {
        dailyLoading = true
        try {
            app.cloudSyncRepository.fetchDailyRecommend(account).getOrNull()?.let { fresh ->
                daily = fresh.distinctBy { it.songId }
            }
        } finally {
            dailyLoading = false
        }
    }

    fun openCloudPlaylistDetail(playlist: RemotePlaylist) {
        val owner = playlistAccount(playlist) ?: return
        val request = ++playlistDetailRequest
        requestLibrarySongs()
        restoreCloudPlaylistDetail(playlist, emptyList(), loading = true)
        scope.launch {
            val result = app.cloudSyncRepository.fetchPlaylistSongs(playlist, owner)
            // A fast detail reply must not overwrite the other playlists before the
            // old snapshot is restored. The request itself starts without waiting.
            libraries[owner.key]?.let { restoreLibrarySongs(owner, it) }
            currentCoroutineContext().ensureActive()
            if (playlistDetailRequest != request || openedPlaylistKey != playlist.homeKey) return@launch
            if (app.authManager.loggedInAccounts.value[owner.key] != owner) {
                openedCollectionLoading = false
                return@launch
            }
            if (result.isFailure && (playlist.platform == MusicPlatform.KUGOU ||
                    playlist.platform == MusicPlatform.QISHUI || playlist.platform == MusicPlatform.NETEASE)) {
                val previous = libraries[owner.key]?.playlistSongs?.get(playlist.homeKey).orEmpty()
                val cached = (result.exceptionOrNull() as? QishuiPartialSongs)?.withCache(previous) ?: previous
                openedCollectionSongs = if (playlist.isFavoriteList) {
                    com.pocket.tune.data.repo.CloudFavoriteStore.filterVisibleFavoriteSongs(app, cached)
                } else cached
                openedCollectionLoading = false
                playlistSyncErrorTick = System.currentTimeMillis()
                return@launch
            }
            val fetched = result.getOrDefault(emptyList())
            if (playlist.isFavoriteList && fetched.isNotEmpty()) {
                com.pocket.tune.data.repo.CloudFavoriteStore.recordRemoteFavorites(app, fetched)
            }
            val visibleSongs = if (playlist.isFavoriteList) {
                com.pocket.tune.data.repo.CloudFavoriteStore.filterVisibleFavoriteSongs(app, fetched)
            } else {
                fetched
            }
            openedCollectionSongs = visibleSongs
            openedCollectionLoading = false
            libraries[owner.key]?.let { lib ->
                val firstCover = visibleSongs.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl
                val updated = lib.firstSongCovers.toMutableMap()
                if (firstCover != null) updated[playlist.homeKey] = firstCover else updated.remove(playlist.homeKey)
                lib.firstSongCovers = updated
                if (result.isSuccess) {
                    val updatedPlSongs = lib.playlistSongs + (playlist.homeKey to visibleSongs)
                    lib.playlistSongs = updatedPlSongs
                    lib.counts = lib.counts + (playlist.homeKey to visibleSongs.size)
                    writePlaylistSongsCache(owner, updatedPlSongs)
                }
                writeFirstCoverCache(owner, updated)
            }
            if (result.isFailure) playlistSyncErrorTick = System.currentTimeMillis()
        }
    }

    /** Restore the displayed list when jumping back to a playing row. */
    fun restoreCloudPlaylistDetail(playlist: RemotePlaylist, songs: List<RemoteSong>, loading: Boolean = false) {
        if (playlistAccount(playlist) == null) return
        openedPlaylistOwner = playlist.accountKey
        openedPlaylistKey = playlist.homeKey
        openedCollectionKind = "playlist"
        openedCollectionTitle = playlist.name
        openedCollectionSongs = songs
        openedCollectionLoading = loading
    }

    fun closeCloudPlaylistDetail() {
        playlistDetailRequest++
        openedPlaylistOwner = null
        openedPlaylistKey = null
        openedCollectionKind = "discovery"
        openedCollectionTitle = null
        openedCollectionSongs = emptyList()
        openedCollectionLoading = false
    }

    suspend fun loadMergedCloudSongs() = coroutineScope {
        requestLibrarySongs()
        accounts.values.mapNotNull { session ->
            val library = libraries[session.key]?.takeUnless { it.loading } ?: return@mapNotNull null
            async { loadMergedAccountSongs(session, library) }
        }.awaitAll()
        Unit
    }

    // Shared by all connected accounts. Leave bandwidth for the tapped song and visible covers.
    private val playlistRequestLimit = Semaphore(3)

    private suspend fun loadMergedAccountSongs(session: MusicAccount, library: AccountLibrary) {
        if (library.merging || !isCurrent(session, library)) return
        library.merging = true
        try {
            restoreLibrarySongs(session, library)
            if (!isCurrent(session, library)) return
            val playlists = library.playlists
            val results = withContext(Dispatchers.IO) {
                playlists.map { playlist ->
                    async {
                        val result = playlistRequestLimit.withPermit {
                            app.cloudSyncRepository.fetchPlaylistSongs(playlist, session)
                        }
                        playlist to result
                    }
                }.awaitAll()
            }
            currentCoroutineContext().ensureActive()
            if (!isCurrent(session, library)) return
            val succeeded = results.mapNotNull { (pl, result) -> result.getOrNull()?.let { pl to it } }
            succeeded.filter { it.first.isFavoriteList && it.second.isNotEmpty() }.forEach { (_, favSongs) ->
                com.pocket.tune.data.repo.CloudFavoriteStore.recordRemoteFavorites(app, favSongs)
            }
            val complete = succeeded.size == results.size
            val previous = if (complete) emptyList() else library.songs
            val (perPlaylist, merged) = withContext(Dispatchers.Default) {
                val visible = succeeded.associate { (pl, songs) ->
                    val visibleSongs = if (pl.isFavoriteList) {
                        com.pocket.tune.data.repo.CloudFavoriteStore.filterVisibleFavoriteSongs(app, songs)
                    } else {
                        songs
                    }
                    pl.homeKey to visibleSongs
                }
                // Do not flatten and copy the full catalog again on the UI thread.
                val ordered = (visible.values.asSequence().flatten() + previous.asSequence())
                    .distinctBy { it.recordingKey() }.toList()
                visible to ordered
            }
            currentCoroutineContext().ensureActive()
            if (!isCurrent(session, library)) return
            library.counts = perPlaylist.mapValues { it.value.size }
            library.firstSongCovers = perPlaylist.mapNotNull { (homeKey, visibleSongs) ->
                visibleSongs.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl?.let { homeKey to it }
            }.toMap()
            library.playlistSongs = if (complete) perPlaylist else (library.playlistSongs + perPlaylist)
            library.songs = merged
            mergedOverride = null
            if (perPlaylist.isNotEmpty()) {
                writePlaylistSongsCache(session, library.playlistSongs)
            }
            if (complete) {
                writeMergedSongsCache(session, library.songs)
                writeFirstCoverCache(session, library.firstSongCovers)
            }
        } finally {
            if (isCurrent(session, library)) library.merging = false
        }
    }

    fun playMixedLocal(
        localSongs: List<Song>,
        remoteSongs: List<RemoteSong>,
        startIndex: Int,
        playlistId: Long? = null
    ) {
        if (localSongs.isEmpty()) return
        selectionRevision++
        pendingPlayJob?.cancel()
        activeRadioMode = null
        radioRefillJob?.cancel()
        playJob?.cancel()
        queuePrefetchJob?.cancel()
        claimPlayback()
        playingTap = null
        playingHeroScroll = null
        playingOrigin = PlayingSourceOrigin.Default
        playingCollectionTitle = openedCollectionTitle
        playingCollectionSongs = remoteSongs
        playingCollectionKeys = emptyList()
        val inCloudPlaylist = playlistId == null && openedCollectionKind == "playlist" && openedPlaylistKey != null
        playingCollectionKind = if (inCloudPlaylist) "playlist" else "mixed"
        playingCloudPlaylist = if (inCloudPlaylist) playlists.firstOrNull { it.homeKey == openedPlaylistKey } else null
        val index = startIndex.coerceIn(0, localSongs.lastIndex)
        val firstId = localSongs[index].id
        val previewCovers = localSongs.map { it.toQueueCover() } + remoteSongs.map { it.toQueueCover() }
        app.musicPlayer.playQueue(localSongs, index, playlistId, previewCovers = previewCovers)
        if (playlistId == null) app.musicPlayer.setQueueTitle(openedCollectionTitle)
        playJob = queueScope.launch {
            remoteSongs.take(2).chunked(2).forEachIndexed { batchIndex, chunk ->
                val prepared = withContext(Dispatchers.IO) {
                    coroutineScope {
                        chunk.map { song ->
                            async { prepare(song, warmCover = batchIndex < 2) }
                        }.awaitAll()
                    }
                }.filterNotNull()
                if (prepared.isNotEmpty()) {
                    currentCoroutineContext().ensureActive()
                    app.musicPlayer.appendSongs(prepared, expectedQueueSongId = firstId)
                }
            }
        }
    }

    fun play(
        songs: List<RemoteSong>,
        startIndex: Int = 0,
        keepRadio: Boolean = false,
        title: String? = null,
        extraLocal: List<Song> = emptyList(),
        discoveryPlaylistId: String? = null,
        origin: PlayingSourceOrigin? = null
    ) {
        if (songs.isEmpty()) return
        val selection = ++selectionRevision
        pendingPlayJob?.cancel()
        val playerRevision = app.musicPlayer.beginPlaybackRequest()
        val radioSession = account.takeIf { keepRadio }
        // 用户 2026-10-24：播放页顶栏的「全部音乐」就是这么来的 —— 云端队列不落库，
        // 界面拿不到歌单名就退回首歌所属的默认歌单。这里把「这批歌属于哪个专区」传下去。
        val visit = if (keepRadio) app.radioPreviews.visit else null
        val sourceTitle = title ?: openedCollectionTitle
        val resolvedOrigin = origin ?: when {
            openedCollectionKind != "playlist" && openedCollectionTitle != null && (title == null || title == openedCollectionTitle) ->
                PlayingSourceOrigin.DiscoveryDetail(openedCollectionTitle.orEmpty(), songs)
            else -> PlayingSourceOrigin.Default
        }
        val resolvedDiscoveryPlaylistId = discoveryPlaylistId
            ?: if (title == null && openedCollectionKind == "discovery") openedDiscoveryPlaylistId else null
        // 点歌单/搜索/专区时退出电台续杯，避免后台继续往这个队列里续电台歌。
        if (!keepRadio) {
            activeRadioMode = null
            radioRefillJob?.cancel()
        }
        val index = startIndex.coerceIn(0, songs.lastIndex)
        val sourceKeys = songs.map { it.accountKey to it.recordingKey() }
        val selectedId = songs[index].transientId()
        // Snapshot the tap before the URL request: the user may scroll or switch homes while it runs.
        val selectedTap = attachedScrollNavigation?.location?.takeIf {
            it.songId == selectedId && it.discoveryAccount == account.key &&
                (resolvedOrigin is PlayingSourceOrigin.HomeRail ||
                    resolvedOrigin is PlayingSourceOrigin.DiscoveryDetail ||
                    (resolvedOrigin == PlayingSourceOrigin.Default && !keepRadio))
        }
        val heroScroll = if (resolvedOrigin is PlayingSourceOrigin.QQHeroCard)
            attachedScrollNavigation?.qqHeroScrollState?.value else null
        val queue = app.musicPlayer.uiState.value
        val sourceIds = songs.map { it.transientId() }.toHashSet()
        val sameCollection = sourceKeys == playingCollectionKeys && queue.queueCovers.isNotEmpty() &&
            queue.queueCovers.all { it.songId in sourceIds }
        val isPlaylist = openedCollectionKind == "playlist" && openedPlaylistKey != null && (title == null || title == openedCollectionTitle)
        val selectedPlaylist = if (isPlaylist) playlists.firstOrNull { it.homeKey == openedPlaylistKey } else null
        // Keep the still-playing playlist available while the new selection resolves.
        // A failed request must not strand its remaining (not yet resolved) songs.
        fun applyCollection() {
            claimPlayback()
            playingOrigin = resolvedOrigin
            playingTap = selectedTap.takeUnless { isPlaylist || sourceTitle == "全部音乐" }
            playingHeroScroll = heroScroll
            if (resolvedOrigin is PlayingSourceOrigin.QQHeroCard || resolvedOrigin is PlayingSourceOrigin.QQWaterfall ||
                resolvedOrigin is SearchPlayingSource || keepRadio) {
                attachedScrollNavigation?.location = null
            } else if (playingTap != null) {
                attachedScrollNavigation?.location = playingTap
            }
            playingDiscoveryPlaylistId = resolvedDiscoveryPlaylistId
            playingDiscoveryPlaylistSongIds = if (resolvedDiscoveryPlaylistId != null) sourceIds else emptySet()
            if (sameCollection && shuffledSource === playingCollectionSongs) shuffledSource = songs
            playingCollectionSongs = songs
            playingCollectionKeys = sourceKeys
            playingCollectionTitle = sourceTitle
            playingCollectionKind = if (keepRadio) "radio" else if (isPlaylist) "playlist" else "discovery"
            if (keepRadio) {
                activeRadioMode = RadioMode.entries.firstOrNull { it.title == sourceTitle }
                activeRadioMode?.let { station ->
                    app.radioPreviews.accept(account, station, songs)
                    startRadioRefill(station, sourceIds)
                }
            }
            playingCloudPlaylist = selectedPlaylist
        }
        if (sameCollection && app.musicPlayer.state.value.error == null && queue.queueCovers.any { it.songId == selectedId }) {
            applyCollection()
            app.musicPlayer.setQueueTitle(sourceTitle)
            app.musicPlayer.playFromQueue(selectedId)
            return
        }
        playJob?.cancel()
        queuePrefetchJob?.cancel()
        // 用户反馈：点击 VIP 卡片或歌曲没有任何反应，等待十秒才报错。
        // 这里在异步解析前立即给出轻量加载提示，消除无反应假死感。
        com.pocket.tune.ui.components.PocketToast.makeText(app, "正在加载播放...", com.pocket.tune.ui.components.PocketToast.LENGTH_SHORT).show()
        playJob = queueScope.launch {
            // 用户 2026-10-25：点哪首就播哪首 —— 删掉「失败自动连跳 5 首」的连环重试：
            // 跳到别的歌等于偷偷换歌；失败立刻弹「音源获取失败」，想听哪首自己点。
            // 解析只打一次、同一套接口同一音质，成功路径与之前完全一致。
            var failure: Throwable? = null
            val tapped = prepare(songs[index]) { failure = it }
            currentCoroutineContext().ensureActive()
            if (selection != selectionRevision || playerRevision != app.musicPlayer.playbackRequestRevision) return@launch
            if (radioSession != null && (visit != app.radioPreviews.visit || !canCommitRadio(radioSession))) return@launch
            if (tapped == null) {
                showPlaybackFailure(failure)
                app.musicPlayer.notifySongSwitchFailed(selectedId)
                return@launch
            }
            applyCollection()
            if (selectedPlaylist?.isFavoriteList == true) {
                com.pocket.tune.data.repo.CloudFavoriteStore.recordRemoteFavorites(app, songs)
            }
            if (sameCollection) {
                app.musicPlayer.updateRemoteSongAndPlay(tapped)
            } else {
                val fullCovers = songs.indices.asSequence()
                    .map { songs[(index + it) % songs.size] }
                    .distinctBy { it.transientId() }
                    .map { it.toQueueCover() }.toList() + extraLocal.map { it.toQueueCover() }
                shuffledSource = null
                app.musicPlayer.playQueue(listOf(tapped), 0, previewCovers = fullCovers)
            }
            app.musicPlayer.setQueueTitle(sourceTitle)
            if (extraLocal.isNotEmpty()) {
                app.musicPlayer.appendSongs(extraLocal, expectedQueueSongId = tapped.id)
            }
            prefetchAfter(tapped.id)
            // The visible rail and open player already load their actual artwork window.
            // Do not start a second, unrelated full-size decode train on first audio.
        }
    }

    /** 远端歌曲 → 可播放的临时 [Song]；解析失败返回 null。 */
    private suspend fun prepare(song: RemoteSong, warmCover: Boolean = false, onFailure: (Throwable) -> Unit = {}): Song? {
        // ⚠️ 不要用 pay_type 预判能不能播：账号接口（红心/历史）返回的
        // pay_type 经常是 1，但这些歌实际能取到直链。2026-10-23 按 pay_type 过滤后
        // 14 个入口全部「音源获取失败」，就是这里造成的。现在只认「真的解析不出直链」。
        //
        // 用户 2026-10-25：删掉「解析失败后按歌名+歌手再搜一轮、逐个候选换着试」的
        // 阶梯 —— ①连环重试把点歌卡成长时间无反馈的「正在加载播放」；②候选版本可能
        // 是翻唱 / 现场 / 低音质老 rip，换出来的歌跟点的不一致（音质劣化的真正来源）。
        // 现在：一次解析、同一首歌、成败立判。
        val resolved = song
        val registered = app.authManager.loggedInAccounts.value
        val owner = if (song.accountKey != null) {
            registered[song.accountKey] ?: return null
        } else {
            registered[account.key]?.takeIf { it.platform == song.platform }
                ?: registered.values.firstOrNull { it.platform == song.platform }
        }
        val result = app.cloudSyncRepository.resolveAudioUrl(resolved, owner, fallbackAccounts = registered)
        currentCoroutineContext().ensureActive()
        if (song.accountKey != null && app.authManager.loggedInAccounts.value[song.accountKey] != owner) return null
        val url = result.getOrElse { error ->
            if (error is CancellationException) throw error
            onFailure(error)
            return null
        }
        if (url.isBlank()) return null
        resolved.coverUrl?.takeIf { warmCover && it.isNotBlank() }?.let { path ->
            queueScope.launch(Dispatchers.IO) { CoverBitmapCache.load(app, path) }
        }
        currentCoroutineContext().ensureActive()
        val cover = resolved.coverUrl?.let { RemoteCoverStore.peek(it) ?: it }
        val resolvedWithAudio = resolved.copy(audioUrl = url)
        val transient = resolvedWithAudio.toTransientSong(url, cover)
        // 登记负 id，等它真的成为当前曲目时再计一次播放（见类头的 pendingRemote）。
        pendingRemote[transient.id] = resolvedWithAudio
        // 歌词这类功能需要原始平台信息（hash / songId），登记一份按临时 id 反查。
        RemoteSongRegistry.register(transient.id, resolvedWithAudio)
        return transient
    }
}

/**
 * 远端歌曲 → 播放器能吃的 [Song]。
 * id 取负值并带上平台与曲目标识，既不与 Room 自增主键冲突，
 * 也能让"同一个人在队列里"的判定保持一致（同一首重复点播不会变成两条）。
 */
internal fun RemoteSong.transientId(): Long {
    val trackHash = (platform.name + songId).hashCode().toLong()
    val owner = accountKey ?: return -(abs(trackHash) + 1L)
    // Separate Media3 queue entries for the same recording under different credentials.
    val ownerHash = ("${owner.platform.name}:${owner.userId}").hashCode().toLong() and 0x7fff_ffffL
    return -1L - ((ownerHash shl 32) or (trackHash and 0xffff_ffffL))
}

private fun RemoteSong.toTransientSong(audioUrl: String, localCover: String?): Song = Song(
    id = transientId(),
    title = title,
    artist = artist,
    artworkPath = localCover,
    audioPath = audioUrl,
    durationMs = durationMs,
    note = album
)

internal fun RemoteSong.toQueueCover(): QueueCover {
    // Queue previews are constructed synchronously. Resolve disk-only hits later,
    // in the cover loader, not once per track on the input thread.
    val localCover = coverUrl?.let { RemoteCoverStore.peek(it) ?: it }
    return QueueCover(
        songId = transientId(),
        title = title,
        artworkPath = localCover,
        artist = artist,
        durationMs = durationMs
    )
}

internal fun Song.toQueueCover(): QueueCover = QueueCover(
    songId = id,
    title = title,
    artworkPath = artworkPath,
    artist = artist,
    durationMs = durationMs
)

@Composable
fun rememberCloudHomeState(account: MusicAccount?, accounts: Map<MusicAccountKey, MusicAccount>): CloudHomeState? {
    if (account == null) return null
    val app = LocalContext.current.applicationContext as? PocketTuneApp ?: return null
    // Keep the source collector and the lifetime of its UI scope outside the account key.
    // Otherwise a switch cancels its scope, drops the queue and shuffles a fresh recommendation feed.
    val scope = rememberCoroutineScope()
    val playback = remember(app) { mutableStateOf<CloudHomeState?>(null) }
    val owner = playback.value
    val retained = owner?.takeIf { it.account.sameHomeLogin(accounts[it.account.key]) }
    SideEffect {
        if (owner != null && retained == null) owner.releasePlayback()
        if (retained != null && retained.account.key != account.key) retained.updateAccounts(accounts)
    }
    androidx.compose.runtime.DisposableEffect(playback) {
        onDispose { playback.value?.releasePlayback() }
    }
    LaunchedEffect(retained) {
        retained?.observePlayback()
        Unit
    }
    return key(account) {
        // 用户 2026-12-10：开屏期已经由 App 预建并开拉的实例优先接管，
        // 首页首帧的方块轨 / 三行轨 / 专属乐流就是完整数据，不再「先空一片、1 秒后自己刷一下」。
        val state = remember {
            retained?.takeIf { it.account.key == account.key }
                ?: app.takeWarmCloudHome(account)
                ?: CloudHomeState(app, scope, account, accounts)
        }
        val resumedQueueHome = remember { state === retained }
        SideEffect {
            state.playbackSession = playback
            state.updateAccounts(accounts)
        }
        LaunchedEffect(state, state.discoveryAccount.key) {
            // Do not replace the exact feed being located with a new random batch on re-entry.
            if (resumedQueueHome && (state.qqRecommendFeed?.hasContent == true || state.hasDiscoveryContent)) {
                return@LaunchedEffect
            }
            if (state.skipAutoRefreshOnce) {
                state.skipAutoRefreshOnce = false
                // 预热那次还在跑（或已成功）就不重复请求；只有它彻底失败且当前无内容时才补一次。
                val needsRetry = when (state.discoveryAccount.platform) {
                    MusicPlatform.KUGOU -> state.discoverSettled && !state.hasDiscoveryContent
                    MusicPlatform.QQ_MUSIC -> state.qqRecommendLaunchSettled &&
                        !state.isQQRecommendInFlight() && state.qqRecommendFeed?.hasContent != true
                    else -> false
                }
                if (needsRetry) state.refreshRecommendations(refreshLibrary = false)
            } else {
                state.refreshRecommendations(refreshLibrary = false)
            }
            Unit
        }
        for ((id, session) in accounts) {
            key(id) {
                LaunchedEffect(session) { state.loadAccountLibrary(session) }
                // Local fallback can appear even while the metadata request is offline.
                LaunchedEffect(session) { state.awaitLibraryCache(session) }
            }
        }
        state
    }
}

/**
 * 云端歌单轨：登录后出现在「我的歌单」页顶部。
 *
 * 刻意**不**把远端歌单写进 Room —— 列表接口不返回音频直链，落库只会得到一堆
 * `cloud://` 死条目，点开就是"音频无法播放"。这里改成浏览即拉取、点歌现解析直链，
 * 库里永远只有真正能放的东西。
 */
@Composable
fun CloudPlaylistRail(
    playlists: List<RemotePlaylist>,
    loading: Boolean,
    openedId: String?,
    onPick: (RemotePlaylist) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    if (playlists.isEmpty()) {
        if (!loading) return
        // 用户 2026-10-24：加载中先画一条【同几何】的骨架轨（默认封面占位），网络回来后
        // 同一位置换成真歌单、封面交叉淡入 —— 云端歌单从进首页第一帧就占好位，
        // 不再「突然整段出现，把全部音乐顶下去」。骨架与真轨共用同一套尺寸
        // （108dp 卡 + 6dp + 两行文字），高度完全一致，切换零位移。
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(6) { slot ->
                Column(Modifier.width(108.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(18.dp))
                    ) {
                        CoverImage(
                            path = null,
                            modifier = Modifier.fillMaxSize(),
                            corner = 18.dp,
                            placeholderVariant = slot % 6
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        maxLines = 1
                    )
                    Text(
                        text = "",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                        maxLines = 1
                    )
                }
            }
        }
        return
    }
    // 用户 2026-10-23：这条轨滑到两端是硬切的，要像发现页其它轨一样有 26dp 淡化带。
    LazyRow(
        modifier = Modifier.fillMaxWidth().railEdgeFade(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(playlists) { playlist ->
            val opened = playlist.playlistId == openedId
            Column(
                Modifier
                    .width(108.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onPick(playlist) }
                    )
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.onSurface.copy(alpha = if (opened) 0.12f else 0.05f))
                ) {
                    RemoteCover(
                        path = playlist.coverUrl,
                        compact = true,
                        modifier = Modifier.fillMaxSize(),
                        corner = 18.dp
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    fontFamily = com.pocket.tune.ui.theme.aospCjkFontFamily(),
                    fontWeight = if (opened) FontWeight.SemiBold else FontWeight(500),
                    color = if (opened) colors.primary else colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when {
                    playlist.songCount > 0 -> stringResource(R.string.home_song_count, playlist.songCount)
                    playlist.playCount >= 100_000_000L -> String.format("%.1f亿播放", playlist.playCount / 100_000_000.0)
                    playlist.playCount >= 10_000L -> String.format("%.1f万播放", playlist.playCount / 10_000.0)
                    playlist.playCount > 0L -> "${playlist.playCount}播放"
                    playlist.playlistId.startsWith("radio:") && !playlist.remoteOwnerId.isNullOrBlank() -> playlist.remoteOwnerId
                    playlist.playlistId.startsWith("radio:") -> "汽水电台"
                    else -> ""
                }
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                        fontFamily = com.pocket.tune.ui.theme.aospCjkFontFamily(),
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * 远端歌曲列表：一张玻璃卡里 N 行，不画分割线，只靠序号与间距区分。
 * 第 3 页榜单和第 2 页每日推荐共用这一份。
 */
@Composable
fun RemoteSongCard(
    songs: List<RemoteSong>,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    onPlay: (List<RemoteSong>, Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.onSurface.copy(alpha = 0.045f))
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            songs.forEachIndexed { index, song ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onPlay(songs, index) }
                        )
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = (index + 1).toString().padStart(2, '0'),
                        modifier = Modifier.width(24.dp),
                        color = colors.onSurfaceVariant.copy(alpha = 0.65f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                    RemoteCover(
                        path = song.coverUrl,
                        thumbnail = true,
                        modifier = Modifier.size(42.dp),
                        corner = 11.dp,
                        placeholderVariant = com.pocket.tune.ui.components.songCoverPlaceholderVariant(song.transientId())
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (song.artist.isBlank()) song.album else song.artist,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // 用户 2026-10-24：尖角 PlayArrow 三个角太锐，换圆角版。
                    Icon(
                        RoundedPlayArrow,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}


/**
 * 云端专区 / 场景歌单的「横向三行卡片墙」。
 *
 * 用户 2026-10-22 指定照酷狗「发现」页的版式：
 * 每列竖着 3 首，列与列之间横向滑动；单条 = 3:4 竖版封面 + 右侧歌名 / 歌手 / 第三行专辑。
 */
@Composable
fun RemoteSongRail(
    songs: List<RemoteSong>,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    currentSongId: Long? = null,
    isPlaying: Boolean = false,
    onToggleCurrent: () -> Unit = {},
    startInset: Dp = 0.dp,
    endInset: Dp = 0.dp,
    loading: Boolean = false,
    // This rail always draws a 52dp cover, including Kugou's three-row sections.
    thumbnailCovers: Boolean = true,
    onSongSelected: (RemoteSong, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    scrollNavigation: HomeScrollNavigation? = null,
    navigationKey: String? = null,
    onPlay: (List<RemoteSong>, Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val titleStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp)
    val artistStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp)
    val columns = remember(songs) { songs.chunked(3) }
    val reveal = rememberRecommendationReveal(loading && columns.isEmpty())
    val placeholder = reveal.showingPlaceholder
    val railState = rememberLazyListState()
    TrackScrollRail(scrollNavigation, navigationKey, railState)
    val railFling = rememberSnapFlingBehavior(lazyListState = railState, snapPosition = SnapPosition.Start)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columnWidth = (maxWidth - startInset - endInset - 42.dp).coerceAtLeast(200.dp)
        LazyRow(
            state = railState,
            flingBehavior = railFling,
            modifier = Modifier
                .wrapContentWidth(align = Alignment.Start, unbounded = true)
                .requiredWidth(maxWidth + startInset + endInset)
                .offset(x = -startInset)
                .railEdgeFade(28.dp, rightFadeWidth = 24.dp, rightBlurStrength = 0.9f),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            contentPadding = PaddingValues(
                start = startInset,
                end = (maxWidth + endInset - columnWidth).coerceAtLeast(0.dp)
            )
        ) {
            items(maxOf(columns.size, if (placeholder) 3 else 0)) { columnIndex ->
                val column = columns.getOrNull(columnIndex).orEmpty()
                Column(Modifier.width(columnWidth)) {
                    val rowCount = if (placeholder && columnIndex < 3) 3 else column.size
                    repeat(rowCount) { rowIndex ->
                        val song = column.getOrNull(rowIndex)
                        val globalIndex = columnIndex * 3 + rowIndex
                        Row(
                            Modifier.fillMaxWidth()
                                .songReturnHighlight(
                                    scrollNavigation = scrollNavigation,
                                    matches = song != null && scrollNavigation?.highlightIsHeader == false &&
                                        scrollNavigation.highlightCardId == null &&
                                        song.transientId() == scrollNavigation.highlightSongId,
                                    peakScale = 1.07f
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .then(if (song != null) {
                                    Modifier.clickable(
                                        enabled = !placeholder,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        onSongSelected(song, globalIndex, railState.firstVisibleItemIndex, railState.firstVisibleItemScrollOffset)
                                        if (song.transientId() == currentSongId) onToggleCurrent()
                                        else onPlay(songs, globalIndex)
                                    }
                                } else Modifier)
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).drawBehind {
                                    val progress = reveal.alpha
                                    drawRect(colors.surface.copy(alpha = 0.5f * progress))
                                    drawRect(colors.onSurface.copy(alpha = 0.06f * (1f - progress)))
                                }
                            ) {
                                if (song != null) {
                                    val coverModifier = Modifier.fillMaxSize().graphicsLayer { alpha = reveal.alpha }
                                    com.pocket.tune.ui.components.RecommendationCover(
                                        path = song.coverUrl,
                                        modifier = coverModifier,
                                        corner = 10.dp,
                                        thumbnail = thumbnailCovers
                                    )
                                }
                            }
                            Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
                                RecommendationText(
                                    song?.title, titleStyle, colors.onSurface, reveal,
                                    colors.onSurface.copy(alpha = 0.085f), 0.55f, 12.dp
                                )
                                Spacer(Modifier.height(2.dp))
                                RecommendationText(
                                    song?.let { it.artist.ifBlank { it.album } }, artistStyle, colors.onSurfaceVariant, reveal,
                                    colors.onSurface.copy(alpha = 0.05f), 0.3f, 9.dp
                                )
                            }
                            if (song != null) {
                                Icon(
                                    RoundedPlayArrow,
                                    contentDescription = null,
                                    tint = colors.onSurfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.size(18.dp).graphicsLayer { alpha = reveal.alpha }
                                )
                            } else {
                                Spacer(Modifier.width(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 横滑轨道的左右「淡化带」。
 *
 * 用户 2026-10-23：云端歌单这条轨滑到两端是硬切的，要像发现页其它轨那样有 26dp 渐隐。
 * 实现与 `HomePagerSection.kt` 里那份一致 —— 那边是 private，跨文件用不了，这里放一份同款。
 *
 * 用户 2026-11-03：三行式歌区（私人专属好歌 / 概念er新推 / 潮流尝鲜 / 免费听，以及
 * 点进专区后的二级页）的两端材质还是老版「纯 DstIn 透明渐变」，而 HomePagerSection 里
 * VIP专属推荐 / 频道推荐那条轨早已升级成 edgeBlur 高斯模糊淡化带，两份实现早已分家 ——
 * 用户要求把三行式轨换成和 VIP专属推荐 / 频道推荐一致的「模糊的淡化带」。这里把本份
 * API 33+ 用 edgeBlur（extent = fadeWidth + 12dp），旧系统回退为 DstIn 渐变。
 * 三行歌曲轨单独把右侧宽度设为 24dp、模糊强度设为 90%；左侧及本文件其他轨不变。
 *
 * 注意别给它加 alpha —— `DstIn` 会拿蒙版的透明度去乘内容，加一层 alpha 会把中间的
 * 字一起压淡。
 */

private fun Modifier.railEdgeFade(
    fadeWidth: Dp = 26.dp,
    rightFadeWidth: Dp = fadeWidth,
    rightBlurStrength: Float = 1f
): Modifier = this
    .edgeBlur(
        horizontal = true,
        extent = fadeWidth + 12.dp,
        rightExtent = rightFadeWidth + 12.dp,
        // 2026-11-06：edgeBlur 的左右强度改成绘制期 lambda（供滚动感知淡化带用），
        // 这里把定值强度包成恒定 lambda，行为不变。
        rightStrength = { rightBlurStrength },
        // 2026-12-10：横轨只有两端要糊，中间直绘。
        bandOptimized = true
    )
    .then(
        if (android.os.Build.VERSION.SDK_INT < 33) {
            Modifier
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val fadePx = fadeWidth.toPx()
                    val rightFadePx = rightFadeWidth.toPx()
                    val w = size.width
                    if (w <= fadePx + rightFadePx) return@drawWithContent
                    val fraction = fadePx / w
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0f to Color.Transparent,
                            fraction to Color.Black,
                            (1f - rightFadePx / w) to Color.Black,
                            1f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        } else Modifier
    )

/**
 * 「概念er新推」标题拼装（用户 2026-11-05 反馈后重写）。
 *
 * 服务端 `card_title` 自身通常已带一段 `10.06-11.04` 形式的日期，而 `start_day` / `end_day`
 * 给的是 `10月06日` / `11月04日`，旧实现直接两段都拼上去，于是同一段日期以两种写法
 * 各出现一次，标题长到溢出。现在：先把 title 里已有的日期切掉，只保留一段日期，
 * 且两种写法随机取一种（每次进应用 / 刷新都可能不同，不会同时出现）。
 */
private fun conceptNewTitle(rawTitle: String, startDay: String, endDay: String, numericDates: Boolean): String {
    val dateInTitle = Regex(
        """(\d{1,2}\s*[.\-/月]\s*\d{1,2}\s*日?)\s*[-–—~～至]\s*(\d{1,2}\s*[.\-/月]\s*\d{1,2}\s*日?)"""
    )
    val titleRange = dateInTitle.find(rawTitle)
    val base = rawTitle.replace(dateInTitle, " ").replace(Regex("\\s+"), " ").trim()
        .ifBlank { "概念er新推" }
    val start = monthDayOf(startDay) ?: titleRange?.groupValues?.get(1)?.let(::monthDayOf)
    val end = monthDayOf(endDay) ?: titleRange?.groupValues?.get(2)?.let(::monthDayOf)
    if (start == null || end == null) return base
    val pattern = if (numericDates) "%02d.%02d-%02d.%02d" else "%02d月%02d日-%02d月%02d日"
    val range = pattern.format(java.util.Locale.ROOT, start.first, start.second, end.first, end.second)
    return "$base $range"
}

/** 从 `10.06` / `10月06日` / `10-06` 之类的字符串里取出 (月, 日)；取不到就回 null。 */
private fun monthDayOf(raw: String): Pair<Int, Int>? {
    val m = Regex("""(\d{1,2})\s*[.\-/月]\s*(\d{1,2})""").find(raw.trim()) ?: return null
    val month = m.groupValues[1].toIntOrNull() ?: return null
    val day = m.groupValues[2].toIntOrNull() ?: return null
    if (month !in 1..12 || day !in 1..31) return null
    return month to day
}
