package com.presetcam.domain.stack

import com.presetcam.domain.image.Plane
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Multi-frame super-resolution (spec B-29), after Wronski et al., "Handheld multi-frame
 * super-resolution" (SIGGRAPH 2019), simplified for already-demosaiced frames: hand shake moves
 * each frame by a fraction of a pixel, so together the frames sample the scene more finely than
 * one frame does. Every pixel of every frame is splatted onto a finer output grid at the position
 * the aligner measured, with a Gaussian footprint; a frame counts only where it agrees with the
 * reference within the noise (robustness), so moving things are not doubled. Output pixels no
 * frame reached fall back to the upscaled reference.
 *
 * The output is built in strips of rows, so a 25 MP result never needs full-size float buffers,
 * and strips are independent, so they run on several threads. The detail it adds is real
 * (measured samples), not invented; it is still bounded by the lens and by how much the hand moved.
 */
object SuperResolution {
    class Aligned(val frame: ArgbFrame, val field: OffsetField)

    class Result(val frame: ArgbFrame, val framesUsed: Int, val meanAgreement: Float)

    /** Largest output this merge writes (25 MP): the scale is lowered to stay under it. */
    const val MAX_OUTPUT_PIXELS: Long = 25_000_000L

    /** Accumulator memory of the strips drawn at once (about 12 MB each). */
    const val STRIP_BYTES: Long = 12L * 1024 * 1024

    /**
     * How many of a burst's frames (the reference among them) the merge can hold at once in
     * [heap]: every frame is kept decoded for alignment, plus the output at [scale] and [strips]
     * strips of accumulators. A 12-frame 12 MP burst needs about 700 MB, more than the 512 MB
     * heap, so the frames nearest the reference are kept and the rest left out. At least 1.
     */
    fun framesThatFit(width: Int, height: Int, frames: Int, scale: Float, strips: Int, heap: com.presetcam.domain.image.MemoryBudget.Heap): Int {
        val frameBytes = com.presetcam.domain.image.MemoryBudget.planeBytes(width, height)
        val outW = (width * scale).toInt()
        val outH = (height * scale).toInt()
        val fixed = com.presetcam.domain.image.MemoryBudget.planeBytes(outW, outH) + strips * STRIP_BYTES +
            com.presetcam.domain.image.MemoryBudget.RESERVE_BYTES
        val room = heap.free - fixed
        if (frameBytes <= 0L || room <= 0L) return 1
        return (room / frameBytes).toInt().coerceIn(1, frames.coerceAtLeast(1))
    }

    /** The [count] frame indices nearest [referenceIndex] in a burst of [size], in burst order. */
    fun nearest(size: Int, referenceIndex: Int, count: Int): List<Int> =
        (0 until size).sortedBy { kotlin.math.abs(it - referenceIndex) }.take(count.coerceIn(1, size)).sorted()

    /** Linear scale for a [width]×[height] input: 2 when it fits under [maxPixels], less otherwise. */
    fun scaleFor(width: Int, height: Int, maxPixels: Long = MAX_OUTPUT_PIXELS): Float {
        val input = width.toLong() * height
        if (input <= 0) return 1f
        return min(2f, sqrt(maxPixels.toDouble() / input).toFloat()).coerceAtLeast(1f)
    }

    /**
     * Aligns [frame] to [reference] with the stack's tile aligner, on luma averaged over
     * [ALIGN_SCALE]×[ALIGN_SCALE] blocks (as the normal Smart merge does): offsets come back in
     * full-resolution pixels, with the aligner's sub-pixel precision kept. Full-resolution
     * alignment cost 33 s per 12.5 MP frame on the S25 Ultra for no visible gain.
     */
    fun align(reference: ArgbFrame, frame: ArgbFrame, scale: Int = ALIGN_SCALE): OffsetField =
        Aligner.align(reference.luma(scale), frame.luma(scale), scale)

    /** As [align], with the reference's luma worked out once for the whole burst ([referenceLuma] at [scale]). */
    fun align(referenceLuma: Plane, frame: ArgbFrame, scale: Int = ALIGN_SCALE): OffsetField =
        Aligner.align(referenceLuma, frame.luma(scale), scale)

    /**
     * R 1.23.24 (phone run 20261225_191955, 0.6x lens): frames that agree with the reference on
     * less than this share of the pixels added no measured detail, so the 25 MP output was the
     * reference blown up 1.4x: soft and blotchy at 100%, bigger and slower to save. Such a result
     * is brought back to the frames' own size, keeping the merge's noise gain.
     */
    const val MIN_AGREEMENT: Float = 0.75f

