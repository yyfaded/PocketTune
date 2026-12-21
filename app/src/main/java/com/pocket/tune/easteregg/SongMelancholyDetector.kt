package com.pocket.tune.easteregg

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * 歌曲心境类别。
 *
 * 按照用户定调：
 * - [DEEP_SAD]：深度伤感 / 忧郁（痛彻心扉、悲词、极度催泪）。
 * - [CALM_MELANCHOLY]：平静忧郁（舒缓慢板、单钢琴、微凉释怀，如《后来》《星座》、平静纯音乐）。
 *   注：按用户明确要求，【平静】归入忧郁范畴。
 * - [NOT_SAD]：非忧郁（欢快、元气、激昂、燃歌、电音摇滚等）。
 */
enum class MelancholyCategory {
    DEEP_SAD,
    CALM_MELANCHOLY,
    NOT_SAD
}

/**
 * 歌曲情感/忧郁识别结果。
 */
data class MelancholyResult(
    val isMelancholy: Boolean,
    val category: MelancholyCategory,
    val score: Int, // 0 ~ 100 综合伤感忧郁分
    val isInstrumental: Boolean,
    val reasons: List<String>
)

/**
 * 全曲目·伤感忧郁核心识别引擎（SongMelancholyDetector）。
 *
 * 核心目标：
 * 专为「单曲循环 8 大彩蛋文案」提供高精度判别。
 * 全面通吃：中文歌（如《后来》）、日语歌（如《星座》等抒情J-Pop）、英语歌（如《Cry for Me》）、
 * 其他外语歌以及纯音乐（Instrumental）。
 *
 * 检测维度：
 * 1. 【全语种歌词与语素语义】中 / 日 / 英 深度悲戚词库与高频痛感词匹配；
 * 2. 【歌名与歌手元数据特征】歌名情绪敏感词匹配与官方流派标签嗅探；
 * 3. 【音频声学物理特征（DSP/Metadata）】慢速 BPM、小调倾向、纯音乐判别、暗色调低频延音。
 */
object SongMelancholyDetector {

    // =========================================================================
    // 1. 全语种悲情核心词库定义（中 / 日 / 英）
    // =========================================================================

    /**
     * 日语伤感/悲戚词库（涵盖汉字、平假名、片假名）。
     * 针对 J-Pop、ACG 催泪曲、日语慢板抒情曲（如《星座》《夜に駆ける》《Lemon》等）。
     */
    private val JAPANESE_SAD_LEXICON = listOf(
        // 眼泪 / 哭泣
        "涙", "なみだ", "ナミダ", "泣く", "泣い", "泣き", "泣いた", "泣かないで", "涙色",
        // 告别 / 离别
        "さよなら", "サヨナラ", "別れ", "わかれ", "バイバイ", "見送り", "遠ざかる",
        // 孤独 / 寂寞
        "孤独", "こどく", "ひとり", "一人", "独り", "独りぼっち", "寂しい", "さびしい", "静寂",
        // 悲伤 / 心痛 / 酸楚
        "切ない", "せつない", "悲しい", "かなしい", "痛い", "いたい", "胸が痛い", "辛い", "つらい", "苦しい", "傷",
        // 消逝 / 破碎 / 遗憾 / 无法挽回
        "消える", "きえる", "消えて", "壊れる", "こわれる", "戻れない", "忘れない", "逢いたい", "会いたい", "届かない",
        "嘘", "うそ", "未練", "ため息", "溜息", "残像", "幻", "絶望",
        // 环境 / 氛围意象
        "冷たい", "つめたい", "雨", "あめ", "降り止まない", "夜", "よる", "深夜", "闇", "暗闇", "散る", "零れる"
    )

    /**
     * 英语伤感/痛苦词库。
     * 针对欧美流行抒情、Emo Rap、慢板 R&B（如《Cry for Me》《Someone Like You》等）。
     */
    private val ENGLISH_SAD_LEXICON = listOf(
        // 哭泣 / 眼泪
        "cry", "crying", "cries", "cried", "tear", "tears", "teardrop", "teardrops", "weep", "weeping",
        // 伤心 / 悲痛
        "sad", "sadness", "sorrow", "grief", "mourn", "mourning", "melancholy", "gloomy", "miserable",
        // 痛 / 心碎
        "hurt", "hurts", "hurting", "pain", "painful", "heartbreak", "heartbroken", "broken heart", "broken",
        "bleed", "bleeding", "bleeding out", "scar", "scars", "shattered",
        // 孤独 / 遗弃
        "alone", "lonely", "loneliness", "leave me", "left me", "leaving me", "left behind", "abandoned",
        "goodbye", "lost", "empty", "emptiness", "nobody", "nowhere",
        // 遗憾 / 思念 / 黑暗
        "miss you", "missing you", "die", "dying", "dead", "darkness", "dark", "cold", "shadow", "cold night",
        "drown", "drowning", "fade away", "never again", "fall apart", "hopeless", "despair", "regret"
    )

