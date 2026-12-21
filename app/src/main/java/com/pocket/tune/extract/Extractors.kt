package com.pocket.tune.extract

import org.json.JSONArray
import org.json.JSONObject

/**
 * 解析结果：一条可直接下载的媒体（本机解析，不经过任何自建服务器）。
 *
 * @param audioOnly true = 纯音频流（m4a/mp3，B 站/YouTube 的单独音轨）；
 *                  false = 视频容器（播放器只播音频轨，封面用平台默认封面，不截第一帧）。
 */
internal data class ResolvedMedia(
    val title: String,
    val author: String?,
    val coverUrl: String?,
    val mediaUrl: String,
    val referer: String?,
    val audioOnly: Boolean,
    val ext: String,
    /** 下载媒体时使用的 UA（个别平台校验，比如 YouTube 的直链）。 */
    val userAgent: String = Http.UA_MOBILE,
    /**
     * 2026-11-07 用户（视频窗口比例预解析）：解析链接阶段就从平台数据里提取的
     * 视频显示宽/高（已按显示方向）。0 = 平台没给，导入时会从下载好的文件里兜底量。
     */
    val videoWidth: Int = 0,
    val videoHeight: Int = 0
) {
    /** 平台宽高齐全时的显示宽高比（w/h）；缺任一边返回 null（导入侧会从文件兜底量）。 */
    fun aspectRatio(): Float? =
        if (videoWidth > 0 && videoHeight > 0) videoWidth.toFloat() / videoHeight.toFloat() else null
}

// ---------- 通用小工具 ----------

internal fun hostOf(url: String): String =
    runCatching { java.net.URI(url.trim()).host?.lowercase() ?: "" }.getOrDefault("")

internal fun cleanWatermarkUrl(url: String?): String? {
    if (url.isNullOrBlank()) return null
    var u = url.replace("watermark=1", "watermark=0")
        .replace("playwm", "play")
    u = u.replace(Regex("""~tplv-dy-[a-z0-9_-]*watermark[a-z0-9_-]*\.[a-z0-9]+"""), "")
        .replace(Regex("""~tplv-dy-[a-z0-9_-]*watermark[a-z0-9_-]*"""), "")
        .replace(Regex("""[?&]watermark=[^&]+"""), "")
    return u
}

/** 从分享文案里抠出第一条链接（带/不带 https:// 都认；去掉尾随中英文标点）。 */
internal fun firstUrlIn(text: String): String? {
    Regex("""https?://[^\s"'<>（）()【】\[\]，。；！？、]+""").find(text)?.let {
        return stripTrailing(it.value)
    }
    Regex(
        """(?:v\.douyin\.com|www\.douyin\.com|v\.kuaishou\.com|www\.kuaishou\.com|b23\.tv|""" +
            """youtu\.be|www\.youtube\.com|youtube\.com|www\.bilibili\.com|bilibili\.com)[/?#][^\s"'<>（）()【】\[\]，。；！？、]*"""
    ).find(text)?.let { return "https://" + stripTrailing(it.value) }
    return null
}

private fun stripTrailing(url: String): String =
    url.trimEnd('.', ',', ';', ':', '!', '?', '，', '。', '；', '！', '？', '、', ')', '）', ']', '】', '】')

/** 从 HTML 里抠出 marker 之后的第一个完整 JSON 对象（花括号配平，能正确处理字符串里的括号）。 */
internal fun extractJsonObjectAfter(html: String, marker: String): String? {
    val at = html.indexOf(marker)
    if (at < 0) return null
    val start = html.indexOf('{', at)
    if (start < 0) return null
    var depth = 0
    var inString = false
    var escaped = false
    for (i in start until html.length) {
        val c = html[i]
        if (inString) {
            when {
                escaped -> escaped = false
                c == '\\' -> escaped = true
                c == '"' -> inString = false
            }
        } else {
            when (c) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return html.substring(start, i + 1)
                }
            }
        }
    }
    return null
}

/** JSON 字符串值里的 \uXXXX、\/ 等转义还原（正则从 HTML 里抠裸字符串时用）。 */
internal fun unescapeJsonString(s: String): String =
    Regex("""\\u([0-9a-fA-F]{4})""").replace(s) { m ->
        m.groupValues[1].toInt(16).toChar().toString()
    }.replace("\\/", "/").replace("\\\"", "\"").replace("\\\\", "\\")

private fun JSONArray.firstNonBlankString(): String? {
    for (i in 0 until length()) {
        val s = optString(i)
        if (s.isNotBlank()) return s
    }
    return null
}

/** 在任意 JSON 树里找第一个含指定 key 的对象（快手 INIT_STATE 路径名不定，用它兜底）。 */
internal fun findObjectWithKey(node: Any?, key: String): JSONObject? {
    when (node) {
        is JSONObject -> {
            if (node.has(key)) return node
            for (k in node.keys()) {
                findObjectWithKey(node.opt(k), key)?.let { return it }
            }
        }
        is JSONArray -> {
            for (i in 0 until node.length()) {
                findObjectWithKey(node.opt(i), key)?.let { return it }
            }
        }
    }
    return null
}

// ---------- 抖音 ----------

internal object DouyinExtractor {

    /** 桌面 UA：www 页对移动 UA 风控时换它再试一次。 */
    private const val DESKTOP_UA: String =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/126.0.0.0 Safari/537.36"

    fun matches(url: String): Boolean {
        val h = hostOf(url)
        return h == "douyin.com" || h.endsWith(".douyin.com") || h == "iesdouyin.com" || h.endsWith(".iesdouyin.com")
    }

