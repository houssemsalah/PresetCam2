package com.presetcam.domain.edit

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Where an image being adjusted sits in the photo. Radii are fractions of the photo's long
 * side, so an edit looks the same on the small preview, on a zoomed-in crop and in the saved
 * full-size photo.
 */
class AdjustGeometry(val outWidth: Int, val outHeight: Int, val frame: Frame) {
    val photoWidth: Float = if (frame.photoWidth > 0f) frame.photoWidth else outWidth / frame.scale
    val photoHeight: Float = if (frame.photoHeight > 0f) frame.photoHeight else outHeight / frame.scale
    val photoLong: Float = max(photoWidth, photoHeight)

    /** [fraction] of the photo's long side, in output pixels. */
    fun px(fraction: Float): Float = fraction * photoLong * frame.scale

    fun originalX(outX: Float): Float = frame.left + outX / frame.scale
    fun originalY(outY: Float): Float = frame.top + outY / frame.scale
}

/**
 * Averages an image into a coarse grid of linear-light colour, band by band, so the whole
 * photo can be analysed without holding it in memory as floats.
 */
class GridAverager(val width: Int, val height: Int, val factor: Int) {
    val gridWidth: Int = max(1, ceil(width / factor.toFloat()).toInt())
    val gridHeight: Int = max(1, ceil(height / factor.toFloat()).toInt())
    private val sums = Array(3) { DoubleArray(gridWidth * gridHeight) }
    private val counts = IntArray(gridWidth * gridHeight)

    /** Adds rows [fromRow] until [toRow] of [band], whose row 0 is image row [rowOffset]. */
    fun add(band: RgbImage, rowOffset: Int, fromRow: Int = 0, toRow: Int = band.height) {
        for (y in fromRow until toRow) {
            val gy = ((rowOffset + y) / factor).coerceIn(0, gridHeight - 1)
            for (x in 0 until band.width) {
                val gi = gy * gridWidth + (x / factor).coerceIn(0, gridWidth - 1)
                val i = y * band.width + x
                sums[0][gi] += ColorMath.toLinear(band.r.values[i]).toDouble()
                sums[1][gi] += ColorMath.toLinear(band.g.values[i]).toDouble()
                sums[2][gi] += ColorMath.toLinear(band.b.values[i]).toDouble()
                counts[gi]++
            }
        }
    }

    /** The grid as linear RGB. */
    fun build(): RgbImage {
        val n = gridWidth * gridHeight
        fun plane(c: Int) = Plane(gridWidth, gridHeight, FloatArray(n) { if (counts[it] == 0) 0f else (sums[c][it] / counts[it]).toFloat() })
        return RgbImage(plane(0), plane(1), plane(2))
    }
}

/** Everything a step needs that does not depend on the band being drawn. */
class AdjustPlan internal constructor(
    val tool: EditTool,
    val amount: Float,
    val geometry: AdjustGeometry,
    /** Rows of context each band needs above and below. */
    val pad: Int,
    internal val radius: Int = 0,
    internal val guide: Guide? = null,
    internal val haze: Haze? = null,
    internal val matrix: FloatArray? = null,
    /** The photo's noise, for Sharpen and Noise reduction; null measures each band on its own. */
    internal val noise: NoiseProfile? = null,
    /** Noise reduction only: the light Colour noise pass drawn with it (see [Adjust.colourCompanion]). */
    internal val colour: AdjustPlan? = null,
)

/** Coefficients of an edge-aware base layer of log2 luminance, on a coarse grid. */
internal class Guide(val a: Plane, val b: Plane, val factor: Int) {
    fun base(x: Int, y: Int, logY: Float): Float {
        val gx = (x + 0.5f) / factor - 0.5f
        val gy = (y + 0.5f) / factor - 0.5f
        return a.sample(gx, gy) * logY + b.sample(gx, gy)
    }
}

/** Dehaze: the haze's colour and how much of the scene comes through, on a coarse grid. */
/**
 * [veil] is the photo's haze floor: the 2nd percentile of the dark channel, perceptual (0..1).
 * A clear photo has true blacks somewhere, so it reads near 0; haze lifts even the darkest
 * parts, and this is how far.
 */
internal class Haze(val transmission: Plane, val factor: Int, val air: FloatArray, val veil: Float = 0f) {
    fun at(x: Int, y: Int): Float = transmission.sample((x + 0.5f) / factor - 0.5f, (y + 0.5f) / factor - 0.5f)
}

/**
 * The editor's light, colour and detail tools, built the way desktop raw editors build them:
 *
 * - Exposure, brightness, contrast, whites and blacks change luminance in linear light and
 *   scale the three channels together, so hue never shifts; anything pushed past white rolls
 *   off through a soft shoulder instead of clipping.
 * - Highlights, shadows and clarity are local: they work on an edge-aware base layer (a fast
 *   guided filter on log luminance), so a bright sky darkens without the clouds going flat and
 *   a dark face opens up without halos around it.
 * - Temperature and tint are a Bradford white-balance adaptation along the Planckian locus.
 * - Saturation and vibrance scale OKLab chroma, with gamut mapping; vibrance protects skin.
 * - Dehaze is the dark-channel prior with a guided-filter refined transmission map.
 * - Sharpening, texture and noise reduction work band by band with only the context rows
 *   they need, so a 50 MP photo never has to fit in memory as floats.
 *
 * Use: [analysisFactor] says whether a step needs a coarse grid of the whole image first
 * ([GridAverager]); [plan] prepares the step; [apply] draws one band.
 */
object Adjust {
    /** Grid cells across the base layer's radius. */
    private const val GUIDE_CELLS = 8f
    private const val MAX_GRID = 1024

    /** Downscale factor of the analysis grid [tool] needs, or null when it needs none. */
    fun analysisFactor(tool: EditTool, geometry: AdjustGeometry): Int? {
        val long = max(geometry.outWidth, geometry.outHeight)
        val minFactor = max(1, ceil(long / MAX_GRID.toFloat()).toInt())
        return when (tool) {
            EditTool.HIGHLIGHTS, EditTool.SHADOWS -> max(minFactor, (geometry.px(TONE_RADIUS) / GUIDE_CELLS).toInt())
            EditTool.CLARITY -> max(minFactor, (geometry.px(CLARITY_RADIUS) / GUIDE_CELLS).toInt())
            EditTool.DEHAZE -> max(1, ceil(long / DEHAZE_GRID.toFloat()).toInt())
            else -> null
        }
    }

    /**
     * Prepares [tool] at [amount] (-1..1, or 0..1 for one-sided tools). [analysis] is the
     * linear grid from a [GridAverager] at [analysisFactor]; it is required exactly when
     * [analysisFactor] is not null.
     */
    fun plan(tool: EditTool, amount: Float, geometry: AdjustGeometry, analysis: RgbImage? = null, noise: NoiseProfile? = null): AdjustPlan {
        require(tool.kind == ToolKind.ADJUST) { "${tool.label} is not an Adjust tool" }
        val factor = analysisFactor(tool, geometry)
        require((factor == null) == (analysis == null)) { "${tool.label} analysis mismatch" }
        return when (tool) {
            EditTool.HIGHLIGHTS, EditTool.SHADOWS -> {
                val f = requireNotNull(factor)
                AdjustPlan(tool, amount, geometry, 0, guide = guide(requireNotNull(analysis), f, geometry.px(TONE_RADIUS), TONE_EPS))
            }
            EditTool.CLARITY -> {
                val f = requireNotNull(factor)
                AdjustPlan(tool, amount, geometry, 0, guide = guide(requireNotNull(analysis), f, geometry.px(CLARITY_RADIUS), CLARITY_EPS))
            }
            EditTool.DEHAZE -> AdjustPlan(tool, amount, geometry, 0, haze = haze(requireNotNull(analysis), requireNotNull(factor), geometry))
            EditTool.WARMTH, EditTool.TINT -> AdjustPlan(tool, amount, geometry, 0, matrix = whiteBalance(tool, amount))
            EditTool.NOISE_REDUCTION -> {
                val r = requireNotNull(bandRadius(tool, geometry))
                AdjustPlan(tool, amount, geometry, padFor(tool, geometry), radius = r, noise = noise, colour = colourCompanion(amount, geometry, noise))
            }
            EditTool.TEXTURE, EditTool.SHARPEN, EditTool.COLOR_NOISE, EditTool.DEFRINGE, EditTool.HALATION, EditTool.MOIRE -> {
                val r = requireNotNull(bandRadius(tool, geometry))
                AdjustPlan(tool, amount, geometry, padFor(tool, geometry), radius = r, noise = noise.takeIf { needsNoise(tool) })
            }
            else -> AdjustPlan(tool, amount, geometry, 0)
        }
    }