    /**
     * R 1.23.26 (phone run 20261225_202200): with memory short, the merge kept only one or two
     * frames 26 times. Two frames sample the finer grid too sparsely, so most output pixels are
     * interpolated and fine text breaks into blocks; such a merge stays at the frames' own size.
     */
    const val MIN_FRAMES: Int = 3

    /** True when [result] holds real extra detail at its larger size. */
    fun keepsLargeSize(result: Result): Boolean = result.framesUsed >= MIN_FRAMES && result.meanAgreement >= MIN_AGREEMENT

    /**
     * [frame] made [w]×[h] (smaller) by area averaging: every source pixel counts by how much of
     * it falls inside each output pixel, so the downscale neither aliases nor softens more than
     * it must. Rows are shared out over [threads].
     */
    fun shrink(frame: ArgbFrame, w: Int, h: Int, threads: Int = 1): ArgbFrame {
        require(w in 1..frame.width && h in 1..frame.height)
        if (w == frame.width && h == frame.height) return frame
        val sx = frame.width.toDouble() / w
        val sy = frame.height.toDouble() / h
        val out = IntArray(w * h)
        val src = frame.pixels
        val sw = frame.width
        fun rows(from: Int, to: Int) {
            for (y in from until to) {
                val y0 = y * sy
                val y1 = y0 + sy
                for (x in 0 until w) {
                    val x0 = x * sx
                    val x1 = x0 + sx
                    var r = 0.0
                    var g = 0.0
                    var b = 0.0
                    var a = 0.0
                    var yy = floor(y0).toInt()
                    while (yy < y1 && yy < frame.height) {
                        val wy = min(y1, yy + 1.0) - max(y0, yy.toDouble())
                        var xx = floor(x0).toInt()
                        while (xx < x1 && xx < sw) {
                            val wt = wy * (min(x1, xx + 1.0) - max(x0, xx.toDouble()))
                            val p = src[yy * sw + xx]
                            r += wt * ((p shr 16) and 0xFF)
                            g += wt * ((p shr 8) and 0xFF)
                            b += wt * (p and 0xFF)
                            a += wt
                            xx++
                        }
                        yy++
                    }
                    val k = if (a > 0.0) 1.0 / a else 0.0
                    out[y * w + x] = (0xFF shl 24) or
                        ((r * k + 0.5).toInt().coerceIn(0, 255) shl 16) or
                        ((g * k + 0.5).toInt().coerceIn(0, 255) shl 8) or
                        (b * k + 0.5).toInt().coerceIn(0, 255)
                }
            }
        }
        val n = threads.coerceIn(1, h)
        if (n == 1) {
            rows(0, h)
        } else {
            val pool = Executors.newFixedThreadPool(n)
            try {
                val step = ceil(h.toDouble() / n).toInt()
                (0 until n).map { i -> pool.submit(Callable { rows(i * step, min(h, (i + 1) * step)) }) }.forEach { it.get() }
            } finally {
                pool.shutdown()
            }
        }
        return ArgbFrame(w, h, out)
    }

    /** Luma block size alignment runs on. */
    const val ALIGN_SCALE: Int = 2

    /** What one strip of output rows added up to, for the agreement figure. */
    private class StripStats(val agreeSum: Double, val agreeCount: Long)

    /**
     * Merges [others] (each with its offset field: frame(x + dx, y + dy) matches reference(x, y))
     * onto [reference] at [scale]. [noiseSigma] is the reference's noise in 8-bit levels; it sets
     * how far a frame may disagree before it is left out. [threads] strips are drawn at a time.
     */
    fun merge(
        reference: ArgbFrame,
        others: List<Aligned>,
        scale: Float,
        noiseSigma: Float,
        stripRows: Int = STRIP_ROWS,
        threads: Int = 1,
    ): Result {
        require(scale >= 1f) { "Scale below 1" }
        val w = reference.width
        val h = reference.height
        val ow = (w * scale).roundToInt()
        val oh = (h * scale).roundToInt()
        val sources = listOf<Aligned?>(null) + others.filter { it.frame.width == w && it.frame.height == h }
        val out = IntArray(ow * oh)
        val geometry = Geometry(reference, sources, scale, w, h, ow, oh, noiseSigma, out)

        val starts = (0 until oh step stripRows).toList()
        // One accumulator per worker, reused strip after strip (R 1.23.9). A fresh 9 MB array per
        // strip meant about 400 MB of large allocations per photo next to a nearly full 512 MB heap:
        // on the S25 Ultra the collector ran between strips and the splat took 10.6 s, against
        // 1.6 s on a desktop with the same frames.
        val workers = if (threads <= 1 || starts.size <= 1) 1 else min(threads, starts.size)
        val buffers = java.util.concurrent.ArrayBlockingQueue<FloatArray>(workers)
        repeat(workers) { buffers.add(FloatArray(stripRows * ow * 4)) }
        fun run(y0: Int): StripStats {
            val acc = buffers.take()
            try {
                return strip(geometry, y0, min(oh, y0 + stripRows), acc)
            } finally {
                buffers.put(acc)
            }
        }
        val stats = if (workers == 1) {
            starts.map(::run)
        } else {
            val pool = Executors.newFixedThreadPool(workers)
            try {
                starts.map { y0 -> pool.submit(Callable { run(y0) }) }.map { it.get() }
            } finally {
                pool.shutdown()
            }
        }
        val agreeSum = stats.sumOf { it.agreeSum }
        val agreeCount = stats.sumOf { it.agreeCount }
        val agreement = if (agreeCount == 0L) 1f else (agreeSum / agreeCount).toFloat()
        return Result(ArgbFrame(ow, oh, out), sources.size, agreement)
    }

