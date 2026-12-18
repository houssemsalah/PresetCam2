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

/** Fast O(1)-per-pixel filters on [Plane]s. All are edge-clamped and never allocate per pixel. */
object Raster {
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
        for (x in 0 until w) {
            var sum = 0f
            for (i in -radius..radius) sum += tmp[i.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                out[y * w + x] = sum * norm
                val add = min(y + radius + 1, h - 1)
                val remove = max(y - radius, 0)
                sum += tmp[add * w + x] - tmp[remove * w + x]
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
        val w = max(1, src.width / factor)
        val h = max(1, src.height / factor)
        val out = FloatArray(w * h)
        val norm = 1f / (factor * factor)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var sum = 0f
                for (dy in 0 until factor) {
                    val row = min(y * factor + dy, src.height - 1) * src.width
                    for (dx in 0 until factor) sum += src.values[row + min(x * factor + dx, src.width - 1)]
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
        for (y in 0 until height) {
            val fy = (y + 0.5f) * sy - 0.5f
            for (x in 0 until width) {
                out[y * width + x] = src.sample((x + 0.5f) * sx - 0.5f, fy)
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
        val small = downsample(input, factor)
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
        val meanA = upsample(boxBlur(Plane(small.width, small.height, a), r), input.width, input.height)
        val meanB = upsample(boxBlur(Plane(small.width, small.height, b), r), input.width, input.height)
        val out = FloatArray(input.size)
        for (i in 0 until input.size) out[i] = meanA.values[i] * input.values[i] + meanB.values[i]
        return Plane(input.width, input.height, out)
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
