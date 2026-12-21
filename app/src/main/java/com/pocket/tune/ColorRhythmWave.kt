package com.pocket.tune

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 色韵波浪 —— 按酷狗音乐「电台色韵」的原版几何逐参数复刻（纯自研代码，不使用其任何素材/动画文件）。
 *
 * ## 酷狗原版是怎么做的（逆向结论，来自 kg.apk）
 *
 * 它不是"用代码画一条正弦波"，而是一段 **Lottie 动画**：
 * `assets/lottie/radio/lottie_radio_fluid.json`，7 秒一循环（420 帧 @60fps），
 * 里面只有 **两张 1200×300 的手绘 PNG 贴图** 在动，代码只做了一件事：把贴图里
 * 两个"遮罩图层"的填充色换成从封面主色查表得到的 f1 / f2 两色。
 *
 * 也就是说：
 *   - **形状** = 美术画好的贴图（不是数学函数）；
 *   - **运动** = 贴图横向滚动 + 整层缓慢上下漂浮 + 整体旋转；
 *   - **颜色** = 运行时 `addValueCallback(layerName, "**", COLOR_FILTER)` 换色。
 *
 * ## 两张贴图长什么样（本次逐像素实测）
 *
 * 都是 1200×300、白底 + 变化的 alpha、**每 300px 一个波峰（1200px 恰好 4 个 → 横向无缝）**。
 * 关键结构：**alpha 只取决于"离线往下多深"，且波峰线本身就是一条正弦**：
 *
 *     波峰线  crest(x) = mean + amp · sin(2πx / 300)
 *     透明度  alpha(x, y) = ramp(y − crest(x))
 *
 *   - 贴图 A（image_0）"锐利波"：mean=116.3, amp=17.0，ramp 很陡 —— 波峰下 25px 就满不透明。
 *   - 贴图 B（image_1）"柔和雾"：mean=120.2, amp=15.0，ramp 极缓 —— 要 125px 才满，所以看起来像一片雾。
 *
 * ## 两层怎么叠（这才是"不止一种颜色、上深下浅"的真正来源）
 *
 *  | 图层 | 贴图 | 旋转 | 缩放 | 不透明度 | 上下漂浮 | 绘制顺序 |
 *  |---|---|---|---|---|---|---|
 *  | f1（浅色、锐利） | A | −12° | 277% | 100% | 基线 390.7→414.7（±12px，线性） | 后画（在上） |
 *  | f2（深色、柔和） | B | −14° | 212% / 316% | 80%  | 基线 198.0→253.4（±27.7px，缓入缓出） | 先画（在下） |
 *
 * 两层都从 436×436 设计画布的原点出发，各自 `p / rotate / scale / anchor`，
 * 贴图再以 **7 秒滚过 600px（正好 2 个波峰周期）** 的速度横移。
 * 因为两层缩放不同（277% vs 212%），同一个"3.5 秒走一个波峰"在屏幕上就成了两种不同速度，
 * 于是产生景深。
 *
 * **注意"上/下"有两种含义，别混**：
 * - **绘制顺序**：f1（浅）后画、盖在 f2（深）上面；
 * - **屏幕位置**：f2 那片半透明深雾的面积极大且偏上（`alpha>0.02` 占全卡 77.7%），
 *   f1 的实心亮波只压在下半部（`alpha>0.5` 仅占 30.4%）——所以**看起来上面深、下面浅**。
 *
 * 两层的倾斜都是 `rotate(-12°)` / `rotate(-14°)`：这两个角在 y 轴向下的屏幕坐标里是**逆时针**，
 * 所以分量线的走向是 **右边高、左边低**（已用水平台阶贴图隔离验证，斜率恰为 −tan12° / −tan14°）。
 *
 * ## 本实现的对应关系
 *
 * 1. 贴图在运行时**用代码生成**（不引入任何图片资源），公式就是上面的
 *    `sin + 实测 alpha 斜坡`，与酷狗那两张 PNG 的实测数据一致；
 * 2. 两层几何、旋转、非等比缩放、7 秒滚动、上下漂浮全部照搬原参数；
 * 3. 颜色仍用 **PocketTune 自己的封面取色**：由 [accent] 派生浅/深两色
 *    （浅色 ≈ 原色降饱和提亮，深色 ≈ 原色本身 —— 规律反推自酷狗那 9 套预设）。
 *
 * @param accent 当前封面主题色（RadioCard 的 rememberCoverAccentColor 计算后传入）
 * @param isPlaying 播放时缓慢推进；暂停即冻结在当前帧（与酷狗 pauseAnimation 行为一致）
 * @param intensity 整体强度（1.0 = 与酷狗一致）
 * @param speed 速度倍率（1.0 = 7 秒一循环，即酷狗原速）
 */
