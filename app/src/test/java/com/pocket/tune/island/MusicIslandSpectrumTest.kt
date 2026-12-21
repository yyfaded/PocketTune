package com.pocket.tune.island

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MusicIslandSpectrumTest {
    @Test
    fun appleBarsUseTheSixReferenceCurvesAndTwelveHundredMillisecondCycle() {
        val bars = musicIslandSimulatedSpectrum(0.0, apple = true)
        assertArrayEquals(floatArrayOf(.1187557f, .7780594f, .8165621f, .5360977f, .2513705f, .1178143f), bars, .00001f)
        assertArrayEquals(bars, musicIslandSimulatedSpectrum(1.2, apple = true), .00001f)
        assertFalse(bars[0] == bars[5])
    }

    @Test
    fun liveAppleBarsUseTheReferenceBandWeights() {
        val bars = musicIslandLiveSpectrum(floatArrayOf(.5f, .4f, .3f, .2f, .1f), apple = true)
        assertArrayEquals(floatArrayOf(.175f, .41f, .42f, .3f, .164f, .04f), bars, .00001f)
        assertEquals(0f, musicIslandRestingSpectrumLevel(0, apple = true), .00001f)
        assertEquals(.4f, musicIslandRestingSpectrumLevel(0, apple = false), .00001f)
    }
}
