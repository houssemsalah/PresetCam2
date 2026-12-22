package com.presetcam.ui.presets

import com.presetcam.domain.DefaultPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetBadgesTest {

    @Test
    fun `cards say what the preset records`() {
        assertTrue("RAW" in PresetBadges.of(DefaultPresets.DAYLIGHT_RAW))
        assertTrue("4K" in PresetBadges.of(DefaultPresets.VIDEO_4K30))
        assertTrue("60" in PresetBadges.of(DefaultPresets.SMOOTH_60))
        assertTrue("240" in PresetBadges.of(DefaultPresets.SLOW_MO_240))
        assertTrue("HDR" in PresetBadges.of(DefaultPresets.HDR_MERGE))
        assertTrue("3x" in PresetBadges.of(DefaultPresets.PORTRAIT_3X))
        assertTrue("0.6x" in PresetBadges.of(DefaultPresets.ARCHITECTURE))
        assertEquals(emptyList<String>(), PresetBadges.of(DefaultPresets.DAILY))
    }

    @Test
    fun `zoom labels drop a trailing zero`() {
        assertEquals("5x", PresetBadges.zoom(5f))
        assertEquals("0.6x", PresetBadges.zoom(0.6f))
        assertEquals("2.5x", PresetBadges.zoom(2.5f))
    }
}