    /**
     * Noise reduction's luma part alone at [amount], for the capture finishing pass
     * ([com.presetcam.domain.quality.CaptureDenoise], IQ8). Its colour companion is left out because
     * that pass's own colour step follows it, measured on the cleaned photo, and a capture whose
     * colour noise is below that step's threshold has no speckle for the companion to take.
     */
    fun lumaNoisePlan(amount: Float, geometry: AdjustGeometry, noise: NoiseProfile): AdjustPlan = AdjustPlan(
        EditTool.NOISE_REDUCTION, amount, geometry, Wavelet.CONTEXT + BASE_GUARD_CONTEXT + LUMA_NR_LOCAL_RADIUS + 1,
        radius = requireNotNull(bandRadius(EditTool.NOISE_REDUCTION, geometry)), noise = noise,
    )

    /**
     * Whether [tool] adapts to the photo's noise: the caller then measures a [NoiseProfile] over the
     * whole photo (a [NoiseSampler] fed band by band) and passes it to [plan], so every band uses the
     * same threshold. Without one each band measures its own.
     */
    fun needsNoise(tool: EditTool): Boolean = tool == EditTool.SHARPEN || tool == EditTool.NOISE_REDUCTION || tool == EditTool.COLOR_NOISE

    /** Filter radius in output pixels of a tool that works band by band, or null. */
    private fun bandRadius(tool: EditTool, geometry: AdjustGeometry): Int? = when (tool) {
        EditTool.TEXTURE -> geometry.px(TEXTURE_RADIUS).roundToInt().coerceIn(1, 24)
        EditTool.SHARPEN -> geometry.px(SHARPEN_RADIUS).roundToInt().coerceIn(1, 6)
        EditTool.NOISE_REDUCTION -> geometry.px(LUMA_NR_RADIUS).roundToInt().coerceIn(1, 8)
        EditTool.COLOR_NOISE -> geometry.px(CHROMA_NR_RADIUS).roundToInt().coerceIn(1, 24)
        EditTool.DEFRINGE -> geometry.px(DEFRINGE_RADIUS).roundToInt().coerceIn(1, 8)
        EditTool.HALATION -> geometry.px(HALATION_RADIUS).roundToInt().coerceIn(2, 64)
        EditTool.MOIRE -> geometry.px(MOIRE_RADIUS).roundToInt().coerceIn(2, 24)
        else -> null
    }

    /**
     * Noise reduction cleans luma only, so on a noisy photo the colour speckle it leaves stands out
     * on the now-smooth surface (image reviewer IQ18). Like Lightroom, which applies colour noise
     * reduction by default under any luminance setting, it draws a light Colour noise pass with
     * itself: [COLOUR_COMPANION] of the Colour noise tool at Noise reduction's default, rising
     * to the full tool at 100. Colour noise follows the measured colour noise and leaves colour texture alone, so
     * a clean photo is barely touched. A Colour noise step the user adds later measures the photo
     * after this pass, so it adds only what is left.
     */
    private fun colourCompanion(amount: Float, geometry: AdjustGeometry, noise: NoiseProfile?): AdjustPlan? {
        // Half strength from the default up, rising to full at the top of the slider, where the
        // luma is cleanest and leftover colour would stand out most.
        val a = if (amount <= COLOUR_COMPANION_FROM) COLOUR_COMPANION * min(1f, amount / LUMA_NR_FULL_AT)
        else COLOUR_COMPANION + (1f - COLOUR_COMPANION) * (amount - COLOUR_COMPANION_FROM) / (1f - COLOUR_COMPANION_FROM)
        if (a <= 0f) return null
        val r = requireNotNull(bandRadius(EditTool.COLOR_NOISE, geometry))
        return AdjustPlan(EditTool.COLOR_NOISE, a, geometry, padFor(EditTool.COLOR_NOISE, geometry), radius = r, noise = noise)
    }

    /** Rows of context [tool] needs above and below each band. */
    fun padFor(tool: EditTool, geometry: AdjustGeometry): Int {
        val r = bandRadius(tool, geometry) ?: return 0
        return when (tool) {
            // Sharpen and noise reduction work at fixed pixel scales: three wavelet levels and their
            // energy, plus the 3x3 range Sharpen limits its overshoot to.
            EditTool.SHARPEN -> Wavelet.CONTEXT + 2 + SHARPEN_MASK_CONTEXT
            // Plus what its Colour noise companion reads.
            EditTool.NOISE_REDUCTION -> max(Wavelet.CONTEXT + BASE_GUARD_CONTEXT + LUMA_NR_LOCAL_RADIUS + 1, padFor(EditTool.COLOR_NOISE, geometry))
            else -> 2 * r + 1
        }
    }

    /**
     * Draws [plan] on [image], a band whose pixel (0, 0) is output pixel ([originX], [originY])
     * of the plan's geometry. Only rows [coreTop] until [coreBottom] are written; the rest is
     * context. [mask] (same size) limits the edit to painted pixels; null means everywhere.
     */
    fun apply(
        image: RgbImage,
        plan: AdjustPlan,
        mask: Plane? = null,
        coreTop: Int = 0,
        coreBottom: Int = image.height,
        originX: Int = 0,
        originY: Int = 0,
    ) {
        if (plan.amount == 0f) return
        // The companion goes first: it moves only colour (luma is kept exactly), and Noise
        // reduction moves only luma, so each reads the band's context as if drawn alone.
        plan.colour?.let { apply(image, it, mask, coreTop, coreBottom, originX, originY) }
        val w = image.width
        val pre = Precomputed.of(image, plan)
        val rgb = FloatArray(3)
        val scratch = FloatArray(3)
        for (y in coreTop until coreBottom) {
            for (x in 0 until w) {
                val i = y * w + x
                val m = mask?.values?.get(i) ?: 1f
                if (m <= 0f) continue
                val r0 = image.r.values[i]
                val g0 = image.g.values[i]
                val b0 = image.b.values[i]
                rgb[0] = r0
                rgb[1] = g0
                rgb[2] = b0
                pixel(plan, pre, rgb, scratch, i, originX + x, originY + y)
                image.r.values[i] = (r0 + m * (rgb[0] - r0)).coerceIn(0f, 1f)
                image.g.values[i] = (g0 + m * (rgb[1] - g0)).coerceIn(0f, 1f)
                image.b.values[i] = (b0 + m * (rgb[2] - b0)).coerceIn(0f, 1f)
            }
        }
    }

