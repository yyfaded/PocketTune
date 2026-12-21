package com.pocket.tune.extract

import android.content.Context

/**
 * 链接导入歌曲的**来源标记**（用户 2026-10-31）：
 *
 * 歌单详情里每行歌曲末尾要显示来源 App 的图标（抖音链接导入的画抖音图标、快手的画
 * 快手图标）。Song 表没有来源列 —— 这里用 SharedPreferences 侧表记录
 * `source:<songId> = douyin / kuaishou`，不动 Room schema；歌曲被删除时留下的
 * 残键无害（读到的来源对应不上任何歌就不显示）。
 */
object SongSourceStore {
    const val DOUYIN = "douyin"
    const val KUAISHOU = "kuaishou"
    /** 用户 2026-11-06：酷狗概念版链接导入的歌也标记来源（行尾画酷狗 App 图标）。 */
    const val KUGOU = "kugou"

    private const val PREFS = "pocket_tune_song_sources"

    fun mark(context: Context, songId: Long, source: String) {
        if (songId <= 0L || source.isBlank()) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("source:$songId", source).apply()
    }

    fun of(context: Context, songId: Long): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("source:$songId", null)
}
