package com.pocket.tune.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LetterLyricLayoutTest {
    @Test fun longEnglishLyricUsesTheFirstEligibleWordBoundary() {
        val text = List(10) { "DA" }.joinToString(" ")
        val segments = LetterLyricLayout.lexicalSegments(text.map { it.toString() })
        assertEquals(10, segments.size)
        val split = LetterLyricLayout.splitIndex(segments, List(10) { 3f }, 20f)
        assertEquals(2, split)
        assertEquals("DA DA ", segments.take(split!!).joinToString(""))
        assertEquals(8, segments.drop(split).size)
        assertEquals(text, segments.joinToString(""))
    }

    @Test fun splitUsesLyricWordGroupsInsteadOfEqualCharacterCounts() {
        val words = listOf("两个", "三个字", "五个字一组", "六个字一整组")
        val split = LetterLyricLayout.splitIndex(words, List(4) { 30f }, 60f)
        assertEquals(2, split)
        assertEquals(5, words.take(split!!).joinToString("").length)
        assertEquals(11, words.drop(split).joinToString("").length)
    }

    @Test fun shortRowsStayOnOneLineAndLongCjkFallsBackToWordMiddle() {
        val words = listOf("我", "们", "一", "起", "歌", "唱")
        assertNull(LetterLyricLayout.splitIndex(words, List(6) { 10f }, 60f))
        assertEquals(3, LetterLyricLayout.splitIndex(words, List(6) { 10f }, 45f))
    }

    @Test fun glyphSelectorProgressesFromLeftToRight() {
        val left = LetterLyricTiming.selector(15f, false, 0.05f)
        val right = LetterLyricTiming.selector(15f, false, 0.95f)
        assertTrue(left < right)
        assertEquals(0f, LetterLyricTiming.selector(47.6f, false, 0.95f), 0.0001f)
    }

    @Test fun positionSamplesDoNotPullAnimationBackwardsAndSeeksStillSnap() {
        val clock = LetterPlaybackClock(1000L, 0L)
        clock.update(1000L, true, 0L)
        assertEquals(1300.0, clock.positionAt(300L), 0.001)
        clock.update(1280L, true, 300L)
        assertEquals(1300.0, clock.positionAt(300L), 0.001)
        assertTrue(clock.positionAt(450L) > clock.positionAt(300L))
        assertEquals(1580.0, clock.positionAt(600L), 0.001)
        clock.update(5000L, true, 600L)
        assertEquals(5000.0, clock.positionAt(600L), 0.001)
        clock.update(5100L, false, 700L)
        assertEquals(5100.0, clock.positionAt(1000L), 0.001)
    }
}
