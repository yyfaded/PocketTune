package com.pocket.tune.player

import kotlin.random.Random

enum class PlayMode(val label: String, val shortLabel: String) {
    SEQUENTIAL("顺序播放", "顺"),
    REPEAT_ONE("单曲循环", "单"),
    SHUFFLE("随机播放", "随"),

    /**
     * 倒序播放（2026-10-22 新增，用户要求四种模式：顺序→倒序→单曲循环→随机）。
     *
     * ⚠️ **追加在枚举末尾**，不插到 SEQUENTIAL 和 REPEAT_ONE 之间：ordinal 是持久化值
     *    （SettingsStore.defaultPlayMode、QueueSnapshot.mode 直接存 ordinal），插队会让
     *    老用户存的"单曲循环/随机"变成别的模式。显示顺序由 [next] 单独定义。
     */
    REVERSE("倒序播放", "倒");

    /**
     * 点一下模式键的切换顺序：顺序 → 倒序 → 单曲循环 → 随机 → 顺序。
     *
     * ⚠️ 不能用 `(ordinal + 1) % entries.size`：REVERSE 为了保证持久化兼容排在末尾，
     *    按 ordinal 走会变成"顺序→单曲→随机→倒序"，与用户要求的顺序不符。
     */
    fun next(): PlayMode = when (this) {
        SEQUENTIAL -> REVERSE
        REVERSE -> REPEAT_ONE
        REPEAT_ONE -> SHUFFLE
        SHUFFLE -> SEQUENTIAL
    }

    companion object {
        fun fromOrdinal(value: Int): PlayMode = entries.getOrElse(value) { SEQUENTIAL }
    }
}

/**
 * 播放顺序生成器。
 *
 * 关键规则：随机模式使用“整轮洗牌”——一轮之内每首歌恰好播放一次，
 * 一轮结束后重新洗牌，并保证新一轮的第一首不会是刚播完的那首。
 * ExoPlayer 在随机模式下使用同一份生成顺序做自动前进；其它模式关闭内置 shuffle：
 * SEQUENTIAL = 0..n-1，REPEAT_ONE = 0..n-1（单曲循环：同一首歌播完自动原地重播，
 * 手动上一首/下一首仍沿队列走），SHUFFLE = 当前曲在最前的整轮洗牌，
 * REVERSE = n-1..0（倒序：同样把"排列"交给 ExoPlayer 的 shuffle 层，
 * 因为非 shuffle 时 ExoPlayer 的自动前进永远是 index+1，见 MusicService.applyCurrentOrderToPlayer）。
 */
object PlaybackQueue {

    fun identity(count: Int): IntArray = IntArray(count) { it }

    /** 倒序排列：n-1, n-2, … 0（媒体项本身不动，只换播放顺序）。 */
    fun reversed(count: Int): IntArray = IntArray(count) { count - 1 - it }

    /** 生成以 [first] 开头的完整一轮随机顺序，其余歌曲随机排列。 */
    fun shuffled(count: Int, first: Int): IntArray {
        if (count <= 0) return IntArray(0)
        if (count == 1) return intArrayOf(0)
        val start = first.coerceIn(0, count - 1)
        val order = IntArray(count)
        order[0] = start
        var next = 1
        for (index in 0 until count) {
            if (index != start) order[next++] = index
        }
        val random = Random(System.nanoTime())
        for (index in order.lastIndex downTo 2) {
            val swap = random.nextInt(1, index + 1)
            val previous = order[index]
            order[index] = order[swap]
            order[swap] = previous
        }
        // For three or more songs there is always a non-sequential permutation
        // that keeps the current song first. Change the service plan itself.
        if (count > 2 && order.indices.all { order[it] == (start + it) % count }) {
            val nextSong = order[1]
            order[1] = order[2]
            order[2] = nextSong
        }
        return order
    }

    /** 一轮播完后生成下一轮；新一轮开头不能是刚播完的 [justPlayed]。 */
    fun nextCycle(count: Int, justPlayed: Int): IntArray {
        if (count <= 0) return IntArray(0)
        if (count == 1) return intArrayOf(0)
        val last = justPlayed.coerceIn(0, count - 1)
        val order = identity(count)
        for (index in order.lastIndex downTo 1) {
            val swap = Random.Default.nextInt(index + 1)
            val previous = order[index]
            order[index] = order[swap]
            order[swap] = previous
        }
        if (order.first() == last) {
            val swap = Random.Default.nextInt(1, count)
            order[0] = order[swap]
            order[swap] = last
        }
        return order
    }

    fun buildOrder(count: Int, mode: PlayMode, currentPos: Int): IntArray = when (mode) {
        PlayMode.SEQUENTIAL -> identity(count)
        PlayMode.REPEAT_ONE -> identity(count)
        PlayMode.SHUFFLE -> shuffled(count, currentPos)
        PlayMode.REVERSE -> reversed(count)
    }

    fun isLastOfCycle(order: IntArray, songPosition: Int): Boolean =
        order.isNotEmpty() && order.last() == songPosition
}