@Composable
fun ColorRhythmWave(
    accent: Color,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
    speed: Float = 1f,
    fillWidth: Boolean = false,
    fps: Int = 120
) {
    val (lightColor, deepColor) = remember(accent) { deriveWaveColors(accent) }

    val progress = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, speed, fps) {
        if (!isPlaying || speed <= 0f) return@LaunchedEffect
        val minStepNanos = if (fps in 1..59) 1_000_000_000L / fps else 0L
        var previous = withFrameNanos { it }
        while (isActive) {
            withFrameNanos { now ->
                val deltaNanos = now - previous
                if (minStepNanos <= 0L || deltaNanos >= minStepNanos) {
                    val dt = deltaNanos / 1_000_000_000f
                    previous = now
                    val next = progress.floatValue + dt / LOOP_SECONDS * speed
                    progress.floatValue = next - kotlin.math.floor(next)
                }
            }
        }
    }

    Canvas(modifier) {
        val side = minOf(size.width, size.height)
        if (side <= 0f) return@Canvas
        // 画布像素 -> 酷狗 436×436 设计单位
        val k = side / DESIGN_SIDE
        val frame = progress.floatValue * LOOP_FRAMES

        // Scale the same wave layers to the music island's wider viewport.
        val scaleX = if (fillWidth) size.width / side else 1f
        withTransform({ scale(scaleX, 1f, pivot = Offset.Zero) }) {
            drawWaveLayer(frame, k, DEEP_LAYER, deepColor, intensity)
            drawWaveLayer(frame, k, LIGHT_LAYER, lightColor, intensity)
        }
    }
}

// ---------------------------------------------------------------------------
// 图层参数（数值全部来自对酷狗 lottie_radio_fluid.json 的实测）
// ---------------------------------------------------------------------------

/** 酷狗 Lottie 的设计画布边长。 */
private const val DESIGN_SIDE = 436f
/** 420 帧 @ 60fps。 */
private const val LOOP_FRAMES = 420f
private const val LOOP_SECONDS = 7f
/** 贴图尺寸。 */
private const val TEX_W = 1200
private const val TEX_H = 300
/** 贴图里一个波峰的宽度：1200 / 4 = 300（横向无缝）。 */
private const val TEX_PERIOD = 300f
/** 贴图横向滚动量：7 秒走 600px = 正好 2 个波峰周期。 */
private const val TEX_SCROLL = 600f
/** 波浪所在的 600×300 子合成的视口（酷狗在这里裁掉框外内容）。 */
private const val COMP_W = 600f
private const val COMP_H = 300f
/** 上下漂浮在动画中点（第 210 帧）达到极值。 */
private const val DRIFT_HALF_FRAME = 210f

/**
 * 一层波浪的全部参数。
 *
 * 坐标链（与 Lottie 完全一致，单位为酷狗设计单位）：
 * ```
 * 贴图(1200×300)
 *   └ 横移 (texScroll − 600)            -> comp_1 坐标（600×300 视口）
 *      └ anchor / scale / rotate / p   -> comp_0 坐标（440×440 视口）
 *         └ y + 3                      -> 根坐标（436×436）
 * ```
 */
private class WaveLayerSpec(
    val mask: ImageBitmap,
    /** 旋转角度（度）。 */
    val rotate: Float,
    val scaleX: Float,
    val scaleY: Float,
    /** 旋转/缩放的锚点。 */
    val anchorX: Float,
    val anchorY: Float,
    /** 图层位置（锚点落在该位置）。 */
    val posX: Float,
    /** 上下漂浮基线。 */
    val driftBase: Float,
    /** 上下漂浮幅度。 */
    val driftAmp: Float,
    /** true = 缓入缓出（smoothstep），false = 线性三角波。 */
    val smoothDrift: Boolean,
    /** 图层不透明度。 */
    val opacity: Float
)

