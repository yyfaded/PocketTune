package com.pocket.tune.island

import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.log2
import kotlin.math.roundToInt

internal enum class IslandEqStatus(val title: String) {
    OFF("已关闭"), WAITING("等待 PocketTune 播放"), ACTIVE("已应用到 PocketTune"), UNAVAILABLE("当前音频输出不支持均衡器")
}

internal class MusicIslandEqualizer {
    private var effect: Equalizer? = null
    private var attachedSession = 0
    private var lastGains: List<Int> = emptyList()

    fun apply(sessionId: Int, settings: MusicIslandSettings) {
        val enabled = settings[IslandToggle.EQ_ENABLED]
        if (!enabled || sessionId <= 0) {
            release()
            mutableStatus.value = if (enabled) IslandEqStatus.WAITING else IslandEqStatus.OFF
            return
        }
        val gains = islandEqBands.indices.map { settings.equalizer.band(settings, it) }
        if (attachedSession == sessionId && lastGains == gains) return
        if (attachedSession != sessionId) {
            release()
            attachedSession = sessionId
        }
        lastGains = gains
        val applied = runCatching {
            val eq = effect ?: Equalizer(0, sessionId).also { effect = it }
            val range = eq.bandLevelRange
            for (index in 0 until eq.numberOfBands) {
                val band = index.toShort()
                val hz = eq.getCenterFreq(band) / 1000f
                val db = interpolatedGain(hz, gains)
                eq.setBandLevel(band, (db * 100f).roundToInt().coerceIn(range[0].toInt(), range[1].toInt()).toShort())
            }
            eq.setEnabled(true) == 0 && eq.enabled
        }.getOrDefault(false)
        mutableStatus.value = if (applied) IslandEqStatus.ACTIVE else IslandEqStatus.UNAVAILABLE
    }

    private fun release() {
        effect?.let { eq ->
            runCatching { eq.setEnabled(false) }
            runCatching { eq.release() }
        }
        effect = null
        attachedSession = 0
        lastGains = emptyList()
    }

    fun close() {
        release()
        mutableStatus.value = IslandEqStatus.WAITING
    }

    companion object {
        private val mutableStatus = MutableStateFlow(IslandEqStatus.OFF)
        val status = mutableStatus.asStateFlow()
        private val centers = floatArrayOf(60f, 230f, 910f, 3_600f, 14_000f)

        internal fun interpolatedGain(hz: Float, gains: List<Int>): Float {
            val right = centers.indexOfFirst { it >= hz }
            if (right == -1) return gains.last().toFloat()
            if (right == 0) return gains.first().toFloat()
            val left = right - 1
            val ratio = log2(hz / centers[left]) / log2(centers[right] / centers[left])
            return gains[left] + (gains[right] - gains[left]) * ratio
        }
    }
}
