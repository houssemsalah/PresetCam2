package com.presetcam.domain.capture

import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.capture.RestoredCamera.Choice
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * R-074: after a restart the app restored the last preset but always opened the back camera, so a
 * selfie preset ran on the back camera (seen on the emulator as "Selfie natural" over the back camera).
 */
class RestoredCameraTest {
    private val selfie = DefaultPresets.ALL.first { it.name == "Selfie natural" }

    @Test
    fun aSelfiePresetReopensOnTheFrontCamera() {
        assertEquals(Choice.FRONT, RestoredCamera.choose(selfie, hasFront = true))
    }

    @Test
    fun aBackPresetReopensOnTheBackCamera() {
        assertEquals(Choice.BACK, RestoredCamera.choose(DefaultPresets.DAILY, hasFront = true))
        assertEquals(Choice.BACK, RestoredCamera.choose(DefaultPresets.DAILY, hasFront = false))
    }

    @Test
    fun withoutAFrontCameraASelfiePresetGivesWayToTheDefault() {
        assertEquals(Choice.DEFAULT_PRESET, RestoredCamera.choose(selfie, hasFront = false))
    }
}
