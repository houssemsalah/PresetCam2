package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.edit.ColorMath
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Natural everyday makeup in one slider: tinted lips, a soft blush, fuller brows and a fine lash
 * line. Colour is laid on in OKLab like a translucent product: lightness is scaled, never
 * replaced, so lip lines, pores and brow hairs keep their own texture and light. At 45 it reads
 * as "fresh", at 100 as clearly made up, never as a mask.
 */
object Makeup {
    /**
     * A lip and blush shade. The lip colour is the OKLab a/b a lipstick of that shade shows on a
     * mid lip, and [lipDepth] how much it darkens the lip; the blush is an a/b shift on skin.
     */
    enum class Shade(val label: String, val lipA: Float, val lipB: Float, val lipDepth: Float, val blushA: Float, val blushB: Float) {
        ROSE("Rose", 0.135f, 0.030f, 0.90f, 0.058f, -0.002f),
        CORAL("Coral", 0.125f, 0.075f, 0.93f, 0.052f, 0.014f),
        BERRY("Berry", 0.150f, 0.000f, 0.80f, 0.060f, -0.010f),
        NUDE("Nude", 0.065f, 0.040f, 0.95f, 0.036f, 0.004f),
    }

    fun apply(image: RgbImage, c: FaceContours, skin: Plane, amount: Float, shade: Shade = Shade.ROSE): Boolean {
        if (amount <= 0f) return false
        val a = amount.coerceIn(0f, 1f)
        val f = FaceFrame(c)
        lips(image, c, f, a, shade)
        blush(image, f, skin, a, shade)
        brows(image, c, f, a)
        lashLine(image, c, f, a)
        return true
    }

