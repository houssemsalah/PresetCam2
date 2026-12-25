package com.presetcam.domain.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsQueryTest {
    @Test
    fun `blank query matches everything`() {
        assertTrue(SettingsQuery.matches("  ", "Sharpening"))
    }

    @Test
    fun `every word must be found, in any order and case`() {
        assertTrue(SettingsQuery.matches("hdr VIDEO", "Video HDR", null))
        assertTrue(SettingsQuery.matches("motion", "Motion photos", "Saves 1.5 seconds", "Shooting"))
        assertFalse(SettingsQuery.matches("hdr sound", "Video HDR", "Records in 10-bit"))
    }

    @Test
    fun `group and choices count`() {
        assertTrue(SettingsQuery.matches("assistant noise", "Noise reduction", "Adaptive", "Camera Assistant"))
        assertTrue(SettingsQuery.matches("minimal", "Noise reduction", "Adaptive", "Adaptive Minimal Fast"))
    }
}