    fun extract(link: String): ResolvedMedia {
        var url = link.trim()
        var initialBody: String? = null
        if (hostOf(url).startsWith("v.")) {
            // 短链跟随重定向；使用 UA_WECHAT_IOS 伪装成微信 iOS 客户端，抖音落地页直接走移动端 H5 SSR 模式
            val res = runCatching {
                Http.getText(url, userAgent = Http.UA_WECHAT_IOS, referer = "https://www.douyin.com/")
            }.getOrNull()
            if (res != null) {
                url = res.finalUrl
                initialBody = res.body
            }
        }

        val awemeId = extractAwemeId(url)
        // 优先检查短链重定向响应体内联的 SSR 数据（极速模式，1 次网络请求 < 0.5s 秒解）
        if (!initialBody.isNullOrBlank()) {
            mediaFromRouterData(initialBody, awemeId)?.let { return it }
            mediaFromRenderData(initialBody, awemeId)?.let { return it }
            mediaFromRawJsonText(initialBody, awemeId)?.let { return it }
        }

        val id = awemeId
            ?: error("没找到抖音视频 ID，请直接复制视频或图集的分享链接")
        // 候选页：① 短链落地页原样；② 图集/视频标准分享页；③ iesdouyin 备用页
        val candidates = mutableListOf<String>()
        if (url.contains("/share/video/") || url.contains("/share/note/") || url.contains("/note/")) candidates.add(url)
        candidates.add("https://www.iesdouyin.com/share/note/$id/?region=CN&from_ssr=1")
        candidates.add("https://www.iesdouyin.com/share/video/$id/?region=CN&from_ssr=1")
        for (cand in candidates) {
            val page = runCatching {
                Http.getText(cand, userAgent = Http.UA_WECHAT_IOS, referer = "https://www.douyin.com/")
            }.getOrNull() ?: continue
            mediaFromRouterData(page.body, id)?.let { return it }
            mediaFromRenderData(page.body, id)?.let { return it }
            mediaFromRawJsonText(page.body, id)?.let { return it }
        }
        // 候选页③：旧版 iteminfo 接口（部分网络下分享页被拦，这个接口仍放行；返回纯 JSON）
        runCatching {
            Http.getText(
                "https://www.iesdouyin.com/web/api/v2/aweme/iteminfo/?item_ids=$id",
                userAgent = Http.UA_WECHAT_IOS,
                referer = "https://www.douyin.com/"
            )
        }.getOrNull()?.let { page ->
            mediaFromRawJsonText(page.body, id)?.let { return it }
        }
        // 候选页④：网页版详情页（note 页面或 video 页面）。
        // 先移动 UA；拿不到再换桌面 UA 试一次。
        for (ura in listOf(Http.UA_WECHAT_IOS, Http.UA_MOBILE, DESKTOP_UA)) {
            val urlsToTry = if (url.contains("/note/")) {
                listOf("https://www.douyin.com/note/$id", "https://www.douyin.com/video/$id")
            } else {
                listOf("https://www.douyin.com/video/$id", "https://www.douyin.com/note/$id")
            }
            for (dest in urlsToTry) {
                val found = runCatching {
                    val page = Http.getText(
                        dest,
                        userAgent = ura,
                        referer = "https://www.douyin.com/"
                    )
                    mediaFromRenderData(page.body, id)
                        ?: mediaFromRouterData(page.body, id)
                        ?: mediaFromRawJsonText(page.body, id)
                }.getOrNull()
                if (found != null) return found
            }
        }
        error(
            "抖音解析失败：没有取到音视频数据（作品可能被删/私密，或平台风控拦截）。" +
                "可稍后重试，或换一条链接试试。"
        )
    }

    /** 尽力拿 awemeId：短链先跟一次重定向；拿不到返回 null（WebView 兜底仍可直接加载原链）。 */
    internal fun awemeIdOf(link: String): String? {
        val url = link.trim()
        if (hostOf(url).startsWith("v.")) {
            val resolved = runCatching {
                Http.getText(url, userAgent = Http.UA_WECHAT_IOS, referer = "https://www.douyin.com/", timeoutMs = 4_000).finalUrl
            }.getOrNull()
            return resolved?.let { extractAwemeId(it) }
        }
        return extractAwemeId(url)
    }

    /**
     * 从整页 HTML（或 WebView 直接返回的 JSON 文本）解析 SSR 数据 window._ROUTER_DATA。
     * HTTP 直连与 WebView 兜底共用这一套解析；任何一步不满足都返回 null（不抛异常），
     * 图集作品的明确提示由 [routerDataIsNoteOnly] 负责。
     *
     * @param targetId 已解析出的目标作品 id；已知时只接受 aweme_id 命中的作品，
     *                 分享页/详情页里混入的推荐流、作者作品流一概不认。
     */
    internal fun mediaFromRouterData(page: String, targetId: String? = null): ResolvedMedia? {
        val json = routerDataJson(page) ?: return null
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val loader = root.optJSONObject("loaderData") ?: return null
        val item = findVideoItem(loader, targetId) ?: return null
        return runCatching { buildMedia(item) }.getOrNull()
    }

    /** 解析 HTML 内嵌的 <script id="RENDER_DATA">（通常为 URL 编码的 JSON 树）。 */
    internal fun mediaFromRenderData(html: String, targetId: String? = null): ResolvedMedia? {
        val render = Regex("""<script[^>]*id=["']RENDER_DATA["'][^>]*>([^<]+)</script>""")
            .find(html)?.groupValues?.get(1) ?: return null
        val decoded = runCatching { java.net.URLDecoder.decode(render, "UTF-8") }.getOrDefault(render)
        return mediaFromRawJsonText(decoded, targetId)
            ?: runCatching {
                val root = JSONObject(decoded)
                findVideoItem(root, targetId)?.let { buildMedia(it) }
            }.getOrNull()
    }

    /** 兼容旧代码，图集现已完整支持解析提取音频与封面。 */
    internal fun routerDataIsNoteOnly(page: String): Boolean = false

    /**
     * 整段文本里直接抠音视频要素（RENDER_DATA / 内联 JSON / WebView 抓包共用）。
     *
     * @param targetId 已知目标作品 id 时：只在包含该 aweme_id 的作品对象范围内取字段。
     *                 分享页会同时抓到推荐流/作者作品流（实测 www 详情页会请求
     *                 aweme/post 与 aweme/related），裸取"全文第一个"必然串台。
     */
    internal fun mediaFromRawJsonText(text: String, targetId: String? = null): ResolvedMedia? {
        if (targetId == null) return buildMediaFromRawJson(text)
        // ① 先把目标作品对象原文裁出来，再喂裸正则（字段保证来自同一个作品）
        scopedItemJson(text, targetId)?.let { scope ->
            buildMediaFromRawJson(scope)?.let { return it }
        }
        // ② 结构化兜底：抓包响应通常是纯 JSON（iteminfo / aweme/detail），直接解析取命中目标的作品
        return runCatching {
            val root = JSONObject(text)
            val detail = root.optJSONObject("aweme_detail")
                ?: root.optJSONObject("aweme_detail_v2")
            if (detail != null && itemMatchesId(detail, targetId)) return buildMedia(detail)
            val list = root.optJSONArray("item_list") ?: root.optJSONArray("aweme_list")
            if (list != null) {
                for (i in 0 until list.length()) {
                    val entry = list.optJSONObject(i)
                    if (entry != null && itemMatchesId(entry, targetId)) return buildMedia(entry)
                }
            }
            null
        }.getOrNull()
    }

    /** 作品 id 归属校验：aweme_id / id / item_id 任一字段命中目标即为目标作品。 */
    private fun itemMatchesId(item: JSONObject, targetId: String): Boolean =
        item.optString("aweme_id") == targetId ||
            item.optString("id") == targetId ||
            item.optString("item_id") == targetId

