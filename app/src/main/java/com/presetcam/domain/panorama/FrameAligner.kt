package com.presetcam.domain.panorama

import kotlin.math.sqrt

/** How [current] sits against [previous]: current(x, y) shows what previous(x + dx, y + dy) shows. */
data class Offset(val dx: Int, val dy: Int, val score: Float)

/**
 * Finds the translation between two cylinder-warped frames by normalised cross-correlation of
 * their luma, coarse to fine. NCC ignores brightness and contrast differences, so frames shot at
 * slightly different exposures still match. Empty (transparent) pixels are skipped.
 */
object FrameAligner {

    /** Luma plane with -1 for empty pixels. */
    class Gray(val width: Int, val height: Int, val values: FloatArray) {
        fun at(x: Int, y: Int): Float = values[y * width + x]

        fun half(): Gray {
            val w = (width / 2).coerceAtLeast(1)
            val h = (height / 2).coerceAtLeast(1)
            val out = FloatArray(w * h)
            for (y in 0 until h) {
                for (x in 0 until w) {
                    var sum = 0f
                    var n = 0
                    for (dy in 0..1) for (dx in 0..1) {
                        val sx = (x * 2 + dx).coerceAtMost(width - 1)
                        val sy = (y * 2 + dy).coerceAtMost(height - 1)
                        val v = values[sy * width + sx]
                        if (v >= 0f) { sum += v; n++ }
                    }
                    // A cell with any empty pixel is empty: edges never blend with nothing.
                    out[y * w + x] = if (n == 4) sum / 4f else -1f
                }
            }
            return Gray(w, h, out)
        }

        companion object {
            fun of(image: ArgbImage): Gray {
                val out = FloatArray(image.width * image.height)
                val p = image.pixels
                for (i in p.indices) {
                    val c = p[i]
                    out[i] = if ((c ushr 24) == 0) {
                        -1f
                    } else {
                        0.299f * ((c ushr 16) and 0xFF) + 0.587f * ((c ushr 8) and 0xFF) + 0.114f * (c and 0xFF)
                    }
                }
                return Gray(image.width, image.height, out)
            }
        }
    }

    /**
     * Searches dx in [expectedDx] ± [rangeX] and dy in ±[rangeY] (pixels at this resolution).
     * Returns null when the frames don't overlap enough to judge.
     */
    fun align(previous: Gray, current: Gray, expectedDx: Int, expectedDy: Int, rangeX: Int, rangeY: Int): Offset? {
        val levels = pyramidLevels(previous, current, rangeX, rangeY)
        val prevPyr = pyramid(previous, levels)
        val curPyr = pyramid(current, levels)
        val top = levels - 1
        val f = 1 shl top
        var best: Offset? = null
        // Exhaustive search at the coarsest level.
        val cx = expectedDx / f
        val cy = expectedDy / f
        val rx = (rangeX + f - 1) / f
        val ry = (rangeY + f - 1) / f
        for (dy in cy - ry..cy + ry) {
            for (dx in cx - rx..cx + rx) {
                val s = ncc(prevPyr[top], curPyr[top], dx, dy, step = 1) ?: continue
                if (best == null || s > best.score) best = Offset(dx, dy, s)
            }
        }
        var found = best ?: return null
        // Refine level by level.
        for (level in top - 1 downTo 0) {
            val bx = found.dx * 2
            val by = found.dy * 2
            var refined: Offset? = null
            for (dy in by - 2..by + 2) {
                for (dx in bx - 2..bx + 2) {
                    val s = ncc(prevPyr[level], curPyr[level], dx, dy, step = if (level == 0) 2 else 1) ?: continue
                    if (refined == null || s > refined.score) refined = Offset(dx, dy, s)
                }
            }
            found = refined ?: return null
        }
        return found
    }

    /** NCC of current(x, y) against previous(x + dx, y + dy) over pixels valid in both; null with too few. */
    fun ncc(previous: Gray, current: Gray, dx: Int, dy: Int, step: Int): Float? {
        val x0 = maxOf(0, -dx)
        val x1 = minOf(current.width, previous.width - dx)
        val y0 = maxOf(0, -dy)
        val y1 = minOf(current.height, previous.height - dy)
        if (x1 - x0 < MIN_OVERLAP_PX || y1 - y0 < MIN_OVERLAP_PX) return null
        var n = 0
        var sa = 0.0
        var sb = 0.0
        var saa = 0.0
        var sbb = 0.0
        var sab = 0.0
        var y = y0
        while (y < y1) {
            val ca = y * current.width
            val pb = (y + dy) * previous.width + dx
            var x = x0
            while (x < x1) {
                val a = current.values[ca + x]
                val b = previous.values[pb + x]
                if (a >= 0f && b >= 0f) {
                    n++
                    sa += a; sb += b; saa += a * a; sbb += b * b; sab += a * b
                }
                x += step
            }
            y += step
        }
        val minSamples = maxOf(MIN_SAMPLES, ((x1 - x0) / step) * ((y1 - y0) / step) / 3)
        if (n < minSamples) return null
        val ma = sa / n
        val mb = sb / n
        val va = saa / n - ma * ma
        val vb = sbb / n - mb * mb
        if (va < FLAT_VARIANCE || vb < FLAT_VARIANCE) return 0f
        return ((sab / n - ma * mb) / sqrt(va * vb)).toFloat()
    }

    private fun pyramidLevels(a: Gray, b: Gray, rangeX: Int, rangeY: Int): Int {
        var levels = 1
        var w = minOf(a.width, b.width)
        var h = minOf(a.height, b.height)
        var r = maxOf(rangeX, rangeY)
        while (levels < MAX_LEVELS && w >= 2 * COARSE_MIN_SIDE && h >= 2 * COARSE_MIN_SIDE && r > COARSE_RANGE) {
            w /= 2; h /= 2; r /= 2; levels++
        }
        return levels
    }

    private fun pyramid(g: Gray, levels: Int): List<Gray> {
        val out = ArrayList<Gray>(levels)
        out += g
        while (out.size < levels) out += out.last().half()
        return out
    }

    private const val MIN_OVERLAP_PX = 8
    private const val MIN_SAMPLES = 64
    private const val FLAT_VARIANCE = 4.0
    private const val MAX_LEVELS = 5
    private const val COARSE_MIN_SIDE = 24
    private const val COARSE_RANGE = 6
}
