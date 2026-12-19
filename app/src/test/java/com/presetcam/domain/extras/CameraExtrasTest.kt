package com.presetcam.domain.extras

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class CameraExtrasTest {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = false }

    @Test
    fun `defaults round-trip through json`() {
        val extras = CameraExtras(holdShutter = HoldShutter.BURST, modeOrder = listOf("VIDEO", "PHOTO"), timeLapseSpeed = 15)
        assertEquals(extras, json.decodeFromString(CameraExtras.serializer(), json.encodeToString(CameraExtras.serializer(), extras)))
    }

    @Test
    fun `an empty or older file gives the defaults`() {
        assertEquals(CameraExtras(), json.decodeFromString(CameraExtras.serializer(), "{}"))
        assertEquals(CameraExtras(), json.decodeFromString(CameraExtras.serializer(), "{\"somethingOld\":3}"))
    }

    @Test
    fun `normalizing clamps the numbers`() {
        val n = CameraExtras(timeLapseSpeed = 1, multiExposureShots = 40).normalized()
        assertEquals(TimeLapsePlan.MIN_SPEED, n.timeLapseSpeed)
        assertEquals(CameraExtras.MAX_EXPOSURES, n.multiExposureShots)
        assertEquals(0, CameraExtras(timeLapseSpeed = 0).normalized().timeLapseSpeed)
    }
}
