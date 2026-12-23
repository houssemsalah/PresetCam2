package com.presetcam.domain

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R-040: zoom numbers stay readable (WCAG 4.5:1 for small text) over a white sky. The values
 * mirror CameraControls.ZoomPills: a 62% black disc (72% for the stop in use), white text,
 * crop stops at 85% white, and the accent colour for the stop in use.
 */
class ZoomPillContrastTest {
    private val white = floatArrayOf(1f, 1f, 1f)
    private val black = floatArrayOf(0f, 0f, 0f)
    private val accent = floatArrayOf(0xFF / 255f, 0xC9 / 255f, 0x4A / 255f)

    @Test
    fun inactiveAndCropNumbersPassOverWhiteSky() {
        val disc = Contrast.over(black, 0.62f, white)
        assertTrue(Contrast.ratio(white, disc) >= 4.5)
        assertTrue(Contrast.ratio(Contrast.over(white, 0.85f, disc), disc) >= 4.5)
    }

    @Test
    fun oldTransparentBackgroundFailed() {
        assertTrue(Contrast.ratio(white, white) < 1.1)
    }

    @Test
    fun activeAccentOnItsDiscPassesOverWhiteSky() {
        val disc = Contrast.over(black, 0.72f, white)
        assertTrue("accent ${Contrast.ratio(accent, disc)}", Contrast.ratio(accent, disc) >= 4.5)
    }
}
