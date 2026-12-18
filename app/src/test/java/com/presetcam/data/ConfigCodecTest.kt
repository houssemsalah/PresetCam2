package com.presetcam.data

import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.settings.AssistantSettings
import com.presetcam.domain.settings.Sharpening
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigCodecTest {

    @Test
    fun `full config round-trips presets and settings`() {
        val settings = AssistantSettings(sharpening = Sharpening.OFF, autoLensSwitching = true)
        val text = ConfigCodec.encode(ConfigBundle(exportedAtEpochMs = 1L, appVersion = "test", presets = DefaultPresets.ALL, assistant = settings))
        val result = ConfigCodec.decode(text)
        assertTrue(result is ConfigDecodeResult.Success)
        val config = (result as ConfigDecodeResult.Success).config
        assertEquals(DefaultPresets.ALL, config.presets)
        assertEquals(settings, config.assistant)
    }

    @Test
    fun `preset bundles and single presets import without settings`() {
        val bundle = ConfigCodec.decode(PresetCodec.encode(listOf(DefaultPresets.DAILY)))
        assertEquals(listOf(DefaultPresets.DAILY), (bundle as ConfigDecodeResult.Success).config.presets)
        assertNull(bundle.config.assistant)

        val single = ConfigCodec.decode(PresetCodec.encodePreset(DefaultPresets.DAILY))
        assertEquals(listOf(DefaultPresets.DAILY), (single as ConfigDecodeResult.Success).config.presets)
    }

    @Test
    fun `rejects junk, unknown formats and newer versions`() {
        assertTrue(ConfigCodec.decode("not json") is ConfigDecodeResult.Failure)
        assertTrue(ConfigCodec.decode("""{"format":"other"}""") is ConfigDecodeResult.Failure)
        val newer = """{"format":"presetcam.config","version":99,"exportedAtEpochMs":1,"appVersion":"x","presets":[]}"""
        assertTrue(ConfigCodec.decode(newer) is ConfigDecodeResult.Failure)
    }
}
