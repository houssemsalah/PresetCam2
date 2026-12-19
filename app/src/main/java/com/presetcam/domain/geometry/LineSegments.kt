package com.presetcam.domain.geometry

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** A straight edge found in a photo, in pixels of the image it was found in. */
data class LineSegment(val x1: Double, val y1: Double, val x2: Double, val y2: Double, val contrast: Double = 1.0) {
    val length: Double get() = hypot(x2 - x1, y2 - y1)

    /** Direction in degrees, 0..180 (0 = horizontal, 90 = vertical; y points down). */
    val angle: Double
        get() {
            var a = atan2(y2 - y1, x2 - x1) / DEG
            if (a < 0) a += 180.0
            if (a >= 180.0) a -= 180.0
            return a
        }

    val midX: Double get() = (x1 + x2) / 2
    val midY: Double get() = (y1 + y2) / 2

    fun map(f: (Vec2) -> Vec2?): LineSegment? {
        val a = f(Vec2(x1, y1)) ?: return null
        val b = f(Vec2(x2, y2)) ?: return null
        return LineSegment(a.x, a.y, b.x, b.y, contrast)
    }
}

/**
 * Finds straight edges in a grey image: gradient level lines grown into regions of one
 * direction, each region fitted with a rectangle and kept when it is long, thin and dense
 * enough, then near-collinear pieces joined. The idea follows the line segment detector of
 * Grompone von Gioi et al.; this is an independent implementation with simpler validation.
 */
object LineSegmentDetector {
    data class Options(
        /** Work size: the longer side is scaled down to this before searching. */
        val maxSide: Int = 1200,
        /** Smallest segment kept, as a fraction of the longer side of the work image. */
        val minLengthFraction: Double = 0.025,
        /** Angle tolerance when growing a region, degrees. */
        val angleTolerance: Double = 22.5,
        /** Smallest gradient (on a 0..1 grey scale) a pixel needs to take part. */
        val minGradient: Double = 2.0 / 255.0 / sin(22.5 * DEG),
        /** Fraction of the fitted rectangle that must be covered by aligned pixels. */
        val minDensity: Double = 0.6,
        /** Upper bound on how many segments are returned (longest first). */
        val maxSegments: Int = 600,
    )

    /**
     * Segments in [luma] ([width] × [height], row-major, 0..1), returned in that image's pixel
     * coordinates, longest first.
     */
    fun detect(luma: FloatArray, width: Int, height: Int, options: Options = Options()): List<LineSegment> {
        require(luma.size == width * height) { "luma size mismatch" }
        val scale = min(1.0, options.maxSide.toDouble() / max(width, height))
        val (img, w, h) = if (scale < 1.0) downscale(luma, width, height, scale) else Triple(luma, width, height)
        val blurred = blur3(img, w, h)
        val segs = detectAtWorkScale(blurred, w, h, options)
        val inv = 1.0 / (if (scale < 1.0) w.toDouble() / width else 1.0)
        val invY = 1.0 / (if (scale < 1.0) h.toDouble() / height else 1.0)
        return segs.map { LineSegment(it.x1 * inv, it.y1 * invY, it.x2 * inv, it.y2 * invY, it.contrast) }
    }

    /** Area-average downscale so thin lines survive. */
    private fun downscale(src: FloatArray, w: Int, h: Int, scale: Double): Triple<FloatArray, Int, Int> {
        val nw = max(1, (w * scale).roundToInt())
        val nh = max(1, (h * scale).roundToInt())
        val out = FloatArray(nw * nh)
        val fx = w.toDouble() / nw
        val fy = h.toDouble() / nh
        for (y in 0 until nh) {
            val y0 = y * fy
            val y1 = (y + 1) * fy
            for (x in 0 until nw) {
                val x0 = x * fx
                val x1 = (x + 1) * fx
                var sum = 0.0
                var area = 0.0
                var yy = y0.toInt()
                while (yy < y1 && yy < h) {
                    val wy = min(y1, yy + 1.0) - max(y0, yy.toDouble())
                    var xx = x0.toInt()
                    while (xx < x1 && xx < w) {
                        val wx = min(x1, xx + 1.0) - max(x0, xx.toDouble())
                        val a = wx * wy
                        sum += src[yy * w + xx] * a
                        area += a
                        xx++
                    }
                    yy++
                }
                out[y * nw + x] = (sum / area).toFloat()
            }
        }
        return Triple(out, nw, nh)
    }

