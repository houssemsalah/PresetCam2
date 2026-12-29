package com.presetcam.domain.look

import com.presetcam.domain.Look
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/**
 * Review items R2-R4 of the Dec 25 run, checked through the 8-bit, 33-point LUT the GPU reads:
 * Rich contrast and Night tungsten crushed dark blues (blue shadows kept 0.50 of their brightness,
 * neutrals 0.59), Bright & airy and Soft pastel lifted black to 9 and 26 levels, and Mono red lit
 * the red cup almost to white.
 */
class LookShadowsTest {
    private val luts = HashMap<Look, FloatArray>()

    private fun lut(look: Look): FloatArray = luts.getOrPut(look) {
        val l = LutBaker.bake(LookRecipes.of(look)!!)
        FloatArray(l.size) { (l[it] * 255f + 0.5f).toInt().coerceIn(0, 255) / 255f }
    }

    private fun graded(look: Look, r: Int, g: Int, b: Int): FloatArray {
        val out = FloatArray(3)
        LutBaker.sample(lut(look), LutBaker.SIZE, r / 255f, g / 255f, b / 255f, out)
        return out
    }

    private fun oklabL(r: Double, g: Double, b: Double): Double {
        val lab = DoubleArray(3)
        LookColor.linearToOklab(LookColor.srgbDecode(r), LookColor.srgbDecode(g), LookColor.srgbDecode(b), lab)
        return lab[0]
    }

    /** Lightness kept (OKLab L after / before), averaged over [colours]. */
    private fun kept(look: Look, colours: List<IntArray>): Double = colours.map { c ->
        val o = graded(look, c[0], c[1], c[2])
        oklabL(o[0].toDouble(), o[1].toDouble(), o[2].toDouble()) / oklabL(c[0] / 255.0, c[1] / 255.0, c[2] / 255.0)
    }.average()

    // Dark blues of a jacket, evening sky and denim in shade, and neutrals of the same lightness.
    private val darkBlues = (0..8).flatMap { i -> listOf(intArrayOf(14 + 3 * i, 24 + 4 * i, 62 + 8 * i), intArrayOf(30 + 3 * i, 42 + 4 * i, 70 + 7 * i)) }
    private val darkNeutrals = darkBlues.map { c ->
        val l = oklabL(c[0] / 255.0, c[1] / 255.0, c[2] / 255.0)
        val v = (LookColor.srgbEncode(l * l * l) * 255.0 + 0.5).toInt()
        intArrayOf(v, v, v)
    }

    @Test
    fun darkBluesDarkenNoMoreThanNeutralsOfTheSameLightness() {
        listOf(Look.RICH, Look.NIGHT_TUNGSTEN, Look.TRUE_TONE, Look.COOL).forEach { look ->
            val blue = kept(look, darkBlues)
            val neutral = kept(look, darkNeutrals)
            assertTrue("$look keeps $blue of dark blues' lightness, $neutral of neutrals'", blue >= neutral - 0.03)
            darkBlues.forEach { c ->
                val o = graded(look, c[0], c[1], c[2])
                val luma = 0.2126 * o[0] + 0.7152 * o[1] + 0.0722 * o[2]
                assertTrue("$look crushes ${c.toList()} to ${o.toList()}", luma > 0.012)
            }
        }
    }

    @Test
    fun noLookDropsShadowsByMoreThanAThird() {
        // Review R3 (1.24.0): Rich and Night tungsten took a dark grey of 24 levels to 12, and the S-curve
        // behind them did the same to True tone, Cool, Bleach bypass and Mono red. The bar: a shadow value
        // keeps at least 70% of its level (OKLab L near 0.2 is about 19 levels), and the darkest values
        // keep 2-3 levels of their own instead of going to black.
        Look.entries.filter { LookRecipes.of(it) != null }.forEach { look ->
            listOf(12, 18, 24, 32, 48, 64).forEach { v ->
                val o = graded(look, v, v, v)
                val out = (0.2126 * o[0] + 0.7152 * o[1] + 0.0722 * o[2]) * 255.0
                assertTrue("$look takes a grey of $v levels to %.1f".format(out), out >= 0.70 * v - 0.5)
            }
            val deepest = (0.2126 * graded(look, 4, 4, 4)[0] + 0.7152 * graded(look, 4, 4, 4)[1] + 0.0722 * graded(look, 4, 4, 4)[2]) * 255.0
            assertTrue("$look takes 4 levels to %.1f".format(deepest), deepest >= 2.5)
        }
    }

    @Test
    fun softPastelOpensTheDarkestTonesBySixLevelsAtMost() {
        // Review R4 (1.24.0): the darkest 1% of a night photo came out 11 levels lighter; a matte look
        // should lift them about 6, as Lightroom's matte profiles do, and keep its airy mid-tones.
        listOf(0, 4, 8, 12, 16).forEach { v ->
            val lift = graded(Look.SOFT_PASTEL, v, v, v).average() * 255.0 - v
            assertTrue("Soft pastel lifts $v levels by %.1f".format(lift), lift <= 6.5)
        }
        val mid = graded(Look.SOFT_PASTEL, 64, 64, 64).average() * 255.0 - 64
        assertTrue("Soft pastel lifts a 64-level shadow by only %.1f".format(mid), mid >= 8.0)
    }

    @Test
    fun brightAndPastelKeepARealBlack() {
        val black = { look: Look -> graded(look, 0, 0, 0).max() * 255f }
        assertTrue("Bright & airy black ${black(Look.BRIGHT)}", black(Look.BRIGHT) <= 4f)
        assertTrue("Soft pastel black ${black(Look.SOFT_PASTEL)}", black(Look.SOFT_PASTEL) <= 14f)
        // A dark grey (luma about 0.06) opens up, but by well under the 21-25 levels the review measured.
        listOf(Look.BRIGHT to 12f, Look.SOFT_PASTEL to 16f).forEach { (look, limit) ->
            val lift = (graded(look, 40, 40, 40).average() * 255f - 40f).toFloat()
            assertTrue("$look lifts a dark grey by $lift levels", lift in 1f..limit)
        }
    }

    @Test
    fun monoRedLightensReadsButKeepsThemOffWhiteWithTheirShading() {
        // A red cup from shadow to highlight; natural grey is its Rec. 709 luma.
        val cup = (0..10).map { i -> intArrayOf(150 + 8 * i, 18 + 3 * i, 20 + 3 * i) }
        val greys = cup.map { graded(Look.MONO_RED, it[0], it[1], it[2])[1] * 255f }
        cup.zip(greys).forEach { (c, g) ->
            val natural = LookColor.srgbEncode(0.2126 * LookColor.srgbDecode(c[0] / 255.0) + 0.7152 * LookColor.srgbDecode(c[1] / 255.0) + 0.0722 * LookColor.srgbDecode(c[2] / 255.0)) * 255.0
            assertTrue("Mono red lifts ${c.toList()} from $natural to $g", g - natural in 10.0..60.0)
            assertTrue("Mono red takes ${c.toList()} near white: $g", g < 225f)
        }
        greys.zipWithNext().forEach { (a, b) -> assertTrue("Mono red flattens the cup's shading: $greys", b > a) }
        val mean = greys.average()
        val spread = sqrt(greys.sumOf { (it - mean) * (it - mean) } / greys.size)
        assertTrue("Mono red keeps only $spread levels of the cup's shading", spread >= 12.0)
        // Blue sky darkens, as through a red filter.
        val sky = graded(Look.MONO_RED, 90, 140, 210)[1] * 255f
        assertTrue("Mono red sky $sky", sky < 110f)
    }
}
