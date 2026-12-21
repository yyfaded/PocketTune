package com.pocket.tune.ui.player

import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocket.tune.player.SpectrumBus
import com.pocket.tune.ui.components.CoverBitmapCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.sin
import kotlin.random.Random

/** 2π：横向"浪"的相位换算。 */
private const val TAU = 6.2831855f

/**
 * 播放页底部律动条 —— 「信笺歌词」那套频谱条的**自研复刻**（不含任何原版素材）。
 *
 * ## 原版是什么（纯逆向结论）
 *
 * 酷狗的实现是 native 引擎里的自定义层 `tek::LetterSpectrumLayer`：
 *
 * 1. **"贴图"只有 72 字节**：`updateSpectrumData()` 每段写两个通道 ——
 *    `R = fft[i] × 80`（正序）、`G = fft[71 − i] × 80`（**倒序镜像**），
 *    `fcvtzs` 直接截成字节。所谓频谱图，其实是柱高数组。
 * 2. **每根柱有"光效"的原因不是外发光，是柱子本身的横向软边**：
 *    `drawCylinder` 里 `smoothness = cParam2.w × 柱宽 × 0.5`，取 `cParam2.w = 1.0`、
 *    柱宽 `cParam2.y = 0.8` → `smoothness = 0.4 × 柱宽`，
 *    `cyAlpha = smoothstep(0, s, x) − smoothstep(柱宽 − s, 柱宽, x)`：整根柱左半段
 *    淡入、右半段淡出，**中段才是实心**。
 * 3. **两层是真的，但遮挡关系是关键**：着色器算两根柱 `color1`（R 通道）与
 *    `color2`（G 通道 × 0.8），然后 `if (color1.r < 0.001) return color2 * 0.3; else return color1;`
 *    —— 因为 `color1.r` 就是横向 alpha，所以**只有主柱完全不可见的像素**才拿副柱。
 *    等效实现：副柱只画在主柱顶面**以上**的那一段，下面全被主柱盖住。
 *    这就是"底下那一层颜色淡一点"的真身 —— 一条镜像幽灵柱。
 * 4. **光晕 = 把整层柱子模糊一遍垫回去**：渲染到 `spectrumOutTarget` → 下采样一半 →
 *    `PolarLight_0` → `BlurMergeFragment` → `DefaultBlurFilter::doGaussBlur(30)`。
 *    **不是 shadow、不是 radialGradient。**
 * 5. **黑白切换**：柱体永远先画白色，最后整层乘 `SpectrumColor`。Java 侧只有一行
 *    `h.java:609`：`SpectrumColor = colorEntity.d() ? 0xFF000000 : 0xFFFFFFFF`，
 *    `colorEntity.d()` = **封面是否为浅色** → 浅色封面给**黑条**，否则**白条**。
 * 6. 另有一条 `TopColor → BottomColor` 的纵向渐变遮罩（`MaskFragment`），
 *    强度 = `MaskStrength1`（缺省 **0.5**，且颜色是**预乘**过的）。
 * 7. **12 颗粒子**（`init(0xc)`），全部随机量由**一次 `rand()`** 派生：
 *    `X = 2×((s%12)/12) − 1`、速度 `(s%100)/8000 + 0.0005`、
 *    初始 α `(s%128)/255 + 0.3`、寿命 `(s%30 + 10)` 帧、大小 `(s%255)/255 × 0.5`、
 *    相位 `s%100` 帧。透明度 = **`α₀ × r³ × (sin(存活帧数 / 2) + 1.2)`**，
 *    点尺寸来自 `gl_PointSize = iColor.g × 150`（点精灵可见核心只有 12.5% 直径）。
 *
 * ## 本文件复刻了什么
 *
 * 柱宽 0.8 + 横向 smoothstep 软边、镜像副柱的**精确遮挡关系**、整层模糊光晕、
 * 黑白按封面亮度切换、纵向渐变遮罩 0.5（预乘语义）、12 颗粒子的全部区间与
 * 透明度公式（含帧单位换算）。
 *
 * ## 2026-10-22 用户的改版（与上面原版行为的差异）
 *
 * 1. **两层不能"长得一样"**：副层改成吃【倒序】的条 + 慢得多的跟随，并且比主柱宽、
 *    画在最底层 —— 旧版副层和主层是同一份数据镜像，又被主柱盖住，等于没有第二层。
 * 2. **不许再是一座固定的山峰**：原来 [SpectrumBus] 给 48 根条乘了固定钟形权重
 *    （中间满、两端 0.25），加上音乐两端频段本来能量就低，看着就是中间一座山。
 *    这里改成**每根条按自己的历史峰值归一**（自动增益），两端也满幅跳；再叠一条
 *    相位随"激昂程度"走得更快的横向浪 —— 能量会跟着音乐在整排上跑来跑去。
 * 3. **激昂程度**（总线平均响度慢跟随）决定整排的高度上限与跟拍速度：
 *    副歌冲得更高更快，安静的段落收着跳（但有上限，不会快到乱抖）。
 * 4. **粒子去掉径向渐变光晕**：用户要求"就是一颗一颗普通的小点"，改成实心小圆点，
 *    尺寸也缩小（[LetterSpectrumSpec.PARTICLE_RADIUS_FRACTION] 0.17 → 0.05）。
 *
 * ## 没搬什么
 *
 * 数据源沿用 PocketTune 自己的 [SpectrumBus]（ExoPlayer 音频管线 PCM 自算 FFT，
 * **零权限**），不引入酷狗那套 `Visualizer` 链路；段数用总线的 48 段，
 * 镜像关系按 `levels[段数−1−i]` 现算 —— 与原版 `fft[71−i]` 是同一条公式。
 * 也没有搬任何图片、动画文件或 native 库。
 *
 * 所有可调数字集中在 [LetterSpectrumSpec]，改观感只改那一处。
 *
 * ## 性能
 *
 * 与旧版 `EqualizerBars` 同样的做法：状态**只在 draw lambda 里读**（绘制期读快照
 * 只触发重绘、不重组）；粒子状态存在 `remember` 的数组里，draw 期不产生垃圾。
 */
