package com.presetcam.domain.selftest

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * A synthetic test chart the self-test can measure exactly: a smooth ramp for banding, colour
 * patches on each of the editor's eight colour bands, skin tones and greys, fine lines and a
 * texture for sharpness, a noisy grey patch for noise reduction, and highlight and shadow detail.
 * The same chart is drawn on every phone, so results compare across runs and builds.
 */
object TestChart {
    /** The editor's colour bands (Colour mix and B&W), with the patch hue in degrees. */
    val BANDS: List<Pair<String, Double>> = listOf(
        "RED" to 0.0, "ORANGE" to 30.0, "YELLOW" to 58.0, "GREEN" to 120.0,
        "AQUA" to 180.0, "BLUE" to 225.0, "PURPLE" to 272.0, "MAGENTA" to 318.0,
    )

    enum class Region(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        RAMP(0f, 0f, 1f, 0.12f),
        HUES(0f, 0.14f, 1f, 0.27f),
        SKIN_AND_GREYS(0f, 0.27f, 1f, 0.40f),
        LINES(0f, 0.42f, 0.5f, 0.70f),
        TEXTURE(0.5f, 0.42f, 1f, 0.70f),
        NOISE(0f, 0.72f, 0.33f, 1f),
        HIGHLIGHTS(0.33f, 0.72f, 0.66f, 1f),
        SHADOWS(0.66f, 0.72f, 1f, 1f),
        ;

        fun rect(w: Int, h: Int, inset: Float = 0.08f): PixelRect {
            val l = left * w
            val t = top * h
            val r = right * w
            val b = bottom * h
            val dx = (r - l) * inset
            val dy = (b - t) * inset
            return PixelRect((l + dx).roundToInt(), (t + dy).roundToInt(), (r - dx).roundToInt(), (b - dy).roundToInt())
        }
    }

    /** The grey patch at 50 % in the second patch row: flat, for grain. */
    fun midGrey(w: Int, h: Int): PixelRect {
        val cell = w / 8f
        val t = Region.SKIN_AND_GREYS.top * h
        val b = Region.SKIN_AND_GREYS.bottom * h
        val left = cell * 5
        return PixelRect((left + cell * 0.15f).roundToInt(), (t + (b - t) * 0.15f).roundToInt(), (left + cell * 0.85f).roundToInt(), (b - (b - t) * 0.15f).roundToInt())
    }

    /** The patch of [band] in the hue row. */
    fun bandPatch(band: Int, w: Int, h: Int): PixelRect {
        val cell = w / 8f
        val t = Region.HUES.top * h
        val b = Region.HUES.bottom * h
        val left = cell * band
        return PixelRect((left + cell * 0.15f).roundToInt(), (t + (b - t) * 0.15f).roundToInt(), (left + cell * 0.85f).roundToInt(), (b - (b - t) * 0.15f).roundToInt())
    }

    fun render(w: Int, h: Int): IntArray {
        val px = IntArray(w * h)
        for (y in 0 until h) {
            val fy = y / h.toFloat()
            for (x in 0 until w) {
                val fx = x / w.toFloat()
                px[y * w + x] = pixel(fx, fy, x, y, w)
            }
        }
        return px
    }

    private fun pixel(fx: Float, fy: Float, x: Int, y: Int, w: Int): Int = when {
        fy < Region.RAMP.bottom -> grey(fx * 255f)
        fy < 0.14f -> grey(40f)
        fy < Region.HUES.bottom -> {
            val band = floor(fx * 8).toInt().coerceIn(0, 7)
            hsv(BANDS[band].second, 0.72, 0.82)
        }
        fy < Region.SKIN_AND_GREYS.bottom -> {
            val cell = floor(fx * 8).toInt().coerceIn(0, 7)
            when (cell) {
                0 -> rgb(236, 196, 170)
                1 -> rgb(198, 150, 118)
                2 -> rgb(128, 86, 62)
                else -> grey(listOf(26f, 76f, 128f, 178f, 230f)[cell - 3])
            }
        }
        fy < 0.42f -> grey(40f)
        fy < Region.LINES.bottom && fx < 0.5f -> {
            // Bars 1, 2, 3 and 4 pixels wide, side by side.
            val quarter = floor(fx / 0.125f).toInt().coerceIn(0, 3)
            val width = quarter + 1
            if ((x / width) % 2 == 0) grey(210f) else grey(45f)
        }
        fy < Region.TEXTURE.bottom -> {
            // A soft "foliage" texture from hashed noise at two scales.
            val v = 0.6f * smooth(x / 6f, y / 6f) + 0.4f * smooth(x / 2f, y / 2f)
            rgb((70 + v * 90).roundToInt(), (95 + v * 110).roundToInt(), (50 + v * 60).roundToInt())
        }
        fy < 0.72f -> grey(40f)
        fx < Region.NOISE.right -> {
            // Mid grey with luma and colour noise, as a high-ISO photo has.
            val n = (hash(x, y) - 0.5f) * 28f
            val cr = (hash(x + 7919, y) - 0.5f) * 18f
            val cb = (hash(x, y + 104729) - 0.5f) * 18f
            rgb((120 + n + cr).roundToInt(), (120 + n).roundToInt(), (120 + n + cb).roundToInt())
        }
        fx < Region.HIGHLIGHTS.right -> grey(if (((x / 6) + (y / 6)) % 2 == 0) 252f else 236f)
        else -> grey(if (((x / 6) + (y / 6)) % 2 == 0) 4f else 20f)
    }

    private fun smooth(x: Float, y: Float): Float {
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val tx = x - x0
        val ty = y - y0
        val a = hash(x0, y0)
        val b = hash(x0 + 1, y0)
        val c = hash(x0, y0 + 1)
        val d = hash(x0 + 1, y0 + 1)
        val top = a + (b - a) * tx
        val bottom = c + (d - c) * tx
        return top + (bottom - top) * ty
    }

    /** 0..1, the same on every run. */
    fun hash(x: Int, y: Int): Float {
        var v = x * 374761393 + y * 668265263
        v = (v xor (v ushr 13)) * 1274126177
        v = v xor (v ushr 16)
        return (v and 0xFFFFFF) / 16777215f
    }

    private fun grey(v: Float): Int = v.roundToInt().coerceIn(0, 255).let { rgb(it, it, it) }

    fun rgb(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    fun hsv(h: Double, s: Double, v: Double): Int {
        val c = v * s
        val hp = (h % 360) / 60.0
        val x = c * (1 - kotlin.math.abs(hp % 2 - 1))
        val (r1, g1, b1) = when {
            hp < 1 -> Triple(c, x, 0.0)
            hp < 2 -> Triple(x, c, 0.0)
            hp < 3 -> Triple(0.0, c, x)
            hp < 4 -> Triple(0.0, x, c)
            hp < 5 -> Triple(x, 0.0, c)
            else -> Triple(c, 0.0, x)
        }
        val m = v - c
        return rgb(((r1 + m) * 255).roundToInt(), ((g1 + m) * 255).roundToInt(), ((b1 + m) * 255).roundToInt())
    }
}
