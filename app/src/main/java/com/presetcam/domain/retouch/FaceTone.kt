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
    /** The redness step's two scales for a face [faceWidth] pixels wide: the patch blur and the field it is judged against. */
    internal fun rednessRadii(faceWidth: Float): Pair<Int, Int> {
        val small = max(2, (faceWidth / 60f).roundToInt())
        return small to max(small + 1, (faceWidth * REDNESS_REACH).roundToInt())
    }

    /**
     * At full strength. 0.08 and 0.05 changed the face by 1 to 2 levels at the default 35, under
     * what anyone sees: on the phone (Dec 25 run) only one pixel moved by more than 3 levels.
     */
    /**
     * Contour's shade at 100, in stops of exposure (linear light), where the template is full.
     * 0.30: on his own face (Dec 29 sheets) 0.35 reached -0.35 EV, 22% darker, which the image
     * reviewer judged too strong; the fixtures it passed sat at 0.29-0.30.
     */
    const val CONTOUR_SHADE_EV: Float = 0.30f
    /** Contour's centre light at 100, in stops: a quarter of the shade. */
    const val CONTOUR_LIGHT_EV: Float = 0.09f
    /** The skin mask is refined over a face width over this many pixels. */
    private const val CONTOUR_REFINE_PER_FACE: Float = 60f
    /** Guided-filter regularisation for the skin mask (on 0..1 brightness): pores fall well below it. */
    private const val CONTOUR_REFINE_EPS: Float = 1e-3f
    /** The no-model fallback reads skin colour on a copy smoothed with this regularisation. */
    private const val CONTOUR_SMOOTH_EPS: Float = 4e-3f
    /** No-model fallback: below this share of the face's median brightness a pixel is hair or deep shadow. */
    private const val CONTOUR_DARK_FLOOR: Float = 0.25f
    /** Against background, no shade in the outer [CONTOUR_EDGE_ZERO] of the face width; full from [CONTOUR_EDGE_FULL]. */
    private const val CONTOUR_EDGE_ZERO: Float = 0.04f
    private const val CONTOUR_EDGE_FULL: Float = 0.10f
    /** Against hair, an ear or the neck, none in the outer [CONTOUR_SOFT_EDGE_ZERO]; full from [CONTOUR_SOFT_EDGE_FULL]. */
    private const val CONTOUR_SOFT_EDGE_ZERO: Float = 0.02f
    private const val CONTOUR_SOFT_EDGE_FULL: Float = 0.05f
    /** The two fades blend along the edge over this share of the face width. */
    private const val CONTOUR_EDGE_BLEND: Float = 0.08f
    /** No-model fallback: beside the face, darker than this share of the face's median brightness is hair. */
    private const val CONTOUR_SOFT_DARK: Float = 0.5f
    private const val BEYOND_BACKGROUND: Byte = 0
    private const val BEYOND_SOFT: Byte = 1
    /** The hollow starts at this share of the way from the eye line down to the mouth (the tragus). */
    private const val CONTOUR_TRAGUS: Float = 0.3f
    /** The far cheek's hollow is never narrowed below cos(asin(0.8)) = 0.6 of the near one. */
    private const val CONTOUR_MAX_SIN_YAW: Float = 0.8f
    /** The light strip lifts full below this linear luminance and not at all from the next. */
    private const val CONTOUR_LIGHT_SHOULDER_FROM: Float = 0.5f
    private const val CONTOUR_LIGHT_SHOULDER_TO: Float = 0.7f
    /** The light strip is full within [CONTOUR_LIGHT_FROM] face widths of the centre line and gone from [CONTOUR_LIGHT_TO]. */
    private const val CONTOUR_LIGHT_FROM: Float = 0.06f
    private const val CONTOUR_LIGHT_TO: Float = 0.14f
    /** Where the hollow's tail meets the centre strip, the lift gives way twice as fast. */
    private const val CONTOUR_LIGHT_GIVES_WAY: Float = 2f
    /**
     * The steepest the shade may rise from the edge, in EV per 1% of the face width: below the
     * 0.03 the review set, with room for the fade's own start moving where wall meets hair.
     */
    private const val CONTOUR_SLOPE_CAP_EV: Float = 0.025f
    /** Temple shade, as a share of the hollow's, from [CONTOUR_TEMPLE_FROM] to [CONTOUR_TEMPLE_TO] face widths off centre, fading out over [CONTOUR_TEMPLE_FADE] above the brows. */
    private const val CONTOUR_TEMPLE: Float = 0.6f
    private const val CONTOUR_TEMPLE_FROM: Float = 0.22f
    private const val CONTOUR_TEMPLE_TO: Float = 0.38f
    private const val CONTOUR_TEMPLE_FADE: Float = 0.12f
    /**
     * Shade under the jaw (body-skin mask only), as a share of the hollow's: it rises over
     * [CONTOUR_JAW_RISE] below the outline (the jaw line is a real edge in the photo) and fades
     * from [CONTOUR_JAW_FALL_FROM] to [CONTOUR_JAW_REACH] down the neck.
     */
    private const val CONTOUR_JAW: Float = 0.6f
    private const val CONTOUR_JAW_RISE: Float = 0.03f
    private const val CONTOUR_JAW_FALL_FROM: Float = 0.04f
    private const val CONTOUR_JAW_REACH: Float = 0.12f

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
     * Contour (design note docs/design/contour-skin-gate.md, 1.23.28 second round): a soft shade
     * in the hollow under each cheekbone, at the temples and (with the body-skin mask) under the
     * jaw, and a light strip down the centre, applied as a change of exposure in linear light, so a
     * cheek in shadow and a lit cheek get the same change in stops and hue and saturation hold.
     *
     * The hollow is a tilted Gaussian: it peaks about a third of the way from the face's edge by
     * the ear toward the mouth corner and falls off smoothly in every direction, so it has no flat
     * core and no blunt ends, and its steepest slope at 100 is under 0.03 stops per 1% of the face
     * width (the same cap holds for the temples and the light strip).
     *
     * Where the shade may fall is decided by [faceSkin], [bodySkin] and [hair] (MediaPipe Selfie
     * Multiclass on this crop) when the app has them, refined with the guided filter at a sixtieth
     * of the face so it follows the jaw and hairline at pixel level and is smooth at pore level.
     * Without the model a colour fallback runs: skin likelihood on a guided-smoothed copy of the
     * photo, and a darkness floor so low (a quarter of the face's median brightness) that a cheek
     * in shadow stays in.
     *
     * At the face's edge the shade fades by what lies beyond it: against background (a wall, the
     * sky) it is 0 in the outer 4% of the face width and full from 10%, so the silhouette does not
     * move; against hair, an ear or the neck it is 0 in the outer 2% and full from 5%, so the shade
     * reaches the hairline and the ear. The two blend over 4% of the face along the edge.
     *
     * Only the face's box (the outline grown by the jaw reach) is worked on, with no allocation per
     * pixel; linear light goes through [ColorMath]'s tables.
     *
     * Returns which skin path ran, for the step note.
     */
    fun contour(
        image: RgbImage,
        c: FaceContours,
        amount: Float,
        faceSkin: Plane? = null,
        bodySkin: Plane? = null,
        hair: Plane? = null,
        shadeMap: Plane? = null,
        skinMap: Plane? = null,
    ): ContourPath {
        val w = image.width
        val h = image.height
        val n = w * h
        val width = c.faceWidth
        val a = amount.coerceIn(0f, 1f)
        val ax = c.axis.x
        val ay = c.axis.y
        val eyesMid = (c.leftEyeCenter + c.rightEyeCenter) * 0.5f
        val mouthPoly = c.mouthPolygon()
        val mouth = FaceContours.centroid(mouthPoly)
        var dnx = -ay
        var dny = ax
        if (dnx * (mouth.x - eyesMid.x) + dny * (mouth.y - eyesMid.y) < 0f) {
            dnx = -dnx
            dny = -dny
        }
        val down = Pt(dnx, dny)
        val axis = Pt(ax, ay)
        val cx = eyesMid.x
        val cy = eyesMid.y
        fun sideOf(p: Pt) = ((p.x - cx) * ax + (p.y - cy) * ay) / width
        fun belowOf(p: Pt) = ((p.x - cx) * dnx + (p.y - cy) * dny) / width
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
        val hairMask = if (path == ContourPath.MODEL && hair != null && hair.width == w && hair.height == h) hair else null
        val ovalMask = Plane(w, h).also { Raster.fillPolygon(it, oval, 1f) }

        // The face's box: the outline grown by the reach under the jaw and the edge fade.
        val grow = width * (CONTOUR_JAW_REACH + CONTOUR_EDGE_FULL)
        val x0 = max(0, (oval.minOf { it.x } - grow).toInt())
        val y0 = max(0, (oval.minOf { it.y } - grow).toInt())
        val x1 = min(w, (oval.maxOf { it.x } + grow).toInt() + 1)
        val y1 = min(h, (oval.maxOf { it.y } + grow).toInt() + 1)
        if (x1 - x0 < 2 || y1 - y0 < 2) return path
        val bw = x1 - x0
        val bh = y1 - y0

        // What lies beyond the face, for the edge fade: background, or hair, an ear or the neck.
        val faceMedian = medianOf(skin) { i -> luma.values[i] } ?: 0.5f
        val beyond = ByteArray(bw * bh)
        val toEdge = FloatArray(bw * bh)
        for (by in 0 until bh) for (bx in 0 until bw) {
            val j = by * bw + bx
            val i = (y0 + by) * w + x0 + bx
            if (ovalMask.values[i] > 0.5f && skin.values[i] >= 0.5f) {
                toEdge[j] = Float.MAX_VALUE
                continue
            }
            toEdge[j] = 0f
            val soft = if (path == ContourPath.MODEL) {
                (hairMask != null && hairMask.values[i] >= 0.5f) || skin.values[i] >= 0.5f || (body != null && body.values[i] >= 0.5f)
            } else {
                luma.values[i] < faceMedian * CONTOUR_SOFT_DARK ||
                    RetouchEngine.skinLikelihood(image.r.values[i], image.g.values[i], image.b.values[i]) >= CONTOUR_GATE_FULL
            }
            beyond[j] = if (soft) BEYOND_SOFT else BEYOND_BACKGROUND
        }
        // Only what lies beyond the face's outer edge starts a fade. Holes in the skin (eyes, brows,
        // nostrils, lips, glasses) get no shade from the skin gate already; a fade around them
        // would draw a ring of lighter or darker skin about each one.
        openToOutside(toEdge, bw, bh)
        chamfer(toEdge, beyond, bw, bh)
        // A share of background among the nearest edges, blended along the edge so the fade's
        // width changes smoothly where a cheek's wall meets its sideburn.
        val againstBackground = Raster.boxBlur(
            Plane(bw, bh, FloatArray(bw * bh) { j -> if (beyond[j] == BEYOND_BACKGROUND) 1f else 0f }),
            max(1, (width * CONTOUR_EDGE_BLEND).roundToInt()),
        )
        // Distance below the outline, for the shade under the jaw.
        val belowJaw = if (body != null) {
            val d = FloatArray(bw * bh)
            val none = ByteArray(bw * bh)
            for (by in 0 until bh) for (bx in 0 until bw) {
                d[by * bw + bx] = if (ovalMask.values[(y0 + by) * w + x0 + bx] > 0.5f) 0f else Float.MAX_VALUE
            }
            chamfer(d, none, bw, bh)
            d
        } else null

        // The hollow: from the face's own edge by the ear, at the zygomatic arch's height (halfway
        // between the eye line and the nose base; a third of the way to the mouth without the
        // nose contour), found by walking out along the eye line from below each eye, toward the
        // mouth corner.
        val nose = c.noseBottom.takeIf { it.isNotEmpty() }?.let { FaceContours.centroid(it) }
        val level = nose?.let { 0.5f * belowOf(it) }?.takeIf { it > 0f && it < mouthBelow } ?: (CONTOUR_TRAGUS * mouthBelow)
        val tragus = down * (level * width)
        val fromL = c.leftEyeCenter + tragus
        val fromR = c.rightEyeCenter + tragus
        val earL = skinEdge(skin, ovalMask, fromL, if (sideOf(fromL) < 0f) axis * -1f else axis, width) ?: earPoint(oval, -1f, level, ::sideOf, ::belowOf)
        val earR = skinEdge(skin, ovalMask, fromR, if (sideOf(fromR) < 0f) axis * -1f else axis, width) ?: earPoint(oval, 1f, level, ::sideOf, ::belowOf)
        // Head turn: the far cheek is seen foreshortened, so its hollow is narrowed and lightened
        // by cos(yaw), read from how far the nose (or the eyes' midpoint) sits off the outline's
        // centre; the near cheek keeps the full hollow.
        val centre = nose ?: (c.noseBridge.lastOrNull() ?: eyesMid)
        val leftHalf = sideOf(centre) - oval.minOf { sideOf(it) }
        val rightHalf = oval.maxOf { sideOf(it) } - sideOf(centre)
        val sinYaw = ((rightHalf - leftHalf) / (rightHalf + leftHalf).coerceAtLeast(1e-3f)).coerceIn(-CONTOUR_MAX_SIN_YAW, CONTOUR_MAX_SIN_YAW)
        val cosYaw = sqrt(1f - sinYaw * sinYaw)
        val cornerL = mouthPoly.minByOrNull { sideOf(it) } ?: mouth
        val cornerR = mouthPoly.maxByOrNull { sideOf(it) } ?: mouth
        // A beard: where the hollow's core would fall on it, the band moves up toward the
        // cheekbone, onto bare skin, as a contour is laid above a beard line. It moves the least
        // that keeps nearly all the skin it could reach, and no more than
        // [CONTOUR_HOLLOW_LIFT_MAX] face widths, so a clean-shaven face keeps its band in place.
        val edgeFrom = CONTOUR_SOFT_EDGE_ZERO * width
        val edgeTo = CONTOUR_SOFT_EDGE_FULL * width
        fun onSkin(h: Hollow, lift: Float): Float {
            val bounds = h.bounds()
            val sx = -down.x * lift
            val sy = -down.y * lift
            var mass = 0f
            var kept = 0f
            val step = 2
            var y = max(y0, (bounds[1] + sy).toInt())
            val yEnd = min(y1 - 1, (bounds[3] + sy).toInt())
            while (y <= yEnd) {
                var x = max(x0, (bounds[0] + sx).toInt())
                val xEnd = min(x1 - 1, (bounds[2] + sx).toInt())
                while (x <= xEnd) {
                    val t = h.at(x + 0.5f - sx, y + 0.5f - sy)
                    if (t > 0f) {
                        val i = y * w + x
                        mass += t
                        if (ovalMask.values[i] > 0.5f) {
                            kept += t * skin.values[i] * Raster.smoothstep(edgeFrom, edgeTo, toEdge[(y - y0) * bw + x - x0])
                        }
                    }
                    x += step
                }
                y += step
            }
            return if (mass > 0f) kept / mass else 0f
        }
        fun clearOfBeard(h: Hollow): Hollow {
            val steps = CONTOUR_HOLLOW_LIFT_STEPS
            val maxLift = CONTOUR_HOLLOW_LIFT_MAX * width
            val kept = FloatArray(steps + 1) { k -> onSkin(h, maxLift * k / steps) }
            val best = kept.max()
            if (kept[0] >= best - CONTOUR_HOLLOW_LIFT_SLACK) return h
            val k = (1..steps).first { kept[it] >= best - CONTOUR_HOLLOW_LIFT_SLACK }
            val lift = maxLift * k / steps
            return h.moved(-down.x * lift, -down.y * lift)
        }
        val hollowL = clearOfBeard(Hollow.of(earL, cornerL, width, if (sinYaw > 0f) cosYaw else 1f, axis))
        val hollowR = clearOfBeard(Hollow.of(earR, cornerR, width, if (sinYaw < 0f) cosYaw else 1f, axis))
        // For the review sheets and the phone zip: the skin mask Contour used, and its template
        // (the shade before the mask and the edge fade cut it), in stops.
        if (skinMap != null && skinMap.width == w && skinMap.height == h) skin.values.copyInto(skinMap.values)

        // The shade's template on the face, 0..1: both cheekbone hollows and the temples (the sides
        // of the upper face, above the brows).
        fun template(px: Float, py: Float, side: Float, below: Float): Float {
            val temple = CONTOUR_TEMPLE * Raster.smoothstep(CONTOUR_TEMPLE_FROM, CONTOUR_TEMPLE_TO, abs(side)) *
                (1f - Raster.smoothstep(browBelow - CONTOUR_TEMPLE_FADE, browBelow + 0.02f, below))
            return max(max(hollowL.at(px, py), hollowR.at(px, py)), temple)
        }

        val zero = CONTOUR_EDGE_ZERO * width
        val full = CONTOUR_EDGE_FULL * width
        val softZero = CONTOUR_SOFT_EDGE_ZERO * width
        val softFull = CONTOUR_SOFT_EDGE_FULL * width
        val jawRise = CONTOUR_JAW_RISE * width
        val jawFallFrom = CONTOUR_JAW_FALL_FROM * width
        val jawReach = CONTOUR_JAW_REACH * width
        val shadeEv = a * CONTOUR_SHADE_EV
        val lightEv = a * CONTOUR_LIGHT_EV
        val r = image.r.values
        val g = image.g.values
        val b = image.b.values
        for (by in 0 until bh) {
            val y = y0 + by
            val py = y + 0.5f
            for (bx in 0 until bw) {
                val x = x0 + bx
                val px = x + 0.5f
                val i = y * w + x
                val j = by * bw + bx
                val side = ((px - cx) * ax + (py - cy) * ay) / width
                val below = ((px - cx) * dnx + (py - cy) * dny) / width
                val s = skin.values[i]
                var ev = 0f
                if (ovalMask.values[i] > 0f) {
                    if (shadeMap != null) shadeMap.values[i] = shadeEv * template(px, py, side, below)
                    if (s <= 0f) continue
                    val d = toEdge[j]
                    val wide = Raster.smoothstep(zero, full, d)
                    val narrow = Raster.smoothstep(softZero, softFull, d)
                    val bg = againstBackground.values[j]
                    val onFace = (narrow + (wide - narrow) * bg) * s
                    // Near the edge the shade may only grow as fast as the slope cap allows, from
                    // where its fade starts (4% of the face against a wall, 2% against hair or an
                    // ear). A fixed ramp would multiply a deep hollow and outrun the cap.
                    val start = softZero + (zero - softZero) * bg
                    val allowed = (CONTOUR_SLOPE_CAP_EV * (d - start) / (0.01f * width)).coerceAtLeast(0f)
                    if (allowed <= 0f) continue
                    val shade = template(px, py, side, below)
                    // Centre strip: forehead, nose bridge and chin. It has a shoulder: skin already
                    // near clipping (a shiny nose) isn't lifted.
                    val light = 1f - Raster.smoothstep(CONTOUR_LIGHT_FROM, CONTOUR_LIGHT_TO, abs(side))
                    var lift = 0f
                    if (light > 0f) {
                        val lin = LUMA_R * ColorMath.toLinear(r[i]) + LUMA_G * ColorMath.toLinear(g[i]) + LUMA_B * ColorMath.toLinear(b[i])
                        lift = light * (1f - Raster.smoothstep(CONTOUR_LIGHT_SHOULDER_FROM, CONTOUR_LIGHT_SHOULDER_TO, lin))
                    }
                    val dark = smoothMin(shadeEv * shade, allowed).coerceAtLeast(0f)
                    // Where the hollow's tail reaches the centre strip the two would steepen each
                    // other (one falls toward the centre, the other rises), so the lift gives way.
                    ev = -dark * s + lightEv * lift * onFace * (1f - CONTOUR_LIGHT_GIVES_WAY * shade).coerceAtLeast(0f)
                } else if (body != null && belowJaw != null && below > mouthBelow) {
                    // Under the jaw, on the neck just below the outline: it starts at the jaw line,
                    // where the photo has its own edge, and fades down the neck.
                    val bs = body.values[i] * (1f - s)
                    if (bs <= 0f) continue
                    val d = belowJaw[j]
                    val jaw = CONTOUR_JAW * Raster.smoothstep(0f, jawRise, d) * (1f - Raster.smoothstep(jawFallFrom, jawReach, d)) *
                        Raster.smoothstep(mouthBelow, mouthBelow + 0.15f, below)
                    ev = -shadeEv * jaw * bs
                }
                if (ev == 0f) continue
                val gain = 2f.pow(ev)
                r[i] = ColorMath.toSrgb(ColorMath.toLinear(r[i]) * gain)
                g[i] = ColorMath.toSrgb(ColorMath.toLinear(g[i]) * gain)
                b[i] = ColorMath.toSrgb(ColorMath.toLinear(b[i]) * gain)
            }
        }
        return path
    }

    /**
     * One cheekbone hollow: the soft shadow under the zygomatic arch, a band running from the
     * face's edge by the ear [from] toward the mouth corner. It is a tilted Gaussian, long along
     * that line ([CONTOUR_HOLLOW_SIGMA_ALONG]) and narrow across it ([CONTOUR_HOLLOW_SIGMA_ACROSS]),
     * so it reads as a slanted band, not a round patch; its peak sits [CONTOUR_HOLLOW_CLEAR] face
     * widths in from the edge (below the outer eye corner), far enough in that the edge fade and
     * the slope cap leave its outer half intact, and past the peak it runs on to the nasolabial
     * fold (see [CONTOUR_HOLLOW_SIGMA_INNER]). On the far cheek of a turned head the band is
     * foreshortened like the face: [strength] is cos(yaw), and each sigma shrinks by how much of it
     * lies across the face (the turn squeezes the face sideways only).
     */
    private class Hollow(
        private val ox: Float,
        private val oy: Float,
        private val ux: Float,
        private val uy: Float,
        private val peakAt: Float,
        private val alongInv: Float,
        private val innerInv: Float,
        private val acrossInv: Float,
        private val reach: Float,
        private val strength: Float,
    ) {
        fun at(px: Float, py: Float): Float {
            val dx = px - ox
            val dy = py - oy
            val across = (-dx * uy + dy * ux) * acrossInv
            if (across > reach || across < -reach) return 0f
            val past = dx * ux + dy * uy - peakAt
            val along = past * (if (past > 0f) innerInv else alongInv)
            if (along > reach || along < -reach) return 0f
            return strength * exp(-0.5f * (along * along + across * across))
        }

        /** The same band moved by ([dx], [dy]) pixels. */
        fun moved(dx: Float, dy: Float): Hollow = Hollow(ox + dx, oy + dy, ux, uy, peakAt, alongInv, innerInv, acrossInv, reach, strength)

        /** Box holding all of the band: left, top, right, bottom. */
        fun bounds(): FloatArray {
            val cx = ox + ux * peakAt
            val cy = oy + uy * peakAt
            val a = reach / min(alongInv, innerInv)
            val c = reach / acrossInv
            val hx = abs(ux) * a + abs(uy) * c
            val hy = abs(uy) * a + abs(ux) * c
            return floatArrayOf(cx - hx, cy - hy, cx + hx, cy + hy)
        }

        companion object {
            /** [axis] is the face's left-to-right axis (unit); [strength] cos(yaw) on the far cheek, else 1. */
            fun of(from: Pt, corner: Pt, width: Float, strength: Float, axis: Pt): Hollow {
                val d = corner - from
                val len = d.length().coerceAtLeast(1f)
                val ux = d.x / len
                val uy = d.y / len
                // How much of each direction lies across the face (along its left-to-right axis):
                // that part is squeezed by the turn, the rest is not.
                val alongSide = ux * axis.x + uy * axis.y
                val acrossSide = -uy * axis.x + ux * axis.y
                val squeezeAlong = sqrt((strength * alongSide).pow(2) + (1f - alongSide * alongSide).coerceAtLeast(0f))
                val squeezeAcross = sqrt((strength * acrossSide).pow(2) + (1f - acrossSide * acrossSide).coerceAtLeast(0f))
                val peakAt = min(CONTOUR_HOLLOW_CLEAR * width * squeezeAlong, CONTOUR_HOLLOW_FURTHEST * len)
                val foldAt = len - CONTOUR_HOLLOW_FOLD_GAP * width * squeezeAlong
                val inner = ((foldAt - peakAt) / CONTOUR_HOLLOW_FOLD_SIGMAS)
                    .coerceIn(CONTOUR_HOLLOW_SIGMA_INNER * width * squeezeAlong, CONTOUR_HOLLOW_SIGMA_INNER_MAX * width * squeezeAlong)
                return Hollow(
                    from.x, from.y, ux, uy,
                    peakAt = peakAt,
                    alongInv = 1f / (CONTOUR_HOLLOW_SIGMA_ALONG * width * squeezeAlong),
                    innerInv = 1f / inner,
                    acrossInv = 1f / (CONTOUR_HOLLOW_SIGMA_ACROSS * width * squeezeAcross),
                    reach = 3.5f,
                    strength = strength,
                )
            }
        }
    }

    /**
     * Two-pass chamfer distance (steps 1 and √2) over a [bw]×[bh] box: on return [d] holds each
     * pixel's distance to the nearest pixel that started at 0, and [label] that pixel's label.
     * Pixels to measure start at [Float.MAX_VALUE].
     */
    private fun chamfer(d: FloatArray, label: ByteArray, bw: Int, bh: Int) {
        val diag = 1.4142135f
        fun relax(j: Int, k: Int, step: Float) {
            val v = d[k] + step
            if (v < d[j]) {
                d[j] = v
                label[j] = label[k]
            }
        }
        for (y in 0 until bh) for (x in 0 until bw) {
            val j = y * bw + x
            if (d[j] == 0f) continue
            if (x > 0) relax(j, j - 1, 1f)
            if (y > 0) {
                relax(j, j - bw, 1f)
                if (x > 0) relax(j, j - bw - 1, diag)
                if (x < bw - 1) relax(j, j - bw + 1, diag)
            }
        }
        for (y in bh - 1 downTo 0) for (x in bw - 1 downTo 0) {
            val j = y * bw + x
            if (d[j] == 0f) continue
            if (x < bw - 1) relax(j, j + 1, 1f)
            if (y < bh - 1) {
                relax(j, j + bw, 1f)
                if (x < bw - 1) relax(j, j + bw + 1, diag)
                if (x > 0) relax(j, j + bw - 1, diag)
            }
        }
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
     * Where the face ends ([skin] inside the outline [oval]), walking from [from] along [dir]
     * (unit length) past the eye's own dark pixels: the last pixel above half before it drops below for good, or null when the walk
     * leaves the photo or runs past a face width without finding it.
     */
    private fun skinEdge(skin: Plane, oval: Plane, from: Pt, dir: Pt, width: Float): Pt? {
        var last: Pt? = null
        var t = width * 0.08f
        while (t < width) {
            val p = from + dir * t
            val x = p.x.toInt()
            val y = p.y.toInt()
            if (x < 0 || y < 0 || x >= skin.width || y >= skin.height) return null
            if (skin[x, y] >= 0.5f && oval[x, y] > 0.5f) last = p else if (last != null) return last
            t += 1f
        }
        return null
    }

    /** The outline point on side [sign] closest to the height [level] (in face widths below the eye line). */
    private inline fun earPoint(oval: List<Pt>, sign: Float, level: Float, side: (Pt) -> Float, below: (Pt) -> Float): Pt =
        oval.filter { side(it) * sign > 0f }.minByOrNull { abs(below(it) - level) } ?: oval.maxBy { side(it) * sign }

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

    /**
     * Turns the seeds (0 in [d]) that no path of seeds links to the box's border into face
     * (Float.MAX_VALUE), so only the outer edge starts the fade.
     */
    private fun openToOutside(d: FloatArray, bw: Int, bh: Int) {
        val reached = BooleanArray(bw * bh)
        val queue = IntArray(bw * bh)
        var head = 0
        var tail = 0
        fun visit(j: Int) {
            if (d[j] != 0f || reached[j]) return
            reached[j] = true
            queue[tail++] = j
        }
        for (x in 0 until bw) { visit(x); visit((bh - 1) * bw + x) }
        for (y in 0 until bh) { visit(y * bw); visit(y * bw + bw - 1) }
        while (head < tail) {
            val j = queue[head++]
            val x = j % bw
            val y = j / bw
            if (x > 0) visit(j - 1)
            if (x < bw - 1) visit(j + 1)
            if (y > 0) visit(j - bw)
            if (y < bh - 1) visit(j + bw)
        }
        for (j in d.indices) if (d[j] == 0f && !reached[j]) d[j] = Float.MAX_VALUE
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

    /** Skin likelihood at which the no-model fallback counts a pixel fully as skin. */
    private const val CONTOUR_GATE_FULL: Float = 0.3f

    /**
     * The hollow's peak sits this many face widths along its line in from the face's edge by the
     * ear, about below the outer eye corner: past the slope-capped rise from the edge (full from
     * about 0.16 of the face), so the band's outer half is not cut off and the band keeps its
     * length, and short of the centre strip's light, so the two ramps never stack past the slope
     * cap. On his face (Dec 29) the old
     * peak, a third of the way to the mouth corner, left only the band's inner half: a round
     * patch 144 x 146 px mid-cheek.
     */
    private const val CONTOUR_HOLLOW_CLEAR: Float = 0.21f

    /** ...but no further along the line to the mouth corner than this share of it. */
    private const val CONTOUR_HOLLOW_FURTHEST: Float = 0.7f

    /**
     * The band's sigmas in face widths: long along the line to the mouth corner, narrow across it
     * ([CONTOUR_HOLLOW_SIGMA_ACROSS]). At 0.30 stops the steepest slope is 0.30 x e^-1/2 / sigma:
     * 0.028 stops per 1% of the face across (under the 0.03 the review set), 0.014 along toward the
     * ear and at most 0.018 toward the mouth.
     */
    private const val CONTOUR_HOLLOW_SIGMA_ALONG: Float = 0.13f

    /**
     * Over a beard, the hollow moves up toward the cheekbone by at most this share of the face's
     * width (about the height of the cheekbone's underside), in [CONTOUR_HOLLOW_LIFT_STEPS] steps;
     * it takes the least lift whose band keeps within [CONTOUR_HOLLOW_LIFT_SLACK] of the most skin
     * any lift reaches.
     */
    private const val CONTOUR_HOLLOW_LIFT_MAX: Float = 0.08f
    private const val CONTOUR_HOLLOW_LIFT_STEPS: Int = 16
    private const val CONTOUR_HOLLOW_LIFT_SLACK: Float = 0.05f

    /**
     * Past its deepest point the band runs on toward the mouth corner and stops at the nasolabial
     * fold, which crosses its line about [CONTOUR_HOLLOW_FOLD_GAP] face widths short of the corner.
     * Its inner sigma is set so the band's visible end, a sixth of its depth
     * ([CONTOUR_HOLLOW_FOLD_SIGMAS] sigmas out, sqrt(2 ln 6)), lands on the fold: never shorter than
     * [CONTOUR_HOLLOW_SIGMA_INNER] (round 3's taper, which a frontal face's short cheek still gets)
     * nor longer than [CONTOUR_HOLLOW_SIGMA_INNER_MAX] face widths. A Gaussian end, not a cut, so the
     * slope cap holds. Round 3 stopped every band at 0.10: on the near cheek of a turned head (his
     * face, Dec 29, IQ21) the ear side is cut by the edge fade, so what was left was an oval patch,
     * long/short 1.42 at -0.05 EV. Running it to the fold, and the band about 6% narrower across,
     * makes it 1.71 there (plain photo), 1.92 at -0.10 and 2.05 at half depth.
     */
    private const val CONTOUR_HOLLOW_SIGMA_INNER: Float = 0.10f
    private const val CONTOUR_HOLLOW_SIGMA_INNER_MAX: Float = 0.16f
    private const val CONTOUR_HOLLOW_FOLD_GAP: Float = 0.04f
    private const val CONTOUR_HOLLOW_FOLD_SIGMAS: Float = 1.89f

    /** Across the band; 0.068 in round 3 (half depth 1.53 long/short on his near cheek). */
    private const val CONTOUR_HOLLOW_SIGMA_ACROSS: Float = 0.064f

    /** How round the corner is where the shade meets the edge's allowance, in EV. */
    private const val CONTOUR_SMOOTH_MIN_EV: Float = 0.03f

    /**
     * The smaller of [p] and [q] with the corner rounded over [CONTOUR_SMOOTH_MIN_EV]. Its slope is
     * a blend of theirs, so it never rises faster than the steeper of the two.
     */
    private fun smoothMin(p: Float, q: Float): Float {
        val dpq = p - q
        return 0.5f * (p + q - sqrt(dpq * dpq + CONTOUR_SMOOTH_MIN_EV * CONTOUR_SMOOTH_MIN_EV))
    }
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
