package com.pocket.tune.island

import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

private val standardMinimum = floatArrayOf(.25f, .30f, .20f, .35f, .28f)
private val standardMaximum = floatArrayOf(.95f, 1f, .90f, .85f, .92f)

// The reference player's g8.b curves and 1,200 ms equalizer cycle.
internal fun musicIslandSimulatedSpectrum(seconds: Double, apple: Boolean): FloatArray {
    val phase = (seconds % 1.2) * (2.0 * PI / 1.2)
    fun bounded(value: Double) = value.coerceIn(0.0, 1.0).toFloat()
    return if (apple) FloatArray(6) { index ->
        when (index) {
            0 -> (((sin(phase * 2) + 1) / 2).pow(1.6) * .36).toFloat()
            1 -> bounded((sin(phase + 2.4) * .28 + sin(3 * phase + 1.2) * .72 + 1) / 2) * .6f + .22f
            2 -> bounded((sin(4 * phase + .8) * .24 + sin(2 * phase + 2.8) * .76 + 1) / 2) * .64f + .36f
            3 -> bounded((sin(2 * phase + 1.5) * .3 + sin(3 * phase + 4.1) * .7 + 1) / 2) * .65f + .3f
            4 -> bounded((sin(phase + 3.7) * .26 + sin(2 * phase + 5.1) * .74 + 1) / 2) * .58f + .2f
            else -> bounded(((sin(phase + .2) * .2 + sin(3 * phase + 3.4) * .8 + 1) / 2).pow(1.4)) * .4f
        }
    } else FloatArray(5) { index ->
        val low = standardMinimum[index]
        val high = standardMaximum[index]
        val speed = if (index % 2 == 0) 1 else 2
        (((high - low) / 2f) * sin(speed * phase + index * 1.2).toFloat() + (low + high) / 2f)
            .coerceIn(.15f, 1f)
    }
}

internal fun musicIslandLiveSpectrum(raw: FloatArray, apple: Boolean): FloatArray {
    if (raw.isEmpty()) return FloatArray(0)
    fun band(index: Int) = raw[(index * raw.size / 5).coerceIn(raw.indices)].coerceIn(0f, 1f)
    return if (apple) floatArrayOf(
        (band(0) * .35f).coerceIn(0f, .36f), (band(0) * .82f).coerceIn(.15f, .82f),
        (band(1) * 1.05f).coerceIn(.25f, 1f), band(2).coerceIn(.2f, .95f),
        (band(3) * .82f).coerceIn(.15f, .78f), (band(4) * .4f).coerceIn(0f, .4f)
    ) else FloatArray(5) { band(it).coerceIn(.15f, 1f) }
}

internal fun musicIslandRestingSpectrumLevel(index: Int, apple: Boolean): Float =
    if (apple) 0f else (standardMinimum[index % standardMinimum.size] + .15f).coerceAtMost(1f)
