package com.presetcam.domain.raw.superres

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The super-resolution test chart, drawn analytically in scene units (one unit = one photosite of
 * the lens under test): a 36-cycle Siemens star, a square tilted 5 degrees for slanted-edge MTF
 * (ISO 12233, 4.7:1 contrast), seven lines of small characters 2.5 to 7 photosites tall, and a flat
 * grey patch for invented texture. Everything is neutral grey, so any colour in a result is false.
 */
object ChartScene {
    const val WIDTH = 288
    const val HEIGHT = 208

    /** The fine raster's subdivisions per scene unit, and the margin around the chart it covers. */
    const val FINE = 8
    const val MARGIN = 16

    const val BACKGROUND = 0.45f

    // Siemens star.
    const val STAR_X = 68.0
    const val STAR_Y = 68.0
    const val STAR_R = 58.0
    const val STAR_CYCLES = 36
    const val STAR_DARK = 0.12f
    const val STAR_LIGHT = 0.72f

    // Slanted square on a light plate.
    const val SQUARE_X = 196.0
    const val SQUARE_Y = 62.0
    const val SQUARE_HALF = 34.0
    val SQUARE_ANGLE = 5.0 * PI / 180.0
    const val PLATE_HALF = 48.0
    const val EDGE_DARK = 0.15f
    const val EDGE_LIGHT = 0.70f

    // Flat patch (plain background).
    const val FLAT_X0 = 254
    const val FLAT_X1 = 280
    const val FLAT_Y0 = 20
    const val FLAT_Y1 = 104

    // Text.
    const val TEXT_PLATE_Y0 = 128.0
    const val TEXT_PLATE_Y1 = 200.0
    const val INK = 0.10f
    const val PAPER = 0.80f
    val TEXT_SIZES = doubleArrayOf(2.5, 3.0, 3.5, 4.0, 5.0, 6.0, 7.0)
    private val TEXT_TOPS = doubleArrayOf(132.0, 137.0, 143.0, 149.0, 156.0, 165.0, 175.0)
    const val TEXT_X0 = 18.0
    const val GLYPHS_PER_LINE = 12

    /** One character on the chart: which glyph, its top-left corner and height. */
    class Glyph(val index: Int, val x: Double, val y: Double, val height: Double) {
        val unit: Double get() = height / StrokeFont.ROWS
        val width: Double get() = unit * StrokeFont.COLUMNS
    }

    /** The characters, fixed (a seeded shuffle so each line holds look-alikes: 0 8 6 9, 1 7, E F, H U). */
    val glyphs: List<Glyph> = buildList {
        val random = java.util.Random(SEED)
        for ((line, size) in TEXT_SIZES.withIndex()) {
            val order = (0 until StrokeFont.GLYPHS.size).shuffled(random).take(GLYPHS_PER_LINE)
            for ((k, g) in order.withIndex()) add(Glyph(g, TEXT_X0 + k * size * ADVANCE, TEXT_TOPS[line], size))
        }
    }

    private const val SEED = 20261229L
    private const val ADVANCE = 1.15

    /** Scene radiance at (x, y) (0..1, linear). */
    fun radiance(x: Double, y: Double): Float {
        val sx = x - STAR_X
        val sy = y - STAR_Y
        val r2 = sx * sx + sy * sy
        if (r2 <= STAR_R * STAR_R) {
            val phi = atan2(sy, sx)
            return if (sin(STAR_CYCLES * phi) >= 0.0) STAR_LIGHT else STAR_DARK
        }
        val px = x - SQUARE_X
        val py = y - SQUARE_Y
        if (abs(px) <= PLATE_HALF && abs(py) <= PLATE_HALF) {
            val c = cos(SQUARE_ANGLE)
            val s = sin(SQUARE_ANGLE)
            val u = px * c + py * s
            val v = -px * s + py * c
            return if (abs(u) <= SQUARE_HALF && abs(v) <= SQUARE_HALF) EDGE_DARK else EDGE_LIGHT
        }
        if (y in TEXT_PLATE_Y0..TEXT_PLATE_Y1 && x in TEXT_X0 - 6.0..WIDTH - 10.0) return if (inGlyph(x, y)) INK else PAPER
        return BACKGROUND
    }

