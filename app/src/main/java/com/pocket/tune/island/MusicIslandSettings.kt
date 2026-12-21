package com.pocket.tune.island

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.min
import kotlin.math.roundToInt

internal enum class IslandNumber(
    val title: String,
    val default: Float,
    val range: ClosedFloatingPointRange<Float>,
    val unit: String = "",
    val step: Float = 1f,
    val keyboardDecimals: Int = if (step < 1f) 2 else 1
) {
    WIDTH("宽度", 112f, 75f..500f, " dp"),
    HEIGHT("高度", 32f, 15f..120f, " dp"),
    // Music event slider bounds from j5.cb. A zero compact width uses the camera island width.
    COMPACT_WIDTH("胶囊宽度", 135f, 0f..350f, " dp"),
    COMPACT_HEIGHT("胶囊高度", 35f, 15f..50f, " dp"),
    EXPANDED_WIDTH("展开宽度", 350f, 0f..400f, " dp"),
    EXPANDED_HEIGHT("展开高度", 188f, 30f..450f, " dp"),
    COMPACT_RADIUS("胶囊圆角", 25f, 0f..25f, " dp"),
    EXPANDED_RADIUS("展开圆角", 34f, 0f..100f, " dp"),
    EXPANDED_ART_RADIUS("展开封面圆角", 25f, 0f..50f, "%"),
    COMPACT_ART_RADIUS("胶囊封面圆角", 30f, 0f..50f, "%"),
    ART_SCALE("封面缩放", 100f, 70f..124f, "%"),
    OFFSET_X("水平偏移", 0f, -200f..200f, " dp"),
    OFFSET_Y("垂直偏移", 8f, -50f..150f, " dp"),
    EXPANDED_OFFSET_Y("展开时垂直偏移", 4f, 0f..150f, " dp"),
    CENTER_SHIFT("展开时水平微调", 0f, -100f..100f, " dp"),
    PAUSE_DELAY("等待时间", 60f, 5f..300f, " 秒"),
    OPACITY("不透明度", 1f, 0.1f..1f, step = 0.01f),
    REFRACTION("折射度", 0.11f, 0f..2f, step = 0.01f),
    SURFACE_TENSION("表面张力", 1f, 1f..5f, step = 0.01f),
    BLUR_RADIUS("高光柔化", 10f, 0f..28f, " dp"),
    LIGHT_STRENGTH("灯光强度", 45f, 0f..100f, "%"),
    DIMMING("背景调暗程度", 22f, 0f..65f, "%"),
    ANIM_SPEED("动画速度", 1f, 0.50f..2.00f, "×", 0.01f),
    EXPAND_STIFFNESS("动画速度", 150f, 50f..500f, keyboardDecimals = 2),
    EXPAND_DAMPING("回弹力", 0.55f, 0.20f..1f, step = 0.01f),
    COLLAPSE_STIFFNESS("动画速度", 350f, 50f..500f, keyboardDecimals = 2),
    COLLAPSE_DAMPING("回弹力", 0.75f, 0.20f..1f, step = 0.01f),
    SQUASH_EXPAND("过冲系数", 1.08f, 1f..1.25f, "×", 0.01f),
    SQUASH_COLLAPSE("收缩度", 0.95f, 0.8f..1f, "×", 0.01f),
    SQUASH_DURATION("特效持续时间", 600f, 200f..1000f, " 毫秒", keyboardDecimals = 2),
    CORNER_STIFFNESS("圆角过渡速度", 200f, 50f..500f, keyboardDecimals = 2),
    PRESS_SCALE("按压缩放比例", 0.94f, 0.80f..1f, "×", 0.01f),
    EQ_BASS("低音", 0f, -12f..12f, " 分贝"),
    EQ_LOW_MID("中低音", 0f, -12f..12f, " 分贝"),
    EQ_MID("中音", 0f, -12f..12f, " 分贝"),
    EQ_HIGH_MID("中高音", 0f, -12f..12f, " 分贝"),
    EQ_TREBLE("高音", 0f, -12f..12f, " 分贝"),
    FPS("动画帧率上限", 60f, 24f..120f, " 帧/秒"),
    ECO_THRESHOLD("节能触发电量", 20f, 5f..60f, "%"),
    ULTRA_THRESHOLD("极限省电触发电量", 10f, 1f..50f, "%");

    fun normalize(value: Float): Float {
        if (!value.isFinite()) return default
        val clamped = value.coerceIn(range.start, range.endInclusive)
        val snapped = if (step >= 1f) {
            clamped.roundToInt().toFloat()
        } else {
            val scale = (1f / step).roundToInt().coerceAtLeast(1)
            (clamped * scale).roundToInt() / scale.toFloat()
        }
        return bound(snapped)
    }

    fun quantizeKeyboard(value: Float): Float {
        if (!value.isFinite()) return default
        val clamped = value.coerceIn(range.start, range.endInclusive)
        val scale = when (keyboardDecimals) {
            0 -> 1
            1 -> 10
            else -> 100
        }
        return bound((clamped * scale).roundToInt() / scale.toFloat())
    }

    fun bound(value: Float): Float {
        if (!value.isFinite()) return default
        val clamped = value.coerceIn(range.start, range.endInclusive)
        return when {
            this == COMPACT_HEIGHT -> clamped.coerceIn(15f, 50f)
            clamped == 0f -> 0f
            this == COMPACT_WIDTH -> clamped.coerceAtLeast(80f)
            this == EXPANDED_WIDTH -> clamped.coerceAtLeast(100f)
            else -> clamped
        }
    }
}

