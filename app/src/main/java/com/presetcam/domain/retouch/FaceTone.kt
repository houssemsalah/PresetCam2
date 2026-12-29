package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Tonal portrait tools. Each one multiplies or shifts colour through smooth, wide masks and
 * never moves a pixel, so the face's shape, proportions and features stay exactly as shot.
 */
object FaceTone {
    /** The redness step's two scales for a face [faceWidth] pixels wide: the patch blur and the field it is judged against. */
    internal fun rednessRadii(faceWidth: Float): Pair<Int, Int> {
        val small = max(2, (faceWidth / 60f).roundToInt())
        return small to max(small + 1, (faceWidth * REDNESS_REACH).roundToInt())
    }

    /**
     * Calms red patches (cheeks, nose, irritation): the extra blood in each patch, measured
     * against the skin around it ([SkinPigment]), is taken out, so the patch gets back the
     * skin's own colour and brightness; broad rosy zones also lose part of their extra blood
     * toward the face's own tone, more at higher settings, so a naturally rosy cheek keeps some
     * warmth. Shadows and the face's shape carry no pigment and stay. In painted mode [skin] is
     * the painted skin and [reference] the skin around it.
     */
    fun reduceRedness(image: RgbImage, skin: Plane, faceWidth: Float, amount: Float, reference: Plane = skin) {
        if (amount <= 0f) return
        val a = amount.coerceIn(0f, 1f)
        val (small, reach) = rednessRadii(faceWidth)
        // Extra blood in each patch against the face's smooth pigment field, and in broad rosy
        // zones against the face's typical tone, read in pigment terms so a shadow or the side
        // of the nose never counts as red.
        val excess = SkinPigment.excess(SkinPigment.LogRgb(image), reference, small, reach, SkinPigment.HAEMOGLOBIN)
        // Broad rosy zones (whole cheeks, the nose) calm toward the face's own tone by a share
        // that grows with the slider, so a naturally rosy face keeps some warmth at 50.
        val zone = REDNESS_ZONE_MIN + (REDNESS_ZONE_MAX - REDNESS_ZONE_MIN) * a
        val pull = min(1f, REDNESS_PULL * a)
        val take = Plane(skin.width, skin.height)
        for (i in 0 until skin.size) {
            if (skin.values[i] <= 0f) continue
            val local = excess.local.values[i]
            val broad = excess.broad.values[i]
            // Soft gates, so a patch's fading edge leaves no rings and paler skin is never
            // reddened.
            val wl = Raster.smoothstep(0f, REDNESS_RAMP, local)
            val wb = Raster.smoothstep(0f, REDNESS_RAMP, broad)
            take.values[i] = pull * (wl * local + zone * wb * broad)
        }
        // Taking the blood out gives back the green and blue it absorbed: the patch returns to
        // the skin's own colour and brightness instead of turning grey or yellow.
        SkinPigment.remove(image, skin, take, SkinPigment.HAEMOGLOBIN)
    }

