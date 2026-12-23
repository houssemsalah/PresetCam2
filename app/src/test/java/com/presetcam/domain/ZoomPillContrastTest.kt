package com.presetcam.domain

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R-040: zoom numbers stay readable (WCAG 4.5:1 for small text) over a white sky. The values mirror
 * CameraControls.ZoomPills: an 88% glass pill, a 14% white patch under the stop in use, white text,
 * crop stops at 85% white, and the preset's colour, half-way to white, for the stop in use.
 */
class ZoomPillContrastTest {
    private val white = floatArrayOf(1f, 1f, 1f)
    private val glass = rgb(0x1B181F)
    private val pill = Contrast.over(glass, 0.88f, white)

    private fun rgb(value: Int) = floatArrayOf((value shr 16 and 0xFF) / 255f, (value shr 8 and 0xFF) / 255f, (value and 0xFF) / 255f)

    @Test
    fun inactiveAndCropNumbersPassOverWhiteSky() {
        assertTrue(Contrast.ratio(white, pill) >= 4.5)
        assertTrue(Contrast.ratio(Contrast.over(white, 0.85f, pill), pill) >= 4.5)
    }

    @Test
    fun oldTransparentBackgroundFailed() {
        assertTrue(Contrast.ratio(white, white) < 1.1)
    }

    /** Every colour a preset can bring, so no preset makes its own zoom number hard to read. */
    @Test
    fun everyAccentPassesOnTheLitPatchOverWhiteSky() {
        val patch = Contrast.over(white, 0x24 / 255f, pill)
        ACCENTS.forEach { (name, value) ->
            val ratio = Contrast.ratio(Contrast.over(white, 0.5f, rgb(value)), patch)
            assertTrue("$name $ratio", ratio >= 4.5)
        }
    }

    private companion object {
        val ACCENTS = mapOf(
            "Gold" to 0xFFC24B,
            "Coral" to 0xFF7D5C,
            "Violet" to 0xA594FF,
            "Aqua" to 0x57D6EA,
            "Rose" to 0xFF92B4,
            "Mint" to 0x7FE3A8,
            "Sand" to 0xEBCFA2,
            "Mono" to 0xEDEDF2,
        )
    }
}
