package com.presetcam.domain.selftest

import com.presetcam.domain.ShootingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoSelfTestTest {
    private val allModes = ShootingMode.entries.toList()

    @Test
    fun aFiveTimesPhoneShootsBothModesAtEveryZoomInPairs() {
        val steps = PhotoSelfTest.plan(maxZoom = 100f, modes = allModes)
        assertEquals(
            listOf("photo_1x", "rawhdr_1x", "photo_3x", "rawhdr_3x", "photo_5x", "rawhdr_5x"),
            steps.map { it.label },
        )
    }

    @Test
    fun zoomsPastThePhonesMaximumAreLeftOut() {
        assertEquals(listOf("photo_1x", "rawhdr_1x"), PhotoSelfTest.plan(maxZoom = 2f, modes = allModes).map { it.label })
        // A maximum just under 5x still counts as having the 5x lens.
        assertEquals(6, PhotoSelfTest.plan(maxZoom = 4.9f, modes = allModes).size)
    }

    @Test
    fun withoutRawHdrOnlyPhotoShotsAreTaken() {
        val steps = PhotoSelfTest.plan(maxZoom = 10f, modes = allModes - ShootingMode.RAW_HDR)
        assertEquals(listOf("photo_1x", "photo_3x", "photo_5x"), steps.map { it.label })
    }

    @Test
    fun onlyTheOneTimesBurstIsKeptWhole() {
        assertTrue(PhotoSelfTest.keepsFullBurst(1f))
        assertFalse(PhotoSelfTest.keepsFullBurst(3f))
        assertFalse(PhotoSelfTest.keepsFullBurst(5f))
    }

    @Test
    fun reportTextNamesEveryShotWithItsTimesOrItsError() {
        val report = SelfTestReport(
            appVersion = "1.20.11",
            device = "samsung SM-S938B",
            android = "16",
            startedAt = "2026-12-24 19:00:00",
            shots = listOf(
                SelfTestShot("photo_1x", "Photo", 1f, lensId = "2", framesInHandMs = 310, savedMs = 1200),
                SelfTestShot("rawhdr_5x", "RAW HDR", 5f, error = "the camera did not switch to RAW HDR"),
            ),
        )
        val text = report.toText()
        assertTrue(text.contains("- photo_1x: lens 2, frames 310 ms, saved 1200 ms"))
        assertTrue(text.contains("- rawhdr_5x: failed, the camera did not switch to RAW HDR"))
        assertTrue(text.startsWith("PresetCam photo self-test, 1.20.11"))
    }
}
