package com.pocket.tune.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocket.tune.player.SpectrumBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 一行歌词：时间戳（毫秒）+ 文本。 */
data class LyricLine(val timeMs: Long, val text: String)

/**
 * 解析 LRC 歌词文本。
 * 支持 [mm:ss.xx] / [mm:ss] / [mm:ss:xxx] 时间标签、一行多时间标签（重复行）、
 * 自动忽略元数据标签（[ti:]/[ar:] 等）与空行，按时间排序。
 */
fun parseLrc(content: String): List<LyricLine> {
    if (content.isBlank()) return emptyList()
    val lines = mutableListOf<LyricLine>()
    val tagRegex = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    for (raw in content.lineSequence()) {
        val line = raw.trim()
        if (line.isEmpty()) continue
        val tags = tagRegex.findAll(line).toList()
        if (tags.isEmpty()) continue
        val text = line.replace(tagRegex, "").trim()
        if (text.isEmpty()) continue
        for (tag in tags) {
            val min = tag.groupValues[1].toIntOrNull() ?: continue
            val sec = tag.groupValues[2].toIntOrNull() ?: continue
            val frac = tag.groupValues[3].ifEmpty { "0" }
            val ms = min * 60_000L + sec * 1000L + frac.padEnd(3, '0').take(3).toInt()
            lines += LyricLine(ms, text)
        }
    }
    return lines.sortedBy { it.timeMs }
}

/** 在音频同目录查找同名 .lrc / .txt 歌词文件（限制体积，避免误读大文本）。 */
fun findLyricFile(audioPath: String?): File? {
    if (audioPath.isNullOrBlank()) return null
    val audio = File(audioPath)
    val dir = audio.parentFile ?: return null
    val base = audio.nameWithoutExtension
    return listOf("$base.lrc", "$base.txt")
        .map { File(dir, it) }
        .firstOrNull { it.isFile && it.length() in 1..512 * 1024 }
}

/** 根据当前歌曲音频路径，IO 线程读取并解析歌词；无歌词返回空列表。 */
@Composable
fun rememberLyrics(audioPath: String?): List<LyricLine> {
    val parsed = produceState<List<LyricLine>?>(initialValue = null, key1 = audioPath) {
        value = withContext(Dispatchers.IO) {
            val file = findLyricFile(audioPath) ?: return@withContext null
            runCatching { parseLrc(file.readText(Charsets.UTF_8)) }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
        }
    }
    return parsed.value ?: emptyList()
}

/**
 * 播放页律动条（真频谱）。
 *
 * ## 数据从哪来
 *
 * [SpectrumTapProcessor]（挂在 ExoPlayer 音频管线里、**不需要任何权限**）从正在播放的
 * PCM 自算 FFT，经 [SpectrumBus] 解码成 48 根条的幅度（含底噪门）发到这里。
 * 本组件自己订阅总线、**只在 draw 阶段读**（快照状态在绘制期读取只触发重绘、
 * 不触发重组），播放全程零重组。
 *
 * ## 为什么看起来是"连续地跟着音乐舞动"而不是一格一格挪
 *
 * 分析节奏约 20Hz，直接画就是一秒最多挪 20 下。
 * 这里维护一份"显示值"，由帧循环驱动**每帧向最新目标逼近**（快起 0.45 / 慢落 0.18），
 * 把采样节奏补成 60fps 的连续运动 —— 采样率不够靠渲染插值补，
 * 这是各类开源可视izer项目的通用做法（2026-10-04 用户要求"要跟着音频跳、别一格一格"）。
 *
 * ## 诚实原则（2026-10-04 定）
 *
 * **没有真频谱数据就安静收平**（刚切歌头几帧 / 播放器没起来），
 * 绝不拿程序生成的假动画冒充频谱 —— 用户明确反对"音乐都没声音条还在跳"。
 *
 * ## 暂停
 *
 * 整排收平（幅度弹簧收到 0，帧循环也停了），不是"抖得小一点"。
 *
 * ## 性能
 *
 * 只用一个 `Canvas`，状态全部读在 draw lambda 里：每帧只触发**重绘**，
 * 不重组任何 composable。
 */
