package com.presetcam.domain

import com.presetcam.domain.raw.DngColour
import com.presetcam.domain.raw.RawDevelop
import com.presetcam.domain.scene.SensorRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ManualWhiteBalanceTest {
    // A dual-illuminant calibration of a real full-frame sensor (Adobe DNG Converter's matrices).
    private val calibration = DngColour(
        colorMatrix1 = doubleArrayOf(0.5309, -0.0229, -0.0336, -0.6241, 1.3265, 0.3337, -0.0817, 0.1215, 0.6664),
        colorMatrix2 = doubleArrayOf(0.4716, 0.0603, -0.0830, -0.7798, 1.5474, 0.2480, -0.1496, 0.1937, 0.6651),
        illuminant1 = 17,
        illuminant2 = 21,
    )

    private fun balancedGrey(kelvin: Int, tint: Int = 0): DoubleArray {
        val s = ManualWhiteBalance.solve(calibration, kelvin, tint)!!
        // The camera's colour of a grey card under that light, through the gains and the matrix.
        val neutral = RawDevelop.neutralFor(calibration, kelvin.toDouble(), tint / 50.0)!!
        val gained = doubleArrayOf(neutral[0] * s.red, neutral[1] * s.green, neutral[2] * s.blue)
        return RawDevelop.apply(s.transform, gained)
    }

    @Test fun `a grey card under the dialled light comes out grey`() {
        for (k in listOf(2500, 3200, 4300, 5500, 6500, 8000, 10000)) {
            val rgb = balancedGrey(k)
            val mean = rgb.average()
            assertTrue("K$k ${rgb.toList()}", mean > 0.0)
            rgb.forEach { assertEquals("K$k ${rgb.toList()}", 1.0, it / mean, 0.01) }
        }
    }

    @Test fun `the smallest gain is one and warm light lifts blue`() {
        val warm = ManualWhiteBalance.solve(calibration, 2850, 0)!!
        val cool = ManualWhiteBalance.solve(calibration, 7500, 0)!!
        assertEquals(1.0f, minOf(warm.red, warm.green, warm.blue), 1e-6f)
        assertEquals(1.0f, minOf(cool.red, cool.green, cool.blue), 1e-6f)
        assertTrue(warm.blue / warm.red > cool.blue / cool.red)
    }

    @Test fun `magenta tint lowers green`() {
        val plain = ManualWhiteBalance.solve(calibration, 5500, 0)!!
        val magenta = ManualWhiteBalance.solve(calibration, 5500, 30)!!
        assertTrue(magenta.green / magenta.red < plain.green / plain.red)
    }

    @Test fun `no calibration gives no solution`() {
        assertNull(ManualWhiteBalance.solve(DngColour(), 5500, 0))
    }

    @Test fun `forward matrix calibration also balances grey`() {
        val withForward = DngColour(
            colorMatrix1 = calibration.colorMatrix1, colorMatrix2 = calibration.colorMatrix2,
            forwardMatrix1 = doubleArrayOf(0.7868, 0.0092, 0.1683, 0.2291, 0.8615, -0.0906, 0.0027, -0.4752, 1.2976),
            forwardMatrix2 = doubleArrayOf(0.7637, 0.0805, 0.1201, 0.2649, 0.9179, -0.1828, 0.0326, -0.2794, 1.0718),
            illuminant1 = 17, illuminant2 = 21,
        )
        val s = ManualWhiteBalance.solve(withForward, 5000, 0)
        assertNotNull(s)
        val neutral = RawDevelop.neutralFor(withForward, 5000.0, 0.0)!!
        val rgb = RawDevelop.apply(s!!.transform, doubleArrayOf(neutral[0] * s.red, neutral[1] * s.green, neutral[2] * s.blue))
        val mean = rgb.average()
        rgb.forEach { assertEquals(rgb.toList().toString(), 1.0, it / mean, 0.03) }
    }

    @Test fun `nearest preset skips twilight and respects the camera's list`() {
        assertEquals(WbIlluminant.INCANDESCENT, ManualWhiteBalance.nearestPreset(2700, null))
        assertEquals(WbIlluminant.CLOUDY_DAYLIGHT, ManualWhiteBalance.nearestPreset(6800, null))
        assertEquals(WbIlluminant.DAYLIGHT, ManualWhiteBalance.nearestPreset(7400, setOf(WbIlluminant.DAYLIGHT, WbIlluminant.TWILIGHT)))
        assertNull(ManualWhiteBalance.nearestPreset(5000, setOf(WbIlluminant.TWILIGHT)))
    }

    @Test fun `dial snaps and labels like a camera body`() {
        assertEquals(3250, ManualWhiteBalance.snap(3262f))
        assertEquals(5600, ManualWhiteBalance.snap(5640f))
        assertEquals(ManualWhiteBalance.MIN_KELVIN, ManualWhiteBalance.snap(100f))
        assertEquals("5600K M10", ManualWhiteBalance.label(WhiteBalance.Kelvin(5600, 10)))
        assertEquals("3200K G5", ManualWhiteBalance.label(WhiteBalance.Kelvin(3200, -5)))
    }

    @Test fun `spot and centre zones are centred in the shown frame`() {
        val crop = SensorRect(1000, 500, 3000, 2000)
        assertNull(MeteringZones.regionFor(MeteringMode.MATRIX, crop))
        val centre = MeteringZones.regionFor(MeteringMode.CENTRE, crop)!!
        assertEquals(crop.centerX, centre.centerX, 1f)
        assertEquals(crop.centerY, centre.centerY, 1f)
        assertEquals(800, centre.width)
        val spot = MeteringZones.regionFor(MeteringMode.SPOT, crop)!!
        assertTrue(spot.width < centre.width / 3)
        assertTrue(abs(spot.width - spot.height) <= 1)
        assertTrue(spot.left >= crop.left && spot.right <= crop.right)
    }
}
