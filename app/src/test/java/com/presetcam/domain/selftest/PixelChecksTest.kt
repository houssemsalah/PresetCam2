package com.presetcam.domain.selftest

import com.presetcam.domain.develop.DevelopParam
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class PixelChecksTest {
    private val w = 320
    private val h = 240
    private val chart = TestChart.render(w, h)

    private fun map(px: IntArray, f: (Int, Int, Int) -> Triple<Int, Int, Int>): IntArray = IntArray(px.size) { i ->
        val c = px[i]
        val (r, g, b) = f((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)
        TestChart.rgb(r, g, b)
    }

    private fun brighten(px: IntArray, amount: Int) = map(px) { r, g, b -> Triple(r + amount, g + amount, b + amount) }

    @Test
    fun hueOfPrimaries() {
        assertEquals(0.0, PixelStats.hue(TestChart.rgb(255, 0, 0)), 0.5)
        assertEquals(120.0, PixelStats.hue(TestChart.rgb(0, 255, 0)), 0.5)
        assertEquals(240.0, PixelStats.hue(TestChart.rgb(0, 0, 255)), 0.5)
        assertTrue(PixelStats.hue(TestChart.rgb(90, 90, 90)).isNaN())
        assertEquals(-20.0, PixelStats.hueDelta(10.0, 350.0), 1e-9)
    }

    @Test
    fun chartPatchesHaveTheirBandHues() {
        TestChart.BANDS.forEachIndexed { i, (_, hue) ->
            val rect = TestChart.bandPatch(i, w, h)
            val mask = BooleanArray(chart.size) { k -> rect.contains(k % w, k / w) }
            assertEquals("band $i", 0.0, PixelStats.hueDelta(hue, PixelStats.meanHue(chart, mask)), 2.0)
        }
        assertTrue(PixelStats.share(PixelStats.skinMask(chart)) > 0.01)
        assertTrue(PixelStats.noise(chart, w, h, TestChart.Region.NOISE.rect(w, h)) > 4)
        assertTrue(PixelStats.noise(chart, w, h, TestChart.midGrey(w, h)) < 0.5)
        assertTrue(PixelStats.rampStep(chart, w, h, TestChart.Region.RAMP.rect(w, h)) < 3)
    }

    @Test
    fun brighterExposurePassesAndNoChangeFails() {
        val e = SliderChecks.expectation(DevelopParam.EXPOSURE)
        val ok = SliderChecks.judge("Exposure", e, chart, brighten(chart, -30), chart, brighten(chart, 30), w, h)
        assertEquals(ok.problems.toString(), CaseStatus.PASS, ok.status)
        val none = SliderChecks.judge("Exposure", e, chart, chart, chart, chart, w, h)
        assertEquals(CaseStatus.FAIL, none.status)
        val wrong = SliderChecks.judge("Exposure", e, chart, brighten(chart, 30), chart, brighten(chart, -30), w, h)
        assertEquals(CaseStatus.FAIL, wrong.status)
    }

    @Test
    fun allBlackAtHalfIsABlocker() {
        val e = SliderChecks.expectation(DevelopParam.CONTRAST)
        val black = IntArray(chart.size) { TestChart.rgb(0, 0, 0) }
        val j = SliderChecks.judge("Contrast", e, chart, chart, black, chart, w, h)
        assertEquals(CaseStatus.FAIL, j.status)
        assertEquals(Severity.P0, j.severity)
    }

    @Test
    fun warmerTemperatureIsMeasured() {
        val e = SliderChecks.expectation(DevelopParam.TEMPERATURE)
        val cool = map(chart) { r, g, b -> Triple(r - 15, g, b + 15) }
        val warm = map(chart) { r, g, b -> Triple(r + 15, g, b - 15) }
        assertEquals(CaseStatus.PASS, SliderChecks.judge("Temp", e, chart, cool, chart, warm, w, h).status)
    }

    @Test
    fun bandingIsCaught() {
        val e = SliderChecks.expectation(DevelopParam.EXPOSURE)
        val posterised = map(chart) { r, g, b -> Triple((r / 32) * 32, (g / 32) * 32, (b / 32) * 32) }
        val j = SliderChecks.judge("Exposure", e, chart, brighten(chart, -30), posterised, brighten(chart, 30), w, h)
        assertTrue(j.problems.toString(), j.problems.any { it.contains("Banding") })
    }

    @Test
    fun skinHueDriftIsCaughtForToneSliders() {
        val e = SliderChecks.expectation(DevelopParam.CLARITY)
        val green = map(chart) { r, g, b -> Triple((r * 0.8).roundToInt(), (g * 1.15).roundToInt(), b) }
        val j = SliderChecks.judge("Clarity", e, chart, chart, green, brighten(chart, 2), w, h)
        assertTrue(j.problems.toString(), j.problems.any { it.contains("Skin") })
    }

    @Test
    fun everySliderHasAnExpectationAndValues() {
        DevelopParam.entries.forEach { p ->
            val v = SliderChecks.values(p)
            assertTrue("${p.name} values ${v}", v.low <= v.mid && v.mid <= v.high)
            assertTrue("${p.name} low out of range", v.low >= p.min - 1e-3f && v.high <= p.max + 1e-3f)
            SliderChecks.expectation(p)
        }
        assertEquals(DevelopParam.BW to 1f, SliderChecks.expectation(DevelopParam.BW_RED).context.entries.single().toPair())
    }

    @Test
    fun contrastRatioMatchesWcag() {
        assertEquals(21.0, PixelStats.contrastRatio(TestChart.rgb(0, 0, 0), TestChart.rgb(255, 255, 255)), 0.01)
        assertEquals(1.0, PixelStats.contrastRatio(TestChart.rgb(80, 80, 80), TestChart.rgb(80, 80, 80)), 0.001)
    }

    @Test
    fun uxRulesFlagSmallUnnamedAndOverlappingTargets() {
        val screen = ScreenInfo(1440, 3120, 3.5f, 100, 100)
        val nodes = listOf(
            UiNode(100, 500, 100 + 168, 500 + 168, clickable = true, name = "Shutter", text = null),
            UiNode(400, 500, 400 + 100, 500 + 100, clickable = true, name = "", text = null),
            UiNode(410, 510, 410 + 168, 510 + 168, clickable = true, name = "Flash", text = null),
            UiNode(0, 1000, 600, 1060, clickable = false, name = "Long label", text = "Long label", textOverflow = true, fontSp = 9f, contrast = 2.0),
        )
        assertEquals(CaseStatus.WARN, UxRules.check("TAP", nodes, screen, null).status)
        assertEquals(CaseStatus.WARN, UxRules.check("NAME", nodes, screen, null).status)
        assertEquals(CaseStatus.WARN, UxRules.check("OVERLAP", nodes, screen, null).status)
        assertEquals(CaseStatus.WARN, UxRules.check("TEXT", nodes, screen, null).status)
        assertEquals(CaseStatus.WARN, UxRules.check("SIZE", nodes, screen, null).status)
        assertEquals(CaseStatus.WARN, UxRules.check("CONTRAST", nodes, screen, null).status)
        assertEquals(CaseStatus.PASS, UxRules.check("BOUNDS", nodes, screen, null).status)
        assertEquals(CaseStatus.PASS, UxRules.check("OPEN", nodes, screen, 300).status)
        assertEquals(CaseStatus.FAIL, UxRules.check("OPEN", nodes, screen, 2500).status)
    }

    @Test
    fun partlyScrolledTargetsAreNotMeasuredAsSmall() {
        val screen = ScreenInfo(1080, 2400, 3f)
        val row = UiNode(0, 2313, 1080, 2400, clickable = true, name = "Auto lens switching", text = null, clipped = true)
        val whole = UiNode(0, 900, 1080, 1100, clickable = true, name = "Grid", text = null)
        val j = UxRules.check("TAP", listOf(row, whole), screen, null)
        assertEquals(CaseStatus.PASS, j.status)
        assertEquals(1.0, j.metrics["partly_scrolled_targets"])
    }

    @Test
    fun photoVerdicts() {
        val ok = Verdicts.photo("Photo 1x", PhotoFacts(saved = true, widthPx = 4000, heightPx = 3000, summary = PixelStats.summary(chart, w, h), shutterToSavedMs = 600), Severity.P0)
        assertEquals(ok.problems.toString(), CaseStatus.PASS, ok.status)
        assertEquals(CaseStatus.FAIL, Verdicts.photo("x", PhotoFacts(saved = false, error = "bound failed"), Severity.P0).status)
        val black = PixelStats.summary(IntArray(chart.size) { TestChart.rgb(1, 1, 1) }, w, h)
        assertEquals(CaseStatus.FAIL, Verdicts.photo("x", PhotoFacts(saved = true, widthPx = 4000, heightPx = 3000, summary = black), Severity.P1).status)
        // Over the time limit fails (Dec 25: slow saves only warned and stayed slow).
        assertEquals(CaseStatus.FAIL, Verdicts.photo("x", PhotoFacts(saved = true, widthPx = 4000, heightPx = 3000, shutterToSavedMs = 2000), Severity.P1).status)
        assertEquals(CaseStatus.FAIL, Verdicts.photo("x", PhotoFacts(saved = true, widthPx = 4000, heightPx = 3000, shutterToSavedMs = 1600, budgetMs = 1500), Severity.P1).status)
    }

    @Test
    fun usabilityRuleSkipsWithoutData() {
        FullTestPlan.Rule.entries.forEach { rule ->
            assertEquals(rule.name, CaseStatus.SKIP, Verdicts.usability(rule, emptyMap()).status)
        }
        val r = Verdicts.usability(
            FullTestPlan.Rule.SHUTTER_TO_SAVED,
            mapOf("CAM-ZOOM-02" to CaseResult("CAM-ZOOM-02", CaseStatus.PASS, "", timingsMs = mapOf("shutter_to_saved" to 900L))),
        )
        assertEquals(CaseStatus.PASS, r.status)
    }
}
