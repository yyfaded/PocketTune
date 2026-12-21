package com.pocket.tune.ui.player

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt

/** Critically damped motion in cover slots. Retargeting keeps both position and velocity. */
internal class CoverWallMotion(
    start: Float = 0f,
    private val response: Float = 22f,
    private val positionTolerance: Float = 0.003f
) {
    var position = start
        private set
    var velocity = 0f
        private set
    var target = start.roundToInt().toFloat()
        private set

    fun retarget(step: Int) {
        // Keep at most two edge taps ahead; releasing the screen must not drain a long queue.
        target = (target + step).coerceIn(floor(position) - 4f, ceil(position) + 4f)
    }

    fun moveTo(slot: Int) {
        target = slot.toFloat()
    }

    fun snapTo(slot: Float) {
        position = slot
        target = slot
        velocity = 0f
    }

    fun advance(seconds: Float): Boolean {
        val dt = seconds.coerceIn(0f, 0.05f)
        val omega = response
        val distance = position - target
        val impulse = velocity + omega * distance
        val decay = exp(-omega * dt)
        position = target + (distance + impulse * dt) * decay
        velocity = (velocity - omega * impulse * dt) * decay
        if (abs(position - target) < positionTolerance && abs(velocity) < 0.06f) {
            position = target
            velocity = 0f
            return true
        }
        return false
    }
}

/**
 * 外部切歌（播完自动下一首 / 自动上一首 / 通知栏耳机切歌）相对视觉中心的步进（0.9.109）：
 * 相邻一格返回 ±1 —— 墙走与手动切歌同款的一格滑动动画（用户反馈自动切歌"直接变了"）；
 * 更远的跳歌（队列被外部改动等）返回 0 —— 仍走瞬时重建。
 */
internal fun externalShiftStep(centerIdx: Int, targetIdx: Int, count: Int): Int = when {
    count <= 1 -> 0
    targetIdx == (centerIdx + 1) % count -> 1
    targetIdx == (centerIdx - 1 + count) % count -> -1
    else -> 0
}