internal enum class IslandToggle(val title: String, val default: Boolean = false) {
    ENABLED("启用音乐灵动岛"),
    EXTERNAL_MEDIA("显示其他音乐应用"),
    PAUSE_TIMEOUT("暂停时自动隐藏播放器", true),
    HIDE_LANDSCAPE("横屏时隐藏"),
    LOCK_LANDSCAPE_ROTATION("锁定旋转"),
    HIDE_IDLE("空闲时隐藏"),
    DISABLE_EXPAND_LANDSCAPE("横屏时禁用展开"),
    CENTER_LANDSCAPE("横屏时保持居中", true),
    HIDE_ON_LOCK("锁屏时隐藏", true),
    HIDE_ON_SHADE("系统通知栏打开时隐藏", true),
    SHOW_PROGRESS("显示播放进度", true),
    SHOW_ROUTE("显示蓝牙音频设备", true),
    ART_FLIP("三维专辑封面切换", true),
    SHOW_SPECTRUM("显示音乐频谱", true),
    APPLE_SPECTRUM("苹果风格均衡器", true),
    REAL_SPECTRUM("实时声音律动频谱"),
    DYNAMIC_ACCENT("动态强调色", true),
    BOTTOM_LIGHT("边缘光效", true),
    MUSIC_LIGHT_ENABLED("音乐播放器", true),
    LIGHT_WAVE("波浪柔光", true),
    LAYERED_WAVE("层次波浪"),
    ACCENT_BORDER("强调色边框", true),
    BORDER("极简边框"),
    LENS("透镜折射", true),
    DIM_BACKGROUND("背景调暗"),
    SNAP_TO_CUTOUT("跟随顶部摄像头开孔", true),
    STATUS_BAR_ANCHOR("以状态栏为位置基准"),
    CUSTOM_ANIMATION("自定义动画", true),
    GESTURES("灵动岛手势", true),
    GESTURES_ONLY_IDLE("仅在空闲时生效"),
    ADAPTIVE_GESTURES("自适应手势", true),
    ADAPTIVE_MUSIC("显示音乐播放器", true),
    MOTION_BLUR("运动模糊", true),
    EQ_ENABLED("显示音频均衡器"),
    ECO_NO_BLUR("节能时关闭运动柔化", true),
    ECO_NO_LIGHT("节能时关闭动态灯光", true),
    ECO_NO_MATERIAL("节能时关闭玻璃高光", true),
    ECO_NO_VISUALIZER("节能时关闭频谱", true),
    ECO_NO_DIMMING("节能时关闭背景调暗", true),
    ULTRA_LIMIT_FPS("极限省电时限制到 30 帧/秒", true),
    ULTRA_OLED("极限省电时使用纯黑", true),
    ULTRA_STATIC("极限省电时冻结收起状态的频谱", true)
}

internal interface IslandOption { val title: String }

internal enum class IslandDesign(override val title: String) : IslandOption {
    COVER("封面与频谱"), TITLE("歌名与频谱"), MINIMAL("极简")
}

// The reference app stores this separately from the compact island layout.
internal enum class IslandPlayerStyle(
    override val title: String,
    val headerInset: Float,
    val artworkSize: Float,
    val defaultArtworkCornerPercent: Int
) : IslandOption {
    STANDARD("1号样式", 12f, 52f, 25),
    NOTIFICATION_CENTER("2号样式", 11f, 54f, 25)
}

internal enum class IslandBorderStyle(override val title: String) : IslandOption {
    SWEEP("流光"), GLOW("辉光")
}

internal enum class IslandMaterial(override val title: String) : IslandOption {
    FLUID("流体玻璃"), MATTE("柔雾"), SOLID("实色")
}

internal enum class IslandColor(override val title: String, val argb: Int) : IslandOption {
    // Liquid Island's palette in j5.m3, in picker order.
    BLACK("黑色", 0xff000000.toInt()),
    DARK_GRAY("深灰色", 0xff444444.toInt()),
    LIGHT_GRAY("浅灰色", 0xffcccccc.toInt());

    companion object {
        fun fromArgb(argb: Int?): IslandColor = entries.firstOrNull { it.argb == argb } ?: BLACK
    }
}

internal enum class IslandShape(override val title: String) : IslandOption {
    CAPSULE("胶囊"), ROUNDED("圆角矩形"), CUSTOM("自定义圆角")
}

