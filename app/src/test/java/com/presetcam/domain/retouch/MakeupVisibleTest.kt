package com.presetcam.domain.retouch

import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.PortraitFixture.SIZE
import com.presetcam.domain.retouch.PortraitFixture.contours
import com.presetcam.domain.retouch.PortraitFixture.portrait
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Regression for the 1.23.24 review (ledger T2): "Makeup weak, 1.2 levels average change".
 * Colour differences are OKLab distances x100, where about 2 is the smallest step people see.
 * On 1.23.27 a natural lip moved 2.3 at the default 45 and 5.0 at 100, a rosy lip 1.2 and 2.6,
 * and the blush peaked at 0.8 and 1.7: Makeup was there but invisible.
 */
class MakeupVisibleTest {
    private val c = contours()
    private val oval = PortraitFixture.ovalMask()

    /** Natural lips measured on the self-test portrait, and a rosier lip. */
    private val natural = floatArrayOf(216 / 255f, 179 / 255f, 161 / 255f)
    private val rosy = floatArrayOf(168 / 255f, 96 / 255f, 96 / 255f)

    private fun lab(img: RgbImage, i: Int): FloatArray = FloatArray(3).also {
        ColorMath.linearToOklab(ColorMath.srgbToLinearExact(img.r.values[i]), ColorMath.srgbToLinearExact(img.g.values[i]), ColorMath.srgbToLinearExact(img.b.values[i]), it)
    }

    private fun de(a: RgbImage, b: RgbImage, i: Int): Float {
        val p = lab(a, i)
        val q = lab(b, i)
        return 100f * sqrt((p[0] - q[0]) * (p[0] - q[0]) + (p[1] - q[1]) * (p[1] - q[1]) + (p[2] - q[2]) * (p[2] - q[2]))
    }

    private fun lipCore(x: Int, y: Int) = x in 180..220 && (y in 293..298 || y in 318..322)

    private fun mean(a: RgbImage, b: RgbImage, inside: (Int, Int) -> Boolean): Float {
        var s = 0f
        var n = 0
        for (y in 0 until SIZE) for (x in 0 until SIZE) if (inside(x, y)) { s += de(a, b, y * SIZE + x); n++ }
        return s / n
    }

    private fun made(lip: FloatArray, amount: Float, edit: (RgbImage) -> Unit = {}): Pair<RgbImage, RgbImage> {
        val before = portrait(lipColour = lip).also(edit)
        val after = RgbImage(before.r.copy(), before.g.copy(), before.b.copy())
        Makeup.apply(after, c, oval, amount)
        return before to after
    }

    @Test
    fun lipsShowAtTheDefaultAndReadAsMadeUpAtFull() {
        for ((name, lip, atDefault, atFull) in listOf(Quad("natural", natural, 6f, 11f), Quad("rosy", rosy, 3.5f, 6.5f))) {
            val (b45, a45) = made(lip, 0.45f)
            val (b100, a100) = made(lip, 1f)
            val d45 = mean(b45, a45, ::lipCore)
            val d100 = mean(b100, a100, ::lipCore)
            assertTrue("$name lips at 45 moved $d45 (1.23.27: 2.3 natural, 1.2 rosy)", d45 >= atDefault)
            assertTrue("$name lips at 100 moved $d100 (1.23.27: 5.0 natural, 2.6 rosy)", d100 >= atFull)
            assertTrue("$name lips at 100 moved $d100: a mask, not makeup", d100 <= 22f)
            assertTrue("$name: 100 is stronger than 45", d100 > d45 * 1.3f)
        }
    }

    @Test
    fun lipLinesKeepTheirTexture() {
        val (before, after) = made(natural, 1f)
        fun spread(img: RgbImage): Float {
            val l = (180..220).map { x -> lab(img, 295 * SIZE + x)[0] }
            val m = l.average().toFloat()
            return sqrt(l.map { (it - m) * (it - m) }.average().toFloat())
        }
        val ratio = spread(after) / spread(before)
        assertTrue("lip texture kept: lightness spread $ratio of before", ratio in 0.8f..1.25f)
    }

    @Test
    fun brightWellLitLipsAreStillTinted() {
        // Bright lips (luma 0.80): 1.23.27 treated them as teeth and cut the tint by more than half.
        val bright = floatArrayOf(240 / 255f, 200 / 255f, 188 / 255f)
        val (before, after) = made(bright, 0.45f)
        val d = mean(before, after, ::lipCore)
        assertTrue("bright lips at 45 moved $d", d >= 5f)
    }

    @Test
    fun teethAndGlossInsideTheLipOutlineKeepTheirColour() {
        // A bright neutral tooth edge and a gloss highlight that fall inside the lip outline.
        val tooth = { x: Int, y: Int -> x in 196..204 && y in 299..300 }
        val gloss = { x: Int, y: Int -> x in 206..210 && y in 319..320 }
        val (before, after) = made(natural, 1f) { img ->
            for (y in 0 until SIZE) for (x in 0 until SIZE) {
                val i = y * SIZE + x
                if (tooth(x, y)) { img.r.values[i] = 0.95f; img.g.values[i] = 0.93f; img.b.values[i] = 0.89f }
                if (gloss(x, y)) { img.r.values[i] = 0.99f; img.g.values[i] = 0.93f; img.b.values[i] = 0.92f }
            }
        }
        val dTooth = mean(before, after, tooth)
        val dLip = mean(before, after, ::lipCore)
        assertTrue("tooth moved $dTooth while lips moved $dLip", dTooth < dLip * 0.25f)
        var glossL = 0f
        var lipL = 0f
        for (x in 206..210) glossL = max(glossL, lab(after, 319 * SIZE + x)[0])
        lipL = lab(after, 320 * SIZE + 190)[0]
        assertTrue("gloss stays the brightest point on the lip: $glossL vs $lipL", glossL > lipL + 0.1f)
    }

    @Test
    fun blushShowsAtTheDefaultWithoutAPaintedPatch() {
        fun peak(amount: Float): Float {
            val (before, after) = made(natural, amount)
            var p = 0f
            for (y in 200 until 290) for (x in 90 until 310) if (!(y in 285..330 && x in 155..245)) p = max(p, de(before, after, y * SIZE + x))
            return p
        }
        val d45 = peak(0.45f)
        val d100 = peak(1f)
        assertTrue("blush peak at 45: $d45 (1.23.27: 0.8)", d45 >= 2.3f)
        assertTrue("blush peak at 100: $d100 (1.23.27: 1.7)", d100 in 3.5f..7f)
    }

    @Test
    fun eyesNoseAndBackgroundStayUntouched() {
        val (before, after) = made(natural, 1f)
        val eyes = Plane(SIZE, SIZE).also { Raster.fillPolygon(it, c.leftEyePolygon(), 1f); Raster.fillPolygon(it, c.rightEyePolygon(), 1f) }
        // The lash line darkens the upper lid edge, not the eye itself.
        val inner = { x: Int, y: Int -> eyes.values[y * SIZE + x] > 0f && y >= 172 }
        assertTrue("eyes", mean(before, after, inner) < 0.5f)
        assertTrue("nose bridge", mean(before, after) { x, y -> x in 195..205 && y in 200..240 } < 0.5f)
        assertTrue("background", mean(before, after) { x, _ -> x < 40 } == 0f)
    }

    private data class Quad(val name: String, val lip: FloatArray, val atDefault: Float, val atFull: Float)
}
