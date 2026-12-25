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

    private val g = 9.81f
    private fun lean(quarter: Int, fromFlatDeg: Double): FloatArray {
        val side = (g * kotlin.math.sin(Math.toRadians(fromFlatDeg))).toFloat()
        val z = (g * kotlin.math.cos(Math.toRadians(fromFlatDeg))).toFloat()
        return when (quarter) {
            0 -> floatArrayOf(0f, side, z)
            90 -> floatArrayOf(-side, 0f, z)
            180 -> floatArrayOf(0f, -side, z)
            else -> floatArrayOf(side, 0f, z)
        }
    }

    @Test
    fun `gravity gives all four quarters when the phone is upright`() {
        for (q in listOf(0, 90, 180, 270)) {
            val v = lean(q, 85.0)
            org.junit.Assert.assertEquals(q, DeviceRotation.quarterFromGravity(v[0], v[1], v[2], previous = (q + 90) % 360))
        }
    }

    @Test
    fun `pointing at the floor keeps the quarter held upright`() {
        // Portrait, then tipped toward the floor with a twist: the old listener turned this sideways.
        val twisted = floatArrayOf(-2.4f, 1.6f, 9.3f)
        org.junit.Assert.assertEquals(0, DeviceRotation.quarterFromGravity(twisted[0], twisted[1], twisted[2], previous = 0))
        val flat = lean(90, 10.0)
        org.junit.Assert.assertEquals(0, DeviceRotation.quarterFromGravity(flat[0], flat[1], flat[2], previous = 0))
        org.junit.Assert.assertEquals(90, DeviceRotation.quarterFromGravity(0f, 0.2f, -9.8f, previous = 90))
    }

    @Test
    fun `a leaning phone needs a wider margin to turn`() {
        // 45 degrees from flat, 30 degrees of twist: still portrait.
        val side = (g * kotlin.math.sin(Math.toRadians(45.0))).toFloat()
        val z = (g * kotlin.math.cos(Math.toRadians(45.0))).toFloat()
        val tw = Math.toRadians(30.0)
        val x = (-side * kotlin.math.sin(tw)).toFloat()
        val y = (side * kotlin.math.cos(tw)).toFloat()
        org.junit.Assert.assertEquals(0, DeviceRotation.quarterFromGravity(x, y, z, previous = 0))
        // Turned fully on its side at the same lean, it does turn.
        val v = lean(90, 45.0)
        org.junit.Assert.assertEquals(90, DeviceRotation.quarterFromGravity(v[0], v[1], v[2], previous = 0))
    }
}
