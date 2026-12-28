package com.presetcam.domain.stack

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * Robust temporal merge of a same-exposure burst onto a reference frame:
 * every frame is aligned tile by tile ([Aligner]), resampled on a smooth offset field, and
 * averaged in with a per-pixel weight that falls to zero where it disagrees with the reference
 * by more than noise and alignment error can explain (moving people, cars, leaves). Static areas
 * get the noise of N frames averaged; moving areas keep the reference frame, so there are no ghosts.
 *
 * Accumulation is split by rows so callers can run it on several cores.
 */
class StackMerger(reference: ArgbFrame, private val scale: Int = DEFAULT_SCALE) {
    val width: Int = reference.width
    val height: Int = reference.height
    private val refLuma: Plane = reference.luma(scale)
    private val sigma: Float = max(FrameStats.noiseSigma(refLuma), MIN_SIGMA)
    private val refGradient: Plane = Raster.boxBlur(FrameStats.gradient(refLuma), 1)
    // var: result() hands the sums over as the colour planes and drops its own references, so a
    // 12.5 MP merge does not hold two full sets of float planes at its memory peak.
    private var sumR = FloatArray(width * height)
    private var sumG = FloatArray(width * height)
    private var sumB = FloatArray(width * height)
    private var weight = FloatArray(width * height)
    private var consumed = false

    /** Frames merged so far, the reference included. */
    var frames: Int = 1
        private set

    /** Share of the merged frames' pixels that were used (1 = nothing rejected as motion). */
    var acceptance: Float = 1f
        private set
    private var acceptanceSum = 0.0

    init {
        val p = reference.pixels
        for (i in p.indices) {
            sumR[i] = ((p[i] shr 16) and 0xFF).toFloat()
            sumG[i] = ((p[i] shr 8) and 0xFF).toFloat()
            sumB[i] = (p[i] and 0xFF).toFloat()
            weight[i] = 1f
        }
    }

    /** Alignment and motion mask of one frame, computed once before its rows are accumulated. */
    class Prepared internal constructor(
        val field: OffsetField,
        val weights: Plane,
        /** Share of this frame the merge will use (0..1); the rest is rejected as motion. */
        val accepted: Float,
        internal val fieldX: AxisTable,
        internal val fieldY: AxisTable,
        internal val weightX: AxisTable,
        internal val weightY: AxisTable,
    )

    fun prepare(frame: ArgbFrame): Prepared {
        require(frame.width == width && frame.height == height) { "Frame size differs from the reference" }
        val luma = frame.luma(scale)
        val field = Aligner.align(refLuma, luma, scale)
        val w = refLuma.width
        val h = refLuma.height
        val diff = FloatArray(refLuma.size)
        // The offset field is bilinear between tile centres: interpolate it down each column of tiles
        // once per row, then along the row, instead of a full 2-D lookup per pixel.
        val fieldX = AxisTable.forField(w, field.tilesX, field.tileSize, scale.toFloat())
        val fieldY = AxisTable.forField(h, field.tilesY, field.tileSize, scale.toFloat())
        val rowDx = FloatArray(field.tilesX)
        val rowDy = FloatArray(field.tilesX)
        val invScale = 1f / scale
        for (y in 0 until h) {
            fieldY.row(y, field.dx, field.tilesX, rowDx)
            fieldY.row(y, field.dy, field.tilesX, rowDy)
            for (x in 0 until w) {
                val sx = x + fieldX.at(x, rowDx) * invScale
                val sy = y + fieldX.at(x, rowDy) * invScale
                diff[y * w + x] = kotlin.math.abs(luma.sample(sx, sy) - refLuma.values[y * w + x])
            }
        }
        // Comparing patch means instead of pixels cuts the noise in the difference by the patch width,
        // so the tolerance can sit close to it and low-contrast movers (grey clothes on a grey street)
        // are caught instead of blended in at half strength.
        val smoothDiff = Raster.boxBlur(Plane(w, h, diff), PATCH_RADIUS)
        val patchTolerance = PATCH_SIGMAS * sigma * SQRT2 / (2 * PATCH_RADIUS + 1)
        val raw = FloatArray(refLuma.size)
        for (i in raw.indices) {
            val tolerance = patchTolerance + EDGE_TOLERANCE * refGradient.values[i]
            raw[i] = 1f - Raster.smoothstep(tolerance, tolerance * REJECT_RATIO, smoothDiff.values[i])
        }
        // A moving subject's soft edge (motion blur, hair) differs less than its body: grow the
        // rejected area by a margin, then feather it so the seam to the merged background is invisible.
        val weights = Raster.boxBlur(Raster.minFilter(Plane(w, h, raw), MARGIN), MARGIN).values
        var accepted = 0.0
        for (v in weights) accepted += v
        return Prepared(
            field = field,
            weights = Plane(w, h, weights),
            accepted = (accepted / weights.size).toFloat(),
            fieldX = AxisTable.forField(width, field.tilesX, field.tileSize, 1f),
            fieldY = AxisTable.forField(height, field.tilesY, field.tileSize, 1f),
            weightX = AxisTable.forPlane(width, w, scale),
            weightY = AxisTable.forPlane(height, h, scale),
        )
    }

