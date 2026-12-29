package com.presetcam.domain.edit

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.BackgroundLock
import com.presetcam.domain.retouch.Box
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Where a rendered image sits in the original photo: output pixel (x, y) shows original pixel
 * (left + x / scale, top + y / scale). The whole photo at preview size is Frame(0, 0, k); a
 * zoomed-in crop is Frame(cropLeft, cropTop, k); a 2x upscale doubles [scale].
 */
data class Frame(
    val left: Float,
    val top: Float,
    val scale: Float,
    /** The whole photo's size in original pixels; 0 means "the image being drawn is the whole photo". */
    val photoWidth: Float = 0f,
    val photoHeight: Float = 0f,
) {
    init {
        require(scale > 0f) { "Frame scale must be positive" }
    }

    fun toOutputX(x: Float): Float = (x - left) * scale
    fun toOutputY(y: Float): Float = (y - top) * scale

    /** The same frame for a crop that starts at output pixel ([dx], [dy]). */
    fun shifted(dx: Int, dy: Int): Frame = copy(left = left + dx / scale, top = top + dy / scale)

    fun scaledBy(factor: Float): Frame = copy(scale = scale * factor)

    /** This frame with the photo's size filled in from an image of [width]×[height] that shows the whole photo. */
    fun withPhotoSizeOf(width: Int, height: Int): Frame =
        if (photoWidth > 0f) this else copy(photoWidth = width / scale, photoHeight = height / scale)

    companion object {
        val IDENTITY: Frame = Frame(0f, 0f, 1f)
    }
}

/** Turns brush strokes into a soft mask, and finds the area they cover. */
object BrushMask {
    /** Inside this fraction of the radius the brush paints at full strength. */
    const val HARDNESS: Float = 0.45f

    /**
     * The painted mask for an output of [width]×[height] placed by [frame]. Strokes are applied
     * in order: paint raises the mask toward 1, erase lowers it toward 0, both with soft edges.
     */
    fun rasterize(strokes: List<Stroke>, frame: Frame, width: Int, height: Int): Plane {
        val mask = Plane(width, height)
        strokes.forEach { stroke ->
            val r = stroke.radius * frame.scale
            if (r < MIN_RADIUS_PX) return@forEach
            val stamps = stamps(stroke, frame, r)
            stamps.forEach { (cx, cy) -> stamp(mask, cx, cy, r, stroke.erase) }
        }
        return mask
    }

    /** Points along the stroke in output pixels, a quarter radius apart, so the line is even. */
    private fun stamps(stroke: Stroke, frame: Frame, r: Float): List<Pair<Float, Float>> {
        val pts = stroke.points.map { frame.toOutputX(it.x) to frame.toOutputY(it.y) }
        if (pts.size == 1) return pts
        val spacing = max(1f, r * SPACING)
        val out = ArrayList<Pair<Float, Float>>()
        out += pts.first()
        for (i in 1 until pts.size) {
            val (x0, y0) = pts[i - 1]
            val (x1, y1) = pts[i]
            val len = sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0))
            val n = max(1, ceil(len / spacing).toInt())
            for (k in 1..n) {
                val t = k / n.toFloat()
                out += (x0 + (x1 - x0) * t) to (y0 + (y1 - y0) * t)
            }
        }
        return out
    }

    private fun stamp(mask: Plane, cx: Float, cy: Float, r: Float, erase: Boolean) {
        val x0 = max(0, floor(cx - r).toInt())
        val x1 = min(mask.width - 1, ceil(cx + r).toInt())
        val y0 = max(0, floor(cy - r).toInt())
        val y1 = min(mask.height - 1, ceil(cy + r).toInt())
        if (x0 > x1 || y0 > y1) return
        val inner = r * HARDNESS
        for (y in y0..y1) {
            for (x in x0..x1) {
                val dx = x - cx
                val dy = y - cy
                val d = sqrt(dx * dx + dy * dy)
                if (d >= r) continue
                val v = 1f - Raster.smoothstep(inner, r, d)
                val i = y * mask.width + x
                mask.values[i] = if (erase) min(mask.values[i], 1f - v) else max(mask.values[i], v)
            }
        }
    }

    /** The area the paint strokes cover in original pixels, grown by [margin] radii, or null. */
    fun bounds(strokes: List<Stroke>, margin: Float = 1f): Box? {
        val paint = strokes.filter { !it.erase && it.points.isNotEmpty() }
        if (paint.isEmpty()) return null
        var l = Float.MAX_VALUE
        var t = Float.MAX_VALUE
        var r = -Float.MAX_VALUE
        var b = -Float.MAX_VALUE
        paint.forEach { s ->
            val grow = s.radius * margin
            s.points.forEach { p ->
                l = min(l, p.x - grow)
                t = min(t, p.y - grow)
                r = max(r, p.x + grow)
                b = max(b, p.y + grow)
            }
        }
        return Box(l, t, r, b)
    }

    private const val SPACING = 0.25f
    private const val MIN_RADIUS_PX = 0.5f
}

