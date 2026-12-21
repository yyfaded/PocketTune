package com.pocket.tune.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * 真实播放顺序总线（服务 → UI 的单向广播）。
 *
 * **为什么需要它**：随机模式下封面墙如果按歌单（时间线）顺序摆，
 * 模糊卡片上显示的"下一首"和实际会放出来的歌**对不上** —— 用户点那张模糊的红歌，
 * 放出来的却是别的（2026-10-04 反馈）。`MediaController` 拿不到 ExoPlayer 内部的
 * shuffle 顺序，但顺序本来就是 `MusicService` 自己生成的，所以服务将当前
 * 槽位附近的已规划歌曲发布到这里，封面墙照着摆。
 *
 * 进程内单例：MediaSessionService 和 UI 跑在同一个进程里，直接共享即可。
 */
object PlaybackOrderBus {
    data class AppliedPlaybackMode(
        val mode: PlayMode,
        val requestId: Long,
        val shuffleEpoch: Long?
    )

    // A mode request is confirmed only after the service has installed its order and window.
    // Keeping the request ID lets the UI ignore an older shuffle window during rapid cycling.
    private val _appliedMode = MutableStateFlow<AppliedPlaybackMode?>(null)
    val appliedMode: StateFlow<AppliedPlaybackMode?> = _appliedMode.asStateFlow()

    fun publishAppliedMode(mode: PlayMode, requestId: Long, shuffleEpoch: Long?) {
        _appliedMode.value = AppliedPlaybackMode(mode, requestId, shuffleEpoch)
    }

    // Both cover walls consume the same nearby occurrence window. A cursor update never
    // changes the song already promised by an on-screen card.
    private val _shuffle = MutableStateFlow<ShufflePlaybackState?>(null)
    val shuffle: StateFlow<ShufflePlaybackState?> = _shuffle.asStateFlow()

    // Directional occurrence events are separate from the latest-state snapshot. A player
    // transition carries its exact old/new slots, so cover walls never infer direction from IDs.
    private val _shuffleTransitions = MutableSharedFlow<ShuffleTransition>(extraBufferCapacity = 32)
    val shuffleTransitions: SharedFlow<ShuffleTransition> = _shuffleTransitions

    // A timeline can replace media metadata without changing song IDs or queue length.
    // Keep this monotonic across service clears so the UI can distinguish those replacements
    // from shuffle-only timeline notifications.
    private val _queueContentRevision = MutableStateFlow(0L)
    val queueContentRevision: StateFlow<Long> = _queueContentRevision.asStateFlow()

    fun publishQueueContentChanged() { _queueContentRevision.value += 1L }

    /**
     * 「同一首歌播完整圈重播」节拍（2026-10-16 用户反馈）。
     *
     * 顺序模式单歌队列（REPEAT_MODE_ALL 原地循环）或单曲循环里，歌播完会**同一首**从头
     * 再放，songId 不变 —— 封面轨道看不到"换歌"就什么都不会发生，但用户期望它像有下一首
     * 一样往左滚一格。服务在 REPEAT 过渡且歌曲没变时发一个节拍，首页封面条照它滚。
     * 多歌队列的整圈（尾→首）是换歌，由 songId 变化驱动，不发这个节拍（避免滚两格）。
     */
    data class TrackRepeat(val songId: Long, val seq: Long)

    private val _trackRepeat = MutableStateFlow<TrackRepeat?>(null)
    val trackRepeat: StateFlow<TrackRepeat?> = _trackRepeat.asStateFlow()

    fun publishTrackRepeat(songId: Long) {
        _trackRepeat.value = TrackRepeat(songId, (_trackRepeat.value?.seq ?: 0L) + 1L)
    }

    /**
     * 当前这一轮的**完整播放顺序**（按播放先后排好的 songId 列表）。
     *
     * 封面墙只需要当前槽位附近的窗口（[shuffle]），但视频版播放页的「播放列表」要把整列
     * 按播放模式重排：顺序＝原序、倒序＝反过来、随机＝这一轮的打乱结果。`MediaController`
     * 的时间线永远是装载顺序，拿不到 shuffle 排列，只能由服务广播。
     */
    private val _sequence = MutableStateFlow<List<Long>>(emptyList())
    val sequence: StateFlow<List<Long>> = _sequence.asStateFlow()

    fun publishPlaybackSequence(songIds: List<Long>) { _sequence.value = songIds }

    // Media3 only contains tracks whose URLs have been resolved. Keep the complete
    // cloud plan independent of those small, frequently replaced timeline windows.
    private val _remotePlan = MutableStateFlow<List<Long>>(emptyList())
    val remotePlan = _remotePlan.asStateFlow()
    fun publishRemotePlan(ids: List<Long>) { _remotePlan.value = ids }

    fun publishShuffle(state: ShufflePlaybackState?) { _shuffle.value = state }
    fun publishShuffleTransition(transition: ShuffleTransition) { _shuffleTransitions.tryEmit(transition) }

    fun clear() {
        _shuffle.value = null
        _appliedMode.value = null
        _sequence.value = emptyList()
    }
}

/** Keep the current song fixed and avoid an apparently unchanged shuffle on short lists. */
internal fun <T> shuffledNext(items: List<T>, random: kotlin.random.Random = kotlin.random.Random.Default): List<T> {
    val result = items.shuffled(random)
    return if (result.size > 1 && result == items) result.drop(1) + result.first() else result
}

internal fun orderedCovers(
    queue: List<QueueCover>, mode: PlayMode, service: List<Long>, remote: List<Long>
): List<QueueCover> {
    if (queue.size < 2) return queue
    val byId = queue.associateBy { it.songId }
    if (byId.size != queue.size) return queue
    if (mode == PlayMode.SHUFFLE && remote.isNotEmpty()) {
        val ids = remote.toSet()
        if (ids.size == remote.size && byId.keys.containsAll(ids) && byId.keys.all { it >= 0L || it in ids }) {
            return remote.map { byId.getValue(it) } + queue.filter { it.songId !in ids }
        }
    }
    if (service.size == byId.size && service.toSet() == byId.keys) return service.map { byId.getValue(it) }
    return if (mode == PlayMode.REVERSE) queue.asReversed() else queue
}
