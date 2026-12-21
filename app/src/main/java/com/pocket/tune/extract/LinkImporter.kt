package com.pocket.tune.extract

import android.app.Activity
import android.media.MediaMetadataRetriever
import com.pocket.tune.data.repo.MusicRepository
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 链接导入：把一条分享链接（抖音 / 快手 / B站 / YouTube / 任意直链）在**本机**解析成
 * 可播放的音频文件 + 封面图，并落到「全部音乐」歌单。全程不依赖任何自建服务器。
 *
 * 流程：解析链接 → 下载媒体（视频整段下载，播放器只取音频轨）→ 下载平台默认封面
 * （失败再退回容器内嵌封面，绝不是截第一帧）→ MediaMetadataRetriever 取时长 →
 * 落库（registerImportedSong，**只写歌曲表**：不进任何歌单、不进播放队列——
 * 是否归入歌单完全由用户在多选界面决定，没选就随取消一起删掉）。
 */
class LinkImporter(
    private val repository: MusicRepository,
    private val scope: CoroutineScope,
    /** 用户 2026-10-31：标记歌曲来源（抖音/快手）用的应用上下文。 */
    private val appContext: android.content.Context
) {

    sealed interface Status {
        data object Idle : Status

        /** @param progress 0..1；null = 进度未知的阶段 */
        data class Working(val stage: String, val progress: Float?) : Status

        data class Done(val title: String, val songId: Long = 0L) : Status

        data class Failed(val message: String) : Status
    }

    private val _status = MutableStateFlow<Status>(Status.Idle)
    val status: StateFlow<Status> = _status.asStateFlow()

    private var job: Job? = null
    private var resetJob: Job? = null
    private var generation = 0

    /**
     * 用户点「下载」键：提交一条链接/分享文案。重复提交会被忽略（正在跑的时候）。
     *
     * @param activity 宿主 Activity：抖音 HTTP 直连失败时，用它起 WebView 真浏览器兜底。
     */
    fun submit(rawText: String, activity: Activity? = null) {
        if (_status.value is Status.Working) return
        val url = firstUrlIn(rawText)
        if (url == null) {
            generation++
            _status.value = Status.Failed("没有识别到链接，请检查内容")
            scheduleReset(1500)
            return
        }
        generation++
        job?.cancel()
        job = scope.launch(Dispatchers.IO) { runImport(url, activity) }
    }

    private suspend fun runImport(url: String, activity: Activity?) {
        var pendingFile: File? = null
        try {
            _status.value = Status.Working("解析链接…", null)
            val media = resolveWithRetry(url, activity)

            _status.value = Status.Working("下载中…", 0f)
            val baseName = sanitize(media.title).ifBlank { "network_media" }.take(24)
            val target = repository.fileStore.newAudioFile("$baseName.${media.ext}")
            pendingFile = target
            var lastPercent = -1
            try {
                Http.download(
                    media.mediaUrl, target,
                    userAgent = media.userAgent,
                    referer = media.referer
                ) { done, total ->
                    if (total > 0) {
                        val percent = ((done * 100) / total).toInt()
                        if (percent != lastPercent) {
                            lastPercent = percent
                            _status.value = Status.Working("下载中…", done.toFloat() / total)
                        }
                    }
                }
            } catch (e: Exception) {
                target.delete()
                throw e
            }

            // 封面：优先平台给出的默认封面地址（创作者设置的封面图）；
            // 失败再退回媒体容器里嵌入的封面（同样不是视频第一帧）。
            var artwork: File? = null
            if (!media.coverUrl.isNullOrBlank()) {
                val rawCoverUrl = when {
                    media.coverUrl.startsWith("//") -> "https:${media.coverUrl}"
                    media.coverUrl.startsWith("http://") -> "https://${media.coverUrl.removePrefix("http://")}"
                    else -> media.coverUrl
                }
                val cleanCoverUrl = cleanWatermarkUrl(rawCoverUrl) ?: rawCoverUrl
                val art = repository.fileStore.newArtFile()
                try {
                    Http.download(cleanCoverUrl, art, userAgent = media.userAgent, referer = media.referer)
                    if (art.length() > 0) artwork = art else art.delete()
                } catch (e: Exception) {
                    try {
                        // 针对部分 CDN 防盗链拦截 referer，重试无 referer + 移动端 UA 下载
                        Http.download(cleanCoverUrl, art, userAgent = Http.UA_MOBILE, referer = null)
                        if (art.length() > 0) artwork = art else art.delete()
                    } catch (_: Exception) {
                        try {
                            Http.download(media.coverUrl, art, userAgent = Http.UA_MOBILE, referer = null)
                            if (art.length() > 0) artwork = art else art.delete()
                        } catch (_: Exception) {
                            art.delete()
                        }
                    }
                }
            }
            if (artwork == null) {
                repository.extractVideoCover(target.absolutePath)?.let { artwork = File(it) }
            }

            val durationMs = readDurationMs(target)
            if (durationMs <= 0) {
                throw IllegalStateException("下载完成但无法识别为音视频，可能格式不受支持")
            }

            val newSongId = repository.registerImportedSong(
                file = target,
                title = media.title,
                author = media.author,
                artworkFile = artwork,
                durationMs = durationMs
            )
            pendingFile = null // 已入库，不再清理
            // 2026-11-07 用户（视频窗口比例预解析）：解析阶段平台给的宽高优先；
            // 平台没给（或走的是正则兜底路线）就用 MediaMetadataRetriever 从下载好的
            // 文件本身量（含旋转修正）。视频页滑到这首歌的第一眼就能按真实比例渲染。
            val aspect = media.aspectRatio() ?: readVideoDisplayAspect(target)
            if (aspect != null) VideoAspectStore.save(appContext, newSongId, aspect)
            // 用户 2026-10-31：记下来源（抖音/快手），歌单详情行尾显示对应 App 图标。
            // 用户 2026-11-06：酷狗概念版链接导入的歌同样标记（行尾画酷狗 App 图标）。
            val sourceTag = when {
                DouyinExtractor.matches(url) -> SongSourceStore.DOUYIN
                KuaishouExtractor.matches(url) -> SongSourceStore.KUAISHOU
                hostOf(url).let { it == "kugou.com" || it.endsWith(".kugou.com") ||
                    it == "kugou.cn" || it.endsWith(".kugou.cn") } -> SongSourceStore.KUGOU
                else -> null
            }
            if (sourceTag != null) SongSourceStore.mark(appContext, newSongId, sourceTag)
            _status.value = Status.Done(media.title, newSongId)
            scheduleReset(3000)
        } catch (e: CancellationException) {
            pendingFile?.delete()
            throw e
        } catch (e: Exception) {
            pendingFile?.delete()
            _status.value = Status.Failed(e.message ?: "链接解析失败")
            scheduleReset(1500)
        }
    }

    /**
     * 解析整段自动重试：同一链接「第一次失败、手动再点一次就成功」是网络抖动 /
     * 平台风控的一次性拒绝 —— 这里替用户自动多试两次（间隔递增），重试期间在
     * 胶囊上显示状态，不再动不动就弹失败。抖音的 WebView 兜底也包在重试圈内：
     * 只有 HTTP 直连和浏览器兜底都失败时才会重跑下一轮。
     */
    private suspend fun resolveWithRetry(url: String, activity: Activity?): ResolvedMedia {
        var lastError: Exception? = null
        repeat(3) { attempt ->
            try {
                return resolve(url, activity)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt < 2) {
                    _status.value = Status.Working("正在重试", null)
                    delay(700L * (attempt + 1))
                }
            }
        }
        throw lastError ?: IllegalStateException("链接解析失败")
    }

    private suspend fun resolve(url: String, activity: Activity?): ResolvedMedia {
        if (DouyinExtractor.matches(url)) {
            return try {
                DouyinExtractor.extract(url)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // HTTP 直连拿不到数据（风控 / 代理网络等）→ 系统 WebView 真浏览器兜底：
                // 完整跑一遍分享页后读 window._ROUTER_DATA，成功路径与 HTTP 路线完全一致。
                val viaWeb = if (activity != null) {
                    try {
                        DouyinWebViewResolver.resolve(activity, url, DouyinExtractor.awemeIdOf(url))
                    } catch (c: CancellationException) {
                        throw c
                    } catch (ignored: Exception) {
                        null
                    }
                } else null
                // 兜底也失败：把浏览器探针诊断附进错误文案（用户截图即可定位卡点）。
                if (viaWeb != null) {
                    viaWeb
                } else {
                    val diag = DouyinWebViewResolver.lastDiagnostics
                    if (diag.isNullOrBlank()) throw e
                    throw IllegalStateException("抖音解析失败（浏览器兜底：$diag）。可换条链接或稍后重试。")
                }
            }
        }
        return when {
            KuaishouExtractor.matches(url) -> KuaishouExtractor.extract(url)
            BilibiliExtractor.matches(url) -> BilibiliExtractor.extract(url)
            YoutubeExtractor.matches(url) -> YoutubeExtractor.extract(url)
            else -> GenericExtractor.extract(url)
        }
    }

    /** 用户点屏幕空白处：结果大框立即消失。进行中的导入不受影响（胶囊继续显示）。 */
    fun dismiss() {
        if (_status.value is Status.Done || _status.value is Status.Failed) {
            generation++
            resetJob?.cancel()
            _status.value = Status.Idle
        }
    }

    private fun scheduleReset(delayMs: Long) {
        val gen = generation
        resetJob?.cancel()
        resetJob = scope.launch {
            delay(delayMs)
            if (generation == gen && _status.value !is Status.Working) {
                _status.value = Status.Idle
            }
        }
    }

    private fun readDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (e: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * 从本地媒体文件量出**显示宽高比**（w/h）：METADATA_KEY_VIDEO_WIDTH/HEIGHT 是编码
     * 朝向的宽高，竖拍手机视频常带 90/270 旋转 —— 比例必须按显示方向换算。
     * 拿不到（纯音频/异常）返回 null。
     */
    private fun readVideoDisplayAspect(file: File): Float? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: return null
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: return null
            if (w <= 0 || h <= 0) return null
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val (dw, dh) = if (rotation == 90 || rotation == 270) h to w else w to h
            if (dw <= 0 || dh <= 0) null else dw.toFloat() / dh.toFloat()
        } catch (e: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun sanitize(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|#\\n\\r\\t]"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
}
