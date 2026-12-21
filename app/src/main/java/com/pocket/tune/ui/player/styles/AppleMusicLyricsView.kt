package com.pocket.tune.ui.player.styles

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import android.os.SystemClock
import com.pocket.tune.ui.player.LocalStylePreviewActive
import com.pocket.tune.ui.player.LocalStylePreviewPlayback
import androidx.compose.runtime.derivedStateOf
import kotlin.math.abs
import kotlin.math.sqrt
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.Modifier
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawWithContent
import com.pocket.tune.auth.LyricLine

/**
 * Apple Music 风格逐字歌词视图（自包含移植版）。
 *
 * 来源：参考项目 Halcyon（Apache-2.0）的 AppleMusicLyricsView / AppleMusicLyricLine /
 * AppleMusicKaraokeText / MiniLyricsEdgeFeather。此处适配 PocketTune 的数据模型
 * （auth.LyricLine：startTimeMs/durationMs/text/translationText/words），并非原版完整实现：
 *  · 保留：行聚焦滚动（focusOffsetRatio，默认 0.12 = 焦点行落在视口 12% 高度处）、
 *    逐字「唱过即抬升」的卡拉 OK 动效、翻译行、上下边缘羽化淡化带、单击行跳转进度、
 *    双击播放/暂停（回调可空：未注册时不挂 onDoubleTap，单击即时响应——原版
 *    `onDoubleTap = onDoubleTap?.let { ... }` 同款，2026-11-04 修复竖屏 HALCYON 页
 *    点歌词没反应：此前永远注册空 lambda，单击要等双击判定窗口、连点两下时第一下被吞）、
 *    长按回调；
 *  · 舍弃（与 Halcyon 设置系统/HDR 深纠缠，避免半残移植）：HDR 高亮窗、3D 透视、
 *    发音标注、背景和声、字号/字体设置流（字号改为固定档，由调用方颜色控制）。
 *
 * 数据约定：调用方传入 `currentIndex`（= 最后一行 startTimeMs <= positionMs 的下标，见
 * HalcyonPlayerPage.lyricIndexAt）与实时 positionMs；有 words 的行逐字动效，没有的行整行淡入。
 */
