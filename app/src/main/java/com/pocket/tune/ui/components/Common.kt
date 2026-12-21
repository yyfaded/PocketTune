package com.pocket.tune.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.pocket.tune.MusicNoteIcon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import com.hakim.liquify.catalog.ui.LocalCatalogColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

/**
 * 品牌默认封面渐变（亮/暗两套，跟随系统自动切换）：
 * - 亮色：左上 #E5DEFF（略微粉）→ 右下 #9CF1F1（浅蓝），整体偏浅蓝、左上带一点粉
 * - 暗色：#433587（深紫蓝）→ #004F51（深青）
 * 渐变方向：linearGradient 默认左上 → 右下，第一个颜色在左上角。
 * 所有"默认封面"（导航栏圆盘 / 播放器封面墙 / 空队列背景）统一读这里。
 */
@Composable
fun brandCoverGradient(): List<Color> =
    if (LocalCatalogColors.current.isLight) {
        listOf(Color(0xFFE5DEFF), Color(0xFF9CF1F1))
    } else {
        listOf(Color(0xFF6B58C4), Color(0xFF0F7A7D))
    }

/** 默认封面上音符图标的颜色（跟随亮/暗，取自旧版 onPrimaryContainer）。 */
@Composable
fun brandCoverNoteTint(): Color =
    if (LocalCatalogColors.current.isLight) Color(0xFF1A104F) else Color(0xFFE5DEFF)

/**
 * 封面位图内存缓存（App 级 LRU）。
 *
 * ⚠️ 为什么不用 Coil 的 AsyncImage 直接画封面（2026-10-04 修"切歌闪一帧上一首"）：
 *   Coil 的 AsyncImage（rememberAsyncImagePainter）在 model（封面路径）变化时，
 *   **会保留上一张已完成的图**，直到新图的异步请求完成（即使命中内存缓存也要一个
 *   回调周期）。封面墙切歌动画中"槽位内容换图"的那一帧，旧图（红色）会残留 1~2 帧
 *   → 用户看到"闪一帧上一首"（随机模式百分百复现）。
 *   这里改为：解码后的 ImageBitmap 进 LRU 缓存，CoverImage 在 path 变化时【同步】读
 *   缓存 —— 命中缓存的那一帧立即显示新图，画面与视觉中心同步，无异步残留。
 */
object CoverBitmapCache {
    // A count limit lets dozens of 4–16 MB covers accumulate on devices with a small heap.
    private val maxCacheBytes = minOf(
        64L * 1024 * 1024,
        maxOf(8L * 1024 * 1024, Runtime.getRuntime().maxMemory() / 4)
    ).toInt()
    private val cache = object : LruCache<String, ImageBitmap>(maxCacheBytes) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            (value.width.toLong() * value.height * 4L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }
    private val decodeLocks = Array(16) { Mutex() }
    private val decodePermits = Semaphore(2)

    // One file, one LRU entry: the URL and local path share the same bitmap.
    fun get(key: String): ImageBitmap? = cache.get(RemoteCoverStore.peek(key) ?: key)
    fun put(key: String, bmp: ImageBitmap) { cache.put(RemoteCoverStore.peek(key) ?: key, bmp) }
    fun clear() { cache.evictAll() }

    suspend fun load(context: android.content.Context, path: String): ImageBitmap? {
        get(path)?.let { return it }
        val resolvedPath = if (path.startsWith("http://") || path.startsWith("https://")) {
            RemoteCoverStore.fetch(context, path) ?: return null
        } else path
        get(resolvedPath)?.let { return it }
        return withContext(Dispatchers.IO) {
            decodeLocks[(resolvedPath.hashCode() and Int.MAX_VALUE) % decodeLocks.size].withLock {
                get(resolvedPath) ?: decodePermits.withPermit {
                    decodeCoverBitmap(context, resolvedPath)?.also { put(resolvedPath, it) }
                }
            }
        }
    }
}

