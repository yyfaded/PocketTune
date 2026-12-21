package com.pocket.tune.player

import android.content.Context
import android.content.Intent
import android.app.PendingIntent
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.source.ShuffleOrder
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.pocket.tune.island.MusicIslandEqualizer
import com.pocket.tune.island.MusicIslandMedia
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.MainActivity
import com.pocket.tune.data.repo.QueueSnapshot
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import androidx.media3.common.PlaybackException
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.RemoteSongRegistry
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive

/**
 * 唯一的播放服务（R2 既有设施的延续实现）：
 * 后台播放 / 锁屏控制 / 通知栏控制 / 三种播放模式 / 队列恢复 都从这里提供。
 * 不存在第二套播放器；UI 只通过 MusicPlayer(MediaController) 与本服务通信。
 */
class MusicService : MediaSessionService() {

    companion object {
        const val CMD_SET_MODE = "com.pocket.tune.SET_MODE"
        const val CMD_REFRESH_METADATA = "com.pocket.tune.REFRESH_METADATA"
        const val EXTRA_MODE = "mode"
        const val EXTRA_MODE_REQUEST_ID = "modeRequestId"
        const val EXTRA_SONG_ID = "songId"
        const val EXTRA_SHUFFLE_SLOT = "shuffleSlot"
        const val EXTRA_SHUFFLE_EPOCH = "shuffleEpoch"
        // 2026-11-07 用户：暂停状态下切歌（滑动/点卡）严禁自动起播 —— 带此 extra 的
        // CMD_PLAY_SONG 只换歌不播，保持原本的播放/暂停状态。
        const val EXTRA_PRESERVE_PAUSE = "preservePause"
        const val CMD_NEXT_CYCLE = "com.pocket.tune.NEXT_CYCLE"
        const val CMD_PREV_CYCLE = "com.pocket.tune.PREV_CYCLE"
        const val CMD_PLAY_SONG = "com.pocket.tune.PLAY_SONG"
        const val CMD_PLAY_RESOLVED_REMOTE = "com.pocket.tune.PLAY_RESOLVED_REMOTE"
        const val CMD_PLACE_REMOTE_AFTER = "com.pocket.tune.PLACE_REMOTE_AFTER"
        const val EXTRA_REMOTE_TITLE = "remoteTitle"
        const val EXTRA_REMOTE_ARTIST = "remoteArtist"
        const val EXTRA_REMOTE_ARTWORK = "remoteArtwork"
        const val EXTRA_REMOTE_AUDIO = "remoteAudio"
        const val EXTRA_REMOTE_DURATION = "remoteDuration"
        const val EXTRA_REMOTE_ANCHOR = "remoteAnchor"
        const val EXTRA_REMOTE_EXPECTED_CURRENT = "remoteExpectedCurrent"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    private lateinit var exoPlayer: ExoPlayer
    private var currentMode = PlayMode.SEQUENTIAL
    private var currentOrder: IntArray = IntArray(0)
    private var identityOrder: IntArray = IntArray(0)
    private var persistJob: Job? = null
    private var queueIds: List<Long> = emptyList()
    private var queueIndexById: Map<Long, Int> = emptyMap()
    private var lastModeRequestId = 0L
    private var shufflePlan: ShufflePlaybackPlan? = null
    private var appliedShuffleCycle: Int? = null
    private var shuffleEpoch = 0L
    private var advancingShuffleCycle = false
    private var streamRetryJob: Job? = null
    private var retriedSongId: Long? = null
    private var consecutivePlaybackErrors = 0
    private var playbackSuccessResetJob: Job? = null

    /**
     * 控制器发来 setMediaItems（playQueue / loadQueue / 队列恢复）= 队列重置。
     * ⚠️ 0.9.117 修"点歌单里的第 6 首，自动往后跳了三四首"：重放【同一份歌单】时
     * onTimelineChanged 看到歌曲列表没变会跳过 rebuildOrder，旧的随机游标还停在
     * 几首歌之前 —— 随后确认回调把游标解析到"被点歌曲未来最近的那一场"，一跳
     * 就是好几格，短歌很快播完还会把这段距离连环滑出来。队列重置必须强制作废
     * 旧计划（epoch+1），与歌曲列表是否变化无关。
     */
    private var pendingQueueReset = false
    private var applyingOwnShuffleOrder = false

    /**
     * 真频谱律动条的数据源：挂在 ExoPlayer 音频管线里的 PCM 分析器（直通不改声音）。
     * 不需要 RECORD_AUDIO 权限 —— 之前用系统 Visualizer 要录音权限，用户拒绝授权就拿不到
     * 频谱、律动条只能躺平（2026-10-04 用户手机实况），所以整个换成管线自采。
     */
    private val spectrumTap = SpectrumTapProcessor {
        (application as PocketTuneApp).hasVisibleActivity || MusicIslandMedia.needsSpectrum
    }
    private val musicIslandEqualizer = MusicIslandEqualizer()

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    /** 上一次媒体项过渡时的歌曲 ID：识别"REPEAT 过渡但歌没变"的整圈重播（见监听器）。 */
    private var lastTransitionSongId: Long? = null

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            musicIslandEqualizer.apply(audioSessionId, (application as PocketTuneApp).musicIslandStore.state.value)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // Network streams also need Wi-Fi kept available on older devices with
            // aggressive screen-off power management; local files need only CPU wake.
            val scheme = mediaItem?.localConfiguration?.uri?.scheme
            exoPlayer.setWakeMode(if (scheme == "http" || scheme == "https") C.WAKE_MODE_NETWORK else C.WAKE_MODE_LOCAL)
            val newSongId = mediaItem?.mediaId?.toLongOrNull()
            if (newSongId != lastTransitionSongId) clearStreamRetry()
            // 「同一首歌整圈重播」：REPEAT 过渡且歌曲没变（单歌队列的顺序循环 /
            // 单曲循环）→ 给首页封面条发一个节拍，让它照样往左滚一格（2026-10-16）。
            // 多歌队列的整圈是换歌（songId 会变），由 UI 的 songId 效应驱动，不发这里。
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT &&
                newSongId != null && newSongId == lastTransitionSongId
            ) {
                PlaybackOrderBus.publishTrackRepeat(newSongId)
                com.pocket.tune.easteregg.LoopEasterEggTracker.onTrackRepeat(
                    context = this@MusicService,
                    songId = newSongId,
                    title = mediaItem?.mediaMetadata?.title?.toString().orEmpty(),
                    artist = mediaItem?.mediaMetadata?.artist?.toString(),
                    audioPath = mediaItem?.localConfiguration?.uri?.toString()
                )
            } else if (newSongId != null && newSongId != lastTransitionSongId) {
                com.pocket.tune.easteregg.LoopEasterEggTracker.onTrackSwitched(newSongId)
            }
            lastTransitionSongId = newSongId
            if (pendingQueueReset) {
                // 时间线回调通常先到并已重建；走到这里说明歌曲列表没变、重建还没发生，
                // 必须在解析点击位置之前作废旧计划 —— 重建后游标恰好落在被点歌曲这一场，
                // followMedia 立即命中（index == mediaIndex），绝不连跳数格。
                pendingQueueReset = false
                refreshQueueIds()
                rebuildOrder(keepCurrent = true)
            }
            val index = exoPlayer.currentMediaItemIndex
            // Media3 may deliver the transition before the timeline callback. A constant-time
            // check of the current item catches that ordering without scanning every song on
            // every normal transition.
            if (queueIds.size != exoPlayer.mediaItemCount ||
                queueIds.getOrNull(index) != mediaItem?.mediaId?.toLongOrNull()
            ) {
                refreshQueueIds()
                rebuildOrder(keepCurrent = true)
            }
            shufflePlan?.takeIf { it.count == queueIds.size }?.let {
                val previousSlot = it.currentSlot
                it.followMedia(index, automatic = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
                if (it.currentSlot != previousSlot && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    publishShuffleTransition(previousSlot, it.currentSlot, automatic = true)
                }
                if (appliedShuffleCycle != it.currentCycle) {
                    currentOrder = it.order
                    appliedShuffleCycle = it.currentCycle
                    applyCurrentOrderToPlayer()
                }
                publishPlaybackOrder()
            }
            mediaItem?.mediaId?.toLongOrNull()?.let { id ->
                serviceScope.launch { (application as PocketTuneApp).repository.markPlayed(id) }
            }
            persistQueueSnapshot()
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            // Media3 reports our shuffle-order installation as a timeline change too. Its
            // media items are unchanged. Local source updates may change duration but not this
            // app's queue IDs/covers; replaceMediaItem reports PLAYLIST_CHANGED instead.
            // A pending controller reset still takes precedence over both shortcuts.
            if (!pendingQueueReset &&
                (applyingOwnShuffleOrder || reason == Player.TIMELINE_CHANGE_REASON_SOURCE_UPDATE)
            ) return
            val changed = refreshQueueIds()
            if (changed) {
                pendingQueueReset = false
                rebuildOrder(keepCurrent = true)
            } else if (pendingQueueReset) {
                pendingQueueReset = false
                rebuildOrder(keepCurrent = true)
            }
            if (changed) persistQueueSnapshot()
            // Also covers replaceMediaItem: metadata can change while IDs and count stay equal.
            PlaybackOrderBus.publishQueueContentChanged()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState != Player.STATE_ENDED) advancingShuffleCycle = false
            if (playbackState == Player.STATE_ENDED && currentMode == PlayMode.SHUFFLE && exoPlayer.playWhenReady && !advancingShuffleCycle) {
                startNextShuffleCycle()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            persistQueueSnapshot()
            playbackSuccessResetJob?.cancel()
            playbackSuccessResetJob = null
            if (isPlaying) {
                val playingSongId = exoPlayer.currentMediaItem?.mediaId
                playbackSuccessResetJob = serviceScope.launch {
                    // A short, uninterrupted playback confirms the item is usable. Keep the
                    // failure count across quick error/skip transitions, but let later errors
                    // start a fresh run after the user has actually heard a track.
                    delay(5_000)
                    if (exoPlayer.isPlaying && exoPlayer.currentMediaItem?.mediaId == playingSongId) {
                        clearStreamRetry()
                        consecutivePlaybackErrors = 0
                    }
                }
            }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            playbackSuccessResetJob?.cancel()
            playbackSuccessResetJob = null
            if (retryRemoteStream(error)) return
            handleUnplayable(error)
        }

