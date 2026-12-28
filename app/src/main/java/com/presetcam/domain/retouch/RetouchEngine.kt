package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/** An RGB image (or a crop of one) as three planes of 0..1 values. */
class RgbImage(val r: Plane, val g: Plane, val b: Plane) {
    init {
        require(r.width == g.width && g.width == b.width && r.height == g.height && g.height == b.height) { "Channel sizes differ" }
    }

    val width: Int get() = r.width
    val height: Int get() = r.height
    val channels: List<Plane> get() = listOf(r, g, b)

    companion object {
        fun blank(width: Int, height: Int): RgbImage = RgbImage(Plane(width, height), Plane(width, height), Plane(width, height))
    }
}

/** What the retoucher did to one face, for the diagnostics log. */
data class RetouchResult(val applied: Boolean, val steps: List<String>, val reason: String? = null)

/**
 * Face retouching in the spirit of a portrait retoucher's workflow, done on the full-resolution
 * photo:
 * 1. A skin mask: the face outline minus eyes, brows and lips, gated by skin colour (so hair,
 *    glasses and background stay sharp) and feathered.
 * 2. Blemishes: small spots darker or redder than their surroundings are filled from their
 *    neighbourhood, keeping the fine texture on top.
 * 3. Smoothing by frequency separation: the low frequencies go through an edge-preserving
 *    guided filter, then the original pore-level texture is added back by the Texture amount, so
 *    skin never turns to plastic.
 * 4. Even tone, under-eye lift, eye clarity, teeth whitening, each in its own mask.
 * 5. Optional shape changes (slimmer face, larger eyes) with smooth local warps.
 *
 * Pure Kotlin on [RgbImage] crops, so every step is unit tested on the JVM.
 */
object RetouchEngine {
    /** Faces narrower than this (in pixels) are too small to retouch without visible artefacts. */
    const val MIN_FACE_PX: Float = 48f

    /**
     * Retouches the face [face] (in [image] coordinates) in place. With [shape] false the shape warps
     * (slimmer face, larger eyes) are left out, so a caller can run the colour tools on a reduced copy
     * ([ProxyRender]) and the warps at full resolution with [reshapeFace].
     */
    fun retouch(image: RgbImage, face: FaceLandmarks, settings: RetouchSettings, shape: Boolean = true): RetouchResult {
        val s = settings.normalized()
        if (s.isNoOp) return RetouchResult(applied = false, steps = emptyList(), reason = "Retouch is off")
        val contours = face.contours?.takeIf { it.isComplete }
        val faceWidth = contours?.faceWidth ?: face.bounds.width
        if (faceWidth < MIN_FACE_PX) {
            return RetouchResult(applied = false, steps = emptyList(), reason = "Face is ${faceWidth.roundToInt()} px wide, too small to retouch")
        }
        val steps = mutableListOf<String>()
        val skin = skinMask(image, face, contours, faceWidth)
        if (s.blemishes > 0) {
            removeBlemishes(image, skin, faceWidth, s.blemishes / MAXF)
            steps += "blemishes"
        }
        if (s.smoothing > 0) {
            smooth(image, skin, faceWidth, s.smoothing / MAXF, s.texture / MAXF)
            steps += "smoothing"
        }
        if (s.evenTone > 0) {
            evenTone(image, skin, faceWidth, s.evenTone / MAXF)
            // One-tap and camera retouch have no Redness control of their own, so Even tone also
            // takes the extra blood out of red patches here (the editor keeps them two tools).
            FaceTone.reduceRedness(image, skin, faceWidth, s.evenTone / MAXF)
            steps += "even tone"
        }
        if (contours != null) {
            if (s.underEye > 0) {
                liftUnderEyes(image, skin, contours, s.underEye / MAXF)
                steps += "under-eye"
            }
            if (s.eyes > 0) {
                brightenEyes(image, contours, s.eyes / MAXF)
                steps += "eyes"
            }
            if (s.teeth > 0) {
                whitenTeeth(image, contours, s.teeth / MAXF)
                steps += "teeth"
            }
            if (shape && reshapeFace(image, contours, s)) steps += "shape"
        } else if (s.underEye > 0 || s.eyes > 0 || s.teeth > 0 || s.slimFace > 0 || s.enlargeEyes > 0) {
            steps += "skin only (no face outline for this face)"
        }
        image.channels.forEach { plane -> for (i in 0 until plane.size) plane.values[i] = plane.values[i].coerceIn(0f, 1f) }
        return RetouchResult(applied = true, steps = steps)
    }

    /**
     * The shape warps of [settings] on the face with outline [contours]: slimming (under Background
     * Lock, so walls and door frames beside the jaw stay straight), then larger eyes. True when one ran.
     */
    fun reshapeFace(image: RgbImage, contours: FaceContours, settings: RetouchSettings): Boolean {
        val s = settings.normalized()
        if (s.slimFace <= 0 && s.enlargeEyes <= 0) return false
        if (s.slimFace > 0) FaceReshaper.slim(image, contours, s.slimFace / MAXF)
        if (s.enlargeEyes > 0) reshape(image, contours, 0f, s.enlargeEyes / MAXF)
        image.channels.forEach { plane -> for (i in 0 until plane.size) plane.values[i] = plane.values[i].coerceIn(0f, 1f) }
        return true
    }

    // --- Masks ------------------------------------------------------------------------------

    /** 0..1 likelihood that a colour is skin, for any complexion (BT.601 chroma). */
    fun skinLikelihood(r: Float, g: Float, b: Float): Float {
        val y = LUMA_R * r + LUMA_G * g + LUMA_B * b
        val cb = (b - y) * CB_SCALE
        val cr = (r - y) * CR_SCALE
        val inCr = Raster.smoothstep(-0.005f, 0.03f, cr) * (1f - Raster.smoothstep(0.19f, 0.26f, cr))
        val inCb = Raster.smoothstep(-0.25f, -0.17f, cb) * (1f - Raster.smoothstep(0.01f, 0.05f, cb))
        val inY = Raster.smoothstep(0.04f, 0.12f, y) * (1f - Raster.smoothstep(0.96f, 0.995f, y))
        return inCr * inCb * inY
    }