    /**
     * 在整段文本里定位包含目标 aweme_id 的「作品对象」原文片段（花括号配平裁出）。
     * 找到的片段必须同时含媒体要素才算有效；否则继续找下一个同名 id 出现点。
     */
    private fun scopedItemJson(text: String, targetId: String): String? {
        val idPat = Regex("\"aweme_id\"\\s*:\\s*\"$targetId\"")
        var from = 0
        while (true) {
            val m = idPat.find(text, from) ?: return null
            val bounds = enclosingObjectBounds(text, m.range.first)
            if (bounds != null) {
                val scope = text.substring(bounds.first, bounds.second + 1)
                if (scope.contains("\"images\"") || scope.contains("\"play_addr\"") ||
                    scope.contains("\"music\"") || scope.contains("\"play_url\"") ||
                    scope.contains("\"playApi\"") || scope.contains("\"bit_rate\"")
                ) {
                    return scope
                }
            }
            from = m.range.last + 1
        }
    }

    /** 给定 JSON 内部某处下标，找出包裹它的最近一层对象的起止下标（含花括号本身）。 */
    private fun enclosingObjectBounds(text: String, innerIndex: Int): Pair<Int, Int>? {
        // 向后找最近的未配平 '{'（反向扫描时按引号边界进出字符串状态）
        var start = -1
        var depth = 0
        var i = innerIndex
        var inString = false
        while (i >= 0) {
            val c = text[i]
            if (inString) {
                if (c == '"') {
                    var bs = 0
                    var j = i - 1
                    while (j >= 0 && text[j] == '\\') {
                        bs++
                        j--
                    }
                    if (bs % 2 == 0) inString = false
                }
            } else {
                when (c) {
                    '"' -> inString = true
                    '}' -> depth++
                    '{' -> {
                        if (depth == 0) {
                            start = i
                            break
                        }
                        depth--
                    }
                }
            }
            i--
        }
        if (start < 0) return null
        // 从起点向前花括号配平找收尾 '}'（字符串内花括号不影响配平）
        var d = 0
        var k = start
        var s = false
        while (k < text.length) {
            val c = text[k]
            if (s) {
                when (c) {
                    '\\' -> k++
                    '"' -> s = false
                }
            } else {
                when (c) {
                    '"' -> s = true
                    '{' -> d++
                    '}' -> {
                        d--
                        if (d == 0) return start to k
                    }
                }
            }
            k++
        }
        return null
    }

    /** 页面里的 _ROUTER_DATA JSON：HTML 里的 marker 抓取，或 WebView 直接给的 JSON 文本。 */
    private fun routerDataJson(page: String): String? {
        if (page.trimStart().startsWith("{") && page.contains("\"loaderData\"")) {
            return page.trim()
        }
        return extractJsonObjectAfter(page, "window._ROUTER_DATA")
            ?: extractJsonObjectAfter(page, "_ROUTER_DATA")
    }

    /** 提取图集或实况中的第一张图片作为封面（优先无水印原图 download_url_list / url_list） */
    private fun extractFirstImageUrl(images: JSONArray?): String? {
        if (images == null || images.length() == 0) return null
        val first = images.optJSONObject(0) ?: return null
        // 优先下载级无水印原图直链
        first.optJSONArray("download_url_list")?.firstNonBlankString()?.let { return cleanWatermarkUrl(it) }
        first.optJSONArray("url_list")?.firstNonBlankString()?.let { return cleanWatermarkUrl(it) }
        first.optJSONObject("origin_cover")?.optJSONArray("url_list")?.firstNonBlankString()?.let { return cleanWatermarkUrl(it) }
        first.optJSONObject("display_image")?.optJSONArray("url_list")?.firstNonBlankString()?.let { return cleanWatermarkUrl(it) }
        first.optString("url").takeIf { it.startsWith("http") }?.let { return cleanWatermarkUrl(it) }
        return null
    }