    /**
     * Adds [frame] (with its [prepared] alignment) to rows [rowStart] until [rowEnd].
     *
     * The offset field and the weight plane are both bilinear grids, so each row interpolates them
     * vertically once and every pixel only blends two neighbours along the row: the same values as a
     * full 2-D lookup per pixel, at a fraction of the work. Safe to call for disjoint row ranges at once.
     */
    fun accumulate(frame: ArgbFrame, prepared: Prepared, rowStart: Int, rowEnd: Int) {
        if (rowStart == 0) Thread.sleep(300) // PROOF ONLY (ci-benchmarks.md): 300 ms more per merged frame
        val p = frame.pixels
        val field = prepared.field
        val weights = prepared.weights
        val rowDx = FloatArray(field.tilesX)
        val rowDy = FloatArray(field.tilesX)
        val rowW = FloatArray(weights.width)
        val maxX = (width - 1).toFloat()
        val maxY = (height - 1).toFloat()
        for (y in rowStart until min(rowEnd, height)) {
            prepared.fieldY.row(y, field.dx, field.tilesX, rowDx)
            prepared.fieldY.row(y, field.dy, field.tilesX, rowDy)
            prepared.weightY.row(y, weights.values, weights.width, rowW)
            val row = y * width
            for (x in 0 until width) {
                val wgt = prepared.weightX.at(x, rowW)
                if (wgt < MIN_WEIGHT) continue
                val sx = x + prepared.fieldX.at(x, rowDx)
                val sy = y + prepared.fieldX.at(x, rowDy)
                // A sample shifted off the frame would repeat the edge pixel and smear it into
                // stripes; leave that pixel to the frames that cover it (the reference always does).
                if (sx < 0f || sx > maxX || sy < 0f || sy > maxY) continue
                val x0 = sx.toInt()
                val y0 = sy.toInt()
                val x1 = min(x0 + 1, width - 1)
                val y1 = min(y0 + 1, height - 1)
                val fx = sx - x0
                val fy = sy - y0
                val a = p[y0 * width + x0]
                val b = p[y0 * width + x1]
                val c = p[y1 * width + x0]
                val d = p[y1 * width + x1]
                val w00 = (1f - fx) * (1f - fy)
                val w10 = fx * (1f - fy)
                val w01 = (1f - fx) * fy
                val w11 = fx * fy
                val i = row + x
                sumR[i] += wgt * (ch(a, 16) * w00 + ch(b, 16) * w10 + ch(c, 16) * w01 + ch(d, 16) * w11)
                sumG[i] += wgt * (ch(a, 8) * w00 + ch(b, 8) * w10 + ch(c, 8) * w01 + ch(d, 8) * w11)
                sumB[i] += wgt * (ch(a, 0) * w00 + ch(b, 0) * w10 + ch(c, 0) * w01 + ch(d, 0) * w11)
                weight[i] += wgt
            }
        }
    }

