package com.presetcam.domain.extract

import com.presetcam.data.ConfigCodec
import com.presetcam.data.ConfigDecodeResult
import com.presetcam.domain.CameraFacing
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.Look
import com.presetcam.domain.PlanWarning
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.WbIlluminant
import com.presetcam.domain.planContext
import com.presetcam.domain.s25UltraRear
import com.presetcam.domain.settings.AssistantSettings
import com.presetcam.domain.settings.FlashSetting
import com.presetcam.domain.settings.SettingsCatalog
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PlanWarningThreshold: Float = com.presetcam.domain.ExposurePlanner.EXPOSURE_WARNING_STOPS

class AppExtractTest {
    private val settings = AssistantSettings(flash = FlashSetting.ON)
    private val back = s25UltraRear().copy(awbPresets = WbIlluminant.entries.toSet())

    private fun inputs(front: Boolean = false) = ExtractInputs(
        exportedAtEpochMs = 1L,
        appVersion = "test",
        device = ExtractDevice("samsung", "SM-S938B", "17", 37, "SM8750"),
        assistant = settings,
        presets = DefaultPresets.ALL,
        back = back,
        front = if (front) back.copy(extensions = emptySet()) else null,
        hardwareProfile = null,
        errors = emptyList(),
    )

    private val describe: (PlanWarning) -> String = { it.toString() }

    @Test
    fun `every assistant setting is documented in the catalog`() {
        val keys = Json { encodeDefaults = true }.encodeToJsonElement(AssistantSettings.serializer(), AssistantSettings()).jsonObject.keys
        assertEquals(keys, SettingsCatalog.specs.keys)
        SettingsCatalog.specs.forEach { (key, spec) -> assertTrue(key, spec.options.isNotEmpty()) }
    }

    @Test
    fun `settings carry current value, default and options`() {
        val extract = AppExtractBuilder.build(inputs(), describe)
        val flash = extract.settings.first { it.key == "flash" }
        assertEquals(JsonPrimitive("ON"), flash.value)
        assertEquals(JsonPrimitive("AUTO"), flash.defaultValue)
        assertEquals(FlashSetting.entries.map { it.name }, flash.options)
        assertTrue(flash.perPreset)
        assertFalse(extract.settings.first { it.key == "floatingShutter" }.perPreset)
        assertEquals(SettingsCatalog.specs.size, extract.settings.size)
    }

    @Test
    fun `every preset, look and mode is extracted`() {
        val extract = AppExtractBuilder.build(inputs(), describe)
        assertEquals(DefaultPresets.ALL.size, extract.presets.size)
        assertEquals(Look.entries.size, extract.looks.size)
        assertEquals(ShootingMode.entries.size, extract.shootingModes.size)
        assertEquals(1, extract.cameras.size)
        extract.looks.forEach { look ->
            val expected = if (look.id == Look.NONE.name) 0 else 17
            assertEquals(look.id, expected, look.toneCurve.size)
        }
    }

    @Test
    fun `looks report the skin protection baked into their LUT, not the neutral shader value`() {
        val extract = AppExtractBuilder.build(inputs(), describe)
        fun look(l: Look) = extract.looks.first { it.id == l.name }
        // Original and Natural have no LUT.
        assertEquals(null, look(Look.NONE).lutSkin)
        assertEquals(null, look(Look.NATURAL).lutSkin)
        // Warm film shifts hues and protects skin fully, although its shader grade reads 0.
        val warm = look(Look.WARM_FILM)
        assertTrue(warm.lutShiftsHue)
        assertEquals(1f, requireNotNull(warm.lutSkin), 1e-6f)
        assertEquals(0f, warm.colorGrade.skinProtect, 1e-6f)
        // Flat turns no hue, so 0 is within the rule; bleach bypass is a documented exception.
        assertFalse(look(Look.FLAT_LOG).lutShiftsHue)
        assertNotNull(look(Look.BLEACH_BYPASS).skinException)
        // Black and white looks need no skin protection.
        assertEquals(0f, requireNotNull(look(Look.MONO_RED).lutSkin), 1e-6f)
    }

