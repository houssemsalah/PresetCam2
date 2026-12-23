package com.presetcam.domain.presetimport

import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSection
import com.presetcam.domain.develop.DevelopUniforms
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PresetParsingTest {
    @Test
    fun luaParserReadsEverythingLightroomWrites() {
        val t = LuaTableParser.parseDocument(
            """
            -- written by Lightroom
            s = {
                a = "line\nnext \"quoted\" \65\x42",
                b = 'single',
                c = [[long
            string]],
                d = [==[with ]] inside]==],
                e = -1.5e2,
                f = 0x1F,
                g = true, h = false, i = nil;
                ["spaced key"] = 3,
                [7] = "seven",
                list = { 1, 2, 3, },
                --[[ block
                comment ]]
                t = ZSTR "${'$'}${'$'}${'$'}/Key=Shown",
            }
            """.trimIndent(),
        )
        assertEquals("line\nnext \"quoted\" AB", t.string("a"))
        assertEquals("single", t.string("b"))
        assertEquals("long\nstring", t.string("c"))
        assertEquals("with ]] inside", t.string("d"))
        assertEquals(LuaValue.Num(-150.0), t["e"])
        assertEquals(LuaValue.Num(31.0), t["f"])
        assertEquals(LuaValue.Bool(true), t["g"])
        assertEquals(LuaValue.Bool(false), t["h"])
        assertEquals(LuaValue.Nil, t["i"])
        assertEquals(LuaValue.Num(3.0), t["spaced key"])
        assertEquals("seven", t.string("7"))
        assertEquals(listOf(1.0, 2.0, 3.0), t.table("list")?.array?.map { (it as LuaValue.Num).value })
        assertEquals("${'$'}${'$'}${'$'}/Key=Shown", t.string("t"))
        assertEquals("Shown", LrTemplateParser.translatedText(t.string("t").orEmpty()))
    }

    @Test
    fun luaParserAcceptsReturnAndBareTables() {
        assertEquals(LuaValue.Num(1.0), LuaTableParser.parseDocument("return { x = 1 }")["x"])
        assertEquals(LuaValue.Num(2.0), LuaTableParser.parseDocument("{ x = 2 }")["x"])
    }

    @Test
    fun luaParserRefusesCodeAndJunk() {
        for (text in listOf("s = { x = 1 + 2 }", "s = { x = f() }", "s = { x = 1 } trailing", "s = { x = \"open }", "s = 5")) {
            try {
                LuaTableParser.parseDocument(text)
                fail("Expected a parse error for: $text")
            } catch (e: PresetParseException) {
                assertTrue(e.message.orEmpty().contains("couldn't be read"))
            }
        }
    }

    @Test
    fun xmpPointParsingSkipsJunk() {
        assertEquals(CurvePoint(64f, 60f), XmpPresetParser.parsePoint(" 64, 60 "))
        assertNull(XmpPresetParser.parsePoint("64"))
        assertNull(XmpPresetParser.parsePoint("a, b"))
    }

    @Test
    fun curveCleaningSortsClampsAndDeduplicates() {
        val c = cleanCurve(listOf(CurvePoint(255f, 300f), CurvePoint(0f, -5f), CurvePoint(128f, 100f), CurvePoint(128f, 110f)))
        assertEquals(listOf(CurvePoint(0f, 0f), CurvePoint(128f, 110f), CurvePoint(255f, 255f)), c)
        assertTrue(cleanCurve(listOf(CurvePoint(10f, 10f))).isEmpty())
    }

    @Test
    fun pointCurvePassesThroughItsPointsAndIsFlatOutside() {
        val curve = PointCurve(listOf(CurvePoint(30f, 40f), CurvePoint(128f, 150f), CurvePoint(220f, 230f)))
        assertEquals(40f / 255f, curve.evaluate(30f / 255f), 1e-4f)
        assertEquals(150f / 255f, curve.evaluate(128f / 255f), 1e-4f)
        assertEquals(230f / 255f, curve.evaluate(220f / 255f), 1e-4f)
        assertEquals(40f / 255f, curve.evaluate(0f), 1e-4f)
        assertEquals(230f / 255f, curve.evaluate(1f), 1e-4f)
        assertFalse(curve.isIdentity)
    }

    @Test
    fun straightCurvesAreIdentity() {
        assertTrue(PointCurve().isIdentity)
        assertTrue(PointCurve(listOf(CurvePoint(0f, 0f), CurvePoint(128f, 128f), CurvePoint(255f, 255f))).isIdentity)
        assertFalse(PointCurve(listOf(CurvePoint(0f, 20f), CurvePoint(255f, 255f))).isIdentity)
        assertTrue(ImportedToneCurve.IDENTITY.isIdentity)
        val lut = ImportedToneCurve.IDENTITY.bake(16)
        for (i in 0 until 16) assertEquals(i / 15f, lut.red[i], 1e-6f)
    }

    @Test
    fun twoPointCurveIsAStraightLine() {
        val curve = PointCurve(listOf(CurvePoint(0f, 40f), CurvePoint(255f, 235f)))
        assertEquals((40f + 0.5f * 195f) / 255f, curve.evaluate(0.5f), 1e-4f)
    }

    @Test
    fun parametricCurveMovesItsRegionsAndKeepsTheEnds() {
        val down = ParametricCurve(highlights = -100f)
        assertTrue(down.evaluate(0.875f) < 0.875f - 0.03f)
        assertEquals(0f, down.evaluate(0f), 1e-6f)
        assertEquals(1f, down.evaluate(1f), 1e-6f)
        assertEquals("shadows untouched", 0.1f, down.evaluate(0.1f), 0.01f)
        val up = ParametricCurve(shadows = 100f)
        assertTrue(up.evaluate(0.125f) > 0.125f + 0.03f)
    }

    @Test
    fun parametricCurveStaysRisingAtFullStrength() {
        val extreme = ParametricCurve(shadows = 100f, darks = -100f, lights = 100f, highlights = -100f)
        var last = -1f
        for (i in 0..200) {
            val y = extreme.evaluate(i / 200f)
            assertTrue("falls at ${i / 200f}", y >= last - 1e-5f)
            last = y
        }
    }

    @Test
    fun bakedLutChainsParametricMasterAndChannelCurves() {
        val curve = ImportedToneCurve(
            master = PointCurve(listOf(CurvePoint(0f, 40f), CurvePoint(255f, 255f))),
            blue = PointCurve(listOf(CurvePoint(0f, 0f), CurvePoint(255f, 128f))),
        )
        val lut = curve.bake()
        assertEquals(256, lut.size)
        assertEquals(40f / 255f, lut.r(0f), 1e-3f)
        assertEquals(40f / 255f, lut.g(0f), 1e-3f)
        assertEquals(40f / 255f * 128f / 255f, lut.b(0f), 1e-3f)
        assertEquals(128f / 255f, lut.b(1f), 1e-3f)
    }

    @Test
    fun rawTemperatureRunsBackThroughPresetCamsSliderCurve() {
        assertEquals(0.0, LightroomPresetMapper.presetCamTemperature(LightroomPresetMapper.DAYLIGHT_KELVIN), 1e-9)
        assertTrue(LightroomPresetMapper.presetCamTemperature(7500.0) > 0.0)
        assertTrue(LightroomPresetMapper.presetCamTemperature(3200.0) < 0.0)
        assertEquals(-100.0, LightroomPresetMapper.presetCamTemperature(2000.0), 1e-9)
        assertEquals("beyond the slider end it clamps", 100.0, LightroomPresetMapper.presetCamTemperature(12000.0), 1e-9)
        // Round trip through the editor's own curve, so the importer can't drift from the engine.
        assertEquals("past the warm end it clamps", 100.0, LightroomPresetMapper.presetCamTemperature(9000.0), 1e-9)
        for (k in listOf(3500.0, 4500.0, 5000.0, 6000.0, 7000.0, 8500.0)) {
            val t = (LightroomPresetMapper.presetCamTemperature(k) / 100.0).toFloat()
            val mired = DevelopUniforms.miredShift(t).toDouble()
            assertEquals("round trip at $k K", 1e6 / LightroomPresetMapper.DAYLIGHT_KELVIN - 1e6 / k, mired, 1e-3)
        }
    }

    @Test
    fun catalogIsConsistent() {
        val names = LightroomFieldCatalog.fields.map { it.name }
        assertEquals("no duplicate names", names.size, names.toSet().size)
        for (f in LightroomFieldCatalog.fields.filter { it.support == FieldSupport.MAPPED }) {
            val p = f.param
            assertTrue("${f.name} needs a slider", p != null)
            if (p != null) assertEquals("${f.name} neutral is the slider default", p.default.toDouble(), f.neutral ?: Double.NaN, 1e-9)
        }
        val mapped = LightroomFieldCatalog.fields.mapNotNull { it.param }.toSet()
        for (p in listOf(DevelopParam.EXPOSURE, DevelopParam.MIX_MAGENTA_LUM, DevelopParam.BW_PURPLE, DevelopParam.GRADE_GLOBAL_LUM, DevelopParam.COLOR_NOISE_DETAIL, DevelopParam.GRAIN_ROUGHNESS)) {
            assertTrue("$p is reachable from a Lightroom setting", p in mapped)
        }
    }

    @Test
    fun everyPresetCamSliderHasALightroomSource() {
        val mapped = LightroomFieldCatalog.fields.mapNotNull { it.param }.toSet()
        // PresetCam's own colour profiles have no Lightroom counterpart, so their amount has none either.
        val missing = DevelopParam.entries.filter { it !in mapped && it.section != DevelopSection.PROFILE }
        assertTrue("No Lightroom source for: $missing", missing.isEmpty())
    }

    @Test
    fun missingListCoversTheBigGaps() {
        val missing = LightroomFieldCatalog.missingInPresetCam()
        val names = missing.values.flatten().map { it.name }.toSet()
        assertTrue(names.containsAll(listOf("ShadowTint", "Look", "MaskGroupBasedCorrections", "PointColors", "LensProfileEnable")))
        assertFalse("calibration primaries are applied now", "RedHue" in names)
        assertFalse("mapped sliders aren't missing", "Exposure2012" in names)
        assertFalse("the tone curve is applied now", "ParametricShadows" in names || "ToneCurvePV2012" in names)
        val md = LightroomFieldCatalog.missingAsMarkdown()
        assertFalse(md.contains("## Tone curve"))
        assertTrue(md.contains("## Calibration"))
    }

    @Test
    fun neutralCheckUnderstandsNumbersFlagsAndText() {
        val lens = LightroomFieldCatalog["LensProfileEnable"]
        assertTrue(lens?.isNeutral("0") == true)
        assertTrue(lens?.isNeutral("False") == true)
        assertFalse(lens?.isNeutral("1") == true)
        val profile = LightroomFieldCatalog["CameraProfile"]
        assertTrue(profile?.isNeutral("Adobe Standard") == true)
        assertFalse(profile?.isNeutral("Adobe Vivid") == true)
        assertTrue(LightroomFieldCatalog["CropBottom"]?.isNeutral("1.0") == true)
    }
}
