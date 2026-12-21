package com.pocket.tune.ui.player

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.abs
import kotlin.math.exp

/**
 * 进度条「水波冲击」的 alpha 贴图 —— 运行时用代码生成，不引入任何图片资源。
 *
 * ## 为什么走贴图而不是每帧画矢量
 *
 * 首页左上角毛玻璃卡片那条波浪（`ColorRhythmWave.kt`）用的是酷狗那套做法：
 * **形状是提前画好的贴图，代码只负责横向滚动 + 换色**。矢量每帧要算路径、描边、
 * 抗锯齿，粒子和圆环一多就掉帧；贴图每帧只是几次 `drawImage`，成本几乎为零。
 * 那条波浪能在首页一直转而不掉帧，靠的就是这个。
 *
 * 这里把同一个思路搬到 6dp 高的进度条上：贴图里的形状就是一串「竖直圆环」的
 * 横切面 —— 环心在周期中点，两侧各一条主弧，里面再套两道细水纹，纵向用抛物线
 * 让弧线在条中间往右鼓出去（看着是弧，不是直条）。滚动时就是一圈圈波纹往右推。
 *
 * ## 无缝
 *
 * 贴图宽 [TEX_W] 恰好是两个环周期（[PERIOD]），滚动量永远是周期的整数倍，
 * 所以横向平铺不会出现接缝，也不会在相位归零时跳一下。
 */
internal object ProgressWaveTextures {

    /** 贴图宽度（像素）。必须是 [PERIOD] 的整数倍。 */
    const val TEX_W = 512

    /** 贴图高度（像素）。绘制时会等比缩放到进度条的实际高度。 */
    const val TEX_H = 64

    /** 一个「圆环」在贴图里占的宽度：512 / 256 = 每张贴图 2 个环。 */
    const val PERIOD = 256f

    /**
     * 主层：锐利的水波脊线。
     * 弧很窄（半宽 5.2% 周期），滚动时像一圈圈清晰的水纹扫过去。
     */
    val sharp: ImageBitmap by lazy {
        build(crestHalfWidth = 0.052f, innerAlpha = 0.55f, bow = 20f)
    }

    /**
     * 副层：宽而淡的雾，垫在主层下面做景深。
     * 半宽 10.5% 周期，几乎糊成一片，只提供"水在流动"的底噪。
     */
    val soft: ImageBitmap by lazy {
        build(crestHalfWidth = 0.105f, innerAlpha = 0.30f, bow = 30f)
    }

    /**
     * 生成一张 [TEX_W]×[TEX_H] 的白色贴图，只有 alpha 有内容。
     * RGB 全白，实际颜色由绘制时的 `ColorFilter.tint(color, SrcIn)` 替换。
     *
     * @param crestHalfWidth 主弧的半宽（占一个周期的比例），越小越锐利
     * @param innerAlpha 环内两道细水纹的相对强度
     * @param bow 弧线在条中线处的横向鼓出量（贴图像素）
     */
    private fun build(crestHalfWidth: Float, innerAlpha: Float, bow: Float): ImageBitmap {
        val pixels = IntArray(TEX_W * TEX_H)
        for (y in 0 until TEX_H) {
            // -1（上沿）.. 1（下沿）
            val ny = (y + 0.5f) / TEX_H.toFloat() * 2f - 1f
            // 抛物线：中间最鼓、上下两端回到原位 —— 一条横切面上看到的就是「弧」
            val bend = bow * (1f - ny * ny)
            // 纵向光衰：中线最亮，上下边缘留 45%，避免变成一整根实心竖条
            val verticalGain = 0.45f + 0.55f * (1f - abs(ny) * abs(ny))
            for (x in 0 until TEX_W) {
                val a = crest(x + bend, crestHalfWidth, innerAlpha) * verticalGain
                val alpha = (a * 255f).toInt().coerceIn(0, 255)
                pixels[y * TEX_W + x] = (alpha shl 24) or 0x00FFFFFF
            }
        }
        val bitmap = Bitmap.createBitmap(TEX_W, TEX_H, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, TEX_W, 0, 0, TEX_W, TEX_H)
        return bitmap.asImageBitmap()
    }

    /**
     * 一个周期内的环剖面，返回 0..1。
     *
     * 环心在 u = 0.5：两条主弧落在 0.28 / 0.72，环内两道细水纹落在 0.44 / 0.56。
     * 环与环之间（u ≈ 0 与 1）是空的，滚起来才有"一记一记"的间隙。
     */
    private fun crest(x: Float, halfWidth: Float, innerAlpha: Float): Float {
        var u = (x % PERIOD) / PERIOD
        if (u < 0f) u += 1f
        val main = band(u, 0.28f, halfWidth) + band(u, 0.72f, halfWidth)
        val inner = band(u, 0.44f, halfWidth * 1.5f) + band(u, 0.56f, halfWidth * 1.5f)
        return (main + inner * innerAlpha).coerceIn(0f, 1f)
    }

    /** 以 [center] 为峰的高斯带，[halfWidth] 处衰减到 37%。首尾环绕，保证无缝。 */
    private fun band(u: Float, center: Float, halfWidth: Float): Float {
        var d = abs(u - center)
        if (d > 0.5f) d = 1f - d
        val t = d / halfWidth
        return exp(-t * t)
    }
}