    /**
     * Call once after every row of a frame has been accumulated. [prepare] keeps no state, so the
     * next frame can be prepared while this one is still being added; acceptance counts here.
     */
    fun frameDone(prepared: Prepared) {
        acceptanceSum += prepared.accepted
        frames++
        acceptance = ((acceptanceSum + 1.0) / frames).toFloat()
    }

    /** The merged image with [tone] applied (shadow lift and sharpening matched to the frame count). */
    fun result(tone: StackTone): ArgbFrame {
        check(!consumed) { "result() consumes the merger's buffers and can be called once" }
        consumed = true
        val n = width * height
        // The sums become the 0..1 colour planes in place (no second set of three 50 MB planes),
        // and the weights are released before the tone step, which needs several more planes.
        val r = sumR
        val g = sumG
        val b = sumB
        for (i in 0 until n) {
            val inv = 1f / (weight[i] * 255f)
            r[i] *= inv
            g[i] *= inv
            b[i] *= inv
        }
        weight = FloatArray(0)
        sumR = FloatArray(0)
        sumG = FloatArray(0)
        sumB = FloatArray(0)
        return StackTone.apply(width, height, r, g, b, tone)
    }

    private fun ch(argb: Int, shift: Int): Float = ((argb shr shift) and 0xFF).toFloat()

    companion object {
        const val DEFAULT_SCALE: Int = 2
        /** Noise floor: camera JPEGs are already denoised, so the measured noise can be near zero. */
        private const val MIN_SIGMA: Float = 1.5f / 255f
        private const val PATCH_RADIUS: Int = 2
        /** Tolerance in standard deviations of the patch-mean difference of two noisy frames. */
        private const val PATCH_SIGMAS: Float = 4f
        private const val SQRT2: Float = 1.4142135f
        /** Margin around rejected motion, in alignment pixels (twice that at full resolution). */
        private const val MARGIN: Int = 1
        /** Sub-pixel misalignment shows up as a difference proportional to edge strength. */
        private const val EDGE_TOLERANCE: Float = 0.6f
        private const val REJECT_RATIO: Float = 2.5f
        private const val MIN_WEIGHT: Float = 0.01f
    }
}

/**
 * The finishing of a merged image. Averaging lowers noise, which leaves room to lift shadows and
 * restore the crispness lost to resampling.
 *
 * - Detail: a fine (1 px) and a medium (3 px) band are boosted with coring, so differences the
 *   size of the remaining noise are left alone and only real texture is sharpened. The result is
 *   held within the 3x3 neighbourhood's range plus a small margin: no bright or dark rings around
 *   street lights, windows and hair.
 * - Shadows: the lift follows an edge-aware local base (guided filter) instead of each pixel, so
 *   dark areas brighten as a whole and keep their local contrast, and a dark object next to a
 *   bright one gets no halo.
 * - Highlights: where the lift would push a tone past [KNEE] it rolls off smoothly instead of
 *   clipping, and a tone is never made darker than it was.
 *
 * @property shadowLift 0..1 brightening of dark areas (white stays white).
 * @property sharpen strength of the detail boost.
 */
