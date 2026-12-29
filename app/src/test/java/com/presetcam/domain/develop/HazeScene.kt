package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Scenes for the dehaze checks (1.23.28). A landscape is textured at every scale (rocks, trees,
 * fields), unlike a test chart's flat patches, which the haze evidence rightly reads as surfaces:
 * [land] is fractal value noise in luma and colour, from deep shadow to bright, as distant land is.
 * Haze is laid on in linear light as I = J·t + A(1 - t).
 */
object HazeScene {
    /** Fractal value noise over 0..1 at ([x], [y]) in pixels, with features from [cell] pixels down. */
    private fun fbm(x: Float, y: Float, cell: Float, seed: Int): Float {
        var sum = 0f
        var amp = 0.5f
        var norm = 0f
        var c = cell
        for (o in 0 until 5) {
            sum += amp * value(x / c, y / c, seed + o * 101)
            norm += amp
            amp *= 0.55f
            c *= 0.5f
        }
        return sum / norm
    }

    private fun hash(ix: Int, iy: Int, seed: Int): Float {
        var h = ix * 374761393 + iy * 668265263 + seed * 2147483647.toInt()
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFFFF) / 16777215f
    }

    private fun value(x: Float, y: Float, seed: Int): Float {
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val fx = x - x0
        val fy = y - y0
        val sx = fx * fx * (3 - 2 * fx)
        val sy = fy * fy * (3 - 2 * fy)
        val a = hash(x0, y0, seed) + (hash(x0 + 1, y0, seed) - hash(x0, y0, seed)) * sx
        val b = hash(x0, y0 + 1, seed) + (hash(x0 + 1, y0 + 1, seed) - hash(x0, y0 + 1, seed)) * sx
        return a + (b - a) * sy
    }

    /** Textured land in linear light, one FloatArray per channel. */
    fun land(w: Int, h: Int, seed: Int = 7): Array<FloatArray> {
        val out = Array(3) { FloatArray(w * h) }
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            // Perceptual brightness 0.05..0.9: deep shadow to sunlit rock.
            val l = (0.05f + 0.85f * ((fbm(x.toFloat(), y.toFloat(), 40f, seed) - 0.25f) * 2f).coerceIn(0f, 1f))
            val warm = fbm(x.toFloat(), y.toFloat(), 70f, seed + 17)
            val green = fbm(x.toFloat(), y.toFloat(), 55f, seed + 31)
            val r = l * (0.75f + 0.45f * warm)
            val g = l * (0.8f + 0.35f * green)
            val b = l * (0.65f + 0.2f * (1f - warm))
            out[0][i] = ColorMath.srgbToLinearExact(r.coerceIn(0f, 1f))
            out[1][i] = ColorMath.srgbToLinearExact(g.coerceIn(0f, 1f))
            out[2][i] = ColorMath.srgbToLinearExact(b.coerceIn(0f, 1f))
        }
        return out
    }

    /** [lin] hazed with airlight [air] (linear) and transmission [t] (x, y), as 8-bit sRGB ARGB. */
    fun hazed(lin: Array<FloatArray>, w: Int, h: Int, air: FloatArray, t: (Int, Int) -> Float): IntArray = IntArray(w * h) { i ->
        val ti = t(i % w, i / w)
        var o = 0xFF shl 24
        for ((k, shift) in intArrayOf(16, 8, 0).withIndex()) {
            val v = lin[k][i] * ti + air[k] * (1f - ti)
            o = o or ((ColorMath.linearToSrgbExact(v).coerceIn(0f, 1f) * 255f).roundToInt() shl shift)
        }
        o
    }

    fun encode(lin: Array<FloatArray>, w: Int, h: Int): IntArray = hazed(lin, w, h, floatArrayOf(0f, 0f, 0f)) { _, _ -> 1f }

    /**
     * Land below a ridge line with a sky above it: [skyTop] at the frame's top grading to
     * [skyHorizon] at the ridge (sRGB 0..255), so it reads as a real sky gradient.
     */
    fun withSky(land: Array<FloatArray>, w: Int, h: Int, ridge: (Int) -> Int, skyTop: IntArray, skyHorizon: IntArray): Array<FloatArray> {
        val out = Array(3) { land[it].copyOf() }
        for (x in 0 until w) {
            val r = ridge(x)
            for (y in 0 until r) {
                val f = y / r.toFloat()
                for (c in 0..2) out[c][y * w + x] = ColorMath.srgbToLinearExact((skyTop[c] + (skyHorizon[c] - skyTop[c]) * f) / 255f)
            }
        }
        return out
    }
}