    /** One pixel, sRGB-encoded in and out of [rgb]. */
    private fun pixel(plan: AdjustPlan, pre: Precomputed, rgb: FloatArray, scratch: FloatArray, i: Int, x: Int, y: Int) {
        val a = plan.amount
        when (plan.tool) {
            EditTool.SHARPEN, EditTool.NOISE_REDUCTION, EditTool.GRAIN -> encodedLuma(plan, pre, rgb, i, x, y)
            EditTool.COLOR_NOISE -> {
                val luma = ColorMath.luminance(rgb[0], rgb[1], rgb[2])
                val cb = requireNotNull(pre.cb).values[i]
                val cr = requireNotNull(pre.cr).values[i]
                val oldCb = rgb[2] - luma
                val oldCr = rgb[0] - luma
                rgb[0] = luma + oldCr + a * (cr - oldCr)
                rgb[2] = luma + oldCb + a * (cb - oldCb)
                rgb[1] = (luma - ColorMath.LR * rgb[0] - ColorMath.LB * rgb[2]) / ColorMath.LG
            }
            EditTool.DEHAZE -> dehaze(requireNotNull(plan.haze), a, rgb, x, y)
            EditTool.DEFRINGE -> defringe(pre, rgb, i, a)
            EditTool.MOIRE -> {
                // Colour is pulled toward its wide average only where luma has fine texture.
                val energy = requireNotNull(pre.glow).values[i]
                val k = a * ((energy - MOIRE_ENERGY_LO) / (MOIRE_ENERGY_HI - MOIRE_ENERGY_LO)).coerceIn(0f, 1f)
                if (k > 0f) {
                    val luma = ColorMath.luminance(rgb[0], rgb[1], rgb[2])
                    val cb = requireNotNull(pre.cb).values[i]
                    val cr = requireNotNull(pre.cr).values[i]
                    val oldCb = rgb[2] - luma
                    val oldCr = rgb[0] - luma
                    rgb[0] = luma + oldCr + k * (cr - oldCr)
                    rgb[2] = luma + oldCb + k * (cb - oldCb)
                    rgb[1] = (luma - ColorMath.LR * rgb[0] - ColorMath.LB * rgb[2]) / ColorMath.LG
                }
            }
            else -> {
                for (c in 0..2) rgb[c] = ColorMath.toLinear(rgb[c])
                linear(plan, pre, rgb, scratch, i, x, y)
                for (c in 0..2) rgb[c] = ColorMath.toSrgb(rgb[c])
            }
        }
    }

    private fun linear(plan: AdjustPlan, pre: Precomputed, rgb: FloatArray, scratch: FloatArray, i: Int, x: Int, y: Int) {
        val a = plan.amount
        val lum = ColorMath.luminance(rgb[0], rgb[1], rgb[2])
        when (plan.tool) {
            EditTool.EXPOSURE -> ColorMath.gainWithShoulder(rgb, 2f.pow(a * EXPOSURE_STOPS))
            EditTool.BRIGHTNESS -> toLuma(rgb, lum, perceptualCurve(lum) { brightness(it, a) })
            EditTool.CONTRAST -> toLuma(rgb, lum, perceptualCurve(lum) { contrast(it, a) })
            EditTool.WHITES -> toLuma(rgb, lum, perceptualCurve(lum) { whites(it, a) })
            EditTool.BLACKS -> toLuma(rgb, lum, perceptualCurve(lum) { blacks(it, a) })
            EditTool.HIGHLIGHTS, EditTool.SHADOWS -> {
                val logY = log2(max(lum, MIN_LUM))
                val base = requireNotNull(plan.guide).base(x, y, logY)
                val stops = if (plan.tool == EditTool.HIGHLIGHTS) highlightStops(base, a) else shadowStops(base, a)
                ColorMath.gainWithShoulder(rgb, 2f.pow(stops))
            }
            EditTool.CLARITY -> {
                val logY = log2(max(lum, MIN_LUM))
                val base = requireNotNull(plan.guide).base(x, y, logY)
                ColorMath.gainWithShoulder(rgb, 2f.pow(clarityStops(logY - base, base, a)))
            }
            EditTool.TEXTURE -> ColorMath.gainWithShoulder(rgb, 2f.pow(textureStops(requireNotNull(pre.detail).values[i], a)))
            EditTool.SATURATION -> ColorMath.scaleChroma(rgb, 1f + a, scratch)
            EditTool.VIBRANCE -> ColorMath.scaleChroma(rgb, vibranceFactor(rgb, a, scratch), scratch)
            EditTool.WARMTH, EditTool.TINT -> {
                ColorMath.applyMatrix(requireNotNull(plan.matrix), rgb)
                ColorMath.liftNegative(rgb)
                ColorMath.shoulder(rgb)
            }
            EditTool.VIGNETTE -> ColorMath.gainWithShoulder(rgb, 2f.pow(vignetteStops(plan.geometry, x, y, a)))
            EditTool.HALATION -> {
                // Light scattered back through the film base: red most, then green, little blue.
                // The glow moves each channel toward a ceiling just under white rather than adding
                // on top, so it tints the light around a highlight without blowing it out (the
                // phone run's Halation clipped 10% more of the chart at half strength, TOOL-39).
                val glow = requireNotNull(pre.glow).values[i] * a * HALATION_STRENGTH
                val gains = floatArrayOf(glow, glow * HALATION_GREEN, glow * HALATION_BLUE)
                for (c in 0..2) rgb[c] += max(0f, HALATION_CEILING - rgb[c]) * (1f - exp(-gains[c] / HALATION_CEILING))
                ColorMath.shoulder(rgb)
            }
            else -> error("${plan.tool} is not a linear-light tool")
        }
    }

    /**
     * Defringe (spec B-45): along high-contrast edges, pixels whose colour leans purple (red and
     * blue above luma) or green lose that colour. Flat purple or green areas are left alone, since
     * fringes only appear next to a strong edge.
     */
    private fun defringe(pre: Precomputed, rgb: FloatArray, i: Int, a: Float) {
        val contrast = requireNotNull(pre.localMax).values[i] - requireNotNull(pre.localMin).values[i]
        val edge = ((contrast - DEFRINGE_EDGE_LO) / (DEFRINGE_EDGE_HI - DEFRINGE_EDGE_LO)).coerceIn(0f, 1f)
        if (edge <= 0f) return
        val y = ColorMath.luminance(rgb[0], rgb[1], rgb[2])
        val cb = rgb[2] - y
        val cr = rgb[0] - y
        val purple = min(cb, cr)
        val green = min(-cb, -cr) * DEFRINGE_GREEN_WEIGHT
        val fringe = (max(purple, green) / DEFRINGE_CHROMA).coerceIn(0f, 1f)
        val k = (a * edge * fringe).coerceIn(0f, 1f)
        if (k <= 0f) return
        for (c in 0..2) rgb[c] = y + (rgb[c] - y) * (1f - k)
    }

    /**
     * Keeps a sharpening step [d] (added to every channel) inside the room the pixel has left:
     * unchanged up to half that room, then rolling off toward it, so an edge next to white or black
     * gains contrast without clipping. The phone run's Sharpen clipped 9% more of the chart's
     * highlights at half strength (TOOL-29).
     */
    private fun headroom(d: Float, rgb: FloatArray): Float {
        val room = if (d > 0f) SHARPEN_CEILING - max(rgb[0], max(rgb[1], rgb[2])) else min(rgb[0], min(rgb[1], rgb[2])) - SHARPEN_FLOOR
        if (room <= 0f) return 0f
        val half = room / 2f
        val m = abs(d)
        val kept = if (m <= half) m else half + half * tanh((m - half) / half)
        return if (d > 0f) kept else -kept
    }

