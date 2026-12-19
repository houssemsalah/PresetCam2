package com.presetcam.domain.mask

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RangeMasksTest {
    @Test
    fun colourRangeSelectsThePickedColourOnly() {
        val image = MaskTestImages.redBlue()
        val red = ColourSampler.sample(image, 8, 16, MaskPoint(8f, 16f))
        val m = RangeMasks.colour(MaskShape.ColourRange(listOf(red)), LabImage.of(image))
        assertTrue(MaskTestImages.mean(m, 0, 0, 28, 32) > 0.95f)
        assertTrue(MaskTestImages.mean(m, 36, 0, 64, 32) < 0.02f)
    }

    @Test
    fun colourRangeKeepsAColourAcrossLightAndShadow() {
        // A red that gets darker to the right, as on a shaded wall.
        val image = MaskTestImages.rgb(60, 4) { x, _ -> val k = 1f - x / 120f; floatArrayOf(0.85f * k, 0.12f * k, 0.1f * k) }
        val sample = ColourSampler.sample(image, 2, 2, MaskPoint(2f, 2f))
        val m = RangeMasks.colour(MaskShape.ColourRange(listOf(sample), refine = 50f), LabImage.of(image))
        assertTrue("shaded red still selected: ${m[50, 2]}", m[50, 2] > 0.5f)
    }

    @Test
    fun neutralSamplesDontSelectBlackAndWhite() {
        val image = MaskTestImages.ramp()
        val grey = ColourSampler.sample(image, 50, 2, MaskPoint(50f, 2f), radius = 0)
        val m = RangeMasks.colour(MaskShape.ColourRange(listOf(grey)), LabImage.of(image))
        assertTrue(m[50, 2] > 0.9f)
        assertEquals(0f, m[2, 2], 0.02f)
        assertEquals(0f, m[98, 2], 0.02f)
    }

    @Test
    fun moreRefineReachesFurther() {
        assertTrue(RangeMasks.reach(0f) < RangeMasks.reach(50f))
        assertTrue(RangeMasks.reach(50f) < RangeMasks.reach(100f))
        assertEquals(RangeMasks.REFINE_MIN_DISTANCE, RangeMasks.reach(0f), 1e-6f)
        assertEquals(RangeMasks.REFINE_MAX_DISTANCE, RangeMasks.reach(100f), 1e-6f)
    }

    @Test
    fun twoSamplesSelectBothColours() {
        val image = MaskTestImages.redBlue()
        val red = ColourSampler.sample(image, 8, 16, MaskPoint(8f, 16f))
        val blue = ColourSampler.sample(image, 56, 16, MaskPoint(56f, 16f))
        val m = RangeMasks.colour(MaskShape.ColourRange(listOf(red, blue)), LabImage.of(image))
        assertTrue(MaskTestImages.mean(m, 0, 0, 64, 32) > 0.95f)
    }

    @Test
    fun luminanceRangeSelectsTheBandWithSoftEdges() {
        val image = MaskTestImages.ramp()
        val lab = LabImage.of(image)
        val m = RangeMasks.luminance(MaskShape.LuminanceRange(0.5f, 0.7f, 0.1f, 0.1f), lab)
        // Find columns by their OKLab lightness rather than by sRGB value.
        for (x in 0 until 101) {
            val l = lab.l[x, 0]
            val v = m[x, 0]
            when {
                l in 0.5f..0.7f -> assertEquals("x=$x", 1f, v, 1e-5f)
                l <= 0.4f || l >= 0.8f -> assertEquals("x=$x", 0f, v, 1e-5f)
                else -> assertTrue("x=$x", v in 0f..1f)
            }
        }
    }

    @Test
    fun zeroFalloffIsAHardStep() {
        assertEquals(1f, RangeMasks.band(0.5f, 0.5f, 0.6f, 0f, 0f), 0f)
        assertEquals(0f, RangeMasks.band(0.49f, 0.5f, 0.6f, 0f, 0f), 0f)
        assertEquals(0f, RangeMasks.band(0.61f, 0.5f, 0.6f, 0f, 0f), 0f)
    }

    @Test
    fun depthRangeUsesTheDepthMapAtPhotoPositions() {
        // Closeness rises left to right across a 400 px wide photo, stored as a 4 px map.
        val depth = PhotoPlane(com.presetcam.domain.image.Plane(4, 1, floatArrayOf(0f, 0.33f, 0.67f, 1f)), 400f, 100f)
        val target = MaskTarget.wholePhoto(400, 100, 40, 10)
        val m = RangeMasks.depth(MaskShape.DepthRange(0.8f, 1f, 0.05f), depth, target)
        assertEquals(0f, m[2, 5], 1e-5f)
        assertEquals(1f, m[39, 5], 1e-5f)
    }

    @Test
    fun oklabMatchesReferenceValues() {
        val out = FloatArray(3)
        MaskColour.oklab(1f, 1f, 1f, out)
        assertEquals(1f, out[0], 1e-3f)
        assertEquals(0f, out[1], 1e-3f)
        assertEquals(0f, out[2], 1e-3f)
        // Pure sRGB red: L 0.628, a 0.225, b 0.126 (Ottosson's reference).
        MaskColour.oklab(1f, 0f, 0f, out)
        assertEquals(0.628f, out[0], 2e-3f)
        assertEquals(0.225f, out[1], 2e-3f)
        assertEquals(0.126f, out[2], 2e-3f)
    }
}
