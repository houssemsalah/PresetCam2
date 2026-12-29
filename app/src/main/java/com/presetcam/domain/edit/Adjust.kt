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

    /**
     * [add] for rows [fromRow] until [toRow] of 8-bit ARGB [pixels] ([width] wide), read as
     * sRGB codes / 255: the same sums, each code's linear value looked up instead of computed.
     */
    fun addArgb(pixels: IntArray, fromRow: Int, toRow: Int) {
        for (y in fromRow until toRow) {
            val gy = (y / factor).coerceIn(0, gridHeight - 1)
            val o = y * width
            for (x in 0 until width) {
                val gi = gy * gridWidth + (x / factor).coerceIn(0, gridWidth - 1)
                val c = pixels[o + x]
                sums[0][gi] += CODE_LINEAR[(c shr 16) and 0xFF]
                sums[1][gi] += CODE_LINEAR[(c shr 8) and 0xFF]
                sums[2][gi] += CODE_LINEAR[c and 0xFF]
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

    private companion object {
        /** [ColorMath.toLinear] of each 8-bit code / 255, as [add] would sum it. */
        val CODE_LINEAR = DoubleArray(256) { ColorMath.toLinear(it / 255f).toDouble() }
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
/**
 * The haze per region (1.23.28). At a pixel whose perceptual luma is Y (see [Adjust.veilGuide]):
 * the haze floor is [veilA]·Y + [veilB] and the sky share is [skyA]·Y + [skyB], so both change at
 * the skyline, not a grid cell away from it. [evidence] (0..1) is how sure the analysis is that a
 * raised floor there is haze and not a pale surface; see docs/design/dehaze.md.
 */
internal class Haze(
    val transmission: Plane,
    val factor: Int,
    val air: FloatArray,
    val veil: Float = 0f,
    val veilA: Plane? = null,
    val veilB: Plane? = null,
    val evidence: Plane? = null,
    val skyA: Plane? = null,
    val skyB: Plane? = null,
    /** The airlight for the physical model (sRGB): read off the sky at the horizon, or the floor's colour without one. */
    val skyAir: FloatArray? = null,
    /** True when [skyAir] was read off a sky at the horizon, not taken from the floor's colour. */
    val skyRead: Boolean = false,
) {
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
    /** The local haze floor is measured in tiles of the short side over this, ... */
    private const val DEHAZE_TILES = 16f
    /** ...and at least this many photo pixels. */
    private const val DEHAZE_TILE_MIN_PX = 32f
    /** A grid cell is sky-blue when blue exceeds red and green by this much (sRGB)... */
    private const val DEHAZE_SKY_BLUE = 0.08f
    /** ...and it is this bright (perceptual luma). */
    private const val DEHAZE_SKY_BLUE_LUMA = 0.25f
    /** Perceptual luma a cell needs to lean pale-sky in the fill (a seed needs [DEHAZE_SKY_PALE]). */
    private const val DEHAZE_SKY_LUMA = 0.45f
    /** Perceptual luma a grey cell needs to seed the sky fill (it grows down to [DEHAZE_SKY_LUMA]). */
    private const val DEHAZE_SKY_PALE = 0.6f
    /** Most a pale (not blue) sky cell's channels may spread, in sRGB, to seed the fill. */
    private const val DEHAZE_SKY_GREY = 0.1f
    /** Least sideways change of perceptual luma per cell (median) that marks a region as running across, not down: see [alongHeight]. */
    private const val DEHAZE_SKY_ACROSS = 0.001f
    /** Most detail ([structure], median) a region filling the whole frame may have to count as blank sky. */
    private const val DEHAZE_SKY_BLANK = 0.005f
    /** Least a sky region must be brighter than the land under it, in perceptual luma: see [horizonStep]. */
    private const val DEHAZE_SKY_STEP = 0.02f
    /** Above this median [structure] a smooth pale region is land under haze, not sky. */
    private const val DEHAZE_SKY_STRUCTURE = 0.015f
    /** The fill's looser threshold, as a share of the seed's blueness and paleness: see [skyByFill]. */
    private const val DEHAZE_SKY_LOOSE = 0.5f
    /** How far under the palest land floor the sky's airlight may sit and still be trusted. */
    private const val DEHAZE_SKY_AIR_SLACK = 0.02f
    /** The sky cells per column [horizonAir] fits the paling toward the horizon over. */
    private const val DEHAZE_SKY_AIR_ROWS = 6
    /** The fewest columns (and at least an eighth of the width) [horizonAir] reads the airlight from. */
    private const val DEHAZE_SKY_AIR_COLUMNS = 8
    /** Sky is smooth: perceptual luma leaves its local mean by less than this within 5×5 grid cells... */
    private const val DEHAZE_SKY_FLAT = 0.006f
    /** ...and has nothing this much darker within reach. */
    private const val DEHAZE_SKY_DETAIL = 0.02f
    /** The sky is fitted to the luma over this many photo pixels, so its edge is the skyline's. */
    private const val DEHAZE_SKY_EDGE_PX = 4f
    private const val DEHAZE_SKY_EPS = 2e-3f
    /** Histogram bins for the spread of the darkest channel. */
    private const val DEHAZE_BINS = 256
    /** A tile with less land than this share is a sky tile. */
    private const val DEHAZE_LAND_SHARE = 0.25f
    /** The evidence of haze is the darkest channel's spread up to this percentile... */
    private const val DEHAZE_SPREAD_PERCENTILE = 0.9f
    /** ...against the room left below the airlight, never less than this. */
    private const val DEHAZE_ROOM_MIN = 0.05f
    /** Standard deviation of one value from the median absolute difference of neighbours (1.4826 / sqrt 2). */
    private const val DEHAZE_MAD_SIGMA = 1.0483f
    /**
     * What noise alone spreads a tile's darkest channel, 2nd to 90th percentile, in standard
     * deviations: 3.33 for Gaussian noise, with a quarter more for the scatter of one tile's
     * reading (a few hundred cells) and of the noise estimate itself.
     */
    private const val DEHAZE_NOISE_SPREAD = 4.2f
    /** The median spread (largest less smallest) of three channels of Gaussian noise, 1.6 standard deviations, with the same margin. */
    private const val DEHAZE_NOISE_COLOUR = 2.0f
    /** Level slices the photo's noise is read in for the evidence. */
    private const val DEHAZE_NOISE_BINS = 8
    /** The share of a slice's tiles whose noise is at or below the photo's: texture only adds, and most land tiles of a hazy view carry some. */
    private const val DEHAZE_NOISE_QUANTILE = 0.1f
    /**
     * A tile whose variation a single plane explains to this share (R²) or more has no texture of
     * its own; below [DEHAZE_PLANE_LOW] its texture counts in full. The chart's grey ramp reads
     * 0.99+; [HazeScene.land]'s rock at tile size reads well under (see DehazeTest).
     */
    private const val DEHAZE_PLANE_HIGH = 0.97f
    private const val DEHAZE_PLANE_LOW = 0.85f
    /** No evidence at this spread, full evidence at this. */
    private const val DEHAZE_TEXTURE_LOW = 0.05f
    private const val DEHAZE_TEXTURE_HIGH = 0.15f
    /** Opening of the local floor: radius as a share of the tile count across the short side (short side / 8). */
    private const val DEHAZE_OPEN_SHARE = 0.125f
    /** Guided-filter regulariser for the local floor (linear dark-channel units squared). */
    private const val DEHAZE_VEIL_EPS = 3e-2f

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
            EditTool.SHARPEN -> Wavelet.CONTEXT + 2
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
                val target = v + a * SHARPEN_GAIN * requireNotNull(pre.detail).values[i]
                // Overshoot past the local range is what reads as a halo: allow a little, no more.
                val lo = requireNotNull(pre.localMin).values[i]
                val hi = requireNotNull(pre.localMax).values[i]
                // The halo allowance grows with the slider (a³), so low settings stay inside the
                // edge's own range and only the top of the slider is allowed a visible bite.
                val slack = (HALO_SLACK * (hi - lo) + 0.01f) * a * a * a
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

    /**
     * The dark-channel haze map of [analysis] (a coarse grid of linear colour, [factor] photo pixels
     * a cell), the haze colour, the photo's floor, and the floor per region. [sky], when given, is a
     * sky share per grid cell from the scene model; without it the sky is found by [skyByFill].
     */
    internal fun haze(analysis: RgbImage, factor: Int, geometry: AdjustGeometry, sky: Plane? = null): Haze {
        val w = analysis.width
        val h = analysis.height
        val n = w * h
        val enc = Array(3) { c -> FloatArray(n) { ColorMath.toSrgb(analysis.channels[c].values[it]) } }
        val patch = max(1, (geometry.px(DEHAZE_PATCH) / factor).roundToInt())
        val raw = Plane(w, h, FloatArray(n) { min(enc[0][it], min(enc[1][it], enc[2][it])) })
        val dark = Raster.minFilter(raw, patch)
        // Airlight: the colour of the haziest tenth of a percent, not the single brightest pixel.
        val count = max(1, n / 1000)
        val order = (0 until n).sortedByDescending { dark.values[it] }.take(count)
        val air = FloatArray(3) { c -> (order.sumOf { enc[c][it].toDouble() } / count).toFloat().coerceIn(0.55f, 1f) }
        val normalised = Plane(w, h, FloatArray(n) { i -> min(enc[0][i] / air[0], min(enc[1][i] / air[1], enc[2][i] / air[2])) })
        val t = Raster.minFilter(normalised, patch)
        for (i in 0 until n) t.values[i] = 1f - DEHAZE_OMEGA * t.values[i]
        val luma = Plane(w, h, FloatArray(n) { ColorMath.luminance(enc[0][it], enc[1][it], enc[2][it]) })
        val floor = Raster.kth(dark.values.copyOf(), n, ((n - 1) * DEHAZE_FLOOR_PERCENTILE).toInt())
        val transmission = guided(luma, t, max(2, patch * 2), 1e-3f)
        val skyShare = sky?.takeIf { it.width == w && it.height == h } ?: skyByFill(enc, raw, luma, min(air[0], min(air[1], air[2])))
        val guide = Plane(w, h, FloatArray(n) { veilGuide(analysis.r.values[it], analysis.g.values[it], analysis.b.values[it]) })
        val top = Plane(w, h, FloatArray(n) { max(enc[0][it], max(enc[1][it], enc[2][it])) })
        val region = localVeil(guide, raw, top, dark, skyShare, floor, min(air[0], min(air[1], air[2])), factor, geometry)
        val skyR = max(1, (DEHAZE_SKY_EDGE_PX / factor).roundToInt())
        val (skyA, skyB) = guidedCoefficients(guide, skyShare, skyR, DEHAZE_SKY_EPS)
        // Haze only ever adds the airlight, so no region's floor can sit above it: a "sky" darker than
        // the palest land floor is a grey wall or a cloud bank, not the horizon.
        val skyAir = horizonAir(enc, raw, skyShare)?.takeIf { min(it[0], min(it[1], it[2])) >= region.landFloor - DEHAZE_SKY_AIR_SLACK }
        return Haze(
            transmission, factor, air, floor, region.veilA, region.veilB, region.evidence, skyA, skyB,
            skyAir ?: floorAir(enc, Plane(w, h, FloatArray(n) { region.veilA.values[it] * guide.values[it] + region.veilB.values[it] }), skyShare, air),
            skyRead = skyAir != null,
        )
    }

    /**
     * The airlight without a sky to read it from: its brightness from the dark channel's
     * brightest cells ([air]), its colour from the floors of the haziest land. The brightest
     * cells are hazy land, and their colour is partly the land's (a sunlit field reads warm); the
     * darkest values of each channel where the land's floor [floor] stands highest (its top
     * tenth, by region, not by cell: a cell's own dark channel is highest on the brightest land,
     * which would bring its colour back in) are almost only haze, as
     * haze adds (1 − t)A to every channel while the land's own darkest values stay near black,
     * so their colour is the airlight's. Under thick haze, where an airlight's colour matters
     * most (an error in it is divided by t), this colour is the most exact.
     */
    private fun floorAir(enc: Array<FloatArray>, floor: Plane, sky: Plane, air: FloatArray): FloatArray {
        val n = floor.size
        val land = IntArray(n)
        var landCount = 0
        for (i in 0 until n) if (sky.values[i] < 0.5f) land[landCount++] = i
        if (landCount < 16) return air
        val landFloor = FloatArray(landCount) { floor.values[land[it]] }
        val cut = Raster.kth(landFloor, landCount, ((landCount - 1) * 0.9f).toInt())
        val hazy = IntArray(landCount)
        var hazyCount = 0
        for (k in 0 until landCount) if (floor.values[land[k]] >= cut) hazy[hazyCount++] = land[k]
        val floorLin = FloatArray(3) { c ->
            val v = FloatArray(hazyCount) { enc[c][hazy[it]] }
            ColorMath.toLinear(Raster.kth(v, hazyCount, ((hazyCount - 1) * DEHAZE_FLOOR_PERCENTILE).toInt()))
        }
        val fy = ColorMath.luminance(floorLin[0], floorLin[1], floorLin[2])
        if (fy <= 0.02f) return air
        val airLin = FloatArray(3) { ColorMath.toLinear(air[it]) }
        val y = ColorMath.luminance(airLin[0], airLin[1], airLin[2])
        return FloatArray(3) { ColorMath.toSrgb((y * floorLin[it] / fy).coerceIn(0f, 1f)) }
    }

    /**
     * The airlight as the sky shows it (Koschmieder: a sky at the horizon is the airlight itself,
     * the colour any distant object fades to). The dark channel's brightest patches miss it: a
     * patch straddling the horizon takes the darker hazy land under it, so they settle on paler
     * sky higher up or on a bright warm roof.
     *
     * Per column the sky's lowest [DEHAZE_SKY_AIR_ROWS] cells are fitted with a line per channel
     * (a sky pales steadily toward the horizon) and read where the sky meets the land, the first
     * cell under it. The fill takes the sky down to its last row above the land, so the line is
     * carried one cell at most; it keeps a sky that still pales in its last rows from reading darker
     * than the horizon. On the test skies (pale, blue, deep blue, overcast over air 0.88, 0.9, 0.93
     * linear) the reading is within 2 levels of the truth.
     * The reading is held between that column's palest sky cell and 1. The median over the columns
     * stands, robust to a cloud or a sunlit wall in some of them. Null when fewer than
     * [DEHAZE_SKY_AIR_COLUMNS] columns show enough sky.
     */
    private fun horizonAir(enc: Array<FloatArray>, raw: Plane, sky: Plane): FloatArray? {
        val w = raw.width
        val h = raw.height
        val reads = Array(3) { ArrayList<Float>() }
        for (x in 0 until w) {
            var bottom = -1
            for (y in 0 until h) if (sky.values[y * w + x] >= 0.5f) bottom = y else if (bottom >= 0) break
            if (bottom + 1 < DEHAZE_SKY_AIR_ROWS || bottom >= h - 1) continue
            val edge = (bottom + 1..h - 1).firstOrNull { sky.values[it * w + x] < 0.5f && raw.values[it * w + x] < raw.values[bottom * w + x] } ?: continue
            val ys = (bottom - DEHAZE_SKY_AIR_ROWS + 1..bottom).toList()
            val my = ys.average()
            val vy = ys.sumOf { (it - my) * (it - my) }
            for (c in 0..2) {
                val vals = ys.map { enc[c][it * w + x].toDouble() }
                val mv = vals.average()
                val slope = ys.indices.sumOf { (ys[it] - my) * (vals[it] - mv) } / vy
                val read = (mv + slope * (edge - my)).toFloat()
                // A line carried one cell is held to the reach of its own slope past the cells it was
                // fitted to (a channel may fall toward the horizon too: blue under a low sun).
                val reach = abs(slope) * (edge - bottom)
                reads[c].add(read.coerceIn((vals.min() - reach).toFloat(), (vals.max() + reach).toFloat()).coerceIn(0f, 1f))
            }
        }
        if (reads[0].size < max(DEHAZE_SKY_AIR_COLUMNS, w / 8)) return null
        return FloatArray(3) { c -> reads[c].sorted()[reads[c].size / 2].coerceIn(0.4f, 1f) }
    }

    /**
     * Square min or max filter of [src] with radius [r], for the small tile grid. Cells outside
     * repeat the nearest edge cell, so an opening keeps a floor that keeps rising to the edge (haze
     * thickening toward a horizon at the frame's top) instead of cutting [r] tiles off it.
     */
    private fun rankFilter(src: Plane, r: Int, min: Boolean): Plane {
        val w = src.width
        val h = src.height
        return Plane(w, h, FloatArray(w * h) { i ->
            val x = i % w
            val y = i / w
            var v = src.values[i]
            for (yy in y - r..y + r) for (xx in x - r..x + r) {
                val o = src.values[yy.coerceIn(0, h - 1) * w + xx.coerceIn(0, w - 1)]
                v = if (min) min(v, o) else max(v, o)
            }
            v
        })
    }

    /**
     * Opening ([rankFilter] min, then max) of [src] over a window of radius [r]. Above the frame and
     * beside it the edge repeats, as haze keeps thickening toward the horizon; below it, where the
     * foreground is, the photo's own floor [below] stands, so a pale patch on the bottom edge is no
     * larger for touching it.
     */
    private fun opening(src: Plane, r: Int, below: Float): Plane {
        val w = src.width
        val h = src.height
        val pad = 2 * r
        val big = Plane(w + 2 * pad, h + 2 * pad, FloatArray((w + 2 * pad) * (h + 2 * pad)) { i ->
            val x = (i % (w + 2 * pad) - pad).coerceIn(0, w - 1)
            val y = i / (w + 2 * pad) - pad
            if (y >= h) below else src.values[y.coerceIn(0, h - 1) * w + x]
        })
        val opened = rankFilter(rankFilter(big, r, min = true), r, min = false)
        return Plane(w, h, FloatArray(w * h) { i -> opened.values[(i / w + pad) * (w + 2 * pad) + i % w + pad] })
    }

    /**
     * A tile's 2nd percentile is where the tile is least hazy, not its centre: across haze that
     * thickens with distance it reads the floor half a tile nearer than the tile stands, which on a
     * depth ramp clears every tile too little. With the step to the next tile toward the haze (the
     * 3×3 maximum) and from the one away from it (the 3×3 minimum), the floor moves up by half the
     * smaller of the two: exactly half a tile's rise on a steady ramp, and nothing at an edge or a
     * peak, where one side shows no rise (the minmod slope limiter of numerical schemes).
     */
    private fun centred(floor: Plane): Plane {
        val hi = rankFilter(floor, 1, min = false)
        val lo = rankFilter(floor, 1, min = true)
        return Plane(floor.width, floor.height, FloatArray(floor.size) { i ->
            val v = floor.values[i]
            v + 0.5f * min(hi.values[i] - v, v - lo.values[i])
        })
    }

    /** The guide the local haze floor and sky are fitted to and read back with: perceptual luma of linear [r], [g], [b]. */
    fun veilGuide(r: Float, g: Float, b: Float): Float = ColorMath.toSrgb(ColorMath.luminance(r, g, b).coerceIn(0f, 1f))

    /**
     * The sky without the scene model (supervisor, 1.23.27 review: a sky test keyed on the
     * transmission fails, as a blue sky's dark channel is its red channel and reads half hazy).
     *
     * A flood fill from the top edge over cells that look like sky: blue (blue over the larger of
     * red and green by [DEHAZE_SKY_BLUE]), or pale and grey (the channels within [DEHAZE_SKY_GREY]
     * of each other and luma over [DEHAZE_SKY_PALE], an overcast sky or the white of haze); and
     * smooth, by curvature (a cell's departure from the line through its two neighbours, across
     * and down, read with straight-line ends at the frame's edge), so a sky's own gradient is
     * smooth however steep, in luma and in the darkest channel alike ([DEHAZE_SKY_FLAT],
     * [DEHAZE_SKY_DETAIL]). Two thresholds, as in hysteresis edge tracing: a cell that is clearly
     * sky-coloured, with nothing rough within 5×5 cells, seeds the fill; it spreads through cells
     * that only lean that way and are smooth themselves, so it reaches the sky's last row above
     * the land. A pale wall that does not touch the sky across smooth cells is never reached.
     *
     * Smooth is not enough on its own: distant land under thick haze, or a whole frame in fog, is
     * smooth and pale too, and taking it for sky clears none of it. Each region the fill reaches is
     * kept as sky only if one of these holds:
     * - most of it is clearly blue (hazy land never is, and a blue sky keeps its clouds);
     * - its detail-to-room ratio ([structure]: haze scales the land's detail and the room under the
     *   airlight alike, so the ratio stays what the clear land's was; a sky has none but its noise)
     *   is under [DEHAZE_SKY_STRUCTURE] and it ends in a step down to the land ([horizonStep] at
     *   least [DEHAZE_SKY_STEP]: a sky is brighter than any land under it, while smooth hazy land
     *   runs on into more land with no step);
     * - it ends in no land at all and is blank ([DEHAZE_SKY_BLANK]): a frame of fog with nothing to
     *   clear, held as sky so its pale floor is not taken for a veil and pulled down.
     * And it must vary down the frame at least as much as across it ([alongHeight]): a sky pales
     * toward the horizon, while a horizontal grey ramp or a lit wall runs across.
     *
     * A kept region takes the row under it too where that row still leans sky-coloured and drops
     * toward the land by half a step or more (the horizon's own row, which the 3×3 curvature
     * flags as rough), and is closed by one cell, so the matte meets the land with no gap.
     * [enc] is the grid in sRGB, [raw] its darkest channel.
     */
    internal fun skyByFill(enc: Array<FloatArray>, raw: Plane, luma: Plane, airMin: Float): Plane {
        val w = raw.width
        val h = raw.height
        val n = w * h
        val span = 2
        // Both read as curvature, which a sky's straight gradient lacks (to the frame's edge too),
        // so a steep gradient (deep blue to a pale horizon) is smooth while an edge is not. A seed
        // keeps [span] cells clear of any edge; the fill itself only needs its own cell smooth, so
        // it reaches the horizon.
        val curve = curvature(luma)
        val rawCurve = curvature(raw)
        val rough = Raster.maxFilter(curve, span)
        val rawRough = Raster.maxFilter(rawCurve, span)
        fun blue(i: Int, loose: Float) = enc[2][i] - max(enc[0][i], enc[1][i]) > DEHAZE_SKY_BLUE * loose && luma.values[i] > DEHAZE_SKY_BLUE_LUMA
        fun pale(i: Int, loose: Float): Boolean {
            val spread = max(enc[0][i], max(enc[1][i], enc[2][i])) - min(enc[0][i], min(enc[1][i], enc[2][i]))
            return spread < DEHAZE_SKY_GREY / loose && luma.values[i] > DEHAZE_SKY_LUMA + (DEHAZE_SKY_PALE - DEHAZE_SKY_LUMA) * loose
        }
        // The fill spreads through cells that only lean sky: bluish, or bright in any hue (a sky
        // lit warm toward a low sun runs from blue through orange to the horizon).
        fun leans(i: Int) = blue(i, DEHAZE_SKY_LOOSE) || luma.values[i] > DEHAZE_SKY_LUMA
        val seed = BooleanArray(n) {
            (blue(it, 1f) || pale(it, 1f)) && rough.values[it] < DEHAZE_SKY_FLAT && rawRough.values[it] < DEHAZE_SKY_DETAIL
        }
        val like = BooleanArray(n) {
            seed[it] || leans(it) &&
                curve.values[it] < DEHAZE_SKY_FLAT && rawCurve.values[it] < DEHAZE_SKY_DETAIL
        }
        val detail = structure(luma, raw, airMin)
        val out = FloatArray(n)
        val queue = IntArray(n)
        val label = IntArray(n) { -1 }
        val bottom = IntArray(w)
        for (x0 in 0 until w) {
            if (!seed[x0] || label[x0] >= 0) continue
            // One region of the fill: every cell it reaches from this seed.
            var head = 0
            var tail = 0
            label[x0] = x0
            queue[tail++] = x0
            while (head < tail) {
                val i = queue[head++]
                val x = i % w
                val y = i / w
                for (d in 0 until 4) {
                    val xx = x + intArrayOf(1, -1, 0, 0)[d]
                    val yy = y + intArrayOf(0, 0, 1, -1)[d]
                    if (xx !in 0 until w || yy !in 0 until h) continue
                    val j = yy * w + xx
                    if (label[j] < 0 && like[j]) { label[j] = x0; queue[tail++] = j }
                }
            }
            val values = FloatArray(tail) { detail.values[queue[it]] }.also { it.sort() }
            val blueShare = (0 until tail).count { blue(queue[it], 1f) } / tail.toFloat()
            val step = horizonStep(luma, label, x0, queue, tail, bottom)
            // A region with no land under it (the frame is all of it) is sky only if it has no
            // detail at all: a blank overcast or a featureless grey, where dehaze has nothing to
            // bring back and would only darken it; fog over land keeps the land's faint texture.
            val blank = step.isNaN() && values[tail / 2] < DEHAZE_SKY_BLANK
            val sky = blank || blueShare >= 0.5f || values[tail / 2] < DEHAZE_SKY_STRUCTURE && step >= DEHAZE_SKY_STEP
            if (sky && !alongHeight(luma, label, x0, queue, tail)) continue
            if (sky) {
                for (k in 0 until tail) out[queue[k]] = 1f
                // The horizon's own cells bend (the land starts under them), so the fill stops one
                // short; each is taken where it still looks like sky and is brighter than the cell
                // under it, as the sky is brighter than the land.
                for (k in 0 until tail) {
                    val j = queue[k] + w
                    if (j + w >= n || label[j] == x0 || out[j] > 0f) continue
                    if (leans(j) && luma.values[j] - luma.values[j + w] >= DEHAZE_SKY_STEP / 2f) out[j] = 1f
                }
            }
        }
        // The sky's detail (a bird, a wire, the edge of a cloud) is part of it.
        return Raster.minFilter(Raster.maxFilter(Plane(w, h, out), 1), 1)
    }

    /**
     * How far each cell of [p] leaves the straight line through its neighbours, across or down,
     * whichever is more: 0 on any linear gradient, the frame's edge included (the missing
     * neighbour is the line carried on), so only bends and edges read.
     */
    private fun curvature(p: Plane): Plane {
        val w = p.width
        val h = p.height
        val v = p.values
        return Plane(w, h, FloatArray(w * h) { i ->
            val x = i % w
            val y = i / w
            fun bend(a: Float?, c: Float?): Float {
                val m = v[i]
                val l = a ?: c?.let { 2f * m - it } ?: m
                val r = c ?: (2f * m - l)
                return abs(m - 0.5f * (l + r))
            }
            max(
                bend(if (x > 0) v[i - 1] else null, if (x < w - 1) v[i + 1] else null),
                bend(if (y > 0) v[i - w] else null, if (y < h - 1) v[i + w] else null),
            )
        })
    }

    /**
     * Whether a region's brightness changes down its height rather than across it, as a sky's
     * does (it pales toward the horizon, and is even across); a pale smooth band whose brightness
     * runs sideways (a grey ramp, a lit wall) is not sky, whatever its colour. Medians of the
     * absolute central differences inside the region; a region flat both ways passes.
     */
    private fun alongHeight(luma: Plane, label: IntArray, id: Int, queue: IntArray, tail: Int): Boolean {
        val w = luma.width
        val v = luma.values
        val across = ArrayList<Float>(tail)
        val down = ArrayList<Float>(tail)
        for (k in 0 until tail) {
            val i = queue[k]
            val x = i % w
            if (x > 0 && x < w - 1 && label[i - 1] == id && label[i + 1] == id) across.add(abs(v[i + 1] - v[i - 1]) * 0.5f)
            if (i - w >= 0 && i + w < v.size && label[i - w] == id && label[i + w] == id) down.add(abs(v[i + w] - v[i - w]) * 0.5f)
        }
        if (across.isEmpty()) return true
        across.sort()
        val a = across[across.size / 2]
        val d = if (down.isEmpty()) 0f else down.also { it.sort() }[down.size / 2]
        return a < DEHAZE_SKY_ACROSS || a <= 2f * d
    }

    /**
     * How much brighter a region of the sky fill is than what lies under it: the median, over
     * the columns where the region ends above other cells, of perceptual luma at its lowest cell
     * less the median of the cells 3 to 10 below (past the soft edge). A sky meets the land along
     * a line it is brighter than, haze or none (haze lifts the land toward the sky, never past
     * it); smooth hazy land the fill reached from the top fades into more of the same, so it
     * reads about 0, or below. NaN for a region with too little under it to tell (a frame of fog).
     * [bottom] is scratch, one entry per column.
     */
    private fun horizonStep(luma: Plane, label: IntArray, id: Int, queue: IntArray, tail: Int, bottom: IntArray): Float {
        val w = luma.width
        val h = luma.height
        bottom.fill(-1)
        for (k in 0 until tail) {
            val i = queue[k]
            val x = i % w
            if (i / w > bottom[x]) bottom[x] = i / w
        }
        val steps = ArrayList<Float>(w)
        val below = FloatArray(8)
        for (x in 0 until w) {
            val y0 = bottom[x]
            if (y0 < 0) continue
            var m = 0
            for (y in y0 + 3..min(h - 1, y0 + 10)) if (label[y * w + x] != id) below[m++] = luma.values[y * w + x]
            if (m < 3) continue
            below.sort(0, m)
            steps.add(luma.values[y0 * w + x] - below[m / 2])
        }
        if (steps.size < max(DEHAZE_SKY_AIR_COLUMNS, w / 8)) return Float.NaN
        steps.sort()
        return steps[steps.size / 2]
    }

    /**
     * Detail against the room haze leaves (see [skyByFill]): the band of perceptual luma between
     * 3×3 and 7×7 cells (above the noise of one cell, below the size of a sky's gradient, which a
     * box filter keeps exactly), its local mean over 9×9 cells less the noise (the frame's
     * smoothest 5%, taken as noise alone), over the mean room between the darkest channel and the
     * airlight. Clear land and land under any haze read about 0.02 or more; a sky, under 0.01.
     */
    private fun structure(luma: Plane, raw: Plane, airMin: Float): Plane {
        val n = luma.size
        val small = Raster.boxBlur(luma, 1)
        val large = Raster.boxBlur(luma, 3)
        val band = Raster.boxBlur(Plane(luma.width, luma.height, FloatArray(n) { abs(small.values[it] - large.values[it]) }), 4)
        val noise = band.values.copyOf().also { it.sort() }[((n - 1) * 0.05f).toInt()]
        val room = Raster.boxBlur(Plane(luma.width, luma.height, FloatArray(n) { max(airMin - raw.values[it], DEHAZE_ROOM_MIN) }), 4)
        return Plane(luma.width, luma.height, FloatArray(n) {
            val b = band.values[it]
            kotlin.math.sqrt(max(0f, b * b - noise * noise)) / room.values[it]
        })
    }

    /**
     * The share of the variance of [v]'s first [m] values that the least-squares plane over
     * ([x], [y]) explains (R²): 1 for a straight gradient, near 0 for texture. 0 for a flat tile.
     */
    internal fun planeShare(v: FloatArray, x: FloatArray, y: FloatArray, m: Int): Float {
        if (m < 3) return 0f
        var sx = 0.0; var sy = 0.0; var sv = 0.0
        for (i in 0 until m) { sx += x[i]; sy += y[i]; sv += v[i] }
        val mx = sx / m; val my = sy / m; val mv = sv / m
        var xx = 0.0; var yy = 0.0; var xy = 0.0; var xv = 0.0; var yv = 0.0; var vv = 0.0
        for (i in 0 until m) {
            val dx = x[i] - mx; val dy = y[i] - my; val dv = v[i] - mv
            xx += dx * dx; yy += dy * dy; xy += dx * dy; xv += dx * dv; yv += dy * dv; vv += dv * dv
        }
        if (vv < 1e-12) return 0f
        val det = xx * yy - xy * xy
        if (det <= 1e-9 * (xx * yy + 1e-12)) return 0f
        val cx = (xv * yy - yv * xy) / det
        val cy = (yv * xx - xv * xy) / det
        return ((cx * xv + cy * yv) / vv).toFloat().coerceIn(0f, 1f)
    }

    /** The value at share [p] of a histogram of [total] counts over 0..1. */
    private fun percentileOf(hist: IntArray, total: Int, p: Float): Float {
        if (total <= 0) return 0f
        val target = ((total - 1) * p).toInt()
        var acc = 0
        for (q in hist.indices) {
            acc += hist[q]
            if (acc > target) return q / (hist.size - 1f)
        }
        return 1f
    }

    /** The floor per region on the haze grid (guided coefficients) and the evidence that it is haze. */
    internal class RegionVeil(val veilA: Plane, val veilB: Plane, val evidence: Plane, val landFloor: Float)

    /**
     * The haze floor per region (1.23.28, supervisor's review of 1.23.27): the 2nd percentile of
     * the dark channel [dark] over the sky-free cells of tiles of max(32 px, short side / 16), with
     * its evidence: how much the darkest channel [raw] spreads there (90th less 2nd percentile)
     * against the room left below the airlight. Haze scales a scene's darks and lights toward the
     * airlight together, so that ratio does not change with how hazy a region is: a textured
     * scene keeps it under any haze, while a pale wall, flat fog over water or a field, or a grey
     * sky reads near 0, and there the photo's own floor [global] is used. A raised floor smaller
     * than the opening is a surface, not haze. A sky tile takes the floor and evidence of the
     * nearest land below it, so the floor at the skyline is the horizon's. The floor is fitted to
     * [guide] with the guided filter and kept as its coefficients, so each full-size pixel reads
     * A·Y + B.
     */
    private fun localVeil(guide: Plane, raw: Plane, top: Plane, dark: Plane, sky: Plane, global: Float, airMin: Float, factor: Int, geometry: AdjustGeometry): RegionVeil {
        val w = guide.width
        val h = guide.height
        val short = min(geometry.photoWidth, geometry.photoHeight) * geometry.frame.scale
        val tile = max(2, (max(DEHAZE_TILE_MIN_PX, short / DEHAZE_TILES) / factor).roundToInt())
        // A part tile at the right or bottom edge joins the one before it: a strip one or two cells
        // wide (whose last cell averages fewer photo pixels, so is noisier) read as texture there.
        val tx = max(1, w / tile)
        val ty = max(1, h / tile)
        fun xEnd(k: Int) = if (k == tx - 1) w else (k + 1) * tile
        fun yEnd(j: Int) = if (j == ty - 1) h else (j + 1) * tile
        val floors = FloatArray(tx * ty) { Float.NaN }
        val spread = FloatArray(tx * ty) { Float.NaN }
        val bins = DEHAZE_BINS
        val hist = Array(tx * ty) { IntArray(bins) }
        val buf = FloatArray(4 * tile * tile)
        val rbuf = FloatArray(4 * tile * tile)
        val cbuf = FloatArray(4 * tile * tile)
        val xbuf = FloatArray(4 * tile * tile)
        val ybuf = FloatArray(4 * tile * tile)
        val own = FloatArray(tx * ty)
        // Per tile, before the photo's noise is known: the darkest channel's spread and room
        // (linear), its colour spread, its level and its own noise (from neighbouring cells).
        val tileSpread = FloatArray(tx * ty)
        val tileRoom = FloatArray(tx * ty)
        val tileColour = FloatArray(tx * ty)
        val tileLevel = FloatArray(tx * ty) { Float.NaN }
        val tileNoise = FloatArray(tx * ty)
        val dbuf = FloatArray(8 * tile * tile)
        // The spread is judged in linear light, where haze scales a region's darkest channel toward
        // the airlight's: with I = tJ + A(1 - t), (p90 - p2) / (A - p2) = (J90 - J2) / (A - J2)
        // whatever t is (supervisor, 1.23.28). In sRGB the same land read 0.5 clear and 0.23 under
        // t 0.4, so hazier land had less evidence, the wrong way round.
        val airLin = ColorMath.toLinear(airMin)
        for (j in 0 until ty) for (k in 0 until tx) {
            var m = 0
            var all = 0
            val hh = hist[j * tx + k]
            for (y in j * tile until yEnd(j)) for (x in k * tile until xEnd(k)) {
                all++
                val i = y * w + x
                if (sky.values[i] >= 0.5f) continue
                buf[m] = dark.values[i]
                rbuf[m] = raw.values[i]
                xbuf[m] = (x - k * tile).toFloat()
                ybuf[m] = (y - j * tile).toFloat()
                val rl = ColorMath.toLinear(raw.values[i])
                cbuf[m] = (ColorMath.toLinear(top.values[i]) - rl) / max(airLin - rl, DEHAZE_ROOM_MIN)
                m++
                hh[(raw.values[i].coerceIn(0f, 1f) * (bins - 1)).roundToInt()]++
            }
            if (m < DEHAZE_LAND_SHARE * all || m < 4) {
                hh.fill(0)
                continue
            }
            val planar = planeShare(rbuf, xbuf, ybuf, m)
            // The tile's noise: neighbouring cells of the darkest channel differ by noise alone on a
            // flat surface (median |difference| x 1.05 is the standard deviation of one cell).
            var nd = 0
            for (y in j * tile until yEnd(j)) for (x in k * tile until xEnd(k)) {
                val i = y * w + x
                if (sky.values[i] >= 0.5f) continue
                val v = ColorMath.toLinear(raw.values[i])
                if (x + 1 < xEnd(k) && sky.values[i + 1] < 0.5f) dbuf[nd++] = abs(ColorMath.toLinear(raw.values[i + 1]) - v)
                if (y + 1 < yEnd(j) && sky.values[i + w] < 0.5f) dbuf[nd++] = abs(ColorMath.toLinear(raw.values[i + w]) - v)
            }
            java.util.Arrays.sort(buf, 0, m)
            java.util.Arrays.sort(rbuf, 0, m)
            java.util.Arrays.sort(cbuf, 0, m)
            val ti = j * tx + k
            floors[ti] = buf[((m - 1) * DEHAZE_FLOOR_PERCENTILE).toInt()]
            val lo = ColorMath.toLinear(rbuf[((m - 1) * DEHAZE_FLOOR_PERCENTILE).toInt()])
            // A tile that is one straight gradient (a grey ramp, a lit wall, a smooth sky running
            // into the land) has no texture of its own: its floor is only where the gradient ends.
            tileSpread[ti] = (ColorMath.toLinear(rbuf[((m - 1) * DEHAZE_SPREAD_PERCENTILE).toInt()]) - lo) *
                ColorMath.smoothstep(DEHAZE_PLANE_HIGH, DEHAZE_PLANE_LOW, planar)
            tileRoom[ti] = max(airLin - lo, DEHAZE_ROOM_MIN)
            // Colour counts as structure too: haze pulls a coloured patch toward the airlight but
            // keeps its channels' spread against the room below the airlight, as it keeps texture.
            tileColour[ti] = cbuf[(m - 1) / 2]
            tileLevel[ti] = rbuf[(m - 1) / 2]
            if (nd > 0) {
                java.util.Arrays.sort(dbuf, 0, nd)
                tileNoise[ti] = DEHAZE_MAD_SIGMA * dbuf[(nd - 1) / 2]
            }
        }
        // What noise alone spreads (1.23.28, edge rim): on a flat wall near the airlight the room
        // below it is small, and a +-2% grain read as texture there (spread 0.36 against a room of
        // 0.05: full evidence on a blank surface). The photo's noise at a tile's level is the
        // lower tenth of its tiles' own at that level (texture only raises a tile's), and it comes
        // off the spread in quadrature: a Gaussian's 2nd to 90th percentile spans 3.3 sigma (4.2 with
        // margin), and the median channel spread of three about 1.6 sigma (2.0).
        val noiseAt = noiseByLevel(tileLevel, tileNoise)
        for (ti in 0 until tx * ty) {
            if (tileLevel[ti].isNaN()) continue
            val sigma = noiseAt[levelBin(tileLevel[ti])]
            val texture = sqrt(max(0f, tileSpread[ti] * tileSpread[ti] - (DEHAZE_NOISE_SPREAD * sigma).pow(2))) / tileRoom[ti]
            val colour = sqrt(max(0f, tileColour[ti] * tileColour[ti] - (DEHAZE_NOISE_COLOUR * sigma / tileRoom[ti]).pow(2)))
            own[ti] = max(texture, colour)
        }
        // The spread is read over the opening's window, the size haze is judged at: a single tile
        // of a textured scene can be one flat patch.
        val open = max(1, (DEHAZE_OPEN_SHARE * DEHAZE_TILES).roundToInt())
        val window = IntArray(bins)
        for (j in 0 until ty) for (k in 0 until tx) {
            if (floors[j * tx + k].isNaN()) continue
            window.fill(0)
            var total = 0
            for (jj in max(0, j - open)..min(ty - 1, j + open)) for (kk in max(0, k - open)..min(tx - 1, k + open)) {
                val hh = hist[jj * tx + kk]
                for (q in 0 until bins) { window[q] += hh[q]; total += hh[q] }
            }
            // Percentiles pass through the sRGB curve unchanged, so the histogram (perceptual) is read
            // back in linear light, where haze keeps the ratio (see above).
            val lo = ColorMath.toLinear(percentileOf(window, total, DEHAZE_FLOOR_PERCENTILE))
            val hi = ColorMath.toLinear(percentileOf(window, total, DEHAZE_SPREAD_PERCENTILE))
            // Both must hold: the region is textured at the opening's size, and this tile itself has
            // texture or colour (a flat grey or white surface inside a textured scene has neither).
            spread[j * tx + k] = min((hi - lo) / max(airLin - lo, DEHAZE_ROOM_MIN), own[j * tx + k])
        }
        // A tile's floor counts only as far as its own evidence goes: where the tile has no texture
        // of its own (a grey ramp, a wall, a blank patch) its floor is the surface, not the haze,
        // so it takes the floor its textured neighbours read (their evidence-weighted mean over the
        // opening's window), falling back to the photo's floor where none has evidence.
        val trust = FloatArray(tx * ty) { if (floors[it].isNaN()) 0f else ColorMath.smoothstep(DEHAZE_TEXTURE_LOW, DEHAZE_TEXTURE_HIGH, spread[it]) }
        val measured = floors.copyOf()
        for (j in 0 until ty) for (k in 0 until tx) {
            val i = j * tx + k
            if (measured[i].isNaN() || trust[i] >= 1f) continue
            var sw = 0f
            var sf = 0f
            for (jj in max(0, j - open)..min(ty - 1, j + open)) for (kk in max(0, k - open)..min(tx - 1, k + open)) {
                val o = jj * tx + kk
                if (o == i || trust[o] <= 0f) continue
                sw += trust[o]
                sf += trust[o] * measured[o]
            }
            val near = if (sw > 0f) sf / sw else global
            floors[i] = trust[i] * measured[i] + (1f - trust[i]) * near
        }
        val landFloor = floors.filter { !it.isNaN() }.maxOrNull() ?: global
        // Sky tiles take the land below them, the haze still thickening toward the horizon by the
        // step the land's top two tiles show (so the land's top tile reads as part of a ramp, not
        // a plateau, below); a column of sky alone takes the photo's own floor.
        for (k in 0 until tx) {
            var below = Float.NaN
            var step = 0f
            var belowSpread = 0f
            for (j in ty - 1 downTo 0) {
                val i = j * tx + k
                if (floors[i].isNaN()) {
                    floors[i] = if (below.isNaN()) global else min(below + step, airMin)
                    if (!below.isNaN()) below = floors[i]
                    spread[i] = if (below.isNaN()) 0f else belowSpread
                } else {
                    step = if (below.isNaN() || j == ty - 1 || floors[i + tx].isNaN()) 0f else max(0f, floors[i] - floors[i + tx])
                    below = floors[i]
                    belowSpread = spread[i]
                }
            }
        }
        // Haze thickening toward the top keeps its thickest rows (see [opening]); a pale surface the
        // opening keeps is held back by the evidence, which needs texture or colour in its own tile.
        val floorPlane = centred(opening(Plane(tx, ty, floors), open, global))
        val evidenceTiles = Plane(tx, ty, FloatArray(tx * ty) { ColorMath.smoothstep(DEHAZE_TEXTURE_LOW, DEHAZE_TEXTURE_HIGH, spread[it]) })
        val evidencePlane = Raster.boxBlur(evidenceTiles, 1)
        val cells = FloatArray(w * h)
        val evidence = FloatArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val gx = (x + 0.5f) / tile - 0.5f
            val gy = (y + 0.5f) / tile - 0.5f
            val e = evidencePlane.sample(gx, gy).coerceIn(0f, 1f)
            evidence[i] = e
            // The floor as measured: the kernel weighs it by the evidence (the old curve by the
            // evidence-weighted floor, the physical model by its share of the result), so a flat
            // pale surface clears nothing while hazy land is read at its full floor.
            cells[i] = floorPlane.sample(gx, gy)
        }
        val (a, b) = guidedCoefficients(guide, Plane(w, h, cells), tile, DEHAZE_VEIL_EPS)
        return RegionVeil(a, b, Plane(w, h, evidence), landFloor)
    }

    /** One of [DEHAZE_NOISE_BINS] equal slices of perceptual level 0..1. */
    private fun levelBin(level: Float): Int = (level.coerceIn(0f, 1f) * DEHAZE_NOISE_BINS).toInt().coerceAtMost(DEHAZE_NOISE_BINS - 1)

    /**
     * The photo's noise (linear standard deviation of one analysis cell) by level: the
     * lower tenth of the tiles' own noise [noise] in each slice of their median level [level] (NaN:
     * no land). An empty slice takes the nearest filled one; with none at all, 0.
     */
    private fun noiseByLevel(level: FloatArray, noise: FloatArray): FloatArray {
        val slices = Array(DEHAZE_NOISE_BINS) { ArrayList<Float>() }
        for (i in level.indices) if (!level[i].isNaN()) slices[levelBin(level[i])].add(noise[i])
        val out = FloatArray(DEHAZE_NOISE_BINS) { Float.NaN }
        for (b in slices.indices) if (slices[b].isNotEmpty()) {
            val sorted = slices[b].sorted()
            out[b] = sorted[((sorted.size - 1) * DEHAZE_NOISE_QUANTILE).toInt()]
        }
        for (b in out.indices) if (out[b].isNaN()) {
            var best = Float.NaN
            for (d in 1 until DEHAZE_NOISE_BINS) {
                val lo = b - d
                val hi = b + d
                if (lo >= 0 && !out[lo].isNaN()) { best = out[lo]; break }
                if (hi < DEHAZE_NOISE_BINS && !out[hi].isNaN()) { best = out[hi]; break }
            }
            out[b] = if (best.isNaN()) 0f else best
        }
        return out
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
                        Precomputed(
                            detail = sharpenDetail(v, plan.noise ?: NoiseProfile.of(image)),
                            localMin = Raster.minFilter(v, 1),
                            localMax = Raster.maxFilter(v, 1),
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
