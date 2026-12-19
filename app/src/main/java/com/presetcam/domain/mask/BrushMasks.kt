package com.presetcam.domain.mask

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The brush, with Lightroom's controls:
 * - Feather: soft part of the brush as a fraction of its radius.
 * - Flow: paint builds up stamp by stamp, so going over a spot again within one stroke darkens it
 *   gradually (flow 1 covers fully in one pass).
 * - Density: the most a stroke paints; painting over again with the same density never goes past
 *   it, like a marker of fixed opacity.
 * - Auto Mask: each stamp only paints pixels whose colour is close to the colour under the brush
 *   centre, so the paint stops at edges such as a skyline or a face outline.
 * Erase strokes take paint away with the same controls.
 */
object BrushMasks {
    /** OKLab distance below which auto mask paints fully. Texture and noise inside one surface stay under it. */
    const val AUTO_MASK_SAME: Float = 0.05f

    /** OKLab distance above which auto mask paints nothing: a real edge. */
    const val AUTO_MASK_EDGE: Float = 0.12f

    /** Stamps along a stroke, as a fraction of the radius apart. */
    private const val SPACING = 0.2f
    private const val MIN_RADIUS_PX = 0.5f

    fun render(shape: MaskShape.Brush, target: MaskTarget, lab: LabImage?): Plane {
        val mask = Plane(target.width, target.height)
        shape.strokes.forEach { stroke -> apply(mask, stroke, target, lab) }
        return mask
    }

    private fun apply(mask: Plane, stroke: MaskStroke, target: MaskTarget, lab: LabImage?) {
        val r = stroke.radius * target.frame.scale
        if (r < MIN_RADIUS_PX || stroke.points.isEmpty() || stroke.density <= 0f || stroke.flow <= 0f) return
        val stamps = stamps(stroke, target, r)
        // Work only inside the stroke's bounding box, clipped to the output.
        val bx0 = max(0, floor(stamps.minOf { it.first } - r).toInt())
        val by0 = max(0, floor(stamps.minOf { it.second } - r).toInt())
        val bx1 = min(target.width - 1, ceil(stamps.maxOf { it.first } + r).toInt())
        val by1 = min(target.height - 1, ceil(stamps.maxOf { it.second } + r).toInt())
        if (bx0 > bx1 || by0 > by1) return
        val bw = bx1 - bx0 + 1
        val cover = FloatArray(bw * (by1 - by0 + 1))
        val inner = r * (1f - stroke.feather.coerceIn(0f, 1f))
        // Keep at least one pixel of soft edge so a hard brush is still anti-aliased.
        val soft0 = min(inner, r - 1f).coerceAtLeast(0f)
        val useAuto = stroke.autoMask && lab != null
        val ref = FloatArray(3)
        stamps.forEach { (cx, cy) ->
            if (useAuto) centreColour(lab!!, cx, cy, ref)
            val x0 = max(bx0, floor(cx - r).toInt())
            val x1 = min(bx1, ceil(cx + r).toInt())
            val y0 = max(by0, floor(cy - r).toInt())
            val y1 = min(by1, ceil(cy + r).toInt())
            for (y in y0..y1) {
                val ddy = y - cy
                for (x in x0..x1) {
                    val ddx = x - cx
                    val d = sqrt(ddx * ddx + ddy * ddy)
                    if (d >= r) continue
                    var v = 1f - Raster.smoothstep(soft0, r, d)
                    if (useAuto) v *= similarity(lab!!, x, y, ref)
                    if (v <= 0f) continue
                    val i = (y - by0) * bw + (x - bx0)
                    cover[i] += (1f - cover[i]) * v * stroke.flow
                }
            }
        }
        val m = mask.values
        for (y in by0..by1) {
            for (x in bx0..bx1) {
                val c = cover[(y - by0) * bw + (x - bx0)] * stroke.density
                if (c <= 0f) continue
                val i = y * target.width + x
                m[i] = if (stroke.erase) m[i] * (1f - c) else max(m[i], c)
            }
        }
    }

    /** Points along the stroke in output pixels, evenly spaced so the line has no beads. */
    private fun stamps(stroke: MaskStroke, target: MaskTarget, r: Float): List<Pair<Float, Float>> {
        val pts = stroke.points.map { target.frame.toOutputX(it.x) to target.frame.toOutputY(it.y) }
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

    /** Mean OKLab over the 3×3 pixels under the brush centre (clamped to the image). */
    private fun centreColour(lab: LabImage, cx: Float, cy: Float, out: FloatArray) {
        val x = cx.toInt().coerceIn(0, lab.width - 1)
        val y = cy.toInt().coerceIn(0, lab.height - 1)
        var sl = 0f
        var sa = 0f
        var sb = 0f
        var n = 0
        for (yy in max(0, y - 1)..min(lab.height - 1, y + 1)) {
            for (xx in max(0, x - 1)..min(lab.width - 1, x + 1)) {
                val i = yy * lab.width + xx
                sl += lab.l.values[i]
                sa += lab.a.values[i]
                sb += lab.b.values[i]
                n++
            }
        }
        out[0] = sl / n
        out[1] = sa / n
        out[2] = sb / n
    }

    private fun similarity(lab: LabImage, x: Int, y: Int, ref: FloatArray): Float {
        val i = y * lab.width + x
        val dl = lab.l.values[i] - ref[0]
        val da = lab.a.values[i] - ref[1]
        val db = lab.b.values[i] - ref[2]
        val d = sqrt(dl * dl + da * da + db * db)
        return 1f - Raster.smoothstep(AUTO_MASK_SAME, AUTO_MASK_EDGE, d)
    }

    /** The largest brush radius in output pixels: how far a tile must be padded for auto mask to see the brush centre. */
    fun maxRadiusPx(shape: MaskShape.Brush, scale: Float): Float = (shape.strokes.maxOfOrNull { it.radius } ?: 0f) * scale
}
