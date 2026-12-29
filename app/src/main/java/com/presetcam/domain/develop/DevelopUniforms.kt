package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Where an image being developed sits in the photo: [scale] output pixels per original pixel,
 * and the whole photo's size in original pixels. Every radius is a fraction of the photo, so
 * an edit looks the same on the preview, on a zoomed-in crop and in the saved photo.
 */
data class DevelopFrame(
    val scale: Float,
    val photoWidth: Float,
    val photoHeight: Float,
    /** The part of the photo the vignette frames: the crop once one is set (R-030). */
    val vignette: VignetteWindow = VignetteWindow.full(photoWidth, photoHeight),
    /** The JPEG block grid of the photo's own pixels, when [Deblock] is to smooth it (frame scale 1, Dehaze on). */
    val blocks: BlockGrid? = null,
) {
    init {
        require(scale > 0f && photoWidth > 0f && photoHeight > 0f) { "Bad develop frame" }
    }

    val photoLong: Float get() = max(photoWidth, photoHeight)
}

/**
 * Where the cropped picture sits on the uncropped photo, in the photo's pixels: its centre, and
 * the steps from the centre to the middle of its right edge ([ux], [uy]) and of its bottom edge
 * ([vx], [vy]). Lightroom's post-crop vignette is drawn in this frame, so it stays centred on
 * the crop, turns with it and follows its shape.
 */
data class VignetteWindow(val cx: Float, val cy: Float, val ux: Float, val uy: Float, val vx: Float, val vy: Float) {
    val width: Float get() = 2f * kotlin.math.hypot(ux, uy)
    val height: Float get() = 2f * kotlin.math.hypot(vx, vy)

    companion object {
        /** The whole uncropped photo. */
        fun full(width: Float, height: Float): VignetteWindow = VignetteWindow(width / 2f, height / 2f, width / 2f, 0f, 0f, height / 2f)
    }
}

/**
 * Half of a symmetric blur kernel: weights for taps 0, 1·[stride], 2·[stride] ... [taps]·[stride],
 * normalised over both sides. Shared by the GPU shaders and the Kotlin reference.
 */
class BlurKernel(val taps: Int, val stride: Int, val weights: FloatArray) {
    /** Pixels the kernel reaches on each side. */
    val extent: Int get() = taps * stride

    companion object {
        const val MAX_TAPS: Int = 12

        /** A Gaussian of [sigma] pixels, with at most [MAX_TAPS] taps a side (spread out when wide). */
        fun gaussian(sigma: Float): BlurKernel {
            val radius = max(1, ceil(2.5f * sigma).toInt())
            val stride = max(1, ceil(radius / MAX_TAPS.toFloat()).toInt())
            val taps = max(1, ceil(radius / stride.toFloat()).toInt())
            val w = FloatArray(MAX_TAPS + 1)
            var sum = 0f
            for (i in 0..taps) {
                val d = (i * stride).toFloat()
                w[i] = exp(-d * d / (2f * sigma * sigma))
                sum += if (i == 0) w[i] else 2f * w[i]
            }
            for (i in 0..taps) w[i] /= sum
            return BlurKernel(taps, stride, w)
        }
    }
}

/**
 * Every number the develop pass needs, worked out once from the sliders and the frame. The
 * GPU gets these as uniforms and the Kotlin reference reads them directly, so both apply the
 * same curves with the same constants.
 */
class DevelopUniforms(val settings: DevelopSettings, val frame: DevelopFrame, val clipping: Boolean = false) {
    /** The settings with the profile's colour offsets folded in: what is actually developed. */
    private val eff: DevelopSettings = Profile.effective(settings)

    private fun n(p: DevelopParam): Float = eff[p] / 100f

    // White balance (a Bradford matrix) then calibration, as one matrix in linear sRGB, rows r, g, b.
    private val tempTintOn: Boolean = eff[DevelopParam.TEMPERATURE] != 0f || eff[DevelopParam.TINT] != 0f
    private val calibrationOn: Boolean = DevelopParam.CALIBRATION.any { eff[it] != 0f }
    val wbOn: Boolean = tempTintOn || calibrationOn
    val wb: FloatArray = run {
        val balance = if (tempTintOn) whiteBalance(n(DevelopParam.TEMPERATURE), n(DevelopParam.TINT)) else IDENTITY
        if (calibrationOn) multiply(calibration(DevelopParam.CALIBRATION.map { n(it) }.toFloatArray()), balance) else balance
    }

