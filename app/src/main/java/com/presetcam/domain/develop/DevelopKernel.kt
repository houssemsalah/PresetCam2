package com.presetcam.domain.develop

import com.presetcam.domain.edit.Adjust
import com.presetcam.domain.edit.ColorMath
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * The develop pass for one pixel, in Lightroom's order. This is the reference: the GPU shader
 * (DevelopShaders.MAIN) is a line-for-line copy, the JVM tests check the curves here, and the
 * app checks the GPU against it on start-up.
 *
 * 1. White balance (Bradford, in linear light) and exposure (a plain gain, so nothing clips yet).
 * 2. Dehaze, led by luminance, with skin kept from shifting colour and a limit on darkening.
 * 3. Highlights and shadows on an edge-aware base layer (no halos), clarity on a finer one.
 * 4. Texture and sharpening on perceptual luminance, with a noise gate and a halo clamp.
 * 5. Contrast, whites and blacks as curves on perceptual luminance; hue is kept.
 * 6. Vignette, then a shoulder that rolls anything pushed past white smoothly back in, so
 *    bright areas keep their detail instead of turning flat.
 * 7. Colour in OKLab: black and white with its mixer, or the eight-colour mixer, then
 *    vibrance and saturation on chroma with skin protected, all with a soft approach to the edge
 *    of the gamut instead of a hard clip; then colour grading by tonal range.
 * 8. sRGB encoding, grain.
 */
object DevelopKernel {
    /**
     * On the skin mask, Dehaze moves OKLab lightness by at most this share, chroma by at most
     * [DEHAZE_GUARD_CHROMA] and hue by at most [DEHAZE_GUARD_HUE] (radians) at +100. The review's
     * bar is 5% and 2 degrees; these sit inside it so the dither and rounding after keep it.
     */
    const val DEHAZE_GUARD_L: Float = 0.04f
    const val DEHAZE_GUARD_CHROMA: Float = 0.05f
    const val DEHAZE_GUARD_HUE: Float = 0.026f
    /** Below this OKLab chroma a colour has no hue to hold. */
    const val GUARD_GREY: Float = 1e-4f
    private const val PI_F: Float = Math.PI.toFloat()
    /**
     * Skin is held back fully up to a floor at this share of the airlight ([veilShare])... A face's
     * own floor is its darkest feature, near black; the skin of a face filling the frame without
     * features within reach reads its own darkest channel, about a fifth of a neutral airlight.
     */
    const val DEHAZE_SKIN_HAZE_LOW: Float = 0.3f
    /** ...and let go from this share up, a floor only haze lifts so far (land at t 0.5 reads 0.5). */
    const val DEHAZE_SKIN_HAZE_HIGH: Float = 0.45f
    /** Where there is evidence of haze, +100 clears down to no less than this transmission... */
    const val DEHAZE_T_MIN: Float = 0.1f
    /** ...a clear scene's darkest parts are taken to be at most this dark (linear)... */
    const val DEHAZE_CLEAR_DARK: Float = 0.004f
    /** ...the model's join to black is this soft (linear)... */
    const val DEHAZE_MODEL_SOFT: Float = 0.004f
    /** ...and lights above this (linear) are rolled back into white. */
    const val DEHAZE_KNEE: Float = 0.8f
    /**
     * The least share of the photo's noise taken to be left in Dehaze's base ([baseNoiseShare]):
     * twice white noise's under the 4-pixel blur (0.07), for grain spread over about two pixels.
     */
    const val DEHAZE_BASE_NOISE_MIN: Float = 0.15f
    /** Noise (perceptual luma) dehaze may leave in a cleared region... */
    const val DEHAZE_NOISE_BUDGET: Float = 0.012f
    /**
     * ...and the noise detail the size of the noise may be lifted to ([dehazeNoiseGain]): a
     * little over one 8-bit level, about the least grain the eye finds in a flat sky. Any photo
     * whose own noise is visible (over 0.003, three quarters of a level) is held to
     * [DEHAZE_DETAIL_GAIN_MIN]; a clean one may have its fine detail lifted further, to this.
     */
    const val DEHAZE_DETAIL_BUDGET: Float = 0.0045f
    /**
     * ...never less than this: under the 1.5x the review allows noise to grow, with room for the
     * noise the base carries ([dehaze] takes its share of the budget first) and for what passes the
     * caps' ramps. 1.23.28, DehazeNoiseTest: flat dark hazy regions 1.36-1.44x sRGB luma,
     * 1.35-1.37x perceptual, 0.84-1.22x colour; flat bright 1.31-1.32x, 1.22-1.24x, 0.91x.
     */
    const val DEHAZE_DETAIL_GAIN_MIN: Float = 1.4f
    /** The step up a base's perceptual tone that its clearing slope is read over ([dehaze]). */
    const val DEHAZE_STEP: Float = 0.02f
    /** ...within this much gain at least and at most. */
    const val DEHAZE_GAIN_MIN: Float = 1.5f
    /** The noise of an 8-bit step, 1/255/√12: no photo is cleaner than its quantisation. */
    const val DEHAZE_QUANT_NOISE: Float = 0.00113f
    /**
     * Detail under this many noise sigmas grows no more than the noise ceiling ([capDetail]):
     * Gaussian noise passes 4 sigmas in one pixel of 16,000, so the noise is all held...
     */
    const val DEHAZE_DETAIL_LOW: Float = 4f
    /** Colour detail under this many colour-noise sigmas grows no more than the noise ceiling ([capColour])... */
    const val DEHAZE_COLOUR_LOW: Float = 4f
    /** ...and over this many keeps the clearing's full colour. */
    const val DEHAZE_COLOUR_HIGH: Float = 8f
    /**
     * Relative colour noise (the size of x / Y's three-channel difference) per unit of perceptual
     * luma noise at perceptual luminance 1: channels 1/0.75 of the luma's noise each, 2.2 times
     * larger relative in linear light, over √2 of the difference's three channels (one of them
     * tied to the other two by luminance).
     */
    const val DEHAZE_COLOUR_NOISE: Float = 2.2f / 0.75f * 1.41f
    /** Perceptual luminance under which colour noise is read as at this level, so black is not all noise. */
    const val DEHAZE_COLOUR_P_MIN: Float = 0.1f
    /** ...and detail over this many (an edge, a branch, a window frame) keeps the clearing's full contrast. */
    const val DEHAZE_DETAIL_HIGH: Float = 8f
    /** Perceptual detail too small to have a slope ([capDetail]). */
    const val DETAIL_EPS: Float = 1e-5f
    const val DEHAZE_GAIN_MAX: Float = 10f

    /** What one pixel sees: its colour after noise reduction, and its neighbourhood. */
    class Inputs {
        /** Linear-light colour after noise reduction. */
        var r: Float = 0f
        var g: Float = 0f
        var b: Float = 0f

        /** Perceptual luminance (Y^(1/2.2)) of that colour, and blurs of it. */
        var p: Float = 0f
        var textureBlur: Float = 0f
        var textureFine: Float = 0f
        var sharpenBlur: Float = 0f

        /** Perceptual luminance blurred to Dehaze's base scale ([DevelopUniforms.dehazeKernel]). */
        var dehazeBase: Float = 0f

        /** Linear colour blurred to the same scale: the neighbourhood's own colour. */
        var dehazeR: Float = 0f
        var dehazeG: Float = 0f
        var dehazeB: Float = 0f

        /** Smallest and largest perceptual luminance in the 3×3 neighbourhood. */
        var pMin: Float = 0f
        var pMax: Float = 0f

        /** Gradient size of the sharpening blur, for the masking slider. */
        var gradient: Float = 0f

        /** Position in the photo, 0..1. */
        var u: Float = 0f
        var v: Float = 0f

        /** Output pixel, counted over the whole developed image (for grain). */
        var x: Int = 0
        var y: Int = 0
    }

