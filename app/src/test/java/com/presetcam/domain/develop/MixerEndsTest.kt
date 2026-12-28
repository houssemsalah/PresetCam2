package com.presetcam.domain.develop

import com.presetcam.domain.selftest.PixelStats
import com.presetcam.domain.selftest.TestChart
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The colour mixer's luminance and the black-and-white mix at their ends, on the self-test chart's
 * eight colour patches. Dec 25 run: Yellow, Green and Aqua at +100 turned the whole patch flat
 * white (255), and Yellow luminance +100 lost its colour. A light colour pushed up must stay
 * under white with its gradation and keep its colour; every step must still move the patch.
 */
class MixerEndsTest {

    private val w = 800
    private val h = 600
    private val chart = TestChart.render(w, h)
    private val analysis = DevelopAnalysis.of(chart, w, h)

    private fun develop(s: DevelopSettings): IntArray {
        val out = IntArray(chart.size)
        DevelopCpu.develop(chart, w, h, 0, 0, DevelopUniforms(s, DevelopFrame(1f, w.toFloat(), h.toFloat())), analysis, out)
        return out
    }

    private fun clippedShare(out: IntArray, band: Int): Float {
        val r = TestChart.bandPatch(band, w, h)
        var clipped = 0
        var n = 0
        for (y in r.top until r.bottom) for (x in r.left until r.right) {
            val c = out[y * w + x]
            if (((c shr 16) and 0xFF) >= 254 && ((c shr 8) and 0xFF) >= 254 && (c and 0xFF) >= 254) clipped++
            n++
        }
        return clipped.toFloat() / n
    }

    private fun check(prefix: String, suffix: String, base: DevelopSettings) {
        for ((band, entry) in TestChart.BANDS.withIndex()) {
            val param = DevelopParam.valueOf(prefix + entry.first + suffix)
            val rect = TestChart.bandPatch(band, w, h)
            val luma = listOf(-100f, 0f, 50f, 100f).map { v ->
                val out = develop(base.with(param, v))
                if (v == 100f) {
                    val clip = clippedShare(out, band)
                    assertTrue("${param.name} +100 turns ${"%.0f".format(clip * 100)}% of the ${entry.first} patch pure white", clip < 0.01f)
                }
                PixelStats.summary(out, w, h, rect).meanLuma
            }
            assertTrue("${param.name} is not brighter step by step: $luma", luma[0] < luma[1] && luma[1] < luma[2] && luma[2] < luma[3])
            assertTrue("${param.name} +100 adds only ${"%.1f".format(luma[3] - luma[1])} levels", luma[3] - luma[1] > 8.0)
        }
    }

    @Test fun colourMixerLuminanceStaysUnderWhite() = check("MIX_", "_LUM", DevelopSettings.DEFAULT)

    @Test fun blackAndWhiteMixStaysUnderWhite() = check("BW_", "", DevelopSettings.DEFAULT.with(DevelopParam.BW, 1f))

    @Test
    fun aLightColourPushedUpKeepsItsColour() {
        for (name in listOf("YELLOW", "GREEN", "AQUA")) {
            val band = TestChart.BANDS.indexOfFirst { it.first == name }
            val rect = TestChart.bandPatch(band, w, h)
            val plain = PixelStats.summary(develop(DevelopSettings.DEFAULT), w, h, rect).meanSat
            val up = PixelStats.summary(develop(DevelopSettings.DEFAULT.with(DevelopParam.valueOf("MIX_${name}_LUM"), 100f)), w, h, rect).meanSat
            assertTrue("$name luminance +100 drains its colour: saturation $plain to $up", up > plain * 0.75)
        }
    }
}
