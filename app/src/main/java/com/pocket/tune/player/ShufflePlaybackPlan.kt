package com.pocket.tune.player

import kotlin.math.abs

/** A song occurrence has a stable slot even when a new shuffled round starts. */
data class PlaybackWindow(val epoch: Long, val firstSlot: Int, val ids: List<Long>) {
    fun songAt(slot: Int): Long? = ids.getOrNull(slot - firstSlot)

    fun containsSlot(slot: Int): Boolean = slot - firstSlot in ids.indices

    fun playingIndex(playback: ShufflePlaybackState?, controllerSongId: Long?): Int {
        if (playback == null || playback.window.epoch != epoch || playback.songId != controllerSongId) return -1
        return (playback.currentSlot - firstSlot).takeIf { it in ids.indices } ?: -1
    }
}

/**
 * 同一首歌在窗口列表里会出现多次：预演历史区按上一轮顺序重复、未来还有预排轮次。
 * 按 songId 定位播放位置时**绝不能拿第一个匹配**（那是最早的历史场次）——必须取
 * 离参考位置 [near] 最近的那一场。播放流里恰好有且仅有一场紧邻当前中心
 * （正在播的这场 / 下一场 / 上一场），自动切歌与外部跟随全靠它解析出"该滑到哪一格"；
 * 拿错场次会让封面墙瞬移、跳过滑动动画。找不到返回 -1。
 */
internal fun nearestOccurrenceIndexOf(ids: List<Long>, songId: Long?, near: Int): Int {
    if (songId == null) return -1
    var best = -1
    var bestDistance = Int.MAX_VALUE
    for (i in ids.indices) {
        if (ids[i] != songId) continue
        val distance = abs(i - near)
        if (distance < bestDistance) {
            best = i
            bestDistance = distance
        }
    }
    return best
}

data class ShuffleTransition(
    val epoch: Long,
    val fromSlot: Int,
    val toSlot: Int,
    val automatic: Boolean
)

data class ShufflePlaybackState(val window: PlaybackWindow, val currentSlot: Int) {
    val songId: Long? get() = window.songAt(currentSlot)
}

/** Plans future rounds once, before their covers are shown. Playback consumes that same plan. */
internal class ShufflePlaybackPlan(val count: Int, first: Int) {
    companion object {
        // The cover wall only draws seven physical cards. Keep a generous reserve for rapid
        // taps and drags without publishing several complete 10,000-song rounds to Compose.
        const val PREVIEW_RADIUS = 64
    }

    init { require(count > 0) }
    private val cycles = sortedMapOf(0 to PlaybackQueue.shuffled(count, first))
    private val positionsByMedia = sortedMapOf(0 to inverse(cycles.getValue(0)))
    var currentSlot: Int = 0
        private set
    val currentCycle: Int get() = Math.floorDiv(currentSlot, count)
    val order: IntArray get() = cycle(currentCycle).copyOf()
    val mediaIndex: Int get() = mediaAt(currentSlot)

    private fun inverse(order: IntArray): IntArray = IntArray(count).also { positions ->
        order.forEachIndexed { position, mediaIndex -> positions[mediaIndex] = position }
    }

    private fun cycle(number: Int): IntArray {
        cycles[number]?.let { return it }
        // The initial left-hand covers are a visual lead-in; subsequent left covers are history.
        if (number < cycles.firstKey()) return cycles.getValue(cycles.firstKey())
        while (cycles.lastKey() < number) {
            val last = cycles.lastKey()
            val next = PlaybackQueue.nextCycle(count, cycles.getValue(last).last())
            cycles[last + 1] = next
            positionsByMedia[last + 1] = inverse(next)
        }
        return cycles.getValue(number)
    }

    private fun positionInCycle(number: Int, mediaIndex: Int): Int {
        // cycle() may generate the next round, or use the earliest retained round for the
        // initial visual lead-in / pruned history. Read its inverse from that same round.
        cycle(number)
        return positionsByMedia.getValue(if (number < cycles.firstKey()) cycles.firstKey() else number)[mediaIndex]
    }

