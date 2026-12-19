package com.presetcam.domain.stack

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class ProStackTest {
    private fun frame(w: Int, h: Int, value: (Int, Int) -> Int): ArgbFrame =
        ArgbFrame(w, h, IntArray(w * h) { i -> val v = value(i % w, i / w).coerceIn(0, 255); -0x1000000 or (v shl 16) or (v shl 8) or v })

    private fun grey(f: ArgbFrame, x: Int, y: Int): Int = f.pixels[y * f.width + x] and 0xFF

    /** A non-repeating textured scene (hashed 3x3 blocks) so the aligner has one true match. */
    private fun scene(x: Int, y: Int): Int {
        var h = (x / 3) * 73856093 xor (y / 3) * 19349663
        h = h xor (h ushr 13)
        h *= 0x5bd1e995
        h = h xor (h ushr 15)
        return 60 + (h and 0x7F)
    }

    @Test
    fun meanAveragesNoiseAway() {
        val rnd = Random(1)
        val w = 160
        val h = 120
        val frames = List(16) { frame(w, h) { x, y -> 100 + rnd.nextInt(-20, 21) } }
        val stack = TimeStack(frames[0], TimeStack.Blend.MEAN, align = false)
        frames.drop(1).forEach { assertTrue(stack.add(it)) }
        val out = stack.result()
        var err = 0.0
        for (y in 0 until h) for (x in 0 until w) err += abs(grey(out, x, y) - 100)
        assertTrue("mean error ${err / (w * h)}", err / (w * h) < 3.5)
        assertEquals(16, stack.frames)
    }

    @Test
    fun lightenKeepsAMovingLightAsATrail() {
        val w = 64
        val h = 32
        val frames = List(8) { n -> frame(w, h) { x, y -> if (y == 16 && x == 4 + n * 6) 250 else 20 } }
        val stack = TimeStack(frames[0], TimeStack.Blend.LIGHTEN, align = false)
        frames.drop(1).forEach { stack.add(it) }
        val out = stack.result()
        for (n in 0 until 8) assertEquals(250, grey(out, 4 + n * 6, 16))
        assertEquals(20, grey(out, 2, 2))
    }

    @Test
    fun handShakeIsCancelledBeforeAveraging() {
        val w = 256
        val h = 192
        val base = frame(w, h) { x, y -> scene(x, y) }
        val shifted = frame(w, h) { x, y -> scene(x - 8, y - 4) } // content moved +8, +4
        val stack = TimeStack(base, TimeStack.Blend.MEAN, align = true)
        assertTrue(stack.add(shifted))
        val (dx, dy) = stack.shifts[1]
        assertEquals(8f, dx, 1.01f)
        assertEquals(4f, dy, 1.01f)
        val out = stack.result()
        var err = 0
        for (y in 20 until h - 20) for (x in 20 until w - 20) err += abs(grey(out, x, y) - grey(base, x, y))
        assertTrue("aligned average differs by ${err.toFloat() / ((w - 40) * (h - 40))}", err.toFloat() / ((w - 40) * (h - 40)) < 6f)
    }

    @Test
    fun otherSizeFramesAreSkipped() {
        val stack = TimeStack(frame(32, 32) { _, _ -> 50 }, TimeStack.Blend.MEAN, align = false)
        assertFalse(stack.add(frame(16, 16) { _, _ -> 50 }))
        assertEquals(1, stack.skipped)
    }

    @Test
    fun focusStackTakesEachHalfFromItsSharpFrame() {
        val w = 192
        val h = 128
        fun blurred(x: Int, y: Int): Int {
            var sum = 0
            for (dy in -3..3) for (dx in -3..3) sum += scene(x + dx, y + dy)
            return sum / 49
        }
        // Frame A sharp on the left, B sharp on the right; the blurred side is flat grey.
        val a = frame(w, h) { x, y -> if (x < w / 2) scene(x, y) else blurred(x, y) }
        val b = frame(w, h) { x, y -> if (x >= w / 2) scene(x, y) else blurred(x, y) }
        val stack = FocusStack(a)
        assertTrue(stack.add(b))
        val out = stack.result()
        var left = 0
        var right = 0
        for (y in 16 until h - 16) {
            for (x in 16 until w / 2 - 24) left += abs(grey(out, x, y) - scene(x, y))
            for (x in w / 2 + 24 until w - 16) right += abs(grey(out, x, y) - scene(x, y))
        }
        val n = (h - 32) * (w / 2 - 40)
        assertTrue("left ${left.toFloat() / n}", left.toFloat() / n < 4f)
        assertTrue("right ${right.toFloat() / n}", right.toFloat() / n < 4f)
    }

    @Test
    fun softWeightLeavesEquallySharpAlone() {
        assertEquals(0f, FocusStack.softWeight(1f, 1f), 0f)
        assertEquals(0f, FocusStack.softWeight(0.5f, 1f), 0f)
        assertTrue(FocusStack.softWeight(3f, 1f) > 0.9f)
    }

    @Test
    fun sweepRunsFromTheFocusedDistanceToInfinity() {
        val d = FocusSweep.distances(4f, 10f, 5)
        assertEquals(listOf(4f, 3f, 2f, 1f, 0f), d)
        assertEquals(FocusSweep.DEFAULT_NEAR_DIOPTERS, FocusSweep.distances(0.1f, 10f, 3).first(), 0f)
        assertEquals(1.5f, FocusSweep.distances(4f, 1.5f, 3).first(), 0f)
    }

    @Test
    fun proCapturesAreFlagged() {
        assertTrue(MultiFrame.AEB_5.savesEachFrame && MultiFrame.AEB_5.proOnly)
        assertTrue(MultiFrame.ASTRO.isTimeStack)
        assertFalse(MultiFrame.HDR.proOnly)
        assertEquals(7, MultiFrame.AEB_7.frames(false))
    }

    @Test
    fun brightenLiftsShadowsAndKeepsWhite() {
        val r = floatArrayOf(0.1f, 0.5f, 1f)
        val g = floatArrayOf(0.1f, 0.5f, 1f)
        val b = floatArrayOf(0.05f, 0.25f, 1f)
        TimeStack.brighten(r, g, b, 2f)
        assertTrue(r[0] > 0.17f && r[0] < 0.2f) // about 4x in linear light
        assertTrue(r[1] > 0.5f && r[1] < 0.8f)
        assertEquals(1f, r[2], 1e-3f)
        assertEquals(0.5f, b[0] / r[0], 0.02f) // colour ratio kept
    }
}
