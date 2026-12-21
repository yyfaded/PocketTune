/*
 * Derived from Kyant0's AndroidLiquidGlass (Apache-2.0):
 * https://github.com/Kyant0/AndroidLiquidGlass — Copyright 2025 Kyant
 *
 * Modified by the Liquify authors.
 */

package com.hakim.liquify

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireLayoutDirection
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import com.hakim.liquify.material.LocalGlassMaterial
import com.hakim.liquify.backdrops.LayerBackdrop
import com.hakim.liquify.group.GlassMember
import com.hakim.liquify.group.LiquidGlassGroupState
import com.hakim.liquify.group.LocalLiquidGlassGroup
import com.hakim.liquify.interaction.InteractiveHighlight
import com.hakim.liquify.internal.GlassNodeState
import com.hakim.liquify.internal.InverseLayerScope
import com.hakim.liquify.internal.ShapeProvider
import com.hakim.liquify.internal.recordLayer
import com.hakim.liquify.internal.resolveCornerRadii

/**
 * The node behind [liquify]: it records the backdrop into an offscreen layer, applies the effect
 * chain to it and draws it beneath the element's own content.
 *
 * It is also what decides — during layout, before anything is drawn — whether the element renders
 * itself or hands its geometry to an enclosing
 * [LiquidGlassGroup][com.hakim.liquify.group.LiquidGlassGroup].
 */
internal class LiquifyElement(
    val backdrop: Backdrop,
    val shapeProvider: ShapeProvider,
    val effects: BackdropEffectScope.() -> Unit,
    val nodeState: GlassNodeState,
    val layerBlock: (GraphicsLayerScope.() -> Unit)?,
    val exportedBackdrop: LayerBackdrop?,
    val onDrawBehind: (DrawScope.() -> Unit)?,
    val onDrawBackdrop: DrawScope.(drawBackdrop: DrawScope.() -> Unit) -> Unit,
    val onDrawSurface: (DrawScope.() -> Unit)?,
    val onDrawFront: (DrawScope.() -> Unit)?,
    val interaction: InteractiveHighlight?
) : ModifierNodeElement<LiquifyNode>() {

    override fun create(): LiquifyNode = LiquifyNode(
        backdrop = backdrop,
        shapeProvider = shapeProvider,
        effects = effects,
        nodeState = nodeState,
        layerBlock = layerBlock,
        exportedBackdrop = exportedBackdrop,
        onDrawBehind = onDrawBehind,
        onDrawBackdrop = onDrawBackdrop,
        onDrawSurface = onDrawSurface,
        onDrawFront = onDrawFront,
        interaction = interaction
    )

    override fun update(node: LiquifyNode) {
        node.backdrop = backdrop
        node.shapeProvider = shapeProvider
        node.effects = effects
        if (node.nodeState !== nodeState) {
            nodeState.isMerged = node.nodeState.isMerged
            node.nodeState = nodeState
        }
        node.layerBlock = layerBlock
        if (node.exportedBackdrop != exportedBackdrop) {
            node.exportedBackdrop?.layerCoordinates = null
            node.exportedBackdrop = exportedBackdrop
        }
        node.onDrawBehind = onDrawBehind
        node.onDrawBackdrop = onDrawBackdrop
        node.onDrawSurface = onDrawSurface
        node.onDrawFront = onDrawFront
        node.interaction = interaction
        node.invalidateDrawCache()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "liquify"
        properties["backdrop"] = backdrop
        properties["shapeProvider"] = shapeProvider
        properties["effects"] = effects
        properties["layerBlock"] = layerBlock
        properties["exportedBackdrop"] = exportedBackdrop
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LiquifyElement) return false
        return backdrop == other.backdrop &&
            shapeProvider == other.shapeProvider &&
            effects == other.effects &&
            nodeState === other.nodeState &&
            layerBlock == other.layerBlock &&
            exportedBackdrop == other.exportedBackdrop &&
            onDrawBehind == other.onDrawBehind &&
            onDrawBackdrop == other.onDrawBackdrop &&
            onDrawSurface == other.onDrawSurface &&
            onDrawFront == other.onDrawFront &&
            interaction === other.interaction
    }

    override fun hashCode(): Int {
        var result = backdrop.hashCode()
        result = 31 * result + shapeProvider.hashCode()
        result = 31 * result + effects.hashCode()
        result = 31 * result + nodeState.hashCode()
        result = 31 * result + (layerBlock?.hashCode() ?: 0)
        result = 31 * result + (exportedBackdrop?.hashCode() ?: 0)
        result = 31 * result + (onDrawBehind?.hashCode() ?: 0)
        result = 31 * result + onDrawBackdrop.hashCode()
        result = 31 * result + (onDrawSurface?.hashCode() ?: 0)
        result = 31 * result + (onDrawFront?.hashCode() ?: 0)
        result = 31 * result + (interaction?.hashCode() ?: 0)
        return result
    }
}

