package com.presetcam.domain.presetimport

import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

/**
 * Lightroom's parametric curve: four regions moved by -100 to +100, with three movable splits
 * (0 to 100) between them.
 */
@Serializable
data class ParametricCurve(
    val shadows: Float = 0f,
    val darks: Float = 0f,
    val lights: Float = 0f,
    val highlights: Float = 0f,
    val shadowSplit: Float = DEFAULT_SHADOW_SPLIT,
    val midtoneSplit: Float = DEFAULT_MIDTONE_SPLIT,
    val highlightSplit: Float = DEFAULT_HIGHLIGHT_SPLIT,
) {
    val isIdentity: Boolean get() = shadows == 0f && darks == 0f && lights == 0f && highlights == 0f

    /**
     * The curve as anchor points on 0 to 1. Adobe hasn't published its parametric curve, so this
     * is an approximation: each region's centre moves up or down by at most [MAX_SHIFT] (less near
     * black and white, so the ends stay put), and a monotone spline joins the anchors.
     */
    fun anchors(): List<Pair<Float, Float>> {
        val s1 = (shadowSplit / 100f).coerceIn(0.05f, 0.9f)
        val s2 = (midtoneSplit / 100f).coerceIn(s1 + 0.02f, 0.95f)
        val s3 = (highlightSplit / 100f).coerceIn(s2 + 0.02f, 0.98f)
        val centres = floatArrayOf(s1 / 2f, (s1 + s2) / 2f, (s2 + s3) / 2f, (s3 + 1f) / 2f)
        val amounts = floatArrayOf(shadows, darks, lights, highlights)
        val points = ArrayList<Pair<Float, Float>>(6)
        points.add(0f to 0f)
        for (i in 0 until 4) {
            val c = centres[i]
            val room = minOf(c, 1f - c) * EDGE_ROOM
            val shift = (amounts[i] / 100f).coerceIn(-1f, 1f) * minOf(MAX_SHIFT, room)
            points.add(c to (c + shift).coerceIn(0f, 1f))
        }
        points.add(1f to 1f)
        return points
    }

    fun evaluate(x: Float): Float = if (isIdentity) x else monotoneSpline(anchors(), x)

    companion object {
        const val DEFAULT_SHADOW_SPLIT: Float = 25f
        const val DEFAULT_MIDTONE_SPLIT: Float = 50f
        const val DEFAULT_HIGHLIGHT_SPLIT: Float = 75f
        const val MAX_SHIFT: Float = 0.12f
        const val EDGE_ROOM: Float = 0.45f
    }
}

/** A Lightroom point curve on the 0 to 255 scale; an empty list is the straight line. */
@Serializable
data class PointCurve(val points: List<CurvePoint> = emptyList()) {
    val isIdentity: Boolean get() = points.size < 2 || points.all { abs(it.x - it.y) < 0.5f } && points.first().x <= 0.5f && points.last().x >= 254.5f

    /**
     * The curve at [x] (0 to 1). Lightroom draws point curves as a smooth cubic spline through
     * the points (as Photoshop's Curves does), flat beyond the first and last point.
     */
    fun evaluate(x: Float): Float {
        if (isIdentity) return x
        val pts = points.map { it.x / 255f to it.y / 255f }
        return naturalSpline(pts, x).coerceIn(0f, 1f)
    }
}

/**
 * Every curve of a Lightroom preset: the parametric curve, then the master point curve, then the
 * red, green and blue point curves, applied in that order as Lightroom does.
 */
@Serializable
data class ImportedToneCurve(
    val parametric: ParametricCurve = ParametricCurve(),
    val master: PointCurve = PointCurve(),
    val red: PointCurve = PointCurve(),
    val green: PointCurve = PointCurve(),
    val blue: PointCurve = PointCurve(),
) {
    val isIdentity: Boolean get() = parametric.isIdentity && master.isIdentity && red.isIdentity && green.isIdentity && blue.isIdentity

    /** One channel through the whole chain; [channel] is the channel's own point curve. */
    fun evaluate(x: Float, channel: PointCurve): Float = channel.evaluate(master.evaluate(parametric.evaluate(x.coerceIn(0f, 1f))))

    /** The curves baked into lookup tables of [size] entries per channel, for the GPU or the CPU. */
    fun bake(size: Int = ToneCurveLut.DEFAULT_SIZE): ToneCurveLut {
        require(size in 2..ToneCurveLut.MAX_SIZE) { "LUT size $size out of range" }
        fun table(channel: PointCurve) = FloatArray(size) { evaluate(it / (size - 1f), channel) }
        return ToneCurveLut(table(red), table(green), table(blue))
    }

    companion object {
        val IDENTITY: ImportedToneCurve = ImportedToneCurve()
    }
}

