package com.presetcam.domain.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExposureScopesTest {
    private fun grey(v: Int): Int = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    private fun argb(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun `ire maps black to 0 and white to 100`() {
        assertEquals(0f, ExposureScopes.ire(0), 0.001f)
        assertEquals(100f, ExposureScopes.ire(255), 0.001f)
        assertEquals(243, ExposureScopes.codeForIre(95))
        assertEquals(255, ExposureScopes.codeForIre(100))
    }

    @Test
    fun `zebras mark only pixels at or above the threshold`() {
        val pixels = intArrayOf(grey(100), grey(242), grey(243), grey(255))
        val mask = ExposureScopes.zebraMask(pixels, highIre = 95)
        assertEquals(listOf<Byte>(0, 0, 2, 2), mask.toList())
    }

    @Test
    fun `second zebra band marks skin range below the main band`() {
        val pixels = intArrayOf(grey(150), grey(180), grey(250))
        val mask = ExposureScopes.zebraMask(pixels, highIre = 95, lowIre = 70)
        assertEquals(listOf<Byte>(0, 1, 2), mask.toList())
    }

    @Test
    fun `zebras at 100 also flag a single clipped channel`() {
        val red = argb(255, 40, 40) // luma far below 100 IRE but the red channel is clipped
        assertEquals(listOf<Byte>(2), ExposureScopes.zebraMask(intArrayOf(red), highIre = 100).toList())
        assertEquals(listOf<Byte>(0), ExposureScopes.zebraMask(intArrayOf(red), highIre = 95).toList())
    }

    @Test
    fun `false colour bands follow the exposure scale`() {
        assertEquals(ExposureScopes.Band.CRUSHED, ExposureScopes.bandOf(3))
        assertEquals(ExposureScopes.Band.SHADOW, ExposureScopes.bandOf(15))
        assertEquals(ExposureScopes.Band.MIDDLE_GREY, ExposureScopes.bandOf(107)) // 42 IRE
        assertEquals(ExposureScopes.Band.SKIN, ExposureScopes.bandOf(145)) // 57 IRE
        assertEquals(ExposureScopes.Band.NEAR_CLIP, ExposureScopes.bandOf(240))
        assertEquals(ExposureScopes.Band.CLIPPED, ExposureScopes.bandOf(255))
        assertNull(ExposureScopes.bandOf(70)) // 27 IRE, plain grey
        assertEquals(ExposureScopes.Band.CLIPPED.argb, ExposureScopes.falseColour(grey(255)))
        val plain = ExposureScopes.falseColour(grey(70))
        val r = (plain shr 16) and 0xFF
        assertTrue(r == (plain and 0xFF) && r == ((plain shr 8) and 0xFF))
    }

    @Test
    fun `waveform puts each column's luma in the right level`() {
        // 2x2 image: left column black, right column white.
        val pixels = intArrayOf(grey(0), grey(255), grey(0), grey(255))
        val wave = ExposureScopes.waveform(pixels, width = 2, height = 2, columns = 2, levels = 11)
        assertEquals(2, wave[0 * 11 + 0])
        assertEquals(2, wave[1 * 11 + 10])
        assertEquals(4, wave.sum())
    }

    @Test
    fun `parade separates red green and blue`() {
        val pixels = intArrayOf(argb(255, 0, 128))
        val p = ExposureScopes.parade(pixels, 1, 1, columns = 1, levels = 11)
        assertEquals(1, p[10]) // red at top
        assertEquals(1, p[11 + 0]) // green at bottom
        assertEquals(1, p[22 + 5]) // blue mid
    }

    @Test
    fun `trace intensity keeps single samples visible`() {
        val t = ExposureScopes.traceIntensity(intArrayOf(0, 1, 1000), samplesPerColumn = 1000)
        assertEquals(0, t[0])
        assertTrue(t[1] >= 40)
        assertTrue(t[2] > t[1])
        assertTrue(t[2] <= 255)
    }

    @Test
    fun `share above counts bright pixels`() {
        val pixels = intArrayOf(grey(0), grey(255), grey(255), grey(10))
        assertEquals(0.5f, ExposureScopes.shareAbove(pixels, 95), 0.0001f)
    }
}