    private fun inGlyph(x: Double, y: Double): Boolean {
        for (g in glyphs) {
            val half = g.unit * StrokeFont.STROKE / 2
            if (x < g.x - half || x > g.x + g.width + half || y < g.y - half || y > g.y + g.height + half) continue
            if (StrokeFont.covers(g.index, (x - g.x) / g.unit, (y - g.y) / g.unit)) return true
        }
        return false
    }

    /**
     * The chart rasterised at [FINE] cells per unit (4 samples per cell), with [MARGIN] units of
     * background around it, then blurred by the lens's Gaussian PSF of [psfSigma] units: what the
     * light on the sensor looks like before the photosites integrate it.
     */
    class Optics(val psfSigma: Double) {
        val fw = (WIDTH + 2 * MARGIN) * FINE
        val fh = (HEIGHT + 2 * MARGIN) * FINE

        /** Summed-area table of the blurred light, (fw + 1) x (fh + 1). */
        private val sat: DoubleArray

        init {
            val base = Raster.base()
            val blurred = gaussian(base, fw, fh, psfSigma * FINE)
            sat = DoubleArray((fw + 1) * (fh + 1))
            for (y in 0 until fh) {
                var row = 0.0
                for (x in 0 until fw) {
                    row += blurred[y * fw + x]
                    sat[(y + 1) * (fw + 1) + x + 1] = sat[y * (fw + 1) + x + 1] + row
                }
            }
        }

        private fun satAt(fx: Double, fy: Double): Double {
            val x = fx.coerceIn(0.0, fw.toDouble())
            val y = fy.coerceIn(0.0, fh.toDouble())
            val x0 = min(fw - 1, floor(x).toInt())
            val y0 = min(fh - 1, floor(y).toInt())
            val tx = x - x0
            val ty = y - y0
            val w = fw + 1
            val a = sat[y0 * w + x0]
            val b = sat[y0 * w + x0 + 1]
            val c = sat[(y0 + 1) * w + x0]
            val d = sat[(y0 + 1) * w + x0 + 1]
            return (a * (1 - tx) + b * tx) * (1 - ty) + (c * (1 - tx) + d * tx) * ty
        }

        /** Mean light over the square box of side [size] units centred at scene (x, y): one photosite's integral. */
        fun box(x: Double, y: Double, size: Double): Double {
            val h = size / 2
            val x0 = (x - h + MARGIN) * FINE
            val x1 = (x + h + MARGIN) * FINE
            val y0 = (y - h + MARGIN) * FINE
            val y1 = (y + h + MARGIN) * FINE
            val sum = satAt(x1, y1) - satAt(x0, y1) - satAt(x1, y0) + satAt(x0, y0)
            return sum / ((x1 - x0) * (y1 - y0))
        }
    }

    /** The unblurred chart raster, made once for every lens. */
    private object Raster {
        private var cached: FloatArray? = null

        @Synchronized
        fun base(): FloatArray {
            cached?.let { return it }
            val fw = (WIDTH + 2 * MARGIN) * FINE
            val fh = (HEIGHT + 2 * MARGIN) * FINE
            val out = FloatArray(fw * fh)
            for (y in 0 until fh) for (x in 0 until fw) {
                var s = 0f
                for (j in 0..1) for (i in 0..1) {
                    s += radiance((x + 0.25 + 0.5 * i) / FINE - MARGIN, (y + 0.25 + 0.5 * j) / FINE - MARGIN)
                }
                out[y * fw + x] = s / 4f
            }
            cached = out
            return out
        }
    }

