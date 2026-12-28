package com.presetcam.domain.stack

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class SuperResolutionTest {
    private val hw = 96
    private val hh = 72

    /** Scene detail near the low-resolution Nyquist limit: one frame aliases it, the burst does not. */
    private fun truth(x: Int, y: Int): Int = (128 + 80 * sin(x * 0.95) * cos(y * 0.7)).toInt().coerceIn(0, 255)

    /** A half-size frame: 2×2 box of the scene, offset by (a, b) scene pixels (half a frame pixel). */
    private fun lowRes(a: Int, b: Int, patch: Boolean = false): ArgbFrame {
        val w = hw / 2
        val h = hh / 2
        val px = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            var s = 0
            for (j in 0..1) for (k in 0..1) s += truth(minOf(hw - 1, 2 * x + a + k), minOf(hh - 1, 2 * y + b + j))
            var v = s / 4
            if (patch && x in 10..17 && y in 10..17) v = 250
            (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        return ArgbFrame(w, h, px)
    }

    private fun rmse(frame: ArgbFrame, margin: Int = 6): Double {
        var sum = 0.0
        var n = 0
        for (y in margin until frame.height - margin) for (x in margin until frame.width - margin) {
            val v = frame.pixels[y * frame.width + x] and 0xFF
            val d = v - truth(x, y)
            sum += d * d
            n++
        }
        return sqrt(sum / n)
    }

    private fun upscaled(reference: ArgbFrame): ArgbFrame {
        val px = IntArray(hw * hh) { i -> SuperResolution.bilinear(reference, (i % hw + 0.5f) / 2f - 0.5f, (i / hw + 0.5f) / 2f - 0.5f) }
        return ArgbFrame(hw, hh, px)
    }

    @Test
    fun `sub-pixel shifted frames give more real detail than upscaling one frame`() {
        val reference = lowRes(0, 0)
        // Frame shifted by (a, b) scene pixels: its pixel x matches the reference at x + a/2.
        val others = listOf(1 to 0, 0 to 1, 1 to 1).map { (a, b) ->
            SuperResolution.Aligned(lowRes(a, b), OffsetField.uniform(-a / 2f, -b / 2f, hw / 2, hh / 2))
        }
        val sr = SuperResolution.merge(reference, others, 2f, noiseSigma = 1f).frame
        assertEquals(hw, sr.width)
        val base = rmse(upscaled(reference))
        val merged = rmse(sr)
        assertTrue("super-resolution $merged vs upscale $base", merged < base * 0.85)
    }

    @Test
    fun `threads give exactly the same picture as one thread`() {
        val reference = lowRes(0, 0)
        val others = listOf(1 to 0, 0 to 1).map { (a, b) ->
            SuperResolution.Aligned(lowRes(a, b), OffsetField.uniform(-a / 2f, -b / 2f, hw / 2, hh / 2))
        }
        val one = SuperResolution.merge(reference, others, 2f, 1f, stripRows = 16, threads = 1).frame.pixels
        val four = SuperResolution.merge(reference, others, 2f, 1f, stripRows = 16, threads = 4).frame.pixels
        assertTrue(one.contentEquals(four))
    }

    @Test
    fun `a subject that moved in one frame does not ghost`() {
        val reference = lowRes(0, 0)
        val moved = SuperResolution.Aligned(lowRes(1, 0, patch = true), OffsetField.uniform(-0.5f, 0f, hw / 2, hh / 2))
        val clean = SuperResolution.merge(reference, listOf(SuperResolution.Aligned(lowRes(1, 0), OffsetField.uniform(-0.5f, 0f, hw / 2, hh / 2))), 2f, 1f).frame
        val withPatch = SuperResolution.merge(reference, listOf(moved), 2f, 1f).frame
        // Inside the patch area the bright patch must not leak in.
        val i = 28 * hw + 28
        assertEquals((clean.pixels[i] and 0xFF).toDouble(), (withPatch.pixels[i] and 0xFF).toDouble(), 12.0)
    }

    @Test
    fun `scale stays under the output cap`() {
        assertEquals(2f, SuperResolution.scaleFor(2000, 1500), 1e-6f)
        val big = SuperResolution.scaleFor(4080, 3060)
        assertTrue(4080L * big * 3060 * big <= SuperResolution.MAX_OUTPUT_PIXELS * 1.001)
        assertEquals(1f, SuperResolution.scaleFor(8000, 6000), 1e-6f)
    }

    @Test
    fun shrinkAveragesByAreaAndKeepsFlatColour() {
        val flat = ArgbFrame(14, 7, IntArray(98) { 0xFF336699.toInt() })
        val small = SuperResolution.shrink(flat, 10, 5, threads = 2)
        assertEquals(10, small.width)
        assertEquals(5, small.height)
        small.pixels.forEach { assertEquals(0xFF336699.toInt(), it) }
        // Black and white columns average to grey.
        val stripes = ArgbFrame(4, 2, IntArray(8) { if (it % 2 == 0) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() })
        val grey = SuperResolution.shrink(stripes, 2, 1)
        grey.pixels.forEach { assertEquals(128, (it shr 8) and 0xFF) }
    }

    @Test
    fun lowAgreementIsNotKeptLarge() {
        val f = ArgbFrame(2, 2, IntArray(4))
        assertEquals(false, SuperResolution.keepsLargeSize(SuperResolution.Result(f, 3, 0.65f)))
        assertEquals(true, SuperResolution.keepsLargeSize(SuperResolution.Result(f, 3, 0.84f)))
        assertEquals(false, SuperResolution.keepsLargeSize(SuperResolution.Result(f, 2, 0.98f)))
    }
}
