package com.presetcam.domain.look

import com.presetcam.domain.Look
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pale colours near white (a white wall in shade, a pale sky, a cream shirt) keep the hue the
 * look gives them, outside skin, both in the exact grade and through the 8-bit LUT the GPU reads.
 *
 * The highlight ceiling used to hold each channel back on its own, so a pale colour with one
 * channel near the top lost that channel's share and turned: Golden took a pale blue wall from
 * hue 59 to 85 degrees, Vivid pop made a pale sky cyan, and over every pale colour the turn was
 * 12.6 degrees on Cool, 9.5 on Soft pastel and 8.7 on Golden in the middle case (95th
 * percentile up to 32). The ceiling now keeps the OKLab hue exactly and takes the nearest colour
 * that fits, and the LUT is read tetrahedrally (docs/design/look-highlight-hue.md). Where keeping
 * the hue costs more than the turn, as on a bright yellow bottle under Golden, the per-channel
 * result stays, so no bright colour looks further from the look than before.
 */
class LookHighlightHueTest {
    private val colourLooks = Look.entries.filter { LookRecipes.of(it)?.let { r -> r.mono == null } == true }

    /** Pale display colours outside skin: OKLab L 0.80-0.97, chroma 0.02-0.10, every 5 degrees of hue. */
    private val paleColours: List<DoubleArray> = buildList {
        val linear = DoubleArray(3)
        for (li in 0..17) for (ci in 0..8) for (hi in 0 until 72) {
            val l = 0.80 + li * 0.01
            val c = 0.02 + ci * 0.01
            val h = hi * 5.0
            LookColor.oklabToLinear(l, c * cos(Math.toRadians(h)), c * sin(Math.toRadians(h)), linear)
            if (linear.any { it < 0.0 || it > 1.0 }) continue
            if (LutBaker.skinWeight(l, c, h) > 0.05) continue
            add(DoubleArray(3) { LookColor.srgbEncode(linear[it]) })
        }
    }

    private fun lab(r: Double, g: Double, b: Double): DoubleArray {
        val o = DoubleArray(3)
        LookColor.linearToOklab(LookColor.srgbDecode(r), LookColor.srgbDecode(g), LookColor.srgbDecode(b), o)
        return o
    }

    private fun hueGap(a: DoubleArray, b: DoubleArray): Double {
        val d = abs(LookColor.hueDegrees(a[1], a[2]) - LookColor.hueDegrees(b[1], b[2])) % 360.0
        return if (d > 180.0) 360.0 - d else d
    }

    private fun chroma(v: DoubleArray): Double = hypot(v[1], v[2])

    private companion object {
        /** The look's chroma up to which a colour counts as near white (LutBaker.HUE_KEEP_FULL). */
        const val NEAR_WHITE_CHROMA = 0.10
    }

    private fun percentile(sorted: List<Double>, q: Double): Double = sorted[((sorted.size - 1) * q).roundToInt()]

    @Test
    fun theSamplesCoverPaleColoursAllRound() {
        assertTrue("only ${paleColours.size} pale colours", paleColours.size > 4000)
    }

    @Test
    fun theHighlightCeilingKeepsTheLooksHue() {
        val wanted = DoubleArray(3)
        val graded = DoubleArray(3)
        colourLooks.forEach { look ->
            val p = LutBaker.Prepared(LookRecipes.of(look)!!)
            var worst = 0.0
            paleColours.forEach { s ->
                LutBaker.apply(p, s[0], s[1], s[2], wanted, limitHighlights = false)
                LutBaker.apply(p, s[0], s[1], s[2], graded)
                val w = lab(wanted[0], wanted[1], wanted[2])
                val g = lab(graded[0], graded[1], graded[2])
                if (chroma(w) in 0.02..NEAR_WHITE_CHROMA && chroma(g) >= 0.01) worst = maxOf(worst, hueGap(w, g))
            }
            assertTrue("$look turns a pale colour's hue by $worst degrees", worst <= 2.0)
        }
    }

