package com.pocket.tune.auth

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.regex.Pattern
import java.util.zip.InflaterInputStream

/**
 * 多平台歌词下载与逐字动效解析服务
 */
class LyricsService {

    // 酷狗官方 KRC 经典解密密钥（16 字节循环掩码）
    private val kugouKrcKey = intArrayOf(
        0x40, 0x47, 0x61, 0x77, 0x53, 0x41, 0x51, 0x57,
        0x41, 0x47, 0x41, 0x41, 0x4E, 0x41, 0x41, 0x4C
    )

    /**
     * 1. 获取并解析酷狗 KRC 逐字卡拉OK歌词
     */
    suspend fun fetchKugouLyrics(title: String, durationMs: Long, hash: String): Result<ParsedLyrics> = withContext(Dispatchers.IO) {
        runCatching {
            // ⚠️ 歌名是中文，必须 URL 编码，否则 URL 构造/发送会在部分机型上直接抛异常。
            val keyword = java.net.URLEncoder.encode(title, "UTF-8")
            val searchUrl = "http://lyrics.kugou.com/search?ver=1&man=yes&client=pc" +
                "&keyword=$keyword&duration=$durationMs&hash=$hash"
            val sResp = HttpHelper.get(searchUrl)
            val sJson = JSONObject(sResp.body)
            val candidates = sJson.optJSONArray("candidates")
            if (candidates == null || candidates.length() == 0) {
                throw IllegalStateException("未搜索到对应歌词")
            }

            val first = candidates.optJSONObject(0)
            val lyricId = first?.optString("id").orEmpty()
            val accesskey = first?.optString("accesskey").orEmpty()

            // 先要 KRC：逐字时间戳是「唱一个字落一个字」与歌声严格同步的命门。
            // 只有整行 LRC 时，字级时间轴只能按行时长匀速摊派，而真实咬字前快后慢、
            // 句尾常有拖腔，句尾高亮会落后歌声三四个字（用户 2026-10-24 真机实测反馈）。
            // KRC 解密偶发失败（歌词库更新后个别歌解不出），失败退 LRC，兜底不断粮。
            val krcUrl = "http://lyrics.kugou.com/download?ver=1&client=pc&id=$lyricId&accesskey=$accesskey&fmt=krc&charset=utf8"
            val krcParsed = runCatching {
                val dJson = JSONObject(HttpHelper.get(krcUrl).body)
                val contentBase64 = dJson.optString("content")
                if (contentBase64.isBlank()) throw IllegalStateException("KRC 内容为空")
                parseKrcText(decryptKugouKrc(Base64.decode(contentBase64, Base64.DEFAULT)))
            }.getOrNull()
            if (krcParsed != null && krcParsed.lines.isNotEmpty()) return@runCatching krcParsed

            val lrcUrl = "http://lyrics.kugou.com/download?ver=1&client=pc&id=$lyricId&accesskey=$accesskey&fmt=lrc&charset=utf8"
            val lrcJson = runCatching { JSONObject(HttpHelper.get(lrcUrl).body) }.getOrNull()
            val lrcContent = lrcJson?.optString("content").orEmpty()
            if (lrcContent.isNotBlank()) {
                val lrcText = String(Base64.decode(lrcContent, Base64.DEFAULT), Charsets.UTF_8)
                val parsed = parseLrcText(lrcText)
                if (parsed.lines.isNotEmpty()) return@runCatching parsed
            }

            throw IllegalStateException("酷狗 KRC/LRC 均拉取失败")
        }
    }

    /**
     * 2. 获取并解析 QQ 音乐 LRC / 双语歌词
     */
    suspend fun fetchQQMusicLyrics(songMid: String): Result<ParsedLyrics> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?songmid=$songMid&g_tk=5381&format=json&inCharset=utf8&outCharset=utf-8"
            val response = HttpHelper.get(url, headers = mapOf("Referer" to "https://y.qq.com/"))
            val json = JSONObject(response.body)
            val lyricBase64 = json.optString("lyric")
            val transBase64 = json.optString("trans")

            val lyricText = if (lyricBase64.isNotBlank()) String(Base64.decode(lyricBase64, Base64.DEFAULT), Charsets.UTF_8) else ""
            val transText = if (transBase64.isNotBlank()) String(Base64.decode(transBase64, Base64.DEFAULT), Charsets.UTF_8) else ""

