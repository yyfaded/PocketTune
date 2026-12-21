/*
 * Derived from Kyant0's AndroidLiquidGlass (Apache-2.0):
 * https://github.com/Kyant0/AndroidLiquidGlass — Copyright 2025 Kyant
 *
 * Modified by the Liquify authors.
 */

package com.hakim.liquify.backdrops

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Density
import com.hakim.liquify.Backdrop
import com.hakim.liquify.internal.InverseLayerScope
import com.hakim.liquify.internal.recordLayer

internal val DefaultOnDraw: ContentDrawScope.() -> Unit = { drawContent() }
private val AlwaysCapture: () -> Boolean = { true }

/**
 * Creates a backdrop that captures whatever composable is marked with [Modifier.layerBackdrop].
 */
@Composable
public fun rememberLayerBackdrop(
    graphicsLayer: GraphicsLayer = rememberGraphicsLayer(),
    onDraw: ContentDrawScope.() -> Unit = DefaultOnDraw
): LayerBackdrop = remember(graphicsLayer, onDraw) { LayerBackdrop(graphicsLayer, onDraw) }

/**
 * A [Backdrop] backed by a captured [GraphicsLayer].
 */
@Stable
public class LayerBackdrop internal constructor(
    public val graphicsLayer: GraphicsLayer,
    internal val onDraw: ContentDrawScope.() -> Unit
) : Backdrop {

    override val isCoordinatesDependent: Boolean = true

    public var contentAlpha: () -> Float = { 1f }

    internal var layerCoordinates: LayoutCoordinates? by mutableStateOf(null)

    internal var contentRevision by mutableIntStateOf(0)
    internal var hasRecording by mutableStateOf(false)

    private var inverseLayerScope: InverseLayerScope? = null
    private var fadePaint: Paint? = null

    override fun snapshotStamp(): Long {
        val rev = contentRevision.toLong()
        val alphaBits = (contentAlpha().coerceIn(0f, 1f) * 2048f).toInt().toLong()
        val coords = layerCoordinates
        val pos = if (coords != null && coords.isAttached) coords.positionInWindow() else Offset.Zero
        var h = rev * 31L + alphaBits
        h = h * 31L + pos.x.toRawBits().toLong()
        h = h * 31L + pos.y.toRawBits().toLong()
        return if (h == Backdrop.UNCACHED_STAMP) h + 1L else h
    }

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        // DrawModifierNode 会订阅这次状态读取；源层每次重录后，消费它的玻璃都会重绘。
        contentRevision
        val coordinates = coordinates?.takeIf { it.isAttached } ?: return
        val layerCoordinates = layerCoordinates?.takeIf { it.isAttached } ?: return
        val alpha = contentAlpha().coerceIn(0f, 1f)
        if (alpha <= 0.001f) return
        val offset = try {
            layerCoordinates.localPositionOf(coordinates)
        } catch (_: RuntimeException) {
            coordinates.positionInWindow() - layerCoordinates.positionInWindow()
        }
        withTransform({
            if (layerBlock != null) {
                with(obtainInverseLayerScope()) { inverseTransform(density, layerBlock) }
            }
            translate(-offset.x, -offset.y)
        }) {
            graphicsLayer.alpha = 1f
            if (alpha >= 0.999f) {
                drawLayer(graphicsLayer)
            } else {
                val paint = fadePaint ?: Paint().also { fadePaint = it }
                paint.alpha = alpha
                val canvas = drawContext.canvas
                val layerW = graphicsLayer.size.width.toFloat()
                val layerH = graphicsLayer.size.height.toFloat()
                val marginX = if (layerBlock != null) size.width * 0.6f else 32f
                val marginY = if (layerBlock != null) size.height * 0.6f else 32f
                val cropLeft = (offset.x - marginX).coerceIn(0f, layerW)
                val cropTop = (offset.y - marginY).coerceIn(0f, layerH)
                val cropRight = (offset.x + size.width + marginX).coerceIn(0f, layerW)
                val cropBottom = (offset.y + size.height + marginY).coerceIn(0f, layerH)
                if (cropRight > cropLeft && cropBottom > cropTop) {
                    canvas.saveLayer(Rect(cropLeft, cropTop, cropRight, cropBottom), paint)
                    drawLayer(graphicsLayer)
                    canvas.restore()
                }
            }
        }
    }

    private fun obtainInverseLayerScope(): InverseLayerScope =
        inverseLayerScope?.apply { reset() } ?: InverseLayerScope().also { inverseLayerScope = it }
}