    val ev: Float = eff[DevelopParam.EXPOSURE]
    val expGain: Float = 2f.pow(ev)

    val dehaze: Float = n(DevelopParam.DEHAZE)
    val highlights: Float = n(DevelopParam.HIGHLIGHTS)
    val shadows: Float = n(DevelopParam.SHADOWS)
    val clarity: Float = n(DevelopParam.CLARITY)
    val texture: Float = n(DevelopParam.TEXTURE)
    val contrast: Float = n(DevelopParam.CONTRAST)
    val whites: Float = n(DevelopParam.WHITES)
    val blacks: Float = n(DevelopParam.BLACKS)
    val vibrance: Float = n(DevelopParam.VIBRANCE)
    /**
     * Saturation up eases in, so the slider's change is spread evenly along its travel: the
     * gamut fit already compresses the top, and a straight scale put most of the visible change
     * in the first half.
     */
    val saturation: Float = n(DevelopParam.SATURATION).let { if (it > 0f) it * (0.6f + 0.4f * it) else it }

    // Black and white, with its mixer: stops of brightness for each of the eight colours.
    val mono: Boolean = eff[DevelopParam.BW] >= 0.5f
    val monoMix: FloatArray = FloatArray(8) { n(MixColour.entries[it].monoParam) * MONO_STOPS }
    val monoMixOn: Boolean = mono && monoMix.any { it != 0f }

    // Colour mixer: hue shift in degrees, chroma change and stops of lightness for each colour.
    val mixHue: FloatArray = FloatArray(8) { i ->
        val v = n(MixColour.entries[i].hueParam)
        val c = DevelopColour.CENTRES
        val toNext = (if (i == 7) c[0] + 360f else c[i + 1]) - c[i]
        val toPrevious = c[i] - (if (i == 0) c[7] - 360f else c[i - 1])
        v * MIX_HUE_SPAN * (if (v > 0f) toNext else toPrevious)
    }
    val mixSaturation: FloatArray = FloatArray(8) { i ->
        val v = n(MixColour.entries[i].saturationParam)
        if (v > 0f) v * MIX_SATURATION_UP else v
    }
    val mixLuminance: FloatArray = FloatArray(8) { n(MixColour.entries[it].luminanceParam) * MIX_LUMINANCE_STOPS }
    val mixOn: Boolean = !mono && (mixHue.any { it != 0f } || mixSaturation.any { it != 0f } || mixLuminance.any { it != 0f })

    // Colour grading: for each range an OKLab a/b offset and a lightness change.
    val gradeShadows: FloatArray = gradeZone(GradeZone.SHADOWS)
    val gradeMidtones: FloatArray = gradeZone(GradeZone.MIDTONES)
    val gradeHighlights: FloatArray = gradeZone(GradeZone.HIGHLIGHTS)
    val gradeGlobal: FloatArray = gradeZone(GradeZone.GLOBAL)
    val gradeOn: Boolean = listOf(gradeShadows, gradeMidtones, gradeHighlights, gradeGlobal).any { z -> z.any { it != 0f } }
    private val balance: Float = n(DevelopParam.GRADE_BALANCE)

    /** Where shadows meet midtones and midtones meet highlights, in perceptual brightness; Balance moves both. */
    val gradeLow: Float = 0.33f - 0.15f * balance
    val gradeHigh: Float = 0.66f - 0.15f * balance

    /** Half the width of each join: Blending widens it. */
    val gradeWidth: Float = 0.04f + 0.2f * n(DevelopParam.GRADE_BLENDING)

    /** Sharpening amount, 0..1.5, easing in for the same reason as saturation (the halo limit compresses the top). */
    val sharpen: Float = n(DevelopParam.SHARPENING).let { it * (0.6f + 0.4f * it / 1.5f) }

    /** Differences in perceptual luminance below this are taken for noise and boosted less. */
    val sharpenGate: Float = mix(0.03f, 0.003f, n(DevelopParam.SHARPEN_DETAIL))
    val maskingOn: Boolean = eff[DevelopParam.SHARPEN_MASKING] > 0f
    val maskLow: Float = n(DevelopParam.SHARPEN_MASKING) * 0.06f
    val maskHigh: Float = maskLow + 0.015f

    val vignette: Float = n(DevelopParam.VIGNETTE)

