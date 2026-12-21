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
    fun mask(photoWidth: Float, photoHeight: Float): Mask? = EditAreaMasks.of(this, photoWidth, photoHeight)
}

/** Builds the masks of [EditArea]; kept outside the enum. */
internal object EditAreaMasks {
    /** Top gradient: full effect down to 20 % of the height, none from 55 %. */
    private const val TOP_FULL: Float = 0.2f
    private const val TOP_NONE: Float = 0.55f
    private const val OVAL: Float = 0.42f
    private const val OVAL_FEATHER: Float = 0.6f
    private const val SHADOW_TOP: Float = 0.35f
    private const val HIGHLIGHT_BOTTOM: Float = 0.68f
    private const val FALLOFF: Float = 0.12f

    private fun single(area: EditArea, shape: MaskShape, invert: Boolean): Mask =
        Mask(listOf(MaskComponent(shape, invert = invert)), name = area.label)

    fun of(area: EditArea, photoWidth: Float, photoHeight: Float): Mask? {
        val cx = photoWidth / 2f
        val oval = MaskShape.RadialGradient(MaskPoint(cx, photoHeight / 2f), photoWidth * OVAL, photoHeight * OVAL, feather = OVAL_FEATHER)
        return when (area) {
            EditArea.WHOLE -> null
            EditArea.TOP -> single(area, MaskShape.LinearGradient(MaskPoint(cx, photoHeight * TOP_FULL), MaskPoint(cx, photoHeight * TOP_NONE)), false)
            EditArea.BOTTOM -> single(area, MaskShape.LinearGradient(MaskPoint(cx, photoHeight * (1f - TOP_FULL)), MaskPoint(cx, photoHeight * (1f - TOP_NONE))), false)
            EditArea.CENTRE -> single(area, oval, false)
            EditArea.EDGES -> single(area, oval, true)
            EditArea.SHADOWS -> single(area, MaskShape.LuminanceRange(0f, SHADOW_TOP, lowFalloff = 0f, highFalloff = FALLOFF), false)
            EditArea.MIDTONES -> single(area, MaskShape.LuminanceRange(SHADOW_TOP, HIGHLIGHT_BOTTOM, lowFalloff = FALLOFF, highFalloff = FALLOFF), false)
            EditArea.HIGHLIGHTS -> single(area, MaskShape.LuminanceRange(HIGHLIGHT_BOTTOM, 1f, lowFalloff = FALLOFF, highFalloff = 0f), false)
        }
    }
}
