package com.presetcam.domain.videoedit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickVideoEditTest {

    private val clip = QuickVideoEdit(durationMs = 20_000L)

    @Test
    fun `a fresh edit changes nothing and keeps the whole video`() {
        assertFalse(clip.changed)
        assertEquals(20_000L, clip.outputMs)
    }

    @Test
    fun `the trim handles never cross or leave the video`() {
        val e = clip.withStart(5_000L).withEnd(4_000L)
        assertEquals(5_000L, e.startMs)
        assertEquals(5_500L, e.endMs)
        assertEquals(0L, clip.withStart(-50L).startMs)
        assertEquals(20_000L, clip.withEnd(99_000L).endMs)
        assertEquals(19_500L, clip.withStart(25_000L).startMs)
    }

    @Test
    fun `speed changes the saved length and snaps to the offered speeds`() {
        val e = clip.withStart(2_000L).withEnd(12_000L).withSpeed(2.1f)
        assertEquals(2f, e.speed)
        assertEquals(5_000L, e.outputMs)
        assertEquals(40_000L, clip.withSpeed(0.5f).outputMs)
    }

    @Test
    fun `rotation goes round in quarter turns`() {
        assertEquals(90, clip.rotated().rotation)
        assertEquals(0, clip.rotated().rotated().rotated().rotated().rotation)
    }

    @Test
    fun `the summary names every change`() {
        val e = clip.withEnd(10_000L).withSpeed(2f).copy(muted = true).rotated()
        assertTrue(e.changed)
        assertEquals("Trimmed, 2x, no sound, rotated", e.summary())
        assertEquals("0.5x", QuickVideoEdit.speedLabel(0.5f))
        assertEquals("1.5x", QuickVideoEdit.speedLabel(1.5f))
        assertEquals("0.25x", QuickVideoEdit.speedLabel(0.25f))
    }

    @Test
    fun `short times read to a tenth of a second`() {
        assertEquals("0:07.4", QuickVideoEdit.clock(7_450L))
        assertEquals("1:05", QuickVideoEdit.clock(65_000L))
    }

    @Test
    fun `a one second video can still be trimmed`() {
        val short = QuickVideoEdit(1_000L).withStart(900L)
        assertEquals(500L, short.startMs)
    }
}
