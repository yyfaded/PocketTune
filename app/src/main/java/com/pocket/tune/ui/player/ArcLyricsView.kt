package com.pocket.tune.ui.player

import com.pocket.tune.ui.player.styles.karaokeGlyphProgress
import com.pocket.tune.ui.player.styles.karaokeGlyphs
import com.pocket.tune.ui.player.styles.lyricIndexAt
import android.icu.text.BreakIterator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import kotlin.math.abs
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import com.pocket.tune.auth.LyricLine
import com.pocket.tune.auth.LyricWord
import java.util.Locale

private data class LetterLine(
    val text: String,
    val timedSegments: List<String>,
    val startMs: Long,
    val endMs: Long,
    val words: List<LetterTimedWord>
)
private data class LetterGlyph(val timing: LyricWord, val width: Float) {
    val text: String get() = timing.text
}
private data class LetterSegment(val text: String, val glyphs: List<LetterGlyph>) {
    val width: Float = glyphs.sumOf { it.width.toDouble() }.toFloat()
}

private fun letterGraphemes(text: String): List<String> {
    val iterator = BreakIterator.getCharacterInstance(Locale.ROOT).apply { setText(text) }
    val result = mutableListOf<String>()
    var start = iterator.first()
    var end = iterator.next()
    while (end != BreakIterator.DONE) {
        result.add(text.substring(start, end))
        start = end
        end = iterator.next()
    }
    return result
}

/** Give each offscreen blur a generous surface while keeping its measured text size unchanged. */
private fun Modifier.lyricOverscan(horizontal: Dp, vertical: Dp, unboundedText: Boolean = false): Modifier = layout { measurable, constraints ->
    val h = horizontal.roundToPx()
    val v = vertical.roundToPx()
    val expanded = constraints.offset(horizontal = h * 2, vertical = v * 2).copy(
        minWidth = 0, minHeight = 0,
        maxWidth = if (unboundedText) Constraints.Infinity else constraints.offset(horizontal = h * 2, vertical = v * 2).maxWidth
    )
    val child = measurable.measure(expanded)
    val width = constraints.constrainWidth((child.width - h * 2).coerceAtLeast(0))
    val height = constraints.constrainHeight((child.height - v * 2).coerceAtLeast(0))
    layout(width, height) { child.placeRelative(-h, -v) }
}

private val firstScaleEase = CubicBezierEasing(0.333f, 0f, 0.27f, 1f)
private val secondScaleEase = CubicBezierEasing(0.333f, 0f, 0.26f, 1f)
private val horizontalEase = CubicBezierEasing(0.167f, 0.12f, 0.05f, 1f)