    /** Scratch space, so no pixel allocates. */
    class Scratch {
        val rgb = FloatArray(3)
        val lab = FloatArray(3)
        val tmp = FloatArray(3)
        val hazeBase = FloatArray(3)
        val hazeNear = FloatArray(3)
        val hazeStep = FloatArray(3)
        val guardBefore = FloatArray(3)
        val guardLab = FloatArray(3)
        val band = IntArray(1)
    }

    /**
     * Develops one pixel and writes its sRGB-encoded colour (0..1, before rounding and dither)
     * into [out].
     */
    fun develop(u: DevelopUniforms, a: DevelopAnalysis, inp: Inputs, s: Scratch, out: FloatArray) {
        val c = s.rgb
        c[0] = inp.r
        c[1] = inp.g
        c[2] = inp.b

        // 1. White balance and exposure.
        if (u.wbOn) {
            ColorMath.applyMatrix(u.wb, c)
            ColorMath.liftNegative(c)
        }
        c[0] *= u.expGain
        c[1] *= u.expGain
        c[2] *= u.expGain

        val skin = if (u.needSkin) skinWeight(c, s.lab) else 0f
        val y0 = ColorMath.luminance(c[0], c[1], c[2])
        val logY = log2(max(y0, MIN_LUM))
        var toneBase = 0f
        var clarityBase = 0f
        var clarityEdge = 0f
        if (u.needTone) {
            val ta = a.sample(a.toneA, a.guideCellsX, a.guideCellsY, inp.u, inp.v)
            val tb = a.sample(a.toneB, a.guideCellsX, a.guideCellsY, inp.u, inp.v)
            toneBase = toneAtEdge(ta * logY + tb + u.ev * (1f - ta), logY, ta)
        }
        if (u.needClarity) {
            val ca = a.sample(a.clarityA, a.guideCellsX, a.guideCellsY, inp.u, inp.v)
            val cb = a.sample(a.clarityB, a.guideCellsX, a.guideCellsY, inp.u, inp.v)
            clarityBase = ca * logY + cb + u.ev * (1f - ca)
            clarityEdge = a.sample(a.clarityEdge, a.guideCellsX, a.guideCellsY, inp.u, inp.v)
        }

        // 2. Dehaze.
        if (u.dehaze != 0f) {
            val t = a.sample(a.haze, a.hazeCellsX, a.hazeCellsY, inp.u, inp.v)
            // The floor and the sky are read from the photo's own pixel, before white balance and exposure.
            val veil = a.veilAt(inp.u, inp.v, inp.r, inp.g, inp.b)
            val sky = a.skyAt(inp.u, inp.v, inp.r, inp.g, inp.b)
            // The neighbourhood's colour through the same white balance and exposure as the pixel's.
            val near = s.hazeNear
            near[0] = inp.dehazeR
            near[1] = inp.dehazeG
            near[2] = inp.dehazeB
            if (u.wbOn) {
                ColorMath.applyMatrix(u.wb, near)
                ColorMath.liftNegative(near)
            }
            for (i in 0..2) near[i] *= u.expGain
            val guard = if (u.dehaze > 0f) a.skinGuardAt(inp.u, inp.v) else 0f
            if (guard > 0f) {
                s.guardBefore[0] = c[0]
                s.guardBefore[1] = c[1]
                s.guardBefore[2] = c[2]
            }
            dehaze(u.dehaze, t, a.air, veil, skin, c, s.tmp, sky, a.evidenceAt(inp.u, inp.v), a.veil, dehazeGain(a, u), a.clearAir, a.peak, a.skinAir, dehazeNoiseGain(a, u, inp.dehazeBase), s.hazeBase, inp.dehazeBase - inp.p, dehazeSigma(a, u, inp.dehazeBase), near, inp.dehazeBase, s.hazeStep, baseNoiseShare(u.dehazeKernel))
            if (guard > 0f) guardSkin(s.guardBefore, c, guard, s.lab, s.guardLab)
        }

        // 3. Highlights, shadows, clarity: stops of gain from the base layers.
        var stops = 0f
        if (u.needTone) {
            // Measured against this photo's own brightest areas, so a dark photo's highlights
            // respond too, not just pixels near pure white.
            val p = perceptual(toneBase) / highlightRef(a.top, u.expGainP)
            if (u.highlights < 0f) {
                // Led by the local base only, never by the pixel, so a shine on a cheek moves
                // with the skin around it instead of turning grey. The very top eases off, so a
                // white shirt stays white rather than going dull grey.
                val w = ColorMath.smoothstep(0.55f, 0.97f, p) * (1f - HIGHLIGHTS_TOP * ColorMath.smoothstep(0.9f, 1f, p))
                // Pulling highlights down keeps some of their local contrast, so faces don't go flat.
                val detail = (logY - toneBase).coerceIn(-1f, 1f)
                stops += u.highlights * HIGHLIGHTS_DOWN * w - u.highlights * 0.25f * w * detail
            } else if (u.highlights > 0f) {
                // The very top is pushed a little less, gently enough that a brighter pixel never
                // ends up darker than a dimmer one (0.6 over 0.9..1 used to turn white below 240).
                val w = ColorMath.smoothstep(0.45f, 0.85f, p) * (1f - HIGHLIGHTS_UP_TOP * ColorMath.smoothstep(0.8f, 1f, p))
                stops += u.highlights * DevelopUniforms.HIGHLIGHTS_UP * w
            }
            if (u.shadows != 0f) {
                val w = 1f - ColorMath.smoothstep(0.04f, 0.6f, p)
                stops += u.shadows * (if (u.shadows > 0f) SHADOWS_UP else SHADOWS_DOWN) * w
            }
        }
        if (u.needClarity) {
            val p = perceptual(clarityBase)
            val mid = ColorMath.smoothstep(0.02f, 0.2f, p) * (1f - ColorMath.smoothstep(0.8f, 0.98f, p))
            val k = if (u.clarity > 0f) CLARITY_UP else CLARITY_DOWN
            val detail = CLARITY_DETAIL * tanh((logY - clarityBase) / CLARITY_DETAIL)
            val boost = u.clarity * k * detail * mid * clarityCalm(clarityEdge)
            stops += CLARITY_LIMIT * tanh(boost / CLARITY_LIMIT)
        }
        if (stops != 0f) {
            val gain = 2f.pow(stops)
            c[0] *= gain
            c[1] *= gain
            c[2] *= gain
        }

        // 4. Texture and sharpening, on perceptual luminance so dark noise isn't blown up.
        if (u.needDetail && inp.p > MIN_P) {
            var delta = 0f
            if (u.texture != 0f) {
                val d = inp.textureFine - inp.textureBlur
                val gated = gate(d, TEXTURE_GATE)
                val k = if (u.texture > 0f) TEXTURE_UP else TEXTURE_DOWN * exp(-(d / 0.12f) * (d / 0.12f))
                delta += TEXTURE_LIMIT * tanh(u.texture * k * gated / TEXTURE_LIMIT)
            }
            if (u.sharpen > 0f) {
                val d = inp.p - inp.sharpenBlur
                val mask = if (u.maskingOn) ColorMath.smoothstep(u.maskLow, u.maskHigh, inp.gradient) else 1f
                val target = inp.p + u.sharpen * SHARPEN_GAIN * gate(d, u.sharpenGate) * mask
                val slack = HALO_SLACK * (inp.pMax - inp.pMin) + 0.01f
                delta += target.coerceIn(inp.pMin - slack, inp.pMax + slack) - inp.p
            }
            if (delta != 0f) {
                val gain = (max(inp.p + delta, 0f) / inp.p).pow(2.2f)
                c[0] *= gain
                c[1] *= gain
                c[2] *= gain
            }
        }

        // 5. Contrast, whites and blacks on perceptual luminance, hue kept.
        if (u.needCurve) {
            val y = ColorMath.luminance(c[0], c[1], c[2])
            val v = max(y, 0f).pow(INV_GAMMA)
            var v2 = v
            if (u.contrast != 0f && v2 <= 1f) v2 = Adjust.contrast(v2, u.contrast)
            if (u.whites != 0f) {
                // The photo's own white point, so a dark photo's brightest parts move too.
                val ref = whitesRef(a.top, u.expGainP)
                val w = ColorMath.smoothstep(0.5f, 1f, min(v2 / ref, 1f))
                v2 = if (u.whites > 0f) {
                    // Past the usual gain, lift what is below the photo's white towards white,
                    // by up to WHITES_LIFT of the gap; it never crosses 1 by itself.
                    val lift = WHITES_LIFT * (1f - ref)
                    v2 * (1f + u.whites * DevelopUniforms.WHITES_UP * w) + u.whites * lift * w * max(1f - v2, 0f)
                } else {
                    v2 + u.whites * WHITES_DOWN * w * v2
                }
            }
            if (u.blacks != 0f) {
                val w = 1f - ColorMath.smoothstep(0f, 0.45f, v2)
                v2 = if (u.blacks < 0f) v2 * (1f + u.blacks * BLACKS_DOWN * w) else v2 + u.blacks * BLACKS_UP * w * (1f - min(v2, 1f))
            }
            if (v2 != v) {
                if (y > MIN_LUM) {
                    val gain = (max(v2, 0f) / v).pow(2.2f)
                    c[0] *= gain
                    c[1] *= gain
                    c[2] *= gain
                } else {
                    val add = max(v2, 0f).pow(2.2f) - y
                    c[0] += add
                    c[1] += add
                    c[2] += add
                }
            }
        }

        // 6. Vignette, then the shoulder past white.
        if (u.vignette != 0f) {
            var vs = vignetteStops(u, inp.u, inp.v)
            if (u.vignette < 0f && u.vignetteHighlights > 0f) {
                val bright = perceptual(log2(max(ColorMath.luminance(c[0], c[1], c[2]), MIN_LUM)))
                vs *= 1f - u.vignetteHighlights * ColorMath.smoothstep(0.55f, 1f, bright)
            }
            val gain = 2f.pow(vs)
            c[0] *= gain
            c[1] *= gain
            c[2] *= gain
        }
        if (u.shoulderOn) shoulder(u, c)
        for (i in 0..2) c[i] = c[i].coerceIn(0f, 1f)

        // 6b. Tone curves, on sRGB brightness where they are drawn.
        val curves = u.curves
        if (curves != null) {
            curves.pre?.let { t -> for (i in 0..2) c[i] = ColorMath.srgbToLinearExact(ToneCurves.sample1(t, ColorMath.linearToSrgbExact(c[i]))) }
            curves.tone?.let { t -> brightnessCurve(t, c) }
            curves.post?.let { t -> for (i in 0..2) c[i] = ColorMath.srgbToLinearExact(ToneCurves.sample(t, i, ColorMath.linearToSrgbExact(c[i]))) }
        }

        // 7. Colour: black and white or the colour mixer, vibrance and saturation, then grading.
        if (u.needChroma) colour(u, skin, c, s)
        if (u.gradeOn) DevelopColour.grade(u, c, s.lab, s.tmp)

        // 8. Encode and grain.
        for (i in 0..2) out[i] = ColorMath.linearToSrgbExact(c[i].coerceIn(0f, 1f))
        if (u.grain > 0f) {
            val gx = (inp.x + 0.5f) / u.grainCell
            val gy = (inp.y + 0.5f) / u.grainCell
            val n1 = Adjust.valueNoise(gx, gy)
            val n2 = Adjust.valueNoise(gx * 2.3f + 17.3f, gy * 2.3f + 5.7f)
            val n = n1 + (0.6f * n1 + 0.5f * n2 - n1) * u.grainRoughness
            val luma = ColorMath.luminance(out[0], out[1], out[2])
            val d = u.grain * GRAIN_STRENGTH * (0.3f + 0.7f * (4f * luma * (1f - luma)).coerceIn(0f, 1f)) * n
            for (i in 0..2) out[i] += d
        }
        for (i in 0..2) out[i] = out[i].coerceIn(0f, 1f)
    }

