package com.presetcam.domain.quality

import com.presetcam.domain.settings.NoiseReduction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class TintCastTest {
    private class Rows(override val width: Int, override val height: Int, val px: IntArray) : PixelRows {
        override fun read(y0: Int, rows: Int, dst: IntArray) = System.arraycopy(px, y0 * width, dst, 0, rows * width)
        override fun write(y0: Int, rows: Int, src: IntArray) = System.arraycopy(src, 0, px, y0 * width, rows * width)
    }

    private fun enc(linear: Double): Int = (255 * (if (linear <= 0.0031308) linear * 12.92 else 1.055 * linear.pow(1 / 2.4) - 0.055)).toInt().coerceIn(0, 255)
    private fun argb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    /** A grey card at [level] (linear) lit by a lamp with these channel weights, with a little texture. */
    private fun card(r: Double, g: Double, b: Double, level: Double = 0.2, w: Int = 200, h: Int = 150): Rows =
        Rows(w, h, IntArray(w * h) { i ->
            val t = 1.0 + 0.15 * ((i % w) / w.toDouble() - 0.5)
            argb(enc(level * r * t), enc(level * g * t), enc(level * b * t))
        })

    @Test
    fun ledGreenCastIsMostlyRemoved() {
        val rows = card(1.0, 1.25, 1.0)
        val gain = TintCast.greenGain(rows)
        assertTrue("gain $gain", gain < 0.85f)
        val left = 1.25 * gain
        assertTrue("green after $left", left in 1.02..1.06)
    }

    @Test
    fun warmLightKeepsItsWarmth() {
        // About 3200 K seen through a daylight white balance: red high, blue low, green between.
        assertEquals(1f, TintCast.greenGain(card(1.45, 1.0, 0.55)), 0f)
    }

    @Test
    fun cleanGreyIsLeftAlone() {
        assertEquals(1f, TintCast.greenGain(card(1.0, 1.0, 1.0)), 0f)
    }

    @Test
    fun magentaIsLeftAlone() {
        assertEquals(1f, TintCast.greenGain(card(1.0, 0.85, 1.0)), 0f)
    }

    @Test
    fun aGreenLawnIsNotACast() {
        // Saturated green everywhere: no grey to judge by.
        val w = 200
        val h = 150
        val rows = Rows(w, h, IntArray(w * h) { argb(60, 150, 40) })
        assertEquals(1f, TintCast.greenGain(rows), 0f)
    }

    @Test
    fun gainIsCapped() {
        assertEquals(TintCast.MIN_GAIN, TintCast.gainFor(3f), 0f)
        assertEquals(1f, TintCast.gainFor(1.02f), 0f)
    }

    @Test
    fun finishPassTakesTheGreenOut() {
        val rows = card(1.0, 1.25, 1.0)
        val before = rows.px[rows.width * 75 + 100]
        val settings = FinishSettings(highlightRolloff = false, greenCast = true)
        val plan = CaptureFinish.plan(rows, settings, emptyList())
        assertTrue(plan.greenGain < 1f)
        CaptureFinish.apply(rows, plan)
        val after = rows.px[rows.width * 75 + 100]
        val gBefore = (before shr 8) and 0xFF
        val gAfter = (after shr 8) and 0xFF
        val r = (after shr 16) and 0xFF
        assertTrue("green $gBefore -> $gAfter, red $r", gAfter < gBefore && gAfter - r <= 3)
        assertEquals((before shr 16) and 0xFF, r)
    }

    @Test
    fun onlyFixedWhiteBalanceGetsTheStep() {
        val fixed = FinishSettings.forCapture(noiseReduction = NoiseReduction.ADAPTIVE, original = false, mono = false, sharpening = com.presetcam.domain.settings.Sharpening.OFF, protectSkinTones = false, autoWhiteBalance = false, vendorMode = false, fixedWhiteBalance = true)
        val auto = FinishSettings.forCapture(noiseReduction = NoiseReduction.ADAPTIVE, original = false, mono = false, sharpening = com.presetcam.domain.settings.Sharpening.OFF, protectSkinTones = false, autoWhiteBalance = true, vendorMode = false)
        val mono = FinishSettings.forCapture(noiseReduction = NoiseReduction.ADAPTIVE, original = false, mono = true, sharpening = com.presetcam.domain.settings.Sharpening.OFF, protectSkinTones = false, autoWhiteBalance = false, vendorMode = false, fixedWhiteBalance = true)
        assertTrue(fixed.greenCast)
        assertTrue(!auto.greenCast)
        assertTrue(!mono.greenCast)
    }
}
