package com.presetcam.domain.extras

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiExposureTest {
    private fun grey(v: Int) = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    private fun r(c: Int) = (c shr 16) and 0xFF

    @Test
    fun `merging a picture with itself changes nothing`() {
        for (mode in ExposureBlend.entries) {
            if (mode == ExposureBlend.SCREEN) continue
            for (v in listOf(0, 17, 128, 200, 255)) assertEquals(mode.name, grey(v), MultiExposure.blend(grey(v), grey(v), 2, mode))
        }
    }

    @Test
    fun `average of black and white is mid grey in linear light`() {
        val mid = r(MultiExposure.blend(grey(0), grey(255), 2, ExposureBlend.AVERAGE))
        // 50% linear light is sRGB 188, not the muddy 128 of 8-bit maths.
        assertTrue("got $mid", mid in 186..190)
    }

    @Test
    fun `a running average weighs every shot equally`() {
        var acc = grey(255)
        acc = MultiExposure.blend(acc, grey(0), 2, ExposureBlend.AVERAGE)
        acc = MultiExposure.blend(acc, grey(0), 3, ExposureBlend.AVERAGE)
        // A third of white in linear light is sRGB about 156.
        assertTrue("got ${r(acc)}", r(acc) in 153..159)
    }

    @Test
    fun `lighten and darken pick per channel`() {
        val a = (0xFF shl 24) or (200 shl 16) or (10 shl 8) or 50
        val b = (0xFF shl 24) or (20 shl 16) or (220 shl 8) or 60
        assertEquals((0xFF shl 24) or (200 shl 16) or (220 shl 8) or 60, MultiExposure.blend(a, b, 2, ExposureBlend.LIGHTEN))
        assertEquals((0xFF shl 24) or (20 shl 16) or (10 shl 8) or 50, MultiExposure.blend(a, b, 2, ExposureBlend.DARKEN))
    }

    @Test
    fun `screen never gets darker than either shot`() {
        for (x in listOf(0, 60, 128, 250)) for (y in listOf(0, 90, 200)) {
            val out = r(MultiExposure.blend(grey(x), grey(y), 2, ExposureBlend.SCREEN))
            assertTrue(out >= maxOf(x, y) - 1)
        }
    }
}
