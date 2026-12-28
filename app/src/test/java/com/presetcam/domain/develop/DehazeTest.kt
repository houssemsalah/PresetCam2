package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.selftest.PixelStats
import com.presetcam.domain.selftest.TestChart
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

/**
 * Dehaze, from the Dec 25 review (5/10): +100 darkened a clear photo by a third and lowered its
 * contrast past +50, broke the grey ramp into steps, and -100 buried the photo under a milky veil.
 * Each check here fails on that code. See docs/design/dehaze.md.
 */
class DehazeTest {
    private val w = 480
    private val h = 360
    private val clear = TestChart.render(w, h)

    private fun develop(src: IntArray, amount: Float): IntArray {
        val out = IntArray(src.size)
        val u = DevelopUniforms(DevelopSettings.DEFAULT.with(DevelopParam.DEHAZE, amount), DevelopFrame(1f, w.toFloat(), h.toFloat()))
        DevelopCpu.develop(src, w, h, 0, 0, u, DevelopAnalysis.of(src, w, h), out)
        return out
    }

    /** The chart under real haze: in linear light, 55% of the scene and 45% of a light grey-blue air. */
    private fun hazy(): IntArray {
        val air = floatArrayOf(0.88f, 0.9f, 0.93f)
        val t = 0.55f
        return IntArray(clear.size) { i ->
            val c = clear[i]
            var o = 0xFF shl 24
            for ((k, shift) in intArrayOf(16, 8, 0).withIndex()) {
                val lin = ColorMath.srgbToLinearExact(((c shr shift) and 0xFF) / 255f) * t + air[k] * (1f - t)
                o = o or ((ColorMath.linearToSrgbExact(lin).coerceIn(0f, 1f) * 255f).roundToInt() shl shift)
            }
            o
        }
    }

    private fun std(px: IntArray) = PixelStats.summary(px, w, h).stdLuma
    private fun mean(px: IntArray) = PixelStats.summary(px, w, h).meanLuma

    @Test fun moreDehazeNeverLowersContrastOnAClearPhoto() {
        var last = std(clear)
        for (a in listOf(25f, 50f, 75f, 100f)) {
            val s = std(develop(clear, a))
            assertTrue("contrast at +${a.toInt()} is $s, below $last", s >= last - 0.5)
            last = s
        }
        assertTrue("+100 adds no contrast: ${std(clear)} to $last", last > std(clear) + 1.5)
    }

    private fun p99(px: IntArray): Double {
        val l = px.map { PixelStats.luma(it) }.sorted()
        return l[(l.size * 0.99).toInt()]
    }

    /**
     * Second review of 1.23.26 (B3): +100 took his clear photo PRE-SHOT-11 from mean 108 to 84
     * (-23%) and its 99th percentile from 197 to 179, while the gate said it stayed bright. A clear
     * photo keeps its brightness within a few percent and its lights where they were.
     */
    @Test fun aClearPhotoKeepsItsBrightness() {
        for (a in listOf(50f, 100f)) {
            val out = develop(clear, a)
            val drop = (mean(clear) - mean(out)) / mean(clear) * 100.0
            assertTrue("+${a.toInt()} darkens a clear photo by ${"%.1f".format(drop)}%", drop <= 6.0)
            val top = (p99(clear) - p99(out)) / p99(clear) * 100.0
            assertTrue("+${a.toInt()} lowers a clear photo's lights by ${"%.1f".format(top)}%", top <= 2.0)
        }
    }

    @Test fun theGreyRampStaysSmooth() {
        val ramp = TestChart.Region.RAMP.rect(w, h)
        for (a in listOf(50f, 100f, -100f)) {
            val step = PixelStats.rampStep(develop(clear, a), w, h, ramp)
            assertTrue("ramp breaks into steps at ${a.toInt()}: largest step ${"%.2f".format(step)}x", step <= 2.0)
        }
    }

    @Test fun plus100ClearsRealHaze() {
        val hz = hazy()
        val before = PixelStats.rmse(hz, clear, w, h)
        val out = develop(hz, 100f)
        val after = PixelStats.rmse(out, clear, w, h)
        assertTrue("+100 leaves the hazy chart $after from the clear one (was $before)", after < 0.45 * before)
        assertTrue("+100 brings back too little contrast: ${std(out)} vs ${std(clear)}", std(out) > 0.85 * std(clear))
        val half = PixelStats.rmse(develop(hz, 50f), clear, w, h)
        assertTrue("+50 should clear part of the haze: $half (hazy $before)", half < 0.85 * before)
    }

    @Test fun whiteStaysWhite() {
        val white = IntArray(w * h) { if (it % w < w / 2) 0xFFFFFFFF.toInt() else 0xFF404040.toInt() }
        val out = develop(white, 100f)
        val y = PixelStats.luma(out[h / 2 * w + w / 4])
        assertTrue("+100 greys white to $y", y >= 250.0)
    }

    @Test fun minus100IsAVeilNotAWhiteout() {
        val out = develop(clear, -100f)
        val rmse = PixelStats.rmse(out, clear, w, h)
        assertTrue("-100 moves the chart $rmse levels", rmse in 15.0..45.0)
        assertTrue("-100 keeps too little contrast: ${std(out)} of ${std(clear)}", std(out) > 0.7 * std(clear))
        val less = PixelStats.rmse(develop(clear, -50f), clear, w, h)
        assertTrue("-50 ($less) should be gentler than -100 ($rmse)", less < 0.7 * rmse)
    }
}
