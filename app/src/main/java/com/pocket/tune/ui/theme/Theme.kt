package com.pocket.tune.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import com.google.android.material.color.utilities.DynamicColor
import com.google.android.material.color.utilities.DynamicScheme
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.MaterialDynamicColors
import com.google.android.material.color.utilities.SchemeContent
import com.google.android.material.color.utilities.SchemeMonochrome
import com.google.android.material.color.utilities.SchemeTonalSpot
import com.google.android.material.color.utilities.TonalPalette
import kotlin.math.max
import kotlin.math.min

private val AccentColors = listOf(
    Color(0xFF007AFF), Color(0xFF34C759), Color(0xFFAF52DE), Color(0xFFFF9500),
    Color(0xFFFF3B30), Color(0xFF1596A6), Color(0xFF4C609B), Color(0xFFFF2D55),
    Color(0xFFFFCC00), Color(0xFF8E8E93)
)

private fun seedColor(
    index: Int,
    customColors: List<Int>,
    systemColor: Color
): Color = when {
    index == -1 -> systemColor
    index >= 10 -> customColors.getOrNull(index - 10)?.let(::Color) ?: AccentColors.first()
    else -> AccentColors[index.coerceIn(0, AccentColors.lastIndex)]
}

/**
 * Uses the same HCT seed and primary role as FlClash for the color picker previews.
 * Atmosphere (style 1) deliberately keeps the source accent and tints neutral roles.
 */
fun pocketTuneAccentColor(
    index: Int,
    colorStyle: Int,
    customColors: List<Int> = emptyList(),
    systemColor: Color = Color(0xFF4C609B)
): Color {
    val seed = seedColor(index, customColors, systemColor)
    val source = Hct.fromInt(seed.toArgb())
    val style = colorStyle.coerceIn(0, 3)
    if (style == 0 || style == 1) return seed
    val scheme = createDynamicScheme(source, dark = false, style = style)
    return Color(MaterialDynamicColors().primary().getArgb(scheme))
}

private fun createDynamicScheme(source: Hct, dark: Boolean, style: Int): DynamicScheme = when (style) {
    2 -> SchemeTonalSpot(source, dark, 0.0)
    3 -> SchemeMonochrome(source, dark, 0.0)
    else -> SchemeContent(source, dark, 0.0)
}

private fun seededColorScheme(
    seed: Color,
    dark: Boolean,
    style: Int,
    pureBlack: Boolean
): ColorScheme {
    val source = Hct.fromInt(seed.toArgb())
    val dynamicScheme = createDynamicScheme(source, dark, style.coerceIn(0, 3))
    val roles = MaterialDynamicColors()
    fun role(color: DynamicColor) = Color(color.getArgb(dynamicScheme))
    val tint = if (style == 1) min(source.chroma / 6.0, 10.0) else null
    fun neutral(color: DynamicColor, maxChroma: Double): Color {
        val palette = color.palette.apply(dynamicScheme)
        val chroma = tint ?: min(palette.chroma, maxChroma)
        return Color(Hct.from(palette.hue, chroma, color.getTone(dynamicScheme)).toInt())
    }

    val primaryPalette = dynamicScheme.primaryPalette
    val primaryContainerPalette = TonalPalette.fromHueAndChroma(
        primaryPalette.hue,
        min(primaryPalette.chroma, 48.0)
    )
    val accent = if (style <= 1) {
        val tone = if (dark) {
            (source.tone + 3.0).coerceIn(50.0, 75.0)
        } else {
            source.tone.coerceIn(35.0, 60.0)
        }
        val primary = if (tone == source.tone) {
            seed
        } else {
            Color(Hct.from(source.hue, source.chroma, tone).toInt())
        }
        primary to if (tone <= 60.0) Color.White else Color(primaryPalette.tone(10))
    } else null

    val surfaceChroma = 3.0
    val paperChroma = if (dark) surfaceChroma else 1.5
    val base = ColorScheme(
        primary = accent?.first ?: role(roles.primary()),
        onPrimary = accent?.second ?: role(roles.onPrimary()),
        primaryContainer = Color(primaryContainerPalette.tone(if (dark) 30 else 90)),
        onPrimaryContainer = Color(primaryContainerPalette.tone(if (dark) 90 else 30)),
        inversePrimary = role(roles.inversePrimary()),
        secondary = role(roles.secondary()),
        onSecondary = role(roles.onSecondary()),
        secondaryContainer = role(roles.secondaryContainer()),
        onSecondaryContainer = role(roles.onSecondaryContainer()),
        tertiary = role(roles.tertiary()),
        onTertiary = role(roles.onTertiary()),
        tertiaryContainer = role(roles.tertiaryContainer()),
        onTertiaryContainer = role(roles.onTertiaryContainer()),
        background = role(roles.background()),
        onBackground = role(roles.onBackground()),
        surface = neutral(roles.surface(), paperChroma),
        onSurface = role(roles.onSurface()),
        surfaceVariant = role(roles.surfaceVariant()),
        onSurfaceVariant = role(roles.onSurfaceVariant()),
        surfaceTint = accent?.first ?: role(roles.surfaceTint()),
        inverseSurface = role(roles.inverseSurface()),
        inverseOnSurface = role(roles.inverseOnSurface()),
        error = role(roles.error()),
        onError = role(roles.onError()),
        errorContainer = role(roles.errorContainer()),
        onErrorContainer = role(roles.onErrorContainer()),
        outline = role(roles.outline()),
        outlineVariant = neutral(roles.outlineVariant(), 4.0),
        scrim = role(roles.scrim()),
        primaryFixed = role(roles.primaryFixed()),
        primaryFixedDim = role(roles.primaryFixedDim()),
        onPrimaryFixed = role(roles.onPrimaryFixed()),
        onPrimaryFixedVariant = role(roles.onPrimaryFixedVariant()),
        secondaryFixed = role(roles.secondaryFixed()),
        secondaryFixedDim = role(roles.secondaryFixedDim()),
        onSecondaryFixed = role(roles.onSecondaryFixed()),
        onSecondaryFixedVariant = role(roles.onSecondaryFixedVariant()),
        tertiaryFixed = role(roles.tertiaryFixed()),
        tertiaryFixedDim = role(roles.tertiaryFixedDim()),
        onTertiaryFixed = role(roles.onTertiaryFixed()),
        onTertiaryFixedVariant = role(roles.onTertiaryFixedVariant()),
        surfaceContainerLowest = neutral(roles.surfaceContainerLowest(), surfaceChroma),
        surfaceContainerLow = neutral(roles.surfaceContainerLow(), surfaceChroma),
        surfaceContainer = neutral(roles.surfaceContainer(), surfaceChroma),
        surfaceContainerHigh = neutral(roles.surfaceContainerHigh(), surfaceChroma),
        surfaceContainerHighest = neutral(roles.surfaceContainerHighest(), surfaceChroma),
        surfaceDim = neutral(roles.surfaceDim(), surfaceChroma),
        surfaceBright = neutral(roles.surfaceBright(), paperChroma)
    )

    if (!pureBlack || !dark) return base
    val shift = Hct.fromInt(base.surface.toArgb()).tone
    fun lower(color: Color): Color {
        val hct = Hct.fromInt(color.toArgb())
        return Color(Hct.from(hct.hue, hct.chroma, max(hct.tone - shift, 0.0)).toInt())
    }
    return base.copy(
        surface = Color.Black,
        surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = lower(base.surfaceContainerLow),
        surfaceContainer = lower(base.surfaceContainer),
        surfaceContainerHigh = lower(base.surfaceContainerHigh),
        surfaceContainerHighest = lower(base.surfaceContainerHighest),
        surfaceBright = lower(base.surfaceBright)
    )
}

