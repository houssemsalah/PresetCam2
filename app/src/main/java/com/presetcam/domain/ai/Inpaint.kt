package com.presetcam.domain.ai

import com.presetcam.domain.image.Plane
import com.presetcam.domain.inpaint.HoleMask
import com.presetcam.domain.inpaint.InpaintImage
import com.presetcam.domain.inpaint.PatchMatchInpainter
import com.presetcam.domain.retouch.Box
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** A rectangle of an image in whole pixels. */
data class PixelRect(val left: Int, val top: Int, val width: Int, val height: Int) {
    val right: Int get() = left + width
    val bottom: Int get() = top + height
}

/**
 * The object eraser's maths, kept free of Android so every step is tested on the JVM.
 *
 * The model (MI-GAN, 512 px) sees a square crop around what the user painted, with enough of
 * the surroundings to know what belongs there. Only the painted area, grown a little to catch
 * the object's edge and soft shadow, is replaced; everything else in the photo stays bit for bit
 * as it was. Because the model works at 512 px, a crop larger than that comes back softer than
 * the photo. So for a large crop the model only decides what goes in the hole, and content-aware
 * fill then rebuilds that layout from the photo's own pixels at up to [REFINE_MAX_SIDE], the way
 * pro tools pair a generative model with patch synthesis. Any detail still missing is measured
 * around the hole and added back as the photo's own grain.
 */
object Inpaint {
    /** The model's fixed input size. */
    const val SIZE: Int = 512

    /** A painted mask above this counts as "erase". */
    const val PAINT_THRESHOLD: Float = 0.25f

    /** How much bigger than the painted area the crop is, so the model sees the surroundings. */
    const val CONTEXT: Float = 2.2f

    /** Smallest crop side in photo pixels: tiny spots still get some surroundings. */
    const val MIN_CROP: Int = 192

    /** Hole growth at model scale, in pixels: covers anti-aliased edges and contact shadows. */
    const val GROW_PX: Int = 4

    /** Width of the soft blend at model scale, in pixels. */
    const val FEATHER_PX: Int = 3

    /** A crop this many times the model's side or more gets the full-resolution rebuild. */
    const val REFINE_FROM: Float = 1.4f

    /** Longest side of the full-resolution rebuild: past it the rebuilt fill is enlarged the rest of the way. */
    const val REFINE_MAX_SIDE: Int = 1536

    /** Mean patch error (per channel, 0..1 squared) above which the photo held nothing that fits: keep the AI fill. */
    const val REFINE_MAX_ERROR: Float = 0.01f

    /** A painted area larger than this share of the crop is beyond what the model fills well. */
    const val MAX_HOLE_SHARE: Float = 0.6f

    /**
     * The crop to give the model for a painted area [painted] (image pixels) in an image of
     * [width]×[height]. Square and centred on the paint where the image allows, never outside
     * the image.
     */
    fun cropFor(painted: Box, width: Int, height: Int): PixelRect {
        val side = max(painted.width, painted.height) * CONTEXT
        val wanted = max(side, MIN_CROP.toFloat())
        val w = min(width.toFloat(), max(wanted, painted.width + 2f * GROW_PX)).let { ceil(it).toInt() }.coerceIn(1, width)
        val h = min(height.toFloat(), max(wanted, painted.height + 2f * GROW_PX)).let { ceil(it).toInt() }.coerceIn(1, height)
        val cx = (painted.left + painted.right) / 2f
        val cy = (painted.top + painted.bottom) / 2f
        val left = (cx - w / 2f).roundToInt().coerceIn(0, width - w)
        val top = (cy - h / 2f).roundToInt().coerceIn(0, height - h)
        return PixelRect(left, top, w, h)
    }

    /** What the model gets, plus what [merge] needs afterwards. */
    class Prepared(
        /** NCHW [1, 4, 512, 512]: mask − 0.5, then RGB·mask in −1..1 (mask 1 keeps, 0 erases). */
        val input: FloatArray,
        /** The grown hole at model scale, 1 = generated. */
        val hole: Plane,
        /** Share of the crop being erased, 0..1. */
        val holeShare: Float,
    )

