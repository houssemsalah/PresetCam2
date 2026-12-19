package com.presetcam.domain.upscale

import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.RgbImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResampleTest {
    private fun plane(width: Int, height: Int, f: (Int, Int) -> Float): Plane =
        Plane(width, height, FloatArray(width * height) { f(it % width, it / width) })

    @Test
    fun bicubicHitsPixelCentresExactly() {
        val p = plane(9, 7) { x, y -> (x * 7 + y * 3) % 10 / 10f }
        for (y in 0 until 7) for (x in 0 until 9) assertEquals(p.values[y * 9 + x], Resample.bicubic(p, x.toFloat(), y.toFloat()), 1e-5f)
    }

    @Test
    fun lanczosKeepsAFlatImageFlatAtAnySize() {
        val p = plane(31, 17) { _, _ -> 0.42f }
        for ((w, h) in listOf(62 to 34, 124 to 68, 15 to 8, 31 to 17)) {
            val out = Resample.lanczos(p, w, h)
            assertEquals(w, out.width)
            assertEquals(h, out.height)
            out.values.forEach { assertEquals(0.42f, it, 1e-5f) }
        }
    }

    @Test
    fun enlargingAHardEdgeDoesNotRing() {
        val p = plane(16, 4) { x, _ -> if (x < 8) 0.1f else 0.9f }
        val out = Resample.lanczos(p, 64, 16)
        out.values.forEach { assertTrue("value $it", it in 0.1f - 1e-5f..0.9f + 1e-5f) }
    }

    @Test
    fun enlargingAGradientKeepsItMonotonic() {
        val p = plane(20, 2) { x, _ -> x / 19f }
        val out = Resample.lanczos(p, 80, 8)
        for (x in 1 until 80) assertTrue(out.values[x] >= out.values[x - 1] - 1e-5f)
    }

    @Test
    fun resizesAllThreeChannels() {
        val img = RgbImage.blank(10, 10)
        img.r.values.fill(0.2f)
        img.g.values.fill(0.5f)
        img.b.values.fill(0.8f)
        val out = Resample.lanczos(img, 25, 20)
        assertEquals(25, out.width)
        assertEquals(20, out.height)
        assertEquals(0.8f, out.b.values[123], 1e-5f)
    }
}