    /** Face outline minus eyes, brows and lips, times skin colour, feathered. */
    fun skinMask(image: RgbImage, face: FaceLandmarks, contours: FaceContours?, faceWidth: Float): Plane {
        val geometry = Plane(image.width, image.height)
        if (contours != null) {
            Raster.fillPolygon(geometry, contours.ovalPolygon(), 1f)
            listOf(
                FaceContours.scaled(contours.leftEyePolygon(), EYE_CUTOUT),
                FaceContours.scaled(contours.rightEyePolygon(), EYE_CUTOUT),
                FaceContours.scaled(contours.leftBrowPolygon(), BROW_CUTOUT),
                FaceContours.scaled(contours.rightBrowPolygon(), BROW_CUTOUT),
                FaceContours.scaled(contours.lipsPolygon(), LIP_CUTOUT),
            ).forEach { Raster.fillPolygon(geometry, it, 0f) }
        } else {
            val b = face.bounds
            Raster.fillPolygon(geometry, FaceContours.ellipse(b.center, b.width * 0.46f, b.height * 0.56f, 0f), 1f)
        }
        val soft = Raster.softBlur(geometry, max(1, (faceWidth * GEOMETRY_FEATHER).roundToInt()))
        val gateRadius = max(1, (faceWidth / 120f).roundToInt())
        val lr = Raster.boxBlur(image.r, gateRadius)
        val lg = Raster.boxBlur(image.g, gateRadius)
        val lb = Raster.boxBlur(image.b, gateRadius)
        val mask = Plane(image.width, image.height)
        for (i in 0 until mask.size) {
            val gm = soft.values[i]
            if (gm > 0f) mask.values[i] = gm * skinLikelihood(lr.values[i], lg.values[i], lb.values[i])
        }
        // Beard, stubble and hair have skin-like colour but are much darker than the face's own
        // skin and rough at pore scale; both cut them out so skin tools never smear into them.
        val luma = Plane(image.width, image.height, FloatArray(mask.size) { i -> LUMA_R * lr.values[i] + LUMA_G * lg.values[i] + LUMA_B * lb.values[i] })
        val skinLuma = medianWhere(luma, mask, 0.5f)
        if (skinLuma != null) {
            val roughR = max(1, (faceWidth / 150f).roundToInt())
            val y = Plane(image.width, image.height, FloatArray(mask.size) { i ->
                LUMA_R * image.r.values[i] + LUMA_G * image.g.values[i] + LUMA_B * image.b.values[i]
            })
            val mean = Raster.boxBlur(y, roughR)
            val meanSq = Raster.boxBlur(Plane(y.width, y.height, FloatArray(y.size) { y.values[it] * y.values[it] }), roughR)
            for (i in 0 until mask.size) {
                if (mask.values[i] <= 0f) continue
                val sd = sqrt(max(0f, meanSq.values[i] - mean.values[i] * mean.values[i]))
                val bright = Raster.smoothstep(skinLuma * HAIR_DARK_LOW, skinLuma * HAIR_DARK_HIGH, luma.values[i])
                val calm = 1f - Raster.smoothstep(HAIR_ROUGH_LOW, HAIR_ROUGH_HIGH, sd)
                mask.values[i] *= bright * calm
            }
        }
        return Raster.softBlur(mask, max(1, (faceWidth * FEATHER).roundToInt()))
    }

    /** Median of [plane] where [weights] is above [min], or null when there is no such pixel. */
    private fun medianWhere(plane: Plane, weights: Plane, min: Float): Float? {
        val step = max(1, plane.size / 200_000)
        val values = ArrayList<Float>()
        var i = 0
        while (i < plane.size) {
            if (weights.values[i] > min) values += plane.values[i]
            i += step
        }
        if (values.size < 32) return null
        values.sort()
        return values[values.size / 2]
    }

    // --- Skin -------------------------------------------------------------------------------

    /**
     * Heals acne and small spots with [SkinHealer]: each spot is found on its own (round, inside
     * skin, standing out from this face's own noise) and healed with surrounding light and nearby
     * pore texture, so the rest of the skin is not touched.
     */
    fun removeBlemishes(image: RgbImage, skin: Plane, faceWidth: Float, amount: Float): Int =
        SkinHealer.removeSpots(image, skin, faceWidth, amount)

    /**
     * The open planes of the face, where skin is evened at the scale of blotches: the cheeks, the
     * forehead and the chin, placed from the eyes and the mouth (from the face box when the outline
     * is unknown), feathered. Elsewhere (the nose, the folds beside it, the eye sockets, the jaw
     * line and the temples) the light and shade at that scale is the face's shape, which a
     * retoucher keeps, so only pores and fine texture are touched there.
     */
    fun openSkin(width: Int, height: Int, face: FaceLandmarks, contours: FaceContours?, faceWidth: Float): Plane {
        val plane = Plane(width, height)
        val axis: Pt
        val down: Pt
        val eyesMid: Pt
        val leftEye: Pt
        val rightEye: Pt
        val mouth: Pt
        if (contours != null) {
            axis = contours.axis
            leftEye = contours.leftEyeCenter
            rightEye = contours.rightEyeCenter
            eyesMid = (leftEye + rightEye) * 0.5f
            mouth = FaceContours.centroid(contours.mouthPolygon())
            var d = Pt(-axis.y, axis.x)
            val toMouth = mouth - eyesMid
            if (d.x * toMouth.x + d.y * toMouth.y < 0f) d = d * -1f
            down = d
        } else {
            val b = face.bounds
            axis = Pt(1f, 0f)
            down = Pt(0f, 1f)
            eyesMid = Pt(b.center.x, b.top + OPEN_BOX_EYES * b.height)
            leftEye = eyesMid - axis * (OPEN_BOX_EYE_GAP * b.width / 2f)
            rightEye = eyesMid + axis * (OPEN_BOX_EYE_GAP * b.width / 2f)
            mouth = eyesMid + down * (OPEN_BOX_MOUTH * b.height)
        }
        val gap = (rightEye - leftEye).length()
        val drop = (mouth - eyesMid).let { it.x * down.x + it.y * down.y }
        if (gap <= 0f || drop <= 0f) return plane
        val angle = atan2(axis.y, axis.x)
        for (eye in listOf(leftEye, rightEye)) {
            val out = (eye - eyesMid).let { it * (1f / max(1e-3f, it.length())) }
            val centre = eye + down * (OPEN_CHEEK_DROP * drop) + out * (OPEN_CHEEK_OUT * gap)
            Raster.fillPolygon(plane, FaceContours.ellipse(centre, OPEN_CHEEK_WIDE * gap, OPEN_CHEEK_TALL * drop, angle), 1f)
        }
        // The forehead starts just above the brows and runs up to the hairline (the skin mask stops
        // it there). Placed from eye-to-mouth distance alone it landed on the brows and the top of
        // the nose when the face is tilted up (a phone held low), and it covered only a thin band,
        // so forehead lines were barely softened (real selfie, Dec 28).
        val browLine = contours?.let { c -> (c.leftBrowBottom + c.rightBrowBottom).takeIf { it.isNotEmpty() } }
            ?.map { (it - eyesMid).let { d -> d.x * down.x + d.y * down.y } }?.average()?.toFloat()
            ?: (-OPEN_BROW_RISE * drop)
        val foreheadTall = OPEN_FOREHEAD_TALL * drop
        val forehead = eyesMid + down * (browLine - OPEN_FOREHEAD_GAP * drop - foreheadTall)
        Raster.fillPolygon(plane, FaceContours.ellipse(forehead, OPEN_FOREHEAD_WIDE * gap, foreheadTall, angle), 1f)
        Raster.fillPolygon(plane, FaceContours.ellipse(mouth + down * (OPEN_CHIN_DROP * drop), OPEN_CHIN_WIDE * gap, OPEN_CHIN_TALL * drop, angle), 1f)
        // Shape that must keep its light and shade: the nose (its ridge shine, its sides) and the
        // eyes with their lids and the under-eye (that one is Under-eye's).
        Raster.fillPolygon(plane, FaceContours.ellipse(eyesMid + down * (OPEN_NOSE_DROP * drop), OPEN_NOSE_WIDE * gap, OPEN_NOSE_TALL * drop, angle), 0f)
        for (eye in listOf(leftEye, rightEye)) {
            Raster.fillPolygon(plane, FaceContours.ellipse(eye + down * (OPEN_EYE_DROP * drop), OPEN_EYE_WIDE * gap, OPEN_EYE_TALL * drop, angle), 0f)
        }
        return Raster.softBlur(plane, max(1, (faceWidth * OPEN_FEATHER).roundToInt()))
    }

