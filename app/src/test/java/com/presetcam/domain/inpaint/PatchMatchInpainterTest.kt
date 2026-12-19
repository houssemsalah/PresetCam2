package com.presetcam.domain.inpaint

import com.presetcam.domain.inpaint.InpaintTestImages.meanAbsError
import com.presetcam.domain.inpaint.InpaintTestImages.meanRed
import com.presetcam.domain.inpaint.InpaintTestImages.paintSquare
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PatchMatchInpainterTest {
    @Test
    fun `fill continues a striped texture through a removed object`() {
        val truth = InpaintTestImages.stripes(128, 128)
        val photo = truth.copy()
        val hole = paintSquare(photo, 48, 48, 28)
        val result = PatchMatchInpainter().fill(photo, hole)
        assertTrue("red object left behind", meanRed(result.image, hole) < 0.15f)
        val err = meanAbsError(result.image, truth, hole)
        assertTrue("fill error $err too high for a regular texture", err < 0.08f)
        assertTrue(result.searchedLevels >= 2)
    }

    @Test
    fun `known pixels are never changed`() {
        val photo = InpaintTestImages.ramp(96, 80)
        val before = photo.copy()
        val hole = paintSquare(photo, 30, 20, 16)
        val keep = photo.copy()
        val result = PatchMatchInpainter().fill(photo, hole)
        for (i in 0 until photo.pixelCount) {
            if (hole.hole[i]) continue
            for (c in 0 until 3) assertEquals(keep.data[i * 3 + c], result.image.data[i * 3 + c], 0f)
        }
        assertFalse(before.data.contentEquals(keep.data))
    }

    @Test
    fun `same seed gives the same fill`() {
        val photo = InpaintTestImages.stripes(80, 80)
        val hole = paintSquare(photo, 30, 30, 14)
        val a = PatchMatchInpainter().fill(photo, hole).image
        val b = PatchMatchInpainter().fill(photo, hole).image
        assertArrayEquals(a.data, b.data, 0f)
    }

    @Test
    fun `fill never copies from protected pixels`() {
        // A grey photo with one bright green block that must not be used, and a red object.
        val photo = InpaintImage(100, 100)
        for (y in 0 until 100) for (x in 0 until 100) photo.set(x, y, 0.4f, 0.4f, 0.4f)
        val protect = HoleMask(100, 100)
        for (y in 10 until 40) for (x in 10 until 40) {
            photo.set(x, y, 0.1f, 0.9f, 0.1f)
            protect[x, y] = true
        }
        val hole = paintSquare(photo, 45, 45, 20)
        val result = PatchMatchInpainter().fill(photo, hole, exclude = protect)
        for (i in 0 until photo.pixelCount) {
            if (!hole.hole[i]) continue
            assertTrue("green copied into the fill", result.image.data[i * 3 + 1] < 0.6f)
        }
    }

    @Test
    fun `synthesis region covers the hole and a ring around it`() {
        val photo = InpaintTestImages.ramp(64, 64)
        val hole = paintSquare(photo, 20, 20, 10)
        val result = PatchMatchInpainter().fill(photo, hole)
        for (i in 0 until photo.pixelCount) if (hole.hole[i]) assertTrue(result.synthesisRegion.hole[i])
        assertTrue(result.synthesisRegion.holeCount > hole.holeCount)
        // Every hole pixel got a source patch.
        for (i in 0 until photo.pixelCount) if (hole.hole[i]) assertTrue(result.sourceOf[i] >= 0)
    }

    @Test
    fun `a guide image sets the starting layout`() {
        val photo = InpaintTestImages.stripes(96, 96)
        val hole = paintSquare(photo, 36, 36, 24)
        val guide = InpaintTestImages.stripes(96, 96)
        val result = PatchMatchInpainter().fill(photo, hole, guide = guide)
        assertTrue(meanAbsError(result.image, guide, hole) < 0.08f)
    }

    @Test
    fun `an empty mask returns the photo unchanged`() {
        val photo = InpaintTestImages.ramp(40, 30)
        val result = PatchMatchInpainter().fill(photo, HoleMask(40, 30))
        assertArrayEquals(photo.data, result.image.data, 0f)
        assertEquals(0, result.levels)
    }

    @Test(expected = InpaintCancelledException::class)
    fun `cancelling stops the fill`() {
        val photo = InpaintTestImages.stripes(64, 64)
        val hole = paintSquare(photo, 20, 20, 16)
        PatchMatchInpainter().fill(photo, hole, cancel = { true })
    }

    @Test
    fun `large levels skip the random search but still fill`() {
        val truth = InpaintTestImages.stripes(160, 160)
        val photo = truth.copy()
        val hole = paintSquare(photo, 60, 60, 30)
        val result = PatchMatchInpainter(PatchMatchSettings(maxSearchPixels = 10_000)).fill(photo, hole)
        assertTrue(result.searchedLevels < result.levels)
        assertTrue(meanRed(result.image, hole) < 0.15f)
        assertTrue(meanAbsError(result.image, truth, hole) < 0.12f)
    }
}
