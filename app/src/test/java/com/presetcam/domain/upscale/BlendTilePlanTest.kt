package com.presetcam.domain.upscale

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlendTilePlanTest {
    private val cases = listOf(
        // length, tile, pad, overlap
        listOf(4000, 256, 16, 32),
        listOf(3000, 256, 32, 32),
        listOf(257, 256, 16, 32),
        listOf(1000, 64, 8, 8),
        listOf(129, 64, 8, 8),
        listOf(500, 100, 0, 0),
        listOf(500, 100, 10, 0),
        listOf(64, 64, 8, 8),
        listOf(30, 64, 8, 8),
    )

    @Test
    fun keptPartsCoverTheImageAndOverlapByExactlyTheBlend() {
        for ((length, tile, pad, overlap) in cases) {
            val spans = BlendAxis.spans(length, tile, pad, overlap)
            assertEquals(0, spans.first().keepStart)
            assertEquals(length, spans.last().keepEnd)
            assertEquals(0, spans.first().blendBefore)
            assertEquals(0, spans.last().blendAfter)
            spans.zipWithNext().forEach { (a, b) ->
                assertEquals("case $length/$tile/$pad/$overlap", a.keepEnd - overlap, b.keepStart)
                assertEquals(overlap, a.blendAfter)
                assertEquals(overlap, b.blendBefore)
                assertTrue("no three windows share a pixel", a.keepEnd <= b.keepEnd - b.blendAfter)
            }
        }
    }

    @Test
    fun windowsStayInsideTheImageAndInnerEdgesSkipThePadding() {
        for ((length, tile, pad, overlap) in cases) {
            val spans = BlendAxis.spans(length, tile, pad, overlap)
            if (length <= tile) {
                assertEquals(1, spans.size)
                continue
            }
            spans.forEachIndexed { i, s ->
                assertTrue(s.window >= 0 && s.window + tile <= length)
                if (i > 0) assertTrue("left padding", s.keepStart >= s.window + pad)
                if (i < spans.lastIndex) assertTrue("right padding", s.keepEnd <= s.window + tile - pad)
            }
        }
    }

    @Test
    fun weightsAddUpToOneAtEveryPixel() {
        for ((length, tile, pad, overlap) in cases) {
            for (scale in listOf(1, 2, 4)) {
                val sum = FloatArray(length * scale)
                BlendAxis.spans(length, tile, pad, overlap).forEach { s ->
                    val w = BlendAxis.weights(s, scale)
                    assertEquals(s.keepLength * scale, w.size)
                    w.forEachIndexed { i, v -> sum[s.keepStart * scale + i] += v }
                }
                sum.forEach { assertEquals("case $length/$tile/$pad/$overlap ×$scale", 1f, it, 1e-5f) }
            }
        }
    }

    @Test
    fun theRampIsSymmetricAndSmooth() {
        assertEquals(0f, BlendAxis.rise(0f), 1e-6f)
        assertEquals(0.5f, BlendAxis.rise(0.5f), 1e-6f)
        assertEquals(1f, BlendAxis.rise(1f), 1e-6f)
        for (i in 0..100) {
            val t = i / 100f
            assertEquals(1f, BlendAxis.rise(t) + BlendAxis.rise(1 - t), 1e-6f)
        }
    }

    @Test
    fun planCrossesColumnsAndRows() {
        val plan = BlendTilePlan(4000, 3000, 256, 16, BlendTilePlan.defaultOverlap(256, 16))
        assertEquals(plan.columns.size * plan.rows.size, plan.tiles)
        assertEquals(21, plan.columns.size)
        assertEquals(16, plan.rows.size)
    }

    @Test
    fun defaultOverlapIsAnEighthOfTheTileWithinLimits() {
        assertEquals(32, BlendTilePlan.defaultOverlap(256, 16))
        assertEquals(32, BlendTilePlan.defaultOverlap(256, 32))
        assertEquals(8, BlendTilePlan.defaultOverlap(64, 8))
        assertEquals(64, BlendTilePlan.defaultOverlap(512, 0))
        assertEquals(3, BlendTilePlan.defaultOverlap(16, 4))
    }

    @Test(expected = IllegalArgumentException::class)
    fun refusesATileWithNoRoomForTheOverlap() {
        BlendAxis.spans(1000, 64, 24, 8)
    }
}
