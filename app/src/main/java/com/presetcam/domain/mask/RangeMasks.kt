package com.presetcam.domain.mask

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/** Colour, luminance and depth ranges: selections made from the photo's own pixels. */
object RangeMasks {
    /** Colour distance reached at Refine 0 and Refine 100 (OKLab units); geometric in between. */
    const val REFINE_MIN_DISTANCE: Float = 0.03f
    const val REFINE_MAX_DISTANCE: Float = 0.25f

    /** Below this chroma a sample counts as neutral, and lightness matters as much as colour. */
    private const val NEUTRAL_CHROMA = 0.08f

    /** Lightness weight for a fully coloured sample: a red shirt stays selected in its shadows. */
    private const val COLOURED_LIGHTNESS_WEIGHT = 0.25f

    /** Below this lightness a pixel's colour is mostly noise, so it isn't rescaled. */
    private const val MIN_SHADE_L = 0.05f

    /** The most a pixel's a, b are scaled to match a sample's lightness (about 6 stops). */
    private const val MAX_SHADE = 4f

    /** Where the soft edge of the selection starts, as a fraction of the reach. */
    private const val CORE = 0.4f

    /** Pixels of edge-aware clean-up after the colour test, so sensor noise doesn't speckle the mask. */
    private const val CLEANUP_RADIUS_PX = 2
    private const val CLEANUP_EPS = 1e-3f

    fun reach(refine: Float): Float {
        val t = (refine / 100f).coerceIn(0f, 1f)
        return REFINE_MIN_DISTANCE * (REFINE_MAX_DISTANCE / REFINE_MIN_DISTANCE).pow(t)
    }

    /**
     * Colour range: for each pixel, the distance to the nearest sample, with lightness weighted
     * down for coloured samples (so a colour keeps its selection from highlight to shadow) and
     * fully for neutral ones (so picking a grey wall doesn't select black and white too).
     */
    fun colour(shape: MaskShape.ColourRange, lab: LabImage): Plane {
        val out = Plane(lab.width, lab.height)
        if (shape.samples.isEmpty()) return out
        val reach = reach(shape.refine)
        val core = reach * CORE
        val weights = shape.samples.map { s ->
            val t = (MaskColour.chroma(s.a, s.b) / NEUTRAL_CHROMA).coerceIn(0f, 1f)
            1f + (COLOURED_LIGHTNESS_WEIGHT - 1f) * t
        }
        val lv = lab.l.values
        val av = lab.a.values
        val bv = lab.b.values
        val o = out.values
        for (i in o.indices) {
            var best = 0f
            for (k in shape.samples.indices) {
                val s = shape.samples[k]
                // OKLab is linear in the cube roots of LMS, so shading a surface scales L, a and b
                // together. Comparing the pixel's a, b brought to the sample's lightness keeps a
                // colour selected from highlight to shadow.
                val shade = if (lv[i] > MIN_SHADE_L) (s.l / lv[i]).coerceIn(1f / MAX_SHADE, MAX_SHADE) else 1f
                val dl = (lv[i] - s.l) * weights[k]
                val da = av[i] * shade - s.a
                val db = bv[i] * shade - s.b
                val d = sqrt(dl * dl + da * da + db * db)
                if (d >= reach) continue
                val v = 1f - Raster.smoothstep(core, reach, d)
                if (v > best) best = v
            }
            o[i] = best
        }
        return MaskRefine.guided(lab.l, out, CLEANUP_RADIUS_PX, CLEANUP_EPS, 1).clamped()
    }

    /** Luminance range on perceptual lightness (OKLab L). */
    fun luminance(shape: MaskShape.LuminanceRange, lab: LabImage): Plane {
        val out = Plane(lab.width, lab.height)
        val lv = lab.l.values
        val o = out.values
        for (i in o.indices) o[i] = band(lv[i], shape.low, shape.high, shape.lowFalloff, shape.highFalloff)
        return out
    }

    /** Depth range on a closeness map (0 farthest, 1 nearest) covering the whole photo. */
    fun depth(shape: MaskShape.DepthRange, depth: PhotoPlane, target: MaskTarget): Plane {
        val out = Plane(target.width, target.height)
        val o = out.values
        for (y in 0 until target.height) {
            val py = target.photoY(y)
            val row = y * target.width
            for (x in 0 until target.width) {
                val d = depth.sample(target.photoX(x), py)
                o[row + x] = band(d, shape.from, shape.to, shape.falloff, shape.falloff)
            }
        }
        return out
    }

    /** 1 between [low] and [high], smooth falloff outside over [fl] and [fh]; a hard step when a falloff is 0. */
    fun band(v: Float, low: Float, high: Float, fl: Float, fh: Float): Float {
        val below = if (fl <= 0f) (if (v >= low) 1f else 0f) else Raster.smoothstep(low - fl, low, v)
        val above = if (fh <= 0f) (if (v <= high) 1f else 0f) else 1f - Raster.smoothstep(high, high + fh, v)
        return max(0f, below * above)
    }
}

internal fun Plane.clamped(): Plane {
    for (i in values.indices) values[i] = values[i].coerceIn(0f, 1f)
    return this
}