    // The vignette's frame: photo pixels to -1..1 across the crop (inverse of [u v]).
    private val vw: VignetteWindow = frame.vignette
    private val vigDet: Float = (vw.ux * vw.vy - vw.vx * vw.uy).let { if (abs(it) < 1e-6f) 1e-6f else it }
    val vigCx: Float = vw.cx
    val vigCy: Float = vw.cy
    val vigInv: FloatArray = floatArrayOf(vw.vy / vigDet, -vw.vx / vigDet, -vw.uy / vigDet, vw.ux / vigDet)
    val vigWidth: Float = max(vw.width, 1f)
    val vigHeight: Float = max(vw.height, 1f)
    val vignetteMidpoint: Float = n(DevelopParam.VIGNETTE_MIDPOINT)
    val vignetteFeather: Float = n(DevelopParam.VIGNETTE_FEATHER)
    val vignetteRoundness: Float = n(DevelopParam.VIGNETTE_ROUNDNESS)
    val vignetteHighlights: Float = n(DevelopParam.VIGNETTE_HIGHLIGHTS)

    val grain: Float = n(DevelopParam.GRAIN)
    val grainRoughness: Float = n(DevelopParam.GRAIN_ROUGHNESS)

    /** Grain cell in output pixels; never under one pixel, so the preview shows it too. */
    val grainCell: Float = max(1f, mix(1f, 4f, n(DevelopParam.GRAIN_SIZE)) * max(1f, frame.photoLong / 4000f) * frame.scale)

    val lumaNoise: Float = n(DevelopParam.NOISE_REDUCTION)
    val colorNoise: Float = n(DevelopParam.COLOR_NOISE)

    /** Range of the luminance noise filter in encoded luma: wider with strength, narrower with Detail. */
    val lumaRange: Float = 0.008f + 0.085f * lumaNoise * (1f - 0.7f * n(DevelopParam.NOISE_DETAIL))
    val lumaBlend: Float = min(1f, lumaNoise * 1.4f)

    /** How different in luma a neighbour may be and still give its colour: narrower with Detail. */
    val chromaRange: Float = 0.03f + 0.25f * (1f - n(DevelopParam.COLOR_NOISE_DETAIL))
    val chromaBlend: Float = min(1f, colorNoise * 1.3f)

    val nrOn: Boolean = lumaNoise > 0f || colorNoise > 0f
    val lumaKernel: BlurKernel = BlurKernel.gaussian(max(0.0006f * frame.photoLong * frame.scale, 0.7f).coerceAtMost(4f))
    val chromaKernel: BlurKernel = BlurKernel.gaussian(max(0.0025f * frame.photoLong * frame.scale, 1.2f).coerceAtMost(24f))

    private val textureSigma: Float = max(TEXTURE_RADIUS * frame.photoLong * frame.scale, 0.8f).coerceAtMost(16f)
    val textureKernel: BlurKernel = BlurKernel.gaussian(textureSigma)

    /**
     * Texture works on a band, from this small blur to [textureKernel]'s, like a photo editor's
     * Texture: the finest pixel-to-pixel band is left out, because on a phone photo it is mostly
     * sensor noise, which Texture +100 used to turn into grain.
     */
    val textureFineKernel: BlurKernel = BlurKernel.gaussian(max(TEXTURE_FINE * textureSigma, 0.6f))
    /**
     * Dehaze's base scale: the blur that splits the photo's large tones, which Dehaze clears in
     * full, from noise-sized detail, which it lifts no more than the noise ceiling
     * ([DevelopKernel.capDetail]). Measured in the photo's own pixels, where its noise lives.
     */
    val dehazeKernel: BlurKernel = BlurKernel.gaussian(max(DEHAZE_BASE_SIGMA * frame.scale, 0.8f).coerceAtMost(8f))
    val sharpenKernel: BlurKernel = BlurKernel.gaussian(max(eff[DevelopParam.SHARPEN_RADIUS] * frame.scale, 0.6f))

    /** Exposure's gain on perceptual brightness, to move the photo's own white level with it. */
    val expGainP: Float = expGain.pow(DevelopKernel.INV_GAMMA)

