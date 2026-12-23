package com.presetcam.domain.raw

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Merges a handheld burst of Bayer DNGs into one cleaner DNG, before any demosaic, the way phone
 * night modes do it, so an editor gets the noise of a much longer exposure and the camera's own
 * colour data.
 *
 * Every frame is lined up on the reference in whole 2x2 Bayer quads (so colours never mix): one
 * shift for the whole frame found coarse to fine, then a small local correction per tile for the
 * rotation of a hand. Each quad then counts only as much as it agrees with the reference, judged
 * against the noise measured in that very pair of frames, so moving things and badly aligned
 * corners stay as the reference shows them instead of ghosting. The average is written back with
 * up to 2 extra bits of precision, scaling black and white levels with it.
 */
object RawMerge {
    /** The merged file and what went into it. */
    class Result(val bytes: ByteArray, val frames: Int, val meanWeight: Float, val scale: Int) {
        /** Frames' worth of light in the average: rejected motion and bad alignment count less. */
        val effectiveFrames: Double get() = 1.0 + (frames - 1) * meanWeight.toDouble()
    }

    private const val TILE = 32
    private const val TILE_SEARCH = 2
    private const val COARSE_SEARCH = 8
    private const val MIN_LEVEL_SIZE = 48
    private const val MAX_LEVELS = 5
    private const val SAMPLE_TARGET = 60_000
    private const val NOISE_BINS = 16
    private const val NOISE_SAMPLES = 2048
    private const val MAD_TO_SIGMA = 1.4826f
    private const val ACCEPT_SIGMAS = 1.5f
    private const val REJECT_SIGMAS = 3.0f
    private const val HARD_REJECT_SIGMAS = 6f
    private const val MIN_GAIN = 0.7f
    private const val MAX_GAIN = 1.4f
    private const val MID_LOW = 0.08f
    private const val MID_HIGH = 0.6f
    private const val TIE_PENALTY = 1.002f
    private const val MAX_U16 = 65535

    /**
     * Merges [others] into [reference]. Each entry of [others] loads one frame's file when called,
     * so only one extra frame is in memory at a time; a frame that is missing, of another size or
     * not a plain CFA DNG is skipped. Null when the reference itself cannot be read.
     */
    fun merge(reference: ByteArray, others: List<() -> ByteArray?>): Result? {
        val ref = RawDng.parse(reference) ?: return null
        val width = ref.width
        val height = ref.height
        val qw = width / 2
        val qh = height / 2
        if (qw < TILE || qh < TILE) return null
        val blacks = cfaBlacks(ref)
        val white = ref.whiteLevel.toFloat()
        val refPixels = ref.pixels()
        val refLuma = quadLuma(refPixels, width, qw, qh, blacks)
        val acc = FloatArray(width * height) { (refPixels[it].toInt() and MAX_U16).toFloat() }
        val weights = FloatArray(qw * qh) { 1f }
        val refPyramid = pyramid(refLuma, qw, qh)
        // Spec B-10: the camera's own noise model sets a floor under the measured noise curve.
        val modelFloor = ref.noiseProfile?.let { modelNoise(it, blacks.average().toFloat(), white, white * 4f) }
        var merged = 0
        var weightSum = 0.0
        for (load in others) {
            val frame = load()?.let(RawDng::parse) ?: continue
            if (frame.width != width || frame.height != height) continue
            val pixels = frame.pixels()
            val luma = quadLuma(pixels, width, qw, qh, blacks)
            val gain = gainOf(refLuma, luma, white * 4f)
            if (gain != 1f) for (i in luma.indices) luma[i] *= gain
            val global = globalShift(refPyramid, pyramid(luma, qw, qh))
            val tiles = tileShifts(refLuma, luma, qw, qh, global)
            val sigma = noiseCurve(refLuma, luma, qw, qh, tiles, white * 4f)
            if (modelFloor != null) for (b in sigma.indices) sigma[b] = max(sigma[b], modelFloor[b])
            weightSum += accumulate(Pass(acc, weights, refLuma, luma, pixels, width, qw, qh, tiles, sigma, white, blacks, gain))
            merged++
        }
        if (merged == 0) return null
        val scale = ref.precisionScale()
        val out = ShortArray(width * height)
        for (y in 0 until height) {
            val qy = min(y / 2, qh - 1)
            for (x in 0 until width) {
                val i = y * width + x
                val w = if (x / 2 < qw && y / 2 < qh) weights[qy * qw + x / 2] else 1f
                out[i] = (acc[i] / w * scale).roundToInt().coerceIn(0, MAX_U16).toShort()
            }
        }
        val meanWeight = (weightSum / merged).toFloat()
        return Result(ref.withPixels(out, scale), merged + 1, meanWeight, scale)
    }