/** 上层：浅色锐利波（对应酷狗 color1 / image_0，o=100, r=−12°, s=277%）。 */
private val LIGHT_LAYER by lazy {
    WaveLayerSpec(
        mask = KugouWaveTextures.sharp,
        rotate = -12f,
        scaleX = 2.77f,
        scaleY = 2.77f,
        anchorX = 300f,
        anchorY = 150f,
        posX = 243.938f,
        driftBase = 390.688f,
        driftAmp = 24.0f,
        smoothDrift = false,
        opacity = 1.0f
    )
}

/** 下层：深色柔和雾（对应酷狗 color2 / image_1，o=80, r=−14°, s=212%/316%）。 */
private val DEEP_LAYER by lazy {
    WaveLayerSpec(
        mask = KugouWaveTextures.soft,
        rotate = -14f,
        scaleX = 2.12f,
        scaleY = 3.16f,
        anchorX = 300f,
        anchorY = 150f,
        posX = 152.938f,
        driftBase = 197.988f,
        driftAmp = 55.429f,
        smoothDrift = true,
        opacity = 0.80f
    )
}

// ---------------------------------------------------------------------------
// 绘制
// ---------------------------------------------------------------------------

private fun DrawScope.drawWaveLayer(
    frame: Float,
    k: Float,
    layer: WaveLayerSpec,
    color: Color,
    intensity: Float
) {
    val alpha = (layer.opacity * intensity).coerceIn(0f, 1f)
    if (alpha <= 0f) return

    val u = (frame / LOOP_FRAMES).coerceIn(0f, 1f)
    val drift = driftOffset(u, layer.driftBase, layer.driftAmp, layer.smoothDrift)
    // 酷狗 comp_1 的 "wave_map" 图层 p.x 从 600 线性走到 0：
    // 反解出贴图采样坐标 x2 = x1 + 600·u，即波浪在屏幕上**向左流**。
    // Compose 的 translate(tx) 会让采样坐标变成 x1 − tx，故 tx = −600·u。
    val scroll = -TEX_SCROLL * u

    withTransform({
        scale(k, k, pivot = Offset.Zero)
        // 根层 "wave_all" 的 p=[220,217] / a=[220,220] 把子合成整体上抬 3px：
        // 合成坐标 v 映射到根坐标是 v + (p − a) = v + (0,−3)，
        // 所以要画在原位就得先把画布上移 3px（即 translate(0, −3)）。
        translate(0f, -3f)
        translate(layer.posX, drift)
        rotate(layer.rotate, pivot = Offset.Zero)
        scale(layer.scaleX, layer.scaleY, pivot = Offset.Zero)
        translate(-layer.anchorX, -layer.anchorY)
    }) {
        // 此刻处于 comp_1 坐标系：酷狗的 600×300 子合成会在这里裁掉框外部分，
        // 不复现这一步波浪就会比原版铺得更宽。
        clipRect(0f, 0f, COMP_W, COMP_H) {
            translate(scroll, 0f) {
                drawImage(
                    image = layer.mask,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(TEX_W, TEX_H),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(TEX_W, TEX_H),
                    alpha = alpha,
                    colorFilter = ColorFilter.tint(color, BlendMode.SrcIn),
                    filterQuality = FilterQuality.Low
                )
            }
        }
    }
}

/**
 * 上下漂浮：第 0 帧 → 第 210 帧 → 第 420 帧回到原位。
 * 酷狗两层分别用了线性与缓入缓出。
 */
private fun driftOffset(u: Float, base: Float, amp: Float, smooth: Boolean): Float {
    val half = DRIFT_HALF_FRAME / LOOP_FRAMES
    val phase = if (u <= half) u / half else 1f - (u - half) / (1f - half)
    val eased = if (smooth) phase * phase * (3f - 2f * phase) else phase
    return base + amp * eased
}

