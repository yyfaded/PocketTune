package com.pocket.tune.ui.components

import android.content.Context
import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 手机屏幕四角的物理圆角半径。
 *
 * 用途：凡是"内容要一直铺到屏幕四角"的动画，圆角不该一路收到 0 —— 那会让页面用自己的
 * 直角去盖手机那块已经磨圆的玻璃，看起来"比手机还方"。正确做法是收到**这台机器真实的
 * R 角**就停住（此时页面圆角与屏幕圆角重合，肉眼完全看不出来），等动画彻底归位之后再切成 0。
 *
 * 检测只在第一次真正读到的时候做一次，然后写进 `pocket_tune` 偏好里长期保存：
 *   · 首次启动时 `rootWindowInsets` 还可能是 null —— 那种情况下**不写缓存**，本次先用
 *     [Fallback] 顶一下，下次进入应用再试一次，绝不会把"猜的 20dp"永久钉死；
 *   · 一旦读到过真实值，就再也不去查系统了（也不会因为换主题、旋转、重启而变）。
 *
 * 2026-10-30：从 `MainActivity` 里那段「导航栏底部两角」的内联逻辑抽出来，
 * 导航栏与二级页转场共用同一份数据。
 */
object ScreenCorners {

    private const val PREFS = "pocket_tune"
    private const val KEY = "screen_corner_radius_dp"

    /** 读不到时的估值。绝大多数直屏手机在 16~24dp 之间。 */
    val Fallback: Dp = 20.dp

    /**
     * 拿它当"动画期间的圆角下限"时允许的最大值。
     * 少数 ROM 会报出离谱的数字（例如把整块屏幕当圆角），钳一下免得页面被切成圆球。
     */
    val MaxStop: Dp = 32.dp

    /** 进程内缓存：同一个 Session 里不重复读 prefs / 不重复问系统。 */
    @Volatile
    private var memory: Dp? = null

    /**
     * 读屏幕 R 角。返回 null 表示"现在还不知道"（首次启动、insets 未就绪、系统 < Android 12）。
     *
     * 读到就立刻持久化 —— 之后无论重启多少次都直接命中缓存，不再做检测。
     */
    fun radiusDp(context: Context, view: View?, density: Density): Dp? {
        memory?.let { return it }

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cached = prefs.getFloat(KEY, -1f)
        if (cached > 0f) {
            val value = cached.dp
            memory = value
            return value
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && view != null) {
            // insets 还没就绪（首帧常见）→ 返回 null，调用方先用手感值顶着，几帧后重试。
            val insets = view.rootWindowInsets ?: return null
            // 四个角都读一遍，取最大值：折叠屏/异形屏有的角是 0、有的角是真实 R 角。
            val radii = listOf(
                RoundedCorner.POSITION_TOP_LEFT,
                RoundedCorner.POSITION_TOP_RIGHT,
                RoundedCorner.POSITION_BOTTOM_LEFT,
                RoundedCorner.POSITION_BOTTOM_RIGHT
            ).mapNotNull { position ->
                insets.getRoundedCorner(position)?.radius?.takeIf { it > 0 }
            }
            val radiusPx = radii.maxOrNull()
            if (radiusPx != null) {
                val dpValue = with(density) { radiusPx.toDp().value }
                // 只在这里写一次；此后永远走上面的缓存分支。
                prefs.edit().putFloat(KEY, dpValue).apply()
                memory = dpValue.dp
                return dpValue.dp
            }
            // insets 已经就绪、但系统报不出任何圆角 —— 这台就是直角屏（或 ROM 不提供）。
            // 明确返回 0dp，绝不用 20dp 去"猜"一个圆角，否则直角屏会被凭空切掉四个角。
            memory = 0.dp
            return 0.dp
        }
        return null
    }
}

/**
 * 供 Composable 使用的屏幕 R 角。
 *
 * 首帧经常读不到 insets（视图还没 attach / 还没收到 insets），所以先返回 [ScreenCorners.Fallback]，
 * 再用几帧的窗口等 insets 到位后重读一次 —— 读到就换成真实值，读不到就维持估值。
 */
@Composable
fun rememberScreenCornerRadiusDp(): Dp {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current

    var radius by remember(context, view) {
        mutableStateOf(ScreenCorners.radiusDp(context, view, density) ?: ScreenCorners.Fallback)
    }

    LaunchedEffect(context, view, density) {
        var attempts = 0
        while (attempts < 8) {
            val known = ScreenCorners.radiusDp(context, view, density)
            if (known != null) {
                radius = known
                return@LaunchedEffect
            }
            withFrameNanos { }
            attempts++
        }
    }

    return radius
}
