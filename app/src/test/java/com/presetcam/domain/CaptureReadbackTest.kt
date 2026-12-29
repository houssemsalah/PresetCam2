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
        assertEquals("Taken with lens 2 instead of lens 6", diff[0])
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

    @Test
    fun `a 3x plan saved at 1x is a visible difference`() {
        val portrait = planned.copy(presetName = "Portrait 3x", lensId = null, manual = null, zoom = 2.74f)
        val actual = ActualCapture(null, 100, 10_000_000L, effectiveZoom = 1.0f)
        assertTrue(CaptureReadback.differences(portrait, actual).single().startsWith("Framed at 1.0x instead of 2.7x"))
        assertTrue(CaptureReadback.visibleWarning(portrait, actual)!!.contains("Framed at 1.0x"))
        // Within the lenses' rounding: as planned.
        assertTrue(CaptureReadback.differences(portrait, actual.copy(effectiveZoom = 2.9f)).isEmpty())
    }

    @Test
    fun `Ultra HDR promised and missing is visible, added by the camera is only recorded`() {
        val uhdr = planned.copy(manual = null, lensId = null, zoom = 1f, ultraHdr = true)
        assertEquals("Saved differently from the preset: Saved without Ultra HDR", CaptureReadback.visibleWarning(uhdr, ActualCapture(null, null, null, gainMap = false)))
        val plain = uhdr.copy(ultraHdr = false)
        val added = ActualCapture(null, null, null, gainMap = true)
        assertEquals(listOf("Ultra HDR was added by the camera on this lens"), CaptureReadback.differences(plain, added))
        assertEquals(null, CaptureReadback.visibleWarning(plain, added))
    }

    @Test
    fun `exposure is shown only beyond a third of a stop`() {
        // ISO 60 vs 50 is about a quarter stop: logged, not shown.
        val small = ActualCapture("6", 60, 1_000_000_000L / 640)
        assertEquals(1, CaptureReadback.differences(planned, small).size)
        assertEquals(null, CaptureReadback.visibleWarning(planned, small))
        // ISO 476 vs 250 (C07): shown.
        val manual = planned.copy(manual = ManualExposure(250, 2_500_000L))
        assertTrue(CaptureReadback.visibleWarning(manual, ActualCapture("6", 476, 2_500_000L))!!.contains("ISO 476"))
    }
}
