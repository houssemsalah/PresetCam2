package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/** R-046: camera controls keep the design's text size; other screens follow the phone up to 1.15x. */
class CameraTextScaleTest {
    @Test
    fun cameraTextKeepsTheDesignSize() {
        assertEquals(1f, CameraTextScale.cap(1f), 0f)
        assertEquals(1f, CameraTextScale.cap(1.3f), 0f)
        assertEquals(0.85f, CameraTextScale.cap(0.85f), 0f)
    }

    @Test
    fun screensFollowThePhoneUpToALimit() {
        assertEquals(1.1f, CameraTextScale.capScreen(1.1f), 0f)
        assertEquals(1.15f, CameraTextScale.capScreen(2f), 0f)
        assertEquals(0.9f, CameraTextScale.capScreen(0.9f), 0f)
    }
}
