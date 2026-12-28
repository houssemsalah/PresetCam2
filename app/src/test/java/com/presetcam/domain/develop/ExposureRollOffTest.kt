package com.presetcam.domain.develop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Exposure and the other brightening sliders roll highlights off instead of clipping (Dec 25
 * review, 5/10: "+2.5 already clips; +5 clips 73%. No highlight roll-off"). On a 0..255 grey
 * ramp, 1.23.25 sent 37 steps to 254+ at +1 EV, 111 at +2.5 and 192 at +5, and Highlights +100
 * turned pure white (251) darker than 240 (253). Fails on 1.23.25. See DevelopKernel.rollOff.
 */
class ExposureRollOffTest {
    private fun ramp(m: Map<DevelopParam, Float>): IntArray {
        val px = IntArray(256) { (0xFF shl 24) or (it * 0x010101) }
        val out = IntArray(256)
        DevelopCpu.develop(px, 256, 1, 0, 0, DevelopUniforms(DevelopSettings().with(m), DevelopFrame(1f, 256f, 1f)), DevelopAnalysis.flat(), out)
        return IntArray(256) { (out[it] shr 8) and 255 }
    }

    private val brighteners = listOf(
        "Exposure +1" to mapOf(DevelopParam.EXPOSURE to 1f),
        "Exposure +2.5" to mapOf(DevelopParam.EXPOSURE to 2.5f),
        "Exposure +5" to mapOf(DevelopParam.EXPOSURE to 5f),
        "Highlights +100" to mapOf(DevelopParam.HIGHLIGHTS to 100f),
        "Highlights +50" to mapOf(DevelopParam.HIGHLIGHTS to 50f),
        "Whites +100" to mapOf(DevelopParam.WHITES to 100f),
        "Exposure +1, Highlights +100" to mapOf(DevelopParam.EXPOSURE to 1f, DevelopParam.HIGHLIGHTS to 100f),
    )

    @Test fun highlightsKeepTheirSteps() {
        for ((name, max) in listOf("Exposure +1" to 12, "Exposure +2.5" to 45, "Exposure +5" to 140)) {
            val clipped = ramp(brighteners.first { it.first == name }.second).count { it >= 254 }
            assertTrue("$name sends $clipped of 256 ramp steps to white", clipped <= max)
        }
    }

    @Test fun whiteStaysWhite() {
        for ((name, m) in brighteners) assertEquals("$name moves white", 255, ramp(m)[255])
    }

    @Test fun aBrighterGreyNeverComesOutDarker() {
        for ((name, m) in brighteners) {
            val g = ramp(m)
            // The output dither may move a grey by one step, so one step of slack, never two.
            var top = g[0]
            for (i in 1..255) {
                assertTrue("$name: grey $i gives ${g[i]}, below an earlier grey's $top", g[i] >= top - 1)
                top = maxOf(top, g[i])
            }
        }
    }

    private fun decode(e: Float) = if (e <= 0.04045f) e / 12.92f else ((e + 0.055f) / 1.055f).pow(2.4f)
    private fun encode(l: Float) = if (l <= 0.0031308f) l * 12.92f else 1.055f * l.pow(1f / 2.4f) - 0.055f

    @Test fun exposureIsAPlainGainBelowTheKnee() {
        val g = ramp(mapOf(DevelopParam.EXPOSURE to 1f))
        for (v in intArrayOf(16, 48, 96, 128)) {
            val want = (encode(decode(v / 255f) * 2f) * 255f).roundToInt()
            assertTrue("grey $v at +1 EV is ${g[v]}, a plain doubling gives $want", kotlin.math.abs(g[v] - want) <= 1)
        }
    }
}
