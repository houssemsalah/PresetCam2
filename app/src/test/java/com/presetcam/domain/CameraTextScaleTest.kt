package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/** R-046: camera controls follow the phone's text size up to 1.3x. */
class CameraTextScaleTest {
    @Test
    fun capsOnlyTheLargestSizes() {
        assertEquals(1f, CameraTextScale.cap(1f), 0f)
        assertEquals(1.15f, CameraTextScale.cap(1.15f), 0f)
        assertEquals(1.3f, CameraTextScale.cap(2f), 0f)
        assertEquals(0.85f, CameraTextScale.cap(0.85f), 0f)
    }
}
