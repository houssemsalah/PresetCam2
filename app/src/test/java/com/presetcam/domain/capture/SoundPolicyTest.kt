package com.presetcam.domain.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundPolicyTest {
    @Test
    fun photoFollowsShutterSoundAndBeepsFollowRecordingSounds() {
        assertTrue(SoundPolicy.wanted(CameraSound.PHOTO, shutterSound = true, recordingSounds = false))
        assertFalse(SoundPolicy.wanted(CameraSound.RECORD_START, shutterSound = true, recordingSounds = false))
        assertTrue(SoundPolicy.wanted(CameraSound.RECORD_STOP, shutterSound = false, recordingSounds = true))
        assertFalse(SoundPolicy.wanted(CameraSound.PHOTO, shutterSound = false, recordingSounds = true))
    }

    @Test
    fun silentAndVibrateMuteOnlyWhenFollowingSilentMode() {
        for (ringer in listOf(Ringer.SILENT, Ringer.VIBRATE)) {
            assertFalse(SoundPolicy.shouldPlay(true, followSilentMode = true, ringer = ringer, systemPlaysIt = false))
            assertTrue(SoundPolicy.shouldPlay(true, followSilentMode = false, ringer = ringer, systemPlaysIt = false))
        }
        assertTrue(SoundPolicy.shouldPlay(true, followSilentMode = true, ringer = Ringer.NORMAL, systemPlaysIt = false))
    }

    @Test
    fun neverPlaysWhenOffOrWhenTheSystemPlaysIt() {
        for (ringer in Ringer.values()) for (follow in listOf(true, false)) {
            assertFalse(SoundPolicy.shouldPlay(false, follow, ringer, systemPlaysIt = false))
            assertFalse(SoundPolicy.shouldPlay(true, follow, ringer, systemPlaysIt = true))
        }
    }

    @Test
    fun quickToggleStateAndReason() {
        assertTrue(SoundPolicy.anyOn(shutterSound = false, recordingSounds = true))
        assertFalse(SoundPolicy.anyOn(shutterSound = false, recordingSounds = false))
        assertNull(SoundPolicy.forcedBySystem(false))
        assertNotNull(SoundPolicy.forcedBySystem(true))
        assertEquals(450L, SoundPolicy.START_BEEP_MS)
    }
}
