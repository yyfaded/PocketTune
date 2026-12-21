package com.pocket.tune.island

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal fun musicIslandLandscapeLayout(settings: MusicIslandSettings, physicalLandscape: Boolean): Boolean =
    physicalLandscape && !settings[IslandToggle.LOCK_LANDSCAPE_ROTATION]

// The status-bar-anchored preset uses a fixed offset baseline, not the safe inset.
internal fun musicIslandTopAnchor(settings: MusicIslandSettings, landscape: Boolean): Float =
    if (!settings[IslandToggle.STATUS_BAR_ANCHOR]) 0f else if (landscape) 16f else 24f

private const val EXPANDED_PLAYER_CONTENT_SHIFT_DP = 14f

internal fun expandedIslandContentShift(progress: Float): Float =
    EXPANDED_PLAYER_CONTENT_SHIFT_DP * progress.coerceIn(0f, 1f)

internal fun expandedIslandContentMeasureHeight(
    viewportHeight: Int,
    restingHeight: Int,
    referenceHeight: Int,
    shift: Int
): Int {
    // Stock layouts already have room below the controls for 14 dp. Only a
    // smaller custom frame spends part of that shift from its internal height.
    val tightSpace = (referenceHeight - restingHeight).coerceAtLeast(0)
    return (viewportHeight - min(shift, tightSpace)).coerceAtLeast(0)
}

internal fun expandedIslandContentTop(layoutHeight: Int, contentHeight: Int, shift: Int): Int =
    ((layoutHeight - contentHeight) / 2f).roundToInt() + shift

internal fun expandedIslandTransportOffsetPx(style: IslandPlayerStyle, density: Float): Int {
    val original = if (style == IslandPlayerStyle.NOTIFICATION_CENTER) -1.5f else -6f
    // Preserve the prior 5 dp exactly, then round the style 1-only refinement separately.
    val previousRaise = (5f * density).roundToInt()
    val extraRaise = if (style == IslandPlayerStyle.STANDARD) (1.5f * density).roundToInt() else 0
    return (original * density).roundToInt() - previousRaise - extraRaise
}

internal data class IslandBounds(val x: Float, val y: Float, val width: Float, val height: Float) {
    val centerX get() = x + width / 2f
    val right get() = x + width
    val bottom get() = y + height

    fun overlaps(other: IslandBounds): Boolean =
        x < other.right && right > other.x && y < other.bottom && bottom > other.y

    fun pixelAligned(density: Float): IslandBounds {
        val left = floor(x * density)
        val top = floor(y * density)
        return IslandBounds(left / density, top / density,
            (ceil(right * density) - left) / density, (ceil(bottom * density) - top) / density)
    }

    fun unionWith(other: IslandBounds): IslandBounds {
        val left = min(x, other.x)
        val top = min(y, other.y)
        val rightEdge = max(right, other.right)
        val bottomEdge = max(bottom, other.bottom)
        return IslandBounds(left, top, (rightEdge - left).coerceAtLeast(1f), (bottomEdge - top).coerceAtLeast(1f))
    }

    fun clampWithin(container: IslandBounds): IslandBounds {
        val left = x.coerceIn(container.x, container.right - 1f)
        val top = y.coerceIn(container.y, container.bottom - 1f)
        val rightEdge = right.coerceIn(left + 1f, container.right)
        val bottomEdge = bottom.coerceIn(top + 1f, container.bottom)
        return IslandBounds(left, top, (rightEdge - left).coerceAtLeast(1f), (bottomEdge - top).coerceAtLeast(1f))
    }
}

internal data class IslandHitArea(val bounds: IslandBounds, val upperRadius: Float, val lowerRadius: Float) {
    fun contains(x: Float, y: Float): Boolean {
        if (x < bounds.x || x >= bounds.right || y < bounds.y || y >= bounds.bottom) return false
        val fromSide = min(x - bounds.x, bounds.right - x)
        val fromTop = y - bounds.y
        val fromBottom = bounds.bottom - y
        val radius = if (fromTop < upperRadius) upperRadius else lowerRadius
        val fromEdge = if (fromTop < upperRadius) fromTop else fromBottom
        if (fromSide >= radius || fromEdge >= radius) return true
        val dx = radius - fromSide
        val dy = radius - fromEdge
        return dx * dx + dy * dy <= radius * radius
    }
}

