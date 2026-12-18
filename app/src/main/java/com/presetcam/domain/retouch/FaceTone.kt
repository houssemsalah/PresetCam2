package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Tonal portrait tools. Each one multiplies or shifts colour through smooth, wide masks and
 * never moves a pixel, so the face's shape, proportions and features stay exactly as shot.
 */
object FaceTone {
    /** Pulls red patches (cheeks, nose, irritation) toward the face's own average redness. */
    fun reduceRedness(image: RgbImage, skin: Plane, faceWidth: Float, amount: Float) {
        val r = max(2, (faceWidth / 40f).roundToInt())
        val ycc = RetouchEngine.Ycc.of(image)
        val crLow = Raster.softBlur(ycc.cr, r)
        val meanCr = Raster.weightedMean(crLow, skin, 0f)
        for (i in 0 until skin.size) {
            val m = skin.values[i] * amount
            if (m <= 0f) continue
            val excess = crLow.values[i] - meanCr - REDNESS_DEADBAND
            if (excess <= 0f) continue
            ycc.cr.values[i] -= m * REDNESS_PULL * excess
        }
        ycc.writeTo(image)
    }

    /**
     * A soft fill light from the front: the face is brightened by a gain that is strongest in
     * its shadows and fades out at its edge, applied to all three channels so texture, contrast
     * within the face and colour ratios are kept. Highlights roll off instead of clipping.
     */
    fun faceLight(image: RgbImage, region: FaceRegion, amount: Float) {
        val w = image.width
        val h = image.height
        val sigma = region.width * LIGHT_SIGMA
        val luma = Plane(w, h, FloatArray(w * h) { i -> LUMA_R * image.r.values[i] + LUMA_G * image.g.values[i] + LUMA_B * image.b.values[i] })
        val base = Raster.softBlur(luma, max(2, (region.width / 25f).roundToInt()))
        val inv2s2 = 1f / (2f * sigma * sigma)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                val dx = x - region.lightCenter.x
                val dy = y - region.lightCenter.y
                val falloff = exp(-(dx * dx + dy * dy) * inv2s2) * region.inside(x.toFloat(), y.toFloat())
                if (falloff < 1e-3f) continue
                val shadow = 1f - Raster.smoothstep(0.35f, 0.85f, base.values[i])
                val gain = 1f + amount * LIGHT_GAIN * falloff * (0.35f + 0.65f * shadow)
                for (ch in image.channels) ch.values[i] = rollOff(ch.values[i] * gain, ch.values[i])
            }
        }
    }

    /**
     * Subtle contour: a little shade below the cheekbones and along the sides of the jaw, a
     * little light down the centre of the face. Only brightness changes, by at most
     * [CONTOUR_SHADE] and [CONTOUR_LIGHT], through masks feathered over a tenth of the face, so
     * the face's outline stays where it is.
     */
    fun contour(image: RgbImage, c: FaceContours, amount: Float) {
        val w = image.width
        val h = image.height
        val width = c.faceWidth
        val axis = c.axis
        val eyesMid = (c.leftEyeCenter + c.rightEyeCenter) * 0.5f
        var down = Pt(-axis.y, axis.x)
        val mouth = FaceContours.centroid(c.mouthPolygon())
        if (down.x * (mouth.x - eyesMid.x) + down.y * (mouth.y - eyesMid.y) < 0f) down = down * -1f
        val faceArea = Plane(w, h)
        Raster.fillPolygon(faceArea, c.ovalPolygon(), 1f)
        val shade = Plane(w, h)
        val light = Plane(w, h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                if (faceArea.values[i] <= 0f) continue
                val rx = x - eyesMid.x
                val ry = y - eyesMid.y
                val side = abs(rx * axis.x + ry * axis.y) / width
                val below = (rx * down.x + ry * down.y) / width
                // Hollow under the cheekbone and the jaw's sides: outer third, from just below the eyes down.
                shade.values[i] = Raster.smoothstep(0.26f, 0.40f, side) * Raster.smoothstep(0.12f, 0.28f, below)
                // Centre strip: forehead, nose bridge and chin.
                light.values[i] = 1f - Raster.smoothstep(0.06f, 0.14f, side)
            }
        }
        val feather = max(2, (width * 0.1f).roundToInt())
        val shadeSoft = Raster.softBlur(shade, feather)
        val lightSoft = Raster.softBlur(light, feather)
        val areaSoft = Raster.softBlur(faceArea, max(1, feather / 2))
        for (i in 0 until w * h) {
            val inside = areaSoft.values[i]
            if (inside <= 0f) continue
            val gain = 1f - amount * CONTOUR_SHADE * shadeSoft.values[i] * inside + amount * CONTOUR_LIGHT * lightSoft.values[i] * inside
            if (gain == 1f) continue
            for (ch in image.channels) ch.values[i] = rollOff(ch.values[i] * gain, ch.values[i])
        }
    }

    /**
     * Dark circles by hand: inside [area], brightness is lifted toward that of the skin just
     * around it, and its colour cast is pulled toward the surrounding skin's colour. Only what
     * is darker than the surroundings moves, so painting over already-bright skin does nothing.
     */
    fun liftArea(image: RgbImage, area: Plane, faceWidth: Float, amount: Float) {
        val ring = surroundings(area, faceWidth)
        val ycc = RetouchEngine.Ycc.of(image)
        val r = max(1, (faceWidth / 60f).roundToInt())
        val yLow = Raster.softBlur(ycc.y, r)
        val reference = Raster.weightedMean(yLow, ring, Raster.weightedMean(yLow, area, 0.5f))
        val meanCb = Raster.weightedMean(ycc.cb, ring, 0f)
        val meanCr = Raster.weightedMean(ycc.cr, ring, 0f)
        for (i in 0 until area.size) {
            val m = area.values[i]
            if (m <= 0f) continue
            ycc.y.values[i] += max(0f, reference - yLow.values[i]) * amount * 0.85f * m
            ycc.cb.values[i] += (meanCb - ycc.cb.values[i]) * amount * 0.45f * m
            ycc.cr.values[i] += (meanCr - ycc.cr.values[i]) * amount * 0.45f * m
        }
        ycc.writeTo(image)
    }

    /** Fill light by hand: brightens [area], more in its shadows, rolling off before white. */
    fun lightArea(image: RgbImage, area: Plane, faceWidth: Float, amount: Float) {
        val w = image.width
        val h = image.height
        val luma = Plane(w, h, FloatArray(w * h) { i -> LUMA_R * image.r.values[i] + LUMA_G * image.g.values[i] + LUMA_B * image.b.values[i] })
        val base = Raster.softBlur(luma, max(2, (faceWidth / 25f).roundToInt()))
        for (i in 0 until w * h) {
            val m = area.values[i]
            if (m <= 0f) continue
            val shadow = 1f - Raster.smoothstep(0.35f, 0.85f, base.values[i])
            val gain = 1f + amount * LIGHT_GAIN * m * (0.35f + 0.65f * shadow)
            for (ch in image.channels) ch.values[i] = rollOff(ch.values[i] * gain, ch.values[i])
        }
    }

    /** A soft ring just outside [area]: where "the skin around it" is measured. */
    private fun surroundings(area: Plane, faceWidth: Float): Plane {
        val wide = Raster.softBlur(area, max(2, (faceWidth / 12f).roundToInt()))
        return Plane(area.width, area.height, FloatArray(area.size) { i -> (wide.values[i] - area.values[i]).coerceAtLeast(0f) })
    }

    /** Values above [KNEE] approach 1 smoothly; never darker than [before] when brightening. */
    private fun rollOff(v: Float, before: Float): Float {
        if (v <= KNEE) return v
        val t = (v - KNEE) / (1f - KNEE)
        val rolled = KNEE + (1f - KNEE) * (1f - exp(-t))
        return if (v >= before) max(min(rolled, 1f), min(before, 1f)) else rolled
    }

    /** Where a face is and where its fill light is aimed. */
    class FaceRegion(private val outline: Plane, val lightCenter: Pt, val width: Float) {
        fun inside(x: Float, y: Float): Float = outline.sample(x, y)

        companion object {
            /** From the face outline when known, otherwise an ellipse in [bounds]. */
            fun of(width: Int, height: Int, bounds: Box, contours: FaceContours?): FaceRegion {
                val mask = Plane(width, height)
                val faceWidth: Float
                val centre: Pt
                if (contours != null) {
                    Raster.fillPolygon(mask, FaceContours.scaled(contours.ovalPolygon(), 1.08f), 1f)
                    faceWidth = contours.faceWidth
                    val eyesMid = (contours.leftEyeCenter + contours.rightEyeCenter) * 0.5f
                    val mouth = FaceContours.centroid(contours.mouthPolygon())
                    centre = eyesMid + (mouth - eyesMid) * 0.35f
                } else {
                    Raster.fillPolygon(mask, FaceContours.ellipse(bounds.center, bounds.width * 0.5f, bounds.height * 0.6f, 0f), 1f)
                    faceWidth = bounds.width
                    centre = bounds.center
                }
                val soft = Raster.softBlur(mask, max(2, (faceWidth * 0.08f).roundToInt()))
                return FaceRegion(soft, centre, faceWidth)
            }
        }
    }

    private const val LUMA_R = 0.299f
    private const val LUMA_G = 0.587f
    private const val LUMA_B = 0.114f
    private const val REDNESS_DEADBAND = 0.004f
    private const val REDNESS_PULL = 0.85f
    private const val LIGHT_SIGMA = 0.55f
    private const val LIGHT_GAIN = 0.28f
    const val CONTOUR_SHADE: Float = 0.08f
    const val CONTOUR_LIGHT: Float = 0.05f
    private const val KNEE = 0.9f
}
