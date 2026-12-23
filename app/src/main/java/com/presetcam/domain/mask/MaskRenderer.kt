package com.presetcam.domain.mask

import com.presetcam.domain.edit.Frame
import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/**
 * Where a mask is drawn: an output of [width]×[height] placed on the photo by [frame] (see
 * [Frame]: the whole photo at preview size, a zoomed crop, or a full-size tile), on a photo of
 * [photoWidth]×[photoHeight] original pixels.
 */
data class MaskCanvas(
    val frame: Frame,
    val width: Int,
    val height: Int,
    val photoWidth: Float,
    val photoHeight: Float,
) {
    init {
        require(width > 0 && height > 0) { "Mask target must not be empty" }
        require(photoWidth > 0f && photoHeight > 0f) { "Photo size must be positive" }
    }

    /** Original photo x of output column [x]. Same convention as the portrait brush. */
    fun photoX(x: Int): Float = frame.left + x / frame.scale
    fun photoY(y: Int): Float = frame.top + y / frame.scale

    /** This target grown by [pad] output pixels on every side, for drawing a tile with context. */
    fun padded(pad: Int): MaskCanvas =
        if (pad <= 0) this else copy(frame = frame.shifted(-pad, -pad), width = width + 2 * pad, height = height + 2 * pad)

    companion object {
        /** The whole photo drawn at [width]×[height] (aspect kept by the caller). */
        fun wholePhoto(photoWidth: Int, photoHeight: Int, width: Int, height: Int): MaskCanvas =
            MaskCanvas(Frame(0f, 0f, width.toFloat() / photoWidth), width, height, photoWidth.toFloat(), photoHeight.toFloat())
    }
}

/**
 * A map that covers the whole photo at its own (usually low) resolution: a refined AI segment or
 * a depth map. Sampled bilinearly at any photo position, so one 1536 px map serves the preview,
 * a zoomed crop and every tile of a 200 MP export without being enlarged in memory.
 */
class PhotoPlane(
    val plane: Plane,
    val photoWidth: Float,
    val photoHeight: Float,
    /** Where the plane starts in the photo, for a map made from part of it. */
    val left: Float = 0f,
    val top: Float = 0f,
) {
    init {
        require(photoWidth > 0f && photoHeight > 0f) { "Photo size must be positive" }
    }

    private val sx = plane.width / photoWidth
    private val sy = plane.height / photoHeight

    fun sample(photoX: Float, photoY: Float): Float = plane.sample((photoX - left) * sx - 0.5f, (photoY - top) * sy - 0.5f)

    /** This map drawn on [target]. */
    fun render(target: MaskCanvas): Plane {
        val out = Plane(target.width, target.height)
        val o = out.values
        for (y in 0 until target.height) {
            val py = target.photoY(y)
            val row = y * target.width
            for (x in 0 until target.width) o[row + x] = sample(target.photoX(x), py)
        }
        return out
    }
}

/** Which AI segment a component wants. [objectId] tells objects from a tap-to-select model apart. */
data class SegmentRef(val kind: SegmentKind, val objectId: Int = 0)

/** Looks up the refined map for a segment, or null when it isn't ready (the component then selects nothing). */
fun interface SegmentLookup {
    fun find(ref: SegmentRef): PhotoPlane?

    companion object {
        val NONE: SegmentLookup = SegmentLookup { null }
    }
}

/**
 * What a render can read. [image] is the photo's pixels for exactly the target (same width and
 * height), needed by colour range, luminance range and auto-mask brush strokes.
 */
class MaskSources(
    val image: RgbImage? = null,
    val depth: PhotoPlane? = null,
    val segments: SegmentLookup = SegmentLookup.NONE,
) {
    /** OKLab of [image], computed on first use and shared by every component of the render. */
    val lab: LabImage? by lazy { image?.let { LabImage.of(it) } }
}

/** What a mask needs before it can be drawn, so the editor can load pixels or run models first. */
data class MaskNeeds(val image: Boolean, val depth: Boolean, val segments: Set<SegmentRef>) {
    val ready: Boolean get() = !image && !depth && segments.isEmpty()
}

/**
 * Draws a [Mask]. Components are drawn one by one and joined in order:
 * - add: union (the larger value), so overlapping soft edges don't double up;
 * - subtract: m·(1 − c);
 * - intersect: m·c.
 * Then the mask's own feather, invert and opacity are applied.
 */
object MaskRenderer {
    fun needs(mask: Mask): MaskNeeds {
        var image = false
        var depth = false
        val segments = mutableSetOf<SegmentRef>()
        mask.components.forEach { c ->
            when (val s = c.shape) {
                is MaskShape.Brush -> if (s.strokes.any { it.autoMask }) image = true
                is MaskShape.ColourRange, is MaskShape.LuminanceRange -> image = true
                is MaskShape.DepthRange -> depth = true
                is MaskShape.Segment -> segments += SegmentRef(s.kind, s.objectId)
                is MaskShape.LinearGradient, is MaskShape.RadialGradient -> Unit
            }
        }
        return MaskNeeds(image, depth, segments)
    }

