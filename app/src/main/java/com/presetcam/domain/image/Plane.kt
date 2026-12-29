package com.presetcam.domain.image

import com.presetcam.domain.retouch.Pt
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** One channel of an image (or a mask), values usually 0..1, row-major. */
class Plane(val width: Int, val height: Int, val values: FloatArray = FloatArray(width * height)) {
    init {
        require(width > 0 && height > 0) { "Plane must not be empty" }
        require(values.size == width * height) { "Plane size mismatch" }
    }

    val size: Int get() = values.size

    operator fun get(x: Int, y: Int): Float = values[y * width + x]

    fun copy(): Plane = Plane(width, height, values.copyOf())

    /** Bilinear sample at a fractional position, clamped to the edges. */
    fun sample(x: Float, y: Float): Float {
        val cx = x.coerceIn(0f, (width - 1).toFloat())
        val cy = y.coerceIn(0f, (height - 1).toFloat())
        val x0 = floor(cx).toInt()
        val y0 = floor(cy).toInt()
        val x1 = min(x0 + 1, width - 1)
        val y1 = min(y0 + 1, height - 1)
        val fx = cx - x0
        val fy = cy - y0
        val top = values[y0 * width + x0] * (1f - fx) + values[y0 * width + x1] * fx
        val bottom = values[y1 * width + x0] * (1f - fx) + values[y1 * width + x1] * fx
        return top * (1f - fy) + bottom * fy
    }
}

/**
 * A fast guided filter's smoothed coefficients at low resolution, for an output of [width] x
 * [height]. [at] samples them bilinearly (pixel centres aligned, as [Raster.upsample]) for one pixel.
 */
class GuidedCoefficients(private val meanA: Plane, private val meanB: Plane, val width: Int, val height: Int) {
    private val sx = meanA.width.toFloat() / width
    private val sy = meanA.height.toFloat() / height

    /** The filtered value of full-resolution pixel ([x], [y]) whose guide (input) value is [input]. */
    fun at(x: Int, y: Int, input: Float): Float {
        val fx = (x + 0.5f) * sx - 0.5f
        val fy = (y + 0.5f) * sy - 0.5f
        return meanA.sample(fx, fy) * input + meanB.sample(fx, fy)
    }
}

/** Fast O(1)-per-pixel filters on [Plane]s. All are edge-clamped and never allocate per pixel. */
object Raster {
    /** Windows this short are quicker scanned directly than through the queue. */
    private const val SHORT_MIN_RADIUS = 4

    /** Mean over a (2r+1)² square, edge-clamped. Two separable running-sum passes. */
    fun boxBlur(src: Plane, radius: Int): Plane {
        if (radius <= 0) return src.copy()
        val w = src.width
        val h = src.height
        val tmp = FloatArray(src.size)
        val out = FloatArray(src.size)
        val norm = 1f / (2 * radius + 1)
        val s = src.values
        for (y in 0 until h) {
            val row = y * w
            var sum = 0f
            for (i in -radius..radius) sum += s[row + i.coerceIn(0, w - 1)]
            for (x in 0 until w) {
                tmp[row + x] = sum * norm
                val add = min(x + radius + 1, w - 1)
                val remove = max(x - radius, 0)
                sum += s[row + add] - s[row + remove]
            }
        }
        // Vertical pass row by row with one running sum per column: the same sums as walking each
        // column, but memory is read in order, which is several times faster on large planes.
        val sum = FloatArray(w)
        for (i in -radius..radius) {
            val r = i.coerceIn(0, h - 1) * w
            for (x in 0 until w) sum[x] += tmp[r + x]
        }
        for (y in 0 until h) {
            val row = y * w
            val add = min(y + radius + 1, h - 1) * w
            val remove = max(y - radius, 0) * w
            for (x in 0 until w) {
                out[row + x] = sum[x] * norm
                sum[x] += tmp[add + x] - tmp[remove + x]
            }
        }
        return Plane(w, h, out)
    }

    /** Two box passes: close to a Gaussian, without the box's square artefacts. */
    /** Minimum over a (2r+1) square, separable: shrinks bright regions by [radius] pixels. */
    fun minFilter(src: Plane, radius: Int): Plane {
        if (radius <= 0) return src.copy()
        val w = src.width
        val h = src.height
        if (radius <= SHORT_MIN_RADIUS) return shortMin(src, radius)
        val tmp = FloatArray(w * h)
        // A running minimum per row and per column (a monotone queue of candidate positions), so
        // the cost no longer grows with [radius]: each value enters and leaves the queue once. The
        // same values as the minimum over each clamped window, -0 before +0 as in [minOf].
        val queue = IntArray(max(w, h))
        for (y in 0 until h) runningMin(src.values, y * w, 1, w, radius, tmp, queue)
        val out = FloatArray(w * h)
        for (x in 0 until w) runningMin(tmp, x, w, h, radius, out, queue)
        return Plane(w, h, out)
    }