    /** Black level of each of the four positions of a 2x2 Bayer quad. */
    private fun cfaBlacks(dng: RawDng): FloatArray {
        val levels = dng.blackLevels
        return FloatArray(4) { if (levels.size >= 4) levels[it] else levels.firstOrNull() ?: 0f }
    }

    /** Sum of the four photosites of each quad above black: a half-size luminance. */
    private fun quadLuma(pixels: ShortArray, width: Int, qw: Int, qh: Int, blacks: FloatArray): FloatArray {
        val out = FloatArray(qw * qh)
        val blackSum = blacks.sum()
        for (qy in 0 until qh) {
            val row = qy * 2 * width
            for (qx in 0 until qw) {
                val i = row + qx * 2
                val s = (pixels[i].toInt() and MAX_U16) + (pixels[i + 1].toInt() and MAX_U16) +
                    (pixels[i + width].toInt() and MAX_U16) + (pixels[i + width + 1].toInt() and MAX_U16)
                out[qy * qw + qx] = max(0f, s - blackSum)
            }
        }
        return out
    }

    /** Brightness ratio reference/frame over mid-tones, for frames the camera exposed slightly differently. */
    private fun gainOf(ref: FloatArray, frame: FloatArray, range: Float): Float {
        var a = 0.0
        var b = 0.0
        for (i in ref.indices) {
            val r = ref[i]
            if (r > range * MID_LOW && r < range * MID_HIGH && frame[i] > 0f) {
                a += r
                b += frame[i]
            }
        }
        if (b <= 0.0) return 1f
        return (a / b).toFloat().coerceIn(MIN_GAIN, MAX_GAIN)
    }

    private class Level(val values: FloatArray, val width: Int, val height: Int)

    private fun pyramid(base: FloatArray, w: Int, h: Int): List<Level> {
        val levels = mutableListOf(Level(base, w, h))
        while (levels.size < MAX_LEVELS) {
            val last = levels.last()
            val nw = last.width / 2
            val nh = last.height / 2
            if (nw < MIN_LEVEL_SIZE || nh < MIN_LEVEL_SIZE) break
            val v = FloatArray(nw * nh)
            for (y in 0 until nh) for (x in 0 until nw) {
                val i = y * 2 * last.width + x * 2
                v[y * nw + x] = (last.values[i] + last.values[i + 1] + last.values[i + last.width] + last.values[i + last.width + 1]) * 0.25f
            }
            levels += Level(v, nw, nh)
        }
        return levels
    }

    /** Mean absolute difference of [frame] shifted by (dx, dy) against [ref], over a sampled grid. */
    private fun sad(ref: Level, frame: Level, dx: Int, dy: Int, x0: Int, y0: Int, x1: Int, y1: Int, step: Int): Float {
        var sum = 0.0
        var n = 0
        var y = max(y0, -dy)
        val yEnd = min(y1, frame.height - dy)
        val xStart = max(x0, -dx)
        val xEnd = min(x1, frame.width - dx)
        while (y < yEnd) {
            var x = xStart
            val rr = y * ref.width
            val fr = (y + dy) * frame.width + dx
            while (x < xEnd) {
                sum += abs(ref.values[rr + x] - frame.values[fr + x])
                n++
                x += step
            }
            y += step
        }
        return if (n == 0) Float.MAX_VALUE else (sum / n).toFloat()
    }

