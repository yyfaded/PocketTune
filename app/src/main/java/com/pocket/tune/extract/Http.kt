package com.pocket.tune.extract

import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.Charset
import java.util.zip.GZIPInputStream

/**
 * 极简网络层（HttpURLConnection，零第三方依赖）。
 *
 * 只服务「链接提取」：手动跟重定向 —— 每一跳都重新带上 UA/Referer，
 * 短链跳转到新域名（抖音 v.douyin.com → www.iesdouyin.com 等）也带得住头；
 * 否则 HttpURLConnection 跨域跳转会丢掉自定义头，目标页给回来的就是验证壳。
 *
 * 所有方法都是阻塞 IO，调用方必须运行在 Dispatchers.IO。
 */
internal object Http {

    /** 移动端 UA：抖音/快手/微博等分享页对移动 UA 返回自带完整数据的 HTML。 */
    const val UA_MOBILE: String =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/124.0.0.0 Mobile Safari/537.36"

    /** 微信 iPhone UA：抖音 H5 分享落地页专用，返回纯轻量 SSR HTML，绕过 a_bogus 与防爬拦截。 */
    const val UA_WECHAT_IOS: String =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 16_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148 MicroMessenger/8.0.38"

    private const val MAX_REDIRECTS = 8
    private const val MAX_DOWNLOAD_BYTES = 500L * 1024 * 1024

    class TextResult(val finalUrl: String, val body: String)

    fun getText(
        url: String,
        userAgent: String = UA_MOBILE,
        referer: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        timeoutMs: Int = 15_000
    ): TextResult {
        val conn = openFollowing(url, userAgent, referer, extraHeaders, timeoutMs)
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            val charsetName = conn.contentType
                ?.substringAfter("charset=", "")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            val charset = runCatching { Charset.forName(charsetName ?: "utf-8") }
                .getOrDefault(Charsets.UTF_8)
            return TextResult(conn.url.toString(), readAll(conn).toString(charset))
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    fun postJson(
        url: String,
        json: String,
        userAgent: String,
        extraHeaders: Map<String, String> = emptyMap(),
        timeoutMs: Int = 15_000
    ): String {
        val conn = open(url, userAgent, null, extraHeaders, timeoutMs, method = "POST")
        try {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            return readAll(conn).toString(Charsets.UTF_8)
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    /**
     * 下载到文件；成功返回 Content-Type；失败抛异常（调用方负责清理半成品文件）。
     * @param onProgress（已下载字节, 总字节或 -1）
     */
    fun download(
        url: String,
        target: File,
        userAgent: String = UA_MOBILE,
        referer: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        timeoutMs: Int = 30_000,
        onProgress: ((Long, Long) -> Unit)? = null
    ): String? {
        val conn = openFollowing(url, userAgent, referer, extraHeaders, timeoutMs)
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: -1L
            var done = 0L
            readStream(conn).use { input ->
                FileOutputStream(target).use { out ->
                    val buf = ByteArray(128 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (done > MAX_DOWNLOAD_BYTES) error("文件超过 500MB，已停止下载")
                        onProgress?.invoke(done, total)
                    }
                }
            }
            return conn.contentType
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    // ---------- 内部 ----------

    private fun open(
        url: String,
        userAgent: String,
        referer: String?,
        extraHeaders: Map<String, String>,
        timeoutMs: Int,
        method: String = "GET"
    ): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false
        conn.requestMethod = method
        conn.connectTimeout = timeoutMs
        conn.readTimeout = timeoutMs
        conn.setRequestProperty("User-Agent", userAgent)
        conn.setRequestProperty("Accept", "*/*")
        conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
        referer?.let { conn.setRequestProperty("Referer", it) }
        extraHeaders.forEach { (k, v) -> conn.setRequestProperty(k, v) }
        return conn
    }

    private fun openFollowing(
        url: String,
        userAgent: String,
        referer: String?,
        extraHeaders: Map<String, String>,
        timeoutMs: Int
    ): HttpURLConnection {
        var current = url
        var redirects = 0
        val cookieJar = mutableMapOf<String, String>()
        while (true) {
            val headers = extraHeaders.toMutableMap()
            if (cookieJar.isNotEmpty()) {
                val cookieHeader = cookieJar.entries.joinToString("; ") { "${it.key}=${it.value}" }
                headers["Cookie"] = cookieHeader
            }
            val conn = open(current, userAgent, referer, headers, timeoutMs)
            conn.connect()
            val code = conn.responseCode
            // 捕获 Set-Cookie 并在后续跳转带回，保持安全会话不被风控丢弃
            conn.headerFields["Set-Cookie"]?.forEach { header ->
                val pair = header.substringBefore(';').trim()
                val eq = pair.indexOf('=')
                if (eq > 0) {
                    val k = pair.substring(0, eq).trim()
                    val v = pair.substring(eq + 1).trim()
                    if (k.isNotBlank()) cookieJar[k] = v
                }
            }
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) error("重定向缺少地址")
                if (redirects++ >= MAX_REDIRECTS) error("重定向次数过多")
                current = resolveUrl(current, location)
                continue
            }
            return conn
        }
    }

    private fun resolveUrl(base: String, location: String): String =
        runCatching { URI(base).resolve(location).toString() }.getOrDefault(location)

    private fun readStream(conn: HttpURLConnection) =
        conn.inputStream.let { raw ->
            if (conn.contentEncoding?.contains("gzip", ignoreCase = true) == true) {
                GZIPInputStream(raw)
            } else {
                raw
            }
        }

    private fun readAll(conn: HttpURLConnection): ByteArray = readStream(conn).use { it.readBytes() }
}