    fun mediaAt(slot: Int): Int = cycle(Math.floorDiv(slot, count))[Math.floorMod(slot, count)]

    /** Only accept an occurrence which was already planned and could have been previewed. */
    fun plannedMediaAt(slot: Int): Int? {
        val distance = slot.toLong() - currentSlot.toLong()
        if (distance !in -(PREVIEW_RADIUS * 2L)..(PREVIEW_RADIUS * 2L)) return null
        val round = Math.floorDiv(slot, count)
        // Before the first shuffled round, left-hand cards are a visual continuation of that
        // round (the same rule used by mediaAt). Once real history exists, never reinterpret a
        // pruned old round as the current one.
        val planned = cycles[round]
            ?: if (round < 0 && cycles.firstKey() == 0) cycles[0] else null
        return planned?.get(Math.floorMod(slot, count))
    }

    /** Keep the cloud lookahead and the actual next transition on the same occurrence. */
    fun prioritizeNext(index: Int) {
        if (count < 2 || index !in 0 until count || index == mediaIndex) return
        val nextSlot = currentSlot + 1
        val round = Math.floorDiv(nextSlot, count)
        val order = cycle(round)
        val desired = Math.floorMod(nextSlot, count)
        val existing = order.indexOf(index)
        if (existing != desired) {
            val displaced = order[desired]
            order[desired] = index
            order[existing] = displaced
            positionsByMedia[round] = inverse(order)
            // Future cycles depend on the last song of this cycle.
            cycles.keys.filter { it > round }.toList().forEach {
                cycles.remove(it)
                positionsByMedia.remove(it)
            }
        }
    }

    fun moveTo(slot: Int) { mediaAt(slot); currentSlot = slot }

    /** Automatic playback may only move forward; explicit seeks may reposition within the round. */
    fun followMedia(index: Int, automatic: Boolean = false) {
        if (index !in 0 until count) return
        if (index == mediaIndex) return
        val round = currentCycle
        val position = Math.floorMod(currentSlot, count)
        val here = positionInCycle(round, index)
        val forward = if (here > position) currentSlot + (here - position) else {
            val next = positionInCycle(round + 1, index)
            if (next <= position) currentSlot + (count - position) + next else null
        }
        if (automatic) {
            // Never reinterpret an out-of-order/late callback as a previous track. Resolve it
            // only to a forward occurrence in the already planned stream.
            if (forward != null) moveTo(forward)
        } else {
            // 0.9.116 修跨轮回退；0.9.117 改【真最近】：确认回调/外部 seek 属于哪一场，
            // 取离当前游标最近的那一场（平手取前方）——被点歌曲就在屏幕附近时去它
            // 可见的那一场，绝不按"当前轮顺序 indexOf"把游标拽回上一轮，也不向前远跳
            // 到下一轮的远场（用户反馈"点歌单第 6 首自动往后跳三四首"）。
            val backward = if (here < position) currentSlot - (position - here) else {
                val previous = positionInCycle(round - 1, index)
                if (previous >= position) currentSlot - (position + count - previous) else null
            }
            val occurrence = when {
                forward != null && (backward == null || forward - currentSlot <= currentSlot - backward) -> forward
                backward != null -> backward
                else -> currentSlot - position + here
            }
            moveTo(occurrence)
        }
    }

    fun snapshot(ids: List<Long>, epoch: Long): ShufflePlaybackState {
        require(ids.size == count)
        val first = currentSlot - PREVIEW_RADIUS
        val end = currentSlot + PREVIEW_RADIUS
        val songs = (first..end).map { ids[mediaAt(it)] }
        // Keep enough history for both visible walls; never regenerate a visible future round.
        val oldestCycle = Math.floorDiv(first, count) - 1
        cycles.keys.filter { it < oldestCycle }.forEach {
            cycles.remove(it)
            positionsByMedia.remove(it)
        }
        return ShufflePlaybackState(PlaybackWindow(epoch, first, songs), currentSlot)
    }
}
