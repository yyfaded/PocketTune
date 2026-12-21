package com.pocket.tune.ui.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LandscapeBackGestureTest {
    @Test fun inwardSwipeReturnsButTapsAndShortDragsDoNot() {
        assertTrue(landscapeBackSwipeCompletes(80f, 10f, 64f))
        assertFalse(landscapeBackSwipeCompletes(0f, 0f, 64f))
        assertFalse(landscapeBackSwipeCompletes(40f, 0f, 64f))
    }

    @Test fun LyricScrollingAndOutwardSwipesDoNotReturn() {
        assertFalse(landscapeBackSwipeCompletes(80f, 120f, 64f))
        assertFalse(landscapeBackSwipeCompletes(-100f, 0f, 64f))
        assertFalse(landscapeBackSwipeCompletes(60f, 0f, 64f))
    }
}
