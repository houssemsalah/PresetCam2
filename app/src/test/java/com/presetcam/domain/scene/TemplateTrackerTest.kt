package com.presetcam.domain.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class TemplateTrackerTest {
    private val w = 160
    private val h = 280

    /** A soft gradient background with a textured 30 px subject centred at (sx, sy). */
    private fun scene(sx: Float, sy: Float, subject: FloatArray = texture(7), side: Int = 30, hidden: Boolean = false): LumaFrame {
        val data = FloatArray(w * h) { i -> 0.3f + 0.25f * (i % w) / w + 0.1f * (i / w) / h }
        if (!hidden) {
            val x0 = (sx - side / 2f).toInt()
            val y0 = (sy - side / 2f).toInt()
            for (y in 0 until side) for (x in 0 until side) {
                val fx = x0 + x
                val fy = y0 + y
                if (fx in 0 until w && fy in 0 until h) data[fy * w + fx] = subject[(y * side + x) % subject.size]
            }
        }
        return LumaFrame(w, h, data)
    }

    private fun texture(seed: Int, side: Int = 30): FloatArray {
        val r = Random(seed)
        // Blocky noise (3 px cells) so bilinear sampling keeps the pattern.
        val cells = Array(side / 3 + 1) { FloatArray(side / 3 + 1) { 0.1f + 0.8f * r.nextFloat() } }
        return FloatArray(side * side) { i -> cells[(i / side) / 3][(i % side) / 3] }
    }

    private fun boxAt(x: Float, y: Float) = TrackBox(x / w, y / h, 30f / w, 30f / h)

    @Test
    fun `follows a subject moving across the frame`() {
        val tracker = TemplateTracker()
        var x = 40f
        var y = 60f
        assertTrue(tracker.start(scene(x, y), boxAt(x, y)))
        repeat(40) {
            x += 2.5f
            y += 4f
            val result = tracker.update(scene(x, y))
            assertEquals(TrackState.TRACKING, result.state)
            assertTrue("confident at step $it (${result.score})", result.confident)
            assertEquals(x, result.box.cx * w, 2f)
            assertEquals(y, result.box.cy * h, 2f)
        }
    }

    @Test
    fun `keeps up with a sudden fast move`() {
        val tracker = TemplateTracker()
        assertTrue(tracker.start(scene(80f, 140f), boxAt(80f, 140f)))
        val result = tracker.update(scene(95f, 152f))
        assertEquals(95f, result.box.cx * w, 2f)
        assertEquals(152f, result.box.cy * h, 2f)
    }

    @Test
    fun `refuses a flat region such as sky`() {
        val tracker = TemplateTracker()
        val flat = LumaFrame(w, h, FloatArray(w * h) { 0.7f })
        assertFalse(tracker.start(flat, boxAt(80f, 140f)))
        assertEquals(TrackState.LOST, tracker.update(flat).state)
    }

    @Test
    fun `holds still while hidden and picks the subject up again`() {
        val tracker = TemplateTracker()
        assertTrue(tracker.start(scene(50f, 80f), boxAt(50f, 80f)))
        var last: TrackResult? = null
        repeat(10) { last = tracker.update(scene(50f, 80f, hidden = true)) }
        assertEquals(TrackState.SEARCHING, last!!.state)
        assertFalse(last!!.confident)
        assertEquals(50f, last!!.box.cx * w, 1f)
        // It reappears elsewhere.
        val back = tracker.update(scene(110f, 200f))
        assertEquals(TrackState.TRACKING, back.state)
        assertEquals(110f, back.box.cx * w, 3f)
        assertEquals(200f, back.box.cy * h, 3f)
    }

    @Test
    fun `gives up after searching for a while`() {
        val config = TemplateTracker.Config(searchFrames = 5)
        val tracker = TemplateTracker(config)
        assertTrue(tracker.start(scene(50f, 80f), boxAt(50f, 80f)))
        var state = TrackState.TRACKING
        repeat(20) { state = tracker.update(scene(0f, 0f, hidden = true)).state }
        assertEquals(TrackState.LOST, state)
        assertFalse(tracker.isActive)
    }

    @Test
    fun `does not jump to a different subject`() {
        val tracker = TemplateTracker()
        assertTrue(tracker.start(scene(50f, 80f, texture(1)), boxAt(50f, 80f)))
        // Only an unrelated pattern is visible, near the old spot.
        val result = tracker.update(scene(56f, 84f, texture(99)))
        assertFalse(result.confident)
        assertTrue(abs(result.box.cx * w - 50f) < 1f)
    }

    @Test
    fun `a different frame shape ends tracking`() {
        val tracker = TemplateTracker()
        assertTrue(tracker.start(scene(50f, 80f), boxAt(50f, 80f)))
        assertEquals(TrackState.LOST, tracker.update(LumaFrame(100, 100, FloatArray(10000) { 0.5f })).state)
    }

    @Test
    fun `luma follows Rec 709 weights`() {
        val frame = LumaFrame.fromArgb(intArrayOf(0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt(), 0xFFFFFFFF.toInt()), 2, 2)
        assertEquals(0.2126f, frame.data[0], 1e-3f)
        assertEquals(0.7152f, frame.data[1], 1e-3f)
        assertEquals(0.0722f, frame.data[2], 1e-3f)
        assertEquals(1f, frame.data[3], 1e-3f)
    }

    @Test
    fun `reanchor moves a drifted track onto the detected subject and takes its size`() {
        val tracker = TemplateTracker()
        assertTrue(tracker.start(scene(50f, 80f), boxAt(50f, 80f)))
        // The subject jumped far beyond the search; the detector still sees it at (110, 200).
        val frame = scene(110f, 200f, side = 40, subject = texture(7, 40))
        assertTrue(tracker.reanchor(frame, TrackBox(110f / w, 200f / h, 40f / w, 40f / h)))
        val box = tracker.box()
        assertEquals(110f, box.cx * w, 1f)
        assertEquals(200f, box.cy * h, 1f)
        assertEquals(40f, box.w * w, 2f)
        val next = tracker.update(scene(113f, 204f, side = 40, subject = texture(7, 40)))
        assertEquals(TrackState.TRACKING, next.state)
        assertEquals(113f, next.box.cx * w, 2f)
        assertEquals(204f, next.box.cy * h, 2f)
    }

    @Test
    fun `reanchor does nothing once the track is lost`() {
        val tracker = TemplateTracker()
        assertFalse(tracker.reanchor(scene(80f, 140f), boxAt(80f, 140f)))
        assertFalse(tracker.isActive)
    }
}
