package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.edit.ColorMath
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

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
     */
    fun lips(image: RgbImage, c: FaceContours, f: FaceFrame, amount: Float, shade: Shade) {
        val lips = Plane(image.width, image.height)
        Raster.fillPolygon(lips, c.lipsPolygon(), 1f)
        val mouth = Plane(image.width, image.height).also { Raster.fillPolygon(it, c.mouthPolygon(), 1f) }
        val lipWidth = Box.around(c.lipsPolygon()).width
        if (lipWidth < 6f) return
        val inner = Raster.softBlur(mouth, max(1, (lipWidth * 0.015f).roundToInt()))
        val soft = Raster.softBlur(lips, max(1, (lipWidth * LIP_FEATHER).roundToInt()))
        val n = lips.size
        val lab = FloatArray(3 * n)
        val tmp = FloatArray(3)
        val core = ArrayList<Float>()
        val mask = FloatArray(n)
        for (i in 0 until n) {
            val m = (soft.values[i] * (1f - inner.values[i])).coerceIn(0f, 1f)
            mask[i] = m
            if (m <= 0f) continue
            ColorMath.linearToOklab(ColorMath.toLinear(image.r.values[i]), ColorMath.toLinear(image.g.values[i]), ColorMath.toLinear(image.b.values[i]), tmp)
            lab[3 * i] = tmp[0]; lab[3 * i + 1] = tmp[1]; lab[3 * i + 2] = tmp[2]
            if (m > 0.6f) core += tmp[0]
        }
        if (core.isEmpty()) return
        core.sort()
        val lipL = core[core.size / 2]
        val k = min(1f, amount * LIP_STRENGTH)
        for (i in 0 until n) {
            val m = mask[i]
            if (m <= 0f) continue
            val l = lab[3 * i]
            val aa = lab[3 * i + 1]
            val bb = lab[3 * i + 2]
            val chroma = kotlin.math.sqrt(aa * aa + bb * bb)
            // Teeth: brighter than the lips and nearly neutral. Gloss: much brighter than the lips.
            val teeth = Raster.smoothstep(lipL + 0.03f, lipL + 0.10f, l) * (1f - Raster.smoothstep(0.025f, 0.055f, chroma))
            val gloss = GLOSS_KEEP * Raster.smoothstep(lipL + 0.08f, lipL + 0.20f, l)
            val w = m * k * (1f - max(teeth, gloss))
            if (w <= 0f) continue
            ColorMath.oklabToLinear(l * (1f - w * (1f - shade.lipDepth)), aa + w * (shade.lipA - aa), bb + w * (shade.lipB - bb), tmp)
            image.r.values[i] = ColorMath.toSrgb(tmp[0]).coerceIn(0f, 1f)
            image.g.values[i] = ColorMath.toSrgb(tmp[1]).coerceIn(0f, 1f)
            image.b.values[i] = ColorMath.toSrgb(tmp[2]).coerceIn(0f, 1f)
        }
    }

    /** A soft flush on the apples of the cheeks, only on skin, never on the eyes. */
    fun blush(image: RgbImage, f: FaceFrame, skin: Plane, amount: Float, shade: Shade) {
        val area = Plane(image.width, image.height)
        val angle = kotlin.math.atan2(f.axis.y, f.axis.x)
        listOf(-BLUSH_SIDE, BLUSH_SIDE).forEach { s ->
            val centre = f.at(s, f.mouthDown * BLUSH_DOWN)
            Raster.fillPolygon(area, FaceContours.ellipse(centre, BLUSH_RX * f.faceWidth, BLUSH_RY * f.faceWidth, angle + s.sign() * BLUSH_TILT), 1f)
        }
        val soft = Raster.softBlur(area, max(1, (f.faceWidth * BLUSH_FEATHER).roundToInt()))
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

    private fun Float.sign(): Float = if (this < 0f) -1f else 1f

    /** Slider to lip opacity: 45 lays the shade at 0.59, 77 and above at full. */
    const val LIP_STRENGTH = 1.3f
    private const val LIP_FEATHER = 0.035f
    private const val GLOSS_KEEP = 0.7f
    private const val BLUSH_SIDE = 0.25f
    private const val BLUSH_DOWN = 0.62f
    private const val BLUSH_RX = 0.11f
    private const val BLUSH_RY = 0.075f
    private const val BLUSH_TILT = -0.35f
    private const val BLUSH_FEATHER = 0.07f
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
