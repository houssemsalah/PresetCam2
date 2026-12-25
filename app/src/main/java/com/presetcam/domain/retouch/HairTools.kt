package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Hair: healthier-looking, glossier hair with defined strands and richer colour. Works through
 * the app's hair mask (the selfie segmenter's hair class) when there is one, otherwise through a
 * cautious estimate: darker, textured pixels in a band around the top and sides of the face.
 * Skin and the face itself are always kept out.
 */
object HairTools {
    fun enhance(image: RgbImage, c: FaceContours?, faceBounds: Box, amount: Float, hair: Plane? = null): Boolean {
        if (amount <= 0f) return false
        val a = amount.coerceIn(0f, 1f)
        val faceWidth = c?.faceWidth ?: faceBounds.width
        val mask = hair?.takeIf { it.width == image.width && it.height == image.height }?.let { keepOffFace(it, c) }
            ?: estimate(image, c, faceBounds)
        if (mask.values.none { it > 0.05f }) return false
        val ycc = RetouchEngine.Ycc.of(image)
        // At least 2 px: on a small photo a 1-px blur left nothing to define (R 1.23.12, POR-24).
        val strand = max(2, (faceWidth / STRAND_SCALE).roundToInt())
        val sheen = max(2, (faceWidth / SHEEN_SCALE).roundToInt())
        val fine = Raster.boxBlur(ycc.y, strand)
        val broad = Raster.boxBlur(ycc.y, sheen)
        for (i in 0 until mask.size) {
            val m = mask.values[i]
            if (m <= 0f) continue
            val k = m * a
            val y = ycc.y.values[i]
            // Strand definition: local contrast at the scale of a lock of hair.
            var out = y + k * DEFINITION * (y - fine.values[i])
            // Body: local contrast at the scale of the hair's waves, so the shape of the hair reads.
            out += k * BODY * (y - broad.values[i])
            // Gloss: what is already brighter than the hair around it catches a little more light.
            val above = max(0f, y - broad.values[i])
            out += k * GLOSS * above * (1f - out)
            // Depth: the deepest parts a touch deeper, for a richer, healthier look.
            val below = max(0f, broad.values[i] - y)
            out -= k * DEPTH * below
            ycc.y.values[i] = out.coerceIn(0f, 1f)
            ycc.cb.values[i] *= 1f + k * RICHNESS
            ycc.cr.values[i] *= 1f + k * RICHNESS
        }
        ycc.writeTo(image, mask)
        return true
    }

    private fun keepOffFace(hair: Plane, c: FaceContours?): Plane {
        if (c == null) return hair
        val face = Plane(hair.width, hair.height).also { Raster.fillPolygon(it, FaceContours.scaled(c.ovalPolygon(), 0.92f), 1f) }
        val soft = Raster.softBlur(face, max(1, (c.faceWidth * 0.02f).roundToInt()))
        return Plane(hair.width, hair.height, FloatArray(hair.size) { i -> hair.values[i] * (1f - soft.values[i]) })
    }

    /**
     * Without a hair mask: a band around the top and sides of the head, minus the face, gated to
     * pixels that are not skin-coloured and not flat (a plain wall stays out).
     */
    fun estimate(image: RgbImage, c: FaceContours?, faceBounds: Box): Plane {
        val w = image.width
        val h = image.height
        val head = Plane(w, h)
        val face = Plane(w, h)
        val faceWidth = c?.faceWidth ?: faceBounds.width
        if (c != null) {
            val f = FaceFrame(c)
            val centre = f.at(0f, (f.foreheadDown + f.mouthDown) * 0.5f - 0.08f)
            val angle = kotlin.math.atan2(f.axis.y, f.axis.x)
            Raster.fillPolygon(head, FaceContours.ellipse(centre, HEAD_RX * faceWidth, HEAD_RY * faceWidth, angle, 32), 1f)
            Raster.fillPolygon(face, FaceContours.scaled(c.ovalPolygon(), 0.97f), 1f)
        } else {
            val centre = Pt((faceBounds.left + faceBounds.right) / 2f, faceBounds.top + faceBounds.height * 0.4f)
            Raster.fillPolygon(head, FaceContours.ellipse(centre, HEAD_RX * faceWidth, HEAD_RY * faceWidth, 0f, 32), 1f)
            Raster.fillPolygon(face, FaceContours.ellipse(Pt(centre.x, faceBounds.top + faceBounds.height * 0.55f), faceBounds.width * 0.45f, faceBounds.height * 0.47f, 0f, 32), 1f)
        }
        val r = max(1, (faceWidth / 80f).roundToInt())
        val ycc = RetouchEngine.Ycc.of(image)
        val mean = Raster.boxBlur(ycc.y, r)
        val sq = Plane(w, h, FloatArray(w * h) { i -> ycc.y.values[i] * ycc.y.values[i] })
        val meanSq = Raster.boxBlur(sq, r)
        val out = Plane(w, h)
        for (i in 0 until w * h) {
            if (head.values[i] <= 0f || face.values[i] > 0f) continue
            val variance = max(0f, meanSq.values[i] - mean.values[i] * mean.values[i])
            val textured = Raster.smoothstep(TEXTURE_LOW, TEXTURE_HIGH, variance)
            // Brown, auburn and blonde hair share skin's colour (the self-test's sample reads 0.95
            // "skin" on its hair), so colour alone shut the tool off (POR-24, R 1.23.12). Hair is
            // textured where skin is smooth: a skin-coloured pixel counts as hair once it is
            // clearly textured; smooth skin (ears, neck, a forehead edge) still stays out.
            val skin = RetouchEngine.skinLikelihood(image.r.values[i], image.g.values[i], image.b.values[i])
            val notSkin = 1f - skin * (1f - Raster.smoothstep(TEXTURE_HIGH, TEXTURE_HIGH * STRANDS_OVER_SKIN, variance))
            val darkish = 1f - Raster.smoothstep(0.55f, 0.8f, ycc.y.values[i])
            out.values[i] = textured * notSkin * darkish
        }
        val grown = Raster.softBlur(out, max(1, (faceWidth * 0.015f).roundToInt()))
        for (i in 0 until w * h) grown.values[i] = min(1f, grown.values[i] * 1.6f) * (1f - face.values[i])
        return grown
    }

    private const val STRAND_SCALE = 90f
    private const val SHEEN_SCALE = 18f
    // POR-24 (1.23.2): at 50% the hair changed by 0.3 of 255. The cause was the mask (above) and a
    // 1-px strand blur; with both fixed the sample's hair moves about 3 of 255 at 50%, a visible
    // but natural lift. Strand contrast at 100% stays under 2x so hair never looks crunchy.
    private const val DEFINITION = 0.5f
    private const val BODY = 0.12f
    private const val GLOSS = 0.55f
    private const val DEPTH = 0.28f
    private const val RICHNESS = 0.22f
    private const val HEAD_RX = 0.78f
    private const val HEAD_RY = 0.95f
    private const val TEXTURE_LOW = 0.0004f
    private const val TEXTURE_HIGH = 0.003f
    private const val STRANDS_OVER_SKIN = 4f
}
