package com.presetcam.domain.geometry

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Output pixel → source pixel without allocations: the matrix half of [GeometryTransform.outputToSource]
 * folded into one 3×3, then the lens polynomial inline. Shared by the CPU warper and the shader uniforms
 * so both draw exactly what the transform describes.
 */
internal class PixelMapper(transform: GeometryTransform) {
    /** Output pixel (continuous) → undistorted source pixel. Row-major. */
    val matrix: Mat3 = run {
        val crop = transform.cropRect
        transform.orientation.inverse() * transform.homography.inverse() * Mat3.translate(crop.left, crop.top)
    }.normalized()
    val lens: LensParams = transform.lens.params()
    private val m = matrix.m
    private val warpProfile = lens.distortionAmount != 0.0
    private val warpManual = lens.manualK1 != 0.0

    /** Writes the source point into [out] (x, y); false when the point is behind the virtual camera. */
    fun map(ox: Double, oy: Double, out: DoubleArray): Boolean {
        val w = m[6] * ox + m[7] * oy + m[8]
        if (w <= 1e-9) return false
        var x = (m[0] * ox + m[1] * oy + m[2]) / w
        var y = (m[3] * ox + m[4] * oy + m[5]) / w
        val l = lens
        if (warpProfile) {
            val nx = (x - l.centerX) / l.scaleX
            val ny = (y - l.centerY) / l.scaleY
            val r2 = nx * nx + ny * ny
            val radial = l.k0 + r2 * (l.k1 + r2 * (l.k2 + r2 * l.k3))
            val dx = nx * radial + 2 * l.p1 * nx * ny + l.p2 * (r2 + 2 * nx * nx)
            val dy = ny * radial + l.p1 * (r2 + 2 * ny * ny) + 2 * l.p2 * nx * ny
            val a = l.distortionAmount
            x = l.centerX + (nx + (dx - nx) * a) * l.scaleX
            y = l.centerY + (ny + (dy - ny) * a) * l.scaleY
        }
        if (warpManual) {
            val hx = l.width / 2.0
            val hy = l.height / 2.0
            val mx = (x - hx) / l.halfDiag
            val my = (y - hy) / l.halfDiag
            val f = 1 + l.manualK1 * (mx * mx + my * my)
            x = hx + mx * f * l.halfDiag
            y = hy + my * f * l.halfDiag
        }
        out[0] = x
        out[1] = y
        return true
    }
}

/**
 * Renders a geometry edit on the CPU: the export path, and the fallback when no GPU is available.
 * Bicubic (Catmull-Rom) sampling, lateral chromatic aberration removed by sampling red and blue at
 * their own magnification, vignetting corrected in linear light, 2×2 supersampling when the edit
 * shrinks the picture. Stateless after construction, so rows can be rendered on several threads.
 *
 * Pixels are ARGB_8888 ints as android.graphics.Bitmap.getPixels returns them.
 */
class GeometryWarper(val transform: GeometryTransform) {
    val outputWidth: Int get() = transform.outputWidth
    val outputHeight: Int get() = transform.outputHeight

    private val srcW = transform.sourceWidth
    private val srcH = transform.sourceHeight
    private val mapper = PixelMapper(transform)
    private val lens = transform.lens
    private val ca = lens.redScale != 1.0 || lens.blueScale != 1.0
    private val vignette = lens.hasVignetteCorrection
    private val cx = lens.centerX
    private val cy = lens.centerY

    /** Samples per output pixel side: 2 when one output pixel covers more than ~1.4 source pixels. */
    val supersample: Int = if (sourceFootprint() > 1.4) 2 else 1

    /** How many source pixels one output pixel spans at the crop centre (geometric mean of the axes). */
    fun sourceFootprint(): Double {
        val a = DoubleArray(2)
        val b = DoubleArray(2)
        val c = DoubleArray(2)
        val ox = outputWidth / 2.0
        val oy = outputHeight / 2.0
        if (!mapper.map(ox, oy, a) || !mapper.map(ox + 1, oy, b) || !mapper.map(ox, oy + 1, c)) return 1.0
        val jx = sqrt((b[0] - a[0]).pow(2) + (b[1] - a[1]).pow(2))
        val jy = sqrt((c[0] - a[0]).pow(2) + (c[1] - a[1]).pow(2))
        return sqrt(jx * jy)
    }

