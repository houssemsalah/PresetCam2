package com.presetcam.domain.stack

import com.presetcam.domain.image.GuidedCoefficients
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
 * HDR merge of an exposure bracket by exposure fusion (Mertens, Kautz and Van Reeth), anchored
 * on the reference: the normal exposure stays the photo, the darker frame supplies only what the
 * reference clips and the brighter one only what it loses in black, so a scene with no clipping
 * keeps its contrast instead of turning grey. No radiometric model is
 * needed, which suits JPEG frames that the camera has already tone mapped.
 *
 * Frames are aligned with exposure-invariant bitmaps ([Aligner.alignExposures]); a frame is
 * ignored wherever it contradicts the reference beyond what its exposure difference explains, so
 * subjects that moved between frames do not ghost. Weights are computed at low resolution and
 * smoothed with a guided filter led by the reference's brightness, then brought to full size with
 * the reference's own detail (He and Sun's guided upsampling): the blend stays free of seams but
 * follows edges, so a wall beside a bright window gets no glow or dark band from the window's
 * frame (R-009), which a plain blur gave.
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
    /** Reference levels beyond which it is clipped or lost in black, so only one side can be compared. */
    private const val CLIP_HIGH = 0.92f
    private const val CLIP_LOW = 0.03f
    /** Guided-filter regulariser: edges with less brightness change than about 0.03 are smoothed over. */
    private const val GUIDE_EPS = 1e-3f

    // Reference-anchored weights. Plain Mertens fusion prefers every pixel near mid-grey, so in a
    // room with nothing clipped it pulled white walls down to grey and lifted the blacks: the phone
    // run's HDR merge photo had its brightest 1% at 155 of 255, flat and hazy next to Daily. Samsung
    // and Apple keep the normal exposure as the photo and borrow from the other frames only where it
    // fails, which is what these do.
    /** Reference brightness where it starts handing over to the darker frame, and where that is done. */
    private const val REF_FADE_HIGH = 0.9f
    private const val NEED_HIGH_START = 0.82f
    private const val NEED_HIGH_END = 0.97f
    /** Reference brightness below which the brighter frame is asked for (near black). */
    private const val NEED_LOW_START = 0.04f
    private const val NEED_LOW_END = 0.16f
    private const val REF_FADE_LOW = 0.1f
    private const val REF_SHADOW_FLOOR = 0.35f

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
        // Normalise, smooth along the reference's edges (seam-free, no halo), weigh per pixel.
        normalise(weights)
        val radius = max(2, min(sw, sh) / 40)
        val guide = weights.map { edgeAwareCoefficients(refSmall, it, radius, width, height) }

        val out = IntArray(width * height)
        val wk = FloatArray(exposures.size)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val refL = ArgbFrame.lumaOf(reference.pixels[y * width + x]) / ArgbFrame.LUMA_SCALE
                var sum = 0f
                for (k in exposures.indices) {
                    val (dx, dy) = shifts[k]
                    // A shifted frame has nothing to give past its own edge: it is left out there,
                    // rather than its last row or column being repeated into the border (R-009).
                    val inside = x + dx in 0 until width && y + dy in 0 until height
                    val wgt = if (inside) guide[k].at(x, y, refL).coerceAtLeast(0f) else 0f
                    wk[k] = wgt
                    sum += wgt
                }
                if (sum < MIN_WEIGHT) {
                    out[y * width + x] = reference.pixels[y * width + x] or OPAQUE
                    continue
                }
                var r = 0f
                var g = 0f
                var b = 0f
                for (k in exposures.indices) {
                    val wgt = wk[k] / sum
                    if (wgt < MIN_WEIGHT) continue
                    val (dx, dy) = shifts[k]
                    val p = exposures[k].frame.pixels[(y + dy) * width + x + dx]
                    r += wgt * ((p shr 16) and 0xFF)
                    g += wgt * ((p shr 8) and 0xFF)
                    b += wgt * (p and 0xFF)
                }
                out[y * width + x] = OPAQUE or (clamp8(r) shl 16) or (clamp8(g) shl 8) or clamp8(b)
            }
        }
        return ArgbFrame(width, height, out)
    }

    /**
     * Guided-filter coefficients of [input] (a weight map) led by [guide] (the reference's
     * brightness), both at weight resolution: per window, input ≈ a × guide + b. Evaluated at full
     * size with the reference's own pixel brightness, the weight changes where the photo does.
     */
    private fun edgeAwareCoefficients(guide: Plane, input: Plane, radius: Int, width: Int, height: Int): GuidedCoefficients {
        val n = guide.size
        val meanI = Raster.boxBlur(guide, radius)
        val meanP = Raster.boxBlur(input, radius)
        val meanIp = Raster.boxBlur(Plane(guide.width, guide.height, FloatArray(n) { guide.values[it] * input.values[it] }), radius)
        val meanII = Raster.boxBlur(Plane(guide.width, guide.height, FloatArray(n) { guide.values[it] * guide.values[it] }), radius)
        val a = FloatArray(n)
        val b = FloatArray(n)
        for (i in 0 until n) {
            val mi = meanI.values[i]
            val variance = max(0f, meanII.values[i] - mi * mi)
            val cov = meanIp.values[i] - mi * meanP.values[i]
            a[i] = cov / (variance + GUIDE_EPS)
            b[i] = meanP.values[i] - a[i] * mi
        }
        return GuidedCoefficients(
            Raster.boxBlur(Plane(guide.width, guide.height, a), radius),
            Raster.boxBlur(Plane(guide.width, guide.height, b), radius),
            width,
            height,
        )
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
                val ref = refLuma.values[i]
                val wellExposed = when {
                    // The reference is the photo: it keeps full weight across its usable range and
                    // gives way only where it runs into clipping or deep black.
                    isReference -> (1f - smooth(REF_FADE_HIGH, 1f, l)) * (REF_SHADOW_FLOOR + (1f - REF_SHADOW_FLOOR) * smooth(0f, REF_FADE_LOW, l))
                    // The darker frame is asked for only where the reference is close to clipping,
                    // the brighter one only where the reference is near black.
                    evFromReference < 0f -> gaussian(l) * smooth(NEED_HIGH_START, NEED_HIGH_END, ref)
                    else -> gaussian(l) * (1f - smooth(NEED_LOW_START, NEED_LOW_END, ref))
                }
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
        if (l !in 0.03f..0.97f) return false
        fun stopsFrom(level: Float) = ln(l.pow(GAMMA) / (level.pow(GAMMA) * gain)) / ln(2f)
        return when {
            // Clipped in the reference: the scene was at least that bright, so the frame can't be
            // much darker than that floor predicts. A person walking past a bright window is caught
            // here, where the dark frame supplies the picture (R-009).
            ref > CLIP_HIGH -> stopsFrom(CLIP_HIGH) < -GHOST_STOPS
            // Lost in black in the reference: the scene was at most that dark, so the frame can't be much brighter.
            ref < CLIP_LOW -> stopsFrom(CLIP_LOW) > GHOST_STOPS
            predicted !in CLIP_LOW..CLIP_HIGH -> false
            else -> abs(stopsFrom(ref.coerceAtLeast(1e-4f))) > GHOST_STOPS
        }
    }

    private fun gaussian(l: Float): Float = exp(-((l - 0.5f) * (l - 0.5f)) / (2f * WELL_EXPOSED_SIGMA * WELL_EXPOSED_SIGMA))

    private fun smooth(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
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
