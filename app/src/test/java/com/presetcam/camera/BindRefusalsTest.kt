package com.presetcam.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** R20: a passing camera refusal must not lose the lens lock for the rest of the session. */
class BindRefusalsTest {
    @Test
    fun aSingleRefusalIsRetriedNotRemembered() {
        val r = BindRefusals<String>()
        assertEquals(BindRefusals.Verdict.RETRY, r.refused("5x"))
        assertFalse(r.isFailed("5x"))
        // It streamed on the retry: the strike is gone, so a later single refusal is again only a retry.
        r.streamed("5x")
        assertEquals(BindRefusals.Verdict.RETRY, r.refused("5x"))
    }

    @Test
    fun twoRefusalsInARowGiveUpUntilAnotherConfigurationStreams() {
        val r = BindRefusals<String>()
        r.refused("5x")
        assertEquals(BindRefusals.Verdict.GIVE_UP, r.refused("5x"))
        assertTrue(r.isFailed("5x"))
        // The fallback streams: the 5x failure expires, so the next 5x request tries the lens again.
        r.streamed("fallback")
        assertFalse(r.isFailed("5x"))
    }

    @Test
    fun aConfigurationGivenUpTwiceStaysGivenUp() {
        val r = BindRefusals<String>()
        repeat(2) {
            r.refused("uhdr+1x")
            r.refused("uhdr+1x")
            r.streamed("fallback")
        }
        assertTrue(r.isPermanent("uhdr+1x"))
        assertTrue(r.isFailed("uhdr+1x"))
        r.streamed("other")
        assertTrue(r.isFailed("uhdr+1x"))
    }

    @Test
    fun nullIsNeverFailed() {
        assertFalse(BindRefusals<String>().isFailed(null))
    }
}
