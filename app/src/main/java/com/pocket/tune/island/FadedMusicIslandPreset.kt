package com.pocket.tune.island

import android.content.Context
import android.util.Log
import com.pocket.tune.R
import org.json.JSONObject

internal object FadedMusicIslandPreset {
    fun load(context: Context): MusicIslandSettings = runCatching {
        context.resources.openRawResource(R.raw.faded_music_island_preset).bufferedReader(Charsets.UTF_8).use {
            decode(it.readText())
        }
    }.getOrElse {
        Log.w("MusicIsland", "Could not read the bundled music preset", it)
        MusicIslandSettings()
    }

    fun decode(document: String): MusicIslandSettings {
        val profile = JSONObject(document)
        require(profile.getInt("format_version") == 2)
        val config = profile.getJSONObject("settings")
        val numbers = buildMap {
            numberKeys.forEach { (number, key) ->
                config.number(key)?.let {
                    put(number, if (number.step >= 1f) number.normalize(it) else number.bound(it))
                }
            }
            // m9.d reads 135 dp when an export omits the music-specific width.
            putIfAbsent(IslandNumber.COMPACT_WIDTH, 135f)
        }
        val toggles = buildMap {
            toggleKeys.forEach { (toggle, key) -> (config.opt(key) as? Boolean)?.let { put(toggle, it) } }
            // 音乐灵动岛默认关闭，仅在全部 4 项权限均已开启后自动启用。
            put(IslandToggle.ENABLED, false)

            val lighting = config.optString("music_lighting_effects", "")
            put(IslandToggle.DYNAMIC_ACCENT, when (lighting) {
                "accent", "both" -> true
                "classic", "off" -> false
                else -> IslandToggle.DYNAMIC_ACCENT.default
            })
            put(IslandToggle.LIGHT_WAVE, true)
            put(IslandToggle.LAYERED_WAVE, false)
        }
        val gestures = gestureKeys.mapNotNull { (gesture, key) ->
            (config.opt(key) as? String)?.let { gesture to decodeGesture(it) }
        }.toMap()
        return MusicIslandSettings(
            numbers = numbers,
            toggles = toggles,
            actions = gestures,
            design = IslandDesign.COVER,
            playerStyle = if (config.optString("music_player_design") == "apple") {
                IslandPlayerStyle.NOTIFICATION_CENTER
            } else IslandPlayerStyle.STANDARD,
            borderStyle = when (config.optString("accent_border_style")) {
                "sweep" -> IslandBorderStyle.SWEEP
                else -> IslandBorderStyle.GLOW
            },
            material = if (config.optBoolean("lens_enabled", true)) IslandMaterial.FLUID else IslandMaterial.SOLID,
            color = IslandColor.fromArgb((config.opt("island_color") as? Number)?.toInt()),
            shape = if (config.has("corner_radius")) IslandShape.CUSTOM else IslandShape.CAPSULE,
            animation = if (config.optBoolean("anim_use_custom")) {
                IslandAnimation.FADED
            } else {
                IslandAnimation.entries.firstOrNull {
                    it.name.equals(config.optString("anim_preset"), ignoreCase = true)
                } ?: IslandAnimation.FADED
            },
            equalizer = if (config.optInt("equalizer_preset", -1) < 0 &&
                islandEqBands.any { (numbers[it] ?: 0f) != 0f }) IslandEqPreset.CUSTOM else IslandEqPreset.FLAT,
            powerLevel = IslandPowerLevel.STANDARD,
            ecoTrigger = IslandPowerTrigger.ALWAYS,
            ultraTrigger = IslandPowerTrigger.ALWAYS,
            hiddenMusicApps = config.packageSet("music_blacklist"),
            hiddenForegroundApps = config.packageSet("island_app_blacklist")
        )
    }

    private fun JSONObject.number(key: String): Float? =
        (opt(key) as? Number)?.toFloat()?.takeIf(Float::isFinite)

    private fun JSONObject.packageSet(key: String): Set<String> = buildSet {
        val values = optJSONArray(key) ?: return@buildSet
        for (index in 0 until values.length()) {
            (values.opt(index) as? String)?.takeIf(String::isNotBlank)?.let(::add)
        }
    }

    private fun decodeGesture(value: String): IslandAction = when (value) {
        "dismiss_notification" -> IslandAction.DISMISS_NOTIFICATION
        "collapse" -> IslandAction.COLLAPSE
        "notifications_panel" -> IslandAction.NOTIFICATIONS
        "screenshot" -> IslandAction.NONE
        "expand" -> IslandAction.EXPAND
        "toggle_music", "play_pause" -> IslandAction.PLAY_PAUSE
        "music_next", "next_track" -> IslandAction.NEXT
        "music_prev", "previous_track" -> IslandAction.PREVIOUS
        "volume_down" -> IslandAction.VOLUME_DOWN
        "volume_up" -> IslandAction.VOLUME_UP
        else -> IslandAction.NONE
    }