    /**
     * The [k]-th smallest of the first [n] values of [v] (0-based), what `v.copyOf(n).sorted()[k]`
     * gives: Hoare's selection with a median-of-three pivot, reordering [v] in place.
     */
    fun kth(v: FloatArray, n: Int, k: Int): Float {
        require(k in 0 until n) { "k must be within the values" }
        var lo = 0
        var hi = n - 1
        while (hi > lo) {
            val mid = (lo + hi) ushr 1
            if (v[mid] < v[lo]) swap(v, mid, lo)
            if (v[hi] < v[lo]) swap(v, hi, lo)
            if (v[hi] < v[mid]) swap(v, hi, mid)
            val pivot = v[mid]
            var i = lo
            var j = hi
            while (i <= j) {
                while (v[i] < pivot) i++
                while (v[j] > pivot) j--
                if (i <= j) {
                    swap(v, i, j)
                    i++
                    j--
                }
            }
            when {
                k <= j -> hi = j
                k >= i -> lo = i
                else -> return v[k]
            }
        }
        return v[k]
    }

    private fun swap(v: FloatArray, a: Int, b: Int) {
        val t = v[a]
        v[a] = v[b]
        v[b] = t
    }

    private fun shortMin(src: Plane, radius: Int): Plane {
        val w = src.width
        val h = src.height
        val tmp = FloatArray(w * h)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var m = Float.MAX_VALUE
                for (k in maxOf(0, x - radius)..minOf(w - 1, x + radius)) m = minOf(m, src.values[row + k])
                tmp[row + x] = m
            }
        }
        val out = FloatArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var m = Float.MAX_VALUE
                for (k in maxOf(0, y - radius)..minOf(h - 1, y + radius)) m = minOf(m, tmp[k * w + x])
                out[y * w + x] = m
            }
        }
        return Plane(w, h, out)
    }

    /**
     * Writes into [out] the minimum of [v] over the window [i − radius, i + radius] (clamped to
     * the line) for each of the [n] values of the line that starts at [start] with [stride].
     */
    private fun runningMin(v: FloatArray, start: Int, stride: Int, n: Int, radius: Int, out: FloatArray, queue: IntArray) {
        var head = 0
        var tail = 0
        var next = 0
        for (i in 0 until n) {
            val last = min(n - 1, i + radius)
            while (next <= last) {
                val value = v[start + next * stride]
                while (tail > head && v[start + queue[tail - 1] * stride].compareTo(value) >= 0) tail--
                queue[tail++] = next
                next++
            }
            while (queue[head] < i - radius) head++
            out[start + i * stride] = v[start + queue[head] * stride]
        }
    }

    /** Maximum over a (2r+1) square. */
    fun maxFilter(src: Plane, radius: Int): Plane {
        val negated = Plane(src.width, src.height, FloatArray(src.size) { -src.values[it] })
        val min = minFilter(negated, radius)
        return Plane(src.width, src.height, FloatArray(src.size) { -min.values[it] })
    }

    fun softBlur(src: Plane, radius: Int): Plane = boxBlur(boxBlur(src, radius), radius)

    /** Area-average downscale by an integer [factor]. */
    fun downsample(src: Plane, factor: Int): Plane {
        if (factor <= 1) return src.copy()
        return downsampleOf(src.width, src.height, factor) { src.values[it] }
    }

    /**
     * Area-average downscale by an integer [factor] of a [width] x [height] image whose pixel `i`
     * (row-major) is [value]`(i)`. Lets a caller downscale a derived channel (e.g. luma of three colour
     * planes) without building it at full resolution first. Same result as [downsample].
     */
    inline fun downsampleOf(width: Int, height: Int, factor: Int, value: (Int) -> Float): Plane {
        if (factor <= 1) return Plane(width, height, FloatArray(width * height) { value(it) })
        val w = max(1, width / factor)
        val h = max(1, height / factor)
        val out = FloatArray(w * h)
        val norm = 1f / (factor * factor)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var sum = 0f
                for (dy in 0 until factor) {
                    val row = min(y * factor + dy, height - 1) * width
                    for (dx in 0 until factor) sum += value(row + min(x * factor + dx, width - 1))
                }
                out[y * w + x] = sum * norm
            }
        }
        return Plane(w, h, out)
    }

    /** Bilinear upscale of [src] to [width] x [height] (pixel centres aligned). */
    fun upsample(src: Plane, width: Int, height: Int): Plane {
        if (src.width == width && src.height == height) return src.copy()
        val out = FloatArray(width * height)
        val sx = src.width.toFloat() / width
        val sy = src.height.toFloat() / height
        // Same arithmetic as [Plane.sample] per pixel, with the column taps worked out once
        // instead of per row (52 → about 10 ms on 3 MP).
        val sw = src.width
        val v = src.values
        val x0s = IntArray(width)
        val x1s = IntArray(width)
        val fxs = FloatArray(width)
        for (x in 0 until width) {
            val cx = ((x + 0.5f) * sx - 0.5f).coerceIn(0f, (sw - 1).toFloat())
            val x0 = floor(cx).toInt()
            x0s[x] = x0
            x1s[x] = min(x0 + 1, sw - 1)
            fxs[x] = cx - x0
        }
        for (y in 0 until height) {
            val cy = ((y + 0.5f) * sy - 0.5f).coerceIn(0f, (src.height - 1).toFloat())
            val y0 = floor(cy).toInt()
            val r0 = y0 * sw
            val r1 = min(y0 + 1, src.height - 1) * sw
            val fy = cy - y0
            val row = y * width
            for (x in 0 until width) {
                val fx = fxs[x]
                val top = v[r0 + x0s[x]] * (1f - fx) + v[r0 + x1s[x]] * fx
                val bottom = v[r1 + x0s[x]] * (1f - fx) + v[r1 + x1s[x]] * fx
                out[row + x] = top * (1f - fy) + bottom * fy
            }
        }
        return Plane(width, height, out)
    }

    /**
     * Self-guided filter (He, Sun and Tang), run at 1/[factor] resolution with the linear
     * coefficients upsampled (He and Sun's "fast guided filter"). Flattens variation smaller than
     * [radius] whose variance is below [eps], keeps strong edges.
     */
    fun guidedFilter(input: Plane, radius: Int, eps: Float, factor: Int): Plane {
        val c = guidedCoefficients(downsample(input, factor), radius, eps, factor, input.width, input.height)
        val out = FloatArray(input.size)
        val w = input.width
        for (y in 0 until input.height) {
            val row = y * w
            for (x in 0 until w) out[row + x] = c.at(x, y, input.values[row + x])
        }
        return Plane(input.width, input.height, out)
    }

    /**
     * The guided filter's linear coefficients, computed on [small] (the input downscaled by [factor])
     * and kept at that size. [GuidedCoefficients.at] evaluates the filter for one full-resolution pixel
     * with exactly the numbers [guidedFilter] gives, so a caller can stream the result row by row
     * instead of holding three extra full-resolution planes (12.5 MP: 150 MB).
     */
    fun guidedCoefficients(small: Plane, radius: Int, eps: Float, factor: Int, width: Int, height: Int): GuidedCoefficients {
        val r = max(1, radius / max(1, factor))
        val mean = boxBlur(small, r)
        val sq = Plane(small.width, small.height, FloatArray(small.size) { small.values[it] * small.values[it] })
        val meanSq = boxBlur(sq, r)
        val a = FloatArray(small.size)
        val b = FloatArray(small.size)
        for (i in 0 until small.size) {
            val m = mean.values[i]
            val variance = max(0f, meanSq.values[i] - m * m)
            val ai = variance / (variance + eps)
            a[i] = ai
            b[i] = m - ai * m
        }
        return GuidedCoefficients(
            boxBlur(Plane(small.width, small.height, a), r),
            boxBlur(Plane(small.width, small.height, b), r),
            width,
            height,
        )
    }

    /**
     * Fills [polygon] (even-odd rule, sampled at pixel centres) into [mask] with [value]. Uses
     * max for positive values and replaces for 0, so outlines can be added and cut out.
     */
    fun fillPolygon(mask: Plane, polygon: List<Pt>, value: Float) {
        if (polygon.size < 3) return
        val top = max(0, floor(polygon.minOf { it.y }).toInt())
        val bottom = min(mask.height - 1, ceil(polygon.maxOf { it.y }).toInt())
        val crossings = FloatArray(polygon.size)
        for (y in top..bottom) {
            val cy = y + 0.5f
            var count = 0
            for (i in polygon.indices) {
                val a = polygon[i]
                val b = polygon[(i + 1) % polygon.size]
                if ((a.y <= cy && b.y > cy) || (b.y <= cy && a.y > cy)) {
                    crossings[count++] = a.x + (cy - a.y) / (b.y - a.y) * (b.x - a.x)
                }
            }
            crossings.sort(0, count)
            var i = 0
            while (i + 1 < count) {
                val from = max(0, ceil(crossings[i] - 0.5f).toInt())
                val to = min(mask.width - 1, floor(crossings[i + 1] - 0.5f).toInt())
                val row = y * mask.width
                for (x in from..to) {
                    mask.values[row + x] = if (value > 0f) max(mask.values[row + x], value) else value
                }
                i += 2
            }
        }
    }

    /** Weighted mean of [plane] under [weights]; [fallback] when the weights are all zero. */
    fun weightedMean(plane: Plane, weights: Plane, fallback: Float): Float {
        var sum = 0.0
        var total = 0.0
        for (i in 0 until plane.size) {
            val wgt = weights.values[i]
            if (wgt > 0f) {
                sum += plane.values[i] * wgt
                total += wgt
            }
        }
        return if (total < 1e-6) fallback else (sum / total).toFloat()
    }

    fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
