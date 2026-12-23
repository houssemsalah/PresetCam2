package com.presetcam.domain.edit

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.BodyTuner
import com.presetcam.domain.retouch.FaceContours
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.domain.retouch.FaceReshaper
import com.presetcam.domain.retouch.FaceTone
import com.presetcam.domain.retouch.HairTools
import com.presetcam.domain.retouch.Makeup
import com.presetcam.domain.retouch.OneTapRetouch
import com.presetcam.domain.retouch.PortraitExtra
import com.presetcam.domain.retouch.Relight
import com.presetcam.domain.retouch.ProxyRender
import com.presetcam.domain.retouch.RetouchEngine
import com.presetcam.domain.retouch.RgbImage
import com.presetcam.domain.retouch.SkinHealer
import com.presetcam.domain.retouch.TeethTools
import kotlin.math.max
import kotlin.math.roundToInt

/** Runs one portrait or face-reshape tool, on a crop of the photo. */
object PortraitTools {
    /** What happened, for the editor's status line. */
    data class Result(val applied: Boolean, val note: String? = null)

    /**
     * Auto mode: the tool works on [face] through its own masks. [people] and [hair] are the
     * segmenter's person and hair coverage of the same crop, when the app has them: reshape
     * tools then lock everything outside the person, and Hair works on real hair only.
     */
    fun apply(image: RgbImage, face: FaceLandmarks, step: EditStep, people: Plane? = null, hair: Plane? = null, minFactor: Int = 1): Result {
        require(step.tool.kind == ToolKind.PORTRAIT || step.tool.kind == ToolKind.RESHAPE) { "${step.tool.label} is not a portrait tool" }
        val factor = workFactor(face, step, minFactor)
        if (factor > 1) {
            // Colour tools on a large face run on a reduced copy; their change is added back at full
            // size ([ProxyRender]), so the photo's own pores stay and memory stays small.
            val k = 1f / factor
            return ProxyRender.run(image, factor) { small ->
                applyAtSize(small, face.scaled(k), step, people?.let { Raster.downsample(it, factor) }, hair?.let { Raster.downsample(it, factor) })
            }
        }
        return applyAtSize(image, face, step, people, hair)
    }

    /**
     * The reduction a tool works at on [face]: above 1 only for colour tools on a face wider than
     * [ProxyRender.WORK_FACE_PX] (or when [minFactor] asks for it, after running out of memory).
     * Tools that move pixels (reshape, slimming) or work on single-pixel detail (teeth gaps) always
     * run at full size.
     */
    fun workFactor(face: FaceLandmarks, step: EditStep, minFactor: Int = 1): Int {
        val extra = PortraitExtra.of(step.tool.name)
        val colourOnly = if (extra != null) extra in COLOUR_EXTRAS else step.tool in COLOUR_TOOLS
        if (!colourOnly) return 1
        val faceWidth = face.contours?.takeIf { it.isComplete }?.faceWidth ?: face.bounds.width
        return ProxyRender.factorFor(faceWidth, minFactor)
    }

    private fun applyAtSize(image: RgbImage, face: FaceLandmarks, step: EditStep, people: Plane?, hair: Plane?): Result {
        val amount = step.amount
        if (amount == 0f) return Result(false, "Intensity is 0")
        PortraitExtra.of(step.tool.name)?.let { return applyExtra(image, face, it, amount, people, hair) }
        if (amount < 0f) return Result(false, "Intensity is 0")
        val contours = face.contours?.takeIf { it.isComplete }
        val faceWidth = contours?.faceWidth ?: face.bounds.width
        if (faceWidth < RetouchEngine.MIN_FACE_PX) return Result(false, "Face too small to edit")
        if (step.tool in OUTLINE_TOOLS && contours == null) return Result(false, "${step.tool.label} needs a clear view of the face")
        val skin by lazy { RetouchEngine.skinMask(image, face, contours, faceWidth) }
        when (step.tool) {
            EditTool.SKIN_SMOOTH -> RetouchEngine.smooth(image, skin, faceWidth, amount, texture = 1f - TEXTURE_DROP * amount)
            EditTool.BLEMISHES -> {
                val healed = SkinHealer.removeSpots(image, skin, faceWidth, amount)
                if (healed == 0) return Result(true, "No spots found on this face")
                clamp(image)
                return Result(true, spotNote(healed))
            }
            EditTool.SKIN_TONE -> RetouchEngine.evenTone(image, skin, faceWidth, amount)
            EditTool.REDNESS -> FaceTone.reduceRedness(image, skin, faceWidth, amount)
            EditTool.DARK_CIRCLES -> RetouchEngine.liftUnderEyes(image, skin, requireNotNull(contours), amount)
            EditTool.EYES -> RetouchEngine.brightenEyes(image, requireNotNull(contours), amount)
            EditTool.TEETH -> RetouchEngine.whitenTeeth(image, requireNotNull(contours), amount)
            EditTool.FACE_LIGHT -> FaceTone.faceLight(image, FaceTone.FaceRegion.of(image.width, image.height, face.bounds, contours), amount)
            EditTool.CONTOUR -> FaceTone.contour(image, requireNotNull(contours), amount)
            EditTool.EYE_SIZE -> RetouchEngine.reshape(image, requireNotNull(contours), slim = 0f, enlarge = amount)
            EditTool.SLIM -> FaceReshaper.slim(image, requireNotNull(contours), amount, people.fitting(image))
            else -> error("Not a portrait tool")
        }
        clamp(image)
        return Result(true)
    }

