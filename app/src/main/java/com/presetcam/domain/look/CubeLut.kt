package com.presetcam.domain.look

import com.presetcam.domain.Look
import java.util.Locale

/**
 * 3D LUTs in the Adobe/Resolve `.cube` text format (spec B-26), so footage shot with the Flat
 * look can be graded in any editor: the "Flat to standard" LUT undoes the Flat curve and colour
 * reduction and gives back the phone's normal (Natural) picture, as the starting point for a grade.
 *
 * Flat is PresetCam's own curve, not a camera Log profile; this LUT is its exact inverse within
 * the range Flat can produce (inputs outside that range are clamped to the nearest reachable colour).
 */
object CubeLut {
    const val SIZE: Int = 33
    private const val ITERATIONS: Int = 40
    private const val TOLERANCE: Double = 1e-6

    /** The `.cube` text that turns Flat footage back into the standard picture. */
    fun flatToStandard(n: Int = SIZE): String {
        val recipe = requireNotNull(LookRecipes.of(Look.FLAT_LOG)) { "Flat has no recipe" }
        return write("PresetCam Flat to standard", n, inverse(recipe, n))
    }

    /**
     * Inverts [recipe] on an [n]³ grid: for each target colour t, finds x with grade(x) = t by the
     * fixed-point step x ← x + (t − grade(x)), which converges for gentle, monotone grades like
     * Flat (slope well inside 0..2 everywhere). Layout as [LutBaker.bake].
     */
    fun inverse(recipe: LookRecipe, n: Int): FloatArray {
        val p = LutBaker.Prepared(recipe)
        val out = DoubleArray(3)
        val lut = FloatArray(n * n * n * 3)
        val step = 1.0 / (n - 1)
        var i = 0
        for (bi in 0 until n) for (gi in 0 until n) for (ri in 0 until n) {
            val t = doubleArrayOf(ri * step, gi * step, bi * step)
            val x = t.copyOf()
            for (k in 0 until ITERATIONS) {
                LutBaker.apply(p, x[0], x[1], x[2], out)
                var moved = 0.0
                for (ch in 0 until 3) {
                    val next = (x[ch] + (t[ch] - out[ch])).coerceIn(0.0, 1.0)
                    moved = maxOf(moved, kotlin.math.abs(next - x[ch]))
                    x[ch] = next
                }
                if (moved < TOLERANCE) break
            }
            lut[i++] = x[0].toFloat()
            lut[i++] = x[1].toFloat()
            lut[i++] = x[2].toFloat()
        }
        return lut
    }

    /** `.cube` text: red changes fastest, then green, then blue, matching [LutBaker]'s layout. */
    fun write(title: String, n: Int, lut: FloatArray): String {
        require(lut.size == n * n * n * 3) { "LUT size does not match $n³" }
        val sb = StringBuilder(n * n * n * 28)
        sb.append("TITLE \"").append(title.replace("\"", "'")).append("\"\n")
        sb.append("# Made by PresetCam. Input and output: display sRGB (Rec. 709 primaries), full range.\n")
        sb.append("LUT_3D_SIZE ").append(n).append('\n')
        sb.append("DOMAIN_MIN 0.0 0.0 0.0\nDOMAIN_MAX 1.0 1.0 1.0\n")
        for (i in 0 until n * n * n) {
            sb.append(String.format(Locale.US, "%.6f %.6f %.6f\n", lut[i * 3], lut[i * 3 + 1], lut[i * 3 + 2]))
        }
        return sb.toString()
    }
}