    /**
     * Lip colour: a/b move toward the shade by the slider and lightness is scaled by the shade's
     * depth, so every lip gets the same visible tint (the old pull in Cb/Cr toward a target near
     * natural lip colour barely moved real lips). Teeth and gloss highlights are found relative to
     * this mouth's own lips, not by a fixed brightness, so a bright, well-lit lip is still tinted.
     *
     * Three things keep it a lipstick on every face (review T2):
     * - The shade's chroma follows the lip's own depth. A translucent product over a deeper lip
     *   shows deeper and less vivid; a fixed chroma turned deep lips neon (Rose at 100 on a lip at
     *   OKLab L 0.44 had a green channel of 24 of 255) and pushed Berry out of the sRGB gamut.
     * - The edge comes from the image, not a blur of the outline: near the outline each pixel is
     *   tinted by how lip-coloured it is (between the skin just outside and this lip's core), so
     *   no colour lands on skin when the outline is a little wide, the lip's real edge is still
     *   reached when it is a little narrow, and the edge is as soft as the lip's own.
     * - A colour outside sRGB loses chroma at its own lightness and hue, never a channel clip.
     */
    fun lips(image: RgbImage, c: FaceContours, f: FaceFrame, amount: Float, shade: Shade) {
        val polygon = c.lipsPolygon()
        val lipBox = Box.around(polygon)
        val lipWidth = lipBox.width
        if (lipWidth < 6f) return
        val band = max(2, (lipWidth * LIP_BAND).roundToInt())
        val margin = 2 * band + 2
        val x0 = max(0, floor(lipBox.left).toInt() - margin)
        val y0 = max(0, floor(lipBox.top).toInt() - margin)
        val x1 = min(image.width - 1, ceil(lipBox.right).toInt() + margin)
        val y1 = min(image.height - 1, ceil(lipBox.bottom).toInt() + margin)
        if (x1 <= x0 || y1 <= y0) return
        val w = x1 - x0 + 1
        val h = y1 - y0 + 1
        val shift = Pt(-x0.toFloat(), -y0.toFloat())
        val lips = Plane(w, h).also { Raster.fillPolygon(it, polygon.map { p -> p + shift }, 1f) }
        val mouth = Plane(w, h).also { Raster.fillPolygon(it, c.mouthPolygon().map { p -> p + shift }, 1f) }
        val core = Raster.minFilter(lips, band)
        val reach = Raster.maxFilter(lips, band)
        val ring = Raster.maxFilter(lips, 2 * band)
        val mouthWide = Raster.maxFilter(mouth, band)
        val n = w * h
        val lab = FloatArray(3 * n)
        val tmp = FloatArray(3)
        for (j in 0 until h) for (i in 0 until w) {
            val k = j * w + i
            if (ring.values[k] <= 0f) continue
            val o = (y0 + j) * image.width + x0 + i
            ColorMath.linearToOklab(ColorMath.toLinear(image.r.values[o]), ColorMath.toLinear(image.g.values[o]), ColorMath.toLinear(image.b.values[o]), tmp)
            lab[3 * k] = tmp[0]; lab[3 * k + 1] = tmp[1]; lab[3 * k + 2] = tmp[2]
        }
        // This mouth's lip colour (well inside the outline, away from teeth) and the skin around it.
        val lipL = ArrayList<Float>(); val lipA = ArrayList<Float>(); val lipB = ArrayList<Float>()
        val skinL = ArrayList<Float>(); val skinA = ArrayList<Float>(); val skinB = ArrayList<Float>()
        for (k in 0 until n) {
            if (core.values[k] > 0f && mouthWide.values[k] <= 0f) { lipL += lab[3 * k]; lipA += lab[3 * k + 1]; lipB += lab[3 * k + 2] }
            else if (ring.values[k] > 0f && reach.values[k] <= 0f) { skinL += lab[3 * k]; skinA += lab[3 * k + 1]; skinB += lab[3 * k + 2] }
        }
        if (lipL.isEmpty()) for (k in 0 until n) if (lips.values[k] > 0f && mouth.values[k] <= 0f) { lipL += lab[3 * k]; lipA += lab[3 * k + 1]; lipB += lab[3 * k + 2] }
        if (lipL.isEmpty()) return
        val mL = median(lipL); val mA = median(lipA); val mB = median(lipB)
        // Lip against skin: a/b and, at half weight, lightness. Too little difference (a nude lip
        // on similar skin) and the outline alone draws the edge.
        val guided = skinL.size >= MIN_RING_PIXELS
        val dL = if (guided) (mL - median(skinL)) * LIP_L_WEIGHT else 0f
        val dA = if (guided) mA - median(skinA) else 0f
        val dB = if (guided) mB - median(skinB) else 0f
        val dd = dL * dL + dA * dA + dB * dB
        val useImage = guided && dd >= LIP_MIN_CONTRAST * LIP_MIN_CONTRAST
        val sL = mL - dL / LIP_L_WEIGHT; val sA = mA - dA; val sB = mB - dB
        // The lip band between the outer and inner outlines, drawn with smooth (supersampled)
        // edges: a pixel the outline crosses takes the share of it inside, nothing outside it.
        val cover = smoothFill(w, h, polygon.map { p -> p + shift }, c.mouthPolygon().map { p -> p + shift })
        val inside = cover
        // Just past the outline (a couple of pixels, landmarks are rarely closer) the image may
        // carry a soft real lip edge on: lip-coloured pixels there take the colour, fading out.
        val past = if (useImage) Raster.softBlur(cover, max(1, (lipWidth * LIP_PAST).roundToInt())) else null
        // How deep into the lip band: near the outlines the image may still hold a pixel back (an
        // outline drawn too wide over skin, a dark open mouth); deep inside the whole lip takes it.
        val deep = Raster.softBlur(cover, band)
        // The shade on this lip: chroma follows the lip's depth, as a translucent colour does.
        val depthScale = (mL / LIP_REF_L).coerceIn(LIP_MIN_SCALE, 1f)
        val targetA = shade.lipA * depthScale
        val targetB = shade.lipB * depthScale
        val k0 = min(1f, amount * LIP_STRENGTH)
        for (j in 0 until h) for (i in 0 until w) {
            val k = j * w + i
            val m0 = inside.values[k]
            if (m0 <= 0f && (past == null || past.values[k] <= 0f || ring.values[k] <= 0f)) continue
            val m = if (past == null) m0 else {
                // Lip-likeness on a 3x3 mean, so sensor noise does not speckle the edge: how far the
                // pixel lies from the skin toward this lip's colour.
                var l = 0f; var a = 0f; var b = 0f; var cnt = 0
                for (dy in -1..1) for (dx in -1..1) {
                    val yy = j + dy; val xx = i + dx
                    if (yy < 0 || yy >= h || xx < 0 || xx >= w) continue
                    val q = yy * w + xx
                    if (ring.values[q] <= 0f) continue
                    l += lab[3 * q]; a += lab[3 * q + 1]; b += lab[3 * q + 2]; cnt++
                }
                val pl = (l / cnt - sL) * LIP_L_WEIGHT; val pa = a / cnt - sA; val pb = b / cnt - sB
                val t = (pl * dL + pa * dA + pb * dB) / dd
                val like = Raster.smoothstep(LIP_LIKE_LOW, LIP_LIKE_HIGH, t)
                val keep = Raster.smoothstep(DEEP_LOW, DEEP_HIGH, deep.values[k])
                // Into the mouth no further than at the outer edge: blurred tooth edges and gums read
                // as lip-coloured and would take a pink rim.
                max(m0 * (like + keep * (1f - like)), like * Raster.smoothstep(PAST_LOW, 0.5f, past.values[k]))
            }
            if (m <= 0f) continue
            val l = lab[3 * k]
            val aa = lab[3 * k + 1]
            val bb = lab[3 * k + 2]
            val chroma = sqrt(aa * aa + bb * bb)
            // Teeth: brighter than the lips and nearly neutral. Gloss: much brighter than the lips.
            val teeth = Raster.smoothstep(mL + 0.03f, mL + 0.10f, l) * (1f - Raster.smoothstep(0.025f, 0.055f, chroma))
            val gloss = GLOSS_KEEP * Raster.smoothstep(mL + 0.08f, mL + 0.20f, l)
            // An open mouth: much darker than the lips and inside the outline.
            val dark = 1f - Raster.smoothstep(mL - DARK_BELOW, mL - DARK_BELOW + 0.1f, l)
            val wgt = m * k0 * (1f - max(max(teeth, gloss), dark))
            if (wgt <= 0f) continue
            val outL = l * (1f - wgt * (1f - shade.lipDepth))
            inGamut(outL, aa + wgt * (targetA - aa), bb + wgt * (targetB - bb), tmp)
            val o = (y0 + j) * image.width + x0 + i
            image.r.values[o] = ColorMath.toSrgb(tmp[0]).coerceIn(0f, 1f)
            image.g.values[o] = ColorMath.toSrgb(tmp[1]).coerceIn(0f, 1f)
            image.b.values[o] = ColorMath.toSrgb(tmp[2]).coerceIn(0f, 1f)
        }
    }

