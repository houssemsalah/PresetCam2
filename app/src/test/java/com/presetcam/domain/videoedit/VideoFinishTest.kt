package com.presetcam.domain.videoedit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoFinishTest {
    @Test
    fun `no detail tool means no shader work`() {
        assertEquals(VideoFinish.Uniforms.OFF, VideoFinish.uniforms(VideoGrade.NONE))
        assertFalse(VideoFinish.uniforms(VideoGrade(exposure = 0.5f)).active)
    }

    @Test
    fun `detail tools keep the LUT out but still count as an edit`() {
        val g = VideoGrade(sharpen = 0.4f)
        assertTrue(g.lutIdentity)
        assertFalse(g.isIdentity)
        assertTrue(g.detailOn)
        val edit = QuickVideoEdit(10_000, grade = g)
        assertTrue(edit.changed)
        assertEquals("Detail", edit.summary())
    }

    @Test
    fun `slider ends match the photo editor`() {
        assertEquals(-1.6f, VideoFinish.uniforms(VideoGrade(vignette = -1f)).vignetteStops, 1e-6f)
        assertEquals(1.0f, VideoFinish.uniforms(VideoGrade(vignette = 1f)).vignetteStops, 1e-6f)
        assertEquals(VideoFinish.SHARPEN_MAX, VideoFinish.uniforms(VideoGrade(sharpen = 1f)).sharpen, 1e-6f)
        assertEquals(VideoFinish.GRAIN_MAX * 0.5f, VideoFinish.uniforms(VideoGrade(grain = 0.5f)).grain, 1e-6f)
        // Out-of-range values are held to the slider's range.
        assertEquals(VideoFinish.SHARPEN_MAX, VideoFinish.uniforms(VideoGrade(sharpen = 3f)).sharpen, 1e-6f)
    }

    @Test
    fun `grain is sized against the short side and changes every frame`() {
        val (x, y) = VideoFinish.grainCells(1920, 1080)
        assertEquals(VideoFinish.GRAIN_CELLS_SHORT_SIDE, y, 1e-3f)
        assertEquals(1600f, x, 0.5f)
        val (px, py) = VideoFinish.grainCells(1080, 1920)
        assertEquals(VideoFinish.GRAIN_CELLS_SHORT_SIDE, px, 1e-3f)
        assertEquals(1600f, py, 0.5f)
        val seeds = (0 until 30).map { VideoFinish.seed(it * 33_334L) }
        for (i in 1 until seeds.size) assertNotEquals(seeds[i - 1], seeds[i])
        assertTrue(seeds.all { it in 0f..96f })
        assertTrue(VideoFinish.seed(-5_000_000L) in 0f..96f)
    }

    @Test
    fun `brightness lifts the midtones and keeps black and white`() {
        val px = intArrayOf(0xFF000000.toInt(), 0xFF808080.toInt(), 0xFFFFFFFF.toInt())
        VideoGradeBaker.grade(px, 3, 1, VideoGrade(brightness = 0.6f))
        assertEquals(0, px[0] and 0xFF)
        assertTrue("mid grey lighter (${px[1] and 0xFF})", (px[1] and 0xFF) > 0x80 + 10)
        assertEquals(0xFF, px[2] and 0xFF)
        assertTrue(VideoGrade(brightness = 0.2f).lightOn)
    }
}