    /** One shift for the whole frame, in quads, found coarse to fine. */
    private fun globalShift(ref: List<Level>, frame: List<Level>): Pair<Int, Int> {
        var dx = 0
        var dy = 0
        for (level in ref.indices.reversed()) {
            val r = ref[level]
            val f = frame[level]
            val radius = if (level == ref.lastIndex) COARSE_SEARCH else 1
            if (level != ref.lastIndex) {
                dx *= 2
                dy *= 2
            }
            val step = max(1, kotlin.math.sqrt(r.width.toDouble() * r.height / SAMPLE_TARGET).toInt())
            var best = Float.MAX_VALUE
            var bx = dx
            var by = dy
            for (oy in -radius..radius) for (ox in -radius..radius) {
                val cost = sad(r, f, dx + ox, dy + oy, 0, 0, r.width, r.height, step) * (if (ox == 0 && oy == 0) 1f else TIE_PENALTY)
                if (cost < best) {
                    best = cost
                    bx = dx + ox
                    by = dy + oy
                }
            }
            dx = bx
            dy = by
        }
        return dx to dy
    }

    /** Shift of each [TILE] x [TILE] quad tile, near the global one. */
    private class Tiles(val cols: Int, val rows: Int, val dx: IntArray, val dy: IntArray) {
        fun at(qx: Int, qy: Int): Int = min(qy / TILE, rows - 1) * cols + min(qx / TILE, cols - 1)
    }

    private fun tileShifts(ref: FloatArray, frame: FloatArray, qw: Int, qh: Int, global: Pair<Int, Int>): Tiles {
        val cols = max(1, qw / TILE)
        val rows = max(1, qh / TILE)
        val r = Level(ref, qw, qh)
        val f = Level(frame, qw, qh)
        val dxs = IntArray(cols * rows)
        val dys = IntArray(cols * rows)
        for (ty in 0 until rows) for (tx in 0 until cols) {
            val x0 = tx * TILE
            val y0 = ty * TILE
            val x1 = if (tx == cols - 1) qw else x0 + TILE
            val y1 = if (ty == rows - 1) qh else y0 + TILE
            var best = sad(r, f, global.first, global.second, x0, y0, x1, y1, 2)
            var bx = global.first
            var by = global.second
            for (oy in -TILE_SEARCH..TILE_SEARCH) for (ox in -TILE_SEARCH..TILE_SEARCH) {
                if (ox == 0 && oy == 0) continue
                val cost = sad(r, f, global.first + ox, global.second + oy, x0, y0, x1, y1, 2) * TIE_PENALTY
                if (cost < best) {
                    best = cost
                    bx = global.first + ox
                    by = global.second + oy
                }
            }
            dxs[ty * cols + tx] = bx
            dys[ty * cols + tx] = by
        }
        return Tiles(cols, rows, dxs, dys)
    }

    /**
     * Noise of the difference between the two frames' quad luminance, by brightness: the median
     * absolute difference in each of [NOISE_BINS] bins, robust to the few quads that moved.
     */
    private fun noiseCurve(ref: FloatArray, frame: FloatArray, qw: Int, qh: Int, tiles: Tiles, range: Float): FloatArray {
        val samples = Array(NOISE_BINS) { FloatArray(NOISE_SAMPLES) }
        val counts = IntArray(NOISE_BINS)
        val step = max(1, kotlin.math.sqrt(qw.toDouble() * qh / (NOISE_BINS * NOISE_SAMPLES)).toInt())
        var qy = 0
        while (qy < qh) {
            var qx = 0
            while (qx < qw) {
                val t = tiles.at(qx, qy)
                val sx = qx + tiles.dx[t]
                val sy = qy + tiles.dy[t]
                if (sx in 0 until qw && sy in 0 until qh) {
                    val r = ref[qy * qw + qx]
                    val bin = (r / range * NOISE_BINS).toInt().coerceIn(0, NOISE_BINS - 1)
                    if (counts[bin] < NOISE_SAMPLES) samples[bin][counts[bin]++] = abs(frame[sy * qw + sx] - r)
                }
                qx += step
            }
            qy += step
        }
        val sigma = FloatArray(NOISE_BINS) { bin ->
            val n = counts[bin]
            if (n < 16) -1f else samples[bin].copyOf(n).also { it.sort() }[n / 2] * MAD_TO_SIGMA
        }
        // Bins with too few quads borrow from the nearest measured one; noise never falls with brightness.
        val known = sigma.indices.filter { sigma[it] >= 0f }
        if (known.isEmpty()) return FloatArray(NOISE_BINS) { range * 0.01f }
        for (i in sigma.indices) if (sigma[i] < 0f) sigma[i] = sigma[known.minBy { abs(it - i) }]
        for (i in 1 until NOISE_BINS) sigma[i] = max(sigma[i], sigma[i - 1])
        return FloatArray(NOISE_BINS) { max(sigma[it], 1f) }
    }

