package com.pocket.tune.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.pocket.tune.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MenuFollowInteractionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun playlistMenuTracksItsCardAndForwardsADragOnTheMenu() = checkMenu(song = false)
    @Test fun songMenuTracksItsRowAndForwardsADragOnTheMenu() = checkMenu(song = true)

    @Test fun quickSwipeKeepsMovingAfterFingerRelease() {
        compose.mainClock.autoAdvance = false
        var distance = 0f
        compose.setContent {
            Box(Modifier.fillMaxSize().forwardMenuDrag(
                onScroll = { delta -> distance += delta; delta },
                sharedScrollState = null,
                onHorizontalScroll = null,
                onHorizontalDragEnd = null,
                onGestureActive = null
            ).testTag("scrollArea"))
        }
        compose.onNodeWithTag("scrollArea").performTouchInput {
            down(center)
            advanceEventTime(16)
            moveBy(Offset(0f, -90f))
            advanceEventTime(16)
            moveBy(Offset(0f, -90f))
            advanceEventTime(16)
            up()
        }
        val atRelease = distance
        compose.mainClock.advanceTimeBy(250)
        compose.runOnIdle { assertTrue("A fast swipe should continue moving after release", distance < atRelease - 1f) }
        compose.mainClock.autoAdvance = true
    }

    private fun checkMenu(song: Boolean) {
        val originShift = mutableIntStateOf(0)
        val rowShift = mutableIntStateOf(0)
        val anchor = mutableStateOf(Rect.Zero)
        val visible = mutableStateOf(false)
        var forwardedY = 0f
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val label = context.getString(if (song) R.string.song_menu_edit else R.string.playlist_menu_edit)

        compose.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize().offset { IntOffset(0, originShift.intValue) }) {
                    Box(Modifier.align(Alignment.TopEnd).offset {
                        IntOffset((-40).dp.roundToPx(), 260.dp.roundToPx() + rowShift.intValue)
                    }.size(40.dp).onGloballyPositioned {
                        anchor.value = Rect(it.positionInRoot(), Size(it.size.width.toFloat(), it.size.height.toFloat()))
                    }.testTag("anchor"))
                    if (visible.value) {
                        if (song) SongFlClashMenu(
                            uiMaterialMode = 4, anchorState = anchor, backdrop = null,
                            onScroll = { forwardedY += it; it }, onDismiss = {}
                        ) else PlaylistFlClashMenu(
                            uiMaterialMode = 4, anchorState = anchor, backdrop = null,
                            playlistName = "Test", showEdit = true, showDelete = false,
                            onScroll = { forwardedY += it; it }, onDismiss = {}, onPickCover = {},
                            onRename = {}, onEnterReorder = {}, onDelete = {}, onAnchorReady = {}
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.runOnIdle { visible.value = true }
        compose.waitForIdle()
        val initialGap = compose.onNodeWithText(label).fetchSemanticsNode().boundsInRoot.top -
            compose.onNodeWithTag("anchor").fetchSemanticsNode().boundsInRoot.top
        compose.runOnIdle {
            originShift.intValue = with(compose.density) { (-30).dp.roundToPx() }
            rowShift.intValue = with(compose.density) { (-50).dp.roundToPx() }
        }
        compose.waitForIdle()
        val movedGap = compose.onNodeWithText(label).fetchSemanticsNode().boundsInRoot.top -
            compose.onNodeWithTag("anchor").fetchSemanticsNode().boundsInRoot.top
        assertEquals("Menu must stay at the same distance from its anchor", initialGap, movedGap, 2f)
        compose.onNodeWithText(label).performTouchInput {
            down(center)
            moveBy(Offset(0f, -100f))
            moveBy(Offset(0f, -80f))
            up()
        }
        compose.runOnIdle { assertTrue("Drag on the menu should scroll the list", forwardedY < 0f) }
    }
}