    /** The highlights mask's reference: the photo's brightest areas after exposure, never below half. */
    fun highlightRef(top: Float, expGainP: Float): Float = (top * expGainP).coerceIn(HIGHLIGHT_REF_MIN, 1f)

    /** The whites curve's reference white, after exposure. */
    fun whitesRef(top: Float, expGainP: Float): Float = (top * expGainP).coerceIn(WHITES_REF_MIN, 1f)

    /** Rounds a developed colour to 8 bits, with dither below half a step to stop banding. */
    fun quantize(e: FloatArray, x: Int, y: Int, clipping: Boolean): Int {
        val d = hash(x + 7919, y + 104729) * DITHER
        var r = (e[0] + d).coerceIn(0f, 1f)
        var g = (e[1] + d).coerceIn(0f, 1f)
        var b = (e[2] + d).coerceIn(0f, 1f)
        if (clipping) {
            if (max(e[0], max(e[1], e[2])) >= CLIP_HIGH) {
                r = 1f; g = 0.15f; b = 0.15f
            } else if (min(e[0], min(e[1], e[2])) <= CLIP_LOW) {
                // Any channel at 0, the same rule Histogram counts shadow clipping by.
                r = 0.15f; g = 0.4f; b = 1f
            }
        }
        val ri = floor(r * 255f + 0.5f).toInt()
        val gi = floor(g * 255f + 0.5f).toInt()
        val bi = floor(b * 255f + 0.5f).toInt()
        return (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
    }

    // --- Parts ----------------------------------------------------------------------------

    /** How much a linear colour looks like skin, 0..1: hue, colourfulness and lightness. */
    fun skinWeight(c: FloatArray, lab: FloatArray): Float {
        val hueW = skinHue(c, lab)
        if (hueW <= 0f) return 0f
        val lightW = ColorMath.smoothstep(0.25f, 0.4f, lab[0]) * (1f - ColorMath.smoothstep(0.92f, 0.99f, lab[0]))
        return hueW * lightW
    }

    /** How far linear [c]'s hue and chroma are skin's (0..1), whatever its lightness; [lab] is scratch and keeps its OKLab. */
    fun skinHue(c: FloatArray, lab: FloatArray): Float {
        ColorMath.linearToOklab(max(c[0], 0f), max(c[1], 0f), max(c[2], 0f), lab)
        val chroma = sqrt(lab[1] * lab[1] + lab[2] * lab[2])
        if (chroma < 1e-4f) return 0f
        val hue = Math.toDegrees(atan2(lab[2], lab[1]).toDouble()).toFloat()
        val hueW = 1f - ColorMath.smoothstep(14f, 34f, ColorMath.hueDistance(hue, SKIN_HUE))
        val chromaW = ColorMath.smoothstep(0.02f, 0.05f, chroma) * (1f - ColorMath.smoothstep(0.18f, 0.26f, chroma))
        return hueW * chromaW
    }

    /**
     * Dehaze. +[a] takes haze away in two parts (see [clearHaze]): the photo's own haze floor
     * [veil], in linear light as haze adds light, and a local veil from the haze map ([hazeBlack]),
     * in perceptual units, which also gives a clear photo some depth. White stays white and
     * shadows keep at least [DEHAZE_SHADOW_KEEP] of their brightness. -[a] lays a perceptual veil
     * of the haze colour on. Dec 25 review: the old model darkened a clear photo by a third,
     * lowered its contrast past +50, broke smooth gradients into steps, and -100 buried the photo
     * under a milky veil.
     */
    private fun dehaze(
        a: Float,
        t0: Float,
        air: FloatArray,
        veil: Float,
        skin: Float,
        c: FloatArray,
        full: FloatArray,
        sky: Float = 0f,
        evidence: Float = 0f,
        global: Float = veil,
        gain: Float = DEHAZE_GAIN_MAX,
        clearAir: FloatArray = air,
        peak: Float = 1f,
        skinAir: Float = 0f,
        noiseGain: Float = Float.MAX_VALUE,
        base: FloatArray = FloatArray(3),
        baseShift: Float = 0f,
        sigma: Float = 0f,
        near: FloatArray? = null,
        nearP: Float = 0f,
        step: FloatArray = FloatArray(3),
        baseShare: Float = 1f,
    ) {
        if (a > 0f) {
            // A sky has nothing behind it to bring back: clearing it only darkens and saturates it.
            val s = a * (1f - sky)
            if (s <= 0f) return
            val y = ColorMath.luminance(c[0], c[1], c[2])
            // Where the photo's own floor already takes most haze away, the local veil does less on top.
            // Skin is held back: a face filling the frame can itself be the darkest 2%.
            // The curve reads the floor only as far as the evidence says it is haze ([veil] is the
            // floor as measured, for the physical model, which the evidence weighs afterwards).
            val cv = global + (veil - global) * evidence
            // Skin is told by its colour, and golden-hour haze shares it: an orange airlight makes
            // green and grey land under it read as skin. Two checks, both needed on the sunset
            // scene (66% of its haze cleared with the first alone, 73% with both). Where there is
            // evidence of haze, skin is judged again on the colour with the haze taken off (the
            // model's J, in [base] for now): a face is still skin there, most land is not; skin is
            // never raised by it. And where the airlight read off the sky is itself skin-coloured
            // ([skinAir]: a low sun's orange) and the region's floor reads as thick haze, that
            // colour is the haze's. Under a blue or grey air a skin colour is the surface's own,
            // and without a sky (a face filling the frame sets the airlight itself) skin is held.
            var skinHere = skin
            if (skin > 0f && evidence > 0f) {
                val t1 = modelTransmission(s, veil, global, clearAir, gain)
                for (i in 0..2) base[i] = clearByModel(c[i], clearAir[i], t1, peak)
                skinHere = skin + (min(skin, skinWeight(base, full)) - skin) * evidence
            }
            val hold = DEHAZE_SKIN_KEEP * skinHere * (1f - skinAir * evidence * ColorMath.smoothstep(DEHAZE_SKIN_HAZE_LOW, DEHAZE_SKIN_HAZE_HIGH, veilShare(veil, clearAir)))
            val g = hazeFloor(s, cv) * (1f - hold)
            val b = hazeBlack(s, t0) * (1f - cv)
            val k = hazeDepth(cv)
            val yd = clearHaze(y, g, b, k)
            for (i in 0..2) full[i] = clearHaze(c[i], g, b, k)
            val fy = ColorMath.luminance(full[0], full[1], full[2])
            val kf = if (fy > MIN_LUM) yd / fy else 0f
            val kl = if (y > MIN_LUM) yd / y else 0f
            val m = DEHAZE_COLOUR_SHARE * (1f - 0.8f * skinHere)
            val ta = if (evidence > 0f) modelTransmission(s * (1f - hold), veil, global, clearAir, gain) else 1f
            // The same clearing, run on the neighbourhood's own colour ([near]) at its brightness
            // ([baseShift]), gives the photo's large tones and colours: they are cleared in full.
            // Without the neighbourhood's colour the pixel's own stands in, and its colour noise
            // goes through as colour, uncapped (1.23.28 measure: 1.6x to 2.1x colour noise).
            val yb = (lumP(y) + baseShift).coerceAtLeast(0f).pow(GAMMA)
            val ny = if (near != null) ColorMath.luminance(near[0], near[1], near[2]) else 0f
            val nearShare = if (ny > MIN_LUM) yb / ny else 0f
            val share = if (y > MIN_LUM) yb / y else 1f
            for (i in 0..2) base[i] = if (near != null && ny > MIN_LUM) max(near[i], 0f) * nearShare else c[i] * share
            val c0 = c[0]
            val c1 = c[1]
            val c2 = c[2]
            val b0 = base[0]
            val b1 = base[1]
            val b2 = base[2]
            clearColour(c, full, kl, kf, m, evidence, clearAir, ta, peak)
            if (noiseGain < Float.MAX_VALUE && y > MIN_LUM) {
                val ydb = clearHaze(yb, g, b, k)
                for (i in 0..2) full[i] = clearHaze(base[i], g, b, k)
                val fyb = ColorMath.luminance(full[0], full[1], full[2])
                val kfb = if (fyb > MIN_LUM) ydb / fyb else 0f
                val klb = if (yb > MIN_LUM) ydb / yb else 0f
                clearColour(base, full, klb, kfb, m, evidence, clearAir, ta, peak)
                // The base carries the noise its blur leaves ([baseShare] of the photo's), lifted
                // with the large tones: in a bright hazy area clearing lifts them up to ten times
                // (perceptual), so that share came to 0.57 of the input noise on the 3-level
                // fixture, on top of the pixel's capped detail. The two add as variances: the
                // detail gets what of the budget the base leaves. The base's slope is read off the
                // same clearing one step up its tone ([DEHAZE_STEP]).
                var detailGain = noiseGain
                if (yb > MIN_LUM) {
                    val pbIn = lumP(yb)
                    val pbOut = lumP(ColorMath.luminance(base[0], base[1], base[2]))
                    val ys = (pbIn + DEHAZE_STEP).pow(GAMMA)
                    val sh = ys / yb
                    step[0] = b0 * sh
                    step[1] = b1 * sh
                    step[2] = b2 * sh
                    val yds = clearHaze(ys, g, b, k)
                    for (i in 0..2) full[i] = clearHaze(step[i], g, b, k)
                    val fys = ColorMath.luminance(full[0], full[1], full[2])
                    clearColour(step, full, if (ys > MIN_LUM) yds / ys else 0f, if (fys > MIN_LUM) yds / fys else 0f, m, evidence, clearAir, ta, peak)
                    val kb = max(lumP(ColorMath.luminance(step[0], step[1], step[2])) - pbOut, 0f) / DEHAZE_STEP
                    val rb = kb * baseShare
                    detailGain = sqrt(max(noiseGain * noiseGain - rb * rb, 1f))
                }
                capDetail(c, base, lumP(y) - lumP(yb), detailGain, sigma)
                if (near != null && ny > MIN_LUM) capColour(c, base, c0, c1, c2, b0, b1, b2, noiseGain, sigma, nearP)
            }
        } else {
            val cover = min(hazeBlack(a, t0) * DEHAZE_VEIL, DEHAZE_VEIL_MAX)
            for (i in 0..2) {
                val p = max(c[i], 0f).pow(INV_GAMMA)
                val pa = max(air[i], 0f).pow(INV_GAMMA)
                c[i] = (p + (pa - p) * cover).pow(GAMMA)
            }
        }
    }

    /**
     * Dehaze's skin guard. Where the skin mask says [w] of the pixel is a person's skin, Dehaze's
     * change from [before] to [c] is held, in OKLab, to [DEHAZE_GUARD_L] of the lightness,
     * [DEHAZE_GUARD_CHROMA] of the chroma and [DEHAZE_GUARD_HUE] radians of hue: a face is a few
     * metres from the camera, where there is no haze to take away, and what Dehaze did there was
     * only its curve darkening and saturating the skin (1.23.28 review: deep skin with no features
     * lost about 15%, a mid face drifted towards blue). [w] blends from the full change (0) to the
     * held one (1), so the mask's soft edge is the feather. [l0] and [l1] are scratch.
     */
    internal fun guardSkin(before: FloatArray, c: FloatArray, w: Float, l0: FloatArray, l1: FloatArray) {
        ColorMath.linearToOklab(max(before[0], 0f), max(before[1], 0f), max(before[2], 0f), l0)
        ColorMath.linearToOklab(max(c[0], 0f), max(c[1], 0f), max(c[2], 0f), l1)
        val lt = l1[0].coerceIn(l0[0] * (1f - DEHAZE_GUARD_L), l0[0] * (1f + DEHAZE_GUARD_L))
        val c0 = sqrt(l0[1] * l0[1] + l0[2] * l0[2])
        val c1 = sqrt(l1[1] * l1[1] + l1[2] * l1[2])
        val ct = c1.coerceIn(c0 * (1f - DEHAZE_GUARD_CHROMA), c0 * (1f + DEHAZE_GUARD_CHROMA))
        val h0 = atan2(l0[2], l0[1])
        val h1 = atan2(l1[2], l1[1])
        var dh = h1 - h0
        if (dh > PI_F) dh -= 2f * PI_F
        if (dh < -PI_F) dh += 2f * PI_F
        val ht = if (c0 < GUARD_GREY) h1 else if (c1 < GUARD_GREY) h0 else h0 + dh.coerceIn(-DEHAZE_GUARD_HUE, DEHAZE_GUARD_HUE)
        val ta = ct * cos(ht)
        val tb = ct * sin(ht)
        ColorMath.oklabToLinear(l1[0] + (lt - l1[0]) * w, l1[1] + (ta - l1[1]) * w, l1[2] + (tb - l1[2]) * w, c)
    }

    /**
     * The curve's and the haze model's clearing of colour [c] in place: [full] holds [c] cleared
     * by the curve per channel, [kl] and [kf] take luminance to the curve's, [m] is how far colour
     * may follow, and the model takes over by [evidence].
     */
    private fun clearColour(c: FloatArray, full: FloatArray, kl: Float, kf: Float, m: Float, evidence: Float, clearAir: FloatArray, ta: Float, peak: Float) {
        for (i in 0..2) {
            val lumOnly = c[i] * kl
            // Colour may follow the haze model only so far: a coloured light in the frame
            // (street lamps at night) would otherwise paint the sky around it.
            val v = lumOnly + (full[i] * kf - lumOnly) * m
            val curve = v.coerceIn(lumOnly * (1f - DEHAZE_COLOUR), lumOnly * (1f + DEHAZE_COLOUR))
            c[i] = if (evidence > 0f) curve + (clearByModel(c[i], clearAir[i], ta, peak) - curve) * evidence else curve
        }
    }

    /**
     * Clearing haze stretches a thin band of tones back to its full range, and every step of that
     * stretch lifts the photo's noise with it: under dense fog, ten times or more to the eye. A
     * photo editor's Dehaze turns that noise into grain. Here the photo is split, by brightness, into
     * its large tones ([base], cleared in full) and what sits on them, [detail] (perceptual, the
     * pixel's brightness over its neighbourhood's). Detail the size of the noise ([sigma], also
     * perceptual) may grow by no more than the noise ceiling [gain]; detail well above it (an edge,
     * a branch against the fog) keeps the clearing's full contrast. [c] is taken to that brightness,
     * its colour kept.
     */
    fun capDetail(c: FloatArray, base: FloatArray, detail: Float, gain: Float, sigma: Float) {
        if (abs(detail) < DETAIL_EPS) return
        val pc = lumP(ColorMath.luminance(c[0], c[1], c[2]))
        val pb = lumP(ColorMath.luminance(base[0], base[1], base[2]))
        val slope = (pc - pb) / detail
        if (slope <= gain) return
        val keep = ColorMath.smoothstep(DEHAZE_DETAIL_LOW * sigma, DEHAZE_DETAIL_HIGH * sigma, abs(detail))
        val target = pb + detail * (gain + (slope - gain) * keep)
        val yc = ColorMath.luminance(c[0], c[1], c[2])
        if (yc <= MIN_LUM) return
        val f = target.coerceAtLeast(0f).pow(GAMMA) / yc
        for (i in 0..2) c[i] *= f
    }

    /**
     * The colour twin of [capDetail]: the most clearing may lift colour detail the size of the
     * noise. Colour is read relative to luminance (x / Y, three channels), so it does not move
     * with brightness; the pixel's colour detail is its relative colour less its neighbourhood's
     * ([c0]..[c2] against [b0]..[b2], before clearing), and the clearing's is the same of [c]
     * against [base] after it. Where the clearing lifts colour detail more than [gain] and the
     * detail is within [DEHAZE_COLOUR_LOW]..[DEHAZE_COLOUR_HIGH] of the colour noise (from the
     * luma noise [sigma] at perceptual luminance [p]: independent channels, 1/0.75 of the luma's
     * each, and 2.2 times larger in linear light relative to the value), it is brought back to
     * [gain]. The pixel's luminance is kept as [capDetail] left it.
     */
    fun capColour(c: FloatArray, base: FloatArray, c0: Float, c1: Float, c2: Float, b0: Float, b1: Float, b2: Float, gain: Float, sigma: Float, p: Float) {
        val yin = ColorMath.luminance(c0, c1, c2)
        val ybin = ColorMath.luminance(b0, b1, b2)
        val yo = ColorMath.luminance(c[0], c[1], c[2])
        val ybo = ColorMath.luminance(base[0], base[1], base[2])
        if (yin <= MIN_LUM || ybin <= MIN_LUM || yo <= MIN_LUM || ybo <= MIN_LUM) return
        val d0 = c0 / yin - b0 / ybin
        val d1 = c1 / yin - b1 / ybin
        val d2 = c2 / yin - b2 / ybin
        val din = sqrt(d0 * d0 + d1 * d1 + d2 * d2)
        if (din < DETAIL_EPS) return
        val q0 = base[0] / ybo
        val q1 = base[1] / ybo
        val q2 = base[2] / ybo
        val e0 = c[0] / yo - q0
        val e1 = c[1] / yo - q1
        val e2 = c[2] / yo - q2
        val dout = sqrt(e0 * e0 + e1 * e1 + e2 * e2)
        val slope = dout / din
        if (slope <= gain) return
        val noise = DEHAZE_COLOUR_NOISE * sigma / max(p, DEHAZE_COLOUR_P_MIN)
        val keep = ColorMath.smoothstep(DEHAZE_COLOUR_LOW * noise, DEHAZE_COLOUR_HIGH * noise, din)
        val f = (gain + (slope - gain) * keep) / slope
        val r = max(q0 + e0 * f, 0f)
        val g = max(q1 + e1 * f, 0f)
        val b = max(q2 + e2 * f, 0f)
        val yr = ColorMath.luminance(r, g, b)
        if (yr <= MIN_LUM) return
        val k = yo / yr
        c[0] = r * k
        c[1] = g * k
        c[2] = b * k
    }

    /** The floor [veil] (perceptual) as a share of the airlight [air]'s darkest channel, in linear light. */
    fun veilShare(veil: Float, air: FloatArray): Float =
        ColorMath.toLinear(veil.coerceIn(0f, 1f)) / max(min(air[0], min(air[1], air[2])), 0.05f)

    /**
     * The transmission +[s] clears down to where the evidence says the raised floor is haze
     * (1.23.28): haze adds the airlight [air] in proportion to 1 - t, so a region whose darkest
     * channel sits at [veil] (perceptual) where a clear scene's would sit at its own dark floor
     * has t = (1 - d) / (1 - d0) with both floors as shares of the airlight. [global] (the photo's
     * floor) or [DEHAZE_CLEAR_DARK], whichever is darker, stands for the clear scene's. Never below
     * [DEHAZE_T_MIN], nor below 1/[gain], the noise ceiling ([dehazeGain]).
     */
    fun modelTransmission(s: Float, veil: Float, global: Float, air: FloatArray, gain: Float): Float {
        val am = max(min(air[0], min(air[1], air[2])), 0.05f)
        val d = veilShare(veil, air)
        val d0 = min(min(ColorMath.toLinear(global.coerceIn(0f, 1f)), DEHAZE_CLEAR_DARK) / am, 0.5f)
        val t = ((1f - d) / (1f - d0)).coerceIn(0f, 1f)
        return max(1f - s.coerceIn(0f, 1f) * (1f - t), max(DEHAZE_T_MIN, 1f / max(gain, 1f)))
    }

    /**
     * One linear channel [v] with the haze of colour [air] taken away at transmission [ta]:
     * J = (I - A(1 - t)) / t, the haze model turned round, joined softly to black. Haze lifts
     * the whites too, so the photo's brightest channel value [peak] may come out above 1; then
     * from [DEHAZE_KNEE] up the range is rolled back into white with a curve that starts at the
     * model's own slope, so the brightest stays white and the order of the tones is kept. A photo
     * with no white (dense fog tops out near the airlight) has nothing to roll back, and its
     * tones keep the model's full stretch. Increasing in [v] at any [ta].
     */
    fun clearByModel(v: Float, air: Float, ta: Float, peak: Float = 1f): Float {
        if (ta >= 1f) return v
        val haze = air * (1f - ta)
        val j = softMax((v - haze) / ta, 0f, DEHAZE_MODEL_SOFT)
        val top = softMax((max(peak, air) - haze) / ta, 0f, DEHAZE_MODEL_SOFT)
        if (top <= 1f) return j
        val knee = min(DEHAZE_KNEE, max(0f, 2f - top))
        if (j <= knee) return j
        if (j >= top) return 1f + (j - top)
        val x = (j - knee) / (top - knee)
        val m = (top - knee) / (1f - knee)
        return knee + (1f - knee) * (1f - (1f - x).pow(m))
    }

    /**
     * The most clearing may lift detail the size of the noise, to the eye ([capDetail]), where
     * the photo's neighbourhood reads perceptual luma [p] ([DEHAZE_DETAIL_BUDGET] over the
     * noise there, [dehazeSigma]), never less than [DEHAZE_DETAIL_GAIN_MIN]. Unlike [dehazeGain] it
     * has no fixed top. [p] below 0: the photo's noise as a whole.
     */
    fun dehazeNoiseGain(a: DevelopAnalysis, u: DevelopUniforms, p: Float = -1f): Float {
        if (a.analysedLong <= 0) return Float.MAX_VALUE
        return max(DEHAZE_DETAIL_BUDGET / dehazeSigma(a, u, p), DEHAZE_DETAIL_GAIN_MIN)
    }

    /**
     * The photo's noise where its neighbourhood reads perceptual luma [p], at the size it is
     * drawn (spatially correlated phone noise falls with the square root of the scale, not in
     * step with it), perceptual, never under an 8-bit step's (1/255/√12, so a clean photo's
     * shadows under dense fog are not lifted into steps). Read between the centres of
     * [DevelopAnalysis.noiseByLuma]'s slices; [p] below 0, or no slices: the photo's noise.
     */
    fun dehazeSigma(a: DevelopAnalysis, u: DevelopUniforms, p: Float = -1f): Float {
        if (a.analysedLong <= 0) return DEHAZE_QUANT_NOISE
        return max(noiseAt(a, p) * sqrt(drawnRatio(a, u)), DEHAZE_QUANT_NOISE)
    }

    /** [dehazeSigma] for each of [DevelopAnalysis.noiseByLuma]'s slices, for the GPU to read between. */
    fun dehazeSigmaBins(a: DevelopAnalysis, u: DevelopUniforms): FloatArray =
        FloatArray(DevelopAnalysis.NOISE_BINS) { dehazeSigma(a, u, (it + 0.5f) / DevelopAnalysis.NOISE_BINS) }

    private fun drawnRatio(a: DevelopAnalysis, u: DevelopUniforms): Float =
        (u.frame.photoLong * u.frame.scale / a.analysedLong).coerceIn(0.25f, 16f)

    private fun noiseAt(a: DevelopAnalysis, p: Float): Float {
        val bins = a.noiseByLuma ?: return a.noise
        if (p < 0f) return a.noise
        val x = (p.coerceIn(0f, 1f) * bins.size - 0.5f).coerceIn(0f, bins.size - 1f)
        val k = min(x.toInt(), bins.size - 2)
        return bins[k] + (bins[k + 1] - bins[k]) * (x - k)
    }

    /**
     * The most the physical model may lift (its transmission floor, 1 over this). It lifts the
     * photo's large tones, the neighbourhood its base blur ([DevelopUniforms.dehazeKernel]) reads:
     * the pixel-sized noise is held by [capDetail] and [capColour], so the floor is set by the
     * noise left in that base, [baseNoiseShare] of the photo's. 1.23.27 set it by the pixel's own
     * noise, before the caps existed: a photo with 3 levels of noise had its haze floor held at
     * 1/1.5 and got back 17% of a t 0.4 haze where the same photo clean got back 86%.
     */
    fun dehazeGain(a: DevelopAnalysis, u: DevelopUniforms): Float {
        if (a.noise <= 0f || a.analysedLong <= 0) return DEHAZE_GAIN_MAX
        val sigma = a.noise * sqrt(drawnRatio(a, u)) * baseNoiseShare(u.dehazeKernel)
        return (DEHAZE_NOISE_BUDGET / sigma).coerceIn(DEHAZE_GAIN_MIN, DEHAZE_GAIN_MAX)
    }

    /**
     * The share of white noise a separable blur [k] leaves (its 2-D weights' root sum of
     * squares, the 1-D sum of squares), never under [DEHAZE_BASE_NOISE_MIN]: a phone's noise is
     * not white (demosaicing and its own noise filter spread each grain over a few pixels), and a
     * blur takes less of a spread grain away.
     */
    fun baseNoiseShare(k: BlurKernel): Float {
        var q = k.weights[0] * k.weights[0]
        for (t in 1..k.taps) q += 2f * k.weights[t] * k.weights[t]
        return max(q, DEHAZE_BASE_NOISE_MIN)
    }

    /** The veil's black level for strength [a] where the haze map reads [t0]. */
    fun hazeBlack(a: Float, t0: Float): Float {
        val t = t0.coerceIn(MIN_TRANSMISSION, 1f)
        return DEHAZE_BLACK * abs(a) * (DEHAZE_EVEN + (1f - DEHAZE_EVEN) * (1f - t))
    }

    /**
     * The haze +[a] takes away everywhere, in linear light: a share of the photo's own floor
     * [veil] (perceptual), eased so +50 already takes three quarters of it.
     */
    fun hazeFloor(a: Float, veil: Float): Float {
        val s = a.coerceIn(0f, 1f)
        return s * (2f - s) * DEHAZE_FLOOR * veil.pow(GAMMA)
    }

    /**
     * Linear [y] cleared of haze: first the photo's floor [g] is taken away in linear light, as
     * haze adds light (nothing in a hazy photo is darker than its floor, so this can go almost to
     * black, softly); then a local veil of [b] in perceptual units, kept smooth where the shadow floor
     * takes over. White stays white.
     */
    private fun floorJoin(v: Float, g: Float): Float = softMax((v - g) / (1f - g), 0f, DEHAZE_FLOOR_SOFT)

    /**
     * How the local veil [b] is taken off: 1 on a hazy photo (its floor [veil] is high), a black
     * level moved down the whole range, as haze adds the same light everywhere; 0 on a clear one,
     * a depth curve that deepens the darks and holds the mid-tones and whites. Second review of
     * 1.23.26 (B3): the black level alone took a clear photo (PRE-SHOT-11) from mean 108 to 84 and
     * its 99th percentile from 197 to 179, and even lowered its contrast.
     */
    fun hazeDepth(veil: Float): Float = ColorMath.smoothstep(DEHAZE_CLEAR_VEIL, DEHAZE_HAZY_VEIL, veil)

    fun clearHaze(y: Float, g: Float, b: Float, k: Float = 1f): Float {
        val v = max(y, 0f)
        // Each soft join is set so black stays black and white comes out exactly white.
        val q = if (g > 0f) {
            val s0 = floorJoin(0f, g)
            (floorJoin(v, g) - s0) / (floorJoin(1f, g) - s0)
        } else {
            v
        }
        val p = max(q, 0f).pow(INV_GAMMA)
        val level = (p - b) / (1f - b)
        val depth = p - DEHAZE_CLEAR_DEPTH * b * (1f - p) * (1f - p) * (1f - p)
        return (softMax(depth + (level - depth) * k, p * DEHAZE_SHADOW_KEEP, DEHAZE_SOFT) / softMax(1f, DEHAZE_SHADOW_KEEP, DEHAZE_SOFT)).pow(GAMMA)
    }

    fun softMax(a: Float, b: Float, k: Float): Float = 0.5f * (a + b + sqrt((a - b) * (a - b) + k * k))

    private fun vignetteStops(u: DevelopUniforms, px: Float, py: Float): Float {
        // Roundness 0 follows the crop's shape; +100 is a circle, -100 a rounded rectangle.
        val long = max(u.vigWidth, u.vigHeight)
        val circle = u.vignetteRoundness.coerceAtLeast(0f)
        val sx = 1f + (u.vigWidth / long - 1f) * circle
        val sy = 1f + (u.vigHeight / long - 1f) * circle
        val e = 2f + 6f * (-u.vignetteRoundness).coerceAtLeast(0f)
        // Where the pixel sits across the crop, -1 to 1 edge to edge.
        val qx = px * u.frame.photoWidth - u.vigCx
        val qy = py * u.frame.photoHeight - u.vigCy
        val m = u.vigInv
        val dx = abs((m[0] * qx + m[1] * qy) * sx)
        val dy = abs((m[2] * qx + m[3] * qy) * sy)
        val d = (dx.pow(e) + dy.pow(e)).pow(1f / e) / (sx.pow(e) + sy.pow(e)).pow(1f / e)
        val start = 0.15f + 0.75f * u.vignetteMidpoint
        val width = 0.05f + 0.9f * u.vignetteFeather
        val f = ColorMath.smoothstep(start - width * 0.5f, start + width * 0.5f + 0.15f, d)
        return u.vignette * (if (u.vignette < 0f) VIGNETTE_DARK else DevelopUniforms.VIGNETTE_LIGHT) * f
    }

    /**
     * Extended Reinhard on [x] (past the knee, in units of the room left): slope 1 at 0, exactly 1
     * at [width], and still rising there, so bright detail keeps its steps instead of clipping.
     */
    fun rollOff(x: Float, width: Float): Float {
        val v = x.coerceIn(0f, width)
        return v * (1f + v / (width * width)) / (1f + v)
    }

    private fun shoulder(u: DevelopUniforms, c: FloatArray) {
        val peak = max(c[0], max(c[1], c[2]))
        if (peak <= u.knee) return
        val range = 1f - u.knee
        val compressed = u.knee + range * rollOff((peak - u.knee) / range, u.shoulderWidth)
        val k = compressed / peak
        val whiten = ((peak - 1f) / (u.headroom - 1f)).coerceIn(0f, 1f) * 0.6f
        for (i in 0..2) {
            val v = c[i] * k
            c[i] = v + (compressed - v) * whiten
        }
    }

    /**
     * The colour step, in OKLab: black and white (with its mixer), or the colour mixer and then
     * vibrance and saturation as one chroma change. Colours approach the edge of the gamut along
     * a soft curve, so strong settings keep the differences between colours instead of
     * flattening them into one clipped tone.
     */
    private fun colour(u: DevelopUniforms, skin: Float, c: FloatArray, s: Scratch) {
        val lab = s.lab
        ColorMath.linearToOklab(c[0], c[1], c[2], lab)
        val chroma = sqrt(lab[1] * lab[1] + lab[2] * lab[2])
        if (u.mono) {
            var y = ColorMath.luminance(c[0], c[1], c[2])
            if (u.monoMixOn && chroma > 1e-5f) {
                val hue = Math.toDegrees(atan2(lab[2], lab[1]).toDouble()).toFloat()
                val t = DevelopColour.band(hue, s.band)
                val stops = DevelopColour.blend(u.monoMix, s.band[0], t) * ColorMath.smoothstep(0.02f, 0.15f, chroma)
                y = if (stops > 0f) lighten(y, 2f.pow(stops * MONO_LIFT)) else y * 2f.pow(stops)
            }
            val g = y.coerceIn(0f, 1f)
            c[0] = g
            c[1] = g
            c[2] = g
            return
        }
        if (chroma < 1e-5f) return
        var l = lab[0]
        var ha = lab[1] / chroma
        var hb = lab[2] / chroma
        var f = 1f
        if (u.mixOn) {
            val hue = Math.toDegrees(atan2(lab[2], lab[1]).toDouble()).toFloat()
            val t = DevelopColour.band(hue, s.band)
            val i = s.band[0]
            val colourful = ColorMath.smoothstep(0.01f, 0.06f, chroma)
            val shifted = Math.toRadians((hue + DevelopColour.blend(u.mixHue, i, t) * colourful).toDouble())
            ha = cos(shifted).toFloat()
            hb = sin(shifted).toFloat()
            f = 1f + DevelopColour.blend(u.mixSaturation, i, t)
            val lum = DevelopColour.blend(u.mixLuminance, i, t) * colourful
            l = (if (lum > 0f) lighten(l, 2f.pow(lum * MIX_LIFT)) else l * 2f.pow(lum / 3f)).coerceIn(0f, 1f)
        }
        f *= if (u.saturation > 0f) 1f + u.saturation * SATURATION_UP * (1f - 0.45f * skin) else 1f + u.saturation
        f *= if (u.vibrance > 0f) {
            val muted = 1f - ColorMath.smoothstep(0.02f, 0.2f, chroma)
            1f + u.vibrance * VIBRANCE_UP * muted * (1f - 0.7f * skin)
        } else {
            1f + u.vibrance * VIBRANCE_DOWN
        }
        var target = chroma * f
        if (f > 1f || u.mixOn) target = DevelopColour.fit(l, ha, hb, target, chroma, s.tmp)
        ColorMath.oklabToLinear(l, ha * target, hb * target, c)
        for (i in 0..2) c[i] = c[i].coerceIn(0f, 1f)
    }

    /**
     * Brightens [v] (0..1) by [gain] near black, less and less toward white, and never past it:
     * gain * v / (1 + (gain - 1) * v). A light colour pushed up keeps its gradation and its hue
     * instead of clipping to flat white (Dec 25 run: Yellow, Green and Aqua at +100 went to 255
     * on the whole patch, and Yellow luminance lost its colour).
     */
    fun lighten(v: Float, gain: Float): Float = gain * v / (1f + (gain - 1f) * v)

    /**
     * The colour mixer's luminance used to multiply OKLab lightness by 2^(s / 3); [lighten] with
     * 2^(s * MIX_LIFT) gives the same lightness at L 0.5 and stays under white above it.
     */
    const val MIX_LIFT: Float = 0.766f

    /** Where [brightnessCurve] starts rolling the brightest channel off toward white. */
    const val CURVE_KNEE: Float = 0.85f

    /** Where [brightnessCurve] starts letting a colour fade toward white to reach a bright target. */
    const val CURVE_WHITE_FROM: Float = 0.8f

    /** B&W mix: [lighten] with 2^(stops * MONO_LIFT) gives the old 2^stops on 18% grey. */
    const val MONO_LIFT: Float = 1.41f

    /**
     * The parametric and "All" curve [table] on the pixel's brightness, colour kept: every channel
     * gets the gain the curve gives its luminance, so hue and saturation stay (per channel they
     * moved: Lights and Darks turned skin pink and greens brown). A grey gets exactly the curve.
     * Where the gain would push a colour's brightest channel past white, it eases off from
     * [CURVE_KNEE] instead of clipping that channel. Only as the curve's target nears white
     * (from [CURVE_WHITE_FROM]) does the colour fade toward white to reach it, since only white
     * is that bright.
     */
    fun brightnessCurve(table: FloatArray, c: FloatArray) {
        val y = ColorMath.luminance(c[0], c[1], c[2])
        if (y <= MIN_LUM) {
            val y0 = max(y, 0f)
            val add = ColorMath.srgbToLinearExact(ToneCurves.sample1(table, ColorMath.linearToSrgbExact(y0))) - y0
            for (i in 0..2) c[i] = (c[i] + add).coerceIn(0f, 1f)
            return
        }
        val y2 = ColorMath.srgbToLinearExact(ToneCurves.sample1(table, ColorMath.linearToSrgbExact(min(y, 1f))))
        val top = max(c[0], max(c[1], c[2]))
        var gain = y2 / y
        val v = gain * top
        val knee = max(y2, CURVE_KNEE)
        if (v > knee) gain = if (knee < 0.999f) (knee + (1f - knee) * tanh((v - knee) / (1f - knee))) / top else 1f / top
        for (i in 0..2) c[i] = (c[i] * gain).coerceIn(0f, 1f)
        val yc = ColorMath.luminance(c[0], c[1], c[2])
        if (yc < y2 && yc < 1f) {
            val t = ColorMath.smoothstep(CURVE_WHITE_FROM, 1f, y2) * (y2 - yc) / (1f - yc)
            for (i in 0..2) c[i] += (1f - c[i]) * t
        }
    }

    /** Differences smaller than [floor] are reduced (squared), larger ones pass. */
    fun gate(d: Float, floor: Float): Float = if (abs(d) < floor) d * abs(d) / floor else d

    /** log2 luminance to perceptual 0..1. */
    /** Perceptual luminance (Y^(1/2.2)) of linear luminance [y], as [Inputs.p] holds it. */
    fun lumP(y: Float): Float = max(y, 0f).pow(INV_GAMMA)

    fun perceptual(logY: Float): Float = 2f.pow(logY * INV_GAMMA).coerceIn(0f, 1f)

    fun hash(x: Int, y: Int): Float {
        var h = x * 374761393 + y * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFFFF) / 8388607.5f - 1f
    }

