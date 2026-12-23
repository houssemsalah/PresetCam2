package com.presetcam.domain.stack

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Per-tile motion of one frame relative to the reference, in full-resolution pixels. Values
 * between tile centres are interpolated bilinearly, so the warp is smooth and seam-free.
 */
class OffsetField(
    val tilesX: Int,
    val tilesY: Int,
    /** Tile pitch in full-resolution pixels. */
    val tileSize: Float,
    val dx: FloatArray,
    val dy: FloatArray,
) {
    fun dxAt(x: Float, y: Float): Float = interpolate(dx, x, y)
    fun dyAt(x: Float, y: Float): Float = interpolate(dy, x, y)

    private fun interpolate(values: FloatArray, x: Float, y: Float): Float {
        val tx = (x / tileSize - 0.5f).coerceIn(0f, (tilesX - 1).toFloat())
        val ty = (y / tileSize - 0.5f).coerceIn(0f, (tilesY - 1).toFloat())
        val x0 = floor(tx).toInt()
        val y0 = floor(ty).toInt()
        val x1 = min(x0 + 1, tilesX - 1)
        val y1 = min(y0 + 1, tilesY - 1)
        val fx = tx - x0
        val fy = ty - y0
        val top = values[y0 * tilesX + x0] * (1f - fx) + values[y0 * tilesX + x1] * fx
        val bottom = values[y1 * tilesX + x0] * (1f - fx) + values[y1 * tilesX + x1] * fx
        return top * (1f - fy) + bottom * fy
    }

    companion object {
        fun uniform(dx: Float, dy: Float, width: Int, height: Int): OffsetField =
            OffsetField(1, 1, max(width, height).toFloat(), floatArrayOf(dx), floatArrayOf(dy))
    }
}

/**
 * Coarse-to-fine tile alignment on luma planes (the approach of burst pipelines such as HDR+):
 * a global search on the coarsest pyramid level absorbs hand shake, then every finer level
 * refines each tile around its parent's offset; the finest level adds sub-pixel precision.
 */
object Aligner {
    private const val TILE = 16
    private const val SEARCH = 2
    private const val GLOBAL_SEARCH = 4
    /** Disagreement shares this close count as equal when choosing a shift. */
    private const val TIE = 1e-6f
    private const val MIN_LEVEL_SIDE = 48
    private const val MAX_LEVELS = 5
    /** Tiles flatter than this (mean gradient, 0..1 luma) keep their parent's offset: no texture to match. */
    private const val FLAT_TILE = 0.004f

    /**
     * Aligns [frame] to [reference] (luma planes of equal size, [scale] full-res pixels per plane
     * pixel). Returns offsets in full-resolution pixels: frame(x + dx, y + dy) matches reference(x, y).
     */
    fun align(reference: Plane, frame: Plane, scale: Int): OffsetField {
        require(reference.width == frame.width && reference.height == frame.height) { "Planes differ in size" }
        val refPyramid = pyramid(reference)
        val framePyramid = pyramid(frame)
        val top = refPyramid.size - 1
        val (gx, gy) = globalOffset(refPyramid[top], framePyramid[top])
        var field = LevelField(1, 1, max(refPyramid[top].width, refPyramid[top].height), intArrayOf(gx), intArrayOf(gy), FloatArray(1), FloatArray(1))
        var fieldLevel = top
        for (level in top - 1 downTo 0) {
            field = refine(refPyramid[level], framePyramid[level], field, fieldLevel - level, subPixel = level == 0)
            fieldLevel = level
        }
        val tiles = field.tilesX * field.tilesY
        val dx = FloatArray(tiles) { (field.ix[it] + field.fx[it]) * scale }
        val dy = FloatArray(tiles) { (field.iy[it] + field.fy[it]) * scale }
        medianFilter(dx, field.tilesX, field.tilesY)
        medianFilter(dy, field.tilesX, field.tilesY)
        return OffsetField(field.tilesX, field.tilesY, (field.tile * scale).toFloat(), dx, dy)
    }

    private class LevelField(
        val tilesX: Int,
        val tilesY: Int,
        val tile: Int,
        val ix: IntArray,
        val iy: IntArray,
        val fx: FloatArray,
        val fy: FloatArray,
    )

    fun pyramid(base: Plane): List<Plane> {
        val levels = mutableListOf(base)
        while (levels.size < MAX_LEVELS && min(levels.last().width, levels.last().height) / 2 >= MIN_LEVEL_SIDE) {
            levels += Raster.downsample(levels.last(), 2)
        }
        return levels
    }

