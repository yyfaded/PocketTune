package com.pocket.tune.auth

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream

/**
 * Android 原生轻量级 HTTP 请求客户端封装（零第三方库依赖，高稳定性）
 */
object HttpHelper {

    data class Response(
        val code: Int,
        val body: String,
        val headers: Map<String, List<String>>
    ) {
        val cookies: List<String>
            get() = headers.entries
                .filter { it.key.equals("Set-Cookie", ignoreCase = true) }
                .flatMap { it.value }
    }

    fun get(
        urlStr: String,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 15000
    ): Response {
        val url = URL(urlStr)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            setRequestProperty("Accept", "*/*")
            setRequestProperty("Accept-Encoding", "gzip, deflate")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
        val body = readStreamToString(stream, conn.contentEncoding)
        val respHeaders = conn.headerFields ?: emptyMap()
        conn.disconnect()

        return Response(code, body, respHeaders)
    }

    /**
     * 只取响应头（HEAD）：用来判断一条音频直链是不是真正的歌曲文件。
     * 酷我 anti.s 对版权受限的歌会返回一个几十到两百 KB 的"提示音"占位 mp3
     * （内容就是那句"只能在酷我音乐手机端播放"），不下载也能靠 Content-Length 认出来。
     */
    fun head(
        urlStr: String,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 8000
    ): Response {
        val url = URL(urlStr)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "HEAD"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            val code = conn.responseCode
            Response(code, "", conn.headerFields ?: emptyMap())
        } finally {
            conn.disconnect()
        }
    }

    fun post(
        urlStr: String,
        bodyStr: String = "",
        contentType: String = "application/x-www-form-urlencoded",
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 15000
    ): Response = postBytes(
        urlStr = urlStr,
        body = bodyStr.takeIf { it.isNotEmpty() }?.toByteArray(StandardCharsets.UTF_8),
        contentType = contentType,
        headers = headers,
        timeoutMs = timeoutMs
    )

    /**
     * 原始字节 POST：酷狗 personal_recommend 要求 body 先 gzip 再发（否则 500），
     * 字符串版 post() 做不到，只能走这里。
     */
    fun postBytes(
        urlStr: String,
        body: ByteArray?,
        contentType: String = "application/octet-stream",
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 15000
    ): Response {
        val url = URL(urlStr)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = true
            doOutput = true
            setRequestProperty("Content-Type", contentType)
            setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            setRequestProperty("Accept", "*/*")
            setRequestProperty("Accept-Encoding", "gzip, deflate")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }

        if (body != null && body.isNotEmpty()) {
            conn.outputStream.use { os ->
                os.write(body)
                os.flush()
            }
        }

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
        val body = readStreamToString(stream, conn.contentEncoding)
        val respHeaders = conn.headerFields ?: emptyMap()
        conn.disconnect()

        return Response(code, body, respHeaders)
    }

    private fun readStreamToString(stream: InputStream?, encoding: String?): String {
        if (stream == null) return ""
        val effectiveStream = if ("gzip".equals(encoding, ignoreCase = true)) {
            GZIPInputStream(stream)
        } else {
            stream
        }
        return BufferedReader(InputStreamReader(effectiveStream, StandardCharsets.UTF_8)).use { it.readText() }
    }
}
