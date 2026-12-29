package com.presetcam.domain.look

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Turns a [LookRecipe] into a 3D LUT: for every point of an N×N×N grid of display colours it
 * runs the full grade (white balance in linear light, tone curve, HSL bands, saturation and
 * vibrance, split toning, skin protection, gamut mapping, RGB curves) and stores the result.
 * The GPU then grades any pixel with one tetrahedral lookup ([sample]), so preview and photos
 * get the same, rich maths for the cost of four texture reads.
 *
 * LUT layout: index ((b * n + g) * n + r) * 3, values in 0..1.
 */
object LutBaker {
    const val SIZE: Int = 33
    /** OKLab chroma below which a look's colour cast is taken off in full when neutrals are kept. */
    const val NEUTRAL_LOCK_LOW: Double = 0.015
    /** OKLab chroma above which the look applies in full (skin sits at about 0.05-0.12). */
    const val NEUTRAL_LOCK_HIGH: Double = 0.06
    /** Extra lock range over bright blue whites in shade ([shadedWhite]): low bound and high bound. */
    const val SHADE_LOCK_LOW_EXTRA: Double = 0.02
    const val SHADE_LOCK_HIGH_EXTRA: Double = 0.02
    const val SHADE_L_LOW: Double = 0.76
    const val SHADE_L_HIGH: Double = 0.82
    const val SHADE_HUE: Double = 250.0
    const val SHADE_HUE_FULL: Double = 35.0
    const val SHADE_HUE_ZERO: Double = 70.0

    /** OKLCh hue (degrees) at the centre of each HSL band: red, orange, yellow, green, aqua, blue, purple, magenta. */
    val BAND_HUES: DoubleArray = doubleArrayOf(20.0, 55.0, 105.0, 145.0, 195.0, 255.0, 300.0, 345.0)

    /** Most a look may turn skin's hue, in degrees, and the range of its colour amount. */
    const val SKIN_MAX_HUE: Double = 5.0
    const val SKIN_CHROMA_MIN: Double = 0.85
    const val SKIN_CHROMA_MAX: Double = 1.18

    /** Darkest-channel level (display 0..1) from which a look's colour fades back to the photo's own on whites. */
    const val CLIP_HOLD_START: Double = 0.92

    private const val R_W = 0.2126
    private const val G_W = 0.7152
    private const val B_W = 0.0722

    /** A recipe prepared for many evaluations (curves built once). */
    class Prepared(val recipe: LookRecipe) {
        internal val curve = MonotoneCurve(recipe.curve)
        internal val rgb = recipe.rgb?.let { (r, g, b) -> Triple(MonotoneCurve(r), MonotoneCurve(g), MonotoneCurve(b)) }
        internal val gains: DoubleArray = run {
            val r = 1.0 + 0.3 * recipe.temp
            val g = 1.0 - 0.12 * recipe.tint
            val b = 1.0 - 0.3 * recipe.temp
            val y = r * R_W + g * G_W + b * B_W
            doubleArrayOf(r / y, g / y, b / y)
        }
        internal val lab = DoubleArray(3)
        internal val tmp = DoubleArray(3)
        internal val cap = DoubleArray(3)
        internal val weights = DoubleArray(LookRecipe.BANDS)
    }

    /**
     * How much of skin's colour range a source colour is in, 0..1 (OKLab L, chroma, hue). Covers every
     * complexion of the Monk Skin Tone scale fully (R13): the deepest tones (L 0.26-0.32, chroma
     * 0.011-0.018) and the lightest (chroma 0.015) fell outside the former lightness and chroma gates
     * and got no protection at all, and light skin with a yellow undertone (hue 85) only two thirds.
     * The hue gate reaches 110-126 degrees because the look is baked on a 33-point lattice and read
     * back by interpolation (trilinear when this gate was set, tetrahedral since 1.24): the lattice points around a yellow-toned skin colour (MST 3
     * and 4, hue 85) sit at hues up to 107 and must be protected too, or the unprotected neighbours
     * turned that skin by 9-20 degrees. Past hue 88 the colour-amount gate tightens from 0.16-0.20 to
     * 0.11-0.16, which keeps what the wider hue gate would otherwise catch outside: lemons, yellow
     * shirts and bananas (chroma 0.16 and more). Up to hue 88 the gates are the ones skin always had.
     * The lightness gate starts at L 0.08 (full from 0.16) and the colour gate at chroma 0.002 (full from
     * 0.007) for the same lattice reason at the deep end: MST 10 (L 0.26, chroma 0.011) is read back from
     * neighbours down to L 0.2 and chroma 0.005, which the former gates (L 0.15-0.24, chroma 0.004-0.010)
     * left half unprotected, so a look's shadow toning cast the deepest skin twice as far as any other.
     * Every complexion is now held to the same limit. True neutrals (chroma under 0.002) still take a
     * look's shadow and highlight toning in full.
     * For dark near-greys (chroma under 0.012, fading out by 0.02; lightness under 0.35, fading out by
     * 0.45) the hue gate also opens down through red to 320 degrees:
     * the lattice points around MST 9-10 are dim reddish and pinkish near-greys (hues 18, 326, 348),
     * whose hue says little at so little colour. Lips, red objects and lighter near-greys stay out, so
     * a look keeps its own character everywhere else.
     * Neutral greys (no chroma), saturated colours, lips, sky and foliage stay outside.
     */
    fun skinWeight(lL: Double, c: Double, h: Double): Double {
        val upper = 1.0 - LookColor.smoothstep(110.0, 126.0, h)
        val signedHue = if (h > 180.0) h - 360.0 else h
        val nearNeutral = (1.0 - LookColor.smoothstep(0.012, 0.02, c)) * (1.0 - LookColor.smoothstep(0.35, 0.45, lL))
        val hw = maxOf(LookColor.smoothstep(20.0, 32.0, h), nearNeutral * LookColor.smoothstep(-40.0, -25.0, signedHue)) * upper
        val yellowish = LookColor.smoothstep(88.0, 100.0, h)
        val cw = LookColor.smoothstep(0.002, 0.007, c) *
            (1.0 - LookColor.smoothstep(0.16 - 0.05 * yellowish, 0.20 - 0.04 * yellowish, c))
        val lw = LookColor.smoothstep(0.08, 0.16, lL) * (1.0 - LookColor.smoothstep(0.96, 0.995, lL))
        return hw * cw * lw
    }

