package com.presetcam.domain.raw

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Local tone mapping for RAW develop: a backlit scene's bright sky is darkened and its shadowed
 * subject lifted, each by area, while fine contrast inside each area stays. A global curve can't do
 * this without flattening the whole photo, which is why a RAW of a backlit desert rendered with a
 * white sky and a dark subject next to the camera's own photo.
 *
 * The scene's light is measured at low resolution: log luminance on a grid of about [GRID] cells,
 * smoothed edge-aware so the sky and a mountain against it stay apart. Each grid cell then gets a
 * gain in stops that pulls its brightness towards the scene's middle, but only as far as the scene's
 * range exceeds what a photo shows comfortably. A pixel reads the gain of the neighbouring cells
 * whose brightness is like its own (joint bilateral upsampling), so dark edges against bright sky
 * don't darken into halos.
 */
internal class LocalTone private constructor(
    private val gw: Int,
    private val gh: Int,
    private val cell: Int,
    private val base: FloatArray,
    private val stops: FloatArray,
) {
    /** Gain (linear factor) for the pixel at ([x], [y]) whose own luminance is [lum]. */
    fun gainAt(x: Int, y: Int, lum: Double): Double {
        val gx = ((x / 2f) / cell - 0.5f).coerceIn(0f, (gw - 1).toFloat())
        val gy = ((y / 2f) / cell - 0.5f).coerceIn(0f, (gh - 1).toFloat())
        val x0 = gx.toInt()
        val y0 = gy.toInt()
        val x1 = min(gw - 1, x0 + 1)
        val y1 = min(gh - 1, y0 + 1)
        val fx = gx - x0
        val fy = gy - y0
        val own = log2(lum)
        var sw = 0f
        var s = 0f
        fun add(i: Int, wb: Float) {
            if (wb <= 0f) return
            val d = own - base[i]
            val w = wb * fastExp(-d * d * INV_2_RANGE2) + 1e-4f
            sw += w
            s += w * stops[i]
        }
        add(y0 * gw + x0, (1 - fx) * (1 - fy))
        add(y0 * gw + x1, fx * (1 - fy))
        add(y1 * gw + x0, (1 - fx) * fy)
        add(y1 * gw + x1, fx * fy)
        val st = if (sw > 0f) s / sw else 0f
        return 2.0.pow(st.toDouble())
    }

    companion object {
        /** Cells along the long side. */
        private const val GRID = 96

        /** Range sigma of the smoothing and the upsampling, in stops. */
        private const val RANGE = 1f
        private const val INV_2_RANGE2 = 1f / (2f * RANGE * RANGE)

        /** Smoothing radius in cells and passes. */
        private const val RADIUS = 4
        private const val PASSES = 2

        /**
         * Highlight areas more than this many stops above the scene's middle (large scale, 98th
         * percentile) make a backlit scene; compression fades in up to [HIGHLIGHT_FULL]. A sunset or a
         * lit street at night stays under it and keeps its contrast.
         */
        const val HIGHLIGHT_FROM = 2.5f
        const val HIGHLIGHT_FULL = 3.5f

        /** In a backlit scene, highlights are compressed to this many stops above the middle. */
        const val HIGHLIGHT_ROOM = 2.0f

        /**
         * Share of the highlight compression given back to the whole photo: the camera exposed for
         * the sky, so the subject was dark (HDR+ shows it about two thirds of a stop brighter).
         */
        const val LIFT_SHARE = 0.35f

        /** Shadow areas more than this many stops below the middle are lifted. */
        const val SHADOW_ROOM = 3.5f

        /** The most a highlight area is darkened, a shadow area lifted, and the photo lifted, in stops. */
        const val MAX_DARKEN = 1.5f
        const val MAX_LIFT = 0.7f
        const val MAX_EXPOSURE = 1.0f

        /**
         * Below this scene middle (linear luminance) it is night: shadows stay dark, as people expect.
         * Low on purpose: a camera exposing for a low sun leaves the land at 1.5% (a backlit coast).
         */
        private const val NIGHT_MIDDLE = 0.004f

        /**
         * Plans the local tone map from the balanced mosaic [m] (w×h, [cfa] layout), the camera → sRGB
         * matrix [toSrgb] and the exposure [gain]. Null when the scene's range already fits.
         */
        fun plan(m: FloatArray, w: Int, h: Int, cfa: IntArray, toSrgb: FloatArray, gain: Double): LocalTone? {
            val qw = w / 2
            val qh = h / 2
            if (qw < 8 || qh < 8) return null
            val cell = max(1, (max(qw, qh) + GRID - 1) / GRID)
            val gw = (qw + cell - 1) / cell
            val gh = (qh + cell - 1) / cell
            val sum = FloatArray(gw * gh)
            val count = IntArray(gw * gh)
            val ly = toSrgb.let { floatArrayOf(
                (0.2126f * it[0] + 0.7152f * it[3] + 0.0722f * it[6]),
                (0.2126f * it[1] + 0.7152f * it[4] + 0.0722f * it[7]),
                (0.2126f * it[2] + 0.7152f * it[5] + 0.0722f * it[8]),
            ) }
            val g = gain.toFloat()
            val rgb = FloatArray(3)
            for (qy in 0 until qh) {
                val row = qy / cell * gw
                for (qx in 0 until qw) {
                    rgb[0] = 0f; rgb[1] = 0f; rgb[2] = 0f
                    for (k in 0 until 4) {
                        val v = m[(2 * qy + (k shr 1)) * w + 2 * qx + (k and 1)]
                        val c = cfa[k]
                        rgb[c] += if (c == 1) v * 0.5f else v
                    }
                    val lum = (ly[0] * rgb[0] + ly[1] * rgb[1] + ly[2] * rgb[2]) * g
                    val i = row + qx / cell
                    sum[i] += log2(lum.toDouble())
                    count[i]++
                }
            }
            var base = FloatArray(gw * gh) { sum[it] / max(1, count[it]) }
            repeat(PASSES) { base = smooth(base, gw, gh) }
            val sorted = base.copyOf().also { it.sort() }
            fun pct(p: Float) = sorted[((sorted.size - 1) * p).toInt()]
            val middle = pct(0.5f)
            val high = pct(0.98f) - middle
            val low = middle - pct(0.02f)
            val night = middle < log2(NIGHT_MIDDLE.toDouble())
            val backlit = smoothstep(HIGHLIGHT_FROM, HIGHLIGHT_FULL, high)
            val kh = if (high > HIGHLIGHT_ROOM) 1f - backlit * (1f - HIGHLIGHT_ROOM / high) else 1f
            val ks = if (!night && low > SHADOW_ROOM) SHADOW_ROOM / low else 1f
            val lift = if (night) 0f else min(MAX_EXPOSURE, backlit * LIFT_SHARE * max(0f, high - HIGHLIGHT_ROOM))
            if (kh >= 1f && ks >= 1f) return null
            val stops = FloatArray(gw * gh) { i ->
                val d = base[i] - middle
                lift + if (d > 0f) max(-MAX_DARKEN, (kh - 1f) * d) else min(MAX_LIFT, (ks - 1f) * d)
            }
            return LocalTone(gw, gh, cell, base, stops)
        }

        /** Edge-aware smoothing of the log grid: a bilateral filter with [RANGE] in stops. */
        private fun smooth(src: FloatArray, gw: Int, gh: Int): FloatArray {
            val out = FloatArray(src.size)
            val spatial = 1f / (2f * (RADIUS / 2f) * (RADIUS / 2f))
            for (y in 0 until gh) for (x in 0 until gw) {
                val c = src[y * gw + x]
                var sw = 0f
                var s = 0f
                for (dy in -RADIUS..RADIUS) {
                    val yy = y + dy
                    if (yy < 0 || yy >= gh) continue
                    for (dx in -RADIUS..RADIUS) {
                        val xx = x + dx
                        if (xx < 0 || xx >= gw) continue
                        val v = src[yy * gw + xx]
                        val d = v - c
                        val wgt = fastExp(-(dx * dx + dy * dy) * spatial - d * d * INV_2_RANGE2)
                        sw += wgt
                        s += wgt * v
                    }
                }
                out[y * gw + x] = s / sw
            }
            return out
        }

        private const val INV_LN2 = 1.4426950408889634

        private fun log2(v: Double): Float = (ln(max(v, 1e-5)) * INV_LN2).toFloat()

        private fun smoothstep(a: Float, b: Float, v: Float): Float {
            val t = ((v - a) / (b - a)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }

        private fun fastExp(v: Float): Float = if (v < -20f) 0f else exp(v.toDouble()).toFloat()
    }
}
