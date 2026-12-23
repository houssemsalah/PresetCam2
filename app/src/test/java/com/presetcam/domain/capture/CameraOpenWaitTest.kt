package com.presetcam.domain.capture

import com.presetcam.domain.capture.CameraOpenWait.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** R9: a capture while the camera reopens waits for OPEN instead of losing the burst to "Camera is closed". */
class CameraOpenWaitTest {
    private val wait = CameraOpenWait(timeoutMs = 4000L)

    /** Runs the poll loop the way CameraEngine.awaitCameraOpen does, on a scripted camera state. */
    private fun run(openAfterMs: Long?, bound: Boolean = true): Pair<Step, Long> {
        var waited = 0L
        while (true) {
            val open = openAfterMs != null && waited >= openAfterMs
            val step = wait.step(bound, open, waited)
            if (step != Step.WAIT) return step to waited
            waited += CameraOpenWait.POLL_MS
        }
    }

    @Test
    fun anOpenCameraIsNotWaitedFor() {
        assertEquals(Step.OPEN to 0L, run(openAfterMs = 0L))
        assertFalse(wait.worthLogging(0L))
    }

    @Test
    fun aReopeningCameraIsWaitedForUntilOpen() {
        val (step, waited) = run(openAfterMs = 700L)
        assertEquals(Step.OPEN, step)
        assertEquals(700L, waited)
        assertTrue(wait.worthLogging(waited))
    }

    @Test
    fun aCameraThatNeverOpensIsGivenUpOnAfterTheTimeout() {
        val (step, waited) = run(openAfterMs = null)
        assertEquals(Step.GIVE_UP, step)
        assertTrue(waited > 4000L)
        assertTrue(waited <= 4000L + CameraOpenWait.POLL_MS)
    }

    @Test
    fun withNoCameraBoundThereIsNothingToWaitFor() {
        assertEquals(Step.NO_CAMERA to 0L, run(openAfterMs = 0L, bound = false))
    }

    @Test
    fun theTimeoutIsExclusive() {
        assertEquals(Step.WAIT, wait.step(bound = true, open = false, waitedMs = 4000L))
        assertEquals(Step.GIVE_UP, wait.step(bound = true, open = false, waitedMs = 4001L))
        // Open wins even past the timeout: the request goes out normally.
        assertEquals(Step.OPEN, wait.step(bound = true, open = true, waitedMs = 9000L))
    }

    @Test
    fun aCameraStoppedOnARefusedConfigurationGetsNoRequest() {
        // R-073: the front camera refused its stream twice; a photo sent then was never answered
        // and held the session lock, so the camera was never rebound and the shutter spun for good.
        assertFalse(wait.sendAfterGiveUp(open = false, reportsError = true))
        // A camera only slow to open still gets the request (R9), and an open one always does.
        assertTrue(wait.sendAfterGiveUp(open = false, reportsError = false))
        assertTrue(wait.sendAfterGiveUp(open = true, reportsError = true))
    }
}
