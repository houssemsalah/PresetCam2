package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Body tuner. Slim: what the user paints over (waist, arm, thigh) narrows toward the middle of
 * the painted shape, row by row, with a smooth falloff so outlines stay clean curves. With a
 * people mask, Background Lock keeps the wall behind exactly as it was. Taller: the photo below
 * a line (usually the hips) is stretched a little, easing in so there is no visible kink.
 */
object BodyTuner {
    /** Narrows the painted body part by up to [SLIM_MAX] of its width; returns false when nothing was painted. */
    fun slimPainted(image: RgbImage, paint: Plane, amount: Float, people: Plane? = null): Boolean {
        require(paint.width == image.width && paint.height == image.height) { "Paint and image sizes differ" }
        if (amount <= 0f) return false
        val w = image.width
        val h = image.height
        // Each row's painted span: its centre and half width.
        val centre = FloatArray(h) { Float.NaN }
        val half = FloatArray(h)
        for (y in 0 until h) {
            var lo = -1
            var hi = -1
            var sum = 0f
            var weight = 0f
            for (x in 0 until w) {
                val p = paint.values[y * w + x]
                if (p <= 0.05f) continue
                if (lo < 0) lo = x
                hi = x
                sum += x * p
                weight += p
            }
            if (weight > 0f) {
                centre[y] = sum / weight
                half[y] = (hi - lo + 1) / 2f
            }
        }
        val rows = (0 until h).filter { !centre[it].isNaN() }
        if (rows.isEmpty()) return false
        // Smooth the centre line and width down the body so the squeeze has no steps between rows.
        val smoothC = smoothRows(centre, max(2, rows.size / 12))
        val smoothH = smoothRows(half, max(2, rows.size / 12))
        val reach = Raster.softBlur(paint, max(2, (rows.size * 0.06f).roundToInt()))
        val k = amount.coerceIn(0f, 1f) * SLIM_MAX
        val step = max(2, (rows.size / 80f).roundToInt())
        val field = MlsWarp.sampled(w, h, step) { x, y ->
            val yi = y.toInt().coerceIn(0, h - 1)
            val c = smoothC[yi]
            val hw = smoothH[yi]
            if (c.isNaN() || hw <= 0f) return@sampled Pt(0f, 0f)
            val xi = x.toInt().coerceIn(0, w - 1)
            val m = reach[xi, yi]
            if (m <= 0f) return@sampled Pt(0f, 0f)
            // Backward map: a result pixel at offset u samples further out, at u·(1+k), then the
            // pull fades past the outline (u > 1.4) so the wall beside it is not dragged.
            val u = (x - c) / hw
            val fade = 1f - Raster.smoothstep(1.1f, 1.8f, abs(u))
            Pt((x - c) * k * m * fade, 0f)
        }
        if (field.isIdentity) return false
        BackgroundLock.warp(image, field, people?.takeIf { it.width == w && it.height == h })
        return true
    }

    /**
     * Taller legs: rows below [fromRow] are stretched by up to [TALL_MAX], easing in over
     * [EASE] of the image height. Returns a new, taller image; the top part is untouched.
     */
    fun taller(image: RgbImage, fromRow: Int, amount: Float): RgbImage {
        if (amount <= 0f) return image
        val w = image.width
        val h = image.height
        val start = fromRow.coerceIn(0, h - 2)
        val gain = amount.coerceIn(0f, 1f) * TALL_MAX
        val ease = max(2f, h * EASE)
        // Output row -> source row, by inverting the stretch, which grows from 1 to 1+gain.
        val below = h - start
        val extra = (below * gain - ease * gain / 2f).coerceAtLeast(0f)
        val newH = h + extra.roundToInt()
        val out = RgbImage.blank(w, newH)
        val map = FloatArray(newH)
        var src = start.toFloat()
        for (y in 0 until newH) {
            if (y < start) {
                map[y] = y.toFloat()
                continue
            }
            map[y] = min(h - 1f, src)
            val t = Raster.smoothstep(0f, ease, (y - start).toFloat())
            src += 1f / (1f + gain * t)
        }
        for (y in 0 until newH) {
            val sy = map[y]
            for (x in 0 until w) {
                val i = y * w + x
                out.r.values[i] = image.r.sample(x.toFloat(), sy)
                out.g.values[i] = image.g.sample(x.toFloat(), sy)
                out.b.values[i] = image.b.sample(x.toFloat(), sy)
            }
        }
        return out
    }

    private fun smoothRows(values: FloatArray, radius: Int): FloatArray {
        val out = FloatArray(values.size) { Float.NaN }
        for (y in values.indices) {
            if (values[y].isNaN()) continue
            var s = 0f
            var n = 0
            for (d in -radius..radius) {
                val v = values.getOrNull(y + d) ?: continue
                if (v.isNaN()) continue
                s += v
                n++
            }
            out[y] = s / n
        }
        return out
    }

    const val SLIM_MAX = 0.12f
    const val TALL_MAX = 0.1f
    private const val EASE = 0.06f
}
