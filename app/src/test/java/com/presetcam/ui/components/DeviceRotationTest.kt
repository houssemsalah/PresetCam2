package com.presetcam.ui.components

import android.view.Surface
import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceRotationTest {

    @Test
    fun quartersSnapWithHysteresis() {
        assertEquals(0, DeviceRotation.quarter(0, 0))
        assertEquals(0, DeviceRotation.quarter(350, 0))
        assertEquals(90, DeviceRotation.quarter(88, 0))
        assertEquals(180, DeviceRotation.quarter(181, 90))
        assertEquals(270, DeviceRotation.quarter(275, 0))
        // Near the 45° boundary the old quarter holds, so the icons do not flicker.
        assertEquals(0, DeviceRotation.quarter(50, 0))
        assertEquals(90, DeviceRotation.quarter(40, 90))
        assertEquals(90, DeviceRotation.quarter(60, 0))
        assertEquals(0, DeviceRotation.quarter(30, 90))
        // Unknown (flat on a table) keeps the last quarter.
        assertEquals(270, DeviceRotation.quarter(-1, 270))
    }

    @Test
    fun cameraRotationIsTheOppositeTurn() {
        assertEquals(Surface.ROTATION_0, DeviceRotation.surfaceRotation(0))
        assertEquals(Surface.ROTATION_270, DeviceRotation.surfaceRotation(90))
        assertEquals(Surface.ROTATION_180, DeviceRotation.surfaceRotation(180))
        assertEquals(Surface.ROTATION_90, DeviceRotation.surfaceRotation(270))
    }

    @Test
    fun iconsStayUprightAndUpsideDownKeepsPortrait() {
        assertEquals(0f, DeviceRotation.iconAngle(0), 0f)
        assertEquals(-90f, DeviceRotation.iconAngle(90), 0f)
        assertEquals(90f, DeviceRotation.iconAngle(270), 0f)
        assertEquals(0f, DeviceRotation.iconAngle(180), 0f)
    }

    @Test
    fun animationTakesTheShortWay() {
        assertEquals(-90f, DeviceRotation.shortestTo(0f, -90f), 0f)
        assertEquals(90f, DeviceRotation.shortestTo(0f, 90f), 0f)
        // -80 to 90 is 170 forward; 350 to -90 (270) is 80 back, not 280 forward.
        assertEquals(90f, DeviceRotation.shortestTo(-80f, 90f), 0f)
        assertEquals(270f, DeviceRotation.shortestTo(350f, -90f), 0f)
    }
}

class LensNamesTest {
    @Test
    fun expertRawNames() {
        assertEquals(listOf("UW", "W", "T", "ST"), LensNames.of(listOf(0.6f, 1f, 3f, 5f)))
        assertEquals(listOf("W", "T"), LensNames.of(listOf(1f, 2f)))
        assertEquals(listOf("UW", "W", "T", "ST", "ST3"), LensNames.of(listOf(0.5f, 1f, 3f, 5f, 10f)))
    }
}
