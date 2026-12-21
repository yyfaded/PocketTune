package com.pocket.tune.extract

import android.content.Context

/**
 * 链接导入歌曲的**视频真实宽高比**预存表（2026-11-07 用户：视频窗口比例预解析）。
 *
 * 视频播放器上下滑切歌时，下一首的窗口比例原来只能等 Media3 的 onVideoSizeChanged
 * 回报 —— 用户看到的就是「滑过去先按旧比例/3:4 摆好，0.5 秒后窗口才变形拉伸」。
 * 现在链接导入阶段（下载完成、还没开播）就把宽高比算好存进这张侧表，
 * 视频页组合邻页时直接取用，第一眼就是正确比例。
 *
 * 与 [SongSourceStore] 同一套方案：Song 表不加列，SharedPreferences 侧表
 * `video_aspect:<songId> = width/height`。歌曲删除后的残键无害（取不到对应歌曲）。
 */
object VideoAspectStore {

    private const val PREFS = "pocket_tune_video_aspects"

    fun save(context: Context, songId: Long, aspect: Float) {
        if (songId <= 0L || !aspect.isFinite() || aspect <= 0f) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("video_aspect:$songId", aspect.toString()).apply()
    }

    /** 返回解析阶段存下的显示宽高比（w/h）；没有记录返回 null。 */
    fun aspectOf(context: Context, songId: Long): Float? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("video_aspect:$songId", null)
            ?.toFloatOrNull()
            ?.takeIf { it.isFinite() && it > 0f }
}
