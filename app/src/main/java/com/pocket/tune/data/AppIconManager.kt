package com.pocket.tune.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.pocket.tune.R

/**
 * 桌面启动器图标切换（照搬 Halcyon 的 activity-alias 方案，包名已改为 com.pocket.tune）。
 *
 * 原理：AndroidManifest 里为同一启动 Activity（SplashActivity）注册两个
 * <activity-alias>（DarkLauncherAlias / LightLauncherAlias），各自带 MAIN/LAUNCHER
 * 和不同的图标。切换时把选中的 alias 置为 ENABLED、其余全部 DISABLED，
 * 桌面启动器立刻只显示选中的那个图标；带 DONT_KILL_APP 不杀进程。
 */
object AppIconManager {

    /** 图标主题：dark（默认黑色）/ light（白色）。 */
    const val ICON_STYLE_DARK = "dark"
    const val ICON_STYLE_LIGHT = "light"

    // 注意：不能写 Class 的 packageName（Android 10/11 上 alias 解析会炸），直接写死包名。
    private const val LAUNCHER_ALIAS_PACKAGE = "com.pocket.tune"
    private const val DARK_ALIAS = "$LAUNCHER_ALIAS_PACKAGE.DarkLauncherAlias"
    private const val LIGHT_ALIAS = "$LAUNCHER_ALIAS_PACKAGE.LightLauncherAlias"

    fun normalize(style: String?): String =
        if (style == ICON_STYLE_LIGHT) ICON_STYLE_LIGHT else ICON_STYLE_DARK

    /** 启用选中的 alias、禁用其余。先启用再禁用，避免瞬间没有可用启动入口。 */
    fun apply(context: Context, style: String?) {
        val resolved = normalize(style)
        val pm = context.packageManager
        val chosen = if (resolved == ICON_STYLE_LIGHT) LIGHT_ALIAS else DARK_ALIAS
        val other = if (chosen == DARK_ALIAS) LIGHT_ALIAS else DARK_ALIAS
        // Only broadcast a package component change when the effective launcher actually changes.
        for (alias in listOf(chosen, other)) {
            val component = ComponentName(LAUNCHER_ALIAS_PACKAGE, alias)
            val state = pm.getComponentEnabledSetting(component)
            val enabled = state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && alias == DARK_ALIAS)
            val wanted = alias == chosen
            if (enabled != wanted) {
                pm.setComponentEnabledSetting(component, if (wanted) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    else PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            }
        }
    }

    /** 当前图标主题对应的 mipmap 资源（关于页等 UI 展示用）。 */
    @DrawableRes
    fun selectedIconRes(style: String?): Int =
        if (normalize(style) == ICON_STYLE_LIGHT) R.mipmap.ic_launcher_light else R.mipmap.ic_launcher
}
