package com.presetcam.domain.look

import kotlin.math.sqrt

/**
 * A smooth tone curve through control points that never bends backwards (monotone cubic
 * Hermite, Fritsch–Carlson), so a look's curve can't make a brighter input come out darker.
 * Inputs outside the first and last point are clamped.
 */
class MonotoneCurve(points: List<Pair<Float, Float>>) {
    private val xs: DoubleArray
    private val ys: DoubleArray
    private val ms: DoubleArray

    init {
        require(points.size >= 2) { "A curve needs at least 2 points" }
        val sorted = points.sortedBy { it.first }
        xs = DoubleArray(sorted.size) { sorted[it].first.toDouble() }
        ys = DoubleArray(sorted.size) { sorted[it].second.toDouble() }
        val n = xs.size
        val d = DoubleArray(n - 1) { (ys[it + 1] - ys[it]) / (xs[it + 1] - xs[it]) }
        ms = DoubleArray(n)
        ms[0] = d[0]
        ms[n - 1] = d[n - 2]
        for (i in 1 until n - 1) ms[i] = if (d[i - 1] * d[i] <= 0.0) 0.0 else (d[i - 1] + d[i]) / 2.0
        for (i in 0 until n - 1) {
            if (d[i] == 0.0) {
                ms[i] = 0.0
                ms[i + 1] = 0.0
            } else {
                val a = ms[i] / d[i]
                val b = ms[i + 1] / d[i]
                val s = a * a + b * b
                if (s > 9.0) {
                    val t = 3.0 / sqrt(s)
                    ms[i] = t * a * d[i]
                    ms[i + 1] = t * b * d[i]
                }
            }
        }
    }

    operator fun invoke(value: Double): Double {
        val v = value.coerceIn(xs.first(), xs.last())
        var i = 0
        while (i < xs.size - 2 && v >= xs[i + 1]) i++
        val h = xs[i + 1] - xs[i]
        val t = (v - xs[i]) / h
        val t2 = t * t
        val t3 = t2 * t
        return (2 * t3 - 3 * t2 + 1) * ys[i] + (t3 - 2 * t2 + t) * h * ms[i] +
            (-2 * t3 + 3 * t2) * ys[i + 1] + (t3 - t2) * h * ms[i + 1]
    }

    /** True when the curve is the straight line from (0,0) to (1,1). */
    val isIdentity: Boolean
        get() = xs.indices.all { kotlin.math.abs(xs[it] - ys[it]) < 1e-6 } && xs.first() == 0.0 && xs.last() == 1.0 &&
            ms.all { kotlin.math.abs(it - 1.0) < 1e-6 }

    companion object {
        val IDENTITY_POINTS: List<Pair<Float, Float>> = listOf(0f to 0f, 1f to 1f)
    }
}
