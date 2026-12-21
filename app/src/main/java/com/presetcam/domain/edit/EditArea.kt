package com.presetcam.domain.edit

import com.presetcam.domain.mask.Mask
import com.presetcam.domain.mask.MaskComponent
import com.presetcam.domain.mask.MaskPoint
import com.presetcam.domain.mask.MaskShape
import kotlinx.serialization.Serializable

/**
 * Where a Light, Colour or Detail tool works (spec B-49, first stage): the whole photo, or a
 * region drawn by the mask engine without any AI model: a gradient from the top (skies) or the
 * bottom (foregrounds), the centre or the edges (an oval), or a tonal range (shadows, midtones,
 * highlights). AI regions (sky, people, skin…) follow once segmentation models run in the editor.
 */
@Serializable
enum class EditArea(val label: String) {
    WHOLE("Whole photo"),
    TOP("Top / sky"),
    BOTTOM("Bottom / ground"),
    CENTRE("Centre"),
    EDGES("Edges"),
    SHADOWS("Shadows"),
    MIDTONES("Midtones"),
    HIGHLIGHTS("Highlights"),
    ;

    /** True when the mask is drawn from the photo's own tones, so it needs the pixels. */
    val needsImage: Boolean get() = this == SHADOWS || this == MIDTONES || this == HIGHLIGHTS

    /** The mask for a photo of [photoWidth]×[photoHeight] original pixels; null for the whole photo. */
    fun mask(photoWidth: Float, photoHeight: Float): Mask? {
        val cx = photoWidth / 2f
        fun one(shape: MaskShape, invert: Boolean = false) = Mask(listOf(MaskComponent(shape, invert = invert)), name = label)
        val oval = MaskShape.RadialGradient(MaskPoint(cx, photoHeight / 2f), photoWidth * OVAL, photoHeight * OVAL, feather = OVAL_FEATHER)
        return when (this) {
            WHOLE -> null
            TOP -> one(MaskShape.LinearGradient(MaskPoint(cx, photoHeight * TOP_FULL), MaskPoint(cx, photoHeight * TOP_NONE)))
            BOTTOM -> one(MaskShape.LinearGradient(MaskPoint(cx, photoHeight * (1f - TOP_FULL)), MaskPoint(cx, photoHeight * (1f - TOP_NONE))))
            CENTRE -> one(oval)
            EDGES -> one(oval, invert = true)
            SHADOWS -> one(MaskShape.LuminanceRange(0f, SHADOW_TOP, lowFalloff = 0f, highFalloff = FALLOFF))
            MIDTONES -> one(MaskShape.LuminanceRange(SHADOW_TOP, HIGHLIGHT_BOTTOM, lowFalloff = FALLOFF, highFalloff = FALLOFF))
            HIGHLIGHTS -> one(MaskShape.LuminanceRange(HIGHLIGHT_BOTTOM, 1f, lowFalloff = FALLOFF, highFalloff = 0f))
        }
    }

    private companion object {
        /** Top gradient: full effect down to 20 % of the height, none from 55 %. */
        const val TOP_FULL = 0.2f
        const val TOP_NONE = 0.55f
        const val OVAL = 0.42f
        const val OVAL_FEATHER = 0.6f
        const val SHADOW_TOP = 0.35f
        const val HIGHLIGHT_BOTTOM = 0.68f
        const val FALLOFF = 0.12f
    }
}
