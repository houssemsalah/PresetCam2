package com.presetcam.domain.look

import com.presetcam.domain.Look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CubeLutTest {
    private val n = 9

    @Test
    fun `flat then the inverse LUT gives back the original colour`() {
        val flat = LutBaker.Prepared(requireNotNull(LookRecipes.of(Look.FLAT_LOG)))
        val inverse = CubeLut.inverse(requireNotNull(LookRecipes.of(Look.FLAT_LOG)), 33)
        val graded = DoubleArray(3)
        val back = FloatArray(3)
        var worst = 0f
        // Mid-range colours, where Flat is fully invertible (no clipping at either end).
        for (r in listOf(0.2, 0.45, 0.7)) for (g in listOf(0.25, 0.5, 0.75)) for (b in listOf(0.2, 0.5, 0.8)) {
            LutBaker.apply(flat, r, g, b, graded)
            LutBaker.sample(inverse, 33, graded[0].toFloat(), graded[1].toFloat(), graded[2].toFloat(), back)
            worst = maxOf(worst, abs(back[0] - r.toFloat()), abs(back[1] - g.toFloat()), abs(back[2] - b.toFloat()))
        }
        assertTrue("round trip error $worst", worst < 0.02f)
    }

    @Test
    fun `the cube text has the header and one line per grid point`() {
        val text = CubeLut.write("t", n, CubeLut.inverse(requireNotNull(LookRecipes.of(Look.FLAT_LOG)), n))
        val lines = text.trimEnd().lines()
        assertTrue(lines.any { it == "LUT_3D_SIZE $n" })
        val data = lines.filter { it.isNotEmpty() && (it[0].isDigit() || it[0] == '-') }
        assertEquals(n * n * n, data.size)
        data.forEach { line -> assertEquals(3, line.split(' ').size) }
    }

    @Test
    fun `an identity recipe inverts to the identity`() {
        val lut = CubeLut.inverse(LookRecipe(), n)
        val step = 1f / (n - 1)
        var i = 0
        for (b in 0 until n) for (g in 0 until n) for (r in 0 until n) {
            assertEquals(r * step, lut[i++], 0.01f)
            assertEquals(g * step, lut[i++], 0.01f)
            assertEquals(b * step, lut[i++], 0.01f)
        }
    }
}
