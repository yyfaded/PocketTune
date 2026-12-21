package com.pocket.tune.ui.components

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * 远端封面：把 http(s) 图下载到应用缓存目录，再交给 [CoverImage] 走本地解码。
 *
 * 为什么不直接引 Coil：全 App 的封面都经 `CoverBitmapCache` 这一套同步位图缓存出图
 * （播放页封面墙靠它保证"换歌那一帧就是新图"）。接一套异步图片库进来，等于给封面
 * 开第二条渲染路径，滑卡动画那边又会闪一帧旧图。这里只补"下载"这一步，解码仍然共用。
 *
 * 同一个 URL 只会下一次；下载失败就当没有封面（走占位渐变），不会反复重试。
 */
@Composable
fun RemoteCover(
    path: String?,
    modifier: Modifier = Modifier,
    corner: Dp = 12.dp,
    contentDescription: String? = null,
    fadeWhenReady: Boolean = false,
    placeholderVariant: Int = 0,
    thumbnail: Boolean = false,
    /** 走 512px 小图档（[CompactBitmapCache]）：150~186dp 级方块卡面，独立成库不被播放页大图挤出。 */
    compact: Boolean = false
) {
    if (path.isNullOrBlank() || !path.startsWith("http")) {
        CoverImage(
            path, modifier, contentDescription, corner,
            fadeWhenReady = fadeWhenReady, placeholderVariant = placeholderVariant,
            thumbnail = thumbnail, compact = compact
        )
        return
    }
    val context = LocalContext.current
    var localPath by remember(path) {
        mutableStateOf(RemoteCoverStore.peek(path))
    }
    // 用户 2026-11-02：区分「还在下」和「下失败了」。
    // 还在下 → 灰块（和首页骨架同款）；下失败 → 才退回品牌渐变默认封面。
    // 以前两者都是 null，于是快速下滑时满屏都是默认音乐封面，看着像封面全没了。
    var failed by remember(path) { mutableStateOf(false) }
    LaunchedEffect(path) {
        if (localPath == null) {
            val fetched = RemoteCoverStore.fetch(context, path)
            localPath = fetched
            failed = fetched == null
        }
    }
    CoverImage(
        localPath, modifier, contentDescription, corner,
        fadeWhenReady = fadeWhenReady,
        placeholderVariant = placeholderVariant,
        resolving = localPath == null && !failed,
        thumbnail = thumbnail,
        compact = compact
    )
}

/** Recommendation tiles retain their neutral loading surface until the real bitmap is decoded.
 *  [compact] = true 时走 512px 小图档（[CompactBitmapCache]）而不是 1024 大图档：
 *  「为你推荐」的方形歌单卡最宽 186dp，500px 源图足够；独立小图库不会被播放页大图挤出去反复重解。 */
@Composable
fun RecommendationCover(
    path: String?,
    modifier: Modifier = Modifier,
    corner: Dp = 12.dp,
    placeholderVariant: Int = 0,
    compact: Boolean = false,
    thumbnail: Boolean = false
) {
    if (path.isNullOrBlank()) {
        CoverLoadingPlaceholder(modifier, corner)
        return
    }
    val context = LocalContext.current
    val cache = coverTierOf(thumbnail = thumbnail, compact = compact)
    var bitmap by remember(path, cache) {
        mutableStateOf(cache?.get(path) ?: CoverBitmapCache.get(path))
    }
    if (bitmap == null) {
        LaunchedEffect(path, cache) {
            bitmap = withContext(Dispatchers.IO) {
                if (cache != null) cache.load(context, path) else CoverBitmapCache.load(context, path)
            }
        }
    }
    val alpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (bitmap != null) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(260), label = "recommendCoverFade"
    )
    androidx.compose.foundation.layout.Box(
        modifier.then(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(corner)))
            .background(androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
    ) {
        bitmap?.let { image ->
            androidx.compose.foundation.Image(
                bitmap = image, contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }
            )
        }
    }
}

