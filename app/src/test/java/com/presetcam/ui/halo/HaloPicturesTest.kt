package com.presetcam.ui.halo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HaloPicturesTest {
    private val source = SourceFrame<String>()

    @Test
    fun `a plain frame is kept while a look is on`() {
        assertEquals("plain", source.offer("plain", 0, graded = false, monochrome = false))
        assertEquals("plain", source.offer("teal", 1_500, graded = true, monochrome = false))
        assertEquals("plain again", source.offer("plain again", 3_000, graded = false, monochrome = false))
    }

    @Test
    fun `an old plain frame gives way so the pictures follow the scene`() {
        source.offer("plain", 0, graded = false, monochrome = false)
        assertEquals("teal", source.offer("teal", SourceFrame.KEEP_MS + 1, graded = true, monochrome = false))
    }

    @Test
    fun `a black and white frame is never used`() {
        assertNull(source.offer("grey", 0, graded = true, monochrome = true))
        source.offer("plain", 10, graded = false, monochrome = false)
        assertEquals("plain", source.offer("grey", SourceFrame.KEEP_MS * 3, graded = true, monochrome = true))
    }

    @Test
    fun `the ambient light keeps a flat colour's hue and smooths an edge`() {
        val grey = IntArray(36 * 48) { 0xFF808080.toInt() }
        assertTrue(AmbientLight.soften(grey, 36, 48).all { it == 0xFF808080.toInt() })
        val split = IntArray(36 * 48) { if (it % 36 < 18) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        val soft = AmbientLight.soften(split, 36, 48)
        val middle = soft[24 * 36 + 18] and 0xFF
        assertTrue("edge is $middle", middle in 90..190)
    }
}
