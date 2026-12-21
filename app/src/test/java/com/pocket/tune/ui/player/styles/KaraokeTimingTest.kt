package com.pocket.tune.ui.player.styles

import com.pocket.tune.auth.LyricLine
import com.pocket.tune.auth.LyricWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KaraokeTimingTest {
    @Test fun timedLyricsKeepCompletedGlyphsBrightAndFutureGlyphsDim() {
        val glyphs = karaokeGlyphs(LyricLine(1000, 1000, "你好", words = listOf(
            LyricWord("你", 1000, 400), LyricWord("好", 1600, 400)
        )), null)
        assertEquals(1f, karaokeGlyphProgress(1500, glyphs[0]), 0f)
        assertEquals(0f, karaokeGlyphProgress(1500, glyphs[1]), 0f)
        assertEquals(0.5f, karaokeGlyphProgress(1800, glyphs[1]), 0.001f)
    }

    @Test fun brightnessIsContinuousAndRewindsOnSeek() {
        val glyph = LyricWord("你", 1000, 400)
        val values = (1000L..1400L step 10L).map { karaokeGlyphProgress(it, glyph) }
        assertTrue(values.zipWithNext().all { (a, b) -> b >= a && b - a < 0.04f })
        assertEquals(1f, karaokeGlyphProgress(2000, glyph), 0f)
        assertEquals(0f, karaokeGlyphProgress(500, glyph), 0f)
        assertEquals(0.5f, karaokeGlyphProgress(1200, glyph), 0.001f)
    }

    @Test fun plainLrcUsesTheNextLineAsItsFallbackInterval() {
        val glyphs = karaokeGlyphs(LyricLine(1000, text = "你好世界"), 3000)
        assertEquals(listOf(1000L, 1500L, 2000L, 2500L), glyphs.map { it.startTimeMs })
        assertEquals(listOf(500L, 500L, 500L, 500L), glyphs.map { it.durationMs })
        assertEquals(1f, karaokeGlyphProgress(2100, glyphs[1]), 0f)
        assertEquals(0f, karaokeGlyphProgress(2100, glyphs[3]), 0f)
    }

    @Test fun splittingRetainsSurrogatesCombiningMarksAndTimingGaps() {
        val glyphs = karaokeGlyphs(LyricLine(1000, text = "😀é 好", words = listOf(
            LyricWord("😀é", 1000, 600), LyricWord(" 好", 2200, 400)
        )), null)
        assertEquals("😀é 好", glyphs.joinToString("") { it.text })
        assertEquals("😀", glyphs[0].text)
        assertEquals("é", glyphs[1].text)
        assertEquals(2200L, glyphs[2].startTimeMs)
    }

    @Test fun emptyAndZeroDurationTokensAreSafe() {
        assertTrue(karaokeGlyphs(LyricLine(1000, text = ""), null).isEmpty())
        val glyph = LyricWord("字", 1000, 0)
        assertEquals(0f, karaokeGlyphProgress(999, glyph), 0f)
        assertEquals(1f, karaokeGlyphProgress(1000, glyph), 0f)
    }

    @Test fun finalLrcLineHasABoundedFallbackAndPreservesDeclaredDuration() {
        assertEquals(4000L, karaokeGlyphs(LyricLine(1000, text = "字"), null).single().durationMs)
        assertEquals(6000L, karaokeGlyphs(LyricLine(1000, 6000, "字"), 2000).single().durationMs)
    }
}
