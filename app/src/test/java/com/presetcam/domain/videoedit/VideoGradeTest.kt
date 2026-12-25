package com.presetcam.domain.videoedit

import com.presetcam.domain.Look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class VideoGradeTest {
    private fun rgb(c: Int) = Triple((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)

    private fun graded(grade: VideoGrade, r: Int, g: Int, b: Int): Triple<Int, Int, Int> {
        val px = intArrayOf((0xFF shl 24) or (r shl 16) or (g shl 8) or b)
        VideoGradeBaker.grade(px, 1, 1, grade)
        return rgb(px[0])
    }

    @Test
    fun `no grade bakes an identity cube`() {
        val cube = VideoGradeBaker.cube(VideoGrade.NONE, size = 9)
        for (r in 0 until 9) for (g in 0 until 9) for (b in 0 until 9) {
            val (cr, cg, cb) = rgb(cube[r][g][b])
            assertEquals((r * 255f / 8f + 0.5f).toInt(), cr)
            assertEquals((g * 255f / 8f + 0.5f).toInt(), cg)
            assertEquals((b * 255f / 8f + 0.5f).toInt(), cb)
            assertEquals(0xFF, (cube[r][g][b] ushr 24))
        }
    }

    @Test
    fun `exposure up brightens a mid grey and keeps it neutral`() {
        val (r, g, b) = graded(VideoGrade(exposure = 0.5f), 118, 118, 118)
        assertTrue("brighter ($r)", r > 140)
        assertTrue(abs(r - g) <= 1 && abs(g - b) <= 1)
        val (dr, _, _) = graded(VideoGrade(exposure = -0.5f), 118, 118, 118)
        assertTrue("darker ($dr)", dr < 100)
    }

    @Test
    fun `exposure keeps white from turning grey and black from lifting`() {
        assertEquals(255, graded(VideoGrade(exposure = 1f), 255, 255, 255).first)
        assertEquals(0, graded(VideoGrade(exposure = 1f), 0, 0, 0).first)
    }

    @Test
    fun `contrast and blacks move the tones the right way`() {
        val darkUp = graded(VideoGrade(contrast = 1f), 60, 60, 60).first
        val lightUp = graded(VideoGrade(contrast = 1f), 200, 200, 200).first
        assertTrue("shadows deeper ($darkUp)", darkUp < 60)
        assertTrue("lights brighter ($lightUp)", lightUp > 200)
        assertTrue(graded(VideoGrade(blacks = 1f), 10, 10, 10).first > 10)
        assertTrue(graded(VideoGrade(shadows = 1f), 40, 40, 40).first > 40)
        assertTrue(graded(VideoGrade(highlights = -1f), 220, 220, 220).first < 220)
    }

    @Test
    fun `warmth warms and saturation minus one makes grey`() {
        val (r, _, b) = graded(VideoGrade(warmth = 1f), 128, 128, 128)
        assertTrue("warmer: r $r b $b", r > b + 8)
        val (gr, gg, gb) = graded(VideoGrade(saturation = -1f), 40, 120, 200)
        assertTrue(abs(gr - gg) <= 2 && abs(gg - gb) <= 2)
    }

    @Test
    fun `a look changes the picture and its strength scales it`() {
        val plain = Triple(150, 120, 100)
        val full = graded(VideoGrade(look = Look.TEAL_ORANGE), 150, 120, 100)
        val half = graded(VideoGrade(look = Look.TEAL_ORANGE, strength = 0.5f), 150, 120, 100)
        fun dist(a: Triple<Int, Int, Int>, b: Triple<Int, Int, Int>) = abs(a.first - b.first) + abs(a.second - b.second) + abs(a.third - b.third)
        assertTrue("look shows (${dist(plain, full)})", dist(plain, full) > 6)
        assertTrue("half is nearer the original", dist(plain, half) < dist(plain, full))
    }

    @Test
    fun `identity and summary`() {
        assertTrue(VideoGrade(look = Look.NATURAL).isIdentity)
        assertFalse(VideoGrade(look = Look.WARM_FILM).isIdentity)
        assertEquals(listOf("Warm film", "light", "colour"), VideoGrade(look = Look.WARM_FILM, exposure = 0.2f, tint = 0.1f).summary())
        val edit = QuickVideoEdit(10_000, grade = VideoGrade(look = Look.WARM_FILM), aspect = VideoAspect.SQUARE)
        assertTrue(edit.changed)
        assertEquals("Cropped 1:1, Warm film", edit.summary())
        assertFalse(edit.reset().changed)
    }
}