    /** Blur of [plane] that only averages where [weight] is high; elsewhere the plane is kept. */
    internal fun maskedBlur(plane: Plane, weight: Plane, radius: Int): Plane {
        val weighted = Plane(plane.width, plane.height, FloatArray(plane.size) { i -> plane.values[i] * weight.values[i] })
        val num = Raster.softBlur(weighted, radius)
        val den = Raster.softBlur(weight, radius)
        return Plane(plane.width, plane.height, FloatArray(plane.size) { i ->
            val d = den.values[i]
            if (d > 1e-3f) num.values[i] / d else plane.values[i]
        })
    }

    /**
     * Smooths skin the way a retoucher does with frequency separation: pores and the fine grain of
     * the skin stay (softened a little only when [texture] is low), and the blotchy middle band,
     * light and dark patches a few millimetres to a centimetre across, is evened out against the
     * typical skin around it. That evening happens on the open planes of the face ([open], from
     * [openSkin]; in painted mode the paint itself), so the nose, the folds and the jaw keep the
     * light and shade that give the face its shape.
     */
    fun smooth(image: RgbImage, skin: Plane, faceWidth: Float, amount: Float, texture: Float, reference: Plane = skin, open: Plane? = null) {
        if (amount <= 0f) return
        // Bands of brightness: pores (finer than poreR), the skin's fine grain (up to fineR), the
        // blotchy middle band and, coarser than baseR, the face's light. Higher settings widen
        // the middle band and soften pores by Texture, so 55 is a natural retouch and 100 a
        // clearly smoothed, still textured, beauty finish.
        val a = amount.coerceIn(0f, 1f)
        val ycc = Ycc.of(image)
        val poreR = max(1, (faceWidth * SMOOTH_PORE).roundToInt())
        val baseR = max(poreR + 2, (faceWidth * (SMOOTH_BASE + SMOOTH_BASE_GROW * a)).roundToInt())
        val noPores = Raster.softBlur(ycc.y, poreR)
        // Skin structure a little coarser than pores (fine lines, the grain of the skin) is what
        // tells real skin from an airbrushed one: it gets its own band and is only softened by
        // Texture, so even Glam keeps it, as a retoucher's frequency separation does.
        val fineR = min(baseR - 1, poreR * SMOOTH_FINE_STEP).coerceAtLeast(poreR + 1)
        val noFine = Raster.softBlur(ycc.y, fineR)
        // The middle band is measured in ln(brightness), so a patch is the same share lighter or
        // darker in shade and in light, against the typical skin within baseR: a robust average
        // in which the patch itself, a highlight or a shadow hardly votes, so a patch can't hide
        // in its own average and the base follows the face's slopes, not the patches on them.
        // It comes out linearly, so a patch on a highlight loses the same share as one on matte
        // skin. A plain blur as the base kept most of each patch (it averages the patch in); an
        // edge-aware (guided or bilateral) base keeps any patch on a slope, which on a lit face
        // is nearly everywhere.
        val lnFine = Plane(noFine.width, noFine.height, FloatArray(noFine.size) { ln(max(noFine.values[it], SMOOTH_FLOOR)) })
        // The skin's colour around each patch is taken from the same robust average (judged by
        // brightness alone), for the patches that are evened below.
        val typical = SkinPigment.typicalAround(listOf(lnFine, ycc.cb, ycc.cr), reference, baseR, judged = 1)
        val lnBase = typical[0]
        val chromaR = max(1, baseR / 2)
        val cbSoft = maskedBlur(ycc.cb, reference, chromaR)
        val crSoft = maskedBlur(ycc.cr, reference, chromaR)
        val evenOut = min(1f, SMOOTH_MID * a)
        // When the face is small in the frame, pores are finer than a pixel and the finest band
        // is sensor noise, so more of it goes; on a close portrait real pores stay.
        val poreScale = faceWidth * SMOOTH_PORE
        val soften = SMOOTH_PORE_SOFTEN + (1f - SMOOTH_PORE_SOFTEN) * 0.75f * (1f - Raster.smoothstep(1.5f, 4f, poreScale))
        val poreGain = 1f - soften * (1f - texture.coerceIn(0f, 1f))
        val fineGain = 1f - SMOOTH_FINE_SOFTEN * a * (1f - texture.coerceIn(0f, 1f))
        val colour = min(1f, SMOOTH_CHROMA * a)
        for (i in 0 until skin.size) {
            val m = skin.values[i]
            if (m <= 0f) continue
            val y = ycc.y.values[i]
            val pores = y - noPores.values[i]
            val fine = noPores.values[i] - noFine.values[i]
            val patch = lnFine.values[i] - lnBase.values[i]
            val even = m * (open?.values?.get(i) ?: 1f) * evenOut
            val gain = exp(-even * patch)
            ycc.y.values[i] = (y - m * ((1f - fineGain) * fine + (1f - poreGain) * pores)) * gain
            // A patch that is evened takes the colour of the skin around it too: a shine spot is
            // pale because of the light on it, so taking the light out and keeping its pale colour
            // would leave a grey spot; a dark patch's colour goes with its shade the same way.
            ycc.cb.values[i] += m * colour * (cbSoft.values[i] - ycc.cb.values[i])
            ycc.cr.values[i] += m * colour * (crSoft.values[i] - ycc.cr.values[i])
            val hue = m * min(1f, SMOOTH_PATCH_HUE * abs(1f - gain))
            ycc.cb.values[i] += hue * (typical[1].values[i] - ycc.cb.values[i])
            ycc.cr.values[i] += hue * (typical[2].values[i] - ycc.cr.values[i])
        }
        ycc.writeTo(image, skin)
    }