internal enum class IslandAnimation(
    override val title: String,
    val description: String,
    val expandStiffness: Int,
    val expandDamping: Float,
    val collapseStiffness: Int,
    val collapseDamping: Float,
    val squashExpand: Float,
    val squashCollapse: Float,
    val squashDuration: Int,
    val cornerStiffness: Int,
    val pressScale: Float
) : IslandOption {
    FADED("默认", "舒服柔弹，适合大众手感", 100, .50439835f, 150, .75f, 1.25f, .95f, 600, 160, .92f),
    // Original Liquid Island values from g0.e's AnimPresetValues table; captions from anim_preset_*_desc.
    DEFAULT("苹果", "均衡的苹果系统丝滑体验", 150, .55f, 350, .75f, 1.08f, .95f, 600, 200, .92f),
    BOUNCY("弹性", "活泼动感，回弹明显", 180, .40f, 280, .45f, 1.12f, .90f, 500, 160, .90f),
    SMOOTH("平滑", "顺滑平缓，无多余回弹", 100, .85f, 180, .90f, 1.03f, .98f, 800, 120, .95f),
    SNAPPY("灵敏", "迅速干脆，过冲度极小", 400, .65f, 500, .70f, 1.06f, .94f, 350, 350, .94f),
    ELASTIC("强弹性", "强拉伸橡皮筋视觉效果", 120, .30f, 200, .35f, 1.18f, .86f, 700, 130, .88f),
    GENTLE("温和", "缓慢舒适，超轻柔过渡", 70, .95f, 120, .95f, 1.01f, .99f, 900, 80, .96f);

    fun values(): Map<IslandNumber, Float> = mapOf(
        IslandNumber.EXPAND_STIFFNESS to expandStiffness.toFloat(), IslandNumber.EXPAND_DAMPING to expandDamping,
        IslandNumber.COLLAPSE_STIFFNESS to collapseStiffness.toFloat(), IslandNumber.COLLAPSE_DAMPING to collapseDamping,
        IslandNumber.SQUASH_EXPAND to squashExpand, IslandNumber.SQUASH_COLLAPSE to squashCollapse,
        IslandNumber.SQUASH_DURATION to squashDuration.toFloat(), IslandNumber.CORNER_STIFFNESS to cornerStiffness.toFloat(),
        IslandNumber.PRESS_SCALE to pressScale
    )
}

internal enum class IslandPowerTrigger(override val title: String) : IslandOption {
    OFF("关闭"), SYSTEM("跟随系统省电"), BATTERY("按剩余电量"), EITHER("系统省电或低电量"), ALWAYS("始终启用");

    fun matches(device: IslandDevicePower, threshold: Int): Boolean {
        val battery = !device.charging && device.percent in 0..threshold
        return when (this) {
            OFF -> false
            SYSTEM -> device.systemSaver
            BATTERY -> battery
            EITHER -> battery || device.systemSaver
            ALWAYS -> true
        }
    }
}

internal enum class IslandGesture(val title: String, val default: IslandAction) {
    TAP("单击", IslandAction.EXPANSION),
    DOUBLE_TAP("双击", IslandAction.PLAY_PAUSE),
    LONG_PRESS("长按", IslandAction.NONE),
    LEFT("向左滑动", IslandAction.NEXT),
    RIGHT("向右滑动", IslandAction.PREVIOUS),
    UP("向上滑动", IslandAction.COLLAPSE),
    DOWN("向下滑动", IslandAction.EXPAND)
}

internal enum class IslandAction(override val title: String) : IslandOption {
    NONE("无操作"), EXPANSION("切换展开状态"), EXPAND("展开"), COLLAPSE("收起"), PLAY_PAUSE("播放或暂停"),
    PREVIOUS("上一首"), NEXT("下一首"), OPEN_PLAYER("打开音乐应用"), VOLUME_DOWN("减小音量"), VOLUME_UP("增大音量"),
    NOTIFICATIONS("展开通知栏"), DISMISS_NOTIFICATION("关闭通知"),
    FAVORITE("收藏当前歌曲")
}

internal fun musicIslandGestureAction(
    settings: MusicIslandSettings, gesture: IslandGesture, expanded: Boolean, idle: Boolean
): IslandAction = when {
    gesture == IslandGesture.TAP && idle -> IslandAction.NONE
    gesture == IslandGesture.UP && expanded && !idle -> IslandAction.COLLAPSE
    !idle && settings[IslandToggle.ADAPTIVE_GESTURES] && settings[IslandToggle.ADAPTIVE_MUSIC] &&
        gesture == IslandGesture.LEFT -> IslandAction.PREVIOUS
    !idle && settings[IslandToggle.ADAPTIVE_GESTURES] && settings[IslandToggle.ADAPTIVE_MUSIC] &&
        gesture == IslandGesture.RIGHT -> IslandAction.NEXT
    expanded && !idle && (gesture == IslandGesture.LEFT || gesture == IslandGesture.RIGHT) -> IslandAction.NONE
    else -> settings[gesture]
}

internal enum class IslandEqPreset(override val title: String, val gains: List<Int>) : IslandOption {
    FLAT("平直", listOf(0, 0, 0, 0, 0)),
    BASS("低音增强", listOf(7, 4, 0, -1, 0)),
    VOCALS("人声", listOf(-3, -1, 4, 5, 1)),
    POP("流行", listOf(3, 1, 2, 4, 2)),
    ROCK("摇滚", listOf(5, 2, -1, 3, 5)),
    CLASSICAL("古典", listOf(4, 1, 0, 1, 4)),
    JAZZ("爵士", listOf(4, 2, -1, 2, 3)),
    CUSTOM("自定义", emptyList());

    fun band(settings: MusicIslandSettings, index: Int): Int =
        gains.getOrNull(index) ?: settings[islandEqBands[index]].roundToInt()
}

internal val islandEqBands = listOf(IslandNumber.EQ_BASS, IslandNumber.EQ_LOW_MID, IslandNumber.EQ_MID,
    IslandNumber.EQ_HIGH_MID, IslandNumber.EQ_TREBLE)