    /** The lips polygon minus the mouth, area-covered per pixel (4x4 samples), on a [w] x [h] crop. */
    private fun smoothFill(w: Int, h: Int, lips: List<Pt>, mouth: List<Pt>): Plane {
        val f = SUPERSAMPLE.toFloat()
        val big = Plane(w * SUPERSAMPLE, h * SUPERSAMPLE)
        Raster.fillPolygon(big, lips.map { Pt(it.x * f, it.y * f) }, 1f)
        Raster.fillPolygon(big, mouth.map { Pt(it.x * f, it.y * f) }, 0f)
        return Raster.downsample(big, SUPERSAMPLE)
    }

    /**
     * Linear RGB for an OKLab colour, with chroma reduced at the same lightness and hue until it
     * fits sRGB: a channel clip would shift the hue (a deep rose turning brown or magenta).
     */
    internal fun inGamut(l: Float, a: Float, b: Float, out: FloatArray) {
        ColorMath.oklabToLinear(l, a, b, out)
        if (fits(out)) return
        var lo = 0f
        var hi = 1f
        repeat(GAMUT_STEPS) {
            val mid = 0.5f * (lo + hi)
            ColorMath.oklabToLinear(l, a * mid, b * mid, out)
            if (fits(out)) lo = mid else hi = mid
        }
        ColorMath.oklabToLinear(l, a * lo, b * lo, out)
    }

    private fun fits(c: FloatArray): Boolean = c[0] in -GAMUT_EPS..1f + GAMUT_EPS && c[1] in -GAMUT_EPS..1f + GAMUT_EPS && c[2] in -GAMUT_EPS..1f + GAMUT_EPS

    private fun median(v: ArrayList<Float>): Float { v.sort(); return v[v.size / 2] }

