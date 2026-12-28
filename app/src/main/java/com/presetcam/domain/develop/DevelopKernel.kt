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
            dehaze(u.dehaze, t, a.air, a.veil, skin, c, s.tmp)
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
        ColorMath.linearToOklab(max(c[0], 0f), max(c[1], 0f), max(c[2], 0f), lab)
        val chroma = sqrt(lab[1] * lab[1] + lab[2] * lab[2])
        if (chroma < 1e-4f) return 0f
        val hue = Math.toDegrees(atan2(lab[2], lab[1]).toDouble()).toFloat()
        val hueW = 1f - ColorMath.smoothstep(14f, 34f, ColorMath.hueDistance(hue, SKIN_HUE))
        val chromaW = ColorMath.smoothstep(0.02f, 0.05f, chroma) * (1f - ColorMath.smoothstep(0.18f, 0.26f, chroma))
        val lightW = ColorMath.smoothstep(0.25f, 0.4f, lab[0]) * (1f - ColorMath.smoothstep(0.92f, 0.99f, lab[0]))
        return hueW * chromaW * lightW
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
    private fun dehaze(a: Float, t0: Float, air: FloatArray, veil: Float, skin: Float, c: FloatArray, full: FloatArray) {
        val y = ColorMath.luminance(c[0], c[1], c[2])
        if (a > 0f) {
            // Where the photo's own floor already takes most haze away, the local veil does less on top.
            // Skin is held back: a face filling the frame can itself be the darkest 2%.
            val g = hazeFloor(a, veil) * (1f - DEHAZE_SKIN_KEEP * skin)
            val b = hazeBlack(a, t0) * (1f - veil)
            val k = hazeDepth(veil)
            val yd = clearHaze(y, g, b, k)
            for (i in 0..2) full[i] = clearHaze(c[i], g, b, k)
            val fy = ColorMath.luminance(full[0], full[1], full[2])
            val kf = if (fy > MIN_LUM) yd / fy else 0f
            val kl = if (y > MIN_LUM) yd / y else 0f
            val m = DEHAZE_COLOUR_SHARE * (1f - 0.8f * skin)
            for (i in 0..2) {
                val lumOnly = c[i] * kl
                // Colour may follow the haze model only so far: a coloured light in the frame
                // (street lamps at night) would otherwise paint the sky around it.
                val v = lumOnly + (full[i] * kf - lumOnly) * m
                c[i] = v.coerceIn(lumOnly * (1f - DEHAZE_COLOUR), lumOnly * (1f + DEHAZE_COLOUR))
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