    /**
     * Renders output rows [rowStart] until [rowEnd] of [src] (sourceWidth × sourceHeight) into
     * [dst] (outputWidth × outputHeight, same row layout). Output pixels that fall outside the
     * photo by more than half a pixel get [outside] (transparent by default).
     */
    fun warp(src: IntArray, dst: IntArray, rowStart: Int = 0, rowEnd: Int = outputHeight, outside: Int = 0) {
        require(src.size >= srcW * srcH) { "Source has ${src.size} pixels, needs ${srcW * srcH}" }
        require(dst.size >= outputWidth * outputHeight) { "Destination is too small" }
        warp(ArgbPixels.of(src), dst, rowStart, rowEnd, outside, dstFirstRow = 0)
    }

    /**
     * As [warp], reading the photo from [src] wherever it is kept (a photo too big for the Java
     * heap stays in native memory) and writing rows [rowStart] until [rowEnd] into [dst], whose
     * first row is output row [dstFirstRow]. So a huge photo can be warped one band at a time.
     */
    fun warp(src: ArgbPixels, dst: IntArray, rowStart: Int, rowEnd: Int, outside: Int, dstFirstRow: Int) {
        require(dst.size >= (min(outputHeight, rowEnd) - dstFirstRow) * outputWidth) { "Destination is too small" }
        val p = DoubleArray(2)
        val acc = DoubleArray(4)
        val px = DoubleArray(4)
        val scratch = Scratch()
        val n = supersample
        val step = 1.0 / n
        for (oy in max(0, rowStart) until min(outputHeight, rowEnd)) {
            for (ox in 0 until outputWidth) {
                acc.fill(0.0)
                var hits = 0
                for (sj in 0 until n) for (si in 0 until n) {
                    val fx = ox + (si + 0.5) * step
                    val fy = oy + (sj + 0.5) * step
                    if (!mapper.map(fx, fy, p) || !inside(p[0], p[1])) continue
                    shade(src, p[0], p[1], px, scratch)
                    acc[0] += px[0]; acc[1] += px[1]; acc[2] += px[2]; acc[3] += px[3]
                    hits++
                }
                dst[(oy - dstFirstRow) * outputWidth + ox] = if (hits == 0) outside else pack(acc, hits)
            }
        }
    }

    /** Renders the whole output into a new array. */
    fun warp(src: IntArray, outside: Int = 0): IntArray =
        IntArray(outputWidth * outputHeight).also { warp(src, it, 0, outputHeight, outside) }

    /**
     * Moves a single-channel map (a mask, a depth map) of any size laid over the source photo into
     * the output's pixels. Bilinear, no lens colour effects; [outside] where the photo isn't.
     */
    fun warpChannel(src: FloatArray, srcWidth: Int, srcHeight: Int, outside: Float = 0f): FloatArray {
        require(src.size >= srcWidth * srcHeight)
        val out = FloatArray(outputWidth * outputHeight)
        val p = DoubleArray(2)
        val kx = srcWidth.toDouble() / srcW
        val ky = srcHeight.toDouble() / srcH
        for (oy in 0 until outputHeight) for (ox in 0 until outputWidth) {
            val i = oy * outputWidth + ox
            if (!mapper.map(ox + 0.5, oy + 0.5, p) || !inside(p[0], p[1])) {
                out[i] = outside
                continue
            }
            out[i] = bilinear(src, srcWidth, srcHeight, p[0] * kx, p[1] * ky)
        }
        return out
    }

    private fun inside(x: Double, y: Double) = x >= -0.5 && y >= -0.5 && x <= srcW + 0.5 && y <= srcH + 0.5

    /** Colour of the source at (x, y) with CA and vignetting corrected: a, r, g, b in 0..255 (doubles). */
    private fun shade(src: ArgbPixels, x: Double, y: Double, out: DoubleArray, s: Scratch) {
        val g = sampleArgb(src, x, y, s)
        val a = g[0]
        var r = g[1]
        var gr = g[2]
        var b = g[3]
        if (ca) {
            if (lens.redScale != 1.0) r = sampleArgb(src, cx + (x - cx) * lens.redScale, cy + (y - cy) * lens.redScale, s)[1]
            if (lens.blueScale != 1.0) b = sampleArgb(src, cx + (x - cx) * lens.blueScale, cy + (y - cy) * lens.blueScale, s)[3]
        }
        if (vignette) {
            val gain = lens.vignetteGain(x, y)
            r = fromLinear(toLinear(r) * gain)
            gr = fromLinear(toLinear(gr) * gain)
            b = fromLinear(toLinear(b) * gain)
        }
        out[0] = a; out[1] = r; out[2] = gr; out[3] = b
    }