    /** 整段文本里直接抠音视频要素（RENDER_DATA / 内联 JSON 兜底用）。 */
    private fun buildMediaFromRawJson(text: String): ResolvedMedia? {
        val playAddr = Regex(""""play_addr"\s*:\s*\{[^}]*?"url_list"\s*:\s*\[\s*"([^"]+)"""")
            .find(text)?.groupValues?.get(1)?.let(::unescapeJsonString)
        val playApi = Regex(""""playApi"\s*:\s*"(//[^"]+)"""")
            .find(text)?.groupValues?.get(1)?.let(::unescapeJsonString)
            ?.let { "https:" + it.replace("watermark=1", "watermark=0") }

        val musicPlay = Regex(""""music"\s*:\s*\{[\s\S]*?"play_url"\s*:\s*\{[\s\S]*?"url_list"\s*:\s*\[\s*"([^"]+)"""")
            .find(text)?.groupValues?.get(1)?.let(::unescapeJsonString)
            ?: Regex(""""music_url"\s*:\s*"([^"]+)"""")
            .find(text)?.groupValues?.get(1)?.let(::unescapeJsonString)

        // 创作者上传发布时选定的默认展示封面（信息流/列表看到的作品封面）
        val authorCover = Regex(""""origin_cover"\s*:\s*\{[^}]*?"url_list"\s*:\s*\[\s*"([^"]+)"""").find(text)?.groupValues?.get(1)?.let(::unescapeJsonString)
            ?: Regex(""""cover"\s*:\s*\{[^}]*?"url_list"\s*:\s*\[\s*"([^"]+)"""").find(text)?.groupValues?.get(1)?.let(::unescapeJsonString)
            ?: Regex(""""dynamic_cover"\s*:\s*\{[^}]*?"url_list"\s*:\s*\[\s*"([^"]+)"""").find(text)?.groupValues?.get(1)?.let(::unescapeJsonString)
            ?: Regex(""""poster"\s*:\s*"([^"]+)"""").find(text)?.groupValues?.get(1)?.let(::unescapeJsonString)
            ?: Regex(""""share_cover"\s*:\s*\{[^}]*?"url_list"\s*:\s*\[\s*"([^"]+)"""").find(text)?.groupValues?.get(1)?.let(::unescapeJsonString)

        // 图文/壁纸作品：优先提取 images 内无水印原图下载链接（download_url_list / url_list），杜绝水印封面
        val firstImage = Regex(""""images"\s*:\s*\[\s*\{[\s\S]*?"download_url_list"\s*:\s*\[\s*"([^"]+)"""")
            .find(text)?.groupValues?.get(1)?.let(::unescapeJsonString)
            ?: Regex(""""images"\s*:\s*\[\s*\{[\s\S]*?"url_list"\s*:\s*\[\s*"([^"]+)"""")
                .find(text)?.groupValues?.get(1)?.let(::unescapeJsonString)

        val cover = (if (firstImage != null) firstImage else authorCover)
            ?: authorCover
            ?: firstImage
            ?: Regex(""""cover_large"\s*:\s*\{[^}]*?"url_list"\s*:\s*\[\s*"([^"]+)"""").find(text)?.groupValues?.get(1)?.let(::unescapeJsonString)

        val desc = Regex(""""desc"\s*:\s*"((?:[^"\\]|\\.)*)"""")
            .find(text)?.groupValues?.get(1)?.let(::unescapeJsonString)
            ?.replace(Regex("[\\r\\n]+"), " ")?.trim()
        val nick = Regex(""""nickname"\s*:\s*"((?:[^"\\]|\\.)*)"""")
            .find(text)?.groupValues?.get(1)?.let(::unescapeJsonString)

        val play = playAddr ?: playApi
        // 如果是图集作品（含 images）且有音乐：优先提取音乐
        if (firstImage != null && musicPlay != null && musicPlay.startsWith("http")) {
            return ResolvedMedia(
                title = desc?.ifBlank { "抖音作品" } ?: "抖音作品",
                author = nick?.takeIf { it.isNotBlank() },
                coverUrl = cover,
                mediaUrl = musicPlay,
                referer = "https://www.douyin.com/",
                audioOnly = true,
                ext = "mp3"
            )
        }

        if (play != null && play.startsWith("http")) {
            return ResolvedMedia(
                title = desc?.ifBlank { "抖音视频" } ?: "抖音视频",
                author = nick?.takeIf { it.isNotBlank() },
                coverUrl = cover,
                mediaUrl = play.replace("playwm", "play").replace("watermark=1", "watermark=0"),
                referer = "https://www.douyin.com/",
                audioOnly = false,
                ext = "mp4"
            )
        }

        if (musicPlay != null && musicPlay.startsWith("http")) {
            return ResolvedMedia(
                title = desc?.ifBlank { "抖音作品" } ?: "抖音作品",
                author = nick?.takeIf { it.isNotBlank() },
                coverUrl = cover,
                mediaUrl = musicPlay,
                referer = "https://www.douyin.com/",
                audioOnly = true,
                ext = "mp3"
            )
        }
        return null
    }

    /**
     * 锁定最高码率（1080P/原画）：
     * 优先遍历 bit_rate 数组挑选 bit_rate 最大值的流直链；兜底选择 play_addr / play_addr_h264。
     */
    private fun extractBestPlayUrl(video: JSONObject): String? {
        val bitRateArray = video.optJSONArray("bit_rate")
        if (bitRateArray != null && bitRateArray.length() > 0) {
            var maxBitRate = -1L
            var bestUrl: String? = null
            for (i in 0 until bitRateArray.length()) {
                val streamObj = bitRateArray.optJSONObject(i) ?: continue
                val br = streamObj.optLong("bit_rate", -1L)
                val url = streamObj.optJSONObject("play_addr")?.optJSONArray("url_list")?.firstNonBlankString()
                    ?: streamObj.optJSONObject("play_addr_h264")?.optJSONArray("url_list")?.firstNonBlankString()
                if (url != null) {
                    if (br > maxBitRate || bestUrl == null) {
                        maxBitRate = br
                        bestUrl = url
                    }
                }
            }
            if (bestUrl != null) return bestUrl
        }
        return video.optJSONObject("play_addr")?.optJSONArray("url_list")?.firstNonBlankString()
            ?: video.optJSONObject("play_addr_h264")?.optJSONArray("url_list")?.firstNonBlankString()
            ?: video.optJSONObject("play_addr_265")?.optJSONArray("url_list")?.firstNonBlankString()
    }

    private fun buildMedia(item: JSONObject): ResolvedMedia {
        val title = item.optString("desc")
            .replace(Regex("[\\r\\n]+"), " ")
            .trim()
            .ifBlank {
                item.optJSONObject("music")?.optString("title")
                    ?.takeIf { it.isNotBlank() } ?: "抖音作品"
            }
        val author = item.optJSONObject("author")
            ?.optString("nickname")
            ?.takeIf { it.isNotBlank() }
            ?: item.optJSONObject("music")?.optString("author")?.takeIf { it.isNotBlank() }

        val images = item.optJSONArray("images")
        val firstImage = extractFirstImageUrl(images)

        val video = item.optJSONObject("video")
        // 创作者上传发布时选定的默认展示封面（信息流/列表看到的作品封面，最高优先级）
        val authorCover = video?.optJSONObject("origin_cover")?.optJSONArray("url_list")?.firstNonBlankString()
            ?: video?.optJSONObject("cover")?.optJSONArray("url_list")?.firstNonBlankString()
            ?: video?.optJSONObject("dynamic_cover")?.optJSONArray("url_list")?.firstNonBlankString()
            ?: item.optJSONObject("origin_cover")?.optJSONArray("url_list")?.firstNonBlankString()
            ?: item.optJSONObject("cover")?.optJSONArray("url_list")?.firstNonBlankString()
            ?: item.optJSONObject("share_info")?.optJSONObject("share_cover")?.optJSONArray("url_list")?.firstNonBlankString()
            ?: item.optJSONObject("share_info")?.optJSONArray("cover_url")?.firstNonBlankString()

        // 如果是图集/纯图/壁纸（images 存在）：优先取无水印原图 firstImage，杜绝带水印的封面
        val cover = if (images != null && images.length() > 0 && firstImage != null) {
            firstImage
        } else {
            authorCover ?: firstImage
        } ?: item.optJSONObject("music")?.optJSONObject("cover_large")?.optJSONArray("url_list")?.firstNonBlankString()
            ?: item.optJSONObject("music")?.optJSONObject("cover_medium")?.optJSONArray("url_list")?.firstNonBlankString()
            ?: item.optJSONObject("music")?.optJSONObject("cover_thumb")?.optJSONArray("url_list")?.firstNonBlankString()

        val videoPlay = video?.let { extractBestPlayUrl(it) }
        // 2026-11-07：视频显示宽高（平台数据已按显示方向给出，竖屏视频 height > width）。
        // 图集/纯音频作品没有视频轨，保持 0。导入侧拿不到时会从文件本身兜底量。
        val videoW = video?.optInt("width", 0)?.takeIf { it > 0 } ?: 0
        val videoH = video?.optInt("height", 0)?.takeIf { it > 0 } ?: 0

        val musicObj = item.optJSONObject("music")
        val musicPlay = musicObj?.optJSONObject("play_url")?.optJSONArray("url_list")?.firstNonBlankString()
            ?: musicObj?.optJSONArray("url_list")?.firstNonBlankString()
            ?: musicObj?.optString("play_url")?.takeIf { it.startsWith("http") }
            ?: item.optJSONObject("audio")?.optJSONObject("play_addr")?.optJSONArray("url_list")?.firstNonBlankString()

        // 如果是图集/纯图，或者没有视频流但有背景音乐：提取第一张图作为封面，提取音乐为音频
        if (images != null && images.length() > 0) {
            if (musicPlay != null) {
                return ResolvedMedia(
                    title = title,
                    author = author,
                    coverUrl = cover,
                    mediaUrl = musicPlay,
                    referer = "https://www.douyin.com/",
                    audioOnly = true,
                    ext = "mp3"
                )
            } else if (videoPlay != null) {
                // 部分动图/实况带短视频流
                return ResolvedMedia(
                    title = title,
                    author = author,
                    coverUrl = cover,
                    mediaUrl = videoPlay.replace("playwm", "play").replace("watermark=1", "watermark=0"),
                    referer = "https://www.douyin.com/",
                    audioOnly = false,
                    ext = "mp4",
                    videoWidth = videoW,
                    videoHeight = videoH
                )
            }
        }

        // 常规视频或实况（优先带视频流）
        if (videoPlay != null) {
            return ResolvedMedia(
                title = title,
                author = author,
                coverUrl = cover,
                mediaUrl = videoPlay.replace("playwm", "play").replace("watermark=1", "watermark=0"),
                referer = "https://www.douyin.com/",
                audioOnly = false,
                ext = "mp4",
                videoWidth = videoW,
                videoHeight = videoH
            )
        }

        // 纯音频或实况作品兜底
        if (musicPlay != null) {
            return ResolvedMedia(
                title = title,
                author = author,
                coverUrl = cover,
                mediaUrl = musicPlay,
                referer = "https://www.douyin.com/",
                audioOnly = true,
                ext = "mp3"
            )
        }

        error("抖音数据里没有可提取的音视频播放地址")
    }

    private fun extractAwemeId(url: String): String? {
        Regex("/(?:video|note)/(\\d{15,25})").find(url)?.let { return it.groupValues[1] }
        Regex("[?&]modal_id=(\\d{15,25})").find(url)?.let { return it.groupValues[1] }
        Regex("/(\\d{15,25})(?:/|$)").find(url)?.let { return it.groupValues[1] }
        return null
    }

    /**
     * loaderData 里找目标作品对象。
     * @param targetId 已知时只取 aweme_id 命中的作品——分享页/详情页的 loaderData 可能
     *                 混有推荐流、作者作品流（实测 PC 详情页会同时请求 aweme/post 与
     *                 aweme/related），无校验地取 item_list[0] 会抓到别的作品。
     */
    private fun findVideoItem(loader: JSONObject, targetId: String?): JSONObject? {
        for (key in loader.keys()) {
            val page = loader.optJSONObject(key) ?: continue
            for (infoKey in listOf("videoInfoRes", "videoInfo", "noteInfoRes", "noteInfo", "aweme_detail", "awemeDetail")) {
                val info = page.opt(infoKey) ?: continue
                if (info is JSONObject) {
                    val list = info.optJSONArray("item_list") ?: info.optJSONArray("aweme_list")
                    if (list != null && list.length() > 0) {
                        if (targetId != null) {
                            for (i in 0 until list.length()) {
                                val entry = list.optJSONObject(i)
                                if (entry != null && itemMatchesId(entry, targetId)) return entry
                            }
                        } else {
                            list.optJSONObject(0)?.let { return it }
                        }
                    }
                    if (info.has("video") || info.has("images") || info.has("music")) {
                        if (targetId == null || itemMatchesId(info, targetId)) return info
                    }
                }
            }
        }
        val holder = findObjectWithKey(loader, "item_list")
        if (holder != null) {
            val list = holder.optJSONArray("item_list")
            if (list != null && list.length() > 0) {
                if (targetId != null) {
                    for (i in 0 until list.length()) {
                        val entry = list.optJSONObject(i)
                        if (entry != null && itemMatchesId(entry, targetId)) return entry
                    }
                } else {
                    list.optJSONObject(0)?.let { return it }
                }
            }
        }
        if (targetId != null) {
            // 以下兜底对象（裸 video / images / music）带不上作品 id，无法校验归属，
            // 已知目标 id 时宁可放弃也不能抓错作品。
            return null
        }
        val videoHolder = findObjectWithKey(loader, "video")
        if (videoHolder != null && (videoHolder.has("play_addr") || videoHolder.has("bit_rate"))) {
            return videoHolder
        }
        val imagesHolder = findObjectWithKey(loader, "images")
        if (imagesHolder != null) {
            return imagesHolder
        }
        val musicHolder = findObjectWithKey(loader, "music")
        if (musicHolder != null && musicHolder.has("play_url")) {
            return musicHolder
        }
        return null
    }
}

// ---------- 快手 ----------

internal object KuaishouExtractor {

    private val photoIdRegex = Regex("/(?:short-video|fw/photo|photo|f)/([A-Za-z0-9_-]{6,})")

    fun matches(url: String): Boolean {
        val h = hostOf(url)
        return listOf("kuaishou.com", "gifshow.com", "chenzhongtech.com")
            .any { h == it || h.endsWith(".$it") }
    }

    fun extract(link: String): ResolvedMedia {
        var url = link.trim()
        var initialBody: String? = null
        var photoId = photoIdRegex.find(url)?.groupValues?.get(1)
        if (photoId == null) {
            // 短链（v.kuaishou.com/xxxx）或未知格式 → 跟随重定向拿落地页及源码
            val res = runCatching {
                Http.getText(url, userAgent = Http.UA_MOBILE, referer = "https://www.kuaishou.com/")
            }.getOrNull()
            if (res != null) {
                url = res.finalUrl
                initialBody = res.body
                photoId = photoIdRegex.find(url)?.groupValues?.get(1)
            }
        }
        // 如果重定向响应体直接包含了视频数据，0.3s 秒解，无需发第二次请求！
        if (!initialBody.isNullOrBlank()) {
            parseFromHtml(initialBody)?.let { return it }
        }

        val id = photoId ?: error("没找到快手视频 ID，请直接复制视频的分享链接")
        // 移动端 UA 的 www 页面自带完整数据（mainMvUrls/coverUrls/caption）；失败再试 gifshow
        val pages = listOf(
            "https://www.kuaishou.com/short-video/$id",
            "https://m.gifshow.com/fw/photo/$id"
        )
        for (p in pages) {
            val html = runCatching {
                Http.getText(p, userAgent = Http.UA_MOBILE, referer = "https://www.kuaishou.com/")
            }.getOrNull()?.body ?: continue
            parseFromHtml(html)?.let { return it }
        }
        error("快手解析失败：页面没有返回视频数据（可能走了代理/VPN 或被风控，可切换网络重试）")
    }

    /** 从页面 HTML 里提取播放地址（多路线，全部纯本地解析，支持视频与图集动图）。 */
    private fun parseFromHtml(html: String): ResolvedMedia? {
        // 主路线：页面内联 JSON 的 mainMvUrls（移动 UA 返回）
        Regex(""""mainMvUrls"\s*:\s*\[\s*\{[^}]*?"url"\s*:\s*"([^"]+)"""")
            .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)?.let { media ->
                val cover = Regex(""""coverUrls"\s*:\s*\[\s*\{[^}]*?"url"\s*:\s*"([^"]+)"""")
                    .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)
                    ?: Regex(""""imageUrls"\s*:\s*\[\s*\{[^}]*?"url"\s*:\s*"([^"]+)"""")
                    .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)
                val caption = Regex(""""caption"\s*:\s*"((?:[^"\\]|\\.)*)"""")
                    .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)
                    ?.replace(Regex("[\\r\\n]+"), " ")?.trim()
                val user = Regex(""""userName"\s*:\s*"((?:[^"\\]|\\.)*)"""")
                    .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)
                return ResolvedMedia(
                    title = caption?.ifBlank { "快手视频" } ?: "快手视频",
                    author = user?.takeIf { it.isNotBlank() },
                    coverUrl = cover,
                    mediaUrl = media,
                    referer = "https://www.kuaishou.com/",
                    audioOnly = false,
                    ext = "mp4"
                )
            }

        // 路线二：图集/动图作品音频与封面提取
        val audioUrl = Regex(""""(?:audioUrls|musicUrl|audioUrl|bgmUrl)"\s*:\s*\[\s*\{[^}]*?"url"\s*:\s*"([^"]+)"""")
            .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)
            ?: Regex(""""(?:audioUrl|musicUrl|bgmUrl)"\s*:\s*"([^"]+)"""")
            .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)
            ?: Regex(""""soundTrack"\s*:\s*\{[\s\S]*?"audioUrl"\s*:\s*"([^"]+)"""")
            .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)

        // 快手：图文/壁纸优先提取无水印原图 imageUrls，兜底才取带水印的 coverUrls
        val atlasCover = Regex(""""imageUrls"\s*:\s*\[\s*\{[^}]*?"url"\s*:\s*"([^"]+)"""")
            .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)
            ?: Regex(""""imageUrls"\s*:\s*\[\s*"([^"]+)"""")
            .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)
            ?: Regex(""""coverUrls"\s*:\s*\[\s*\{[^}]*?"url"\s*:\s*"([^"]+)"""")
            .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)
            ?: Regex(""""coverUrl"\s*:\s*"([^"]+)"""")
            .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)
            ?: Regex(""""poster"\s*:\s*"([^"]+)"""")
            .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)

        if (audioUrl != null && audioUrl.startsWith("http")) {
            val caption = Regex(""""caption"\s*:\s*"((?:[^"\\]|\\.)*)"""")
                .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)
                ?.replace(Regex("[\\r\\n]+"), " ")?.trim()
            val user = Regex(""""userName"\s*:\s*"((?:[^"\\]|\\.)*)"""")
                .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)
            return ResolvedMedia(
                title = caption?.ifBlank { "快手作品" } ?: "快手作品",
                author = user?.takeIf { it.isNotBlank() },
                coverUrl = atlasCover,
                mediaUrl = audioUrl,
                referer = "https://www.kuaishou.com/",
                audioOnly = true,
                ext = "mp3"
            )
        }

        // 兜底一：服务端渲染的 __APOLLO_STATE__
        val apollo = extractJsonObjectAfter(html, "__APOLLO_STATE__")
        if (apollo != null) {
            val root = runCatching { JSONObject(apollo) }.getOrNull()
            if (root != null) {
                for (key in root.keys()) {
                    if (!key.startsWith("VisionVideoDetailPhoto")) continue
                    val o = root.optJSONObject(key) ?: continue
                    val photo = o.optString("photoUrl").takeIf { it.startsWith("http") }
                        ?: o.optString("musicUrl").takeIf { it.startsWith("http") }
                        ?: o.optString("audioUrl").takeIf { it.startsWith("http") }
                        ?: continue
                    val isAudio = !photo.contains(".mp4")
                    return ResolvedMedia(
                        title = o.optString("caption").ifBlank { "快手作品" },
                        author = null,
                        coverUrl = o.optString("coverUrl").takeIf { it.startsWith("http") },
                        mediaUrl = photo,
                        referer = "https://www.kuaishou.com/",
                        audioOnly = isAudio,
                        ext = if (isAudio) "mp3" else "mp4"
                    )
                }
            }
        }
        // 兜底二：INIT_STATE 是合法 JSON 的页面版本 → JSON 树里找 mainMvUrls / audioUrls
        val stateJson = extractJsonObjectAfter(html, "window.INIT_STATE")
            ?: extractJsonObjectAfter(html, "window.__INITIAL_STATE__")
        if (stateJson != null) {
            runCatching { mediaFromState(stateJson) }.getOrNull()?.let { return it }
        }
        // 兜底三：photoUrl / coverUrl / caption 内联正则
        val photo = Regex(""""photoUrl"\s*:\s*"((?:[^"\\]|\\.)+)"""")
            .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)
        if (photo != null && photo.startsWith("http")) {
            val cover = Regex(""""coverUrl"\s*:\s*"((?:[^"\\]|\\.)+)"""")
                .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)
            val caption = Regex(""""caption"\s*:\s*"((?:[^"\\]|\\.)+)"""")
                .find(html)?.groupValues?.get(1)?.let(::unescapeJsonString)
            return ResolvedMedia(
                title = caption?.ifBlank { "快手视频" } ?: "快手视频",
                author = null,
                coverUrl = cover,
                mediaUrl = photo,
                referer = "https://www.kuaishou.com/",
                audioOnly = false,
                ext = "mp4"
            )
        }
        return null
    }

    private fun mediaFromState(stateJson: String): ResolvedMedia? {
        val root = JSONObject(stateJson)
        val photo = findObjectWithKey(root, "mainMvUrls")
            ?: findObjectWithKey(root, "audioUrls")
            ?: findObjectWithKey(root, "imageUrls")
            ?: findObjectWithKey(root, "photoUrl")
            ?: return null

        val media = photo.optJSONArray("mainMvUrls")?.optJSONObject(0)?.optString("url")
            ?.takeIf { it.startsWith("http") }
            ?: photo.optString("photoUrl").takeIf { it.startsWith("http") }
            ?: photo.optJSONArray("audioUrls")?.optJSONObject(0)?.optString("url")
                ?.takeIf { it.startsWith("http") }
            ?: photo.optString("musicUrl").takeIf { it.startsWith("http") }
            ?: photo.optString("audioUrl").takeIf { it.startsWith("http") }
            ?: photo.optJSONObject("music")?.optString("url")?.takeIf { it.startsWith("http") }
            ?: photo.optJSONObject("soundTrack")?.optString("audioUrl")?.takeIf { it.startsWith("http") }
            ?: return null

        val cover = photo.optJSONArray("imageUrls")?.optJSONObject(0)?.optString("url")
            ?.takeIf { it.startsWith("http") }
            ?: photo.optJSONArray("imageUrls")?.firstNonBlankString()
            ?: photo.optJSONArray("coverUrls")?.optJSONObject(0)?.optString("url")
            ?.takeIf { it.startsWith("http") }
            ?: photo.optString("coverUrl").takeIf { it.startsWith("http") }
            ?: photo.optJSONObject("music")?.optString("avatar")

        val isAudio = !media.contains(".mp4") && (media.contains(".mp3") || media.contains(".m4a") ||
            photo.has("audioUrls") || photo.has("musicUrl"))

        return ResolvedMedia(
            title = photo.optString("caption").ifBlank { "快手作品" },
            author = photo.optString("userName").takeIf { it.isNotBlank() },
            coverUrl = cover,
            mediaUrl = media,
            referer = "https://www.kuaishou.com/",
            audioOnly = isAudio,
            ext = if (isAudio) "mp3" else "mp4"
        )
    }
}

// ---------- B 站 ----------

internal object BilibiliExtractor {

    fun matches(url: String): Boolean {
        val h = hostOf(url)
        return listOf("bilibili.com", "b23.tv")
            .any { h == it || h.endsWith(".$it") }
    }

    fun extract(link: String): ResolvedMedia {
        var url = link
        if (hostOf(url) == "b23.tv") url = Http.getText(url).finalUrl
        val bv = Regex("(BV[0-9A-Za-z]{10})").find(url)?.value
        val av = Regex("/av(\\d+)", RegexOption.IGNORE_CASE).find(url)?.groupValues?.get(1)
        require(bv != null || av != null) { "没找到 B 站视频号（BV/av）" }
        val headers = mapOf("Origin" to "https://www.bilibili.com")
        val viewApi = if (bv != null) {
            "https://api.bilibili.com/x/web-interface/view?bvid=$bv"
        } else {
            "https://api.bilibili.com/x/web-interface/view?aid=$av"
        }
        val view = JSONObject(
            Http.getText(viewApi, referer = "https://www.bilibili.com/", extraHeaders = headers).body
        )
        val viewCode = view.optInt("code", -1)
        require(viewCode == 0) {
            if (viewCode == -412) {
                "B 站风控拦截（-412）：当前网络被识别为风险 IP（常见于代理/VPN），" +
                    "请切换网络（如手机数据流量）后重试"
            } else {
                "B 站接口返回：${view.optString("message", "未知错误")}"
            }
        }
        val data = view.getJSONObject("data")
        val realBv = data.optString("bvid")
        val title = data.optString("title").ifBlank { "B站视频" }
        val author = data.optJSONObject("owner")?.optString("name")?.takeIf { it.isNotBlank() }
        val cover = data.optString("pic").takeIf { it.startsWith("http") }
        val pages = data.optJSONArray("pages")
        val cid = if (pages != null && pages.length() > 0) {
            pages.optJSONObject(0).optLong("cid")
        } else {
            data.optLong("cid")
        }
        // 只取音频轨（DASH fnval=16 会给独立音频流）；拿不到再退回整段 mp4
        val playApi = "https://api.bilibili.com/x/player/playurl" +
            "?bvid=$realBv&cid=$cid&fnval=16&fnver=0&qn=64&platform=pc&high_quality=1"
        val play = JSONObject(
            Http.getText(playApi, referer = "https://www.bilibili.com/", extraHeaders = headers).body
        )
        val dash = play.optJSONObject("data")?.optJSONObject("dash")
        val audioArray = dash?.optJSONArray("audio")
        var bestAudio: JSONObject? = null
        var bestBandwidth = -1L
        if (audioArray != null) {
            for (i in 0 until audioArray.length()) {
                val o = audioArray.optJSONObject(i) ?: continue
                val bw = o.optLong("bandwidth")
                if (bw > bestBandwidth) {
                    bestBandwidth = bw
                    bestAudio = o
                }
            }
        }
        val audioUrl = bestAudio?.optString("baseUrl")?.takeIf { it.startsWith("http") }
            ?: bestAudio?.optString("base_url")?.takeIf { it.startsWith("http") }
        if (audioUrl != null) {
            return ResolvedMedia(
                title = title,
                author = author,
                coverUrl = cover,
                mediaUrl = audioUrl,
                referer = "https://www.bilibili.com/",
                audioOnly = true,
                ext = "m4a"
            )
        }
        val durl = play.optJSONObject("data")
            ?.optJSONArray("durl")
            ?.optJSONObject(0)
            ?.optString("url")
        require(!durl.isNullOrBlank()) { "B 站没有返回可下载的流（可能需要登录或该视频受限）" }
        return ResolvedMedia(
            title = title,
            author = author,
            coverUrl = cover,
            mediaUrl = durl,
            referer = "https://www.bilibili.com/",
            audioOnly = false,
            ext = "mp4"
        )
    }
}

// ---------- YouTube ----------

internal object YoutubeExtractor {

    private data class Client(
        val name: String,
        val version: String,
        val apiKey: String,
        val userAgent: String,
        val extra: JSONObject? = null
    )

    private val clients = listOf(
        Client(
            name = "ANDROID",
            version = "21.26.364",
            apiKey = "AIzaSyA8eiZmM1FaDVjRy-df2KTyQ_vz_yYM39w",
            userAgent = "com.google.android.youtube/21.26.364 (Linux; U; Android 11) gzip",
            extra = JSONObject()
                .put("androidSdkVersion", 30)
                .put("osName", "Android")
                .put("osVersion", "11")
                .put("userAgent", "com.google.android.youtube/21.26.364 (Linux; U; Android 11) gzip")
        ),
        Client(
            name = "IOS",
            version = "21.26.4",
            apiKey = "AIzaSyB-63vPrdThhKuerbB2N_l7Kwwcxj6yUAc",
            userAgent = "com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)",
            extra = JSONObject()
                .put("deviceModel", "iPhone16,2")
                .put("osName", "iPhone")
                .put("osVersion", "18.3.2.22D82")
        ),
        Client(
            name = "WEB_EMBEDDED_PLAYER",
            version = "2.20260708.00.00",
            apiKey = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8",
            userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36",
            extra = JSONObject().put("clientScreen", "EMBED")
        )
    )

    fun matches(url: String): Boolean {
        val h = hostOf(url)
        return listOf("youtube.com", "youtu.be", "youtube-nocookie.com")
            .any { h == it || h.endsWith(".$it") }
    }

    fun extract(link: String): ResolvedMedia {
        val id = videoId(link) ?: error("没找到 YouTube 视频 ID")
        for (client in clients) {
            val media = runCatching { tryClient(client, id) }.getOrNull()
            if (media != null) return media
        }
        error("YouTube 解析失败：接口没有返回可用直链（可能需要网络代理，或稍后重试）")
    }

    private fun tryClient(client: Client, videoId: String): ResolvedMedia? {
        val contextClient = JSONObject().apply {
            put("clientName", client.name)
            put("clientVersion", client.version)
            put("hl", "en")
            client.extra?.let { extra -> for (k in extra.keys()) put(k, extra.opt(k)) }
        }
        val context = JSONObject().put("client", contextClient)
        if (client.name == "WEB_EMBEDDED_PLAYER") {
            context.put("thirdParty", JSONObject().put("embedUrl", "https://www.youtube.com/"))
        }
        val body = JSONObject().apply {
            put("context", context)
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }.toString()
        val text = Http.postJson(
            "https://www.youtube.com/youtubei/v1/player?key=${client.apiKey}&prettyPrint=false",
            body,
            userAgent = client.userAgent,
            extraHeaders = mapOf(
                "Origin" to "https://www.youtube.com",
                "X-Youtube-Client-Name" to clientNameNumber(client.name),
                "X-Youtube-Client-Version" to client.version
            )
        )
        val root = JSONObject(text)
        if (root.optJSONObject("playabilityStatus")?.optString("status") != "OK") return null
        val details = root.optJSONObject("videoDetails") ?: return null
        val streaming = root.optJSONObject("streamingData") ?: return null
        val title = details.optString("title").ifBlank { "YouTube 视频" }
        val author = details.optString("author").takeIf { it.isNotBlank() }
        val thumbs = details.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        val cover = if (thumbs != null && thumbs.length() > 0) {
            thumbs.optJSONObject(thumbs.length() - 1).optString("url")
        } else null

        val candidates = mutableListOf<JSONObject>()
        streaming.optJSONArray("adaptiveFormats")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { candidates.add(it) }
        }
        streaming.optJSONArray("formats")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { candidates.add(it) }
        }
        val withUrl = candidates.filter { it.optString("url").startsWith("http") }
        val chosen = withUrl.firstOrNull { it.optString("mimeType").startsWith("audio/mp4") }
            ?: withUrl.firstOrNull { it.optString("mimeType").startsWith("audio/") }
            ?: withUrl.firstOrNull { it.optString("mimeType").startsWith("video/mp4") }
            ?: return null
        val mime = chosen.optString("mimeType")
        val audioOnly = mime.startsWith("audio/")
        return ResolvedMedia(
            title = title,
            author = author,
            coverUrl = cover,
            mediaUrl = chosen.optString("url"),
            referer = "https://www.youtube.com/",
            audioOnly = audioOnly,
            ext = if (audioOnly) (if (mime.contains("mp4")) "m4a" else "webm") else "mp4",
            userAgent = client.userAgent
        )
    }

    private fun clientNameNumber(name: String): String = when (name) {
        "ANDROID" -> "3"
        "IOS" -> "5"
        "WEB_EMBEDDED_PLAYER" -> "56"
        "TVHTML5_SIMPLY_EMBEDDED_PLAYER" -> "85"
        else -> "1"
    }

    private fun videoId(url: String): String? {
        Regex("[?&]v=([0-9A-Za-z_-]{11})").find(url)?.let { return it.groupValues[1] }
        Regex("youtu\\.be/([0-9A-Za-z_-]{11})").find(url)?.let { return it.groupValues[1] }
        Regex("/(?:shorts|embed|live)/([0-9A-Za-z_-]{11})").find(url)?.let { return it.groupValues[1] }
        val bare = url.trim()
        return if (Regex("^[0-9A-Za-z_-]{11}$").matches(bare)) bare else null
    }
}

// ---------- 通用兜底：直链 / og 标签 ----------

internal object GenericExtractor {

    private val directExts =
        listOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "mp4", "mov", "webm", "mkv")
    private val audioExts = setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus")

    fun extract(link: String): ResolvedMedia {
        val url = firstUrlIn(link) ?: link.trim()
        val ext = url.substringBefore('?').substringAfterLast('.', "").lowercase()
        if (ext in directExts) {
            val name = runCatching {
                java.net.URLDecoder.decode(url.substringAfterLast('/').substringBefore('?'), "UTF-8")
            }.getOrDefault("网络音频")
            return ResolvedMedia(
                title = name.ifBlank { "网络音频" },
                author = null,
                coverUrl = null,
                mediaUrl = url,
                referer = null,
                audioOnly = ext in audioExts,
                ext = ext
            )
        }
        // 网页兜底：og:video / og:audio / og:image / <video src>
        val page = Http.getText(url).body
        val ogAudio = metaContent(page, "og:audio")
        val media = metaContent(page, "og:video:url")
            ?: metaContent(page, "og:video")
            ?: metaContent(page, "twitter:player:stream")
            ?: ogAudio
            ?: Regex("""<video[^>]*\ssrc=["'](https?://[^"']+)["']""")
                .find(page)?.groupValues?.get(1)
            ?: error("这个链接暂时不支持（页面里没有找到可下载的音视频）")
        require(!media.contains(".m3u8")) { "这是流媒体链接（m3u8），暂不支持下载" }
        val title = metaContent(page, "og:title") ?: "网络音频"
        val cover = metaContent(page, "og:image")
        val isAudio = media == ogAudio ||
            Regex("\\.(mp3|m4a|aac|flac|wav|ogg)(\\?|$)").containsMatchIn(media)
        return ResolvedMedia(
            title = title,
            author = null,
            coverUrl = cover,
            mediaUrl = media,
            referer = "https://${hostOf(url)}/",
            audioOnly = isAudio,
            ext = if (isAudio) "m4a" else "mp4"
        )
    }

    private fun metaContent(html: String, property: String): String? {
        val p = Regex.escape(property)
        val after = Regex(
            """<meta[^>]+(?:property|name)=["']$p["'][^>]+content=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        ).find(html)
        if (after != null) return htmlUnescape(after.groupValues[1])
        val before = Regex(
            """<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']$p["']""",
            RegexOption.IGNORE_CASE
        ).find(html)
        return before?.groupValues?.get(1)?.let(::htmlUnescape)
    }

    private fun htmlUnescape(s: String): String = s
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
}