        private fun handleUnplayable(error: androidx.media3.common.PlaybackException) {
            val queueSize = exoPlayer.mediaItemCount
            if (queueSize <= 0) return

            if (consecutivePlaybackErrors + 1 >= queueSize) {
                consecutivePlaybackErrors = queueSize
                exoPlayer.pause()
                android.util.Log.e("MusicService", "Playback stopped after every queued item failed", error)
                return
            }

            consecutivePlaybackErrors++
            android.util.Log.w(
                "MusicService",
                "Skipping unplayable item (${consecutivePlaybackErrors}/$queueSize): ${exoPlayer.currentMediaItem?.mediaId}",
                error
            )
            // Reuse the exact order shown by the queue/cover wall. Prepare is forced here so
            // an error recovery cannot leave the old source attached while metadata advances.
            stepToRelative(1, forcePrepare = true)
        }

        // A prefetched or paused stream may expire before the next HTTP read.
        // Resolve once per failure run, preserving the queue, position and pause state.
        private fun retryRemoteStream(error: androidx.media3.common.PlaybackException): Boolean {
            when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> Unit
                else -> return false
            }
            val item = exoPlayer.currentMediaItem ?: return false
            val id = item.mediaId.toLongOrNull() ?: return false
            if (id == retriedSongId) return false
            val uri = item.localConfiguration?.uri ?: return false
            if (uri.scheme != "https" && uri.scheme != "http") return false
            val app = application as PocketTuneApp
            val song = if (id > 0) {
                com.pocket.tune.data.repo.SavedRemoteSongStore.find(app, id)
            } else {
                RemoteSongRegistry.forTransientId(id)?.takeIf { remote ->
                    when (remote.platform) {
                        MusicPlatform.KUGOU -> true
                        MusicPlatform.NETEASE -> remote.accountKey != null
                        MusicPlatform.QISHUI -> remote.accountKey != null && remote.extra["qishui_library"] == "1"
                        else -> false
                    }
                }
            } ?: return false
            val key = song.accountKey
            val owner = key?.let { app.authManager.loggedInAccounts.value[it] }
            if (key != null && owner == null) return false
            val revision = app.musicPlayer.playbackRequestRevision
            retriedSongId = id
            streamRetryJob = serviceScope.launch {
                val url = try {
                    app.cloudSyncRepository.resolveAudioUrl(song, owner, failedStream = uri.toString()).getOrNull()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                if (app.musicPlayer.playbackRequestRevision != revision ||
                    (key != null && app.authManager.loggedInAccounts.value[key] != owner) ||
                    exoPlayer.currentMediaItem != item || exoPlayer.playerError == null) return@launch
                if (url.isNullOrBlank()) {
                    handleUnplayable(error)
                    return@launch
                }
                val index = exoPlayer.currentMediaItemIndex
                val position = exoPlayer.currentPosition.coerceAtLeast(0L)
                RemoteSongRegistry.register(id, song.copy(audioUrl = url))
                val extras = Bundle(item.mediaMetadata.extras ?: Bundle.EMPTY).apply {
                    putLong(REMOTE_RESOLVED_AT, android.os.SystemClock.elapsedRealtime())
                }
                val metadata = item.mediaMetadata.buildUpon().setExtras(extras).build()
                exoPlayer.replaceMediaItem(index, item.buildUpon().setUri(url).setMediaMetadata(metadata).build())
                exoPlayer.seekTo(index, position)
                exoPlayer.prepare()
            }
            return true
        }

        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            // 单曲循环 / 单歌队列的顺序循环时，ExoPlayer 可能不发媒体项过渡（还是同一项），
            // 但每次绕回都会报 AUTO_TRANSITION 的位置不连续 —— 靠"同一项 + 位置回到 0"
            // 兜住「整圈重播」节拍（2026-10-16）。成了换歌的绕回（多歌队列尾→首）项号会变，
            // 由 UI 的 songId 效应驱动滚动，这里不发（避免滚两格）。
            if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION &&
                newPosition.mediaItemIndex == oldPosition.mediaItemIndex &&
                newPosition.positionMs == 0L
            ) {
                val id = newPosition.mediaItem?.mediaId?.toLongOrNull()
                if (id != null && id == lastTransitionSongId) {
                    PlaybackOrderBus.publishTrackRepeat(id)
                    com.pocket.tune.easteregg.LoopEasterEggTracker.onTrackRepeat(
                        context = this@MusicService,
                        songId = id,
                        title = newPosition.mediaItem?.mediaMetadata?.title?.toString().orEmpty(),
                        artist = newPosition.mediaItem?.mediaMetadata?.artist?.toString(),
                        audioPath = newPosition.mediaItem?.localConfiguration?.uri?.toString()
                    )
                }
            }
            persistQueueSnapshot()
        }
    }

    override fun onCreate() {
        super.onCreate()
        // 频谱分析器挂在音频 sink 的处理链上：PCM 顺路抄去算频谱，声音原样输出。
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink =
                DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(spectrumTap))
                    .build()
        }
        exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, false)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        // Keep shuffle off until rebuildOrder installs the exact order used by the cover wall.
        exoPlayer.shuffleModeEnabled = false
        exoPlayer.repeatMode = Player.REPEAT_MODE_ALL
        exoPlayer.addListener(playerListener)
        serviceScope.launch {
            (application as PocketTuneApp).musicIslandStore.state.collect { settings ->
                musicIslandEqualizer.apply(exoPlayer.audioSessionId, settings)
            }
        }
        serviceScope.launch {
            while (kotlinx.coroutines.currentCoroutineContext().isActive) {
                delay(5000)
                if (exoPlayer.isPlaying) persistQueueSnapshot()
            }
        }
        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setCallback(SessionCallback())
            .setSessionActivity(PendingIntent.getActivity(
                this, 0,
                Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            ))
            .build()
        // Register as soon as the service is created, so Media3 can publish the
        // platform session/notification independently of the UI controller.
        addSession(checkNotNull(mediaSession))
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        musicIslandEqualizer.close()
        SpectrumBus.clear()
        PlaybackOrderBus.clear()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    // ---------- 播放顺序管理 ----------

    /** Consume the already-previewed round. Never draw a different song at the boundary. */
    private fun startNextShuffleCycle() {
        val plan = shufflePlan ?: return
        advancingShuffleCycle = true
        moveToShuffleSlot((plan.currentCycle + 1) * plan.count, automatic = true)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    private fun moveToShuffleSlot(slot: Int, automatic: Boolean = false, forcePrepare: Boolean = false) {
        val plan = shufflePlan ?: return
        val previousSlot = plan.currentSlot
        plan.moveTo(slot)
        if (slot != previousSlot) publishShuffleTransition(previousSlot, slot, automatic)
        if (appliedShuffleCycle != plan.currentCycle) {
            currentOrder = plan.order
            appliedShuffleCycle = plan.currentCycle
            applyCurrentOrderToPlayer()
        }
        publishPlaybackOrder()
        exoPlayer.seekTo(plan.mediaIndex, 0L)
        // 2026-11-08 用户：下一首 UI 封面/背景已变、音频仍为上一首。manual 本来
        // 只 seek 不 prepare；当播放器处于 IDLE（异步 resolve / 恢复队列留下的
        // 未 prepare 状态）时，seek 只推进元数据，MediaSource 不起 —— 观感正好是
        // 「什么都变了、独音频没变」。这里与自动切歌 startNextShuffleCycle 对齐：
        // seek 后若 IDLE 就补 prepare，确保新 MediaSource 真正起播。
        if (forcePrepare || exoPlayer.playbackState == Player.STATE_IDLE) exoPlayer.prepare()
        persistQueueSnapshot()
    }

    /** Keep ExoPlayer's automatic transitions on the same exact order shown by the cover wall. */
    private fun applyCurrentOrderToPlayer() {
        val wasApplying = applyingOwnShuffleOrder
        applyingOwnShuffleOrder = true
        try {
            // 2026-10-22 倒序播放：ExoPlayer 非 shuffle 时自动前进永远走 index+1，没法反向，
            // 所以「倒序」和「随机」一样把排列装进 shuffle 层（媒体项本身不动）。
            val needsInstalledOrder = currentOrder.isNotEmpty() &&
                (currentMode == PlayMode.SHUFFLE || currentMode == PlayMode.REVERSE)
            if (needsInstalledOrder) {
                // The array constructor preserves the supplied sequence; the seed only controls
                // how Media3 places later insertions into this immutable shuffle order.
                exoPlayer.setShuffleOrder(ShuffleOrder.DefaultShuffleOrder(currentOrder.copyOf(), System.nanoTime()))
                exoPlayer.shuffleModeEnabled = true
            } else {
                exoPlayer.shuffleModeEnabled = false
            }
        } finally {
            applyingOwnShuffleOrder = wasApplying
        }
    }

    private fun rebuildOrder(keepCurrent: Boolean) {
        shufflePlan = null
        appliedShuffleCycle = null
        shuffleEpoch++
        advancingShuffleCycle = false
        // 2026-10-04 曾把倒序播放删掉、换成【单曲循环】；2026-10-22 用户要求四种模式，
        // 倒序以 PlayMode.REVERSE 回归，仍然不碰 REPEAT_ONE 的语义：
        //    REPEAT_ONE → REPEAT_MODE_ONE（当前这首歌播完原地重播，封面墙/背景完全不动）；
        //    REVERSE   → REPEAT_MODE_ALL（配合"反转的 shuffle 顺序"：播到最后一项自动回到
        //                排列里的第一项 = 队列最末一首，形成真正的整圈倒序循环）。
        exoPlayer.repeatMode = when (currentMode) {
            PlayMode.SHUFFLE -> Player.REPEAT_MODE_OFF
            PlayMode.REPEAT_ONE -> Player.REPEAT_MODE_ONE
            PlayMode.SEQUENTIAL -> Player.REPEAT_MODE_ALL
            PlayMode.REVERSE -> Player.REPEAT_MODE_ALL
        }
        val count = exoPlayer.mediaItemCount
        if (queueIds.size != count) refreshQueueIds()
        if (count == 0) {
            currentOrder = IntArray(0)
            identityOrder = IntArray(0)
            exoPlayer.shuffleModeEnabled = false
            PlaybackOrderBus.clear()
            PlaybackOrderBus.publishAppliedMode(currentMode, lastModeRequestId, null)
            return
        }
        val current = if (keepCurrent) exoPlayer.currentMediaItemIndex.coerceIn(0, count - 1) else 0
        shufflePlan = if (currentMode == PlayMode.SHUFFLE) ShufflePlaybackPlan(count, current) else null
        currentOrder = shufflePlan?.order ?: when (currentMode) {
            // ⚠️ 倒序必须是**新数组**，不能复用 identityOrder（否则 setShuffleOrder 装的是正序，
            //    而且 identityOrder 被改写会连带影响之后切回顺序模式）。
            PlayMode.REVERSE -> PlaybackQueue.reversed(count)
            else -> run {
                if (identityOrder.size != count) identityOrder = PlaybackQueue.identity(count)
                identityOrder
            }
        }
        appliedShuffleCycle = shufflePlan?.currentCycle
        // Explicit button commands and ExoPlayer's automatic transitions now share this order.
        applyCurrentOrderToPlayer()
        publishPlaybackOrder()
        PlaybackOrderBus.publishAppliedMode(
            currentMode,
            lastModeRequestId,
            shuffleEpoch.takeIf { currentMode == PlayMode.SHUFFLE }
        )
        // 初始化/校正"上一首歌"记录：REPEAT 过渡的整圈重播判定依赖它（首次装载时
        // 可能没有媒体项过渡回调，只靠监听器会漏掉第一圈的比对基准）。
        lastTransitionSongId = exoPlayer.currentMediaItem?.mediaId?.toLongOrNull()
    }

    /**
     * 沿 currentOrder（整轮播放顺序）向前/向后走 offset 步（±1 来自按钮/点击/滑动）。
     *
     * - 随机：沿已预告的连续槽位前进或后退；跨轮使用同一份已生成顺序与历史。
     * - 顺序：环绕（等价 REPEAT_MODE_ALL 的原行为）。
     * - 单曲循环：手动上一首/下一首沿 currentOrder 走（播完则由 REPEAT_MODE_ONE 原地重播）。
     * ⚠️ 统一走这里：以前 next 用 seekToNextMediaItem（沿 ExoPlayer 内部 shuffle 顺序，与
     *    封面墙不一致）、previous 用 seekToPreviousMediaItem（随机模式下不沿整轮顺序），
     *    是"点棕卡放黑歌/方向乱"的根因（2026-10-04 反馈）。
     */
    private fun stepToRelative(offset: Int, forcePrepare: Boolean = false) {
        val count = exoPlayer.mediaItemCount
        if (count == 0) return
        // 队列增删后顺序必须重建（onTimelineChanged 正常会重建，这里兜底防过期）
        if (currentOrder.size != count) rebuildOrder(keepCurrent = true)
        if (currentMode == PlayMode.SHUFFLE) {
            val plan = shufflePlan ?: return
            moveToShuffleSlot(plan.currentSlot + offset, forcePrepare = forcePrepare)
        } else {
            val pos = exoPlayer.currentMediaItemIndex
            if (pos !in 0 until count) {
                rebuildOrder(keepCurrent = true)
                return
            }
            // ⚠️ pos 是**时间线索引**，currentOrder[target] 是媒体项索引，两者只有正序时相等：
            //    倒序/任何非恒等排列下必须先求"当前媒体项在排列里的位置"再 ±offset，
            //    否则方向会反（2026-10-22 加倒序模式时修正；对顺序/单曲循环严格等价）。
            val orderPos = currentOrder.indexOf(pos).let { if (it < 0) pos else it }
            val target = ((orderPos + offset) % count + count) % count
            exoPlayer.seekTo(currentOrder[target], 0L)
            if (forcePrepare || exoPlayer.playbackState == Player.STATE_IDLE) exoPlayer.prepare()
        }
        persistQueueSnapshot()
    }

    /**
     * 封面墙「点哪张、放哪张」：按 songId 直接定位队列并从头播放。
     *
     * ⚠️ 2026-10-06 修"点蓝卡滑到中间又弹回红卡"（用户连点后必现，任何播放模式）：
     * 墙的切歌以前走 next/previous，但那两个命令带着**与"点卡"无关的边界规则** ——
     * MusicPlayer.previous() 在当前歌播过 3 秒时只 seekTo(0) 重播本曲不换歌；
     * stepToRelative 随机模式轮首 previous 被 coerceIn 钳在原地。命令没换歌，
     * 墙等了 500ms 校验超时就把整面墙拉回原位 = 用户看到的"滑过去又弹回来"。
     * 现在点卡一律直接播放指定那首，一步到位、任何队列长度/模式都不歧义。
     */
    private fun playSongById(
        songId: Long,
        slot: Int? = null,
        epoch: Long = -1L,
        preservePause: Boolean = false
    ) {
        if (songId == 0L) return
        val count = exoPlayer.mediaItemCount
        if (count == 0) return
        if (currentOrder.size != count) rebuildOrder(keepCurrent = true)
        // 2026-11-07：切歌不得改变播放/暂停状态 —— 在 seek 之前记住意图，seek 之后
        // 只有原本就在播（或命令没带保暂停标记）才恢复播放。暂停时滑动切歌绝不起声。
        val resumeAfterSeek = !preservePause || exoPlayer.playWhenReady || exoPlayer.isPlaying
        if (slot != null && epoch == shuffleEpoch && currentMode == PlayMode.SHUFFLE) {
            // The UI can still be animating an earlier preview after the bus has shifted its
            // compact window. Validate against the plan's already generated occurrence, not
            // against the latest bus window; never generate an arbitrary remote cycle here.
            val mediaIndex = shufflePlan?.plannedMediaAt(slot)
            if (mediaIndex != null && queueIds.getOrNull(mediaIndex) == songId) {
                moveToShuffleSlot(slot)
                if (resumeAfterSeek) exoPlayer.play()
                return
            }
        }
        // 2026-11-08 用户：封面已变、音频未变（点卡/滑动切歌）。queueIndexById 是
        // 缓存，timeline 在 add/move/replace 后可能已变却未刷新 —— 查不到就
        // 静默 return，墙已乐观前进、音频原地。先 refresh 再查，查到后 seek，
        // 若 IDLE 再 prepare，确保音频与封面同拍切换。
        refreshQueueIds()
        val index = (0 until count).firstOrNull {
            exoPlayer.getMediaItemAt(it).mediaId.toLongOrNull() == songId
        } ?: queueIndexById[songId] ?: return
        exoPlayer.seekTo(index, 0L)
        if (exoPlayer.playbackState == Player.STATE_IDLE) exoPlayer.prepare()
        if (resumeAfterSeek) exoPlayer.play()
        persistQueueSnapshot()
    }

    private fun remoteSongFromArgs(args: Bundle): com.pocket.tune.data.db.Song? {
        val id = args.getLong(EXTRA_SONG_ID, 0L)
        val audio = args.getString(EXTRA_REMOTE_AUDIO)?.takeIf { it.isNotBlank() } ?: return null
        if (id == 0L) return null
        return com.pocket.tune.data.db.Song(
            id = id,
            title = args.getString(EXTRA_REMOTE_TITLE).orEmpty(),
            artist = args.getString(EXTRA_REMOTE_ARTIST).orEmpty(),
            artworkPath = args.getString(EXTRA_REMOTE_ARTWORK),
            audioPath = audio,
            durationMs = args.getLong(EXTRA_REMOTE_DURATION, 0L)
        )
    }

    /** Add/refresh and select by ID on the same player timeline and main-thread turn. */
    private fun playResolvedRemote(args: Bundle) {
        val song = remoteSongFromArgs(args) ?: return
        val resumeAfterSeek = !args.getBoolean(EXTRA_PRESERVE_PAUSE) || exoPlayer.playWhenReady || exoPlayer.isPlaying
        val index = (0 until exoPlayer.mediaItemCount).firstOrNull {
            exoPlayer.getMediaItemAt(it).mediaId == song.id.toString()
        }
        val target = index ?: exoPlayer.mediaItemCount
        if (index == null) exoPlayer.addMediaItem(song.toMediaItem())
        else exoPlayer.replaceMediaItem(index, song.toMediaItem())
        exoPlayer.seekTo(target, 0L)
        exoPlayer.prepare()
        if (resumeAfterSeek) exoPlayer.play()
    }

    private fun placeRemoteAfter(args: Bundle) {
        val songId = args.getLong(EXTRA_SONG_ID, 0L)
        val anchorId = args.getLong(EXTRA_REMOTE_ANCHOR, 0L)
        val expectedCurrent = args.getLong(EXTRA_REMOTE_EXPECTED_CURRENT, 0L)
        if (songId == 0L || songId == anchorId || songId == expectedCurrent ||
            exoPlayer.currentMediaItem?.mediaId?.toLongOrNull() != expectedCurrent
        ) return
        val count = exoPlayer.mediaItemCount
        val anchor = (0 until count).firstOrNull {
            exoPlayer.getMediaItemAt(it).mediaId == anchorId.toString()
        } ?: return
        val existing = (0 until count).firstOrNull {
            exoPlayer.getMediaItemAt(it).mediaId == songId.toString()
        }
        if (existing == null) {
            val song = remoteSongFromArgs(args) ?: return
            exoPlayer.addMediaItem(anchor + 1, song.toMediaItem())
        } else {
            remoteSongFromArgs(args)?.let { exoPlayer.replaceMediaItem(existing, it.toMediaItem()) }
            val destination = remoteQueueMoveDestination(count, anchor, existing)
            if (destination != null) exoPlayer.moveMediaItem(existing, destination)
        }
        if (currentMode == PlayMode.SHUFFLE && exoPlayer.mediaItemCount > 1) {
            // The remote provider has already shuffled the full collection and resolved only
            // the next entries. Make its first resolved entry the actual Media3 next item too.
            if (refreshQueueIds() || shufflePlan?.count != exoPlayer.mediaItemCount) {
                rebuildOrder(keepCurrent = true)
            }
            val current = exoPlayer.currentMediaItemIndex
            val next = (current + 1) % exoPlayer.mediaItemCount
            shufflePlan?.let { plan ->
                plan.prioritizeNext(next)
                currentOrder = plan.order
                appliedShuffleCycle = plan.currentCycle
                applyCurrentOrderToPlayer()
                publishPlaybackOrder()
            }
        }
    }

    /** Publish only the compact, occurrence-aware window used by the cover wall. */
    private fun publishPlaybackOrder() {
        if (currentOrder.isEmpty()) {
            PlaybackOrderBus.clear()
            return
        }
        if (queueIds.size != currentOrder.size) refreshQueueIds()
        if (queueIds.size != currentOrder.size) {
            PlaybackOrderBus.clear()
            return
        }
        PlaybackOrderBus.publishShuffle(shufflePlan?.snapshot(queueIds, shuffleEpoch))
        // 视频版播放页的「播放列表」按这个顺序排：currentOrder 是"第几个播放 → 时间线索引"，
        // 换成 songId 就是用户看到的整列。随机模式每一轮重新打乱时这里会跟着变。
        val orderedIds = ArrayList<Long>(currentOrder.size)
        for (mediaIndex in currentOrder) {
            queueIds.getOrNull(mediaIndex)?.let { orderedIds.add(it) }
        }
        PlaybackOrderBus.publishPlaybackSequence(orderedIds)
    }

    private fun publishShuffleTransition(fromSlot: Int, toSlot: Int, automatic: Boolean) {
        val transition = ShuffleTransition(shuffleEpoch, fromSlot, toSlot, automatic)
        PlaybackOrderBus.publishShuffleTransition(transition)
    }

    private fun songIds(): List<Long> =
        (0 until exoPlayer.mediaItemCount).mapNotNull { exoPlayer.getMediaItemAt(it).mediaId.toLongOrNull() }

    /** The timeline is the only source of changes to this cache; all entries are numeric IDs. */
    private fun refreshQueueIds(): Boolean {
        val ids = songIds()
        if (ids == queueIds) return false
        queueIds = ids
        queueIndexById = buildMap(ids.size) {
            ids.forEachIndexed { index, id -> if (id !in this) put(id, index) }
        }
        return true
    }

    private fun persistQueueSnapshot() {
        persistJob?.cancel()
        persistJob = serviceScope.launch {
            delay(250)
            val snapshot = QueueSnapshot(
                songIds = queueIds,
                index = exoPlayer.currentMediaItemIndex,
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                mode = currentMode.ordinal,
                playlistId = exoPlayer.currentMediaItem?.mediaMetadata?.extras
                    ?.getLong(QUEUE_PLAYLIST_ID_KEY, 0L)
                    ?.takeIf { it > 0L }
            )
            (application as PocketTuneApp).queueStore.save(snapshot)
        }
    }

    private fun buildFullItem(
        id: Long,
        song: com.pocket.tune.data.db.Song?,
        playlistId: Long? = null
    ): MediaItem? {
        if (song == null) return null
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .apply {
                if (song.durationMs > 0) setDurationMs(song.durationMs)
                song.artworkPath?.let { setArtworkUri(android.net.Uri.fromFile(java.io.File(it))) }
                playlistId?.let { setExtras(Bundle().apply { putLong(QUEUE_PLAYLIST_ID_KEY, it) }) }
            }
            .build()
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(android.net.Uri.fromFile(java.io.File(song.audioPath)))
            .setMediaMetadata(metadata)
            .build()
    }

    /** 将只带 mediaId 的请求项补全为可播放的完整 MediaItem（队列恢复路径）。 */
    private suspend fun resolveItems(requestItems: List<MediaItem>): MutableList<MediaItem> {
        val resolved = mutableListOf<MediaItem>()
        val repository = (application as PocketTuneApp).repository
        // A restored queue can contain tens of thousands of ID-only items. Querying each
        // song separately makes startup take thousands of database round trips. Keep batches
        // below SQLite's older bind-variable limit, then restore the original request order.
        val missingIds = requestItems.asSequence()
            .filter { it.localConfiguration == null }
            .mapNotNull { it.mediaId.toLongOrNull() }
            .distinct()
            .toList()
        val songsById = HashMap<Long, com.pocket.tune.data.db.Song>(missingIds.size)
        for (batch in missingIds.chunked(500)) {
            for (song in repository.getSongs(batch)) songsById[song.id] = song
        }
        for (item in requestItems) {
            val id = item.mediaId.toLongOrNull() ?: continue
            // 请求项已自带数据时直接透传
            if (item.localConfiguration != null) {
                resolved.add(item)
                continue
            }
            val playlistId = item.mediaMetadata.extras
                ?.getLong(QUEUE_PLAYLIST_ID_KEY, 0L)
                ?.takeIf { it > 0L }
            buildFullItem(id, songsById[id], playlistId)?.let { resolved.add(it) }
        }
        return resolved
    }

    private inner class SessionCallback : MediaSession.Callback {

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val connectionResult = super.onConnect(session, controller)
            val sessionCommands = connectionResult.availableSessionCommands.buildUpon()
                .add(SessionCommand(CMD_SET_MODE, Bundle.EMPTY))
                .add(SessionCommand(CMD_REFRESH_METADATA, Bundle.EMPTY))
                .add(SessionCommand(CMD_NEXT_CYCLE, Bundle.EMPTY))
                .add(SessionCommand(CMD_PREV_CYCLE, Bundle.EMPTY))
                .add(SessionCommand(CMD_PLAY_SONG, Bundle.EMPTY))
                .add(SessionCommand(CMD_PLAY_RESOLVED_REMOTE, Bundle.EMPTY))
                .add(SessionCommand(CMD_PLACE_REMOTE_AFTER, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.accept(
                sessionCommands,
                connectionResult.availablePlayerCommands
            )
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            requestItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            // Fully specified items need no database lookup. Completing immediately also keeps
            // a following controller operation from overtaking an unnecessary IO round trip.
            if (requestItems.all { it.localConfiguration != null }) {
                return Futures.immediateFuture(requestItems)
            }
            val result = SettableFuture.create<MutableList<MediaItem>>()
            serviceScope.launch(Dispatchers.IO) {
                runCatching { resolveItems(requestItems) }
                    .onSuccess { result.set(it) }
                    .onFailure { result.setException(it) }
            }
            return result
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            index: Int,
            positionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            // 控制器的 setMediaItems 一律视为队列重置：即使歌曲列表与当前完全相同，
            // 也必须作废旧随机计划（见 pendingQueueReset 注释）。
            resetPlaybackErrorRun()
            pendingQueueReset = true
            return super.onSetMediaItems(mediaSession, controller, mediaItems, index, positionMs)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                CMD_SET_MODE -> {
                    val mode = PlayMode.fromOrdinal(args.getInt(EXTRA_MODE, 0))
                    lastModeRequestId = args.getLong(EXTRA_MODE_REQUEST_ID, lastModeRequestId)
                    currentMode = mode
                    rebuildOrder(keepCurrent = true)
                    persistQueueSnapshot()
                }
                CMD_REFRESH_METADATA -> {
                    refreshMetadata(args.getLong(EXTRA_SONG_ID, -1L))
                }
                CMD_NEXT_CYCLE -> {
                    resetPlaybackErrorRun()
                    stepToRelative(1)
                }
                CMD_PREV_CYCLE -> {
                    resetPlaybackErrorRun()
                    stepToRelative(-1)
                }
                CMD_PLAY_SONG -> {
                    resetPlaybackErrorRun()
                    playSongById(
                        args.getLong(EXTRA_SONG_ID, -1L),
                        if (args.containsKey(EXTRA_SHUFFLE_SLOT)) args.getInt(EXTRA_SHUFFLE_SLOT) else null,
                        args.getLong(EXTRA_SHUFFLE_EPOCH, -1L),
                        args.getBoolean(EXTRA_PRESERVE_PAUSE, false)
                    )
                }
                CMD_PLAY_RESOLVED_REMOTE -> {
                    resetPlaybackErrorRun()
                    playResolvedRemote(args)
                }
                CMD_PLACE_REMOTE_AFTER -> placeRemoteAfter(args)
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    private fun clearStreamRetry() {
        streamRetryJob?.cancel()
        streamRetryJob = null
        retriedSongId = null
    }

    private fun resetPlaybackErrorRun() {
        clearStreamRetry()
        consecutivePlaybackErrors = 0
        playbackSuccessResetJob?.cancel()
        playbackSuccessResetJob = null
    }

    /** 歌曲信息被编辑后重建对应 MediaItem，通知栏/锁屏/队列元数据同步更新。 */
    private fun refreshMetadata(songId: Long) {
        if (songId == 0L) return
        serviceScope.launch(Dispatchers.IO) {
            val repository = (application as PocketTuneApp).repository
            val song = repository.getSong(songId) ?: return@launch
            val newItem = buildFullItem(songId, song) ?: return@launch
            launch(Dispatchers.Main.immediate) {
                for (i in 0 until exoPlayer.mediaItemCount) {
                    if (exoPlayer.getMediaItemAt(i).mediaId == songId.toString()) {
                        val existing = exoPlayer.getMediaItemAt(i)
                        val withOrigin = newItem.buildUpon().setMediaMetadata(
                            newItem.mediaMetadata.buildUpon()
                                .setExtras(existing.mediaMetadata.extras)
                                .build()
                        ).build()
                        exoPlayer.replaceMediaItem(i, withOrigin)
                        break
                    }
                }
            }
        }
    }
}
