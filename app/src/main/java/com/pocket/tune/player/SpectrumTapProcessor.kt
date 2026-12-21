package com.pocket.tune.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 挂在 ExoPlayer 音频管线里的频谱分析器（直通，一个字节都不改，只顺路抄数据）。
 *
 * ## 为什么不用系统的 Visualizer（2026-10-04 换方案）
 *
 * Visualizer 需要 **RECORD_AUDIO（录音）权限** —— 用户拒绝授权就拿不到任何频谱数据，
 * 律动条只能躺平（用户手机上正是这种状态，被说"你到底会不会弄"）。
 * 改成从播放器**自己的音频管线**抽 PCM 自算频谱：
 * **不需要任何权限**，所有机型都能用，采到的就是正在播放的声音本身。
 * 这也是开源播放器里稳妥的那类做法（音频处理链抽 PCM，而不是系统混音抽头）。
 *
 * ## 做法
 *
 * `queueInput` 里把 PCM 顺路抄进累积缓冲，每凑满 [FFT_SIZE] 个样本做一次
 * 加汉宁窗的基-2 FFT，按对数分带取峰值交给 [SpectrumBus.publishMagnitudes]。
 * 计算量：1024 点 FFT ≈ 几十微秒，44.1kHz 下约每 23ms 一次，音频线程内联做毫无压力。
 */
class SpectrumTapProcessor(private val shouldAnalyze: () -> Boolean = { true }) : BaseAudioProcessor() {

    companion object {
        private const val FFT_SIZE = 1024
    }

    private var channels = 1
    private var isFloat = false
    private var sampleRate = 0

    private val acc = FloatArray(FFT_SIZE)
    private var accFilled = 0
    private val re = FloatArray(FFT_SIZE)
    private val im = FloatArray(FFT_SIZE)
    private val hann = FloatArray(FFT_SIZE).also { w ->
        for (i in 0 until FFT_SIZE) {
            w[i] = 0.5f * (1f - cos(2.0 * PI * i / (FFT_SIZE - 1)).toFloat())
        }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        sampleRate = inputAudioFormat.sampleRate
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        // 1) 顺路抄一份做分析（只读视图，不改 position/limit）。多声道只取第一路，够看频谱了。
        if (!shouldAnalyze()) {
            // Do not spend audio-thread time on visualizations while the UI is hidden.
            accFilled = 0
        } else if (isFloat) {
            val f = inputBuffer.asFloatBuffer()
            val n = f.remaining()
            var i = 0
            while (i < n) {
                feed(f.get(i))
                i += channels
            }
        } else {
            val s = inputBuffer.asShortBuffer()
            val n = s.remaining()
            var i = 0
            while (i < n) {
                feed(s.get(i) / 32768f)
                i += channels
            }
        }
        // 2) 原样放行给下游（听到的声音不变）。
        //
        // ⚠️ 两个坑（都在真机上/模拟器上炸过，别"优化"掉）：
        // - 先记下输入的取帧：replaceOutputBuffer 内部会 clear 自己的池缓冲，而管线会把
        //   【上一次的输出缓冲】当这一次的输入传回来 —— 池化复用时它就是同一个对象，
        //   clear 完输入的 position/limit 就没了，必须用事先记下的值恢复；
        // - out 和 inputBuffer 是同一个对象时直接 put(自己) 会抛
        //   IllegalArgumentException: The source buffer is this buffer（实测崩溃点）。
        //   同一块内存数据本来就在，恢复取帧即可，不需要也不能拷贝。
        // - 写完必须 flip()（media3 自家 ChannelMixingAudioProcessor 同款契约），
        //   否则下游按 position/limit 读到 0 字节 = 没声音。
        val inPos = inputBuffer.position()
        val inLim = inputBuffer.limit()
        val count = inLim - inPos
        val out = replaceOutputBuffer(count)
        if (out !== inputBuffer) {
            out.put(inputBuffer)
            out.flip()
        } else {
            out.limit(inLim)
            out.position(inPos)
        }
    }

    private fun feed(sample: Float) {
        acc[accFilled++] = sample
        if (accFilled == FFT_SIZE) {
            analyze()
            accFilled = 0
        }
    }

    /** 汉宁窗 + 就地基-2 FFT，幅度谱交给 [SpectrumBus] 做分带/门限/包络。 */
    private fun analyze() {
        for (i in 0 until FFT_SIZE) {
            re[i] = acc[i] * hann[i]
            im[i] = 0f
        }
        // 位反转置换
        var j = 0
        for (i in 1 until FFT_SIZE) {
            var bit = FFT_SIZE shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j or bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        // 蝶形运算
        var len = 2
        while (len <= FFT_SIZE) {
            val ang = -2.0 * PI / len
            val wr = cos(ang).toFloat()
            val wi = sin(ang).toFloat()
            val half = len shr 1
            var start = 0
            while (start < FFT_SIZE) {
                var cwr = 1f
                var cwi = 0f
                for (k in 0 until half) {
                    val a = start + k
                    val b = a + half
                    val vr = re[b] * cwr - im[b] * cwi
                    val vi = re[b] * cwi + im[b] * cwr
                    val ur = re[a]
                    val ui = im[a]
                    re[a] = ur + vr
                    im[a] = ui + vi
                    re[b] = ur - vr
                    im[b] = ui - vi
                    val nwr = cwr * wr - cwi * wi
                    cwi = cwr * wi + cwi * wr
                    cwr = nwr
                }
                start += len
            }
            len = len shl 1
        }
        val mags = FloatArray(FFT_SIZE / 2)
        for (i in 0 until FFT_SIZE / 2) {
            mags[i] = sqrt(re[i] * re[i] + im[i] * im[i])
        }
        SpectrumBus.publishMagnitudes(mags, sampleRate)
    }
}
