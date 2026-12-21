package com.pocket.tune.island

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region
import android.graphics.RegionIterator
import android.os.Build
import android.util.DisplayMetrics
import android.view.DisplayCutout
import android.view.Surface
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Detected physical front-camera area in natural portrait dp coordinates.
 * Ported from Liquid Island's e6.d0 / e6.a0 / e6.h0 and enhanced with API 31+
 * DisplayCutout.cutoutPath Region scanline analysis plus status-bar-padded
 * OEM cutout recovery (e.g. Xiaomi HyperOS rectangular cutouts spanning the
 * full status bar height) so all cutout types resolve to accurate physical
 * lens coordinates.
 */
internal data class IslandFrontCamera(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val cutoutTop: Float,
    val cutoutBottom: Float,
    val screenWidth: Float,
    val screenHeight: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    fun isValid(): Boolean =
        left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite() &&
            cutoutTop.isFinite() && cutoutBottom.isFinite() &&
            screenWidth.isFinite() && screenHeight.isFinite() &&
            screenWidth > 0f && screenHeight > 0f &&
            width > 0f && height > 0f &&
            left >= 0f && top >= 0f && right <= screenWidth && bottom <= screenHeight

    // Android screen Y increases downward. Keep the capsule above and around the lens.
    fun adaptiveCapsuleTop(): Float = (top - TOP_MARGIN_DP).coerceAtLeast(0f)

    fun writeTo(editor: SharedPreferences.Editor): SharedPreferences.Editor = editor
        .putFloat(KEY_LEFT, left)
        .putFloat(KEY_TOP, top)
        .putFloat(KEY_RIGHT, right)
        .putFloat(KEY_BOTTOM, bottom)
        .putFloat(KEY_CUTOUT_TOP, cutoutTop)
        .putFloat(KEY_CUTOUT_BOTTOM, cutoutBottom)
        .putFloat(KEY_SCREEN_WIDTH, screenWidth)
        .putFloat(KEY_SCREEN_HEIGHT, screenHeight)

    companion object {
        private const val TOP_MARGIN_DP = 3f

        private const val KEY_LEFT = "front_camera_left"
        private const val KEY_TOP = "front_camera_top"
        private const val KEY_RIGHT = "front_camera_right"
        private const val KEY_BOTTOM = "front_camera_bottom"
        private const val KEY_CUTOUT_TOP = "front_camera_cutout_top"
        private const val KEY_CUTOUT_BOTTOM = "front_camera_cutout_bottom"
        private const val KEY_SCREEN_WIDTH = "front_camera_screen_width"
        private const val KEY_SCREEN_HEIGHT = "front_camera_screen_height"

        fun readFrom(prefs: SharedPreferences): IslandFrontCamera? {
            if (!prefs.contains(KEY_SCREEN_WIDTH) || !prefs.contains(KEY_BOTTOM)) return null
            val left = prefs.getFloat(KEY_LEFT, 0f)
            val top = prefs.getFloat(KEY_TOP, 0f)
            val right = prefs.getFloat(KEY_RIGHT, 0f)
            val bottom = prefs.getFloat(KEY_BOTTOM, 0f)
            val cutoutTop = prefs.getFloat(KEY_CUTOUT_TOP, top)
            val cutoutBottom = prefs.getFloat(KEY_CUTOUT_BOTTOM, bottom)
            val screenWidth = prefs.getFloat(KEY_SCREEN_WIDTH, 0f)
            val screenHeight = prefs.getFloat(KEY_SCREEN_HEIGHT, 0f)
            return IslandFrontCamera(
                left = left,
                top = top,
                right = right,
                bottom = bottom,
                cutoutTop = cutoutTop,
                cutoutBottom = cutoutBottom,
                screenWidth = screenWidth,
                screenHeight = screenHeight
            ).takeIf { it.isValid() }
        }
    }
}

