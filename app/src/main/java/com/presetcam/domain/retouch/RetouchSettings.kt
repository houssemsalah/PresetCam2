package com.presetcam.domain.retouch

import com.presetcam.domain.FaceTools
import kotlinx.serialization.Serializable

/** Starting points for the retouch controls. Choosing a style sets every slider; moving one makes it CUSTOM. */
@Serializable
enum class RetouchStyle(val label: String, val description: String) {
    NATURAL("Natural", "Evens skin and removes spots; pores and texture stay visible"),
    SOFT("Soft", "Smoother skin and brighter under-eyes, texture still kept"),
    GLAM("Glam", "Polished skin, brighter eyes and teeth"),
    CUSTOM("Custom", "Your own slider values"),
}

/**
 * PresetCam's own face retouch, applied to the full-resolution photo after capture. Every value
 * is 0..[MAX]; 0 leaves that part of the face untouched. Face shape changes ([slimFace],
 * [enlargeEyes]) are never part of a style: they only happen when the user moves those sliders.
 *
 * @property smoothing how much the skin's fine unevenness is flattened (edge-preserving).
 * @property texture how much of the original pore-level texture is put back on top of the smoothing.
 * @property blemishes removal of small dark or red spots.
 * @property evenTone pulls blotchy skin colour (redness, patches) toward the face's own average tone.
 * @property underEye lifts dark circles toward the brightness of the cheeks.
 * @property eyes sharpens and slightly brightens the eyes.
 * @property teeth whitens teeth (yellow removed, brightness lifted) inside the mouth only.
 */
@Serializable
data class RetouchSettings(
    val enabled: Boolean = false,
    val style: RetouchStyle = RetouchStyle.NATURAL,
    val smoothing: Int = 30,
    val texture: Int = 70,
    val blemishes: Int = 60,
    val evenTone: Int = 25,
    val underEye: Int = 30,
    val eyes: Int = 15,
    val teeth: Int = 15,
    val slimFace: Int = 0,
    val enlargeEyes: Int = 0,
) {
    /** True when retouching would not change any pixel. */
    val isNoOp: Boolean
        get() = !enabled || (smoothing == 0 && blemishes == 0 && evenTone == 0 && underEye == 0 && eyes == 0 &&
            teeth == 0 && slimFace == 0 && enlargeEyes == 0)

    /** Every slider set from [style]; the shape sliders keep their values (they are opt-in only). */
    fun withStyle(style: RetouchStyle): RetouchSettings = when (style) {
        RetouchStyle.CUSTOM -> copy(style = RetouchStyle.CUSTOM)
        else -> of(style).copy(enabled = enabled, slimFace = slimFace, enlargeEyes = enlargeEyes)
    }

    /** Values forced into 0..[MAX]. */
    fun normalized(): RetouchSettings = copy(
        smoothing = smoothing.coerceIn(0, MAX),
        texture = texture.coerceIn(0, MAX),
        blemishes = blemishes.coerceIn(0, MAX),
        evenTone = evenTone.coerceIn(0, MAX),
        underEye = underEye.coerceIn(0, MAX),
        eyes = eyes.coerceIn(0, MAX),
        teeth = teeth.coerceIn(0, MAX),
        slimFace = slimFace.coerceIn(0, MAX),
        enlargeEyes = enlargeEyes.coerceIn(0, MAX),
    )

    /** Strength of the viewfinder's GPU skin smoothing, 0..1, so the preview shows roughly what the photo gets. */
    val previewSmoothing: Float
        get() = if (isNoOp) 0f else (smoothing.coerceIn(0, MAX) / MAX.toFloat()) * PREVIEW_SCALE

    /** The face tools the viewfinder previews, 0..1 each; all off while retouching is off. */
    val previewFace: FaceTools
        get() = if (isNoOp) {
            FaceTools.OFF
        } else {
            FaceTools(
                underEye = underEye.coerceIn(0, MAX) / MAX.toFloat(),
                eyes = eyes.coerceIn(0, MAX) / MAX.toFloat(),
                teeth = teeth.coerceIn(0, MAX) / MAX.toFloat(),
                slim = slimFace.coerceIn(0, MAX) / MAX.toFloat(),
                bigEyes = enlargeEyes.coerceIn(0, MAX) / MAX.toFloat(),
                spots = blemishes.coerceIn(0, MAX) / MAX.toFloat(),
                tone = evenTone.coerceIn(0, MAX) / MAX.toFloat(),
                texture = texture.coerceIn(0, MAX) / MAX.toFloat(),
            )
        }

    companion object {
        const val MAX: Int = 100
        /** The preview runs the same strengths as the saved photo (it ran at 90%, R 1.23.16). */
        private const val PREVIEW_SCALE: Float = 1f

        /** Slider values of [style] with retouching enabled. CUSTOM returns the Natural values. */
        fun of(style: RetouchStyle): RetouchSettings = when (style) {
            RetouchStyle.NATURAL, RetouchStyle.CUSTOM -> RetouchSettings(enabled = true, style = style)
            RetouchStyle.SOFT -> RetouchSettings(
                enabled = true, style = style, smoothing = 55, texture = 50, blemishes = 70,
                evenTone = 40, underEye = 45, eyes = 20, teeth = 20,
            )
            RetouchStyle.GLAM -> RetouchSettings(
                enabled = true, style = style, smoothing = 70, texture = 40, blemishes = 80,
                evenTone = 50, underEye = 55, eyes = 40, teeth = 35,
            )
        }
    }
}
