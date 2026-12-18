package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class HistogramTest {
    @Test
    fun `white pixels fill the top bin and count as clipped highlights`() {
        val h = Histogram.fromArgb(IntArray(100) { 0xFFFFFFFF.toInt() })
        assertEquals(Histogram.BIN_COUNT, h.bins.size)
        assertEquals(1f, h.bins.last(), 0f)
        assertEquals(1f, h.clippedHighlights, 0f)
        assertEquals(0f, h.clippedShadows, 0f)
    }

    @Test
    fun `luma uses Rec 709 weights`() {
        val green = Histogram.fromArgb(intArrayOf(0xFF00FF00.toInt()))
        // 0.7152 * 255 = 182 -> bin 45.
        assertEquals(1f, green.bins[182 * Histogram.BIN_COUNT / 256], 0f)
        // 0.0722 * 255 = 18: dark, but above the shadow clip level.
        val blue = Histogram.fromArgb(intArrayOf(0xFF0000FF.toInt()))
        assertEquals(1f, blue.bins[18 * Histogram.BIN_COUNT / 256], 0f)
        assertEquals(0f, blue.clippedShadows, 0f)
    }

    @Test
    fun `half black half mid grey`() {
        val pixels = IntArray(10) { if (it < 5) 0xFF000000.toInt() else 0xFF808080.toInt() }
        val h = Histogram.fromArgb(pixels)
        assertEquals(0.5f, h.clippedShadows, 0f)
        assertEquals(1f, h.bins[0], 0f)
        assertEquals(1f, h.bins[128 * Histogram.BIN_COUNT / 256], 0f)
    }

    @Test
    fun `luma plane sampling honours stride and step`() {
        val width = 4
        val stride = 8
        val plane = ByteArray(stride * 4) { 0 }
        for (y in 0 until 4) for (x in 0 until width) plane[y * stride + x] = 255.toByte()
        val h = Histogram.fromLuma(plane, width, 4, stride, pixelStride = 1, step = 2)
        assertEquals(1f, h.clippedHighlights, 0f)
    }
}