internal data class IslandGeometry(
    val compact: IslandBounds,
    val expanded: IslandBounds,
    val cutoutContentInset: Float,
    val compactGap: Float,
    val cutout: IslandBounds?,
    val animationWindow: IslandBounds,
    val display: IslandBounds = animationWindow
) {
    fun compactCorner(settings: MusicIslandSettings): Float =
        settings[IslandNumber.COMPACT_RADIUS].coerceAtMost(compact.height / 2f)

    fun window(expanded: Boolean, transitioning: Boolean): IslandBounds = when {
        transitioning -> animationWindow
        expanded -> this.expanded
        else -> compact
    }

    fun animatedBounds(
        progress: Float,
        squash: Float,
        window: IslandBounds,
        positionProgress: Float = progress.coerceIn(0f, 1f),
        heightProgress: Float = progress
    ): IslandBounds {
        val center = interpolateIsland(compact.centerX, expanded.centerX, positionProgress)
            .coerceIn(window.x + .5f, window.right - .5f)
        val y = interpolateIsland(compact.y, expanded.y, positionProgress)
            .coerceIn(window.y, window.bottom - 1f)
        // Limit stretch evenly around the anchor, including when a camera sits near an edge.
        val availableWidth = (2f * min(center - window.x, window.right - center)).coerceAtLeast(1f)
        val rawWidth = interpolateIsland(compact.width, expanded.width, progress) * squash
        val fittedWidth = rawWidth.coerceIn(1f, availableWidth)
        val height = (interpolateIsland(compact.height, expanded.height, heightProgress) / squash)
            .coerceIn(1f, (window.bottom - y).coerceAtLeast(1f))
        return IslandBounds(center - fittedWidth / 2f, y, fittedWidth, height)
    }

    companion object {
        fun resolve(
            settings: MusicIslandSettings,
            screenWidth: Float,
            screenHeight: Float,
            landscape: Boolean,
            cutoutCenter: Float? = null,
            cutoutBottom: Float = 0f,
            cutoutWidth: Float = 0f,
            cutoutTop: Float = 0f,
            idle: Boolean = false
        ): IslandGeometry {
            val widthLimit = max(1f, screenWidth - 12f)
            val screenCenter = screenWidth / 2f
            val camera = when {
                landscape -> null
                cutoutCenter != null -> IslandBounds(cutoutCenter - cutoutWidth / 2f, cutoutTop,
                    cutoutWidth, max(0f, cutoutBottom - cutoutTop))
                else -> null
            }
            val anchor = if (settings[IslandToggle.SNAP_TO_CUTOUT] && camera != null) {
                camera.x + camera.width / 2f
            } else screenCenter
            val centered = landscape && settings[IslandToggle.CENTER_LANDSCAPE]
            val offset = if (centered) 0f else settings[IslandNumber.OFFSET_X]
            val compactW = if (idle) settings[IslandNumber.WIDTH] else
                (settings[IslandNumber.COMPACT_WIDTH].takeIf { it > 0f } ?: settings[IslandNumber.WIDTH])
            val compactH = if (idle) settings[IslandNumber.HEIGHT] else
                (settings[IslandNumber.COMPACT_HEIGHT].takeIf { it > 0f } ?: settings[IslandNumber.HEIGHT])
            val expandedWidthLimit = ((if (landscape) screenHeight else screenWidth) - 24f).coerceIn(100f, 600f)
            val requestedW = settings[IslandNumber.EXPANDED_WIDTH]
            val expandedW = if (requestedW == 0f || requestedW == 340f || requestedW == 400f) expandedWidthLimit
                else min(requestedW, expandedWidthLimit)
            val expandedH = settings[IslandNumber.EXPANDED_HEIGHT]
            val topAnchor = musicIslandTopAnchor(settings, landscape)
            val offsetY = settings[IslandNumber.OFFSET_Y]
            val compactY = (topAnchor + offsetY).coerceAtLeast(0f)
            val layoutOffsetY = settings.cameraFitReferenceOffsetY ?: offsetY
            val layoutCompactY = (topAnchor + layoutOffsetY).coerceAtLeast(0f)
            val compactPad = 0f
            fun fit(w: Float, h: Float, center: Float, top: Float): IslandBounds {
                val actualW = w.coerceIn(1f, widthLimit)
                val actualH = min(h, screenHeight.coerceAtLeast(1f))
                val x = (center - actualW / 2f).coerceIn(0f, max(0f, screenWidth - actualW))
                val y = top.coerceIn(0f, max(0f, screenHeight - actualH))
                return IslandBounds(x, y, actualW, actualH)
            }
            val compactCenter = anchor + offset
            val expandedCenter = compactCenter + if (centered) 0f else settings[IslandNumber.CENTER_SHIFT]
            val expandedY = compactY + settings[IslandNumber.EXPANDED_OFFSET_Y]
            // Ported from Liquid Island l.e0.Q: widen compact capsule when overlapping front camera
            // so left album artwork and right spectrum never get occluded by the lens.
            val suitableCompactWidth = if (settings[IslandToggle.SNAP_TO_CUTOUT] &&
                camera != null &&
                layoutCompactY < camera.bottom + 4f && layoutCompactY + compactH > camera.y - 4f
            ) {
                val baseW = max(compactW, camera.width + 67f)
                val half = baseW / 2f
                val leftEdge = compactCenter - half
                val rightEdge = compactCenter + half
                if (camera.right + 4f > leftEdge && camera.x - 4f < rightEdge) {
                    val artLead = (compactH * 0.68f).coerceIn(16f, 36f) + 10f
                    val spectrumTrail = 33f
                    var widened = baseW
                    if (leftEdge + artLead > camera.x - 4f && leftEdge < camera.right + 4f) {
                        widened = max(widened, ((compactCenter - camera.x) + 4f + artLead) * 2f)
                    }
                    if (rightEdge - spectrumTrail < camera.right + 4f && rightEdge > camera.x - 4f) {
                        widened = max(widened, ((camera.right + 4f + spectrumTrail) - compactCenter) * 2f)
                    }
                    widened.coerceAtMost(widthLimit)
                } else baseW
            } else compactW
            val compact = fit(suitableCompactWidth, compactH + compactPad, compactCenter, compactY)
            val expanded = fit(expandedW, expandedH, expandedCenter, expandedY)
            // Keep the compact camera clearance stable during position-only calibration.
            val layoutCompact = if (layoutCompactY == compactY) compact
                else fit(suitableCompactWidth, compactH + compactPad, compactCenter, layoutCompactY)
            val gap = if (camera != null && camera.overlaps(layoutCompact)) {
                (camera.width + 4f).coerceIn(0f, (compact.width - 58f).coerceAtLeast(0f))
            } else 0f
            val stretch = max(
                abs(settings[IslandNumber.SQUASH_EXPAND] - 1f),
                abs(settings[IslandNumber.SQUASH_COLLAPSE] - 1f)
            )
            // Reserve room for the spring and squash before the first frame. Resizing
            // to the two resting frames alone clips the overshoot and stalls the motion.
            val marginX = max(compact.width, expanded.width) * (stretch + 0.15f) / 2f
            val marginBottom = max(compact.height, expanded.height) * (stretch / (1f - stretch) + 0.18f)
            val left = (min(compact.x, expanded.x) - marginX).coerceAtLeast(0f)
            val top = (min(compact.y, expanded.y) - 8f).coerceAtLeast(0f)
            val right = (max(compact.right, expanded.right) + marginX).coerceAtMost(screenWidth)
            val bottom = (max(compact.bottom, expanded.bottom) + marginBottom).coerceAtMost(screenHeight)
            return IslandGeometry(
                compact = compact,
                expanded = expanded,
                cutoutContentInset = compactPad,
                compactGap = gap,
                cutout = camera,
                animationWindow = IslandBounds(left, top, (right - left).coerceAtLeast(1f), (bottom - top).coerceAtLeast(1f)),
                display = IslandBounds(0f, 0f, screenWidth, screenHeight)
            )
        }
    }
}