object LetterSpectrumSpec {

    /** 段数。原版 72（1080 宽画布 → 每格 15px、柱宽 12px 的细柱）；
     *  SpectrumBus 是 48 段，draw 里线性插值上采样到 72 根。 */
    const val BAR_COUNT = 72

    /** 柱宽占一格的横向比例（原版 `cParam2.y = 0.8`）。
     *  2026-10-22 用户要求"柱子细一点、左右间距加到约半根柱宽"：0.8 → 0.667，
     *  于是间距 = 一格的 1/3 = 柱宽的 1/2，柱子本身也细了一点。 */
    const val BAR_WIDTH_FRACTION = 0.667f

    /**
     * 跳动时的横向"呼吸"：柱子越高越粗一点点（宽 ×(1 + 0.16×高度)），落下时收回原宽。
     * 2026-10-22 用户要求"往上跳的时候整体变大一点、下来又缩小，但微微一点、别夸张"。
     */
    const val BAR_PULSE_SCALE = 0.16f

    /** 横向柔边强度（原版 `cParam2.w = 1.0`）。0 = 硬边矩形，1 = 原版全柔边。 */
    const val EDGE_SOFTNESS = 1.0f

    /** 副柱（镜像通道）高度系数（原版 `spHeight2 * 0.8`）。 */
    const val SECONDARY_HEIGHT_SCALE = 0.8f

    /** 副柱透明度（原版 `color2 * 0.3`）。 */
    const val SECONDARY_ALPHA = 0.3f

    /**
     * 副层柱宽系数（相对主柱宽）。2026-10-22 用户要求"后面那层要看得出来"：
     * 副层比主柱宽一圈、画在最底层，主柱两侧会露出它的一点边 —— 这样它才是一条
     * 真正在动的第二层，而不是主柱顶上偶尔探头的一点残影。
     */
    const val SECONDARY_WIDTH_FRACTION = 1.25f

    /** 柱区占画布高度的比例。原版柱高上限是舞台的 0.4，这里按条带重算。 */
    const val HEIGHT_USE = 0.72f

    /** 播放中每根柱的最低可见高度（占柱区高）。0 = 完全按数据（原版语义：值 0 柱高 0，靠副柱残影垫底）。 */
    const val FLOOR_FRACTION = 0f

    /** 纵向渐变遮罩强度（原版 `MaskStrength1` 缺省 0.5）。 */
    const val MASK_STRENGTH = 0.5f

    /** 光晕模糊半径（原版 `doGaussBlur(30)` 且是下采样一半后模糊再放大，弥散范围等效 ~20dp+）。 */
    val GLOW_BLUR = 22.dp

