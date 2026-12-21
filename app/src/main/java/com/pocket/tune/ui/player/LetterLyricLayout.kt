package com.pocket.tune.ui.player

/** Layout decisions for the classic player's letter lyric effect. */
internal object LetterLyricLayout {
    /**
     * LRC has no word boundaries. Keep Latin words together for line breaking, but
     * allow ideographs to break individually. Rendering still animates graphemes.
     */
    fun lexicalSegments(graphemes: List<String>): List<String> {
        val segments = mutableListOf<String>()
        var previousWasWord = false
        for (grapheme in graphemes) {
            val codePoint = grapheme.codePointAt(0)
            val whitespace = Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint)
            val ideograph = codePoint in 0x3400..0x9fff || codePoint in 0xf900..0xfaff ||
                codePoint in 0x20000..0x3134f || codePoint in 0xac00..0xd7af ||
                codePoint in 0x3040..0x30ff
            val word = Character.isLetterOrDigit(codePoint) && !ideograph
            when {
                whitespace && segments.isNotEmpty() -> segments[segments.lastIndex] += grapheme
                word && previousWasWord -> segments[segments.lastIndex] += grapheme
                else -> segments.add(grapheme)
            }
            previousWasWord = word
        }
        return segments
    }

    /**
     * The reference drawer only splits when the measured row exceeds its width.
     * It searches the first two thirds of the word list for a space, starting at
     * the second word; when none is available it falls back to the middle word.
     */
    fun splitIndex(segments: List<String>, widths: List<Float>, maxWidth: Float): Int? {
        require(segments.size == widths.size)
        if (segments.size < 2 || widths.sum() <= maxWidth) return null
        val searchEnd = (segments.size * 2 / 3).coerceAtMost(segments.lastIndex)
        for (index in 1 until searchEnd) {
            val last = segments[index].lastOrNull()
            if (last != null && (last.isWhitespace() || Character.isSpaceChar(last))) return index + 1
        }
        return (segments.size / 2).coerceIn(1, segments.lastIndex)
    }
}

/** Interpolates the player's 300 ms position samples without resetting each frame. */
internal class LetterPlaybackClock(initialPositionMs: Long, initialTimeMs: Long) {
    private var anchorPosition = initialPositionMs.toDouble()
    private var anchorTime = initialTimeMs
    private var correction = 0.0
    private var playing = false

    fun update(positionMs: Long, isPlaying: Boolean, nowMs: Long) {
        val predicted = positionAt(nowMs)
        val drift = positionMs - predicted
        if (!isPlaying || !playing || kotlin.math.abs(drift) > 250.0) {
            anchorPosition = positionMs.toDouble()
            correction = 0.0
        } else {
            anchorPosition = predicted
            correction = drift
        }
        anchorTime = nowMs
        playing = isPlaying
    }

    fun positionAt(nowMs: Long): Double {
        if (!playing) return anchorPosition
        val elapsed = (nowMs - anchorTime).coerceIn(0L, 700L).toDouble()
        return anchorPosition + elapsed + correction * (elapsed / 300.0).coerceIn(0.0, 1.0)
    }
}
