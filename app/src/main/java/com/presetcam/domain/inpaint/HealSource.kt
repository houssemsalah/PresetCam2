package com.presetcam.domain.inpaint

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Where a heal or clone copies from, as an offset from the painted spot to the source. */
data class SourceOffset(val dx: Int, val dy: Int) {
    val length: Float get() = sqrt((dx * dx + dy * dy).toFloat())
}

/**
 * Picks a heal source the way Lightroom's Heal does when you just paint: the nearby spot whose
 * surroundings look most like the painted spot's surroundings, and which doesn't overlap it.
 *
 * The cost of an offset is the mean squared colour difference between the ring of real pixels
 * around the spot and the same ring moved by the offset, plus a small pull toward close sources
 * (light and texture change across a photo). A coarse grid is searched first, then the best few
 * candidates are refined to the pixel.
 */
object HealSourceFinder {
    /** Ring pixels compared per candidate; more are subsampled evenly. */
    private const val MAX_RING_SAMPLES = 1600
    private const val DISTANCE_PULL = 0.0004f

    /**
     * @property cost mean squared colour difference per channel over the ring (0..1 scale).
     */
    data class Found(val offset: SourceOffset, val cost: Float)

    /**
     * @param exclude pixels the source must not cover (other painted spots, a face to keep).
     * @param searchRadius how far to look, in pixels; defaults to four spot widths.
     */
    fun find(image: InpaintImage, hole: HoleMask, exclude: HoleMask? = null, searchRadius: Int? = null, ringWidth: Int? = null): Found? {
        val bounds = hole.bounds() ?: return null
        val side = max(bounds.width, bounds.height)
        val ringPx = ringWidth ?: InpaintMath.clampInt(side / 4, 3, 12)
        val grown = hole.dilated(ringPx.toFloat())
        val area = grown.bounds() ?: return null
        val ring = ArrayList<Int>()
        for (y in area.top until area.bottom) for (x in area.left until area.right) {
            val i = y * hole.width + x
            if (grown.hole[i] && !hole.hole[i]) ring += i
        }
        if (ring.isEmpty()) return null
        val step = max(1, ring.size / MAX_RING_SAMPLES)
        val samples = IntArray((ring.size + step - 1) / step) { ring[it * step] }

        val w = image.width
        val h = image.height
        // Pixels a source must not land on: the spot itself, anything excluded.
        val forbidden = BooleanArray(w * h) { hole.hole[it] || (exclude?.hole?.get(it) ?: false) }
        val sum = IntArray((w + 1) * (h + 1))
        for (y in 0 until h) {
            var row = 0
            for (x in 0 until w) {
                if (forbidden[y * w + x]) row++
                sum[(y + 1) * (w + 1) + x + 1] = sum[y * (w + 1) + x + 1] + row
            }
        }
        fun validOffset(dx: Int, dy: Int): Boolean {
            val l = area.left + dx
            val t = area.top + dy
            val r = area.right + dx
            val b = area.bottom + dy
            if (l < 0 || t < 0 || r > w || b > h) return false
            if (abs(dx) < area.width && abs(dy) < area.height) return false
            val W = w + 1
            return sum[b * W + r] - sum[t * W + r] - sum[b * W + l] + sum[t * W + l] == 0
        }
        fun cost(dx: Int, dy: Int, limit: Float): Float {
            val d = image.data
            var s = 0f
            val shift = dy * w + dx
            val budget = limit * samples.size * 3
            for (k in samples.indices) {
                val i = samples[k]
                val j = i + shift
                val a = d[i * 3] - d[j * 3]
                val b = d[i * 3 + 1] - d[j * 3 + 1]
                val c = d[i * 3 + 2] - d[j * 3 + 2]
                s += a * a + b * b + c * c
                if ((k and 63) == 63 && s > budget) return Float.MAX_VALUE
            }
            return s / (samples.size * 3) + DISTANCE_PULL * sqrt((dx * dx + dy * dy).toFloat()) / max(1, side)
        }

        val radius = searchRadius ?: max(4 * side, 48)
        val coarseStep = max(1, side / 4)
        val best = ArrayList<Found>()
        var dy = -radius
        while (dy <= radius) {
            var dx = -radius
            while (dx <= radius) {
                if (validOffset(dx, dy)) {
                    val limit = if (best.size < 4) Float.MAX_VALUE else best.last().cost
                    val c = cost(dx, dy, limit)
                    if (c != Float.MAX_VALUE) {
                        best += Found(SourceOffset(dx, dy), c)
                        best.sortBy { it.cost }
                        if (best.size > 4) best.removeAt(best.size - 1)
                    }
                }
                dx += coarseStep
            }
            dy += coarseStep
        }
        if (best.isEmpty()) return null
        var winner = best.first()
        for (cand in best) {
            var cur = cand
            var s = max(1, coarseStep / 2)
            while (true) {
                var improved = false
                for (oy in -s..s step s) for (ox in -s..s step s) {
                    if (ox == 0 && oy == 0) continue
                    val nx = cur.offset.dx + ox
                    val ny = cur.offset.dy + oy
                    if (!validOffset(nx, ny)) continue
                    val c = cost(nx, ny, cur.cost)
                    if (c < cur.cost) {
                        cur = Found(SourceOffset(nx, ny), c)
                        improved = true
                    }
                }
                if (!improved) {
                    if (s == 1) break
                    s = max(1, s / 2)
                }
            }
            if (cur.cost < winner.cost) winner = cur
        }
        return winner
    }

    /** Whether [offset] is a usable source for [hole]: inside the image and off the spot. */
    fun isUsable(width: Int, height: Int, hole: HoleMask, offset: SourceOffset): Boolean {
        val b = hole.bounds() ?: return false
        if (b.left + offset.dx < 0 || b.top + offset.dy < 0 || b.right + offset.dx > width || b.bottom + offset.dy > height) return false
        for (y in b.top until b.bottom) for (x in b.left until b.right) {
            if (!hole[x, y]) continue
            if (hole[x + offset.dx, y + offset.dy]) return false
        }
        return true
    }

    /**
     * The image with every pixel of [region] replaced by the pixel [offset] away: the raw clone,
     * before blending. Pixels whose source falls off the image keep their own value.
     */
    fun shiftedCopy(image: InpaintImage, region: HoleMask, offset: SourceOffset): InpaintImage {
        val out = image.copy()
        val w = image.width
        val h = image.height
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (!region.hole[i]) continue
            val sx = min(w - 1, max(0, x + offset.dx))
            val sy = min(h - 1, max(0, y + offset.dy))
            val j = sy * w + sx
            out.data[i * 3] = image.data[j * 3]
            out.data[i * 3 + 1] = image.data[j * 3 + 1]
            out.data[i * 3 + 2] = image.data[j * 3 + 2]
        }
        return out
    }
}
