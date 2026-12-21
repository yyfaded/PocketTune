package com.pocket.tune.ui.components

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Softens and fades content as it leaves the left and right sides of a horizontal viewport.
 * A blurred copy is mixed in only at the edges; the center remains crisp.
 */
@Composable
fun Modifier.softHorizontalEdges(
    edgeWidth: Dp = 16.dp,
    blurRadius: Dp = 4.dp,
    fadeLeft: Boolean = true
): Modifier {
    val contentLayer = rememberGraphicsLayer()
    val blurredLayer = rememberGraphicsLayer()
    return drawWithCache {
        val edgeFraction = (edgeWidth.toPx() / size.width.coerceAtLeast(1f)).coerceIn(0.001f, 0.5f)
        val useBlur = Build.VERSION.SDK_INT >= 31 && blurRadius.value > 0f
        blurredLayer.renderEffect = if (useBlur) {
            BlurEffect(blurRadius.toPx(), blurRadius.toPx(), TileMode.Decal)
        } else null

        fun smooth(value: Float): Float = value.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

        fun mask(blurred: Boolean): Brush {
            val stops = ArrayList<Pair<Float, Color>>(34)
            fun opacity(t: Float, enabled: Boolean): Float {
                if (!enabled) return if (blurred) 0f else 1f
                val fade = smooth(t / 0.6f)
                val clear = if (useBlur) smooth(t) else 1f
                return fade * if (blurred) 1f - clear else clear
            }
            for (i in 0..16) {
                val t = i / 16f
                stops += edgeFraction * t to Color.Black.copy(alpha = opacity(t, fadeLeft))
            }
            for (i in 0..16) {
                val t = i / 16f
                stops += (1f - edgeFraction + edgeFraction * t) to Color.Black.copy(alpha = opacity(1f - t, true))
            }
            return Brush.horizontalGradient(*stops.toTypedArray())
        }

        val sharpMask = mask(blurred = false)
        val softMask = mask(blurred = true)
        val bounds = Rect(Offset.Zero, size)
        val isolationPaint = Paint()
        onDrawWithContent {
            contentLayer.record { this@onDrawWithContent.drawContent() }
            if (useBlur) blurredLayer.record { drawLayer(contentLayer) }
            clipRect {
                val canvas = drawContext.canvas
                if (useBlur) {
                    canvas.saveLayer(bounds, isolationPaint)
                    drawLayer(blurredLayer)
                    drawRect(softMask, blendMode = BlendMode.DstIn)
                    canvas.restore()
                }
                // Keep the mask isolated so it affects only the text viewport, not the glass.
                canvas.saveLayer(bounds, isolationPaint)
                drawLayer(contentLayer)
                drawRect(sharpMask, blendMode = BlendMode.DstIn)
                canvas.restore()
            }
        }
    }
}