    fun log2(v: Float): Float = ln(v) * INV_LN2

    const val MIN_LUM: Float = 1e-4f
    const val MIN_P: Float = 0.0155f
    const val INV_GAMMA: Float = 1f / 2.2f
    const val GAMMA: Float = 2.2f
    private const val INV_LN2 = 1.442695f

    const val HIGHLIGHTS_DOWN: Float = 1.25f

    /** Share of the highlights pull the very brightest tones are spared. */
    const val HIGHLIGHTS_TOP: Float = 0.4f
    const val SHADOWS_UP: Float = 2.2f
    const val SHADOWS_DOWN: Float = 1.2f
    const val CLARITY_UP: Float = 4.5f
    const val CLARITY_DOWN: Float = 1.1f
    const val CLARITY_LIMIT: Float = 1.4f

    /**
     * Clarity's ease-off near a big edge (dark hair against a light wall), where the base layer
     * leans across the outline and local contrast would paint a bright or dark rim. [slope] is
     * [DevelopAnalysis.clarityEdge]: the guided filter's slope at its highest nearby, so it is
     * still high a radius or two off the edge, where the rim was drawn. Plain texture never
     * gets that high (about 0.3 to 0.45 on the sample photos, against 0.75 for a two-stop
     * step), so it keeps full strength. The old guard read the slope here, which is also high on
     * texture: it cut clarity by three quarters on most pixels and +100 added 3% local contrast
     * (Dec 25 run, DEV-073 87 to 90).
     */
    fun clarityCalm(slope: Float): Float = 1f - ColorMath.smoothstep(CLARITY_CALM_FROM, CLARITY_CALM_TO, slope)