    /** 光晕层整体不透明度（原版模糊产物直接叠回 + PolarLight 通道增强，比初版强）。 */
    const val GLOW_ALPHA = 0.65f

    /** 粒子数量（原版 `init(0xc)`）。 */
    const val PARTICLE_COUNT = 12

    /** 粒子横向铺开系数：原版 X ∈ [−1, 1) 正好满宽，0.98 留一点边。 */
    const val PARTICLE_X_SPREAD = 0.98f

    /** 粒子半径：原版 `gl_PointSize = size × 150px`（1080 空间）→ 最大直径 75px ≈ 半径 37.5px。
     *  2026-10-22 用户要求"粒子不要太大"，0.17 → 0.05（画布 72dp 时半径约 1.3~3.3dp）。 */
    const val PARTICLE_RADIUS_FRACTION = 0.05f

    /** 粒子上升位移系数：原版速度是 clip 空间量（舞台半高 540px），快粒 ≈ 56dp/s；
     *  此系数把行程校到同速（快粒 0.0129×2.5×216px ≈ 原版每帧位移）。 */
    const val PARTICLE_RISE_SCALE = 2.5f

    /** 原版动画帧率（`input.json` 的 `fr = 24`）。粒子的寿命/相位都以**帧**为单位。 */
    const val REF_FPS = 24f

}

/**
 * 播放页律动条：两层柔边柱 + 整层模糊光晕 + 纵向渐变遮罩 + 上升粒子。
 *
 * @param tint 柱体本色。对应原版 `SpectrumColor`：浅色封面给黑、其余给白
 *             （按背景底部的明暗选取）。
 * @param maskTop / @param maskBottom 纵向渐变遮罩的上/下颜色（原版 `TopColor`/`BottomColor`）。
 *             给 null 则不加遮罩。
 */
