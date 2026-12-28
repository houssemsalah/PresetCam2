package com.presetcam.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** AI models close after 90 s unused (1.23.26, d0e68e9), with the second review's fixes. */
class IdleCloseTest {
    private var clock = 0L
    private val idle = IdleClose(90_000L) { clock }

    @Test
    fun modelsCloseOnlyAfterTheIdleTimeSinceTheLastRunEnded() {
        idle.begin()
        clock = 5_000
        assertTrue("the first run schedules a check", idle.end())
        clock = 60_000
        idle.begin()
        clock = 70_000
        assertFalse("a check is already waiting: no second one", idle.end())
        clock = 95_000
        assertEquals("the check at 95 s sees a run that ended at 70 s and waits 65 s more", 65_000L, idle.check())
        clock = 160_000
        assertEquals(IdleClose.CLOSE, idle.check())
    }

    @Test
    fun aRunLongerThanTheIdleTimeKeepsItsModelsOpenAfterward() {
        idle.begin()
        clock = 200_000 // a 200 s upscale
        assertTrue(idle.end())
        clock = 200_010
        assertTrue("just after a long run the models stay open", idle.check() > 0)
    }

    @Test
    fun aCheckDuringARunLeavesTheModelsOpen() {
        idle.begin()
        assertTrue(idle.end())
        idle.begin()
        clock = 100_000
        assertEquals(IdleClose.NOTHING, idle.check())
        clock = 120_000
        assertTrue("the run's end schedules the next check", idle.end())
        clock = 210_000
        assertEquals(IdleClose.CLOSE, idle.check())
    }
}