/**
 * 小尺寸封面缓存（**多档位**）：同一套 LRU + 解码锁，只是「解码最长边」与「内存上限」不同。
 *
 * 用户 2026-12-10（修「专属乐流」首次出现时 0.5s 长帧）：
 * 以前只有两档 —— 1024（[CoverBitmapCache]）与 192（[ThumbnailBitmapCache]）。
 * 瀑布流那种 150dp 的方块卡嫌 192 糊、就默认走了 1024 档 —— 27 张封面一次组合全部塞进
 * 同一个 64MB LRU，边解边被淘汰，主线程被挤住。
 * 现在补一档 512px（[CompactBitmapCache]）：QQ 封面源图多为 500×500，这一档原尺寸解码，
 * 观感与大图档一致，但独立成库、不会被播放页大图挤出。
 */
internal class SizedBitmapCache(
    private val maxDim: Int,
    maxCacheBytes: Int
) {
    private val cache = object : LruCache<String, ImageBitmap>(maxCacheBytes) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            (value.width.toLong() * value.height * 4L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }
    private val decodeLocks = Array(16) { Mutex() }

    // One file, one LRU entry: the URL and local path share the same bitmap.
    fun get(key: String): ImageBitmap? = cache.get(RemoteCoverStore.peek(key) ?: key)
    fun put(key: String, bmp: ImageBitmap) { cache.put(RemoteCoverStore.peek(key) ?: key, bmp) }
    fun clear() { cache.evictAll() }

    suspend fun load(context: android.content.Context, path: String): ImageBitmap? {
        get(path)?.let { return it }
        val resolvedPath = if (path.startsWith("http://") || path.startsWith("https://")) {
            RemoteCoverStore.fetch(context, path) ?: return null
        } else path
        get(resolvedPath)?.let { return it }
        return withContext(Dispatchers.IO) {
            decodeLocks[(resolvedPath.hashCode() and Int.MAX_VALUE) % decodeLocks.size].withLock {
                get(resolvedPath) ?: tileDecodeSlots.withPermit {
                    decodeCoverBitmap(context, resolvedPath, maxDim = maxDim)?.also { put(resolvedPath, it) }
                }
            }
        }
    }
}

// Thumbnails and square cards used to dispatch eight CPU-heavy decodes at once,
// in addition to player artwork. Share a small budget, outside network/file lookups.
private val tileDecodeSlots = Semaphore(2)

/**
 * 列表小尺寸封面档（如歌单卡 48dp、歌曲行 44dp）：解码最长边 ~192px（单张仅 ~140KB，
 * 比 1024px 大图省 28 倍内存与 GPU 纹理带宽），百余个歌单/曲目封面可常驻内存零淘汰，
 * 且不会把播放页封面墙的 1024px 大图挤出 [CoverBitmapCache]。
 */
internal val ThumbnailBitmapCache = SizedBitmapCache(
    maxDim = 192,
    maxCacheBytes = minOf(
        24L * 1024 * 1024,
        maxOf(6L * 1024 * 1024, Runtime.getRuntime().maxMemory() / 10)
    ).toInt()
)

/**
 * 「为你推荐」方块卡面档（150~186dp 级卡面）：解码最长边 ≤ 512px。
 * QQ 封面源图多为 500×500 —— 这一档刚好原尺寸解码、不再重采样，观感与以前的大图档一致；
 * 但它独立成库（36~48MB），不会被播放页封面墙的大图挤出内存后反复重解。
 * 27 张方块封面约 27MB，比全部按大图档挤在同一个 64MB LRU 里稳定得多。
 */
internal val CompactBitmapCache = SizedBitmapCache(
    maxDim = 512,
    maxCacheBytes = minOf(
        80L * 1024 * 1024,
        maxOf(20L * 1024 * 1024, Runtime.getRuntime().maxMemory() / 5)
    ).toInt()
)

/** 封面缓存档位：null = 大图档（1024，播放页封面墙/背景），否则走对应小尺寸档。 */
internal fun coverTierOf(thumbnail: Boolean, compact: Boolean): SizedBitmapCache? = when {
    compact -> CompactBitmapCache
    thumbnail -> ThumbnailBitmapCache
    else -> null
}

/** 解码封面（IO 线程调用）：支持本地文件路径与 content:// URI；采样缩小到最长边 ~[maxDim]。
 *  播放页背景（PlayerBackdrop）也复用它 —— 封面墙与背景共享同一份位图缓存。
 *
 *  用户 2026-12-10（第二轮）：采样规则改为「降一档后仍然 ≥ maxDim 才继续降采样」，解码完再精确缩到 maxDim。
 *  旧规则是「只要还 > maxDim 就再降一档」：QQ 封面源图多为 500×500，进 512 档正好原尺寸；
 *  但 448/192 这类档位会被多砍一刀（500 → 250、125），方块卡面直接糊掉。
 *  1024 大图档保持旧行为（不做精确缩放），播放页封面墙不受影响。 */