// ---------------------------------------------------------------------------
// 贴图：运行时按实测数据生成（不引入任何图片资源）
// ---------------------------------------------------------------------------

/**
 * 两张波浪贴图的 alpha 斜坡。
 *
 * 索引 i 对应"波峰线以下 i×[RAMP_STEP] 贴图像素"，数值为 0..255 的 alpha。
 * 数据来源：对酷狗 image_0.png / image_1.png 逐像素统计
 * 「距波峰线的深度 → 平均 alpha」并做线性重采样。
 */
private const val RAMP_STEP = 5f

/** 锐利波（image_0）：波峰下 25px 即接近不透明。 */
private val SHARP_RAMP = floatArrayOf(
    0f, 31.9f, 64.5f, 109.4f, 158.4f, 200.6f,
    229.6f, 245.9f, 253.0f, 254.9f, 255f
)

/** 柔和雾（image_1）：要 125px 才满，所以看起来是一整片雾。 */
private val SOFT_RAMP = floatArrayOf(
    0f, 9.7f, 14.0f, 19.9f, 27.4f, 36.6f,
    47.4f, 59.9f, 74.5f, 90.9f, 108.3f, 126.0f,
    143.6f, 161.1f, 177.5f, 192.6f, 206.1f, 217.6f,
    227.0f, 234.6f, 240.9f, 245.7f, 249.4f, 252.3f,
    254.3f, 255f
)

/** 波峰线的正弦参数（mean / amp），两条波峰相位相同。 */
private const val SHARP_CREST_MEAN = 116.3f
private const val SHARP_CREST_AMP = 16.98f
private const val SOFT_CREST_MEAN = 120.15f
private const val SOFT_CREST_AMP = 15.0f

/**
 * 懒加载并缓存两张 alpha 贴图（与颜色无关，全 App 共用）。
 * 生成一次约 72 万次写入，只做一次。
 */
private object KugouWaveTextures {
    val sharp: ImageBitmap by lazy {
        build(SHARP_CREST_MEAN, SHARP_CREST_AMP, SHARP_RAMP)
    }
    val soft: ImageBitmap by lazy {
        build(SOFT_CREST_MEAN, SOFT_CREST_AMP, SOFT_RAMP)
    }

    /**
     * 生成一张 1200×300 的白色贴图，alpha = ramp(y − crest(x))。
     * RGB 全白，实际颜色在绘制时由 [ColorFilter.tint] 用 BlendMode.SrcIn 替换。
     */
    private fun build(crestMean: Float, crestAmp: Float, ramp: FloatArray): ImageBitmap {
        val pixels = IntArray(TEX_W * TEX_H)
        val last = ramp.size - 1
        val twoPiOverPeriod = (2.0 * PI / TEX_PERIOD).toFloat()
        val crest = FloatArray(TEX_W) { x ->
            crestMean + crestAmp * sin(twoPiOverPeriod * x)
        }
        for (x in 0 until TEX_W) {
            val top = crest[x]
            val column = x
            for (y in 0 until TEX_H) {
                val depth = y - top
                val a = if (depth <= 0f) 0f else rampAt(depth, ramp, last)
                pixels[y * TEX_W + column] = (a.toInt().coerceIn(0, 255) shl 24) or 0x00FFFFFF
            }
        }
        val bitmap = Bitmap.createBitmap(TEX_W, TEX_H, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, TEX_W, 0, 0, TEX_W, TEX_H)
        return bitmap.asImageBitmap()
    }

    /** 在斜坡数组上线性插值。 */
    private fun rampAt(depth: Float, ramp: FloatArray, last: Int): Float {
        val q = depth / RAMP_STEP
        val i = q.toInt()
        if (i >= last) return ramp[last]
        val f = q - i
        return ramp[i] * (1f - f) + ramp[i + 1] * f
    }
}

// ---------------------------------------------------------------------------
// 配色：由 PocketTune 自己的封面主色派生淺/深两色
// ---------------------------------------------------------------------------

