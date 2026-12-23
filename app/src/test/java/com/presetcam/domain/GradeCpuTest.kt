package com.presetcam.domain

import com.presetcam.domain.look.LookLuts
import com.presetcam.domain.look.LutBaker
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/**
 * R23: photos with a colour look saved the LUT atlas instead of the picture. These tests lock the
 * CPU reference of the shader (also the fallback renderer) and the resemblance check that rejects
 * an output that is not the photo.
 */
class GradeCpuTest {
    private val width = 192
    private val height = 144

    /** A photo-like scene: sky gradient, dark disc, skin patch, foliage and a striped facade. */
    private fun scene(): IntArray = IntArray(width * height) { i ->
        val x = i % width
        val y = i / width
        val fx = x / width.toFloat()
        val fy = y / height.toFloat()
        var r = 0.35f + 0.4f * (1f - fy)
        var g = 0.45f + 0.35f * (1f - fy)
        var b = 0.75f + 0.2f * (1f - fy)
        if (fy > 0.55f) { r = 0.22f; g = 0.42f + 0.1f * sin(fx * 40f); b = 0.18f }
        if (hypot(fx - 0.3f, fy - 0.35f) < 0.12f) { r = 0.05f; g = 0.05f; b = 0.07f }
        if (abs(fx - 0.7f) < 0.08f && abs(fy - 0.4f) < 0.12f) { r = 0.82f; g = 0.6f; b = 0.5f }
        if (fx > 0.85f && fy < 0.55f) { val s = if ((y / 6) % 2 == 0) 0.85f else 0.3f; r = s; g = s; b = s }
        argb(r, g, b)
    }

    private fun argb(r: Float, g: Float, b: Float): Int =
        (0xFF shl 24) or (to8(r) shl 16) or (to8(g) shl 8) or to8(b)

    private fun to8(v: Float) = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()

    private fun thumb(pixels: IntArray, w: Int, h: Int): FloatArray =
        ImageResemblance.thumbnail(w, h) { x, y -> pixels[y * w + x] }

    private fun graded(grade: GradeParams): IntArray =
        scene().also { GradeCpu.apply(it, width, height, 0, height, grade, 7.31f) }

    @Test
    fun everyLookAtEveryStrengthStillShowsThePhoto() {
        val source = thumb(scene(), width, height)
        for (look in Look.entries) for (strength in listOf(0f, 1f, 1.5f)) {
            val grade = GradeParams.combine(look, FilterSettings(intensity = strength), protectSkin = true)
            val out = thumb(graded(grade), width, height)
            val r = ImageResemblance.correlation(source, out)
            // A black-and-white colour filter remaps luminance on purpose (red darkens blue sky).
            val floor = if (grade.monochrome) ImageResemblance.MIN_CORRELATION else 0.8f
            assertTrue("$look at ${(strength * 100).toInt()}%: correlation $r", r != null && r > floor)
            assertTrue("$look at ${(strength * 100).toInt()}% rejected", ImageResemblance.resembles(source, out))
        }
    }

    @Test
    fun theLutAtlasIsRejectedAsNotThePhoto() {
        val source = thumb(scene(), width, height)
        val n = LookLuts.SIZE
        for (look in Look.entries.filter { LookLuts.has(it) }) {
            val atlas = requireNotNull(LookLuts.atlas(look))
            val w = n * n
            val pixels = IntArray(w * n) { i ->
                (0xFF shl 24) or ((atlas[i * 4].toInt() and 0xFF) shl 16) or
                    ((atlas[i * 4 + 1].toInt() and 0xFF) shl 8) or (atlas[i * 4 + 2].toInt() and 0xFF)
            }
            assertFalse("$look atlas accepted as the photo", ImageResemblance.resembles(source, thumb(pixels, w, n)))
        }
    }

    @Test
    fun aBlackFrameIsRejectedAndAFlatSourceMayStayFlat() {
        val source = thumb(scene(), width, height)
        val black = FloatArray(source.size)
        assertFalse(ImageResemblance.resembles(source, black))
        val wall = FloatArray(source.size) { 0.5f }
        val wallGraded = FloatArray(source.size) { 0.55f + if (it % 2 == 0) 0.01f else -0.01f }
        assertTrue(ImageResemblance.resembles(wall, wallGraded))
        assertFalse(ImageResemblance.resembles(wall, source))
    }

    @Test
    fun identityGradeLeavesPixelsUnchanged() {
        val before = scene()
        val after = graded(GradeParams.IDENTITY)
        assertArrayEquals(before, after)
    }

    @Test
    fun lutStageMatchesTheLookLutTwin() {
        val look = Look.GOLDEN
        val grade = GradeParams.combine(look, FilterSettings(), protectSkin = false).copy(
            gains = Rgb(1f, 1f, 1f), saturation = 1f, vibrance = 0f, split = 0f, grain = 0f,
        )
        val rgb = floatArrayOf(0.4f, 0.5f, 0.3f)
        val expected = FloatArray(3)
        LookLuts.grade(look, grade.lutStrength, rgb[0], rgb[1], rgb[2], expected)
        GradeCpu.shade(grade, width, height, 7.31f, rgb, 0, 0)
        for (c in 0 until 3) assertEquals(expected[c], rgb[c], 1e-5f)
    }

    @Test
    fun stripsGiveTheSameResultAsOnePass() {
        val grade = GradeParams.combine(Look.TONED_MONO, FilterSettings(intensity = 1.2f), protectSkin = true)
        val whole = graded(grade)
        val strips = scene()
        val rows = 37
        var row = 0
        while (row < height) {
            val n = minOf(rows, height - row)
            val chunk = strips.copyOfRange(row * width, (row + n) * width)
            GradeCpu.apply(chunk, width, height, row, n, grade, 7.31f)
            chunk.copyInto(strips, row * width)
            row += n
        }
        assertArrayEquals(whole, strips)
    }

    @Test
    fun skinMaskMatchesTheLutBakersSkinGridOnSkin() {
        // A typical skin colour is inside the shader mask; a saturated blue is not.
        assertTrue(GradeCpu.skinMask(0.82f, 0.6f, 0.5f) > 0.5f)
        assertEquals(0f, GradeCpu.skinMask(0.1f, 0.2f, 0.9f), 1e-6f)
        assertTrue(LutBaker.SIZE == LookLuts.SIZE)
    }

    @Test
    fun ditherKeepsTheAverageOfASmoothAreaInBetweenTwoLevels() {
        // R-013: an even area graded to a level between two 8-bit steps averages to that level,
        // where plain rounding would band it to the nearer step.
        val w = 64
        val h = 64
        var checked = 0
        for (look in Look.entries) {
            val grade = GradeParams.combine(look, FilterSettings(intensity = 1f), protectSkin = false)
            if (grade.isIdentity || grade.grain > 0f) continue
            for (level in listOf(90, 140, 200)) {
                val c = (0xFF shl 24) or (level shl 16) or (level shl 8) or level
                val rgb = floatArrayOf(level / 255f, level / 255f, level / 255f)
                GradeCpu.shade(grade, w, h, 7.31f, rgb, 0, 0)
                val want = rgb[1] * 255f
                val frac = want - kotlin.math.floor(want)
                if (frac !in 0.25f..0.75f || want !in 2f..253f) continue
                val px = IntArray(w * h) { c }
                GradeCpu.apply(px, w, h, 0, h, grade, 7.31f)
                val mean = px.map { (it shr 8) and 0xFF }.average()
                assertEquals("$look at level $level", want.toDouble(), mean, 0.2)
                checked++
            }
        }
        assertTrue("No look landed between two levels to check", checked > 0)
    }
}