@Composable
fun LetterSpectrumBars(
    isPlaying: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    barCount: Int = LetterSpectrumSpec.BAR_COUNT,
    maxHeight: Dp = 72.dp,
    maskTop: Color? = null,
    maskBottom: Color? = null,
    maskStrength: Float = LetterSpectrumSpec.MASK_STRENGTH,
    showParticles: Boolean = true,
    reduceMotion: Boolean = false
) {
    // 播放/暂停的整排收放：spring，收下去时略微过冲再收住（沿用旧版律动条手感）。
    val amplitude = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        amplitude.animateTo(
            targetValue = if (isPlaying) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)
        )
    }

    // 真频谱（0..1，barCount 根）。只在 draw 里读 .value → 只重绘不重组。
    val spectrum = SpectrumBus.levels.collectAsStateWithLifecycle()

    // 显示值：每帧向最新采样逼近，把总线 ~20Hz 的采样补成 60fps 连续运动。
    val display = remember(barCount) { FloatArray(barCount) }
    // 副层（后面那层）显示值：吃【倒序】的条 + 更慢的跟随 → 和主层节奏完全不同。
    val ghost = remember(barCount) { FloatArray(barCount) }
    // 每根条自己的历史峰值（自动增益用）；motion[0]=激昂程度 energy、motion[1]=横向浪相位。
    val peaks = remember(barCount) { FloatArray(barCount) }
    val motion = remember { FloatArray(2) }
    val lastFrameMs = remember { LongArray(1) }

    // 重绘标记 + 帧时间：帧循环每帧改它们，draw 里读 → 每帧重绘。
    val redrawTick = remember { mutableFloatStateOf(0f) }
    val frameMs = remember { mutableLongStateOf(0L) }
    val particles = remember { SpectrumParticles(LetterSpectrumSpec.PARTICLE_COUNT) }
    val playing by rememberUpdatedState(isPlaying)

    val previewActive = LocalStylePreviewActive.current
    val inPreview = LocalStylePreviewScale.current != null
    val tick = previewActive && (!inPreview || isPlaying)
    LaunchedEffect(reduceMotion, tick, inPreview) {
        if (reduceMotion || !tick) return@LaunchedEffect
        while (true) {
            if (inPreview) {
                delay(50L)
                frameMs.longValue = SystemClock.uptimeMillis()
                redrawTick.floatValue += 1f
            } else {
                withFrameNanos { ns -> frameMs.longValue = ns / 1_000_000L; redrawTick.floatValue += 1f }
            }
        }
    }

    val barsLayer = rememberGraphicsLayer()
    val glowLayer = rememberGraphicsLayer()
    val useBlur = !inPreview && Build.VERSION.SDK_INT >= 31 && LetterSpectrumSpec.GLOW_BLUR.value > 0f
    val frozenAmp = remember { floatArrayOf(0f) }
    val frozenSpectrum = remember { arrayOf(FloatArray(0)) }

    Canvas(modifier.fillMaxWidth().height(maxHeight)) {
        val n = barCount
        if (n <= 0) return@Canvas

        @Suppress("UNUSED_EXPRESSION")
        redrawTick.value                       // draw 期读标记 → 每帧重绘（插值才连续）
        val nowMs = frameMs.longValue
        // 非激活预览卡片绝不订阅 SpectrumBus 的 60fps 状态，杜绝后台每帧击穿整页列表图层缓存。
        val amp = if (!inPreview || previewActive) {
            amplitude.value.also { frozenAmp[0] = it }
        } else frozenAmp[0]
        val lv = if (!inPreview || previewActive) {
            spectrum.value.also { frozenSpectrum[0] = it }
        } else frozenSpectrum[0]

        val canvasH = size.height
        val barZone = canvasH * LetterSpectrumSpec.HEIGHT_USE
        val floor = barZone * LetterSpectrumSpec.FLOOR_FRACTION
        val bottomY = canvasH
        val cell = size.width / n
        val barW = cell * LetterSpectrumSpec.BAR_WIDTH_FRACTION

        // ---- 帧间隔（夹紧到 8..40ms）：所有"每秒多少"的速度都乘它，掉帧也不会突然甩一下 ----
        val dt = if (lastFrameMs[0] == 0L) 1f / 60f
        else ((nowMs - lastFrameMs[0]).coerceIn(8L, 40L) / 1000f)
        lastFrameMs[0] = nowMs

        // ---- 这一帧有多"激昂"：总线平均响度的慢跟随 ----
        // 用户要求：旋律越激昂 → 跳得越高、越剧烈、越快；安静的段落收着跳。
        val srcN = lv.size
        var loud = 0f
        if (srcN > 0) {
            for (v in lv) loud += v
            loud /= srcN
        }
        motion[0] += (loud - motion[0]) * (dt * 2.4f).coerceAtMost(1f)
        val energy = motion[0].coerceIn(0f, 1f)
        // 横向"浪"的相位：越激昂走得越快（但封顶，太快就成乱抖的噪点了）。
        motion[1] += dt * (0.10f + 0.26f * energy)
        val wavePhase = motion[1]
        val drive = 0.80f + 0.40f * energy                              // 整排高度上限
        val attack = (0.30f + 0.34f * energy).coerceAtMost(0.68f)        // 跟拍速度
        val release = (0.10f + 0.12f * energy).coerceAtMost(0.24f)       // 回落速度

        // ---- 逐帧插值。总线 48 段 → 线性上采样到 n=72 根 ----
        if (srcN > 0) {
            for (i in 0 until n) {
                val t = i * (srcN - 1).toFloat() / (n - 1)
                val i0 = t.toInt().coerceIn(0, srcN - 1)
                val i1 = (i0 + 1).coerceIn(0, srcN - 1)
                val f = t - i0
                val raw = (lv[i0] * (1f - f) + lv[i1] * f).coerceIn(0f, 1f)

                // ---- 自动增益：每根条按【自己】的历史峰值归一 ----
                // 这是"不再是一座固定山峰"的关键：低频/高频天生比中频安静得多，
                // 固定的钟形权重（SpectrumBus 的 bellWeight）会把两端按死；各自归一之后
                // 每根条都有满幅空间，能量会跟着音乐在整排上跑来跑去。
                // 峰值衰得很慢（≈2.3s 半衰），所以它记的是"最近最响的时刻"，
                // 安静段落仍然比激昂段落矮 —— 不是无脑拉平。
                peaks[i] = if (raw > peaks[i]) raw else peaks[i] * (1f - 0.30f * dt)
                // 归一分量 + 原始分量混合：两端被抬起来，但中间的高低起伏（旋律形状）保留。
                val normalized = raw / maxOf(peaks[i], 0.15f)
                val gain = (0.35f * raw + 0.65f * normalized).coerceIn(0f, 1f)
                // ---- 横向浪：两个波峰在整排上来回推，位置和时间都不固定 ----
                val swell = 0.84f + 0.16f * sin(TAU * (i.toFloat() / n * 2f - wavePhase))
                val target = (gain * swell * drive).coerceIn(0f, 1f)
                display[i] += (target - display[i]) * (if (target > display[i]) attack else release)

                // ---- 副层（后面那层）：取【倒序】的那根条 + 慢得多的跟随 ----
                // 主层左端在跳的时候，副层那边是右端的值，还滞后一百多毫秒 ——
                // 两层节奏永远对不上，后面那层才看得出来（旧版两层是同一份数据，等于只有一层）。
                val ghostTarget = (display[n - 1 - i] * LetterSpectrumSpec.SECONDARY_HEIGHT_SCALE)
                    .coerceIn(0f, 1f)
                ghost[i] += (ghostTarget - ghost[i]) *
                    (0.10f + 0.10f * energy) * (dt * 60f).coerceAtMost(2f)
            }
        } else {
            for (i in 0 until n) {
                display[i] *= 0.9f
                ghost[i] *= 0.9f
            }
        }

        fun barHeight(v: Float, scale: Float): Float = (floor + (barZone - floor) * v) * scale

        val hasMask = maskTop != null && maskBottom != null && maskStrength > 0f
        val topC = if (hasMask) {
            val t = (maskStrength * amp).coerceIn(0f, 1f)
            maskTop!!.tintedBy(tint).premultiplied(t)
        } else Color.Transparent
        val botC = if (hasMask) {
            val t = (maskStrength * amp).coerceIn(0f, 1f)
            maskBottom!!.tintedBy(tint).premultiplied(t)
        } else Color.Transparent
        val zoneTop = bottomY - barZone
        val leadStop = if (bottomY > 0f) (zoneTop / bottomY).coerceIn(0f, 1f) else 0f

        val maskBrush = if (hasMask) {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to topC.copy(alpha = 0f),
                    leadStop to topC,
                    1f to botC
                ),
                startY = 0f,
                endY = bottomY
            )
        } else null

        // 统一在独立 GraphicsLayer 内部绘制柱体与遮罩（绝不嵌套 saveLayer，彻底解决 Android 16 RenderThread 递归崩溃）
        val renderBarsToLayer: DrawScope.() -> Unit = {
            // ---- 副层 ----
            for (i in 0 until n) {
                val ghostH = barHeight(ghost[i], 1f) * amp
                if (ghostH <= 0.5f) continue
                val cx = i * cell + cell / 2f
                val gw = barW * LetterSpectrumSpec.SECONDARY_WIDTH_FRACTION
                drawSoftBar(
                    left = cx - gw / 2f, width = gw,
                    top = bottomY - ghostH, bottom = bottomY,
                    color = tint, alpha = LetterSpectrumSpec.SECONDARY_ALPHA
                )
            }
            // ---- 主柱 ----
            for (i in 0 until n) {
                val h = display[i]
                val mainH = barHeight(h, 1f) * amp
                if (mainH <= 0.5f) continue
                val cx = i * cell + cell / 2f
                val w = barW * (1f + LetterSpectrumSpec.BAR_PULSE_SCALE * h)
                drawSoftBar(
                    left = cx - w / 2f, width = w,
                    top = bottomY - mainH, bottom = bottomY,
                    color = tint, alpha = 1f
                )
            }
            // 遮罩：SrcAtop 只在已有像素上着色，由于处于独立的 GraphicsLayer 中，不会影响页面背景
            if (maskBrush != null) {
                drawRect(
                    brush = maskBrush,
                    topLeft = Offset.Zero,
                    size = Size(size.width, bottomY),
                    blendMode = BlendMode.SrcAtop
                )
            }
        }

        // 1. 记录清晰层
        barsLayer.record { renderBarsToLayer() }

        // 2. 光晕层：独立图元录制 + BlurEffect（严禁嵌套录制 barsLayer，避免 RenderNode 环状引用）
        if (useBlur) {
            val blurPx = LetterSpectrumSpec.GLOW_BLUR.toPx()
            glowLayer.renderEffect = BlurEffect(blurPx, blurPx, TileMode.Decal)
            glowLayer.alpha = LetterSpectrumSpec.GLOW_ALPHA * amp
            glowLayer.record { renderBarsToLayer() }
            drawLayer(glowLayer)
        }

        // 3. 绘制清晰层
        drawLayer(barsLayer)

        // ---- 粒子 ----
        if (showParticles && !reduceMotion && amp > 0.01f) {
            val halfW = size.width / 2f
            val radiusUnit = canvasH * LetterSpectrumSpec.PARTICLE_RADIUS_FRACTION
            for (i in 0 until LetterSpectrumSpec.PARTICLE_COUNT) {
                if (particles.bornMs[i] == 0L) particles.respawn(i, nowMs, staggered = true)
                // 原版的 t 是【帧计数】，不是毫秒 —— 用 24fps 换算回帧。
                var age = (nowMs - particles.bornMs[i]) / 1000f * LetterSpectrumSpec.REF_FPS
                if (age > particles.life[i]) {
                    particles.respawn(i, nowMs, staggered = false)
                    age = 0f
                }
                if (age <= 0f) continue
                // r = 剩余寿命比例；α = α₀ × r³ × (sin(存活帧数 / 2) + 1.2)
                val r = (1f - age / particles.life[i]).coerceIn(0f, 1f)
                var a = particles.alpha[i] * r * r * r * (sin(age * 0.5f) + 1.2f)
                a = (a * amp).coerceIn(0f, 1f)
                if (a <= 0.01f) continue
                val y = bottomY - particles.speed[i] * age * LetterSpectrumSpec.PARTICLE_RISE_SCALE * canvasH
                if (y < -radiusUnit) continue
                val x = halfW + particles.x[i] * halfW * LetterSpectrumSpec.PARTICLE_X_SPREAD
                // 用户 2026-10-22："粒子不要太大"，尺寸映射从 0~1 收到 0.35~0.9 倍半径单元。
                val radius = (0.35f + 0.55f * (particles.size[i] / 0.5f)) * radiusUnit
                if (radius <= 0.4f) continue
                // 用户 2026-10-22：去掉周围那圈径向渐变光晕，就是一颗一颗普通的小圆点，
                // 靠透明度一虚一实地呼吸、往上飘。
                drawCircle(
                    color = tint.copy(alpha = a),
                    radius = radius,
                    center = Offset(x, y)
                )
            }
        }
    }
}