    val needSkin: Boolean = dehaze != 0f || highlights < 0f || saturation > 0f || vibrance > 0f
    val needTone: Boolean = highlights != 0f || shadows != 0f
    val needClarity: Boolean = clarity != 0f
    val needDetail: Boolean = texture != 0f || sharpen > 0f
    val needCurve: Boolean = contrast != 0f || whites != 0f || blacks != 0f
    /** The tone curves in their three stages (see [ToneCurves.parts]), or null when straight. */
    val curves: CurveParts? = ToneCurves.parts(settings)
    val curveOn: Boolean = curves != null

    val needChroma: Boolean = vibrance != 0f || saturation != 0f || mixOn || mono

    /**
     * How far past white the sliders can push a colour, and the shoulder that rolls it back in
     * smoothly. It is exactly 1 (no shoulder) at default, so an untouched photo is unchanged.
     */
    private val push: Float = run {
        var p = 1f
        if (ev > 0f) p *= expGain
        // Highlights + lifts white itself by its eased top weight, the most it lifts any tone.
        if (highlights > 0f) p *= 2f.pow(highlights * HIGHLIGHTS_UP * (1f - DevelopKernel.HIGHLIGHTS_UP_TOP))
        if (whites > 0f) p *= (1f + WHITES_UP * whites).pow(2.2f)
        if (vignette > 0f) p *= 2f.pow(vignette * VIGNETTE_LIGHT)
        p
    }
    val headroom: Float = if (push <= 1.0001f) 1f else push * (1f + 0.25f * min(1f, (push - 1f) * 4f))
    val shoulderOn: Boolean = headroom > 1.0001f
    val knee: Float = 1f - 0.3f * min(1f, headroom - 1f)

    /**
     * The shoulder's length past the knee, in units of the room left below white: the brightest
     * value the sliders can make ([push], white times every gain) lands exactly on white, and
     * everything between the knee and it keeps its gradation (an extended Reinhard curve).
     */
    val shoulderWidth: Float = if (shoulderOn) max(push - knee, 1e-4f) / (1f - knee) else 1f

    /** Everything the detail passes depend on; when this is unchanged they need not run again. */
    val detailKey: List<Any> = listOf(
        frame, lumaNoise, colorNoise, lumaRange, chromaRange, eff[DevelopParam.SHARPEN_RADIUS],
    )

    /**
     * JPEG block steps are smoothed first ([Deblock]): only with Dehaze on, which is what lifts
     * them into view, and only in the photo's own pixels, where the blocks are.
     */
    val deblock: Boolean = dehaze > 0f && kotlin.math.abs(frame.scale - 1f) < DEBLOCK_SCALE_TOLERANCE && frame.blocks?.any == true

    /** Rows and columns of context a tile needs on each side. */
    val pad: Int = max(lumaKernel.extent, chromaKernel.extent) + maxOf(textureKernel.extent, sharpenKernel.extent, dehazeKernel.extent) + 2 +
        if (deblock) Deblock.REACH else 0

    private fun gradeZone(z: GradeZone): FloatArray {
        val sat = n(z.saturationParam)
        val chroma = GRADE_CHROMA * sat * (0.4f + 0.6f * sat)
        val angle = Math.toRadians(eff[z.hueParam].toDouble())
        return floatArrayOf(
            (chroma * kotlin.math.cos(angle)).toFloat(),
            (chroma * kotlin.math.sin(angle)).toFloat(),
            n(z.luminanceParam) * GRADE_LIGHTNESS,
        )
    }