    private fun encodedLuma(plan: AdjustPlan, pre: Precomputed, rgb: FloatArray, i: Int, x: Int, y: Int) {
        val a = plan.amount
        val v = ColorMath.luminance(rgb[0], rgb[1], rgb[2])
        val d = when (plan.tool) {
            EditTool.SHARPEN -> {
                // Detail already gated by the noise at each scale (see sharpenDetail).
                // Past the knee the extra gain goes to lines and edges, not to isotropic texture or
                // mottle (sharpenMask), the way Lightroom's Masking keeps grain out at high Amount.
                val plain = min(a, SHARPEN_KNEE)
                val mask = pre.mask?.values?.get(i) ?: 1f
                val gain = plain + (a - plain) * (SHARPEN_TEXTURE_SHARE + (1f - SHARPEN_TEXTURE_SHARE) * mask)
                val target = v + gain * SHARPEN_GAIN * requireNotNull(pre.detail).values[i]
                // Overshoot past the local range is what reads as a halo: allow a little, no more.
                val lo = requireNotNull(pre.localMin).values[i]
                val hi = requireNotNull(pre.localMax).values[i]
                // The halo allowance grows with the slider (a³), so low settings stay inside the
                // edge's own range and only the top of the slider is allowed a visible bite.
                // It follows the gain this pixel actually gets, so flat ground keeps the tight bound.
                val slack = (HALO_SLACK * (hi - lo) + 0.01f) * gain * gain * gain
                headroom(target.coerceIn(lo - slack, hi + slack) - v, rgb)
            }
            EditTool.NOISE_REDUCTION -> (requireNotNull(pre.smooth).values[i] - v) * min(1f, a / LUMA_NR_FULL_AT)
            EditTool.GRAIN -> {
                val g = plan.geometry
                val cell = g.photoLong / GRAIN_CELLS
                val ox = g.originalX(x + 0.5f) / cell
                val oy = g.originalY(y + 0.5f) / cell
                val n = 0.7f * valueNoise(ox, oy) + 0.3f * valueNoise(ox * 2.1f + 17.3f, oy * 2.1f + 5.7f)
                val weight = 0.3f + 0.7f * (4f * v * (1f - v)).coerceIn(0f, 1f)
                a * GRAIN_STRENGTH * weight * n
            }
            else -> 0f
        }
        for (c in 0..2) rgb[c] += d
    }

    // --- Tone curves (perceptual 0..1 in and out) ------------------------------------------

    /** Linear luminance to perceptual (gamma 2.2), through [curve], and back. */
    private inline fun perceptualCurve(lum: Float, curve: (Float) -> Float): Float {
        val v = max(lum, 0f).pow(INV_GAMMA)
        return max(0f, curve(v)).pow(GAMMA)
    }

    /** Midtones lighter or darker; black and white stay put. */
    fun brightness(v: Float, a: Float): Float = v.coerceIn(0f, 1f).pow(exp(-a * BRIGHTNESS))

    /**
     * More contrast: a logistic S-curve around 18 % grey with fixed black and white. Less: a
     * pull toward 18 % grey, for a flatter, softer look.
     */
    fun contrast(v: Float, a: Float): Float {
        val c = v.coerceIn(0f, 1f)
        val p = ColorMath.MID_GREY_PERCEPTUAL
        if (a < 0f) return p + (c - p) * (1f + a * CONTRAST_DOWN)
        fun l(t: Float) = 1f / (1f + exp(-t))
        // Each side of the pivot is normalised on its own, so black, grey and white all stay put.
        val s = if (c < p) {
            val lo = l(-CONTRAST_K * p)
            p * (l(CONTRAST_K * (c - p)) - lo) / (0.5f - lo)
        } else {
            val hi = l(CONTRAST_K * (1f - p))
            p + (1f - p) * (l(CONTRAST_K * (c - p)) - 0.5f) / (hi - 0.5f)
        }
        return c + a * (s - c)
    }

    /** The bright end: up pushes toward white (rolled off later), down pulls white down. */
    fun whites(v: Float, a: Float): Float {
        val c = v.coerceIn(0f, 1f)
        val wgt = ColorMath.smoothstep(0.45f, 1f, c)
        return if (a >= 0f) c * (1f + a * WHITES_UP * wgt) else c + a * WHITES_DOWN * wgt * c
    }

    /** The dark end: down deepens it toward black, up lifts the black point for a matte look. */
    fun blacks(v: Float, a: Float): Float {
        val c = v.coerceIn(0f, 1f)
        val wgt = 1f - ColorMath.smoothstep(0f, 0.5f, c)
        return if (a < 0f) c * (1f + a * BLACKS_DOWN * wgt) else c + a * BLACKS_UP * wgt * (1f - c)
    }

    /** Stops of change for highlights at a base (log2) luminance. */
    fun highlightStops(base: Float, a: Float): Float {
        val p = 2f.pow(base * INV_GAMMA).coerceIn(0f, 1f)
        val w = ColorMath.smoothstep(0.38f, 0.92f, p)
        return a * (if (a < 0f) HIGHLIGHTS_DOWN else HIGHLIGHTS_UP) * w
    }

    /** Stops of change for shadows at a base (log2) luminance. */
    fun shadowStops(base: Float, a: Float): Float {
        val p = 2f.pow(base * INV_GAMMA).coerceIn(0f, 1f)
        val w = 1f - ColorMath.smoothstep(0.06f, 0.55f, p)
        return a * (if (a > 0f) SHADOWS_UP else SHADOWS_DOWN) * w
    }

    /** Local contrast in stops for [detail] (log2 above the base), mostly in the midtones. */
    fun clarityStops(detail: Float, base: Float, a: Float): Float {
        val p = 2f.pow(base * INV_GAMMA).coerceIn(0f, 1f)
        val mid = ColorMath.smoothstep(0.03f, 0.25f, p) * (1f - ColorMath.smoothstep(0.75f, 0.98f, p))
        val boost = a * CLARITY_GAIN * detail * mid
        return CLARITY_LIMIT * tanh(boost / CLARITY_LIMIT)
    }

    /** Fine-detail contrast in stops; noise-level wiggles are left alone, strong edges too when softening. */
    fun textureStops(detail: Float, a: Float): Float {
        val gated = if (abs(detail) < TEXTURE_FLOOR) detail * abs(detail) / TEXTURE_FLOOR else detail
        val k = if (a > 0f) TEXTURE_GAIN else TEXTURE_SOFTEN * exp(-(detail / 0.35f) * (detail / 0.35f))
        val boost = a * k * gated
        return TEXTURE_LIMIT * tanh(boost / TEXTURE_LIMIT)
    }

    /** Vibrance: muted colours gain most, strong colours little, skin tones less still. */
    private fun vibranceFactor(rgb: FloatArray, a: Float, scratch: FloatArray): Float {
        if (a < 0f) return 1f + a * VIBRANCE_DOWN
        ColorMath.linearToOklab(rgb[0], rgb[1], rgb[2], scratch)
        val chroma = sqrt(scratch[1] * scratch[1] + scratch[2] * scratch[2])
        val muted = 1f - ColorMath.smoothstep(0.02f, 0.24f, chroma)
        val hue = Math.toDegrees(atan2(scratch[2], scratch[1]).toDouble()).toFloat()
        val skin = 1f - SKIN_PROTECT * (1f - ColorMath.smoothstep(14f, 34f, ColorMath.hueDistance(hue, SKIN_HUE)))
        return 1f + a * VIBRANCE_UP * muted * skin
    }

    private fun vignetteStops(g: AdjustGeometry, x: Int, y: Int, a: Float): Float {
        val dx = (g.originalX(x + 0.5f) - g.photoWidth / 2f) / (g.photoWidth / 2f)
        val dy = (g.originalY(y + 0.5f) - g.photoHeight / 2f) / (g.photoHeight / 2f)
        val d = sqrt((dx * dx + dy * dy) / 2f)
        val f = ColorMath.smoothstep(0.32f, 1.05f, d).pow(1.4f)
        return a * (if (a < 0f) VIGNETTE_DARK else VIGNETTE_LIGHT) * f
    }

    private fun dehaze(h: Haze, a: Float, rgb: FloatArray, x: Int, y: Int) {
        val t = h.at(x, y).coerceIn(MIN_TRANSMISSION, 1f)
        if (a > 0f) {
            val tt = max(1f - a * (1f - t), MIN_TRANSMISSION)
            for (c in 0..2) rgb[c] = (rgb[c] - h.air[c]) / tt + h.air[c]
        } else {
            val veil = -a * HAZE_ADD * (0.35f + 0.65f * (1f - t))
            for (c in 0..2) rgb[c] += (h.air[c] - rgb[c]) * veil
        }
    }