internal class LiquifyNode(
    var backdrop: Backdrop,
    var shapeProvider: ShapeProvider,
    var effects: BackdropEffectScope.() -> Unit,
    var nodeState: GlassNodeState,
    var layerBlock: (GraphicsLayerScope.() -> Unit)?,
    var exportedBackdrop: LayerBackdrop?,
    var onDrawBehind: (DrawScope.() -> Unit)?,
    var onDrawBackdrop: DrawScope.(drawBackdrop: DrawScope.() -> Unit) -> Unit,
    var onDrawSurface: (DrawScope.() -> Unit)?,
    var onDrawFront: (DrawScope.() -> Unit)?,
    var interaction: InteractiveHighlight?
) : LayoutModifierNode,
    DrawModifierNode,
    GlobalPositionAwareModifierNode,
    ObserverModifierNode,
    CompositionLocalConsumerModifierNode,
    Modifier.Node() {

    private val effectScope = object : ElementEffectScope() {
        override val shape: Shape get() = shapeProvider.innerShape
    }

    private var graphicsLayer: GraphicsLayer? = null

    private val layoutLayerBlock: GraphicsLayerScope.() -> Unit = {
        clip = true
        shape = shapeProvider.shape
        compositingStrategy = CompositingStrategy.Offscreen
    }

    // neverEqualPolicy: the coordinates object is mutated in place by the layout system, so
    // structural equality would hide real movement.
    private var layoutCoordinates: LayoutCoordinates? by mutableStateOf(null, neverEqualPolicy())

    private var padding by mutableFloatStateOf(0f)

    // 用户 2026-10-29：按压/拖动形变期间**绝不**在这里读触摸状态来强制逐帧重绘。
    // 形变的位移/缩放走外层 graphicsLayer（Liquify.kt 的 effectiveLayerBlock），只改层变换、
    // 复用已录制的 display list，成本为零；而本节点一旦逐帧重绘，下面带模糊+折射
    // RenderEffect 链的背景层就要每帧重录（record）一次，GPU 端效果链跟着每帧重建 ——
    // 实测（首页左上角毛玻璃卡）这就是「按上去玻璃变透明、白黑闪烁」的来源。
    // 正确行为是 2026-10-16 快照的语义：形变期间背景保持按压前那一次录制，
    // 折射内容随玻璃整体刚性变形，松手后由下一次正常重绘（源层重录/布局变化）自然对齐。
    private val member = GlassMember()
    private var joinedGroup: LiquidGlassGroupState? = null
    private var transformProbe: InverseLayerScope? = null

    private var effectsGeneration = 0
    private var hasRecordedBackdrop = false
    private var recW = -1
    private var recH = -1
    private var recPad = Float.NaN
    private var recWinX = Float.NaN
    private var recWinY = Float.NaN
    private var recBackdropStamp = Backdrop.UNCACHED_STAMP
    private var recEffectsGen = -1
    private var recRotZ = Float.NaN
    private var recScaleX = Float.NaN
    private var recScaleY = Float.NaN

    private val recordBackdropBlock: DrawScope.() -> Unit = {
        val canvas = drawContext.canvas
        val padding = padding

        if (padding != 0f) canvas.translate(padding, padding)
        onDrawBackdrop {
            with(backdrop) {
                drawBackdrop(
                    density = effectScope,
                    coordinates = layoutCoordinates,
                    layerBlock = layerBlock
                )
            }
        }
        if (padding != 0f) canvas.translate(-padding, -padding)
    }

    private val drawBackdropLayer: DrawScope.() -> Unit = {
        val layer = graphicsLayer
        if (layer != null) {
            val padding = padding
            val layerW = size.width.toInt() + padding.toInt() * 2
            val layerH = size.height.toInt() + padding.toInt() * 2
            val stamp = backdrop.snapshotStamp()
            val coords = layoutCoordinates
            val winPos = if (backdrop.isCoordinatesDependent) {
                if (coords != null && coords.isAttached) coords.positionInWindow() else Offset(Float.NaN, Float.NaN)
            } else Offset.Zero
            var rotZ = 0f
            var sX = 1f
            var sY = 1f
            val lb = layerBlock
            if (lb != null) {
                val probe = transformProbe?.apply { reset() } ?: InverseLayerScope().also { transformProbe = it }
                probe.size = size
                probe.density = effectScope.density
                probe.fontScale = effectScope.fontScale
                probe.lb()
                rotZ = probe.rotationZ
                sX = probe.scaleX
                sY = probe.scaleY
            }
            val canReuse = onDrawBackdrop === DefaultOnDrawBackdrop &&
                stamp != Backdrop.UNCACHED_STAMP &&
                !winPos.x.isNaN() &&
                hasRecordedBackdrop &&
                recW == layerW &&
                recH == layerH &&
                recPad == padding &&
                recWinX == winPos.x &&
                recWinY == winPos.y &&
                recBackdropStamp == stamp &&
                recEffectsGen == effectsGeneration &&
                recRotZ == rotZ &&
                recScaleX == sX &&
                recScaleY == sY
            if (!canReuse) {
                recordLayer(
                    layer = layer,
                    density = effectScope,
                    size = IntSize(layerW, layerH),
                    block = recordBackdropBlock
                )
                hasRecordedBackdrop = true
                recW = layerW
                recH = layerH
                recPad = padding
                recWinX = winPos.x
                recWinY = winPos.y
                recBackdropStamp = stamp
                recEffectsGen = effectsGeneration
                recRotZ = rotZ
                recScaleX = sX
                recScaleY = sY
            }
            layer.topLeft =
                if (padding != 0f) IntOffset(-padding.toInt(), -padding.toInt()) else IntOffset.Zero
            drawLayer(layer)
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(IntOffset.Zero, layerBlock = layoutLayerBlock)
        }
    }

    override fun ContentDrawScope.draw() {
        if (effectScope.update(this)) {
            updateEffects()
        }

        onDrawBehind?.invoke(this)
        // A merged element's glass belongs to the group; drawing it here as well would double the
        // backdrop wherever two members overlap.
        if (!nodeState.isMerged) {
            drawBackdropLayer()
            if (!isRenderEffectSupported()) {
                // RenderEffect is unavailable before Android 12. Preserve the selected
                // solid card color; approximate frosted glass with a stronger surface tint.
                val material = currentValueOf(LocalGlassMaterial)
                val tint = material.tint
                val fallbackColor = when {
                    tint.isSpecified && tint.alpha >= 0.98f -> tint
                    material.blurRadius.value > 0f -> if (tint.isSpecified && tint.alpha > 0f) tint.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.72f)
                    effectScope.mergeTintColor.isSpecified && effectScope.mergeTintColor.alpha > 0f -> effectScope.mergeTintColor
                    else -> Color.White.copy(alpha = 0.42f)
                }
                drawRect(fallbackColor)
            }
        }
        onDrawSurface?.invoke(this)
        drawContent()
        onDrawFront?.invoke(this)

        exportedBackdrop?.graphicsLayer?.let { layer ->
            recordLayer(layer, effectScope) {
                onDrawBehind?.invoke(this)
                if (!nodeState.isMerged) drawBackdropLayer()
                onDrawSurface?.invoke(this)
                onDrawFront?.invoke(this)
            }
        }
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (!coordinates.isAttached) return

        if (backdrop.isCoordinatesDependent) {
            layoutCoordinates = coordinates
        } else if (layoutCoordinates != null) {
            layoutCoordinates = null
        }
        exportedBackdrop?.layerCoordinates = coordinates

        updateGroupMembership(coordinates)
    }

    /**
     * Decides here — during layout, before anything is drawn — whether this element renders itself
     * or hands its geometry to the enclosing group. The rim and shadow nodes draw *before* this
     * node does, so the decision has to be made outside the draw pass to avoid a frame of lag.
     */
    private fun updateGroupMembership(coordinates: LayoutCoordinates) {
        val group =
            if (isRuntimeShaderSupported()) currentValueOf(LocalLiquidGlassGroup) else null
        val groupCoordinates = group?.coordinates
        val size = coordinates.size.toSize()

        if (group == null || groupCoordinates == null || size.width <= 0f || size.height <= 0f) {
            return leaveGroup()
        }

        val density = requireDensity()
        if (effectScope.update(density.density, density.fontScale, size, requireLayoutDirection())) {
            updateEffects()
        }

        val mergeRadius = effectScope.mergeRadius
        if (mergeRadius <= 0f) return leaveGroup()

        val topLeft = try {
            groupCoordinates.localPositionOf(coordinates)
        } catch (_: RuntimeException) {
            coordinates.positionInWindow() - groupCoordinates.positionInWindow()
        }

        member.mergeRadius = mergeRadius
        member.tint = effectScope.mergeTintColor
        member.effects = effects
        // The group draws the illumination for the whole merged body, so it needs to know which
        // member is being touched and where.
        member.interaction = interaction
        val moved = member.setGeometry(
            left = topLeft.x,
            top = topLeft.y,
            width = size.width,
            height = size.height,
            radii = shapeProvider.innerShape.resolveCornerRadii(size, requireLayoutDirection(), density)
        )

        if (joinedGroup !== group) {
            joinedGroup?.detach(member)
            group.attach(member)
            joinedGroup = group
        } else if (moved) {
            group.invalidate()
        }
        nodeState.isMerged = true
    }

    private fun leaveGroup() {
        joinedGroup?.let { group ->
            group.detach(member)
            joinedGroup = null
        }
        nodeState.isMerged = false
    }

    override fun onObservedReadsChanged() {
        invalidateDrawCache()
    }

    fun invalidateDrawCache() {
        observeEffects()
    }

    private fun observeEffects() {
        observeReads { updateEffects() }
    }

    private fun updateEffects() {
        effectsGeneration++
        if (!isRenderEffectSupported()) return

        effectScope.apply(effects)
        graphicsLayer?.renderEffect = effectScope.renderEffect
        padding = effectScope.padding
        syncMergeTint()
    }

    /**
     * Pushes a changed merge tint to the group.
     *
     * Colour is not geometry: recolouring a member moves nothing, so no layout pass runs and
     * [updateGroupMembership] never fires. This is the one place where a new tint is known — the
     * effect block has just been re-evaluated — so the group is told from here instead.
     */
    private fun syncMergeTint() {
        val group = joinedGroup ?: return
        val tint = effectScope.mergeTintColor
        if (member.tint != tint) {
            member.tint = tint
            group.invalidate()
        }
    }

    override fun onAttach() {
        graphicsLayer = requireGraphicsContext().createGraphicsLayer()
        observeEffects()
    }

    override fun onDetach() {
        graphicsLayer?.let { layer ->
            requireGraphicsContext().releaseGraphicsLayer(layer)
            graphicsLayer = null
        }
        hasRecordedBackdrop = false
        leaveGroup()
        effectScope.reset()
        layoutCoordinates = null
        exportedBackdrop?.layerCoordinates = null
    }
}
