package com.presetcam.domain.capture

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusFirstTest {
    @Test
    fun offNeverWaits() {
        assertFalse(FocusFirst.needsFocus(false, FocusFirst.AF_PASSIVE_SCAN, manualFocus = false, hasAutofocus = true))
    }

    @Test
    fun manualFocusOrFixedFocusNeverWaits() {
        assertFalse(FocusFirst.needsFocus(true, FocusFirst.AF_PASSIVE_SCAN, manualFocus = true, hasAutofocus = true))
        assertFalse(FocusFirst.needsFocus(true, FocusFirst.AF_PASSIVE_SCAN, manualFocus = false, hasAutofocus = false))
    }

    @Test
    fun sharpStatesSkipTheWait() {
        assertFalse(FocusFirst.needsFocus(true, FocusFirst.AF_PASSIVE_FOCUSED, manualFocus = false, hasAutofocus = true))
        assertFalse(FocusFirst.needsFocus(true, FocusFirst.AF_FOCUSED_LOCKED, manualFocus = false, hasAutofocus = true))
    }

    @Test
    fun searchingOrUnfocusedStatesWait() {
        listOf(
            FocusFirst.AF_INACTIVE,
            FocusFirst.AF_PASSIVE_SCAN,
            FocusFirst.AF_ACTIVE_SCAN,
            FocusFirst.AF_NOT_FOCUSED_LOCKED,
            FocusFirst.AF_PASSIVE_UNFOCUSED,
            null,
        ).forEach { assertTrue("state $it", FocusFirst.needsFocus(true, it, manualFocus = false, hasAutofocus = true)) }
    }

    @Test
    fun sharpDetection() {
        assertTrue(FocusFirst.isSharp(FocusFirst.AF_FOCUSED_LOCKED))
        assertFalse(FocusFirst.isSharp(FocusFirst.AF_NOT_FOCUSED_LOCKED))
        assertFalse(FocusFirst.isSharp(null))
    }
}
