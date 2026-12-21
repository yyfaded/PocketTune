package com.pocket.tune.island

import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class FadedMusicIslandPresetTest {
    @Test fun rapidCollapseAndExpansionUseTheSameDecalBlurResponse() {
        val expand = IslandBlurSampler(80f, 30f)
        val collapse = IslandBlurSampler(110f, 38f)
        val er = requireNotNull(expand.radii(110f, 38f))
        val cr = requireNotNull(collapse.radii(80f, 30f))
        assertEquals(14f, er.x, .001f)
        assertEquals(6.4f, er.y, .001f)
        assertEquals(er, cr)
        collapse.recordFrame(80f, 30f)
        assertNull(collapse.radii(80f, 30f))
    }

    private val document: String by lazy {
        val path = "src/main/res/raw/faded_music_island_preset.json"
        sequenceOf(File(path), File("app", path)).first(File::isFile).readText(Charsets.UTF_8)
    }

    @Test
    fun dimensionsKeepTheExportedFractionalValues() {
        val settings = FadedMusicIslandPreset.decode(document)
        assertEquals(124.59843f, settings[IslandNumber.WIDTH], 0.0001f)
        assertEquals(33.33787f, settings[IslandNumber.HEIGHT], 0.0001f)
        assertEquals(135f, settings[IslandNumber.COMPACT_WIDTH], 0.0001f)
        assertEquals(35.389336f, settings[IslandNumber.COMPACT_HEIGHT], 0.0001f)
        assertEquals(50f, settings[IslandNumber.COMPACT_ART_RADIUS], 0.0001f)
        assertEquals(350.4496f, settings[IslandNumber.EXPANDED_WIDTH], 0.0001f)
        assertEquals(188f, settings[IslandNumber.EXPANDED_HEIGHT], 0.0001f)
        assertEquals(18f, settings[IslandNumber.COMPACT_RADIUS], 0.0001f)
        assertEquals(50f, settings[IslandNumber.EXPANDED_RADIUS], 0.0001f)
        assertEquals(1f, settings[IslandNumber.OPACITY], 0.0001f)
        assertEquals(.15407096f, settings[IslandNumber.REFRACTION], 0.0001f)
        assertEquals(1f, settings[IslandNumber.SURFACE_TENSION], 0.0001f)
        assertEquals(IslandColor.BLACK, settings.color)
        assertEquals(IslandShape.CUSTOM, settings.shape)
    }

    @Test
    fun fadedUsesTheOriginalPortraitBaselineAndKeepsTheExpandedPanelHeight() {
        val settings = FadedMusicIslandPreset.decode(document)
        assertTrue(settings[IslandToggle.STATUS_BAR_ANCHOR])
        val geometry = IslandGeometry.resolve(settings, 410f, 850f, false,
            cutoutCenter = 205f, cutoutTop = 7f, cutoutBottom = 31f, cutoutWidth = 30f)
        assertEquals(24f + settings[IslandNumber.OFFSET_Y], geometry.compact.y, 0.0001f)
        assertEquals(geometry.compact.y + settings[IslandNumber.EXPANDED_OFFSET_Y], geometry.expanded.y, 0.0001f)
        assertEquals(settings[IslandNumber.COMPACT_HEIGHT], geometry.compact.height, 0.0001f)
        assertEquals(settings[IslandNumber.EXPANDED_HEIGHT], geometry.expanded.height, 0.0001f)
        val standard = IslandGeometry.resolve(settings.copy(playerStyle = IslandPlayerStyle.STANDARD), 410f, 850f, false)
        assertEquals(standard.expanded, geometry.expanded)
        val idle = IslandGeometry.resolve(settings, 410f, 850f, false, idle = true)
        assertEquals(settings[IslandNumber.WIDTH], idle.compact.width, 0.0001f)
        assertEquals(settings[IslandNumber.HEIGHT], idle.compact.height, 0.0001f)
    }

    @Test
    fun blurUsesOnlyTheDimensionsThatReachedTheIsland() {
        val sampler = IslandBlurSampler(135f, 35f)
        assertEquals(null, sampler.radii(135f, 35f))
        assertEquals(null, sampler.radii(135.625f, 35f))
        sampler.recordFrame(135.625f, 35f)

        val opening = IslandBlurRadii(8f, .1f)
        assertEquals(opening, sampler.radii(145.625f, 35f))
        assertEquals(opening, sampler.radii(145.625f, 35f))
        sampler.recordFrame(145.625f, 35f)
        assertEquals(null, sampler.radii(145.625f, 35f))

        assertEquals(IslandBlurRadii(14f, 4f), sampler.radii(120.625f, 30f))
        sampler.recordFrame(120.625f, 30f)
        assertEquals(IslandBlurRadii(.1f, 4f), sampler.radii(120.625f, 35f))
    }

    @Test
    fun blurFollowsTheFadedSpringThroughItsTurningPointAtBothRefreshRates() {
        val settings = FadedMusicIslandPreset.decode(document)
        val geometry = IslandGeometry.resolve(settings, 410f, 850f, false)
        val motion = IslandSizeMotion(settings, geometry, false, IslandFrame(1f), FloatArray(4))
        fun width(ms: Float) = interpolateIsland(geometry.compact.width, geometry.expanded.width,
            motion.width.getValueFromNanos((ms * 1_000_000).toLong()))
        fun height(ms: Float) = interpolateIsland(geometry.compact.height, geometry.expanded.height,
            motion.height.getValueFromNanos((ms * 1_000_000).toLong()))
        for (fps in listOf(60, 120)) {
            val step = 1000f / fps
            fun at(ms: Float) = IslandBlurSampler(width(ms - step), height(ms - step)).radii(width(ms), height(ms))
            assertTrue(at(100f)!!.x > 5f)
            assertEquals(null, at(365f + step / 2))
            assertTrue(at(480f)!!.x > .5f)
            assertEquals(null, at(2000f))
        }
    }

    @Test
    fun fadedCollapseNarrowsSymmetricallyThenReboundsWhileHeightSettles() {
        val settings = FadedMusicIslandPreset.decode(document)
        val geometry = IslandGeometry.resolve(settings, 410f, 850f, false)
        val motion = IslandSizeMotion(settings, geometry, false, IslandFrame(1f), FloatArray(4))
        fun boundsAt(ms: Long): IslandBounds {
            val time = ms * 1_000_000L
            return IslandFrame(shape = motion.width.getValueFromNanos(time),
                height = motion.height.getValueFromNanos(time)).bounds(geometry, geometry.animationWindow)
        }
        val trough = boundsAt(365)
        assertEquals(101f, trough.width, 1f)
        assertEquals(32f, trough.height, 1f)
        assertEquals(geometry.compact.centerX, trough.centerX, .001f)
        assertTrue(boundsAt(730).width > geometry.compact.width)
        assertEquals(geometry.compact.width, boundsAt(2500).width, .001f)
    }

    @Test
    fun reversingAnOpeningIslandCarriesItsWidthAndHeightVelocities() {
        val settings = FadedMusicIslandPreset.decode(document)
        val geometry = IslandGeometry.resolve(settings, 410f, 850f, false)
        val open = IslandSizeMotion(settings, geometry, true, IslandFrame(0f), FloatArray(4))
        val tap = 120_000_000L
        val frame = IslandFrame(shape = open.width.getValueFromNanos(tap), height = open.height.getValueFromNanos(tap))
        val velocities = floatArrayOf(open.width.getVelocityVectorFromNanos(tap).value,
            open.height.getVelocityVectorFromNanos(tap).value, 0f, 0f)
        val close = IslandSizeMotion(settings, geometry, false, frame, velocities)
        assertEquals(frame.shape, close.width.getValueFromNanos(0), .0001f)
        assertEquals(frame.height, close.height.getValueFromNanos(0), .0001f)
        assertTrue(close.width.getValueFromNanos(8_000_000L) > frame.shape)
        assertTrue(close.height.getValueFromNanos(8_000_000L) > frame.height)
        assertEquals(0f, close.width.getValueFromNanos(close.width.durationNanos), .0001f)
        assertEquals(0f, close.height.getValueFromNanos(close.height.durationNanos), .0001f)
    }

    @Test
    fun importedMotionCanCrossTheOldSliderLimits() {
        val settings = FadedMusicIslandPreset.decode(document)
        assertTrue(settings[IslandToggle.CUSTOM_ANIMATION])
        assertEquals(99.54678f, settings[IslandNumber.EXPAND_STIFFNESS], 0.0001f)
        assertEquals(0.50439835f, settings[IslandNumber.EXPAND_DAMPING], 0.0001f)
        assertEquals(150.49022f, settings[IslandNumber.COLLAPSE_STIFFNESS], 0.0001f)
        assertEquals(1.25f, settings[IslandNumber.SQUASH_EXPAND], 0.0001f)
        assertEquals(600f, settings[IslandNumber.SQUASH_DURATION], 0.0001f)
        assertEquals(0.92f, settings[IslandNumber.PRESS_SCALE], 0.0001f)
        assertEquals(120f, settings[IslandNumber.FPS], 0.0001f)
    }

    @Test
    fun bundledPresetEnablesTheMusicIslandWithFadedPlaybackPreferences() {
        val settings = FadedMusicIslandPreset.decode(document)
        assertTrue(settings[IslandToggle.ENABLED])
        assertTrue(settings[IslandToggle.HIDE_LANDSCAPE])
        assertFalse(settings[IslandToggle.PAUSE_TIMEOUT])
        assertFalse(settings[IslandToggle.HIDE_IDLE])
        assertFalse(settings[IslandToggle.REAL_SPECTRUM])
        assertTrue(settings[IslandToggle.APPLE_SPECTRUM])
        assertTrue(settings[IslandToggle.ADAPTIVE_GESTURES])
        assertTrue(settings[IslandToggle.ADAPTIVE_MUSIC])
        assertTrue(settings[IslandToggle.BOTTOM_LIGHT])
        assertTrue(settings[IslandToggle.MUSIC_LIGHT_ENABLED])
        assertTrue(settings[IslandToggle.DYNAMIC_ACCENT])
        assertEquals(IslandPlayerStyle.NOTIFICATION_CENTER, settings.playerStyle)
        assertEquals(IslandBorderStyle.GLOW, settings.borderStyle)
        assertEquals(IslandAction.NONE, settings[IslandGesture.LEFT])
        assertEquals(IslandAction.PREVIOUS, musicIslandGestureAction(settings, IslandGesture.LEFT, expanded = false, idle = false))
        assertEquals(IslandAction.NOTIFICATIONS, settings[IslandGesture.DOWN])
        assertEquals(IslandAction.NONE, settings[IslandGesture.LONG_PRESS])
        assertEquals(IslandAction.DISMISS_NOTIFICATION, settings[IslandGesture.DOUBLE_TAP])
    }

    @Test
    fun originalPlayerAndBorderStylesAreDecodedIndependently() {
        val profile = JSONObject(document)
        profile.getJSONObject("settings").put("music_player_design", "default").put("accent_border_style", "sweep")
        val settings = FadedMusicIslandPreset.decode(profile.toString())
        assertEquals(IslandPlayerStyle.STANDARD, settings.playerStyle)
        assertEquals(IslandBorderStyle.SWEEP, settings.borderStyle)
    }

    @Test
    fun oldPercentagePreferencesConvertToTheOriginalMaterialUnits() {
        assertEquals(.8f, legacyMaterialValue(80f), 0.0001f)
        assertEquals(.154f, legacyMaterialValue(15.4f), 0.0001f)
        assertEquals(1f, IslandNumber.SURFACE_TENSION.bound(legacyMaterialValue(100f)), 0.0001f)
    }

    @Test
    fun bundledMusicPresetRetainsOriginalSchemaWithoutUnrelatedSettings() {
        val profile = JSONObject(document)
        assertEquals(2, profile.getInt("format_version"))
        assertEquals("2.0.1b", profile.getString("app_version"))
        assertFalse(profile.has("control_center"))
        val keys = profile.getJSONObject("settings")
        assertEquals("apple", keys.getString("music_player_design"))
        assertFalse(keys.has("siri_ai_api_key"))
        assertFalse(keys.has("feature_calls_enabled"))
        assertFalse(keys.has("autostart_clicked"))
    }
}