    /**
     * The noise the camera's model ([RawDng.noiseProfile], pairs S, O per plane) predicts for the
     * difference of two frames' quad sums, per brightness bin of [range]: each photosite has
     * variance (S·x + O)·span² with x its signal over the black-to-white span; a quad adds four,
     * and a difference of two frames doubles it.
     */
    internal fun modelNoise(profile: DoubleArray, black: Float, white: Float, range: Float): FloatArray {
        val planes = profile.size / 2
        val s = (0 until planes).sumOf { profile[it * 2] } / planes
        val o = (0 until planes).sumOf { profile[it * 2 + 1] } / planes
        val span = (white - black).toDouble().coerceAtLeast(1.0)
        return FloatArray(NOISE_BINS) { bin ->
            val quad = (bin + 0.5) / NOISE_BINS * range
            val x = (quad / 4.0 / span).coerceIn(0.0, 1.0)
            val pixelVariance = (s * x + o) * span * span
            kotlin.math.sqrt(2.0 * 4.0 * pixelVariance).toFloat()
        }
    }

    private class Pass(
        val acc: FloatArray,
        val weights: FloatArray,
        val refLuma: FloatArray,
        val luma: FloatArray,
        val pixels: ShortArray,
        val width: Int,
        val qw: Int,
        val qh: Int,
        val tiles: Tiles,
        val sigma: FloatArray,
        val white: Float,
        val blacks: FloatArray,
        val gain: Float,
    )

    /** Adds one frame, quad by quad, weighted by how well it agrees. Returns its mean weight. */
    private fun accumulate(p: Pass): Double {
        val qw = p.qw
        val qh = p.qh
        val range = p.white * 4f
        // Difference per quad, then its 3x3 mean, which tells motion from noise far better.
        val diff = FloatArray(qw * qh) { Float.NaN }
        for (qy in 0 until qh) for (qx in 0 until qw) {
            val t = p.tiles.at(qx, qy)
            val sx = qx + p.tiles.dx[t]
            val sy = qy + p.tiles.dy[t]
            if (sx in 0 until qw && sy in 0 until qh) diff[qy * qw + qx] = p.luma[sy * qw + sx] - p.refLuma[qy * qw + qx]
        }
        var total = 0.0
        for (qy in 0 until qh) for (qx in 0 until qw) {
            val q = qy * qw + qx
            val d = diff[q]
            if (d.isNaN()) continue
            var sum = 0f
            var n = 0
            for (ny in max(0, qy - 1)..min(qh - 1, qy + 1)) for (nx in max(0, qx - 1)..min(qw - 1, qx + 1)) {
                val v = diff[ny * qw + nx]
                if (!v.isNaN()) {
                    sum += v
                    n++
                }
            }
            val s = p.sigma[(p.refLuma[q] / range * NOISE_BINS).toInt().coerceIn(0, NOISE_BINS - 1)]
            if (abs(d) > s * HARD_REJECT_SIGMAS) continue
            // The mean of n differences has 1/sqrt(n) of their noise.
            val local = abs(sum / n) * kotlin.math.sqrt(n.toFloat())
            val w = ((REJECT_SIGMAS * s - local) / ((REJECT_SIGMAS - ACCEPT_SIGMAS) * s)).coerceIn(0f, 1f)
            if (w <= 0f) continue
            val t = p.tiles.at(qx, qy)
            val sx = qx + p.tiles.dx[t]
            val sy = qy + p.tiles.dy[t]
            for (k in 0 until 4) {
                val ox = k and 1
                val oy = k shr 1
                val src = (sy * 2 + oy) * p.width + sx * 2 + ox
                val dst = (qy * 2 + oy) * p.width + qx * 2 + ox
                val black = p.blacks[k]
                val raw = (p.pixels[src].toInt() and MAX_U16).toFloat()
                val v = (black + (raw - black) * p.gain).coerceAtMost(p.white)
                p.acc[dst] += w * v
            }
            p.weights[q] += w
            total += w
        }
        return total / (qw * qh)
    }
}