    /** Separable Gaussian, edges clamped. */
    fun gaussian(src: FloatArray, w: Int, h: Int, sigma: Double): FloatArray {
        if (sigma < 0.1) return src.copyOf()
        val r = max(1, (3.5 * sigma).toInt())
        val taps = DoubleArray(2 * r + 1) { exp(-((it - r) * (it - r)) / (2 * sigma * sigma)) }
        val sum = taps.sum()
        val tmp = FloatArray(src.size)
        for (y in 0 until h) for (x in 0 until w) {
            var a = 0.0
            for (t in taps.indices) a += taps[t] * src[y * w + min(w - 1, max(0, x + t - r))]
            tmp[y * w + x] = (a / sum).toFloat()
        }
        val out = FloatArray(src.size)
        for (y in 0 until h) for (x in 0 until w) {
            var a = 0.0
            for (t in taps.indices) a += taps[t] * tmp[min(h - 1, max(0, y + t - r)) * w + x]
            out[y * w + x] = (a / sum).toFloat()
        }
        return out
    }

    /** Distance from a point to a segment. */
    fun segmentDistance(px: Double, py: Double, ax: Double, ay: Double, bx: Double, by: Double): Double {
        val vx = bx - ax
        val vy = by - ay
        val len2 = vx * vx + vy * vy
        val t = if (len2 == 0.0) 0.0 else (((px - ax) * vx + (py - ay) * vy) / len2).coerceIn(0.0, 1.0)
        val dx = px - (ax + t * vx)
        val dy = py - (ay + t * vy)
        return sqrt(dx * dx + dy * dy)
    }
}

/** A line font on a 4 x 6 grid: digits and letters that differ only by one short stroke (8/0/6/9, E/F, H/U, 1/7). */
object StrokeFont {
    const val COLUMNS = 4.0
    const val ROWS = 6.0
    const val STROKE = 0.9

    private fun p(vararg xy: Int): List<Pair<Double, Double>> = xy.toList().chunked(2).map { it[0].toDouble() to it[1].toDouble() }

    val GLYPHS: List<List<List<Pair<Double, Double>>>> = listOf(
        listOf(p(0, 0, 4, 0, 4, 6, 0, 6, 0, 0)), // 0
        listOf(p(2, 0, 2, 6), p(1, 1, 2, 0), p(1, 6, 3, 6)), // 1
        listOf(p(0, 0, 4, 0, 4, 3, 0, 3, 0, 6, 4, 6)), // 2
        listOf(p(0, 0, 4, 0, 4, 6, 0, 6), p(1, 3, 4, 3)), // 3
        listOf(p(0, 0, 0, 3, 4, 3), p(3, 0, 3, 6)), // 4
        listOf(p(4, 0, 0, 0, 0, 3, 4, 3, 4, 6, 0, 6)), // 5
        listOf(p(4, 0, 0, 0, 0, 6, 4, 6, 4, 3, 0, 3)), // 6
        listOf(p(0, 0, 4, 0, 1, 6)), // 7
        listOf(p(0, 0, 4, 0, 4, 6, 0, 6, 0, 0), p(0, 3, 4, 3)), // 8
        listOf(p(4, 3, 0, 3, 0, 0, 4, 0, 4, 6, 0, 6)), // 9
        listOf(p(4, 0, 0, 0, 0, 6, 4, 6), p(0, 3, 3, 3)), // E
        listOf(p(4, 0, 0, 0, 0, 6), p(0, 3, 3, 3)), // F
        listOf(p(0, 0, 0, 6), p(4, 0, 4, 6), p(0, 3, 4, 3)), // H
        listOf(p(0, 0, 0, 6, 4, 6)), // L
        listOf(p(0, 6, 0, 0, 4, 0, 4, 3, 0, 3)), // P
        listOf(p(0, 0, 0, 6, 4, 6, 4, 0)), // U
    )
    const val NAMES = "0123456789EFHLPU"

    /** Whether glyph [g] covers grid point (u, v) (grid units). */
    fun covers(g: Int, u: Double, v: Double): Boolean {
        for (line in GLYPHS[g]) for (k in 0 until line.size - 1) {
            val (ax, ay) = line[k]
            val (bx, by) = line[k + 1]
            if (ChartScene.segmentDistance(u, v, ax, ay, bx, by) <= STROKE / 2) return true
        }
        return false
    }
}
