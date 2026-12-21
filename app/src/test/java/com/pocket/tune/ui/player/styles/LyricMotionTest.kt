package com.pocket.tune.ui.player.styles

import com.pocket.tune.auth.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricMotionTest {
    @Test fun seekAndPlaybackResolveTheLastStartedLine() {
        val lines = listOf(
            LyricLine(startTimeMs = 1000, text = "first"),
            LyricLine(startTimeMs = 3000, text = "second"),
            LyricLine(startTimeMs = 5000, text = "third")
        )
        assertEquals(-1, lyricIndexAt(lines, 999))
        assertEquals(0, lyricIndexAt(lines, 1000))
        assertEquals(1, lyricIndexAt(lines, 4999))
        assertEquals(2, lyricIndexAt(lines, 5000))
        assertEquals(0, lyricIndexAt(lines, 1200)) // seek back
    }

    @Test fun lyricSpringStartsAtItsCurrentPositionAndSettlesAtTheNewLine() {
        val spring = ReferenceLyricSpring(start = 120f, initialVelocity = 0f, target = 0f)
        assertEquals(120f, spring.position(0f), 0.001f)
        assertTrue(spring.position(0.2f) in 0f..120f)
        assertEquals(0f, spring.position(2f), 0.01f)
        assertEquals(0f, spring.velocity(2f), 0.1f)
    }

    @Test fun lyricSpringCarriesVelocityWhenRetargeted() {
        val spring = ReferenceLyricSpring(start = 25f, initialVelocity = -35f, target = 80f)
        assertEquals(25f, spring.position(0f), 0.001f)
        assertEquals(-35f, spring.velocity(0f), 0.001f)
        assertEquals(80f, spring.position(2f), 0.01f)
    }
}
