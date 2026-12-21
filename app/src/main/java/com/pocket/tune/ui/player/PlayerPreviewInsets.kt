package com.pocket.tune.ui.player

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import kotlin.math.roundToInt

/** null for the real page; preview surfaces use the same proportions at thumbnail resolution. */
internal val LocalStylePreviewScale = staticCompositionLocalOf<Float?> { null }
internal val LocalPlayerCanvasRotated = staticCompositionLocalOf { false }

@Composable
internal fun previewScaledInsets(insets: WindowInsets): WindowInsets {
    val rotated = LocalPlayerCanvasRotated.current
    val previewScale = LocalStylePreviewScale.current
    if (previewScale == null && !rotated) return insets
    val scale = previewScale ?: 1f
    // System bars are transient in the landscape canvas. Reserve the physical cutout only,
    // so showing bars during the home fade cannot resize or shift the outgoing player.
    val source = if (rotated) WindowInsets.displayCutout else insets
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    return WindowInsets(
        left = ((if (rotated) source.getTop(density) else source.getLeft(density, direction)) * scale).roundToInt(),
        top = ((if (rotated) source.getRight(density, direction) else source.getTop(density)) * scale).roundToInt(),
        right = ((if (rotated) source.getBottom(density) else source.getRight(density, direction)) * scale).roundToInt(),
        bottom = ((if (rotated) source.getLeft(density, direction) else source.getBottom(density)) * scale).roundToInt()
    )
}
