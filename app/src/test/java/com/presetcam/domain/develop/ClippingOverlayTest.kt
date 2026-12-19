package com.presetcam.domain.develop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The clipping overlay paints exactly the pixels the histogram counts as clipped. */
class ClippingOverlayTest {

    private fun rgb(c: Int) = Triple((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)

    @Test
    fun aPixelWithOneChannelAtZeroIsCountedAndPainted() {
        val e = floatArrayOf(0f, 40f / 255f, 90f / 255f)
        val plain = DevelopKernel.quantize(e.copyOf(), 3, 5, clipping = false)
        assertEquals(Triple(0, 40, 90), rgb(plain).let { Triple(if (it.first <= 1) 0 else it.first, it.second, it.third) })
        assertTrue("histogram counts it", Histogram.of(intArrayOf(0xFF000000.toInt() or (40 shl 8) or 90)).shadowClip > 0.99f)
        val painted = rgb(DevelopKernel.quantize(e.copyOf(), 3, 5, clipping = true))
        assertEquals(Triple(38, 102, 255), painted)
    }

    @Test
    fun aPixelWithOneChannelAt255IsPaintedRed() {
        val painted = rgb(DevelopKernel.quantize(floatArrayOf(1f, 0.5f, 0.2f), 0, 0, clipping = true))
        assertEquals(Triple(255, 38, 38), painted)
    }

    @Test
    fun anUnclippedPixelIsLeftAlone() {
        val painted = rgb(DevelopKernel.quantize(floatArrayOf(0.02f, 0.5f, 0.9f), 0, 0, clipping = true))
        assertEquals(5, painted.first, 1)
        assertEquals(128, painted.second, 1)
        assertEquals(230, painted.third, 1)
    }

    @Test
    fun theShaderUsesTheSameRule() {
        val src = DevelopShaders.MAIN
        assertTrue(src.contains("min(e.r, min(e.g, e.b)) <= CLIP_LOW"))
        assertTrue(src.contains("peak >= CLIP_HIGH"))
    }

    private fun assertEquals(expected: Int, actual: Int, tolerance: Int) =
        assertTrue("$actual not within $tolerance of $expected", kotlin.math.abs(expected - actual) <= tolerance)
}
