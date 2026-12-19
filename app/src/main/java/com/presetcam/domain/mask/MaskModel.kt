package com.presetcam.domain.mask

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * The masks engine for local edits, modelled on Lightroom's masking panel: a mask is a stack of
 * components (brush, linear gradient, radial gradient, colour range, luminance range, depth
 * range, or an AI segment such as Subject or Sky), each added to, subtracted from or intersected
 * with the ones above it. Everything is stored in the original photo's pixels, so one mask lands
 * in the same place on the preview, on a zoomed-in crop and on the full-size export.
 */

/** A point in the original photo's pixels. */
@Serializable
data class MaskPoint(val x: Float, val y: Float)

/**
 * One brush stroke.
 *
 * @property radius brush size in original photo pixels.
 * @property feather 0..1: the soft part of the brush as a fraction of its radius (Lightroom's
 *   Feather). 0 is a hard (but still anti-aliased) edge.
 * @property flow 0..1: how fast paint builds up while the stroke goes over the same spot.
 * @property density 0..1: the most this stroke can paint (or erase).
 * @property autoMask Lightroom's Auto Mask: paint only spreads over colours like the one under
 *   the brush centre, so the stroke stops at edges.
 */
@Serializable
data class MaskStroke(
    val points: List<MaskPoint>,
    val radius: Float,
    val feather: Float = DEFAULT_FEATHER,
    val flow: Float = 1f,
    val density: Float = 1f,
    val erase: Boolean = false,
    val autoMask: Boolean = false,
) {
    companion object {
        /** Same softness as the portrait brush (hard core of 45% of the radius). */
        const val DEFAULT_FEATHER: Float = 0.55f
    }
}

/** What kind of AI segment a [MaskShape.Segment] asks for. */
@Serializable
enum class SegmentKind(val label: String) {
    @SerialName("subject") SUBJECT("Subject"),
    @SerialName("background") BACKGROUND("Background"),
    @SerialName("sky") SKY("Sky"),
    @SerialName("people") PEOPLE("People"),
    @SerialName("hair") HAIR("Hair"),
    @SerialName("face_skin") FACE_SKIN("Face skin"),
    @SerialName("body_skin") BODY_SKIN("Body skin"),
    @SerialName("clothes") CLOTHES("Clothes"),
    @SerialName("accessories") ACCESSORIES("Accessories"),
    @SerialName("vegetation") VEGETATION("Vegetation"),
    @SerialName("water") WATER("Water"),
    @SerialName("mountains") MOUNTAINS("Mountains"),
    @SerialName("architecture") ARCHITECTURE("Architecture"),
    @SerialName("ground") GROUND("Ground"),
    @SerialName("object") OBJECT("Object"),
}

/** One component's geometry or selection rule. */
@Serializable
sealed interface MaskShape {
    /** Painted strokes, applied in order. */
    @Serializable
    @SerialName("brush")
    data class Brush(val strokes: List<MaskStroke>) : MaskShape

    /** Full effect at [start], none at [end], a smooth ramp between (Lightroom's three lines). */
    @Serializable
    @SerialName("linear")
    data class LinearGradient(val start: MaskPoint, val end: MaskPoint) : MaskShape

    /**
     * An ellipse centred on [center], radii in photo pixels, turned by [angleDegrees] clockwise.
     * Full effect inside, fading to none at the outline over the [feather] fraction (0..1) of the
     * radius. Use the component's invert for an outside (vignette-style) edit.
     */
    @Serializable
    @SerialName("radial")
    data class RadialGradient(
        val center: MaskPoint,
        val radiusX: Float,
        val radiusY: Float,
        val angleDegrees: Float = 0f,
        val feather: Float = 0.5f,
    ) : MaskShape

    /**
     * Colours close to any of the [samples] (up to [MAX_COLOUR_SAMPLES]). [refine] 0..100 is how
     * far from the samples the selection reaches (Lightroom's Refine; 50 is the default).
     */
    @Serializable
    @SerialName("colour_range")
    data class ColourRange(val samples: List<ColourSample>, val refine: Float = 50f) : MaskShape