internal object MusicIslandCameraDetector {
    fun detect(context: Context, view: View? = null, insets: WindowInsets? = null): IslandFrontCamera? {
        if (Build.VERSION.SDK_INT < 28) return null
        val wm = context.getSystemService(WindowManager::class.java) ?: return null

        val maxMetrics = if (Build.VERSION.SDK_INT >= 30) {
            runCatching { wm.maximumWindowMetrics }.getOrNull()
        } else null
        val maxCutout = maxMetrics?.windowInsets?.displayCutout
            ?.takeIf { it.boundingRects.any { r -> !r.isEmpty } }
        val viewCutout = (insets?.displayCutout ?: view?.rootWindowInsets?.displayCutout)
            ?.takeIf { it.boundingRects.any { r -> !r.isEmpty } }
        val curCutout = if (Build.VERSION.SDK_INT >= 30) {
            runCatching { wm.currentWindowMetrics.windowInsets.displayCutout }.getOrNull()
                ?.takeIf { it.boundingRects.any { r -> !r.isEmpty } }
        } else null

        // Prefer maximumWindowMetrics on API 30+ so coordinates always match full physical display bounds.
        val cutout: DisplayCutout = maxCutout ?: viewCutout ?: curCutout ?: return null
        val nonEmptyRects = cutout.boundingRects.filter { !it.isEmpty }
        if (nonEmptyRects.isEmpty()) return null

        val density = (view?.resources?.displayMetrics?.density ?: context.resources.displayMetrics.density)
            .takeIf { it > 0f } ?: return null
        val displayBounds = maxMetrics?.bounds ?: run {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            Rect(0, 0, dm.widthPixels, dm.heightPixels)
        }
        val rotation = view?.display?.rotation
            ?: (if (Build.VERSION.SDK_INT >= 30) runCatching { context.display.rotation }.getOrNull() else null)
            ?: runCatching {
                @Suppress("DEPRECATION")
                wm.defaultDisplay.rotation
            }.getOrNull()
            ?: Surface.ROTATION_0

        val statusBarPx = readStatusBarHeightPx(context, maxMetrics?.windowInsets, insets ?: view?.rootWindowInsets)
        val statusBarDp = if (statusBarPx > 0) statusBarPx / density else 0f

        val rawPxW = displayBounds.width().toFloat()
        val rawPxH = displayBounds.height().toFloat()
        val rawW = rawPxW / density
        val rawH = rawPxH / density
        val portraitW = if (rotation % 2 == 0) rawW else rawH
        val portraitH = if (rotation % 2 == 0) rawH else rawW
        if (portraitW <= 0f || portraitH <= 0f) return null

        fun toPortraitDp(rectPx: RectF): RectF {
            val dp = RectF(
                rectPx.left / density,
                rectPx.top / density,
                rectPx.right / density,
                rectPx.bottom / density
            )
            return when (rotation) {
                Surface.ROTATION_90 -> RectF(rawH - dp.bottom, dp.left, rawH - dp.top, dp.right)
                Surface.ROTATION_180 -> RectF(rawW - dp.right, rawH - dp.bottom, rawW - dp.left, rawH - dp.top)
                Surface.ROTATION_270 -> RectF(dp.top, rawW - dp.right, dp.bottom, rawW - dp.left)
                else -> dp
            }
        }

        val portraitMatrix = Matrix().apply {
            when (rotation) {
                Surface.ROTATION_90 -> {
                    postRotate(90f)
                    postTranslate(rawPxH, 0f)
                }
                Surface.ROTATION_180 -> {
                    postRotate(180f)
                    postTranslate(rawPxW, rawPxH)
                }
                Surface.ROTATION_270 -> {
                    postRotate(270f)
                    postTranslate(0f, rawPxW)
                }
            }
        }

        // Keep all cutout rects in the top quarter of natural portrait screen.
        val topPairs = nonEmptyRects.map { it to toPortraitDp(RectF(it)) }
            .filter { (_, p) -> p.top < portraitH / 4f && p.width() > 0f && p.height() > 0f }
        if (topPairs.isEmpty()) return null

        val unionPx = RectF(
            topPairs.minOf { it.first.left }.toFloat(),
            topPairs.minOf { it.first.top }.toFloat(),
            topPairs.maxOf { it.first.right }.toFloat(),
            topPairs.maxOf { it.first.bottom }.toFloat()
        )
        val unionDp = RectF(
            topPairs.minOf { it.second.left },
            topPairs.minOf { it.second.top },
            topPairs.maxOf { it.second.right },
            topPairs.maxOf { it.second.bottom }
        )

        var lensDp: RectF? = null
        if (Build.VERSION.SDK_INT >= 31) {
            val cutoutPath = cutout.cutoutPath ?: viewCutout?.cutoutPath ?: curCutout?.cutoutPath
            if (cutoutPath != null) {
                lensDp = analyzeCutoutPathInPortraitDp(
                    cutoutPath = cutoutPath,
                    unionRawPx = unionPx,
                    portraitMatrix = portraitMatrix,
                    density = density,
                    portraitW = portraitW,
                    portraitH = portraitH,
                    statusBarDp = statusBarDp
                )
            }
        }

        val resolved = lensDp ?: estimateTopEdgeBox(
            RectF(
                unionDp.left.coerceIn(0f, portraitW),
                unionDp.top.coerceIn(0f, portraitH),
                unionDp.right.coerceIn(0f, portraitW),
                unionDp.bottom.coerceIn(0f, portraitH)
            ),
            statusBarDp
        )

        val left = resolved.left.coerceIn(0f, portraitW)
        val right = resolved.right.coerceIn(left, portraitW)
        val bottom = resolved.bottom.coerceIn(0f, portraitH)
        val top = resolved.top.coerceIn(0f, bottom)

        return IslandFrontCamera(
            left = left,
            top = top,
            right = right,
            bottom = bottom,
            cutoutTop = unionDp.top.coerceIn(0f, portraitH),
            cutoutBottom = maxOf(unionDp.bottom, bottom).coerceIn(0f, portraitH),
            screenWidth = portraitW,
            screenHeight = portraitH
        ).takeIf { it.isValid() }
    }