    /** Everything a strip needs, shared (read-only) between strips except [out], whose rows are disjoint. */
    private class Geometry(
        val reference: ArgbFrame,
        val sources: List<Aligned?>,
        val scale: Float,
        val w: Int,
        val h: Int,
        val ow: Int,
        val oh: Int,
        val noiseSigma: Float,
        val out: IntArray,
    ) {
        val sigma: Float = KERNEL * scale
        val radius: Int = max(1, ceil(2f * sigma).toInt())
        val inv2s2: Float = 1f / (2f * sigma * sigma)
        val accept: Float = ACCEPT_SIGMAS * noiseSigma + ACCEPT_FLOOR
        val reject: Float = REJECT_SIGMAS * noiseSigma + REJECT_FLOOR

        /** exp(−d² / 2σ²) from a table over the footprint (d² up to (radius + 1)²): exp() was a large share of the splat. */
        private val lutMax: Float = (radius + 1f) * (radius + 1f)
        private val lutStep: Float = GAUSS_STEPS / lutMax
        private val lut: FloatArray = FloatArray(GAUSS_STEPS + 2) { i -> exp(-(i / lutStep) * inv2s2) }

        fun gauss(d2: Float): Float {
            val t = d2 * lutStep
            if (t >= GAUSS_STEPS) return lut[GAUSS_STEPS]
            val i = t.toInt()
            val f = t - i
            return lut[i] + (lut[i + 1] - lut[i]) * f
        }

        /** Per source, each column's two tile columns and the weight between them (null for the reference). */
        val columns: List<Columns?> = sources.map { s -> s?.field?.let { Columns(it, w) } }
    }

    /** A field's tile columns around each pixel column, worked out once per merge instead of per pixel. */
    private class Columns(field: OffsetField, w: Int) {
        val c0 = IntArray(w)
        val c1 = IntArray(w)
        val fx = FloatArray(w)

        init {
            for (x in 0 until w) {
                val tx = (x / field.tileSize - 0.5f).coerceIn(0f, (field.tilesX - 1).toFloat())
                val a = floor(tx).toInt()
                c0[x] = a
                c1[x] = min(a + 1, field.tilesX - 1)
                fx[x] = tx - a
            }
        }
    }

