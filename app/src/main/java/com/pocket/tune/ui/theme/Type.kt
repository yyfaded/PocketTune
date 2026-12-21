package com.pocket.tune.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.pocket.tune.R

// Pin these home-screen labels to AOSP's original font shapes rather than the user's selected system font.
val AndroidAospLatinFontFamily = FontFamily(
    Font(R.font.aosp_roboto_regular, weight = FontWeight.Normal),
    Font(R.font.aosp_roboto_medium, weight = FontWeight.Medium),
    Font(R.font.aosp_roboto_bold, weight = FontWeight.Bold)
)

/**
 * 思源黑体（Noto Sans SC）官方可变字体：一个文件覆盖全部字重，550 这类中间档真实存在。
 * 用户 2026-10-30：菜单字重 400 → 550，静态双文件（400/700）表达不了中间档，换可变字体。
 *
 * 两条兼容铁律（切换可变字体后全工程既有文字的粗细必须逐像素不变）：
 * 1. **500（Medium）的请求仍按 400 画** —— Material3 的 titleMedium/labelLarge 等
 *    默认就是 500，旧双文件家族里 500 吸附到 400 渲染，现状如此，不许变粗；
 * 2. **600（SemiBold）的请求仍按 700 画** —— 用户拍板「700 的数值不要改」，
 *    行标题/分组标题的观感必须与旧版完全一致。
 * 只有显式请求的 550（设置菜单项）走真实插值。可变轴要 API 26+，
 * minSdk 24 的老设备上落回默认实例（常规体），粗体由系统合成。
 */
val SourceHanSansFamily = sourceHanSansFamily(mediumWeight = 400)

// The music-island settings opt in to an actual 500-weight Medium instance.
internal val SourceHanSansFamilyWithMedium = sourceHanSansFamily(mediumWeight = 500)

@OptIn(ExperimentalTextApi::class)
private fun sourceHanSansFamily(mediumWeight: Int) = FontFamily(
    Font(
        R.font.noto_sans_sc_variable,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        R.font.noto_sans_sc_variable,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(mediumWeight))
    ),
    Font(
        R.font.noto_sans_sc_variable,
        weight = FontWeight(550),
        variationSettings = FontVariation.Settings(FontVariation.weight(550))
    ),
    Font(
        R.font.noto_sans_sc_variable,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    ),
    Font(
        R.font.noto_sans_sc_variable,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    )
)

/** 圆构黑体（Geource Sans）。原文件本身就是 Bold，两个档位都指回同一份字形，避免二次加粗。 */
val GeourceSansFamily = FontFamily(
    Font(R.font.geourcesans_bold, weight = FontWeight.Normal),
    Font(R.font.geourcesans_bold, weight = FontWeight.Bold)
)

/** MiSans Bold（小米 MiSans，字重 700）。 */
val MiSansBoldFamily = FontFamily(
    Font(R.font.misans_bold, weight = FontWeight.Normal),
    Font(R.font.misans_bold, weight = FontWeight.Bold)
)

/** 当前用户选中的界面字体，由 PocketTuneTheme 提供。 */
val LocalAppFontFamily = staticCompositionLocalOf { SourceHanSansFamily }

/**
 * 界面上所有显式指定中文字体的位置统一走这里。
 *
 * 2026-10-29：不再钉死 AOSP 那份 22 字子集 —— 子集外全部回落到 vivo 系统字体，
 * 看起来像"思源和系统字体混排"。现在直接返回用户在「字体」里选的整套字体（默认思源黑体），
 * 歌名、作者名另行显式使用系统默认字体。
 */
@Composable
fun aospCjkFontFamily(): FontFamily = LocalAppFontFamily.current

// Set of Material typography styles to start with
val Typography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    )
    /* Other default text styles to override
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
    */
)
