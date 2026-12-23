package com.presetcam.domain

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R-040: zoom numbers stay readable (WCAG 4.5:1 for small text) over a white sky. Style A: the row
 * has no background; the stop in use is near-black on a white pill, and the other numbers are
 * white (crop stops at 90%) over the viewfinder's bottom shade, 60% ink at the edge
 * (CameraControls.VIEWFINDER_EDGE_SHADE), plus a soft text shadow not counted here.
 */
class ZoomPillContrastTest {
    private val white = floatArrayOf(1f, 1f, 1f)
    private val ink = rgb(0x09080C)
    private val nearBlack = rgb(0x111111)
    private val shadedSky = Contrast.over(ink, 0.6f, white)

    private fun rgb(value: Int) = floatArrayOf((value shr 16 and 0xFF) / 255f, (value shr 8 and 0xFF) / 255f, (value and 0xFF) / 255f)

    @Test
    fun inactiveAndCropNumbersPassOverWhiteSky() {
        assertTrue(Contrast.ratio(white, shadedSky) >= 4.5)
        assertTrue(Contrast.ratio(Contrast.over(white, 0.9f, shadedSky), shadedSky) >= 4.5)
    }

    @Test
    fun oldTransparentBackgroundFailed() {
        assertTrue(Contrast.ratio(white, white) < 1.1)
    }

    @Test
    fun activeStopOnTheWhitePillPasses() {
        assertTrue(Contrast.ratio(nearBlack, white) >= 4.5)
    }
}