/**
 * 一根柱：横向 smoothstep 柔边（原版 `drawCylinder`），纵向硬截断（原版按 y 直接裁）。
 *
 * 原版 `smoothness = cParam2.w × 柱宽 × 0.5`，即柔边带占柱宽一半。
 * `smoothstep(0, s, x)` 在归一化横坐标上的取值落点：x=0.125→0.156、0.25→0.5、0.375→0.784，
 * 右半边镜像。`s` 作为整体强度缩放，让 [LetterSpectrumSpec.EDGE_SOFTNESS] 可调。
 */
private fun DrawScope.drawSoftBar(
    left: Float,
    width: Float,
    top: Float,
    bottom: Float,
    color: Color,
    alpha: Float
) {
    val h = bottom - top
    if (h <= 0.5f || width <= 0.5f || alpha <= 0.005f) return
    val s = LetterSpectrumSpec.EDGE_SOFTNESS.coerceIn(0f, 1f)
    val e1 = 0.156f * s
    val e2 = 0.500f * s
    val e3 = 0.784f * s
    fun at(k: Float): Color = color.copy(alpha = alpha * (1f - s + k))
    // 用户定稿：平头柱，仅左上/右上角一点不明显的 R 角（非 90° 直角，也非半圆胶囊）。
    val r = minOf(width, h) * 0.30f
    scratchBarPath.reset()
    scratchBarPath.addRoundRect(
        RoundRect(
            rect = Rect(left, top, left + width, bottom),
            topLeft = CornerRadius(r, r),
            topRight = CornerRadius(r, r),
            bottomLeft = CornerRadius.Zero,
            bottomRight = CornerRadius.Zero
        )
    )
    clipPath(scratchBarPath) {
        drawRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.000f to color.copy(alpha = 0f),
                    0.125f to at(e1), 0.250f to at(e2), 0.375f to at(e3),
                    0.500f to color.copy(alpha = alpha),
                    0.625f to at(e3), 0.750f to at(e2), 0.875f to at(e1),
                    1.000f to color.copy(alpha = 0f)
                )
            ),
            topLeft = Offset(left, top),
            size = Size(width, h)
        )
    }
}

