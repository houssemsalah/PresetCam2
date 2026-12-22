package com.presetcam.ui.editor.crop

import com.presetcam.domain.geometry.AspectPreset
import com.presetcam.domain.geometry.CropHandle
import com.presetcam.domain.geometry.CropRect
import com.presetcam.domain.geometry.CropSolver
import com.presetcam.domain.geometry.GeometrySettings
import com.presetcam.domain.geometry.GeometryTransform
import com.presetcam.domain.geometry.RectD
import com.presetcam.domain.geometry.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CropModelTest {
    private val w = 4000
    private val h = 3000
    private val model = CropModel(w, h)

    private fun ratioOf(s: GeometrySettings): Double {
        val r = model.cropPixels(s)
        return r.width / r.height
    }

    /** No empty corner: every corner of the crop lies on the turned picture. */
    private fun assertNoEmptyCorner(s: GeometrySettings) {
        val t = GeometryTransform(w, h, s)
        val r = t.cropRect
        val outline = t.outline()
        for (c in r.corners) assertTrue("corner $c of $r is off the picture at ${s.straighten}°", outline.contains(c, 1e-3))
        assertTrue(CropSolver(t).fits(RectD(r.left + 1e-3, r.top + 1e-3, r.right - 1e-3, r.bottom - 1e-3)))
    }

    @Test
    fun eachShapeGivesItsRatio() {
        val s = GeometrySettings()
        assertEquals(1.0, ratioOf(model.withAspect(s, AspectPreset.SQUARE)), 1e-3)
        assertEquals(4.0 / 5.0, ratioOf(model.withAspect(s, AspectPreset.R4_5)), 1e-3)
        assertEquals(3.0 / 4.0, ratioOf(model.withAspect(s, AspectPreset.R3_4)), 1e-3)
        assertEquals(16.0 / 9.0, ratioOf(model.withAspect(s, AspectPreset.R16_9)), 1e-3)
        assertEquals(4000.0 / 3000.0, ratioOf(model.withAspect(s, AspectPreset.ORIGINAL)), 1e-3)
    }

    @Test
    fun aShapeTakesTheLargestBoxThatFits() {
        // A 1:1 box on a 4:3 photo is as tall as the photo; 16:9 is as wide.
        val square = model.cropPixels(model.withAspect(GeometrySettings(), AspectPreset.SQUARE))
        assertEquals(3000.0, square.height, 1.0)
        val wide = model.cropPixels(model.withAspect(GeometrySettings(), AspectPreset.R16_9))
        assertEquals(4000.0, wide.width, 1.0)
        assertEquals(2250.0, wide.height, 1.0)
    }

    @Test
    fun freeKeepsTheBoxAsItIs() {
        val s = GeometrySettings(crop = CropRect(0.1f, 0.2f, 0.6f, 0.9f))
        assertEquals(s.crop, model.withAspect(s, AspectPreset.FREE).crop)
    }

    @Test
    fun turningTheShapeOnItsSideSwapsTheRatio() {
        val s = model.withAspect(GeometrySettings(), AspectPreset.R4_5)
        val turned = model.swapOrientation(s)
        assertEquals(AspectPreset.R5_4, turned.aspectPreset)
        assertEquals(5.0 / 4.0, ratioOf(turned), 1e-3)
        // A square has no twin.
        val square = model.withAspect(GeometrySettings(), AspectPreset.SQUARE)
        assertEquals(square, model.swapOrientation(square))
    }

    @Test
    fun straightenLeavesNoEmptyCorner() {
        for (preset in CropModel.ASPECTS) {
            var s = model.withAspect(GeometrySettings(), preset)
            for (deg in listOf(-45f, -30f, -12.5f, -3f, 0.7f, 5f, 20f, 44.9f, 45f)) {
                s = model.straightened(s, deg)
                assertNoEmptyCorner(s)
            }
        }
    }

    @Test
    fun straightenKeepsTheShapeAndStaysInRange() {
        val s = model.straightened(model.withAspect(GeometrySettings(), AspectPreset.R4_5), 12f)
        assertEquals(4.0 / 5.0, ratioOf(s), 1e-3)
        assertEquals(45f, model.straightened(s, 80f).straighten, 0f)
        assertEquals(-45f, model.straightened(s, -80f).straighten, 0f)
    }

    @Test
    fun straightenThenLevelGivesTheWholePhotoBack() {
        val tilted = model.straightened(model.withAspect(GeometrySettings(), AspectPreset.ORIGINAL), 15f)
        val level = model.straightened(tilted, 0f)
        val r = model.cropPixels(level)
        assertEquals(4000.0, r.width, 2.0)
        assertEquals(3000.0, r.height, 2.0)
    }

    @Test
    fun quarterTurnsAndFlipsKeepTheCropInside() {
        var s = model.straightened(model.withAspect(GeometrySettings(), AspectPreset.R4_5), 8f)
        s = model.rotatedClockwise(s)
        assertEquals(1, s.quarterTurns)
        assertNoEmptyCorner(s)
        s = model.flippedHorizontally(s)
        assertNoEmptyCorner(s)
        s = model.flippedVertically(s)
        assertNoEmptyCorner(s)
        s = model.rotatedCounterClockwise(model.rotatedCounterClockwise(s))
        assertEquals(3, s.quarterTurns)
        assertNoEmptyCorner(s)
    }

    @Test
    fun resetGoesBackToThePhotoAsShot() {
        val s = model.rotatedClockwise(model.straightened(model.withAspect(GeometrySettings(), AspectPreset.SQUARE), 10f))
        assertEquals(GeometrySettings.NONE, model.reset(s))
    }

    @Test
    fun resetCropFillsThePictureAgain() {
        val small = GeometrySettings(aspectPreset = AspectPreset.SQUARE, crop = CropRect(0.4f, 0.4f, 0.55f, 0.6f))
        val r = model.cropPixels(model.resetCrop(small))
        assertEquals(3000.0, r.height, 1.0)
        assertEquals(1.0, r.width / r.height, 1e-3)
    }

    @Test
    fun startFixesACropThatNoLongerFits() {
        // Straighten saved without a refit (an older edit): the screen opens with a crop that fits.
        val s = model.start(GeometrySettings(straighten = 20f))
        assertNoEmptyCorner(s)
    }

    @Test
    fun movingAndResizingStayInside() {
        val s = model.straightened(model.withAspect(GeometrySettings(), AspectPreset.SQUARE), 10f)
        val smaller = model.resized(s, CropHandle.TOP_LEFT, Vec2(1500.0, 1200.0))
        assertEquals(1.0, ratioOf(smaller), 1e-3)
        assertNoEmptyCorner(smaller)
        val moved = model.moved(smaller, 10_000.0, -10_000.0)
        assertNoEmptyCorner(moved)
    }

    @Test
    fun handlesAreFoundNearCornersAndSides() {
        val r = RectD(100.0, 100.0, 500.0, 400.0)
        assertEquals(CropHandle.TOP_LEFT, CropModel.handleAt(r, Vec2(110.0, 95.0), 30.0))
        assertEquals(CropHandle.BOTTOM_RIGHT, CropModel.handleAt(r, Vec2(490.0, 410.0), 30.0))
        assertEquals(CropHandle.TOP, CropModel.handleAt(r, Vec2(300.0, 90.0), 30.0))
        assertEquals(CropHandle.RIGHT, CropModel.handleAt(r, Vec2(505.0, 250.0), 30.0))
        assertNull(CropModel.handleAt(r, Vec2(300.0, 250.0), 30.0))
        assertNull(CropModel.handleAt(r, Vec2(800.0, 800.0), 30.0))
    }

    @Test
    fun fitCentresTheFrameAndRoundTrips() {
        val fit = FrameFit.of(androidx.compose.ui.geometry.Size(1000f, 1000f), 4000, 3000)
        assertEquals(0.25f, fit.scale, 1e-6f)
        assertEquals(0f, fit.dx, 1e-3f)
        assertEquals(125f, fit.dy, 1e-3f)
        val p = Vec2(1234.0, 567.0)
        val back = fit.toFrame(fit.toCanvas(p))
        assertEquals(p.x, back.x, 1e-2)
        assertEquals(p.y, back.y, 1e-2)
        assertFalse(fit.scale <= 0f)
    }
}