    /**
     * Pixels whose perceptual lightness (OKLab L, 0 black .. 1 white) is between [low] and
     * [high], fading out over [lowFalloff] below and [highFalloff] above.
     */
    @Serializable
    @SerialName("luminance_range")
    data class LuminanceRange(
        val low: Float,
        val high: Float,
        val lowFalloff: Float = 0.1f,
        val highFalloff: Float = 0.1f,
    ) : MaskShape

    /**
     * Pixels whose closeness (0 farthest .. 1 nearest, from the depth map) is between [from] and
     * [to], fading out over [falloff] on both sides.
     */
    @Serializable
    @SerialName("depth_range")
    data class DepthRange(val from: Float, val to: Float, val falloff: Float = 0.1f) : MaskShape

    /** An AI selection; the editor provides the segment's refined probability map. */
    @Serializable
    @SerialName("segment")
    data class Segment(val kind: SegmentKind, val objectId: Int = 0) : MaskShape
}

/**
 * A colour the user picked for a colour range: where it was picked (for the on-screen marker)
 * and its OKLab value, stored so the mask can be drawn on any tile without the sample's pixels.
 */
@Serializable
data class ColourSample(val at: MaskPoint, val l: Float, val a: Float, val b: Float)

/** How a component joins the components above it. */
@Serializable
enum class MaskOp {
    @SerialName("add") ADD,
    @SerialName("subtract") SUBTRACT,
    @SerialName("intersect") INTERSECT,
}

/**
 * One layer of a mask. [amount] 0..1 scales its strength (like Lightroom's per-component
 * opacity); [invert] flips it before it is joined. The first component of a mask is always added,
 * whatever its [op], as in Lightroom.
 */
@Serializable
data class MaskComponent(
    val shape: MaskShape,
    val op: MaskOp = MaskOp.ADD,
    val invert: Boolean = false,
    val amount: Float = 1f,
)

/**
 * A complete mask. [feather] softens the finished mask by that many original photo pixels (a
 * Gaussian-like blur), [invert] flips it, [opacity] scales it.
 */
@Serializable
data class Mask(
    val components: List<MaskComponent>,
    val name: String = "",
    val feather: Float = 0f,
    val invert: Boolean = false,
    val opacity: Float = 1f,
) {
    /** The same mask with every value clamped to its documented range. */
    fun sanitized(): Mask = copy(
        components = components.map { it.sanitized() },
        feather = feather.coerceIn(0f, MAX_FEATHER_PX),
        opacity = opacity.coerceIn(0f, 1f),
    )

    fun plus(component: MaskComponent): Mask = copy(components = components + component)

    companion object {
        const val MAX_FEATHER_PX: Float = 2000f
    }
}

const val MAX_COLOUR_SAMPLES: Int = 5

internal fun MaskComponent.sanitized(): MaskComponent = copy(shape = shape.sanitized(), amount = amount.coerceIn(0f, 1f))

internal fun MaskShape.sanitized(): MaskShape = when (this) {
    is MaskShape.Brush -> MaskShape.Brush(strokes.map { s ->
        s.copy(
            radius = s.radius.coerceAtLeast(0f),
            feather = s.feather.coerceIn(0f, 1f),
            flow = s.flow.coerceIn(0f, 1f),
            density = s.density.coerceIn(0f, 1f),
        )
    })
    is MaskShape.LinearGradient -> this
    is MaskShape.RadialGradient -> copy(
        radiusX = radiusX.coerceAtLeast(0f),
        radiusY = radiusY.coerceAtLeast(0f),
        feather = feather.coerceIn(0f, 1f),
    )
    is MaskShape.ColourRange -> copy(samples = samples.take(MAX_COLOUR_SAMPLES), refine = refine.coerceIn(0f, 100f))
    is MaskShape.LuminanceRange -> {
        val lo = low.coerceIn(0f, 1f)
        val hi = high.coerceIn(0f, 1f)
        copy(low = minOf(lo, hi), high = maxOf(lo, hi), lowFalloff = lowFalloff.coerceIn(0f, 1f), highFalloff = highFalloff.coerceIn(0f, 1f))
    }
    is MaskShape.DepthRange -> {
        val a = from.coerceIn(0f, 1f)
        val b = to.coerceIn(0f, 1f)
        copy(from = minOf(a, b), to = maxOf(a, b), falloff = falloff.coerceIn(0f, 1f))
    }
    is MaskShape.Segment -> this
}
