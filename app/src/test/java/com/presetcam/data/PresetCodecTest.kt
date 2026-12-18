package com.presetcam.data

import com.presetcam.domain.CameraPreset
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.FocusSetting
import com.presetcam.domain.WbIlluminant
import com.presetcam.domain.WhiteBalance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetCodecTest {

    @Test
    fun `all built-ins round-trip through JSON`() {
        val text = PresetCodec.encode(DefaultPresets.ALL)
        val decoded = PresetCodec.decode(text)
        assertEquals(PresetDecodeResult.Success(DefaultPresets.ALL), decoded)
    }

    @Test
    fun `single preset round-trips with sealed white balance and focus`() {
        val preset = DefaultPresets.DAILY.copy(
            id = "user.x",
            whiteBalance = WhiteBalance.Preset(WbIlluminant.SHADE),
            focus = FocusSetting.Manual(2.5f),
        )
        assertEquals(preset, PresetCodec.decodePreset(PresetCodec.encodePreset(preset)))
    }

    @Test
    fun `json uses stable type discriminators`() {
        val text = PresetCodec.encodePreset(DefaultPresets.VIDEO_4K60)
        assertTrue(text, text.contains("\"type\":\"locked\""))
    }

    @Test
    fun `unknown keys are ignored for forward compatibility`() {
        val text = """{"format":"presetcam.presets","version":1,"futureField":true,
            "presets":[{"id":"a","name":"A","somethingNew":1}]}"""
        val decoded = PresetCodec.decode(text)
        assertEquals(PresetDecodeResult.Success(listOf(CameraPreset(id = "a", name = "A"))), decoded)
    }

    @Test
    fun `rejects garbage, wrong format, newer versions and blank names`() {
        assertTrue(PresetCodec.decode("not json") is PresetDecodeResult.Failure)
        assertTrue(PresetCodec.decode("""{"format":"other","presets":[]}""") is PresetDecodeResult.Failure)
        assertTrue(PresetCodec.decode("""{"format":"presetcam.presets","version":99,"presets":[]}""") is PresetDecodeResult.Failure)
        assertTrue(PresetCodec.decode("""{"presets":[{"id":"a","name":" "}]}""") is PresetDecodeResult.Failure)
        assertNull(PresetCodec.decodePreset("{}"))
    }
}