    private val numberKeys = mapOf(
        IslandNumber.WIDTH to "island_width",
        IslandNumber.HEIGHT to "island_height",
        IslandNumber.COMPACT_WIDTH to "evt_music_compact_w",
        IslandNumber.COMPACT_HEIGHT to "evt_music_compact_h",
        IslandNumber.COMPACT_ART_RADIUS to "music_art_corner_compact",
        IslandNumber.EXPANDED_ART_RADIUS to "music_art_corner_expanded",
        IslandNumber.EXPANDED_WIDTH to "evt_music_exp_w",
        IslandNumber.EXPANDED_HEIGHT to "evt_music_exp_h",
        IslandNumber.COMPACT_RADIUS to "corner_radius",
        IslandNumber.EXPANDED_RADIUS to "expanded_corner_radius",
        IslandNumber.OFFSET_X to "island_offset_x",
        IslandNumber.OFFSET_Y to "island_offset_y",
        IslandNumber.EXPANDED_OFFSET_Y to "expanded_offset_y",
        IslandNumber.OPACITY to "island_opacity",
        IslandNumber.REFRACTION to "liquid_refraction",
        IslandNumber.SURFACE_TENSION to "liquid_surface_tension",
        IslandNumber.PAUSE_DELAY to "music_timeout_seconds",
        IslandNumber.BLUR_RADIUS to "blur_radius",
        IslandNumber.EXPAND_STIFFNESS to "anim_expand_stiffness",
        IslandNumber.EXPAND_DAMPING to "anim_expand_damping",
        IslandNumber.COLLAPSE_STIFFNESS to "anim_collapse_stiffness",
        IslandNumber.COLLAPSE_DAMPING to "anim_collapse_damping",
        IslandNumber.SQUASH_EXPAND to "anim_squash_expand",
        IslandNumber.SQUASH_COLLAPSE to "anim_squash_collapse",
        IslandNumber.SQUASH_DURATION to "anim_squash_duration",
        IslandNumber.CORNER_STIFFNESS to "anim_corner_stiffness",
        IslandNumber.PRESS_SCALE to "anim_press_scale",
        IslandNumber.FPS to "island_target_fps",
        IslandNumber.ECO_THRESHOLD to "island_power_saver_threshold",
        IslandNumber.ULTRA_THRESHOLD to "ultra_battery_threshold"
    ) + islandEqBands.mapIndexed { index, number -> number to ("equalizer_band_level_" + index) }

    private val toggleKeys = mapOf(
        IslandToggle.ENABLED to "island_enabled",
        IslandToggle.PAUSE_TIMEOUT to "music_timeout_enabled",
        IslandToggle.HIDE_LANDSCAPE to "hide_in_landscape",
        IslandToggle.LOCK_LANDSCAPE_ROTATION to "disable_landscape_rotation",
        IslandToggle.HIDE_IDLE to "hide_when_idle",
        IslandToggle.DISABLE_EXPAND_LANDSCAPE to "disable_expand_in_landscape",
        IslandToggle.CENTER_LANDSCAPE to "disable_centering_shift_in_landscape",
        IslandToggle.HIDE_ON_LOCK to "hide_on_lock_screen",
        IslandToggle.HIDE_ON_SHADE to "hide_on_notification_shade",
        IslandToggle.ART_FLIP to "music_art_3d_flip_enabled",
        IslandToggle.APPLE_SPECTRUM to "apple_equalizer_enabled",
        IslandToggle.REAL_SPECTRUM to "real_visualizer_enabled",
        IslandToggle.LIGHT_WAVE to "dynamic_light_wave_enabled",
        IslandToggle.BOTTOM_LIGHT to "dynamic_light_enabled",
        IslandToggle.MUSIC_LIGHT_ENABLED to "dynamic_light_music",
        IslandToggle.ACCENT_BORDER to "accent_border_enabled",
        IslandToggle.BORDER to "border_enabled",
        IslandToggle.LENS to "lens_enabled",
        IslandToggle.DIM_BACKGROUND to "dimming_enabled",
        IslandToggle.STATUS_BAR_ANCHOR to "overlap_status_bar",
        IslandToggle.GESTURES to "gestures_enabled",
        IslandToggle.GESTURES_ONLY_IDLE to "gestures_only_idle",
        IslandToggle.ADAPTIVE_GESTURES to "adaptive_gestures",
        IslandToggle.ADAPTIVE_MUSIC to "adaptive_gesture_music",
        IslandToggle.CUSTOM_ANIMATION to "anim_use_custom",
        IslandToggle.MOTION_BLUR to "motion_blur_enabled",
        IslandToggle.EQ_ENABLED to "equalizer_enabled",
        IslandToggle.ECO_NO_BLUR to "ps_disable_motion_blur",
        IslandToggle.ECO_NO_LIGHT to "ps_disable_dynamic_light",
        IslandToggle.ECO_NO_MATERIAL to "ps_disable_shaders",
        IslandToggle.ECO_NO_VISUALIZER to "ps_disable_visualizer",
        IslandToggle.ECO_NO_DIMMING to "ps_disable_dimming",
        IslandToggle.ULTRA_LIMIT_FPS to "ultra_fps_limit",
        IslandToggle.ULTRA_OLED to "ultra_pitch_black_oled",
        IslandToggle.ULTRA_STATIC to "ultra_static_indicators"
    )

    private val gestureKeys = mapOf(
        IslandGesture.LEFT to "swipe_left_action",
        IslandGesture.RIGHT to "swipe_right_action",
        IslandGesture.UP to "swipe_up_action",
        IslandGesture.DOWN to "swipe_down_action",
        IslandGesture.DOUBLE_TAP to "double_tap_action",
        IslandGesture.LONG_PRESS to "long_press_action"
    )
}
