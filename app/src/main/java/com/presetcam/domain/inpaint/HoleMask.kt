package com.presetcam.domain.inpaint

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Which pixels are to be replaced. `true` is a hole pixel (the object or blemish to remove),
 * `false` is a known pixel the fill may copy from.
 */
class HoleMask(val width: Int, val height: Int, val hole: BooleanArray = BooleanArray(width * height)) {
    init {
        require(width > 0 && height > 0) { "Mask must not be empty" }
        require(hole.size == width * height) { "Mask size mismatch" }
    }

    operator fun get(x: Int, y: Int): Boolean = hole[y * width + x]

    operator fun set(x: Int, y: Int, value: Boolean) {
        hole[y * width + x] = value
    }

    fun copy(): HoleMask = HoleMask(width, height, hole.copyOf())

    val holeCount: Int get() = hole.count { it }

    val isEmpty: Boolean get() = hole.none { it }

    /** Smallest rectangle holding every hole pixel, or null when there is none. */
    fun bounds(): IntRect? {
        var l = width
        var t = height
        var r = -1
        var b = -1
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                if (hole[row + x]) {
                    if (x < l) l = x
                    if (x > r) r = x
                    if (y < t) t = y
                    if (y > b) b = y
                }
            }
        }
        return if (r < 0) null else IntRect(l, t, r + 1, b + 1)
    }

    fun crop(rect: IntRect): HoleMask {
        val out = HoleMask(rect.width, rect.height)
        for (y in 0 until rect.height) System.arraycopy(hole, (rect.top + y) * width + rect.left, out.hole, y * rect.width, rect.width)
        return out
    }

    /**
     * Grows the hole by [radius] pixels (Euclidean, so a dot grows into a disc, not a square).
     * Brush strokes are dilated a little before filling so the object's anti-aliased edge and
     * its soft shadow line go too.
     */
    fun dilated(radius: Float): HoleMask {
        if (radius <= 0f) return copy()
        val dist = distanceToHole()
        return HoleMask(width, height, BooleanArray(hole.size) { dist[it] <= radius })
    }

    /** Euclidean distance from each pixel to the nearest hole pixel (0 inside the hole). */
    fun distanceToHole(): FloatArray = DistanceTransform.euclidean(width, height) { hole[it] }

    /** Euclidean distance from each pixel to the nearest known pixel (0 outside the hole). */
    fun distanceToKnown(): FloatArray = DistanceTransform.euclidean(width, height) { !hole[it] }

    /**
     * Shrinks the image by an integer [factor]. A coarse pixel is a hole when any fine pixel it
     * covers is one, so a coarse level never copies from half-object pixels.
     */
    fun downsample(factor: Int): HoleMask {
        if (factor <= 1) return copy()
        val w = (width + factor - 1) / factor
        val h = (height + factor - 1) / factor
        val out = HoleMask(w, h)
        for (y in 0 until height) {
            val row = y * width
            val orow = (y / factor) * w
            for (x in 0 until width) if (hole[row + x]) out.hole[orow + x / factor] = true
        }
        return out
    }

    /**
     * Alpha for compositing a fill over the photo: 1 inside the hole, falling smoothly to 0 over
     * [feather] pixels outside it, so there is no visible seam line.
     */
    fun featherAlpha(feather: Float): FloatArray {
        if (feather <= 0f) return FloatArray(hole.size) { if (hole[it]) 1f else 0f }
        val dist = distanceToHole()
        return FloatArray(hole.size) { i ->
            val d = dist[i]
            when {
                d <= 0f -> 1f
                d >= feather -> 0f
                else -> {
                    val t = d / feather
                    1f - t * t * (3f - 2f * t)
                }
            }
        }
    }

    companion object {
        /** A mask from a soft 0..1 brush plane: pixels at or above [threshold] are holes. */
        fun fromAlpha(width: Int, height: Int, alpha: FloatArray, threshold: Float = 0.5f): HoleMask {
            require(alpha.size == width * height) { "Alpha size mismatch" }
            return HoleMask(width, height, BooleanArray(alpha.size) { alpha[it] >= threshold })
        }

        /** A filled disc, for tests and for tap-to-heal spots. */
        fun disc(width: Int, height: Int, cx: Float, cy: Float, radius: Float): HoleMask {
            val m = HoleMask(width, height)
            val r2 = radius * radius
            for (y in 0 until height) for (x in 0 until width) {
                val dx = x - cx
                val dy = y - cy
                if (dx * dx + dy * dy <= r2) m[x, y] = true
            }
            return m
        }
    }
}

/** Exact Euclidean distance transform (Felzenszwalb and Huttenlocher), O(pixels). */
internal object DistanceTransform {
    private const val INF = 1e20

    fun euclidean(width: Int, height: Int, isSeed: (Int) -> Boolean): FloatArray {
        val f = DoubleArray(width * height) { if (isSeed(it)) 0.0 else INF }
        val n = max(width, height)
        val col = DoubleArray(n)
        val out = DoubleArray(n)
        val v = IntArray(n)
        val z = DoubleArray(n + 1)
        for (x in 0 until width) {
            for (y in 0 until height) col[y] = f[y * width + x]
            transform1d(col, height, out, v, z)
            for (y in 0 until height) f[y * width + x] = out[y]
        }
        for (y in 0 until height) {
            System.arraycopy(f, y * width, col, 0, width)
            transform1d(col, width, out, v, z)
            System.arraycopy(out, 0, f, y * width, width)
        }
        return FloatArray(f.size) { if (f[it] >= INF * 0.5) Float.MAX_VALUE else sqrt(f[it]).toFloat() }
    }

    private fun transform1d(f: DoubleArray, n: Int, d: DoubleArray, v: IntArray, z: DoubleArray) {
        var k = 0
        v[0] = 0
        z[0] = -Double.MAX_VALUE
        z[1] = Double.MAX_VALUE
        for (q in 1 until n) {
            val fq = f[q] + q.toDouble() * q
            var p = v[k]
            var s = (fq - (f[p] + p.toDouble() * p)) / (2.0 * (q - p))
            while (s <= z[k]) {
                k--
                p = v[k]
                s = (fq - (f[p] + p.toDouble() * p)) / (2.0 * (q - p))
            }
            k++
            v[k] = q
            z[k] = s
            z[k + 1] = Double.MAX_VALUE
        }
        k = 0
        for (q in 0 until n) {
            while (z[k + 1] < q) k++
            val dq = (q - v[k]).toDouble()
            d[q] = dq * dq + f[v[k]]
        }
    }
}

/** Small numeric helpers shared by the fill and the blur. */
internal object InpaintMath {
    fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun gaussian(d2: Float, sigma2: Float): Float = exp(-d2 / (2f * sigma2))

    fun clampInt(v: Int, lo: Int, hi: Int): Int = min(hi, max(lo, v))
}