    /** Output rows [y0] until [y1]: splats every source onto them and writes the finished pixels. */
    private fun strip(g: Geometry, y0: Int, y1: Int, acc: FloatArray): StripStats {
        val rows = y1 - y0
        val ow = g.ow
        val radius = g.radius
        // Red, green, blue and weight side by side: one cache line per output pixel's four sums.
        java.util.Arrays.fill(acc, 0, rows * ow * 4, 0f)
        // The Gaussian is separable: one weight per column and per row of the footprint.
        val wxs = FloatArray(2 * radius + 1)
        val wys = FloatArray(2 * radius + 1)
        var agreeSum = 0.0
        var agreeCount = 0L
        // Where a source row can land on the output, per row of tiles: a row whose whole span of
        // offsets puts it outside this strip is skipped without touching its pixels.
        val loLimit = y0 - radius
        val hiLimit = y1 + radius
        for ((si, source) in g.sources.withIndex()) {
            val frame = source?.frame ?: g.reference
            val field = source?.field
            val maxDy = field?.dy?.maxOfOrNull { abs(it) } ?: 0f
            val syStart = max(0, floor((y0 - radius) / g.scale - 1f - maxDy).toInt())
            val syEnd = min(g.h, ceil((y1 + radius) / g.scale + 1f + maxDy).toInt())
            val cols = g.columns[si]
            val rowDx = if (field != null) FloatArray(field.tilesX) else null
            val rowDy = if (field != null) FloatArray(field.tilesX) else null
            for (sy in syStart until syEnd) {
                var dyLo = 0f
                var dyHi = 0f
                if (field != null && rowDx != null && rowDy != null) {
                    // The field interpolated to this row: one value per tile column.
                    val ty = (sy / field.tileSize - 0.5f).coerceIn(0f, (field.tilesY - 1).toFloat())
                    val t0 = floor(ty).toInt()
                    val t1 = min(t0 + 1, field.tilesY - 1)
                    val fy = ty - t0
                    dyLo = Float.MAX_VALUE
                    dyHi = -Float.MAX_VALUE
                    for (c in 0 until field.tilesX) {
                        rowDx[c] = field.dx[t0 * field.tilesX + c] * (1f - fy) + field.dx[t1 * field.tilesX + c] * fy
                        val d = field.dy[t0 * field.tilesX + c] * (1f - fy) + field.dy[t1 * field.tilesX + c] * fy
                        rowDy[c] = d
                        if (d < dyLo) dyLo = d
                        if (d > dyHi) dyHi = d
                    }
                }
                val oyTop = (sy - dyHi + 0.5f) * g.scale - 0.5f
                val oyBottom = (sy - dyLo + 0.5f) * g.scale - 0.5f
                if (oyBottom < loLimit || oyTop >= hiLimit) continue
                for (sx in 0 until g.w) {
                    var dx = 0f
                    var dy = 0f
                    if (rowDx != null && rowDy != null && cols != null) {
                        val c0 = cols.c0[sx]
                        val c1 = cols.c1[sx]
                        val fx = cols.fx[sx]
                        dx = rowDx[c0] * (1f - fx) + rowDx[c1] * fx
                        dy = rowDy[c0] * (1f - fx) + rowDy[c1] * fx
                    }
                    val rx = sx - dx
                    val ry = sy - dy
                    val oyF = (ry + 0.5f) * g.scale - 0.5f
                    if (oyF < loLimit || oyF >= hiLimit) continue
                    val oxF = (rx + 0.5f) * g.scale - 0.5f
                    val p = frame.pixels[sy * g.w + sx]
                    val r = ((p shr 16) and 0xFF).toFloat()
                    val gr = ((p shr 8) and 0xFF).toFloat()
                    val b = (p and 0xFF).toFloat()
                    var robust = 1f
                    if (source != null) {
                        if (rx < 0f || ry < 0f || rx > g.w - 1f || ry > g.h - 1f) continue
                        val d = neighbourDistance(g.reference, rx, ry, r, gr, b)
                        robust = ((g.reject - d) / (g.reject - g.accept)).coerceIn(0f, 1f)
                        agreeSum += robust
                        agreeCount++
                        if (robust <= 0f) continue
                    }
                    val oxStart = max(0, ceil(oxF - radius).toInt())
                    val oxEnd = min(ow - 1, floor(oxF + radius).toInt())
                    val oyStart = max(y0, ceil(oyF - radius).toInt())
                    val oyEnd = min(y1 - 1, floor(oyF + radius).toInt())
                    if (oxStart > oxEnd || oyStart > oyEnd) continue
                    for (ox in oxStart..oxEnd) {
                        val ddx = ox - oxF
                        wxs[ox - oxStart] = g.gauss(ddx * ddx)
                    }
                    for (oy in oyStart..oyEnd) {
                        val ddy = oy - oyF
                        wys[oy - oyStart] = g.gauss(ddy * ddy) * robust
                    }
                    for (oy in oyStart..oyEnd) {
                        val wy = wys[oy - oyStart]
                        var i = ((oy - y0) * ow + oxStart) * 4
                        for (ox in oxStart..oxEnd) {
                            val k = wxs[ox - oxStart] * wy
                            acc[i] += k * r
                            acc[i + 1] += k * gr
                            acc[i + 2] += k * b
                            acc[i + 3] += k
                            i += 4
                        }
                    }
                }
            }
        }
        // Finish the strip; where few samples landed, lean on the upscaled reference.
        for (oy in y0 until y1) {
            val ry = (oy + 0.5f) / g.scale - 0.5f
            for (ox in 0 until ow) {
                val i = ((oy - y0) * ow + ox) * 4
                val aw = acc[i + 3]
                // Under this many samples' weight the reference's share (FILL_WEIGHT) is below half
                // a percent, under one 8-bit level: skip sampling it.
                if (aw >= FILL_SKIP_WEIGHT) {
                    val inv = 1f / aw
                    g.out[oy * ow + ox] = pack(acc[i] * inv, acc[i + 1] * inv, acc[i + 2] * inv)
                    continue
                }
                val rx = (ox + 0.5f) / g.scale - 0.5f
                val base = bilinear(g.reference, rx, ry)
                val wsum = aw + FILL_WEIGHT
                val r = (acc[i] + FILL_WEIGHT * ((base shr 16) and 0xFF)) / wsum
                val gr = (acc[i + 1] + FILL_WEIGHT * ((base shr 8) and 0xFF)) / wsum
                val b = (acc[i + 2] + FILL_WEIGHT * (base and 0xFF)) / wsum
                g.out[oy * ow + ox] = pack(r, gr, b)
            }
        }
        return StripStats(agreeSum, agreeCount)
    }

