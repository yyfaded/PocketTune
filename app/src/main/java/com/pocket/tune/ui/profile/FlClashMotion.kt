package com.pocket.tune.ui.profile

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Direct port of FlClash v0.9.2's Popup Motion (lib/ui/popup.dart, lib/ui/motion.dart, .agents/architecture.md).
 *
 * FlClash v0.9.2 menu physics:
 * - Open spring: mass = 1, stiffness = 400, damping ratio = 0.754 over 450ms.
 * - Corners spring: mass = 1, stiffness = 324, damping ratio = 0.75, delayed by 70ms.
 * - Platter starts as a capsule/circle from 0.41 of the anchor's shortest side,
 *   eases height from width to target height, and dips towards the card dynamically.
 * - Dynamic dip and lift adapt to the exact distance and size of each menu.
 * - Content blurs from 4dp + 1.9dp bump down to 0, scaling with the platter.
 * - Return droplet spring: mass = 1, stiffness = 165, damping ratio = 0.8,
 *   with dip and upward surge lift liquid dynamics, content fading out at the start.
 */
internal object FlClashPopupMotion {
    const val OPEN_DURATION_MS = 450
    const val DISMISS_DURATION_MS = 500
    const val SHRINK_DURATION_MS = 200

    const val PLATTER_IN_CONTROL = 0.41f
    const val CORNERS_DELAY_SEC = 0.07f
    const val CORNERS_REACH_PER_WIDTH = 0.48f
    const val CARD_RADIUS_DP = 24f

    const val OPEN_CONTENT_BLUR_DP = 4.0f
    const val OPEN_BLUR_BUMP_DP = 1.9f

    const val DROPLET_CONTENT_OUT_SEC = 0.1f
    const val DROPLET_SHARE = 0.25f
    const val GLYPH_UNDER_AT = 0.25f
    const val DROPLET_GLYPH_IN_SEC = 0.47f

    val DROPLET_GLYPH_CURVE = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
    private val EASE_IN = CubicBezierEasing(0.42f, 0f, 1f, 1f)
    private val EASE_OUT = CubicBezierEasing(0f, 0f, 0.58f, 1f)
    private val EASE_IN_OUT = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

    /**
     * Rises to 1 at [peak] and back, as iOS 27's droplets overshoot and swell.
     */
    fun riseAndFall(time: Float, peak: Float, sharpness: Float): Float {
        if (time <= 0f) return 0f
        val x = (time / peak).toDouble()
        val s = sharpness.toDouble()
        return (x.pow(s) * exp(s * (1.0 - x))).toFloat()
    }

    /**
     * FlClash v0.9.2 `_open` spring:
     * SpringSimulation(mass: 1, stiffness: 400, ratio: 0.754)
     * start = 0, end = 1, velocity = 0
     */
    fun openSpring(t: Float): Float {
        if (t <= 0f) return 0f
        val w0 = 20.0
        val zeta = 0.754
        val wd = 13.13750356788 // 20 * sqrt(1 - 0.754^2)
        val decay = exp(-zeta * w0 * t.toDouble())
        val zetaW0OverWd = (zeta * w0) / wd // 1.14785887
        return (1.0 - decay * (cos(wd * t.toDouble()) + zetaW0OverWd * sin(wd * t.toDouble()))).toFloat()
    }

    /**
     * FlClash v0.9.2 `_corners` spring:
     * SpringSimulation(mass: 1, stiffness: 324, ratio: 0.75)
     * start = 1, end = 0, velocity = 0
     */
    fun cornersSpring(t: Float): Float {
        if (t <= 0f) return 1f
        val w0 = 18.0
        val zeta = 0.75
        val wd = 11.9059858895 // 18 * sqrt(1 - 0.75^2)
        val decay = exp(-zeta * w0 * t.toDouble())
        val zetaW0OverWd = (zeta * w0) / wd // 1.13388348
        return (decay * (cos(wd * t.toDouble()) + zetaW0OverWd * sin(wd * t.toDouble()))).toFloat()
    }

