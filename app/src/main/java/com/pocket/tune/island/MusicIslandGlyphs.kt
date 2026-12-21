package com.pocket.tune.island

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.pocket.tune.ui.player.drawTrackSkipTriangle
import kotlin.math.sqrt

internal val IslandLikedHeartColor = Color(0xFFFF3B30)

@Composable
internal fun IslandFilledHeartGlyph(modifier: Modifier, tint: Color = IslandLikedHeartColor) {
    Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = modifier, tint = tint)
}

@Composable
internal fun IslandPlusGlyph(color: Color, modifier: Modifier) {
    Box(modifier.semantics { contentDescription = "加入歌单" }.drawWithCache {
        val w = size.width
        val h = size.height
        val stroke = .112f * w
        val arm = .285f * w
        onDrawBehind {
            drawLine(color, Offset(w / 2f, h / 2f - arm), Offset(w / 2f, h / 2f + arm),
                strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(color, Offset(w / 2f - arm, h / 2f), Offset(w / 2f + arm, h / 2f),
                strokeWidth = stroke, cap = StrokeCap.Round)
        }
    })
}

@Composable
internal fun IslandSkipGlyph(next: Boolean, playIconSize: Dp, modifier: Modifier) {
    Box(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val tip = w * if (next) .70f else .30f
        val halfSide = .35f * h
        val triangleDepth = sqrt(3f) * halfSide
        val base = if (next) tip - triangleDepth else tip + triangleDepth
        val centerY = h / 2f
        val bar = Offset(w * if (next) .73f else .13f, .15f * h)
        onDrawBehind {
            drawTrackSkipTriangle(base, tip, centerY, halfSide, playIconSize, Color.White)
            drawRoundRect(Color.White, topLeft = bar, size = Size(.14f * w, .70f * h),
                cornerRadius = CornerRadius(.07f * w))
        }
    })
}
