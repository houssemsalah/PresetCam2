package com.presetcam.domain.mask

import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.Box
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * A rough person mask from face boxes alone, for lens blur when no segmentation model is on the
 * phone. Each face gets its head (with room for hair) and a body below it: a neck that widens to
 * the shoulders and runs to the bottom of the photo. The edges are soft over about a tenth of the
 * face; [MaskRefine.refineSegmentation] then snaps them to the photo's own edges.
 *
 * The phone run (AI-07) skipped lens blur on the portrait sample with "Couldn't find the subject"
 * because the subject came only from downloaded models, although the editor had found the face.
 */
object FaceSubjectMask {
    /** Long side of the mask; the refinement brings it up to the guide's size. */
    const val LONG_SIDE: Int = 256

    /** [faces] in a [width] x [height] photo; null when there is no face to build on. */
    fun of(faces: List<Box>, width: Int, height: Int): Plane? {
        val usable = faces.filter { it.width > 0f && it.height > 0f }
        if (usable.isEmpty() || width <= 0 || height <= 0) return null
        val k = min(1f, LONG_SIDE.toFloat() / max(width, height))
        val w = max(1, (width * k).toInt())
        val h = max(1, (height * k).toInt())
        val out = FloatArray(w * h)
        for (f in usable) {
            val fw = f.width * k
            val fh = f.height * k
            val cx = (f.left + f.right) / 2f * k
            val cy = (f.top + f.bottom) / 2f * k
            val soft = max(1f, fw * EDGE)
            // Head: the box grown for hair above and at the sides, a little under the chin.
            val hx = cx
            val hy = cy - fh * HAIR_LIFT
            val rx = fw * HEAD_HALF_WIDTH
            val ry = fh * HEAD_HALF_HEIGHT
            val neckTop = cy + fh * NECK_TOP
            val shoulders = cy + fh * SHOULDERS
            val top = (hy - ry - soft).toInt().coerceIn(0, h - 1)
            val left = (cx - fw * BODY_HALF_WIDTH - soft).toInt().coerceIn(0, w - 1)
            val right = (cx + fw * BODY_HALF_WIDTH + soft).toInt().coerceIn(0, w - 1)
            for (y in top until h) {
                // Body half width at this row: none above the neck, the neck, then out to the shoulders.
                val half = when {
                    y < neckTop -> 0f
                    y < shoulders -> {
                        val t = (y - neckTop) / (shoulders - neckTop)
                        fw * (NECK_HALF_WIDTH + (BODY_HALF_WIDTH - NECK_HALF_WIDTH) * t * t * (3f - 2f * t))
                    }
                    else -> fw * BODY_HALF_WIDTH
                }
                for (x in left..right) {
                    val dx = (x - hx) / rx
                    val dy = (y - hy) / ry
                    val r = sqrt(dx * dx + dy * dy)
                    // Distance outside the head ellipse, in pixels, roughly.
                    val headOut = (r - 1f) * min(rx, ry)
                    val head = smoothStep(soft, -soft, headOut)
                    val body = if (half > 0f) smoothStep(soft, -soft, kotlin.math.abs(x - cx) - half) else 0f
                    val v = max(head, body)
                    val i = y * w + x
                    if (v > out[i]) out[i] = v
                }
            }
        }
        return Plane(w, h, out)
    }

    /** 0 at [edge0], 1 at [edge1], smooth in between (edges may be in either order). */
    private fun smoothStep(edge0: Float, edge1: Float, v: Float): Float {
        val t = ((v - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private const val EDGE = 0.1f
    private const val HAIR_LIFT = 0.12f
    private const val HEAD_HALF_WIDTH = 0.62f
    private const val HEAD_HALF_HEIGHT = 0.68f
    private const val NECK_TOP = 0.45f
    private const val SHOULDERS = 1.25f
    private const val NECK_HALF_WIDTH = 0.3f
    private const val BODY_HALF_WIDTH = 1.45f
}
