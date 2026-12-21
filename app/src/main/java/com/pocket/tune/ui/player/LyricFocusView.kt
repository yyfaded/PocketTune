package com.pocket.tune.ui.player

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.pocket.tune.auth.LyricLine
import com.pocket.tune.auth.LyricsRepository
import com.pocket.tune.auth.RemoteSongRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 选择页的多个只读预览共享同一次歌词读取。null 表示普通播放器页面。 */
internal val LocalStylePreviewLyrics = staticCompositionLocalOf<List<LyricLine>?> { null }

/**
 * 歌词数据加载与缓存（保留给播放页和后续歌词设计使用）
 */
@Composable
fun rememberLyricLines(
    songId: Long?,
    title: String,
    artist: String,
    durationMs: Long
): List<LyricLine> {
    LocalStylePreviewLyrics.current?.let { return it }
    val remote = remember(songId, title, artist) {
        RemoteSongRegistry.forTransientId(songId) ?: RemoteSongRegistry.forName(title, artist)
    }
    var lines by remember(songId, title) {
        mutableStateOf(
            LyricsRepository.cached(title, artist, durationMs) ?: emptyList()
        )
    }
    LaunchedEffect(songId, title, artist, durationMs) {
        if (title.isBlank()) {
            lines = emptyList()
            return@LaunchedEffect
        }
        val loaded = LyricsRepository.load(title, artist, durationMs, remote)
        lines = loaded
    }
    return lines
}

/**
 * 歌词组件：
 * 用户 2026-10-25 要求：已完全清空此处的歌词动效代码，只保留插槽，
 * 供后续重新设计全新歌词展示动效。2026-10-29 起 dinglie_xida / caveat_semibold 已从工程删除。
 */
@Composable
fun LyricFocusView(
    lines: List<LyricLine>,
    positionMs: Long,
    isPlaying: Boolean = false,
    songTitle: String = "",
    songArtist: String = "",
    modifier: Modifier = Modifier,
    lineColor: Color = Color.White
) {
    // 暂不渲染任何动效，占位留空
    Box(modifier = modifier)
}

/**
 * 歌词墨色自适应（根据封面深浅走黑白）
 */
@Composable
fun rememberLyricInk(path: String?): Color {
    val context = LocalContext.current
    var ink by remember(path) { mutableStateOf(Color.White) }
    LaunchedEffect(path) {
        if (path.isNullOrBlank()) {
            ink = Color.White
            return@LaunchedEffect
        }
        val luminance = withContext(Dispatchers.IO) { coverLuminance(context, path) }
        ink = if (luminance != null && luminance > 0.62f) Color(0xFF15151A) else Color.White
    }
    return ink
}

private fun coverLuminance(context: Context, path: String): Float? {
    return try {
        val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = 8 }
        val bitmap = if (path.startsWith("content://")) {
            context.contentResolver.openInputStream(android.net.Uri.parse(path))?.use {
                android.graphics.BitmapFactory.decodeStream(it, null, options)
            }
        } else {
            android.graphics.BitmapFactory.decodeFile(path, options)
        } ?: return null
        var sum = 0f
        var count = 0
        val stepX = (bitmap.width / 8).coerceAtLeast(1)
        val stepY = (bitmap.height / 8).coerceAtLeast(1)
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val c = bitmap.getPixel(x, y)
                sum += (0.2126f * android.graphics.Color.red(c) +
                    0.7152f * android.graphics.Color.green(c) +
                    0.0722f * android.graphics.Color.blue(c)) / 255f
                count++
                x += stepX
            }
            y += stepY
        }
        bitmap.recycle()
        if (count == 0) null else sum / count
    } catch (t: Throwable) {
        null
    }
}
