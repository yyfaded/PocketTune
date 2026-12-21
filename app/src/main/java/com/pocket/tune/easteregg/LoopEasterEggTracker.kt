package com.pocket.tune.easteregg

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/**
 * 单曲循环彩蛋文案管理器（LoopEasterEggTracker）。
 *
 * 专为「单曲循环 8 大专属文案」设计：
 * 规则严格对标定稿要求（表二）：
 * 1. 同一首歌连续循环播放 10 遍以上（或达到触发阈值）；
 * 2. 且该歌曲经过 [SongMelancholyDetector] 判定为【伤感/忧郁】（含深度伤感、平静忧郁、纯音伤感）；
 * 3. 进软件/冷启动进入首页时出现一次；
 * 4. 同一首歌一天只出现一次（按自然日防刷频）；
 * 5. 全天不限时段，任何时刻符合条件均可唤醒。
 */
object LoopEasterEggTracker {

    private const val PREFS_NAME = "pocket_tune_loop_easter_egg"
    private const val KEY_LAST_LOOP_SONG_ID = "last_loop_song_id"
    private const val KEY_LAST_LOOP_SONG_TITLE = "last_loop_song_title"
    private const val KEY_LAST_LOOP_COUNT = "last_loop_count"
    private const val KEY_LAST_IS_SAD = "last_is_sad"
    private const val KEY_LAST_MOOD_CAT = "last_mood_cat"
    private const val KEY_SHOWN_DATE_PREFIX = "shown_date_"

    /** 触发单曲循环彩蛋所需的最小循环遍数（定稿标准：5 遍） */
    const val MIN_TRIGGER_LOOP_COUNT = 10

    // =========================================================================
    // 【表二】定稿 8 大单曲循环彩蛋文案模板
    // =========================================================================

    /** L1–L4 是怀念向（偏深度伤感/遗憾催泪） */
    val NOSTALGIA_TEMPLATES = listOf(
        "检测到《{歌}》已被单曲循环 {N} 遍，故事还是没有续上吗？", // L1
        "第 {N} 遍了，你还在怀念吗？",                             // L2
        "循环了 {N} 遍，回忆却没有重播",                           // L3
        "歌可以循环，你和他还会再见吗"                              // L4
    )

    /** L5–L8 是陪伴／专一向（偏平静忧郁/习惯与专一） */
    val COMPANION_TEMPLATES = listOf(
        "这首歌你好像听不腻，也忘不掉",                            // L5
        "有些喜欢只能藏在循环里",                                  // L6
        "这首歌替你说了多少喜欢",                                  // L7
        "检测到《{歌}》已被单曲循环 {N} 遍，你还是那么专一"       // L8
    )

    /** 全部 8 条文案池 */
    val ALL_TEMPLATES = NOSTALGIA_TEMPLATES + COMPANION_TEMPLATES

    // 内存中实时活跃跟踪状态
    private var activeSongId: Long = -1L
    private var activeSongTitle: String = ""
    private var activeLoopCount: Int = 1
    private var activeIsSad: Boolean = false
    private var activeCategory: MelancholyCategory = MelancholyCategory.NOT_SAD

    // 可响应式观察的彩蛋文案流动
    private val _pendingQuoteFlow = MutableStateFlow<String?>(null)
    val pendingQuoteFlow: StateFlow<String?> = _pendingQuoteFlow.asStateFlow()

    // =========================================================================
    // 播放事件采集与循环记录
    // =========================================================================

    /**
     * 当播放器发生歌曲整圈循环重播（单曲循环或重复播放）时调用。
     *
     * @param context 上下文
     * @param songId 正在播放的歌曲 ID
     * @param title 歌名
     * @param artist 歌手名（可选）
     * @param audioPath 本地音频文件路径或 Uri（可选）
     * @param lyrics 歌词文本（可选）
     */
    fun onTrackRepeat(
        context: Context,
        songId: Long,
        title: String,
        artist: String? = null,
        audioPath: String? = null,
        lyrics: String? = null
    ) {
        if (songId <= 0L) return

        if (activeSongId == songId) {
            activeLoopCount++
        } else {
            activeSongId = songId
            activeSongTitle = title
            activeLoopCount = 1
            // 首次检测这首歌是否伤感
            val mood = SongMelancholyDetector.detectMood(title, artist, lyrics, audioPath)
            activeIsSad = mood.isMelancholy
            activeCategory = mood.category
        }

        // 达到触发遍数且判定为伤感忧郁歌曲，立刻落盘持久化待播状态
        if (activeLoopCount >= MIN_TRIGGER_LOOP_COUNT && activeIsSad) {
            val prefs = getPrefs(context)
            prefs.edit()
                .putLong(KEY_LAST_LOOP_SONG_ID, activeSongId)
                .putString(KEY_LAST_LOOP_SONG_TITLE, activeSongTitle)
                .putInt(KEY_LAST_LOOP_COUNT, activeLoopCount)
                .putBoolean(KEY_LAST_IS_SAD, true)
                .putString(KEY_LAST_MOOD_CAT, activeCategory.name)
                .apply()

            // 格式化并推送到活跃观察者
            val formatted = buildQuote(activeSongTitle, activeLoopCount, activeCategory)
            _pendingQuoteFlow.value = formatted
        }
    }

