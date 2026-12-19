package com.presetcam.domain.stack

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * The fast row-wise accumulation must give the same photo as the plain per-pixel bilinear
 * lookups it replaced (kept here as the reference), within one 8-bit level.
 */
class StackMergerEquivalenceTest {
    private val w = 203
    private val h = 157

    private fun frame(dx: Float, dy: Float, seed: Int): ArgbFrame {
        val r = Random(seed)
        return ArgbFrame(w, h, IntArray(w * h) { i ->
            val x = i % w + dx
            val y = i / w + dy
            val v = 0.4f + 0.2f * sin(x * 0.21f) * sin(y * 0.17f) + 0.1f * sin(x * 0.7f + y * 0.4f) + (r.nextFloat() - 0.5f) * 0.04f
            val c = (v * 255f).toInt().coerceIn(0, 255)
            -0x1000000 or (c shl 16) or ((255 - c) shl 8) or (c / 2)
        })
    }

    @Test
    fun `fast accumulation matches the per-pixel reference`() {
        val reference = frame(0f, 0f, 1)
        val others = listOf(frame(2.4f, -1.3f, 2), frame(-3.1f, 2.2f, 3), frame(0.6f, 4.7f, 4))
        val merger = StackMerger(reference)
        val sumR = FloatArray(w * h)
        val sumG = FloatArray(w * h)
        val sumB = FloatArray(w * h)
        val weight = FloatArray(w * h)
        for (i in 0 until w * h) {
            val p = reference.pixels[i]
            sumR[i] = ((p shr 16) and 0xFF).toFloat(); sumG[i] = ((p shr 8) and 0xFF).toFloat(); sumB[i] = (p and 0xFF).toFloat()
            weight[i] = 1f
        }
        for (next in others) {
            val prepared = merger.prepare(next)
            merger.accumulate(next, prepared, 0, 80)
            merger.accumulate(next, prepared, 80, h)
            merger.frameDone(prepared)
            referenceAccumulate(next, prepared, sumR, sumG, sumB, weight)
        }
        val fast = merger.result(StackTone.NONE).pixels
        var worst = 0
        for (i in 0 until w * h) {
            val rr = (sumR[i] / weight[i] + 0.5f).toInt().coerceIn(0, 255)
            val gg = (sumG[i] / weight[i] + 0.5f).toInt().coerceIn(0, 255)
            val bb = (sumB[i] / weight[i] + 0.5f).toInt().coerceIn(0, 255)
            val p = fast[i]
            worst = maxOf(worst, abs(((p shr 16) and 0xFF) - rr), abs(((p shr 8) and 0xFF) - gg), abs((p and 0xFF) - bb))
        }
        assertTrue("largest difference $worst levels", worst <= 1)
    }

    @Test
    fun `a shifted frame does not smear its edge into stripes`() {
        val reference = frame(0f, 0f, 1)
        // The same scene moved by a few pixels, so its alignment samples past the frame edge.
        val moved = frame(4f, 3f, 2)
        val merger = StackMerger(reference)
        val prepared = merger.prepare(moved)
        merger.accumulate(moved, prepared, 0, h)
        merger.frameDone(prepared)
        val out = merger.result(StackTone.NONE).pixels
        // Wherever the moved frame's sample falls off the image, only the reference fills the pixel.
        val inv = 1f / StackMerger.DEFAULT_SCALE
        var checked = 0
        var worst = 0
        for (y in 0 until h) for (x in 0 until w) {
            val cx = x + 0.5f
            val cy = y + 0.5f
            val sx = x + prepared.field.dxAt(cx, cy)
            val sy = y + prepared.field.dyAt(cx, cy)
            if (sx >= -0.5f && sx <= w - 0.5f && sy >= -0.5f && sy <= h - 0.5f) continue
            if (prepared.weights.sample(cx * inv - 0.5f, cy * inv - 0.5f) < 0.05f) continue
            val i = y * w + x
            val a = out[i]
            val b = reference.pixels[i]
            worst = maxOf(worst, abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)), abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)), abs((a and 0xFF) - (b and 0xFF)))
            checked++
        }
        assertTrue("the moved frame should reach past an edge ($checked pixels)", checked > 0)
        assertTrue("edge pixels differ from the reference by $worst levels", worst <= 1)
    }

    /** The accumulation as it was before the speed-up: a full bilinear lookup per pixel. */
    private fun referenceAccumulate(frame: ArgbFrame, prepared: StackMerger.Prepared, sumR: FloatArray, sumG: FloatArray, sumB: FloatArray, weight: FloatArray) {
        val p = frame.pixels
        val inv = 1f / StackMerger.DEFAULT_SCALE
        for (y in 0 until h) {
            val cy = y + 0.5f
            for (x in 0 until w) {
                val cx = x + 0.5f
                val wgt = prepared.weights.sample(cx * inv - 0.5f, cy * inv - 0.5f)
                if (wgt < 0.01f) continue
                val sx = x + prepared.field.dxAt(cx, cy)
                val sy = y + prepared.field.dyAt(cx, cy)
                if (sx < 0f || sx > w - 1f || sy < 0f || sy > h - 1f) continue
                val x0 = floor(sx).toInt(); val y0 = floor(sy).toInt()
                val x1 = min(x0 + 1, w - 1); val y1 = min(y0 + 1, h - 1)
                val fx = sx - x0; val fy = sy - y0
                val corners = intArrayOf(p[y0 * w + x0], p[y0 * w + x1], p[y1 * w + x0], p[y1 * w + x1])
                val ws = floatArrayOf((1 - fx) * (1 - fy), fx * (1 - fy), (1 - fx) * fy, fx * fy)
                val i = y * w + x
                var r = 0f; var g = 0f; var b = 0f
                for (k in 0..3) {
                    r += ((corners[k] shr 16) and 0xFF) * ws[k]; g += ((corners[k] shr 8) and 0xFF) * ws[k]; b += (corners[k] and 0xFF) * ws[k]
                }
                sumR[i] += wgt * r; sumG[i] += wgt * g; sumB[i] += wgt * b; weight[i] += wgt
            }
        }
    }
}
