package com.presetcam.domain.look

import com.presetcam.domain.Look
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot

/**
 * R13: skin keeps its tone under every colour look, for every complexion. The ten swatches of the
 * Monk Skin Tone scale go through each look's LUT stage (the CPU twin of the shader, trilinear
 * lookups included) at 100% and at 150%; skin's hue may turn at most [LutBaker.SKIN_MAX_HUE] degrees
 * and keep [LutBaker.SKIN_CHROMA_MIN]..[LutBaker.SKIN_CHROMA_MAX] of its colour. Above 100% skin is
 * held at the designed look (L22 decision: pushing a look never pushes faces further).
 */
class MonkSkinTest {
    /** Monk Skin Tone scale, MST-1 (lightest) to MST-10 (deepest). */
    private val monk = listOf("f6ede4", "f3e7db", "f7ead0", "eadaba", "d7bd96", "a07e56", "825c43", "604134", "3a312a", "292420")

    /** Looks that promise skin protection: colour looks at or above the rule's minimum (Flat and Bleach bypass desaturate by design). */
    private val protecting: List<Look> = Look.entries.filter { look ->
        val recipe = LookRecipes.of(look) ?: return@filter false
        recipe.mono == null && recipe.skin >= LookSkinRule.MIN_WHEN_HUE_SHIFTS
    }

    private fun rgb(hex: String) = floatArrayOf(
        hex.substring(0, 2).toInt(16) / 255f,
        hex.substring(2, 4).toInt(16) / 255f,
        hex.substring(4, 6).toInt(16) / 255f,
    )

    private fun lab(c: FloatArray): DoubleArray = DoubleArray(3).also {
        LookColor.linearToOklab(LookColor.srgbDecode(c[0].toDouble()), LookColor.srgbDecode(c[1].toDouble()), LookColor.srgbDecode(c[2].toDouble()), it)
    }

    @Test
    fun everyComplexionIsInsideTheSkinMask() {
        monk.forEach { hex ->
            val l = lab(rgb(hex))
            val w = LutBaker.skinWeight(l[0], hypot(l[1], l[2]), LookColor.hueDegrees(l[1], l[2]))
            assertTrue("MST $hex skin weight $w", w > 0.95)
        }
    }

    @Test
    fun skinStaysInsideTheSpecUnderEveryLookAtFullAndPushedStrength() {
        assertTrue("looks to check", protecting.size >= 10)
        val failures = mutableListOf<String>()
        protecting.forEach { look ->
            listOf(1f, 1.5f).forEach { strength ->
                monk.forEach { hex ->
                    val src = rgb(hex)
                    val out = FloatArray(3)
                    LookLuts.grade(look, strength, src[0], src[1], src[2], out)
                    val a = lab(src)
                    val b = lab(out)
                    val ca = hypot(a[1], a[2])
                    val cb = hypot(b[1], b[2])
                    val label = "$look ${(strength * 100).toInt()}% MST $hex"
                    if (ca >= COLOURED) {
                        val dh = abs(((LookColor.hueDegrees(b[1], b[2]) - LookColor.hueDegrees(a[1], a[2]) + 540.0) % 360.0) - 180.0)
                        val ratio = cb / ca
                        // Near white the gamut itself takes colour away (highlight roll-off), not the look.
                        val floor = if (b[0] > NEAR_WHITE) 0.0 else LutBaker.SKIN_CHROMA_MIN - INTERPOLATION_RATIO
                        // Near white the gamut leaves almost no colour, so the hue of what is left cannot be seen.
                        val hueVisible = !(b[0] > NEAR_WHITE && cb < COLOURED)
                        if (hueVisible && dh > LutBaker.SKIN_MAX_HUE + INTERPOLATION_DEG) failures += "$label hue turns ${"%.1f".format(dh)}° [${corners(look, src)}]"
                        if (ratio < floor || ratio > LutBaker.SKIN_CHROMA_MAX + INTERPOLATION_RATIO) {
                            failures += "$label colour ${"%.2f".format(ratio)}x"
                        }
                    } else {
                        // Very light and very deep skin carry little colour: the look must not add a
                        // cast. Losing colour towards neutral is not a cast.
                        val cast = if (cb <= ca) 0.0 else hypot(b[1] - a[1], b[2] - a[2])
                        if (cast > if (a[0] < DEEP_SKIN) MAX_DEEP_CAST else MAX_CAST) failures += "$label adds a cast of ${"%.3f".format(cast)}"
                    }
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    /** The eight lattice points a colour is read from: protection weight, source hue and baked hue (for failure reports). */
    private fun corners(look: Look, src: FloatArray): String {
        val lut = LookLuts.lut(look) ?: return ""
        val n = LookLuts.SIZE
        val base = IntArray(3) { floor(src[it] * (n - 1)).toInt().coerceIn(0, n - 2) }
        val parts = ArrayList<String>()
        for (k in 0 until 8) {
            val ri = base[0] + (k and 1)
            val gi = base[1] + ((k shr 1) and 1)
            val bi = base[2] + ((k shr 2) and 1)
            val source = lab(floatArrayOf(ri / (n - 1f), gi / (n - 1f), bi / (n - 1f)))
            val at = ((bi * n + gi) * n + ri) * 3
            val baked = lab(floatArrayOf(lut[at], lut[at + 1], lut[at + 2]))
            val h = LookColor.hueDegrees(source[1], source[2])
            val w = LutBaker.skinWeight(source[0], hypot(source[1], source[2]), h)
            parts += "w${"%.2f".format(w)} ${"%.0f".format(h)}>${"%.0f".format(LookColor.hueDegrees(baked[1], baked[2]))}"
        }
        return parts.joinToString(" | ")
    }

    private companion object {
        /** OKLab chroma from which skin's hue is meaningful. */
        const val COLOURED = 0.03
        /** Trilinear lookups between 33 grid points blur the clamp's edge by about this much. */
        const val INTERPOLATION_DEG = 1.5
        const val INTERPOLATION_RATIO = 0.04
        /**
         * Largest a/b move allowed on nearly neutral skin: under one just-noticeable step (about 0.02 in
         * OKLab). The lattice point next to such skin is a plain grey, which the skin gate leaves out on
         * purpose, and the lookup blends the two.
         */
        const val MAX_CAST = 0.015
        /**
         * Deepest skin (MST 10) sits where a look's shadow toning is strongest and its lattice neighbours are
         * plain greys, which carry the designed tint on purpose: a little more cast is the look, not a leak.
         */
        const val DEEP_SKIN = 0.35
        const val MAX_DEEP_CAST = 0.03
        /** OKLab lightness above which the output sits at the gamut's white end. */
        const val NEAR_WHITE = 0.95
    }
}