    /**
     * FlClash v0.9.2 `_droplet` return spring:
     * SpringSimulation(mass: 1, stiffness: 165, ratio: 0.8)
     * start = 0, end = 1, velocity = 0
     */
    fun dropletSpring(t: Float): Float {
        if (t <= 0f) return 0f
        val w0 = 12.8452325787 // sqrt(165)
        val zeta = 0.8
        val wd = 7.7071395472 // w0 * 0.6
        val decay = exp(-zeta * w0 * t.toDouble())
        val zetaW0OverWd = 4.0 / 3.0 // (0.8 * w0) / (0.6 * w0)
        return (1.0 - decay * (cos(wd * t.toDouble()) + zetaW0OverWd * sin(wd * t.toDouble()))).toFloat()
    }

    data class MorphFrame(
        val platterRect: Rect,
        val platterRadius: Float,
        val dropletRect: Rect?,
        val dropletRadius: Float,
        val dropletAlpha: Float,
        val gooBlendPx: Float,
        val absorbed: Float,
        val scale: Float,
        val contentAlpha: Float,
        val contentBlurDp: Float,
        val progress: Float
    )

    /**
     * Computes opening platter and droplet frame matching FlClash v0.9.2 `_openingOf`.
     *
     * @param timeSec Elapsed time in seconds (0.0 to 0.45)
     * @param cardSize Full laid-out size of the menu card (px)
     * @param localAnchorRect Bounding box of the anchor control in local popup coordinates (px)
     * @param density Display density (px per dp)
     */
    fun openingFrame(
        timeSec: Float,
        cardSize: Size,
        localAnchorRect: Rect,
        density: Float
    ): MorphFrame {
        val cardWidth = cardSize.width
        val cardHeight = cardSize.height
        val cardCenter = Offset(cardWidth / 2f, cardHeight / 2f)
        val anchorCenter = localAnchorRect.center

        val progress = openSpring(timeSec)
        val anchorShortestSide = min(localAnchorRect.width, localAnchorRect.height)
        val initialScale = PLATTER_IN_CONTROL * anchorShortestSide / max(cardWidth, 1f)
        val scale = initialScale + (1f - initialScale) * progress
        val rawHeight = cardWidth + (cardHeight - cardWidth) * progress

        val toCard = cardCenter.y - anchorCenter.y
        val distance = toCard.absoluteValue
        val toCardSign = if (distance > 0.001f) sign(toCard) else 0f

        // Dip dynamic impulse scaled to distance
        val dipDistanceFactor = min(1f, distance / (30f * density)) * (23f * density) + 0.124f * distance
        val dip = toCardSign * dipDistanceFactor * riseAndFall(timeSec, 0.098f, 3.3f)

        val platterWidth = max(0f, cardWidth * scale)
        val platterHeight = max(0f, rawHeight * scale)

        val centerX = anchorCenter.x + (cardCenter.x - anchorCenter.x) * progress
        val centerY = anchorCenter.y + (cardCenter.y - anchorCenter.y) * progress + dip

        val left = centerX - platterWidth / 2f
        val top = centerY - platterHeight / 2f
        val platterRect = Rect(left, top, left + platterWidth, top + platterHeight)

        // Corners squaring off
        val cornersTime = max(0f, timeSec - CORNERS_DELAY_SEC)
        val cardRadiusPx = CARD_RADIUS_DP * density
        val corners = cardRadiusPx + cardWidth * CORNERS_REACH_PER_WIDTH * cornersSpring(cornersTime)
        val radiusPx = max(0f, min(rawHeight / 2f, corners) * scale)

        // Content settled, blur, alpha
        val settled = progress.coerceIn(0f, 1f)
        val blurTerm1 = OPEN_CONTENT_BLUR_DP * (1f - settled)
        val blurTerm2 = OPEN_BLUR_BUMP_DP * riseAndFall(timeSec, 0.069f, 2.1f)
        val contentBlur = sqrt(blurTerm1 * blurTerm1 + blurTerm2 * blurTerm2)

        // Droplet at start
        val extentWidth = localAnchorRect.width * (1f + (DROPLET_SHARE - 1f) * progress)
        val extentHeight = localAnchorRect.height * (1f + (DROPLET_SHARE - 1f) * progress)
        val sunk = Offset(
            anchorCenter.x + (cardCenter.x - anchorCenter.x) * DROPLET_SHARE,
            anchorCenter.y + (cardCenter.y - anchorCenter.y) * DROPLET_SHARE
        )
        val inset = max(localAnchorRect.width, localAnchorRect.height) * DROPLET_SHARE / 2f + 36f * density
        val target = if (cardWidth <= 2f * inset || cardHeight <= 2f * inset) cardCenter else Offset(
            sunk.x.coerceIn(inset, cardWidth - inset),
            sunk.y.coerceIn(inset, cardHeight - inset)
        )
        val dropletCenter = Offset(
            anchorCenter.x + (target.x - anchorCenter.x) * progress,
            anchorCenter.y + (target.y - anchorCenter.y) * progress
        )
        val dropletRect = Rect(
            dropletCenter.x - extentWidth / 2f,
            dropletCenter.y - extentHeight / 2f,
            dropletCenter.x + extentWidth / 2f,
            dropletCenter.y + extentHeight / 2f
        )
        val under = (settled / GLYPH_UNDER_AT).coerceIn(0f, 1f)
        val dropletAlpha = (1f - under).coerceIn(0f, 1f)

        return MorphFrame(
            platterRect = platterRect,
            platterRadius = radiusPx,
            dropletRect = dropletRect,
            dropletRadius = extentHeight / 2f,
            dropletAlpha = dropletAlpha,
            gooBlendPx = 28f * density,
            absorbed = 0f,
            scale = scale,
            contentAlpha = settled,
            contentBlurDp = contentBlur,
            progress = settled
        )
    }

