package com.presetcam.domain.stack

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Long exposure, light trails and astro: frames blended over time, one at a time, so a long
 * burst never has to sit in memory at once.
 *
 * Unlike [StackMerger], nothing that moves is rejected: moving water, clouds and car lights are
 * exactly what these photos are for. Frames are only shifted as a whole to cancel hand shake (the
 * median of the [Aligner] field, so moving parts of the scene don't pull the shift).
 *
 * - [Blend.MEAN] averages every frame: silky water, smooth crowds, and for astro sqrt(n) less noise.
 * - [Blend.LIGHTEN] keeps the brightest value of each pixel: light trails, fireworks, star trails.
 *
 * Sums are kept as unsigned 16-bit per channel, so a mean takes up to [MAX_FRAMES] frames.
 */
class TimeStack(
    // Not kept: its 50 MB of pixels are copied into the sums (or the brightest frame) at once, and
    // must be collectable before the finishing step needs its planes (M06 ran out of memory there).
    reference: ArgbFrame,
    val blend: Blend,
    private val align: Boolean = true,
) {
    enum class Blend { MEAN, LIGHTEN }

    val width: Int = reference.width
    val height: Int = reference.height
    private val count: Int = width * height
    // var: result() turns the sums into colour planes and drops them before the finishing step.
    private var sums: ShortArray? = if (blend == Blend.MEAN) ShortArray(count * 3) else null
    private var consumed = false
    private val brightest: IntArray? = if (blend == Blend.LIGHTEN) reference.pixels.copyOf() else null
    private val referenceLuma = if (align) reference.luma(ALIGN_SCALE) else null

    /** Frames blended so far, the reference included. */
    var frames: Int = 0
        private set

    /** Frames left out: another size, or shifted too far to be the same view. */
    var skipped: Int = 0
        private set

    /** Shake each blended frame was shifted by, full-resolution pixels (dx, dy). */
    val shifts: MutableList<Pair<Float, Float>> = mutableListOf()

    init {
        if (sums != null) addMean(reference, 0f, 0f)
        frames = 1
        shifts += 0f to 0f
    }

    /** The whole-frame shift of [frame] against the reference: frame(x + dx, y + dy) = reference(x, y). */
    fun shake(frame: ArgbFrame): Pair<Float, Float> {
        val ref = referenceLuma ?: return 0f to 0f
        val field = Aligner.align(ref, frame.luma(ALIGN_SCALE), ALIGN_SCALE)
        return median(field.dx) to median(field.dy)
    }

    /** Adds one frame; false when it was left out. */
    fun add(frame: ArgbFrame): Boolean {
        check(!consumed) { "Frames cannot be added after result()" }
        if (frame.width != width || frame.height != height || frames >= MAX_FRAMES) {
            skipped++
            return false
        }
        val (dx, dy) = shake(frame)
        if (abs(dx) > width * MAX_SHIFT || abs(dy) > height * MAX_SHIFT) {
            skipped++
            return false
        }
        if (sums != null) addMean(frame, dx, dy) else addLighten(frame, dx, dy)
        frames++
        shifts += dx to dy
        return true
    }

    private fun addMean(frame: ArgbFrame, dx: Float, dy: Float) {
        val s = sums ?: return
        forEachShifted(frame, dx, dy) { i, r, g, b ->
            val o = i * 3
            s[o] = ((s[o].toInt() and MASK) + r).toShort()
            s[o + 1] = ((s[o + 1].toInt() and MASK) + g).toShort()
            s[o + 2] = ((s[o + 2].toInt() and MASK) + b).toShort()
        }
    }

    private fun addLighten(frame: ArgbFrame, dx: Float, dy: Float) {
        val out = brightest ?: return
        forEachShifted(frame, dx, dy) { i, r, g, b ->
            val p = out[i]
            val pr = max((p shr 16) and 0xFF, r)
            val pg = max((p shr 8) and 0xFF, g)
            val pb = max(p and 0xFF, b)
            out[i] = OPAQUE or (pr shl 16) or (pg shl 8) or pb
        }
    }

    /** Samples [frame] shifted by (dx, dy), bilinear for the sub-pixel part, edges clamped. */
    private inline fun forEachShifted(frame: ArgbFrame, dx: Float, dy: Float, sink: (Int, Int, Int, Int) -> Unit) {
        val px = frame.pixels
        val ix = floor(dx).toInt()
        val iy = floor(dy).toInt()
        val fx = dx - ix
        val fy = dy - iy
        val whole = fx < SUBPIXEL && fy < SUBPIXEL
        val w00 = (1f - fx) * (1f - fy)
        val w10 = fx * (1f - fy)
        val w01 = (1f - fx) * fy
        val w11 = fx * fy
        for (y in 0 until height) {
            val y0 = (y + iy).coerceIn(0, height - 1)
            val y1 = min(y0 + 1, height - 1)
            for (x in 0 until width) {
                val x0 = (x + ix).coerceIn(0, width - 1)
                val i = y * width + x
                if (whole) {
                    val p = px[y0 * width + x0]
                    sink(i, (p shr 16) and 0xFF, (p shr 8) and 0xFF, p and 0xFF)
                } else {
                    val x1 = min(x0 + 1, width - 1)
                    val a = px[y0 * width + x0]
                    val b = px[y0 * width + x1]
                    val c = px[y1 * width + x0]
                    val d = px[y1 * width + x1]
                    sink(
                        i,
                        mix(a, b, c, d, 16, w00, w10, w01, w11),
                        mix(a, b, c, d, 8, w00, w10, w01, w11),
                        mix(a, b, c, d, 0, w00, w10, w01, w11),
                    )
                }
            }
        }
    }

    /**
     * The blended photo. A mean keeps the extra precision of the average through [gainStops] and
     * [tone] (shadow lift and sharpening); lighten returns the brightest pixels as they are.
     * [gainStops] brightens a stack whose frames were darker than the scene needed (astro, where the
     * sensor's longest frame is too short): the gain is linear light, with a shoulder so that
     * highlights roll off instead of clipping, and colour ratios stay as captured.
     */
    fun result(tone: StackTone = StackTone.NONE, gainStops: Float = 0f): ArgbFrame {
        check(!consumed) { "result() consumes the sums and can be called once" }
        if (sums == null) return ArgbFrame(width, height, brightest!!.copyOf())
        consumed = true
        val (r, g, b) = meanPlanes()
        if (gainStops > 0f) brighten(r, g, b, gainStops)
        return StackTone.apply(width, height, r, g, b, tone)
    }

    /**
     * The mean as three colour planes, dropping the 16-bit sums (75 MB at 12.5 MP). In its own
     * function so that no local of [result] still points at the sums while the finishing runs.
     */
    private fun meanPlanes(): Triple<FloatArray, FloatArray, FloatArray> {
        val s = checkNotNull(sums)
        sums = null
        val inv = 1f / (frames * 255f)
        val r = FloatArray(count) { (s[it * 3].toInt() and MASK) * inv }
        val g = FloatArray(count) { (s[it * 3 + 1].toInt() and MASK) * inv }
        val b = FloatArray(count) { (s[it * 3 + 2].toInt() and MASK) * inv }
        return Triple(r, g, b)
    }

    companion object {
        /** 255 x 257 fits an unsigned 16-bit sum. */
        const val MAX_FRAMES: Int = 257

        /**
         * Full-resolution 4-byte planes at the peak (see com.presetcam.domain.image.MemoryBudget): while
         * blending, the 16-bit sums (1.5 planes) and the frame being added, plus the read-ahead frame
         * when [prefetch] is on; at [result], the sums next to the three colour planes, then the
         * colour planes and the output pixels. The result step is the larger one.
         */
        fun peakPlanes(prefetch: Boolean): Double = maxOf(SUM_PLANES + 1.0 + if (prefetch) 1.0 else 0.0, SUM_PLANES + 3.0)

        private const val SUM_PLANES: Double = 1.5
        const val ALIGN_SCALE: Int = 4
        /** A frame shifted by more than this share of the image is a different view: left out. */
        const val MAX_SHIFT: Float = 0.05f
        private const val SUBPIXEL: Float = 0.02f
        private const val MASK: Int = 0xFFFF
        private const val OPAQUE: Int = -0x1000000

        /** Encoded JPEG values are close to a 2.2 power of linear light. */
        private const val GAMMA: Double = 2.2

        /**
         * Brightens encoded values by [stops] in linear light. The curve x·k / (1 + x·(k - 1))
         * has slope k in the shadows and still maps white to white. Colour keeps its ratios.
         */
        fun brighten(r: FloatArray, g: FloatArray, b: FloatArray, stops: Float) {
            val k = Math.pow(2.0, stops.toDouble())
            for (i in r.indices) {
                val y = (0.299f * r[i] + 0.587f * g[i] + 0.114f * b[i]).toDouble()
                if (y <= 0.0) continue
                val lin = Math.pow(y, GAMMA)
                val out = Math.pow(lin * k / (1.0 + lin * (k - 1.0)), 1.0 / GAMMA)
                val scale = (out / y).toFloat()
                r[i] = (r[i] * scale).coerceAtMost(1f)
                g[i] = (g[i] * scale).coerceAtMost(1f)
                b[i] = (b[i] * scale).coerceAtMost(1f)
            }
        }

        fun median(values: FloatArray): Float {
            if (values.isEmpty()) return 0f
            val sorted = values.sortedArray()
            val mid = sorted.size / 2
            return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2f
        }

        private fun mix(a: Int, b: Int, c: Int, d: Int, shift: Int, w00: Float, w10: Float, w01: Float, w11: Float): Int {
            val v = ((a shr shift) and 0xFF) * w00 + ((b shr shift) and 0xFF) * w10 +
                ((c shr shift) and 0xFF) * w01 + ((d shr shift) and 0xFF) * w11
            return (v + 0.5f).toInt().coerceIn(0, 255)
        }
    }
}
