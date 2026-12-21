package com.pocket.tune.ui.player.flow

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints

/** Keep the same blur radius in screen space while reducing the sampled surface area. */
internal fun Modifier.flowBlurResolution(enabled: Boolean): Modifier = if (!enabled) this else layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    if (!constraints.hasBoundedWidth || !constraints.hasBoundedHeight || width == 0 || height == 0) {
        val child = measurable.measure(constraints)
        layout(child.width, child.height) { child.place(0, 0) }
    } else {
        val w = ((width + 1) / 2).coerceAtLeast(1)
        val h = ((height + 1) / 2).coerceAtLeast(1)
        val child = measurable.measure(Constraints.fixed(w, h))
        layout(width, height) {
            child.placeWithLayer(0, 0) {
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = width.toFloat() / w
                scaleY = height.toFloat() / h
            }
        }
    }
}