    /** The BeautyPlus-level tools; [amount] is -1..1 for the two-way ones, else 0..1. */
    fun applyExtra(image: RgbImage, face: FaceLandmarks, extra: PortraitExtra, amount: Float, people: Plane? = null, hair: Plane? = null): Result {
        if (amount == 0f || (amount < 0f && !extra.bipolar)) return Result(false, "Intensity is 0")
        val contours = face.contours?.takeIf { it.isComplete }
        val faceWidth = contours?.faceWidth ?: face.bounds.width
        if (faceWidth < RetouchEngine.MIN_FACE_PX) return Result(false, "Face too small to edit")
        if (extra.needsOutline && contours == null) return Result(false, "${extra.label} needs a clear view of the face")
        val person = people.fitting(image)
        val skin by lazy { RetouchEngine.skinMask(image, face, contours, faceWidth) }
        val c: FaceContours? = contours
        val result = when (extra) {
            PortraitExtra.RETOUCH -> {
                val plan = OneTapRetouch.analyse(image, c, skin, faceWidth)
                val ran = OneTapRetouch.apply(image, face, c, skin, faceWidth, plan, amount)
                Result(ran.isNotEmpty(), if (ran.isEmpty()) "This face needs no retouching" else null)
            }
            PortraitExtra.MAKEUP -> Result(Makeup.apply(image, requireNotNull(c), skin, amount))
            PortraitExtra.TEETH_FIX -> if (TeethTools.correct(image, requireNotNull(c), amount)) Result(true) else Result(false, "No teeth showing")
            PortraitExtra.HAIR -> if (HairTools.enhance(image, c, face.bounds, amount, hair.fitting(image))) Result(true) else Result(false, "No hair found around the face")
            PortraitExtra.FIRM -> moved(FaceReshaper.firm(image, requireNotNull(c), amount, skin, person))
            PortraitExtra.DOUBLE_CHIN -> moved(FaceReshaper.doubleChin(image, requireNotNull(c), amount, person))
            PortraitExtra.NOSE -> moved(FaceReshaper.nose(image, requireNotNull(c), amount))
            PortraitExtra.FACE_VOLUME -> moved(FaceReshaper.volume(image, requireNotNull(c), amount, person))
            PortraitExtra.HEAD_SIZE -> moved(FaceReshaper.headSize(image, requireNotNull(c), amount, person))
            PortraitExtra.BODY_SLIM -> Result(false, "Paint over the part to slim")
            PortraitExtra.TALLER -> Result(false, "Taller works on the whole photo")
            PortraitExtra.RELIGHT -> Result(Relight.apply(image, face, amount, person))
        }
        if (result.applied) clamp(image)
        return result
    }

    /** Longer legs on the whole photo: everything below [fromRow] stretches; returns the new, taller photo. */
    fun applyTaller(image: RgbImage, fromRow: Int, amount: Float): RgbImage = BodyTuner.taller(image, fromRow, amount)

    private fun moved(outcome: FaceReshaper.Outcome): Result = if (outcome.moved) Result(true) else Result(false, "Nothing to change on this face")

    private fun Plane?.fitting(image: RgbImage): Plane? = this?.takeIf { it.width == image.width && it.height == image.height }

