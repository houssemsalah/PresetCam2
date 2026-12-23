package com.presetcam.domain.presetimport

import com.presetcam.domain.develop.DevelopParam
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class LightroomPresetImporterTest {
    private fun imported(text: String, name: String? = null): PresetImportResult =
        when (val outcome = LightroomPresetImporter.import(text.toByteArray(StandardCharsets.UTF_8), name)) {
            is PresetImportOutcome.Imported -> outcome.result
            is PresetImportOutcome.Failed -> fail("Import failed: ${outcome.reason} ${outcome.message}") as Nothing
        }

    private fun failure(bytes: ByteArray, name: String? = null): PresetImportOutcome.Failed =
        when (val outcome = LightroomPresetImporter.import(bytes, name)) {
            is PresetImportOutcome.Failed -> outcome
            is PresetImportOutcome.Imported -> fail("Expected a failure, got ${outcome.result.name}") as Nothing
        }

    @Test
    fun modernXmpMapsEveryBasicSlider() {
        val r = imported(PresetSamples.XMP_MODERN)
        assertEquals(PresetFormat.XMP, r.format)
        assertEquals("Warm Film 02", r.name)
        assertEquals("Film Looks", r.group)
        assertEquals("5B1C2A1F0E3D4C2B9A8F7E6D5C4B3A29", r.uuid)
        val s = r.settings
        assertEquals(0.35f, s[DevelopParam.EXPOSURE], 1e-4f)
        assertEquals(-15f, s[DevelopParam.CONTRAST], 0f)
        assertEquals(-62f, s[DevelopParam.HIGHLIGHTS], 0f)
        assertEquals(38f, s[DevelopParam.SHADOWS], 0f)
        assertEquals(10f, s[DevelopParam.WHITES], 0f)
        assertEquals(-22f, s[DevelopParam.BLACKS], 0f)
        assertEquals(8f, s[DevelopParam.TEXTURE], 0f)
        assertEquals(12f, s[DevelopParam.CLARITY], 0f)
        assertEquals(5f, s[DevelopParam.DEHAZE], 0f)
        assertEquals(18f, s[DevelopParam.VIBRANCE], 0f)
        assertEquals(-6f, s[DevelopParam.SATURATION], 0f)
    }

    @Test
    fun modernXmpMapsColourMixerGradingDetailAndEffects() {
        val s = imported(PresetSamples.XMP_MODERN).settings
        assertEquals(12f, s[DevelopParam.TEMPERATURE], 0f)
        assertEquals(-4f, s[DevelopParam.TINT], 0f)
        assertEquals(-35f, s[DevelopParam.MIX_GREEN_HUE], 0f)
        assertEquals(-45f, s[DevelopParam.MIX_GREEN_SAT], 0f)
        assertEquals(8f, s[DevelopParam.MIX_ORANGE_LUM], 0f)
        assertEquals(-15f, s[DevelopParam.MIX_BLUE_LUM], 0f)
        assertEquals(210f, s[DevelopParam.GRADE_SHADOW_HUE], 0f)
        assertEquals(12f, s[DevelopParam.GRADE_SHADOW_SAT], 0f)
        assertEquals(45f, s[DevelopParam.GRADE_HIGH_HUE], 0f)
        assertEquals(15f, s[DevelopParam.GRADE_HIGH_SAT], 0f)
        assertEquals(20f, s[DevelopParam.GRADE_BALANCE], 0f)
        assertEquals(30f, s[DevelopParam.GRADE_MID_HUE], 0f)
        assertEquals(5f, s[DevelopParam.GRADE_MID_SAT], 0f)
        assertEquals(-5f, s[DevelopParam.GRADE_SHADOW_LUM], 0f)
        assertEquals(3f, s[DevelopParam.GRADE_HIGH_LUM], 0f)
        assertEquals(60f, s[DevelopParam.GRADE_BLENDING], 0f)
        assertEquals(40f, s[DevelopParam.SHARPENING], 0f)
        assertEquals(30f, s[DevelopParam.SHARPEN_MASKING], 0f)
        assertEquals(10f, s[DevelopParam.NOISE_REDUCTION], 0f)
        assertEquals(25f, s[DevelopParam.COLOR_NOISE], 0f)
        assertEquals(-18f, s[DevelopParam.VIGNETTE], 0f)
        assertEquals(40f, s[DevelopParam.VIGNETTE_MIDPOINT], 0f)
        assertEquals(70f, s[DevelopParam.VIGNETTE_FEATHER], 0f)
        assertEquals(22f, s[DevelopParam.GRAIN], 0f)
        assertEquals(30f, s[DevelopParam.GRAIN_SIZE], 0f)
        assertEquals(55f, s[DevelopParam.GRAIN_ROUGHNESS], 0f)
        assertEquals(0f, s[DevelopParam.BW], 0f)
    }

    @Test
    fun modernXmpAppliesCurvesAndCalibrationAndReportsTheProfile() {
        val r = imported(PresetSamples.XMP_MODERN)
        assertEquals(listOf(CurvePoint(0f, 18f), CurvePoint(64f, 60f), CurvePoint(192f, 200f), CurvePoint(255f, 245f)), r.toneCurve.master.points)
        assertTrue(r.toneCurve.red.isIdentity)
        assertTrue(r.toneCurve.green.isIdentity)
        assertFalse(r.toneCurve.blue.isIdentity)
        assertEquals(-20f, r.toneCurve.parametric.highlights, 0f)
        assertEquals(CameraCalibration(redHue = 12f, redSaturation = 8f, blueHue = -30f, blueSaturation = 15f), r.calibration)
        assertEquals("Adobe Color", r.profileLook)

        val kept = r.notes.filter { it.kind == NoteKind.KEPT }.map { it.field }.toSet()
        // Calibration is applied now (R-054): the primaries go to PresetCam's Calibration sliders.
        assertFalse(kept.contains("RedHue") || kept.contains("BlueSaturation"))
        assertTrue(r.appliedFields.containsAll(listOf("RedHue", "RedSaturation", "BlueHue", "BlueSaturation")))
        assertEquals(12f, r.settings[DevelopParam.CAL_RED_HUE], 0f)
        assertEquals(8f, r.settings[DevelopParam.CAL_RED_SAT], 0f)
        assertEquals(-30f, r.settings[DevelopParam.CAL_BLUE_HUE], 0f)
        assertEquals(15f, r.settings[DevelopParam.CAL_BLUE_SAT], 0f)
        assertEquals(0f, r.settings[DevelopParam.CAL_GREEN_HUE], 0f)
        // The curves are applied now: parametric to the curve sliders, points to PresetCam's point curves.
        assertTrue(r.appliedFields.containsAll(listOf("ToneCurvePV2012", "ToneCurvePV2012Blue", "ParametricShadows")))
        assertFalse("identity channel curves aren't applied", "ToneCurvePV2012Red" in r.appliedFields)
        assertEquals(-20f, r.settings[DevelopParam.CURVE_HIGHLIGHTS], 1e-4f)
        assertEquals(10f, r.settings[DevelopParam.CURVE_SHADOWS], 1e-4f)
        assertEquals(18f / 255f, r.settings.curve.master.first().y, 1e-4f)
        assertTrue(r.settings.curve.red.isEmpty())
        assertFalse(r.settings.curve.blue.isEmpty())
        assertFalse("neutral calibration isn't reported", "GreenHue" in kept || "GreenHue" in r.appliedFields)
        assertTrue(r.notes.any { it.field == "Look" && it.impact == Impact.HIGH && "Adobe Color" in it.message })
        assertTrue(r.missesImportantParts)
    }

    @Test
    fun aProfilesOwnParametersAreNotTakenAsThePresets() {
        // The look's nested description holds Exposure2012 +4.00; the preset's own is +0.35.
        assertEquals(0.35f, imported(PresetSamples.XMP_MODERN).settings[DevelopParam.EXPOSURE], 1e-4f)
    }

    @Test
    fun neutralUnsupportedSettingsAreNotReported() {
        val r = imported(PresetSamples.XMP_MODERN)
        val fields = r.notes.map { it.field }
        assertFalse("LensProfileEnable" in fields)
        assertFalse("AutoLateralCA" in fields)
        assertFalse("LuminanceNoiseReductionContrast" in fields)
        assertFalse("ColorNoiseReductionSmoothness" in fields)
        assertFalse("PostCropVignetteStyle" in fields)
        assertTrue(r.notes.none { it.kind == NoteKind.UNKNOWN })
    }

    @Test
    fun incrementalWhiteBalanceIsReportedAsApproximate() {
        val notes = imported(PresetSamples.XMP_MODERN).approximated.map { it.field }
        assertTrue("IncrementalTemperature" in notes)
        assertTrue("IncrementalTint" in notes)
    }

    @Test
    fun lrtemplateMapsSettingsWhiteBalanceAndSplitToning() {
        val r = imported(PresetSamples.LRTEMPLATE_CLASSIC)
        assertEquals(PresetFormat.LRTEMPLATE, r.format)
        assertEquals("Moody Matte", r.name)
        assertEquals("AA2B0A64-6C29-4E79-A4E3-0D7F8C1B2A33", r.uuid)
        val s = r.settings
        assertEquals(-0.2f, s[DevelopParam.EXPOSURE], 1e-4f)
        assertEquals(20f, s[DevelopParam.CONTRAST], 0f)
        assertEquals(-40f, s[DevelopParam.HIGHLIGHTS], 0f)
        assertEquals(8f, s[DevelopParam.DEHAZE], 0f)
        assertEquals(220f, s[DevelopParam.GRADE_SHADOW_HUE], 0f)
        assertEquals(25f, s[DevelopParam.GRADE_SHADOW_SAT], 0f)
        assertEquals(-10f, s[DevelopParam.GRADE_BALANCE], 0f)
        assertEquals("old split toning gets Lightroom's legacy blending", 100f, s[DevelopParam.GRADE_BLENDING], 0f)
        // 6500 K is 28 mired warmer than daylight; the editor's warm curve reaches that at 56.
        assertEquals("6500 K is warmer than daylight", 56f, s[DevelopParam.TEMPERATURE], 1f)
        assertEquals(
            "the slider value gives back the preset's own warmth",
            1e6f / 5500f - 1e6f / 6500f,
            com.presetcam.domain.develop.DevelopUniforms.miredShift(s[DevelopParam.TEMPERATURE] / 100f),
            1f,
        )
        assertEquals(4f, s[DevelopParam.TINT], 0f)
        assertEquals(listOf(CurvePoint(0f, 40f), CurvePoint(128f, 120f), CurvePoint(255f, 235f)), r.toneCurve.master.points)
        assertTrue(r.toneCurve.parametric.isIdentity)
    }

    @Test
    fun lrtemplateReportsLocalEditsAndCropButNotPanelSwitches() {
        val r = imported(PresetSamples.LRTEMPLATE_CLASSIC)
        val byField = r.notes.associateBy { it.field }
        assertEquals(NoteKind.NOT_SUPPORTED, byField["GradientBasedCorrections"]?.kind)
        assertEquals(Impact.HIGH, byField["GradientBasedCorrections"]?.impact)
        assertEquals(NoteKind.NOT_SUPPORTED, byField["HasCrop"]?.kind)
        assertEquals(NoteKind.NOT_SUPPORTED, byField["CropBottom"]?.kind)
        assertEquals(NoteKind.APPROXIMATED, byField["ColorGradeBlending"]?.kind)
        assertNull(byField["EnableGradientBasedCorrections"])
        assertNull(byField["ProcessVersion"])
        assertNull("grain at 0 changes nothing", byField["GrainAmount"])
        assertTrue(r.notes.none { it.kind == NoteKind.UNKNOWN })
    }

    @Test
    fun legacyProcessVersionIsApproximated() {
        val r = imported(PresetSamples.LRTEMPLATE_LEGACY)
        val s = r.settings
        assertEquals(0.55f, s[DevelopParam.EXPOSURE], 1e-4f)
        assertEquals(20f, s[DevelopParam.CONTRAST], 0f)
        assertEquals(-5f, s[DevelopParam.BLACKS], 0f)
        assertEquals(-30f, s[DevelopParam.HIGHLIGHTS], 0f)
        assertEquals(20f, s[DevelopParam.SHADOWS], 0f)
        assertEquals(30f, s[DevelopParam.CLARITY], 0f)
        assertEquals(25f, s[DevelopParam.VIBRANCE], 0f)
        assertEquals(
            setOf("Exposure", "Brightness", "Contrast", "Shadows", "HighlightRecovery", "FillLight", "Clarity"),
            r.approximated.map { it.field }.toSet(),
        )
    }

    @Test
    fun legacyFieldsBesideNewOnesAreIgnoredAndReported() {
        val text = PresetSamples.LRTEMPLATE_CLASSIC.replace("Vibrance = 10,", "Vibrance = 10,\n\t\t\tContrast = 60,\n\t\t\tBrightness = 50,")
        val r = imported(text)
        assertEquals(20f, r.settings[DevelopParam.CONTRAST], 0f)
        assertEquals(NoteKind.NOT_SUPPORTED, r.notes.first { it.field == "Contrast" }.kind)
        assertTrue("legacy Brightness at its default isn't reported", r.notes.none { it.field == "Brightness" })
    }

    @Test
    fun blackAndWhiteFromChildElementsWithUnknownAndUnsupportedSettings() {
        val r = imported(PresetSamples.XMP_BLACK_AND_WHITE, "presets/Silver Gelatin.xmp")
        assertEquals("Silver Gelatin", r.name)
        assertEquals(1f, r.settings[DevelopParam.BW], 0f)
        assertEquals(25f, r.settings[DevelopParam.BW_RED], 0f)
        assertEquals(-30f, r.settings[DevelopParam.BW_BLUE], 0f)
        assertEquals(30f, r.settings[DevelopParam.CONTRAST], 0f)
        val byField = r.notes.associateBy { it.field }
        assertEquals(NoteKind.NOT_SUPPORTED, byField["WhiteBalance"]?.kind)
        assertEquals(NoteKind.NOT_SUPPORTED, byField["CameraProfile"]?.kind)
        assertEquals(NoteKind.UNKNOWN, byField["FutureSlider2030"]?.kind)
    }

    @Test
    fun standardProfilesAreNotReported() {
        val text = PresetSamples.XMP_BLACK_AND_WHITE.replace("Adobe Monochrome", "Adobe Standard")
        assertTrue(imported(text).notes.none { it.field == "CameraProfile" })
    }

    @Test
    fun valuesOutsidePresetCamsRangeAreClampedAndReported() {
        val text = PresetSamples.XMP_BLACK_AND_WHITE.replace("<crs:Contrast2012>+30</crs:Contrast2012>", "<crs:Exposure2012>+7.5</crs:Exposure2012>")
        val r = imported(text)
        assertEquals(5f, r.settings[DevelopParam.EXPOSURE], 0f)
        assertTrue(r.approximated.any { it.field == "Exposure2012" && "range" in it.message })
    }

    @Test
    fun hueOf360WrapsToZero() {
        val text = PresetSamples.XMP_BLACK_AND_WHITE.replace("<crs:GrayMixerRed>+25</crs:GrayMixerRed>", "<crs:SplitToningShadowHue>360</crs:SplitToningShadowHue><crs:SplitToningShadowSaturation>20</crs:SplitToningShadowSaturation>")
        val s = imported(text).settings
        assertEquals(0f, s[DevelopParam.GRADE_SHADOW_HUE], 0f)
        assertEquals(20f, s[DevelopParam.GRADE_SHADOW_SAT], 0f)
    }

    @Test
    fun namedRawWhiteBalanceBecomesATemperature() {
        val text = PresetSamples.LRTEMPLATE_CLASSIC
            .replace("WhiteBalance = \"Custom\",", "WhiteBalance = \"Tungsten\",")
            .replace("Temperature = 6500,", "")
            .replace("Tint = 16,", "")
        val s = imported(text).settings
        assertTrue("tungsten cools the photo", s[DevelopParam.TEMPERATURE] < -50f)
    }

    @Test
    fun asShotWhiteBalanceChangesNothing() {
        val text = PresetSamples.LRTEMPLATE_CLASSIC.replace("WhiteBalance = \"Custom\",", "WhiteBalance = \"As Shot\",")
        val r = imported(text)
        assertEquals(0f, r.settings[DevelopParam.TEMPERATURE], 0f)
        assertEquals(0f, r.settings[DevelopParam.TINT], 0f)
    }

    @Test
    fun amountScalesStrengthButKeepsHues() {
        val r = imported(PresetSamples.XMP_MODERN)
        val half = r.settingsAt(0.5f)
        assertEquals(0.18f, half[DevelopParam.EXPOSURE], 0.011f)
        assertEquals(-31f, half[DevelopParam.HIGHLIGHTS], 0f)
        assertEquals(210f, half[DevelopParam.GRADE_SHADOW_HUE], 0f)
        assertEquals(6f, half[DevelopParam.GRADE_SHADOW_SAT], 0f)
        assertEquals("feather is a shape, not a strength", 70f, half[DevelopParam.VIGNETTE_FEATHER], 0f)
        assertEquals(r.settings, r.settingsAt(1f))
        assertEquals(0f, r.settingsAt(0f)[DevelopParam.CONTRAST], 0f)
        assertEquals(-30f, r.settingsAt(2f)[DevelopParam.CONTRAST], 0f)
    }

    @Test
    fun summaryLineCountsAndNamesMissingPanels() {
        val line = imported(PresetSamples.XMP_MODERN).summaryLine()
        assertTrue(line, line.contains("settings applied"))
        assertFalse("the tone curve is applied now", line.contains("Tone curve"))
        assertFalse("calibration is applied now", line.contains("Calibration"))
    }

    @Test
    fun shadowTintIsTheOnlyCalibrationSettingStillKept() {
        val xmp = PresetSamples.XMP_MODERN.replace("crs:ShadowTint=\"0\"", "crs:ShadowTint=\"+9\"")
        assertTrue(xmp != PresetSamples.XMP_MODERN)
        val r = imported(xmp)
        assertEquals(9f, r.calibration.shadowTint, 0f)
        val tint = r.notes.single { it.field == "ShadowTint" }
        assertEquals(NoteKind.KEPT, tint.kind)
        assertEquals(Impact.LOW, tint.impact)
        assertTrue(r.summaryLine(), r.summaryLine().contains("Calibration"))
    }

    @Test
    fun formatIsToldFromTheContentNotTheName() {
        assertEquals(PresetFormat.LRTEMPLATE, imported(PresetSamples.LRTEMPLATE_CLASSIC, "renamed.xmp").format)
        assertEquals(PresetFormat.XMP, imported(PresetSamples.XMP_MODERN, "renamed.lrtemplate").format)
    }

    @Test
    fun dngWithEmbeddedXmpImports() {
        val header = byteArrayOf('I'.code.toByte(), 'I'.code.toByte(), 42, 0, 8, 0, 0, 0)
        val junk = ByteArray(300) { (it * 7).toByte() }
        val bytes = header + junk + PresetSamples.XMP_MODERN.toByteArray(StandardCharsets.UTF_8) + junk
        val outcome = LightroomPresetImporter.import(bytes, "Mobile preset.dng")
        assertTrue(outcome is PresetImportOutcome.Imported)
        val r = (outcome as PresetImportOutcome.Imported).result
        assertEquals(PresetFormat.DNG, r.format)
        assertEquals(0.35f, r.settings[DevelopParam.EXPOSURE], 1e-4f)
    }

    @Test
    fun dngWithoutSettingsSaysSo() {
        val bytes = byteArrayOf('M'.code.toByte(), 'M'.code.toByte(), 0, 42) + ByteArray(100)
        assertEquals(ImportFailure.NO_SETTINGS, failure(bytes).reason)
    }

    @Test
    fun utf16AndBomEncodedFilesImport() {
        val utf16 = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + PresetSamples.XMP_MODERN.toByteArray(StandardCharsets.UTF_16LE)
        val outcome = LightroomPresetImporter.import(utf16)
        assertTrue(outcome is PresetImportOutcome.Imported)
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + PresetSamples.LRTEMPLATE_CLASSIC.toByteArray(StandardCharsets.UTF_8)
        assertTrue(LightroomPresetImporter.import(bom) is PresetImportOutcome.Imported)
    }

    @Test
    fun clearFailures() {
        assertEquals(ImportFailure.EMPTY, failure(ByteArray(0)).reason)
        assertEquals(ImportFailure.UNKNOWN_FORMAT, failure("hello world".toByteArray()).reason)
        assertEquals(ImportFailure.LUT_FILE, failure("TITLE \"x\"\nLUT_3D_SIZE 2\n0 0 0\n".toByteArray()).reason)
        assertEquals(ImportFailure.TOO_LARGE, failure(ByteArray(LightroomPresetImporter.MAX_TEXT_BYTES + 1) { ' '.code.toByte() }).reason)
        val export = "s = { id = \"x\", internalName = \"JPEG 2048\", type = \"Export\", value = { settings = {} } }"
        assertEquals(ImportFailure.NOT_A_DEVELOP_PRESET, failure(export.toByteArray()).reason)
        val noSettings = "s = { internalName = \"Empty\", type = \"Develop\", value = { settings = {} } }"
        assertEquals(ImportFailure.NO_SETTINGS, failure(noSettings.toByteArray()).reason)
    }

    @Test
    fun malformedFilesFailWithoutThrowing() {
        val cut = PresetSamples.LRTEMPLATE_CLASSIC.substring(0, PresetSamples.LRTEMPLATE_CLASSIC.length / 2)
        assertEquals(ImportFailure.MALFORMED, failure(cut.toByteArray()).reason)
        val badXml = PresetSamples.XMP_MODERN.replace("</rdf:RDF>", "")
        assertEquals(ImportFailure.MALFORMED, failure(badXml.toByteArray()).reason)
        val code = "s = { type = \"Develop\", value = { settings = { Exposure2012 = os.execute(\"rm\") } } }"
        assertEquals(ImportFailure.MALFORMED, failure(code.toByteArray()).reason)
        for (n in listOf(1, 5, 40, 120, 400)) {
            // Any prefix must give an outcome, never an exception.
            LightroomPresetImporter.import(PresetSamples.LRTEMPLATE_CLASSIC.take(n).toByteArray())
            LightroomPresetImporter.import(PresetSamples.XMP_MODERN.take(n).toByteArray())
        }
    }

    @Test
    fun xmpWithADoctypeIsRefused() {
        val xxe = "<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]>" +
            "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\"><rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">" +
            "<rdf:Description xmlns:crs=\"http://ns.adobe.com/camera-raw-settings/1.0/\" crs:Exposure2012=\"&e;\"/></rdf:RDF></x:xmpmeta>"
        val f = failure(xxe.toByteArray())
        assertEquals(ImportFailure.MALFORMED, f.reason)
        assertTrue(f.message, f.message.contains("DOCTYPE"))
    }

    @Test
    fun deeplyNestedTablesAreRefused() {
        val deep = "s = " + "{".repeat(LuaTableParser.MAX_DEPTH + 5) + "}".repeat(LuaTableParser.MAX_DEPTH + 5)
        assertEquals(ImportFailure.MALFORMED, failure(deep.toByteArray()).reason)
    }

    @Test
    fun importAllKeepsGoingPastABadFile() {
        val outcomes = LightroomPresetImporter.importAll(
            listOf(
                "a.xmp" to PresetSamples.XMP_MODERN.toByteArray(),
                "broken.xmp" to "nope".toByteArray(),
                "b.lrtemplate" to PresetSamples.LRTEMPLATE_CLASSIC.toByteArray(),
            ),
        )
        assertEquals(listOf(true, false, true), outcomes.map { it is PresetImportOutcome.Imported })
    }

    @Test
    fun streamsAreReadWithACap() {
        val ok = LightroomPresetImporter.import(PresetSamples.XMP_MODERN.byteInputStream(), "a.xmp")
        assertTrue(ok is PresetImportOutcome.Imported)
        val endless = object : java.io.InputStream() {
            override fun read(): Int = ' '.code
        }
        assertEquals(10, readAtMost(endless, 10).size)
        val broken = object : java.io.InputStream() {
            override fun read(): Int = throw java.io.IOException("gone")
        }
        val failed = LightroomPresetImporter.import(broken)
        assertTrue(failed is PresetImportOutcome.Failed && failed.reason == ImportFailure.MALFORMED)
    }

    @Test
    fun detectRecognisesBothFormats() {
        assertEquals(PresetFormat.XMP, LightroomPresetImporter.detect(PresetSamples.XMP_BLACK_AND_WHITE))
        assertEquals(PresetFormat.LRTEMPLATE, LightroomPresetImporter.detect("-- comment\nreturn {\n}"))
        assertNull(LightroomPresetImporter.detect("LUT_3D_SIZE 33"))
        assertNotNull(LightroomPresetImporter.detect("{ }"))
    }
}
