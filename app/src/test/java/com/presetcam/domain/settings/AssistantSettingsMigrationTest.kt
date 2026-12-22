package com.presetcam.domain.settings

import com.presetcam.data.PresetCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The single "Shutter sound" switch was split into Photo sound (key kept: shutterSound),
 * Recording sounds and Follow silent mode. Settings stored before the split must keep their
 * behaviour: one switch drove both sounds, so recordingSounds takes the stored shutterSound.
 */
class AssistantSettingsMigrationTest {

    private fun decode(text: String): AssistantSettings = PresetCodec.json.decodeFromString(AssistantSettings.serializer(), text)

    @Test
    fun `old settings with the sound on keep photo and recording sounds on`() {
        val old = decode("""{"shutterSound":true}""")
        assertTrue(old.shutterSound)
        assertTrue(old.recordingSounds)
        assertTrue(old.followSilentMode)
    }

    @Test
    fun `old settings with the sound off keep both sounds off`() {
        val old = decode("""{"shutterSound":false}""")
        assertFalse(old.shutterSound)
        assertFalse(old.recordingSounds)
        assertTrue(old.followSilentMode)
    }

    @Test
    fun `settings without any sound key get the defaults`() {
        val old = decode("{}")
        assertEquals(AssistantSettings(), old)
        assertFalse(old.shutterSound)
        assertFalse(old.recordingSounds)
        assertTrue(old.followSilentMode)
    }

    @Test
    fun `the three sound settings are independent once stored`() {
        val stored = decode("""{"shutterSound":true,"recordingSounds":false,"followSilentMode":false}""")
        assertTrue(stored.shutterSound)
        assertFalse(stored.recordingSounds)
        assertFalse(stored.followSilentMode)
    }

    @Test
    fun `a round trip keeps every sound setting`() {
        val settings = AssistantSettings(shutterSound = false, recordingSounds = true, followSilentMode = false)
        val text = PresetCodec.json.encodeToString(AssistantSettings.serializer(), settings)
        assertTrue("\"recordingSounds\":true" in text)
        assertTrue("\"followSilentMode\":false" in text)
        assertEquals(settings, decode(text))
    }
}