    /**
     * Evens out skin tone: the extra melanin in brown blotches (patches between spot size and a
     * twelfth of the face), measured against the skin around them ([SkinPigment]), is taken
     * out, which brings back both their colour and their brightness; other colour blotches move
     * toward the skin around them, while shadows and the face's shape, its broad zones and the
     * fine texture stay. 50 is a natural even complexion, 100 a clearly uniform one. In painted
     * mode [skin] is the painted skin and [reference] the skin around it.
     */
    fun evenTone(image: RgbImage, skin: Plane, faceWidth: Float, amount: Float, reference: Plane = skin) {
        if (amount <= 0f) return
        val a = amount.coerceIn(0f, 1f)
        val near = max(2, (faceWidth * EVEN_NEAR).roundToInt())
        val far = max(near + 1, (faceWidth * EVEN_FAR).roundToInt())
        // A brown blotch is skin with more melanin than the skin around it. Each pixel (softened
        // a little) is compared, in ln(RGB), with the typical skin within [EVEN_BLOTCH] of the
        // face: the blotch itself, highlights and shadows are weighted out of that baseline, so a
        // blotch can't hide in its own average. The melanin share of the difference (its colour
        // along melanin's, with light and shape, an equal shift of all channels, left out) is
        // taken out, which gives the blotch back both its colour and the light it absorbed. The
        // fix is linear in that share, so a blotch under shine or in shade loses the same part as
        // one on matte skin, and paler patches come back toward the skin around them the same
        // way; only a very large difference (a mole, a brow) is held back by [EVEN_LIMIT]. The
        // slider reaches the full fix at 50; above that the zones also even out (below).
        val around = max(near + 1, (faceWidth * EVEN_BLOTCH).roundToInt())
        val low = SkinPigment.LogRgb(image).channels.map { maskedBlur(it, reference, near) }
        val typical = SkinPigment.typicalAround(low, reference, around)
        val pull = min(1f, EVEN_PULL * a)
        val take = Plane(skin.width, skin.height)
        for (i in 0 until skin.size) {
            if (skin.values[i] <= 0f) continue
            val t = SkinPigment.colourShare(
                low[0].values[i] - typical[0].values[i],
                low[1].values[i] - typical[1].values[i],
                low[2].values[i] - typical[2].values[i],
                SkinPigment.MELANIN,
            )
            // Where a channel is clipped its real value is unknown (higher): putting melanin back
            // there lowers red that was never measured, and the shine on a nose turned
            // green-yellow (real selfie, Dec 28). A paler patch is left alone as it nears clipping;
            // a darker one, whose colour is measured, is still evened. The level is read from the
            // softened colour: read per pixel from the noisy photo, neighbours on the shine got
            // opposite fixes and it turned speckled and pitted (second review of 1.23.26, B2: the
            // fine detail on his nose's shine rose 2.14 to 2.54 levels; now 2.13).
            val peak = exp(max(low[0].values[i], max(low[1].values[i], low[2].values[i])))
            // A specular highlight is light off the surface, not missing pigment: putting melanin
            // back there dimmed the shine on his nose by 5 levels at its 99th percentile (S3a,
            // second review of 1.23.26). Shine is told from a paler patch by the part of the
            // difference that melanin doesn't explain: the equal shift left after taking out the
            // melanin share's own brightness. A paler patch has almost none of it however pale it
            // is; shine has a lot. (Reading total brightness held back a pale patch on a lit
            // cheekbone, supervisor on 943d7ec.) Held back from 1.07x of that light, fully at
            // 1.12x: on his photo the nose shine reads 1.10 to 1.18x, a pale patch at the fix's
            // limit on a broad 1.10x lit zone 1.06x. The shine's brightest core whitens toward the
            // light's colour, which points the same way as less melanin and leaves no light over;
            // the clip guard covers it, fading the fix from a softened top channel of 0.94.
            val equal = (low[0].values[i] + low[1].values[i] + low[2].values[i] - typical[0].values[i] - typical[1].values[i] - typical[2].values[i]) / 3f
            val light = exp(equal - t * MELANIN_MEAN)
            val held = if (t < 0f) max(Raster.smoothstep(EVEN_CLIP_FROM, 1f, peak), Raster.smoothstep(EVEN_SHINE_FROM, EVEN_SHINE_FULL, light)) else 0f
            take.values[i] = pull * softLimit(t, EVEN_LIMIT) * (1f - held)
        }
        SkinPigment.remove(image, skin, take, SkinPigment.MELANIN)
        val ycc = Ycc.of(image)
        val cbNear = maskedBlur(ycc.cb, reference, near)
        val crNear = maskedBlur(ycc.cr, reference, near)
        val cbFar = maskedBlur(ycc.cb, reference, far)
        val crFar = maskedBlur(ycc.cr, reference, far)
        val fine = EVEN_FINE * a
        // At higher settings the zones also move part way to the face's average colour, so a
        // redder nose or darker forehead joins the rest of the complexion.
        val unify = EVEN_UNIFY * a * a
        val meanCb = Raster.weightedMean(cbFar, reference, 0f)
        val meanCr = Raster.weightedMean(crFar, reference, 0f)
        for (i in 0 until skin.size) {
            val m = skin.values[i]
            if (m <= 0f) continue
            ycc.cb.values[i] -= m * (fine * (ycc.cb.values[i] - cbNear.values[i]) + unify * (cbFar.values[i] - meanCb))
            ycc.cr.values[i] -= m * (fine * (ycc.cr.values[i] - crNear.values[i]) + unify * (crFar.values[i] - meanCr))
        }
        ycc.writeTo(image, skin)
    }

    private fun softLimit(v: Float, limit: Float): Float = limit * tanh(v / limit)

    // --- Eyes and mouth ---------------------------------------------------------------------

    private class EyeFrame(val center: Pt, val width: Float, val down: Pt, val angle: Float)

    private fun eyeFrames(c: FaceContours): List<EyeFrame> {
        val axis = c.axis
        var down = Pt(-axis.y, axis.x)
        val mouth = FaceContours.centroid(c.mouthPolygon())
        val eyesMid = (c.leftEyeCenter + c.rightEyeCenter) * 0.5f
        val toMouth = mouth - eyesMid
        if (down.x * toMouth.x + down.y * toMouth.y < 0f) down = down * -1f
        val angle = atan2(axis.y, axis.x)
        return listOf(c.leftEye, c.rightEye).map { eye ->
            val proj = eye.map { it.x * axis.x + it.y * axis.y }
            EyeFrame(FaceContours.centroid(eye), (proj.max() - proj.min()).coerceAtLeast(1f), down, angle)
        }
    }