    /**
     * A soft fill light from the front: the face is brightened by a gain that is strongest in
     * its shadows and fades out at its edge. Brightness is scaled so texture and contrast within
     * the face are kept; colour grows only by the square root of that gain, the way real light
     * on skin behaves, so the face never turns orange. Highlights roll off instead of clipping.
     */
    fun faceLight(image: RgbImage, region: FaceRegion, amount: Float) {
        val w = image.width
        val h = image.height
        val sigma = region.width * LIGHT_SIGMA
        val luma = Plane(w, h, FloatArray(w * h) { i -> LUMA_R * image.r.values[i] + LUMA_G * image.g.values[i] + LUMA_B * image.b.values[i] })
        val base = Raster.softBlur(luma, max(2, (region.width / 25f).roundToInt()))
        val inv2s2 = 1f / (2f * sigma * sigma)
        val ycc = RetouchEngine.Ycc.of(image)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                val dx = x - region.lightCenter.x
                val dy = y - region.lightCenter.y
                val falloff = exp(-(dx * dx + dy * dy) * inv2s2) * region.inside(x.toFloat(), y.toFloat())
                if (falloff < 1e-3f) continue
                val shadow = 1f - Raster.smoothstep(0.35f, 0.85f, base.values[i])
                val gain = 1f + amount * LIGHT_GAIN * falloff * (0.35f + 0.65f * shadow)
                light(ycc, i, gain)
            }
        }
        ycc.writeTo(image)
    }

    /**
     * Subtle contour: a little shade below the cheekbones and along the sides of the jaw, a
     * little light down the centre of the face. Only brightness changes, by at most
     * [CONTOUR_SHADE] and [CONTOUR_LIGHT], through masks feathered over a tenth of the face, so
     * the face's outline stays where it is.
     *
     * The shade and light fall on [skin] only (the skin mask Smooth uses: the face outline times
     * skin colour, with hair and beard cut out). The face outline alone reaches past the cheek
     * and jaw onto whatever is beside them, and 1.23.26 painted a grey band with a hard edge on
     * the wall next to his cheek (second review, Dec 28). Skin's own edge is a real edge in the
     * photo, so stopping there leaves no new line.
     */
    fun contour(image: RgbImage, c: FaceContours, amount: Float, skin: Plane) {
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
        // The skin mask is feathered for Smooth and so reaches a few pixels past the cheek; the
        // pixel's own skin colour, read at pore scale, stops the shade at the skin's edge.
        val gateRadius = max(1, (width / CONTOUR_GATE_PER_FACE).roundToInt())
        val lr = Raster.boxBlur(image.r, gateRadius)
        val lg = Raster.boxBlur(image.g, gateRadius)
        val lb = Raster.boxBlur(image.b, gateRadius)
        // Hair beside the cheek has skin's colour but is much darker than the face's own skin.
        val skinLuma = medianOf(skin) { i -> LUMA_R * lr.values[i] + LUMA_G * lg.values[i] + LUMA_B * lb.values[i] } ?: 0f
        // A warm grey wall passes the broad skin-colour test; the face's own skin is much warmer.
        val skinWarmth = medianOf(skin) { i -> warmth(lr.values[i], lg.values[i], lb.values[i]) } ?: 0f
        val ycc = RetouchEngine.Ycc.of(image)
        for (i in 0 until w * h) {
            val soft = min(areaSoft.values[i], skin.values[i])
            if (soft <= 0f) continue
            val luma = LUMA_R * lr.values[i] + LUMA_G * lg.values[i] + LUMA_B * lb.values[i]
            val inside = soft *
                Raster.smoothstep(0f, CONTOUR_GATE_FULL, RetouchEngine.skinLikelihood(lr.values[i], lg.values[i], lb.values[i])) *
                Raster.smoothstep(skinLuma * CONTOUR_DARK_LOW, skinLuma * CONTOUR_DARK_HIGH, luma) *
                (if (skinWarmth > 0f) Raster.smoothstep(skinWarmth * CONTOUR_WARM_LOW, skinWarmth * CONTOUR_WARM_HIGH, warmth(lr.values[i], lg.values[i], lb.values[i])) else 1f)
            if (inside <= 0f) continue
            val gain = 1f - amount * CONTOUR_SHADE * shadeSoft.values[i] * inside + amount * CONTOUR_LIGHT * lightSoft.values[i] * inside
            if (gain == 1f) continue
            light(ycc, i, gain)
        }
        ycc.writeTo(image)
    }

    /** Median of [value] over the pixels where [weight] is above a half, or null when there are too few. */
    private inline fun medianOf(weight: Plane, value: (Int) -> Float): Float? {
        val step = max(1, weight.size / MEDIAN_SAMPLES)
        val values = ArrayList<Float>()
        var i = 0
        while (i < weight.size) {
            if (weight.values[i] > 0.5f) values += value(i)
            i += step
        }
        if (values.size < 32) return null
        values.sort()
        return values[values.size / 2]
    }

    /** Red-difference chroma (BT.601 Cr, unscaled): how warm a colour is, 0 for grey. */
    private fun warmth(r: Float, g: Float, b: Float): Float = r - (LUMA_R * r + LUMA_G * g + LUMA_B * b)

    /**
     * Dark circles by hand: inside [area], the shadow is lifted to the skin just around the paint
     * (see [liftShadow]). Only what is darker than that skin moves, so painting over already
     * bright skin does nothing, and lashes or brows the brush touches are not taken as skin.
     */
    fun liftArea(image: RgbImage, area: Plane, faceWidth: Float, amount: Float) {
        if (amount <= 0f) return
        val ring = surroundings(area, max(2, (faceWidth / PAINT_RING_PER_FACE).roundToInt()))
        val strength = min(1f, amount * SHADOW_CURVE)
        liftShadow(
            image, area, ring,
            detail = max(1, (faceWidth / 40f).roundToInt()),
            reach = max(2, (faceWidth / PAINT_REACH_PER_FACE).roundToInt()),
            strength = strength,
            colour = strength * SHADOW_COLOUR,
        )
    }

    /**
     * Lifts a shadow inside [area] (0..1) to the skin around it, the way a retoucher paints a
     * dark circle out on a low-frequency layer.
     *
     * The skin the shadow should match is estimated at every pixel by normalised interpolation of
     * [ring] (skin around the shadow, 0..1) within [reach] pixels, so it follows the light across
     * the face and serves two separate circles at once; one mean for the whole face lifted one
     * eye toward a cheek in shade (R 1.23.26). Lashes, brows, the iris and nostrils in the ring
     * are dropped by a brightness gate. Where no ring is near, a wider interpolation fills in.
     * Brightness and colour move at the scale of [detail] only, so pores and fine lines stay.
     * [strength] is the share of the darkening lifted, [colour] the share of the colour cast removed.
     */
    internal fun liftShadow(image: RgbImage, area: Plane, ring: Plane, detail: Int, reach: Int, strength: Float, colour: Float) {
        if (strength <= 0f && colour <= 0f) return
        val w = image.width
        val h = image.height
        val ycc = RetouchEngine.Ycc.of(image)
        val yLow = Raster.softBlur(ycc.y, detail)
        val cbLow = Raster.softBlur(ycc.cb, detail)
        val crLow = Raster.softBlur(ycc.cr, detail)
        // Skin in the ring that is in shade (the side of the nose, a face turning away from the
        // light) is as dark as the circle and would hold it there, and lashes and brows are
        // darker still: only the lit skin of the ring, near its upper quartile, is matched.
        val skinLevel = upperQuartile(yLow, ring) ?: Raster.weightedMean(yLow, area, 0.5f)
        val weight = Plane(w, h, FloatArray(w * h) { i ->
            val r = ring.values[i]
            if (r <= 0f) 0f else r * Raster.smoothstep(skinLevel * SKIN_GATE_LOW, skinLevel * SKIN_GATE_HIGH, yLow.values[i])
        })
        // The skin to match is low frequency: interpolate on a small grid, then upsample.
        val factor = max(1, reach / GRID_PER_REACH)
        val r = max(1, reach / factor)
        val ws = Raster.downsample(weight, factor)
        val ys = Raster.downsampleOf(w, h, factor) { yLow.values[it] * weight.values[it] }
        val cbs = Raster.downsampleOf(w, h, factor) { cbLow.values[it] * weight.values[it] }
        val crs = Raster.downsampleOf(w, h, factor) { crLow.values[it] * weight.values[it] }
        val cbFallback = Raster.weightedMean(cbLow, weight, 0f)
        val crFallback = Raster.weightedMean(crLow, weight, 0f)
        val near = listOf(ws, ys, cbs, crs).map { Raster.softBlur(it, r) }
        val far = listOf(ws, ys, cbs, crs).map { Raster.softBlur(it, r * WIDE_REACH) }
        fun expected(k: Int, fallback: Float) = Plane(ws.width, ws.height, FloatArray(ws.size) { i ->
            val dn = near[0].values[i]
            val df = far[0].values[i]
            val wide = if (df > 1e-4f) far[k].values[i] / df else fallback
            if (dn <= 1e-4f) wide else {
                val t = Raster.smoothstep(NEAR_MIN, NEAR_FULL, dn)
                t * (near[k].values[i] / dn) + (1f - t) * wide
            }
        })
        val expY = Raster.upsample(expected(1, skinLevel), w, h)
        val expCb = Raster.upsample(expected(2, cbFallback), w, h)
        val expCr = Raster.upsample(expected(3, crFallback), w, h)
        for (i in 0 until w * h) {
            val m = area.values[i]
            if (m <= 0f) continue
            val lift = min(SHADOW_MAX_LIFT, max(0f, expY.values[i] - yLow.values[i]))
            ycc.y.values[i] += m * strength * lift
            ycc.cb.values[i] += m * colour * (expCb.values[i] - cbLow.values[i])
            ycc.cr.values[i] += m * colour * (expCr.values[i] - crLow.values[i])
        }
        ycc.writeTo(image, area)
    }

    /** Fill light by hand: brightens [area], more in its shadows, rolling off before white. */
    fun lightArea(image: RgbImage, area: Plane, faceWidth: Float, amount: Float) {
        val w = image.width
        val h = image.height
        val luma = Plane(w, h, FloatArray(w * h) { i -> LUMA_R * image.r.values[i] + LUMA_G * image.g.values[i] + LUMA_B * image.b.values[i] })
        val base = Raster.softBlur(luma, max(2, (faceWidth / 25f).roundToInt()))
        val ycc = RetouchEngine.Ycc.of(image)
        for (i in 0 until w * h) {
            val m = area.values[i]
            if (m <= 0f) continue
            val shadow = 1f - Raster.smoothstep(0.35f, 0.85f, base.values[i])
            val gain = 1f + amount * LIGHT_GAIN * m * (0.35f + 0.65f * shadow)
            light(ycc, i, gain)
        }
        ycc.writeTo(image, area)
    }

    /**
     * Changes the light on pixel [i] by [gain]: brightness scales (rolling off near white) and
     * colour scales by the square root of the actual change, so brighter skin keeps its hue and
     * natural saturation and darker skin doesn't turn grey.
     */
    private fun light(ycc: RetouchEngine.Ycc, i: Int, gain: Float) {
        val y = ycc.y.values[i]
        if (y <= 1e-4f) return
        val out = rollOff(y * gain, y)
        val chroma = sqrt(out / y)
        ycc.y.values[i] = out
        ycc.cb.values[i] *= chroma
        ycc.cr.values[i] *= chroma
    }

    /** A soft ring just outside [area]: where "the skin around it" is measured. */
    /** The upper quartile of [plane] where [ring] is over a half, or null when there is no ring. */
    private fun upperQuartile(plane: Plane, ring: Plane): Float? {
        var n = 0
        for (v in ring.values) if (v > 0.5f) n++
        if (n < MIN_RING_PIXELS) return null
        val values = FloatArray(n)
        var k = 0
        for (i in 0 until plane.size) if (ring.values[i] > 0.5f) values[k++] = plane.values[i]
        values.sort()
        return values[(n * 3) / 4]
    }

    /** A soft band about [radius] pixels wide around [area], without the area itself. */
    private fun surroundings(area: Plane, radius: Int): Plane {
        val wide = Raster.softBlur(area, radius)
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
    private const val REDNESS_PULL = 1.8f
    /** Pigment excess (share of green absorbed) over which a patch fades in. */
    private const val REDNESS_RAMP = 0.025f
    private const val REDNESS_ZONE_MIN = 0.3f
    private const val REDNESS_ZONE_MAX = 0.8f
    /** The face's smooth pigment field is taken at this radius, far wider than a red patch. */
    private const val REDNESS_REACH = 1f / 4f
    private const val LIGHT_SIGMA = 0.55f
    private const val LIGHT_GAIN = 0.28f
    /**
     * At full strength. 0.08 and 0.05 changed the face by 1 to 2 levels at the default 35, under
     * what anyone sees: on the phone (Dec 25 run) only one pixel moved by more than 3 levels.
     */
    const val CONTOUR_SHADE: Float = 0.22f
    const val CONTOUR_LIGHT: Float = 0.12f

    /** Contour's skin-colour gate is read over a face width over this many pixels. */
    private const val CONTOUR_GATE_PER_FACE: Float = 120f

    /** Skin likelihood at which Contour works fully; below it the shade fades out. */
    private const val CONTOUR_GATE_FULL: Float = 0.3f

    /** Below this share of the face's median skin brightness a pixel is hair or beard, not skin; full skin above HIGH. */
    private const val CONTOUR_DARK_LOW: Float = 0.55f
    private const val CONTOUR_DARK_HIGH: Float = 0.75f
    /** Below this share of the face skin's own warmth a pixel is wall or cloth, not skin; full skin above HIGH. */
    private const val CONTOUR_WARM_LOW: Float = 0.35f
    private const val CONTOUR_WARM_HIGH: Float = 0.6f
    private const val MEDIAN_SAMPLES: Int = 200_000
    private const val KNEE = 0.9f

    /** Under-eye: amount 0..1 to the share of the darkening lifted (55 lifts about 70%). */
    internal const val SHADOW_CURVE = 1.3f
    internal const val SHADOW_COLOUR = 0.85f
    private const val SHADOW_MAX_LIFT = 0.2f

    /** Ring pixels darker than this share of the lit skin (shade, lashes, brows, nostrils) aren't skin to match. */
    private const val SKIN_GATE_LOW = 0.86f
    private const val SKIN_GATE_HIGH = 0.96f
    private const val MIN_RING_PIXELS = 16

    /** Grid cells per reach for the interpolation, and the wider reach where no ring is near. */
    private const val GRID_PER_REACH = 6
    private const val WIDE_REACH = 3
    private const val NEAR_MIN = 0.01f
    private const val NEAR_FULL = 0.08f

    /** Painted under-eye: ring width and reach as a share of the face width. */
    private const val PAINT_RING_PER_FACE = 16f
    private const val PAINT_REACH_PER_FACE = 9f
}