@Composable
internal fun AppleMusicLyricsView(
    lines: List<LyricLine>,
    currentIndex: Int,
    positionMs: Long,
    isPlaying: Boolean,
    isPaused: Boolean,
    modifier: Modifier = Modifier,
    focusOffsetRatio: Float = 0.12f,
    focusOffset: androidx.compose.ui.unit.Dp? = null,
    onLineClick: (LyricLine) -> Unit = {},
    onLineDoubleClick: (() -> Unit)? = null,
    onLineLongClick: (LyricLine) -> Unit = {},
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.38f),
    translationColor: Color = Color.White.copy(alpha = 0.60f),
    primaryTextSize: Float = 32f,
    secondaryTextSize: Float = 16f,
    showTranslation: Boolean = true,
    wordLiftEnabled: Boolean = true,
    lineSpacing: androidx.compose.ui.unit.Dp = 20.dp,
    userScrollEnabled: Boolean = true,
    focusFirstBeforeStart: Boolean = false
) {
    if (lines.isEmpty()) return
    val density = LocalDensity.current
    val sharedPosition = LocalStylePreviewPlayback.current?.position
    val previewActive = LocalStylePreviewActive.current
    val smoothPosition = sharedPosition ?: remember {
        mutableLongStateOf(positionMs)
    }.also { local ->
        LaunchedEffect(positionMs, isPlaying) {
            val sampledAt = SystemClock.elapsedRealtime()
            local.longValue = positionMs
            if (isPlaying) while (true) withFrameNanos {
                local.longValue = positionMs + (SystemClock.elapsedRealtime() - sampledAt).coerceIn(0L, 350L)
            }
        }
    }
    // Only changing lines invalidates the list. Within a line, only the current text redraws.
    val minimumFocusIndex = if (focusFirstBeforeStart) 0 else -1
    val focusIndex = if (sharedPosition == null) currentIndex else {
        remember(lines, sharedPosition, minimumFocusIndex) {
            derivedStateOf { lyricIndexAt(lines, sharedPosition.longValue).coerceAtLeast(minimumFocusIndex) }
        }.value
    }
    // Halcyon keeps the list and each row alive across line changes, then moves each row
    // with its own spring instead of animating the entire list as one rigid block.
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = focusIndex.coerceIn(0, lines.lastIndex))
    val dragging by listState.interactionSource.collectIsDraggedAsState()
    var deferScroll by remember { mutableStateOf(false) }
    var positioned by remember(lines) { mutableStateOf(false) }
    val shift = remember(listState) { LyricAutoScrollShift() }
    LaunchedEffect(dragging) {
        if (dragging) deferScroll = true
        else if (deferScroll) { delay(2000); deferScroll = false }
    }

    BoxWithConstraints(modifier = modifier) {
        val heightPx = with(density) { maxHeight.toPx() }
        val focusPx = focusOffset?.let { with(density) { it.toPx() }.toInt() }
            ?: (heightPx * focusOffsetRatio.coerceIn(0f, 1f)).toInt()
        if (sharedPosition != null) {
            LaunchedEffect(lines, dragging, deferScroll, focusPx, previewActive) {
                if (dragging || deferScroll || lines.isEmpty()) return@LaunchedEffect
                snapshotFlow { listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset }
                    .filter { it > 0 }.first()
                if (!positioned) {
                    val initTarget = lyricIndexAt(lines, sharedPosition.longValue)
                        .coerceAtLeast(minimumFocusIndex)
                        .coerceIn(0, lines.lastIndex)
                    listState.scrollToItem(initTarget, if (initTarget == 0) 0 else -focusPx)
                    positioned = true
                }
                if (!previewActive) return@LaunchedEffect

                snapshotFlow {
                    lyricIndexAt(lines, sharedPosition.longValue)
                        .coerceAtLeast(minimumFocusIndex)
                        .coerceIn(0, lines.lastIndex)
                }.collect { targetIndex ->
                    val visible = listState.layoutInfo.visibleItemsInfo
                    val item = visible.firstOrNull { it.index == targetIndex }
                    val desiredOffset = if (targetIndex == 0) 0f else focusPx.toFloat()
                    val currentTopIndex = if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
                        0
                    } else {
                        visible.minByOrNull { abs(it.offset - focusPx) }?.index ?: listState.firstVisibleItemIndex
                    }
                    val lineJump = abs(targetIndex - currentTopIndex)
                    val rawDistance = item?.let { it.offset - desiredOffset }
                    if (rawDistance != null && abs(rawDistance) < 1f) return@collect

                    if (item == null || lineJump >= 2 || (rawDistance != null && abs(rawDistance) > heightPx * 0.45f)) {
                        smoothScrollLyricTo(
                            listState = listState,
                            initialTarget = targetIndex,
                            latestTarget = {
                                lyricIndexAt(lines, sharedPosition.longValue)
                                    .coerceAtLeast(minimumFocusIndex)
                                    .coerceIn(0, lines.lastIndex)
                            },
                            focusPx = focusPx,
                            lineCount = lines.size
                        )
                    } else {
                        repeat(3) {
                            val liveItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
                                ?: return@repeat
                            val distance = liveItem.offset - desiredOffset
                            if (abs(distance) < 1f) return@collect
                            if (!listState.isScrollInProgress) {
                                shift.record(distance)
                                listState.dispatchRawDelta(distance)
                            }
                            withFrameNanos { }
                        }
                    }
                }
            }
        } else {
            LaunchedEffect(focusIndex, lines, dragging, deferScroll, focusPx) {
                if (dragging || deferScroll || focusIndex !in lines.indices) return@LaunchedEffect
                snapshotFlow { listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset }
                    .filter { it > 0 }.first()
                if (!positioned) {
                    listState.scrollToItem(focusIndex, -focusPx)
                    positioned = true
                    return@LaunchedEffect
                }
                repeat(3) {
                    val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == focusIndex }
                    if (item == null) {
                        listState.scrollToItem(focusIndex, -focusPx)
                    } else {
                        val distance = item.offset - focusPx.toFloat()
                        if (abs(distance) < 1f) return@LaunchedEffect
                        if (!listState.isScrollInProgress) {
                            shift.record(distance)
                            listState.dispatchRawDelta(distance)
                        }
                    }
                    withFrameNanos { }
                }
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().lyricsEdgeFeather(),
            userScrollEnabled = userScrollEnabled,
            verticalArrangement = Arrangement.spacedBy(lineSpacing),
            contentPadding = PaddingValues(
                top = with(density) { focusPx.toDp() },
                bottom = with(density) { (heightPx - focusPx - 40.dp.toPx()).coerceAtLeast(0f).toDp() }
            )
        ) {
            itemsIndexed(lines, key = { index, line -> "${line.startTimeMs}-$index" }) { index, line ->
                val isCurrent = index == focusIndex
                LyricRow(
                    line = line,
                    nextStartMs = lines.getOrNull(index + 1)?.startTimeMs,
                    isCurrent = isCurrent,
                    positionMs = { if (isCurrent) smoothPosition.longValue else if (index < focusIndex) Long.MAX_VALUE else Long.MIN_VALUE },
                    isPaused = isPaused && userScrollEnabled,
                    distance = index - focusIndex,
                    activeColor = activeColor,
                    inactiveColor = inactiveColor,
                    translationColor = translationColor,
                    primaryTextSize = primaryTextSize,
                    secondaryTextSize = secondaryTextSize,
                    showTranslation = showTranslation,
                    wordLiftEnabled = wordLiftEnabled,
                    onLineClick = onLineClick,
                    onLineDoubleClick = onLineDoubleClick,
                    onLineLongClick = onLineLongClick,
                    modifier = Modifier.referenceLyricRowMotion(
                        targetY = { listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.offset?.toFloat() },
                        enabled = !dragging && !listState.isScrollInProgress,
                        distance = index - focusIndex,
                        maxTravelPx = heightPx,
                        enterShift = shift
                    )
                )
            }
        }
    }
}

