package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.mask.MaskRefine
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Tonal portrait tools. Each one multiplies or shifts colour through smooth, wide masks and
 * never moves a pixel, so the face's shape, proportions and features stay exactly as shot.
 */
object FaceTone {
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
        val small = max(2, (faceWidth / 60f).roundToInt())
        val reach = max(small + 1, (faceWidth * REDNESS_REACH).roundToInt())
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
     * Contour, rebuilt for 1.23.28 (design note docs/design/contour-skin-gate.md): a soft shade in
     * the hollow under each cheekbone, at the temples and (with the body-skin mask) under the jaw,
     * and a light strip down the centre, applied as a change of exposure in linear light, so a
     * cheek in shadow and a lit cheek get the same change in stops and hue and saturation hold.
     *
     * Where the shade may fall is decided by [faceSkin] and [bodySkin] (MediaPipe Selfie
     * Multiclass, face skin and body skin, on this crop) when the app has them, refined with the
     * guided filter at a sixtieth of the face so it follows the jaw and hairline at pixel level
     * and is smooth at pore level. Without the model a colour fallback runs: skin likelihood on a
     * guided-smoothed copy of the photo, and a darkness floor so low (a quarter of the face's
     * median brightness) that a cheek in shadow stays in. The shade never reaches the outer 4% of
     * the face, so the face's silhouette against its background does not move.
     *
     * Returns which skin path ran, for the step note.
     */
    fun contour(image: RgbImage, c: FaceContours, amount: Float, faceSkin: Plane? = null, bodySkin: Plane? = null): ContourPath {
        val w = image.width
        val h = image.height
        val n = w * h
        val width = c.faceWidth
        val a = amount.coerceIn(0f, 1f)
        val axis = c.axis
        val eyesMid = (c.leftEyeCenter + c.rightEyeCenter) * 0.5f
        var down = Pt(-axis.y, axis.x)
        val mouthPoly = c.mouthPolygon()
        val mouth = FaceContours.centroid(mouthPoly)
        if (down.x * (mouth.x - eyesMid.x) + down.y * (mouth.y - eyesMid.y) < 0f) down = down * -1f
        fun sideOf(p: Pt) = ((p.x - eyesMid.x) * axis.x + (p.y - eyesMid.y) * axis.y) / width
        fun belowOf(p: Pt) = ((p.x - eyesMid.x) * down.x + (p.y - eyesMid.y) * down.y) / width
        val oval = c.ovalPolygon()
        val mouthBelow = belowOf(mouth)
        val browBelow = belowOf(FaceContours.centroid(c.leftBrowPolygon() + c.rightBrowPolygon()))

        // Skin: the model's face skin refined on the photo, or the colour fallback.
        val luma = Plane(w, h, FloatArray(n) { i -> LUMA_R * image.r.values[i] + LUMA_G * image.g.values[i] + LUMA_B * image.b.values[i] })
        val refine = max(2, (width / CONTOUR_REFINE_PER_FACE).roundToInt())
        val path: ContourPath
        val skin: Plane
        if (faceSkin != null && faceSkin.width == w && faceSkin.height == h && faceSkin.values.any { it > 0.5f }) {
            path = ContourPath.MODEL
            skin = MaskRefine.guided(luma, faceSkin, refine, CONTOUR_REFINE_EPS, 1).also { p -> for (i in 0 until n) p.values[i] = p.values[i].coerceIn(0f, 1f) }
        } else {
            path = ContourPath.COLOUR
            skin = colourSkin(image, c, luma, width, refine)
        }
        val body = if (path == ContourPath.MODEL && bodySkin != null && bodySkin.width == w && bodySkin.height == h) {
            MaskRefine.guided(luma, bodySkin, refine, CONTOUR_REFINE_EPS, 1).also { p -> for (i in 0 until n) p.values[i] = p.values[i].coerceIn(0f, 1f) }
        } else null

        // The face's own edge, from the skin and from the outline, whichever is further in: the
        // shade is 0 in the outer 4% of the face and full from 10%.
        val reach = max(2, (width * CONTOUR_EDGE_FULL).roundToInt())
        val skinCore = Raster.boxBlur(Plane(w, h, FloatArray(n) { i -> if (skin.values[i] > 0.5f) 1f else 0f }), reach)
        val ovalMask = Plane(w, h).also { Raster.fillPolygon(it, oval, 1f) }
        val ovalCore = Raster.boxBlur(ovalMask, reach)
        // Box blur of a straight edge over ±reach: 0.5 at the edge, 0.5 + d / (2·reach) at d inside.
        val edgeLow = 0.5f + CONTOUR_EDGE_ZERO / (2f * CONTOUR_EDGE_FULL)

        // The shade template.
        // The hollow starts by the ear at tragus height (a third of the way from the eye line to the
        // mouth), at the skin's own edge, found by walking out along the eye line's direction: the
        // outline the phone finds often reaches past the cheek, and a hollow anchored on it would
        // sit on the wall's edge, where it is cut.
        // The zygomatic arch meets the ear about halfway between the eye line and the nose base;
        // without the nose contour, a third of the way to the mouth (the same height on an
        // average face).
        val nose = c.noseBottom.takeIf { it.isNotEmpty() }?.let { FaceContours.centroid(it) }
        val level = nose?.let { 0.5f * belowOf(it) }?.takeIf { it > 0f && it < mouthBelow } ?: (CONTOUR_TRAGUS * mouthBelow)
        val tragus = down * (level * width)
        val fromL = c.leftEyeCenter + tragus
        val fromR = c.rightEyeCenter + tragus
        val earL = skinEdge(skin, fromL, if (sideOf(fromL) < 0f) axis * -1f else axis, width) ?: earPoint(oval, -1f, level, ::sideOf, ::belowOf)
        val earR = skinEdge(skin, fromR, if (sideOf(fromR) < 0f) axis * -1f else axis, width) ?: earPoint(oval, 1f, level, ::sideOf, ::belowOf)
        // Head turn: the far cheek is seen foreshortened, so its band is narrowed and lightened by
        // cos(yaw), read from how far the nose (or the eyes' midpoint) sits off the outline's
        // centre; the near cheek keeps the full band.
        val centre = nose ?: (c.noseBridge.lastOrNull() ?: eyesMid)
        val leftHalf = sideOf(centre) - oval.minOf { sideOf(it) }
        val rightHalf = oval.maxOf { sideOf(it) } - sideOf(centre)
        val sinYaw = ((rightHalf - leftHalf) / (rightHalf + leftHalf).coerceAtLeast(1e-3f)).coerceIn(-CONTOUR_MAX_SIN_YAW, CONTOUR_MAX_SIN_YAW)
        val cosYaw = sqrt(1f - sinYaw * sinYaw)
        val scaleL = if (sinYaw > 0f) cosYaw else 1f
        val scaleR = if (sinYaw < 0f) cosYaw else 1f
        val cornerL = mouthPoly.minByOrNull { sideOf(it) } ?: mouth
        val cornerR = mouthPoly.maxByOrNull { sideOf(it) } ?: mouth
        val endL = earL + (cornerL - earL) * CONTOUR_HOLLOW_REACH
        val endR = earR + (cornerR - earR) * CONTOUR_HOLLOW_REACH
        val halfL = CONTOUR_HOLLOW_WIDTH * 0.5f * width * scaleL
        val halfR = CONTOUR_HOLLOW_WIDTH * 0.5f * width * scaleR
        val shadeFace = Plane(w, h)
        val shadeJaw = Plane(w, h)
        val light = Plane(w, h)
        val jawReach = CONTOUR_JAW_REACH * width
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val p = Pt(x + 0.5f, y + 0.5f)
            val side = sideOf(p)
            val below = belowOf(p)
            if (ovalMask.values[i] > 0f) {
                val hollowL = scaleL * (1f - Raster.smoothstep(halfL, halfL * 2.2f, segmentDistance(p, earL, endL)))
                val hollowR = scaleR * (1f - Raster.smoothstep(halfR, halfR * 2.2f, segmentDistance(p, earR, endR)))
                val hollow = max(hollowL, hollowR)
                // Temples: the sides of the upper face, above the brows.
                val temple = CONTOUR_TEMPLE * Raster.smoothstep(0.24f, 0.36f, abs(side)) * (1f - Raster.smoothstep(browBelow - 0.06f, browBelow + 0.02f, below))
                shadeFace.values[i] = max(hollow, temple)
                // Centre strip: forehead, nose bridge and chin.
                light.values[i] = 1f - Raster.smoothstep(0.06f, 0.14f, abs(side))
            } else if (body != null && below > mouthBelow) {
                // Under the jaw, on the neck just below the outline.
                val d = polygonDistance(p, oval)
                shadeJaw.values[i] = CONTOUR_JAW * Raster.smoothstep(0.005f * width, 0.02f * width, d) * (1f - Raster.smoothstep(jawReach * 0.5f, jawReach, d)) *
                    Raster.smoothstep(mouthBelow, mouthBelow + 0.15f, below)
            }
        }
        val soft = max(1, (width / CONTOUR_SOFT_PER_FACE).roundToInt())
        val shadeSoft = Raster.softBlur(shadeFace, soft)
        val jawSoft = if (body != null) Raster.softBlur(shadeJaw, soft) else null
        val lightSoft = Raster.softBlur(light, soft)
        for (i in 0 until n) {
            val edge = Raster.smoothstep(edgeLow, 1f, min(skinCore.values[i], ovalCore.values[i]))
            val onFace = edge * skin.values[i]
            // The light strip has a shoulder: skin already near clipping (a shiny nose) isn't lifted.
            val lin = LUMA_R * ColorMath.toLinear(image.r.values[i]) + LUMA_G * ColorMath.toLinear(image.g.values[i]) + LUMA_B * ColorMath.toLinear(image.b.values[i])
            val shoulder = 1f - Raster.smoothstep(CONTOUR_LIGHT_SHOULDER_FROM, CONTOUR_LIGHT_SHOULDER_TO, lin)
            var ev = a * (-CONTOUR_SHADE_EV * shadeSoft.values[i] * onFace + CONTOUR_LIGHT_EV * lightSoft.values[i] * onFace * shoulder)
            if (jawSoft != null && body != null) ev -= a * CONTOUR_SHADE_EV * jawSoft.values[i] * body.values[i] * (1f - skin.values[i])
            if (ev == 0f) continue
            val g = 2f.pow(ev)
            image.r.values[i] = ColorMath.toSrgb(ColorMath.toLinear(image.r.values[i]) * g)
            image.g.values[i] = ColorMath.toSrgb(ColorMath.toLinear(image.g.values[i]) * g)
            image.b.values[i] = ColorMath.toSrgb(ColorMath.toLinear(image.b.values[i]) * g)
        }
        return path
    }

    /** Which skin mask Contour used. */
    enum class ContourPath(val note: String?) {
        MODEL(null),
        COLOUR("Contour found the skin by colour (the skin model isn't on the phone)"),
    }

    /**
     * Contour's no-model skin: the outline (eyes, brows and lips cut out) times skin likelihood
     * read on a guided-smoothed copy of the photo (smooth at pore level, sharp at the jaw and
     * hairline), with a darkness floor at a quarter of the face's median brightness, so hair and
     * deep shadow beside the face stay out and a cheek in side light stays in. No warmth gate.
     */
    private fun colourSkin(image: RgbImage, c: FaceContours, luma: Plane, width: Float, refine: Int): Plane {
        val w = image.width
        val h = image.height
        val n = w * h
        val geometry = Plane(w, h)
        Raster.fillPolygon(geometry, c.ovalPolygon(), 1f)
        listOf(
            FaceContours.scaled(c.leftEyePolygon(), 1.3f),
            FaceContours.scaled(c.rightEyePolygon(), 1.3f),
            FaceContours.scaled(c.leftBrowPolygon(), 1.2f),
            FaceContours.scaled(c.rightBrowPolygon(), 1.2f),
            FaceContours.scaled(c.lipsPolygon(), 1.1f),
        ).forEach { Raster.fillPolygon(geometry, it, 0f) }
        val r = MaskRefine.guided(luma, image.r, refine, CONTOUR_SMOOTH_EPS, 1)
        val g = MaskRefine.guided(luma, image.g, refine, CONTOUR_SMOOTH_EPS, 1)
        val b = MaskRefine.guided(luma, image.b, refine, CONTOUR_SMOOTH_EPS, 1)
        val smoothLuma = Plane(w, h, FloatArray(n) { i -> LUMA_R * r.values[i] + LUMA_G * g.values[i] + LUMA_B * b.values[i] })
        val likely = Plane(w, h, FloatArray(n) { i ->
            if (geometry.values[i] <= 0f) 0f else Raster.smoothstep(0f, CONTOUR_GATE_FULL, RetouchEngine.skinLikelihood(r.values[i], g.values[i], b.values[i]))
        })
        val median = medianOf(likely) { i -> smoothLuma.values[i] } ?: 0f
        for (i in 0 until n) {
            if (likely.values[i] <= 0f) continue
            likely.values[i] *= Raster.smoothstep(median * CONTOUR_DARK_FLOOR, median * CONTOUR_DARK_FLOOR * 1.6f, smoothLuma.values[i])
        }
        // The likelihood itself is smoothed by the guided filter on the photo, so it has no pore print.
        return MaskRefine.guided(luma, likely, refine, CONTOUR_REFINE_EPS, 1).also { p -> for (i in 0 until n) p.values[i] = p.values[i].coerceIn(0f, 1f) * geometry.values[i] }
    }

    /**
     * Where [skin] ends, walking from [from] along [dir] (unit length) past the eye's own dark
     * pixels: the last pixel above half before it drops below for good, or null when the walk
     * leaves the photo or runs past a face width without finding it.
     */
    private fun skinEdge(skin: Plane, from: Pt, dir: Pt, width: Float): Pt? {
        var last: Pt? = null
        var t = width * 0.08f
        while (t < width) {
            val p = from + dir * t
            val x = p.x.toInt()
            val y = p.y.toInt()
            if (x < 0 || y < 0 || x >= skin.width || y >= skin.height) return null
            if (skin[x, y] >= 0.5f) last = p else if (last != null) return last
            t += 1f
        }
        return null
    }

    /** The outline point on side [sign] closest to the height [level] (in face widths below the eye line). */
    private inline fun earPoint(oval: List<Pt>, sign: Float, level: Float, side: (Pt) -> Float, below: (Pt) -> Float): Pt =
        oval.filter { side(it) * sign > 0f }.minByOrNull { abs(below(it) - level) } ?: oval.maxBy { side(it) * sign }

    private fun segmentDistance(p: Pt, a: Pt, b: Pt): Float {
        val ab = b - a
        val len2 = ab.x * ab.x + ab.y * ab.y
        val t = if (len2 > 0f) (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / len2).coerceIn(0f, 1f) else 0f
        return (p - (a + ab * t)).length()
    }

    private fun polygonDistance(p: Pt, polygon: List<Pt>): Float {
        var best = Float.MAX_VALUE
        for (k in polygon.indices) best = min(best, segmentDistance(p, polygon[k], polygon[(k + 1) % polygon.size]))
        return best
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
    /** Contour's shade at 100, in stops of exposure (linear light), where the template is full. */
    const val CONTOUR_SHADE_EV: Float = 0.35f
    /** Contour's centre light at 100, in stops: a quarter of the shade. */
    const val CONTOUR_LIGHT_EV: Float = 0.09f

    /** The skin mask is refined over a face width over this many pixels. */
    private const val CONTOUR_REFINE_PER_FACE: Float = 60f
    /** Guided-filter regularisation for the skin mask (on 0..1 brightness): pores fall well below it. */
    private const val CONTOUR_REFINE_EPS: Float = 1e-3f
    /** The no-model fallback reads skin colour on a copy smoothed with this regularisation. */
    private const val CONTOUR_SMOOTH_EPS: Float = 4e-3f

    /** Skin likelihood at which the no-model fallback counts a pixel fully as skin. */
    private const val CONTOUR_GATE_FULL: Float = 0.3f
    /** No-model fallback: below this share of the face's median brightness a pixel is hair or deep shadow. */
    private const val CONTOUR_DARK_FLOOR: Float = 0.25f

    /** No shade in the outer [CONTOUR_EDGE_ZERO] of the face width; full from [CONTOUR_EDGE_FULL]. */
    private const val CONTOUR_EDGE_ZERO: Float = 0.04f
    private const val CONTOUR_EDGE_FULL: Float = 0.10f

    /** The hollow starts at this share of the way from the eye line down to the mouth (the tragus). */
    private const val CONTOUR_TRAGUS: Float = 0.3f
    /** The far cheek's band is never narrowed below cos(asin(0.8)) = 0.6 of the near one. */
    private const val CONTOUR_MAX_SIN_YAW: Float = 0.8f
    /** The light strip lifts full below this linear luminance and not at all from the next. */
    private const val CONTOUR_LIGHT_SHOULDER_FROM: Float = 0.5f
    private const val CONTOUR_LIGHT_SHOULDER_TO: Float = 0.7f
    /** The cheekbone hollow runs from the outline by the ear this share of the way to the mouth corner (about the mid-pupil line; its outer part is inside the 10% edge ramp). */
    private const val CONTOUR_HOLLOW_REACH: Float = 0.55f
    /** Width of the hollow band, in face widths. */
    private const val CONTOUR_HOLLOW_WIDTH: Float = 0.07f
    /** Temple shade, as a share of the hollow's. */
    private const val CONTOUR_TEMPLE: Float = 0.6f
    /** Shade under the jaw (body-skin mask only), as a share of the hollow's, and how far down the neck it reaches. */
    private const val CONTOUR_JAW: Float = 0.7f
    private const val CONTOUR_JAW_REACH: Float = 0.08f
    /** The template is softened over a face width over this many pixels. */
    private const val CONTOUR_SOFT_PER_FACE: Float = 30f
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