    /** Clarity works on local differences up to about this many stops; a step bigger than that is an edge, and its spill is what makes a halo. */
    const val CLARITY_DETAIL: Float = 0.35f

    const val CLARITY_CALM_FROM: Float = 0.5f
    const val CLARITY_CALM_TO: Float = 0.75f

    const val EDGE_CALM_FROM: Float = 0.08f
    const val EDGE_CALM_TO: Float = 0.45f

    /**
     * Highlights and Shadows pick their strength from the smoothed base. Next to a strong edge
     * that base leans toward the other side, so a bright wall beside dark hair would be pulled
     * down less than the rest of the wall and glow as a light rim. Leaning the base back to
     * the pixel's own level where the slope says "big edge" keeps the wall even.
     */
    fun toneAtEdge(base: Float, logY: Float, slope: Float): Float =
        base + (logY - base) * TONE_EDGE * ColorMath.smoothstep(EDGE_CALM_FROM, EDGE_CALM_TO, slope)

    const val TONE_EDGE: Float = 0.9f
    const val TEXTURE_UP: Float = 2.0f
    const val TEXTURE_DOWN: Float = 0.9f
    const val TEXTURE_LIMIT: Float = 0.2f
    const val TEXTURE_GATE: Float = 0.02f
    const val SHARPEN_GAIN: Float = 1.4f
    const val HALO_SLACK: Float = 0.25f
    const val WHITES_DOWN: Float = 0.22f
    const val WHITES_LIFT: Float = 0.9f
    const val WHITES_REF_MIN: Float = 0.4f
    const val HIGHLIGHT_REF_MIN: Float = 0.5f
    const val BLACKS_DOWN: Float = 0.5f
    const val BLACKS_UP: Float = 0.1f
    const val VIGNETTE_DARK: Float = 2.5f
    const val SATURATION_UP: Float = 0.85f
    const val VIBRANCE_UP: Float = 1.0f
    const val VIBRANCE_DOWN: Float = 0.85f
    const val GAMUT_KNEE: Float = 0.75f
    const val GAMUT_STEPS: Int = 10
    const val SKIN_HUE: Float = 55f
    const val MIN_TRANSMISSION: Float = 0.25f

