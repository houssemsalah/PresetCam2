package com.presetcam.ui.halo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModeFitTest {
    private val widths = listOf(50f, 52f, 30f) // Video, Photo, Pro

    @Test
    fun `room to spare keeps the normal padding and size`() {
        val fit = ModeFit.fit(widths, maxWidth = 400f, gap = 1f, pad = 14f, tightPad = 12f, minWidth = 56f, minScale = 0.8f)
        assertFalse(fit.tight)
        assertEquals(1f, fit.scale, 0f)
    }

    @Test
    fun `a short label counts at the pill's minimum width`() {
        // 78 + 80 + 58 (not 30 + 28) + 2 gaps.
        assertEquals(218f, ModeFit.total(widths, 1f, pad = 14f, minWidth = 58f, gap = 1f), 0.01f)
    }

    @Test
    fun `a narrow row tightens, then shrinks the labels until they fit`() {
        val fit = ModeFit.fit(widths, maxWidth = 190f, gap = 1f, pad = 14f, tightPad = 12f, minWidth = 56f, minScale = 0.5f)
        assertTrue(fit.tight)
        assertTrue(fit.scale < 1f)
        assertTrue(ModeFit.total(widths, fit.scale, 12f, 56f, 1f) <= 190f)
    }

    @Test
    fun `labels never shrink past the floor`() {
        val fit = ModeFit.fit(widths, maxWidth = 50f, gap = 1f, pad = 14f, tightPad = 12f, minWidth = 56f, minScale = 0.8f)
        assertEquals(0.8f, fit.scale, 0.001f)
    }
}
