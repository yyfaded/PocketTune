package com.pocket.tune.ui.player

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import kotlinx.coroutines.launch
import org.junit.Assert.assertTrue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pocket.tune.data.repo.AppAppearanceSettings
import com.pocket.tune.player.PlayerState
import com.pocket.tune.ui.theme.PocketTuneTheme
import org.junit.Rule
import org.junit.Test

class StylePreviewPlaybackTest {
    @get:Rule val compose = createComposeRule()

    @Test fun unselectedPortraitAndLandscapeCardsReceiveSeeksWhilePaused() {
        val state = mutableStateOf(PlayerState(hasQueue = true, songId = 42L, durationMs = 180_000L))
        compose.setContent {
            PocketTuneTheme {
                CompositionLocalProvider(LocalStylePreviewLyrics provides emptyList()) {
                    PlayerStylePickerPage(
                        current = PlayerStyleClassic, state = state.value,
                        vm = viewModel(factory = PlayerViewModel.Factory), videoSize = null,
                        appearance = AppAppearanceSettings(flowPlayerStyle = 0), defaultCoverVariant = 0,
                        playlistName = null, queueTitle = null, onAttachPreviewVideo = { _, _ -> },
                        onBack = {}, onConfirm = {}
                    )
                }
            }
        }
        fun assertTime(card: String, time: String) {
            val cardMatcher = hasClickAction() and hasAnyDescendant(hasText(card))
            compose.onNode(hasText(time) and hasAnyAncestor(cardMatcher), useUnmergedTree = true)
                .assertExists()
        }
        compose.runOnIdle { state.value = state.value.copy(positionMs = 75_000L) }
        assertTime("一体式", "1:15")
        assertTime("双页式", "1:15")
        compose.onNodeWithText("一体式").performClick()
        compose.runOnIdle { state.value = state.value.copy(positionMs = 12_000L) }
        assertTime("经典", "0:12")
        assertTime("双页式", "0:12")

        compose.onNodeWithText("横屏播放器").performClick()
        compose.onNodeWithText("自适应播放页", useUnmergedTree = true).performScrollTo()
        compose.runOnIdle { state.value = state.value.copy(positionMs = 95_000L) }
        assertTime("自适应播放页", "1:35")
    }

    @Test fun landscapeCategoryTabsMoveWithTheList() {
        lateinit var scrollUp: () -> Unit
        compose.setContent {
            PocketTuneTheme {
                val list = rememberLazyListState()
                val scope = rememberCoroutineScope()
                scrollUp = { scope.launch { list.scrollBy(24f) } }
                CompositionLocalProvider(LocalStylePreviewLyrics provides emptyList()) {
                    PlayerStylePickerPage(
                        current = PlayerStyleCoverClock, state = PlayerState(),
                        vm = viewModel(factory = PlayerViewModel.Factory), videoSize = null,
                        appearance = AppAppearanceSettings(flowPlayerStyle = 0), defaultCoverVariant = 0,
                        playlistName = null, queueTitle = null, onAttachPreviewVideo = { _, _ -> },
                        scrollState = list, onBack = {}, onConfirm = {}
                    )
                }
            }
        }
        val tabs = compose.onNodeWithText("横屏播放器").assertIsDisplayed()
        val start = tabs.getUnclippedBoundsInRoot().top
        compose.runOnIdle { scrollUp() }
        assertTrue(tabs.getUnclippedBoundsInRoot().top < start)
    }
}