/**
 * 单行歌词。非当前行：整行 32% 透明度、按距离再压暗；当前行：逐字卡拉 OK 抬升 + 翻译行。
 */
@Composable
private fun LyricRow(
    line: LyricLine,
    nextStartMs: Long?,
    isCurrent: Boolean,
    positionMs: () -> Long,
    isPaused: Boolean,
    distance: Int,
    activeColor: Color,
    inactiveColor: Color,
    translationColor: Color,
    primaryTextSize: Float,
    secondaryTextSize: Float,
    showTranslation: Boolean,
    wordLiftEnabled: Boolean,
    onLineClick: (LyricLine) -> Unit,
    onLineDoubleClick: (() -> Unit)?,
    onLineLongClick: (LyricLine) -> Unit,
    modifier: Modifier = Modifier
) {
    val easing = CubicBezierEasing(.4f, .1f, 0f, 1f)
    val focus = animateFloatAsState(if (isCurrent) 1f else 0f, tween(450, easing = easing), label = "karaokeFocus")
    val pausedEmphasis = animateFloatAsState(if (isPaused) 1f else 0f, tween(300, easing = easing), label = "karaokePaused")
    val alpha by animateFloatAsState(
        targetValue = if (isCurrent || isPaused) 1f else (0.24f - abs(distance) * 0.025f).coerceAtLeast(0.13f),
        animationSpec = tween(450, easing = easing), label = "lyricAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (isCurrent) 1f else 0.98f,
        animationSpec = tween(450, easing = easing), label = "lyricScale"
    )
    val rowModifier = modifier
        .graphicsLayer { this.alpha = alpha; scaleX = scale; scaleY = scale; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f) }
        .pointerInput(line.startTimeMs, line.text) {
            // 照搬原版 AppleMusicLyricLine 的写法：onDoubleTap 只在回调非空时注册。
            // 注册了空 lambda 也会让单击等双击判定窗口（约 300ms）、连点两下时
            // 第一下的单击被吞——竖屏 HALCYON 页「点歌词没反应、双击却切暂停」的根因。
            detectTapGestures(
                onTap = { onLineClick(line) },
                onDoubleTap = onLineDoubleClick?.let { callback -> { callback() } },
                onLongPress = { onLineLongClick(line) }
            )
        }
    Box(modifier = rowModifier) {
        // The same row is measured in both states, including its translation, so a line
        // becoming active does not abruptly push all the following lines away.
        KaraokeLineText(
            line = line,
            nextStartMs = nextStartMs,
            positionMs = positionMs,
            focus = { focus.value },
            pausedEmphasis = { pausedEmphasis.value },
            color = activeColor,
            inactiveColor = inactiveColor,
            translationColor = translationColor,
            primaryTextSize = primaryTextSize,
            secondaryTextSize = secondaryTextSize,
            showTranslation = showTranslation,
            wordLiftEnabled = wordLiftEnabled && isCurrent
        )
    }
}

/**
 * 当前行：有逐字时间轴 → 每个字按「唱过多少」抬升 + 提亮；
 * 没有时间轴（纯 LRC）→ 按本行时长估算逐字渐亮，不会整行突然变白。
 */