    /** Whole-image integer shift on the coarsest level (sum of absolute differences, subsampled). */
    private fun globalOffset(ref: Plane, frame: Plane): Pair<Int, Int> {
        var best = Float.MAX_VALUE
        var bx = 0
        var by = 0
        for (oy in -GLOBAL_SEARCH..GLOBAL_SEARCH) {
            for (ox in -GLOBAL_SEARCH..GLOBAL_SEARCH) {
                val cost = sad(ref, frame, 0, 0, ref.width, ref.height, ox, oy, step = 1)
                if (better(cost, best, ox, oy, bx, by)) {
                    best = cost
                    bx = ox
                    by = oy
                }
            }
        }
        return bx to by
    }

    private fun refine(ref: Plane, frame: Plane, parent: LevelField, levelsDown: Int, subPixel: Boolean): LevelField {
        val factor = 1 shl levelsDown
        val tilesX = max(1, (ref.width + TILE - 1) / TILE)
        val tilesY = max(1, (ref.height + TILE - 1) / TILE)
        val ix = IntArray(tilesX * tilesY)
        val iy = IntArray(tilesX * tilesY)
        val fx = FloatArray(tilesX * tilesY)
        val fy = FloatArray(tilesX * tilesY)
        val grad = FrameStats.gradient(ref)
        val costs = FloatArray((2 * SEARCH + 1) * (2 * SEARCH + 1))
        for (ty in 0 until tilesY) {
            for (tx in 0 until tilesX) {
                val x0 = tx * TILE
                val y0 = ty * TILE
                val x1 = min(x0 + TILE, ref.width)
                val y1 = min(y0 + TILE, ref.height)
                val cx = (x0 + x1) / 2f / factor
                val cy = (y0 + y1) / 2f / factor
                val px = (cx / parent.tile).toInt().coerceIn(0, parent.tilesX - 1)
                val py = (cy / parent.tile).toInt().coerceIn(0, parent.tilesY - 1)
                val p = py * parent.tilesX + px
                val startX = ((parent.ix[p] + parent.fx[p]) * factor).roundToInt()
                val startY = ((parent.iy[p] + parent.fy[p]) * factor).roundToInt()
                val i = ty * tilesX + tx
                if (meanOf(grad, x0, y0, x1, y1) < FLAT_TILE) {
                    ix[i] = startX
                    iy[i] = startY
                    continue
                }
                var best = Float.MAX_VALUE
                var bx = 0
                var by = 0
                for (oy in -SEARCH..SEARCH) {
                    for (ox in -SEARCH..SEARCH) {
                        val cost = sad(ref, frame, x0, y0, x1, y1, startX + ox, startY + oy, step = 1)
                        costs[(oy + SEARCH) * (2 * SEARCH + 1) + (ox + SEARCH)] = cost
                        if (better(cost, best, ox, oy, bx, by)) {
                            best = cost
                            bx = ox
                            by = oy
                        }
                    }
                }
                ix[i] = startX + bx
                iy[i] = startY + by
                if (subPixel && abs(bx) < SEARCH && abs(by) < SEARCH) {
                    val row = 2 * SEARCH + 1
                    val c = (by + SEARCH) * row + (bx + SEARCH)
                    fx[i] = parabola(costs[c - 1], costs[c], costs[c + 1])
                    fy[i] = parabola(costs[c - row], costs[c], costs[c + row])
                }
            }
        }
        return LevelField(tilesX, tilesY, TILE, ix, iy, fx, fy)
    }

    /**
     * Whether offset ([ox], [oy]) with [cost] beats the best so far. On a tie the smaller step wins:
     * a picture with nothing to align by (a flat sky, a clipped window) stays where it is instead of
     * taking the first offset searched, the largest (R-009).
     */
    private fun better(cost: Float, best: Float, ox: Int, oy: Int, bx: Int, by: Int): Boolean {
        val tie = abs(cost - best) <= TIE
        return (cost < best && !tie) || (tie && ox * ox + oy * oy < bx * bx + by * by)
    }

    /** Vertex of the parabola through three equally spaced costs, limited to ±0.5. */
    fun parabola(left: Float, centre: Float, right: Float): Float {
        val denominator = left - 2f * centre + right
        if (denominator <= 1e-9f) return 0f
        return (0.5f * (left - right) / denominator).coerceIn(-0.5f, 0.5f)
    }

    /** Mean absolute difference between ref[x0..x1, y0..y1] and frame shifted by (ox, oy), edge-clamped. */
    private fun sad(ref: Plane, frame: Plane, x0: Int, y0: Int, x1: Int, y1: Int, ox: Int, oy: Int, step: Int): Float {
        var sum = 0f
        var count = 0
        val w = ref.width
        val h = ref.height
        var y = y0
        while (y < y1) {
            val fyRow = (y + oy).coerceIn(0, h - 1) * w
            val ryRow = y * w
            var x = x0
            while (x < x1) {
                sum += abs(ref.values[ryRow + x] - frame.values[fyRow + (x + ox).coerceIn(0, w - 1)])
                count++
                x += step
            }
            y += step
        }
        return if (count == 0) 0f else sum / count
    }