    /** One component on its own, before it is inverted, scaled and joined. */
    fun component(shape: MaskShape, target: MaskCanvas, sources: MaskSources): Plane = when (shape) {
        is MaskShape.Brush -> BrushMasks.render(shape, target, sources.lab)
        is MaskShape.LinearGradient -> GradientMasks.linear(shape, target)
        is MaskShape.RadialGradient -> GradientMasks.radial(shape, target)
        is MaskShape.ColourRange -> sources.lab?.let { checkSize(it, target); RangeMasks.colour(shape, it) } ?: Plane(target.width, target.height)
        is MaskShape.LuminanceRange -> sources.lab?.let { checkSize(it, target); RangeMasks.luminance(shape, it) } ?: Plane(target.width, target.height)
        is MaskShape.DepthRange -> sources.depth?.let { RangeMasks.depth(shape, it, target) } ?: Plane(target.width, target.height)
        is MaskShape.Segment -> sources.segments.find(SegmentRef(shape.kind, shape.objectId))?.render(target) ?: Plane(target.width, target.height)
    }

    /** The finished mask on [target]. */
    fun render(mask: Mask, target: MaskCanvas, sources: MaskSources = MaskSources()): Plane {
        val clean = mask.sanitized()
        val m = Plane(target.width, target.height)
        val mv = m.values
        clean.components.forEachIndexed { index, c ->
            val cv = component(c.shape, target, sources).values
            val op = if (index == 0) MaskOp.ADD else c.op
            for (i in mv.indices) {
                var v = cv[i].coerceIn(0f, 1f)
                if (c.invert) v = 1f - v
                v *= c.amount
                mv[i] = when (op) {
                    MaskOp.ADD -> max(mv[i], v)
                    MaskOp.SUBTRACT -> mv[i] * (1f - v)
                    MaskOp.INTERSECT -> mv[i] * v
                }
            }
        }
        val feathered = feather(m, clean.feather * target.frame.scale)
        val fv = feathered.values
        for (i in fv.indices) {
            var v = fv[i].coerceIn(0f, 1f)
            if (clean.invert) v = 1f - v
            fv[i] = v * clean.opacity
        }
        return feathered
    }

    /**
     * Output pixels of context a tile needs on each side so that drawing it on its own gives the
     * same values as drawing the whole image: the feather's reach, the brush radius when auto
     * mask reads colours under the brush centre, and the colour range clean-up.
     */
    fun padding(mask: Mask, scale: Float): Int {
        val clean = mask.sanitized()
        var pad = ceil(clean.feather * scale * FEATHER_REACH).toInt() + if (clean.feather > 0f) 3 else 0
        clean.components.forEach { c ->
            val s = c.shape
            pad = max(pad, when (s) {
                is MaskShape.Brush -> if (s.strokes.any { it.autoMask }) ceil(BrushMasks.maxRadiusPx(s, scale)).toInt() + 2 else 0
                is MaskShape.ColourRange -> COLOUR_CLEANUP_PAD
                else -> 0
            })
        }
        return pad
    }

    /**
     * Draws one tile of a large export. [paddedSources] must hold the pixels of
     * `target.padded(pad)` where pad is [padding]; the result is cropped back to [target].
     */
    fun renderTile(mask: Mask, target: MaskCanvas, paddedSources: MaskSources, pad: Int = padding(mask, target.frame.scale)): Plane {
        if (pad <= 0) return render(mask, target, paddedSources)
        val full = render(mask, target.padded(pad), paddedSources)
        val out = Plane(target.width, target.height)
        for (y in 0 until target.height) {
            System.arraycopy(full.values, (y + pad) * full.width + pad, out.values, y * target.width, target.width)
        }
        return out
    }

    /** Fraction of the target the mask covers (0..1), for "this mask selects nothing" hints. */
    fun coverage(mask: Plane): Float {
        var s = 0.0
        for (v in mask.values) s += v
        return (s / mask.size).toFloat()
    }

    /**
     * Gaussian-like feather of [radiusPx] output pixels: three box passes of a third of the
     * radius each (close to a Gaussian with sigma ≈ radius / 2.5), so no square or ringing edges.
     * Each pass blends the two nearest whole box sizes, so the feather changes smoothly as the
     * slider moves and a small preview matches the full-size export.
     */
    fun feather(plane: Plane, radiusPx: Float): Plane {
        // A box of radius r is 2r + 1 pixels wide; size each pass by its width so the feather
        // scales exactly with the output (half the pixels, half the width).
        val width = 2f * radiusPx / 3f
        val r = (width - 1f) / 2f
        if (r < MIN_FEATHER_PASS) return plane
        return softBox(softBox(softBox(plane, r), r), r)
    }

    private fun softBox(plane: Plane, radius: Float): Plane {
        val lo = floor(radius).toInt()
        val t = radius - lo
        val a = if (lo > 0) Raster.boxBlur(plane, lo) else plane
        if (t < 1e-3f) return a
        val b = Raster.boxBlur(plane, lo + 1)
        val av = a.values
        val bv = b.values
        return Plane(plane.width, plane.height, FloatArray(av.size) { av[it] + (bv[it] - av[it]) * t })
    }

    private fun checkSize(lab: LabImage, target: MaskCanvas) {
        require(lab.width == target.width && lab.height == target.height) {
            "Mask image is ${lab.width}x${lab.height}, target is ${target.width}x${target.height}"
        }
    }

    /** Three box passes of radius/3 reach the full radius. */
    private const val FEATHER_REACH = 1.05f
    private const val COLOUR_CLEANUP_PAD = 4
    private const val MIN_FEATHER_PASS = 0.25f
}