    /**
     * Builds the model input from the [crop] and the painted [mask] (same size as the crop, 0..1).
     * Returns null when nothing is painted.
     */
    fun prepare(crop: RgbImage, mask: Plane): Prepared? {
        require(mask.width == crop.width && mask.height == crop.height) { "Mask does not match the crop" }
        val small = resize(mask, SIZE, SIZE)
        val binary = Plane(SIZE, SIZE, FloatArray(SIZE * SIZE) { if (small.values[it] > PAINT_THRESHOLD) 1f else 0f })
        if (binary.values.none { it > 0f }) return null
        val hole = dilate(binary, GROW_PX)
        val n = SIZE * SIZE
        val input = FloatArray(4 * n)
        val channels = crop.channels.map { resize(it, SIZE, SIZE) }
        var holes = 0
        for (i in 0 until n) {
            val keep = 1f - hole.values[i]
            if (keep < 0.5f) holes++
            input[i] = keep - 0.5f
            for (c in 0 until 3) input[(c + 1) * n + i] = (channels[c].values[i] * 2f - 1f) * keep
        }
        return Prepared(input, hole, holes / n.toFloat())
    }

    /**
     * Puts the model's [output] (NCHW [1, 3, 512, 512] in −1..1) back into [crop], in place, only
     * inside the grown hole with a soft edge, at [amount] (0..1). Adds the photo's own grain where
     * the enlarged fill is smoother than its surroundings. [seed] makes the grain repeatable, so the
     * preview and the saved photo match.
     *
     * @return the blend weight used at each crop pixel, so the caller writes back only what changed.
     */
    fun merge(crop: RgbImage, prepared: Prepared, output: FloatArray, amount: Float, seed: Int, refine: Boolean = true): Plane {
        val n = SIZE * SIZE
        require(output.size == 3 * n) { "Model output must be 3 × $SIZE × $SIZE" }
        val w = crop.width
        val h = crop.height
        val fill = Array(3) { c -> Plane(SIZE, SIZE, FloatArray(n) { i -> ((output[c * n + i] + 1f) * 0.5f).coerceIn(0f, 1f) }) }
        val soft = blur(prepared.hole, FEATHER_PX)
        // The blend never reaches outside the grown hole's feather, and is full inside the hole.
        val reach = dilate(prepared.hole, FEATHER_PX)
        for (i in 0 until n) soft.values[i] = if (reach.values[i] > 0f) max(soft.values[i], prepared.hole.values[i]) else 0f
        val alpha = resize(soft, w, h)
        val enlarged = fill.map { resize(it, w, h) }
        val big = if (refine && max(w, h) >= SIZE * REFINE_FROM) rebuild(crop, enlarged, alpha) ?: enlarged else enlarged
        val strength = amount.coerceIn(0f, 1f)
        for (i in 0 until w * h) alpha.values[i] = (alpha.values[i] * strength).coerceIn(0f, 1f)
        val grain = grainToAdd(crop, big, alpha)
        val rng = Lcg(seed)
        for (i in 0 until w * h) {
            val a = alpha.values[i]
            if (a <= 0f) continue
            val noise = if (grain > 0f) rng.gaussian() * grain else 0f
            for (c in 0 until 3) {
                val p = crop.channels[c].values
                val generated = big[c].values[i] + noise
                p[i] = (p[i] + a * (generated - p[i])).coerceIn(0f, 1f)
            }
        }
        return alpha
    }