internal fun decodeCoverBitmap(
    context: android.content.Context,
    path: String,
    maxDim: Int = 1024
): ImageBitmap? {
    return try {
        val uri = if (path.startsWith("content://")) Uri.parse(path) else null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        if (uri != null) {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        } else {
            BitmapFactory.decodeFile(path, bounds)
        }
        var sample = 1
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        if (maxDim >= 1024) {
            // 大图档：沿用旧规则，行为与以前完全一致。
            while (longest / sample > maxDim) sample *= 2
        } else {
            // 小尺寸档：降一档后仍不小于目标才降，保证不会把图多砍一刀。
            while (longest / (sample * 2) >= maxDim) sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bmp = if (uri != null) {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } else {
            BitmapFactory.decodeFile(path, opts)
        } ?: return null
        val decodedLongest = maxOf(bmp.width, bmp.height)
        if (maxDim < 1024 && decodedLongest > maxDim) {
            val scale = maxDim.toFloat() / decodedLongest
            val scaled = runCatching {
                android.graphics.Bitmap.createScaledBitmap(
                    bmp,
                    (bmp.width * scale).toInt().coerceAtLeast(1),
                    (bmp.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            }.getOrNull()
            if (scaled != null && scaled !== bmp) {
                if (!bmp.isRecycled) bmp.recycle()
                bmp = scaled
            }
        }
        // Queue texture upload off the first on-screen draw for recommendation cards.
        if (maxDim <= 512) bmp.prepareToDraw()
        bmp.asImageBitmap()
    } catch (_: OutOfMemoryError) {
        // A missing cover is preferable to terminating playback on a low-memory device.
        CoverBitmapCache.clear()
        ThumbnailBitmapCache.clear()
        CompactBitmapCache.clear()
        null
    } catch (_: Exception) {
        null
    }
}

fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%d:%02d".format(min, sec)
}

/** 封面图：没有封面时用品牌渐变 + 音符占位。切换封面时平滑过渡。 */
@Composable
fun CoverImage(
    path: String?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    corner: Dp = 12.dp,
    /**
     * 换图时要不要做淡入淡出。
     *
     * ⚠️ 播放页封面墙要传 `false`：那边是"整排封面滑一格 + 到位那一帧同一帧换歌"，
     *    画面本来就已经完全连续（同一屏幕位置上的图没变），再叠一层 260ms 交叉淡入，
     *    反而把无缝换图变成"滑完了再糊一下"；而且每张封面一个 AnimatedContent，
     *    一次切歌就多出 5 层离屏图层。
     */
    animateSwitch: Boolean = true,
    placeholderIcon: (@Composable () -> Unit)? = null,
    /**
     * 默认封面款式（0..5 循环）。
     *
     * 用户 2026-10-23：空库时整条封面轨 / 播放页封面墙全是同一张默认图，看着像"复制粘贴"。
     * 这里给 6 套完全不同的配色和几何点缀，调用方按槽位传值，同一屏里就不会重样。
     */
    placeholderVariant: Int = 0,
    /**
     * 占位封面中间那个音符的尺寸。
     *
     * 用户 2026-10-23：首页右侧那两枚大封面和播放页封面墙上的音符只有 20dp，
     * 在 136dp / 200dp 的圆盘里小得像颗痣。首页封面轨与播放页封面墙放大到 40~48dp；
     * 其它地方（歌单九宫格、底部导航圆盘）必须保持 20dp —— 用户明确要求不要动。
     */
    noteSize: Dp = 20.dp,
    fadeWhenReady: Boolean = false,
    /**
     * [path] 还没确定（远端封面还在下载）：这时即使 path 为空也只画灰块，不画默认封面。
     *
     * 用户 2026-11-02：远端封面从「灰块」到「真图」的过渡必须还在 Crossfade 里，
     * 所以不能把这段收到 [RemoteCover] 外面各画一遍，只能把"还在下"这个状态传进来。
     */
    resolving: Boolean = false,
    thumbnail: Boolean = false,
    /**
     * 走 [CompactBitmapCache]（512px）—— 给「为你推荐」方块卡面用：
     * 192 档会糊；1024 大图档则和播放页封面墙共用一个 64MB LRU，互相挤出去后反复重解
     * （用户 2026-12-10 报的 0.5s 长帧）。
     */
    compact: Boolean = false
) {
    val tier = coverTierOf(thumbnail, compact)
    val initialThumbReady = remember(path, tier, resolving) {
        tier != null && !resolving && (path.isNullOrBlank() || tier.get(path) != null)
    }
    var seenPath by remember { mutableStateOf(path) }
    val pathSwitched = seenPath != path
    if (pathSwitched) seenPath = path
    if (!animateSwitch || (initialThumbReady && !pathSwitched && !resolving)) {
        CoverImageContent(
            path, modifier, contentDescription, corner, placeholderIcon, placeholderVariant, noteSize,
            resolving = resolving, thumbnail = thumbnail, compact = compact
        )
        return
    }
    if (fadeWhenReady) {
        val context = LocalContext.current
        var readyPath by remember(path, tier) {
            mutableStateOf(
                path?.takeIf { p -> if (tier != null) tier.get(p) != null else CoverBitmapCache.get(p) != null }
            )
        }
        LaunchedEffect(path, tier) {
            if (!path.isNullOrBlank()) {
                if (tier != null) tier.load(context, path) else CoverBitmapCache.load(context, path)
            }
            readyPath = path
        }
        androidx.compose.runtime.key(path) {
            Crossfade(targetState = readyPath, modifier = modifier,
                animationSpec = tween(220), label = "radioCoverFade") { ready ->
                CoverImageContent(ready, Modifier.fillMaxSize(), contentDescription, corner,
                    placeholderIcon, placeholderVariant, noteSize,
                    // ready == null 但确实有封面路径 = 只是还没解码完 → 灰块。
                    // 否则这段等待期会画默认封面，快速下滑时一闪一闪的（用户 2026-11-02）。
                    resolving = resolving || (ready == null && !path.isNullOrBlank()),
                    thumbnail = thumbnail, compact = compact)
            }
        }
        return
    }
    // 彻底移除对角线扫描光线特效，采用干净自然的平滑交叉淡化
    Crossfade(
        targetState = path,
        modifier = modifier,
        animationSpec = tween(260),
        label = "coverCrossfade"
    ) { currentPath ->
        CoverImageContent(
            path = currentPath,
            modifier = Modifier.fillMaxSize(),
            contentDescription = contentDescription,
            corner = corner,
            placeholderIcon = placeholderIcon,
            placeholderVariant = placeholderVariant,
            noteSize = noteSize,
            resolving = resolving,
            thumbnail = thumbnail,
            compact = compact
        )
    }
}

/**
 * 3 款默认封面 = 品牌渐变原版（0 号，不叠色）+ 粉色 + 蜜桃。
 *
 * 用户 2026-10-23：第一版（品牌渐变上盖一层淡色）才好看，
 * 后来换成 6 套渐变 + 几何图案被否掉（"花里胡哨、丑死了"），这里退回第一版的观感。
 * 用户 2026-10-29：但整块 55% 纯色平铺会把品牌渐变压平，远看就是"几张纯色封面"。
 * 现在花色改用 [defaultCoverTintBrush] 叠成斜向渐变（左上花色浓、右下透出品牌渐变），
 * 默认封面仍然都是渐变的，也不加任何图案。
 *
 * 用户 2026-10-29（第二次，本轮）：默认封面从 6 款减到 3 款 ——
 * 0 号就是 `PocketTune_20261016_111304` 那版**唯一**的默认封面（纯品牌渐变，什么都不叠），
 * 1 号粉色、2 号蜜桃。数量变化请同步 [defaultCoverCount]。
 */
private val DefaultCoverTints: List<Color?> = listOf(
    null,                // 0：原版品牌渐变（2026-10-16 唯一那张），不叠任何颜色
    Color(0xFFF6C6D8),   // 1：粉（樱粉）
    Color(0xFFF7DCC0)    // 2：蜜桃
)

/** 默认封面款数（[DefaultCoverTints] 的长度，槽位/哈希取模都用它）。 */
internal val defaultCoverCount: Int get() = DefaultCoverTints.size

/**
 * 默认封面的款式（0..[defaultCoverCount]-1）：**按这首歌在队列里的下标取**。
 *
 * 用户 2026-10-29（"只弄了 3 个默认封面，怎么满屏都是重复的"）：
 * 旧版按 `songId.hashCode() % 3` 取款 —— 任意两首歌都有约 1/3 概率撞款，
 * 相邻几张默认封面经常一模一样，怎么调款数都治不了「重复」。
 * 改按队列下标取后：
 * - 相邻两首的下标差 1，mod 3 必不相同 → **相邻封面绝不重样**；
 * - 「款式跟着歌走」（用户 2026-10-23 的定案）依然成立：滑动封面轨/封面墙时歌的
 *   队列下标不变，款式不会中途变；同一首歌在封面轨、封面墙、底栏圆盘三处拿到
 *   同一个下标 → 永远同一款。
 *
 * [queuePosition] 由调用方传「这一格内容的源队列下标」：
 * - 真歌 = 它自己在 queueCovers 里的下标；
 * - 短队列补位克隆 / 空库占位盘 = 被复制的源歌下标（coversIndex % queueSize），
 *   克隆因此和它的源歌同款 —— 与「克隆显示同一首歌的封面」（用户 2026-10-25）一致。
 */
fun coverPlaceholderVariant(queuePosition: Int): Int =
    Math.floorMod(queuePosition, defaultCoverCount)

/** A song keeps the same default cover across lists, queues and playback surfaces. */
fun songCoverPlaceholderVariant(songId: Long): Int {
    val mixed = songId xor (songId ushr 33) xor (songId ushr 17)
    return Math.floorMod(mixed, defaultCoverCount.toLong()).toInt()
}

/**
 * 默认封面第 [variant] 款的叠色渐变（null = 0 号原版，不叠色）。
 *
 * 用户 2026-10-29：默认封面「都是渐变的」，不能出现纯色块 ——
 * 所以花色不是整块铺 55% 纯色，而是同色相从 0.55 → 0.10 的斜向渐变，
 * 左上保留原来的柔和花色，右下让品牌渐变透出来。
 */
internal fun defaultCoverTintBrush(variant: Int): Brush? {
    val tint = defaultCoverTintFor(variant) ?: return null
    return Brush.linearGradient(
        listOf(tint.copy(alpha = 0.55f), tint.copy(alpha = 0.10f))
    )
}

/**
 * 默认封面第 [variant] 款的**渐变色表**（给"只吃颜色列表"的地方用，比如播放页氛围背景）。
 *
 * 用户 2026-10-30：播放页背景要按当前这张默认封面取色 —— 以前那里恒传
 * [brandCoverGradient]（永远蓝青），切到粉色/蜜桃那张时背景还是蓝的，看着就是"没取色"。
 * 0 号原版原样返回；1/2 号把同色相 55%→10% 的叠色折算进两个端点，
 * 与 [defaultCoverTintBrush] 的观感一致（左上偏花色、右下透出品牌渐变）。
 *
 * 注意：[brandCoverGradient] 读 `LocalCatalogColors`，所以这里也必须是 @Composable。
 */
@Composable
internal fun defaultCoverGradient(variant: Int): List<Color> {
    val base = brandCoverGradient()
    val tint = defaultCoverTintFor(variant) ?: return base
    return listOf(
        lerp(base.first(), tint, 0.55f),
        lerp(base.last(), tint, 0.10f)
    )
}

/** [CoverImage] 的实际画面（拆出来是为了让"瞬时换图"那条路复用同一份绘制）。 */
@Composable
private fun CoverImageContent(
    path: String?,
    modifier: Modifier,
    contentDescription: String?,
    corner: Dp,
    placeholderIcon: (@Composable () -> Unit)? = null,
    placeholderVariant: Int = 0,
    noteSize: Dp = 20.dp,
    resolving: Boolean = false,
    thumbnail: Boolean = false,
    compact: Boolean = false
) {
    if (resolving) {
        // 远端封面还在下：先铺灰块，别把"默认封面"提前画出来（下载完再 Crossfade 换真图）。
        CoverLoadingPlaceholder(modifier, corner)
        return
    }
    if (path.isNullOrBlank()) {
        // 只有**真的没有封面**（artworkPath 为空）时才用音符图标占位。
        // ⚠️ 不要给"加载中"也套这层占位：实测会把真封面挡住一半（高饱和区域从 99.9% 掉到 53.8%），
        //    用户明确说了"只是遇到特殊情况才会用这个图标，别把我原本的封面换掉"。
        CoverPlaceholder(modifier, corner, contentDescription, placeholderIcon, placeholderVariant, noteSize)
    } else {
        // ⚠️ 同步位图缓存（2026-10-04 修"闪一帧上一首"）：Coil AsyncImage 在 model 变化时
        //    保留旧 painter 直到新图异步完成 —— 封面墙切歌动画中槽位换内容那帧会残留旧封面
        //    （红）一闪。这里改为：内存缓存命中时【同步】取 bitmap 绘制，切歌那帧立即显示
        //    新图、与 displayIdx 同步；未命中（首次加载）才走异步解码，期间显示占位（无旧图残留）。
        val context = LocalContext.current
        val tier = coverTierOf(thumbnail, compact)
        var bitmap by remember(path, tier) {
            mutableStateOf(tier?.get(path) ?: CoverBitmapCache.get(path))
        }
        LaunchedEffect(path, tier) {
            if (bitmap != null) return@LaunchedEffect
            // 首次解码/下载失败不再永远卡在占位图：限次重试。远端封面下载失败有 15s
            // 冷却，2.6s × 10 的窗口能跨过冷却真正再试一次；位图一旦进缓存立即换上
            // 真封面（用户 2026-10-29：封面加载失败时满屏都是默认占位、怎么切都一样）。
            var attempts = 0
            while (attempts < 10) {
                val bmp = if (tier != null) tier.load(context, path)
                else CoverBitmapCache.load(context, path)
                if (bmp != null) {
                    bitmap = bmp
                    return@LaunchedEffect
                }
                attempts++
                delay(2_600)
            }
        }
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier.clip(RoundedCornerShape(corner))
            )
        } else {
            // 首次加载 / 解码失败：中性灰块 —— 绝不残留上一张图，也绝不冒充"默认封面"。
            // 用户 2026-11-02：快速下滑时一张张默认音乐封面蹦出来，看着像封面全丢了；
            // 未加载一律走首页骨架那套灰（onSurface 6%），只有 artworkPath 真的为空
            // 才画品牌渐变默认封面（见上面的 CoverPlaceholder 分支）。
            CoverLoadingPlaceholder(modifier, corner)
        }
    }
}

