package com.presetcam.domain

import com.presetcam.domain.stack.Aligner
import com.presetcam.domain.stack.ArgbFrame
import com.presetcam.domain.stack.ExposureFusion
import com.presetcam.domain.stack.MultiFrame
import com.presetcam.domain.stack.StackMerger
import com.presetcam.domain.stack.StackTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class StackTest {
    private val w = 320
    private val h = 240

    /** A textured scene (smooth waves + fine checker detail) as a function of position. */
    private fun scene(x: Float, y: Float): Float =
        0.5f + 0.25f * sin(x * 0.09f) * sin(y * 0.07f) + 0.12f * sin(x * 0.31f + y * 0.23f)

    private fun frame(shiftX: Float = 0f, shiftY: Float = 0f, noise: Float = 0f, seed: Int = 0, gain: Float = 1f, block: Boolean = false): ArgbFrame {
        val random = Random(seed)
        val pixels = IntArray(w * h) { i ->
            val x = (i % w).toFloat()
            val y = (i / w).toFloat()
            var v = scene(x + shiftX, y + shiftY)
            if (block && x in 200f..260f && y in 80f..140f) v = 0.05f
            v = (v.pow(2.2f) * gain).pow(1f / 2.2f)
            val n = if (noise > 0f) ((random.nextFloat() + random.nextFloat() + random.nextFloat() - 1.5f) * 2f * noise) else 0f
            val c = ((v + n) * 255f + 0.5f).toInt().coerceIn(0, 255)
            -0x1000000 or (c shl 16) or (c shl 8) or c
        }
        return ArgbFrame(w, h, pixels)
    }

    private fun green(f: ArgbFrame, x: Int, y: Int): Float = ((f.pixels[y * w + x] shr 8) and 0xFF) / 255f

    private fun noiseOf(f: ArgbFrame, clean: ArgbFrame): Float {
        var sum = 0.0
        var n = 0
        for (y in 40 until h - 40) for (x in 40 until w - 40) {
            val d = green(f, x, y) - green(clean, x, y)
            sum += d * d
            n++
        }
        return sqrt(sum / n).toFloat()
    }

    @Test
    fun alignerRecoversHandShake() {
        val ref = frame().luma(2)
        val moved = frame(shiftX = 6f, shiftY = -4f).luma(2)
        val field = Aligner.align(ref, moved, 2)
        val cx = w / 2f
        val cy = h / 2f
        // frame(x + dx) == ref(x): the scene was sampled 6 px further, so dx is -6.
        assertEquals(-6f, field.dxAt(cx, cy), 1.0f)
        assertEquals(4f, field.dyAt(cx, cy), 1.0f)
    }

    @Test
    fun mergingEightFramesCutsNoiseAboutSqrtEight() {
        val clean = frame()
        val reference = frame(noise = 0.03f, seed = 1)
        val merger = StackMerger(reference)
        for (k in 2..8) {
            val f = frame(noise = 0.03f, seed = k, shiftX = (k % 3).toFloat(), shiftY = -(k % 2).toFloat())
            val prepared = merger.prepare(f)
            merger.accumulate(f, prepared, 0, h)
            merger.frameDone(prepared)
        }
        val merged = merger.result(StackTone.NONE)
        val before = noiseOf(reference, clean)
        val after = noiseOf(merged, clean)
        assertEquals(8, merger.frames)
        assertTrue("noise $before -> $after", after < before / 2f)
    }

    @Test
    fun movingSubjectsDoNotGhost() {
        val reference = frame(noise = 0.01f, seed = 1)
        val merger = StackMerger(reference)
        repeat(5) { k ->
            val f = frame(noise = 0.01f, seed = k + 2, block = true)
            val prepared = merger.prepare(f)
            merger.accumulate(f, prepared, 0, h)
            merger.frameDone(prepared)
        }
        val merged = merger.result(StackTone.NONE)
        // Inside the block that appeared only in the other frames, the reference must win.
        assertEquals(green(reference, 230, 110), green(merged, 230, 110), 0.05f)
        assertTrue(merger.acceptance < 1f)
    }

    @Test
    fun nightToneLiftsShadowsAndKeepsWhite() {
        // Left half a dark area, right half white: the dark area brightens, white stays white.
        val w = 64
        val h = 64
        val r = FloatArray(w * h) { if (it % w < w / 2) 0.1f else 1f }
        val out = StackTone.apply(w, h, r.copyOf(), r.copyOf(), r.copyOf(), StackTone.night(8).copy(sharpen = 0f))
        val dark = ((out.pixels[h / 2 * w + 4] shr 8) and 0xFF) / 255f
        val white = (out.pixels[h / 2 * w + w - 4] shr 8) and 0xFF
        assertTrue("dark $dark", dark > 0.12f)
        assertEquals(255, white)
    }

    @Test
    fun exposureAlignmentWorksAcrossBrightness() {
        val ref = frame().luma(2)
        val dark = frame(shiftX = 4f, gain = 0.25f).luma(2)
        val field = Aligner.alignExposures(ref, dark, 2)
        assertEquals(-4f, field.dx[0], 2.1f)
    }

    @Test
    fun hdrFusionRecoversHighlightsTheReferenceClipped() {
        val normal = frame(gain = 3f)
        val dark = frame(gain = 0.75f)
        val bright = frame(gain = 6f)
        val fused = ExposureFusion.fuse(
            listOf(ExposureFusion.Exposure(normal, 0f), ExposureFusion.Exposure(dark, -2f), ExposureFusion.Exposure(bright, 1f)),
            referenceIndex = 0,
        )
        val clippedBefore = normal.pixels.count { ((it shr 8) and 0xFF) >= 254 }
        val clippedAfter = fused.pixels.count { ((it shr 8) and 0xFF) >= 254 }
        assertTrue("clipped $clippedBefore -> $clippedAfter", clippedAfter < clippedBefore / 2)
    }

    @Test
    fun ghostTestComparesExposureCorrectedValues() {
        // 2 stops darker and consistent: not moved. Same value despite -2 stops: moved.
        val ref = 0.5f
        val consistent = (ref.pow(2.2f) * 0.25f).pow(1f / 2.2f)
        assertFalse(ExposureFusion.moved(consistent, ref, 0.25f))
        assertTrue(ExposureFusion.moved(0.5f, ref, 0.25f))
    }

    @Test
    fun frameCountsFollowTheTripod() {
        assertEquals(8, MultiFrame.NIGHT.frames(onTripod = false))
        assertEquals(16, MultiFrame.NIGHT.frames(onTripod = true))
        assertEquals(3, MultiFrame.HDR.frames(onTripod = false))
        assertEquals(0f, MultiFrame.HDR_BRACKET_EV.first())
        assertEquals(1, MultiFrame.OFF.frames(onTripod = true))
    }

    @Test
    fun parabolaFindsTheSubPixelMinimum() {
        // Costs of (x - 0.3)^2 at -1, 0, 1.
        val f = { x: Float -> (x - 0.3f) * (x - 0.3f) }
        assertEquals(0.3f, Aligner.parabola(f(-1f), f(0f), f(1f)), 1e-4f)
    }
}