    /**
     * Rebuilds the enlarged AI [fill] from the photo's own pixels with content-aware fill, at the
     * crop's size or [REFINE_MAX_SIDE], whichever is smaller. The AI fill is the starting layout, so
     * what goes in the hole stays the model's choice; only the texture becomes real. Returns null
     * when the photo holds nothing that fits, so the AI fill is kept.
     */
    internal fun rebuild(crop: RgbImage, fill: List<Plane>, alpha: Plane): List<Plane>? {
        val w = crop.width
        val h = crop.height
        val k = min(1f, REFINE_MAX_SIDE / max(w, h).toFloat())
        val ww = max(1, (w * k).roundToInt())
        val wh = max(1, (h * k).roundToInt())
        val photo = interleave(crop.channels.map { resize(it, ww, wh) })
        val guide = interleave(fill.map { resize(it, ww, wh) })
        val soft = resize(alpha, ww, wh)
        // Everything the blend touches is rebuilt, so no half-real, half-AI ring is left at the edge.
        val mask = HoleMask(ww, wh, BooleanArray(ww * wh) { soft.values[it] > 0.02f })
        if (mask.bounds() == null) return null
        val result = PatchMatchInpainter().fill(photo, mask, guide = guide)
        if (result.meanPatchDistance > REFINE_MAX_ERROR) return null
        return List(3) { c -> resize(Plane(ww, wh, FloatArray(ww * wh) { i -> result.image.data[i * 3 + c] }), w, h) }
    }

    private fun interleave(channels: List<Plane>): InpaintImage {
        val p = channels[0]
        val out = InpaintImage(p.width, p.height)
        for (i in 0 until p.width * p.height) for (c in 0 until 3) out.data[i * 3 + c] = channels[c].values[i]
        return out
    }

    /**
     * Standard deviation of grain to add inside the fill: the photo's fine-detail level in a ring
     * just outside the hole, minus what the fill already has. Zero when the fill is as detailed.
     */
    internal fun grainToAdd(crop: RgbImage, fill: List<Plane>, alpha: Plane): Float {
        val luma = luma(crop)
        val fillLuma = Plane(crop.width, crop.height, FloatArray(crop.width * crop.height) { i ->
            0.299f * fill[0].values[i] + 0.587f * fill[1].values[i] + 0.114f * fill[2].values[i]
        })
        val near = dilate(Plane(alpha.width, alpha.height, FloatArray(alpha.size) { if (alpha.values[it] > 0.01f) 1f else 0f }), RING_PX)
        val ring = FloatArray(alpha.size) { if (near.values[it] > 0f && alpha.values[it] <= 0.01f) 1f else 0f }
        val inside = FloatArray(alpha.size) { if (alpha.values[it] >= 0.99f) 1f else 0f }
        val photo = detailStd(luma, ring) ?: return 0f
        val filled = detailStd(fillLuma, inside) ?: return 0f
        val missing = photo * photo - filled * filled
        return if (missing <= 0f) 0f else min(sqrt(missing), MAX_GRAIN)
    }

    /** Standard deviation of (pixel − 3×3 mean) over the pixels where [where] is 1, or null. */
    internal fun detailStd(p: Plane, where: FloatArray): Float? {
        var sum = 0.0
        var count = 0
        for (y in 1 until p.height - 1) {
            for (x in 1 until p.width - 1) {
                val i = y * p.width + x
                if (where[i] <= 0f) continue
                var m = 0f
                for (dy in -1..1) for (dx in -1..1) m += p.values[i + dy * p.width + dx]
                val d = p.values[i] - m / 9f
                sum += d * d
                count++
            }
        }
        if (count < MIN_SAMPLES) return null
        // A 3×3 mean removes 1/9 of white noise's variance from itself; undo that so it reads true.
        return sqrt(sum / count / (8.0 / 9.0)).toFloat()
    }

    internal fun luma(image: RgbImage): Plane = Plane(image.width, image.height, FloatArray(image.width * image.height) { i ->
        0.299f * image.r.values[i] + 0.587f * image.g.values[i] + 0.114f * image.b.values[i]
    })

    /** Resizes with an area average when shrinking (no aliasing) and bilinear when enlarging. */
    fun resize(p: Plane, w: Int, h: Int): Plane {
        if (p.width == w && p.height == h) return p.copy()
        val out = Plane(w, h)
        val sx = p.width / w.toFloat()
        val sy = p.height / h.toFloat()
        if (sx <= 1f && sy <= 1f) {
            for (y in 0 until h) {
                val fy = (y + 0.5f) * sy - 0.5f
                for (x in 0 until w) out.values[y * w + x] = p.sample((x + 0.5f) * sx - 0.5f, fy)
            }
            return out
        }
        for (y in 0 until h) {
            val y0 = y * sy
            val y1 = (y + 1) * sy
            for (x in 0 until w) {
                val x0 = x * sx
                val x1 = (x + 1) * sx
                out.values[y * w + x] = area(p, x0, y0, x1, y1)
            }
        }
        return out
    }