/**
 * 封面「图还在路上」时的中性灰占位（用户 2026-11-02 定稿）。
 *
 * 灰阶与首页骨架卡同一套（`onSurface` 6%）—— 用户原话："改成那种灰色，那种灰色我感觉非常好看"。
 * 注意：这不是"没有封面"的默认封面，别在这里加音符图标。
 */
@Composable
fun CoverLoadingPlaceholder(modifier: Modifier = Modifier, corner: Dp = 12.dp) {
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
    )
}

/**
 * 「没有封面 / 封面还在加载」时的占位封面：品牌渐变底 + 中间一个音符图标。
 * 播放页封面墙滑到"还没有封面"的槽位时显示的就是它。
 * 渐变颜色统一读 [brandCoverGradient]（亮/暗两套自动切换）。
 * 默认音符统一为 20.dp 的 MusicNoteIcon，与底部导航栏 CoverNoteBadge 保持视觉一致；
 * 容器变换时可通过 [placeholderIcon] 传入独立层或逆向缩放音符，保证像素尺寸恒定不变。
 */
@Composable
private fun CoverPlaceholder(
    modifier: Modifier,
    corner: Dp,
    contentDescription: String?,
    placeholderIcon: (@Composable () -> Unit)? = null,
    variant: Int = 0,
    noteSize: Dp = 20.dp
) {
    val tintBrush = defaultCoverTintBrush(variant)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(
                Brush.linearGradient(brandCoverGradient())
            ),
        contentAlignment = Alignment.Center
    ) {
        // 第一版的做法：同一张品牌渐变上盖一层半透明花色，远看是几张不同花色的默认封面。
        // 用户 2026-10-29：花色必须也是渐变（整块纯色会把品牌渐变压平成一张色块），
        // 所以这里叠的是 0.55 → 0.10 的斜向渐变（见 defaultCoverTintBrush）。
        if (tintBrush != null) {
            Box(Modifier.fillMaxSize().background(tintBrush))
        }
        if (placeholderIcon != null) {
            placeholderIcon()
        } else {
            Icon(
                imageVector = MusicNoteIcon,
                contentDescription = contentDescription,
                tint = brandCoverNoteTint().copy(alpha = 0.7f),
                modifier = Modifier.size(noteSize)
            )
        }
    }
}