    @Test
    fun `the extract names the build it came from`() {
        val extract = AppExtractBuilder.build(inputs().copy(buildCommit = "abc1234", apkSha256 = "00ff"), describe)
        assertEquals("abc1234", extract.buildCommit)
        assertEquals("00ff", extract.apkSha256)
    }

    @Test
    fun `presets resolve against the camera and front presets without a front camera say so`() {
        val extract = AppExtractBuilder.build(inputs(front = false), describe)
        val action = extract.presets.first { it.preset.id == DefaultPresets.ACTION.id }
        assertNotNull(action.plan)
        assertNotNull(action.manualExposure)
        val selfie = extract.presets.first { it.preset.facing == CameraFacing.FRONT }
        assertEquals(null, selfie.plan)
        assertEquals(null, selfie.resolvedChanges)
        assertTrue(selfie.warnings.single().contains("front"))
        assertTrue(extract.presets.first { it.preset.id == DefaultPresets.GOLDEN_HOUR.id }.plan?.gpuGrade == true)
    }

    @Test
    fun `resolved changes list only what the planner changed`() {
        val extract = AppExtractBuilder.build(inputs(), describe)
        val daily = extract.presets.first { it.preset.id == DefaultPresets.DAILY.id }
        assertTrue(daily.resolvedChanges.isNullOrEmpty())
        val zoom = extract.presets.first { it.preset.id == DefaultPresets.ZOOM_5X.id }
        val expected = com.presetcam.domain.ExposurePlanner.plan(DefaultPresets.ZOOM_5X, back, context = settings.planContext())
        assertEquals(expected.lens?.id, zoom.plan?.lockedLensId)
        assertEquals(expected.ultraHdr, zoom.plan?.ultraHdr)
        assertEquals(5.061f, zoom.resolvedChanges?.get("zoomRatio")?.let { (it as JsonPrimitive).content.toFloat() })
    }

    @Test
    fun `tripod presets show their night stack and night exposure`() {
        val extract = AppExtractBuilder.build(inputs(), describe)
        val tripod = extract.presets.first { it.preset.id == DefaultPresets.TRIPOD_NIGHT_RAW.id }
        assertEquals("NIGHT", tripod.plan?.multiFrame)
        assertEquals(16, tripod.plan?.frames)
        val night = tripod.nightExposure
        assertTrue("night shutter ${night?.shutterNanos}", (night?.shutterNanos ?: 0L) > 100_000_000L)
        assertEquals(null, extract.presets.first { it.preset.id == DefaultPresets.DAILY.id }.nightExposure)
    }

    @Test
    fun `the extract documents the rules the planner uses`() {
        val extract = AppExtractBuilder.build(inputs(), describe)
        assertTrue(extract.adaptiveRules.handheldRule.contains("2"))
        assertEquals(PlanWarningThreshold, extract.adaptiveRules.exposureWarningStops, 0.001f)
    }

    @Test
    fun `an extract with null for a boolean option still imports (R22)`() {
        val text = AppExtractBuilder.encode(AppExtractBuilder.build(inputs(front = true), describe))
        // What an older build wrote for presets[0].preset.options.showLevel.
        val damaged = text.replaceFirst(Regex(""""showLevel"\s*:\s*(true|false)"""), "\"showLevel\": null")
        assertTrue("the test must have replaced a value", damaged != text)
        val result = ConfigCodec.decode(damaged)
        assertTrue(result.toString(), result is ConfigDecodeResult.Success)
        val first = (result as ConfigDecodeResult.Success).config.presets.first()
        assertEquals(false, first.options.showLevel)
    }

    @Test
    fun `extract file restores presets and settings through import`() {
        val text = AppExtractBuilder.encode(AppExtractBuilder.build(inputs(front = true), describe))
        val result = ConfigCodec.decode(text)
        assertTrue(result.toString(), result is ConfigDecodeResult.Success)
        val config = (result as ConfigDecodeResult.Success).config
        assertEquals(DefaultPresets.ALL, config.presets)
        assertEquals(settings, config.assistant)
    }
}