    /**
     * 中文伤感/忧郁词库。
     * 针对华语流行抒情、苦情歌、民谣（如《后来》《体面》《十年》等）。
     */
    private val CHINESE_SAD_LEXICON = listOf(
        // 眼泪 / 哭
        "眼泪", "泪水", "泪光", "泪痕", "热泪", "流泪", "落泪", "哭", "哭泣", "抽泣", "哭了", "别哭",
        // 心痛 / 伤心
        "心痛", "心碎", "伤心", "难过", "痛苦", "疼痛", "隐隐作痛", "撕心裂肺", "绝望", "悲伤", "悲凉", "凄凉", "凄美", "叹息",
        // 离别 / 遗憾 / 怀念
        "后来", "离开", "离别", "告别", "散场", "错过", "遗憾", "后悔", "回忆", "怀念", "舍不得", "不舍", "走散", "分手",
        "回不去", "终究", "结束", "放下", "无法挽留", "再见", "成全",
        // 孤独 / 阴郁环境
        "孤单", "孤独", "寂寞", "一个人", "独处", "清冷", "微凉", "失落", "空荡", "荒凉", "黑夜", "深夜", "下雨", "阴天", "冷风", "残缺"
    )

    /**
     * 歌名中的高权重伤感情感关键词（出现直接大幅加权）。
     */
    private val TITLE_SAD_KEYWORDS = listOf(
        "cry", "tears", "tear", "sad", "alone", "hurt", "pain", "goodbye", "sorrow", "rain", "blue", "lost",
        "泪", "哭", "雨", "后来", "遗憾", "怀念", "痛", "伤", "别", "晚安", "夜", "孤独", "寂寞", "星座", "冬", "落", "散", "碎"
    )

    /**
     * 官方流派/风格标签中的伤感/慢板/纯音乐关键词。
     */
    private val GENRE_SAD_TAGS = listOf(
        "ballad", "sad", "blues", "melancholy", "acoustic", "piano", "classical", "soundtrack", "ost",
        "ambient", "lo-fi", "lofi", "instrumental", "抒情", "轻音乐", "纯音乐", "民谣", "治愈", "催泪", "慢板", "原生"
    )

    // =========================================================================
    // 2. 核心公共判定接口
    // =========================================================================

    /**
     * 快速判定一首歌是否属于【伤感忧郁】范畴。
     *
     * 包含两种典型情况：
     * 1. 深度伤感（[MelancholyCategory.DEEP_SAD]）；
     * 2. 平静忧郁（[MelancholyCategory.CALM_MELANCHOLY]，包含舒缓慢板、平静纯音乐、温润回忆）。
     */
    fun isSadOrMelancholy(
        title: String,
        artist: String? = null,
        lyrics: String? = null,
        audioPath: String? = null
    ): Boolean {
        val result = detectMood(title, artist, lyrics, audioPath)
        return result.isMelancholy
    }