    /** Weights of the 8 bands for hue [h] (degrees), smooth between neighbours, summing to 1. */
    internal fun bandWeights(h: Double, out: DoubleArray) {
        out.fill(0.0)
        val n = BAND_HUES.size
        val hh = ((h % 360.0) + 360.0) % 360.0
        for (i in 0 until n) {
            val a = BAND_HUES[i]
            val b = BAND_HUES[(i + 1) % n]
            val span = ((b - a) % 360.0 + 360.0) % 360.0
            val t = (((hh - a) % 360.0) + 360.0) % 360.0 / span
            if (t <= 1.0) {
                val s = t * t * (3.0 - 2.0 * t)
                out[i] += 1.0 - s
                out[(i + 1) % n] += s
            }
        }
    }

    /**
     * Grades one display sRGB colour (0..1) and writes the result into [out]. With
     * [limitHighlights] false (tests only) it writes the look's own colour before the highlight
     * ceiling, which may pass 1.
     */
    fun apply(p: Prepared, r: Double, g: Double, b: Double, out: DoubleArray, limitHighlights: Boolean = true) {
        val rec = p.recipe
        val lab = p.lab
        val tmp = p.tmp
        var lr = LookColor.srgbDecode(r)
        var lg = LookColor.srgbDecode(g)
        var lb = LookColor.srgbDecode(b)
        LookColor.linearToOklab(lr, lg, lb, lab)
        val srcL = lab[0]
        val srcC = hypot(lab[1], lab[2])
        val srcH = LookColor.hueDegrees(lab[1], lab[2])
        val top = gamutTopFor(maxOf(lr, maxOf(lg, lb)))

        lr *= p.gains[0]
        lg *= p.gains[1]
        lb *= p.gains[2]
        val mono = rec.mono
        if (mono != null) {
            var grey = lr * mono[0] + lg * mono[1] + lb * mono[2]
            rec.monoStops?.let { stops ->
                bandWeights(srcH, p.weights)
                var ev = 0.0
                for (i in 0 until LookRecipe.BANDS) ev += p.weights[i] * stops[i]
                grey *= Math.pow(2.0, ev * LookColor.smoothstep(0.0, MONO_FULL_CHROMA, srcC))
            }
            lr = grey
            lg = grey
            lb = grey
        }
        LookColor.linearToOklab(maxOf(lr, 0.0), maxOf(lg, 0.0), maxOf(lb, 0.0), lab)
        var lL = lab[0]
        var c = hypot(lab[1], lab[2])
        var h = LookColor.hueDegrees(lab[1], lab[2])

        // Tone curve on display brightness; hue kept, colour follows the brightness change.
        val yLin = lL.coerceIn(0.0, 1.2).let { it * it * it }
        val yDisplay = LookColor.srgbEncode(yLin).coerceIn(0.0, 1.0)
        val newL = cbrt(LookColor.srgbDecode(p.curve(yDisplay).coerceIn(0.0, 1.0)))
        val ratio = if (lL > 1e-4) newL / maxOf(lL, 1e-4) else 1.0
        c *= 1.0 + rec.chromaFollow * (ratio.coerceIn(0.5, 2.0) - 1.0)
        lL = newL

        // HSL panel: hue, colour amount and lightness per band (neutral greys left alone).
        bandWeights(h, p.weights)
        val chromaWeight = LookColor.smoothstep(0.0, 0.05, c)
        var dh = 0.0
        var ds = 0.0
        var dl = 0.0
        for (i in 0 until LookRecipe.BANDS) {
            val w = p.weights[i]
            dh += w * rec.hue[i]
            ds += w * rec.bandSaturation[i]
            dl += w * rec.bandLuminance[i]
        }
        h += dh * chromaWeight
        c *= 1.0 + ds
        // A band's lightness step is sized for mid-tones. Darkening scales with lightness below
        // BAND_LUM_REF, as an exposure change would: as a flat offset it was a third of a dark blue's
        // lightness and crushed dark blues (Rich contrast, Night tungsten). Lightening fades out in the
        // shadows, where it would only lift one colour's shadows above the neutrals beside them
        // (Bright & airy's blue and green shadows) and veil their noise.
        val toneWeight = if (dl < 0.0) minOf(1.0, lL / BAND_LUM_REF) else LookColor.smoothstep(BAND_LIFT_FROM, BAND_LUM_REF, lL)
        lL += dl * chromaWeight * toneWeight

        // Saturation, then vibrance (more on muted colours).
        c *= rec.saturation
        c *= 1.0 + rec.vibrance * (1.0 - (c / 0.16).coerceIn(0.0, 1.0))
        var a = c * cos(Math.toRadians(h))
        var bb = c * sin(Math.toRadians(h))

        // Split toning; true black and white stay neutral.
        val bal = rec.balance * 0.15
        val ws = (1.0 - LookColor.smoothstep(0.3 + bal, 0.7 + bal, lL)) * LookColor.smoothstep(0.08, 0.34, lL)
        val wh = LookColor.smoothstep(0.5 + bal, 0.9 + bal, lL) * (1.0 - LookColor.smoothstep(0.96, 1.0, lL))
        a += rec.shadowAmount * ws * cos(Math.toRadians(rec.shadowHue.toDouble())) + rec.highlightAmount * wh * cos(Math.toRadians(rec.highlightHue.toDouble()))
        bb += rec.shadowAmount * ws * sin(Math.toRadians(rec.shadowHue.toDouble())) + rec.highlightAmount * wh * sin(Math.toRadians(rec.highlightHue.toDouble()))
        c = hypot(a, bb)
        h = LookColor.hueDegrees(a, bb)

        // Skin protection measured on the source colour: skin may turn at most SKIN_MAX_HUE degrees
        // and keeps most of its own colour amount, so no look makes faces orange, grey or green.
        var skinHold = 0.0
        if (mono == null && rec.skin > 0f) {
            val sw = skinWeight(srcL, srcC, srcH) * rec.skin
            skinHold = sw
            if (sw > 0.0) {
                val d = ((h - srcH + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
                val target = d.coerceIn(-SKIN_MAX_HUE, SKIN_MAX_HUE)
                h -= sw * (d - target)
                val cr = if (srcC > 1e-4) c / maxOf(srcC, 1e-4) else 1.0
                val crc = cr.coerceIn(SKIN_CHROMA_MIN, SKIN_CHROMA_MAX)
                c *= 1.0 - sw + sw * crc / maxOf(cr, 1e-6)
                a = c * cos(Math.toRadians(h))
                bb = c * sin(Math.toRadians(h))
            }
        }

        // Blown and nearly blown whites keep the photo's own colour. A clipped sun, lamp or window has
        // lost its colour information, so a look's white balance or split toning would paint it a flat
        // tint that differs from the glow around it (whose real colour partly cancels the tint) and leave
        // a hard-edged coloured disc. The fade runs on the darkest channel, so saturated bright colours
        // (a red flower at R 255) keep the full look; only whites and near-whites are held.
        var hold = 0.0
        if (mono == null) {
            hold = LookColor.smoothstep(CLIP_HOLD_START, 1.0, minOf(r, minOf(g, b)))
            if (hold > 0.0) {
                val sa = srcC * cos(Math.toRadians(srcH))
                val sb = srcC * sin(Math.toRadians(srcH))
                a += hold * (sa - a)
                bb += hold * (sb - bb)
                c = hypot(a, bb)
            }
        }

        // Colour the look added rolls off before the edge of the gamut instead of piling up on it,
        // so a red saucer or a ripe tomato keeps its shading rather than turning one flat red.
        // Colour the photo already had is never touched, so Natural stays exact.
        if (mono == null && c > srcC && c > ROLL_MIN_CHROMA) {
            val cMax = maxChroma(lL, a / c, bb / c, tmp, 1.0 + (top - 1.0) * (1.0 - hold))
            val knee = maxOf(ROLL_KNEE * cMax, minOf(srcC, cMax))
            if (c > knee && cMax > knee + 1e-6) {
                val room = cMax - knee
                val rolled = knee + room * kotlin.math.tanh((c - knee) / room)
                a *= rolled / c
                bb *= rolled / c
                c = rolled
            }
        }

        // Back to RGB. Highlight ceiling, measured against the photo's own headroom: a look may use
        // part of the room a channel has left above it, never all of it, so a pale colour a warm or
        // bright look pushes past white (a cream wall at R 248, a white shirt, coffee crema) keeps its
        // gradation instead of going flat at 255. Up to CEIL_EXACT of the room the look is exact; past
        // it the push rolls off towards CEIL_MAX of the room. Working in display terms keeps the room
        // in output levels, and keeps the top lattice cell of the 33-point LUT (source 247..255) a
        // slope rather than a jump to 255 when the GPU interpolates. Blown channels (room 0) keep 255.
        // The channels are held together so the colour keeps the look's hue ([hueKeepingCeiling]).
        // Skin, and pale warm surfaces that read as skin, take the skin form: the whole change is
        // scaled by one factor, so bright skin keeps its own hue and the look's step on it.
        var outR: Double
        var outG: Double
        var outB: Double
        if (mono == null) {
            toLinear(lL, a, bb, top, tmp)
            val wr = encodeExt(tmp[0])
            val wg = encodeExt(tmp[1])
            val wb = encodeExt(tmp[2])
            var pr = wr
            var pg = wg
            var pb = wb
            if (limitHighlights) {
                hueKeepingCeiling(r, g, b, wr, wg, wb, tmp, p.cap)
                pr = p.cap[0]
                pg = p.cap[1]
                pb = p.cap[2]
            }
            if (skinHold > 0.0 && limitHighlights) {
                var lambda = 1.0
                lambda = minOf(lambda, shrink(r, wr, ceiling(r, wr)))
                lambda = minOf(lambda, shrink(g, wg, ceiling(g, wg)))
                lambda = minOf(lambda, shrink(b, wb, ceiling(b, wb)))
                outR = pr + skinHold * (r + lambda * (wr - r) - pr)
                outG = pg + skinHold * (g + lambda * (wg - g) - pg)
                outB = pb + skinHold * (b + lambda * (wb - b) - pb)
            } else {
                outR = pr
                outG = pg
                outB = pb
            }
        } else {
            // Black and white: a filtered grey can't be brighter than the source's brightest channel (no
            // mix of channels is), so the same ceiling holds it under that channel's room. A red cup lit
            // to near white by a red filter keeps its shading.
            toLinear(lL, a, bb, 1.0, tmp)
            val y = LookColor.srgbEncode((tmp[0] * R_W + tmp[1] * G_W + tmp[2] * B_W).coerceIn(0.0, 1.0))
            val k = if (y > 1e-6) ceiling(maxOf(r, maxOf(g, b)), y) / y else 1.0
            outR = LookColor.srgbEncode(tmp[0].coerceIn(0.0, 1.0)) * k
            outG = LookColor.srgbEncode(tmp[1].coerceIn(0.0, 1.0)) * k
            outB = LookColor.srgbEncode(tmp[2].coerceIn(0.0, 1.0)) * k
        }
        p.rgb?.let { (cr, cg, cb) ->
            outR = cr(outR)
            outG = cg(outG)
            outB = cb(outB)
        }
        if (!limitHighlights) {
            out[0] = outR
            out[1] = outG
            out[2] = outB
            return
        }
        out[0] = outR.coerceIn(0.0, 1.0)
        out[1] = outG.coerceIn(0.0, 1.0)
        out[2] = outB.coerceIn(0.0, 1.0)
    }

    /** OKLab to linear RGB; colours with a channel past [top] (or below 0) lose chroma, never hue or lightness. */
    private fun toLinear(l: Double, a: Double, b: Double, top: Double, tmp: DoubleArray) {
        LookColor.oklabToLinear(l, a, b, tmp)
        if (inGamut(tmp, top)) return
        var lo = 0.0
        var hi = 1.0
        repeat(GAMUT_STEPS) {
            val mid = (lo + hi) / 2.0
            LookColor.oklabToLinear(l, a * mid, b * mid, tmp)
            if (inGamut(tmp, top)) lo = mid else hi = mid
        }
        LookColor.oklabToLinear(l, a * lo, b * lo, tmp)
    }

    /** The largest OKLab chroma at lightness [l] along the hue direction ([ca], [cb]) with no channel above [top]. */
    private fun maxChroma(l: Double, ca: Double, cb: Double, tmp: DoubleArray, top: Double = 1.0): Double {
        var lo = 0.0
        var hi = ROLL_CHROMA_CAP
        repeat(GAMUT_STEPS) {
            val mid = (lo + hi) / 2.0
            LookColor.oklabToLinear(l, ca * mid, cb * mid, tmp)
            if (inGamut(tmp, top)) lo = mid else hi = mid
        }
        return lo
    }

    /**
     * Room-relative highlight ceiling for one channel, display terms: [src] is the photo's value,
     * [wanted] the look's. Darkening and any push within [CEIL_EXACT] of the room left above [src]
     * pass unchanged; a larger push rolls off smoothly (slope 1 at the knee) towards [CEIL_MAX] of
     * that room, so the output reaches 1.0 only where the photo already did.
     */
    internal fun ceiling(src: Double, wanted: Double): Double {
        if (wanted <= src) return wanted
        val room = 1.0 - src
        if (room <= 0.0) return 1.0
        val x = (wanted - src) / room
        if (x <= CEIL_EXACT) return wanted
        val span = CEIL_MAX - CEIL_EXACT
        return src + room * (CEIL_EXACT + span * kotlin.math.tanh((x - CEIL_EXACT) / span))
    }

    /**
     * Hue-keeping highlight ceiling. Each channel may use only part of its own room above the photo
     * (the per-channel [ceiling]). Cutting the channels one by one shrank their pushes by different
     * amounts and turned pale colours: Golden on a pale blue wall kept its blue cut but lost most of
     * its red push and went yellow (hue 59 to 85 degrees), Vivid pop's pale sky went cyan, and under
     * Cool the median pale colour turned 12 degrees. Here the colour keeps the look's OKLab hue
     * exactly: of the colours with that hue whose channels all stay inside their limits, it takes
     * the one nearest the look's own colour (OKLab distance), so near white a look gives up a little
     * colour and, where that keeps more of it, a little lightness, never hue. A channel's limit is
     * its per-channel ceiling, or the exact part of its room ([CEIL_EXACT]) when that is higher, so
     * no channel gets nearer white than the per-channel ceiling allowed and the gradation R1 kept is
     * kept.
     *
     * Near white (the photo's colour and the look's both under chroma [NEAR_WHITE]) the hue is always
     * kept: a few degrees on a wall or a white shirt read as a cast over the whole area, which a
     * distance measure does not see. Above that, keeping the hue exactly can cost more than the turn
     * it saves: under Golden the highlight of a bright yellow bottle in PRE-SHOT-13 (chroma 0.16,
     * though the look's roll-off asks for a pale 0.05) went from (254, 238, 166) to a darker grey
     * (211, 197, 166), 0.12 of lightness lost to save a turn of 0.017. So there both results are
     * measured against the look's colour ([seen]: lightness and colour differences, a turn of hue
     * weighted [HUE_WEIGHT] times) and the closer one is kept, with smooth blends where they tie
     * ([PICK_FROM] to [PICK_TO]) and up to [NEAR_WHITE_END]. Vivid skies keep their hue (a pale
     * blue sky under Vivid pop no longer goes cyan); the bottle keeps its colour and light.
     * Lightness may drop by at most [HUE_CEIL_L_SPAN]. [wr], [wg], [wb] are the look's display
     * values (may pass 1); writes display RGB into [out].
     */
    private fun hueKeepingCeiling(r: Double, g: Double, b: Double, wr: Double, wg: Double, wb: Double, tmp: DoubleArray, out: DoubleArray) {
        val limR = maxOf(ceiling(r, wr), r + CEIL_EXACT * (1.0 - r))
        val limG = maxOf(ceiling(g, wg), g + CEIL_EXACT * (1.0 - g))
        val limB = maxOf(ceiling(b, wb), b + CEIL_EXACT * (1.0 - b))
        if (wr <= limR && wg <= limG && wb <= limB) {
            out[0] = wr; out[1] = wg; out[2] = wb
            return
        }
        val cr = ceiling(r, wr)
        val cg = ceiling(g, wg)
        val cb = ceiling(b, wb)
        if (maxOf(wr - cr, wg - cg, wb - cb) < CEIL_INVISIBLE) {
            // The per-channel ceiling moved no channel by a tenth of an 8-bit level: nothing turned.
            out[0] = cr; out[1] = cg; out[2] = cb
            return
        }
        LookColor.linearToOklab(LookColor.srgbDecode(r), LookColor.srgbDecode(g), LookColor.srgbDecode(b), tmp)
        val srcChroma = hypot(tmp[1], tmp[2])
        LookColor.linearToOklab(decodeExt(wr), decodeExt(wg), decodeExt(wb), tmp)
        val lw = tmp[0]
        val aw = tmp[1]
        val bw = tmp[2]
        // Near white (the photo's colour and the look's both pale) the hue is always kept.
        val mayPick = LookColor.smoothstep(NEAR_WHITE, NEAR_WHITE_END, maxOf(hypot(aw, bw), srcChroma))
        // Channel k's display value at lightness l with u of the colour removed.
        // Compared in linear light, where the limits are decoded once (encoding is monotonic).
        val linR = decodeExt(limR) + 1e-9
        val linG = decodeExt(limG) + 1e-9
        val linB = decodeExt(limB) + 1e-9
        fun excess(l: Double, u: Double): Int {
            LookColor.oklabToLinear(l, (1.0 - u) * aw, (1.0 - u) * bw, tmp)
            var over = 0
            if (tmp[0] > linR) over = over or 1
            if (tmp[1] > linG) over = over or 2
            if (tmp[2] > linB) over = over or 4
            if (tmp[0] < -GAMUT_EPS || tmp[1] < -GAMUT_EPS || tmp[2] < -GAMUT_EPS) over = over or 8
            return over
        }
        // The least colour removed at lightness l that fits, or -1 when none fits there. Removing
        // colour brings the bright channels down and the dark ones up, so the amounts that fit form
        // one range: find its first point on a coarse scan, then its start by bisection.
        fun leastU(l: Double): Double {
            if (excess(l, 0.0) == 0) return 0.0
            if (excess(l, 1.0) == 0) {
                // Grey fits, so the range runs from its start to 1: bisect for the start.
                var lo = 0.0
                var hi = 1.0
                repeat(HUE_CEIL_BISECT) {
                    val mid = (lo + hi) / 2.0
                    if (excess(l, mid) == 0) hi = mid else lo = mid
                }
                return hi
            }
            var first = -1.0
            for (step in 1..HUE_CEIL_SCAN) {
                val t = step.toDouble() / HUE_CEIL_SCAN
                if (excess(l, t) == 0) { first = t; break }
            }
            if (first < 0.0) return -1.0
            var lo = first - 1.0 / HUE_CEIL_SCAN
            var hi = first
            repeat(HUE_CEIL_BISECT) {
                val mid = (lo + hi) / 2.0
                if (excess(l, mid) == 0) hi = mid else lo = mid
            }
            return hi
        }
        // Of the colours with the look's hue that fit, the one nearest the look's own (OKLab
        // distance): a little less lightness can keep much more of the colour. The distance falls
        // while lowering lightness lets colour back in and rises after, so a golden-section search
        // over lightness finds it, and the result moves smoothly from one LUT cell to the next.
        val cw = hypot(aw, bw)
        fun cost(l: Double): Double {
            val u = leastU(l)
            if (u < 0.0) return Double.MAX_VALUE
            val dl = lw - l
            val dc = u * cw
            return dl * dl + dc * dc
        }
        var lo = maxOf(0.0, lw - HUE_CEIL_L_SPAN)
        var hi = lw
        var bestL = lo
        var bestF = cost(lo)
        fun keep(x: Double, f: Double) { if (f < bestF) { bestF = f; bestL = x } }
        val gr = 0.6180339887498949
        var x1 = hi - gr * (hi - lo)
        var x2 = lo + gr * (hi - lo)
        var f1 = cost(x1).also { keep(x1, it) }
        var f2 = cost(x2).also { keep(x2, it) }
        repeat(HUE_CEIL_STEPS) {
            if (f1 <= f2) {
                hi = x2; x2 = x1; f2 = f1; x1 = hi - gr * (hi - lo); f1 = cost(x1); keep(x1, f1)
            } else {
                lo = x1; x1 = x2; f1 = f2; x2 = lo + gr * (hi - lo); f2 = cost(x2); keep(x2, f2)
            }
        }
        val l = bestL
        val u = leastU(l).let { if (it < 0.0) 1.0 else it }
        LookColor.oklabToLinear(l, (1.0 - u) * aw, (1.0 - u) * bw, tmp)
        val hr = minOf(encodeExt(maxOf(tmp[0], 0.0)), limR)
        val hg = minOf(encodeExt(maxOf(tmp[1], 0.0)), limG)
        val hb = minOf(encodeExt(maxOf(tmp[2], 0.0)), limB)
        // Keep whichever of the two looks closer to what the look asked for, a turn of hue counting
        // [HUE_WEIGHT] times a change of lightness or colour, and blend across the tie so that
        // neighbouring LUT points stay close.
        val keepHue = seen(hr, hg, hb, lw, aw, bw, tmp)
        val perChannel = seen(cr, cg, cb, lw, aw, bw, tmp)
        val toChannels = mayPick * if (perChannel <= 0.0) 1.0 else LookColor.smoothstep(PICK_FROM, PICK_TO, keepHue / perChannel)
        out[0] = hr + toChannels * (cr - hr)
        out[1] = hg + toChannels * (cg - hg)
        out[2] = hb + toChannels * (cb - hb)
    }

    /**
     * How far display colour ([r], [g], [b]) looks from the OKLab colour ([l], [a], [bb]): squared
     * differences of lightness and colour, with a turn of hue weighted [HUE_WEIGHT] times, as
     * CIEDE2000 weights hue above chroma, because a turned hue reads as a cast.
     */
    private fun seen(r: Double, g: Double, b: Double, l: Double, a: Double, bb: Double, tmp: DoubleArray): Double {
        LookColor.linearToOklab(decodeExt(r), decodeExt(g), decodeExt(b), tmp)
        val dl = tmp[0] - l
        val c0 = hypot(a, bb)
        val c1 = hypot(tmp[1], tmp[2])
        val de2 = dl * dl + (tmp[1] - a) * (tmp[1] - a) + (tmp[2] - bb) * (tmp[2] - bb)
        val dh2 = maxOf(0.0, de2 - dl * dl - (c1 - c0) * (c1 - c0))
        return dl * dl + (c1 - c0) * (c1 - c0) + HUE_WEIGHT * HUE_WEIGHT * dh2
    }

    /** sRGB decode that continues past 1.0, the inverse of [encodeExt]. */
    private fun decodeExt(v: Double): Double = when {
        v <= 0.0 -> 0.0
        v <= 1.0 -> LookColor.srgbDecode(v)
        else -> Math.pow((v + 0.055) / 1.055, 2.4)
    }

    /** The share of a channel's push ([wanted] - [src]) that its ceiling ([capped]) keeps; 1 when it was not pushed up. */
    private fun shrink(src: Double, wanted: Double, capped: Double): Double {
        val push = wanted - src
        if (push <= 1e-9 || src >= 1.0) return 1.0
        return ((capped - src) / push).coerceIn(0.0, 1.0)
    }

    /** sRGB encode that continues past 1.0 (and stays 0 below 0), so a push past white keeps its size. */
    private fun encodeExt(v: Double): Double = when {
        v <= 0.0 -> 0.0
        v <= 1.0 -> LookColor.srgbEncode(v)
        else -> 1.055 * Math.pow(v, 1.0 / 2.4) - 0.055
    }

    /** OKLab lightness (about mid-grey) below which a band's lightness step shrinks in proportion. */
    const val BAND_LUM_REF: Double = 0.55

    /** OKLab lightness below which a band's lightening step does nothing (deep shadows keep their level). */
    const val BAND_LIFT_FROM: Double = 0.25

    /** OKLab chroma from which a black-and-white look's colour filter ([LookRecipe.monoStops]) acts in full. */
    const val MONO_FULL_CHROMA: Double = 0.12

    /** Share of a channel's remaining room a look uses exactly, before the ceiling starts to roll off. */
    const val CEIL_EXACT: Double = 0.3

    /** Most of a channel's remaining room a look can ever use. */
    const val CEIL_MAX: Double = 0.5

    /** Linear value a look may push a channel to (gamut search) before the ceiling brings it back. */
    const val HEADROOM: Double = 1.25

    /**
     * How far past 1.0 (linear) a colour may be pushed before it loses chroma instead, for a colour whose
     * brightest source channel is [srcMax]: the full [HEADROOM] up to 0.9, shrinking to none at white.
     * A channel the photo already clipped has nothing above it, so a look that would push it further
     * desaturates that colour towards white (hue and lightness kept) rather than shifting its hue by
     * moving only the other channels; the ceiling then fits whatever room remains.
     */
    internal fun gamutTopFor(srcMax: Double): Double {
        val k = srcMax.coerceIn(GAMUT_TOP_FULL, 1.0)
        return 1.0 + (HEADROOM - 1.0) * (1.0 - k) / (1.0 - GAMUT_TOP_FULL)
    }

    private const val GAMUT_TOP_FULL = 0.9

    /** Share of the gamut's chroma reach below which added colour is kept exactly. */
    private const val ROLL_KNEE = 0.8
    private const val ROLL_MIN_CHROMA = 0.02
    private const val ROLL_CHROMA_CAP = 0.45
    private const val GAMUT_STEPS = 12
    /** How far below the look's lightness the hue-keeping ceiling may go to keep colour (OKLab L). */
    private const val HUE_CEIL_L_SPAN = 0.15
    /** OKLab chroma up to which a colour is near white and always keeps the look's hue. */
    private const val NEAR_WHITE = 0.10
    /** Chroma from which the ceiling picks freely between keeping the hue and the per-channel result. */
    private const val NEAR_WHITE_END = 0.16
    /** How much a turn of hue counts against a change of lightness or colour when picking a ceiling. */
    private const val HUE_WEIGHT = 2.0
    /** Hue-kept to per-channel cost ratio where the pick starts to move to the per-channel result. */
    private const val PICK_FROM = 0.8
    /** Ratio where the per-channel result is taken whole. */
    private const val PICK_TO = 1.25
    private const val HUE_CEIL_STEPS = 16
    /** Bisection steps for the colour the hue-keeping ceiling removes (1/1024 of it). */
    private const val HUE_CEIL_BISECT = 10
    private const val HUE_CEIL_SCAN = 24
    /** A tenth of an 8-bit level: a per-channel ceiling that moves no channel further turns nothing (skips the search). */
    private const val CEIL_INVISIBLE = 0.1 / 255.0
    private const val GAMUT_EPS = 1e-4

    private fun inGamut(c: DoubleArray, top: Double = 1.0): Boolean =
        c[0] >= -GAMUT_EPS && c[1] >= -GAMUT_EPS && c[2] >= -GAMUT_EPS && c[0] <= top + GAMUT_EPS && c[1] <= top + GAMUT_EPS && c[2] <= top + GAMUT_EPS

    /** Threads a bake is split across: up to four, leaving a core for the camera and the UI. Below normal priority,
     * but not the lowest, so a frame that waits on its look's first bake is not starved. */
    private val BAKE_THREADS: Int = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 4)

    private val bakers: ExecutorService by lazy {
        Executors.newFixedThreadPool(BAKE_THREADS) { r ->
            Thread(r, "look-bake").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 2 }
        }
    }