data class StackTone(val shadowLift: Float, val sharpen: Float) {
    companion object {
        val NONE: StackTone = StackTone(0f, 0f)

        /** Night: shadows lifted more as more frames cut the noise; mild sharpening. */
        fun night(frames: Int): StackTone = StackTone(shadowLift = (0.12f * kotlin.math.sqrt(frames.toFloat())).coerceAtMost(0.45f), sharpen = 0.35f)

        /** Smart photo: same look as a single frame, just cleaner. */
        fun smart(): StackTone = StackTone(shadowLift = 0f, sharpen = 0.25f)

        /**
         * Finishes the merged colour planes [r], [g], [b] (0..1, consumed) into 8-bit pixels.
         *
         * Streams the work in strips of rows: luma is computed per strip from the colour planes, the
         * detail filters run on the strip plus a halo as wide as their largest radius, and the shadow
         * lift reads the guided filter's coefficients kept at 1/[BASE_FACTOR] resolution. The result is
         * the same as filtering whole planes, but the only full-size buffers are the three colour
         * planes and the output pixels: no luma, output or filter planes (12.5 MP: 4 planes, 200 MB,
         * instead of up to 8 planes, which ran out of memory at finishing — R1).
         */
        fun apply(width: Int, height: Int, r: FloatArray, g: FloatArray, b: FloatArray, tone: StackTone): ArgbFrame {
            val n = width * height
            val pixels = IntArray(n)
            if (tone.shadowLift <= 0f && tone.sharpen <= 0f) {
                for (i in 0 until n) pixels[i] = pack(r[i], g[i], b[i])
                return ArgbFrame(width, height, pixels)
            }
            val sharpen = tone.sharpen > 0f
            val lift = tone.shadowLift > 0f
            val core = if (sharpen) CORE_SIGMAS * FrameStats.noiseSigmaOf(width, height) { luma(r, g, b, it) } else 0f
            val base = if (lift) {
                val radius = max(BASE_MIN_RADIUS, min(width, height) / BASE_DIVISOR)
                val small = Raster.downsampleOf(width, height, BASE_FACTOR) { luma(r, g, b, it) }
                Raster.guidedCoefficients(small, radius, BASE_EPS, BASE_FACTOR, width, height)
            } else {
                null
            }
            val halo = if (sharpen) MEDIUM_RADIUS else 0
            var y0 = 0
            while (y0 < height) {
                val y1 = min(height, y0 + STRIP_ROWS)
                val a0 = max(0, y0 - halo)
                val a1 = min(height, y1 + halo)
                val first = a0 * width
                val sub = Plane(width, a1 - a0, FloatArray((a1 - a0) * width) { luma(r, g, b, first + it) })
                val s = sub.values
                val fine = if (sharpen) Raster.boxBlur(sub, 1).values else null
                val medium = if (sharpen) Raster.boxBlur(sub, MEDIUM_RADIUS).values else null
                val low = if (sharpen) Raster.minFilter(sub, 1).values else null
                val high = if (sharpen) Raster.maxFilter(sub, 1).values else null
                for (y in y0 until y1) {
                    val row = (y - a0) * width
                    for (x in 0 until width) {
                        val j = row + x
                        val i = y * width + x
                        val lum = s[j]
                        var out = lum
                        if (fine != null && medium != null && low != null && high != null) {
                            val boost = coring(s[j] - fine[j], core) + MEDIUM_WEIGHT * coring(fine[j] - medium[j], core * MEDIUM_CORE)
                            out = (out + tone.sharpen * boost).coerceIn(low[j] - OVERSHOOT, high[j] + OVERSHOOT)
                        }
                        if (base != null) out = lifted(out, base.at(x, y, lum), tone.shadowLift)
                        val ratio = if (lum > 1e-4f) out / lum else 1f
                        val add = if (lum > 1e-4f) 0f else out - lum
                        pixels[i] = pack(r[i] * ratio + add, g[i] * ratio + add, b[i] * ratio + add)
                    }
                }
                y0 = y1
            }
            return ArgbFrame(width, height, pixels)
        }

        /** Rec. 601 luma of pixel [i] of the colour planes, exactly as the finishing has always measured it. */
        private fun luma(r: FloatArray, g: FloatArray, b: FloatArray, i: Int): Float = 0.299f * r[i] + 0.587f * g[i] + 0.114f * b[i]

        private fun pack(r: Float, g: Float, b: Float): Int {
            val rr = (r * 255f + 0.5f).toInt().coerceIn(0, 255)
            val gg = (g * 255f + 0.5f).toInt().coerceIn(0, 255)
            val bb = (b * 255f + 0.5f).toInt().coerceIn(0, 255)
            return OPAQUE or (rr shl 16) or (gg shl 8) or bb
        }

        /** Shadow lift of one tone [before] whose local base (guided filter) is [base]; rolls off above [KNEE]. */
        private fun lifted(before: Float, base: Float, lift: Float): Float {
            val shade = 1f - base.coerceIn(0f, 1f)
            var lifted = before * (1f + lift * shade * shade)
            if (lifted > KNEE) {
                val t = (lifted - KNEE) / (1f - KNEE)
                lifted = max(before, KNEE + (1f - KNEE) * (1f - exp(-t)))
            }
            return lifted
        }

        /**
         * Full-resolution float planes the finishing of a [width] x [height] merge holds at its peak:
         * the three colour planes plus the output pixels. Strip buffers and the low-resolution guided
         * coefficients add a few MB on top ([STRIP_ROWS] rows of a handful of planes).
         */
        const val PEAK_PLANES: Int = 4

        /** Shrinks [d] towards zero by [threshold]: noise-sized differences are not sharpened. */
        private fun coring(d: Float, threshold: Float): Float = when {
            d > threshold -> d - threshold
            d < -threshold -> d + threshold
            else -> 0f
        }

        private const val OPAQUE: Int = -0x1000000
        private const val CORE_SIGMAS: Float = 1f
        private const val MEDIUM_RADIUS: Int = 3
        private const val STRIP_ROWS: Int = 256
        private const val MEDIUM_WEIGHT: Float = 0.5f
        private const val MEDIUM_CORE: Float = 0.5f
        /** Sharpening may go this far (0..1 luma) beyond the 3x3 neighbourhood's range. */
        private const val OVERSHOOT: Float = 2f / 255f
        private const val BASE_MIN_RADIUS: Int = 4
        private const val BASE_DIVISOR: Int = 24
        private const val BASE_EPS: Float = 0.02f
        private const val BASE_FACTOR: Int = 4
        /** Lifted tones above this roll off towards white instead of clipping. */
        private const val KNEE: Float = 0.9f
    }
}