    /** Sets linear luminance to [target] keeping chromaticity, with the shoulder past white. */
    private fun toLuma(rgb: FloatArray, lum: Float, target: Float) {
        if (lum < MIN_LUM) {
            for (c in 0..2) rgb[c] += target - lum
            return
        }
        ColorMath.gainWithShoulder(rgb, target / lum)
    }

    // --- Plans ----------------------------------------------------------------------------

    internal fun guide(analysis: RgbImage, factor: Int, radiusPx: Float, eps: Float): Guide {
        val r = max(2, (radiusPx / factor).roundToInt())
        val n = analysis.r.size
        val log = Plane(analysis.width, analysis.height, FloatArray(n) {
            log2(max(ColorMath.luminance(analysis.r.values[it], analysis.g.values[it], analysis.b.values[it]), MIN_LUM))
        })
        val (ga, gb) = guidedCoefficients(log, log, r, eps)
        return Guide(ga, gb, factor)
    }

    /** He, Sun and Tang's guided filter: q = A·guide + B, with A and B already box-smoothed. */
    private fun guidedCoefficients(guide: Plane, input: Plane, r: Int, eps: Float): Pair<Plane, Plane> {
        val n = guide.size
        val meanI = Raster.boxBlur(guide, r)
        val meanP = if (input === guide) meanI else Raster.boxBlur(input, r)
        val corrIp = Raster.boxBlur(Plane(guide.width, guide.height, FloatArray(n) { guide.values[it] * input.values[it] }), r)
        val corrII = if (input === guide) corrIp else Raster.boxBlur(Plane(guide.width, guide.height, FloatArray(n) { guide.values[it] * guide.values[it] }), r)
        val a = FloatArray(n)
        val b = FloatArray(n)
        for (i in 0 until n) {
            val mi = meanI.values[i]
            val variance = max(0f, corrII.values[i] - mi * mi)
            val cov = corrIp.values[i] - mi * meanP.values[i]
            a[i] = cov / (variance + eps)
            b[i] = meanP.values[i] - a[i] * mi
        }
        return Raster.boxBlur(Plane(guide.width, guide.height, a), r) to Raster.boxBlur(Plane(guide.width, guide.height, b), r)
    }

    /**
     * The detail Sharpen adds, by scale: [v] is split into the same three wavelet levels noise
     * reduction uses, and each level's coefficients pass in proportion to how far their local
     * energy stands above that level's measured noise (none at 1.2 noise deviations, all from 3).
     * Grain fails that test at every scale and is left alone, while an edge or a soft 5x outline
     * passes at the scale it lives at. The coarser levels weigh as much as the finest, so a photo
     * that is soft rather than noisy still gains visible bite; the finest is weighed down because
     * that is where grain and JPEG blocks sit.
     */
    /**
     * How much a pixel sits on an edge (1) rather than on flat ground, fine texture or mottle (0),
     * read from the gradient of the luma blurred over a few pixels: Lightroom's Masking. The
     * threshold is the larger of a fixed contrast and a multiple of the photo's own noise at that
     * scale, so a noisy photo needs a stronger edge before the top of the slider reaches it (IQ23).
     */
    internal fun sharpenMask(v: Plane, noise: NoiseProfile): Plane {
        val w = v.width
        val h = v.height
        val sm = Raster.softBlur(v, SHARPEN_MASK_RADIUS).values
        return Plane(w, h, FloatArray(v.size) { i ->
            val x = i % w
            val y = i / w
            val gx = (sm[y * w + min(w - 1, x + 1)] - sm[y * w + max(0, x - 1)]) * 0.5f
            val gy = (sm[min(h - 1, y + 1) * w + x] - sm[max(0, y - 1) * w + x]) * 0.5f
            val floor = max(SHARPEN_EDGE_LO, SHARPEN_EDGE_NOISE * noise.level(Wavelet.LEVELS - 1, sm[i]))
            smooth(floor, floor * SHARPEN_EDGE_SPAN, sqrt(gx * gx + gy * gy))
        })
    }

    internal fun sharpenDetail(v: Plane, noise: NoiseProfile): Plane {
        val d = Wavelet.decompose(v)
        val guide = d.smooth0.values
        val out = FloatArray(v.size)
        val lo = SHARPEN_GATE_LO * SHARPEN_GATE_LO
        val hi = SHARPEN_GATE_HI * SHARPEN_GATE_HI
        for (l in 0 until Wavelet.LEVELS) {
            val c = d.levels[l].values
            val e = Wavelet.energy(d.levels[l], l).values
            val w = SHARPEN_LEVEL_WEIGHTS[l]
            for (i in out.indices) {
                val s = noise.level(l, guide[i])
                out[i] += w * c[i] * smooth(lo, hi, e[i] / (s * s))
            }
        }
        return Plane(v.width, v.height, out)
    }

    /**
     * Noise reduction by scale: [v] is split into three wavelet levels and a base, and each
     * level's coefficients are scaled by a local Wiener gain max(0, E - s^2) / E, where E is the
     * level's local energy and s = k times the photo's measured noise at that level and
     * brightness. Where the energy is no more than noise (a wall, sky, skin) the level is
     * removed; where an edge or texture stands above it, it passes almost whole. Single-pixel
     * grain and the blotches the phone's own processing makes of it are both handled, which one
     * filter radius cannot do. k rises with [amount]; below full strength a share of the finest
     * grain is kept, so the result stays photographic rather than plastic.
     */
    internal fun waveletDenoise(v: Plane, noise: NoiseProfile, amount: Float): Plane {
        val a = amount.coerceIn(0f, 1f)
        val k = LUMA_NR_K_BASE + LUMA_NR_K_SCALE * a
        val keep = LUMA_NR_GRAIN * (1f - a)
        val d = Wavelet.decompose(v)
        val guide = d.smooth0.values
        val out = d.base.values.copyOf()
        val energies = Array(Wavelet.LEVELS) { Wavelet.energy(d.levels[it], it).values }
        val baseGuard = baseStructure(d.base, guide, noise)
        for (l in 0 until Wavelet.LEVELS) {
            val c = d.levels[l].values
            val e = energies[l]
            // The next coarser level is the evidence: an edge or a stroke carries energy at every
            // scale, noise carries it at each scale independently. Where the coarser level stands
            // well above its own noise, this level's coefficients belong to that structure and
            // are kept, so edges and text stay crisp however strong the noise is.
            val parent = if (l + 1 < Wavelet.LEVELS) energies[l + 1] else null
            for (i in out.indices) {
                val g0 = guide[i]
                val s = k * noise.level(l, g0)
                val energy = e[i]
                var g = if (energy > 0f) max(0f, energy - s * s) / energy else 0f
                // The coarsest level has no parent here, so it takes the base's next level as one:
                // broad edges, like a jaw line or a sleeve in shade, keep their mid-scale detail in
                // heavy noise. A smooth ramp has no energy there, so a sky gradient is still cleaned.
                if (l == Wavelet.LEVELS - 1) g += (1f - g) * baseGuard[i]
                if (parent != null) {
                    val sp = noise.level(l + 1, g0)
                    g += (1f - g) * smooth(NR_STRUCTURE_LO, NR_STRUCTURE_HI, parent[i] / (sp * sp))
                }
                out[i] += (keep + (1f - keep) * g) * c[i]
            }
        }
        // What the guard keeps beside an edge still carries noise: the inside of a letter or a
        // stripe. A local Wiener pass over 3x3 smooths where the remaining variation is within
        // the noise and leaves outlines, which vary far more, as they are.
        val local = Plane(v.width, v.height, out)
        val mean = Raster.boxBlur(local, LUMA_NR_LOCAL_RADIUS).values
        // Spread around each pixel's own local mean: E[x^2] - E[x]^2 in floats cancels to
        // rounding noise that depends on where a band starts, which would show as seams.
        val spread = Raster.boxBlur(Plane(v.width, v.height, FloatArray(out.size) { val d = out[it] - mean[it]; d * d }), LUMA_NR_LOCAL_RADIUS).values
        for (i in out.indices) {
            val variance = spread[i]
            val s = LUMA_NR_LOCAL * a * noise.at(guide[i])
            out[i] = mean[i] + variance / (variance + s * s + 1e-12f) * (out[i] - mean[i])
        }
        return Plane(v.width, v.height, out)
    }

