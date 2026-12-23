package com.presetcam.ui.editor

import org.junit.Assert.assertEquals
import org.junit.Test

class ToolRulerTest {
    @Test
    fun draggingLeftRaisesTheValue() {
        // 50 ticks of 10 px across -100..100: one tick is 4, one pixel 0.4.
        assertEquals(4f, RulerMath.drag(0f, -10f, 10f, -100f, 100f), 1e-4f)
        assertEquals(-4f, RulerMath.drag(0f, 10f, 10f, -100f, 100f), 1e-4f)
    }

    @Test
    fun theValueStaysInRange() {
        assertEquals(100f, RulerMath.drag(90f, -10_000f, 10f, -100f, 100f), 0f)
        assertEquals(-100f, RulerMath.drag(-90f, 10_000f, 10f, -100f, 100f), 0f)
    }

    @Test
    fun theWholeRangeIsFiftyTicks() {
        assertEquals(4f, RulerMath.tickValue(-100f, 100f), 1e-6f)
        assertEquals(0, RulerMath.firstTick(-100f, -100f, 100f))
        assertEquals(25, RulerMath.firstTick(0f, -100f, 100f))
    }

    @Test
    fun signedValuesShowTheirPlus() {
        assertEquals("+12", signed("12", 12f))
        assertEquals("-28", signed("-28", -28f))
        assertEquals("0", signed("0", 0f))
    }

    @Test
    fun theChangesTitleCountsThem() {
        assertEquals("No changes", EditChanges.title(0))
        assertEquals("1 change", EditChanges.title(1))
        assertEquals("4 changes", EditChanges.title(4))
    }
}
