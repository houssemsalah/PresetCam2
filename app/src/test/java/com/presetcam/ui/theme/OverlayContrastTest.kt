package com.presetcam.ui.theme

import androidx.compose.ui.graphics.Color
import com.presetcam.domain.Contrast
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Text over the viewfinder sits on CamColors.Scrim, over whatever the camera sees. These use the
 * app's own colours, over the worst case (a white sky): WCAG asks 4.5:1 for small text.
 */
class OverlayContrastTest {
    private fun rgb(c: Color) = floatArrayOf(c.red, c.green, c.blue)
    private val white = floatArrayOf(1f, 1f, 1f)
    private val black = floatArrayOf(0f, 0f, 0f)
    private val scrimOverWhite = Contrast.over(black, CamColors.Scrim.alpha, white)

    @Test
    fun `accent text on the scrim reads over a white sky`() {
        val ratio = Contrast.ratio(rgb(CamColors.Accent), scrimOverWhite)
        assertTrue("accent on scrim over white $ratio", ratio >= 4.5)
    }

    @Test
    fun `white text on the scrim reads over a white sky`() {
        val ratio = Contrast.ratio(white, scrimOverWhite)
        assertTrue("white on scrim over white $ratio", ratio >= 7.0)
    }

    @Test
    fun `the old 55 percent scrim left accent text short`() {
        val old = Contrast.over(black, 0x8C / 255f, white)
        // Measured with the gold accent of the time (style A has since made the accent white).
        assertTrue(Contrast.ratio(rgb(Accents.Gold), old) < 4.5)
    }
}