    /**
     * Colour noise removal on the two colour-difference channels [cb] and [cr]: a guided filter
     * whose guide is luma and the lightly smoothed colour itself. Luma alone (the old guide) gives
     * the filter nothing to stop at between two colours of the same brightness, so it pulled one
     * colour into the other. With colour in the guide, a window whose colour varies by much more
     * than the photo's measured colour noise ([NoiseProfile.chroma]) is an edge and is kept, while
     * blotches no bigger than the noise are averaged away however large they are.
     */
    internal fun colourDenoise(v: Plane, cb: Plane, cr: Plane, radius: Int, noise: NoiseProfile): Pair<Plane, Plane> {
        // The filter's coefficients vary slowly, so they are found at half size and scaled back
        // up (He and Sun's fast guided filter); only the last step runs at full size.
        val f = if (min(v.width, v.height) >= CHROMA_FAST_MIN) CHROMA_FAST_FACTOR else 1
        val small = arrayOf(Raster.downsample(v, f), Raster.downsample(cb, f), Raster.downsample(cr, f))
        val w = small[0].width
        val h = small[0].height
        val n = w * h
        val r = max(1, radius / f)
        fun box(a: FloatArray) = Raster.boxBlur(Plane(w, h, a), r).values
        fun prod(a: FloatArray, b: FloatArray) = FloatArray(n) { a[it] * b[it] }
        // Guide: luma and the colour itself, averaged over 2x2 by the downscale (or 3x3 at full
        // size) so single noisy pixels don't read as edges.
        val guide = if (f > 1) Array(3) { small[it].values } else
            arrayOf(v.values, Raster.boxBlur(cb, CHROMA_GUIDE_RADIUS).values, Raster.boxBlur(cr, CHROMA_GUIDE_RADIUS).values)
        val mean = Array(3) { box(guide[it]) }
        // Covariance of the guide over each window, upper triangle: 00 01 02 11 12 22.
        val pairs = arrayOf(0 to 0, 0 to 1, 0 to 2, 1 to 1, 1 to 2, 2 to 2)
        val cov = Array(6) { k ->
            val (i, j) = pairs[k]
            val m = box(prod(guide[i], guide[j]))
            FloatArray(n) { m[it] - mean[i][it] * mean[j][it] }
        }
        val edge = FloatArray(n) { val s = CHROMA_EDGE_K * noise.chroma(mean[0][it]); s * s }
        // The last step uses the colour itself: where the filter keeps colour (edges, real
        // detail) it then keeps it to the pixel; where it removes noise the weight is near 0.
        val fullGuide = arrayOf(v.values, cb.values, cr.values)
        fun filter(pv: FloatArray): Plane {
            val mp = box(pv)
            val cross = Array(3) { k -> val m = box(prod(guide[k], pv)); FloatArray(n) { m[it] - mean[k][it] * mp[it] } }
            val a = Array(3) { FloatArray(n) }
            val b = FloatArray(n)
            for (i in 0 until n) {
                val s00 = cov[0][i] + CHROMA_NR_EPS
                val s01 = cov[1][i]
                val s02 = cov[2][i]
                val s11 = cov[3][i] + edge[i]
                val s12 = cov[4][i]
                val s22 = cov[5][i] + edge[i]
                // Inverse of the symmetric 3x3 by cofactors.
                val c00 = s11 * s22 - s12 * s12
                val c01 = s02 * s12 - s01 * s22
                val c02 = s01 * s12 - s02 * s11
                val c11 = s00 * s22 - s02 * s02
                val c12 = s01 * s02 - s00 * s12
                val c22 = s00 * s11 - s01 * s01
                val det = s00 * c00 + s01 * c01 + s02 * c02
                val x0 = cross[0][i]
                val x1 = cross[1][i]
                val x2 = cross[2][i]
                val a0 = (c00 * x0 + c01 * x1 + c02 * x2) / det
                val a1 = (c01 * x0 + c11 * x1 + c12 * x2) / det
                val a2 = (c02 * x0 + c12 * x1 + c22 * x2) / det
                a[0][i] = a0
                a[1][i] = a1
                a[2][i] = a2
                b[i] = mp[i] - a0 * mean[0][i] - a1 * mean[1][i] - a2 * mean[2][i]
            }
            val fw = v.width
            val fh = v.height
            val ma = Array(3) { box(a[it]) }
            val mb = box(b)
            if (f == 1) return Plane(fw, fh, FloatArray(fw * fh) { ma[0][it] * fullGuide[0][it] + ma[1][it] * fullGuide[1][it] + ma[2][it] * fullGuide[2][it] + mb[it] })
            // Bilinear upsampling of the four coefficient planes fused with the last step, so no
            // full-size coefficient plane is made: same arithmetic as [Raster.upsample].
            val taps = BilinearTaps(w, h, fw, fh)
            val out = FloatArray(fw * fh)
            for (y in 0 until fh) {
                val r0 = taps.row0[y]
                val r1 = taps.row1[y]
                val fy = taps.fy[y]
                val row = y * fw
                for (x in 0 until fw) {
                    val i = row + x
                    out[i] = taps.at(ma[0], r0, r1, fy, x) * fullGuide[0][i] + taps.at(ma[1], r0, r1, fy, x) * fullGuide[1][i] +
                        taps.at(ma[2], r0, r1, fy, x) * fullGuide[2][i] + taps.at(mb, r0, r1, fy, x)
                }
            }
            return Plane(fw, fh, out)
        }
        return filter(small[1].values) to filter(small[2].values)
    }

    /** [Raster.upsample]'s taps from a [w] x [h] plane to [fw] x [fh], for sampling in a fused loop. */
    private class BilinearTaps(private val w: Int, h: Int, fw: Int, fh: Int) {
        private val x0 = IntArray(fw)
        private val x1 = IntArray(fw)
        private val fx = FloatArray(fw)
        val row0 = IntArray(fh)
        val row1 = IntArray(fh)
        val fy = FloatArray(fh)

        init {
            val sx = w.toFloat() / fw
            val sy = h.toFloat() / fh
            for (x in 0 until fw) {
                val cx = ((x + 0.5f) * sx - 0.5f).coerceIn(0f, (w - 1).toFloat())
                val i = floor(cx).toInt()
                x0[x] = i
                x1[x] = min(i + 1, w - 1)
                fx[x] = cx - i
            }
            for (y in 0 until fh) {
                val cy = ((y + 0.5f) * sy - 0.5f).coerceIn(0f, (h - 1).toFloat())
                val i = floor(cy).toInt()
                row0[y] = i * w
                row1[y] = min(i + 1, h - 1) * w
                fy[y] = cy - i
            }
        }

        fun at(p: FloatArray, r0: Int, r1: Int, wy: Float, x: Int): Float {
            val wx = fx[x]
            val top = p[r0 + x0[x]] * (1f - wx) + p[r0 + x1[x]] * wx
            val bottom = p[r1 + x0[x]] * (1f - wx) + p[r1 + x1[x]] * wx
            return top * (1f - wy) + bottom * wy
        }
    }

