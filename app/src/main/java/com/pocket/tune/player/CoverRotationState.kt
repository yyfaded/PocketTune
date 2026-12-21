package com.pocket.tune.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** One main-thread clock, read directly by both graphics layers (no flow/frame lag). */
class CoverRotationState {
    class Disc(val songId: Long?) {
        var degrees by mutableFloatStateOf(0f)
            internal set
        internal var ramp = 0f
    }

    var current by mutableStateOf(Disc(null))
        private set
    var homeAttached = false
    private val prepared = LinkedHashMap<Long?, Disc>()

    fun discFor(songId: Long?): Disc {
        if (current.songId == songId) return current
        return prepared.getOrPut(songId) { Disc(songId) }.also {
            while (prepared.size > 8) prepared.remove(prepared.keys.first())
        }
    }

    fun start(songId: Long?) {
        if (current.songId == songId) return
        // The departing disc keeps its angle throughout its fade. Only the incoming disc starts at 0.
        current = discFor(songId)
        prepared.remove(songId)
    }

    /**
     * 「重新播放这首歌」的起转（0.9.109）：与 [start] 的区别是——就算它已经是 current
     * 也强制归 0 正面起转。快速连点 2 号封面绕队列一整圈回到原歌时，途中没有任何
     * start() 切走过 current，这只盘一直在悄悄涨角度；此时 start() 的同曲早退会保留
     * 累计角，用户看到的就是"音乐从头播了、旋转却从莫名角度继续"。凡是点卡切歌/
     * 拖动落位/外部跟随都意味着音乐从头播，一律走这里。离场的盘角度照旧不动
     * （由 UI 层的回正动画接管）。
     */
    fun restart(songId: Long?) {
        val same = current.songId == songId
        val disc = if (same) current else discFor(songId)
        disc.degrees = 0f
        disc.ramp = 0f
        if (!same) {
            current = disc
            prepared.remove(songId)
        }
    }

    /** Restart with a fresh disc so the outgoing badge retains its angle during crossfade. */
    fun restartWithNewDisc(songId: Long?) {
        current = Disc(songId)
        prepared.remove(songId)
    }

    fun advance(seconds: Float) {
        val dt = seconds.coerceIn(0f, 0.05f)
        val disc = current
        val before = disc.ramp
        disc.ramp = (before + dt / 0.4f).coerceAtMost(1f)
        disc.degrees = (disc.degrees + dt * DEGREES_PER_SECOND * (before + disc.ramp) * 0.5f) % 360f
    }

    /** 首页被播放页完全遮挡后重新露出时，一次性补齐隐藏期间真实流逝的旋转角。 */
    fun skipForward(seconds: Float) {
        if (seconds <= 0f) return
        val disc = current
        disc.ramp = 1f
        disc.degrees = (disc.degrees + seconds * DEGREES_PER_SECOND) % 360f
    }

    companion object {
        /**
         * 封面盘转速：**15 秒整一圈 = 24°/s**。
         *
         * 这一只旋转钟被两处共用，所以两边天然同步：
         * - 首页卡片上正在播放的那张封面（`RadioCoverCarousel.kt:260-266`）
         * - 底部导航栏那枚圆盘封面（`MainActivity.kt:747` 推进、`:763` 取角度）
         * 二者读的是同一个 [current] 的 degrees，改这里两边一起变。
         *
         * 起转仍保留本类原有的 0.4 秒软起转（[ramp]），只影响刚开播的一瞬。
         */
        const val DEGREES_PER_SECOND = 24f
    }
}