/**
 * Marks this composable's drawing as the content of [backdrop].
 *
 * When [reuseRecordedLayer] is `true` (safe for clipped or full-screen containers whose children do
 * not draw outside `[0..width, 0..height]`), the subtree is recorded into [backdrop]'s
 * [GraphicsLayer] once and blitted to the screen via [drawLayer], eliminating a full duplicate
 * draw traversal of the subtree on every frame.
 */
public fun Modifier.layerBackdrop(
    backdrop: LayerBackdrop,
    captureEnabled: () -> Boolean = AlwaysCapture,
    reuseRecordedLayer: Boolean = false
): Modifier = this then LayerBackdropElement(backdrop, captureEnabled, reuseRecordedLayer)

private class LayerBackdropElement(
    val backdrop: LayerBackdrop,
    val captureEnabled: () -> Boolean,
    val reuseRecordedLayer: Boolean
) : ModifierNodeElement<LayerBackdropNode>() {

    override fun create(): LayerBackdropNode =
        LayerBackdropNode(backdrop, captureEnabled, reuseRecordedLayer)

    override fun update(node: LayerBackdropNode) {
        if (node.backdrop != backdrop) {
            node.backdrop.layerCoordinates = null
            node.backdrop.markNotCaptured()
            node.backdrop = backdrop
        }
        node.captureEnabled = captureEnabled
        node.reuseRecordedLayer = reuseRecordedLayer
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "layerBackdrop"
        properties["backdrop"] = backdrop
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is LayerBackdropElement &&
            backdrop == other.backdrop &&
            captureEnabled == other.captureEnabled &&
            reuseRecordedLayer == other.reuseRecordedLayer)

    override fun hashCode(): Int {
        var result = backdrop.hashCode()
        result = 31 * result + captureEnabled.hashCode()
        result = 31 * result + reuseRecordedLayer.hashCode()
        return result
    }
}

private class LayerBackdropNode(
    var backdrop: LayerBackdrop,
    var captureEnabled: () -> Boolean,
    var reuseRecordedLayer: Boolean
) : DrawModifierNode, GlobalPositionAwareModifierNode, Modifier.Node() {

    private fun recordRevision() {
        Snapshot.withoutReadObservation {
            backdrop.hasRecording = true
            backdrop.contentRevision += 1
        }
    }

    override fun ContentDrawScope.draw() {
        val capture = captureEnabled()
        if (capture && reuseRecordedLayer && backdrop.onDraw === DefaultOnDraw &&
            size.width > 0f && size.height > 0f
        ) {
            recordLayer(backdrop.graphicsLayer, requireDensity()) { this@draw.drawContent() }
            backdrop.graphicsLayer.alpha = 1f
            drawLayer(backdrop.graphicsLayer)
            recordRevision()
            return
        }
        drawContent()
        if (capture) {
            recordLayer(backdrop.graphicsLayer, requireDensity()) { backdrop.onDraw(this@draw) }
            recordRevision()
        } else {
            // The consumer's cached display list holds a reference to this layer.
            // Empty it immediately and advance the stamp on the enabled→hidden edge.
            Snapshot.withoutReadObservation {
                if (backdrop.hasRecording) {
                    recordLayer(backdrop.graphicsLayer, requireDensity()) { }
                    backdrop.markNotCaptured()
                }
            }
        }
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (coordinates.isAttached) {
            backdrop.layerCoordinates = coordinates
        }
    }

    override fun onDetach() {
        backdrop.layerCoordinates = null
        backdrop.markNotCaptured()
    }
}

private fun LayerBackdrop.markNotCaptured() {
    if (hasRecording) {
        hasRecording = false
        contentRevision += 1
    }
}