    private fun readStatusBarHeightPx(
        context: Context,
        maxInsets: WindowInsets?,
        viewInsets: WindowInsets?
    ): Int {
        if (Build.VERSION.SDK_INT >= 30) {
            val fromMax = runCatching {
                maxInsets?.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars())?.top ?: 0
            }.getOrDefault(0)
            if (fromMax > 0) return fromMax
            val fromView = runCatching {
                viewInsets?.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars())?.top ?: 0
            }.getOrDefault(0)
            if (fromView > 0) return fromView
        }
        val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) runCatching { context.resources.getDimensionPixelSize(resId) }.getOrDefault(0) else 0
    }

    private fun analyzeCutoutPathInPortraitDp(
        cutoutPath: Path,
        unionRawPx: RectF,
        portraitMatrix: Matrix,
        density: Float,
        portraitW: Float,
        portraitH: Float,
        statusBarDp: Float
    ): RectF? {
        val portraitPath = Path()
        val exactPx = RectF()
        val ok = runCatching {
            val regionRect = Path().apply { addRect(unionRawPx, Path.Direction.CW) }
            val clipped = Path()
            clipped.op(cutoutPath, regionRect, Path.Op.INTERSECT)
            clipped.transform(portraitMatrix, portraitPath)
            portraitPath.computeBounds(exactPx, true)
            !exactPx.isEmpty && exactPx.width() > 2f && exactPx.height() > 2f
        }.getOrDefault(false)
        if (!ok) return null

        val exactDp = RectF(
            exactPx.left / density,
            exactPx.top / density,
            exactPx.right / density,
            exactPx.bottom / density
        )
        if (exactDp.width() <= 2f || exactDp.height() <= 2f ||
            exactDp.left < 0f || exactDp.right > portraitW ||
            exactDp.top < 0f || exactDp.bottom > portraitH
        ) {
            return null
        }

        // Case 1: Detached floating punch-hole or floating pill cutout — exact physical coordinates.
        if (exactDp.top > 1.5f) {
            return exactDp
        }

        // Case 2: Path touches the top screen edge (y <= 1.5dp). Inspect horizontal scanlines via Region
        // to distinguish stem-connected punch-holes, straight-walled U-slot/box cutouts, and true waterdrops.
        val clipTop = floor(exactPx.top).toInt().coerceAtLeast(0)
        val clipLeft = floor(exactPx.left).toInt().coerceAtLeast(0)
        val clipRight = ceil(exactPx.right).toInt().coerceAtLeast(clipLeft + 1)
        val clipBottom = ceil(exactPx.bottom).toInt().coerceAtLeast(clipTop + 1)
        val scanHeight = clipBottom - clipTop
        if (scanHeight <= 2 || scanHeight > 1024) {
            return estimateTopEdgeBox(exactDp, statusBarDp)
        }

        val minX = IntArray(scanHeight) { Int.MAX_VALUE }
        val maxX = IntArray(scanHeight) { Int.MIN_VALUE }
        val scanned = runCatching {
            val region = Region()
            region.setPath(portraitPath, Region(clipLeft, clipTop, clipRight, clipBottom))
            val iterator = RegionIterator(region)
            val span = Rect()
            var any = false
            while (iterator.next(span)) {
                val y0 = (span.top - clipTop).coerceIn(0, scanHeight)
                val y1 = (span.bottom - clipTop).coerceIn(0, scanHeight)
                for (y in y0 until y1) {
                    if (span.left < minX[y]) minX[y] = span.left
                    if (span.right > maxX[y]) maxX[y] = span.right
                    any = true
                }
            }
            any
        }.getOrDefault(false)
        if (!scanned) return estimateTopEdgeBox(exactDp, statusBarDp)

        val rowW = IntArray(scanHeight) { y ->
            if (maxX[y] > minX[y]) maxX[y] - minX[y] else 0
        }
        val maxRowW = rowW.maxOrNull() ?: 0
        if (maxRowW <= 2) return estimateTopEdgeBox(exactDp, statusBarDp)

        val topBandEnd = min(scanHeight, max(2, (2f * density).roundToInt()))
        val topW = (0 until topBandEnd).maxOfOrNull { rowW[it] } ?: 0
        val wideThreshold = (maxRowW * 0.95f).toInt().coerceAtLeast(1)
        var widestFirst = -1
        var widestLast = -1
        for (y in 0 until scanHeight) {
            if (rowW[y] >= wideThreshold) {
                if (widestFirst < 0) widestFirst = y
                widestLast = y
            }
        }
        val yMaxCenter = if (widestFirst >= 0) clipTop + (widestFirst + widestLast) / 2f else exactPx.centerY()
        val lowerStart = (scanHeight * 0.50f).toInt().coerceIn(0, scanHeight - 1)
        val lowerMaxW = (lowerStart until scanHeight).maxOfOrNull { rowW[it] } ?: 0
        val filledArea = rowW.sum().toFloat()
        val bboxArea = (exactPx.width() * exactPx.height()).coerceAtLeast(1f)
        val fillRatio = filledArea / bboxArea

        // Sub-case 2a: Stem-connected punch-hole (narrow bridge at top edge widening into a lens circle below).
        if (topW < maxRowW * 0.50f && widestFirst > 0 && yMaxCenter > exactPx.bottom * 0.35f) {
            val neckThreshold = max(topW * 1.15f, maxRowW * 0.45f)
            var neckY = -1
            for (y in widestFirst downTo 0) {
                if (rowW[y] <= neckThreshold) {
                    neckY = clipTop + y
                    break
                }
            }
            val symTop = (2f * yMaxCenter - exactPx.bottom).coerceAtLeast(0f)
            val lensTopPx = if (neckY >= 0) min(neckY.toFloat(), symTop) else symTop
            val startRow = (lensTopPx.toInt() - clipTop).coerceIn(0, scanHeight - 1)
            var lensMinX = Int.MAX_VALUE
            var lensMaxX = Int.MIN_VALUE
            for (y in startRow until scanHeight) {
                if (rowW[y] > 0) {
                    if (minX[y] < lensMinX) lensMinX = minX[y]
                    if (maxX[y] > lensMaxX) lensMaxX = maxX[y]
                }
            }
            val l = if (lensMinX < lensMaxX) lensMinX / density else exactDp.left
            val r = if (lensMinX < lensMaxX) lensMaxX / density else exactDp.right
            return RectF(l, (lensTopPx / density).coerceIn(0f, exactDp.bottom), r, exactDp.bottom)
        }

        // Sub-case 2b: Plain rectangular OEM box or straight-walled vertical U-slot padded to y=0
        // (no flared waterdrop shoulders at the top edge, and taller than its own width).
        val widthDp = exactDp.width()
        val noFlaredShoulders = lowerMaxW > 0 && topW <= lowerMaxW * 1.12f
        if ((fillRatio >= 0.94f || noFlaredShoulders) && widthDp in 10f..(exactDp.bottom - 3.5f)) {
            return estimateTopEdgeBox(exactDp, statusBarDp)
        }

        // Sub-case 2c: Genuine waterdrop notch (flared top shoulders) or wide top bezel notch.
        return exactDp
    }

    private fun estimateTopEdgeBox(exactDp: RectF, statusBarDp: Float): RectF {
        val widthDp = exactDp.width()
        val bottomDp = exactDp.bottom
        if (exactDp.top > 1.5f) return exactDp
        val excess = bottomDp - widthDp
        if (widthDp !in 10f..(bottomDp - 3.5f)) {
            return exactDp
        }
        // OEM ROMs like Xiaomi HyperOS declare rectangular cutoutSpecs extending all the way down
        // to statusBarHeight (bottomDp ≈ statusBarDp, excess > 14dp), padding both above and below
        // the physical camera hole. Recover the lens along the status bar's visual center axis
        // (~60% of excess above the lens, ~40% below) instead of pinning it to the status bar bottom.
        val isStatusBarPadded = (statusBarDp > 0f && bottomDp >= statusBarDp - 2.5f && excess > 14f) ||
            excess > 17f
        return if (isStatusBarPadded) {
            val estimatedTop = (excess * 0.60f).coerceIn(4f, excess.coerceAtLeast(4f))
            val estimatedBottom = (estimatedTop + widthDp).coerceAtMost(bottomDp)
            RectF(exactDp.left, estimatedTop, exactDp.right, estimatedBottom)
        } else {
            RectF(exactDp.left, excess.coerceAtLeast(0f), exactDp.right, bottomDp)
        }
    }
}
