package com.presetcam.domain.raw

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * PresetCam's own RAW developer (spec B-08, first stage), for the DNGs Android writes:
 *
 * 1. Black subtraction and normalisation to 0..1 per CFA position.
 * 2. White balance from the camera's AsShotNeutral, applied to the mosaic before demosaicing
 *    (so the demosaic interpolates balanced, smoother colour differences).
 * 3. Demosaic: Malvar-He-Cutler 5×5 gradient-corrected linear interpolation (ICASSP 2004) for any
 *    2×2 Bayer layout. RCD, for less zipper and false colour at export, is the planned next step.
 * 4. Camera → XYZ (D50) with the DNG ForwardMatrix, or the inverse ColorMatrix plus Bradford
 *    adaptation, both interpolated between the two calibrations by the scene's colour temperature.
 * 5. XYZ (D50) → linear sRGB (D65, Bradford-adapted).
 * 6. Exposure (BaselineExposure plus the caller's), a soft highlight shoulder instead of a hard
 *    clip, and the sRGB transfer curve.
 *
 * Before demosaicing, hot photosites are removed and the lens shading the camera wrote (OpcodeList2
 * GainMaps) is applied; chroma noise is reduced edge-aware at half resolution (see [RawDenoise]).
 *
 * Pure Kotlin, so it is unit tested.
 */
object RawDevelop {
    /** Development choices; the defaults are the camera's own white balance and exposure. */
    data class Settings(
        /** Stops added on top of the DNG's BaselineExposure. */
        val exposureEv: Double = 0.0,
        /** Where the highlight shoulder starts (linear, 0..1); 1 = hard clip. */
        val shoulder: Double = 0.8,
        /** White balance as camera-space neutral; null = the camera's AsShotNeutral. */
        val neutral: DoubleArray? = null,
        /**
         * Base tone curve strength in stops of shadow lift (see [baseCurve]); used only for DNGs that
         * carry no BaselineExposure, which is what Android's DngCreator writes. 0 turns it off.
         */
        val baseCurveStops: Double = DEFAULT_BASE_CURVE_STOPS,
        /** Black toe of the base curve (see [toe]); 0 turns it off. Used with the base curve only. */
        val toe: Double = DEFAULT_TOE,
        /** Apply the lens shading the file carries (OpcodeList2 GainMaps). */
        val lensShading: Boolean = true,
        /** Remove hot photosites and reduce chroma noise, as the camera's own pipeline does. */
        val denoise: Boolean = true,
        /** Darken a bright sky and lift a shadowed subject by area (see [LocalTone]). */
        val localTone: Boolean = true,
        /** Colour saturation; null picks it from the photo's noise (see [saturationFor]). */
        val saturation: Float? = null,
        /** Capture sharpening amount (see [RawSharpen]); 0 turns it off. Lowered for noisy photos. */
        val sharpen: Float = RawSharpen.DEFAULT_AMOUNT,
        /** Local contrast at the 4 to 80 pixel scale (see [RawClarity]); 0 = off. */
        val clarity: Float = RawClarity.DEFAULT_AMOUNT,
        /** Set the darkest sliver to black where haze left it grey (see [RawClarity]). */
        val blackPoint: Boolean = true,
        /** How far the photo's middle moves toward middle grey (see [RawExposure]); 0 = off. */
        val balance: Float = RawExposure.SHARE,
        /** Phone-style colour: bluer skies, richer greens (see [RawLook]); 0 = off. */
        val look: Float = RawLook.DEFAULT_AMOUNT,
        /**
         * How many frames' worth of light were averaged into the file ([RawMerge.Result.effectiveFrames];
         * 1 = a single RAW): the camera's noise model divided by it is the most noise the photo can
         * hold (see [RawDenoise.of]). 0 turns that ceiling off.
         */
        val effectiveFrames: Double = 1.0,
    )

    /**
     * Default base curve: the camera's JPEG renders mid-tones about 1 EV brighter than plain linear
     * sRGB (D19: this developer was 0.55 EV darker in encoded values, mean 82 against the camera's
     * 120, about 1.1 EV in linear light). 1.4 stops of shadow lift is +1.0 EV at middle grey and
     * +1.2 EV at the measured mean, with white staying white.
     */
    const val DEFAULT_BASE_CURVE_STOPS: Double = 1.4

    /**
     * A brightening tone curve in linear light with slope 2^[stops] at black that still maps white to
     * white: kx / (1 + (k - 1)x). No hard clip, so highlights roll into white instead of blowing out.
     */
    internal fun baseCurve(x: Double, stops: Double): Double {
        if (stops <= 0.0 || x <= 0.0) return x
        val k = 2.0.pow(stops)
        return x * k / (1.0 + x * (k - 1.0))
    }

    /**
     * Default black toe. The base curve alone lifts black, so RAWs came out grey and hazy next to the
     * camera's photo: the darkest 5% sat at L* 31 against 21 on a backlit desert and at 15 against
     * 2 in a dim museum. The toe gives back deep blacks and a little mid-tone contrast.
     */
    const val DEFAULT_TOE: Double = 0.04

    /**
     * A toe in linear light: x²(1 + a) / (x + a). Slope 0 at black, white stays white, and
     * contrast rises through the shadows; middle grey drops about a quarter of a stop at a = 0.04.
     */
    internal fun toe(x: Double, a: Double): Double {
        if (a <= 0.0 || x <= 0.0) return max(0.0, x)
        return x * x * (1.0 + a) / (x + a)
    }

    /** A developed image: [argb] is upright (EXIF orientation applied), row by row. */
    class Result(val argb: IntArray, val width: Int, val height: Int)

    // ---- Matrices -------------------------------------------------------------------------

    /** XYZ (D50) → linear sRGB (D65), Bradford-adapted (Lindbloom). */
    private val XYZ_D50_TO_SRGB = doubleArrayOf(
        3.1338561, -1.6168667, -0.4906146,
        -0.9787684, 1.9161415, 0.0334540,
        0.0719453, -0.2289914, 1.4052427,
    )
    private val BRADFORD = doubleArrayOf(0.8951, 0.2664, -0.1614, -0.7502, 1.7135, 0.0367, 0.0389, -0.0685, 1.0296)
    private val D50 = doubleArrayOf(0.96422, 1.0, 0.82521)

    internal fun mul(a: DoubleArray, b: DoubleArray): DoubleArray = DoubleArray(9) { i ->
        val r = i / 3
        val c = i % 3
        a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c]
    }

    internal fun apply(m: DoubleArray, v: DoubleArray): DoubleArray = doubleArrayOf(
        m[0] * v[0] + m[1] * v[1] + m[2] * v[2],
        m[3] * v[0] + m[4] * v[1] + m[5] * v[2],
        m[6] * v[0] + m[7] * v[1] + m[8] * v[2],
    )

    internal fun invert(m: DoubleArray): DoubleArray? {
        val det = m[0] * (m[4] * m[8] - m[5] * m[7]) - m[1] * (m[3] * m[8] - m[5] * m[6]) + m[2] * (m[3] * m[7] - m[4] * m[6])
        if (kotlin.math.abs(det) < 1e-12) return null
        val d = 1.0 / det
        return doubleArrayOf(
            (m[4] * m[8] - m[5] * m[7]) * d, (m[2] * m[7] - m[1] * m[8]) * d, (m[1] * m[5] - m[2] * m[4]) * d,
            (m[5] * m[6] - m[3] * m[8]) * d, (m[0] * m[8] - m[2] * m[6]) * d, (m[2] * m[3] - m[0] * m[5]) * d,
            (m[3] * m[7] - m[4] * m[6]) * d, (m[1] * m[6] - m[0] * m[7]) * d, (m[0] * m[4] - m[1] * m[3]) * d,
        )
    }

    private fun diag(a: Double, b: Double, c: Double) = doubleArrayOf(a, 0.0, 0.0, 0.0, b, 0.0, 0.0, 0.0, c)

    /** Bradford adaptation from white [src] (XYZ) to D50. */
    internal fun bradfordToD50(src: DoubleArray): DoubleArray {
        val s = apply(BRADFORD, src)
        val d = apply(BRADFORD, D50)
        val inv = invert(BRADFORD) ?: return diag(1.0, 1.0, 1.0)
        return mul(inv, mul(diag(d[0] / s[0], d[1] / s[1], d[2] / s[2]), BRADFORD))
    }

    private fun lerp(a: DoubleArray, b: DoubleArray, t: Double) = DoubleArray(9) { a[it] + (b[it] - a[it]) * t }

    /** McCamy's approximation of the colour temperature of chromaticity (x, y). */
    internal fun cctOf(xyz: DoubleArray): Double {
        val sum = xyz[0] + xyz[1] + xyz[2]
        if (sum <= 0.0) return 5000.0
        val x = xyz[0] / sum
        val y = xyz[1] / sum
        val n = (x - 0.3320) / (0.1858 - y)
        return (449.0 * n * n * n + 3525.0 * n * n + 6823.3 * n + 5520.33).coerceIn(2000.0, 12000.0)
    }

    /** Weight of calibration 1 for a scene at [cct], interpolated in inverse temperature (DNG spec). */
    private fun weight1(cct: Double, t1: Double, t2: Double): Double {
        if (t1 == t2) return 1.0
        val w = (1.0 / cct - 1.0 / t2) / (1.0 / t1 - 1.0 / t2)
        return w.coerceIn(0.0, 1.0)
    }

    /**
     * The matrix taking white-balanced camera RGB (camera / neutral) to linear sRGB, or null when
     * the file carries no usable colour matrix.
     */
    fun cameraToSrgb(colour: DngColour, neutral: DoubleArray): DoubleArray? {
        val cm1 = colour.colorMatrix1 ?: return null
        val cm2 = colour.colorMatrix2
        val t1 = DngColour.temperatureOf(colour.illuminant1)
        val t2 = DngColour.temperatureOf(colour.illuminant2)
        val dual = cm2 != null && t1 != null && t2 != null
        // Find the scene temperature: the neutral's XYZ through the interpolated matrix, iterated.
        var w = 0.5
        var cm = cm1
        repeat(if (dual) 4 else 1) {
            cm = if (dual) lerp(cm1, cm2!!, 1.0 - w) else cm1
            val toXyz = invert(cm) ?: return null
            val white = apply(toXyz, neutral)
            if (dual) w = weight1(cctOf(white), t1!!, t2!!)
        }
        val forward = colour.forwardMatrix1?.let { f1 ->
            val f2 = colour.forwardMatrix2
            if (dual && f2 != null) lerp(f1, f2, 1.0 - w) else f1
        }
        val camToXyzD50 = if (forward != null) {
            // ForwardMatrix maps white-balanced camera colour straight to XYZ D50; DNG scales it so
            // the balanced neutral (1, 1, 1) lands on D50.
            forward
        } else {
            val toXyz = invert(cm) ?: return null
            val white = apply(toXyz, neutral)
            // Balanced camera (1,1,1) means camera = neutral, so fold the neutral back in.
            mul(mul(bradfordToD50(white), toXyz), diag(neutral[0], neutral[1], neutral[2]))
        }
        return mul(XYZ_D50_TO_SRGB, camToXyzD50)
    }

    // ---- Kelvin white balance (spec B-20) ---------------------------------------------------

    /** Chromaticity (x, y) of a black body at [kelvin] (Kim et al. cubic fit of the Planckian locus, 1667-25000 K). */
    internal fun planckianXy(kelvin: Double): DoubleArray {
        val t = kelvin.coerceIn(1667.0, 25000.0)
        val x = if (t <= 4000.0) {
            -0.2661239e9 / (t * t * t) - 0.2343589e6 / (t * t) + 0.8776956e3 / t + 0.179910
        } else {
            -3.0258469e9 / (t * t * t) + 2.1070379e6 / (t * t) + 0.2226347e3 / t + 0.240390
        }
        val y = when {
            t <= 2222.0 -> -1.1063814 * x * x * x - 1.34811020 * x * x + 2.18555832 * x - 0.20219683
            t <= 4000.0 -> -0.9549476 * x * x * x - 1.37418593 * x * x + 2.09137015 * x - 0.16748867
            else -> 3.0817580 * x * x * x - 5.87338670 * x * x + 3.75112997 * x - 0.37001483
        }
        return doubleArrayOf(x, y)
    }

    /**
     * The camera-space neutral for a light of [kelvin] with [tint] (−1 green … +1 magenta), for
     * [Settings.neutral]: the light's XYZ through the camera's ColorMatrix at that temperature,
     * normalised to green = 1. Null when the file has no colour matrix.
     */
    fun neutralFor(colour: DngColour, kelvin: Double, tint: Double = 0.0): DoubleArray? {
        val cm1 = colour.colorMatrix1 ?: return null
        val cm2 = colour.colorMatrix2
        val t1 = DngColour.temperatureOf(colour.illuminant1)
        val t2 = DngColour.temperatureOf(colour.illuminant2)
        val cm = if (cm2 != null && t1 != null && t2 != null) lerp(cm1, cm2, 1.0 - weight1(kelvin, t1, t2)) else cm1
        val (x, y) = planckianXy(kelvin).let { it[0] to it[1] }
        val xyz = doubleArrayOf(x / y, 1.0, (1.0 - x - y) / y)
        val n = apply(cm, xyz)
        if (n.any { it <= 0.0 } || n[1] <= 0.0) return null
        val g = n[1]
        // More magenta = less green in the picture = a greener light assumed for the neutral.
        return doubleArrayOf(n[0] / g, (1.0 + tint * TINT_SCALE), n[2] / g)
    }

    private const val TINT_SCALE: Double = 0.15

    // ---- Demosaic -------------------------------------------------------------------------

    private fun reflect(i: Int, n: Int): Int = when {
        i < 0 -> -i
        i >= n -> 2 * (n - 1) - i
        else -> i
    }

    /**
     * Malvar-He-Cutler demosaic of one pixel of the balanced mosaic [m] (w×h, values 0..1+),
     * written to [out] as camera R, G, B. [cfa] is the 2×2 layout, row by row.
     */
    internal fun demosaicPixel(m: FloatArray, w: Int, h: Int, cfa: IntArray, x: Int, y: Int, out: FloatArray) {
        fun p(dx: Int, dy: Int): Float = m[reflect(y + dy, h) * w + reflect(x + dx, w)]
        val colour = cfa[(y and 1) * 2 + (x and 1)]
        val c = p(0, 0)
        out[colour] = c
        if (colour == 1) {
            // Green photosite: which colour sits left and right of it decides the kernels.
            val rowColour = cfa[(y and 1) * 2 + ((x + 1) and 1)]
            val colColour = 2 - rowColour
            val rowEst = (5f * c + 4f * (p(-1, 0) + p(1, 0)) - (p(-2, 0) + p(2, 0)) - (p(-1, -1) + p(1, -1) + p(-1, 1) + p(1, 1)) +
                0.5f * (p(0, -2) + p(0, 2))) / 8f
            val colEst = (5f * c + 4f * (p(0, -1) + p(0, 1)) - (p(0, -2) + p(0, 2)) - (p(-1, -1) + p(1, -1) + p(-1, 1) + p(1, 1)) +
                0.5f * (p(-2, 0) + p(2, 0))) / 8f
            out[rowColour] = rowEst
            out[colColour] = colEst
        } else {
            val other = 2 - colour
            out[1] = (4f * c + 2f * (p(-1, 0) + p(1, 0) + p(0, -1) + p(0, 1)) - (p(-2, 0) + p(2, 0) + p(0, -2) + p(0, 2))) / 8f
            out[other] = (6f * c + 2f * (p(-1, -1) + p(1, -1) + p(-1, 1) + p(1, 1)) - 1.5f * (p(-2, 0) + p(2, 0) + p(0, -2) + p(0, 2))) / 8f
        }
    }

    /**
     * How close the photosites around (x, y) came to the sensor's white, as a share of it (before
     * lens shading lift): the highest of the 5×5 block of the balanced [m], times each photosite's
     * own [neutral]. The demosaic reads this far, so a clipped photosite here can bend the colour
     * of (x, y) even when the interpolated values stay under their clip.
     */
    internal fun clipAround(m: FloatArray, w: Int, h: Int, cfa: IntArray, neutral: FloatArray, x: Int, y: Int): Float {
        var top = 0f
        for (dy in -2..2) {
            val yy = reflect(y + dy, h)
            val row = yy * w
            val k0 = (yy and 1) * 2
            for (dx in -2..2) {
                val xx = reflect(x + dx, w)
                val v = m[row + xx] * neutral[cfa[k0 + (xx and 1)]]
                if (v > top) top = v
            }
        }
        return top
    }

    // ---- Tone -----------------------------------------------------------------------------

    /** A soft shoulder from [start] towards 1, so highlights roll off instead of clipping flat. */
    internal fun shoulder(v: Double, start: Double): Double {
        if (v <= start || start >= 1.0) return v.coerceAtMost(1.0)
        val range = 1.0 - start
        return start + range * (1.0 - exp(-(v - start) / range))
    }

    internal fun srgbEncode(v: Double): Double = if (v <= 0.0031308) 12.92 * v else 1.055 * v.pow(1.0 / 2.4) - 0.055

    // ---- Develop --------------------------------------------------------------------------

    /** Share of a channel's clip level from which highlights start going to white. */
    private const val CLIP_KNEE: Float = 0.95f

    /** Develops [dng] to upright 8-bit ARGB; null when it carries no usable colour data. */
    fun develop(dng: RawDng, settings: Settings = Settings()): Result? {
        val p = prepare(dng, settings) ?: return null
        val mosaic = p.mosaic
        val w = p.width
        val h = p.height
        val cfa = p.cfa
        val denoise = p.denoise
        val chroma = denoise?.chroma(mosaic, w, h, cfa, p.neutral)
        return finish(p, settings, w, h) { x, y, px ->
            demosaicPixel(mosaic, w, h, cfa, x, y, px)
            if (chroma != null) denoise.chromaAt(chroma, x, y, px)
        }
    }

    /** One pixel of camera RGB (balanced, linear, 1 = the sensor's white) at output (x, y). */
    internal fun interface PixelSource {
        fun read(x: Int, y: Int, out: FloatArray)
    }

    /**
     * A DNG's mosaic made ready to demosaic or merge: (raw - black) / (white - black), hot photosites
     * removed, smoothed ([smooth], the camera's own photosite noise reduction), lens shading applied
     * and balanced (each photosite divided by its colour's [neutral]).
     */
    internal class Prepared(
        val dng: RawDng,
        val width: Int,
        val height: Int,
        val cfa: IntArray,
        val neutral: DoubleArray,
        val toSrgb: DoubleArray,
        val mosaic: FloatArray,
        val denoise: RawDenoise?,
        val shading: List<GainMap>,
    )

    /**
     * [dng]'s mosaic as [Prepared]; null when it carries no usable colour data. [neutral] overrides the
     * white balance (a burst is balanced with its reference's). [smooth] false keeps every photosite's
     * own value, as a super-resolution merge needs: smoothing first would blur away the very aliasing
     * the merge turns back into detail.
     */
    internal fun prepare(dng: RawDng, settings: Settings, neutral: DoubleArray? = null, smooth: Boolean = true): Prepared? {
        val colour = dng.colour
        val balance = neutral ?: settings.neutral ?: colour.asShotNeutral ?: doubleArrayOf(1.0, 1.0, 1.0)
        val toSrgb = cameraToSrgb(colour, balance) ?: return null
        val w = dng.width
        val h = dng.height
        val raw = dng.pixels()
        val blacks = FloatArray(4) { dng.blackLevels.getOrElse(it) { dng.blackLevels.firstOrNull() ?: 0f } }
        // Normalised mosaic, (raw − black) / (white − black), cleaned of hot photosites, shading
        // corrected, then balanced: divided by the neutral of its colour.
        val mosaic = FloatArray(w * h)
        val span = FloatArray(4) { k -> 1f / max(1f, dng.whiteLevel - blacks[k]) }
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val k = (y and 1) * 2 + (x and 1)
                // Not clamped at black: the noise around black averages out to the true dark level,
                // while clamping it lifts dark areas and tints them (red and blue are amplified by
                // white balance more than green, so night shadows went purple).
                mosaic[row + x] = ((raw[row + x].toInt() and 0xFFFF) - blacks[k]) * span[k]
            }
        }
        val denoise = if (settings.denoise) RawDenoise.of(mosaic, w, h, colour.cfa, dng.noiseProfile, settings.effectiveFrames) else null
        denoise?.removeHotPixels(mosaic, w, h)
        if (smooth) denoise?.smoothPhotosites(mosaic, w, h, colour.cfa)
        val shading = if (settings.lensShading) dng.gainMaps else emptyList()
        if (shading.isNotEmpty()) GainMap.applyTo(shading, mosaic, w, h)
        val inv = FloatArray(4) { k -> (1.0 / balance[colour.cfa[k]]).toFloat() }
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) mosaic[row + x] *= inv[(y and 1) * 2 + (x and 1)]
        }
        return Prepared(dng, w, h, colour.cfa, balance, toSrgb, mosaic, denoise, shading)
    }

    /**
     * Tone, colour and finish of [p] into an [outW] x [outH] photo whose camera RGB comes from
     * [source]: the demosaic for a plain develop, or a super-resolution merge at a finer grid. What
     * reads the neighbourhood of a pixel (clip guard, local tone) reads the reference's own mosaic at
     * the matching place, so the finish is the same at any size.
     */
    internal fun finish(p: Prepared, settings: Settings, outW: Int, outH: Int, source: PixelSource): Result {
        val colour = p.dng.colour
        val neutral = p.neutral
        val toSrgb = p.toSrgb
        val mosaic = p.mosaic
        val denoise = p.denoise
        val shading = p.shading
        val sw = p.width
        val sh = p.height
        val w = outW
        val h = outH
        // Output pixel -> reference photosite, for the reads of the reference's own mosaic.
        val fx = sw.toFloat() / w
        val fy = sh.toFloat() / h
        val native = w == sw && h == sh
        // Where shading lifted a photosite, its clip level rose with it.
        val shadingAt = shading.firstOrNull()
        val dv = 1.0 / max(1, h - 1)
        val du = 1.0 / max(1, w - 1)
        // Each balanced channel clips where its photosites reached the sensor's white: 1 / neutral.
        val clip = FloatArray(3) { c -> (1.0 / neutral[c].coerceAtLeast(1e-6)).toFloat() }
        val neutral32 = FloatArray(3) { c -> neutral[c].toFloat() }
        val gain = 2.0.pow(colour.baselineExposure + settings.exposureEv)
        // A DNG with its own BaselineExposure already says how bright it should render.
        val curveStops = if (colour.baselineExposure == 0.0) settings.baseCurveStops else 0.0
        val px = FloatArray(3)
        val argb = IntArray(w * h)
        val m = toSrgb.map { it.toFloat() }.toFloatArray()
        val tone = if (settings.localTone) LocalTone.plan(mosaic, sw, sh, colour.cfa, m, gain) else null
        val relNoise = (denoise ?: RawDenoise.of(mosaic, sw, sh, colour.cfa, p.dng.noiseProfile, settings.effectiveFrames)).sigma(MID_GREY) / MID_GREY
        val sat = (settings.saturation ?: saturationFor(relNoise)).toDouble()
        // Linear rows are kept three at a time, so the tone curve can follow each pixel's
        // neighbourhood (see [curveBase]).
        val lin = Array(3) { FloatArray(3 * w) }
        val lum = Array(3) { FloatArray(w) }
        val smoothing = curveSmoothingFor(relNoise).toDouble()
        fun linearRow(y: Int) {
            val out = lin[y % 3]
            val ly = lum[y % 3]
            val my = if (native) y else min(sh - 1, (y * fy).toInt())
            for (x in 0 until w) {
                source.read(x, y, px)
                val mx = if (native) x else min(sw - 1, (x * fx).toInt())
                // Near a channel's clip, pull the colour towards white at the brightest channel, so
                // blown highlights go white instead of magenta or cyan. The photosites the demosaic
                // read count too: their edge otherwise left pink and green dots around blown lights.
                val lift = shadingAt?.gainAt(y * dv, x * du) ?: 1f
                val nearClip = max(max(px[0] / clip[0], max(px[1] / clip[1], px[2] / clip[2])), clipAround(mosaic, sw, sh, colour.cfa, neutral32, mx, my)) / lift
                if (nearClip > CLIP_KNEE) {
                    val t = min(1f, (nearClip - CLIP_KNEE) / (1f - CLIP_KNEE))
                    val peak = max(px[0], max(px[1], px[2]))
                    for (c in 0 until 3) px[c] = px[c] + (peak - px[c]) * t
                }
                var r = (m[0] * px[0] + m[1] * px[1] + m[2] * px[2]) * gain
                var g = (m[3] * px[0] + m[4] * px[1] + m[5] * px[2]) * gain
                var b = (m[6] * px[0] + m[7] * px[1] + m[8] * px[2]) * gain
                // Noise near black pushes one channel below zero; clipping it alone would leave the
                // others as a coloured dot, so pull the colour toward grey until nothing is negative.
                val low = min(r, min(g, b))
                if (low < 0.0) {
                    val l = 0.2126 * r + 0.7152 * g + 0.0722 * b
                    if (l <= 0.0) { r = 0.0; g = 0.0; b = 0.0 } else {
                        val k = l / (l - low)
                        r = l + (r - l) * k
                        g = l + (g - l) * k
                        b = l + (b - l) * k
                    }
                }
                if (tone != null) {
                    val t = tone.gainAt(mx, my, 0.2126 * r + 0.7152 * g + 0.0722 * b)
                    r *= t
                    g *= t
                    b *= t
                }
                out[3 * x] = r.toFloat()
                out[3 * x + 1] = g.toFloat()
                out[3 * x + 2] = b.toFloat()
                ly[x] = (0.2126 * r + 0.7152 * g + 0.0722 * b).toFloat()
            }
        }
        fun finishRow(y: Int) {
            val src = lin[y % 3]
            val up = lum[max(0, y - 1) % 3]
            val mid = lum[y % 3]
            val down = lum[min(h - 1, y + 1) % 3]
            for (x in 0 until w) {
                var r = src[3 * x].toDouble()
                var g = src[3 * x + 1].toDouble()
                var b = src[3 * x + 2].toDouble()
                if (curveStops > 0.0) {
                    // On luminance, so colour keeps its ratios.
                    val own = mid[x].toDouble()
                    if (own > 1e-9) {
                        val base = if (smoothing > 0.0) {
                            val l = max(0, x - 1)
                            val rr = min(w - 1, x + 1)
                            val area = (up[l] + up[x] + up[rr] + mid[l] + mid[x] + mid[rr] + down[l] + down[x] + down[rr]) / 9.0
                            curveBase(own, area, smoothing)
                        } else {
                            own
                        }
                        val scale = toe(baseCurve(base, curveStops), settings.toe) / base
                        r *= scale
                        g *= scale
                        b *= scale
                    }
                }
                if (sat != 1.0) {
                    val lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
                    r = lum + (r - lum) * sat
                    g = lum + (g - lum) * sat
                    b = lum + (b - lum) * sat
                }
                argb[y * w + x] = pack(
                    srgbEncode(shoulder(max(0.0, r), settings.shoulder)),
                    srgbEncode(shoulder(max(0.0, g), settings.shoulder)),
                    srgbEncode(shoulder(max(0.0, b), settings.shoulder)),
                )
            }
        }
        for (y in 0 until h) {
            linearRow(y)
            if (y > 0) finishRow(y - 1)
        }
        finishRow(h - 1)
        if (settings.balance > 0f) RawExposure.apply(argb, settings.balance)
        if (settings.look > 0f) RawLook.apply(argb, RawLook.amountFor(settings.look, relNoise))
        if (settings.clarity > 0f || settings.blackPoint) {
            RawClarity.apply(argb, w, h, RawClarity.amountFor(settings.clarity, relNoise), settings.blackPoint)
        }
        if (settings.sharpen > 0f) {
            RawSharpen.apply(argb, w, h, RawSharpen.amountFor(settings.sharpen, relNoise), relNoise)
        }
        return orient(argb, w, h, colour.orientation)
    }

    /**
     * Where the tone curve reads its brightness from, between the pixel's own luminance [own] and the
     * mean of its 3×3 neighbourhood [area]. The black toe steepens contrast in the shadows, so in a
     * noisy photo it pushed every dark noise grain toward black: a night street came out with 7,000
     * black specks per megapixel against 800 in the camera's own photo. Reading the curve from the
     * neighbourhood applies it as a smooth gain, so grain keeps its own small size. Real detail,
     * which differs from its neighbourhood by more than noise does, keeps its own curve, so edges
     * get no rim. [smoothing] is how much to apply (see [curveSmoothingFor]).
     */
    internal fun curveBase(own: Double, area: Double, smoothing: Double): Double {
        if (smoothing <= 0.0 || area <= 1e-9) return own
        val d = kotlin.math.abs(own - area) / area
        val t = ((d - CURVE_EDGE_FROM) / (CURVE_EDGE_TO - CURVE_EDGE_FROM)).coerceIn(0.0, 1.0)
        val keep = 1.0 - t * t * (3.0 - 2.0 * t)
        return own + (area - own) * smoothing * keep
    }

    /** How much the tone curve follows the neighbourhood: none in daylight, fully at night. */
    internal fun curveSmoothingFor(relNoise: Float): Float {
        val t = ((relNoise - SAT_NOISE_FROM) / (CURVE_NOISE_TO - SAT_NOISE_FROM)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private const val CURVE_EDGE_FROM: Double = 0.5
    private const val CURVE_EDGE_TO: Double = 1.0
    private const val CURVE_NOISE_TO: Float = 0.05f

    /** Middle grey in the mosaic, where the photo's noise is judged for sharpening and colour. */
    private const val MID_GREY: Float = 0.18f

    /**
     * Saturation for a photo whose relative noise at middle grey is [relNoise]. In daylight a little
     * richer than the plain colour matrix, as the camera's own photo is (the matrix alone rendered
     * 7 of 9 daylight RAWs 2 to 7 ΔC less colourful than HDR+). In low light a little less, as the eye
     * sees it and the camera renders it (night RAWs came out 3 to 5 ΔC more colourful).
     */
    internal fun saturationFor(relNoise: Float): Float {
        val t = ((relNoise - SAT_NOISE_FROM) / (SAT_NOISE_TO - SAT_NOISE_FROM)).coerceIn(0f, 1f)
        val k = t * t * (3f - 2f * t)
        return SAT_DAY + (SAT_NIGHT - SAT_DAY) * k
    }

    private const val SAT_DAY: Float = 1.15f
    private const val SAT_NIGHT: Float = 0.9f
    private const val SAT_NOISE_FROM: Float = 0.025f
    private const val SAT_NOISE_TO: Float = 0.06f

    private fun pack(r: Double, g: Double, b: Double): Int {
        fun c(v: Double) = (v * 255.0 + 0.5).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (c(r) shl 16) or (c(g) shl 8) or c(b)
    }

    /** Applies EXIF [orientation] (1, 3, 6, 8; mirrored ones are treated as their rotation). */
    internal fun orient(src: IntArray, w: Int, h: Int, orientation: Int): Result = when (orientation) {
        3, 4 -> Result(IntArray(w * h) { i -> src[w * h - 1 - i] }, w, h)
        6, 5 -> Result(IntArray(w * h) { i -> val ox = i % h; val oy = i / h; src[(h - 1 - ox) * w + oy] }, h, w)
        8, 7 -> Result(IntArray(w * h) { i -> val ox = i % h; val oy = i / h; src[ox * w + (w - 1 - oy)] }, h, w)
        else -> Result(src, w, h)
    }
}