/**
 * Precomputed bilinear lookups along one axis: for every pixel index, the two grid cells it falls
 * between and the blend. Lets a 2-D bilinear grid be sampled as "one vertical blend per row, one
 * horizontal blend per pixel" with no divisions, floors or clamps in the inner loop.
 */
internal class AxisTable private constructor(private val i0: IntArray, private val i1: IntArray, private val f: FloatArray) {
    /** [grid] (rows of [stride] values) blended vertically for pixel row [y], written to [out]. */
    fun row(y: Int, grid: FloatArray, stride: Int, out: FloatArray) {
        val a = i0[y] * stride
        val b = i1[y] * stride
        val t = f[y]
        val s = 1f - t
        for (k in 0 until stride) out[k] = grid[a + k] * s + grid[b + k] * t
    }

    /** The value at pixel column [x] of a row prepared by [row]. */
    fun at(x: Int, row: FloatArray): Float {
        val t = f[x]
        return row[i0[x]] * (1f - t) + row[i1[x]] * t
    }

    companion object {
        /**
         * Pixels 0 until [pixels] of a plane with [pixelSize] full-resolution pixels each, against an
         * [OffsetField] axis of [tiles] tiles of [tileSize] full-resolution pixels (as OffsetField.dxAt).
         */
        fun forField(pixels: Int, tiles: Int, tileSize: Float, pixelSize: Float): AxisTable =
            build(pixels, tiles) { x -> (x + 0.5f) * pixelSize / tileSize - 0.5f }

        /** Full-resolution pixels 0 until [pixels] against a plane axis of [cells] at [scale] pixels each (as Plane.sample). */
        fun forPlane(pixels: Int, cells: Int, scale: Int): AxisTable {
            val inv = 1f / scale
            return build(pixels, cells) { x -> (x + 0.5f) * inv - 0.5f }
        }

        private inline fun build(pixels: Int, cells: Int, position: (Int) -> Float): AxisTable {
            val i0 = IntArray(pixels)
            val i1 = IntArray(pixels)
            val f = FloatArray(pixels)
            val last = (cells - 1).toFloat()
            for (x in 0 until pixels) {
                val t = position(x).coerceIn(0f, last)
                val a = t.toInt()
                i0[x] = a
                i1[x] = min(a + 1, cells - 1)
                f[x] = t - a
            }
            return AxisTable(i0, i1, f)
        }
    }
}
