package com.pocket.tune.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.regex.Pattern

/**
 * 歌词仓库：给「当前播放的这首歌」找一份带时间轴的歌词。
 *
 * 解析全部复用 [LyricsService]（酷狗 KRC 逐字 / QQ LRC / 网易云 LRC），这里只负责
 * 「先试哪个平台、失败退哪个、结果缓存」。
 *
 * 走的是公开歌词搜索接口，登录与否都能用；酷狗那条只要歌名对得上就能命中，
 * 所以云端队列恢复后（登记表已丢）也还能按歌名搜到。
 */
object LyricsRepository {

    /** 一次搜索最多占多少内存，几十行而已，缓存 60 首足够一天听。 */
    private const val MAX_CACHE = 60

    private val service by lazy { LyricsService() }

    private val MetadataPattern = Pattern.compile(
        "[\\S\\s]*(原创|乐手|翻唱|和声|伴唱|合音|和音|詞|词|曲|编|混(?!唱)|监|笛|箫|琴|album|arragement|artist|background|bass|drum|engineer|flute|guitar|harmony|Instrument|isrc|keyboad|medley|mix|pgm|piano|produc|program|publish|sax|singer|writer|string|synthesize|sythn|title|trumpet|vocal|宣传|宣发|推广|顾问|封面|剪辑|鸣谢|出品|企划|营销|发行|出品|制作|统筹|字幕|策划|秀导|海报|摄影|mv合成|影视|母带|录音|后期|画师|调教|音响师|美工|题字|助理|乐务|经理|嘉宾|歌手|演奏|艺人|原唱|演唱|主唱|女声独唱|童声合唱|女声合唱|配唱| 配器师|合唱团|乐团|乐队|合声|歌曲语言|所属语言|语言类别|首席|唤醒师|歌姬|领舞|编舞|伴舞|舞蹈|舞团|原调|中阮|吉他|吉它|鼓|贝司|贝斯|键盘|器乐|弦琴|二胡|三弦|弦乐|古筝|琵琶|管乐|木管|铜管|管子|管弦|低音管|双簧管|黑管|单簧管|克拉管|大号|长号|小号|圆号|柔音号|萨克斯|打击|小打|时长|歌名|专辑|群号|企鹅号|uc号|短号|版权|qq|唱吧|酷狗|公众号|地址|上传|共享|krc|lrc|lyric|http|OP|produced|composed|lyrics|Op|by)[\\S\\s]*[:：][\\S\\s]+"
    )
    private val MetadataKeywords = arrayOf("未经许可", "不得翻唱")

    private fun isMetadataLine(line: LyricLine): Boolean {
        if (line.startTimeMs > 40000L) return false
        val t = line.text.trim()
        if (MetadataPattern.matcher(t).matches()) return true
        for (kw in MetadataKeywords) {
            if (t.contains(kw)) return true
        }
        return false
    }

    private val cache = object : LinkedHashMap<String, List<LyricLine>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<LyricLine>>): Boolean =
            size > MAX_CACHE
    }

    private fun key(title: String, artist: String, durationMs: Long): String =
        title.trim().lowercase() + "|" + artist.trim().lowercase() + "|" + (durationMs / 1000)

    @Synchronized
    fun cached(title: String, artist: String, durationMs: Long): List<LyricLine>? =
        cache[key(title, artist, durationMs)]

    /**
     * 同步拿缓存、没有就联网。返回空列表表示「确实没有歌词」，调用方据此不显示歌词区域。
     */
    suspend fun load(
        title: String,
        artist: String,
        durationMs: Long,
        remote: RemoteSong? = null
    ): List<LyricLine> = withContext(Dispatchers.IO) {
        if (title.isBlank()) return@withContext emptyList()

        cached(title, artist, durationMs)?.let { return@withContext it }

        // 「歌名 歌手」优先，退「歌名」——有些歌在歌词库里只按歌名收录。
        suspend fun kugou(query: String): ParsedLyrics? = runCatching {
            service.fetchKugouLyrics(
                title = query,
                durationMs = durationMs,
                hash = remote?.hash.orEmpty()
            ).getOrNull()
        }.getOrNull()

        val platformSpecific = runCatching {
            when (remote?.platform) {
                MusicPlatform.QQ_MUSIC -> service.fetchQQMusicLyrics(remote.songId).getOrNull()
                MusicPlatform.NETEASE -> service.fetchNeteaseLyrics(remote.songId).getOrNull()
                else -> null
            }
        }.getOrNull()

        val joined = "$title $artist".trim()

        // 酷狗 → 网易云按名字兜底（酷狗歌词库对翻唱/网络歌曲覆盖很差）。
        suspend fun neteaseByName(query: String): ParsedLyrics? = runCatching {
            service.fetchNeteaseLyricsByName(query).getOrNull()
        }.getOrNull()

        val parsed = platformSpecific
            ?: kugou(joined)
            ?: kugou(title)
            ?: neteaseByName(joined)
            ?: neteaseByName(title)

        val lines = parsed?.lines.orEmpty()
            .filter { it.text.isNotBlank() }
            .sortedBy { it.startTimeMs }

        android.util.Log.i(
            "Lyrics",
            "load \"$title\" / \"$artist\" remote=${remote?.platform} lines=${lines.size}"
        )

        if (lines.isNotEmpty()) {
            synchronized(cache) { cache[key(title, artist, durationMs)] = lines }
        }
        lines
    }
}
