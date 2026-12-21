package com.pocket.tune.ui.components

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

internal class CoverColorSample(
    val hsv: FloatArray,
    val coloredRatio: Float,
    val meanValue: Float
)

/**
 * Vote primarily by image area, with a modest color/brightness bias. Pale but visibly colored
 * backgrounds must not lose to a small, highly saturated dark detail. Transparent, nearly black,
 * and near-neutral pixels have unreliable hue and do not cast a color vote.
 */
internal fun sampleCoverPixels(pixels: IntArray): CoverColorSample? {
    val bins = DoubleArray(24)
    var count = 0
    var colored = 0
    var valueSum = 0.0

    fun hsv(pixel: Int): FloatArray {
        val r = ((pixel ushr 16) and 255) / 255f
        val g = ((pixel ushr 8) and 255) / 255f
        val b = (pixel and 255) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        val saturation = if (max == 0f) 0f else delta / max
        val hue = if (delta == 0f) 0f else when (max) {
            r -> 60f * (((g - b) / delta) % 6f)
            g -> 60f * ((b - r) / delta + 2f)
            else -> 60f * ((r - g) / delta + 4f)
        }.let { if (it < 0f) it + 360f else it }
        return floatArrayOf(hue, saturation, max)
    }
    fun valid(s: Float, v: Float) = s >= 0.08f && v >= 0.16f && s * v >= 0.045f
    fun weight(s: Float, v: Float) = (0.40 + 0.60 * s) * (0.25 + 0.75 * v)

    for (pixel in pixels) {
        if ((pixel ushr 24) < 8) continue
        val c = hsv(pixel)
        count++
        valueSum += c[2]
        if (!valid(c[1], c[2])) continue
        colored++
        bins[(c[0] / 15f).toInt().coerceIn(0, 23)] += weight(c[1], c[2])
    }
    if (count == 0) return null
    val ratio = colored.toFloat() / count
    val mean = (valueSum / count).toFloat()
    var winner = -1
    var best = 0.0
    for (i in bins.indices) {
        val score = bins[i] + 0.5 * (bins[(i + 23) % 24] + bins[(i + 1) % 24])
        if (score > best) { winner = i; best = score }
    }
    if (winner < 0) return CoverColorSample(floatArrayOf(0f, 0f, mean), ratio, mean)

    val center = (winner + 0.5) * 15.0
    var x = 0.0
    var y = 0.0
    var saturation = 0.0
    var value = 0.0
    var totalWeight = 0.0
    for (pixel in pixels) {
        if ((pixel ushr 24) < 8) continue
        val c = hsv(pixel)
        if (!valid(c[1], c[2])) continue
        var distance = c[0] - center
        if (distance > 180) distance -= 360
        if (distance < -180) distance += 360
        if (abs(distance) > 22.5) continue
        val w = weight(c[1], c[2])
        val radians = Math.toRadians(c[0].toDouble())
        x += cos(radians) * w
        y += sin(radians) * w
        saturation += c[1] * w
        value += c[2] * w
        totalWeight += w
    }
    if (totalWeight <= 0) return CoverColorSample(floatArrayOf(0f, 0f, mean), ratio, mean)
    val hue = ((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0).toFloat()
    return CoverColorSample(floatArrayOf(hue, (saturation / totalWeight).toFloat(),
        (value / totalWeight).toFloat()), ratio, mean)
}
