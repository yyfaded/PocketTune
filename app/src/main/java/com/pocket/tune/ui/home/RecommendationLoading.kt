package com.pocket.tune.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs

private const val metadataWidthDurationMs = 110

@Stable
internal class RecommendationReveal(private val progress: State<Float>) {
    val alpha: Float get() = progress.value
    val showingPlaceholder by derivedStateOf { alpha < 1f }
}

@Composable
internal fun rememberRecommendationReveal(waitingForItems: Boolean): RecommendationReveal {
    val progress = animateFloatAsState(
        targetValue = if (waitingForItems) 0f else 1f,
        animationSpec = tween(durationMillis = 220, delayMillis = metadataWidthDurationMs + 16),
        label = "recommendationContent"
    )
    return remember(progress) { RecommendationReveal(progress) }
}

@Composable
internal fun RecommendationText(
    text: String?,
    style: TextStyle,
    color: Color,
    reveal: RecommendationReveal,
    placeholderColor: Color,
    placeholderWidth: Float,
    placeholderHeight: Dp,
    modifier: Modifier = Modifier,
    maxLines: Int = 1
) {
    if (!reveal.showingPlaceholder) {
        Text(text.orEmpty(), modifier, color = color, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
        return
    }

    // Measuring the real Text also captures ellipsis and the current font without a second layout.
    val laidOutText = text ?: " "
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val currentLayout = layout?.takeIf { it.layoutInput.text.text == laidOutText }
    val widthPx = currentLayout?.size?.width ?: 0
    val widthFraction = when {
        text == null -> placeholderWidth
        text.isBlank() -> 0f
        widthPx == 0 -> placeholderWidth
        else -> (currentLayout!!.lineWidth(0) / widthPx).coerceIn(0f, 1f)
    }
    val animatedWidth = animateFloatAsState(
        targetValue = widthFraction,
        animationSpec = tween(metadataWidthDurationMs),
        label = "recommendationTextWidth"
    )

    Box(modifier.fillMaxWidth()) {
        Text(
            text = laidOutText,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {}
                .graphicsLayer { alpha = if (text == null) 0f else reveal.alpha },
            color = color,
            style = style,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layout = it }
        )
        Canvas(Modifier.matchParentSize()) {
            val alpha = (1f - reveal.alpha) * placeholderColor.alpha
            val lineHeight = placeholderHeight.toPx()
            val lines = if (text == null) 1 else currentLayout?.lineCount ?: 1
            for (line in 0 until lines) {
                val width = if (line == 0) size.width * animatedWidth.value
                    else currentLayout?.lineWidth(line)?.coerceAtMost(size.width) ?: 0f
                if (width <= 0f) continue
                val centerY = if (currentLayout != null && line < currentLayout.lineCount) {
                    (currentLayout.getLineTop(line) + currentLayout.getLineBottom(line)) / 2f
                } else size.height / 2f
                val x = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                drawRoundRect(
                    color = placeholderColor.copy(alpha = alpha),
                    topLeft = Offset(x, centerY - lineHeight / 2f),
                    size = Size(width, lineHeight),
                    cornerRadius = CornerRadius(lineHeight / 2f)
                )
            }
        }
    }
}

private fun TextLayoutResult.lineWidth(line: Int): Float = abs(getLineRight(line) - getLineLeft(line))
