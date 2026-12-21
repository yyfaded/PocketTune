package com.pocket.tune.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 真频谱数据总线。
 *
 * [SpectrumTapProcessor]（挂在 ExoPlayer 音频管线里，不需要任何权限）每算完一次 FFT
 * 就调 [publishMagnitudes]，这里把幅度谱解码成 [BAR_COUNT] 根条的幅度（0..1）、
 * 做包络平滑，再通过 [levels] 发布给播放页的律动条。
 *
 * 参考各类开源可视izer的成熟做法：
 * - **对数分带取峰值**：每根条对应一段连续 bin（低频带窄、高频带宽），带内取峰不取平均 ——
 *   平均会把鼓点的瞬时尖峰抹平，取峰才"跟拍"；
 * - **底噪门**：安静/静音段的噪声毛刺直接归零（用户：没声音就不能跳）；
 * - **快起慢落包络**：涨立刻跟（ATTACK）、跌慢慢收（RELEASE），跟拍又不抖；
 * - 高频补偿斜率：真实音乐的高频能量天然远低于低频，不给正斜率右半排永远是矮的。
 */
object SpectrumBus {

    /** 条数，和 EqualizerBars 默认一致。 */
    const val BAR_COUNT = 48

    /** 起跳速度：越大跟得越紧（一拍就打上去）。 */
    const val ATTACK = 0.72f

    /** 落下速度：越小收得越柔（留一点尾巴，不像噪声乱抖）。 */
    const val RELEASE = 0.14f

    /** 底噪门限（0..1）：band 幅度低于它视为静音，直接归零。 */
    const val NOISE_GATE = 0.04f

    /** 频谱总增益：PCM 自算幅度谱归一化后再乘的系数（条偏矮调大、太狂躁调小）。 */
    const val GAIN = 12f

    /**
     * 频谱有效上限（Hz）。真实音乐在 ~12kHz 以上几乎没有能量，
     * 把 48 根条铺满到奈奎斯特频率（22kHz）会让右半排永远趴着不动
     * （用户反馈"只有左半部分在动"，2026-10-04）—— 条只铺到这个频率为止。
     */
    private const val MAX_HZ = 12000

    private val _levels = MutableStateFlow(FloatArray(0))
    val levels: StateFlow<FloatArray> = _levels.asStateFlow()

    private val smooth = FloatArray(BAR_COUNT)

    /**
     * 钟形权重：中间条满强度、两侧保留一半以上（用户 2026-10-22 反馈：
     * "最左侧跟最右侧基本没有，就像一个山峰一样"）。
     *
     * ⚠️ 旧实现是 `0.5f + 0.5f * cos((2t-1)·π)`，在 t=0 / t=1 处正好等于 **0**
     * （上方注释写的"边缘 ≈0.25"和实际不符）—— 最左、最右那两根条不管音乐多响都被乘成 0，
     * 整排看起来就是一座固定的山。现在改成 sin² 窗再抬到 0.55~1.0：中心仍是 1，两端 0.55，
     * 过渡连续、没有突变，两端的条终于能跟着音乐跳。
     */
    private val bellWeight = FloatArray(BAR_COUNT) { i ->
        val t = i.toFloat() / (BAR_COUNT - 1)
        val hump = (0.5 - 0.5 * kotlin.math.cos(2.0 * Math.PI * t)).toFloat() // 0 → 1 → 0
        0.55f + 0.45f * hump
    }

    /** 由 [SpectrumTapProcessor] 在音频线程每次 FFT 完成后调用；mags = 各 bin 幅度。 */
    fun publishMagnitudes(mags: FloatArray, sampleRate: Int) {
        val binCount = mags.size
        // 有用 bin 上限：MAX_HZ 对应的 bin 序号（binCount 个 bin 均分 0..采样率/2）。
        val nyquist = if (sampleRate > 0) sampleRate / 2f else 0f
        val usableBins = if (nyquist > 0f) {
            (MAX_HZ / nyquist * (binCount - 1)).toInt().coerceIn(8, binCount - 1)
        } else {
            binCount - 1
        }
        val raw = bandsFromMagnitudes(mags, BAR_COUNT, usableBins)
        for (i in 0 until BAR_COUNT) {
            val cur = smooth[i]
            // 快起慢落：涨的时候几乎全跟（×ATTACK），跌的时候慢慢收（×RELEASE）。
            smooth[i] = if (raw[i] > cur) cur + (raw[i] - cur) * ATTACK
            else cur + (raw[i] - cur) * RELEASE
        }
        _levels.value = FloatArray(BAR_COUNT) { smooth[it] * bellWeight[it] }
    }

    /** 停止播放 / 服务销毁时清空，让律动条回退。 */
    fun clear() {
        _levels.value = FloatArray(0)
        smooth.fill(0f)
    }

    /** 对数分带：第 i 根条吃 [s0, s1) 这段连续 bin 的峰值（只在 [usableBins] 以内）。
     *
     * 指数 1.3（原 2.0）：低频仍分更多 bin，但不再极端集中 —— 48 根条首尾 bin 比约 1:3
     * （旧版 1:6），右半排每根条能吃到的有用 bin 明显增多。
     */
    private fun bandsFromMagnitudes(mags: FloatArray, bars: Int, usableBins: Int): FloatArray {
        val out = FloatArray(bars)
        if (usableBins <= 1) return out
        for (i in 0 until bars) {
            val t0 = i.toDouble() / bars
            val t1 = (i + 1).toDouble() / bars
            val s0 = (Math.pow(t0, 1.3) * usableBins).toInt().coerceIn(1, usableBins - 1)
            val s1 = (Math.pow(t1, 1.3) * usableBins).toInt().coerceIn(s0 + 1, usableBins)
            var peak = 0f
            for (b in s0 until s1) if (mags[b] > peak) peak = mags[b]
            // 归一化 + 高频指数补偿：真实音乐高频能量天然远低于低频，
            // 指数曲线给右半排最高 ~3.4 倍补偿（旧版线性最高仅 ~1.8 倍，右半排仍趴着）。
            val tilt = Math.pow(1.0 + 2.4 * (i.toDouble() / bars), 1.5).toFloat()
            val norm = (peak / (mags.size / 2f)) * GAIN * tilt
            val gated = (norm - NOISE_GATE) / (1f - NOISE_GATE)
            out[i] = gated.coerceIn(0f, 1f)
        }
        return out
    }
}