    /**
     * Bakes [recipe] into an [n]³ LUT (see class doc for the layout). Blue slices are baked side by
     * side on up to [threads] of [bakers], each with its own [Prepared] and buffers, so no state is
     * shared; every lattice point is computed exactly as in one pass, so the LUT is the same however
     * it is split.
     */
    fun bake(recipe: LookRecipe, n: Int = SIZE, keepNeutrals: Boolean = false, threads: Int = BAKE_THREADS): FloatArray {
        val lut = FloatArray(n * n * n * 3)
        val workers = minOf(threads, n)
        if (workers <= 1) {
            bakeSlices(recipe, n, keepNeutrals, 0, 1, lut)
            return lut
        }
        // Interleaved slices: the slow (bright, saturated) part of the cube is shared evenly.
        val jobs = (0 until workers).map { w -> bakers.submit { bakeSlices(recipe, n, keepNeutrals, w, workers, lut) } }
        jobs.forEach { it.get() }
        return lut
    }

    /** Bakes blue slices [first], [first] + [stride], ... of the [n]³ LUT into [lut]. */
    private fun bakeSlices(recipe: LookRecipe, n: Int, keepNeutrals: Boolean, first: Int, stride: Int, lut: FloatArray) {
        val p = Prepared(recipe)
        val out = DoubleArray(3)
        val src = DoubleArray(3)
        val lab = DoubleArray(3)
        val step = 1.0 / (n - 1)
        var bi = first
        while (bi < n) {
            var i = bi * n * n * 3
            for (gi in 0 until n) for (ri in 0 until n) {
                apply(p, ri * step, gi * step, bi * step, out)
                if (keepNeutrals && recipe.mono == null) lockNeutral(ri * step, gi * step, bi * step, out, src, lab)
                lut[i++] = out[0].toFloat()
                lut[i++] = out[1].toFloat()
                lut[i++] = out[2].toFloat()
            }
            bi += stride
        }
    }

