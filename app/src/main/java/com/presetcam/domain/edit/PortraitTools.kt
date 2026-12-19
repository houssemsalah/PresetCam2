package com.presetcam.domain.edit

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.domain.retouch.FaceTone
import com.presetcam.domain.retouch.RetouchEngine
import com.presetcam.domain.retouch.RgbImage
import com.presetcam.domain.retouch.SkinHealer
import kotlin.math.max
import kotlin.math.roundToInt

/** Runs one portrait or face-reshape tool, on a crop of the photo. */
object PortraitTools {
    /** What happened, for the editor's status line. */
    data class Result(val applied: Boolean, val note: String? = null)

    /** Auto mode: the tool works on [face] through its own masks. */
    fun apply(image: RgbImage, face: FaceLandmarks, step: EditStep): Result {
        require(step.tool.kind == ToolKind.PORTRAIT || step.tool.kind == ToolKind.RESHAPE) { "${step.tool.label} is not a portrait tool" }
        val amount = step.amount
        if (amount <= 0f) return Result(false, "Intensity is 0")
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
            EditTool.SLIM -> RetouchEngine.reshape(image, requireNotNull(contours), slim = amount, enlarge = 0f)
            else -> error("Not a portrait tool")
        }
        clamp(image)
        return Result(true)
    }

    /**
     * Manual mode: the tool works only where [paint] is above 0. [scale] is the size of the
     * face the paint is on (or a guess from the brush), which sets how fine the tool works.
     * Skin tools also check that the painted pixels look like skin, so a brush that slips onto
     * hair, eyes or clothes changes them far less.
     */
    fun applyPainted(image: RgbImage, paint: Plane, step: EditStep, scale: Float): Result {
        require(step.tool.kind == ToolKind.PORTRAIT) { "${step.tool.label} has no painted mode here" }
        require(paint.width == image.width && paint.height == image.height) { "Paint and image sizes differ" }
        val amount = step.amount
        if (amount <= 0f) return Result(false, "Intensity is 0")
        if (paint.values.none { it > 0f }) return Result(false, "Paint over the area first")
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
    private const val OFF_SKIN = 0.3f
    private const val TEXTURE_DROP = 0.7f
    private const val EYE_PER_FACE = 0.22f
}