/**
 * Manual slimming: each brush drag pushes the pixels under the brush along the drag, strongest
 * at the brush centre and fading to nothing at its edge. Erase strokes put pixels back. The
 * push is capped below the brush radius so the picture never tears or folds.
 */
object Liquify {
    fun apply(image: RgbImage, strokes: List<Stroke>, frame: Frame, strength: Float) {
        if (strength <= 0f) return
        val w = image.width
        val h = image.height
        val dx = FloatArray(w * h)
        val dy = FloatArray(w * h)
        var touched = false
        var maxRadius = 0f
        strokes.filter { !it.erase && it.points.size >= 2 }.forEach { s ->
            val r = s.radius * frame.scale
            if (r < 1f) return@forEach
            maxRadius = max(maxRadius, r)
            val pts = s.points.map { frame.toOutputX(it.x) to frame.toOutputY(it.y) }
            for (k in 1 until pts.size) {
                val (px, py) = pts[k - 1]
                val (cx, cy) = pts[k]
                val mx = (cx - px) * strength * PUSH
                val my = (cy - py) * strength * PUSH
                if (mx == 0f && my == 0f) continue
                touched = true
                val x0 = max(0, floor(cx - r).toInt())
                val x1 = min(w - 1, ceil(cx + r).toInt())
                val y0 = max(0, floor(cy - r).toInt())
                val y1 = min(h - 1, ceil(cy + r).toInt())
                val r2 = r * r
                for (y in y0..y1) {
                    for (x in x0..x1) {
                        val qx = x - cx
                        val qy = y - cy
                        val d2 = qx * qx + qy * qy
                        if (d2 >= r2) continue
                        val f = 1f - d2 / r2
                        val wgt = f * f
                        val i = y * w + x
                        dx[i] += wgt * mx
                        dy[i] += wgt * my
                    }
                }
            }
        }
        if (!touched) return
        val erase = strokes.filter { it.erase }
        val restore = if (erase.isEmpty()) null else BrushMask.rasterize(erase.map { it.copy(erase = false) }, frame, w, h)
        val cap = maxRadius * MAX_PUSH
        val sources = image.channels.map { it.copy() }
        val sharp = BackgroundLock.Sharp()
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                var ox = dx[i]
                var oy = dy[i]
                if (ox == 0f && oy == 0f) continue
                val len = sqrt(ox * ox + oy * oy)
                if (len > cap) {
                    ox *= cap / len
                    oy *= cap / len
                }
                val keep = 1f - (restore?.values?.get(i) ?: 0f)
                if (keep <= 0f) continue
                // Inverse mapping: what is now at (x, y) came from behind the push.
                // The warp's sharp sample: bilinear softened everything the brush pushed.
                sharp.at(x - ox * keep, y - oy * keep, w, h)
                image.channels.forEachIndexed { c, ch -> ch.values[i] = sharp.read(sources[c]) }
            }
        }
    }

    /** How far pixels move per pixel of drag at full strength. */
    private const val PUSH = 0.9f

    /** Largest total push, as a fraction of the brush radius. */
    private const val MAX_PUSH = 0.6f
}
