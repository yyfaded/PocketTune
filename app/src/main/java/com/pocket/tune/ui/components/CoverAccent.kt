package com.pocket.tune.ui.components

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * 全工程唯一的「封面取色」实现。
 *
 * 原先有两套：首页毛玻璃卡片的 [rememberCoverAccentColor]（饱和度平方加权 + 色相圆周平均 +
 * 黑白封面识别）与播放页的 `rememberDominantColor`（AndroidX Palette 的 dominant/vibrant）。
 * 同一个封面在首页是青绿、进播放页却偏黄偏灰，就是两套算法口径不同造成的。
 *
 * 现在统一走这一份：首页卡片、播放页进度条、律动条遮罩、色晕、按钮全部取同一个颜色。
 */

private val coverAccentCache = LruCache<String, Color>(64)

/**
 * 从当前播放歌曲封面提取主色调（ShiYin 经典原版方案 + 噪点压制与连续防闪记忆）：
 * - 进程级 LruCache 缓存：二次切歌立即命中，首帧零等待、零突变；
 * - 当前组件保留自己的过渡色，避免其它封面的颜色在页面重建时串进来；
 * - 64×64 双线性混色 + HSV 抑制暗部噪点，过渡使用 500ms 丝滑补间。
 */
@Composable
fun rememberCoverAccentColor(
    artworkPath: String?,
    fallbackColor: Color,
    /**
     * 是否自带 500ms 补间。
     *
     * 首页毛玻璃卡传 false，由卡片自己用**一条** animateColorAsState 统一过渡 ——
     * 否则「默认槽位色 → 真封面取色」会套两层补间，看起来像连变了两次颜色。
     */
    animate: Boolean = true,
    /**
     * 还没取过色的新封面，先等它稳定这么久再开工。
     *
     * 冷启动时队列恢复 / 封面陆续落盘会让 artworkPath 连换好几次，逐次取色就是
     * 用户看到的「蓝 → 粉 → 绿黄 → 粉」。缓存命中的不受影响（先查缓存再等）。
     */
    settleMs: Long = 260L,
    artwork: Bitmap? = null
): Color {
    val context = LocalContext.current
    val coverKey = artworkPath?.takeIf { it.isNotBlank() }
    val coverBitmap = artwork?.takeIf { coverKey == null && !it.isRecycled }
    val cachedColor = coverKey?.let { coverAccentCache.get(it) }
    var previousAccent by remember { mutableStateOf(fallbackColor) }
    var extractedColor by remember(coverKey, coverBitmap) {
        mutableStateOf(if (coverKey == null && coverBitmap == null) fallbackColor else cachedColor ?: previousAccent)
    }

    LaunchedEffect(coverKey, coverBitmap, fallbackColor) {
        if (coverKey == null) {
            extractedColor = coverBitmap?.let { bitmap ->
                withContext(Dispatchers.Default) { runCatching { accentFromCover(bitmap) }.getOrNull() }
            } ?: fallbackColor
            return@LaunchedEffect
        }
        val cached = coverAccentCache.get(coverKey)
        if (cached != null) {
            extractedColor = cached
            return@LaunchedEffect
        }
        // 没有缓存：先给这个 key 一点"稳定期"。稳定期内 key 又变了的话，这个
        // LaunchedEffect 会被取消，根本不会开始算 —— 启动阶段只有最后一个封面会取色。
        if (settleMs > 0) delay(settleMs)
        val baseColor = previousAccent
        // 远端封面第一次可能还没落盘：旧版只补试 2 次 × 450ms 就放弃，而 RemoteCoverStore
        // 下载失败还有 15 秒冷却 —— 2 次重试全落在冷却期里，此后这个封面**永远**取不到色，
        // 卡片一直停在回退蓝（用户 2026-10-29："取色又出问题了吗"）。
        // 改成限次轮询（约 20 秒窗口，跨过一次冷却真正再试）：位图一旦进缓存立刻取色。
        // delay 可取消：封面滑走 / 切 Tab 就停止轮询；NonCancellable 只包单次
        // 解码+取色，已经开始的这一次计算一定跑完（结果进缓存，下次直接命中）。
        var color: Color? = null
        var attempt = 0
        while (color == null && attempt < 8) {
            if (attempt > 0) delay(2_500L)
            val sampled = withContext(Dispatchers.IO + NonCancellable) {
                runCatching {
                    val bmp = CoverBitmapCache.load(context, coverKey)?.asAndroidBitmap()
                        ?: return@runCatching null
                    accentFromCover(bmp)
                }.getOrNull()
            }
            if (sampled != null) {
                color = sampled
                coverAccentCache.put(coverKey, sampled)
            }
            attempt++
        }
        extractedColor = color ?: baseColor
    }

    if (!animate) {
        SideEffect { previousAccent = extractedColor }
        return extractedColor
    }
    val animatedAccent by animateColorAsState(
        targetValue = extractedColor,
        animationSpec = tween(500),
        label = "coverAccentColor"
    )
    SideEffect {
        previousAccent = animatedAccent
    }
    return animatedAccent
}

private fun accentFromCover(bitmap: Bitmap): Color? {
    val sample = sampleCoverColor(bitmap) ?: return null
    val hsv = sample.hsv
    val color = if (sample.coloredRatio < .10f) {
        floatArrayOf(0f, 0f, sample.meanValue.coerceIn(.42f, .74f))
    } else {
        floatArrayOf(hsv[0], hsv[1].coerceIn(.26f, .68f), hsv[2].coerceIn(.55f, .88f))
    }
    return Color(android.graphics.Color.HSVToColor(color))
}

/**
 * 目标值「稳定」才采纳。
 *
 * 用户 2026-10-28：冷启动那一秒里卡片的目标色会连换好几次（默认槽位色 → 队列归位
 * 后的槽位色 → 真封面取色），直接喂给 animateColorAsState 就是一路追着变。
 * 这里让目标先稳定 [settleMs]，中途再变就把计时器重置 —— 最终只会发生一次过渡。
 */
@Composable
fun rememberSettledColor(target: Color, settleMs: Long = 320L): State<Color> {
    val settled = remember { mutableStateOf(target) }
    LaunchedEffect(target) {
        if (target == settled.value) return@LaunchedEffect
        delay(settleMs)
        settled.value = target
    }
    return settled
}

/** Decode and downsample once, then vote using the shared pure color sampler. */
private fun sampleCoverColor(bitmap: Bitmap): CoverColorSample? {
    val scaled = if (bitmap.width <= 64 && bitmap.height <= 64) bitmap
    else Bitmap.createScaledBitmap(bitmap, 64, 64, true)
    val pixels = IntArray(scaled.width * scaled.height)
    scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
    if (scaled !== bitmap) scaled.recycle()
    return sampleCoverPixels(pixels)
}
