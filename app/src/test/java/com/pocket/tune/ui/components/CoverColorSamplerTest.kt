package com.pocket.tune.ui.components

import org.junit.Assert.*
import org.junit.Test

class CoverColorSamplerTest {
    private fun color(rgb: Long) = (0xff000000L or rgb).toInt()
    @Test fun paleYellowDominatesSmallDarkBlueDetail() {
        val pixels = IntArray(1000) { i -> when {
            i < 580 -> color(0xf3e6bc)
            i < 630 -> color(0x183b79)
            else -> color(0xf8f8f8)
        } }
        val sample = requireNotNull(sampleCoverPixels(pixels))
        assertTrue("expected warm yellow, got ${sample.hsv[0]}", sample.hsv[0] in 30f..75f)
    }
    @Test fun paleBlueDominatesSmallPinkStamp() {
        val pixels = IntArray(1000) { i -> when {
            i < 400 -> color(0xc5dfed)
            i < 410 -> color(0xef3694)
            else -> color(0xf9f9f9)
        } }
        val sample = requireNotNull(sampleCoverPixels(pixels))
        assertTrue("expected blue, got ${sample.hsv[0]}", sample.hsv[0] in 180f..240f)
    }
    @Test fun grayscaleDoesNotProduceFalseHue() {
        val pixels = IntArray(1000) { i -> color(if (i < 500) 0xe0e0e0 else 0x333333) }
        val sample = requireNotNull(sampleCoverPixels(pixels))
        assertEquals(0f, sample.coloredRatio, 0f)
    }
    @Test fun transparentImageHasNoSample() {
        assertNull(sampleCoverPixels(IntArray(1000)))
    }
}