@Composable
internal fun KaraokeLineText(
    line: LyricLine,
    nextStartMs: Long?,
    positionMs: () -> Long,
    focus: () -> Float,
    pausedEmphasis: () -> Float,
    color: Color,
    inactiveColor: Color,
    translationColor: Color,
    primaryTextSize: Float,
    secondaryTextSize: Float,
    showTranslation: Boolean,
    wordLiftEnabled: Boolean,
    textAlign: androidx.compose.ui.text.style.TextAlign = androidx.compose.ui.text.style.TextAlign.Start,
    maxLines: Int = 3,
    unsungScale: Float = 1f
) {
    val glyphs = remember(line, nextStartMs) { karaokeGlyphs(line, nextStartMs) }
    val text = remember(glyphs) { glyphs.joinToString("") { it.text } }
    var textLayout by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    val liftSpring = remember { ReferenceLyricSpring(0f, 0f, 1f, 1f, 9.3f, 25f) }

    androidx.compose.foundation.layout.Column {
        BasicText(
            text = text,
            onTextLayout = { textLayout = it },
            modifier = (if (textAlign == androidx.compose.ui.text.style.TextAlign.Center) {
                Modifier.fillMaxWidth()
            } else Modifier).drawWithCache {
                val layout = textLayout
                var offset = 0
                val bounds = if (layout == null) emptyList() else glyphs.map { glyph ->
                    val first = offset
                    offset += glyph.text.length
                    var box = layout.getBoundingBox(first)
                    for (index in first + 1 until offset) {
                        val next = layout.getBoundingBox(index)
                        box = Rect(minOf(box.left, next.left), minOf(box.top, next.top),
                            maxOf(box.right, next.right), maxOf(box.bottom, next.bottom))
                    }
                    box
                }
                val liftPx = primaryTextSize.sp.toPx() * 0.08f
                onDrawWithContent {
                    if (layout == null) {
                        drawContent()
                    } else {
                        // Only drawing observes the clock and fades. The paragraph and glyph
                        // bounds remain cached: no per-frame SpanStyle/baseline remeasurement.
                        val time = positionMs()
                        val active = focus()
                        val paused = pausedEmphasis()
                        // Settled surrounding lines are a single cached paragraph draw, not
                        // one paragraph draw per glyph on every scrolling frame.
                        if (active <= 0.001f || (paused >= 0.999f && !wordLiftEnabled)) {
                            drawText(layout, color = color)
                            return@onDrawWithContent
                        }
                        glyphs.forEachIndexed { index, glyph ->
                            val box = bounds[index]
                            if (box.width > 0f && box.top < size.height) {
                                val p = karaokeGlyphProgress(time, glyph)
                                val emphasis = 1f - active * (1f - paused) * (1f - p)
                                val lift = if (wordLiftEnabled && time > glyph.startTimeMs) {
                                    liftSpring.position((time - glyph.startTimeMs).coerceAtMost(10000L) / 1000f) * liftPx
                                } else 0f
                                val brightness = emphasis.coerceIn(0f, 1f)
                                val glyphScale = unsungScale + (1f - unsungScale) * brightness
                                withTransform({
                                    if (glyphScale != 1f) {
                                        scale(glyphScale, glyphScale, pivot = Offset(box.center.x, box.bottom - lift))
                                    }
                                    clipRect(box.left, box.top - lift, box.right, box.bottom - lift)
                                }) {
                                    drawText(layout, color = lerp(inactiveColor, color, brightness),
                                        topLeft = Offset(0f, -lift))
                                }
                            }
                        }
                    }
                }
            },
            style = TextStyle(
                fontFamily = com.pocket.tune.ui.theme.LocalAppFontFamily.current,
                fontSize = primaryTextSize.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = (primaryTextSize * 1.18f).sp,
                color = color,
                textAlign = textAlign
            ),
            maxLines = maxLines
        )
        line.translationText?.takeIf { showTranslation && it.isNotBlank() }?.let { translation ->
            androidx.compose.material3.Text(
                text = translation,
                color = translationColor,
                fontFamily = com.pocket.tune.ui.theme.LocalAppFontFamily.current,
                fontSize = secondaryTextSize.sp,
                lineHeight = (secondaryTextSize * 1.33f).sp,
                maxLines = minOf(2, maxLines),
                textAlign = textAlign,
                modifier = if (textAlign == androidx.compose.ui.text.style.TextAlign.Center) {
                    Modifier.fillMaxWidth().padding(top = 3.dp)
                } else Modifier.padding(top = 3.dp)
            )
        }
    }
}

