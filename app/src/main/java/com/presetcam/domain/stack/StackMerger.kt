package com.presetcam.domain.stack

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.floor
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
class StackMerger(private val reference: ArgbFrame, private val scale: Int = DEFAULT_SCALE) {
    val width: Int = reference.width
    val height: Int = reference.height
    private val refLuma: Plane = reference.luma(scale)
    private val sigma: Float = max(FrameStats.noiseSigma(refLuma), MIN_SIGMA)
    private val refGradient: Plane = Raster.boxBlur(FrameStats.gradient(refLuma), 1)
    private val sumR = FloatArray(width * height)
    private val sumG = FloatArray(width * height)
    private val sumB = FloatArray(width * height)
    private val weight = FloatArray(width * height)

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
    )

    fun prepare(frame: ArgbFrame): Prepared {
        require(frame.width == width && frame.height == height) { "Frame size differs from the reference" }
        val luma = frame.luma(scale)
        val field = Aligner.align(refLuma, luma, scale)
        val w = refLuma.width
        val h = refLuma.height
        val diff = FloatArray(refLuma.size)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val cx = (x + 0.5f) * scale
                val cy = (y + 0.5f) * scale
                val sx = x + field.dxAt(cx, cy) / scale
                val sy = y + field.dyAt(cx, cy) / scale
                diff[y * w + x] = kotlin.math.abs(luma.sample(sx, sy) - refLuma.values[y * w + x])
            }
        }
        val smoothDiff = Raster.boxBlur(Plane(w, h, diff), 1)
        val weights = FloatArray(refLuma.size)
        var accepted = 0.0
        for (i in weights.indices) {
            val tolerance = TOLERANCE_SIGMAS * sigma + EDGE_TOLERANCE * refGradient.values[i]
            weights[i] = 1f - Raster.smoothstep(tolerance, tolerance * REJECT_RATIO, smoothDiff.values[i])
            accepted += weights[i]
        }
        acceptanceSum += accepted / weights.size
        acceptance = ((acceptanceSum + 1.0) / (frames + 1)).toFloat()
        return Prepared(field, Plane(w, h, weights), (accepted / weights.size).toFloat())
    }

    /** Adds [frame] (with its [prepared] alignment) to rows [rowStart] until [rowEnd]. */
    fun accumulate(frame: ArgbFrame, prepared: Prepared, rowStart: Int, rowEnd: Int) {
        val p = frame.pixels
        val field = prepared.field
        val weights = prepared.weights
        val inv = 1f / scale
        for (y in rowStart until min(rowEnd, height)) {
            val cy = y + 0.5f
            for (x in 0 until width) {
                val cx = x + 0.5f
                val wgt = weights.sample(cx * inv - 0.5f, cy * inv - 0.5f)
                if (wgt < MIN_WEIGHT) continue
                val sx = (x + field.dxAt(cx, cy)).coerceIn(0f, (width - 1).toFloat())
                val sy = (y + field.dyAt(cx, cy)).coerceIn(0f, (height - 1).toFloat())
                val x0 = floor(sx).toInt()
                val y0 = floor(sy).toInt()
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
                val i = y * width + x
                sumR[i] += wgt * (ch(a, 16) * w00 + ch(b, 16) * w10 + ch(c, 16) * w01 + ch(d, 16) * w11)
                sumG[i] += wgt * (ch(a, 8) * w00 + ch(b, 8) * w10 + ch(c, 8) * w01 + ch(d, 8) * w11)
                sumB[i] += wgt * (ch(a, 0) * w00 + ch(b, 0) * w10 + ch(c, 0) * w01 + ch(d, 0) * w11)
                weight[i] += wgt
            }
        }
    }

    /** Call once after every row of a frame has been accumulated. */
    fun frameDone() {
        frames++
    }

    /** The merged image with [tone] applied (shadow lift and sharpening matched to the frame count). */
    fun result(tone: StackTone): ArgbFrame {
        val n = width * height
        val r = FloatArray(n)
        val g = FloatArray(n)
        val b = FloatArray(n)
        for (i in 0 until n) {
            val inv = 1f / (weight[i] * 255f)
            r[i] = sumR[i] * inv
            g[i] = sumG[i] * inv
            b[i] = sumB[i] * inv
        }
        return StackTone.apply(width, height, r, g, b, tone)
    }

    private fun ch(argb: Int, shift: Int): Float = ((argb shr shift) and 0xFF).toFloat()

    companion object {
        const val DEFAULT_SCALE: Int = 2
        /** Noise floor: camera JPEGs are already denoised, so the measured noise can be near zero. */
        private const val MIN_SIGMA: Float = 1.5f / 255f
        private const val TOLERANCE_SIGMAS: Float = 3f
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
 * @property shadowLift 0..1 brightening of dark tones (highlights untouched).
 * @property sharpen unsharp-mask amount on luma, radius 1 px.
 */
data class StackTone(val shadowLift: Float, val sharpen: Float) {
    companion object {
        val NONE: StackTone = StackTone(0f, 0f)

        /** Night: shadows lifted more as more frames cut the noise; mild sharpening. */
        fun night(frames: Int): StackTone = StackTone(shadowLift = (0.12f * kotlin.math.sqrt(frames.toFloat())).coerceAtMost(0.45f), sharpen = 0.35f)

        /** Smart photo: same look as a single frame, just cleaner. */
        fun smart(): StackTone = StackTone(shadowLift = 0f, sharpen = 0.25f)

        fun apply(width: Int, height: Int, r: FloatArray, g: FloatArray, b: FloatArray, tone: StackTone): ArgbFrame {
            val n = width * height
            if (tone.shadowLift > 0f || tone.sharpen > 0f) {
                val luma = Plane(width, height, FloatArray(n) { 0.299f * r[it] + 0.587f * g[it] + 0.114f * b[it] })
                val blur = if (tone.sharpen > 0f) Raster.boxBlur(luma, 1) else luma
                for (i in 0 until n) {
                    val y = luma.values[i]
                    val sharpened = y + tone.sharpen * (y - blur.values[i])
                    // Lift: y + k*y*(1-y)^2 raises shadows and low mid-tones, leaves white at white.
                    val lifted = sharpened + tone.shadowLift * sharpened.coerceIn(0f, 1f) * (1f - sharpened.coerceIn(0f, 1f)).let { it * it }
                    val ratio = if (y > 1e-4f) lifted / y else 1f
                    val add = if (y > 1e-4f) 0f else lifted - y
                    r[i] = r[i] * ratio + add
                    g[i] = g[i] * ratio + add
                    b[i] = b[i] * ratio + add
                }
            }
            val pixels = IntArray(n) { i ->
                val rr = (r[i] * 255f + 0.5f).toInt().coerceIn(0, 255)
                val gg = (g[i] * 255f + 0.5f).toInt().coerceIn(0, 255)
                val bb = (b[i] * 255f + 0.5f).toInt().coerceIn(0, 255)
                OPAQUE or (rr shl 16) or (gg shl 8) or bb
            }
            return ArgbFrame(width, height, pixels)
        }

        private const val OPAQUE: Int = -0x1000000
    }
}