/** drawSoftBar 的复用路径（UI 线程独占，避免每帧 72 次分配）。 */
private val scratchBarPath = androidx.compose.ui.graphics.Path()

/** 原版遮罩颜色是预乘的（`cParam1.xyz × MaskStrength1` 配 `alpha = MaskStrength1`），照做。 */
private fun Color.premultiplied(f: Float): Color =
    Color(red = red * f, green = green * f, blue = blue * f, alpha = alpha * f)

/**
 * 原版最后一步是 `spectrumOutTarget × SpectrumColor`（`BasicFragment` 的
 * `gl_FragColor = texture2D(sDiffMap, vTexCoord) * vColor`）。
 * 黑 SpectrumColor 会把遮罩色一并乘成黑，所以浅色封面下黑条没有纵向渐变 —— 照做。
 */
fun Color.tintedBy(tint: Color): Color =
    Color(red = red * tint.red, green = green * tint.green, blue = blue * tint.blue, alpha = alpha)

/**
 * 粒子状态（纯数组，draw 期读写，不产生垃圾）。
 *
 * 全部随机量由**同一个种子**派生 —— 原版 `LetterParticleSystem::updateWithTimestamp`
 * 就是这样：`rand()` 一次后 `str w0,[x19,#0x78]` 存种子，之后每个取模都读它。
 */