    /**
     * Near-neutral colours keep their own colour ([out] is the look's result for display colour
     * r, g, b): greys, whites and pale creams take the look's lightness but keep their own OKLab
     * a/b, in full below chroma [NEUTRAL_LOCK_LOW] and fading to the full look by
     * [NEUTRAL_LOCK_HIGH]. Walls, paper and snow stay their colour; skin, sky and foliage keep the look.
     */
    private fun lockNeutral(r: Double, g: Double, b: Double, out: DoubleArray, src: DoubleArray, lab: DoubleArray) {
        LookColor.linearToOklab(LookColor.srgbDecode(r), LookColor.srgbDecode(g), LookColor.srgbDecode(b), src)
        val shade = shadedWhite(src[0], src[1], src[2])
        val keep = 1.0 - LookColor.smoothstep(
            NEUTRAL_LOCK_LOW + shade * SHADE_LOCK_LOW_EXTRA,
            NEUTRAL_LOCK_HIGH + shade * SHADE_LOCK_HIGH_EXTRA,
            hypot(src[1], src[2]),
        )
        if (keep <= 0.0) return
        LookColor.linearToOklab(LookColor.srgbDecode(out[0]), LookColor.srgbDecode(out[1]), LookColor.srgbDecode(out[2]), lab)
        LookColor.oklabToLinear(lab[0], lab[1] + keep * (src[1] - lab[1]), lab[2] + keep * (src[2] - lab[2]), lab)
        for (c in 0 until 3) out[c] = LookColor.srgbEncode(lab[c].coerceIn(0.0, 1.0)).coerceIn(0.0, 1.0)
        if (r == g && g == b && keep >= 1.0) {
            // A grey lattice point stays exactly grey: the OKLab round trip leaves the channels a
            // few 1e-7 apart, enough to round to different 8-bit levels in the GPU atlas.
            val grey = (out[0] + out[1] + out[2]) / 3.0
            out[0] = grey; out[1] = grey; out[2] = grey
        }
    }