    /**
     * Lifts dark circles to the skin right around them and removes their colour cast. The hollow
     * under each eye is the area; a band of skin around it, without the eyes, is what it must
     * match, interpolated across the hollow so light falling across the face is kept
     * ([FaceTone.liftShadow]). A cheek patch for both eyes left one circle when that cheek was
     * in shade (R 1.23.26, self-test Under-eye case).
     */
    fun liftUnderEyes(image: RgbImage, skin: Plane, c: FaceContours, amount: Float) {
        if (amount <= 0f) return
        val frames = eyeFrames(c)
        val eyeWidth = frames.maxOf { it.width }
        val w = image.width
        val h = image.height
        val hollow = Plane(w, h)
        val around = Plane(w, h)
        val eyes = Plane(w, h)
        val eyesWide = Plane(w, h)
        frames.forEach { f ->
            // Deep circles reach about an eye width below the eye centre; the darkest crease sat
            // on the rim of the old hollow and was left as a dark line (R 1.23.16, his S25 frame).
            val centre = f.center + f.down * (0.62f * f.width)
            Raster.fillPolygon(hollow, FaceContours.ellipse(centre, 0.62f * f.width, 0.42f * f.width, f.angle), 1f)
            markBelowEye(around, f, centre)
        }
        Raster.fillPolygon(eyes, FaceContours.scaled(c.leftEyePolygon(), 1.15f), 1f)
        Raster.fillPolygon(eyes, FaceContours.scaled(c.rightEyePolygon(), 1.15f), 1f)
        Raster.fillPolygon(eyesWide, FaceContours.scaled(c.leftEyePolygon(), RING_EYE_GAP), 1f)
        Raster.fillPolygon(eyesWide, FaceContours.scaled(c.rightEyePolygon(), RING_EYE_GAP), 1f)
        val feather = max(1, (eyeWidth * 0.16f).roundToInt())
        val hollowSoft = Raster.softBlur(hollow, feather)
        val eyesSoft = Raster.softBlur(eyes, max(1, (eyeWidth * 0.05f).roundToInt()))
        val area = Plane(w, h, FloatArray(w * h) { i ->
            val m = hollowSoft.values[i]
            if (m <= 0f) 0f else m * min(1f, skin.values[i] * 2f) * (1f - eyesSoft.values[i])
        })
        // The skin around the hollow: outside its feathered edge, inside the outer band, off the eyes.
        val ring = Plane(w, h, FloatArray(w * h) { i ->
            if (around.values[i] <= 0f || eyesWide.values[i] > 0f) 0f
            else skin.values[i] * (1f - Raster.smoothstep(0.02f, 0.3f, hollowSoft.values[i]))
        })
        val strength = min(1f, amount * FaceTone.SHADOW_CURVE) * DARK_LIFT
        FaceTone.liftShadow(
            image, area, ring,
            detail = max(1, (eyeWidth * 0.12f).roundToInt()),
            reach = max(2, (eyeWidth * RING_REACH).roundToInt()),
            strength = strength,
            colour = strength * FaceTone.SHADOW_COLOUR,
        )
    }

    /**
     * The cheek skin an under-eye circle is matched to: a band [RING_WIDE] times as wide as the hollow and [RING_TALL] times as tall,
     * only below the lower lid (the lid corners and lashes beside the eye are not under-eye skin;
     * they read 30 to 40 levels darker on the sample and held the lift back).
     */
    private fun markBelowEye(out: Plane, f: EyeFrame, centre: Pt) {
        val rx = RING_WIDE * 0.62f * f.width
        val ry = RING_TALL * 0.42f * f.width
        val reach = max(rx, ry).toInt() + 1
        val across = Pt(-f.down.y, f.down.x)
        for (y in max(0, centre.y.toInt() - reach)..min(out.height - 1, centre.y.toInt() + reach)) {
            for (x in max(0, centre.x.toInt() - reach)..min(out.width - 1, centre.x.toInt() + reach)) {
                val dx = x - centre.x
                val dy = y - centre.y
                val u = (dx * across.x + dy * across.y) / rx
                val v = (dx * f.down.x + dy * f.down.y) / ry
                if (u * u + v * v > 1f) continue
                // Below the lower lid: further down than RING_BELOW_LID eye widths from the eye centre.
                val down = (x - f.center.x) * f.down.x + (y - f.center.y) * f.down.y
                if (down >= RING_BELOW_LID * f.width) out.values[y * out.width + x] = 1f
            }
        }
    }

    /**
     * Clearer eyes without the over-sharpened look: the eye opening only (lashes and lids stay
     * as they are), detail at iris scale rather than single pixels, and the whites cleaned of
     * redness and yellow instead of being pushed brighter.
     */
    fun brightenEyes(image: RgbImage, c: FaceContours, amount: Float) {
        val frames = eyeFrames(c)
        val eyeWidth = frames.maxOf { it.width }
        val mask = Plane(image.width, image.height)
        Raster.fillPolygon(mask, FaceContours.scaled(c.leftEyePolygon(), EYE_OPENING), 1f)
        Raster.fillPolygon(mask, FaceContours.scaled(c.rightEyePolygon(), EYE_OPENING), 1f)
        val feathered = Raster.softBlur(mask, max(1, (eyeWidth * 0.06f).roundToInt()))
        clarify(image, feathered, eyeWidth, amount)
    }