/**
 * 默认封面第 [variant] 款的淡色覆盖层（null = 原版不叠色）。
 * 底部导航圆盘没有真封面时也要跟着当前歌曲换花色，所以把这个内部表开一个只读入口。
 */
internal fun defaultCoverTintFor(variant: Int): Color? =
    DefaultCoverTints[Math.floorMod(variant, DefaultCoverTints.size)]

/** 从封面提取主色，用于播放器动态背景；IO 线程解码，失败回退品牌色。 */
@Composable
fun rememberDominantColor(path: String?, fallback: Color): State<Color> {
    return produceState(fallback, path) {
        if (path.isNullOrBlank()) {
            value = fallback
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
                val bmp = BitmapFactory.decodeFile(path, opts) ?: return@runCatching fallback
                val palette = Palette.from(bmp).generate()
                Color(palette.getDominantColor(palette.getVibrantColor(fallback.toArgb())))
            }.getOrDefault(fallback)
        }
    }
}

/**
 * 轻液态玻璃容器：半透明表面 + 细高光描边 + 垂直渐变。
 * 不用实时模糊，保证流畅；播放器背景另用受控的 blur 层。
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    corner: Dp = 24.dp,
    content: @Composable () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(
                Brush.verticalGradient(
                    listOf(
                        cs.surface.copy(alpha = 0.82f),
                        cs.surface.copy(alpha = 0.66f)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(corner))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        content()
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        action?.invoke()
    }
}

@Composable
fun EmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Box(
        // fillMaxWidth：占满整行后内容才真正居中——否则 Box 按内容收缩、整块贴左，
        // 表现就是空态文字"歪的/偏左"（用户 2026-10-05 在歌单页空态发现）。
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                modifier = Modifier
                    .padding(bottom = 16.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        RoundedCornerShape(28.dp)
                    )
                    .padding(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, bottom = 20.dp)
            )
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

/** 列表内的一行歌曲：封面 / 标题 / 歌手 / 更多操作。 */
@Composable
fun SongRow(
    title: String,
    artist: String,
    artworkPath: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    titleColor: Color = Color.Unspecified,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverImage(
            path = artworkPath,
            modifier = Modifier.size(48.dp),
            corner = 10.dp
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = FontFamily.Default,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = titleColor
            )
            Text(
                text = artist.ifBlank { "未知歌手" },
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Default,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailing?.invoke()
    }
}

