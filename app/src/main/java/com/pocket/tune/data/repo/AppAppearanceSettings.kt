package com.pocket.tune.data.repo

import android.content.SharedPreferences
import android.os.Build

data class AppAppearanceSettings(
    // 「首页与我的」四档，编号就是菜单顺序（用户 2026-10-30 定）：
    //   0 原版纯色 / 1 静止背景（封面高斯模糊，与播放器同款）/ 2 苹果流光 / 3 绚丽歌词
    // 「播放器页面」只有三档（没有纯色，它永远是封面模糊或流光）：
    //   0 静止背景 / 1 苹果流光 / 2 绚丽歌词
    val flowHomeStyle: Int = 2,
    val flowPlayerStyle: Int = 2,
    val flowStyle: Int = 0,
    // 「动态效果」开关已被用户 2026-10-30 移除：流光永远在动。字段保留只为不破坏存档结构，
    // 读写都强制 true（FlowBackdrop 的帧循环和滑杆可用性都读它）。
    val flowEnabled: Boolean = true,
    val flowPauseWithMusic: Boolean = true,
    // 2026-11-07（丙5 任务5）：速度滑杆按域拆成两套 —— 「首页与我的」与「播放器页面」
    // 各有苹果/绚丽两个速度，互不联动。旧版是一对共享字段（flow_apple_speed /
    // flow_beautiful_speed），拨动设置页里任何一条滑杆两处一起动（用户报的诡异联动）。
    // 首次加载时用旧共享键的存值给两套新键播种，老用户速度不丢。
    val flowHomeAppleSpeed: Int = 10,
    val flowHomeBeautifulSpeed: Int = 25,
    val flowPlayerAppleSpeed: Int = 10,
    val flowPlayerBeautifulSpeed: Int = 25,
    val flowBeautifulBlur: Int = 32,
    val flowBeautifulBrightness: Int = 70,
    val languageTag: String? = null,
    val themeMode: Int = 0,
    val themeColorIndex: Int = 0,
    val customThemeColors: List<Int> = emptyList(),
    val colorStyle: Int = 1,
    val pureBlack: Boolean = false,
    val glassMaterialMode: Int = 1,
    // 底部导航栏样式已固定为悬浮（0），字段保留兼容旧存档，读写统一强制 0。
    val dockStyle: Int = 0,
    val dockMaterialMode: Int = 0,
    val dockUiMaterialMode: Int = 1,
    val dockAutoCollapse: Boolean = true,
    val tabAnimation: Int = 0,
    val appIconStyle: String = "dark",
    val fontFamily: Int = 0,
    val textScale: Float = 1f,
    val customTextScaleEnabled: Boolean = false
) {
    fun save(preferences: SharedPreferences) {
        preferences.edit().apply {
            putInt(KEY_FLOW_HOME_STYLE, flowHomeStyle.coerceIn(0, 3))
            putInt("flow_player_style", flowPlayerStyle.coerceIn(0, 2))
            putInt("flow_style", flowStyle.coerceIn(0, 1))
            putBoolean("flow_enabled", true)
            putBoolean("flow_pause_with_music", flowPauseWithMusic)
            putInt("flow_home_apple_speed", flowHomeAppleSpeed.coerceIn(5, 60))
            putInt("flow_home_beautiful_speed", flowHomeBeautifulSpeed.coerceIn(5, 60))
            putInt("flow_player_apple_speed", flowPlayerAppleSpeed.coerceIn(5, 60))
            putInt("flow_player_beautiful_speed", flowPlayerBeautifulSpeed.coerceIn(5, 60))
            putInt("flow_beautiful_blur", flowBeautifulBlur.coerceIn(0, 80))
            putInt("flow_beautiful_brightness", flowBeautifulBrightness.coerceIn(30, 120))
            putInt(KEY_THEME_MODE, themeMode.coerceIn(0, 2))
            putInt(KEY_THEME_COLOR, themeColorIndex.coerceIn(-1, 99))
            putString(KEY_CUSTOM_THEME_COLORS, customThemeColors.joinToString(","))
            putInt(KEY_COLOR_STYLE, colorStyle.coerceIn(0, 3))
            putBoolean(KEY_PURE_BLACK, pureBlack)
            putInt(KEY_GLASS_MATERIAL, glassMaterialMode.coerceIn(0, 4))
            putInt(KEY_DOCK_STYLE, 0)
            putInt(KEY_DOCK_MATERIAL, dockMaterialMode.coerceIn(0, 2))
            putInt(KEY_DOCK_UI_MATERIAL, dockUiMaterialMode.coerceIn(0, 4))
            putBoolean(KEY_DOCK_AUTO_COLLAPSE, dockAutoCollapse)
            putInt(KEY_TAB_ANIMATION, tabAnimation.coerceIn(0, 2))
            putString(KEY_APP_ICON, com.pocket.tune.data.AppIconManager.normalize(appIconStyle))
            putInt(KEY_FONT_FAMILY, fontFamily.coerceIn(0, 2))
            putFloat(KEY_TEXT_SCALE, textScale.coerceIn(0.8f, 1.3f))
            putBoolean(KEY_CUSTOM_TEXT_SCALE, customTextScaleEnabled)
            if (languageTag.isNullOrBlank()) remove(KEY_LANGUAGE)
            else putString(KEY_LANGUAGE, languageTag)
            // The alert and the popup menus store no tier of their own any more (both follow
            // glassMaterialMode), so drop the ones an older build left.
            remove(KEY_DIALOG_MATERIAL_LEGACY)
            remove(KEY_MENU_MATERIAL_LEGACY)
        }.apply()
    }

    companion object {
        const val KEY_LANGUAGE = "ui_language"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_THEME_COLOR = "theme_color_index"
        const val KEY_CUSTOM_THEME_COLORS = "custom_theme_colors"
        const val KEY_COLOR_STYLE = "theme_color_style"
        const val KEY_PURE_BLACK = "theme_pure_black"
        const val KEY_GLASS_MATERIAL = "glass_material_mode"
        const val KEY_DOCK_STYLE = "dock_style"
        // v2 ignores the previous selector's stored value; 0 restores the original glass dock.
        const val KEY_DOCK_MATERIAL = "dock_material_mode_v2"
        const val KEY_DOCK_UI_MATERIAL = "dock_ui_material_mode_v3"
        const val KEY_DOCK_AUTO_COLLAPSE = "dock_auto_collapse"
        /**
         * Written by an earlier build that stored the popup menu's own material tier. Nothing
         * reads it any more — menus follow the global UI material (用户 2026-10-25) — so it is
         * cleared on the next save.
         */
        private const val KEY_MENU_MATERIAL_LEGACY = "menu_material_mode"
        /**
         * Written by an earlier build that stored the alert's tier on its own. Nothing reads it
         * any more — the alert follows the menu tier — so it is cleared on the next save.
         */
        private const val KEY_DIALOG_MATERIAL_LEGACY = "dialog_material_mode"
        const val KEY_TAB_ANIMATION = "tab_animation"
        const val KEY_APP_ICON = "app_icon_style"
        const val KEY_FONT_FAMILY = "font_family_mode"

        /**
         * The font used to default to the bundled AOSP face, so installs that
         * saved a setting carry `font_family_mode = 1` and would keep the old
         * look forever. Run once and drop back to the system font.
         */
        private const val KEY_FONT_DEFAULT_MIGRATED = "font_family_default_migrated_v1"
        const val KEY_TEXT_SCALE = "text_scale"
        const val KEY_CUSTOM_TEXT_SCALE = "custom_text_scale_enabled"

        const val KEY_FLOW_HOME_STYLE = "flow_home_style"
        /**
         * 用户 2026-10-30 把「首页与我的」四档重排为
         * 0 原版纯色 / 1 静止背景 / 2 苹果流光 / 3 绚丽歌词
         * （上一版是 0 静止 / 1 苹果 / 2 绚丽 / 3 纯色）。旧存档里的数字必须翻译一次，
         * 翻译结果立刻写回并打上这个标记，保证只翻译一次。
         */
        private const val KEY_FLOW_ORDER_V2 = "flow_home_style_order_v2"

        /**
         * 用户 2026-10-31：两处背景默认档改为
         * 「首页与我的」→ 苹果流光（2）、「播放器页面」→ 绚丽歌词（2）。
         * 老用户存档里存的还是旧默认值，光改默认看不见 —— 打这个一次性标记，
         * 首次加载时把两处档位顶到新默认并立刻落盘，之后用户改什么就存什么。
         */
        private const val KEY_FLOW_DEFAULT_V3 = "flow_home_player_default_v3"

        /** 读取「首页与我的」档位，必要时把旧编号按旧顺序翻译成新顺序。 */
        private fun loadHomeStyle(preferences: SharedPreferences): Int {
            val raw = preferences.getInt(KEY_FLOW_HOME_STYLE, Int.MIN_VALUE)
            if (preferences.getBoolean(KEY_FLOW_ORDER_V2, false)) {
                return if (raw == Int.MIN_VALUE) 2 else raw.coerceIn(0, 3)
            }
            val migrated = when (raw) {
                Int.MIN_VALUE -> 2 // 全新安装：默认「苹果流光」（用户 2026-10-31）
                0 -> 1             // 旧 静止背景 → 新 静止背景
                1 -> 2             // 旧 苹果流光 → 新 苹果流光
                2 -> 3             // 旧 绚丽歌词 → 新 绚丽歌词
                else -> 0          // 旧 3（上一版才加的「原版纯色」）→ 新 0 原版纯色
            }
            preferences.edit()
                .putInt(KEY_FLOW_HOME_STYLE, migrated)
                .putBoolean(KEY_FLOW_ORDER_V2, true)
                .apply()
            return migrated
        }

        fun load(preferences: SharedPreferences): AppAppearanceSettings {
            val defaultMaterial = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) 3 else 1
            if (!preferences.getBoolean(KEY_FONT_DEFAULT_MIGRATED, false)) {
                preferences.edit()
                    .putInt(KEY_FONT_FAMILY, 0)
                    .putBoolean(KEY_FONT_DEFAULT_MIGRATED, true)
                    .apply()
            }
            // 一次性默认档迁移（用户 2026-10-31）：首页与我的 → 苹果流光、播放器页面 → 绚丽歌词。
            // 打过标记后这里永远不再干预，用户自己选的档位原样保留。
            val flowDefaultBump = !preferences.getBoolean(KEY_FLOW_DEFAULT_V3, false)
            if (flowDefaultBump) {
                preferences.edit()
                    .putInt(KEY_FLOW_HOME_STYLE, 2)
                    .putInt("flow_player_style", 2)
                    // 顺手把旧编号翻译标记也打上：否则下次加载 loadHomeStyle 会把刚写入的
                    // 2 当成"旧编号 绚丽歌词"再翻译成 3（苹果流光被错顶成绚丽歌词）。
                    .putBoolean(KEY_FLOW_ORDER_V2, true)
                    .putBoolean(KEY_FLOW_DEFAULT_V3, true)
                    .apply()
            }
            return AppAppearanceSettings(
                // Preserve the previously selected home flow; the player was restored to
                // its original static background before these independent settings existed.
                flowHomeStyle = if (flowDefaultBump) 2 else loadHomeStyle(preferences),
                flowPlayerStyle = preferences.getInt("flow_player_style", 2).coerceIn(0, 2),
                flowStyle = preferences.getInt("flow_style", 0).coerceIn(0, 1),
                flowEnabled = true,
                flowPauseWithMusic = preferences.getBoolean("flow_pause_with_music", true),
                // 丙5 任务5：新四键首次读取时用旧共享键的存值播种（老用户速度不丢）；
                // 新键一旦落盘就只认新键。
                flowHomeAppleSpeed = preferences.getInt(
                    "flow_home_apple_speed",
                    preferences.getInt("flow_apple_speed", 10)
                ).coerceIn(5, 60),
                flowHomeBeautifulSpeed = preferences.getInt(
                    "flow_home_beautiful_speed",
                    preferences.getInt("flow_beautiful_speed", 25)
                ).coerceIn(5, 60),
                flowPlayerAppleSpeed = preferences.getInt(
                    "flow_player_apple_speed",
                    preferences.getInt("flow_apple_speed", 10)
                ).coerceIn(5, 60),
                flowPlayerBeautifulSpeed = preferences.getInt(
                    "flow_player_beautiful_speed",
                    preferences.getInt("flow_beautiful_speed", 25)
                ).coerceIn(5, 60),
                flowBeautifulBlur = preferences.getInt("flow_beautiful_blur", 32).coerceIn(0, 80),
                flowBeautifulBrightness = preferences.getInt("flow_beautiful_brightness", 70).coerceIn(30, 120),
                languageTag = preferences.getString(KEY_LANGUAGE, null),
                themeMode = preferences.getInt(KEY_THEME_MODE, 0).coerceIn(0, 2),
                themeColorIndex = preferences.getInt(KEY_THEME_COLOR, 0).coerceIn(-1, 99),
                customThemeColors = preferences.getString(KEY_CUSTOM_THEME_COLORS, "")
                    .orEmpty().split(',').mapNotNull { it.toIntOrNull() }.take(90),
                colorStyle = preferences.getInt(KEY_COLOR_STYLE, 1).coerceIn(0, 3),
                pureBlack = preferences.getBoolean(KEY_PURE_BLACK, false),
                glassMaterialMode = preferences.getInt(KEY_GLASS_MATERIAL, defaultMaterial).coerceIn(0, 4),
                dockStyle = 0,
                dockMaterialMode = preferences.getInt(KEY_DOCK_MATERIAL, 0).coerceIn(0, 2),
                dockUiMaterialMode = preferences.getInt(
                    KEY_DOCK_UI_MATERIAL,
                    preferences.getInt(KEY_GLASS_MATERIAL, defaultMaterial)
                ).coerceIn(0, 4),
                dockAutoCollapse = preferences.getBoolean(KEY_DOCK_AUTO_COLLAPSE, true),
                tabAnimation = preferences.getInt(KEY_TAB_ANIMATION, 0).coerceIn(0, 2),
                appIconStyle = com.pocket.tune.data.AppIconManager.normalize(
                    preferences.getString(KEY_APP_ICON, "dark")
                ),
                fontFamily = preferences.getInt(KEY_FONT_FAMILY, 0).coerceIn(0, 2),
                textScale = preferences.getFloat(KEY_TEXT_SCALE, 1f).coerceIn(0.8f, 1.3f),
                customTextScaleEnabled = preferences.getBoolean(
                    KEY_CUSTOM_TEXT_SCALE,
                    preferences.getFloat(KEY_TEXT_SCALE, 1f) != 1f
                )
            )
        }
    }
}

/**
 * 「首页与我的」的档位 → 通用背景种类：
 *   0 静止背景（封面模糊） / 1 苹果流光 / 2 绚丽歌词 / 3 原版纯色
 * 用户 2026-10-30 定的首页顺序是 纯色 → 静止 → 苹果 → 绚丽，和这里的种类编号是两套东西，
 * 所以两页要比较"是不是同一张背景"时必须先过这个函数，不能直接比存档数字。
 */
fun homeFlowKind(style: Int): Int = when (style) {
    0 -> 3 // 原版纯色
    1 -> 0 // 静止背景
    2 -> 1 // 苹果流光
    else -> 2 // 绚丽歌词
}

/** 「播放器页面」的档位 → 通用背景种类（它本来就只有 静止 / 苹果 / 绚丽 三档，编号即种类）。 */
fun playerFlowKind(style: Int): Int = style.coerceIn(0, 2)
