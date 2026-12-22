package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** R3/R7: when the camera refuses a configuration, the lens lock is the last thing given up. */
class BindFallbackTest {
    private fun firstIndex(order: List<BindFallback>, test: (BindFallback) -> Boolean) = order.indexOfFirst(test)

    @Test
    fun theRequestedConfigurationIsTriedFirst() {
        assertEquals(BindFallback(), BindFallback.order(motionFrames = false, rawOnLockedLens = false).first())
    }

    @Test
    fun ultraHdrGoesBeforeTheLensLock() {
        // R7: dropping the lock first saved 5x + Ultra HDR photos from the 3x lens.
        val order = BindFallback.order(motionFrames = false, rawOnLockedLens = false)
        val hdrOnly = firstIndex(order) { it.dropUltraHdr && !it.dropLensLock }
        val lock = firstIndex(order) { it.dropLensLock }
        assertTrue(hdrOnly >= 0)
        assertTrue("Ultra HDR at $hdrOnly must come before the lens lock at $lock", hdrOnly < lock)
    }

    @Test
    fun rawOnALockedLensBecomesJpegFromThatLensBeforeTheLockGoes() {
        // R3: a 3x RAW preset must never turn into a 1x DNG.
        val order = BindFallback.order(motionFrames = false, rawOnLockedLens = true)
        val jpeg = firstIndex(order) { it.jpegOnly }
        val lock = firstIndex(order) { it.dropLensLock }
        assertTrue(jpeg >= 0)
        assertTrue(jpeg < lock)
        assertFalse(order[jpeg].dropLensLock)
        // Without RAW on a locked lens there is nothing to turn into JPEG.
        assertFalse(BindFallback.order(motionFrames = false, rawOnLockedLens = false).any { it.jpegOnly })
    }

    @Test
    fun motionFramesGiveWayBeforeAnythingThePhotoNeeds() {
        val order = BindFallback.order(motionFrames = true, rawOnLockedLens = true)
        val motion = firstIndex(order) { it.dropFrameTap }
        assertTrue(motion in 1 until firstIndex(order) { it.dropUltraHdr })
    }

    @Test
    fun noStepRepeatsAndTheLastGivesUpEverything() {
        for (motion in listOf(false, true)) for (raw in listOf(false, true)) {
            val order = BindFallback.order(motion, raw)
            assertEquals(order.size, order.distinct().size)
            val last = order.last()
            assertTrue(last.dropLensLock && last.dropUltraHdr && last.dropGpuFilter && last.dropFrameTap)
        }
    }
}
