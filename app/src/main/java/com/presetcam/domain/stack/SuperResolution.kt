package com.presetcam.domain.stack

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
 * The output is built in strips of rows, so a 25 MP result never needs full-size float buffers.
 * The detail it adds is real (measured samples), not invented; it is still bounded by the lens
 * and by how much the hand moved.
 */
object SuperResolution {
    class Aligned(val frame: ArgbFrame, val field: OffsetField)

    class Result(val frame: ArgbFrame, val framesUsed: Int, val meanAgreement: Float)

    /** Largest output this merge writes (25 MP): the scale is lowered to stay under it. */
    const val MAX_OUTPUT_PIXELS: Long = 25_000_000L

    /** Linear scale for a [width]×[height] input: 2 when it fits under [maxPixels], less otherwise. */
    fun scaleFor(width: Int, height: Int, maxPixels: Long = MAX_OUTPUT_PIXELS): Float {
        val input = width.toLong() * height
        if (input <= 0) return 1f
        return min(2f, sqrt(maxPixels.toDouble() / input).toFloat()).coerceAtLeast(1f)
    }

    /** Aligns [frame] to [reference] at full resolution, with the stack's tile aligner. */
    fun align(reference: ArgbFrame, frame: ArgbFrame): OffsetField = Aligner.align(reference.luma(1), frame.luma(1), 1)

    /**
     * Merges [others] (each with its offset field: frame(x + dx, y + dy) matches reference(x, y))
     * onto [reference] at [scale]. [noiseSigma] is the reference's noise in 8-bit levels; it sets
     * how far a frame may disagree before it is left out.
     */
    fun merge(reference: ArgbFrame, others: List<Aligned>, scale: Float, noiseSigma: Float, stripRows: Int = STRIP_ROWS): Result {
        require(scale >= 1f) { "Scale below 1" }
        val w = reference.width
        val h = reference.height
        val ow = (w * scale).roundToInt()
        val oh = (h * scale).roundToInt()
        val sigma = KERNEL * scale
        val radius = max(1, ceil(2f * sigma).toInt())
        val inv2s2 = 1f / (2f * sigma * sigma)
        val accept = ACCEPT_SIGMAS * noiseSigma + ACCEPT_FLOOR
        val reject = REJECT_SIGMAS * noiseSigma + REJECT_FLOOR
        val sources = listOf<Aligned?>(null) + others.filter { it.frame.width == w && it.frame.height == h }
        val out = IntArray(ow * oh)
        var agreeSum = 0.0
        var agreeCount = 0L

        var y0 = 0
        while (y0 < oh) {
            val y1 = min(oh, y0 + stripRows)
            val rows = y1 - y0
            val accR = FloatArray(rows * ow)
            val accG = FloatArray(rows * ow)
            val accB = FloatArray(rows * ow)
            val accW = FloatArray(rows * ow)
            for (source in sources) {
                val frame = source?.frame ?: reference
                val field = source?.field
                val maxDy = field?.dy?.maxOfOrNull { abs(it) } ?: 0f
                val syStart = max(0, floor((y0 - radius) / scale - 1f - maxDy).toInt())
                val syEnd = min(h, ceil((y1 + radius) / scale + 1f + maxDy).toInt())
                for (sy in syStart until syEnd) {
                    for (sx in 0 until w) {
                        val dx = field?.dxAt(sx.toFloat(), sy.toFloat()) ?: 0f
                        val dy = field?.dyAt(sx.toFloat(), sy.toFloat()) ?: 0f
                        val rx = sx - dx
                        val ry = sy - dy
                        val oyF = (ry + 0.5f) * scale - 0.5f
                        if (oyF < y0 - radius || oyF >= y1 + radius) continue
                        val oxF = (rx + 0.5f) * scale - 0.5f
                        val p = frame.pixels[sy * w + sx]
                        val r = ((p shr 16) and 0xFF).toFloat()
                        val g = ((p shr 8) and 0xFF).toFloat()
                        val b = (p and 0xFF).toFloat()
                        var robust = 1f
                        if (source != null) {
                            if (rx < 0f || ry < 0f || rx > w - 1f || ry > h - 1f) continue
                            val d = neighbourDistance(reference, rx, ry, r, g, b)
                            robust = ((reject - d) / (reject - accept)).coerceIn(0f, 1f)
                            agreeSum += robust
                            agreeCount++
                            if (robust <= 0f) continue
                        }
                        val oxStart = max(0, ceil(oxF - radius).toInt())
                        val oxEnd = min(ow - 1, floor(oxF + radius).toInt())
                        val oyStart = max(y0, ceil(oyF - radius).toInt())
                        val oyEnd = min(y1 - 1, floor(oyF + radius).toInt())
                        for (oy in oyStart..oyEnd) {
                            val ddy = oy - oyF
                            val row = (oy - y0) * ow
                            for (ox in oxStart..oxEnd) {
                                val ddx = ox - oxF
                                val k = exp(-(ddx * ddx + ddy * ddy) * inv2s2) * robust
                                val i = row + ox
                                accR[i] += k * r
                                accG[i] += k * g
                                accB[i] += k * b
                                accW[i] += k
                            }
                        }
                    }
                }
            }
            // Finish the strip; where few samples landed, lean on the upscaled reference.
            for (oy in y0 until y1) {
                val ry = (oy + 0.5f) / scale - 0.5f
                for (ox in 0 until ow) {
                    val rx = (ox + 0.5f) / scale - 0.5f
                    val base = bilinear(reference, rx, ry)
                    val i = (oy - y0) * ow + ox
                    val wsum = accW[i] + FILL_WEIGHT
                    val r = (accR[i] + FILL_WEIGHT * ((base shr 16) and 0xFF)) / wsum
                    val g = (accG[i] + FILL_WEIGHT * ((base shr 8) and 0xFF)) / wsum
                    val b = (accB[i] + FILL_WEIGHT * (base and 0xFF)) / wsum
                    out[oy * ow + ox] = pack(r, g, b)
                }
            }
            y0 = y1
        }
        val agreement = if (agreeCount == 0L) 1f else (agreeSum / agreeCount).toFloat()
        return Result(ArgbFrame(ow, oh, out), sources.size, agreement)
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
    private const val ACCEPT_SIGMAS: Float = 2f
    private const val ACCEPT_FLOOR: Float = 4f
    private const val REJECT_SIGMAS: Float = 5f
    private const val REJECT_FLOOR: Float = 14f

    /** Weight of the upscaled reference under every output pixel: only matters where no sample landed. */
    private const val FILL_WEIGHT: Float = 0.02f
}
