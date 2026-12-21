package com.pocket.tune.ui.player.styles

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppleMusicUiStateTest {
    @Test fun enteringLyricsShowsControlsUntilTheUserTogglesThem() {
        val entered = AppleMusicUiState().enterLyrics()
        assertTrue(entered.showLyrics)
        assertTrue(entered.controlsVisible)
        val hidden = entered.toggleControls()
        assertFalse(hidden.controlsVisible)
        assertTrue(hidden.toggleControls().controlsVisible)
    }

    @Test fun leavingFromHiddenControlsAndReenteringRestoresThem() {
        val hidden = AppleMusicUiState().enterLyrics().toggleControls()
        val cover = hidden.leaveLyrics()
        assertFalse(cover.showLyrics)
        assertTrue(cover.controlsVisible)
        val lyrics = cover.enterLyrics()
        assertTrue(lyrics.showLyrics)
        assertTrue(lyrics.controlsVisible)
    }
}