internal data class MusicIslandSettings(
    val numbers: Map<IslandNumber, Float> = emptyMap(),
    val toggles: Map<IslandToggle, Boolean> = emptyMap(),
    val actions: Map<IslandGesture, IslandAction> = emptyMap(),
    val design: IslandDesign = IslandDesign.COVER,
    val playerStyle: IslandPlayerStyle = IslandPlayerStyle.STANDARD,
    val borderStyle: IslandBorderStyle = IslandBorderStyle.GLOW,
    val material: IslandMaterial = IslandMaterial.FLUID,
    val color: IslandColor = IslandColor.BLACK,
    val customColorArgb: Int? = null,
    val shape: IslandShape = IslandShape.CAPSULE,
    val animation: IslandAnimation = IslandAnimation.FADED,
    val equalizer: IslandEqPreset = IslandEqPreset.FLAT,
    val powerLevel: IslandPowerLevel = IslandPowerLevel.STANDARD,
    val ecoTrigger: IslandPowerTrigger = IslandPowerTrigger.ALWAYS,
    val ultraTrigger: IslandPowerTrigger = IslandPowerTrigger.ALWAYS,
    val frontCamera: IslandFrontCamera? = null,
    val hiddenMusicApps: Set<String> = emptySet(),
    val hiddenForegroundApps: Set<String> = emptySet(),
    // Layout reference only: keep camera-related sizing unchanged when moving vertically.
    val cameraFitReferenceOffsetY: Float? = null
) {
    val resolvedColorArgb: Int get() = customColorArgb ?: color.argb

    operator fun get(key: IslandNumber): Float =
        numbers[key] ?: if (key == IslandNumber.EXPANDED_ART_RADIUS) {
            playerStyle.defaultArtworkCornerPercent.toFloat()
        } else key.default
    operator fun get(key: IslandToggle): Boolean = toggles[key] ?: key.default
    operator fun get(key: IslandGesture): IslandAction = actions[key] ?: key.default
}

internal fun MusicIslandSettings.fitVerticalPositionToCamera(camera: IslandFrontCamera?): MusicIslandSettings {
    if (camera == null || !camera.isValid()) return this
    val offset = IslandNumber.OFFSET_Y.bound(camera.adaptiveCapsuleTop() - musicIslandTopAnchor(this, landscape = false))
    if (offset == this[IslandNumber.OFFSET_Y]) return this
    return copy(
        numbers = numbers + (IslandNumber.OFFSET_Y to offset),
        cameraFitReferenceOffsetY = cameraFitReferenceOffsetY ?: this[IslandNumber.OFFSET_Y]
    )
}

internal data class IslandDevicePower(val percent: Int = -1, val charging: Boolean = false, val systemSaver: Boolean = false)

internal enum class IslandPowerLevel(val title: String) {
    STANDARD("标准性能"), ECO("节能模式"), ULTRA("极限省电")
}

internal data class IslandPowerPolicy(
    val level: IslandPowerLevel,
    val fps: Int,
    val oled: Boolean,
    val motionBlur: Boolean,
    val dynamicLight: Boolean,
    val materialEffects: Boolean,
    val visualizer: Boolean,
    val dimming: Boolean,
    val frozenCompact: Boolean
) {
    companion object {
        fun resolve(settings: MusicIslandSettings, device: IslandDevicePower): IslandPowerPolicy {
            val ultra = settings.powerLevel == IslandPowerLevel.ULTRA &&
                settings.ultraTrigger.matches(device, settings[IslandNumber.ULTRA_THRESHOLD].toInt())
            val eco = ultra || (settings.powerLevel == IslandPowerLevel.ECO &&
                settings.ecoTrigger.matches(device, settings[IslandNumber.ECO_THRESHOLD].toInt()))
            val fps = settings[IslandNumber.FPS].roundToInt()
            return IslandPowerPolicy(
                level = if (ultra) IslandPowerLevel.ULTRA else if (eco) IslandPowerLevel.ECO else IslandPowerLevel.STANDARD,
                fps = if (ultra && settings[IslandToggle.ULTRA_LIMIT_FPS]) min(fps, 30) else fps,
                oled = ultra && settings[IslandToggle.ULTRA_OLED],
                motionBlur = settings[IslandToggle.MOTION_BLUR] && !(eco && settings[IslandToggle.ECO_NO_BLUR]),
                dynamicLight = !(eco && settings[IslandToggle.ECO_NO_LIGHT]),
                materialEffects = !(eco && settings[IslandToggle.ECO_NO_MATERIAL]),
                visualizer = !(eco && settings[IslandToggle.ECO_NO_VISUALIZER]),
                dimming = settings[IslandToggle.DIM_BACKGROUND] && !(eco && settings[IslandToggle.ECO_NO_DIMMING]),
                frozenCompact = ultra && settings[IslandToggle.ULTRA_STATIC]
            )
        }
    }
}

internal fun musicIslandSoftWaveEnabled(settings: MusicIslandSettings, power: IslandPowerPolicy, idle: Boolean): Boolean =
    !idle && power.dynamicLight && settings[IslandToggle.BOTTOM_LIGHT] &&
        settings[IslandToggle.MUSIC_LIGHT_ENABLED] && settings[IslandToggle.LIGHT_WAVE]

