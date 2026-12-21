package com.pocket.tune.ui.profile

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import com.pocket.tune.ui.theme.PocketTuneTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MusicIslandDrawerTest {
    @get:Rule val compose = createComposeRule()

    @Test fun eachDrawerGrowsWithTheListAndShrinksAtTheTop() {
        showSettings()
        val titles = listOf(
            "尺寸与几何形状", "行为与外观", "动画调节", "个性化定制", "省电设置"
        )
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(5)
        compose.onNodeWithText("流体材质").assertDoesNotExist()
        for (title in titles) {
            compose.onNodeWithText(title).performScrollTo().performClick()
            val pane = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)
            val sheet = compose.onNode(pane)
            val list = compose.onNode(hasScrollToIndexAction() and hasAnyAncestor(pane))
            val baseTop = sheet.fetchSemanticsNode().boundsInRoot.top

            repeat(2) { list.performTouchInput { swipeUp() } }
            assertEquals("Full-height drawer for $title", 0f, sheet.fetchSemanticsNode().boundsInRoot.top, 3f)
            list.performScrollToIndex(0)
            repeat(2) { list.performTouchInput { swipeDown() } }
            assertEquals("Resting position for $title", baseTop, sheet.fetchSemanticsNode().boundsInRoot.top, 3f)

            Espresso.pressBack()
            sheet.assertDoesNotExist()
            compose.onNodeWithText(title).assertIsDisplayed()
        }
    }

    @Test fun tappingPreviewMovesTheRowsBelowItInThePageAndDrawer() {
        showSettings()
        val enable = compose.onNodeWithText("启用音乐灵动岛")
        val enableTop = enable.fetchSemanticsNode().boundsInRoot.top
        compose.onNodeWithText("展开预览").performClick()
        assertTrue(enable.fetchSemanticsNode().boundsInRoot.top > enableTop)
        compose.onNodeWithText("收起预览").performClick()
        assertEquals(enableTop, enable.fetchSemanticsNode().boundsInRoot.top, 2f)

        val title = "尺寸与几何形状"
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(5)
        compose.onNodeWithText(title).performClick()
        val pane = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)
        val list = compose.onNode(hasScrollToIndexAction() and hasAnyAncestor(pane))
        repeat(2) { list.performTouchInput { swipeUp() } }
        list.performScrollToIndex(0)
        val presets = compose.onNodeWithText("快捷预设")
        val presetsTop = presets.fetchSemanticsNode().boundsInRoot.top
        compose.onNode(hasText("展开预览") and hasAnyAncestor(pane)).performClick()
        assertTrue(presets.fetchSemanticsNode().boundsInRoot.top > presetsTop)
        compose.onNode(hasText("收起预览") and hasAnyAncestor(pane)).performClick()
        assertEquals(presetsTop, presets.fetchSemanticsNode().boundsInRoot.top, 2f)

        Espresso.pressBack()
        compose.onNode(pane).assertDoesNotExist()
        compose.onNodeWithText(title).assertIsDisplayed()
    }

    @Test fun tappingAboveDrawerClosesItAndLeavesPreviewCollapsed() {
        showSettings()
        val title = "尺寸与几何形状"
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(5)
        compose.onNodeWithText(title).performClick()
        val drawer = compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title))
        val drawerTop = drawer.fetchSemanticsNode().boundsInRoot.top
        assertTrue(drawerTop > 0f)

        compose.onRoot().performTouchInput { click(Offset(center.x, drawerTop / 2f)) }

        drawer.assertDoesNotExist()
        list.performScrollToIndex(0)
        compose.onNodeWithText("展开预览").assertIsDisplayed()
    }

    private fun showSettings() {
        compose.setContent {
            PocketTuneTheme {
                MusicIslandSettingsPage(top = 24.dp, bottom = 24.dp, materialMode = 0, onBack = {})
            }
        }
    }
}
