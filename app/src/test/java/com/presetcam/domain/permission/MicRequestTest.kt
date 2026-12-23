package com.presetcam.domain.permission

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** R-045: the microphone is asked for once at launch, then only when "Mic off" is tapped. */
class MicRequestTest {
    @Test
    fun launchAsksOnlyTheFirstTime() {
        assertTrue(MicRequest.askAtLaunch(granted = false, askedBefore = false))
        assertFalse(MicRequest.askAtLaunch(granted = false, askedBefore = true))
        assertFalse(MicRequest.askAtLaunch(granted = true, askedBefore = false))
    }

    @Test
    fun tapAsksUntilAndroidStopsShowingTheRequestThenOpensSettings() {
        assertEquals(MicRequest.Action.ASK, MicRequest.onTap(askedBefore = false, rationale = false))
        assertEquals(MicRequest.Action.ASK, MicRequest.onTap(askedBefore = true, rationale = true))
        assertEquals(MicRequest.Action.OPEN_SETTINGS, MicRequest.onTap(askedBefore = true, rationale = false))
    }
}
