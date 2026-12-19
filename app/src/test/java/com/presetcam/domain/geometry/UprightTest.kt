package com.presetcam.domain.geometry

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UprightTest {
    private val w = 1600
    private val h = 1200
    private val f35 = 26f
    private val f = GeometryTransform.focalPixels(w, h, f35)

    /** A facade seen by a camera turned by [pitch], [yaw], [roll] degrees: its 3D edges and their image. */
    private class Scene(val verticals: List<LineSegment>, val horizontals: List<LineSegment>, val luma: FloatArray)

    private fun scene(pitch: Double, yaw: Double, roll: Double, noise: Float = 0.02f): Scene {
        val cam = Mat3.rotZ(roll * DEG) * Mat3.rotX(pitch * DEG) * Mat3.rotY(yaw * DEG)
        fun project(x: Double, y: Double, z: Double): Vec2 {
            val p = cam * Vec3(x, y, z)
            return Vec2(f * p.x / p.z + w / 2.0, f * p.y / p.z + h / 2.0)
        }
        val z = 12.0
        val verts = (-4..4).map { x -> val a = project(x * 1.0, -4.5, z); val b = project(x * 1.0, 3.5, z); LineSegment(a.x, a.y, b.x, b.y) }
        val hors = (-4..3).map { y -> val a = project(-4.5, y * 1.0, z); val b = project(4.5, y * 1.0, z); LineSegment(a.x, a.y, b.x, b.y) }
        val img = FloatArray(w * h) { 0.78f }
        val rnd = Random(7)
        for (s in verts + hors) drawLine(img, s, 0.22f)
        if (noise > 0f) for (i in img.indices) img[i] = (img[i] + (rnd.nextFloat() - 0.5f) * 2 * noise).coerceIn(0f, 1f)
        return Scene(verts, hors, img)
    }

    private fun drawLine(img: FloatArray, s: LineSegment, ink: Float, halfWidth: Double = 1.4) {
        val x0 = max(0, (min(s.x1, s.x2) - 3).toInt())
        val x1 = min(w - 1, (max(s.x1, s.x2) + 3).toInt())
        val y0 = max(0, (min(s.y1, s.y2) - 3).toInt())
        val y1 = min(h - 1, (max(s.y1, s.y2) + 3).toInt())
        val a = Vec2(s.x1, s.y1)
        val b = Vec2(s.x2, s.y2)
        for (y in y0..y1) for (x in x0..x1) {
            val d = Polygon.distanceToSegment(Vec2(x + 0.5, y + 0.5), a, b)
            val cover = (halfWidth + 0.5 - d).coerceIn(0.0, 1.0).toFloat()
            if (cover > 0f) img[y * w + x] = img[y * w + x] * (1 - cover) + ink * cover
        }
    }

    private fun analyze(sc: Scene): UprightAnalysis =
        UprightAnalysis.analyze(sc.luma, w, h, w, h, GeometrySettings(focal35mm = f35))

    /** Largest lean from vertical (degrees) of [lines] after [s] is applied. */
    private fun maxLean(lines: List<LineSegment>, s: GeometrySettings, vertical: Boolean): Double {
        val t = GeometryTransform(w, h, s)
        return lines.maxOf { l ->
            val a = t.sourceToFrame(l.x1, l.y1)!!
            val b = t.sourceToFrame(l.x2, l.y2)!!
            val ang = atan2(b.y - a.y, b.x - a.x) / DEG
            val wrapped = ((ang + 90) % 180 + 180) % 180 - 90
            if (vertical) abs(abs(ang) - 90.0) else abs(wrapped)
        }
    }

    @Test
    fun detectorFindsDrawnLines() {
        val img = FloatArray(w * h) { 0.8f }
        val truth = listOf(
            LineSegment(100.0, 100.0, 1400.0, 180.0),
            LineSegment(300.0, 300.0, 340.0, 1100.0),
            LineSegment(800.0, 1000.0, 1500.0, 600.0),
        )
        for (s in truth) drawLine(img, s, 0.2f)
        val found = LineSegmentDetector.detect(img, w, h)
        for (t in truth) {
            // Edges of a drawn stroke come out as two parallel segments; at least one must match.
            val m = found.filter { abs(it.angle - t.angle).let { d -> min(d, 180 - d) } < 0.5 && it.length > t.length * 0.85 }
            assertTrue("no match for $t in ${found.take(8)}", m.isNotEmpty())
        }
        assertTrue(found.size <= 12)
    }

    @Test
    fun detectorIgnoresNoise() {
        val rnd = Random(3)
        val img = FloatArray(w * h) { 0.5f + (rnd.nextFloat() - 0.5f) * 0.1f }
        assertTrue(LineSegmentDetector.detect(img, w, h).size < 5)
    }

    @Test
    fun verticalStraightensATiltedFacade() {
        val sc = scene(pitch = 12.0, yaw = 0.0, roll = 3.0)
        val a = analyze(sc)
        assertNotNull(a.vertical)
        val r = a.resultFor(UprightMode.VERTICAL)
        assertFalse(r.fellBack)
        val s = r.applyTo(GeometrySettings(focal35mm = f35))
        assertTrue("lean ${maxLean(sc.verticals, s, true)}", maxLean(sc.verticals, s, true) < 0.3)
        // Before, they clearly leaned.
        assertTrue(maxLean(sc.verticals, GeometrySettings(focal35mm = f35), true) > 5)
    }

    @Test
    fun fullAlsoLevelsTheHorizontals() {
        val sc = scene(pitch = -8.0, yaw = 18.0, roll = -2.0)
        val a = analyze(sc)
        val r = a.resultFor(UprightMode.FULL)
        assertTrue(r.note, r.note.isEmpty())
        val s = r.applyTo(GeometrySettings(focal35mm = f35))
        assertTrue("v ${maxLean(sc.verticals, s, true)}", maxLean(sc.verticals, s, true) < 0.4)
        assertTrue("h ${maxLean(sc.horizontals, s, false)}", maxLean(sc.horizontals, s, false) < 0.5)
    }

    @Test
    fun levelOnlyRolls() {
        val sc = scene(pitch = 0.0, yaw = 0.0, roll = 4.0)
        val r = analyze(sc).resultFor(UprightMode.LEVEL)
        assertEquals(0.0, r.pitch, 1e-9)
        assertEquals(0.0, r.yaw, 1e-9)
        val s = r.applyTo(GeometrySettings(focal35mm = f35))
        assertTrue("lean ${maxLean(sc.horizontals, s, false)}", maxLean(sc.horizontals, s, false) < 0.25)
    }

    @Test
    fun autoCorrectsStrongTiltOnlyPartly() {
        val sc = scene(pitch = 22.0, yaw = 0.0, roll = 0.0)
        val a = analyze(sc)
        val v = a.resultFor(UprightMode.VERTICAL)
        val auto = a.resultFor(UprightMode.AUTO)
        assertTrue(abs(auto.pitch) < abs(v.pitch))
        assertTrue(abs(auto.pitch) > 10)
        assertEquals(0.0, auto.yaw, 1e-9)
        // A small tilt is fixed completely.
        val small = analyze(scene(pitch = 5.0, yaw = 0.0, roll = 0.0))
        assertEquals(small.resultFor(UprightMode.VERTICAL).pitch, small.resultFor(UprightMode.AUTO).pitch, 1e-9)
    }

    @Test
    fun verticalFallsBackToLevelWithoutVerticals() {
        // Only near-horizontal lines.
        val img = FloatArray(w * h) { 0.8f }
        for (i in 0 until 6) drawLine(img, LineSegment(100.0, 200.0 + i * 150, 1500.0, 200.0 + i * 150 + 60), 0.2f)
        val a = UprightAnalysis.analyze(img, w, h, w, h, GeometrySettings(focal35mm = f35))
        val r = a.resultFor(UprightMode.VERTICAL)
        assertTrue(r.fellBack)
        assertEquals(0.0, r.pitch, 1e-9)
        assertTrue(r.roll < -1.5)
    }

    @Test
    fun blankPhotoChangesNothing() {
        val a = UprightAnalysis.analyze(FloatArray(400 * 300) { 0.5f }, 400, 300, 4000, 3000, GeometrySettings())
        for (m in listOf(UprightMode.AUTO, UprightMode.LEVEL, UprightMode.VERTICAL, UprightMode.FULL)) {
            assertTrue(m.name, a.resultFor(m).isNoChange)
        }
    }

    @Test
    fun guidedUsesTheDrawnLines() {
        val sc = scene(pitch = 10.0, yaw = -12.0, roll = 2.0, noise = 0f)
        fun g(s: LineSegment) = GuideLine((s.x1 / w).toFloat(), (s.y1 / h).toFloat(), (s.x2 / w).toFloat(), (s.y2 / h).toFloat())
        val guides = listOf(g(sc.verticals[1]), g(sc.verticals[7]), g(sc.horizontals[1]), g(sc.horizontals[6]))
        val r = UprightAnalysis.guided(guides, w, h, f)
        val s = r.applyTo(GeometrySettings(focal35mm = f35, guides = guides))
        assertTrue(maxLean(sc.verticals, s, true) < 0.2)
        assertTrue(maxLean(sc.horizontals, s, false) < 0.2)
        // Two verticals only: verticals fixed, no sideways turn.
        val v = UprightAnalysis.guided(guides.take(2), w, h, f)
        assertEquals(0.0, v.yaw, 1e-9)
        assertTrue(maxLean(sc.verticals, v.applyTo(GeometrySettings(focal35mm = f35)), true) < 0.2)
    }

    @Test
    fun focalCanBeEstimatedFromTwoVanishingPoints() {
        val sc = scene(pitch = 14.0, yaw = 28.0, roll = 0.0)
        val est = analyze(sc).estimatedFocal35mm()
        assertNotNull(est)
        assertEquals(f35.toDouble(), est!!, f35 * 0.1)
    }

    @Test
    fun linesAreMeasuredAfterQuarterTurns() {
        // The same tilted facade stored sideways: Upright works in the turned frame.
        val sc = scene(pitch = 12.0, yaw = 0.0, roll = 0.0)
        // Rotate pixels counter-clockwise so a clockwise quarter turn shows them upright.
        val rw = h
        val rh = w
        val rot = FloatArray(rw * rh)
        for (y in 0 until h) for (x in 0 until w) rot[(w - 1 - x) * rw + y] = sc.luma[y * w + x]
        val settings = GeometrySettings(quarterTurns = 1, focal35mm = f35)
        val a = UprightAnalysis.analyze(rot, rw, rh, rw, rh, settings)
        val r = a.resultFor(UprightMode.VERTICAL)
        assertEquals(analyze(sc).resultFor(UprightMode.VERTICAL).pitch, r.pitch, 0.3)
    }
}