internal fun musicIslandLayeredWaveEnabled(settings: MusicIslandSettings, power: IslandPowerPolicy, idle: Boolean): Boolean =
    !idle && power.dynamicLight && settings[IslandToggle.BOTTOM_LIGHT] &&
        settings[IslandToggle.MUSIC_LIGHT_ENABLED] && settings[IslandToggle.LAYERED_WAVE] &&
        !settings[IslandToggle.LIGHT_WAVE]

internal fun legacyMaterialValue(value: Float): Float = value / 100f

internal data class IslandCapsuleConfigSummary(
    val offsetY: Float,
    val compactHeight: Float,
    val compactWidth: Float
)

internal class MusicIslandStore(context: Context) {
    private val prefs = context.getSharedPreferences("music_island", Context.MODE_PRIVATE)
    private val fadedDefaults = FadedMusicIslandPreset.load(context)
    private val mutable = MutableStateFlow(run {
        migrateFadedDefaults()
        migrateAnimationPresetDefault()
        migrateIntegerAnimationSpeeds()
        migrateIntegerGeometry()
        migratePowerPlanDefaults()
        migrateWaveDefaults()
        migrateBorderSelection()
        migrateAutoCameraFit()
        migrateMusicDimensions()
        migrateMaterialValues()
        migrateExpandedArtworkRadius()
        migrateDefaultBorderGlowAndArtCorner()
        migrateCompactCornerRadius()
        loadPreferences()
    })

    init {
        syncWithPermissions(context, MusicIslandPlatform.accessibilityConnected.value)
    }

    fun syncWithPermissions(context: Context, accessibilityConnected: Boolean) {
        val allSystemGranted = MusicIslandPlatform.areAllSystemPermissionsGranted(context)
        val allReady = allSystemGranted && accessibilityConnected
        if (!allSystemGranted) {
            // Permission loss (including an OEM clearing accessibility on task removal)
            // is a runtime lock, never a reason to forget the user's manual choice.
            if (mutable.value[IslandToggle.ENABLED]) {
                set(IslandToggle.ENABLED, false)
            }
        } else if (allReady) {
            val manuallyDisabled = prefs.getBoolean(KEY_USER_DISABLED_ISLAND, false)
            if (!manuallyDisabled && !mutable.value[IslandToggle.ENABLED]) {
                set(IslandToggle.ENABLED, true)
            }
        }
    }