    /**
     * A soft flush on the apples of the cheeks, only on skin, never on the eyes. Each cheek is
     * placed from its own side of the face: below that eye, a fifth of the way from the eye to
     * the face's edge at that height, and sized by that side's width. On a turned head the far
     * cheek is narrower in the picture, and a blush placed symmetrically about the eyes ran off
     * it toward the ear and hair (review T2).
     */
    fun blush(image: RgbImage, f: FaceFrame, skin: Plane, amount: Float, shade: Shade) {
        val soft = Plane(image.width, image.height)
        val angle = kotlin.math.atan2(f.axis.y, f.axis.x)
        val down = f.mouthDown * BLUSH_DOWN
        val faceHeight = (f.chinDown - f.foreheadDown).coerceAtLeast(0.5f) * f.faceWidth
        val ry = BLUSH_RY_OF_HEIGHT * faceHeight
        val middle = f.side(f.mouth)
        val oval = f.contours.oval
        listOf(-1f, 1f).forEach { s ->
            val eye = if (s < 0f) f.contours.leftEyeCenter else f.contours.rightEyeCenter
            // The face's edge on this side, at the blush's height.
            val near = oval.filter { (f.side(it) - middle) * s > 0f }.sortedBy { kotlin.math.abs(f.dn(it) - down) }.take(2)
            val edge = if (near.isEmpty()) middle + s * DEFAULT_HALF else near.map { f.side(it) }.average().toFloat()
            val half = kotlin.math.abs(edge - middle)
            val eyeSide = f.side(eye)
            // Kept on the cheek even where the detector puts the far eye near the face's edge.
            val fromMiddle = ((eyeSide + BLUSH_TOWARD_EDGE * (edge - eyeSide) - middle) * s).coerceIn(BLUSH_MIN_OF_HALF * half, BLUSH_MAX_OF_HALF * half)
            val centreSide = middle + s * fromMiddle
            val rx = BLUSH_RX_OF_HALF * half * f.faceWidth
            if (rx < 1f) return@forEach
            // Each cheek is feathered for its own size, so a narrow far cheek keeps its flush.
            val area = Plane(image.width, image.height)
            Raster.fillPolygon(area, FaceContours.ellipse(f.at(centreSide, down), rx, ry, angle + s * BLUSH_TILT), 1f)
            val feather = min(faceHeight * BLUSH_FEATHER_OF_HEIGHT, rx * BLUSH_FEATHER_OF_RX)
            val blurred = Raster.softBlur(area, max(1, feather.roundToInt()))
            for (i in 0 until soft.size) soft.values[i] = max(soft.values[i], blurred.values[i])
        }
        val tmp = FloatArray(3)
        // A flush is visible early and then builds slowly, as a brushed-on blush does.
        val strength = BLUSH_STRENGTH * amount.toDouble().pow(BLUSH_CURVE).toFloat()
        for (i in 0 until soft.size) {
            val m = soft.values[i] * skin.values[i]
            if (m <= 0f) continue
            val w = m * strength
            ColorMath.linearToOklab(ColorMath.toLinear(image.r.values[i]), ColorMath.toLinear(image.g.values[i]), ColorMath.toLinear(image.b.values[i]), tmp)
            ColorMath.oklabToLinear(tmp[0] * (1f - w * BLUSH_DEEPEN), tmp[1] + w * shade.blushA, tmp[2] + w * shade.blushB, tmp)
            image.r.values[i] = ColorMath.toSrgb(tmp[0]).coerceIn(0f, 1f)
            image.g.values[i] = ColorMath.toSrgb(tmp[1]).coerceIn(0f, 1f)
            image.b.values[i] = ColorMath.toSrgb(tmp[2]).coerceIn(0f, 1f)
        }
    }

    /** Fuller brows: the hairs that are there get a little denser; bare skin in the brow barely changes. */
    fun brows(image: RgbImage, c: FaceContours, f: FaceFrame, amount: Float) {
        val polygons = listOf(c.leftBrowPolygon(), c.rightBrowPolygon()).filter { it.size >= 3 }
        if (polygons.isEmpty()) return
        val area = Plane(image.width, image.height)
        polygons.forEach { Raster.fillPolygon(area, FaceContours.scaled(it, 1.1f), 1f) }
        val soft = Raster.softBlur(area, max(1, (f.faceWidth * 0.012f).roundToInt()))
        val ycc = RetouchEngine.Ycc.of(image)
        val around = Raster.softBlur(ycc.y, max(2, (f.faceWidth * 0.05f).roundToInt()))
        for (i in 0 until soft.size) {
            val m = soft.values[i]
            if (m <= 0f) continue
            val y = ycc.y.values[i]
            val hair = max(0f, around.values[i] - y)
            // Only where brow hairs are: bare skin inside the outline never turns grey.
            val present = Raster.smoothstep(BROW_HAIR_LOW, BROW_HAIR_HIGH, hair)
            ycc.y.values[i] = y - m * amount * present * (BROW_DENSITY * hair + BROW_FILL * y)
        }
        ycc.writeTo(image, soft)
    }

