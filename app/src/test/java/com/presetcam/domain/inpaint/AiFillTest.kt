package com.presetcam.domain.inpaint

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiFillTest {
    @Test
    fun `only commercially licensed models are listed`() {
        val allowed = setOf("MIT", "Apache-2.0", "BSD-2-Clause", "BSD-3-Clause")
        AiFillModel.entries.forEach { assertTrue("${it.id} has ${it.licence}", it.licence in allowed) }
    }

    @Test
    fun `window is square, holds the hole and stays in the image`() {
        val w = AiFill.window(IntRect(900, 40, 980, 120), 1000, 700, AiFillModel.MI_GAN_512)
        assertEquals(w.rect.width, w.rect.height)
        assertTrue(w.rect.left <= 900 && w.rect.right >= 980 && w.rect.top <= 40 && w.rect.bottom >= 120)
        assertTrue(w.rect.right <= 1000 && w.rect.left >= 0 && w.rect.top >= 0)
    }

    @Test
    fun `mi-gan input marks the hole and zeroes its colours`() {
        val img = InpaintImage(64, 64)
        for (y in 0 until 64) for (x in 0 until 64) img.set(x, y, 1f, 0f, 0.5f)
        val hole = HoleMask.disc(64, 64, 32f, 32f, 8f)
        val window = AiFillWindow(IntRect(0, 0, 64, 64), 32)
        val t = AiFill.prepare(img, hole, window, AiFillModel.MI_GAN_512).single()
        val plane = 32 * 32
        assertEquals(4 * plane, t.size)
        val corner = 0
        val centre = 16 * 32 + 16
        assertEquals(0.5f, t[corner], 1e-6f) // known: 1 − 0.5
        assertEquals(1f, t[plane + corner], 1e-6f) // red 1 → +1
        assertEquals(-1f, t[2 * plane + corner], 1e-6f) // green 0 → −1
        assertEquals(-0.5f, t[centre], 1e-6f) // hole: 0 − 0.5
        assertEquals(0f, t[plane + centre], 1e-6f)
    }

    @Test
    fun `lama input has image and hole mask planes`() {
        val img = InpaintImage(32, 32)
        val hole = HoleMask.disc(32, 32, 16f, 16f, 4f)
        val ins = AiFill.prepare(img, hole, AiFillWindow(IntRect(0, 0, 32, 32), 32), AiFillModel.LAMA_DILATED_512)
        assertEquals(2, ins.size)
        assertEquals(1f, ins[1][16 * 32 + 16], 0f)
        assertEquals(0f, ins[1][0], 0f)
    }

    @Test
    fun `guide places the model output inside the window only`() {
        val img = InpaintImage(40, 40)
        val window = AiFillWindow(IntRect(10, 10, 30, 30), 8)
        val out = FloatArray(3 * 64) { 1f } // white in −1..1
        val g = AiFill.guide(img, out, window, AiFillModel.MI_GAN_512)
        assertEquals(1f, g.r(20, 20), 1e-5f)
        assertEquals(0f, g.r(5, 5), 0f)
    }
}
