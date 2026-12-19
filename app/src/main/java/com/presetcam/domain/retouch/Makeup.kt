package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Natural everyday makeup in one slider: tinted lips, a soft blush, fuller brows and a fine lash
 * line. Colour moves in Cb/Cr only (or Y alone for brows and lashes), so lip lines, pores and
 * brow hairs keep their own texture; nothing is painted on top. At 50 it reads as "fresh", at
 * 100 as clearly made up, never as a mask.
 */
object Makeup {
    /** A lip and blush shade, as a target in BT.601 Cb/Cr. */
    enum class Shade(val label: String, val lipCb: Float, val lipCr: Float, val blushCr: Float, val blushCb: Float) {
        ROSE("Rose", -0.015f, 0.135f, 0.032f, -0.004f),
        CORAL("Coral", -0.045f, 0.125f, 0.03f, -0.012f),
        BERRY("Berry", 0.01f, 0.15f, 0.028f, 0.002f),
        NUDE("Nude", -0.035f, 0.085f, 0.022f, -0.01f),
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

    /** Lip colour: chroma moves toward the shade by how saturated the lips already are; lines stay. */
    fun lips(image: RgbImage, c: FaceContours, f: FaceFrame, amount: Float, shade: Shade) {
        val lips = Plane(image.width, image.height)
        Raster.fillPolygon(lips, c.lipsPolygon(), 1f)
        val mouth = Plane(image.width, image.height).also { Raster.fillPolygon(it, c.mouthPolygon(), 1f) }
        val lipWidth = Box.around(c.lipsPolygon()).width
        if (lipWidth < 6f) return
        val inner = Raster.softBlur(mouth, max(1, (lipWidth * 0.015f).roundToInt()))
        val soft = Raster.softBlur(lips, max(1, (lipWidth * LIP_FEATHER).roundToInt()))
        val mask = Plane(image.width, image.height, FloatArray(lips.size) { i -> (soft.values[i] * (1f - inner.values[i])).coerceIn(0f, 1f) })
        val ycc = RetouchEngine.Ycc.of(image)
        val k = min(1f, amount * LIP_STRENGTH)
        for (i in 0 until mask.size) {
            val m = mask.values[i]
            if (m <= 0f) continue
            // Teeth or a bright highlight on the lip keep their colour.
            val y = ycc.y.values[i]
            val keep = 1f - Raster.smoothstep(0.72f, 0.88f, y)
            val w = m * k * keep
            ycc.cb.values[i] += w * (shade.lipCb - ycc.cb.values[i])
            ycc.cr.values[i] += w * (shade.lipCr - ycc.cr.values[i])
            ycc.y.values[i] = y * (1f - w * LIP_DEEPEN)
        }
        ycc.writeTo(image, mask)
    }

    /** A soft flush on the apples of the cheeks, warmer where the skin is, never on the eyes. */
    fun blush(image: RgbImage, f: FaceFrame, skin: Plane, amount: Float, shade: Shade) {
        val area = Plane(image.width, image.height)
        val angle = kotlin.math.atan2(f.axis.y, f.axis.x)
        listOf(-BLUSH_SIDE, BLUSH_SIDE).forEach { s ->
            val centre = f.at(s, f.mouthDown * BLUSH_DOWN)
            Raster.fillPolygon(area, FaceContours.ellipse(centre, BLUSH_RX * f.faceWidth, BLUSH_RY * f.faceWidth, angle + s.sign() * BLUSH_TILT), 1f)
        }
        val soft = Raster.softBlur(area, max(1, (f.faceWidth * BLUSH_FEATHER).roundToInt()))
        val ycc = RetouchEngine.Ycc.of(image)
        for (i in 0 until soft.size) {
            val m = soft.values[i] * skin.values[i]
            if (m <= 0f) continue
            val w = m * amount
            ycc.cr.values[i] += w * shade.blushCr
            ycc.cb.values[i] += w * shade.blushCb
            ycc.y.values[i] *= 1f - w * BLUSH_DEEPEN
        }
        ycc.writeTo(image, soft)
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

    const val LIP_STRENGTH = 0.75f
    private const val LIP_FEATHER = 0.035f
    private const val LIP_DEEPEN = 0.07f
    private const val BLUSH_SIDE = 0.25f
    private const val BLUSH_DOWN = 0.62f
    private const val BLUSH_RX = 0.11f
    private const val BLUSH_RY = 0.075f
    private const val BLUSH_TILT = -0.35f
    private const val BLUSH_FEATHER = 0.06f
    private const val BLUSH_DEEPEN = 0.015f
    private const val BROW_DENSITY = 0.45f
    private const val BROW_FILL = 0.05f
    private const val BROW_HAIR_LOW = 0.01f
    private const val BROW_HAIR_HIGH = 0.06f
    private const val LASH_THICK = 0.07f
    private const val LASH_DARKEN = 0.28f
}
