package com.pocket.tune.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LetterLyricTimingTest {
    @Test fun longInstrumentalGapDoesNotSlowEntryAndHoldsUntilFade() {
        assertEquals(78f, LetterLyricTiming.displayFrame(6000, 1000, 61000, emptyList()), 0.001f)
        assertEquals(78f, LetterLyricTiming.displayFrame(30000, 1000, 61000, emptyList()), 0.001f)
        assertEquals(78f, LetterLyricTiming.displayFrame(59000, 1000, 61000, emptyList()), 0.001f)
        assertEquals(105.2f, LetterLyricTiming.displayFrame(61000, 1000, 61000, emptyList()), 0.001f)
    }

    @Test fun wordTimedLinesKeepTheirActualWordTimings() {
        val words = listOf(LetterTimedWord(1000, 2000, 1f), LetterTimedWord(2000, 4000, 1f))
        assertEquals(39f, LetterLyricTiming.displayFrame(2000, 1000, 20000, words), 0.001f)
        assertEquals(78f, LetterLyricTiming.displayFrame(4000, 1000, 20000, words), 0.001f)
    }

    @Test fun fadeDoesNotSnapAnUnfinishedEntryToItsEndFrame() {
        val justBefore = LetterLyricTiming.displayFrame(4399, 1000, 5000, emptyList())
        val atFade = LetterLyricTiming.displayFrame(4400, 1000, 5000, emptyList())
        assertTrue(atFade >= justBefore)
        assertTrue(atFade - justBefore < 0.1f)
        var previous = 0f
        for (time in 1000L..5000L step 25L) {
            val current = LetterLyricTiming.displayFrame(time, 1000, 5000, emptyList())
            assertTrue(current >= previous)
            previous = current
        }
        assertEquals(105.2f, previous, 0.001f)
    }
    @Test fun timedWordsAdvanceByTextWidthAndStartAtTheirOwnTimes() {
        val words = listOf(LetterTimedWord(1000, 2000, 1f), LetterTimedWord(2000, 4000, 3f))
        assertEquals(0f, LetterLyricTiming.progress(500, 1000, 4000, words), 0.0001f)
        assertEquals(0.125f, LetterLyricTiming.progress(1500, 1000, 4000, words), 0.0001f)
        assertEquals(0.25f, LetterLyricTiming.progress(2000, 1000, 4000, words), 0.0001f)
        assertEquals(0.625f, LetterLyricTiming.progress(3000, 1000, 4000, words), 0.0001f)
        assertEquals(1f, LetterLyricTiming.progress(4000, 1000, 4000, words), 0.0001f)
    }

    @Test fun plainLrcUsesElapsedLineTimeAndClampsSeekPositions() {
        assertEquals(0f, LetterLyricTiming.progress(0, 1000, 5000, emptyList()), 0.0001f)
        assertEquals(0.5f, LetterLyricTiming.progress(3000, 1000, 5000, emptyList()), 0.0001f)
        assertEquals(1f, LetterLyricTiming.progress(6000, 1000, 5000, emptyList()), 0.0001f)
    }

    @Test fun selectorMovesFromFullyHiddenToFullyShownAndSecondRowStartsLater() {
        assertEquals(1f, LetterLyricTiming.selector(0f, false, 0.5f), 0.0001f)
        assertEquals(0f, LetterLyricTiming.selector(47.6f, false, 0.5f), 0.0001f)
        assertEquals(0f, LetterLyricTiming.layerOpacity(30f, true), 0.0001f)
        assertEquals(1f, LetterLyricTiming.layerOpacity(78f, true), 0.0001f)
        assertEquals(0f, LetterLyricTiming.layerOpacity(105.2f, false), 0.0001f)
        assertEquals(1f, LetterLyricTiming.animatorBlur(12.754f, false), 0.0001f)
        assertEquals(0f, LetterLyricTiming.animatorBlur(47.6f, false), 0.0001f)
    }
}
