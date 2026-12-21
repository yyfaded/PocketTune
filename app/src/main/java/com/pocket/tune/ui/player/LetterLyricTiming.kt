package com.pocket.tune.ui.player

/** Timing inputs recovered from letter/layer2/data.json in the reference package. */
internal data class LetterTimedWord(val startMs: Long, val endMs: Long, val width: Float)

internal object LetterLyricTiming {
    const val END_FRAME = 105.2f
    private const val MAX_UNTIMED_ENTRY_MS = 5000L

    /** KRC progress follows the measured width of completed words and the current word. */
    fun progress(positionMs: Long, startMs: Long, endMs: Long, words: List<LetterTimedWord>): Float {
        if (words.isEmpty()) {
            val entryDuration = (endMs - startMs).coerceIn(1L, MAX_UNTIMED_ENTRY_MS)
            return ((positionMs - startMs).toFloat() / entryDuration).coerceIn(0f, 1f)
        }
        val total = words.sumOf { it.width.coerceAtLeast(0f).toDouble() }.toFloat()
        if (total <= 0f) return 0f
        var elapsedWidth = 0f
        for (word in words) {
            if (positionMs < word.startMs) break
            val fraction = ((positionMs - word.startMs).toFloat() /
                (word.endMs - word.startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
            elapsedWidth += word.width.coerceAtLeast(0f) * fraction
            if (fraction < 1f) break
        }
        return (elapsedWidth / total).coerceIn(0f, 1f)
    }

    fun frame(progress: Float): Float = progress.coerceIn(0f, 1f) * END_FRAME

    /** Finish entering, hold completely still, then fade close to the actual line end. */
    fun displayFrame(positionMs: Long, startMs: Long, endMs: Long, words: List<LetterTimedWord>): Float {
        val entry = progress(positionMs, startMs, endMs, words) * 78f
        val lineDuration = (endMs - startMs).coerceAtLeast(1L)
        val fadeDuration = (lineDuration * 0.15f).toLong().coerceIn(1L, 1400L)
        val fadeStart = endMs - fadeDuration
        if (positionMs < fadeStart) return entry
        val fade = ((positionMs - fadeStart).toFloat() / fadeDuration).coerceIn(0f, 1f)
        // Frames 78–94 look identical once entry has finished. If it has not,
        // jumping directly to 94 would abruptly snap unfinished glyphs into place.
        val entryAtFadeStart = progress(fadeStart, startMs, endMs, words) * 78f
        val fadeBase = if (entryAtFadeStart >= 77.999f) 94f else entryAtFadeStart
        return maxOf(entry, fadeBase + (END_FRAME - fadeBase) * fade)
    }

    fun fraction(frame: Float, start: Float, end: Float): Float =
        ((frame - start) / (end - start)).coerceIn(0f, 1f)

    /** Native range selector shape 2: midpoint against a moving [offset, offset + 1] window. */
    fun selector(frame: Float, secondRow: Boolean, midpoint: Float): Float {
        val t = if (secondRow) fraction(frame, 30.8f, 78f) else fraction(frame, 0f, 47.6f)
        val offset = -1f + 2f * t
        return (midpoint - offset).coerceIn(0f, 1f)
    }

    fun animatorOpacity(frame: Float, secondRow: Boolean): Float =
        if (secondRow) fraction(frame, 59.31f, 78f) else fraction(frame, 28.91f, 47.6f)

    fun animatorBlur(frame: Float, secondRow: Boolean): Float =
        if (secondRow) 1f - fraction(frame, 30.8f, 65.6457f)
        else 1f - fraction(frame, 12.754f, 47.6f)

    fun layerOpacity(frame: Float, secondRow: Boolean): Float =
        if (secondRow && frame < 30.8f) 0f else 1f - fraction(frame, 94f, END_FRAME)
}
