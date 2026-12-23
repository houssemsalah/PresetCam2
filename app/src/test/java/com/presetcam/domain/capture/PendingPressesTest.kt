package com.presetcam.domain.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingPressesTest {
    @Test
    fun `ten quick taps while the first photo saves are all taken in turn`() {
        val presses = PendingPresses()
        repeat(9) { assertTrue(presses.add()) }
        var taken = 0
        while (presses.take()) taken++
        assertEquals(9, taken)
        assertFalse(presses.take())
    }

    @Test
    fun `presses beyond the limit are dropped and a cancel forgets the rest`() {
        val presses = PendingPresses(max = 2)
        assertTrue(presses.add())
        assertTrue(presses.add())
        assertFalse(presses.add())
        presses.clear()
        assertEquals(0, presses.count)
    }
}