    /**
     * Manual mode: the tool works only where [paint] is above 0. [scale] is the size of the
     * face the paint is on (or a guess from the brush), which sets how fine the tool works.
     * Skin tools also check that the painted pixels look like skin, so a brush that slips onto
     * hair, eyes or clothes changes them far less.
     */
    fun applyPainted(image: RgbImage, paint: Plane, step: EditStep, scale: Float, people: Plane? = null): Result {
        require(paint.width == image.width && paint.height == image.height) { "Paint and image sizes differ" }
        val amount = step.amount
        if (amount <= 0f) return Result(false, "Intensity is 0")
        if (paint.values.none { it > 0f }) return Result(false, "Paint over the area first")
        if (PortraitExtra.of(step.tool.name) == PortraitExtra.BODY_SLIM) {
            return if (BodyTuner.slimPainted(image, paint, amount, people.fitting(image))) Result(true).also { clamp(image) } else Result(false, "Paint over the part to slim")
        }
        require(step.tool.kind == ToolKind.PORTRAIT) { "${step.tool.label} has no painted mode here" }
        val faceWidth = scale.coerceAtLeast(RetouchEngine.MIN_FACE_PX.toFloat())
        val skinArea by lazy { skinGate(image, paint, faceWidth) }
        when (step.tool) {
            EditTool.SKIN_SMOOTH -> RetouchEngine.smooth(image, skinArea, faceWidth, amount, texture = 1f - TEXTURE_DROP * amount)
            EditTool.BLEMISHES -> {
                val healed = SkinHealer.healPainted(image, paint, skinPlane(image, faceWidth), faceWidth, amount)
                if (healed == 0) return Result(true, "No spot found where you painted")
                clamp(image)
                return Result(true, spotNote(healed))
            }
            EditTool.SKIN_TONE -> RetouchEngine.evenTone(image, skinArea, faceWidth, amount)
            EditTool.REDNESS -> FaceTone.reduceRedness(image, skinArea, faceWidth, amount)
            EditTool.DARK_CIRCLES -> FaceTone.liftArea(image, paint, faceWidth, amount)
            EditTool.TEETH -> RetouchEngine.whiten(image, paint, amount)
            EditTool.EYES -> RetouchEngine.clarify(image, paint, faceWidth * EYE_PER_FACE, amount)
            EditTool.FACE_LIGHT -> FaceTone.lightArea(image, paint, faceWidth, amount)
            else -> return Result(false, "${step.tool.label} has no Manual mode")
        }
        clamp(image)
        return Result(true)
    }

    /** Paint times a soft skin-colour check: full on skin, a third elsewhere. */
    private fun skinGate(image: RgbImage, paint: Plane, faceWidth: Float): Plane {
        val r = max(1, (faceWidth / 120f).roundToInt())
        val lr = Raster.boxBlur(image.r, r)
        val lg = Raster.boxBlur(image.g, r)
        val lb = Raster.boxBlur(image.b, r)
        return Plane(paint.width, paint.height, FloatArray(paint.size) { i ->
            val p = paint.values[i]
            if (p <= 0f) 0f else p * (OFF_SKIN + (1f - OFF_SKIN) * RetouchEngine.skinLikelihood(lr.values[i], lg.values[i], lb.values[i]))
        })
    }

    /** Skin-colour likelihood everywhere, for the healing brush's fill and donor choice. */
    private fun skinPlane(image: RgbImage, faceWidth: Float): Plane {
        val r = max(1, (faceWidth / 120f).roundToInt())
        val lr = Raster.boxBlur(image.r, r)
        val lg = Raster.boxBlur(image.g, r)
        val lb = Raster.boxBlur(image.b, r)
        return Plane(image.width, image.height, FloatArray(image.width * image.height) { i ->
            RetouchEngine.skinLikelihood(lr.values[i], lg.values[i], lb.values[i])
        })
    }

    private fun spotNote(healed: Int): String = if (healed == 1) "1 spot healed" else "$healed spots healed"

    private fun clamp(image: RgbImage) {
        image.channels.forEach { plane -> for (i in 0 until plane.size) plane.values[i] = plane.values[i].coerceIn(0f, 1f) }
    }

    private val OUTLINE_TOOLS = setOf(EditTool.DARK_CIRCLES, EditTool.EYES, EditTool.TEETH, EditTool.CONTOUR, EditTool.EYE_SIZE, EditTool.SLIM)

    /** Tools that only change colour and brightness, in bands wider than a few pixels: safe to run reduced. */
    private val COLOUR_TOOLS = setOf(
        EditTool.SKIN_SMOOTH, EditTool.BLEMISHES, EditTool.SKIN_TONE, EditTool.REDNESS, EditTool.DARK_CIRCLES,
        EditTool.EYES, EditTool.TEETH, EditTool.FACE_LIGHT, EditTool.CONTOUR,
    )
    private val COLOUR_EXTRAS = setOf(PortraitExtra.RETOUCH, PortraitExtra.MAKEUP, PortraitExtra.HAIR, PortraitExtra.RELIGHT)
    private const val OFF_SKIN = 0.3f
    private const val TEXTURE_DROP = 0.7f
    private const val EYE_PER_FACE = 0.22f
}
