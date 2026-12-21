package com.pocket.tune.ui.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import com.pocket.tune.ui.components.CoverBitmapCache
import androidx.compose.ui.platform.LocalContext
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.auth.MusicAccount
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.QQSceneCatalog
import com.pocket.tune.auth.QQSceneMode
import com.pocket.tune.auth.RemoteSong
import com.pocket.tune.player.PlayerUiState
import com.pocket.tune.ui.components.RemoteCoverStore
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class QQHeroCardType { NONE, FOR_YOU, DAILY_30, TOP_FAV, STAR_MIX, NEW_SONGS }
enum class QQDailySwitchDir { NONE, NEXT, PREV, FADE }

data class QQDiscVisualAsset(
    val frontDisc: Bitmap,
    val shadow: Bitmap,
    val bgTopColor: Int,
    val bgBottomColor: Int
)

data class QQCoverVisualAsset(
    val cover: Bitmap,
    val smallBlurred: Bitmap,
    val largeBlurred: Bitmap,
    val ambientColor: Color
) {
    /** 兼容旧调用方（等同于展开态双镜像模糊图）。 */
    val blurred: Bitmap get() = largeBlurred
}

/**
 * 封面位图 + 模糊背景 + 主色提取缓存（用于 V21「For You」左模糊右清晰与「Daily 30」3 卡扇形背景色）。
 */
object QQVisualAssetCache {
    // Only the bitmap effects run in this serial lane. Downloads and shared cover
    // decodes are outside it, so a slow URL cannot block a ready visible card.
    private val effects = Dispatchers.Default.limitedParallelism(1)
    private val blurTables = HashMap<Int, IntArray>()
    private val cache = ConcurrentHashMap<String, QQCoverVisualAsset>()
    private val rawBitmapCache = ConcurrentHashMap<String, Bitmap>()
    private val discAssetCache = ConcurrentHashMap<String, QQDiscVisualAsset>()

    const val DISC_BACK_URL = "https://y.qq.com/music/common/upload/t_cm3_photo_publish/12930072.png"
    const val DISC_CENTER_URL = "https://y.qq.com/music/common/upload/t_cm3_photo_publish/12930574.png"

    fun get(url: String?): QQCoverVisualAsset? = url?.let { cache[it] }
    fun getRawBitmap(url: String?): Bitmap? = url?.let { rawBitmapCache[it] }
    fun getDiscAsset(url: String?): QQDiscVisualAsset? = url?.let { discAssetCache[it] }

    suspend fun loadRawBitmap(context: Context, url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        rawBitmapCache[url]?.takeIf { !it.isRecycled }?.let { return it }
        return withContext(Dispatchers.IO) {
            rawBitmapCache[url]?.takeIf { !it.isRecycled }?.let { return@withContext it }
            val localPath = RemoteCoverStore.cached(context, url)
                ?: RemoteCoverStore.fetch(context, url)
                ?: return@withContext null
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            val bmp = runCatching { BitmapFactory.decodeFile(localPath, opts) }.getOrNull()
                ?: return@withContext null
            rawBitmapCache[url] = bmp
            bmp
        }
    }

