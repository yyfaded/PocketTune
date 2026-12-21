package com.pocket.tune.island

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicIslandSettingsTest {
    @Test
    fun adaptiveMusicSwipesUseTheReferenceDirectionsInEitherIslandSize() {
        val settings = MusicIslandSettings(actions = mapOf(IslandGesture.LEFT to IslandAction.NONE, IslandGesture.RIGHT to IslandAction.NONE))
        assertEquals(IslandAction.PREVIOUS, musicIslandGestureAction(settings, IslandGesture.LEFT, expanded = false, idle = false))
        assertEquals(IslandAction.PREVIOUS, musicIslandGestureAction(settings, IslandGesture.LEFT, expanded = true, idle = false))
        assertEquals(IslandAction.NEXT, musicIslandGestureAction(settings, IslandGesture.RIGHT, expanded = true, idle = false))
        assertEquals(IslandAction.NONE, musicIslandGestureAction(settings, IslandGesture.LEFT, expanded = true, idle = true))
        val withoutAdaptive = settings.copy(toggles = mapOf(IslandToggle.ADAPTIVE_GESTURES to false))
        assertEquals(IslandAction.NONE, musicIslandGestureAction(withoutAdaptive, IslandGesture.LEFT, expanded = false, idle = false))
    }

    @Test
    fun tapToExpandAndOtherGesturesWorkWhenActive() {
        val settings = MusicIslandSettings()
        assertEquals(IslandAction.EXPANSION, musicIslandGestureAction(settings, IslandGesture.TAP, expanded = false, idle = false))
        assertEquals(IslandAction.PREVIOUS, musicIslandGestureAction(settings, IslandGesture.LEFT, expanded = true, idle = false))
        assertEquals(IslandAction.NONE, musicIslandGestureAction(settings, IslandGesture.TAP, expanded = false, idle = true))
    }

    @Test
    fun geometryControlsUseTheReferenceRanges() {
        assertEquals(75f, IslandNumber.WIDTH.normalize(0f), 0.001f)
        assertEquals(500f, IslandNumber.WIDTH.normalize(600f), 0.001f)
        assertEquals(120f, IslandNumber.HEIGHT.normalize(150f), 0.001f)
        assertEquals(-50f, IslandNumber.OFFSET_Y.normalize(-100f), 0.001f)
        assertEquals(150f, IslandNumber.EXPANDED_OFFSET_Y.normalize(200f), 0.001f)
        assertEquals(100f, IslandNumber.EXPANDED_RADIUS.normalize(120f), 0.001f)
    }

    @Test
    fun rotationLockKeepsTheIslandInItsPortraitLayout() {
        val settings = MusicIslandSettings(toggles = mapOf(IslandToggle.LOCK_LANDSCAPE_ROTATION to true))
        assertFalse(musicIslandLandscapeLayout(settings, physicalLandscape = true))
        assertFalse(musicIslandLandscapeLayout(settings, physicalLandscape = false))
        assertTrue(musicIslandLandscapeLayout(settings.copy(toggles = emptyMap()), physicalLandscape = true))
    }

    @Test
    fun referenceAnimationPresetsKeepTheirSeparateExpandAndCollapseValues() {
        val bouncy = IslandAnimation.BOUNCY.values()
        assertEquals(180f, bouncy[IslandNumber.EXPAND_STIFFNESS]!!, 0.001f)
        assertEquals(280f, bouncy[IslandNumber.COLLAPSE_STIFFNESS]!!, 0.001f)
        assertEquals(1.12f, bouncy[IslandNumber.SQUASH_EXPAND]!!, 0.001f)
        assertEquals(500f, bouncy[IslandNumber.SQUASH_DURATION]!!, 0.001f)
        val gentle = IslandAnimation.GENTLE.values()
        assertEquals(900f, IslandNumber.SQUASH_DURATION.bound(gentle[IslandNumber.SQUASH_DURATION]!!), 0.001f)
    }
    @Test
    fun lowBatteryAndSystemSaverSelectTheirConfiguredPolicy() {
        val settings = MusicIslandSettings(ultraTrigger = IslandPowerTrigger.BATTERY)
        assertEquals(IslandPowerLevel.STANDARD, IslandPowerPolicy.resolve(settings, IslandDevicePower(75)).level)
        assertEquals(IslandPowerLevel.ECO, IslandPowerPolicy.resolve(settings, IslandDevicePower(20)).level)
        assertEquals(IslandPowerLevel.ECO, IslandPowerPolicy.resolve(settings, IslandDevicePower(75, systemSaver = true)).level)
        assertEquals(IslandPowerLevel.ULTRA, IslandPowerPolicy.resolve(settings, IslandDevicePower(10)).level)
        assertEquals(IslandPowerLevel.STANDARD, IslandPowerPolicy.resolve(settings, IslandDevicePower(10, charging = true)).level)
        assertEquals(IslandPowerLevel.STANDARD, IslandPowerPolicy.resolve(settings, IslandDevicePower()).level)
    }

    @Test
    fun ultraPolicyLimitsWorkAndAppliesIndividualOverrides() {
        val settings = MusicIslandSettings(
            ultraTrigger = IslandPowerTrigger.ALWAYS,
            numbers = mapOf(IslandNumber.FPS to 120f),
            toggles = mapOf(IslandToggle.DIM_BACKGROUND to true)
        )
        val limited = IslandPowerPolicy.resolve(settings, IslandDevicePower())
        assertEquals(30, limited.fps)
        assertTrue(limited.oled)
        assertTrue(limited.frozenCompact)
        assertFalse(limited.motionBlur)
        assertFalse(limited.dynamicLight)
        assertFalse(limited.materialEffects)
        assertFalse(limited.visualizer)
        assertFalse(limited.dimming)

        val custom = settings.copy(toggles = settings.toggles + mapOf(
            IslandToggle.ULTRA_LIMIT_FPS to false,
            IslandToggle.ULTRA_OLED to false,
            IslandToggle.ECO_NO_DIMMING to false,
            IslandToggle.ECO_NO_MATERIAL to false,
            IslandToggle.ECO_NO_VISUALIZER to false
        ))
        val restored = IslandPowerPolicy.resolve(custom, IslandDevicePower())
        assertEquals(120, restored.fps)
        assertFalse(restored.oled)
        assertTrue(restored.dimming)
        assertTrue(restored.materialEffects)
        assertTrue(restored.visualizer)
    }

    @Test
    fun islandPaletteUsesTheOriginalOrderAndBlackAsTheFallback() {
        assertEquals(listOf(0xff000000.toInt(), 0xff444444.toInt(), 0xffcccccc.toInt()), IslandColor.entries.map { it.argb })
        assertEquals(IslandColor.BLACK, MusicIslandSettings().color)
        assertEquals(IslandColor.DARK_GRAY, IslandColor.fromArgb(0xff444444.toInt()))
        assertEquals(IslandColor.BLACK, IslandColor.fromArgb(0xff15171c.toInt()))
    }

    @Test
    fun roundedIslandCornersCountAsOutsideThePlayer() {
        val area = IslandHitArea(IslandBounds(20f, 10f, 200f, 180f), 30f, 45f)
        assertFalse(area.contains(22f, 12f))
        assertFalse(area.contains(218f, 188f))
        assertTrue(area.contains(120f, 11f))
        assertTrue(area.contains(21f, 70f))
        assertFalse(area.contains(220f, 70f))
    }

    @Test
    fun motionBlurTracksFrameSizeChangesInEitherDirectionAndClampsToReferenceLimit() {
        assertEquals(0f, islandMotionBlurRadius(0f), .0001f)
        assertEquals(2.4f, islandMotionBlurRadius(3f), .0001f)
        assertEquals(2.4f, islandMotionBlurRadius(-3f), .0001f)
        assertEquals(.32f, islandMotionBlurRadius(.4f), .0001f)
        assertEquals(14f, islandMotionBlurRadius(40f), .0001f)
    }

    @Test
    fun upwardSwipeCollapsesExpandedMusicEvenWithFadedDismissNotificationMapping() {
        val settings = MusicIslandSettings(actions = mapOf(IslandGesture.UP to IslandAction.DISMISS_NOTIFICATION))
        assertEquals(IslandAction.COLLAPSE, musicIslandGestureAction(settings, IslandGesture.UP, expanded = true, idle = false))
        assertEquals(IslandAction.DISMISS_NOTIFICATION,
            musicIslandGestureAction(settings, IslandGesture.UP, expanded = false, idle = false))
    }

    @Test
    fun overlayWindowBoundsContainBothFramesDuringAnimation() {
        val settings = MusicIslandSettings(numbers = mapOf(
            IslandNumber.OFFSET_X to 150f, IslandNumber.OFFSET_Y to 95f,
            IslandNumber.EXPANDED_OFFSET_Y to -22f, IslandNumber.CENTER_SHIFT to -100f,
            IslandNumber.EXPANDED_WIDTH to 500f, IslandNumber.EXPANDED_HEIGHT to 210f
        ))
        val geometry = IslandGeometry.resolve(settings, 320f, 240f, false)
        val union = geometry.window(expanded = false, transitioning = true)
        for (bounds in listOf(geometry.compact, geometry.expanded)) {
            assertTrue(bounds.x >= union.x && bounds.y >= union.y)
            assertTrue(bounds.right <= union.right && bounds.bottom <= union.bottom)
        }
        assertTrue(union.right <= 320f && union.bottom <= 240f)
        assertEquals(geometry.compact, geometry.window(expanded = false, transitioning = false))
        assertEquals(geometry.expanded, geometry.window(expanded = true, transitioning = false))
    }

    @Test
    fun honorsCutoutAndCentersOnLandscapeWhenSet() {
        val settings = MusicIslandSettings(
            numbers = mapOf(IslandNumber.OFFSET_X to 9f, IslandNumber.CENTER_SHIFT to 12f))
        val portrait = IslandGeometry.resolve(settings, 390f, 820f, false, cutoutCenter = 150f, cutoutBottom = 29f)
        assertEquals(159f, portrait.compact.x + portrait.compact.width / 2f, 0.001f)
        assertEquals(8f, portrait.compact.y, 0.001f)
        assertEquals(0f, portrait.cutoutContentInset, 0.001f)
        val landscape = IslandGeometry.resolve(settings, 820f, 390f, true, cutoutCenter = 150f, cutoutBottom = 29f)
        assertEquals(410f, landscape.compact.x + landscape.compact.width / 2f, 0.001f)
        assertEquals(410f, landscape.expanded.x + landscape.expanded.width / 2f, 0.001f)
        assertEquals(0f, landscape.cutoutContentInset, 0.001f)
    }

    @Test
    fun cutoutKeepsCompactClearanceButDoesNotMoveExpandedPanel() {
        val settings = MusicIslandSettings()
        val geometry = IslandGeometry.resolve(settings, 400f, 800f, false,
            cutoutCenter = 200f, cutoutBottom = 35f, cutoutWidth = 32f)
        val cutout = checkNotNull(geometry.cutout)
        assertEquals(200f, cutout.x + cutout.width / 2f, 0.001f)
        assertEquals(35f, cutout.bottom, 0.001f)
        assertTrue(geometry.compactGap > 0f)
        val withoutCutout = IslandGeometry.resolve(settings, 400f, 800f, false)
        assertEquals(0f, withoutCutout.compactGap, 0.001f)
        for ((style, inset) in listOf(IslandPlayerStyle.STANDARD to 12f, IslandPlayerStyle.NOTIFICATION_CENTER to 11f)) {
            val options = settings.copy(playerStyle = style)
            val withCamera = IslandGeometry.resolve(options, 400f, 800f, false,
                cutoutCenter = 200f, cutoutBottom = 35f, cutoutWidth = 32f)
            val withoutCamera = IslandGeometry.resolve(options, 400f, 800f, false)
            assertEquals(withoutCamera.expanded, withCamera.expanded)
            assertEquals(inset, style.headerInset, 0.001f)
        }
    }

    @Test
    fun dimensionsPreserveAutoAndClampManualValues() {
        assertEquals(0f, IslandNumber.COMPACT_WIDTH.normalize(0f), 0.001f)
        assertEquals(80f, IslandNumber.COMPACT_WIDTH.normalize(25f), 0.001f)
        assertEquals(350f, IslandNumber.COMPACT_WIDTH.normalize(1_000f), 0.001f)
        assertEquals(28f, IslandNumber.COMPACT_HEIGHT.normalize(5f), 0.001f)
        assertEquals(100f, IslandNumber.EXPANDED_WIDTH.normalize(50f), 0.001f)
        assertEquals(400f, IslandNumber.EXPANDED_WIDTH.normalize(1_000f), 0.001f)
        assertEquals(30f, IslandNumber.EXPANDED_HEIGHT.normalize(10f), 0.001f)
        assertEquals(450f, IslandNumber.EXPANDED_HEIGHT.normalize(1_000f), 0.001f)
        assertEquals(IslandNumber.WIDTH.default, IslandNumber.WIDTH.normalize(Float.NaN), 0.001f)
        assertEquals(0.33f, IslandNumber.EXPAND_DAMPING.normalize(0.333f), 0.001f)
    }

    @Test
    fun fadedStretchUsesTheSourceKeyframesAndStartsFromTheInterruptedScale() {
        assertEquals(0.94f, musicIslandSquash(0L, 600, 1.25f, 0.94f), 0.0001f)
        assertEquals(1.25f, musicIslandSquash(150L, 600, 1.25f, 1f), 0.0001f)
        assertEquals(0.75f, musicIslandSquash(300L, 600, 1.25f, 1f), 0.0001f)
        assertEquals(1.05f, musicIslandSquash(450L, 600, 1.25f, 1f), 0.0001f)
        assertEquals(1f, musicIslandSquash(600L, 600, 1.25f, 1f), 0.0001f)
    }

    @Test
    fun animationWindowPreservesBothRestingFramesAndMakesSpaceForOvershoot() {
        val settings = MusicIslandSettings(numbers = mapOf(
            IslandNumber.EXPANDED_WIDTH to 250f,
            IslandNumber.EXPANDED_HEIGHT to 200f,
            IslandNumber.SQUASH_EXPAND to 1.25f
        ), toggles = mapOf(IslandToggle.CUSTOM_ANIMATION to true))
        val geometry = IslandGeometry.resolve(settings, 480f, 900f, false)
        val window = geometry.window(expanded = true, transitioning = true)
        fun assertBounds(expected: IslandBounds, actual: IslandBounds) {
            assertEquals(expected.x, actual.x, 0.001f)
            assertEquals(expected.y, actual.y, 0.001f)
            assertEquals(expected.width, actual.width, 0.001f)
            assertEquals(expected.height, actual.height, 0.001f)
        }
        assertBounds(geometry.compact, geometry.animatedBounds(0f, 1f, window))
        assertBounds(geometry.expanded, geometry.animatedBounds(1f, 1f, window))
        val stretched = geometry.animatedBounds(1.06f, 1.12f, window)
        assertTrue(stretched.width > geometry.expanded.width)
        assertTrue(stretched.right <= window.right && stretched.bottom <= window.bottom)
    }

    @Test
    fun windowEdgesLimitStretchWithoutPushingTheAnchorSideways() {
        val settings = MusicIslandSettings(numbers = mapOf(
            IslandNumber.OFFSET_X to -125f,
            IslandNumber.COMPACT_WIDTH to 120f,
            IslandNumber.EXPANDED_WIDTH to 310f
        ))
        val geometry = IslandGeometry.resolve(settings, 360f, 800f, false)
        val stage = geometry.animationWindow.pixelAligned(2.625f)
        val position = .4f
        val expected = interpolateIsland(geometry.compact.centerX, geometry.expanded.centerX, position)
        for (squash in listOf(.8f, 1f, 1.25f)) {
            val bounds = geometry.animatedBounds(.94f, squash, stage, position)
            assertEquals(expected, bounds.centerX, 0.001f)
            assertTrue(bounds.x >= stage.x && bounds.right <= stage.right)
        }
        assertEquals(geometry.compact.centerX, IslandFrame(0f).bounds(geometry, stage).centerX, 0.001f)
        assertEquals(geometry.expanded.centerX, IslandFrame(1f).bounds(geometry, stage).centerX, 0.001f)
    }

    @Test
    fun collapseUsesTheFourReferenceSquashKeyframes() {
        val frames = listOf(0L, 150L, 300L, 450L, 600L).map { musicIslandSquash(it, 600, .95f, 1f) }
        listOf(1f, .95f, 1.05f, .99f, 1f).zip(frames).forEach { (expected, actual) ->
            assertEquals(expected, actual, .0001f)
        }
    }

    @Test
    fun equalizerInterpolatesOnFrequencyRatiosInsteadOfHardwareBandIndexes() {
        val gains = listOf(8, 6, 2, -2, -4)
        assertEquals(8f, MusicIslandEqualizer.interpolatedGain(20f, gains), 0.01f)
        assertEquals(4f, MusicIslandEqualizer.interpolatedGain(kotlin.math.sqrt(230f * 910f), gains), 0.01f)
        assertEquals(-4f, MusicIslandEqualizer.interpolatedGain(18_000f, gains), 0.01f)
    }
}