    /** A fine, soft lash line along each upper lid, densest at the outer corner. */
    fun lashLine(image: RgbImage, c: FaceContours, f: FaceFrame, amount: Float) {
        val band = Plane(image.width, image.height)
        listOf(c.leftEye, c.rightEye).filter { it.size >= 4 }.forEach { eye ->
            val centre = FaceContours.centroid(eye)
            val upper = eye.filter { f.dn(it) <= f.dn(centre) }.sortedBy { f.side(it) }
            if (upper.size < 2) return@forEach
            val eyeWidth = (f.side(upper.last()) - f.side(upper.first())) * f.faceWidth
            val thick = max(1f, eyeWidth * LASH_THICK)
            val outerIsLeft = f.side(centre) < 0f
            for (k in 0 until upper.size - 1) {
                val a = upper[k]
                val b = upper[k + 1]
                val t = (k + 0.5f) / (upper.size - 1)
                val outer = if (outerIsLeft) 1f - t else t
                val w = thick * (0.6f + 0.6f * outer)
                val lift = f.vec(0f, -w * 0.5f / f.faceWidth)
                Raster.fillPolygon(band, listOf(a, b, b + lift + lift, a + lift + lift), 0.6f + 0.4f * outer)
            }
        }
        val soft = Raster.softBlur(band, 1)
        val ycc = RetouchEngine.Ycc.of(image)
        for (i in 0 until soft.size) {
            val m = soft.values[i]
            if (m <= 0f) continue
            ycc.y.values[i] *= 1f - m * amount * LASH_DARKEN
            ycc.cb.values[i] *= 1f - m * amount * 0.5f
            ycc.cr.values[i] *= 1f - m * amount * 0.5f
        }
        ycc.writeTo(image, soft)
    }

    /** Slider to lip opacity: 45 lays the shade at 0.59, 77 and above at full. */
    const val LIP_STRENGTH = 1.3f
    /** Width of the band around the lip outline where the image draws the edge, of the lip width. */
    private const val LIP_BAND = 0.04f
    private const val LIP_L_WEIGHT = 0.5f
    private const val LIP_MIN_CONTRAST = 0.012f
    private const val LIP_LIKE_LOW = 0.25f
    private const val LIP_LIKE_HIGH = 0.75f
    private const val DARK_BELOW = 0.25f
    /** Depth into the lip band (a blur of it) past which the image no longer holds a pixel back. */
    private const val DEEP_LOW = 0.9f
    private const val DEEP_HIGH = 0.995f
    private const val SUPERSAMPLE = 4
    /** How far past the outline, as a share of the lip width, a soft real lip edge may carry the colour. */
    private const val LIP_PAST = 0.012f
    private const val PAST_LOW = 0.2f
    private const val MIN_RING_PIXELS = 20
    /** The lip lightness a shade's a/b is written for (a mid lip); deeper lips get less chroma. */
    private const val LIP_REF_L = 0.58f
    private const val LIP_MIN_SCALE = 0.72f
    private const val GAMUT_STEPS = 12
    private const val GAMUT_EPS = 1e-4f
    private const val GLOSS_KEEP = 0.7f
    private const val BLUSH_DOWN = 0.62f
    /** From the eye toward the face's edge: 0.2 puts a front-facing blush where it always was. */
    private const val BLUSH_TOWARD_EDGE = 0.2f
    /** Blush width of that side's half-width (0.11 face widths on a front-facing face). */
    private const val BLUSH_RX_OF_HALF = 0.229f
    /** Height and feather of the face's height, which a turned head does not shorten. */
    private const val BLUSH_RY_OF_HEIGHT = 0.0574f
    private const val BLUSH_FEATHER_OF_HEIGHT = 0.0535f
    private const val BLUSH_FEATHER_OF_RX = 0.64f
    private const val DEFAULT_HALF = 0.48f
    private const val BLUSH_MIN_OF_HALF = 0.3f
    private const val BLUSH_MAX_OF_HALF = 0.7f
    private const val BLUSH_TILT = -0.35f
    private const val BLUSH_DEEPEN = 0.03f
    private const val BLUSH_STRENGTH = 1.15f
    private const val BLUSH_CURVE = 0.75
    private const val BROW_DENSITY = 0.45f
    private const val BROW_FILL = 0.05f
    private const val BROW_HAIR_LOW = 0.01f
    private const val BROW_HAIR_HIGH = 0.06f
    private const val LASH_THICK = 0.07f
    private const val LASH_DARKEN = 0.28f
}