    /**
     * Computes closing platter and surging droplet frame matching FlClash v0.9.2 `_paintReturn`.
     *
     * In FlClash, when returning into the control:
     * - The droplet re-forms from the platter and SURGES UPWARD past its resting place:
     *   lift = min(0.25 * distance, 19.0) * riseAndFall(time, 0.176, 4.9)
     *   droplet.center = lerp(fromDroplet.center, anchor.center, progress) - Offset(0, away * lift * ringing)
     * - The label/button rises into the air, bounces and settles into resting position.
     *
     * @param timeSec Elapsed time in seconds (0.0 to 0.5)
     * @param cardSize Full laid-out size of the menu card (px)
     * @param localAnchorRect Bounding box of the anchor control in local popup coordinates (px)
     * @param density Display density (px per dp)
     */
    fun returnFrame(
        timeSec: Float,
        cardSize: Size,
        localAnchorRect: Rect,
        density: Float,
        fromOpeningFrame: MorphFrame? = null
    ): MorphFrame {
        val cardWidth = cardSize.width
        val cardHeight = cardSize.height
        val anchorCenter = localAnchorRect.center
        val from = fromOpeningFrame?.platterRect ?: Rect(0f, 0f, cardWidth, cardHeight)
        val fromCenter = from.center
        val fromRadius = fromOpeningFrame?.platterRadius ?: CARD_RADIUS_DP * density

        // FlClash lets the spring finish from 400ms to 500ms, when the source control takes over.
        val easeInFraction = ((timeSec - 0.4f) / 0.1f).coerceIn(0f, 1f)
        val ringing = 1f - EASE_IN.transform(easeInFraction)
        val rawDroplet = dropletSpring(timeSec)
        val progress = 1f + (rawDroplet - 1f) * ringing

        val toCard = fromCenter.y - anchorCenter.y
        val distance = toCard.absoluteValue
        val away = if (distance > 0.001f) sign(toCard) else 0f

        val dip = min(0.21f * distance, 22f * density) * riseAndFall(timeSec, 0.072f, 2.4f)
        val lift = min(0.25f * distance, 19f * density) * riseAndFall(timeSec, 0.176f, 4.9f)

        val anchorShortestSide = min(localAnchorRect.width, localAnchorRect.height)
        val targetScale = PLATTER_IN_CONTROL * anchorShortestSide / max(max(from.width, from.height), 1f)
        val scale = 1f + (targetScale - 1f) * progress

        val platterWidth = max(0f, from.width * scale)
        val rawHeight = from.height + (from.width - from.height) * progress
        val platterHeight = max(0f, rawHeight * scale)
        val contentScale = min(platterWidth / max(cardWidth, 1f), platterHeight / max(cardHeight, 1f))

        val platterCenter = Offset(
            fromCenter.x + (anchorCenter.x - fromCenter.x) * progress,
            fromCenter.y + (anchorCenter.y - fromCenter.y) * progress + (away * dip * ringing)
        )

        val platterRect = Rect(
            platterCenter.x - platterWidth / 2f,
            platterCenter.y - platterHeight / 2f,
            platterCenter.x + platterWidth / 2f,
            platterCenter.y + platterHeight / 2f
        )

        val targetRadius = from.width / 2f
        val platterRadius = max(0f, (fromRadius + (targetRadius - fromRadius) * progress) * scale)

        // Content fades out fast in first 100ms
        val contentOutNorm = (timeSec / DROPLET_CONTENT_OUT_SEC).coerceIn(0f, 1f)
        val contentAlpha = (fromOpeningFrame?.progress?.coerceIn(0f, 1f) ?: 1f) *
            (1f - EASE_OUT.transform(contentOutNorm))

        // Droplet: The anchor button and text surging upward with lift * ringing!
        val fromDroplet = fromOpeningFrame?.dropletRect ?: Rect(
            anchorCenter.x + (fromCenter.x - anchorCenter.x) * DROPLET_SHARE - localAnchorRect.width * DROPLET_SHARE / 2f,
            anchorCenter.y + (fromCenter.y - anchorCenter.y) * DROPLET_SHARE - localAnchorRect.height * DROPLET_SHARE / 2f,
            anchorCenter.x + (fromCenter.x - anchorCenter.x) * DROPLET_SHARE + localAnchorRect.width * DROPLET_SHARE / 2f,
            anchorCenter.y + (fromCenter.y - anchorCenter.y) * DROPLET_SHARE + localAnchorRect.height * DROPLET_SHARE / 2f
        )
        val fromDropletCenter = fromDroplet.center

        val liftY = -(away * lift * ringing) // Negative Y is UPWARD surge!
        val dropletBaseCenter = Offset(
            fromDropletCenter.x + (anchorCenter.x - fromDropletCenter.x) * progress,
            fromDropletCenter.y + (anchorCenter.y - fromDropletCenter.y) * progress
        )
        val dropletCenter = Offset(dropletBaseCenter.x, dropletBaseCenter.y + liftY)

        val dropletWidth = fromDroplet.width + (localAnchorRect.width - fromDroplet.width) * progress
        val dropletHeight = fromDroplet.height + (localAnchorRect.height - fromDroplet.height) * progress

        val dropletRect = Rect(
            dropletCenter.x - dropletWidth / 2f,
            dropletCenter.y - dropletHeight / 2f,
            dropletCenter.x + dropletWidth / 2f,
            dropletCenter.y + dropletHeight / 2f
        )
        val dropletRadius = dropletHeight / 2f

        val glyphIn = (timeSec / DROPLET_GLYPH_IN_SEC).coerceIn(0f, 1f)
        val dropletAlpha = 0.2f + 0.8f * DROPLET_GLYPH_CURVE.transform(glyphIn)
        val dismissFraction = (timeSec / (DISMISS_DURATION_MS / 1000f)).coerceIn(0f, 1f)
        val absorbed = EASE_IN_OUT.transform(((dismissFraction - 0.6f) / 0.3f).coerceIn(0f, 1f))
        val gooBlendPx = 28f * density * min(1f, timeSec / 0.05f) * (1f - absorbed)

        return MorphFrame(
            platterRect = platterRect,
            platterRadius = platterRadius,
            dropletRect = dropletRect,
            dropletRadius = dropletRadius,
            dropletAlpha = dropletAlpha,
            gooBlendPx = gooBlendPx,
            absorbed = absorbed,
            scale = contentScale,
            contentAlpha = contentAlpha.coerceIn(0f, 1f),
            contentBlurDp = 0f,
            progress = (1f - progress).coerceIn(0f, 1f)
        )
    }
}

