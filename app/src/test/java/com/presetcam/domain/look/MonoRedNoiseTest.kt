package com.presetcam.domain.look

import com.presetcam.domain.Look
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mono red turns colour into brightness, so it also turns colour noise into brightness noise.
 * That part must stay small: on flat patches of every hue, chroma and lightness with phone-like
 * noise (colour noise about a quarter of the brightness noise, as his photos measure), the output's
 * noise may exceed the noise of the brightness part alone by at most 25%. The brightness part
 * itself grows where the filter lightens a colour (a dark red made 50% lighter shows 50% more
 * noise, with the same signal-to-noise), which is the look, not an artefact.
 */
class MonoRedNoiseTest {
    private val prepared = LutBaker.Prepared(LookRecipes.of(Look.MONO_RED)!!)

    /** Worst ratio over the chart of output noise to the output noise of the brightness part alone. */
    private fun worstColourToBrightness(p: LutBaker.Prepared): Pair<Double, String> {
        val sigma = 2.0 / 255
        val colourShare = 0.3
        var worst = 0.0
        var at = ""
        val o = DoubleArray(3)
        val lin = DoubleArray(3)
        for (l in doubleArrayOf(0.45, 0.65, 0.8)) for (c in doubleArrayOf(0.03, 0.06, 0.1, 0.15)) for (hd in 0 until 360 step 10) {
            val h = Math.toRadians(hd.toDouble())
            LookColor.oklabToLinear(l, c * cos(h), c * sin(h), lin)
            if (lin.any { it < 0.0 || it > 1.0 }) continue
            val s = DoubleArray(3) { LookColor.srgbEncode(lin[it]) }
            val rnd = Random(7)
            var a1 = 0.0
            var a2 = 0.0
            var b1 = 0.0
            var b2 = 0.0
            val n = 3000
            repeat(n) {
                val raw = DoubleArray(3) { sigma * rnd.nextGaussian() }
                val y = LUMA_R * raw[0] + LUMA_G * raw[1] + LUMA_B * raw[2]
                // Brightness noise plus a [colourShare] of independent colour noise.
                val extra = sigma * 0.75 * (1 - colourShare) * rnd.nextGaussian()
                val nz = DoubleArray(3) { y + colourShare * (raw[it] - y) + extra }
                val dy = LUMA_R * nz[0] + LUMA_G * nz[1] + LUMA_B * nz[2]
                LutBaker.apply(p, (s[0] + nz[0]).coerceIn(0.0, 1.0), (s[1] + nz[1]).coerceIn(0.0, 1.0), (s[2] + nz[2]).coerceIn(0.0, 1.0), o)
                a1 += o[0]
                a2 += o[0] * o[0]
                LutBaker.apply(p, (s[0] + dy).coerceIn(0.0, 1.0), (s[1] + dy).coerceIn(0.0, 1.0), (s[2] + dy).coerceIn(0.0, 1.0), o)
                b1 += o[0]
                b2 += o[0] * o[0]
            }
            val ratio = sqrt(a2 / n - (a1 / n) * (a1 / n)) / sqrt(b2 / n - (b1 / n) * (b1 / n))
            if (ratio > worst) {
                worst = ratio
                at = "L %.2f C %.2f hue %d".format(l, c, hd)
            }
        }
        return worst to at
    }

    @Test
    fun monoRedAddsLittleBrightnessNoiseFromColourNoise() {
        val (worst, at) = worstColourToBrightness(prepared)
        // Today 1.17x (pale blue, the darkened sky). Reaching full filter strength at chroma 0.04
        // instead of 0.12 gives 1.55x.
        assertTrue("Mono red turns colour noise into ${"%.2f".format(worst)}x brightness noise at $at", worst <= 1.25)
    }

    private companion object {
        const val LUMA_R = 0.2126
        const val LUMA_G = 0.7152
        const val LUMA_B = 0.0722
    }
}
