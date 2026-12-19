package com.presetcam.domain.geometry

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeometryTransformTest {
    private val w = 4000
    private val h = 3000

    private fun assertNear(e: Vec2, a: Vec2?, tol: Double = 1e-6) {
        assertNotNull(a)
        assertEquals("x", e.x, a!!.x, tol)
        assertEquals("y", e.y, a.y, tol)
    }

    @Test
    fun identityIsPixelExact() {
        val t = GeometryTransform(w, h, GeometrySettings.NONE)
        assertTrue(t.isPixelExact)
        assertEquals(w, t.outputWidth)
        assertEquals(h, t.outputHeight)
        assertNear(Vec2(123.5, 456.5), t.outputToSource(123.5, 456.5))
    }

    @Test
    fun quarterTurnsMoveCornersWhereExpected() {
        val cw = GeometryTransform(w, h, GeometrySettings(quarterTurns = 1))
        assertEquals(h, cw.frameWidth)
        assertEquals(w, cw.frameHeight)
        // The source's top-left corner ends top-right after a clockwise turn.
        assertNear(Vec2(h.toDouble(), 0.0), cw.sourceToFrame(0.0, 0.0))
        val half = GeometryTransform(w, h, GeometrySettings(quarterTurns = 2))
        assertNear(Vec2(w.toDouble(), h.toDouble()), half.sourceToFrame(0.0, 0.0))
        val ccw = GeometryTransform(w, h, GeometrySettings(quarterTurns = 3))
        assertNear(Vec2(0.0, w.toDouble()), ccw.sourceToFrame(0.0, 0.0))
        val flip = GeometryTransform(w, h, GeometrySettings(flipHorizontal = true))
        assertNear(Vec2(w.toDouble(), 0.0), flip.sourceToFrame(0.0, 0.0))
        assertTrue(flip.isPixelExact)
    }

    @Test
    fun exifOrientationSixIsOneClockwiseTurn() {
        val (turns, fh, fv) = GeometryTransform.fromExifOrientation(6)
        assertEquals(1, turns)
        assertFalse(fh || fv)
        // EXIF 5 is a transpose: (x, y) → (y, x).
        val (t5, h5, v5) = GeometryTransform.fromExifOrientation(5)
        val m = GeometryTransform.orientationMatrix(w, h, t5, h5, v5)
        assertNear(Vec2(20.0, 10.0), m.apply(Vec2(10.0, 20.0)))
    }

    @Test
    fun rotatingSettingsTurnsTheCropWithThePicture() {
        val s = GeometrySettings(crop = CropRect(0.1f, 0.2f, 0.5f, 0.6f), aspectPreset = AspectPreset.R4_5)
        val r = s.rotatedClockwise()
        assertEquals(AspectPreset.R5_4, r.aspectPreset)
        val back = r.rotatedCounterClockwise()
        assertEquals(s.crop.left, back.crop.left, 1e-6f)
        assertEquals(s.crop.bottom, back.crop.bottom, 1e-6f)
        // The same source point stays inside the crop after the turn.
        val t0 = GeometryTransform(w, h, s)
        val t1 = GeometryTransform(w, h, r)
        val src = t0.outputToSource(10.0, 10.0)!!
        val o1 = t1.sourceToOutput(src.x, src.y)!!
        assertTrue(o1.x in 0.0..t1.cropRect.width && o1.y in 0.0..t1.cropRect.height)
    }

    @Test
    fun allMapsRoundTripWithEverythingOn() {
        val profile = LensProfile.fromCamera2(
            "p", "p", floatArrayOf(3000f, 3000f, 2010f, 1490f, 0f), floatArrayOf(-0.08f, 0.02f, 0f, 0.0005f, -0.0003f), w, h, 6.3f,
        )
        val s = GeometrySettings(
            quarterTurns = 1, flipVertical = true, straighten = 7f, vertical = 35f, horizontal = -20f, rotate = 2f,
            aspect = 10f, scale = 110f, offsetX = 5f, offsetY = -4f, crop = CropRect(0.1f, 0.1f, 0.9f, 0.85f),
            lens = LensCorrection(profileEnabled = true, manualDistortion = 20f),
        )
        val t = GeometryTransform(w, h, s, LensModel.of(w, h, s.lens, profile, 6.3f))
        assertFalse(t.isPixelExact)
        for ((x, y) in listOf(10.0 to 10.0, 500.0 to 1200.0, 2000.0 to 50.0, 1500.0 to 2500.0)) {
            val src = t.outputToSource(x, y) ?: continue
            assertNear(Vec2(x, y), t.sourceToOutput(src.x, src.y), 1e-3)
        }
    }

    @Test
    fun positiveVerticalWidensTheTop() {
        val t = GeometryTransform(w, h, GeometrySettings(vertical = 50f))
        val tl = t.sourceToFrame(0.0, 0.0)!!
        val tr = t.sourceToFrame(w.toDouble(), 0.0)!!
        val bl = t.sourceToFrame(0.0, h.toDouble())!!
        val br = t.sourceToFrame(w.toDouble(), h.toDouble())!!
        assertTrue("top ${tr.x - tl.x} vs bottom ${br.x - bl.x}", tr.x - tl.x > br.x - bl.x)
        // Symmetric about the vertical centre line.
        assertEquals(w - tr.x, tl.x, 1e-6)
    }

    @Test
    fun positiveHorizontalWidensTheRightSide() {
        val t = GeometryTransform(w, h, GeometrySettings(horizontal = 50f))
        val tl = t.sourceToFrame(0.0, 0.0)!!
        val bl = t.sourceToFrame(0.0, h.toDouble())!!
        val tr = t.sourceToFrame(w.toDouble(), 0.0)!!
        val br = t.sourceToFrame(w.toDouble(), h.toDouble())!!
        assertTrue(br.y - tr.y > bl.y - tl.y)
    }

    @Test
    fun straightenTurnsClockwise() {
        val t = GeometryTransform(w, h, GeometrySettings(straighten = 10f))
        // A point right of centre moves down on screen when turned clockwise.
        val p = t.sourceToFrame(w / 2.0 + 1000, h / 2.0)!!
        assertTrue(p.y > h / 2.0)
        assertEquals(1000 * sin(10 * DEG), p.y - h / 2.0, 1e-6)
    }

    @Test
    fun straightenRefitMatchesTheClosedForm() {
        for (deg in listOf(1.0, 5.0, 10.0, 25.0, 44.0)) {
            val s = CropSolver.refit(GeometrySettings(straighten = deg.toFloat(), aspectPreset = AspectPreset.ORIGINAL), w, h)
            val t = GeometryTransform(w, h, s)
            val a = w.toDouble() / h
            val k = 1 / (cos(deg * DEG) + a * sin(deg * DEG))
            assertEquals("width at $deg°", w * k, t.cropRect.width, w * 0.002)
            assertEquals("ratio at $deg°", a, t.cropRect.width / t.cropRect.height, 1e-6)
            assertTrue(t.outline().containsRect(t.cropRect, 1e-3))
        }
    }

    @Test
    fun refitKeepsPerspectiveCropInsideThePicture() {
        val s0 = GeometrySettings(vertical = 60f, horizontal = 25f, straighten = -6f, aspectPreset = AspectPreset.R4_5)
        val s = CropSolver.refit(s0, w, h)
        val t = GeometryTransform(w, h, s)
        assertEquals(0.8, t.cropRect.width / t.cropRect.height, 1e-6)
        assertTrue(t.outline().containsRect(t.cropRect, 1e-3))
        // Every crop corner reads from inside the source.
        for (c in t.cropRect.corners) {
            val src = t.frameToSource(c.x, c.y)!!
            assertTrue("$src", src.x >= -0.5 && src.x <= w + 0.5 && src.y >= -0.5 && src.y <= h + 0.5)
        }
        // A wider shape is not left much smaller than the room allows: it touches the outline.
        val grown = RectD.centered(t.cropRect.centerX, t.cropRect.centerY, t.cropRect.width * 1.01, t.cropRect.height * 1.01)
        assertFalse(CropSolver(t).fits(grown))
    }

    @Test
    fun freeCropWithoutConstrainStaysFull() {
        val s = CropSolver.refit(GeometrySettings(straighten = 10f, constrainCrop = false), w, h)
        assertTrue(s.crop.isFull)
    }

    @Test
    fun movingStopsAtTheEdgeAndSlides() {
        val t = GeometryTransform(w, h, GeometrySettings())
        val solver = CropSolver(t)
        val r = RectD(1000.0, 1000.0, 2000.0, 2000.0)
        val m = solver.moved(r, 5000.0, 300.0)
        assertEquals(w.toDouble(), m.right, 1e-3)
        assertEquals(1300.0, m.top, 1e-3)
        assertEquals(1000.0, m.width, 1e-6)
    }

    @Test
    fun resizingKeepsTheShapeAndTheOppositeCorner() {
        val t = GeometryTransform(w, h, GeometrySettings(straighten = 8f))
        val solver = CropSolver(t)
        val start = solver.largest(1.0)
        val r = solver.resized(start, CropHandle.BOTTOM_RIGHT, Vec2(start.right - 300, start.bottom - 100), 1.0)
        assertEquals(1.0, r.width / r.height, 1e-6)
        assertEquals(start.left, r.left, 1e-6)
        assertEquals(start.top, r.top, 1e-6)
        assertEquals(start.width - 100, r.width, 1e-6)
        // Pulling far outside stops at the picture.
        val big = solver.resized(start, CropHandle.BOTTOM_RIGHT, Vec2(9000.0, 9000.0), 1.0)
        assertTrue(solver.fits(big))
        assertEquals(1.0, big.width / big.height, 1e-6)
        // A tiny drag never goes below the minimum.
        val small = solver.resized(start, CropHandle.TOP_LEFT, Vec2(start.right, start.bottom), null)
        assertTrue(small.width >= solver.minSide - 1e-9 && small.height >= solver.minSide - 1e-9)
    }

    @Test
    fun drawingALineStraightens() {
        // A horizon drawn 5° downhill to the right means the photo needs −5°.
        val a = Vec2(500.0, 1500.0)
        val b = Vec2(3500.0, 1500.0 + 3000.0 * kotlin.math.tan(5 * DEG))
        val s = CropSolver.straightenFromLine(GeometrySettings.NONE, w, h, a, b)
        assertEquals(-5.0, s.toDouble(), 1e-3)
        // A near-vertical line straightens to vertical.
        val v = CropSolver.straightenFromLine(GeometrySettings.NONE, w, h, Vec2(2000.0, 100.0), Vec2(2000.0 + 2800 * kotlin.math.tan(3 * DEG), 2900.0))
        assertEquals(3.0, v.toDouble(), 1e-3)
        // Already level after the fix.
        val t = GeometryTransform(w, h, GeometrySettings(straighten = s))
        val fa = t.sourceToFrame(a.x, a.y)!!
        val fb = t.sourceToFrame(b.x, b.y)!!
        assertTrue(abs(fa.y - fb.y) < 1e-3)
    }

    @Test
    fun guidesAreInsideTheBox() {
        for (o in CropOverlay.entries) {
            for ((a, b) in CropGuides.lines(o, 3.0, 2.0)) {
                for (p in listOf(a, b)) assertTrue("$o $p", p.x in -1e-9..1.0 + 1e-9 && p.y in -1e-9..1.0 + 1e-9)
            }
        }
        assertEquals(4, CropGuides.lines(CropOverlay.THIRDS).size)
    }

    @Test
    fun clampedFoldsAndLimits() {
        val c = GeometrySettings(quarterTurns = -1, straighten = 90f, scale = 10f, crop = CropRect(0.5f, 0.5f, 0.4f, 0.9f)).clamped()
        assertEquals(3, c.quarterTurns)
        assertEquals(45f, c.straighten)
        assertEquals(50f, c.scale)
        assertTrue(c.crop.isFull)
    }

    @Test
    fun flipsKeepAStraightenedPictureLevel() {
        val s = GeometrySettings(straighten = 6f)
        val f = s.flippedHorizontally()
        val t0 = GeometryTransform(w, h, s)
        val t1 = GeometryTransform(w, h, f)
        // A level line in t0 is still level in the mirrored picture.
        val a = t0.frameToSource(1000.0, 1500.0)!!
        val b = t0.frameToSource(3000.0, 1500.0)!!
        val fa = t1.sourceToFrame(a.x, a.y)!!
        val fb = t1.sourceToFrame(b.x, b.y)!!
        assertEquals(fa.y, fb.y, 1e-6)
    }
}
