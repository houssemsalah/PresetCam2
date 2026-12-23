package com.presetcam.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** R18: which source may stop which recording, and readable recorder end reasons. */
class RecordingStopPolicyTest {
    @Test
    fun aFingerLiftedEndsOnlyARecordingTheHoldStarted() {
        assertTrue(RecordingStopPolicy.accepts(ShutterSource.HOLD, ShutterSource.HOLD_RELEASE))
        assertFalse(RecordingStopPolicy.accepts(ShutterSource.BUTTON, ShutterSource.HOLD_RELEASE))
        assertFalse(RecordingStopPolicy.accepts(ShutterSource.VOICE, ShutterSource.HOLD_RELEASE))
        assertFalse(RecordingStopPolicy.accepts(null, ShutterSource.HOLD_RELEASE))
    }

    @Test
    fun deliberateStopsAlwaysWork() {
        for (start in ShutterSource.entries + listOf(null)) {
            for (stop in ShutterSource.entries.filter { it != ShutterSource.HOLD_RELEASE }) {
                assertTrue("$start / $stop", RecordingStopPolicy.accepts(start, stop))
            }
        }
    }

    @Test
    fun recorderErrorsHaveNames() {
        assertEquals("storage full", RecordingStopPolicy.finalizeErrorName(3))
        assertEquals("camera stopped delivering frames", RecordingStopPolicy.finalizeErrorName(4))
        assertEquals("duration limit reached", RecordingStopPolicy.finalizeErrorName(9))
        assertEquals("error 42", RecordingStopPolicy.finalizeErrorName(42))
    }
    @Test
    fun aRecordingThatEndsWithAnErrorTellsThePersonWhetherItWasSaved() {
        assertEquals(null, RecordingStopPolicy.finalizeMessage(0, saved = true))
        assertEquals("Recording stopped and saved: the storage is full.", RecordingStopPolicy.finalizeMessage(3, saved = true))
        assertEquals("Recording not saved: the storage is full.", RecordingStopPolicy.finalizeMessage(3, saved = false))
        assertEquals("Recording stopped early and saved: the camera stopped delivering frames.", RecordingStopPolicy.finalizeMessage(4, saved = true))
        // A released recorder is the app's own stop, which says why elsewhere.
        assertEquals(null, RecordingStopPolicy.finalizeMessage(10, saved = false))
        for (code in 1..9) {
            val saved = RecordingStopPolicy.finalizeMessage(code, saved = true)!!
            val lost = RecordingStopPolicy.finalizeMessage(code, saved = false)!!
            assertTrue(saved, saved.contains("saved") && !saved.contains("not saved"))
            assertTrue(lost, lost.startsWith("Recording not saved"))
        }
    }
}
