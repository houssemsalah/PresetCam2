package com.presetcam.domain.ai

import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.RgbImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

class ColourAnchorTest {
    private fun image(w: Int, h: Int, f: (Int, Int, Int) -> Float) =
        RgbImage(
            Plane(w, h, FloatArray(w * h) { f(0, it % w, it / w) }),
            Plane(w, h, FloatArray(w * h) { f(1, it % w, it / w) }),
            Plane(w, h, FloatArray(w * h) { f(2, it % w, it / w) }),
        )

    /** A model that lifts and tints everything and adds fine stripes: what a drifting denoiser does. */
    private class Drifting(override val scale: Int) : TileModel {
        override fun run(input: RgbImage): RgbImage {
            val w = input.width * scale
            val h = input.height * scale
            val lift = floatArrayOf(0.03f, 0.015f, 0.02f)
            val planes = input.channels
            val out = Array(3) { c ->
                Plane(w, h, FloatArray(w * h) { i ->
                    val x = i % w
                    val y = i / w
                    planes[c].values[(y / scale) * input.width + x / scale] + lift[c] + 0.02f * sin(x * 2.5f)
                })
            }
            return RgbImage(out[0], out[1], out[2])
        }
    }

    private fun meanOf(p: Plane) = p.values.average().toFloat()

    @Test
    fun `drift is taken out and fine detail kept, 1x and 2x`() {
        for (scale in listOf(1, 2)) {
            val input = image(64, 64) { c, x, y -> 0.3f + 0.2f * c + 0.002f * x + 0.001f * y }
            val result = ColourAnchoredModel(Drifting(scale)).run(input)
            for (c in 0 until 3) {
                val shift = meanOf(result.channels[c]) - meanOf(input.channels[c])
                assertTrue("scale $scale channel $c shift $shift", abs(shift) < 0.002f)
            }
            // The stripes (period about 2.5 output pixels) survive the anchor.
            val g = result.g.values
            val w = 64 * scale
            var swing = 0f
            for (x in 10 until 30) swing = maxOf(swing, abs(g[32 * scale * w + x] - g[32 * scale * w + x + 1]))
            assertTrue("detail lost at scale $scale: $swing", swing > 0.01f)
        }
    }

    @Test
    fun `fidelity check passes once anchored`() {
        val input = image(96, 96) { c, x, y -> 0.4f + 0.1f * c + 0.1f * sin(x / 9f) * sin(y / 7f) }
        val meter = FidelityMeter(2)
        val result = ColourAnchoredModel(Drifting(2)).run(input)
        meter.add(input, 16, 16, 64, 64, result)
        val report = meter.report()
        assertTrue(report.summary, report.passed)
        val raw = FidelityMeter(2).apply { add(input, 16, 16, 64, 64, Drifting(2).run(input)) }.report()
        assertTrue("the drifting model alone should fail: ${raw.summary}", !raw.passed)
    }

    @Test
    fun `blur keeps a flat plane flat`() {
        val v = FloatArray(40 * 30) { 0.25f }
        val b = ColourAnchor.blur(v, 40, 30, 12)
        b.forEach { assertEquals(0.25f, it, 1e-5f) }
    }
}