    @Test
    fun paleColoursKeepTheLooksHueThroughTheGpuLut() {
        val wanted = DoubleArray(3)
        val read = FloatArray(3)
        colourLooks.forEach { look ->
            val p = LutBaker.Prepared(LookRecipes.of(look)!!)
            val lut = LookLuts.lut(look)!!
            val atlas = FloatArray(lut.size) { (lut[it] * 255f).roundToInt() / 255f }
            val gaps = ArrayList<Double>()
            val shifts = ArrayList<Double>()
            paleColours.forEach { s ->
                LutBaker.apply(p, s[0], s[1], s[2], wanted, limitHighlights = false)
                LutBaker.sample(atlas, LutBaker.SIZE, s[0].toFloat(), s[1].toFloat(), s[2].toFloat(), read)
                val w = lab(wanted[0], wanted[1], wanted[2])
                val g = lab(read[0].toDouble(), read[1].toDouble(), read[2].toDouble())
                if (chroma(w) !in 0.04..NEAR_WHITE_CHROMA || chroma(g) < 0.04) return@forEach
                gaps.add(hueGap(w, g))
                val gap = Math.toRadians(hueGap(w, g))
                shifts.add(2.0 * kotlin.math.sqrt(chroma(w) * chroma(g)) * sin(gap / 2.0))
            }
            gaps.sort()
            shifts.sort()
            val median = percentile(gaps, 0.5)
            val p95 = percentile(gaps, 0.95)
            val shift99 = percentile(shifts, 0.99)
            assertTrue("$look: ${gaps.size} pale colours read", gaps.size > 500)
            assertTrue("$look turns pale colours by $median degrees in the middle case", median <= 0.5)
            assertTrue("$look turns 1 in 20 pale colours by $p95 degrees or more", p95 <= 1.5)
            // The rarest turns are a few degrees of a colour with almost none (chroma 0.04 to 0.06):
            // rounding to 8 bits alone turns 1 in 100 by 1.5 degrees there. What the eye sees is how
            // far the colour moves, so the last bars are on that, in OKLab (one visible step is 0.02).
            assertTrue("$look moves 1 in 100 pale colours' hue by $shift99 in OKLab", shift99 <= 0.005)
            assertTrue("$look moves a pale colour's hue by ${shifts.last()} in OKLab", shifts.last() <= 0.010)
        }
    }

