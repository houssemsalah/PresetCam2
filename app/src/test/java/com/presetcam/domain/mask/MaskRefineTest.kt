package com.presetcam.domain.mask

import com.presetcam.domain.image.Plane
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MaskRefineTest {
    /** A 128×128 photo: a bright square (32..95) on a dark background. */
    private val photo = MaskTestImages.rgb(128, 128) { x, y ->
        if (x in 32..95 && y in 32..95) floatArrayOf(0.85f, 0.75f, 0.6f) else floatArrayOf(0.1f, 0.15f, 0.25f)
    }

    /** What a 16×16 model sees of it: the square, but with blurry, blocky edges. */
    private val coarse: Plane = run {
        val p = Plane(16, 16)
        for (y in 0 until 16) for (x in 0 until 16) {
            p.values[y * 16 + x] = when {
                x in 4..11 && y in 4..11 -> 1f
                x in 3..12 && y in 3..12 -> 0.4f
                else -> 0f
            }
        }
        p
    }

    @Test
    fun refinementSnapsTheEdgeToThePhoto() {
        val refined = MaskRefine.refineSegmentation(coarse, photo, edgeAdherence = 0.8f)
        assertEquals(128, refined.width)
        // Just inside and just outside the true edge, a few pixels away from it.
        // The model's soft one-pixel band (8 photo pixels) becomes a step at the photo's edge.
        val step = refined[32, 64] - refined[31, 64]
        assertTrue("step $step", step > 0.6f)
        assertTrue("inside ${refined[34, 64]}", refined[34, 64] > 0.95f)
        assertTrue(refined[64, 64] > 0.95f)
        assertTrue(refined[5, 5] < 0.05f)
        // A plain upscale spreads the same edge over several pixels.
        val up = com.presetcam.domain.image.Raster.upsample(Plane(16, 16, coarse.values.copyOf()), 128, 128)
        assertTrue(up[32, 64] - up[31, 64] < 0.3f)
    }

    @Test
    fun refinedValuesStayInRange() {
        val refined = MaskRefine.refineSegmentation(coarse, photo)
        assertTrue(refined.values.all { it in 0f..1f })
    }

    @Test
    fun greyGuidedFilterKeepsAFlatInputFlat() {
        val guide = MaskTestImages.ramp(64, 8).r
        val flat = Plane(64, 8, FloatArray(512) { 0.3f })
        val out = MaskRefine.guided(guide, flat, 3, 1e-3f, 1)
        assertTrue(out.values.all { kotlin.math.abs(it - 0.3f) < 1e-3f })
    }

    @Test
    fun fastGuidedFilterIsCloseToTheFullOne() {
        val input = MaskRefine.guidedColour(photo, blurredSquare(), 6, 1e-3f, 1)
        val fast = MaskRefine.guidedColour(photo, blurredSquare(), 6, 1e-3f, 2)
        var worst = 0f
        for (i in input.values.indices) worst = maxOf(worst, kotlin.math.abs(input.values[i] - fast.values[i]))
        assertTrue("worst $worst", worst < 0.2f)
    }

    private fun blurredSquare(): Plane = com.presetcam.domain.image.Raster.upsample(Plane(16, 16, coarse.values.copyOf()), 128, 128)

}