    /**
     * Eye clarity inside [feathered] (an eye mask or a painted area); [eyeWidth] sets the detail
     * scale. Luma only, so no colour fringes; the added detail is soft-limited so dark lashes
     * next to bright whites never get a halo; whites lose their cast and lift only a little.
     */
    fun clarify(image: RgbImage, feathered: Plane, eyeWidth: Float, amount: Float) {
        if (amount <= 0f) return
        val ycc = Ycc.of(image)
        val blurR = max(1, (eyeWidth / 16f).roundToInt())
        val yBlur = Raster.softBlur(ycc.y, blurR)
        // Band-pass: the detail is taken from a lightly smoothed copy, so iris fibres and the
        // lid line gain contrast while pixel noise and JPEG blocks do not (second review S9).
        val ySmooth = Raster.softBlur(ycc.y, max(1, (eyeWidth / EYE_NOISE_SCALE).roundToInt()))
        for (i in 0 until feathered.size) {
            val m = feathered.values[i] * amount
            if (m <= 0f) continue
            val y = ycc.y.values[i]
            val cb = ycc.cb.values[i]
            val cr = ycc.cr.values[i]
            val chroma = sqrt(cb * cb + cr * cr)
            val white = Raster.smoothstep(0.38f, 0.6f, yBlur.values[i]) * (1f - Raster.smoothstep(0.07f, 0.14f, chroma))
            val detail = ySmooth.values[i] - yBlur.values[i]
            // Darks take less added contrast, so lashes and pupils keep their depth instead of crushing.
            val limit = EYE_DETAIL_LIMIT * min(1f, (y + 0.02f) / 0.45f)
            val limited = limit * kotlin.math.tanh(detail / limit)
            // Whites take little added detail: next to a dark iris it would read as a glowing halo.
            var out = y + m * EYE_CLARITY * limited * (1f - EYE_WHITE_HOLD * white)
            // The iris lifts; the lids and the skin at the eye's edge (brighter than any iris) do not.
            out += m * EYE_LIFT * out * (1f - out) * (1f - white) * (1f - Raster.smoothstep(0.42f, 0.58f, yBlur.values[i]))
            out += m * WHITE_LIFT * (1f - out) * white
            ycc.y.values[i] = out
            ycc.cb.values[i] = cb * (1f - m * WHITE_CLEAN * white)
            ycc.cr.values[i] = cr * (1f - m * WHITE_CLEAN * white)
        }
        ycc.writeTo(image)
    }

    /** Whitens bright, low-saturation pixels inside the mouth (teeth), never lips or gums. */
    fun whitenTeeth(image: RgbImage, c: FaceContours, amount: Float) {
        val mouth = c.mouthPolygon()
        val mouthWidth = Box.around(mouth).width
        if (mouthWidth < 4f) return
        whiten(image, mouthOpening(image.width, image.height, mouth), amount)
    }

    /**
     * The mouth opening [mouth] (between the lips) as a soft mask a little wider than the outline,
     * so the teeth at its corners and edges are whole: full strength up to about the outline,
     * fading over a few percent of the mouth's width.
     */
    fun mouthOpening(width: Int, height: Int, mouth: List<Pt>): Plane {
        val mouthWidth = Box.around(mouth).width
        val opening = Plane(width, height)
        Raster.fillPolygon(opening, mouth, 1f)
        val soft = Raster.softBlur(opening, max(1, (mouthWidth * MOUTH_FEATHER).roundToInt()))
        for (i in 0 until soft.size) soft.values[i] = min(1f, 2f * soft.values[i])
        return soft
    }

    /**
     * Whitens teeth inside [mask] the way a retoucher's teeth brush does: colour out, a little
     * light in. Only fairly bright, not too colourful, not red pixels change, so lips, gums and
     * the tongue under a careless brush stay as they are.
     */
    fun whiten(image: RgbImage, mask: Plane, amount: Float) {
        if (amount <= 0f) return
        val a = amount.coerceIn(0f, 1f)
        // The share of the teeth's colour taken out grows to its most at about 60; yellow goes
        // further than red, so stained teeth turn a natural ivory, never grey, pink or blue.
        val drain = min(1f, TEETH_DRAIN * a)
        val ycc = Ycc.of(image)
        for (i in 0 until mask.size) {
            val area = mask.values[i]
            if (area <= 0f) continue
            val y = ycc.y.values[i]
            val cb = ycc.cb.values[i]
            val cr = ycc.cr.values[i]
            val m = area * toothGate(y, cb, cr)
            if (m <= 0f) continue
            ycc.y.values[i] = y + m * a * TEETH_LIFT * y * (1f - y)
            if (cb < 0f) ycc.cb.values[i] = cb * (1f - m * drain * TEETH_YELLOW)
            ycc.cr.values[i] = cr * (1f - m * drain * TEETH_RED)
        }
        ycc.writeTo(image, mask)
    }

    /**
     * How tooth-like a pixel is: fairly bright, not strongly coloured, and not red. Red is read
     * across the yellow direction (Cr leaning against Cb), because yellow stain adds some Cr too:
     * measured on the stained sample teeth, a plain Cr limit refused a quarter of them, while
     * across yellow the clean and the stained teeth read the same (0.035) and lips 0.076.
     */
    internal fun toothGate(y: Float, cb: Float, cr: Float): Float {
        val chroma = sqrt(cb * cb + cr * cr)
        val red = TEETH_RED_CR * cr + TEETH_RED_CB * cb
        return Raster.smoothstep(0.22f, 0.36f, y) * (1f - Raster.smoothstep(0.24f, 0.32f, chroma)) *
            (1f - Raster.smoothstep(TEETH_RED_FROM, TEETH_RED_TO, red))
    }

    // --- Shape ------------------------------------------------------------------------------