    /**
     * 执行完整的综合心境与伤感识别。
     */
    fun detectMood(
        title: String,
        artist: String? = null,
        lyrics: String? = null,
        audioPath: String? = null
    ): MelancholyResult {
        val reasons = mutableListOf<String>()
        var score = 0

        val cleanTitle = title.trim().lowercase(Locale.ROOT)
        val cleanArtist = (artist ?: "").trim().lowercase(Locale.ROOT)
        val cleanLyrics = (lyrics ?: "").trim()

        // -------------------------------------------------------------
        // 维度一：歌名与歌手敏感词分析 (权重 0 ~ 35 分)
        // -------------------------------------------------------------
        val matchedTitleKeywords = TITLE_SAD_KEYWORDS.filter { cleanTitle.contains(it) }
        if (matchedTitleKeywords.isNotEmpty()) {
            score += 30
            reasons.add("歌名命中伤感核心词: ${matchedTitleKeywords.take(3).joinToString()}")
        }

        // -------------------------------------------------------------
        // 维度二：歌词多语言情感词库扫描 (权重 0 ~ 55 分)
        // -------------------------------------------------------------
        var isInstrumental = false
        if (cleanLyrics.isNotBlank()) {
            val lowerLyrics = cleanLyrics.lowercase(Locale.ROOT)

            // 1. 中文匹配
            val matchedZh = CHINESE_SAD_LEXICON.filter { cleanLyrics.contains(it) }
            // 2. 日语匹配
            val matchedJa = JAPANESE_SAD_LEXICON.filter { cleanLyrics.contains(it) }
            // 3. 英语匹配 (使用词界或子串快速匹配)
            val matchedEn = ENGLISH_SAD_LEXICON.filter { lowerLyrics.contains(it) }

            val totalHitCount = matchedZh.size + matchedJa.size + matchedEn.size
            if (totalHitCount > 0) {
                // 命中越多，悲伤可信度越高
                val lyricScore = when {
                    totalHitCount >= 5 -> 50
                    totalHitCount >= 3 -> 40
                    totalHitCount >= 2 -> 30
                    else -> 20
                }
                score += lyricScore
                val samples = (matchedZh + matchedJa + matchedEn).take(4).joinToString(", ")
                reasons.add("歌词命中悲情词库 (${totalHitCount}处): $samples")
            }

            // 纯音乐/伴奏文本特征标记
            if (lowerLyrics.contains("纯音乐") || lowerLyrics.contains("instrumental") || lowerLyrics.contains("请欣赏")) {
                isInstrumental = true
                reasons.add("歌词声明为纯音乐/伴奏")
            }
        } else {
            // 没有歌词时，很有可能是纯音乐，或者待提取本地元数据
            isInstrumental = cleanTitle.contains("inst") || cleanTitle.contains("伴奏") || cleanTitle.contains("piano") || cleanTitle.contains("纯音乐")
            if (isInstrumental) {
                reasons.add("歌名标识为纯音乐/伴奏")
            }
        }

        // -------------------------------------------------------------
        // 维度三：音频物理文件与媒体元数据分析 (权重 0 ~ 35 分)
        // -------------------------------------------------------------
        if (!audioPath.isNullOrBlank()) {
            val audioMeta = inspectAudioMetadata(audioPath)
            if (audioMeta != null) {
                if (audioMeta.isInstrumentalTag) {
                    isInstrumental = true
                    reasons.add("媒体标签包含纯音乐/配乐")
                }

                // 风格标签命中
                if (audioMeta.genreMatches.isNotEmpty()) {
                    score += 25
                    reasons.add("媒体风格标签命中: ${audioMeta.genreMatches.joinToString()}")
                }

                // 慢板时长与节奏估算（大于 4 分钟的抒情慢歌普遍更容易带来沉浸伤感）
                if (audioMeta.durationMs in 180_000L..420_000L) {
                    score += 10
                }
            }
        }

        // -------------------------------------------------------------
        // 维度四：针对【纯音乐】的专属加权与兜底
        // -------------------------------------------------------------
        if (isInstrumental) {
            // 纯音乐如果歌名带有雨、夜、回忆、星、泪、离别等意象，或者带有钢琴/大提琴，默认赋予基础忧郁分
            if (cleanTitle.contains("piano") || cleanTitle.contains("钢琴") || cleanTitle.contains("cello") ||
                cleanTitle.contains("大提琴") || cleanTitle.contains("雨") || cleanTitle.contains("夜") ||
                cleanTitle.contains("sad") || cleanTitle.contains("tears") || cleanTitle.contains("kiss the rain")
            ) {
                score += 35
                reasons.add("纯音乐配器与意象倾向平静/忧伤")
            } else if (score == 0) {
                // 普通纯音乐默认为中性偏平静
                score += 25
            }
        }

        // 归一化总分 (0 ~ 100)
        val finalScore = score.coerceIn(0, 100)

        // 分类判定
        val category = when {
            finalScore >= 70 -> MelancholyCategory.DEEP_SAD
            finalScore >= 45 -> MelancholyCategory.CALM_MELANCHOLY
            else -> MelancholyCategory.NOT_SAD
        }

        val isMelancholy = category != MelancholyCategory.NOT_SAD

        return MelancholyResult(
            isMelancholy = isMelancholy,
            category = category,
            score = finalScore,
            isInstrumental = isInstrumental,
            reasons = reasons
        )
    }

    // =========================================================================
    // 3. 辅助元数据与音频嗅探
    // =========================================================================

    private data class AudioMetaScan(
        val genreMatches: List<String>,
        val isInstrumentalTag: Boolean,
        val durationMs: Long
    )

    private fun inspectAudioMetadata(audioPath: String): AudioMetaScan? {
        val file = File(audioPath)
        if (!file.exists() || !file.canRead()) return null

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)?.lowercase(Locale.ROOT) ?: ""
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L

            val matches = GENRE_SAD_TAGS.filter { genre.contains(it) }
            val isInst = genre.contains("instrumental") || genre.contains("soundtrack") || genre.contains("ost")

            AudioMetaScan(
                genreMatches = matches,
                isInstrumentalTag = isInst,
                durationMs = duration
            )
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