@Composable
fun EqualizerBars(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    barCount: Int = 48,
    maxHeight: Dp = 56.dp
) {    // 幅度：播放 1、暂停 0。用 spring 而不是 tween —— 收下去时略微过冲再收住，就是那个"回弹"。
    // dampingRatio 取 0.6：过冲约 9.5%，足够看得出来，又不会让长条穿到负高度而"闪没"。
    val amplitude = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        amplitude.animateTo(
            targetValue = if (isPlaying) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)
        )
    }

    // 真频谱幅度（0..1，48 根）。
    // ⚠️ 只在下面的 Canvas draw 里读 .value（绘制期读快照 = 只重绘不重组）；
    //    千万别在这里读成局部 val，否则每次 FFT 回调都会重组整个播放页。
    val spectrum = SpectrumBus.levels.collectAsStateWithLifecycle()

    // 显示值：每帧向最新采样逼近（快起慢落），把 20Hz 采样插值成 60fps 连续运动。
    val display = remember(barCount) { FloatArray(barCount) }
    // 重绘标记：帧循环每帧 +1，draw 里读它 → 只重绘、不重组。
    // 样式预览卡内按 LocalStylePreviewActive 门控并限频至 ~30fps，非选中卡零帧循环开销。
    val redrawTick = remember { mutableFloatStateOf(0f) }
    val previewActive = LocalStylePreviewActive.current
    val inPreview = LocalStylePreviewScale.current != null
    val shouldTick = previewActive && (!inPreview || isPlaying)
    LaunchedEffect(shouldTick, inPreview) {
        if (!shouldTick) return@LaunchedEffect
        while (true) {
            if (inPreview) delay(33L) else withFrameNanos { it }
            redrawTick.value += 1f
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(maxHeight)
    ) {
        val n = barCount
        if (n <= 0) return@Canvas
        // 条的粗细与间隙（2026-10-04 用户要求"更细、更稀"）：总宽不变，间隙给大、条自动变细。
        // 想再调：加大 gap = 更稀更细；减小 gap = 更密更粗。
        val gap = 4.dp.toPx()
        val barW = ((size.width - gap * (n - 1)) / n).coerceAtLeast(1f)
        val maxH = size.height
        // 播放时的最低高度（给动态范围留足空间）。
        val floor = maxH * 0.10f
        val amp = amplitude.value
        // draw 阶段读重绘标记：帧循环每帧改它 → 这里每帧重绘（插值才能连续走）。
        @Suppress("UNUSED_EXPRESSION")
        redrawTick.value
        val lv = spectrum.value
        val useReal = lv.size >= n

        for (i in 0 until n) {
            // 目标：真频谱幅度；没有真数据（无权限/没采到）目标 = 0，条安静收平，不假装跳舞。
            val target = if (useReal && i < lv.size) lv[i].coerceIn(0f, 1f) else 0f
            // 快起慢落（按帧）：起跳一拍到位，收尾留一点柔尾，跟拍又不抖。
            val k = if (target > display[i]) 0.45f else 0.18f
            display[i] += (target - display[i]) * k
            val v = display[i]
            val full = floor + (maxH - floor) * v            // 暂停时的高度 = **0**：整排直接消失（用户要求"暂停就不显示、不要高度"）。
            // 早先是"按比例缩到 30%"，结果暂停后留着一排参差不齐的矮条，用户反馈很怪。
            val rest = 0f
            // amp=0 → 高度 0；amp 轻微过冲也不会变负（下面还有 coerceIn 兜底）。
            val h = (rest + (full - rest) * amp).coerceIn(0f, maxH)
            // 平头（2026-10-04 用户要求把圆头改平整）：直接画矩形，不再做半圆角。
            drawRect(
                color = color,
                topLeft = Offset(i * (barW + gap), maxH - h),
                size = Size(barW, h)
            )
        }
    }
}

/**
 * 液态玻璃歌词面板：
 * - 半透明磨砂质感 + 细高光描边
 * - 当前行白色加粗、其他行淡化，随播放自动滚动到中间
 * - 点击任意行跳转到对应时间
 * - 无歌词时显示占位引导
 */
@Composable
fun LyricsGlass(
    lyrics: List<LyricLine>,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val currentIndex = remember(positionMs, lyrics) {
        lyrics.indexOfLast { it.timeMs <= positionMs }
    }
    var panelHeight by remember { mutableStateOf(0) }
    val density = LocalDensity.current

    // 当前行变化时滚动到列表中部
    LaunchedEffect(currentIndex) {
        if (lyrics.isNotEmpty() && currentIndex >= 0) {
            listState.animateScrollToItem(currentIndex.coerceAtLeast(0))
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { panelHeight = it.height }
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        cs.surface.copy(alpha = 0.52f),
                        cs.surface.copy(alpha = 0.30f)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
    ) {
        if (lyrics.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    "♪",
                    style = MaterialTheme.typography.headlineMedium,
                    color = cs.primary.copy(alpha = 0.75f)
                )
                Text(
                    "暂无歌词",
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Text(
                    "把 同名.lrc 歌词文件放到音乐同目录即可显示",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier.padding(top = 6.dp, start = 32.dp, end = 32.dp),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            val halfSpacer = with(density) { ((panelHeight / 2 - 19).coerceAtLeast(0)).toDp() }
            LazyColumn(
                state = listState,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize()
            ) {
                item { Spacer(Modifier.height(halfSpacer)) }
                itemsIndexed(lyrics) { i, line ->
                    val active = i == currentIndex
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clickable { onSeek(line.timeMs) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = line.text,
                            fontSize = if (active) 17.sp else 14.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            color = if (active) Color.White else cs.onSurfaceVariant.copy(alpha = 0.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 28.dp)
                        )
                    }
                }
                item { Spacer(Modifier.height(halfSpacer)) }
            }
        }
    }
}