    /**
     * Local warps: the sides of the lower face move toward its centre line ([slim]) and the eyes
     * are magnified in place ([enlarge]). Inverse-mapped with bilinear sampling, faded out
     * toward the crop's border so the crop blends back seamlessly.
     */
    fun reshape(image: RgbImage, c: FaceContours, slim: Float, enlarge: Float) {
        val w = image.width
        val h = image.height
        val dx = FloatArray(w * h)
        val dy = FloatArray(w * h)
        var touched = false
        if (enlarge > 0f) {
            eyeFrames(c).forEach { f ->
                // An ellipse along the eye, so the brows above stay put; magnification fades to
                // nothing at its edge with zero slope, so no ring or bend shows around the eye.
                val rx = f.width * EYE_ZONE_WIDE
                val ry = f.width * EYE_ZONE_TALL
                val along = Pt(cos(f.angle), sin(f.angle))
                val a = enlarge * EYE_GROW
                forEachInCircle(w, h, f.center, rx) { x, y, i ->
                    val px = x - f.center.x
                    val py = y - f.center.y
                    val u = (px * along.x + py * along.y) / rx
                    val v = (-px * along.y + py * along.x) / ry
                    val d2 = u * u + v * v
                    if (d2 >= 1f) return@forEachInCircle
                    val fall = (1f - d2) * (1f - d2)
                    dx[i] -= px * a * fall
                    dy[i] -= py * a * fall
                }
            }
            touched = true
        }
        if (slim > 0f) {
            val axis = c.axis
            val faceWidth = c.faceWidth
            val eyesMid = (c.leftEyeCenter + c.rightEyeCenter) * 0.5f
            var down = Pt(-axis.y, axis.x)
            val mouth = FaceContours.centroid(c.mouthPolygon())
            if (down.x * (mouth.x - eyesMid.x) + down.y * (mouth.y - eyesMid.y) < 0f) down = down * -1f
            val jaw = c.oval.filter { p ->
                val rel = p - eyesMid
                val side = rel.x * axis.x + rel.y * axis.y
                val below = rel.x * down.x + rel.y * down.y
                below > 0.05f * faceWidth && abs(side) > 0.18f * faceWidth
            }
            val radius = SLIM_RADIUS * faceWidth
            val total = slim * SLIM_STRENGTH * faceWidth
            val spacing = max(1f, radius / 8f)
            val norm = radius / spacing * KERNEL_LINE_INTEGRAL
            var moved = false
            sides(jaw, eyesMid, axis).forEach { arc ->
                val path = resample(arc, spacing)
                if (path.size < 2) return@forEach
                path.forEachIndexed { k, p ->
                    val t = k / (path.size - 1f)
                    val taper = Raster.smoothstep(0f, 0.3f, t) * Raster.smoothstep(0f, 0.3f, 1f - t)
                    if (taper <= 0f) return@forEachIndexed
                    val rel = p - eyesMid
                    val side = rel.x * axis.x + rel.y * axis.y
                    val move = axis * ((if (side > 0f) -total else total) * taper / norm)
                    forEachInCircle(w, h, p, radius) { x, y, i ->
                        val qx = x - p.x
                        val qy = y - p.y
                        val u = 1f - (qx * qx + qy * qy) / (radius * radius)
                        val wgt = u * u * u
                        dx[i] -= wgt * move.x
                        dy[i] -= wgt * move.y
                    }
                    moved = true
                }
            }
            touched = touched || moved
        }
        if (!touched) return
        val margin = max(2f, 0.05f * min(w, h))
        val sources = image.channels.map { it.copy() }
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                if (dx[i] == 0f && dy[i] == 0f) continue
                val edge = min(min(x, w - 1 - x), min(y, h - 1 - y)).toFloat()
                val fade = Raster.smoothstep(0f, margin, edge)
                val sx = x + dx[i] * fade
                val sy = y + dy[i] * fade
                image.channels.forEachIndexed { ci, ch -> ch.values[i] = sources[ci].sample(sx, sy) }
            }
        }
    }

    /** The jaw points split into the two sides of the face, each in order along the outline. */
    private fun sides(jaw: List<Pt>, mid: Pt, axis: Pt): List<List<Pt>> {
        val left = mutableListOf<Pt>()
        val right = mutableListOf<Pt>()
        jaw.forEach { p ->
            val rel = p - mid
            if (rel.x * axis.x + rel.y * axis.y > 0f) right += p else left += p
        }
        return listOf(left, right).filter { it.size >= 2 }.map { arc -> orderAlong(arc) }
    }

    /** Orders points into a chain by nearest neighbour, starting from an end of the chain. */
    private fun orderAlong(points: List<Pt>): List<Pt> {
        val rest = points.toMutableList()
        val start = rest.maxBy { p -> rest.sumOf { ((it - p).length()).toDouble() } }
        val out = mutableListOf(start)
        rest.remove(start)
        while (rest.isNotEmpty()) {
            val last = out.last()
            val next = rest.minBy { (it - last).length() }
            out += next
            rest.remove(next)
        }
        return out
    }

    /** Points every [step] pixels along the polyline [path]. */
    private fun resample(path: List<Pt>, step: Float): List<Pt> {
        val out = mutableListOf(path.first())
        var carry = 0f
        for (k in 0 until path.size - 1) {
            val a = path[k]
            val b = path[k + 1]
            val len = (b - a).length()
            if (len <= 0f) continue
            var d = step - carry
            while (d <= len) {
                out += a + (b - a) * (d / len)
                d += step
            }
            carry = len - (d - step)
        }
        if ((out.last() - path.last()).length() > step * 0.25f) out += path.last()
        return out
    }

    private inline fun forEachInCircle(w: Int, h: Int, center: Pt, radius: Float, action: (x: Float, y: Float, index: Int) -> Unit) {
        val x0 = max(0, floor(center.x - radius).toInt())
        val x1 = min(w - 1, ceil(center.x + radius).toInt())
        val y0 = max(0, floor(center.y - radius).toInt())
        val y1 = min(h - 1, ceil(center.y + radius).toInt())
        val r2 = radius * radius
        for (y in y0..y1) {
            for (x in x0..x1) {
                val px = x - center.x
                val py = y - center.y
                if (px * px + py * py < r2) action(x.toFloat(), y.toFloat(), y * w + x)
            }
        }
    }

    // --- Colour space -----------------------------------------------------------------------

    /** BT.601 full-range Y'CbCr planes of an [RgbImage]. */
    class Ycc(val y: Plane, val cb: Plane, val cr: Plane) {
        fun writeTo(image: RgbImage) {
            for (i in 0 until y.size) write(image, i)
        }

        /** Writes back only where [mask] is above zero, so pixels outside it stay bit-exact. */
        fun writeTo(image: RgbImage, mask: Plane) {
            for (i in 0 until y.size) if (mask.values[i] > 0f) write(image, i)
        }

        private fun write(image: RgbImage, i: Int) {
            val yy = y.values[i]
            val cbv = cb.values[i]
            val crv = cr.values[i]
            image.r.values[i] = yy + 1.402f * crv
            image.g.values[i] = yy - 0.344136f * cbv - 0.714136f * crv
            image.b.values[i] = yy + 1.772f * cbv
        }

        companion object {
            fun of(image: RgbImage): Ycc {
                val n = image.width * image.height
                val y = FloatArray(n)
                val cb = FloatArray(n)
                val cr = FloatArray(n)
                for (i in 0 until n) {
                    val r = image.r.values[i]
                    val g = image.g.values[i]
                    val b = image.b.values[i]
                    val yy = LUMA_R * r + LUMA_G * g + LUMA_B * b
                    y[i] = yy
                    cb[i] = (b - yy) * CB_SCALE
                    cr[i] = (r - yy) * CR_SCALE
                }
                return Ycc(Plane(image.width, image.height, y), Plane(image.width, image.height, cb), Plane(image.width, image.height, cr))
            }
        }
    }

    private const val MAXF: Float = RetouchSettings.MAX.toFloat()
    private const val LUMA_R: Float = 0.299f
    private const val LUMA_G: Float = 0.587f
    private const val LUMA_B: Float = 0.114f
    private const val CB_SCALE: Float = 0.564f
    private const val CR_SCALE: Float = 0.713f
    private const val EYE_CUTOUT: Float = 1.45f
    private const val BROW_CUTOUT: Float = 1.25f
    private const val LIP_CUTOUT: Float = 1.12f
    private const val FEATHER: Float = 0.015f
    private const val HAIR_DARK_LOW: Float = 0.5f
    private const val HAIR_DARK_HIGH: Float = 0.7f
    private const val HAIR_ROUGH_LOW: Float = 0.07f
    private const val HAIR_ROUGH_HIGH: Float = 0.13f
    private const val GEOMETRY_FEATHER: Float = 0.025f
    private const val EYE_OPENING: Float = 0.92f
    private const val EYE_DETAIL_LIMIT: Float = 0.08f
    private const val EYE_CLARITY: Float = 1.3f

    /** Detail finer than the eye's width over this (pixel noise, JPEG blocks) is not sharpened. */
    private const val EYE_NOISE_SCALE: Float = 96f
    private const val EYE_WHITE_HOLD: Float = 0.9f
    private const val EYE_LIFT: Float = 0.25f
    private const val WHITE_LIFT: Float = 0.1f
    private const val WHITE_CLEAN: Float = 0.5f
    private const val SLIM_RADIUS: Float = 0.26f
    private const val SLIM_STRENGTH: Float = 0.055f
    private const val OPEN_CHEEK_DROP: Float = 0.45f
    private const val OPEN_CHEEK_OUT: Float = 0.15f
    private const val OPEN_CHEEK_WIDE: Float = 0.28f
    private const val OPEN_CHEEK_TALL: Float = 0.27f
    /** Where the brows sit above the eyes, as a share of eye-to-mouth, when there are no contours. */
    private const val OPEN_BROW_RISE: Float = 0.2f
    /** Clear skin left between the brows and the forehead area, so the brows keep their edge. */
    private const val OPEN_FOREHEAD_GAP: Float = 0.06f
    private const val OPEN_FOREHEAD_WIDE: Float = 0.7f
    private const val OPEN_FOREHEAD_TALL: Float = 0.32f
    private const val OPEN_CHIN_DROP: Float = 0.55f
    private const val OPEN_CHIN_WIDE: Float = 0.4f
    private const val OPEN_CHIN_TALL: Float = 0.22f
    private const val OPEN_FEATHER: Float = 0.04f
    /** A paler patch is no longer evened as its brightest channel nears clipping, from here (fully at 1). */
    private const val EVEN_CLIP_FROM: Float = 0.94f
    /** Melanin's own brightness per unit (mean of its ln RGB direction). */
    private val MELANIN_MEAN: Float = (SkinPigment.MELANIN[0] + SkinPigment.MELANIN[1] + SkinPigment.MELANIN[2]) / 3f
    /** A paler patch with this much more light than melanin explains is shine, not pigment: held back from here... */
    private const val EVEN_SHINE_FROM: Float = 1.07f
    /** ...and fully at this ratio of unexplained light. */
    private const val EVEN_SHINE_FULL: Float = 1.12f
    private const val OPEN_NOSE_DROP: Float = 0.4f
    private const val OPEN_NOSE_WIDE: Float = 0.15f
    private const val OPEN_NOSE_TALL: Float = 0.48f
    private const val OPEN_EYE_DROP: Float = 0.04f
    private const val OPEN_EYE_WIDE: Float = 0.3f
    private const val OPEN_EYE_TALL: Float = 0.17f
    private const val OPEN_BOX_EYES: Float = 0.42f
    private const val OPEN_BOX_EYE_GAP: Float = 0.42f
    private const val OPEN_BOX_MOUTH: Float = 0.32f
    private const val SMOOTH_PORE: Float = 1f / 220f
    /** The middle band reaches this share of the face at 0 (plus [SMOOTH_BASE_GROW] per unit). */
    private const val SMOOTH_BASE: Float = 0.027f
    /** Share of the middle band evened per unit of the slider: all of it from about 55. */
    private const val SMOOTH_MID: Float = 1.8f
    /** Darkest brightness the middle band is measured from (ln of 0 is undefined). */
    private const val SMOOTH_FLOOR: Float = 1f / 512f
    private const val SMOOTH_PORE_SOFTEN: Float = 0.6f
    private const val SMOOTH_CHROMA: Float = 0.9f
    /** How fast an evened patch takes the colour around it: fully once its light changes ~8%. */
    private const val SMOOTH_PATCH_HUE: Float = 12f
    /** The skin-structure band reaches this many pore radii. */
    private const val SMOOTH_FINE_STEP: Int = 2
    /** How much of the skin-structure band goes at full smoothing with Texture at 0. */
    private const val SMOOTH_FINE_SOFTEN: Float = 0.5f
    private const val EVEN_NEAR: Float = 1f / 180f
    private const val EVEN_FAR: Float = 1f / 9f
    /** Share of a blotch's melanin difference taken out per unit of the slider (all of it at 50). */
    private const val EVEN_PULL: Float = 2f
    /** Melanin difference (ln) past which the fix stops growing: a mole or a brow, not a blotch. */
    private const val EVEN_LIMIT: Float = 0.25f
    private const val EVEN_FINE: Float = 0.5f
    private const val EVEN_UNIFY: Float = 0.6f
    /** Blotches are judged against the typical skin within this share of the face (blotches up to about a twelfth). */
    private const val EVEN_BLOTCH: Float = 1f / 6f
    private const val SMOOTH_BASE_GROW: Float = 0.025f
    private const val DARK_LIFT: Float = 1.0f

    /** The band of skin an under-eye circle is matched to, as a multiple of the hollow, and its gap to the eye. */
    private const val RING_WIDE: Float = 1.5f
    private const val RING_TALL: Float = 1.9f
    private const val RING_EYE_GAP: Float = 1.6f
    private const val RING_REACH: Float = 0.45f
    private const val RING_BELOW_LID: Float = 0.3f
    private const val TEETH_LIFT: Float = 0.35f
    /** The mouth opening is widened by this share of the mouth's width. */
    private const val MOUTH_FEATHER: Float = 0.03f
    /** Most of the yellow a full whitening takes out (the rest keeps teeth ivory). */
    private const val TEETH_YELLOW: Float = 0.8f
    /** Most of the red tint it takes out. */
    private const val TEETH_RED: Float = 0.5f
    /** Slider-to-share: all the whitening a retoucher does by about 60. */
    private const val TEETH_DRAIN: Float = 1.6f
    /** "Red across yellow": Cr and Cb weights of the direction at right angles to yellow stain. */
    private const val TEETH_RED_CR: Float = 0.94f
    private const val TEETH_RED_CB: Float = 0.35f
    /** Teeth read about 0.035 on it, lips 0.065 and more. */
    private const val TEETH_RED_FROM: Float = 0.058f
    private const val TEETH_RED_TO: Float = 0.08f
    private const val EYE_ZONE_WIDE: Float = 1.0f
    private const val EYE_ZONE_TALL: Float = 0.45f
    private const val EYE_GROW: Float = 0.13f

    /** Sum of (1 - d²/r²)³ over points spaced 1 apart along a line through the pixel, in units of r: 32/35. */
    private const val KERNEL_LINE_INTEGRAL: Float = 32f / 35f
}