    private fun meanOf(plane: Plane, x0: Int, y0: Int, x1: Int, y1: Int): Float {
        var sum = 0f
        for (y in y0 until y1) for (x in x0 until x1) sum += plane.values[y * plane.width + x]
        return sum / max(1, (x1 - x0) * (y1 - y0))
    }

    /** 3x3 median of a tile grid: a tile that matched noise instead of texture follows its neighbours. */
    private fun medianFilter(values: FloatArray, w: Int, h: Int) {
        if (w < 3 && h < 3) return
        val source = values.copyOf()
        val window = FloatArray(9)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var n = 0
                for (dy in -1..1) for (dx in -1..1) {
                    val sx = x + dx
                    val sy = y + dy
                    if (sx in 0 until w && sy in 0 until h) window[n++] = source[sy * w + sx]
                }
                window.sort(0, n)
                values[y * w + x] = window[n / 2]
            }
        }
    }

    /**
     * Exposure-invariant global shift (Ward's median threshold bitmaps): each plane is reduced to
     * "brighter than its own median", which looks the same at any exposure. For HDR brackets.
     * Returns the shift in full-resolution pixels ([scale] per plane pixel).
     */
    fun alignExposures(reference: Plane, frame: Plane, scale: Int): OffsetField {
        val refLevels = pyramid(reference)
        val frameLevels = pyramid(frame)
        var sx = 0
        var sy = 0
        for (level in refLevels.size - 1 downTo 0) {
            sx *= 2
            sy *= 2
            val a = Mtb.of(refLevels[level])
            val b = Mtb.of(frameLevels[level])
            var best = Float.MAX_VALUE
            var bx = 0
            var by = 0
            val range = if (level == refLevels.size - 1) GLOBAL_SEARCH else 1
            for (oy in -range..range) {
                for (ox in -range..range) {
                    val cost = Mtb.difference(a, b, sx + ox, sy + oy)
                    if (better(cost, best, ox, oy, bx, by)) {
                        best = cost
                        bx = ox
                        by = oy
                    }
                }
            }
            sx += bx
            sy += by
        }
        return OffsetField.uniform((sx * scale).toFloat(), (sy * scale).toFloat(), reference.width * scale, reference.height * scale)
    }

    /** Median threshold bitmap with an exclusion band around the median (noise is ignored). */
    internal class Mtb(val width: Int, val height: Int, val bits: BooleanArray, val valid: BooleanArray) {
        companion object {
            private const val EXCLUSION = 4f / 255f

            fun of(plane: Plane): Mtb {
                val median = select(plane.values.copyOf(), plane.size / 2)
                val bits = BooleanArray(plane.size) { plane.values[it] > median }
                val valid = BooleanArray(plane.size) { abs(plane.values[it] - median) > EXCLUSION }
                return Mtb(plane.width, plane.height, bits, valid)
            }

            /**
             * The [k]-th smallest value of [values] (reordered in place): the same value a full sort
             * would put at index [k], found in linear time (quickselect, middle pivot).
             */
            fun select(values: FloatArray, k: Int): Float {
                var lo = 0
                var hi = values.size - 1
                while (lo < hi) {
                    val pivot = values[(lo + hi) ushr 1]
                    var i = lo
                    var j = hi
                    while (i <= j) {
                        while (values[i] < pivot) i++
                        while (values[j] > pivot) j--
                        if (i <= j) {
                            val t = values[i]
                            values[i] = values[j]
                            values[j] = t
                            i++
                            j--
                        }
                    }
                    when {
                        k <= j -> hi = j
                        k >= i -> lo = i
                        else -> return values[k]
                    }
                }
                return values[k]
            }

            /**
             * The share of the pixels both bitmaps can compare at shift ([ox], [oy]) that disagree. A
             * share, not a count: a count falls as a bigger shift leaves less overlap, which pulled
             * the search to its largest shift even for frames that had not moved (R-009).
             */
            fun difference(a: Mtb, b: Mtb, ox: Int, oy: Int): Float {
                var count = 0
                var compared = 0
                for (y in 0 until a.height) {
                    val by = y + oy
                    if (by < 0 || by >= b.height) continue
                    for (x in 0 until a.width) {
                        val bx = x + ox
                        if (bx < 0 || bx >= b.width) continue
                        val i = y * a.width + x
                        val j = by * b.width + bx
                        if (a.valid[i] && b.valid[j]) {
                            compared++
                            if (a.bits[i] != b.bits[j]) count++
                        }
                    }
                }
                return if (compared == 0) 1f else count.toFloat() / compared
            }
        }
    }
}
