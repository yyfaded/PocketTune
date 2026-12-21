package com.pocket.tune.island

import android.os.Build
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class MusicIslandCardTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun fadedWavesStayInsideExpandedPlayerAndBlankStageDoesNotOpenIt() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
        val stageBounds = IslandBounds(0f, 0f, 300f, 220f)
        val geometry = IslandGeometry(
            compact = IslandBounds(85f, 12f, 130f, 40f),
            expanded = IslandBounds(20f, 12f, 260f, 196f),
            cutoutContentInset = 0f,
            compactGap = 0f,
            cutout = null,
            animationWindow = stageBounds
        )
        val track = IslandTrack("test", "", "Sample", "PocketTune", false, 0L, 120_000L, 0L, 0f)
        var expanded by mutableStateOf(false)
        compose.setContent {
            val context = LocalContext.current
            val settings = remember(context) {
                FadedMusicIslandPreset.load(context).let {
                    it.copy(toggles = it.toggles + (IslandToggle.DYNAMIC_ACCENT to false))
                }
            }
            Box(Modifier.size(300.dp, 220.dp).background(Color.White).testTag("musicIslandStage")) {
                MusicIslandCard(
                    track = track,
                    settings = settings,
                    power = IslandPowerPolicy.resolve(settings, IslandDevicePower()),
                    geometry = geometry,
                    window = stageBounds,
                    expanded = expanded,
                    animate = false,
                    routeName = null,
                    onGesture = { if (it == IslandGesture.TAP) expanded = !expanded },
                    onAction = {},
                    onSeek = {}
                )
            }
        }

        val stage = compose.onNodeWithTag("musicIslandStage")
        fun centerPixel(y: Float): Color {
            val image = stage.captureToImage()
            return image.toPixelMap()[image.width / 2, (image.height * y / 220f).toInt()]
        }

        assertEquals(Color.Black.toArgb(), centerPixel(48f).toArgb())
        stage.performTouchInput { click(Offset(center.x, height * 0.7f)) }
        compose.runOnIdle { assertTrue(!expanded) }

        stage.performTouchInput { click(Offset(center.x, height * (32f / 220f))) }
        compose.runOnIdle { assertTrue(expanded) }
        assertEquals(Color.Black.toArgb(), centerPixel(18f).toArgb())
        assertTrue(centerPixel(202f).blue > 0.1f)
        assertEquals(Color.White.toArgb(), centerPixel(215f).toArgb())
    }

    @Test
    fun expandedControlsKeepTheirLayoutWithOrWithoutACameraInBothPlayerStyles() {
        val stage = IslandBounds(0f, 0f, 300f, 220f)
        var style by mutableStateOf(IslandPlayerStyle.STANDARD)
        var design by mutableStateOf(IslandDesign.COVER)
        var withCamera by mutableStateOf(false)
        val track = IslandTrack("layout", "", "Sample", "PocketTune", false, 0L, 120_000L, 0L, 0f)
        compose.setContent {
            val settings = MusicIslandSettings(
                playerStyle = style, design = design,
                numbers = mapOf(IslandNumber.OFFSET_Y to 3f, IslandNumber.EXPANDED_HEIGHT to 196f)
            )
            val geometry = IslandGeometry.resolve(settings, stage.width, stage.height, false,
                cutoutCenter = if (withCamera) stage.centerX else null,
                cutoutTop = 6f, cutoutBottom = 38f, cutoutWidth = 30f)
            Box(Modifier.size(300.dp, 220.dp)) {
                MusicIslandCard(track = track, settings = settings,
                    power = IslandPowerPolicy.resolve(settings, IslandDevicePower()), geometry = geometry,
                    window = stage, expanded = true, animate = false, routeName = null,
                    onGesture = {}, onAction = {}, onSeek = {})
            }
        }

        fun bounds(label: String) = compose.onNodeWithContentDescription(label, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        for (playerStyle in IslandPlayerStyle.entries) {
            val labels = listOf("播放进度", "上一首", "播放", "下一首") +
                if (playerStyle == IslandPlayerStyle.NOTIFICATION_CENTER) listOf("收藏", "加入歌单") else emptyList()
            for (islandDesign in IslandDesign.entries) {
                compose.runOnIdle { style = playerStyle; design = islandDesign; withCamera = false }
                val original = labels.map(::bounds)
                compose.runOnIdle { withCamera = true }
                assertEquals("$playerStyle / $islandDesign", original, labels.map(::bounds))
            }
        }
    }

    @Test
    fun compactTapReachesTheIslandBeforeAnyExpandedScrollLayerExists() {
        val stage = IslandBounds(0f, 0f, 300f, 230f)
        val compactBounds = IslandBounds(82.5f, 12f, 135f, 35f)
        val geometry = IslandGeometry(
            compact = compactBounds, expanded = IslandBounds(10f, 12f, 280f, 188f),
            cutoutContentInset = 0f, compactGap = 0f, cutout = null, animationWindow = stage
        )
        var style by mutableStateOf(IslandPlayerStyle.STANDARD)
        var design by mutableStateOf(IslandDesign.COVER)
        var expanded by mutableStateOf(false)
        val track = IslandTrack("tap", "", "Sample", "PocketTune", false, 0L, 120_000L, 0L, 0f)
        compose.setContent {
            val settings = MusicIslandSettings(playerStyle = style, design = design)
            Box(Modifier.size(300.dp, 230.dp).testTag("tapStage")) {
                MusicIslandCard(track = track, settings = settings,
                    power = IslandPowerPolicy.resolve(settings, IslandDevicePower()), geometry = geometry,
                    window = stage, expanded = expanded, animate = false, routeName = null,
                    onGesture = { if (it == IslandGesture.TAP) expanded = true }, onAction = {}, onSeek = {})
            }
        }
        for (playerStyle in IslandPlayerStyle.entries) {
            for (islandDesign in IslandDesign.entries) {
                compose.runOnIdle { style = playerStyle; design = islandDesign; expanded = false }
                compose.onNodeWithTag("tapStage").performTouchInput {
                    click(Offset(center.x, height * (compactBounds.y + compactBounds.height / 2f) / stage.height))
                }
                compose.runOnIdle { assertTrue("$playerStyle / $islandDesign compact tap must expand", expanded) }
            }
        }
    }

    @Test
    fun fixedFrameKeepsMovedControlsVisibleAndTappableWithoutScrolling() {
        val stage = IslandBounds(0f, 0f, 300f, 230f)
        val expandedBounds = IslandBounds(10f, 12f, 280f, 188f)
        val geometry = IslandGeometry(
            compact = IslandBounds(82.5f, 12f, 135f, 35f), expanded = expandedBounds,
            cutoutContentInset = 0f, compactGap = 0f, cutout = null, animationWindow = stage
        )
        var style by mutableStateOf(IslandPlayerStyle.STANDARD)
        var design by mutableStateOf(IslandDesign.COVER)
        var direction by mutableStateOf(LayoutDirection.Ltr)
        var playActions = 0
        val track = IslandTrack("shift", "", "Sample", "PocketTune", false, 0L, 120_000L, 0L, 0f)
        compose.setContent {
            val settings = MusicIslandSettings(playerStyle = style, design = design)
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                Box(Modifier.size(300.dp, 230.dp).testTag("shiftStage")) {
                    MusicIslandCard(track = track, settings = settings,
                        power = IslandPowerPolicy.resolve(settings, IslandDevicePower()), geometry = geometry,
                        window = stage, expanded = true, animate = false, routeName = null,
                        onGesture = {}, onAction = { if (it == IslandAction.PLAY_PAUSE) playActions++ },
                        onSeek = {})
                }
            }
        }
        val stageBounds = compose.onNodeWithTag("shiftStage").fetchSemanticsNode().boundsInRoot
        val pxPerDp = stageBounds.width / stage.width
        val islandBottom = stageBounds.top + expandedBounds.bottom * pxPerDp
        for (playerStyle in IslandPlayerStyle.entries) {
            for ((islandDesign, rtl) in listOf(IslandDesign.COVER to LayoutDirection.Ltr, IslandDesign.TITLE to LayoutDirection.Rtl)) {
                compose.runOnIdle { style = playerStyle; design = islandDesign; direction = rtl }
                val play = compose.onNodeWithContentDescription("播放", useUnmergedTree = true)
                compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy)).assertCountEquals(0)
                val bounds = play.fetchSemanticsNode().boundsInRoot
                assertTrue(bounds.height > 0f)
                assertTrue(bounds.bottom <= islandBottom + 1f)
                play.performTouchInput { click() }
            }
        }
        compose.runOnIdle { assertEquals(4, playActions) }
    }

    @Test
    fun tappingTheTimelineSeeksOnceAndSlidesFromTheCurrentPosition() {
        val stage = IslandBounds(0f, 0f, 320f, 220f)
        val geometry = IslandGeometry(
            compact = IslandBounds(90f, 10f, 140f, 35f),
            expanded = IslandBounds(10f, 10f, 300f, 200f),
            cutoutContentInset = 0f, compactGap = 0f,
            cutout = null, animationWindow = stage
        )
        val settings = MusicIslandSettings()
        var position by mutableStateOf(20_000L)
        var seeks = 0
        compose.setContent {
            Box(Modifier.size(320.dp, 220.dp)) {
                MusicIslandCard(
                    track = IslandTrack("seek-test", "", "Sample", "PocketTune", false,
                        position, 100_000L, SystemClock.elapsedRealtime(), 0f),
                    settings = settings, power = IslandPowerPolicy.resolve(settings, IslandDevicePower()),
                    geometry = geometry, window = stage, expanded = true, animate = false, routeName = null,
                    onGesture = {}, onAction = {},
                    onSeek = {
                        seeks++
                        position = it
                    }
                )
            }
        }
        val timeline = compose.onNodeWithContentDescription("播放进度")
        fun displayed() = timeline.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
        assertEquals(.2f, displayed(), .01f)

        compose.mainClock.autoAdvance = false
        timeline.performTouchInput { click(Offset(width * .8f, center.y)) }
        compose.mainClock.advanceTimeBy(120)
        assertTrue(displayed() > .2f && displayed() < .78f)
        compose.mainClock.advanceTimeBy(240)
        assertEquals(.8f, displayed(), .02f)
        compose.runOnIdle {
            assertEquals(1, seeks)
            assertTrue(position in 78_000L..82_000L)
        }
    }

    @Test
    fun expandedWindowConsumesTheDismissalGestureBeforeAllowingOutsidePressesAgain() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val context = instrumentation.targetContext
            var dismissals = 0
            var swipes = 0
            val window = MusicIslandWindow(context, { dismissals++ }, onSwipeUp = { swipes++ }, onSystemBack = {}, onWindowDetached = {}) {}
            val display = IslandBounds(0f, 0f, 320f, 720f)
            val card = IslandHitArea(IslandBounds(20f, 10f, 280f, 200f), 35f, 35f)
            window.setTouchableArea(card)
            window.configureTouch(display, captureOutside = true)
            val density = context.resources.displayMetrics.density
            fun touch(action: Int, x: Float = 160f, y: Float = 400f): Boolean {
                val event = MotionEvent.obtain(0L, 0L, action, x * density, y * density, 0)
                return try { window.root.dispatchTouchEvent(event) } finally { event.recycle() }
            }
            try {
                assertTrue(touch(MotionEvent.ACTION_DOWN))
                assertEquals(0, dismissals)
                assertTrue(touch(MotionEvent.ACTION_UP))
                assertEquals(1, dismissals)
                assertTrue(touch(MotionEvent.ACTION_DOWN, y = 100f))
                assertTrue(touch(MotionEvent.ACTION_MOVE, x = 210f, y = 98f))
                assertTrue(touch(MotionEvent.ACTION_UP, x = 210f, y = 98f))
                assertEquals(0, swipes)
                assertTrue(touch(MotionEvent.ACTION_DOWN, y = 140f))
                assertTrue(touch(MotionEvent.ACTION_MOVE, y = 90f))
                assertTrue(touch(MotionEvent.ACTION_UP, y = 90f))
                assertEquals(1, swipes)
                assertEquals(1, dismissals)
                window.configureTouch(display, captureOutside = false)
                assertFalse(touch(MotionEvent.ACTION_DOWN))
            } finally {
                window.close()
            }
        }
    }
}