    /**
     * How much a colour reads as a white surface in skylight shade (0..1): bright (OKLab L from
     * [SHADE_L_LOW] to [SHADE_L_HIGH]) and blue (hue within [SHADE_HUE_FULL] degrees of
     * [SHADE_HUE], fading out by [SHADE_HUE_ZERO]). Shaded snow, white walls and the shaded side of
     * clouds take their blue from the sky, not from the surface, so the neutral lock widens over
     * them ([SHADE_LOCK_LOW_EXTRA], [SHADE_LOCK_HIGH_EXTRA]) and a look's saturation leaves them as
     * the camera saw them. Warm hues (skin, sand) and darker blues (sea, deep sky) are untouched.
     * Pale horizon sky and haze have the same hue and chroma as shaded snow but sit lower (L 0.70
     * to 0.78 against snow's 0.72 to 0.84), so the window starts at L 0.76 and the extra range stays
     * narrow: a hazy horizon keeps all but 1 to 2 points of the look's saturation (IQ24).
     */
    internal fun shadedWhite(l: Double, a: Double, b: Double): Double {
        val bright = LookColor.smoothstep(SHADE_L_LOW, SHADE_L_HIGH, l)
        if (bright <= 0.0) return 0.0
        var d = abs(LookColor.hueDegrees(a, b) - SHADE_HUE) % 360.0
        if (d > 180.0) d = 360.0 - d
        return bright * (1.0 - LookColor.smoothstep(SHADE_HUE_FULL, SHADE_HUE_ZERO, d))
    }

