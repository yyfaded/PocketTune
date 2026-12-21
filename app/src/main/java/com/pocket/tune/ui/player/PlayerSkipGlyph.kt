package com.pocket.tune.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

@Composable
internal fun PlayerSkipButton(
    previous: Boolean,
    tint: Color,
    iconSize: Dp,
    glyphHeight: Dp,
    modifier: Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier.clickable(
            interactionSource = null,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick
        ),
        contentAlignment = Alignment.Center
    ) {
        PlayerSkipGlyph(previous, tint, glyphHeight, Modifier.size(iconSize))
    }
}

@Composable
internal fun PlayerSkipGlyph(previous: Boolean, tint: Color, glyphHeight: Dp, modifier: Modifier) {
    val label = if (previous) "上一首" else "下一首"
    Canvas(modifier.semantics { contentDescription = label }) {
        drawMatchedSkipGlyph(previous, glyphHeight, tint)
    }
}