@Composable
internal fun ArcLyricsView(
    lines: List<LyricLine>, positionMs: Long, isPlaying: Boolean,
    durationMs: Long, color: Color, modifier: Modifier = Modifier
) {
    if (lines.isEmpty()) return
    val previewPlayback = LocalStylePreviewPlayback.current
    val inPreview = previewPlayback != null
    val smoothPosition = previewPlayback?.position
        ?: rememberInterpolatedPlaybackPosition(lines, positionMs, durationMs, isPlaying)
    val lineIndex by remember(smoothPosition, lines) {
        derivedStateOf { lyricIndexAt(lines, smoothPosition.longValue) }
    }
    var lastPreviewIndex by remember(lines) { mutableIntStateOf(lineIndex) }
    val previewJump = remember(lines) { Animatable(1f) }
    var previewJumpDir by remember(lines) { mutableFloatStateOf(1f) }
    if (inPreview) {
        LaunchedEffect(lines, lineIndex) {
            val prev = lastPreviewIndex
            if (prev != lineIndex) {
                lastPreviewIndex = lineIndex
                if (lineIndex >= 0 && abs(lineIndex - prev) > 1) {
                    previewJumpDir = if (lineIndex > prev) 1f else -1f
                    previewJump.snapTo(0f)
                    previewJump.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
                }
            }
        }
    }
    val line = lines.getOrNull(lineIndex) ?: return
    if (line.text.isBlank()) return
    val nextStart = lines.getOrNull(lineIndex + 1)?.startTimeMs
    val measurer = rememberTextMeasurer(cacheSize = 128)
    val textStyle = LocalTextStyle.current.merge(TextStyle(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold))
    // Measuring every word of a long track during the card's first layout blocks all five cards.
    val model = remember(line, nextStart, durationMs, measurer, textStyle) {
        val explicitEnd = (line.startTimeMs + line.durationMs).takeIf { line.durationMs > 0L }
        val end = (explicitEnd ?: nextStart ?: durationMs.takeIf { it > line.startTimeMs }
            ?: line.startTimeMs + 5000L).let { candidate ->
            if (nextStart != null) minOf(candidate, nextStart) else candidate
        }.coerceAtLeast(line.startTimeMs + 1L)
        val raw = line.words.filter { it.text.isNotEmpty() }
        val timed = raw.let {
            if (raw.joinToString("") { it.text } != line.text) emptyList() else
                raw.mapIndexed { i, word ->
                    val wordEnd = raw.getOrNull(i + 1)?.startTimeMs
                        ?: (word.startTimeMs + word.durationMs.coerceAtLeast(1L))
                    LetterTimedWord(word.startTimeMs, wordEnd.coerceAtLeast(word.startTimeMs + 1L),
                        measurer.measure(word.text, style = textStyle, maxLines = 1, softWrap = false).size.width.toFloat())
                }
        }
        val segments = if (timed.isNotEmpty() && raw.size > 1) raw.map { it.text } else emptyList()
        LetterLine(line.text, segments, line.startTimeMs, end, timed)
    }
    val inLine by remember(model, smoothPosition) { derivedStateOf { smoothPosition.longValue < model.endMs } }
    if (!inLine) return
    val segments = remember(line, model, measurer, textStyle) {
        val timedLine = line.copy(
            durationMs = model.endMs - model.startMs,
            words = if (model.words.isEmpty()) emptyList() else line.words
        )
        val glyphs = karaokeGlyphs(timedLine, nextStart, ::letterGraphemes).iterator()
        val segmentTexts = model.timedSegments.ifEmpty {
            LetterLyricLayout.lexicalSegments(letterGraphemes(model.text))
        }
        segmentTexts.map { text ->
            val segmentGlyphs = buildList {
                var length = 0
                while (length < text.length && glyphs.hasNext()) {
                    val glyph = glyphs.next()
                    val width = measurer.measure(glyph.text, style = textStyle, maxLines = 1, softWrap = false).size.width
                    add(LetterGlyph(glyph, width.toFloat()))
                    length += glyph.text.length
                }
            }
            LetterSegment(text, segmentGlyphs)
        }
    }
    val inactiveColor = color.copy(alpha = color.alpha * 0.38f)
    val frame by remember(model, smoothPosition) { derivedStateOf {
        LetterLyricTiming.displayFrame(smoothPosition.longValue, model.startMs, model.endMs, model.words)
    } }
    BoxWithConstraints(
        modifier.graphicsLayer {
            if (inPreview && previewJump.value < 0.999f) {
                val p = previewJump.value
                alpha = p
                translationY = (1f - p) * 28.dp.toPx() * previewJumpDir
            }
        }
    ) {
        val density = LocalDensity.current
        val availablePx = (with(density) { maxWidth.toPx() } - with(density) { 4.dp.toPx() }).coerceAtLeast(1f)
        val firstRowTravelDistance = maxWidth * (168f / 1080f)
        val rows = remember(segments, availablePx) {
            val split = LetterLyricLayout.splitIndex(
                segments.map { it.text }, segments.map { it.width }, availablePx * 0.88f
            )
            if (split == null) listOf(segments.flatMap { it.glyphs })
            else listOf(segments.take(split).flatMap { it.glyphs }, segments.drop(split).flatMap { it.glyphs })
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            rows.forEachIndexed { rowIndex, row ->
                val second = rowIndex == 1
                val align = if (rows.size == 1) Alignment.CenterHorizontally else if (second) Alignment.End else Alignment.Start
                val rowWidth = row.sumOf { it.width.toDouble() }.toFloat().coerceAtLeast(1f)
                val maxRowWidth = availablePx * if (rows.size == 2) 0.8f else 1f
                val fontScale = (maxRowWidth / rowWidth).coerceIn(0.01f, 1f)
                val midpoints = remember(row, rowWidth) {
                    var previousWidth = 0f
                    row.map { glyph ->
                        val midpoint = (previousWidth + glyph.width * 0.5f) / rowWidth
                        previousWidth += glyph.width
                        midpoint
                    }
                }
                // The reference's second text layer uses two stable random orders
                // for its opacity and blur selectors; the falling first layer is ordered.
                val opacityOrder = remember(row, model.text, second) {
                    if (second) row.indices.shuffled(kotlin.random.Random(model.text.hashCode()))
                    else row.indices.toList()
                }
                val blurOrder = remember(row, model.text, second) {
                    if (second) row.indices.shuffled(kotlin.random.Random(model.text.hashCode() xor 0x51a7))
                    else opacityOrder
                }
                Row(Modifier.align(align).lyricOverscan(36.dp, 64.dp)
                    .graphicsLayer {
                        val f = frame
                        alpha = LetterLyricTiming.layerOpacity(f, second)
                        val layerProgress = if (second) LetterLyricTiming.fraction(f, 30.8f, 78f)
                            else LetterLyricTiming.fraction(f, 0f, 78f)
                        val scale = 1f + if (second) 0.2f * (1f - secondScaleEase.transform(layerProgress))
                            else 0.3f * (1f - firstScaleEase.transform(layerProgress))
                        scaleX = scale
                        scaleY = scale
                        translationX = if (second) 0f else firstRowTravelDistance.toPx() *
                            (1f - horizontalEase.transform(LetterLyricTiming.fraction(f, 0f, 47.6f)))
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }.padding(horizontal = 36.dp, vertical = 64.dp)) {
                    row.forEachIndexed { index, glyph ->
                        if (glyph.text.all { it.isWhitespace() || Character.isSpaceChar(it) }) {
                            Spacer(Modifier.width(with(density) { (glyph.width * fontScale).toDp() }))
                        } else BasicText(
                            text = glyph.text,
                            color = { lerp(inactiveColor, color, karaokeGlyphProgress(smoothPosition.longValue, glyph.timing)) },
                            style = textStyle.copy(fontSize = (28f * fontScale).sp),
                            maxLines = 1, softWrap = false, overflow = TextOverflow.Visible,
                            modifier = Modifier.lyricOverscan(36.dp, 64.dp, unboundedText = true)
                                .graphicsLayer {
                                    val f = frame
                                    val selected = LetterLyricTiming.selector(f, second, midpoints[opacityOrder[index]])
                                    val charScale = if (second) 1f else 1f + 1.2f * selected
                                    transformOrigin = TransformOrigin(0.5f, 0.62f)
                                    scaleX = charScale
                                    scaleY = charScale
                                    translationY = if (second) 0f else (-200f / 110f) * selected *
                                        (1f - LetterLyricTiming.fraction(f, 0f, 28.4f)) * (28f * fontScale).sp.toPx()
                                    alpha = 1f - selected * (1f - LetterLyricTiming.animatorOpacity(f, second))
                                    compositingStrategy = CompositingStrategy.ModulateAlpha
                                }
                                .graphicsLayer {
                                    val f = frame
                                    val selected = LetterLyricTiming.selector(f, second, midpoints[blurOrder[index]])
                                    val radius = 5.dp.toPx() * selected * LetterLyricTiming.animatorBlur(f, second)
                                    renderEffect = if (radius > 0f) BlurEffect(radius, radius, TileMode.Decal) else null
                                }
                                .padding(horizontal = 36.dp, vertical = 64.dp))
                    }
                }
            }
        }
    }
}