/** 远端图片磁盘缓存：`cacheDir/remote_covers/<url hash>`。 */
object RemoteCoverStore {
    private val memory = ConcurrentHashMap<String, String>()
    // ⚠️ 这里记的是"失败时间"，不是永久黑名单。
    // 以前是永久黑名单：滑封面时下载协程被取消（runCatching 把 CancellationException
    // 也当成失败吞掉）→ URL 被拉黑一整个进程 → 封面永远取不到，首页毛玻璃卡的取色
    // 就永远停在默认蓝。现在只冷却 15 秒，且取消不算失败。
    private val failedAt = ConcurrentHashMap<String, Long>()
    private const val FAILED_COOLDOWN_MS = 15_000L
    private val downloadLocks = ConcurrentHashMap<String, Mutex>()

    private fun failedRecently(url: String): Boolean {
        val at = failedAt[url] ?: return false
        if (SystemClock.elapsedRealtime() - at > FAILED_COOLDOWN_MS) {
            failedAt.remove(url)
            return false
        }
        return true
    }

    private fun markFailed(url: String) {
        failedAt[url] = SystemClock.elapsedRealtime()
    }

    // 目录只解析/创建一次：以前每次 cached() 都在组合线程上跑一次 mkdirs，
    // 「专属乐流」一次组合要问 30~40 次，平白多出几十个 syscall（用户 2026-12-10 卡顿排查）。
    @Volatile
    private var coverDir: File? = null

    private fun fileOf(context: Context, url: String): File {
        val dir = coverDir ?: File(context.applicationContext.cacheDir, "remote_covers")
            .apply { if (!exists()) mkdirs() }
            .also { coverDir = it }
        return File(dir, Integer.toHexString(url.hashCode()) + ".img")
    }

    /** Safe during composition and queue construction. Never probes the filesystem. */
    internal fun peek(url: String): String? = memory[url]

    fun cached(context: Context, url: String): String? {
        memory[url]?.let { return it }
        if (failedRecently(url)) return null
        val file = fileOf(context, url)
        if (file.exists() && file.length() > 0L) {
            val path = file.absolutePath
            memory[url] = path
            return path
        }
        return null
    }

    suspend fun fetch(context: Context, url: String): String? {
        memory[url]?.let { return it }
        // Even a cache hit can require stat/mkdirs on the first scroll after process death.
        return withContext(Dispatchers.IO) { fetchOnIo(context, url) }
    }

    private suspend fun fetchOnIo(context: Context, url: String): String? {
        if (failedRecently(url)) return null
        cached(context, url)?.let { return it }

        val lock = downloadLocks.computeIfAbsent(url) { Mutex() }
        return lock.withLock {
            cached(context, url)?.let { return@withLock it }
            if (failedRecently(url)) return@withLock null

            withContext(Dispatchers.IO) {
                runCatching {
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 8_000
                        readTimeout = 8_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                    }
                    val ok = conn.responseCode in 200..299
                    if (!ok) {
                        conn.disconnect()
                        return@runCatching null
                    }
                    val target = fileOf(context, url)
                    val dir = target.parentFile ?: context.cacheDir
                    val tmp = File(dir, "${target.name}.${System.nanoTime()}.tmp")
                    try {
                        conn.inputStream.use { input ->
                            tmp.outputStream().use { output -> input.copyTo(output) }
                        }
                    } finally {
                        conn.disconnect()
                    }

                    if (tmp.length() <= 0L) {
                        tmp.delete()
                        null
                    } else {
                        if (target.exists()) target.delete()
                        val success = tmp.renameTo(target)
                        val finalFile = if (success) target else tmp
                        val path = finalFile.absolutePath
                        memory[url] = path
                        path
                    }
                }.getOrElse { error ->
                    // 协程被取消（滑封面 / 切页面）不等于这张图坏了，绝不能记成失败。
                    if (error is CancellationException) throw error
                    null
                }.also { if (it == null) markFailed(url) }
            }
        }
    }
}
