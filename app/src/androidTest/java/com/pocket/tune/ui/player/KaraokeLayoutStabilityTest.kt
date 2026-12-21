package com.pocket.tune.ui.player

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.pocket.tune.auth.LyricLine
import com.pocket.tune.auth.LyricWord
import com.pocket.tune.ui.player.styles.AppleMusicLyricsView
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test

class KaraokeLayoutStabilityTest {
    @get:Rule val compose = createComposeRule()

    @Test fun wordBrightnessAndLiftReuseTheMeasuredParagraph() {
        compose.mainClock.autoAdvance = false
        val position = mutableLongStateOf(1100L)
        val line = LyricLine(1000, 2000, "你好世界", words = listOf(
            LyricWord("你好", 1000, 1000), LyricWord("世界", 2000, 1000)
        ))
        compose.setContent {
            AppleMusicLyricsView(listOf(line), 0, position.longValue, isPlaying = true,
                isPaused = false, modifier = Modifier.size(300.dp, 400.dp))
        }
        compose.mainClock.advanceTimeBy(100)
        fun paragraph(): TextLayoutResult {
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(line.text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            return layouts.single()
        }
        val before = paragraph()
        compose.runOnIdle { position.longValue = 2100L }
        compose.mainClock.advanceTimeBy(200)
        assertSame("Playback highlighting must not lay out the text again", before, paragraph())
    }
}