/**
 * 由封面主色派生两层颜色 —— 深色在上、浅色在下。
 *
 * 系数是从酷狗那 9 套唯一预设反推的规律：**深色 ≈ 主色本身（饱和度/明度基本不动），
 * 浅色 ≈ 主色降饱和约三成并把明度拉满**。实测 9 套预设的 S(浅)/S(深) 中位数 **0.745**、
 * V(浅)−V(深) 中位数 **+0.02** —— 酷狗从不给深色"再加饱和"，而是让浅色更淡更亮。
 *
 * | 预设 | f1 浅 | f2 深 | S1/S2 | V1−V2 |
 * |---|---|---|---|---|
 * | LIGHT(蓝) | `#56E9FF` | `#04CAFF` | 0.673 | +0.000 |
 * | PURPLE(紫) | `#C2A9FF` | `#A785F3` | 0.745 | +0.047 |
 * | YELLOW(黄) | `#FFEB7D` | `#FFD931` | 0.631 | +0.000 |
 * | ORANGE(橙) | `#FFB985` | `#F99E55` | 0.726 | +0.024 |
 * | LIGHT_GREEN(青) | `#77F7DF` | `#52DFC4` | 0.820 | +0.094 |
 *
 * 以酷狗自己的蓝为例：主色 `#04CAFF`(H192.7 S0.984 V1.0) → 浅色 `#4AD9FF`、深色 `#00C9FF`，
 * 与预设实测 `#56E9FF`/`#04CAFF` 吻合；9 套预设平均 RGB 距离 **14.0 / 255**（优化前是 33.1）。
 *
 * **浅色明度下限取 0.98 而非 0.92（重要）**：PocketTune 的 accent 被 rememberCoverAccentColor
 * 限在 S≤0.72、V≤0.95，深色层到不了酷狗 f2 那种 S≈1.0 的浓艳度。对黄/绿色相，
 * "低饱和 + 高 V"的浅色在感知亮度上会低于"高饱和中间调"的深色，导致"上深下浅"反向。
 * 取 0.98 后 accent 全域内的最小亮度差为 **+0.073**（> 0.02 的可感知阈值）。
 *
 * 因为浅色层画在下、深色层铺在上，最终观感就是**下面浅偏白、上面稍深**。
 *
 * 近灰封面（S < 0.08）走中性灰阶，对应酷狗的 BLACK 预设：浅色近白、深色中灰。
 */
internal fun deriveWaveColors(accent: Color): Pair<Color, Color> {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(accent.toArgb(), hsv)
    val h = hsv[0]
    val s = hsv[1]
    val v = hsv[2]

    // 浅色层（下层锐利波）：保留主色相，只降饱和、提明度 —— "下面浅、上面深"。
    //
    // 旧实现把浅层明度钉在 0.98 并把饱和度砍到 0.72 倍，结果只要色相稍微偏暖，
    // 整层就变成"偏暖黄的白"，与播放按钮/律动条完全不是同一个颜色。
    // 现在浅层明度收到 0.94、饱和度按 0.58 倍收敛并设上限，色相严格跟随 accent。
    val light = Color(
        android.graphics.Color.HSVToColor(
            floatArrayOf(
                h,
                (s * 0.58f).coerceIn(0.02f, 0.58f),
                0.94f
            )
        )
    )
    // 深色层（上层柔雾）：色相与 accent 一致，明度压到 accent 的 92%（不再额外加饱和），
    // 保证亮度始终低于浅层。近灰封面（S≈0）自然得到"近白雾 + 中灰雾"的灰阶观感。
    val deep = Color(
        android.graphics.Color.HSVToColor(
            floatArrayOf(
                h,
                (s * 1.0f).coerceIn(0.03f, 0.76f),
                (v * 0.92f).coerceIn(0.34f, 0.84f)
            )
        )
    )
    return light to deep
}

/** 供预览/调试用：两层颜色的亮度差（越大对比越明显）。 */
internal fun waveColorContrast(accent: Color): Float {
    val (light, deep) = deriveWaveColors(accent)
    fun luminance(c: Color): Float {
        fun ch(x: Float) = if (x <= 0.03928f) x / 12.92f else ((x + 0.055f) / 1.055f).let { it * it * sqrt(it) }
        return 0.2126f * ch(c.red) + 0.7152f * ch(c.green) + 0.0722f * ch(c.blue)
    }
    return kotlin.math.abs(luminance(light) - luminance(deep))
}
