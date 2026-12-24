package com.presetcam.domain.raw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.pow

/** The finishing steps after the RAW tone curve: brightness balance, colour look and clarity. */
class RawFinishTest {
    private fun argb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    private fun r(c: Int) = (c shr 16) and 0xFF
    private fun g(c: Int) = (c shr 8) and 0xFF
    private fun b(c: Int) = c and 0xFF

    private fun lin(v: Int): Double {
        val c = v / 255.0
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun hue(c: Int): Double {
        val rr = lin(r(c)); val gg = lin(g(c)); val bb = lin(b(c))
        fun f(t: Double) = if (t > 0.008856) cbrt(t) else 7.787 * t + 16.0 / 116.0
        val x = (0.4124 * rr + 0.3576 * gg + 0.1805 * bb) / 0.95047
        val y = 0.2126 * rr + 0.7152 * gg + 0.0722 * bb
        val z = (0.0193 * rr + 0.1192 * gg + 0.9505 * bb) / 1.08883
        val a = 500 * (f(x) - f(y))
        val bv = 200 * (f(y) - f(z))
        val h = Math.toDegrees(atan2(bv, a))
        return if (h < 0) h + 360 else h
    }

    private fun chroma(c: Int): Double {
        val rr = lin(r(c)); val gg = lin(g(c)); val bb = lin(b(c))
        fun f(t: Double) = if (t > 0.008856) cbrt(t) else 7.787 * t + 16.0 / 116.0
        val x = (0.4124 * rr + 0.3576 * gg + 0.1805 * bb) / 0.95047
        val y = 0.2126 * rr + 0.7152 * gg + 0.0722 * bb
        val z = (0.0193 * rr + 0.1192 * gg + 0.9505 * bb) / 1.08883
        val a = 500 * (f(x) - f(y))
        val bv = 200 * (f(y) - f(z))
        return kotlin.math.sqrt(a * a + bv * bv)
    }

    @Test
    fun `look turns a cyan sky toward blue and leaves greys and skin alone`() {
        val sky = argb(110, 170, 215)
        val grey = argb(128, 128, 128)
        val skin = argb(214, 160, 130)
        val px = intArrayOf(sky, grey, skin)
        RawLook.apply(px, 1f)
        assertTrue("sky hue ${hue(sky)} -> ${hue(px[0])}", hue(px[0]) > hue(sky) + 8)
        for (k in 0 until 3) assertTrue(abs((px[1] shr (8 * k) and 0xFF) - 128) <= 1)
        assertTrue(abs(r(px[2]) - r(skin)) <= 2 && abs(g(px[2]) - g(skin)) <= 2 && abs(b(px[2]) - b(skin)) <= 2)
    }

    @Test
    fun `look keeps the order of blues, so a blue and a violet never become one shade`() {
        // Cyan through blue to violet: every step's hue is above the last before and after the look.
        val path = (0..40).map { t -> if (t <= 20) argb(40, 200 - t * 7, 225) else argb(40 + (t - 20) * 6, 60, 225) }
        val inHues = path.map(::hue)
        val px = path.toIntArray()
        RawLook.apply(px, 1f)
        val outHues = px.map(::hue)
        for (k in 1 until path.size) {
            if (inHues[k] <= inHues[k - 1]) continue
            assertTrue("step $k: ${inHues[k - 1]} -> ${outHues[k - 1]}, ${inHues[k]} -> ${outHues[k]}", outHues[k] >= outHues[k - 1] - 0.5)
        }
    }

    @Test
    fun `look makes grass greener without changing its hue much`() {
        val grass = argb(95, 140, 60)
        val px = intArrayOf(grass)
        RawLook.apply(px, 1f)
        assertTrue("chroma ${chroma(grass)} -> ${chroma(px[0])}", chroma(px[0]) > chroma(grass) * 1.1)
        assertTrue(abs(hue(px[0]) - hue(grass)) < 3)
    }

    @Test
    fun `look is off at amount zero`() {
        val px = intArrayOf(argb(110, 170, 215))
        RawLook.apply(px, 0f)
        assertEquals(argb(110, 170, 215), px[0])
    }

    @Test
    fun `balance brightens a dim photo and keeps white white and black black`() {
        val px = IntArray(1000) { i ->
            when {
                i < 10 -> argb(0, 0, 0)
                i < 20 -> argb(255, 255, 255)
                else -> argb(70, 68, 66)
            }
        }
        val stops = RawExposure.apply(px)
        assertTrue("moved $stops", stops > 0.3f)
        assertTrue(r(px[500]) > 80)
        assertEquals(argb(0, 0, 0), px[0])
        assertEquals(argb(255, 255, 255), px[15])
    }

    @Test
    fun `balance calms a bright photo and leaves a night photo dark`() {
        val bright = IntArray(500) { argb(225, 222, 218) }
        assertTrue(RawExposure.apply(bright) < -0.2f)
        assertTrue(r(bright[0]) < 225)

        val night = IntArray(500) { argb(14, 13, 12) }
        assertEquals(0f, RawExposure.apply(night))
        assertEquals(argb(14, 13, 12), night[0])
    }

    @Test
    fun `balance does nothing for a photo already at middle grey`() {
        val px = IntArray(500) { argb(112, 112, 112) }
        assertEquals(0f, RawExposure.apply(px))
        assertEquals(argb(112, 112, 112), px[0])
    }

    @Test
    fun `clarity sets a hazy black to black and leaves a flat field flat`() {
        val w = 64
        val h = 64
        val hazy = IntArray(w * h) { i -> if (i % 97 == 0) argb(12, 12, 12) else argb(120, 120, 120) }
        RawClarity.apply(hazy, w, h, 0f, true)
        assertTrue(hazy.count { r(it) <= 4 } > 0)

        val flat = IntArray(w * h) { argb(120, 110, 100) }
        RawClarity.apply(flat, w, h, RawClarity.DEFAULT_AMOUNT, false)
        assertTrue(flat.all { abs(r(it) - 120) <= 1 && abs(g(it) - 110) <= 1 && abs(b(it) - 100) <= 1 })
    }

    @Test
    fun `clarity raises local contrast of a soft edge`() {
        val w = 512
        val h = 128
        val src = IntArray(w * h) { i ->
            val x = i % w
            val v = (90 + 60 / (1 + kotlin.math.exp(-(x - 256) / 12.0))).toInt()
            argb(v, v, v)
        }
        val out = src.copyOf()
        RawClarity.apply(out, w, h, RawClarity.DEFAULT_AMOUNT, false)
        val row = 64 * w
        val before = r(src[row + 286]) - r(src[row + 226])
        val after = r(out[row + 286]) - r(out[row + 226])
        assertTrue("edge $before -> $after", after > before)
    }
}