    /**
     * Skin weight ([skinWeight], 0..1) of every grid colour, layout (b * n + g) * n + r. The GPU
     * reads it from the atlas's alpha channel, so above 100% strength skin is held at the
     * designed look with the same skin model the baker uses.
     */
    fun skinGrid(n: Int = SIZE): FloatArray {
        val grid = FloatArray(n * n * n)
        val lab = DoubleArray(3)
        val step = 1.0 / (n - 1)
        var i = 0
        for (bi in 0 until n) for (gi in 0 until n) for (ri in 0 until n) {
            LookColor.linearToOklab(LookColor.srgbDecode(ri * step), LookColor.srgbDecode(gi * step), LookColor.srgbDecode(bi * step), lab)
            grid[i++] = skinWeight(lab[0], hypot(lab[1], lab[2]), LookColor.hueDegrees(lab[1], lab[2])).toFloat()
        }
        return grid
    }

    /**
     * The LUT as an RGBA8 image for the GPU: [n] blue slices side by side, so width n·n and
     * height n; pixel (b·n + r, g) holds the output for input (r, g, b) in RGB and the input's
     * skin weight in alpha.
     */
    fun atlas(lut: FloatArray, n: Int = SIZE, skin: FloatArray = skinGrid(n)): ByteArray {
        val bytes = ByteArray(n * n * n * 4)
        val width = n * n
        for (bi in 0 until n) for (gi in 0 until n) for (ri in 0 until n) {
            val cell = (bi * n + gi) * n + ri
            val dst = (gi * width + bi * n + ri) * 4
            for (ch in 0 until 3) bytes[dst + ch] = toByte(lut[cell * 3 + ch])
            bytes[dst + 3] = toByte(skin[cell])
        }
        return bytes
    }

