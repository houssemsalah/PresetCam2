package com.presetcam.domain

import com.presetcam.domain.edit.JpegXmp
import com.presetcam.domain.stack.MultiFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureReadbackTest {
    private val planned = PlannedCapture(
        presetId = "builtin.moon",
        presetName = "Moon",
        lensId = "6",
        manual = ManualExposure(50, 1_000_000_000L / 640),
        multiFrame = MultiFrame.OFF,
        zoom = 10f,
        look = "NATURAL",
    )

    @Test
    fun `matching values report no difference`() {
        assertTrue(CaptureReadback.differences(planned, ActualCapture("6", 50, 1_000_000_000L / 640)).isEmpty())
        // Rounding within a sixth of a stop is not a change.
        assertTrue(CaptureReadback.differences(planned, ActualCapture("6", 52, 1_000_000_000L / 650)).isEmpty())
    }

    @Test
    fun `a swapped lens and changed exposure are reported`() {
        val diff = CaptureReadback.differences(planned, ActualCapture("2", 400, 1_000_000_000L / 60))
        assertEquals(3, diff.size)
        assertTrue(diff[0].contains("Lens 2"))
        assertTrue(diff[1].contains("ISO 400"))
        assertTrue(diff[2].contains("1/60 s"))
    }

    @Test
    fun `auto exposure and an unlocked lens compare nothing`() {
        val auto = planned.copy(lensId = null, manual = null)
        assertTrue(CaptureReadback.differences(auto, ActualCapture("2", 800, 1_000_000L)).isEmpty())
    }

    @Test
    fun `the xmp carries plan and actual values and is detected in a jpeg`() {
        val xmp = CaptureReadback.xmp(planned, ActualCapture("6", 50, 1_562_500L), emptyList())
        assertTrue(xmp.contains("pcc:PresetId=\"builtin.moon\""))
        assertTrue(xmp.contains("pcc:Differences=\"none\""))
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xDA.toByte(), 0, 2, 0xFF.toByte(), 0xD9.toByte())
        assertFalse(JpegXmp.hasXmp(jpeg))
        assertTrue(JpegXmp.hasXmp(JpegXmp.insert(jpeg, xmp)))
    }
}