    /**
     * 复刻 QQ 音乐 V21 `RecommendForYouV21DiscView.w()` + `c.e()`：
     * 生成带圆切与柔白高光的圆形唱片封面、低明度柔和彩色底影、以及 HSV(H,0.41,0.72)→(H,0.47,0.60) 卡片背景渐变色。
     */
    suspend fun loadDiscAsset(context: Context, url: String?): QQDiscVisualAsset? {
        if (url.isNullOrBlank()) return null
        discAssetCache[url]?.takeIf { !it.frontDisc.isRecycled && !it.shadow.isRecycled }?.let { return it }
        val base = load(context, url) ?: return null
        return withContext(effects) {
            discAssetCache[url]?.takeIf { !it.frontDisc.isRecycled && !it.shadow.isRecycled }?.let { return@withContext it }
            val src = base.cover
            // 计算主色（对应 c.a + c.e）
            val dominant = computeAverageRgb(src)
            val hsv = floatArrayOf(0f, 0.41f, 0.72f)
            AndroidColor.colorToHSV(dominant, hsv)
            hsv[1] = 0.41f
            hsv[2] = 0.72f
            val bgTop = AndroidColor.HSVToColor(hsv)
            hsv[1] = 0.47f
            hsv[2] = 0.60f
            val bgBottom = AndroidColor.HSVToColor(hsv)
            val midColor = androidx.core.graphics.ColorUtils.blendARGB(bgTop, bgBottom, 0.5f)

            val side = 320
            val frontDisc = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(frontDisc)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
            val clipPath = android.graphics.Path().apply { addCircle(0.5f, 0.5f, 0.5f, android.graphics.Path.Direction.CW) }
            val unitRect = android.graphics.RectF(0f, 0f, 1f, 1f)
            c.scale(side.toFloat(), side.toFloat())
            c.clipPath(clipPath)
            c.drawBitmap(src, null, unitRect, p)
            p.color = 0x0DFFFFFF // 约 5% 轻白釉层（234881023 ≈ 0x0DFFFFFF）
            c.drawRect(unitRect, p)
            p.color = AndroidColor.WHITE
            p.shader = android.graphics.RadialGradient(
                0.3f, 0.22f, 1.048f,
                intArrayOf(0x1FFFFFFF, 0x00FFFFFF),
                floatArrayOf(0f, 0.58f),
                android.graphics.Shader.TileMode.CLAMP
            )
            c.drawRect(unitRect, p)
            p.shader = null

            val hsl = FloatArray(3)
            androidx.core.graphics.ColorUtils.colorToHSL(midColor, hsl)
            hsl[1] = (hsl[1] * 1.05f).coerceAtMost(1f)
            hsl[2] = hsl[2] * 0.5f
            val shadowColor = androidx.core.graphics.ColorUtils.HSLToColor(hsl)
            val shadowBase = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
            val sc = android.graphics.Canvas(shadowBase)
            p.color = AndroidColor.WHITE
            p.shader = android.graphics.RadialGradient(
                64f, 64f, 46f,
                intArrayOf(shadowColor, shadowColor, androidx.core.graphics.ColorUtils.setAlphaComponent(shadowColor, 0)),
                floatArrayOf(0f, 0.35f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )
            sc.drawRect(0f, 0f, 128f, 128f, p)
            p.shader = null
            val shadowBlur = fastStackBlurWithAlpha(shadowBase, 8)
            if (shadowBlur !== shadowBase && !shadowBase.isRecycled) shadowBase.recycle()

            val discAsset = QQDiscVisualAsset(
                frontDisc = frontDisc,
                shadow = shadowBlur,
                bgTopColor = bgTop,
                bgBottomColor = bgBottom
            )
            if (discAssetCache.size > 16) {
                discAssetCache.keys.firstOrNull()?.let(discAssetCache::remove)
            }
            discAssetCache[url] = discAsset
            discAsset
        }
    }

    private fun computeAverageRgb(bitmap: Bitmap): Int {
        val sample = Bitmap.createScaledBitmap(bitmap, 20, 20, true)
        val pixels = IntArray(400)
        sample.getPixels(pixels, 0, 20, 0, 0, 20, 20)
        if (sample !== bitmap && !sample.isRecycled) sample.recycle()
        var rSum = 0L; var gSum = 0L; var bSum = 0L; var wSum = 0L
        for (px in pixels) {
            val a = AndroidColor.alpha(px).toLong()
            rSum += AndroidColor.red(px) * a
            gSum += AndroidColor.green(px) * a
            bSum += AndroidColor.blue(px) * a
            wSum += a
        }
        return if (wSum > 0L) AndroidColor.rgb((rSum / wSum).toInt(), (gSum / wSum).toInt(), (bSum / wSum).toInt())
        else 0xFF2571CA.toInt()
    }

    private fun fastStackBlurWithAlpha(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val r = radius.coerceIn(1, 16)
        val div = r * 2 + 1
        // 轻量两遍盒式模糊（含 Alpha 通道），128×128 耗时 <1ms
        repeat(2) {
            val srcArr = if (it == 0) pix else out
            val tmp = IntArray(w * h)
            for (y in 0 until h) {
                var aS = 0; var rS = 0; var gS = 0; var bS = 0
                val row = y * w
                for (dx in -r..r) {
                    val p = srcArr[row + dx.coerceIn(0, w - 1)]
                    aS += (p ushr 24) and 0xff; rS += (p ushr 16) and 0xff; gS += (p ushr 8) and 0xff; bS += p and 0xff
                }
                for (x in 0 until w) {
                    tmp[row + x] = ((aS / div) shl 24) or ((rS / div) shl 16) or ((gS / div) shl 8) or (bS / div)
                    val pOut = srcArr[row + (x - r).coerceIn(0, w - 1)]
                    val pIn = srcArr[row + (x + r + 1).coerceIn(0, w - 1)]
                    aS += ((pIn ushr 24) and 0xff) - ((pOut ushr 24) and 0xff)
                    rS += ((pIn ushr 16) and 0xff) - ((pOut ushr 16) and 0xff)
                    gS += ((pIn ushr 8) and 0xff) - ((pOut ushr 8) and 0xff)
                    bS += (pIn and 0xff) - (pOut and 0xff)
                }
            }
            for (x in 0 until w) {
                var aS = 0; var rS = 0; var gS = 0; var bS = 0
                for (dy in -r..r) {
                    val p = tmp[dy.coerceIn(0, h - 1) * w + x]
                    aS += (p ushr 24) and 0xff; rS += (p ushr 16) and 0xff; gS += (p ushr 8) and 0xff; bS += p and 0xff
                }
                for (y in 0 until h) {
                    out[y * w + x] = ((aS / div) shl 24) or ((rS / div) shl 16) or ((gS / div) shl 8) or (bS / div)
                    val pOut = tmp[(y - r).coerceIn(0, h - 1) * w + x]
                    val pIn = tmp[(y + r + 1).coerceIn(0, h - 1) * w + x]
                    aS += ((pIn ushr 24) and 0xff) - ((pOut ushr 24) and 0xff)
                    rS += ((pIn ushr 16) and 0xff) - ((pOut ushr 16) and 0xff)
                    gS += ((pIn ushr 8) and 0xff) - ((pOut ushr 8) and 0xff)
                    bS += (pIn and 0xff) - (pOut and 0xff)
                }
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(out, 0, w, 0, 0, w, h)
        }
    }

    suspend fun load(context: Context, url: String?): QQCoverVisualAsset? {
        if (url.isNullOrBlank()) return null
        cache[url]?.let { return it }
        // The hero, first playback background and capsule all reference the same file.
        // Reuse the guarded player decode. Never recycle its shared source here.
        val raw = CoverBitmapCache.load(context, url)?.asAndroidBitmap() ?: return null
        return withContext(effects) {
            cache[url]?.let { return@withContext it }
            val square = centerSquare(raw, 480)
            val ambientInt = extractAmbientColor(square)
            val smallBlurred = buildMirroredBlurredBackdrop(square, ambientInt, tiles = 1)
            val largeBlurred = buildMirroredBlurredBackdrop(square, ambientInt, tiles = 2)
            val asset = QQCoverVisualAsset(
                cover = square,
                smallBlurred = smallBlurred,
                largeBlurred = largeBlurred,
                ambientColor = Color(ambientInt)
            )
            if (cache.size > 40) {
                val firstKey = cache.keys.firstOrNull()
                if (firstKey != null) cache.remove(firstKey)
            }
            cache[url] = asset
            asset
        }
    }

    private fun centerSquare(src: Bitmap, maxSide: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= 0 || h <= 0) return src
        val side = min(w, h)
        val x = (w - side) / 2
        val y = (h - side) / 2
        val cropped = if (w != h) Bitmap.createBitmap(src, x, y, side, side) else src
        val target = min(side, maxSide)
        return if (side > target) {
            val scaled = Bitmap.createScaledBitmap(cropped, target, target, true)
            if (cropped !== src && !cropped.isRecycled) cropped.recycle()
            scaled
        } else {
            cropped
        }
    }

    private fun extractAmbientColor(bitmap: Bitmap): Int {
        val sample = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
        val pixels = IntArray(24 * 24)
        sample.getPixels(pixels, 0, 24, 0, 0, 24, 24)
        if (sample !== bitmap && !sample.isRecycled) sample.recycle()

        var rSum = 0.0
        var gSum = 0.0
        var bSum = 0.0
        var wSum = 0.0
        val hsv = FloatArray(3)
        for (px in pixels) {
            val r = AndroidColor.red(px)
            val g = AndroidColor.green(px)
            val b = AndroidColor.blue(px)
            AndroidColor.RGBToHSV(r, g, b, hsv)
            // 优先采纳有色彩饱和度且不过曝/不过暗的像素，避免纯白/纯黑边带偏色调
            val weight = 0.25 + hsv[1] * 1.4 + (1.0 - abs(hsv[2] - 0.55) * 1.1).coerceAtLeast(0.1)
            rSum += r * weight
            gSum += g * weight
            bSum += b * weight
            wSum += weight
        }
        val avgR = (rSum / wSum).roundToInt().coerceIn(0, 255)
        val avgG = (gSum / wSum).roundToInt().coerceIn(0, 255)
        val avgB = (bSum / wSum).roundToInt().coerceIn(0, 255)
        AndroidColor.RGBToHSV(avgR, avgG, avgB, hsv)
        // 控制明度在 0.22..0.44 之间、饱和度柔和收敛，确保白色主标题/引言/模式按钮始终清晰高对比
        hsv[1] = hsv[1].coerceIn(0.14f, 0.52f)
        hsv[2] = hsv[2].coerceIn(0.24f, 0.42f)
        return AndroidColor.HSVToColor(hsv)
    }

    /**
     * 复刻 QQ 音乐 V21 `GuessVisualView.v()` / `DailyVisualView.n0()` 镜像模糊底图算法：
     * - tiles=1（65×86，收起态）：封面绘制在 [0..65, 21..86]，顶边 0..21 用封面垂直翻转无缝衔接，高斯模糊；
     * - tiles=2（130×86，展开态）：左右拼接镜像双瓦片，每片同样顶边垂直翻转，两遍模糊，使展开后左半模糊区与右半清晰封面色温、光影完全无缝衔接。
     */
    private fun buildMirroredBlurredBackdrop(src: Bitmap, ambientInt: Int, tiles: Int): Bitmap {
        val tileW = 65
        val canvasW = tileW * tiles
        val canvasH = 86
        val topOffset = 21f
        val composite = Bitmap.createBitmap(canvasW, canvasH, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(composite)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
        for (i in 0 until tiles) {
            val left = i * tileW.toFloat()
            val tileRect = android.graphics.RectF(left, topOffset, left + tileW, canvasH.toFloat())
            canvas.save()
            if (i % 2 == 1) {
                canvas.scale(-1f, 1f, tileRect.centerX(), 0f)
            }
            // 顶部 0..21 垂直镜像翻转，与原图顶边零接缝
            canvas.save()
            canvas.scale(1f, -1f, 0f, topOffset)
            canvas.drawBitmap(src, null, tileRect, paint)
            canvas.restore()
            // 下方 21..86 原图
            canvas.drawBitmap(src, null, tileRect, paint)
            canvas.restore()
        }
        val pass1 = fastStackBlur(composite, if (tiles == 2) 14 else 11)
        if (pass1 !== composite && !composite.isRecycled) composite.recycle()
        val blurred = if (tiles == 2) {
            val pass2 = fastStackBlur(pass1, 10)
            if (pass2 !== pass1 && !pass1.isRecycled) pass1.recycle()
            pass2
        } else {
            pass1
        }
        // 轻混一层封面低明度主色，保证白色标题与推荐语高对比易读且保持同色系通透光影
        val w = blurred.width
        val h = blurred.height
        val pixels = IntArray(w * h)
        blurred.getPixels(pixels, 0, w, 0, 0, w, h)
        val ar = AndroidColor.red(ambientInt)
        val ag = AndroidColor.green(ambientInt)
        val ab = AndroidColor.blue(ambientInt)
        val tintWeight = 0.24f
        val keepWeight = 1f - tintWeight
        for (i in pixels.indices) {
            val px = pixels[i]
            val r = (AndroidColor.red(px) * keepWeight + ar * tintWeight).roundToInt().coerceIn(0, 255)
            val g = (AndroidColor.green(px) * keepWeight + ag * tintWeight).roundToInt().coerceIn(0, 255)
            val b = (AndroidColor.blue(px) * keepWeight + ab * tintWeight).roundToInt().coerceIn(0, 255)
            pixels[i] = AndroidColor.rgb(r, g, b)
        }
        blurred.setPixels(pixels, 0, w, 0, 0, w, h)
        return blurred
    }

    /** 轻量可移植 StackBlur（无需 RenderScript/API 31 限制，96x96 图耗时 <2ms）。 */
    private fun fastStackBlur(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val r = radius.coerceIn(1, 25)
        val wm = w - 1
        val hm = h - 1
        val wh = w * h
        val div = r + r + 1
        val rArr = IntArray(wh)
        val gArr = IntArray(wh)
        val bArr = IntArray(wh)
        val vmin = IntArray(max(w, h))
        var divsum = (div + 1) shr 1
        divsum *= divsum
        // All calls are confined to effects; the three fixed radii share their
        // division tables instead of allocating and filling ~480 KiB per cover.
        val dv = blurTables.getOrPut(divsum) { IntArray(256 * divsum) { it / divsum } }

        var yw = 0
        var yi = 0
        val stack = Array(div) { IntArray(3) }
        val r1 = r + 1

        for (y in 0 until h) {
            var rinsum = 0; var ginsum = 0; var binsum = 0
            var routsum = 0; var goutsum = 0; var boutsum = 0
            var rsum = 0; var gsum = 0; var bsum = 0
            for (i in -r..r) {
                val p = pix[yi + min(wm, max(i, 0))]
                val sir = stack[i + r]
                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = p and 0x0000ff
                val rbs = r1 - abs(i)
                rsum += sir[0] * rbs; gsum += sir[1] * rbs; bsum += sir[2] * rbs
                if (i > 0) {
                    rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                } else {
                    routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                }
            }
            var stackpointer = r
            for (x in 0 until w) {
                rArr[yi] = dv[rsum]; gArr[yi] = dv[gsum]; bArr[yi] = dv[bsum]
                rsum -= routsum; gsum -= goutsum; bsum -= boutsum
                val stackstart = stackpointer - r + div
                val sir = stack[stackstart % div]
                routsum -= sir[0]; goutsum -= sir[1]; boutsum -= sir[2]
                if (y == 0) vmin[x] = min(x + r + 1, wm)
                val p = pix[yw + vmin[x]]
                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = p and 0x0000ff
                rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                rsum += rinsum; gsum += ginsum; bsum += binsum
                stackpointer = (stackpointer + 1) % div
                val sir2 = stack[stackpointer % div]
                routsum += sir2[0]; goutsum += sir2[1]; boutsum += sir2[2]
                rinsum -= sir2[0]; ginsum -= sir2[1]; binsum -= sir2[2]
                yi++
            }
            yw += w
        }

        for (x in 0 until w) {
            var rinsum = 0; var ginsum = 0; var binsum = 0
            var routsum = 0; var goutsum = 0; var boutsum = 0
            var rsum = 0; var gsum = 0; var bsum = 0
            var yp = -r * w
            for (i in -r..r) {
                yi = max(0, yp) + x
                val sir = stack[i + r]
                sir[0] = rArr[yi]; sir[1] = gArr[yi]; sir[2] = bArr[yi]
                val rbs = r1 - abs(i)
                rsum += rArr[yi] * rbs; gsum += gArr[yi] * rbs; bsum += bArr[yi] * rbs
                if (i > 0) {
                    rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                } else {
                    routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                }
                if (i < hm) yp += w
            }
            yi = x
            var stackpointer = r
            for (y in 0 until h) {
                pix[yi] = (0xff shl 24) or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]
                rsum -= routsum; gsum -= goutsum; bsum -= boutsum
                val stackstart = stackpointer - r + div
                val sir = stack[stackstart % div]
                routsum -= sir[0]; goutsum -= sir[1]; boutsum -= sir[2]
                if (x == 0) vmin[y] = min(y + r1, hm) * w
                val p = x + vmin[y]
                sir[0] = rArr[p]; sir[1] = gArr[p]; sir[2] = bArr[p]
                rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                rsum += rinsum; gsum += ginsum; bsum += binsum
                stackpointer = (stackpointer + 1) % div
                val sir2 = stack[stackpointer]
                routsum += sir2[0]; goutsum += sir2[1]; boutsum += sir2[2]
                rinsum -= sir2[0]; ginsum -= sir2[1]; binsum -= sir2[2]
                yi += w
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pix, 0, w, 0, 0, w, h)
        }
    }
}

/**
 * QQ 音乐首页第一模块（For You 猜你喜欢 + Daily 30 每日30首 + 右侧peek卡）状态控制器。
 */
@Stable
class QQForYouState(
    private val app: PocketTuneApp,
    private val scope: CoroutineScope = app.appScope,
    initialAccount: MusicAccount
) {
    private val prefs = app.getSharedPreferences("pocket_tune_state", Context.MODE_PRIVATE)
    private val cachePrefs = app.getSharedPreferences("pocket_tune_qq_cache", Context.MODE_PRIVATE)
    private val workScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var initialWarmStarted = false
    var initialFetchSettled by mutableStateOf(false)
        private set

    var qqAccount by mutableStateOf(initialAccount)
        private set

    var allModes by mutableStateOf(QQSceneCatalog.allModes)
        private set

    var selectedMode by mutableStateOf(
        QQSceneCatalog.findById(prefs.getString(KEY_SCENE_ID, QQSceneCatalog.DEFAULT.id))
    )
        private set

    var quickModeIds by mutableStateOf(readSavedQuickIds())
        private set

    val quickModes: List<QQSceneMode>
        get() = quickModeIds.map { id -> allModes.firstOrNull { it.id == id } ?: QQSceneCatalog.findById(id) }.take(3)

    var forYouSongs by mutableStateOf<List<RemoteSong>>(emptyList())
        private set
    var forYouIndex by mutableIntStateOf(0)
        private set
    var forYouLoading by mutableStateOf(false)
        private set

    var daily30Songs by mutableStateOf<List<RemoteSong>>(emptyList())
        private set
    var daily30Index by mutableIntStateOf(0)
        private set
    var daily30Loading by mutableStateOf(false)
        private set

    /** 卡片 3/4/5：百万收藏（TOP Fav）/ 歌手漫游（Star MiX）/ 新歌推荐（New Songs），均不展开 */
    var topFavSongs by mutableStateOf<List<RemoteSong>>(emptyList())
        private set
    var topFavIndex by mutableIntStateOf(0)
        private set
    var topFavVideoUrl by mutableStateOf<String?>(null)
        private set
    var topFavCoverUrl by mutableStateOf<String?>(null)
        private set

    var starMixSongs by mutableStateOf<List<RemoteSong>>(emptyList())
        private set
    var starMixIndex by mutableIntStateOf(0)
        private set
    var starMixPortraitUrl by mutableStateOf<String?>(null)
        private set

    var newSongs by mutableStateOf<List<RemoteSong>>(emptyList())
        private set
    var newSongsIndex by mutableIntStateOf(0)
        private set
    var newSongsCoverUrl by mutableStateOf<String?>(null)
        private set

    /** 当前正在展开的卡片（仅支持 FOR_YOU / DAILY_30；完全独立于播放/暂停状态，由点击卡片主动切换） */
    var expandedCard by mutableStateOf(QQHeroCardType.NONE)
        private set

    /** 当前承载播放器队列的卡片（支持全部 5 张卡片的播放/暂停形变同步） */
    var activeCard by mutableStateOf(QQHeroCardType.NONE)
        private set

    /** Daily 30 切歌方向与递增序号，用于驱动 3 封面丝滑洗牌动画 */
    var dailySwitchDir by mutableStateOf(QQDailySwitchDir.NONE)
        private set
    var dailySwitchSeq by mutableIntStateOf(0)
        private set
    /** 本次切歌跨越的封面位数（1 = 上/下一首；2 = 点第三张封面直接跳到下下首） */
    var dailySwitchSteps by mutableIntStateOf(1)
        private set

    /** 单曲简介/乐评文案缓存（songId -> text） */
    val songBlurbs = mutableStateMapOf<String, String>()

    /** 已准备好的视觉资源缓存（coverUrl -> asset） */
    val visualAssets = mutableStateMapOf<String, QQCoverVisualAsset>()

    /** 新歌推荐 3D 唱片视觉缓存（coverUrl -> discAsset）以及官方 CD 背面/中心环纹理 */
    val discAssets = mutableStateMapOf<String, QQDiscVisualAsset>()
    var discBackBitmap by mutableStateOf<Bitmap?>(QQVisualAssetCache.getRawBitmap(QQVisualAssetCache.DISC_BACK_URL))
        private set
    var discCenterBitmap by mutableStateOf<Bitmap?>(QQVisualAssetCache.getRawBitmap(QQVisualAssetCache.DISC_CENTER_URL))
        private set

    private var forYouLoadJob: Job? = null
    private var dailyLoadJob: Job? = null
    private var forYouRefilling = false
    private var pendingDailyTargetSongId: Long? = null
    private var pendingDailyDeadlineMs: Long = 0L
    private val blurbJobs = ConcurrentHashMap<String, Job>()

    val currentForYouSong: RemoteSong?
        get() = forYouSongs.getOrNull(forYouIndex.coerceIn(0, (forYouSongs.size - 1).coerceAtLeast(0)))

    val currentDaily30Song: RemoteSong?
        get() = daily30Songs.getOrNull(daily30Index.coerceIn(0, (daily30Songs.size - 1).coerceAtLeast(0)))

    val currentTopFavSong: RemoteSong?
        get() = topFavSongs.getOrNull(topFavIndex.coerceIn(0, (topFavSongs.size - 1).coerceAtLeast(0)))

    val currentStarMixSong: RemoteSong?
        get() = starMixSongs.getOrNull(starMixIndex.coerceIn(0, (starMixSongs.size - 1).coerceAtLeast(0)))

    val currentNewSong: RemoteSong?
        get() = newSongs.getOrNull(newSongsIndex.coerceIn(0, (newSongs.size - 1).coerceAtLeast(0)))

    /** 歌手漫游封面地址：直接跟随当前播放/展示歌曲的音乐专辑封面，缺省时再回退 Shelf 封面。 */
    val resolvedStarMixPortraitUrl: String?
        get() = currentStarMixSong?.coverUrl?.takeIf { it.isNotBlank() }
            ?: starMixSongs.firstNotNullOfOrNull { it.coverUrl?.takeIf { c -> c.isNotBlank() } }
            ?: starMixPortraitUrl?.takeIf { it.isNotBlank() }

    /** 新歌推荐 3D 唱片当前正面封面 URL */
    val resolvedNewSongsDiscUrl: String?
        get() = currentNewSong?.coverUrl?.takeIf { it.isNotBlank() } ?: newSongsCoverUrl

    init {
        hydrateFromDiskSnapshot()
    }

    fun isLaunchHeroReady(): Boolean {
        if (forYouSongs.isEmpty() || daily30Songs.isEmpty()) {
            return initialFetchSettled
        }
        val forYouReady = currentForYouSong?.coverUrl.let { url ->
            url.isNullOrBlank() || visualAssets.containsKey(url) || QQVisualAssetCache.get(url) != null
        }
        val daily30Ready = daily30StackSongs().take(3).all { s ->
            val url = s.coverUrl
            url.isNullOrBlank() || visualAssets.containsKey(url) || QQVisualAssetCache.get(url) != null
        }
        return forYouReady && daily30Ready
    }

    fun ensureInitialWarmLoaded() {
        val alreadyRunningOrDone = initialWarmStarted &&
            (forYouSongs.isNotEmpty() || forYouLoading) &&
            (daily30Songs.isNotEmpty() || daily30Loading)
        if (alreadyRunningOrDone) {
            forYouSongs.take(3).forEach { s -> s.coverUrl?.let { preloadVisual(it) } }
            daily30StackSongs().take(3).forEach { s -> s.coverUrl?.let { preloadVisual(it) } }
            return
        }
        initialWarmStarted = true
        forYouSongs.take(3).forEach { s -> s.coverUrl?.let { preloadVisual(it) } }
        daily30StackSongs().take(5).forEach { s -> s.coverUrl?.let { preloadVisual(it) } }
        resolvedNewSongsDiscUrl?.let { preloadDiscAsset(it) }
        refreshAll()
    }

    private fun snapshotCacheKey(account: MusicAccount): String =
        "qq_hero_v1_${account.key.platform.name}_${account.key.userId}"

    private fun hydrateFromDiskSnapshot() {
        val raw = cachePrefs.getString(snapshotCacheKey(qqAccount), null).orEmpty()
        if (raw.isBlank()) return
        runCatching {
            val root = JSONObject(raw)
            val cachedModeId = root.optString("modeId", "")
            val cachedForYou = if (cachedModeId == selectedMode.id) {
                decodeSongs(root.optJSONArray("forYou"), qqAccount)
            } else emptyList()
            val cachedDaily30 = decodeSongs(root.optJSONArray("daily30"), qqAccount)
            val cachedTopFav = decodeSongs(root.optJSONArray("topFav"), qqAccount)
            val cachedStarMix = decodeSongs(root.optJSONArray("starMix"), qqAccount)
            val cachedNewSongs = decodeSongs(root.optJSONArray("newSongs"), qqAccount)

            if (forYouSongs.isEmpty() && cachedForYou.isNotEmpty()) {
                forYouSongs = cachedForYou
                forYouIndex = 0
            }
            if (daily30Songs.isEmpty() && cachedDaily30.isNotEmpty()) {
                daily30Songs = cachedDaily30
                daily30Index = 0
            }
            if (topFavSongs.isEmpty() && cachedTopFav.isNotEmpty()) {
                topFavSongs = cachedTopFav
                topFavIndex = 0
            }
            if (starMixSongs.isEmpty() && cachedStarMix.isNotEmpty()) {
                starMixSongs = cachedStarMix
                starMixIndex = 0
            }
            if (newSongs.isEmpty() && cachedNewSongs.isNotEmpty()) {
                newSongs = cachedNewSongs
                newSongsIndex = 0
            }
            root.optString("topFavVideoUrl", "").takeIf { it.isNotBlank() }?.let { topFavVideoUrl = it }
            root.optString("topFavCoverUrl", "").takeIf { it.isNotBlank() }?.let { topFavCoverUrl = it }
            root.optString("starMixPortraitUrl", "").takeIf { it.isNotBlank() }?.let { starMixPortraitUrl = it }
            root.optString("newSongsCoverUrl", "").takeIf { it.isNotBlank() }?.let { newSongsCoverUrl = it }
        }
    }

    private fun saveDiskSnapshotAsync() {
        val account = qqAccount
        val modeId = selectedMode.id
        val fSongs = forYouSongs.take(25)
        val dSongs = daily30Songs.take(30)
        val tSongs = topFavSongs.take(50)
        val sSongs = starMixSongs.take(40)
        val nSongs = newSongs.take(40)
        val tVid = topFavVideoUrl
        val tCov = topFavCoverUrl
        val sCov = starMixPortraitUrl
        val nCov = newSongsCoverUrl
        workScope.launch(Dispatchers.IO) {
            runCatching {
                val root = JSONObject()
                    .put("modeId", modeId)
                    .put("forYou", encodeSongs(fSongs))
                    .put("daily30", encodeSongs(dSongs))
                    .put("topFav", encodeSongs(tSongs))
                    .put("starMix", encodeSongs(sSongs))
                    .put("newSongs", encodeSongs(nSongs))
                    .put("topFavVideoUrl", tVid.orEmpty())
                    .put("topFavCoverUrl", tCov.orEmpty())
                    .put("starMixPortraitUrl", sCov.orEmpty())
                    .put("newSongsCoverUrl", nCov.orEmpty())
                cachePrefs.edit().putString(snapshotCacheKey(account), root.toString()).apply()
            }
        }
    }

    private fun encodeSongs(songs: List<RemoteSong>): JSONArray {
        val arr = JSONArray()
        for (song in songs) {
            val obj = JSONObject()
                .put("songId", song.songId)
                .put("title", song.title)
                .put("artist", song.artist)
                .put("album", song.album)
                .put("durationMs", song.durationMs)
                .put("coverUrl", song.coverUrl.orEmpty())
                .put("hash", song.hash)
                .put("albumAudioId", song.albumAudioId)
            if (song.extra.isNotEmpty()) {
                val ext = JSONObject()
                song.extra.forEach { (k, v) -> ext.put(k, v) }
                obj.put("extra", ext)
            }
            arr.put(obj)
        }
        return arr
    }

    private fun decodeSongs(arr: JSONArray?, account: MusicAccount): List<RemoteSong> {
        if (arr == null || arr.length() == 0) return emptyList()
        val list = ArrayList<RemoteSong>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val songId = obj.optString("songId", "").ifBlank { continue }
            val extObj = obj.optJSONObject("extra")
            val extra = if (extObj != null && extObj.length() > 0) {
                buildMap {
                    val keys = extObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k, extObj.optString(k, ""))
                    }
                }
            } else emptyMap()
            list.add(
                RemoteSong(
                    platform = MusicPlatform.QQ_MUSIC,
                    songId = songId,
                    title = obj.optString("title", ""),
                    artist = obj.optString("artist", ""),
                    album = obj.optString("album", ""),
                    durationMs = obj.optLong("durationMs", 0L),
                    coverUrl = obj.optString("coverUrl", "").ifBlank { null },
                    hash = obj.optString("hash", ""),
                    albumAudioId = obj.optLong("albumAudioId", 0L),
                    extra = extra,
                    accountKey = account.key
                )
            )
        }
        return list
    }

    fun toggleExpandCard(card: QQHeroCardType) {
        if (card != QQHeroCardType.FOR_YOU && card != QQHeroCardType.DAILY_30) return
        expandedCard = if (expandedCard == card) QQHeroCardType.NONE else card
    }

    /** For You 暂停时的副标题：默认显示「猜你喜欢-沉浸刷歌」，其它模式显示「<模式名>模式」 */
    val forYouCollapsedSubtitle: String
        get() = if (selectedMode.id == QQSceneCatalog.DEFAULT.id) {
            "猜你喜欢-沉浸刷歌"
        } else {
            "${selectedMode.name}模式"
        }

    fun forYouBlurbText(): String {
        val song = currentForYouSong
        val text = song?.let { songBlurbs[it.songId] }?.takeIf { it.isNotBlank() }
        return text ?: FOR_YOU_BLURB_FALLBACK
    }

    fun daily30BlurbText(): String {
        val song = currentDaily30Song
        val text = song?.let { songBlurbs[it.songId] }?.takeIf { it.isNotBlank() }
        return text ?: DAILY_30_BLURB_FALLBACK
    }

    fun daily30StackSongs(): List<RemoteSong> {
        val list = daily30Songs
        if (list.isEmpty()) return emptyList()
        val n = list.size
        val idx = ((daily30Index % n) + n) % n
        return listOf(
            list[idx],
            list[(idx + 1) % n],
            list[(idx + 2) % n],
            list[(idx + 3) % n],
            list[(idx - 1 + n) % n],
            list[(idx - 2 + n) % n]
        )
    }

    fun updateAccount(account: MusicAccount) {
        if (account == qqAccount) return
        qqAccount = account
        initialFetchSettled = false
        hydrateFromDiskSnapshot()
        refreshAll()
    }

    fun refreshAll() {
        initialWarmStarted = true
        loadSceneConfigs()
        loadForYouSongs(selectedMode, autoPlay = false)
        loadDaily30Songs(autoPlay = false)
        loadPeekCards(alsoLoadDaily30 = false)
    }

    private fun loadSceneConfigs() {
        workScope.launch {
            val fetched = app.cloudSyncRepository.qqMusicService.fetchRadioSceneConfigs(qqAccount).getOrNull()
            if (!fetched.isNullOrEmpty()) {
                allModes = fetched
                selectedMode = fetched.firstOrNull { it.id == selectedMode.id } ?: selectedMode
            }
        }
    }

    fun ensurePeekCardsLoaded() {
        loadPeekCards(alsoLoadDaily30 = daily30Songs.isEmpty())
    }

    private fun loadPeekCards(
        autoPlayCard: QQHeroCardType? = null,
        cloudHome: CloudHomeState? = null,
        alsoLoadDaily30: Boolean = false
    ) {
        workScope.launch {
            // 预加载新歌推荐 3D 唱片官方 CDN 背面与中心环贴图
            launch {
                if (discBackBitmap == null) {
                    discBackBitmap = QQVisualAssetCache.loadRawBitmap(app, QQVisualAssetCache.DISC_BACK_URL)
                }
            }
            launch {
                if (discCenterBitmap == null) {
                    discCenterBitmap = QQVisualAssetCache.loadRawBitmap(app, QQVisualAssetCache.DISC_CENTER_URL)
                }
            }
            val service = app.cloudSyncRepository.qqMusicService
            val shelfBundle = service.fetchV21ShelfCards(qqAccount).getOrNull()
            if (shelfBundle != null) {
                shelfBundle.topFav?.let {
                    if (!it.videoUrl.isNullOrBlank()) topFavVideoUrl = it.videoUrl
                    if (!it.coverUrl.isNullOrBlank()) topFavCoverUrl = it.coverUrl
                }
                shelfBundle.starMix?.let {
                    if (!it.coverUrl.isNullOrBlank()) starMixPortraitUrl = it.coverUrl
                }
                shelfBundle.newSongs?.let {
                    if (!it.coverUrl.isNullOrBlank()) newSongsCoverUrl = it.coverUrl
                }
            }
            if (alsoLoadDaily30) {
                loadDaily30Songs(autoPlay = false, cloudHome = null, shelfMeta = shelfBundle?.daily30)
            }
            coroutineScope {
                val favDeferred = async {
                    service.fetchTopFavSongs(qqAccount, shelfBundle?.topFav).getOrNull().orEmpty()
                        .map { it.copy(accountKey = qqAccount.key) }
                }
                val starDeferred = async {
                    service.fetchStarMixSongs(qqAccount, shelfBundle?.starMix).getOrNull().orEmpty()
                        .map { it.copy(accountKey = qqAccount.key) }
                }
                val newDeferred = async {
                    service.fetchNewSongsCardSongs(qqAccount, shelfBundle?.newSongs).getOrNull().orEmpty()
                        .map { it.copy(accountKey = qqAccount.key) }
                }
                val favs = favDeferred.await()
                val stars = starDeferred.await()
                val news = newDeferred.await()
                if (favs.isNotEmpty()) {
                    topFavSongs = favs
                    topFavIndex = 0
                    favs.firstOrNull()?.coverUrl?.let { preloadVisual(it) }
                }
                if (stars.isNotEmpty()) {
                    starMixSongs = stars
                    starMixIndex = 0
                    stars.firstOrNull()?.coverUrl?.let { preloadVisual(it) }
                }
                if (news.isNotEmpty()) {
                    newSongs = news
                    newSongsIndex = 0
                    (news.firstOrNull()?.coverUrl ?: newSongsCoverUrl)?.let { preloadDiscAsset(it) }
                } else {
                    newSongsCoverUrl?.let { preloadDiscAsset(it) }
                }
                if (favs.isNotEmpty() || stars.isNotEmpty() || news.isNotEmpty()) {
                    saveDiskSnapshotAsync()
                }
                if (autoPlayCard != null && cloudHome != null) {
                    val (targetSongs, queueTitle) = when (autoPlayCard) {
                        QQHeroCardType.TOP_FAV -> topFavSongs to TOP_FAV_QUEUE_TITLE
                        QQHeroCardType.STAR_MIX -> starMixSongs to STAR_MIX_QUEUE_TITLE
                        QQHeroCardType.NEW_SONGS -> newSongs to NEW_SONGS_QUEUE_TITLE
                        else -> emptyList<RemoteSong>() to ""
                    }
                    if (targetSongs.isNotEmpty()) {
                        activeCard = autoPlayCard
                        cloudHome.play(
                            targetSongs,
                            startIndex = 0,
                            keepRadio = false,
                            title = queueTitle,
                            origin = PlayingSourceOrigin.QQHeroCard(autoPlayCard)
                        )
                    } else {
                        com.pocket.tune.ui.components.PocketToast.makeText(
                            app,
                            "获取「$queueTitle」歌曲失败，请稍后重试",
                            com.pocket.tune.ui.components.PocketToast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    fun loadForYouSongs(mode: QQSceneMode, autoPlay: Boolean, cloudHome: CloudHomeState? = null) {
        forYouLoadJob?.cancel()
        forYouLoading = true
        forYouLoadJob = workScope.launch {
            val songs = app.cloudSyncRepository.qqMusicService
                .fetchForYouModeSongs(mode, qqAccount)
                .getOrNull()
                .orEmpty()
            forYouLoading = false
            if (songs.isNotEmpty()) {
                forYouSongs = songs
                forYouIndex = 0
                songs.take(2).forEach { s -> s.coverUrl?.let { preloadVisual(it) } }
                ensureSongBlurb(songs.first())
                saveDiskSnapshotAsync()
                if (autoPlay && cloudHome != null) {
                    activeCard = QQHeroCardType.FOR_YOU
                    cloudHome.play(
                        songs,
                        startIndex = 0,
                        keepRadio = false,
                        title = forYouQueueTitle(mode),
                        origin = PlayingSourceOrigin.QQHeroCard(QQHeroCardType.FOR_YOU)
                    )
                }
            } else {
                if (!daily30Loading) initialFetchSettled = true
                if (autoPlay) {
                    com.pocket.tune.ui.components.PocketToast.makeText(
                        app,
                        "获取「${mode.name}」歌曲失败，请稍后重试",
                        com.pocket.tune.ui.components.PocketToast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    fun loadDaily30Songs(
        autoPlay: Boolean,
        cloudHome: CloudHomeState? = null,
        shelfMeta: com.pocket.tune.auth.QQV21ShelfCardMeta? = null
    ) {
        dailyLoadJob?.cancel()
        daily30Loading = true
        dailyLoadJob = workScope.launch {
            val songs = app.cloudSyncRepository.qqMusicService
                .fetchDaily30Songs(qqAccount, shelfMeta)
                .getOrNull()
                .orEmpty()
            daily30Loading = false
            if (songs.isNotEmpty()) {
                daily30Songs = songs
                daily30Index = 0
                songs.take(5).forEach { s ->
                    s.coverUrl?.let { preloadVisual(it) }
                }
                ensureSongBlurb(songs.first())
                saveDiskSnapshotAsync()
                if (autoPlay && cloudHome != null) {
                    activeCard = QQHeroCardType.DAILY_30
                    cloudHome.play(
                        songs,
                        startIndex = 0,
                        keepRadio = false,
                        title = DAILY_30_QUEUE_TITLE,
                        origin = PlayingSourceOrigin.QQHeroCard(QQHeroCardType.DAILY_30)
                    )
                }
            } else {
                if (!forYouLoading) initialFetchSettled = true
                if (autoPlay) {
                    com.pocket.tune.ui.components.PocketToast.makeText(
                        app,
                        "获取每日30首失败，请稍后重试",
                        com.pocket.tune.ui.components.PocketToast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    fun toggleForYouPlayPause(cloudHome: CloudHomeState?, playerState: PlayerUiState) {
        val player = app.musicPlayer
        if (activeCard == QQHeroCardType.FOR_YOU && playerState.hasQueue && forYouSongs.isNotEmpty()) {
            player.togglePlayPause()
            return
        }
        val list = forYouSongs
        if (list.isEmpty()) {
            loadForYouSongs(selectedMode, autoPlay = true, cloudHome = cloudHome)
            return
        }
        activeCard = QQHeroCardType.FOR_YOU
        val idx = forYouIndex.coerceIn(0, list.lastIndex)
        list.getOrNull(idx)?.let { ensureSongBlurb(it) }
        cloudHome?.play(
            list,
            startIndex = idx,
            keepRadio = false,
            title = forYouQueueTitle(selectedMode),
            origin = PlayingSourceOrigin.QQHeroCard(QQHeroCardType.FOR_YOU)
        )
    }

    /** 预览下一首 For You 歌曲，供自动轮播提前预热封面视觉资产 */
    fun peekNextForYouSong(): RemoteSong? {
        val list = forYouSongs
        if (list.size < 2) return null
        return list[(forYouIndex + 1) % list.size]
    }

    /**
     * QQ 音乐 V21 `GuessYouLikeV21ViewHolder.advancePreview` 1:1 封面轮播：
     * 仅在未播放且未暂停于 For You（activeCard != FOR_YOU）时推进预览索引并预热下一曲，不触碰全局播放器队列。
     */
    fun advanceForYouPreview(): RemoteSong? {
        val list = forYouSongs
        if (list.size < 2 || activeCard == QQHeroCardType.FOR_YOU) return null
        val nextIdx = (forYouIndex + 1) % list.size
        forYouIndex = nextIdx
        val current = list[nextIdx]
        current.coverUrl?.let { preloadVisual(it) }
        ensureSongBlurb(current)
        list[(nextIdx + 1) % list.size].coverUrl?.let { preloadVisual(it) }
        return current
    }

    fun toggleDaily30PlayPause(cloudHome: CloudHomeState?, playerState: PlayerUiState) {
        val player = app.musicPlayer
        if (activeCard == QQHeroCardType.DAILY_30 && playerState.hasQueue && daily30Songs.isNotEmpty()) {
            player.togglePlayPause()
            return
        }
        val list = daily30Songs
        if (list.isEmpty()) {
            loadDaily30Songs(autoPlay = true, cloudHome = cloudHome)
            return
        }
        activeCard = QQHeroCardType.DAILY_30
        val idx = daily30Index.coerceIn(0, list.lastIndex)
        list.getOrNull(idx)?.let { ensureSongBlurb(it) }
        cloudHome?.play(
            list,
            startIndex = idx,
            keepRadio = false,
            title = DAILY_30_QUEUE_TITLE,
            origin = PlayingSourceOrigin.QQHeroCard(QQHeroCardType.DAILY_30)
        )
    }

    fun selectSceneMode(mode: QQSceneMode, cloudHome: CloudHomeState?) {
        val resolved = allModes.firstOrNull { it.id == mode.id } ?: mode
        selectedMode = resolved
        prefs.edit().putString(KEY_SCENE_ID, resolved.id).apply()

        // 维护快捷 3 个按钮：若所选模式不在当前 3 个里，则把它轮换到快捷栏首位/中位，保持 3 个不重复
        val currentQuick = quickModeIds.toMutableList()
        if (resolved.id !in currentQuick) {
            val nextQuick = buildList {
                if (resolved.id != QQSceneCatalog.DEFAULT.id) add(QQSceneCatalog.DEFAULT.id)
                add(resolved.id)
                for (id in currentQuick) {
                    if (size >= 3) break
                    if (id !in this) add(id)
                }
                for (fallback in QQSceneCatalog.defaultQuickIds) {
                    if (size >= 3) break
                    if (fallback !in this) add(fallback)
                }
            }.take(3)
            quickModeIds = nextQuick
            prefs.edit().putString(KEY_QUICK_IDS, nextQuick.joinToString(",")).apply()
        }
        loadForYouSongs(resolved, autoPlay = true, cloudHome = cloudHome)
    }

    /** Daily 30 卡片内上下滑动或点击封面切歌（记录待切换目标 ID，避免异步切歌期间旧 songId 反写造成二次闪烁） */
    fun stepDaily30(delta: Int, cloudHome: CloudHomeState?, playerState: PlayerUiState) {
        val list = daily30Songs
        if (list.size < 2 || delta == 0) return
        val n = list.size
        val nextIdx = ((daily30Index + delta) % n + n) % n
        val targetSong = list[nextIdx]
        pendingDailyTargetSongId = targetSong.transientId()
        pendingDailyDeadlineMs = android.os.SystemClock.elapsedRealtime() + 2600L
        dailySwitchDir = if (delta > 0) QQDailySwitchDir.NEXT else QQDailySwitchDir.PREV
        dailySwitchSteps = if (abs(delta) == 2) 2 else 1
        daily30Index = nextIdx
        dailySwitchSeq++

        // 预加载周围 4 张封面与当前曲简介
        for (offset in -1..3) {
            list[(nextIdx + offset + n) % n].coverUrl?.let { preloadVisual(it) }
        }
        ensureSongBlurb(targetSong)

        if (activeCard == QQHeroCardType.DAILY_30 && playerState.hasQueue) {
            val targetId = targetSong.transientId()
            if (delta == 1) {
                app.musicPlayer.next()
            } else if (delta == -1) {
                app.musicPlayer.previous()
            } else if (playerState.queueCovers.any { it.songId == targetId }) {
                app.musicPlayer.playFromQueue(targetId)
            } else {
                cloudHome?.play(
                    list,
                    startIndex = nextIdx,
                    keepRadio = false,
                    title = DAILY_30_QUEUE_TITLE,
                    origin = PlayingSourceOrigin.QQHeroCard(QQHeroCardType.DAILY_30)
                )
            }
        } else {
            activeCard = QQHeroCardType.DAILY_30
            cloudHome?.play(
                list,
                startIndex = nextIdx,
                keepRadio = false,
                title = DAILY_30_QUEUE_TITLE,
                origin = PlayingSourceOrigin.QQHeroCard(QQHeroCardType.DAILY_30)
            )
        }
    }

    fun togglePeekCardPlayPause(
        card: QQHeroCardType,
        cloudHome: CloudHomeState?,
        playerState: PlayerUiState
    ) {
        val (songs, index, title) = when (card) {
            QQHeroCardType.TOP_FAV -> Triple(topFavSongs, topFavIndex, TOP_FAV_QUEUE_TITLE)
            QQHeroCardType.STAR_MIX -> Triple(starMixSongs, starMixIndex, STAR_MIX_QUEUE_TITLE)
            QQHeroCardType.NEW_SONGS -> Triple(newSongs, newSongsIndex, NEW_SONGS_QUEUE_TITLE)
            else -> return
        }
        if (songs.isEmpty()) {
            loadPeekCards(autoPlayCard = card, cloudHome = cloudHome)
            return
        }
        if (activeCard == card && playerState.hasQueue) {
            app.musicPlayer.togglePlayPause()
            return
        }
        activeCard = card
        val idx = index.coerceIn(0, songs.lastIndex)
        cloudHome?.play(
            songs,
            startIndex = idx,
            keepRadio = false,
            title = title,
            origin = PlayingSourceOrigin.QQHeroCard(card)
        )
    }

    /** 监听全局播放器当前歌曲，双向同步 5 张卡片的播放态与曲目索引；绝不自动展开/收起卡片。 */
    fun syncFromPlayer(playerState: PlayerUiState, cloudHome: CloudHomeState?) {
        val currentId = playerState.songId
        if (currentId == null) {
            if (!playerState.isPlaying) activeCard = QQHeroCardType.NONE
            return
        }
        val queueTitle = cloudHome?.playingCollectionTitle.orEmpty()
        val queueCard = when {
            queueTitle.startsWith(FOR_YOU_QUEUE_PREFIX) -> QQHeroCardType.FOR_YOU
            queueTitle == DAILY_30_QUEUE_TITLE -> QQHeroCardType.DAILY_30
            queueTitle == TOP_FAV_QUEUE_TITLE -> QQHeroCardType.TOP_FAV
            queueTitle == STAR_MIX_QUEUE_TITLE -> QQHeroCardType.STAR_MIX
            queueTitle == NEW_SONGS_QUEUE_TITLE -> QQHeroCardType.NEW_SONGS
            else -> null
        }

        fun applyDaily30Match(dIdx: Int) {
            activeCard = QQHeroCardType.DAILY_30
            val pendingId = pendingDailyTargetSongId
            if (pendingId != null) {
                if (currentId == pendingId || android.os.SystemClock.elapsedRealtime() > pendingDailyDeadlineMs) {
                    pendingDailyTargetSongId = null
                } else {
                    // 切歌异步解析尚未到达新曲：忽略旧曲回调，防止把刚翻好的 3D 卡片弹回闪烁
                    return
                }
            }
            if (dIdx != daily30Index) {
                val n = daily30Songs.size
                val forwardDist = (dIdx - daily30Index + n) % n
                val backwardDist = (daily30Index - dIdx + n) % n
                dailySwitchDir = when {
                    forwardDist in 1..2 -> QQDailySwitchDir.NEXT
                    backwardDist == 1 -> QQDailySwitchDir.PREV
                    else -> QQDailySwitchDir.FADE
                }
                dailySwitchSteps = if (dailySwitchDir == QQDailySwitchDir.NEXT && forwardDist == 2) 2 else 1
                daily30Index = dIdx
                dailySwitchSeq++
            }
            for (offset in -1..3) {
                val n = daily30Songs.size
                daily30Songs[(dIdx + offset + n) % n].coverUrl?.let { preloadVisual(it) }
            }
            ensureSongBlurb(daily30Songs[dIdx])
        }

        fun applyForYouMatch(fIdx: Int) {
            activeCard = QQHeroCardType.FOR_YOU
            if (fIdx != forYouIndex) {
                forYouIndex = fIdx
            }
            forYouSongs.getOrNull(fIdx)?.let { song ->
                song.coverUrl?.let { preloadVisual(it) }
                ensureSongBlurb(song)
            }
            forYouSongs.getOrNull(fIdx + 1)?.coverUrl?.let { preloadVisual(it) }
            maybeRefillForYou(fIdx)
        }

        fun tryMatchCard(card: QQHeroCardType): Boolean {
            return when (card) {
                QQHeroCardType.DAILY_30 -> {
                    val dIdx = daily30Songs.indexOfFirst { it.transientId() == currentId }
                    if (dIdx >= 0) {
                        applyDaily30Match(dIdx)
                        true
                    } else false
                }
                QQHeroCardType.FOR_YOU -> {
                    val fIdx = forYouSongs.indexOfFirst { it.transientId() == currentId }
                    if (fIdx >= 0) {
                        applyForYouMatch(fIdx)
                        true
                    } else false
                }
                QQHeroCardType.TOP_FAV -> {
                    var topIdx = topFavSongs.indexOfFirst { it.transientId() == currentId }
                    if (topIdx < 0 && queueCard == QQHeroCardType.TOP_FAV) {
                        val playingList = cloudHome?.playingCollectionSongs.orEmpty()
                        val playingIdx = playingList.indexOfFirst { it.transientId() == currentId }
                        if (playingIdx >= 0) {
                            topFavSongs = playingList
                            topIdx = playingIdx
                        }
                    }
                    if (topIdx >= 0) {
                        activeCard = QQHeroCardType.TOP_FAV
                        topFavIndex = topIdx
                        true
                    } else false
                }
                QQHeroCardType.STAR_MIX -> {
                    var starIdx = starMixSongs.indexOfFirst { it.transientId() == currentId }
                    if (starIdx < 0 && queueCard == QQHeroCardType.STAR_MIX) {
                        val playingList = cloudHome?.playingCollectionSongs.orEmpty()
                        val playingIdx = playingList.indexOfFirst { it.transientId() == currentId }
                        if (playingIdx >= 0) {
                            starMixSongs = playingList
                            starIdx = playingIdx
                        }
                    }
                    if (starIdx >= 0) {
                        activeCard = QQHeroCardType.STAR_MIX
                        starMixIndex = starIdx
                        true
                    } else false
                }
                QQHeroCardType.NEW_SONGS -> {
                    var newIdx = newSongs.indexOfFirst { it.transientId() == currentId }
                    if (newIdx < 0 && queueCard == QQHeroCardType.NEW_SONGS) {
                        val playingList = cloudHome?.playingCollectionSongs.orEmpty()
                        val playingIdx = playingList.indexOfFirst { it.transientId() == currentId }
                        if (playingIdx >= 0) {
                            newSongs = playingList
                            newIdx = playingIdx
                        }
                    }
                    if (newIdx >= 0) {
                        activeCard = QQHeroCardType.NEW_SONGS
                        newSongsIndex = newIdx
                        newSongs.getOrNull(newIdx)?.coverUrl?.let { preloadDiscAsset(it) }
                        true
                    } else false
                }
                QQHeroCardType.NONE -> false
            }
        }

        // 1. 队列标题明确归属某张卡片时，优先按该卡片精准匹配并切换 activeCard，
        // 避免如「百万收藏」与「歌手漫游」存在重叠歌曲时被旧 activeCard 抢先拦截导致状态不同步。
        if (queueCard != null) {
            if (tryMatchCard(queueCard)) return
            if (activeCard != QQHeroCardType.NONE && activeCard != queueCard) {
                activeCard = QQHeroCardType.NONE
            }
            return
        }

        // 2. 队列标题暂空时，兜底用当前 activeCard 同步索引
        if (queueTitle.isBlank() && activeCard != QQHeroCardType.NONE) {
            if (tryMatchCard(activeCard)) return
        }

        // 3. 播放或停留在了其它歌单/酷狗电台：仅解除播放归属，不改变卡片展开状态
        if (activeCard != QQHeroCardType.NONE) {
            activeCard = QQHeroCardType.NONE
        }
    }

    private fun maybeRefillForYou(currentIndex: Int) {
        if (forYouRefilling || forYouSongs.isEmpty()) return
        if (forYouSongs.size - currentIndex > 3) return
        forYouRefilling = true
        val mode = selectedMode
        workScope.launch {
            try {
                val more = app.cloudSyncRepository.qqMusicService
                    .fetchForYouModeSongs(mode, qqAccount)
                    .getOrNull()
                    .orEmpty()
                if (more.isNotEmpty() && selectedMode.id == mode.id) {
                    val existingIds = forYouSongs.mapTo(HashSet()) { it.songId }
                    val fresh = more.filter { it.songId !in existingIds }
                    if (fresh.isNotEmpty()) {
                        forYouSongs = forYouSongs + fresh
                    }
                }
            } finally {
                forYouRefilling = false
            }
        }
    }

    fun preloadVisual(coverUrl: String) {
        if (coverUrl.isBlank()) return
        QQVisualAssetCache.get(coverUrl)?.let {
            if (visualAssets[coverUrl] != it) visualAssets[coverUrl] = it
            return
        }
        workScope.launch {
            val loaded = QQVisualAssetCache.load(app, coverUrl)
            if (loaded != null) {
                visualAssets[coverUrl] = loaded
            }
        }
    }

    fun preloadDiscAsset(coverUrl: String) {
        if (coverUrl.isBlank()) return
        QQVisualAssetCache.getDiscAsset(coverUrl)?.let {
            if (discAssets[coverUrl] != it) discAssets[coverUrl] = it
            return
        }
        workScope.launch {
            val loaded = QQVisualAssetCache.loadDiscAsset(app, coverUrl)
            if (loaded != null) {
                discAssets[coverUrl] = loaded
            }
        }
    }

    fun ensureSongBlurb(song: RemoteSong) {
        if (song.songId.isBlank() || songBlurbs.containsKey(song.songId)) return
        if (blurbJobs[song.songId]?.isActive == true) return
        blurbJobs[song.songId] = workScope.launch {
            try {
                val blurb = app.cloudSyncRepository.qqMusicService.fetchSongIntroBlurb(song, qqAccount)
                if (!blurb.isNullOrBlank()) {
                    songBlurbs[song.songId] = blurb
                }
            } finally {
                blurbJobs.remove(song.songId)
            }
        }
    }

    private fun readSavedQuickIds(): List<String> {
        val raw = prefs.getString(KEY_QUICK_IDS, null).orEmpty()
        val parsed = raw.split(',').map { it.trim() }.filter { it.isNotBlank() }.distinct()
        return if (parsed.size >= 3) parsed.take(3) else QQSceneCatalog.defaultQuickIds
    }

    private fun forYouQueueTitle(mode: QQSceneMode): String =
        if (mode.id == QQSceneCatalog.DEFAULT.id) "$FOR_YOU_QUEUE_PREFIX · 猜你喜欢"
        else "$FOR_YOU_QUEUE_PREFIX · ${mode.name}模式"

    companion object {
        private const val KEY_SCENE_ID = "qq_foryou_scene_id"
        private const val KEY_QUICK_IDS = "qq_foryou_quick_ids"
        private const val FOR_YOU_QUEUE_PREFIX = "For You"
        private const val DAILY_30_QUEUE_TITLE = "每日30首"
        private const val TOP_FAV_QUEUE_TITLE = "百万收藏"
        private const val STAR_MIX_QUEUE_TITLE = "歌手漫游"
        private const val NEW_SONGS_QUEUE_TITLE = "新歌推荐"
        const val FOR_YOU_BLURB_FALLBACK = "来试试下方的听歌场景模式，让推荐歌曲更加适合此刻的心情~"
        const val DAILY_30_BLURB_FALLBACK = "试试下方解读歌单，查看你的每日30首歌单口味~"
    }
}

@Composable
fun rememberQQForYouState(
    qqAccount: MusicAccount?,
    playerState: PlayerUiState,
    cloudHome: CloudHomeState?
): QQForYouState? {
    val context = LocalContext.current
    val app = context.applicationContext as? PocketTuneApp ?: return null
    val state = remember(qqAccount?.key) {
        qqAccount?.let { app.getOrCreateQQForYouState(it) }
    }
    LaunchedEffect(state, qqAccount) {
        if (state != null && qqAccount != null) {
            state.updateAccount(qqAccount)
            state.ensureInitialWarmLoaded()
        }
        Unit
    }
    LaunchedEffect(
        state,
        playerState.songId,
        playerState.isPlaying,
        cloudHome?.playingCollectionTitle,
        state?.forYouSongs,
        state?.daily30Songs,
        state?.topFavSongs,
        state?.starMixSongs,
        state?.newSongs
    ) {
        state?.syncFromPlayer(playerState, cloudHome)
        Unit
    }
    return state
}
