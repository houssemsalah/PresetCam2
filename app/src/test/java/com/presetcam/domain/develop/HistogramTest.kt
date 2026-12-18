package com.presetcam.domain.develop

import org.junit.Assert.assertEquals
import org.junit.Test

class HistogramTest {
    private fun argb(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun countsChannelsAndClipping() {
        val pixels = intArrayOf(argb(0, 0, 0), argb(255, 255, 255), argb(128, 64, 32), argb(255, 10, 10))
        val h = Histogram.of(pixels)
        assertEquals(4, h.total)
        assertEquals(2, h.red[255])
        assertEquals(1, h.green[64])
        assertEquals(1, h.blue[32])
        assertEquals(1, h.luma[0])
        assertEquals(1, h.luma[255])
        assertEquals(0.25f, h.shadowClip, 1e-6f)
        assertEquals(0.5f, h.highlightClip, 1e-6f)
    }

    @Test
    fun peakIgnoresEndBinsAndStepSamples() {
        val pixels = IntArray(10) { if (it < 6) argb(255, 255, 255) else argb(100, 100, 100) }
        val h = Histogram.of(pixels)
        assertEquals(4, h.peak)
        val sampled = Histogram.of(pixels, step = 2)
        assertEquals(5, sampled.total)
        assertEquals(0f, Histogram.of(IntArray(0)).highlightClip, 0f)
    }
}