    fun setIslandEnabledByUser(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_USER_DISABLED_ISLAND, !enabled).apply()
        set(IslandToggle.ENABLED, enabled)
    }

    private fun migrateDefaultBorderGlowAndArtCorner() {
        val versionKey = "border_glow_art25_version"
        if (prefs.getInt(versionKey, 0) >= 1) return
        val editor = prefs.edit()
        val minimalKey = "toggle_" + IslandToggle.BORDER.name
        val accentKey = "toggle_" + IslandToggle.ACCENT_BORDER.name
        val savedStyle = prefs.getString("border_style", null)
        // Migrate removed SOLID/GRADIENT styles to GLOW.
        if (savedStyle != null && savedStyle != IslandBorderStyle.SWEEP.name && savedStyle != IslandBorderStyle.GLOW.name) {
            editor.putString("border_style", IslandBorderStyle.GLOW.name)
        }
        // If user was still on old default (minimal border on, accent border off), migrate to accent glow default.
        val hadMinimal = prefs.getBoolean(minimalKey, true)
        val hadAccent = prefs.getBoolean(accentKey, false)
        if (hadMinimal && !hadAccent) {
            editor.remove(minimalKey).remove(accentKey).remove("border_style")
        }
        editor.putInt(versionKey, 1).apply()
    }

    private fun migrateCompactCornerRadius() {
        val versionKey = "compact_corner_radius_version"
        if (prefs.getInt(versionKey, 0) >= 1) return
        // COMPACT_RADIUS previously had no UI slider, and legacy prefs could hold
        // IslandShape.ROUNDED (12dp) or an 18dp cap that flattened taller capsules.
        // Clear both once so every install starts with true semicircular capsule corners.
        prefs.edit()
            .remove("shape")
            .remove("number_" + IslandNumber.COMPACT_RADIUS.name)
            .putInt(versionKey, 1)
            .apply()
    }

    private fun migrateAnimationPresetDefault() {
        if (prefs.getInt("animation_preset_version", 0) >= 1) return
        val editor = prefs.edit()
        editor.remove("toggle_" + IslandToggle.CUSTOM_ANIMATION.name)
        val savedAnim = prefs.getString("animation", null)
        val savedExpandStiffness = prefs.getFloat("number_" + IslandNumber.EXPAND_STIFFNESS.name, Float.NaN)
        if (savedAnim == IslandAnimation.DEFAULT.name &&
            (savedExpandStiffness.isNaN() || kotlin.math.abs(savedExpandStiffness - IslandAnimation.FADED.expandStiffness) < 1f)) {
            editor.putString("animation", IslandAnimation.FADED.name)
        }
        editor.putInt("animation_preset_version", 1).apply()
    }

    private fun migrateIntegerAnimationSpeeds() {
        if (prefs.getInt("anim_int_speed_version", 0) >= 1) return
        val editor = prefs.edit()
        for (number in listOf(IslandNumber.EXPAND_STIFFNESS, IslandNumber.COLLAPSE_STIFFNESS, IslandNumber.CORNER_STIFFNESS)) {
            val key = "number_" + number.name
            if (prefs.contains(key)) {
                editor.putFloat(key, number.normalize(prefs.getFloat(key, fadedDefaults[number])))
            }
        }
        editor.putInt("anim_int_speed_version", 1).apply()
    }

    private fun migrateIntegerGeometry() {
        if (prefs.getInt("geometry_int_version", 0) >= 1) return
        val editor = prefs.edit()
        for (number in listOf(
            IslandNumber.WIDTH, IslandNumber.HEIGHT, IslandNumber.COMPACT_WIDTH,
            IslandNumber.COMPACT_HEIGHT, IslandNumber.EXPANDED_WIDTH, IslandNumber.OFFSET_Y
        )) {
            val key = "number_" + number.name
            if (prefs.contains(key)) {
                editor.putFloat(key, number.normalize(prefs.getFloat(key, fadedDefaults[number])))
            }
        }
        editor.putInt("geometry_int_version", 1).apply()
    }

    private fun migratePowerPlanDefaults() {
        if (prefs.getInt("power_plan_version", 0) >= 1) return
        prefs.edit()
            .putString("power_level", IslandPowerLevel.STANDARD.name)
            .putString("eco", IslandPowerTrigger.ALWAYS.name)
            .putString("ultra", IslandPowerTrigger.ALWAYS.name)
            .putInt("power_plan_version", 1)
            .apply()
    }

    private fun migrateWaveDefaults() {
        if (prefs.getInt("wave_mode_version", 0) >= 1) return
        prefs.edit()
            .remove("toggle_MUSIC_CLASSIC_LIGHT")
            .putBoolean("toggle_" + IslandToggle.LIGHT_WAVE.name, true)
            .putBoolean("toggle_" + IslandToggle.LAYERED_WAVE.name, false)
            .putInt("wave_mode_version", 1)
            .apply()
    }

    private fun migrateBorderSelection() {
        val versionKey = "border_selection_version"
        if (prefs.getInt(versionKey, 0) >= 1) return
        val minimalKey = "toggle_" + IslandToggle.BORDER.name
        val accentKey = "toggle_" + IslandToggle.ACCENT_BORDER.name
        val editor = prefs.edit()
        if (prefs.getBoolean(accentKey, fadedDefaults[IslandToggle.ACCENT_BORDER])) {
            // The old accent flag only drew a border when the minimal flag was on.
            val wasVisible = prefs.getBoolean(minimalKey, fadedDefaults[IslandToggle.BORDER])
            editor.putBoolean(minimalKey, false).putBoolean(accentKey, wasVisible)
        }
        editor.putInt(versionKey, 1).apply()
    }

    private fun migrateAutoCameraFit() {
        if (prefs.getInt("camera_fit_version", 0) >= 2) return
        val editor = prefs.edit()
        // Repair earlier builds where auto camera detection silently overwrote the Faded preset on startup.
        if (!prefs.getBoolean("camera_fit_customized", false)) {
            for (key in listOf(IslandNumber.OFFSET_Y, IslandNumber.HEIGHT, IslandNumber.COMPACT_HEIGHT)) {
                editor.remove("number_" + key.name)
            }
        }
        editor
            .putBoolean("camera_fit_customized", true)
            .putInt("camera_fit_version", 2)
            .apply()
    }

    private fun migrateMusicDimensions() {
        val version = prefs.getInt("music_dimension_version", 0)
        if (version >= 4) return
        val editor = prefs.edit()
        // Earlier builds wrote rounded values when the default size was selected.
        if (version < 2) {
            for ((key, value) in mapOf(IslandNumber.EXPANDED_WIDTH to 350f, IslandNumber.COMPACT_HEIGHT to 35f)) {
                val stored = "number_" + key.name
                if (prefs.getFloat(stored, Float.NaN) == value) editor.remove(stored)
            }
        }
        val heightKey = "number_" + IslandNumber.EXPANDED_HEIGHT.name
        val playerStyle = read("player_style", fadedDefaults.playerStyle, IslandPlayerStyle.entries)
        val storedHeight = prefs.getFloat(heightKey, Float.NaN)
        if (playerStyle == IslandPlayerStyle.NOTIFICATION_CENTER && (storedHeight == 200f || storedHeight == 203f)) {
            editor.remove(heightKey)
        }
        editor.putInt("music_dimension_version", 4).apply()
    }

    // Older builds merged provisional settings over the Faded values every time the app opened.
    // Apply the corrected preset once, then keep subsequent adjustments as usual.
    private fun migrateFadedDefaults() {
        if (prefs.getInt("faded_profile_version", 0) >= 1) return
        val editor = prefs.edit()
        fadedDefaults.numbers.keys.forEach { editor.remove("number_" + it.name) }
        fadedDefaults.toggles.keys.filter { it != IslandToggle.ENABLED }.forEach { editor.remove("toggle_" + it.name) }
        fadedDefaults.actions.keys.forEach { editor.remove("gesture_" + it.name) }
        listOf("design", "material", "color", "custom_color", "shape", "animation",
            "equalizer", "eco", "ultra", "renderer", "faded_defaults_applied").forEach { editor.remove(it) }
        // Before the compact percentage was read explicitly, this dp override was used for both covers.
        editor.remove("number_ART_RADIUS")
        editor.putInt("faded_profile_version", 1).apply()
    }

    private fun migrateMaterialValues() {
        if (prefs.getInt("liquid_value_version", 0) >= 1) return
        val editor = prefs.edit()
        for (number in listOf(IslandNumber.OPACITY, IslandNumber.REFRACTION, IslandNumber.SURFACE_TENSION)) {
            val key = "number_" + number.name
            if (prefs.contains(key)) editor.putFloat(key, number.bound(legacyMaterialValue(prefs.getFloat(key, number.default * 100f))))
        }
        editor.putInt("liquid_value_version", 1).apply()
    }

    private fun migrateExpandedArtworkRadius() {
        val oldKey = "number_ART_RADIUS"
        if (!prefs.contains(oldKey)) return
        val number = IslandNumber.EXPANDED_ART_RADIUS
        val newKey = "number_" + number.name
        val editor = prefs.edit()
        if (!prefs.contains(newKey)) {
            val style = read("player_style", fadedDefaults.playerStyle, IslandPlayerStyle.entries)
            val radiusDp = prefs.getFloat(oldKey, Float.NaN)
            if (radiusDp.isFinite()) {
                editor.putFloat(newKey, number.normalize(100f * radiusDp / style.artworkSize))
            }
        }
        editor.remove(oldKey).apply()
    }

    private fun loadPreferences(): MusicIslandSettings {
        val numbers = IslandNumber.entries.filter { prefs.contains("number_" + it.name) }
            .associateWith { it.bound(prefs.getFloat("number_" + it.name, fadedDefaults[it])) }
        val toggles = IslandToggle.entries.filter { prefs.contains("toggle_" + it.name) }
            .associateWith { prefs.getBoolean("toggle_" + it.name, fadedDefaults[it]) }
        val actions = IslandGesture.entries.filter { prefs.contains("gesture_" + it.name) }
            .associateWith { read("gesture_" + it.name, fadedDefaults[it], IslandAction.entries) }
        val eco = read("eco", fadedDefaults.ecoTrigger, IslandPowerTrigger.entries)
            .let { if (it == IslandPowerTrigger.OFF) IslandPowerTrigger.ALWAYS else it }
        val ultra = read("ultra", fadedDefaults.ultraTrigger, IslandPowerTrigger.entries)
            .let { if (it == IslandPowerTrigger.OFF) IslandPowerTrigger.ALWAYS else it }
        val camera = IslandFrontCamera.readFrom(prefs)
        val mergedToggles = (fadedDefaults.toggles + toggles + mapOf(IslandToggle.APPLE_SPECTRUM to true, IslandToggle.BOTTOM_LIGHT to true, IslandToggle.MUSIC_LIGHT_ENABLED to true)).let { map ->
            if (map[IslandToggle.LIGHT_WAVE] == true && map[IslandToggle.LAYERED_WAVE] == true) {
                map + (IslandToggle.LAYERED_WAVE to false)
            } else map
        }
        return fadedDefaults.copy(
            numbers = fadedDefaults.numbers + numbers,
            toggles = mergedToggles,
            actions = fadedDefaults.actions + actions,
            design = read("design", fadedDefaults.design, IslandDesign.entries),
            playerStyle = read("player_style", fadedDefaults.playerStyle, IslandPlayerStyle.entries),
            borderStyle = read("border_style", fadedDefaults.borderStyle, IslandBorderStyle.entries),
            material = read("material", fadedDefaults.material, IslandMaterial.entries),
            color = read("color", fadedDefaults.color, IslandColor.entries),
            customColorArgb = if (prefs.contains("custom_color")) prefs.getInt("custom_color", 0) else null,
            shape = read("shape", fadedDefaults.shape, IslandShape.entries),
            animation = read("animation", fadedDefaults.animation, IslandAnimation.entries),
            equalizer = read("equalizer", fadedDefaults.equalizer, IslandEqPreset.entries),
            powerLevel = read("power_level", fadedDefaults.powerLevel, IslandPowerLevel.entries),
            ecoTrigger = eco,
            ultraTrigger = ultra,
            frontCamera = camera,
            hiddenMusicApps = prefs.getStringSet("hidden_music", fadedDefaults.hiddenMusicApps).orEmpty().toSet(),
            hiddenForegroundApps = prefs.getStringSet("hidden_foreground", fadedDefaults.hiddenForegroundApps).orEmpty().toSet(),
            cameraFitReferenceOffsetY = prefs.getFloat(KEY_CAMERA_FIT_REFERENCE_Y, Float.NaN).takeIf(Float::isFinite)
        )
    }
    val state = mutable.asStateFlow()

    private fun <E : Enum<E>> read(key: String, default: E, choices: List<E>): E =
        choices.firstOrNull { it.name == prefs.getString(key, null) } ?: default

    fun update(change: (MusicIslandSettings) -> MusicIslandSettings) {
        val before = mutable.value
        val after = change(before)
        if (after == before) return
        val editor = prefs.edit()
        IslandNumber.entries.forEach { key ->
            val preference = "number_" + key.name
            if (key == IslandNumber.EXPANDED_ART_RADIUS) {
                // An unset radius follows the selected style's default.
                val radius = after.numbers[key]
                if (before.numbers[key] != radius) {
                    if (radius == null) editor.remove(preference) else editor.putFloat(preference, radius)
                }
            } else if (before[key] != after[key]) {
                editor.putFloat(preference, after[key])
            }
        }
        IslandToggle.entries.forEach { key ->
            if (before[key] != after[key]) editor.putBoolean("toggle_" + key.name, after[key])
        }
        IslandGesture.entries.forEach { key ->
            if (before[key] != after[key]) editor.putString("gesture_" + key.name, after[key].name)
        }
        if (after.customColorArgb != null) editor.putInt("custom_color", after.customColorArgb)
        else editor.remove("custom_color")
        editor.putString("design", after.design.name).putString("player_style", after.playerStyle.name)
            .putString("border_style", after.borderStyle.name).putString("material", after.material.name)
            .putString("color", after.color.name).putString("shape", after.shape.name)
            .putString("animation", after.animation.name).putString("equalizer", after.equalizer.name)
            .putString("power_level", after.powerLevel.name)
            .putString("eco", after.ecoTrigger.name).putString("ultra", after.ultraTrigger.name)
            .putStringSet("hidden_music", after.hiddenMusicApps)
            .putStringSet("hidden_foreground", after.hiddenForegroundApps)
        if (after.cameraFitReferenceOffsetY != before.cameraFitReferenceOffsetY) {
            val reference = after.cameraFitReferenceOffsetY
            if (reference == null) editor.remove(KEY_CAMERA_FIT_REFERENCE_Y)
            else editor.putFloat(KEY_CAMERA_FIT_REFERENCE_Y, reference)
        }
        if (after.frontCamera != null && after.frontCamera != before.frontCamera) {
            after.frontCamera.writeTo(editor)
        }
        editor.apply()
        mutable.value = after
    }

    fun applyDetectedCamera(camera: IslandFrontCamera) {
        if (!camera.isValid()) return
        // Only record the detected camera geometry; never auto-overwrite the user's or Faded preset's dimensions.
        // Explicit camera matching happens only when the user taps "自适应灵动岛" (fitToFrontCamera).
        update { current ->
            if (current.frontCamera == camera) current else current.copy(frontCamera = camera)
        }
    }

    fun fitToFrontCamera(camera: IslandFrontCamera?): Boolean {
        if (camera == null || !camera.isValid()) return false
        update { it.fitVerticalPositionToCamera(camera) }
        return true
    }

    fun resetAnimation() = update {
        it.copy(animation = IslandAnimation.FADED, numbers = it.numbers + IslandAnimation.FADED.values(),
            toggles = it.toggles + (IslandToggle.CUSTOM_ANIMATION to true))
    }

    fun restoreFadedPreset(): IslandCapsuleConfigSummary {
        // Keep the user's restored Faded preset untouched; camera calibration is triggered explicitly
        // via the dedicated "自适应灵动岛" action below it.
        prefs.edit().putBoolean("camera_fit_customized", true).apply()
        update { current ->
            fadedDefaults.copy(
                frontCamera = current.frontCamera,
                toggles = fadedDefaults.toggles + (IslandToggle.ENABLED to current[IslandToggle.ENABLED])
            )
        }
        val restored = mutable.value
        return IslandCapsuleConfigSummary(
            offsetY = restored[IslandNumber.OFFSET_Y],
            compactHeight = restored[IslandNumber.COMPACT_HEIGHT],
            compactWidth = restored[IslandNumber.COMPACT_WIDTH]
        )
    }

    fun applyAnimationPreset(preset: IslandAnimation) = update {
        it.copy(
            animation = preset,
            numbers = it.numbers + preset.values(),
            toggles = it.toggles + (IslandToggle.CUSTOM_ANIMATION to true)
        )
    }

    fun set(key: IslandNumber, value: Float) {
        if (key == IslandNumber.OFFSET_Y || key == IslandNumber.HEIGHT || key == IslandNumber.COMPACT_HEIGHT) {
            prefs.edit().putBoolean("camera_fit_customized", true).apply()
        }
        update {
            it.copy(
                numbers = it.numbers + (key to key.normalize(value)),
                cameraFitReferenceOffsetY = if (key == IslandNumber.OFFSET_Y) null else it.cameraFitReferenceOffsetY
            )
        }
    }

    fun setExact(key: IslandNumber, value: Float) {
        if (key == IslandNumber.OFFSET_Y || key == IslandNumber.HEIGHT || key == IslandNumber.COMPACT_HEIGHT) {
            prefs.edit().putBoolean("camera_fit_customized", true).apply()
        }
        update {
            it.copy(
                numbers = it.numbers + (key to key.quantizeKeyboard(value)),
                cameraFitReferenceOffsetY = if (key == IslandNumber.OFFSET_Y) null else it.cameraFitReferenceOffsetY
            )
        }
    }

    fun set(key: IslandToggle, value: Boolean) = update { current ->
        val extra = when {
            key == IslandToggle.LIGHT_WAVE && value -> mapOf(IslandToggle.LAYERED_WAVE to false)
            key == IslandToggle.LAYERED_WAVE && value -> mapOf(IslandToggle.LIGHT_WAVE to false)
            key == IslandToggle.BORDER -> mapOf(IslandToggle.ACCENT_BORDER to false)
            key == IslandToggle.ACCENT_BORDER -> mapOf(IslandToggle.BORDER to false)
            else -> emptyMap()
        }
        current.copy(toggles = current.toggles + (key to value) + extra)
    }
    fun set(key: IslandGesture, value: IslandAction) = update { it.copy(actions = it.actions + (key to value)) }

    private companion object {
        const val KEY_USER_DISABLED_ISLAND = "island_user_manually_disabled"
        const val KEY_CAMERA_FIT_REFERENCE_Y = "camera_fit_reference_y"
    }
}
