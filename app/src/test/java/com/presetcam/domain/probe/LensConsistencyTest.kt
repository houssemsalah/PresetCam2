package com.presetcam.domain.probe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LensConsistencyTest {
    private fun sample(id: String, focal: Float, r: Float, g: Float, b: Float) = LensSample(id, focal, r, g, b, 100, 10_000_000L)

    @Test
    fun theLensClosestTo24mmIsTheReference() {
        val report = LensConsistency.analyze(
            listOf(sample("6", 13f, 120f, 120f, 120f), sample("2", 23f, 120f, 120f, 120f), sample("7", 72f, 120f, 120f, 120f)),
            0L,
        )
        assertEquals("2", report.referenceId)
        assertEquals("Main", report.referenceName)
        assertTrue(report.differences.all { it.matches })
        assertTrue(report.findings.first().startsWith("Every lens matches"))
    }

    @Test
    fun aCoolerDarkerLensIsReported() {
        val main = sample("2", 23f, 130f, 120f, 110f)
        val wide = sample("6", 13f, 105f, 100f, 105f)
        val d = LensConsistency.compare(wide, main)
        assertTrue(d.brightnessEv < -0.3f)
        assertTrue(d.warmthPercent < -10f)
        assertFalse(d.matches)
        val text = LensConsistency.findings(listOf(d), "Main", listOf(main, wide)).single()
        assertTrue(text, text.startsWith("Ultra wide:") && "darker" in text && "cooler" in text)
    }

    @Test
    fun aMagentaCastIsReported() {
        val d = LensConsistency.compare(sample("7", 120f, 128f, 116f, 128f), sample("2", 23f, 120f, 120f, 120f))
        assertTrue(d.tintPercent < -5f)
        assertEquals("5x telephoto", d.name)
    }

    @Test
    fun equivalentFocalAndYuvConversion() {
        assertEquals(22.7f, LensConsistency.equivalentFocal(6.3f, 9.6f, 7.2f), 0.1f)
        val (r, g, b) = LensConsistency.rgb(128f, 128f, 128f)
        assertEquals(128f, r, 0.01f)
        assertEquals(128f, g, 0.01f)
        assertEquals(128f, b, 0.01f)
        val warm = LensConsistency.rgb(128f, 118f, 140f)
        assertTrue(warm.first > warm.third)
    }

    @Test
    fun failedLensesAreListedAndDarkScenesRefused() {
        val report = LensConsistency.analyze(listOf(sample("2", 23f, 2f, 2f, 2f), LensSample("6", 13f, error = "in use")), 0L)
        assertEquals("", report.referenceId)
        assertTrue(report.findings.single().startsWith("No lens"))
        val ok = LensConsistency.analyze(listOf(sample("2", 23f, 120f, 120f, 120f), LensSample("6", 13f, error = "in use")), 0L)
        assertTrue(ok.findings.any { it.contains("in use") })
        assertTrue(LensConsistency.toMarkdown(ok).contains("| Main (23 mm) | 2 | reference"))
    }
}