    /** Per-call buffers, so concurrent [warp] calls on different rows never share state. */
    private class Scratch {
        val res = DoubleArray(4)
        val wx = DoubleArray(4)
        val wy = DoubleArray(4)
    }

    private fun sampleArgb(src: ArgbPixels, x: Double, y: Double, s: Scratch): DoubleArray {
        val res = s.res
        res.fill(0.0)
        val fx = x - 0.5
        val fy = y - 0.5
        val ix = floor(fx).toInt()
        val iy = floor(fy).toInt()
        val tx = fx - ix
        val ty = fy - iy
        val wx = catmullRom(tx, s.wx)
        val wy = catmullRom(ty, s.wy)
        for (j in 0..3) {
            val yy = (iy - 1 + j).coerceIn(0, srcH - 1)
            val row = yy * srcW
            val wyj = wy[j]
            for (i in 0..3) {
                val xx = (ix - 1 + i).coerceIn(0, srcW - 1)
                val c = src[row + xx]
                val w = wx[i] * wyj
                res[0] += ((c ushr 24) and 0xFF) * w
                res[1] += ((c shr 16) and 0xFF) * w
                res[2] += ((c shr 8) and 0xFF) * w
                res[3] += (c and 0xFF) * w
            }
        }
        return res
    }

    private fun pack(acc: DoubleArray, n: Int): Int {
        fun c(v: Double) = (v / n).roundToInt().coerceIn(0, 255)
        return (c(acc[0]) shl 24) or (c(acc[1]) shl 16) or (c(acc[2]) shl 8) or c(acc[3])
    }

    companion object {
        /** Catmull-Rom weights for the four taps around a sample at fraction [t]. */
        internal fun catmullRom(t: Double, out: DoubleArray = DoubleArray(4)): DoubleArray {
            val t2 = t * t
            val t3 = t2 * t
            out[0] = 0.5 * (-t3 + 2 * t2 - t)
            out[1] = 0.5 * (3 * t3 - 5 * t2 + 2)
            out[2] = 0.5 * (-3 * t3 + 4 * t2 + t)
            out[3] = 0.5 * (t3 - t2)
            return out
        }

        private val TO_LINEAR = DoubleArray(256) { srgbToLinear(it / 255.0) }

        internal fun srgbToLinear(v: Double): Double = if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        internal fun linearToSrgb(v: Double): Double = if (v <= 0.0031308) v * 12.92 else 1.055 * v.pow(1 / 2.4) - 0.055

        /** [v] in 0..255 (fractional after bicubic) → linear 0..1, via the table where exact. */
        private fun toLinear(v: Double): Double {
            val c = v.coerceIn(0.0, 255.0)
            val i = c.toInt().coerceAtMost(254)
            val t = c - i
            return TO_LINEAR[i] + (TO_LINEAR[i + 1] - TO_LINEAR[i]) * t
        }

        private fun fromLinear(v: Double): Double = linearToSrgb(v.coerceIn(0.0, 1.0)) * 255.0

        internal fun bilinear(src: FloatArray, w: Int, h: Int, x: Double, y: Double): Float {
            val fx = (x - 0.5).coerceIn(0.0, w - 1.0)
            val fy = (y - 0.5).coerceIn(0.0, h - 1.0)
            val x0 = fx.toInt()
            val y0 = fy.toInt()
            val x1 = min(x0 + 1, w - 1)
            val y1 = min(y0 + 1, h - 1)
            val tx = (fx - x0).toFloat()
            val ty = (fy - y0).toFloat()
            val top = src[y0 * w + x0] * (1 - tx) + src[y0 * w + x1] * tx
            val bottom = src[y1 * w + x0] * (1 - tx) + src[y1 * w + x1] * tx
            return top * (1 - ty) + bottom * ty
        }
    }
}

/**
 * ARGB pixels of a photo, row by row, read by index. An [IntArray] for ordinary photos; a native
 * buffer for one too big for the Java heap, such as a 4x upscale.
 */
fun interface ArgbPixels {
    operator fun get(index: Int): Int

    companion object {
        fun of(pixels: IntArray): ArgbPixels = ArgbPixels { pixels[it] }
    }
}
