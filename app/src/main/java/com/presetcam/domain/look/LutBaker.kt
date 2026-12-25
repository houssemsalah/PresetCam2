package com.presetcam.domain.look

import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Turns a [LookRecipe] into a 3D LUT: for every point of an N×N×N grid of display colours it
 * runs the full grade (white balance in linear light, tone curve, HSL bands, saturation and
 * vibrance, split toning, skin protection, gamut mapping, RGB curves) and stores the result.
 * The GPU then grades any pixel with one trilinear lookup, so preview, video and photos all
 * get the same, rich maths for the cost of two texture reads.
 *
 * LUT layout: index ((b * n + g) * n + r) * 3, values in 0..1.
 */
object LutBaker {
    const val SIZE: Int = 33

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
        internal val weights = DoubleArray(LookRecipe.BANDS)
    }

    /**
     * How much of skin's colour range a source colour is in, 0..1 (OKLab L, chroma, hue). Covers every
     * complexion of the Monk Skin Tone scale fully (R13): the deepest tones (L 0.26-0.32, chroma
     * 0.011-0.018) and the lightest (chroma 0.015) fell outside the former lightness and chroma gates
     * and got no protection at all, and light skin with a yellow undertone (hue 85) only two thirds.
     * The hue gate reaches 110-126 degrees because the look is baked on a 33-point lattice and read
     * back with trilinear interpolation: the lattice points around a yellow-toned skin colour (MST 3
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

    /** Grades one display sRGB colour (0..1) and writes the result into [out]. */
    fun apply(p: Prepared, r: Double, g: Double, b: Double, out: DoubleArray) {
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
        val knee = kneeFor(maxOf(lr, maxOf(lg, lb)))
        val top = topFor(knee)

        lr *= p.gains[0]
        lg *= p.gains[1]
        lb *= p.gains[2]
        val mono = rec.mono
        if (mono != null) {
            val grey = lr * mono[0] + lg * mono[1] + lb * mono[2]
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
        lL += dl * chromaWeight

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

        // Back to RGB. Highlight shoulder: a bright pale colour that a warm or bright look pushes
        // past white (a lit wall, a white shirt) is compressed channel by channel into the top of
        // the range, as film's shoulder does, instead of being cut flat at 255. Measured on the
        // phone run's indoor selfie: Golden, Bright, Fresh food and Soft glow had left a quarter to
        // almost half of the frame with a channel at 254 or more, a flat peach or white wall.
        // Blown whites (held above) keep their 255. Skin, and pale warm surfaces that read as skin
        // (a cream wall), take a hue-exact shoulder instead: the whole colour is scaled so its
        // brightest channel follows the curve, since a per-channel shoulder turns bright skin
        // towards yellow.
        if (mono == null && hold < 1.0) {
            toLinear(lL, a, bb, top, tmp)
            val k = 1.0 - hold
            val m = maxOf(tmp[0], maxOf(tmp[1], tmp[2]))
            val scale = if (m > knee) shoulder(m, knee, top) / m else 1.0
            for (i in 0..2) {
                val perChannel = shoulder(tmp[i], knee, top)
                val wanted = perChannel + skinHold * (tmp[i] * scale - perChannel)
                tmp[i] += k * (wanted - tmp[i])
            }
        } else {
            toLinear(lL, a, bb, 1.0, tmp)
        }
        var outR = LookColor.srgbEncode(tmp[0].coerceIn(0.0, 1.0))
        var outG = LookColor.srgbEncode(tmp[1].coerceIn(0.0, 1.0))
        var outB = LookColor.srgbEncode(tmp[2].coerceIn(0.0, 1.0))
        p.rgb?.let { (cr, cg, cb) ->
            outR = cr(outR)
            outG = cg(outG)
            outB = cb(outB)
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
     * Linear-light shoulder: identity up to [SHOULDER_KNEE], then a rational curve with slope 1 at
     * the knee that reaches 1.0 at [HEADROOM], so values up to the headroom keep their gradation.
     * Pure white lands at about 0.96 linear (250 in 8 bits), the way the phones' own rendering
     * keeps paper white just under the top.
     */
    internal fun shoulder(v: Double, knee: Double = SHOULDER_KNEE, top: Double = HEADROOM): Double {
        if (v <= knee) return v
        val room = 1.0 - knee
        val reach = top - knee
        if (room < 1e-6 || reach <= room + 1e-9) return minOf(v, 1.0)
        val t = minOf(v, top) - knee
        return knee + t / (1.0 + t * (reach - room) / (room * reach))
    }

    /**
     * Where the shoulder starts for a colour whose brightest source channel is [srcMax] (linear):
     * never below its own brightness, so a look that leaves a colour alone (Natural, or a channel
     * the look didn't lift) never has it pulled down.
     */
    internal fun kneeFor(srcMax: Double): Double = maxOf(SHOULDER_KNEE, minOf(srcMax, 1.0))

    /** Headroom that goes with [knee]: the full [HEADROOM] at the usual knee, none at white. */
    internal fun topFor(knee: Double): Double = 1.0 + (HEADROOM - 1.0) * (1.0 - knee) / (1.0 - SHOULDER_KNEE)

    /** Linear value where the highlight shoulder starts (0.955 in display terms). */
    const val SHOULDER_KNEE: Double = 0.9

    /** Linear value a look may push a channel to before the shoulder brings it to 1.0. */
    const val HEADROOM: Double = 1.25

    /** Share of the gamut's chroma reach below which added colour is kept exactly. */
    private const val ROLL_KNEE = 0.8
    private const val ROLL_MIN_CHROMA = 0.02
    private const val ROLL_CHROMA_CAP = 0.45
    private const val GAMUT_STEPS = 12
    private const val GAMUT_EPS = 1e-4

    private fun inGamut(c: DoubleArray, top: Double = 1.0): Boolean =
        c[0] >= -GAMUT_EPS && c[1] >= -GAMUT_EPS && c[2] >= -GAMUT_EPS && c[0] <= top + GAMUT_EPS && c[1] <= top + GAMUT_EPS && c[2] <= top + GAMUT_EPS

    /** Bakes [recipe] into an [n]³ LUT (see class doc for the layout). */
    fun bake(recipe: LookRecipe, n: Int = SIZE): FloatArray {
        val p = Prepared(recipe)
        val lut = FloatArray(n * n * n * 3)
        val out = DoubleArray(3)
        val step = 1.0 / (n - 1)
        var i = 0
        for (bi in 0 until n) for (gi in 0 until n) for (ri in 0 until n) {
            apply(p, ri * step, gi * step, bi * step, out)
            lut[i++] = out[0].toFloat()
            lut[i++] = out[1].toFloat()
            lut[i++] = out[2].toFloat()
        }
        return lut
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

    /** Trilinear lookup of a one-value-per-cell [grid] (such as [skinGrid]) at display colour (r, g, b). */
    fun sampleScalar(grid: FloatArray, n: Int, r: Float, g: Float, b: Float): Float {
        val pr = r.coerceIn(0f, 1f) * (n - 1)
        val pg = g.coerceIn(0f, 1f) * (n - 1)
        val pb = b.coerceIn(0f, 1f) * (n - 1)
        val r0 = floor(pr).toInt().coerceIn(0, n - 2)
        val g0 = floor(pg).toInt().coerceIn(0, n - 2)
        val b0 = floor(pb).toInt().coerceIn(0, n - 2)
        val fr = pr - r0
        val fg = pg - g0
        val fb = pb - b0
        fun at(db: Int, dg: Int, dr: Int): Float = grid[((b0 + db) * n + g0 + dg) * n + r0 + dr]
        val c00 = at(0, 0, 0) + (at(0, 0, 1) - at(0, 0, 0)) * fr
        val c01 = at(0, 1, 0) + (at(0, 1, 1) - at(0, 1, 0)) * fr
        val c10 = at(1, 0, 0) + (at(1, 0, 1) - at(1, 0, 0)) * fr
        val c11 = at(1, 1, 0) + (at(1, 1, 1) - at(1, 1, 0)) * fr
        val c0 = c00 + (c01 - c00) * fg
        val c1 = c10 + (c11 - c10) * fg
        return c0 + (c1 - c0) * fb
    }

    /** Trilinear lookup of display colour (r, g, b) in [lut], as the shader does it; writes [out]. */
    fun sample(lut: FloatArray, n: Int, r: Float, g: Float, b: Float, out: FloatArray) {
        val pr = r.coerceIn(0f, 1f) * (n - 1)
        val pg = g.coerceIn(0f, 1f) * (n - 1)
        val pb = b.coerceIn(0f, 1f) * (n - 1)
        val r0 = floor(pr).toInt().coerceIn(0, n - 2)
        val g0 = floor(pg).toInt().coerceIn(0, n - 2)
        val b0 = floor(pb).toInt().coerceIn(0, n - 2)
        val fr = pr - r0
        val fg = pg - g0
        val fb = pb - b0
        for (ch in 0 until 3) {
            fun at(db: Int, dg: Int, dr: Int): Float = lut[(((b0 + db) * n + g0 + dg) * n + r0 + dr) * 3 + ch]
            val c00 = at(0, 0, 0) + (at(0, 0, 1) - at(0, 0, 0)) * fr
            val c01 = at(0, 1, 0) + (at(0, 1, 1) - at(0, 1, 0)) * fr
            val c10 = at(1, 0, 0) + (at(1, 0, 1) - at(1, 0, 0)) * fr
            val c11 = at(1, 1, 0) + (at(1, 1, 1) - at(1, 1, 0)) * fr
            val c0 = c00 + (c01 - c00) * fg
            val c1 = c10 + (c11 - c10) * fg
            out[ch] = c0 + (c1 - c0) * fb
        }
    }
}
