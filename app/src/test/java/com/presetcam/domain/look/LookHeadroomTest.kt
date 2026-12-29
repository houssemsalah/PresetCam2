package com.presetcam.domain.look

import com.presetcam.domain.Look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/**
 * Warm and bright looks must not flatten near-white colours into 255 (review item R1: Vivid pop,
 * Golden hour and Fresh food clipped; on his cream-wall selfie 21-36% of the frame got a channel at
 * 254 or more that it did not have). Checked through the 8-bit, 33-point LUT the GPU reads, since
 * that is what the phone shows. The colours are the ones that clipped: a cream wall (R 236-252,
 * G 20 below, B 55 below), a white shirt in warm light, coffee crema, a pale sky and a peach skin
 * highlight.
 */
class LookHeadroomTest {
    private val colourLooks = Look.entries.filter { LookRecipes.of(it)?.let { r -> r.mono == null } == true }
    private val luts = colourLooks.associateWith { look -> quantise(LutBaker.bake(LookRecipes.of(look)!!)) }

    private fun quantise(lut: FloatArray) = FloatArray(lut.size) { (lut[it] * 255f + 0.5f).toInt().coerceIn(0, 255) / 255f }

    private fun graded(look: Look, r: Int, g: Int, b: Int): IntArray {
        val out = FloatArray(3)
        LutBaker.sample(luts.getValue(look), LutBaker.SIZE, r / 255f, g / 255f, b / 255f, out)
        return IntArray(3) { (out[it] * 255f + 0.5f).toInt() }
    }

    /** Pale colours whose brightest channel runs 200..252: none may reach 254 under any look. */
    private val paleFamilies: List<(Int) -> IntArray> = listOf(
        { m -> intArrayOf(m, m - 20, m - 55) }, // cream wall
        { m -> intArrayOf(m, m - 6, m - 18) }, // white shirt in warm light
        { m -> intArrayOf(m, m - 35, m - 90) }, // coffee crema
        { m -> intArrayOf(m - 40, m - 15, m) }, // pale sky
        { m -> intArrayOf(m, m - 30, m - 50) }, // peach skin highlight
        { m -> intArrayOf(m, m, m) }, // near-white grey
    )

    @Test
    fun noLookPushesAPaleColourToTheTop() {
        val failures = mutableListOf<String>()
        colourLooks.forEach { look ->
            paleFamilies.forEachIndexed { family, colour ->
                for (m in 200..252) {
                    val src = colour(m)
                    val out = graded(look, src[0], src[1], src[2])
                    if (out.max() >= 254) failures += "$look family $family ${src.toList()} -> ${out.toList()}"
                }
            }
        }
        assertTrue("${failures.size} pale colours reach 254:\n" + failures.take(12).joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun aCreamWallKeepsAtLeastHalfItsGradation() {
        val src = (236..252).map { intArrayOf(it, it - 20, it - 55) }
        fun std(v: List<Int>): Double {
            val m = v.average()
            return sqrt(v.sumOf { (it - m) * (it - m) } / v.size)
        }
        val srcStd = std(src.map { it[0] })
        colourLooks.forEach { look ->
            val outR = src.map { graded(look, it[0], it[1], it[2])[0] }
            outR.zipWithNext().forEach { (a, b) -> assertTrue("$look turns the wall's tone order round: $outR", b >= a) }
            assertTrue("$look flattens the wall: red ${outR} keeps ${std(outR) / srcStd} of its spread", std(outR) >= 0.45 * srcStd)
        }
    }

    @Test
    fun ceilingLeavesMidTonesAndDarkeningExact() {
        // A push within the exact share of the room, and any darkening, pass unchanged.
        assertEquals(0.6, LutBaker.ceiling(0.5, 0.6), 1e-12)
        assertEquals(0.3, LutBaker.ceiling(0.9, 0.3), 1e-12)
        assertEquals(1.0, LutBaker.ceiling(1.0, 1.2), 1e-12)
    }

    @Test
    fun ceilingIsSmoothMonotoneAndBounded() {
        for (s in listOf(0.2, 0.6, 0.9, 0.97, 0.99)) {
            val room = 1.0 - s
            var prev = s
            var w = s
            while (w < s + 3.0 * room) {
                val v = LutBaker.ceiling(s, w)
                assertTrue("not monotone at src $s wanted $w", v >= prev - 1e-12)
                assertTrue("past its cap at src $s wanted $w: $v", v <= s + LutBaker.CEIL_MAX * room + 1e-12)
                assertTrue("slope over 1 at src $s wanted $w", v - prev <= 0.002 + 1e-9)
                prev = v
                w += 0.002
            }
        }
    }
}
