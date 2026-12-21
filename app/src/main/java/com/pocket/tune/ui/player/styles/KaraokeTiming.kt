package com.pocket.tune.ui.player.styles

import com.pocket.tune.auth.LyricLine
import com.pocket.tune.auth.LyricWord
import java.text.BreakIterator
import java.util.Locale

private fun karaokeGraphemes(text: String): List<String> {
    val iterator = BreakIterator.getCharacterInstance(Locale.ROOT).apply { setText(text) }
    return buildList {
        var start = iterator.first()
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            add(text.substring(start, end))
            start = end
            end = iterator.next()
        }
    }
}

/** Keep Unicode glyphs intact; split multi-character timing tokens into a smooth reading sweep. */
internal fun karaokeGlyphs(
    line: LyricLine,
    nextStartMs: Long?,
    splitGraphemes: (String) -> List<String> = ::karaokeGraphemes
): List<LyricWord> {
    fun split(token: LyricWord): List<LyricWord> {
        val glyphs = splitGraphemes(token.text)
        val count = glyphs.size.coerceAtLeast(1)
        val duration = token.durationMs.coerceAtLeast(0L)
        return glyphs.mapIndexed { index, text ->
            val offset = duration * index / count
            LyricWord(text, token.startTimeMs + offset, duration * (index + 1) / count - offset)
        }
    }
    if (line.hasWordTiming) return line.words.flatMap(::split)
    // Plain LRC has no real word timestamps. Distribute its line interval as a visual fallback.
    val duration = line.durationMs.takeIf { it > 0L }
        ?: nextStartMs?.minus(line.startTimeMs)?.takeIf { it > 0L }
        ?: 4000L
    return split(LyricWord(line.text, line.startTimeMs, duration))
}

/** Brightness follows playback time, so pauses freeze the sweep and seeks work in both directions. */
internal fun karaokeGlyphProgress(positionMs: Long, glyph: LyricWord): Float {
    if (positionMs < glyph.startTimeMs) return 0f
    if (glyph.durationMs <= 0L) return 1f
    val t = ((positionMs - glyph.startTimeMs).toFloat() / glyph.durationMs).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