    companion object {
        /** Black and white mixer: stops of brightness at ±100 for a fully saturated colour. */
        const val MONO_STOPS: Float = 1.2f

        /** Colour mixer hue: the share of the way to the neighbouring colour at ±100. */
        const val MIX_HUE_SPAN: Float = 0.6f
        const val MIX_SATURATION_UP: Float = 0.9f
        const val MIX_LUMINANCE_STOPS: Float = 1.0f

        /** OKLab chroma a grading wheel adds at full saturation, and lightness at ±100. */
        const val GRADE_CHROMA: Float = 0.08f
        const val GRADE_LIGHTNESS: Float = 0.1f

        val IDENTITY: FloatArray = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

        const val TEXTURE_RADIUS: Float = 0.0012f

        /** [dehazeKernel]'s sigma in full-size photo pixels: noise to 1/8 of its size. */
        const val DEHAZE_BASE_SIGMA: Float = 4f

        /** How near 1 the frame scale must be for the photo's own pixels, and so its blocks, to be what is developed. */
        const val DEBLOCK_SCALE_TOLERANCE: Float = 1e-3f

        /** [textureFineKernel]'s size as a share of Texture's own blur. */
        const val TEXTURE_FINE: Float = 0.3f
        const val HIGHLIGHTS_UP: Float = 0.7f
        const val WHITES_UP: Float = 0.25f
        const val VIGNETTE_LIGHT: Float = 1.0f
        private const val NEUTRAL_KELVIN = 6504f

        fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

        /**
         * Temperature moves the white point along the Planckian locus by up to 55 mired (about
         * 4800 K to 10100 K around daylight); tint moves it off the locus. Both start gently, so
         * small moves near zero are fine-grained.
         */
        /** Mired shift at Temp -100: enough to correct an indoor photo the camera left orange. */
        const val WB_MIRED_COOL: Float = 110f

        /** Mired shift at Temp +100: a strong warm look that stays natural. */
        const val WB_MIRED_WARM: Float = 70f
        const val WB_DUV: Float = 0.014f

        /**
         * Mired shift for a temperature slider position ([temp] from -1 to 1). Gentle near the
         * middle for fine moves, strong at the ends so the eyedropper and Auto can still correct
         * an indoor photo the camera left orange. Positive warms.
         */
        fun miredShift(temp: Float): Float =
            (if (temp < 0f) WB_MIRED_COOL else WB_MIRED_WARM) * temp * (0.35f + 0.65f * abs(temp))

        /** Hue turn of a camera primary at its slider's end (an estimate of Lightroom's, ±100). */
        const val CAL_MAX_TURN_DEGREES: Float = 30f

        /** Chroma gain of a camera primary per unit of its saturation slider (0.4x to 1.6x). */
        const val CAL_SATURATION_GAIN: Float = 0.6f

        /**
         * Lightroom's Calibration as a matrix in linear sRGB. [sliders] holds the red, green and
         * blue primaries' hue and saturation, each -1 to 1. Each primary turns about the grey axis
         * (plus is toward the next hue: red to orange, green to cyan, blue to purple) and its
         * colourfulness is scaled; then grey's shift is taken out of every primary equally, so
         * grey stays grey and each colour keeps its channel sum.
         */
        fun calibration(sliders: FloatArray): FloatArray {
            require(sliders.size == 6) { "Calibration needs 6 sliders" }
            val m = FloatArray(9)
            val third = 1f / 3f
            val axis = 1f / kotlin.math.sqrt(3f)
            for (k in 0..2) {
                val turn = Math.toRadians((sliders[2 * k] * CAL_MAX_TURN_DEGREES).toDouble())
                val cos = kotlin.math.cos(turn).toFloat()
                val sin = kotlin.math.sin(turn).toFloat()
                val gain = 1f + CAL_SATURATION_GAIN * sliders[2 * k + 1]
                // d is the primary minus grey; a × d is d turned a quarter about the grey axis.
                val d = FloatArray(3) { i -> (if (i == k) 1f else 0f) - third }
                val cross = floatArrayOf(axis * (d[2] - d[1]), axis * (d[0] - d[2]), axis * (d[1] - d[0]))
                for (i in 0..2) m[3 * i + k] = third + (d[i] * cos + cross[i] * sin) * gain
            }
            for (i in 0..2) {
                val shift = (m[3 * i] + m[3 * i + 1] + m[3 * i + 2] - 1f) / 3f
                for (k in 0..2) m[3 * i + k] -= shift
            }
            return m
        }

        /** [a] after [b]: the 3x3 row-major matrix that applies [b] first. */
        fun multiply(a: FloatArray, b: FloatArray): FloatArray = FloatArray(9) { idx ->
            val i = idx / 3
            val j = idx % 3
            a[3 * i] * b[j] + a[3 * i + 1] * b[3 + j] + a[3 * i + 2] * b[6 + j]
        }

        fun whiteBalance(temp: Float, tint: Float): FloatArray {
            val neutralMired = 1e6f / NEUTRAL_KELVIN
            val mired = neutralMired + miredShift(temp)
            val duv = -WB_DUV * tint * (0.35f + 0.65f * abs(tint))
            val from = ColorMath.whitePoint(NEUTRAL_KELVIN, 0f)
            val to = ColorMath.whitePoint(1e6f / mired, duv)
            return ColorMath.whiteBalanceMatrix(from, to)
        }
    }
}