@Composable
fun PocketTuneTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeColorIndex: Int = 0,
    colorStyle: Int = 0,
    customThemeColors: List<Int> = emptyList(),
    pureBlack: Boolean = false,
    fontFamilyMode: Int = 0,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemColor = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Color(context.getColor(android.R.color.system_accent1_500))
        } else Color(0xFF4C609B)
    }
    val seed = seedColor(themeColorIndex, customThemeColors, systemColor)
    val colorScheme = remember(seed, darkTheme, colorStyle, pureBlack) {
        seededColorScheme(seed, darkTheme, colorStyle, pureBlack)
    }
    val animatedColorScheme = animateColorScheme(colorScheme)
    val fontFamily = when (fontFamilyMode) {
        1 -> GeourceSansFamily
        2 -> MiSansBoldFamily
        else -> SourceHanSansFamily
    }
    val appTypography = remember(fontFamily) {
        Typography.copy(
            displayLarge = Typography.displayLarge.copy(fontFamily = fontFamily),
            displayMedium = Typography.displayMedium.copy(fontFamily = fontFamily),
            displaySmall = Typography.displaySmall.copy(fontFamily = fontFamily),
            headlineLarge = Typography.headlineLarge.copy(fontFamily = fontFamily),
            headlineMedium = Typography.headlineMedium.copy(fontFamily = fontFamily),
            headlineSmall = Typography.headlineSmall.copy(fontFamily = fontFamily),
            titleLarge = Typography.titleLarge.copy(fontFamily = fontFamily),
            titleMedium = Typography.titleMedium.copy(fontFamily = fontFamily),
            titleSmall = Typography.titleSmall.copy(fontFamily = fontFamily),
            bodyLarge = Typography.bodyLarge.copy(fontFamily = fontFamily),
            bodyMedium = Typography.bodyMedium.copy(fontFamily = fontFamily),
            bodySmall = Typography.bodySmall.copy(fontFamily = fontFamily),
            labelLarge = Typography.labelLarge.copy(fontFamily = fontFamily),
            labelMedium = Typography.labelMedium.copy(fontFamily = fontFamily),
            labelSmall = Typography.labelSmall.copy(fontFamily = fontFamily)
        )
    }
    CompositionLocalProvider(LocalAppFontFamily provides fontFamily) {
        MaterialTheme(colorScheme = animatedColorScheme, typography = appTypography, content = content)
    }
}

