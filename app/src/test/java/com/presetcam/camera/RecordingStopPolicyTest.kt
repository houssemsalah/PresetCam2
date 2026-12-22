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
}
