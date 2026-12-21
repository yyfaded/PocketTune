package com.pocket.tune.data.repo

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "settings_store")
private const val LastPlayerStyle = 11
private const val RemovedLyricTrackStyle = 12

private fun supportedPlayerStyle(style: Int): Int =
    if (style == RemovedLyricTrackStyle) 0 else style.coerceIn(0, LastPlayerStyle)

data class AppSettings(
    val accentIndex: Int = 0,
    val customName: String = "",
    val profileImagePath: String? = null,
    /** 深浅模式（「我的」页主题颜色行最前面的 浅/深）：1 浅色 / 2 深色；0 = 没选过，等同浅色。 */
    val themeMode: Int = 0,
    val reduceMotion: Boolean = false,
    /** 进入软件时的默认播放模式（PlayMode.ordinal：0 顺序 / 3 倒序 / 1 单曲循环 / 2 随机），默认顺序。 */
    val defaultPlayMode: Int = 0,
    /** 进入播放页时是否自动开始播放（默认开）。 */
    val autoPlayOnOpen: Boolean = true,
    /** 壁纸模式：0 默认画卷 / 1 极简皓白 / 2 纯黑夜空 / 3 相册自选 */
    val wallpaperMode: Int = 0,
    /** 自定义壁纸文件绝对路径（相册自选后存入私有目录的路径） */
    val customWallpaperPath: String? = null,
    /** 控件材质：四种玻璃效果，以及 FlClash 标准卡片表面。 */
    val glassMaterialMode: Int = 1,
    /** 底部导航栏样式：0 悬浮岛式 / 1 经典贴底式 */
    val dockStyle: Int = 0,
    /** 播放器样式：0 经典（封面墙）/ 1 视频播放器（竖屏视频窗口）。 */
    val playerStyle: Int = 0
)

class SettingsStore(private val context: Context) {
    private val keyAccent = intPreferencesKey("accent_index")
    private val keyName = stringPreferencesKey("custom_name")
    private val keyImage = stringPreferencesKey("profile_image")
    private val keyTheme = intPreferencesKey("theme_mode")
    private val keyMotion = booleanPreferencesKey("reduce_motion")
    private val keyDefaultMode = intPreferencesKey("default_play_mode")
    private val keyAutoPlayOnOpen = booleanPreferencesKey("auto_play_on_open")
    private val keyWallpaperMode = intPreferencesKey("wallpaper_mode")
    private val keyCustomWallpaperPath = stringPreferencesKey("custom_wallpaper_path")
    private val keyGlassMaterialMode = intPreferencesKey("glass_material_mode")
    private val keyDockStyle = intPreferencesKey("dock_style")
    private val keyPlayerStyle = intPreferencesKey("player_style")

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        // 迁移保护：旧版如果存过"拾音"，把它当作"没设置过"处理，标题回落到 app_name。
        val storedName = prefs[keyName].orEmpty()
        AppSettings(
            prefs[keyAccent] ?: 0,
            if (storedName == "拾音") "" else storedName,
            prefs[keyImage],
            (prefs[keyTheme] ?: 0).coerceIn(0, 2),
            prefs[keyMotion] ?: false,
            (prefs[keyDefaultMode] ?: 0).coerceIn(0, 3),
            prefs[keyAutoPlayOnOpen] ?: true,
            prefs[keyWallpaperMode] ?: 0,
            prefs[keyCustomWallpaperPath],
            (prefs[keyGlassMaterialMode] ?: 1).coerceIn(0, 4),
            0,
            supportedPlayerStyle(prefs[keyPlayerStyle] ?: 0)
        )
    }

    suspend fun setAccentIndex(index: Int) { context.settingsDataStore.edit { it[keyAccent] = index.coerceAtLeast(0) } }
    suspend fun setCustomName(name: String) { context.settingsDataStore.edit { it[keyName] = name.trim().take(24) } }
    suspend fun setProfileImagePath(path: String?) { context.settingsDataStore.edit {
        if (path == null) it.remove(keyImage) else it[keyImage] = path
    } }
    suspend fun setThemeMode(mode: Int) { context.settingsDataStore.edit { it[keyTheme] = mode.coerceIn(0, 2) } }
    suspend fun setReduceMotion(enabled: Boolean) { context.settingsDataStore.edit { it[keyMotion] = enabled } }
    suspend fun setDefaultPlayMode(mode: Int) { context.settingsDataStore.edit { it[keyDefaultMode] = mode.coerceIn(0, 3) } }
    suspend fun setAutoPlayOnOpen(enabled: Boolean) { context.settingsDataStore.edit { it[keyAutoPlayOnOpen] = enabled } }
    suspend fun setWallpaperMode(mode: Int) { context.settingsDataStore.edit { it[keyWallpaperMode] = mode.coerceIn(0, 3) } }
    suspend fun setCustomWallpaperPath(path: String?) { context.settingsDataStore.edit {
        if (path == null) it.remove(keyCustomWallpaperPath) else it[keyCustomWallpaperPath] = path
    } }
    suspend fun setGlassMaterialMode(mode: Int) { context.settingsDataStore.edit { it[keyGlassMaterialMode] = mode.coerceIn(0, 4) } }
    suspend fun setDockStyle(style: Int) { context.settingsDataStore.edit { it[keyDockStyle] = 0 } }

    /** 2–8 为横屏。保留已有样式编号，以便升级后恢复同一个播放页。 */
    suspend fun setPlayerStyle(style: Int) { context.settingsDataStore.edit { it[keyPlayerStyle] = supportedPlayerStyle(style) } }

    /** A stale crash marker must not replace a different style selected in the meantime. */
    suspend fun resetPlayerStyleIfMatches(affectedStyles: Set<Int>) {
        context.settingsDataStore.edit { prefs ->
            if ((prefs[keyPlayerStyle] ?: 0) in affectedStyles) prefs[keyPlayerStyle] = 0
        }
    }
}