/**
 * 设置页滑块的统一规格（2026-10-22 用户要求）。
 *
 * Material3 默认拇指是 4×44dp 的**竖线**——在设置页里比整行文字还高，用户明确要求
 * 「竖着的那根线太高，缩短到合适高度」；轨道默认 16dp，被调用处的 `height(8.dp)`
 * 压成了 8dp，用户又嫌「横着的线高度有点短」，于是这里统一给两个尺寸：
 * 拇指 4×26dp（保留 4dp 宽的手感，只把高度收短），轨道 10dp（比原来厚 2dp，别太粗）。
 */
val SettingsSliderThumbSize = DpSize(4.dp, 26.dp)
val SettingsSliderTrackHeight = 10.dp

/**
 * 设置页滑块的拇指：沿用 Material3 的配色与按压缩窄动效，只把尺寸换成
 * [SettingsSliderThumbSize]。必须和 `Slider` 共用同一个 `interactionSource`，
 * 否则按住时不会变细。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSliderThumb(
    interactionSource: MutableInteractionSource,
    colors: SliderColors,
    enabled: Boolean
) {
    SliderDefaults.Thumb(
        interactionSource = interactionSource,
        colors = colors,
        enabled = enabled,
        thumbSize = SettingsSliderThumbSize
    )
}