    private fun blur3(src: FloatArray, w: Int, h: Int): FloatArray {
        val tmp = FloatArray(src.size)
        val out = FloatArray(src.size)
        for (y in 0 until h) for (x in 0 until w) {
            val l = src[y * w + max(0, x - 1)]
            val r = src[y * w + min(w - 1, x + 1)]
            tmp[y * w + x] = (l + 2 * src[y * w + x] + r) * 0.25f
        }
        for (y in 0 until h) for (x in 0 until w) {
            val u = tmp[max(0, y - 1) * w + x]
            val d = tmp[min(h - 1, y + 1) * w + x]
            out[y * w + x] = (u + 2 * tmp[y * w + x] + d) * 0.25f
        }
        return out
    }

    private fun detectAtWorkScale(img: FloatArray, w: Int, h: Int, o: Options): List<LineSegment> {
        if (w < 3 || h < 3) return emptyList()
        // 2×2 gradient centred on pixel corners: sample (x, y) sits at continuous (x + 1, y + 1).
        val gw = w - 1
        val gh = h - 1
        val mag = FloatArray(gw * gh)
        val ang = FloatArray(gw * gh)
        var maxMag = 0f
        for (y in 0 until gh) for (x in 0 until gw) {
            val a = img[y * w + x]
            val b = img[y * w + x + 1]
            val c = img[(y + 1) * w + x]
            val d = img[(y + 1) * w + x + 1]
            val gx = (b + d - a - c) * 0.5f
            val gy = (c + d - a - b) * 0.5f
            val m = sqrt(gx * gx + gy * gy)
            mag[y * gw + x] = m
            // Level-line angle: perpendicular to the gradient.
            ang[y * gw + x] = atan2(gx.toDouble(), -gy.toDouble()).toFloat()
            if (m > maxMag) maxMag = m
        }
        if (maxMag <= o.minGradient) return emptyList()
        // Pseudo-sort pixels by gradient into bins, strongest first.
        val bins = 1024
        val counts = IntArray(bins)
        val binOf = IntArray(gw * gh) { -1 }
        for (i in mag.indices) {
            if (mag[i] <= o.minGradient) continue
            val b = min(bins - 1, (mag[i] / maxMag * (bins - 1)).toInt())
            binOf[i] = b
            counts[b]++
        }
        // Pixel order, strongest bin first.
        val order = IntArray(counts.sum())
        run {
            var pos = 0
            val offs = IntArray(bins)
            for (b in bins - 1 downTo 0) { offs[b] = pos; pos += counts[b] }
            for (i in binOf.indices) { val b = binOf[i]; if (b >= 0) order[offs[b]++] = i }
        }
        val used = BooleanArray(gw * gh)
        val tol = o.angleTolerance * DEG
        val minLen = o.minLengthFraction * max(w, h)
        val minRegion = max(8, (minLen * 0.6).toInt())
        val out = ArrayList<LineSegment>()
        val region = IntArray(gw * gh)
        for (seed in order) {
            if (used[seed]) continue
            // Grow a region of pixels whose level-line angle is within tolerance.
            var n = 0
            region[n++] = seed
            used[seed] = true
            var sumC = cos(ang[seed].toDouble())
            var sumS = sin(ang[seed].toDouble())
            var regAng = ang[seed].toDouble()
            var i = 0
            while (i < n) {
                val p = region[i++]
                val px = p % gw
                val py = p / gw
                for (dy in -1..1) for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    val nx = px + dx
                    val ny = py + dy
                    if (nx < 0 || ny < 0 || nx >= gw || ny >= gh) continue
                    val q = ny * gw + nx
                    if (used[q] || binOf[q] < 0) continue
                    if (angleDiff(ang[q].toDouble(), regAng) > tol) continue
                    used[q] = true
                    region[n++] = q
                    sumC += cos(ang[q].toDouble())
                    sumS += sin(ang[q].toDouble())
                    regAng = atan2(sumS, sumC)
                }
            }
            if (n < minRegion) continue
            fitSegment(region, n, gw, mag, minLen, o.minDensity)?.let { out += it }
        }
        return merge(out, max(w, h)).sortedByDescending { it.length }.take(o.maxSegments)
    }

    private fun angleDiff(a: Double, b: Double): Double {
        var d = abs(a - b) % (2 * PI)
        if (d > PI) d = 2 * PI - d
        return d
    }

    /** Fits a rectangle to the region's pixels (weighted by gradient) and returns its centre line. */
    private fun fitSegment(region: IntArray, n: Int, gw: Int, mag: FloatArray, minLen: Double, minDensity: Double): LineSegment? {
        var sw = 0.0
        var cx = 0.0
        var cy = 0.0
        for (k in 0 until n) {
            val p = region[k]
            val wgt = mag[p].toDouble()
            sw += wgt
            cx += (p % gw + 1.0) * wgt
            cy += (p / gw + 1.0) * wgt
        }
        if (sw <= 0) return null
        cx /= sw
        cy /= sw
        var sxx = 0.0
        var syy = 0.0
        var sxy = 0.0
        for (k in 0 until n) {
            val p = region[k]
            val wgt = mag[p].toDouble()
            val dx = p % gw + 1.0 - cx
            val dy = p / gw + 1.0 - cy
            sxx += wgt * dx * dx
            syy += wgt * dy * dy
            sxy += wgt * dx * dy
        }
        // Principal direction of the 2×2 covariance.
        val theta = 0.5 * atan2(2 * sxy, sxx - syy)
        val ux = cos(theta)
        val uy = sin(theta)
        var lmin = Double.MAX_VALUE
        var lmax = -Double.MAX_VALUE
        var wmin = Double.MAX_VALUE
        var wmax = -Double.MAX_VALUE
        var contrast = 0.0
        for (k in 0 until n) {
            val p = region[k]
            val dx = p % gw + 1.0 - cx
            val dy = p / gw + 1.0 - cy
            val l = dx * ux + dy * uy
            val t = -dx * uy + dy * ux
            if (l < lmin) lmin = l
            if (l > lmax) lmax = l
            if (t < wmin) wmin = t
            if (t > wmax) wmax = t
            contrast += mag[p]
        }
        val len = lmax - lmin + 1
        val wid = wmax - wmin + 1
        if (len < minLen) return null
        if (wid > max(3.0, len / 4)) return null
        if (n / (len * wid) < minDensity) return null
        return LineSegment(cx + ux * lmin, cy + uy * lmin, cx + ux * lmax, cy + uy * lmax, contrast / n)
    }

    /** Joins pieces of one edge broken by a gap (window frames, foliage, noise). */
    private fun merge(input: List<LineSegment>, side: Int): List<LineSegment> {
        val segs = input.sortedByDescending { it.length }.toMutableList()
        val maxGap = side * 0.02
        var changed = true
        while (changed) {
            changed = false
            outer@ for (i in segs.indices) {
                for (j in i + 1 until segs.size) {
                    val m = tryMerge(segs[i], segs[j], maxGap) ?: continue
                    segs[i] = m
                    segs.removeAt(j)
                    changed = true
                    break@outer
                }
            }
        }
        return segs
    }

    private fun tryMerge(a: LineSegment, b: LineSegment, maxGap: Double): LineSegment? {
        val da = abs(a.angle - b.angle).let { min(it, 180 - it) }
        if (da > 2.0) return null
        val dir = Vec2(a.x2 - a.x1, a.y2 - a.y1).let { it * (1 / it.length) }
        val norm = Vec2(-dir.y, dir.x)
        val o = Vec2(a.x1, a.y1)
        val p1 = Vec2(b.x1, b.y1) - o
        val p2 = Vec2(b.x2, b.y2) - o
        if (abs(p1.dot(norm)) > 2.0 || abs(p2.dot(norm)) > 2.0) return null
        val aLen = a.length
        val t1 = p1.dot(dir)
        val t2 = p2.dot(dir)
        val bMin = min(t1, t2)
        val bMax = max(t1, t2)
        val gap = max(bMin - aLen, -bMax)
        if (gap > maxGap) return null
        val lo = min(0.0, bMin)
        val hi = max(aLen, bMax)
        val s = o + dir * lo
        val e = o + dir * hi
        return LineSegment(s.x, s.y, e.x, e.y, (a.contrast * aLen + b.contrast * b.length) / (aLen + b.length))
    }
}