    /**
     * 当切歌/换到另一首歌时调用。
     */
    fun onTrackSwitched(newSongId: Long) {
        if (newSongId != activeSongId) {
            activeSongId = newSongId
            activeSongTitle = ""
            activeLoopCount = 1
            activeIsSad = false
            activeCategory = MelancholyCategory.NOT_SAD
        }
    }

    // =========================================================================
    // 彩蛋文案提取与防刷频消费
    // =========================================================================

    /**
     * 获取当前处于待触发状态的单曲循环彩蛋文案（只读，不标记已展示）。
     *
     * @return 符合条件返回格式化后的真实文案；不满足条件或今日已展示则返回 null。
     */
    fun getPendingEasterEggQuote(context: Context): String? {
        val prefs = getPrefs(context)
        val songId = prefs.getLong(KEY_LAST_LOOP_SONG_ID, -1L)
        val title = prefs.getString(KEY_LAST_LOOP_SONG_TITLE, null)
        val count = prefs.getInt(KEY_LAST_LOOP_COUNT, 0)
        val isSad = prefs.getBoolean(KEY_LAST_IS_SAD, false)

        if (songId <= 0L || title.isNullOrBlank() || count < MIN_TRIGGER_LOOP_COUNT || !isSad) {
            return null
        }

        // 校验是否已在今日展示过
        val today = getTodayDateString()
        val lastShownDate = prefs.getString(KEY_SHOWN_DATE_PREFIX + songId, null)
        if (lastShownDate == today) {
            return null // 同一首歌一天只出现一次
        }

        val catName = prefs.getString(KEY_LAST_MOOD_CAT, MelancholyCategory.CALM_MELANCHOLY.name)
        val category = runCatching { MelancholyCategory.valueOf(catName ?: "") }.getOrDefault(MelancholyCategory.CALM_MELANCHOLY)

        return buildQuote(title, count, category)
    }

    /**
     * 消费当前彩蛋文案：返回并立即标记今日已展示（保证冷启动进入首页仅出现一次，同一首歌当天不再重复触发）。
     */
    fun consumePendingEasterEggQuote(context: Context): String? {
        val quote = getPendingEasterEggQuote(context) ?: return null
        val prefs = getPrefs(context)
        val songId = prefs.getLong(KEY_LAST_LOOP_SONG_ID, -1L)
        if (songId > 0L) {
            markEasterEggShownToday(context, songId)
        }
        _pendingQuoteFlow.value = null
        return quote
    }

    /**
     * 标记指定歌曲的单曲循环彩蛋今日已展示完毕。
     */
    fun markEasterEggShownToday(context: Context, songId: Long) {
        val prefs = getPrefs(context)
        val today = getTodayDateString()
        prefs.edit()
            .putString(KEY_SHOWN_DATE_PREFIX + songId, today)
            .apply()
    }

    // =========================================================================
    // 内部文案生成与替换逻辑
    // =========================================================================

    /**
     * 将模板中的 `{歌}` 和 `{N}` 替换为真实内容。
     */
    private fun buildQuote(title: String, loopCount: Int, category: MelancholyCategory): String {
        // 歌名做安全截断，防止极长歌名撑爆走马灯单行
        val displayTitle = if (title.length > 14) title.take(13) + "…" else title

        // 挑选最贴合心境的文案池
        val candidates = when (category) {
            MelancholyCategory.DEEP_SAD -> NOSTALGIA_TEMPLATES // 深度伤感优先给怀念向 L1–L4
            MelancholyCategory.CALM_MELANCHOLY -> COMPANION_TEMPLATES // 平静忧郁优先给陪伴专一向 L5–L8
            else -> ALL_TEMPLATES
        }

        val template = candidates.random(Random.Default)
        return template
            .replace("{歌}", displayTitle)
            .replace("{N}", loopCount.toString())
    }

    private fun getTodayDateString(): String {
        val format = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        return format.format(Date())
    }

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
}
