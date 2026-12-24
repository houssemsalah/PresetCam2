package com.presetcam.ui.halo

import org.junit.Assert.assertEquals
import org.junit.Test

class LiveStrengthTest {
    @Test
    fun `strength stays between 10 and 150 percent`() {
        assertEquals(0.1f, LiveStrength.clamp(0f), 0f)
        assertEquals(1.5f, LiveStrength.clamp(3f), 0f)
        assertEquals(0.7f, LiveStrength.clamp(0.7f), 0f)
    }

    @Test
    fun `near 100 percent the slider rests on 100`() {
        assertEquals(1f, LiveStrength.snap(0.97f), 0f)
        assertEquals(1f, LiveStrength.snap(1.03f), 0f)
        assertEquals(0.9f, LiveStrength.snap(0.9f), 0f)
    }

    @Test
    fun `the label is a whole percent`() {
        assertEquals("100%", LiveStrength.label(1f))
        assertEquals("85%", LiveStrength.label(0.851f))
        assertEquals("10%", LiveStrength.label(0f))
    }
}
