package com.presetcam.domain.look

import com.presetcam.domain.Look
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A blown sun, lamp or window has no colour left to grade. Looks keep it the photo's own white,
 * so it never turns into a pink, lilac or blue disc that clashes with the glow around it, while
 * saturated bright colours (a red flower at full red) still take the whole look.
 */
class LookClipHoldTest {
    private val colourLooks = Look.entries.filter { LookRecipes.of(it)?.let { r -> r.mono == null } == true }

    private fun spread(v: DoubleArray): Double = v.max() - v.min()

    @Test
    fun clippedWhiteStaysNeutralInEveryColourLook() {
        val out = DoubleArray(3)
        colourLooks.forEach { look ->
            LutBaker.apply(LutBaker.Prepared(LookRecipes.of(look)!!), 1.0, 1.0, 1.0, out)
            assertTrue("$look turns clipped white ${out.toList()}", spread(out) < 0.004)
        }
    }

    @Test
    fun highlightsFadeSmoothlyIntoClippedWhite() {
        val a = DoubleArray(3)
        val b = DoubleArray(3)
        colourLooks.forEach { look ->
            val p = LutBaker.Prepared(LookRecipes.of(look)!!)
            var level = 0.90
            while (level < 1.0 - 1e-9) {
                val next = level + 0.01
                LutBaker.apply(p, 1.0, level + 0.04 * (1.0 - level), level, a)
                LutBaker.apply(p, 1.0, next + 0.04 * (1.0 - next), next, b)
                val jump = (0 until 3).maxOf { kotlin.math.abs(a[it] - b[it]) }
                assertTrue("$look jumps by $jump between $level and $next", jump < 0.03)
                level = next
            }
        }
    }

    @Test
    fun saturatedBrightColoursStillTakeTheLook() {
        val graded = DoubleArray(3)
        val natural = DoubleArray(3)
        listOf(Look.COOL, Look.WARM_FILM, Look.TUNGSTEN_CINEMA).forEach { look ->
            LutBaker.apply(LutBaker.Prepared(LookRecipes.of(look)!!), 1.0, 0.25, 0.2, graded)
            LutBaker.apply(LutBaker.Prepared(LookRecipe()), 1.0, 0.25, 0.2, natural)
            val change = (0 until 3).maxOf { kotlin.math.abs(graded[it] - natural[it]) }
            assertTrue("$look leaves a bright red unchanged ($change)", change > 0.02)
        }
    }
}
