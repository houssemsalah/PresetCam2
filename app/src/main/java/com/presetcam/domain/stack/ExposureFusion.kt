package com.presetcam.domain.stack

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * HDR merge of an exposure bracket by exposure fusion (Mertens, Kautz and Van Reeth): each
 * pixel takes most from the frames where it is well exposed and has local contrast, so the
 * darker frame supplies the highlights and the brighter one the shadows. No radiometric model is
 * needed, which suits JPEG frames that the camera has already tone mapped.
 *
 * Frames are aligned with exposure-invariant bitmaps ([Aligner.alignExposures]); a frame is
 * ignored wherever it contradicts the reference beyond what its exposure difference explains, so
 * subjects that moved between frames do not ghost. Weights are computed at low resolution and
 * smoothed, which keeps the blend free of seams.
 */
object ExposureFusion {
    /** One bracketed frame and its exposure relative to the reference, in stops. */
    class Exposure(val frame: ArgbFrame, val ev: Float)

    private const val ALIGN_SCALE = 2
    private const val WEIGHT_SCALE = 8
    private const val WELL_EXPOSED_SIGMA = 0.2f
    private const val CONTRAST_FLOOR = 0.02f
    private const val GAMMA = 2.2f
    /** Disagreement (in stops, after exposure correction) beyond which a frame is treated as moved. */
    private const val GHOST_STOPS = 0.6f
    private const val MIN_WEIGHT = 1e-4f

    fun fuse(exposures: List<Exposure>, referenceIndex: Int): ArgbFrame {
        require(exposures.isNotEmpty() && referenceIndex in exposures.indices) { "No reference frame" }
        val reference = exposures[referenceIndex].frame
        val width = reference.width
        val height = reference.height
        require(exposures.all { it.frame.width == width && it.frame.height == height }) { "Bracket frames differ in size" }
        if (exposures.size == 1) return reference

        val refAlign = reference.luma(ALIGN_SCALE)
        val shifts = exposures.mapIndexed { k, e ->
            if (k == referenceIndex) {
                0 to 0
            } else {
                val field = Aligner.alignExposures(refAlign, e.frame.luma(ALIGN_SCALE), ALIGN_SCALE)
                field.dx[0].roundToInt() to field.dy[0].roundToInt()
            }
        }
        val refSmall = reference.luma(WEIGHT_SCALE)
        val sw = refSmall.width
        val sh = refSmall.height
        val weights = exposures.mapIndexed { k, e ->
            val small = e.frame.luma(WEIGHT_SCALE)
            val (dx, dy) = shifts[k]
            val shifted = Plane(sw, sh, FloatArray(sw * sh) { i ->
                small.sample((i % sw) + dx.toFloat() / WEIGHT_SCALE, (i / sw) + dy.toFloat() / WEIGHT_SCALE)
            })
            weightMap(shifted, refSmall, e.ev - exposures[referenceIndex].ev, isReference = k == referenceIndex)
        }
        // Normalise, smooth (seam-free blend), normalise again.
        normalise(weights)
        val radius = max(2, min(sw, sh) / 40)
        val smooth = weights.map { Raster.softBlur(it, radius) }
        normalise(smooth)

        val out = IntArray(width * height)
        val inv = 1f / WEIGHT_SCALE
        for (y in 0 until height) {
            val wy = (y + 0.5f) * inv - 0.5f
            for (x in 0 until width) {
                val wx = (x + 0.5f) * inv - 0.5f
                var r = 0f
                var g = 0f
                var b = 0f
                for (k in exposures.indices) {
                    val wgt = smooth[k].sample(wx, wy)
                    if (wgt < MIN_WEIGHT) continue
                    val (dx, dy) = shifts[k]
                    val sx = (x + dx).coerceIn(0, width - 1)
                    val sy = (y + dy).coerceIn(0, height - 1)
                    val p = exposures[k].frame.pixels[sy * width + sx]
                    r += wgt * ((p shr 16) and 0xFF)
                    g += wgt * ((p shr 8) and 0xFF)
                    b += wgt * (p and 0xFF)
                }
                out[y * width + x] = OPAQUE or (clamp8(r) shl 16) or (clamp8(g) shl 8) or clamp8(b)
            }
        }
        return ArgbFrame(width, height, out)
    }

    /** Well-exposedness x local contrast, zeroed where the frame contradicts the reference. */
    fun weightMap(luma: Plane, refLuma: Plane, evFromReference: Float, isReference: Boolean): Plane {
        val w = luma.width
        val h = luma.height
        val v = luma.values
        val gain = 2f.pow(evFromReference)
        val out = FloatArray(luma.size)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                val l = v[i]
                val lap = abs(4f * l - v[y * w + max(x - 1, 0)] - v[y * w + min(x + 1, w - 1)] -
                    v[max(y - 1, 0) * w + x] - v[min(y + 1, h - 1) * w + x])
                val wellExposed = exp(-((l - 0.5f) * (l - 0.5f)) / (2f * WELL_EXPOSED_SIGMA * WELL_EXPOSED_SIGMA))
                var wgt = wellExposed * (lap + CONTRAST_FLOOR)
                if (!isReference && moved(l, refLuma.values[i], gain)) wgt = 0f
                out[i] = max(wgt, if (isReference) MIN_WEIGHT * 10f else 0f)
            }
        }
        return Plane(w, h, out)
    }

    /** True when [l] is not what the reference pixel [ref] would look like [gain] times brighter. */
    fun moved(l: Float, ref: Float, gain: Float): Boolean {
        val refLinear = ref.coerceAtLeast(1e-4f).pow(GAMMA)
        val predicted = (refLinear * gain).pow(1f / GAMMA)
        // Only comparable where neither value is clipped or lost in black.
        if (ref !in 0.03f..0.92f || predicted !in 0.03f..0.92f || l !in 0.03f..0.97f) return false
        val stops = abs(ln(l.pow(GAMMA) / (refLinear * gain)) / ln(2f))
        return stops > GHOST_STOPS
    }

    private fun normalise(maps: List<Plane>) {
        val n = maps.first().size
        for (i in 0 until n) {
            var sum = 0f
            for (m in maps) sum += m.values[i]
            if (sum <= 0f) continue
            for (m in maps) m.values[i] /= sum
        }
    }

    private fun clamp8(v: Float): Int = (v + 0.5f).toInt().coerceIn(0, 255)

    private const val OPAQUE: Int = -0x1000000
}