/** Animate semantic roles together via a single progress driver so a style change stays synchronized. */
@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    var fromScheme by remember { mutableStateOf(target) }
    var toScheme by remember { mutableStateOf(target) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (target != toScheme) {
            fromScheme = if (progress.value >= 1f) {
                toScheme
            } else {
                lerpColorScheme(fromScheme, toScheme, progress.value)
            }
            toScheme = target
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis = 240, easing = FastOutSlowInEasing))
        }
    }
    val t = progress.value
    return if (t >= 1f) toScheme else lerpColorScheme(fromScheme, toScheme, t)
}

private fun lerpColorScheme(from: ColorScheme, to: ColorScheme, t: Float): ColorScheme = to.copy(
    primary = lerp(from.primary, to.primary, t),
    onPrimary = lerp(from.onPrimary, to.onPrimary, t),
    primaryContainer = lerp(from.primaryContainer, to.primaryContainer, t),
    onPrimaryContainer = lerp(from.onPrimaryContainer, to.onPrimaryContainer, t),
    inversePrimary = lerp(from.inversePrimary, to.inversePrimary, t),
    secondary = lerp(from.secondary, to.secondary, t),
    onSecondary = lerp(from.onSecondary, to.onSecondary, t),
    secondaryContainer = lerp(from.secondaryContainer, to.secondaryContainer, t),
    onSecondaryContainer = lerp(from.onSecondaryContainer, to.onSecondaryContainer, t),
    tertiary = lerp(from.tertiary, to.tertiary, t),
    onTertiary = lerp(from.onTertiary, to.onTertiary, t),
    tertiaryContainer = lerp(from.tertiaryContainer, to.tertiaryContainer, t),
    onTertiaryContainer = lerp(from.onTertiaryContainer, to.onTertiaryContainer, t),
    background = lerp(from.background, to.background, t),
    onBackground = lerp(from.onBackground, to.onBackground, t),
    surface = lerp(from.surface, to.surface, t),
    onSurface = lerp(from.onSurface, to.onSurface, t),
    surfaceVariant = lerp(from.surfaceVariant, to.surfaceVariant, t),
    onSurfaceVariant = lerp(from.onSurfaceVariant, to.onSurfaceVariant, t),
    surfaceTint = lerp(from.surfaceTint, to.surfaceTint, t),
    inverseSurface = lerp(from.inverseSurface, to.inverseSurface, t),
    inverseOnSurface = lerp(from.inverseOnSurface, to.inverseOnSurface, t),
    error = lerp(from.error, to.error, t),
    onError = lerp(from.onError, to.onError, t),
    errorContainer = lerp(from.errorContainer, to.errorContainer, t),
    onErrorContainer = lerp(from.onErrorContainer, to.onErrorContainer, t),
    outline = lerp(from.outline, to.outline, t),
    outlineVariant = lerp(from.outlineVariant, to.outlineVariant, t),
    scrim = lerp(from.scrim, to.scrim, t),
    surfaceBright = lerp(from.surfaceBright, to.surfaceBright, t),
    surfaceDim = lerp(from.surfaceDim, to.surfaceDim, t),
    surfaceContainer = lerp(from.surfaceContainer, to.surfaceContainer, t),
    surfaceContainerHigh = lerp(from.surfaceContainerHigh, to.surfaceContainerHigh, t),
    surfaceContainerHighest = lerp(from.surfaceContainerHighest, to.surfaceContainerHighest, t),
    surfaceContainerLow = lerp(from.surfaceContainerLow, to.surfaceContainerLow, t),
    surfaceContainerLowest = lerp(from.surfaceContainerLowest, to.surfaceContainerLowest, t),
    primaryFixed = lerp(from.primaryFixed, to.primaryFixed, t),
    primaryFixedDim = lerp(from.primaryFixedDim, to.primaryFixedDim, t),
    onPrimaryFixed = lerp(from.onPrimaryFixed, to.onPrimaryFixed, t),
    onPrimaryFixedVariant = lerp(from.onPrimaryFixedVariant, to.onPrimaryFixedVariant, t),
    secondaryFixed = lerp(from.secondaryFixed, to.secondaryFixed, t),
    secondaryFixedDim = lerp(from.secondaryFixedDim, to.secondaryFixedDim, t),
    onSecondaryFixed = lerp(from.onSecondaryFixed, to.onSecondaryFixed, t),
    onSecondaryFixedVariant = lerp(from.onSecondaryFixedVariant, to.onSecondaryFixedVariant, t),
    tertiaryFixed = lerp(from.tertiaryFixed, to.tertiaryFixed, t),
    tertiaryFixedDim = lerp(from.tertiaryFixedDim, to.tertiaryFixedDim, t),
    onTertiaryFixed = lerp(from.onTertiaryFixed, to.onTertiaryFixed, t),
    onTertiaryFixedVariant = lerp(from.onTertiaryFixedVariant, to.onTertiaryFixedVariant, t)
)
