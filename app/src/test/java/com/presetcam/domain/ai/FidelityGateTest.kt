package com.presetcam.domain.ai

import com.presetcam.domain.retouch.RgbImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FidelityGateTest {

    private val still = listOf(0f, 0f, 0f)

    @Test
    fun aFewSlightlyOffBlocksInALargePhotoPass() {
        // The case from the screen tour: 52,224 blocks, 44 a little over 0.12 (worst 0.137), nothing else wrong.
        val report = FidelityReport(0.0067f, 0.137f, still, 52_224, outliers = 44)
        assertTrue(report.passed)
        assertEquals(104, FidelityReport.allowedOutliers(52_224))
    }

    @Test
    fun aSmallImageAllowsNoBlockOverTheLine() {
        assertFalse(FidelityReport(0.002f, 0.13f, still, 1_024, outliers = 1).passed)
    }

    @Test
    fun manyBlocksOverTheLineFail() {
        assertFalse(FidelityReport(0.008f, 0.15f, still, 52_224, outliers = 200).passed)
    }

    @Test
    fun oneBlockFarOffFailsAtAnySize() {
        // An invented shape: far off even in one block.
        assertFalse(FidelityReport(0.002f, 0.35f, still, 2_000_000, outliers = 1).passed)
    }

    @Test
    fun colourShiftAndMeanStillFail() {
        assertFalse(FidelityReport(0.002f, 0.05f, listOf(0.02f, 0f, 0f), 52_224).passed)
        assertFalse(FidelityReport(0.03f, 0.05f, still, 52_224).passed)
    }

    @Test
    fun theMeterCountsBlocksOverTheLine() {
        val w = 64
        val input = RgbImage.blank(w, w).also { img -> img.channels.forEach { p -> p.values.fill(0.5f) } }
        val output = RgbImage.blank(w, w).also { img -> img.channels.forEach { p -> p.values.fill(0.5f) } }
        // Two 8x8 blocks raised by 0.15: two outliers, worst 0.15.
        for (y in 0 until 8) for (x in 0 until 16) output.channels.forEach { it.values[y * w + x] = 0.65f }
        val meter = FidelityMeter(1)
        meter.add(input, 0, 0, w, w, output)
        val report = meter.report()
        assertEquals(64, report.blocks)
        assertEquals(2, report.outliers)
        assertEquals(0.15f, report.worstBlock, 1e-4f)
        assertFalse(report.passed)
    }
}