/**
 * The tone curves as one lookup table per channel, on display-referred (sRGB encoded) values
 * from 0 to 1, as Lightroom's curves work.
 */
class ToneCurveLut(val red: FloatArray, val green: FloatArray, val blue: FloatArray) {
    init {
        require(red.size == green.size && green.size == blue.size && red.size >= 2) { "Channels must share one size" }
    }

    val size: Int get() = red.size

    fun r(x: Float): Float = sample(red, x)
    fun g(x: Float): Float = sample(green, x)
    fun b(x: Float): Float = sample(blue, x)

    private fun sample(t: FloatArray, x: Float): Float {
        val f = x.coerceIn(0f, 1f) * (t.size - 1)
        val i = f.toInt().coerceAtMost(t.size - 2)
        val w = f - i
        return t[i] + (t[i + 1] - t[i]) * w
    }

    companion object {
        const val DEFAULT_SIZE: Int = 256
        const val MAX_SIZE: Int = 4096
    }
}

/**
 * A natural cubic spline through [pts] (sorted by x, 0 to 1), held flat outside the first and
 * last points. Two points give a straight line.
 */
internal fun naturalSpline(pts: List<Pair<Float, Float>>, x: Float): Float {
    val n = pts.size
    if (n == 0) return x
    if (n == 1) return pts[0].second
    if (x <= pts[0].first) return pts[0].second
    if (x >= pts[n - 1].first) return pts[n - 1].second
    val xs = DoubleArray(n) { pts[it].first.toDouble() }
    val ys = DoubleArray(n) { pts[it].second.toDouble() }
    val m = DoubleArray(n) // second derivatives; natural ends are 0
    if (n > 2) {
        val c = DoubleArray(n)
        val d = DoubleArray(n)
        for (i in 1 until n - 1) {
            val h0 = xs[i] - xs[i - 1]
            val h1 = xs[i + 1] - xs[i]
            val a = h0 / 6.0
            val b = (h0 + h1) / 3.0
            val cc = h1 / 6.0
            val r = (ys[i + 1] - ys[i]) / h1 - (ys[i] - ys[i - 1]) / h0
            val denom = b - a * c[i - 1]
            c[i] = cc / denom
            d[i] = (r - a * d[i - 1]) / denom
        }
        for (i in n - 2 downTo 1) m[i] = d[i] - c[i] * m[i + 1]
    }
    var k = 0
    while (k < n - 2 && x > xs[k + 1]) k++
    val h = xs[k + 1] - xs[k]
    val t = (x - xs[k]) / h
    val a = 1.0 - t
    val y = a * ys[k] + t * ys[k + 1] + ((a * a * a - a) * m[k] + (t * t * t - t) * m[k + 1]) * h * h / 6.0
    return y.toFloat()
}

/**
 * A monotone cubic (Fritsch and Carlson) through [pts]: smooth, and it never overshoots, so a
 * rising set of anchors gives a rising curve.
 */
internal fun monotoneSpline(pts: List<Pair<Float, Float>>, x: Float): Float {
    val n = pts.size
    if (n < 2) return x
    if (x <= pts[0].first) return pts[0].second
    if (x >= pts[n - 1].first) return pts[n - 1].second
    val dx = FloatArray(n - 1) { pts[it + 1].first - pts[it].first }
    val slope = FloatArray(n - 1) { (pts[it + 1].second - pts[it].second) / dx[it] }
    val tangent = FloatArray(n)
    tangent[0] = slope[0]
    tangent[n - 1] = slope[n - 2]
    for (i in 1 until n - 1) tangent[i] = if (slope[i - 1] * slope[i] <= 0f) 0f else (slope[i - 1] + slope[i]) / 2f
    for (i in 0 until n - 1) {
        if (slope[i] == 0f) {
            tangent[i] = 0f
            tangent[i + 1] = 0f
        } else {
            val a = tangent[i] / slope[i]
            val b = tangent[i + 1] / slope[i]
            val s = a * a + b * b
            if (s > 9f) {
                val tau = 3f / sqrt(s)
                tangent[i] = tau * a * slope[i]
                tangent[i + 1] = tau * b * slope[i]
            }
        }
    }
    var k = 0
    while (k < n - 2 && x > pts[k + 1].first) k++
    val h = dx[k]
    val t = (x - pts[k].first) / h
    val t2 = t * t
    val t3 = t2 * t
    return (2 * t3 - 3 * t2 + 1) * pts[k].second + (t3 - 2 * t2 + t) * h * tangent[k] +
        (-2 * t3 + 3 * t2) * pts[k + 1].second + (t3 - t2) * h * tangent[k + 1]
}