    private fun smooth(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    internal fun guided(guide: Plane, input: Plane, r: Int, eps: Float): Plane {
        val (ga, gb) = guidedCoefficients(guide, input, r, eps)
        return Plane(guide.width, guide.height, FloatArray(guide.size) { ga.values[it] * guide.values[it] + gb.values[it] })
    }

    internal fun haze(analysis: RgbImage, factor: Int, geometry: AdjustGeometry): Haze {
        val w = analysis.width
        val h = analysis.height
        val n = w * h
        val enc = Array(3) { c -> FloatArray(n) { ColorMath.toSrgb(analysis.channels[c].values[it]) } }
        val patch = max(1, (geometry.px(DEHAZE_PATCH) / factor).roundToInt())
        val dark = Raster.minFilter(Plane(w, h, FloatArray(n) { min(enc[0][it], min(enc[1][it], enc[2][it])) }), patch)
        // Airlight: the colour of the haziest tenth of a percent, not the single brightest pixel.
        val count = max(1, n / 1000)
        val order = (0 until n).sortedByDescending { dark.values[it] }.take(count)
        val air = FloatArray(3) { c -> (order.sumOf { enc[c][it].toDouble() } / count).toFloat().coerceIn(0.55f, 1f) }
        val normalised = Plane(w, h, FloatArray(n) { i -> min(enc[0][i] / air[0], min(enc[1][i] / air[1], enc[2][i] / air[2])) })
        val t = Raster.minFilter(normalised, patch)
        for (i in 0 until n) t.values[i] = 1f - DEHAZE_OMEGA * t.values[i]
        val luma = Plane(w, h, FloatArray(n) { ColorMath.luminance(enc[0][it], enc[1][it], enc[2][it]) })
        val floor = dark.values.copyOf().also { it.sort() }[((n - 1) * DEHAZE_FLOOR_PERCENTILE).toInt()]
        return Haze(guided(luma, t, max(2, patch * 2), 1e-3f), factor, air, floor)
    }

    private fun whiteBalance(tool: EditTool, a: Float): FloatArray {
        val neutralMired = 1e6f / NEUTRAL_KELVIN
        val from = ColorMath.whitePoint(NEUTRAL_KELVIN, 0f)
        val to = if (tool == EditTool.WARMTH) {
            ColorMath.whitePoint(1e6f / (neutralMired + a * WARMTH_MIRED), 0f)
        } else {
            ColorMath.whitePoint(NEUTRAL_KELVIN, -a * TINT_DUV)
        }
        return ColorMath.whiteBalanceMatrix(from, to)
    }

    // --- Per-band planes ------------------------------------------------------------------

    private class Precomputed(
        val detail: Plane? = null,
        val localMin: Plane? = null,
        val localMax: Plane? = null,
        val smooth: Plane? = null,
        val cb: Plane? = null,
        val cr: Plane? = null,
        val glow: Plane? = null,
        val mask: Plane? = null,
    ) {
        companion object {
            fun of(image: RgbImage, plan: AdjustPlan): Precomputed {
                val n = image.r.size
                val w = image.width
                val h = image.height
                fun encodedLuma() = Plane(w, h, FloatArray(n) { ColorMath.luminance(image.r.values[it], image.g.values[it], image.b.values[it]) })
                return when (plan.tool) {
                    EditTool.TEXTURE -> {
                        val log = Plane(w, h, FloatArray(n) {
                            log2(max(MIN_LUM, ColorMath.luminance(ColorMath.toLinear(image.r.values[it]), ColorMath.toLinear(image.g.values[it]), ColorMath.toLinear(image.b.values[it]))))
                        })
                        val blur = Raster.softBlur(log, plan.radius)
                        Precomputed(detail = Plane(w, h, FloatArray(n) { log.values[it] - blur.values[it] }))
                    }
                    EditTool.SHARPEN -> {
                        val v = encodedLuma()
                        val noise = plan.noise ?: NoiseProfile.of(image)
                        Precomputed(
                            detail = sharpenDetail(v, noise),
                            localMin = Raster.minFilter(v, 1),
                            localMax = Raster.maxFilter(v, 1),
                            mask = if (plan.amount > SHARPEN_KNEE) sharpenMask(v, noise) else null,
                        )
                    }
                    EditTool.NOISE_REDUCTION -> {
                        val v = encodedLuma()
                        Precomputed(smooth = waveletDenoise(v, plan.noise ?: NoiseProfile.of(image), plan.amount))
                    }
                    EditTool.COLOR_NOISE -> {
                        val v = encodedLuma()
                        val cb = Plane(w, h, FloatArray(n) { image.b.values[it] - v.values[it] })
                        val cr = Plane(w, h, FloatArray(n) { image.r.values[it] - v.values[it] })
                        val (cleanCb, cleanCr) = colourDenoise(v, cb, cr, plan.radius, plan.noise ?: NoiseProfile.of(image))
                        Precomputed(cb = cleanCb, cr = cleanCr)
                    }
                    EditTool.DEFRINGE -> {
                        val v = encodedLuma()
                        Precomputed(localMin = Raster.minFilter(v, plan.radius), localMax = Raster.maxFilter(v, plan.radius))
                    }
                    EditTool.HALATION -> {
                        // Only light above the threshold glows; two box passes give a soft, round falloff.
                        val excess = Plane(w, h, FloatArray(n) {
                            val lum = ColorMath.luminance(ColorMath.toLinear(image.r.values[it]), ColorMath.toLinear(image.g.values[it]), ColorMath.toLinear(image.b.values[it]))
                            max(0f, lum - HALATION_THRESHOLD) / (1f - HALATION_THRESHOLD)
                        })
                        Precomputed(glow = Raster.boxBlur(Raster.boxBlur(excess, plan.radius), plan.radius))
                    }
                    EditTool.MOIRE -> {
                        val v = encodedLuma()
                        val fine = Raster.boxBlur(v, 1)
                        val energy = Raster.boxBlur(Plane(w, h, FloatArray(n) { abs(v.values[it] - fine.values[it]) }), plan.radius)
                        val cb = Plane(w, h, FloatArray(n) { image.b.values[it] - v.values[it] })
                        val cr = Plane(w, h, FloatArray(n) { image.r.values[it] - v.values[it] })
                        Precomputed(
                            cb = Raster.boxBlur(Raster.boxBlur(cb, plan.radius), plan.radius),
                            cr = Raster.boxBlur(Raster.boxBlur(cr, plan.radius), plan.radius),
                            glow = energy,
                        )
                    }
                    else -> Precomputed()
                }
            }
        }
    }

    private fun hash(x: Int, y: Int): Float {
        var h = x * 374761393 + y * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFFFF) / 8388607.5f - 1f
    }

    /** Smooth value noise in -1..1 with one lattice point per unit. */
    fun valueNoise(x: Float, y: Float): Float {
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val fx = x - x0
        val fy = y - y0
        val sx = fx * fx * (3f - 2f * fx)
        val sy = fy * fy * (3f - 2f * fy)
        val top = hash(x0, y0) + (hash(x0 + 1, y0) - hash(x0, y0)) * sx
        val bottom = hash(x0, y0 + 1) + (hash(x0 + 1, y0 + 1) - hash(x0, y0 + 1)) * sx
        return top + (bottom - top) * sy
    }

    private fun log2(v: Float): Float = ln(v) * INV_LN2

    private const val INV_LN2 = 1.442695f
    private const val GAMMA = 2.2f
    private const val INV_GAMMA = 1f / 2.2f
    private const val MIN_LUM = 1e-4f

    const val EXPOSURE_STOPS: Float = 2.5f
    private const val BRIGHTNESS = 0.75f
    internal const val CONTRAST_K: Float = 6.5f
    internal const val CONTRAST_DOWN: Float = 0.45f
    private const val WHITES_UP = 0.32f
    private const val WHITES_DOWN = 0.24f
    private const val BLACKS_DOWN = 0.6f
    private const val BLACKS_UP = 0.1f