private class SpectrumParticles(private val count: Int) {
    val x = FloatArray(count)        // X ∈ [−1, 1)
    val speed = FloatArray(count)    // 每帧上升量 ∈ [0.0005, 0.0129)
    val alpha = FloatArray(count)    // 初始 α ∈ [0.3, 0.8)
    val life = FloatArray(count)     // 寿命（帧）∈ [10, 39]
    val size = FloatArray(count)     // 大小 ∈ [0, 0.5]
    val offset = FloatArray(count)   // 相位（帧）∈ [0, 99]
    val bornMs = LongArray(count)

    /** 取一个种子并派生这一颗的全部参数。`staggered` = 首帧按相位错开出生，避免 12 颗同时冒出来。 */
    fun respawn(i: Int, nowMs: Long, staggered: Boolean) {
        // 原版 rand() 非负；Kotlin nextInt 可能为负，抹掉符号位再取模，取模语义一致。
        val s = Random.nextInt() and 0x7FFFFFFF
        x[i] = 2f * ((s % count).toFloat() / count) - 1f
        speed[i] = 0.0005f + (s % 100) / 8000f
        alpha[i] = 0.3f + (s % 128) / 255f
        life[i] = (10 + s % 30).toFloat()
        size[i] = (s % 255) / 255f * 0.5f
        offset[i] = (s % 100).toFloat()
        val offsetMs = (offset[i] / LetterSpectrumSpec.REF_FPS * 1000f).toLong()
        bornMs[i] = if (staggered) nowMs - offsetMs else nowMs
    }
}

// Hysteresis keeps a moving background near mid-grey from flashing black/white.
internal fun useDarkSpectrumInk(luma: Float, previous: Boolean? = null): Boolean =
    luma >= when (previous) {
        true -> 0.42f
        false -> 0.54f
        null -> 0.48f
    }

@Composable
internal fun rememberSpectrumBackgroundLight(path: String?, fallback: Color, dimmed: Boolean): Boolean {
    val context = LocalContext.current.applicationContext
    // The bottom of the static cover is darkened by the player's gradient scrim.
    val retention = if (dimmed) 1f - PlayerBackdropSpec.SCRIM_BOTTOM_ALPHA * 0.8f else 1f
    val fallbackLuma = (fallback.red * 0.299f + fallback.green * 0.587f + fallback.blue * 0.114f) * retention
    var darkInk by remember { mutableStateOf(useDarkSpectrumInk(fallbackLuma)) }
    LaunchedEffect(path, dimmed, fallback) {
        val measured = withContext(Dispatchers.IO) {
            val image = path?.takeIf { it.isNotBlank() }?.let { CoverBitmapCache.load(context, it) }
            image?.let {
                com.pocket.tune.ui.player.flow.sampleBitmapRegionLuma(
                    it.asAndroidBitmap(), startXFrac = 0.2f, endXFrac = 0.8f, startYFrac = 0.78f
                ) * retention
            }
        }
        darkInk = useDarkSpectrumInk(measured ?: fallbackLuma)
    }
    return darkInk
}
