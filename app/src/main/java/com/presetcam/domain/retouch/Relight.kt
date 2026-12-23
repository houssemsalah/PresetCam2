package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * Portrait relighting like Samsung's Portrait relight and Apple's Portrait Lighting: a soft key
 * light moved to one side of the face. The face is treated as a rounded surface (an ellipsoid on
 * its outline), so the lit cheek, the nose ridge and the shadow side fall off the way real light
 * does. Only brightness and a touch of warmth change, never a pixel's position, so the face and
 * who it is stay exactly the same.
 *
 * [amount] is -1..1: below 0 the light comes from the left of the photo, above 0 from the right,
 * and its size sets how strong the light is. With a person mask the light also reaches the hair,
 * neck and shoulders and stops at the person's edge; without one it stays on the face.
 */
object Relight {

    /** Most extra light on the lit side, as a share of the pixel's own brightness. */
    const val KEY_GAIN = 0.32f
    /** Most the shadow side goes down. */
    const val SHADOW_DROP = 0.22f
    /** Warmth of the key light on the lit side. */
    const val WARMTH = 0.035f
    /** Light reaches this many face radii out with a person mask, and [FACE_ONLY_REACH] without. */
    const val PERSON_REACH = 1.9f
    const val FACE_ONLY_REACH = 1.12f

    /** Light direction (x right, y down, z toward the camera), unit length. */
    fun direction(amount: Float): FloatArray {
        val x = 0.78f * sign(amount)
        val y = -0.42f
        val z = 0.47f
        val n = sqrt(x * x + y * y + z * z)
        return floatArrayOf(x / n, y / n, z / n)
    }

    /** How much light a point at face-ellipse coordinates (u, v) gets: -1 (away) .. 1 (facing). */
    fun shade(u: Float, v: Float, light: FloatArray): Float {
        val r2 = u * u + v * v
        val z = sqrt(max(0f, 1f - min(r2, 1f)))
        val r = sqrt(r2)
        // Past the outline the surface keeps turning away, like the side of the head.
        val nx = if (r2 <= 1f) u else u / r
        val ny = if (r2 <= 1f) v else v / r
        return (nx * light[0] + ny * light[1] + z * light[2]).coerceIn(-1f, 1f)
    }

    /** 1 on the face, easing to 0 at [reach] face radii. */
    fun reachWeight(r: Float, reach: Float): Float {
        if (r <= 1f) return 1f
        if (r >= reach) return 0f
        val t = (reach - r) / (reach - 1f)
        return t * t * (3f - 2f * t)
    }

    /** Lights [image] in place; false when there is nothing to do. */
    fun apply(image: RgbImage, face: FaceLandmarks, amount: Float, person: Plane? = null): Boolean {
        if (amount == 0f) return false
        val strength = abs(amount).coerceAtMost(1f)
        val light = direction(amount)
        // A real face is a little narrower than its detection box and its centre sits slightly lower.
        val b = face.bounds
        val cx = (b.left + b.right) / 2f
        val cy = b.top + b.height * 0.54f
        val rx = max(1f, b.width * 0.5f)
        val ry = max(1f, b.height * 0.56f)
        val reach = if (person != null) PERSON_REACH else FACE_ONLY_REACH
        val w = image.width
        val h = image.height
        val x0 = max(0, (cx - rx * reach).toInt())
        val x1 = min(w - 1, (cx + rx * reach).toInt() + 1)
        val y0 = max(0, (cy - ry * reach).toInt())
        val y1 = min(h - 1, (cy + ry * reach).toInt() + 1)
        if (x0 >= x1 || y0 >= y1) return false
        val rr = image.r.values
        val gg = image.g.values
        val bb = image.b.values
        for (y in y0..y1) {
            val v = (y - cy) / ry
            for (x in x0..x1) {
                val u = (x - cx) / rx
                val r = sqrt(u * u + v * v)
                var weight = reachWeight(r, reach)
                if (weight <= 0f) continue
                val i = y * w + x
                if (person != null && r > 1f) weight *= person.values[i].coerceIn(0f, 1f)
                if (weight <= 0f) continue
                val s = shade(u, v, light)
                val lit = max(0f, s)
                val dark = max(0f, -s)
                val gain = 1f + weight * strength * (KEY_GAIN * lit - SHADOW_DROP * dark)
                val warm = weight * strength * WARMTH * lit
                rr[i] = lift(rr[i], gain * (1f + warm))
                gg[i] = lift(gg[i], gain)
                bb[i] = lift(bb[i], gain * (1f - warm))
            }
        }
        return true
    }

    /**
     * [c] times [gain], with a soft shoulder above [KNEE] on the light that is added, so lit skin
     * never clips to a flat white patch and a pixel the light barely reaches barely changes.
     */
    fun lift(c: Float, gain: Float): Float {
        val boosted = c * gain
        if (gain <= 1f || boosted <= KNEE) return max(0f, boosted)
        if (c >= KNEE) {
            val add = boosted - c
            return c + add * (1f - c) / ((1f - c) + add)
        }
        val over = boosted - KNEE
        return KNEE + over * (1f - KNEE) / ((1f - KNEE) + over)
    }

    private const val KNEE = 0.85f
}
