package com.hakim.liquify.catalog.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color

/**
 * Catalog-specific color roles derived from the app's active Material scheme.
 *
 * The glass recipe remains independent from these roles, while accents and neutral surfaces follow
 * the same HCT palette as the Material UI.
 */
@Immutable
data class CatalogColors(
    val isLight: Boolean,
    /** Primary text and glyphs. */
    val content: Color,
    /** Body copy and captions. */
    val secondaryContent: Color,
    /** Painted behind the wallpaper, and visible wherever it does not reach. */
    val background: Color,
    val divider: Color,
    /** Sliders, the tab indicator's tint. */
    val accent: Color,
    /** Unfilled slider track and toggle track. */
    val track: Color,
    /** Toggle track once it is on. */
    val toggleOn: Color,
    /**
     * Tint blended into the glass itself.
     *
     * This is the one colour that reaches the material, and it is what makes a card read as a
     * *light* pane in light mode rather than as a dark one with light text swapped out.
     */
    val glassTint: Color,
    /**
     * Fill of a plain, *non-glass* surface.
     *
     * Glass stacked on glass reads as one backdrop bleeding through another, so anything that
     * holds glass controls — and any text that would otherwise sit bare on the wallpaper — gets
     * this instead. Green because it belongs to the same scene as the wallpaper; near-opaque
     * because its whole job is to guarantee contrast.
     */
    val materialSurface: Color,
    /** Opaque wash on a resting slider thumb or toggle knob. */
    val knob: Color,
    /** Fill behind the tab bar. */
    val tabContainer: Color,
    /** Wash on the resting tab indicator. */
    val tabIndicator: Color,
    val controlShadow: Color
)

val DarkCatalogColors: CatalogColors = CatalogColors(
    isLight = false,
    content = Color.White,
    secondaryContent = Color.White.copy(alpha = 0.78f),
    background = Color(0xFF0B0F16),
    divider = Color.White.copy(alpha = 0.12f),
    accent = Color(0xFF0091FF),
    track = Color(0xFF787880).copy(alpha = 0.36f),
    toggleOn = Color(0xFF3066D1),
    glassTint = Color.White.copy(alpha = 0.05f),
    materialSurface = Color(0xFF161D24).copy(alpha = 0.94f),
    knob = Color.White,
    tabContainer = Color(0xFF121212).copy(alpha = 0.4f),
    tabIndicator = Color.White.copy(alpha = 0.22f),
    controlShadow = Color.Black.copy(alpha = 0.05f)
)

val LightCatalogColors: CatalogColors = CatalogColors(
    isLight = true,
    content = Color(0xFF0B0F16),
    secondaryContent = Color(0xFF0B0F16).copy(alpha = 0.72f),
    background = Color(0xFFEDF1F5),
    divider = Color.Black.copy(alpha = 0.12f),
    accent = Color(0xFF0A7CFF),
    track = Color(0xFF787880).copy(alpha = 0.28f),
    toggleOn = Color(0xFF346FC7),
    // Far stronger than its dark counterpart on purpose: the wallpaper behind the glass is the same
    // dark photograph in both modes, so a light pane has to be made light here rather than inherited.
    glassTint = Color.White.copy(alpha = 0.42f),
    materialSurface = Color(0xFFBDC9E7).copy(alpha = 0.94f),
    knob = Color.White,
    tabContainer = Color(0xFFFAFAFA).copy(alpha = 0.4f),
    tabIndicator = Color.Black.copy(alpha = 0.22f),
    controlShadow = Color.Black.copy(alpha = 0.05f)
)

val LocalCatalogColors = compositionLocalOf { DarkCatalogColors }

/** Provides [CatalogColors] for the subtree, following the system setting unless [dark] says so. */
@Composable
fun CatalogTheme(
    dark: Boolean = isSystemInDarkTheme(),
    materialScheme: ColorScheme = MaterialTheme.colorScheme,
    content: @Composable () -> Unit
) {
    val themed = remember(dark, materialScheme) {
        CatalogColors(
            isLight = !dark,
            content = materialScheme.onSurface,
            secondaryContent = materialScheme.onSurfaceVariant,
            background = materialScheme.background,
            divider = materialScheme.outlineVariant.copy(alpha = 0.55f),
            accent = materialScheme.primary,
            track = materialScheme.surfaceVariant,
            toggleOn = materialScheme.primary,
            glassTint = if (dark) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.42f),
            materialSurface = materialScheme.surfaceContainerLow,
            knob = materialScheme.onPrimary,
            tabContainer = if (dark) materialScheme.surfaceContainerHigh.copy(alpha = 0.55f)
                else materialScheme.surface.copy(alpha = 0.72f),
            // Keep the tab pill neutral gray in both themes. The accent is reserved
            // for selected glyphs and controls; using it here turns the indicator blue.
            tabIndicator = if (dark) Color.White.copy(alpha = 0.22f)
                else Color.Black.copy(alpha = 0.22f),
            controlShadow = Color.Black.copy(alpha = 0.05f)
        )
    }
    CompositionLocalProvider(
        LocalCatalogColors provides themed,
        content = content
    )
}