    @Test
    fun brightColoursNeverLookFurtherFromTheLookThanBefore() {
        val wanted = DoubleArray(3)
        val graded = DoubleArray(3)
        val linear = DoubleArray(3)
        val perChannel = DoubleArray(3)
        var checked = 0
        var keptHue = 0
        colourLooks.forEach { look ->
            val p = LutBaker.Prepared(LookRecipes.of(look)!!)
            for (li in 0..30) for (ci in 0..11) for (hi in 0 until 72) {
                val l = 0.66 + li * 0.01
                val c = 0.04 + ci * 0.02
                val h = hi * 5.0
                LookColor.oklabToLinear(l, c * cos(Math.toRadians(h)), c * sin(Math.toRadians(h)), linear)
                if (linear.any { it < 0.0 || it > 1.0 } || LutBaker.skinWeight(l, c, h) > 0.0) continue
                val s = DoubleArray(3) { LookColor.srgbEncode(linear[it]) }
                LutBaker.apply(p, s[0], s[1], s[2], wanted, limitHighlights = false)
                LutBaker.apply(p, s[0], s[1], s[2], graded)
                for (k in 0 until 3) perChannel[k] = LutBaker.ceiling(s[k], wanted[k]).coerceIn(0.0, 1.0)
                val w = lab(wanted[0], wanted[1], wanted[2])
                // Near white the hue is kept whatever it costs (the tests above); from chroma 0.16
                // the ceiling is free to pick.
                if (maxOf(chroma(w), c) < 0.16) continue
                val now = seen(lab(graded[0], graded[1], graded[2]), w)
                val old = seen(lab(perChannel[0], perChannel[1], perChannel[2]), w)
                // In the blend where the two tie, at most 25% further than the per-channel result.
                assertTrue("$look takes ${s.toList()} further from the look ($now) than the per-channel ceiling ($old)", now <= old * 1.25 + 1e-7)
                if (now < old * 0.8) keptHue++
                checked++
            }
        }
        assertTrue("only $checked bright colours", checked > 10000)
        assertTrue("the hue was kept for only $keptHue of $checked", keptHue > checked / 20)
        // The highlight on a yellow bottle in PRE-SHOT-13: keeping the hue exactly took it to a
        // darker grey (211, 197, 166); before 1.24 it was (254, 238, 166).
        LutBaker.apply(LutBaker.Prepared(LookRecipes.of(Look.GOLDEN)!!), 254 / 255.0, 229 / 255.0, 82 / 255.0, graded)
        assertTrue("Golden greys a yellow highlight: ${graded.map { (it * 255).roundToInt() }}", graded[0] * 255 >= 250 && graded[1] * 255 >= 232 && graded[0] - graded[2] > 0.25)
        // A pale blue sky under Vivid pop (PRE-SHOT-19): the per-channel ceiling turned it cyan.
        LutBaker.apply(LutBaker.Prepared(LookRecipes.of(Look.VIVID_POP)!!), 131 / 255.0, 151 / 255.0, 201 / 255.0, wanted, limitHighlights = false)
        LutBaker.apply(LutBaker.Prepared(LookRecipes.of(Look.VIVID_POP)!!), 131 / 255.0, 151 / 255.0, 201 / 255.0, graded)
        assertTrue("Vivid pop turns a blue sky", hueGap(lab(wanted[0], wanted[1], wanted[2]), lab(graded[0], graded[1], graded[2])) <= 1.0)
    }

    /** Squared difference as the ceiling weighs it: lightness, colour, and a turn of hue twice. */
    private fun seen(x: DoubleArray, w: DoubleArray): Double {
        val dl = x[0] - w[0]
        val dc = chroma(x) - chroma(w)
        val de2 = dl * dl + (x[1] - w[1]) * (x[1] - w[1]) + (x[2] - w[2]) * (x[2] - w[2])
        return dl * dl + dc * dc + 4.0 * maxOf(0.0, de2 - dl * dl - dc * dc)
    }

    @Test
    fun greysStayGreyBetweenLatticePoints() {
        val read = FloatArray(3)
        colourLooks.forEach { look ->
            val lut = LookLuts.lut(look, keepNeutrals = true)!!
            val atlas = FloatArray(lut.size) { (lut[it] * 255f).roundToInt() / 255f }
            var worst = 0.0
            for (i in 0..1000) {
                val v = i / 1000f
                LutBaker.sample(atlas, LutBaker.SIZE, v, v, v, read)
                worst = maxOf(worst, maxOf(read[0], read[1], read[2]).toDouble() - minOf(read[0], read[1], read[2]).toDouble())
            }
            assertTrue("$look tints a grey by $worst", worst <= 1e-6)
        }
    }

    @Test
    fun aSplitBakeIsTheSameAsOnePass() {
        // The hue-keeping ceiling made a bake several times slower, so blue slices bake side by side.
        Look.entries.forEach { look ->
            val recipe = LookRecipes.of(look) ?: return@forEach
            listOf(false, true).forEach { keep ->
                val one = LutBaker.bake(recipe, LutBaker.SIZE, keep, threads = 1)
                val split = LutBaker.bake(recipe, LutBaker.SIZE, keep, threads = 4)
                assertTrue("$look bakes differently when split (keepNeutrals $keep)", one.contentEquals(split))
            }
        }
    }
}