    /** How much less the very top is lifted by Highlights +; small enough to keep the tone order. */
    const val HIGHLIGHTS_UP_TOP: Float = 0.3f

    /** The veil dehaze removes (or adds) at 100 where the haze map is thickest, in perceptual units. */
    const val DEHAZE_BLACK: Float = 0.3f

    /** The share of that veil applied even where the map reads no haze. */
    const val DEHAZE_EVEN: Float = 0.35f

    /** Dehaze never takes shadows below this share of their perceptual brightness. */
    const val DEHAZE_SHADOW_KEEP: Float = 0.55f

    /** How soft the join to the shadow floor is. */
    const val DEHAZE_SOFT: Float = 0.04f

    /** The share of a hazy photo's own floor +100 takes away. */
    const val DEHAZE_FLOOR: Float = 0.98f

    /** How soft the join at the haze floor is, in linear light. */
    const val DEHAZE_FLOOR_SOFT: Float = 0.005f

    /** How much of the floor step skin is spared. */
    const val DEHAZE_SKIN_KEEP: Float = 0.7f

    /** Haze floor (perceptual) at or below which a photo counts as clear for [hazeDepth]... */
    const val DEHAZE_CLEAR_VEIL: Float = 0.1f

    /** ...and at or above which it counts as hazy. */
    const val DEHAZE_HAZY_VEIL: Float = 0.35f

    /** On a clear photo the depth curve deepens the darks by this share of the veil at most. */
    const val DEHAZE_CLEAR_DEPTH: Float = 0.55f

    /** How much thicker -100 lays the veil on than +100 takes it away. */
    const val DEHAZE_VEIL: Float = 1.4f

    /** The most of the haze colour -100 ever lays on. */
    const val DEHAZE_VEIL_MAX: Float = 0.6f

    /** How much of the per-channel (colour) result dehaze blends in. */
    const val DEHAZE_COLOUR_SHARE: Float = 0.5f

    /** How far dehaze may move a channel from the luminance-only result, as a share of it. */
    const val DEHAZE_COLOUR: Float = 0.2f

    const val GRAIN_STRENGTH: Float = 0.09f
    const val DITHER: Float = 0.4f / 255f
    const val CLIP_HIGH: Float = 254.5f / 255f
    const val CLIP_LOW: Float = 0.5f / 255f
}