    /** Mean of [p] over the box [x0, x1) × [y0, y1) in its pixels, with partial-pixel weights. */
    private fun area(p: Plane, x0: Float, y0: Float, x1: Float, y1: Float): Float {
        // When one axis grows and the other shrinks, widen the growing axis to one pixel.
        val ax0 = if (x1 - x0 < 1f) (x0 + x1) / 2f - 0.5f else x0
        val ax1 = if (x1 - x0 < 1f) ax0 + 1f else x1
        val ay0 = if (y1 - y0 < 1f) (y0 + y1) / 2f - 0.5f else y0
        val ay1 = if (y1 - y0 < 1f) ay0 + 1f else y1
        var sum = 0f
        var weight = 0f
        var yy = floor(ay0).toInt()
        while (yy < ay1) {
            val wy = min(ay1, yy + 1f) - max(ay0, yy.toFloat())
            val py = yy.coerceIn(0, p.height - 1)
            var xx = floor(ax0).toInt()
            while (xx < ax1) {
                val wx = min(ax1, xx + 1f) - max(ax0, xx.toFloat())
                val wgt = wx * wy
                if (wgt > 0f) {
                    sum += p.values[py * p.width + xx.coerceIn(0, p.width - 1)] * wgt
                    weight += wgt
                }
                xx++
            }
            yy++
        }
        return if (weight > 0f) sum / weight else 0f
    }

    /** Grows the non-zero area of [p] by [r] pixels (square neighbourhood, separable). */
    fun dilate(p: Plane, r: Int): Plane {
        if (r <= 0) return p.copy()
        val w = p.width
        val h = p.height
        val tmp = FloatArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            var m = 0f
            for (dx in max(0, x - r)..min(w - 1, x + r)) m = max(m, p.values[y * w + dx])
            tmp[y * w + x] = m
        }
        val out = Plane(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            var m = 0f
            for (dy in max(0, y - r)..min(h - 1, y + r)) m = max(m, tmp[dy * w + x])
            out.values[y * w + x] = m
        }
        return out
    }

    /** Two box blurs of radius [r]: a soft, nearly Gaussian edge. */
    fun blur(p: Plane, r: Int): Plane {
        var cur = p.copy()
        repeat(2) { cur = boxBlur(cur, r) }
        return cur
    }

    private fun boxBlur(p: Plane, r: Int): Plane {
        val w = p.width
        val h = p.height
        val tmp = FloatArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0f
            var n = 0
            for (dx in max(0, x - r)..min(w - 1, x + r)) { s += p.values[y * w + dx]; n++ }
            tmp[y * w + x] = s / n
        }
        val out = Plane(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0f
            var n = 0
            for (dy in max(0, y - r)..min(h - 1, y + r)) { s += tmp[dy * w + x]; n++ }
            out.values[y * w + x] = s / n
        }
        return out
    }

    private const val RING_PX = 6
    private const val MIN_SAMPLES = 64
    private const val MAX_GRAIN = 0.05f
}

/** A small repeatable random source: the same seed gives the same grain on every render. */
internal class Lcg(seed: Int) {
    private var state: Long = (seed.toLong() xor 0x5DEECE66DL) and MASK

    private fun next(): Float {
        state = (state * 0x5DEECE66DL + 0xBL) and MASK
        return ((state ushr 24).toInt() and 0xFFFFFF) / 16777216f
    }

    /** Roughly normal with mean 0 and standard deviation 1 (sum of four uniforms). */
    fun gaussian(): Float = (next() + next() + next() + next() - 2f) * SQRT3

    private companion object {
        const val MASK = (1L shl 48) - 1
        const val SQRT3 = 1.7320508f
    }
}
