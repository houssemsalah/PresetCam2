package com.presetcam.domain.mask

import com.presetcam.domain.edit.Frame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GradientMasksTest {
    private val target = MaskTestImages.whole(100, 50)

    @Test
    fun linearIsFullAtStartAndEmptyPastEnd() {
        val m = GradientMasks.linear(MaskShape.LinearGradient(MaskPoint(20f, 0f), MaskPoint(80f, 0f)), target)
        assertEquals(1f, m[5, 10], 1e-6f)
        assertEquals(1f, m[20, 10], 1e-6f)
        assertEquals(0.5f, m[50, 10], 1e-4f)
        assertEquals(0f, m[80, 10], 1e-6f)
        assertEquals(0f, m[95, 10], 1e-6f)
    }

    @Test
    fun linearFallsMonotonicallyAndIsSameAlongItsLines() {
        val m = GradientMasks.linear(MaskShape.LinearGradient(MaskPoint(0f, 0f), MaskPoint(100f, 0f)), target)
        for (x in 1 until 100) assertTrue("x=$x", m[x, 5] <= m[x - 1, 5] + 1e-6f)
        for (y in 0 until 50) assertEquals(m[37, 0], m[37, y], 1e-6f)
    }

    @Test
    fun linearFollowsAnyDirection() {
        // Top to bottom: full at the top row, none at the bottom.
        val m = GradientMasks.linear(MaskShape.LinearGradient(MaskPoint(50f, 0f), MaskPoint(50f, 49f)), target)
        assertEquals(1f, m[10, 0], 1e-6f)
        assertEquals(0f, m[90, 49], 1e-6f)
    }

    @Test
    fun degenerateLinearSelectsNothing() {
        val m = GradientMasks.linear(MaskShape.LinearGradient(MaskPoint(5f, 5f), MaskPoint(5f, 5f)), target)
        assertTrue(m.values.all { it == 0f })
    }

    @Test
    fun radialIsFullInsideCoreAndEmptyOutside() {
        val m = GradientMasks.radial(MaskShape.RadialGradient(MaskPoint(50f, 25f), 40f, 20f, feather = 0.5f), target)
        assertEquals(1f, m[50, 25], 1e-6f)
        assertEquals(1f, m[65, 25], 1e-6f) // d = 0.375, inside the core
        assertEquals(0f, m[95, 25], 1e-6f) // d > 1
        val edge = m[80, 25] // d = 0.75, middle of the feather band
        assertTrue(edge > 0.3f && edge < 0.7f)
    }

    @Test
    fun radialRotationTurnsTheEllipse() {
        val flat = MaskShape.RadialGradient(MaskPoint(50f, 25f), 30f, 8f, angleDegrees = 0f, feather = 0.2f)
        val upright = flat.copy(angleDegrees = 90f)
        val a = GradientMasks.radial(flat, target)
        val b = GradientMasks.radial(upright, target)
        assertEquals(1f, a[70, 25], 1e-6f)
        assertEquals(0f, a[50, 45], 1e-6f)
        assertEquals(0f, b[70, 25], 1e-6f)
        assertEquals(1f, b[50, 44], 1e-6f)
    }

    @Test
    fun hardRadialIsStillAntiAliased() {
        val m = GradientMasks.radial(MaskShape.RadialGradient(MaskPoint(50f, 25f), 20.3f, 20.3f, feather = 0f), target)
        val partial = m.values.count { it > 0.01f && it < 0.99f }
        assertTrue("some edge pixels are partial", partial > 0)
    }

    @Test
    fun gradientsLandInTheSamePlaceAtAnyScale() {
        val shape = MaskShape.RadialGradient(MaskPoint(400f, 200f), 160f, 80f, angleDegrees = 30f)
        val full = GradientMasks.radial(shape, MaskCanvas(Frame(0f, 0f, 1f), 800, 400, 800f, 400f))
        val preview = GradientMasks.radial(shape, MaskCanvas(Frame(0f, 0f, 0.25f), 200, 100, 800f, 400f))
        for ((px, py) in listOf(100 to 50, 130 to 60, 60 to 40, 150 to 75)) {
            assertEquals(full[px * 4, py * 4], preview[px, py], 0.03f)
        }
    }
}