/**
 * 歌词上下边缘羽化（照搬 ScrollingNameLine 的离屏层 + DstIn 竖向渐变掩码，
 * 对应 Halcyon 的 MiniLyricsEdgeFeather）：顶部 10% 淡入、底部 18% 淡出。
 */
internal fun Modifier.lyricsEdgeFeather(
    edgeHeight: androidx.compose.ui.unit.Dp = 36.dp,
    blurRadius: androidx.compose.ui.unit.Dp = 3.dp,
    topEdgeHeight: androidx.compose.ui.unit.Dp = edgeHeight,
    bottomEdgeHeight: androidx.compose.ui.unit.Dp = edgeHeight
): Modifier = composed {
    val density = LocalDensity.current
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val topPx = with(density) { topEdgeHeight.toPx() }
    val bottomPx = with(density) { bottomEdgeHeight.toPx() }
    val blurPx = with(density) { blurRadius.toPx() }.coerceAtLeast(0.01f)
    val effect = remember(viewport, topPx, bottomPx, blurPx) {
        if (Build.VERSION.SDK_INT >= 31 && viewport.height > 0)
            createLyricEdgeRenderEffect(viewport.height.toFloat(), topPx, bottomPx, blurPx).asComposeRenderEffect()
        else null
    }
    clipToBounds().onSizeChanged { viewport = it }.graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
        renderEffect = effect
    }.drawWithCache {
        val stops = lyricEdgeMaskStops(size.height, topPx, bottomPx, soft = false, linearFallback = true)
        val fallback = Brush.verticalGradient(colorStops = stops.map { (at, alpha) -> at to Color.White.copy(alpha = alpha) }.toTypedArray())
        onDrawWithContent {
            drawContent()
            if (Build.VERSION.SDK_INT < 31 || !drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                drawRect(fallback, blendMode = BlendMode.DstIn)
            }
        }
    }
}

internal fun lyricEdgeMaskStops(height: Float, topPx: Float, bottomPx: Float,
    soft: Boolean, linearFallback: Boolean = false): List<Pair<Float, Float>> {
    fun fraction(px: Float) = (px / height.coerceAtLeast(1f)).coerceIn(0f, 0.24f)
    val top = fraction(topPx)
    val bottom = fraction(bottomPx)
    fun alpha(t: Float): Float {
        if (linearFallback) return t
        val fade = t * t * (3f - 2f * t)
        return if (soft) fade * (1f - fade) else fade * fade
    }
    val solid = if (soft && !linearFallback) 0f else 1f
    return buildList {
        if (top > 0f) for (step in 0..8) { val t = step / 8f; add(top * t to alpha(t)) }
        else add(0f to solid)
        if (bottom > 0f) for (step in 8 downTo 0) { val t = step / 8f; add(1f - bottom * t to alpha(t)) }
        else add(1f to solid)
    }
}

@RequiresApi(31)
private fun createLyricEdgeRenderEffect(height: Float, topPx: Float, bottomPx: Float, radius: Float): android.graphics.RenderEffect {
    fun mask(soft: Boolean): android.graphics.RenderEffect {
        val stops = lyricEdgeMaskStops(height, topPx, bottomPx, soft)
        val colors = stops.map { android.graphics.Color.argb((it.second * 255f).roundToInt(), 255, 255, 255) }.toIntArray()
        val shader = android.graphics.LinearGradient(0f, 0f, 0f, height, colors,
            stops.map { it.first }.toFloatArray(), android.graphics.Shader.TileMode.CLAMP)
        return android.graphics.RenderEffect.createShaderEffect(shader)
    }
    val input = android.graphics.RenderEffect.createOffsetEffect(0f, 0f)
    val blurred = android.graphics.RenderEffect.createBlurEffect(radius, radius, android.graphics.Shader.TileMode.DECAL)
    val crispEdges = android.graphics.RenderEffect.createBlendModeEffect(input, mask(false), android.graphics.BlendMode.DST_IN)
    val blurredEdges = android.graphics.RenderEffect.createBlendModeEffect(blurred, mask(true), android.graphics.BlendMode.DST_IN)
    return android.graphics.RenderEffect.createBlendModeEffect(crispEdges, blurredEdges, android.graphics.BlendMode.PLUS)
}