    /**
     * How far colour (r, g, b) lies outside the range of the reference's four pixels around
     * (x, y), per channel, largest of the three. A real sample of fine detail falls inside that
     * range (it is what the reference saw between its pixels); something that moved falls far
     * outside it. Comparing with an interpolated value instead would reject fine detail itself.
     */
    private fun neighbourDistance(reference: ArgbFrame, x: Float, y: Float, r: Float, g: Float, b: Float): Float {
        val w = reference.width
        val h = reference.height
        val x0 = floor(x).toInt().coerceIn(0, w - 1)
        val y0 = floor(y).toInt().coerceIn(0, h - 1)
        val x1 = min(x0 + 1, w - 1)
        val y1 = min(y0 + 1, h - 1)
        val a = reference.pixels[y0 * w + x0]
        val b2 = reference.pixels[y0 * w + x1]
        val c = reference.pixels[y1 * w + x0]
        val d = reference.pixels[y1 * w + x1]
        return max(outside(a, b2, c, d, 16, r), max(outside(a, b2, c, d, 8, g), outside(a, b2, c, d, 0, b)))
    }

    private fun outside(a: Int, b: Int, c: Int, d: Int, shift: Int, v: Float): Float {
        val ca = (a shr shift) and 0xFF
        val cb = (b shr shift) and 0xFF
        val cc = (c shr shift) and 0xFF
        val cd = (d shr shift) and 0xFF
        val lo = min(min(ca, cb), min(cc, cd))
        val hi = max(max(ca, cb), max(cc, cd))
        return max(0f, max(lo - v, v - hi))
    }

    /** Bilinear sample of [frame] at (x, y), clamped to its edges, packed ARGB. */
    internal fun bilinear(frame: ArgbFrame, x: Float, y: Float): Int {
        val w = frame.width
        val h = frame.height
        val cx = x.coerceIn(0f, w - 1f)
        val cy = y.coerceIn(0f, h - 1f)
        val x0 = floor(cx).toInt()
        val y0 = floor(cy).toInt()
        val x1 = min(x0 + 1, w - 1)
        val y1 = min(y0 + 1, h - 1)
        val fx = cx - x0
        val fy = cy - y0
        val p00 = frame.pixels[y0 * w + x0]
        val p10 = frame.pixels[y0 * w + x1]
        val p01 = frame.pixels[y1 * w + x0]
        val p11 = frame.pixels[y1 * w + x1]
        fun ch(shift: Int): Float {
            val a = ((p00 shr shift) and 0xFF) * (1f - fx) + ((p10 shr shift) and 0xFF) * fx
            val c = ((p01 shr shift) and 0xFF) * (1f - fx) + ((p11 shr shift) and 0xFF) * fx
            return a * (1f - fy) + c * fy
        }
        return pack(ch(16), ch(8), ch(0))
    }

    private fun pack(r: Float, g: Float, b: Float): Int {
        fun c(v: Float) = (v + 0.5f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (c(r) shl 16) or (c(g) shl 8) or c(b)
    }

    /** Footprint of one input pixel on the output grid (Gaussian sigma in output pixels per unit scale). */
    private const val KERNEL: Float = 0.3f
    private const val STRIP_ROWS: Int = 128
    private const val GAUSS_STEPS: Int = 1024
    private const val ACCEPT_SIGMAS: Float = 2f
    private const val ACCEPT_FLOOR: Float = 4f
    private const val REJECT_SIGMAS: Float = 5f
    private const val REJECT_FLOOR: Float = 14f

    /** Weight of the upscaled reference under every output pixel: only matters where no sample landed. */
    private const val FILL_WEIGHT: Float = 0.02f
    private const val FILL_SKIP_WEIGHT: Float = 4f
}