    private const val TONE_RADIUS = 0.025f
    private const val TONE_EPS = 0.12f
    private const val HIGHLIGHTS_DOWN = 1.5f
    private const val HIGHLIGHTS_UP = 0.9f
    private const val SHADOWS_UP = 1.7f
    private const val SHADOWS_DOWN = 1.2f

    private const val CLARITY_RADIUS = 0.015f
    private const val CLARITY_EPS = 0.05f
    private const val CLARITY_GAIN = 0.85f
    private const val CLARITY_LIMIT = 0.7f

    private const val TEXTURE_RADIUS = 0.0012f
    private const val TEXTURE_FLOOR = 0.04f
    private const val TEXTURE_GAIN = 0.9f
    private const val TEXTURE_SOFTEN = 0.8f
    private const val TEXTURE_LIMIT = 0.6f

    private const val SHARPEN_RADIUS = 0.0005f
    private const val DEFRINGE_RADIUS = 0.0008f
    private const val DEFRINGE_EDGE_LO = 0.2f
    private const val DEFRINGE_EDGE_HI = 0.45f
    private const val DEFRINGE_CHROMA = 0.06f
    private const val DEFRINGE_GREEN_WEIGHT = 0.6f
    private const val MOIRE_RADIUS = 0.002f
    private const val MOIRE_ENERGY_LO = 0.02f
    private const val MOIRE_ENERGY_HI = 0.06f
    private const val HALATION_RADIUS = 0.006f
    private const val HALATION_THRESHOLD = 0.6f
    private const val HALATION_STRENGTH = 0.9f
    /** Linear light the halation glow approaches: about 245 of 255 once encoded. */
    private const val HALATION_CEILING = 0.91f
    /** Encoded levels sharpening rolls off toward: about 250 and 5 of 255. */
    private const val SHARPEN_CEILING = 0.98f
    private const val SHARPEN_FLOOR = 0.02f
    private const val HALATION_GREEN = 0.4f
    private const val HALATION_BLUE = 0.15f
    private const val SHARPEN_GAIN = 3f
    /** Up to here Sharpen is the IQ19 tuning everywhere; past it the rest goes mostly to edges. */
    private const val SHARPEN_KNEE = 0.3f
    /** Share of the gain past the knee that texture still gets (Lightroom Masking about 30). */
    private const val SHARPEN_TEXTURE_SHARE = 0.25f
    private const val SHARPEN_MASK_RADIUS = 2
    /** Edge threshold: gradient per pixel of the blurred luma, in encoded units (2 levels). */
    private const val SHARPEN_EDGE_LO = 2f / 255f
    /** The mask is full once the gradient is this many times the threshold. */
    private const val SHARPEN_EDGE_SPAN = 2f
    /** Times the coarsest level's noise: below that a gradient may be mottle, not an edge. */
    private const val SHARPEN_EDGE_NOISE = 0.5f
    /** softBlur(2) and one pixel of gradient. */
    private const val SHARPEN_MASK_CONTEXT = 5
    /** Sharpen leaves a scale alone below 1.2 noise deviations and takes all of it from 3. */
    private const val SHARPEN_GATE_LO = 1.2f
    private const val SHARPEN_GATE_HI = 3f
    /** Weight of each wavelet level, finest first, in the detail Sharpen adds. */
    private val SHARPEN_LEVEL_WEIGHTS = floatArrayOf(0.4f, 1f, 1f)
    private const val HALO_SLACK = 0.3f
    private const val BASE_GUARD_STEP = 8
    private const val BASE_GUARD_ENERGY_RADIUS = 4
    /**
     * Noise deviation taken for the base's next level, against the coarsest decomposed level's.
     * Set on the gate crops (see docs/design/noise-adaptive-detail.md): lower keeps grain on soft
     * shading, higher lets heavy noise take broad edges again.
     */
    private const val BASE_GUARD_NOISE = 0.9f
    /** Rows the base guard reads beyond the decomposition's own context: the step-8 blur and its energy. */
    private const val BASE_GUARD_CONTEXT = 2 * BASE_GUARD_STEP + BASE_GUARD_ENERGY_RADIUS

    /**
     * How strongly each pixel sits on structure one scale above the decomposition: the base's own
     * next wavelet level (step 8, about 16 to 32 px), whose local energy is held against that
     * level's noise through the same smooth step as the inter-scale guard. A smooth ramp, like a
     * sky gradient, has no energy there, so it is not taken for an edge.
     */
    private fun baseStructure(base: Plane, guide: FloatArray, noise: NoiseProfile): FloatArray {
        val b = base.values
        val coarse = Wavelet.blur(base, BASE_GUARD_STEP).values
        val detail = Plane(base.width, base.height, FloatArray(b.size) { val c = b[it] - coarse[it]; c * c })
        val energy = Raster.boxBlur(detail, BASE_GUARD_ENERGY_RADIUS).values
        val top = Wavelet.LEVELS - 1
        return FloatArray(b.size) { i ->
            val sl = BASE_GUARD_NOISE * noise.level(top, guide[i])
            smooth(NR_STRUCTURE_LO, NR_STRUCTURE_HI, energy[i] / (sl * sl))
        }
    }


    private const val LUMA_NR_RADIUS = 0.0006f
    /** Noise reduction removes detail up to k noise deviations at each scale; k = 0.8 + 1.4 * amount. */
    private const val LUMA_NR_K_BASE = 0.8f
    private const val LUMA_NR_K_SCALE = 1.4f
    /** Share of the noise kept as fine grain at a slider of 0, falling to none at 100. */
    private const val LUMA_NR_GRAIN = 0.25f
    /**
     * Inter-scale guard: a coefficient is kept in full where the next coarser level's local energy
     * is this many times its noise variance (smoothly between the two). Pure noise sits near 1.
     */
    private const val NR_STRUCTURE_LO = 2f
    private const val NR_STRUCTURE_HI = 5f
    /** Local Wiener pass after the wavelet step: removes variation up to this many noise deviations at 100. */
    private const val LUMA_NR_LOCAL = 1f
    private const val LUMA_NR_LOCAL_RADIUS = 1
    /** The filter fades in over the first quarter of the slider, then applies in full. */
    private const val LUMA_NR_FULL_AT = 0.25f
    private const val CHROMA_NR_RADIUS = 0.003f
    /** Colour noise drawn with Noise reduction at its default: the Colour noise tool's own default, 50. */
    private const val COLOUR_COMPANION = 0.5f
    /** Noise reduction's default, above which its colour pass grows to full strength at 100. */
    private const val COLOUR_COMPANION_FROM = 0.4f
    private const val CHROMA_NR_EPS = 4e-3f
    /** The colour in the guide is averaged over 3x3 so single noisy pixels don't read as edges. */
    private const val CHROMA_GUIDE_RADIUS = 1

    /** The coefficients are found at 1/2 size on anything at least this many pixels across. */
    private const val CHROMA_FAST_FACTOR = 2
    private const val CHROMA_FAST_MIN = 64

    /** A window's colour spread up to this many colour-noise deviations is noise to remove. */
    private const val CHROMA_EDGE_K = 12f


    private const val VIBRANCE_UP = 1.2f
    private const val VIBRANCE_DOWN = 0.85f
    private const val SKIN_HUE = 55f
    private const val SKIN_PROTECT = 0.65f

    private const val NEUTRAL_KELVIN = 6504f
    private const val WARMTH_MIRED = 60f
    private const val TINT_DUV = 0.025f

    private const val DEHAZE_GRID = 360
    private const val DEHAZE_PATCH = 0.012f
    private const val DEHAZE_OMEGA = 0.95f
    private const val DEHAZE_FLOOR_PERCENTILE = 0.02f
    private const val MIN_TRANSMISSION = 0.12f
    private const val HAZE_ADD = 0.5f

    private const val VIGNETTE_DARK = 1.6f
    private const val VIGNETTE_LIGHT = 1.0f

    private const val GRAIN_CELLS = 1400f
    private const val GRAIN_STRENGTH = 0.055f
}
