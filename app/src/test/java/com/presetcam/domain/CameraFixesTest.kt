package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The 0.14 camera fixes: third-stop shutter list, flicker-safe speeds, white balance fallbacks, peaking and preset exposures. */
class CameraFixesTest {

    private val second = 1_000_000_000L

    private fun stop(denominator: Int): Long = Math.round(1e9 / denominator)

    @Test
    fun shutterListHasThirdStopsAndFlickerSafeSpeeds() {
        val stops = ExposureFormat.SHUTTER_STOPS_NANOS
        assertTrue(stops.contains(stop(50)))
        assertTrue(stops.contains(stop(100)))
        assertTrue(stops.contains(stop(60)))
        assertTrue(stops.contains(stop(120)))
        assertTrue(stops.contains(stop(640)))
        assertEquals(stops.sorted(), stops)
        assertEquals(stops.size, stops.toSet().size)
    }

    @Test
    fun flickerSafeSpeedsFollowTheMainsFrequency() {
        assertTrue(ExposureFormat.isFlickerSafe(second / 50, 50))
        assertTrue(ExposureFormat.isFlickerSafe(second / 100, 50))
        assertTrue(ExposureFormat.isFlickerSafe(second / 25, 50))
        assertFalse(ExposureFormat.isFlickerSafe(second / 60, 50))
        assertFalse(ExposureFormat.isFlickerSafe(second / 250, 50))
        assertTrue(ExposureFormat.isFlickerSafe(second / 60, 60))
        assertTrue(ExposureFormat.isFlickerSafe(second / 120, 60))
        assertFalse(ExposureFormat.isFlickerSafe(second / 100, 60))
        assertFalse(ExposureFormat.isFlickerSafe(second / 100, 0))
    }

    @Test
    fun whiteBalanceChoicesListOnlyWhatTheCameraOffers() {
        val s25 = setOf(WbIlluminant.DAYLIGHT, WbIlluminant.CLOUDY_DAYLIGHT, WbIlluminant.INCANDESCENT, WbIlluminant.FLUORESCENT)
        val caps = s25UltraRear().copy(awbPresets = s25)
        assertEquals(
            listOf(WbIlluminant.INCANDESCENT, WbIlluminant.FLUORESCENT, WbIlluminant.DAYLIGHT, WbIlluminant.CLOUDY_DAYLIGHT),
            ExposurePlanner.whiteBalanceChoices(caps),
        )
        assertEquals(7, ExposurePlanner.whiteBalanceChoices(null).size)
    }

    @Test
    fun unsupportedWhiteBalanceFallsBackToTheNearestPreset() {
        val s25 = setOf(WbIlluminant.DAYLIGHT, WbIlluminant.CLOUDY_DAYLIGHT, WbIlluminant.INCANDESCENT, WbIlluminant.FLUORESCENT)
        assertEquals(WbIlluminant.CLOUDY_DAYLIGHT, ExposurePlanner.closestWhiteBalance(WbIlluminant.SHADE, s25))
        assertEquals(WbIlluminant.INCANDESCENT, ExposurePlanner.closestWhiteBalance(WbIlluminant.WARM_FLUORESCENT, s25))
        assertEquals(WbIlluminant.DAYLIGHT, ExposurePlanner.closestWhiteBalance(WbIlluminant.DAYLIGHT, s25))
        assertNull(ExposurePlanner.closestWhiteBalance(WbIlluminant.TWILIGHT, s25))
    }

    @Test
    fun peakingMarksEdgesAndLeavesFlatAreasClear() {
        val w = 16
        val h = 16
        val flat = IntArray(w * h) { 0xFF808080.toInt() }
        assertEquals(0f, FocusPeaking.coverage(FocusPeaking.overlay(flat, w, h)), 0f)

        val edge = IntArray(w * h) { i -> if (i % w < w / 2) 0xFF101010.toInt() else 0xFFF0F0F0.toInt() }
        val overlay = FocusPeaking.overlay(edge, w, h)
        assertTrue(FocusPeaking.coverage(overlay) > 0f)
        // Only the column pair at the boundary lights up.
        assertEquals(0, overlay[2 * w + 2] ushr 24)
        assertTrue(overlay[2 * w + w / 2] ushr 24 > 0 || overlay[2 * w + w / 2 - 1] ushr 24 > 0)
    }

    @Test
    fun moonAndSmooth60UseTheReviewedShutterSpeeds() {
        assertEquals(second / 640, DefaultPresets.MOON.exposure.shutterNanos)
        assertEquals(50, DefaultPresets.MOON.exposure.iso)
        assertEquals(second / 100, DefaultPresets.SMOOTH_60.exposure.shutterNanos)
        assertTrue(DefaultPresets.MACRO.options.focusPeaking)
    }

    @Test
    fun gradedLooksRollOffHighlightsInsteadOfClipping() {
        Look.entries.filter { it != Look.NONE && it != Look.NATURAL }.forEach { look ->
            val curve = LookCurves.relative(look)
            // Near-white tones (input 0.94 and up) still step up, so skies and white shirts keep shading.
            assertTrue("$look keeps highlight steps", curve[32] > curve[30] + 0.005f)
        }
        assertTrue(GradeParams.combine(Look.NATURAL, FilterSettings(), protectSkin = true).toneIsIdentity)
    }

    @Test
    fun presetGrainStaysFilmLike() {
        DefaultPresets.ALL.forEach { preset ->
            assertTrue("${preset.name} grain", preset.filter.grain <= 0.2f)
            val total = GradeParams.combine(preset.look, preset.filter, protectSkin = true).grain
            assertTrue("${preset.name} total grain $total", total <= 0.3f)
        }
    }
}