private fun lyricCatchupDurationMs(lineDelta: Int): Long =
    (400f + 95f * sqrt(lineDelta.coerceAtLeast(1).toFloat())).roundToInt().coerceIn(440, 920).toLong()

private fun estimateRemainingLyricDistancePx(
    listState: LazyListState,
    targetIndex: Int,
    focusPx: Int
): Float? {
    val layoutInfo = listState.layoutInfo
    val visible = layoutInfo.visibleItemsInfo
    if (visible.isEmpty()) return null
    val desiredOffset = if (targetIndex == 0) 0f else focusPx.toFloat()
    val targetItem = visible.firstOrNull { it.index == targetIndex }
    if (targetItem != null) return targetItem.offset - desiredOffset
    val spacing = layoutInfo.mainAxisItemSpacing
    val avgStep = (visible.sumOf { it.size + spacing }.toFloat() / visible.size).coerceAtLeast(1f)
    val first = visible.first()
    val last = visible.last()
    return when {
        targetIndex > last.index -> last.offset + (targetIndex - last.index) * avgStep - desiredOffset
        targetIndex < first.index -> first.offset - (first.index - targetIndex) * avgStep - desiredOffset
        else -> null
    }
}

private suspend fun smoothScrollLyricTo(
    listState: LazyListState,
    initialTarget: Int,
    latestTarget: () -> Int,
    focusPx: Int,
    lineCount: Int
) {
    if (lineCount <= 0) return
    val clampedInitial = initialTarget.coerceIn(0, lineCount - 1)
    val visibleNow = listState.layoutInfo.visibleItemsInfo
    val startAnchor = visibleNow.firstOrNull()?.index ?: listState.firstVisibleItemIndex
    if (abs(clampedInitial - startAnchor) > 80) {
        val jumpStart = if (clampedInitial > startAnchor) {
            (clampedInitial - 50).coerceAtLeast(0)
        } else {
            (clampedInitial + 50).coerceAtMost(lineCount - 1)
        }
        listState.scrollToItem(jumpStart, if (jumpStart == 0) 0 else -focusPx)
    }

    listState.scroll {
        var goal = clampedInitial
        val anchorAtStart = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.index ?: listState.firstVisibleItemIndex
        var durationNanos = lyricCatchupDurationMs(abs(goal - anchorAtStart)) * 1_000_000L
        var startNanos = withFrameNanos { it }
        var ePrev = 0f
        var stuckFrames = 0

        while (true) {
            val frameNanos = withFrameNanos { it }
            val liveGoal = latestTarget().coerceIn(0, lineCount - 1)
            if (liveGoal != goal) {
                val retargetDelta = abs(liveGoal - goal)
                goal = liveGoal
                if (retargetDelta > 2) {
                    val anchorNow = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.index
                        ?: listState.firstVisibleItemIndex
                    durationNanos = lyricCatchupDurationMs(abs(goal - anchorNow)) * 1_000_000L
                    startNanos = frameNanos
                    ePrev = 0f
                    stuckFrames = 0
                }
            }

            val remaining = estimateRemainingLyricDistancePx(listState, goal, focusPx) ?: break
            if (abs(remaining) < 0.75f && ePrev > 0.85f) break

            val u = ((frameNanos - startNanos).toFloat() / durationNanos.coerceAtLeast(1L)).coerceIn(0f, 1f)
            val eCurr = FastOutSlowInEasing.transform(u)
            val denom = 1f - ePrev
            val step = if (u >= 1f || denom <= 1e-4f) {
                remaining
            } else {
                remaining * ((eCurr - ePrev) / denom).coerceIn(0f, 1f)
            }
            ePrev = eCurr

            val consumed = if (abs(step) > 0.05f) scrollBy(step) else 0f
            if (abs(step) > 1f && abs(consumed) < 0.5f) {
                stuckFrames++
                if (stuckFrames >= 2) break
            } else {
                stuckFrames = 0
            }

            if (u >= 1f) {
                for (attempt in 0 until 3) {
                    val finalRemaining = estimateRemainingLyricDistancePx(listState, goal, focusPx) ?: break
                    if (abs(finalRemaining) < 0.75f) break
                    val finalConsumed = scrollBy(finalRemaining)
                    if (abs(finalConsumed) < 0.5f) break
                    withFrameNanos { }
                }
                break
            }
        }
        // Hold isScrollInProgress for one settled frame so newly entered rows capture
        // their final layout offset before ReferenceLyricMotion re-enables.
        withFrameNanos { }
    }
}