    private fun toByte(v: Float): Byte = (v * 255f + 0.5f).toInt().coerceIn(0, 255).toByte()

    /** Tetrahedral lookup of a one-value-per-cell [grid] (such as [skinGrid]) at display colour (r, g, b), as the shader reads the skin field. */
    fun sampleScalar(grid: FloatArray, n: Int, r: Float, g: Float, b: Float): Float = tetrahedral(n, r, g, b) { grid[it] }

    /**
     * Tetrahedral lookup of display colour (r, g, b) in [lut], as the shader does it; writes [out].
     *
     * Tetrahedral, not trilinear: each cube cell is split into six tetrahedra along its grey
     * diagonal and the colour is mixed from the four corners of the one it falls in. A grey input
     * therefore reads only lattice points on the grey axis, so a look that keeps greys neutral
     * keeps them neutral between lattice points too, and a pale colour is mixed from its own
     * neighbours rather than from the far corners of the cell. On the 33-point lattice this
     * cuts the hue error near white by about a third (worst 1% of pale colours 4.4 to 3.2 degrees
     * on Cool, 4.5 to 2.6 on Golden; docs/design/look-highlight-hue.md). Grading tools such as
     * Resolve read LUTs the same way.
     */
    fun sample(lut: FloatArray, n: Int, r: Float, g: Float, b: Float, out: FloatArray) {
        out[0] = tetrahedral(n, r, g, b) { lut[it * 3] }
        out[1] = tetrahedral(n, r, g, b) { lut[it * 3 + 1] }
        out[2] = tetrahedral(n, r, g, b) { lut[it * 3 + 2] }
    }

