package com.presetcam.domain.edit

import com.presetcam.domain.mask.Mask
import com.presetcam.domain.mask.MaskComponent
import com.presetcam.domain.mask.MaskPoint
import com.presetcam.domain.mask.MaskOp
import com.presetcam.domain.mask.MaskShape
import com.presetcam.domain.mask.SegmentKind
import kotlinx.serialization.Serializable

/**
 * Where a Light, Colour or Detail tool works (spec B-49, first stage): the whole photo, or a
 * region drawn by the mask engine without any AI model: a gradient from the top (skies) or the
 * bottom (foregrounds), the centre or the edges (an oval), or a tonal range (shadows, midtones,
 * highlights). The AI regions ([kinds] not empty: subject, sky, people, skin…) come from the
 * on-device segmentation models, refined to the photo's edges, like Lightroom's Select Subject
 * and Select Sky. New entries go at the end of a group only; saved edits store the name.
 */
@Serializable
enum class EditArea(val label: String, val kinds: List<SegmentKind> = emptyList()) {
    WHOLE("Whole photo"),
    SUBJECT("Subject", listOf(SegmentKind.SUBJECT)),
    BACKGROUND("Background", listOf(SegmentKind.BACKGROUND)),
    SKY("Sky", listOf(SegmentKind.SKY)),
    PEOPLE("People", listOf(SegmentKind.PEOPLE)),
    SKIN("Skin", listOf(SegmentKind.FACE_SKIN, SegmentKind.BODY_SKIN)),
    HAIR("Hair", listOf(SegmentKind.HAIR)),
    CLOTHES("Clothes", listOf(SegmentKind.CLOTHES)),
    GREENERY("Trees & grass", listOf(SegmentKind.VEGETATION)),
    WATER("Water", listOf(SegmentKind.WATER)),
    BUILDINGS("Buildings", listOf(SegmentKind.ARCHITECTURE)),
    MOUNTAINS("Mountains", listOf(SegmentKind.MOUNTAINS)),
    GROUND("Ground", listOf(SegmentKind.GROUND)),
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

    /** True for the regions an on-device AI model finds. */
    val isAi: Boolean get() = kinds.isNotEmpty()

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
        if (area.isAi) {
            return Mask(area.kinds.map { MaskComponent(MaskShape.Segment(it), op = MaskOp.ADD) }, name = area.label)
        }
        return when (area) {
            EditArea.WHOLE -> null
            EditArea.TOP -> single(area, MaskShape.LinearGradient(MaskPoint(cx, photoHeight * TOP_FULL), MaskPoint(cx, photoHeight * TOP_NONE)), false)
            EditArea.BOTTOM -> single(area, MaskShape.LinearGradient(MaskPoint(cx, photoHeight * (1f - TOP_FULL)), MaskPoint(cx, photoHeight * (1f - TOP_NONE))), false)
            EditArea.CENTRE -> single(area, oval, false)
            EditArea.EDGES -> single(area, oval, true)
            EditArea.SHADOWS -> single(area, MaskShape.LuminanceRange(0f, SHADOW_TOP, lowFalloff = 0f, highFalloff = FALLOFF), false)
            EditArea.MIDTONES -> single(area, MaskShape.LuminanceRange(SHADOW_TOP, HIGHLIGHT_BOTTOM, lowFalloff = FALLOFF, highFalloff = FALLOFF), false)
            EditArea.HIGHLIGHTS -> single(area, MaskShape.LuminanceRange(HIGHLIGHT_BOTTOM, 1f, lowFalloff = FALLOFF, highFalloff = 0f), false)
            else -> null
        }
    }
}