            parseLrcText(lyricText, transText)
        }
    }

    /**
     * 3. 获取并解析网易云音乐 LRC / 双语 / 逐字歌词
     */
    suspend fun fetchNeteaseLyrics(songId: String): Result<ParsedLyrics> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://music.163.com/api/song/lyric?id=$songId&lv=1&kv=1&tv=1"
            val response = HttpHelper.get(url, headers = mapOf("Referer" to "https://music.163.com/"))
            val json = JSONObject(response.body)
            val lrc = json.optJSONObject("lrc")?.optString("lyric").orEmpty()
            val tlyric = json.optJSONObject("tlyric")?.optString("lyric").orEmpty()
            val klyric = json.optJSONObject("klyric")?.optString("lyric").orEmpty()

            if (klyric.isNotBlank() && klyric.contains("<")) {
                parseKrcText(klyric)
            } else {
                parseLrcText(lrc, tlyric)
            }
        }
    }

    /**
     * 4. 按「歌名 + 歌手」在网易云搜一首，再取它的 LRC。
     *
     * 酷狗歌词库对网络歌曲/翻唱覆盖很差（用户 2026-10-23 那首《樱花树下的约定》
     * 在酷狗搜不到任何候选），但网易云按名字几乎都能搜到。这里作为最后一层兜底，
     * 只在酷狗/QQ 都没拿到歌词时走。
     */
    suspend fun fetchNeteaseLyricsByName(query: String): Result<ParsedLyrics> = withContext(Dispatchers.IO) {
        runCatching {
            val q = java.net.URLEncoder.encode(query, "UTF-8")
            val searchUrl = "https://music.163.com/api/search/get/web?s=$q&type=1&limit=1&offset=0"
            val sJson = JSONObject(
                HttpHelper.get(
                    searchUrl,
                    headers = mapOf("Referer" to "https://music.163.com/")
                ).body
            )
            val songs = sJson.optJSONObject("result")?.optJSONArray("songs")
            val id = songs?.optJSONObject(0)?.optLong("id") ?: 0L
            if (id <= 0L) throw IllegalStateException("网易云没有搜到这首歌")
            fetchNeteaseLyrics(id.toString()).getOrThrow()
        }
    }

    private fun decryptKugouKrc(bytes: ByteArray): String {
        val startOffset = if (bytes.size > 4 && bytes[0] == 'k'.code.toByte() && bytes[1] == 'r'.code.toByte()) 4 else 0
        val decrypted = ByteArray(bytes.size - startOffset)
        for (i in decrypted.indices) {
            val raw = bytes[i + startOffset].toInt() and 0xFF
            val key = kugouKrcKey[i % 16]
            decrypted[i] = (raw xor key).toByte()
        }

        val inflater = InflaterInputStream(ByteArrayInputStream(decrypted))
        val output = inflater.readBytes()
        return String(output, Charsets.UTF_8)
    }

    private fun parseKrcText(text: String): ParsedLyrics {
        val lines = mutableListOf<LyricLine>()
        val linePattern = Pattern.compile("^\\[(\\d+),(\\d+)\\](.*)$")
        val wordPattern = Pattern.compile("<(\\d+),(\\d+),\\d+>([^<]*)")

        text.lineSequence().forEach { rawLine ->
            val matcher = linePattern.matcher(rawLine.trim())
            if (matcher.find()) {
                val lineStart = matcher.group(1)?.toLongOrNull() ?: 0L
                val lineDuration = matcher.group(2)?.toLongOrNull() ?: 0L
                val content = matcher.group(3).orEmpty()

                val words = mutableListOf<LyricWord>()
                val fullTextBuilder = StringBuilder()
                val wordMatcher = wordPattern.matcher(content)

                while (wordMatcher.find()) {
                    val wordOffset = wordMatcher.group(1)?.toLongOrNull() ?: 0L
                    val wordDuration = wordMatcher.group(2)?.toLongOrNull() ?: 0L
                    val wordText = wordMatcher.group(3).orEmpty()

                    words.add(LyricWord(text = wordText, startTimeMs = lineStart + wordOffset, durationMs = wordDuration))
                    fullTextBuilder.append(wordText)
                }

                val lineText = if (fullTextBuilder.isNotEmpty()) fullTextBuilder.toString() else content
                lines.add(
                    LyricLine(
                        startTimeMs = lineStart,
                        durationMs = lineDuration,
                        text = lineText,
                        words = words
                    )
                )
            }
        }

        return ParsedLyrics(lines = lines, isWordByWord = true, hasTranslation = false)
    }

    private fun parseLrcText(lrcText: String, transText: String = ""): ParsedLyrics {
        val lrcMap = parseSingleLrc(lrcText)
        val transMap = parseSingleLrc(transText)

        val sortedTimes = lrcMap.keys.sorted()
        val lines = mutableListOf<LyricLine>()

        for (i in sortedTimes.indices) {
            val time = sortedTimes[i]
            val nextTime = if (i + 1 < sortedTimes.size) sortedTimes[i + 1] else time + 5000L
            val text = lrcMap[time].orEmpty()
            val trans = transMap[time]

            lines.add(
                LyricLine(
                    startTimeMs = time,
                    durationMs = (nextTime - time).coerceAtLeast(1000L),
                    text = text,
                    translationText = trans
                )
            )
        }

        return ParsedLyrics(
            lines = lines,
            isWordByWord = false,
            hasTranslation = transMap.isNotEmpty()
        )
    }

    private fun parseSingleLrc(text: String): Map<Long, String> {
        val map = mutableMapOf<Long, String>()
        val pattern = Pattern.compile("\\[(\\d{2}):(\\d{2})(?:\\.(\\d{2,3}))?\\](.*)")

        text.lineSequence().forEach { line ->
            val matcher = pattern.matcher(line.trim())
            if (matcher.find()) {
                val min = matcher.group(1)?.toLongOrNull() ?: 0L
                val sec = matcher.group(2)?.toLongOrNull() ?: 0L
                val msStr = matcher.group(3).orEmpty()
                val ms = when (msStr.length) {
                    2 -> (msStr.toLongOrNull() ?: 0L) * 10
                    3 -> msStr.toLongOrNull() ?: 0L
                    else -> 0L
                }
                val totalMs = min * 60_000L + sec * 1000L + ms
                val content = matcher.group(4)?.trim().orEmpty()
                if (content.isNotBlank()) {
                    map[totalMs] = content
                }
            }
        }
        return map
    }
}