    /**
     * Mixes the values [at] returns for lattice cells (index (b * n + g) * n + r) over the
     * tetrahedron of the cell that display colour (r, g, b) falls in, largest fraction first.
     */
    private inline fun tetrahedral(n: Int, r: Float, g: Float, b: Float, at: (Int) -> Float): Float {
        val pr = r.coerceIn(0f, 1f) * (n - 1)
        val pg = g.coerceIn(0f, 1f) * (n - 1)
        val pb = b.coerceIn(0f, 1f) * (n - 1)
        val r0 = floor(pr).toInt().coerceIn(0, n - 2)
        val g0 = floor(pg).toInt().coerceIn(0, n - 2)
        val b0 = floor(pb).toInt().coerceIn(0, n - 2)
        val x = pr - r0
        val y = pg - g0
        val z = pb - b0
        val base = (b0 * n + g0) * n + r0
        val dr = 1
        val dg = n
        val db = n * n
        val c000 = at(base)
        val c111 = at(base + dr + dg + db)
        return if (x >= y) {
            when {
                y >= z -> (1f - x) * c000 + (x - y) * at(base + dr) + (y - z) * at(base + dr + dg) + z * c111
                x >= z -> (1f - x) * c000 + (x - z) * at(base + dr) + (z - y) * at(base + dr + db) + y * c111
                else -> (1f - z) * c000 + (z - x) * at(base + db) + (x - y) * at(base + dr + db) + y * c111
            }
        } else {
            when {
                z > y -> (1f - z) * c000 + (z - y) * at(base + db) + (y - x) * at(base + dg + db) + x * c111
                z > x -> (1f - y) * c000 + (y - z) * at(base + dg) + (z - x) * at(base + dg + db) + x * c111
                else -> (1f - y) * c000 + (y - x) * at(base + dg) + (x - z) * at(base + dr + dg) + z * c111
            }
        }
    }
}
