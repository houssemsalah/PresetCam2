package com.presetcam.domain.edit

import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.domain.retouch.FaceTone
import com.presetcam.domain.retouch.RetouchEngine
import com.presetcam.domain.retouch.RgbImage

/** Runs one portrait tool on one face, on a crop of the photo that holds the face. */
object PortraitTools {
    /** What happened, for the editor's status line. */
    data class Result(val applied: Boolean, val note: String? = null)

    fun apply(image: RgbImage, face: FaceLandmarks, step: EditStep): Result {
        require(step.tool.needsFace) { "${step.tool.label} is not a portrait tool" }
        val amount = step.amount
        if (amount <= 0f) return Result(false, "Intensity is 0")
        val contours = face.contours?.takeIf { it.isComplete }
        val faceWidth = contours?.faceWidth ?: face.bounds.width
        if (faceWidth < RetouchEngine.MIN_FACE_PX) return Result(false, "Face too small to edit")
        val needsOutline = step.tool in OUTLINE_TOOLS
        if (needsOutline && contours == null) return Result(false, "${step.tool.label} needs a clear view of the face")
        val skin by lazy { RetouchEngine.skinMask(image, face, contours, faceWidth) }
        when (step.tool) {
            EditTool.SKIN_SMOOTH -> RetouchEngine.smooth(image, skin, faceWidth, amount, texture = 1f - 0.5f * amount)
            EditTool.BLEMISHES -> RetouchEngine.removeBlemishes(image, skin, faceWidth, amount)
            EditTool.REDNESS -> FaceTone.reduceRedness(image, skin, faceWidth, amount)
            EditTool.DARK_CIRCLES -> RetouchEngine.liftUnderEyes(image, skin, requireNotNull(contours), amount)
            EditTool.EYES -> RetouchEngine.brightenEyes(image, requireNotNull(contours), amount)
            EditTool.TEETH -> RetouchEngine.whitenTeeth(image, requireNotNull(contours), amount)
            EditTool.FACE_LIGHT -> FaceTone.faceLight(image, FaceTone.FaceRegion.of(image.width, image.height, face.bounds, contours), amount)
            EditTool.CONTOUR -> FaceTone.contour(image, requireNotNull(contours), amount)
            EditTool.AI_DENOISE, EditTool.AI_UPSCALE_2X -> error("Not a portrait tool")
        }
        image.channels.forEach { plane -> for (i in 0 until plane.size) plane.values[i] = plane.values[i].coerceIn(0f, 1f) }
        return Result(true)
    }

    private val OUTLINE_TOOLS = setOf(EditTool.DARK_CIRCLES, EditTool.EYES, EditTool.TEETH, EditTool.CONTOUR)
}
