package com.presetcam.domain.raw.superres

import com.presetcam.domain.stack.OffsetField
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Future
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Multi-frame super-resolution straight from Bayer RAW (Wronski et al., "Handheld Multi-Frame
 * Super-Resolution", SIGGRAPH 2019): no demosaic before the merge. Hand tremor moves each frame of
 * the burst by a different fraction of a photosite, so together the frames sample the scene, and
 * each of its colours, more finely than one frame's Bayer pattern does.
 *
 * Every output pixel of the finer grid gathers, from every frame, the photosites around the place
 * the aligner says it shows there, each into its own colour, weighted by
 * - an anisotropic Gaussian kernel shaped by the reference's local structure: long along an edge
 *   and thin across it, so edges stay sharp while the samples along them still average out noise;
 *   wide and round in flat areas, where only noise varies;
 * - the frame's robustness at that place ([Robustness]): a frame counts only where it agrees with
 *   the reference within what noise and the local texture allow, so moving things are taken from
 *   the reference alone and never doubled.
 * Colour differences are then smoothed a little (the eye sees detail in brightness), and brightness
 * gets a mild deconvolution clamped to its 3x3 neighbourhood's range, so it can't draw a halo.
 *
 * Output is built in strips of rows on demand ([rows]), so even a 28 MP result never needs
 * full-size float buffers, and the rows of a strip are shared out over a thread pool.
 */
class KernelMerge(
    private val frames: List<BurstFrame>,
    /** Offset field per frame (null for the reference, frame 0), in photosites. */
    private val fields: List<OffsetField?>,
    /** Robustness per frame on the reference's quad grid, 0..255 (null for the reference). */
    private val robustness: List<ByteArray?>,
    /** The frames' noise. */
    private val noise: BurstNoise,
    val scale: Float,
    private val tuning: Tuning = Tuning.DEFAULT,
) {
    /** Kernel and finish parameters (Wronski's names where the paper has one; kernel sizes are variances in photosites squared). */
    data class Tuning(
        /**
         * Base kernel variance (Wronski k_detail). Narrower than the paper's 0.25-0.33: on the chart
         * (8 frames) the paper's kernel lost to one frame's demosaic on the Siemens star and text;
         * 0.03 resolved the star 17% further than a Lanczos upscale (see docs/design/raw-superres.md).
         */
        val detail: Float = 0.03f,
        /** Widening in flat areas (k_denoise). */
        val denoise: Float = 5f,
        /**
         * Stretch along an edge (k_stretch) and thinning across it (k_shrink). The paper's 4 and 2
         * smeared fine detail whose direction the half-size grey cannot see (the star's centre,
         * small text): only the tensor's own anisotropy (1 to 2) shapes the kernel.
         */
        val stretch: Float = 1f,
        val shrink: Float = 1f,
        /** Edge strength (quad-grey gradient) at which the kernel is fully shaped by structure (D_tr), and its threshold (D_th). */
        val edgeRange: Float = 0.012f,
        val edgeFloor: Float = 0.003f,
        /** Kernel width scale for the sparser red and blue photosites. */
        val colourWidth: Float = 1.25f,
        /** Colour-difference smoothing, Gaussian sigma in output pixels per unit scale. */
        val chromaSigma: Float = 0.7f,
        /** Deconvolution amount and Gaussian sigma (output pixels per unit scale). */
        val sharpen: Float = 0.6f,
        val sharpenSigma: Float = 0.8f,
        /** Detail under this many noise sigmas is not sharpened (no grain lift). */
        val coring: Float = 1.0f,
    ) {
        companion object {
            val DEFAULT = Tuning()
        }
    }

    private val ref = frames.first()
    private val w = ref.width
    private val h = ref.height
    private val qw = ref.quadWidth
    private val qh = ref.quadHeight
    val outWidth: Int = (w * scale).toInt()
    val outHeight: Int = (h * scale).toInt()

    /** Inverse kernel covariance per reference quad (a, b, c: weight exp(-(a dx² + 2b dx dy + c dy²))), for green; red and blue widen it. */
    private val kernel: FloatArray = kernels()

    private val lut = FloatArray(LUT_SIZE + 1) { exp(-it.toFloat() / LUT_SIZE * LUT_RANGE) }

    private fun weight(q: Float): Float {
        if (q >= LUT_RANGE) return 0f
        val t = q * (LUT_SIZE / LUT_RANGE)
        val i = t.toInt()
        return lut[i] + (lut[i + 1] - lut[i]) * (t - i)
    }

    /** The structure tensor of the reference's quad grey, turned into kernel shapes (paper section 5.1). */
    private fun kernels(): FloatArray {
        val grey = ref.grey()
        val gxx = FloatArray(qw * qh)
        val gxy = FloatArray(qw * qh)
        val gyy = FloatArray(qw * qh)
        fun g(x: Int, y: Int) = grey[min(qh - 1, max(0, y)) * qw + min(qw - 1, max(0, x))]
        for (y in 0 until qh) for (x in 0 until qw) {
            val ix = HALF * (g(x + 1, y) - g(x - 1, y))
            val iy = HALF * (g(x, y + 1) - g(x, y - 1))
            gxx[y * qw + x] = ix * ix
            gxy[y * qw + x] = ix * iy
            gyy[y * qw + x] = iy * iy
        }
        // The noise's own gradient energy is no structure: taken off before the edge strength is judged.
        val sigmaGrey = sqrt(noise.grey(MID_GREY))
        val noiseGrad = sigmaGrey * sigmaGrey * HALF
        val out = FloatArray(3 * qw * qh)
        val t = tuning
        for (y in 0 until qh) for (x in 0 until qw) {
            var sxx = 0f
            var sxy = 0f
            var syy = 0f
            for (dy in -1..1) for (dx in -1..1) {
                val i = min(qh - 1, max(0, y + dy)) * qw + min(qw - 1, max(0, x + dx))
                sxx += gxx[i]
                sxy += gxy[i]
                syy += gyy[i]
            }
            sxx /= NINE
            sxy /= NINE
            syy /= NINE
            val tr = sxx + syy
            val det = sxx * syy - sxy * sxy
            val disc = sqrt(max(0f, tr * tr / 4f - det))
            val l1 = max(0f, tr / 2f + disc - noiseGrad)
            val l2 = max(0f, tr / 2f - disc - noiseGrad)
            // Dominant gradient direction (e1); the edge runs along e2.
            var ex = sxy
            var ey = l1 + noiseGrad - sxx
            val n = sqrt(ex * ex + ey * ey)
            if (n < 1e-12f) {
                ex = 1f
                ey = 0f
            } else {
                ex /= n
                ey /= n
            }
            val anisotropy = if (l1 + l2 > 1e-12f) 1f + sqrt((l1 - l2) / (l1 + l2)) else 1f
            val d = (1f - sqrt(l1) / t.edgeRange + t.edgeFloor / t.edgeRange).coerceIn(0f, 1f)
            // Wronski's k1 and k2 are the kernel's variances (photosites squared) along and across the edge.
            val flat = t.detail * t.denoise
            val across = (1f - d) * (t.detail / (t.shrink * anisotropy)) + d * flat
            val along = (1f - d) * (t.detail * t.stretch * anisotropy) + d * flat
            // exp(-0.5 x' Ω⁻¹ x), Ω = across e1e1ᵀ + along e2e2ᵀ.
            val ia = HALF / across
            val ib = HALF / along
            val o = 3 * (y * qw + x)
            out[o] = ia * ex * ex + ib * ey * ey
            out[o + 1] = (ia - ib) * ex * ey
            out[o + 2] = ia * ey * ey + ib * ex * ex
        }
        return out
    }

    /**
     * Linear camera RGB of output rows [y0, y1) into [out] (3 floats per pixel, row by row), the
     * reference's balanced units. Rows are shared out over [pool] when given.
     */
    fun rows(y0: Int, y1: Int, out: FloatArray, pool: ExecutorService? = null) {
        val halo = (HALO_SIGMAS * max(tuning.chromaSigma, tuning.sharpenSigma) * scale).toInt() + 2
        val a0 = max(0, y0 - halo)
        val a1 = min(outHeight, y1 + halo)
        val n = a1 - a0
        val ow = outWidth
        val rgb = FloatArray(n * ow * 3)
        runRows(n, pool) { r -> mergeRow(a0 + r, rgb, r * ow * 3) }
        finish(rgb, n, a0, y0, y1, out, pool)
    }

    private fun runRows(n: Int, pool: ExecutorService?, task: (Int) -> Unit) {
        if (pool == null || n < 2) {
            for (r in 0 until n) task(r)
            return
        }
        val parts = PARTS.coerceAtMost(n)
        val step = (n + parts - 1) / parts
        val jobs = ArrayList<Future<Unit>>(parts)
        for (p in 0 until parts) jobs += pool.submit(Callable { for (r in p * step until min(n, (p + 1) * step)) task(r) })
        for (job in jobs) job.get()
    }

    /** One output row: every frame's photosites around each pixel, gathered into their colours. */
    private fun mergeRow(oy: Int, rgb: FloatArray, offset: Int) {
        val inv = 1f / scale
        val py = (oy + 0.5f) * inv - 0.5f
        val colourK = 1f / (tuning.colourWidth * tuning.colourWidth)
        val acc = FloatArray(6)
        val wide = FloatArray(6)
        val qy = ((py - 0.5f) * HALF).coerceIn(0f, qh - 1f)
        val qy0 = floor(qy).toInt()
        val qy1 = min(qh - 1, qy0 + 1)
        val fqy = qy - qy0
        val robustRow = min(qh - 1, max(0, (py * HALF).toInt()))
        for (ox in 0 until outWidth) {
            val px = (ox + 0.5f) * inv - 0.5f
            // Kernel shape: bilinear between the four reference quads around the pixel.
            val qx = ((px - 0.5f) * HALF).coerceIn(0f, qw - 1f)
            val qx0 = floor(qx).toInt()
            val qx1 = min(qw - 1, qx0 + 1)
            val fqx = qx - qx0
            val k00 = 3 * (qy0 * qw + qx0)
            val k10 = 3 * (qy0 * qw + qx1)
            val k01 = 3 * (qy1 * qw + qx0)
            val k11 = 3 * (qy1 * qw + qx1)
            val w00 = (1f - fqx) * (1f - fqy)
            val w10 = fqx * (1f - fqy)
            val w01 = (1f - fqx) * fqy
            val w11 = fqx * fqy
            val ka = kernel[k00] * w00 + kernel[k10] * w10 + kernel[k01] * w01 + kernel[k11] * w11
            val kb = kernel[k00 + 1] * w00 + kernel[k10 + 1] * w10 + kernel[k01 + 1] * w01 + kernel[k11 + 1] * w11
            val kc = kernel[k00 + 2] * w00 + kernel[k10 + 2] * w10 + kernel[k01 + 2] * w01 + kernel[k11 + 2] * w11
            java.util.Arrays.fill(acc, 0f)
            java.util.Arrays.fill(wide, 0f)
            val robustIndex = robustRow * qw + min(qw - 1, max(0, (px * HALF).toInt()))
            for (n in frames.indices) {
                val frame = frames[n]
                val field = fields[n]
                val rob = robustness[n]
                val r = if (rob == null) 1f else (rob[robustIndex].toInt() and BYTE) * INV_BYTE
                if (r <= 0f) continue
                val fx = if (field == null) px else px + field.dxAt(px, py)
                val fy = if (field == null) py else py + field.dyAt(px, py)
                val x0 = floor(fx).toInt() - 1
                val y0 = floor(fy).toInt() - 1
                for (j in 0 until WINDOW) {
                    val sy = y0 + j
                    if (sy < 0 || sy >= h) continue
                    val dy = sy - fy
                    val row = sy * w
                    val cfaRow = (sy and 1) * 2
                    for (i in 0 until WINDOW) {
                        val sx = x0 + i
                        if (sx < 0 || sx >= w) continue
                        val dx = sx - fx
                        val c = frame.cfa[cfaRow + (sx and 1)]
                        var q = ka * dx * dx + 2f * kb * dx * dy + kc * dy * dy
                        if (c != 1) q *= colourK
                        val v = frame.atIndex(row + sx)
                        val k = weight(q) * r
                        acc[2 * c] += k * v
                        acc[2 * c + 1] += k
                        val kw = weight((dx * dx + dy * dy) * WIDE) * r
                        wide[2 * c] += kw * v
                        wide[2 * c + 1] += kw
                    }
                }
            }
            val o = offset + 3 * ox
            for (c in 0 until 3) {
                val ww = wide[2 * c + 1]
                val fill = if (ww > 0f) FILL * wide[2 * c] / ww else 0f
                rgb[o + c] = (acc[2 * c] + fill) / (acc[2 * c + 1] + FILL)
            }
        }
    }

    /** Colour-difference smoothing and halo-free deconvolution of the merged rows; writes rows [y0, y1). */
    private fun finish(rgb: FloatArray, n: Int, a0: Int, y0: Int, y1: Int, out: FloatArray, pool: ExecutorService?) {
        val ow = outWidth
        val size = n * ow
        val luma = FloatArray(size)
        val cr = FloatArray(size)
        val cb = FloatArray(size)
        for (i in 0 until size) {
            val r = rgb[3 * i]
            val g = rgb[3 * i + 1]
            val b = rgb[3 * i + 2]
            val y = QUARTER * (r + 2f * g + b)
            luma[i] = y
            cr[i] = r - y
            cb[i] = b - y
        }
        val crS = blur(cr, ow, n, tuning.chromaSigma * scale, pool)
        val cbS = blur(cb, ow, n, tuning.chromaSigma * scale, pool)
        val base = blur(luma, ow, n, tuning.sharpenSigma * scale, pool)
        // Merged noise: one photosite's, lowered by the frames averaged (never below a quarter of it).
        val frameShare = 1f / max(1, frames.size)
        runRows(y1 - y0, pool) { k ->
            val ry = y0 + k - a0
            for (x in 0 until ow) {
                val i = ry * ow + x
                val y = luma[i]
                val sigma = sqrt(noise.luma(y) * max(frameShare, MIN_NOISE_SHARE))
                val detail = y - base[i]
                val cored = if (detail > 0f) max(0f, detail - tuning.coring * sigma) else min(0f, detail + tuning.coring * sigma)
                var s = y + tuning.sharpen * cored
                // No halo: never beyond the brightest or darkest of the 3x3 neighbourhood.
                var lo = y
                var hi = y
                for (dy in -1..1) {
                    val yy = min(n - 1, max(0, ry + dy))
                    for (dx in -1..1) {
                        val v = luma[yy * ow + min(ow - 1, max(0, x + dx))]
                        if (v < lo) lo = v
                        if (v > hi) hi = v
                    }
                }
                s = s.coerceIn(lo, hi)
                val o = 3 * (k * ow + x)
                val r = s + crS[i]
                val b = s + cbS[i]
                out[o] = r
                out[o + 1] = (4f * s - r - b) * HALF
                out[o + 2] = b
            }
        }
    }

    /** Separable Gaussian blur of a [w] x [h] plane (edges clamped). */
    private fun blur(src: FloatArray, w: Int, h: Int, sigma: Float, pool: ExecutorService?): FloatArray {
        if (sigma <= 0.05f) return src.copyOf()
        val radius = max(1, (HALO_SIGMAS * sigma).toInt())
        val taps = FloatArray(2 * radius + 1) { exp(-((it - radius) * (it - radius)) / (2f * sigma * sigma)) }
        val sum = taps.sum()
        for (i in taps.indices) taps[i] /= sum
        val tmp = FloatArray(src.size)
        runRows(h, pool) { y ->
            val row = y * w
            for (x in 0 until w) {
                var acc = 0f
                for (t in taps.indices) acc += taps[t] * src[row + min(w - 1, max(0, x + t - radius))]
                tmp[row + x] = acc
            }
        }
        val out = FloatArray(src.size)
        runRows(h, pool) { y ->
            for (x in 0 until w) {
                var acc = 0f
                for (t in taps.indices) acc += taps[t] * tmp[min(h - 1, max(0, y + t - radius)) * w + x]
                out[y * w + x] = acc
            }
        }
        return out
    }

    private companion object {
        const val WINDOW = 4
        const val LUT_SIZE = 2048
        const val LUT_RANGE = 16f
        /** Wide isotropic fallback kernel: exp(-d² * WIDE), sigma one photosite. */
        const val WIDE = 0.5f
        /** Weight of the wide fallback: matters only where the shaped kernel found no sample. */
        const val FILL = 1e-3f
        const val HALO_SIGMAS = 3f
        const val PARTS = 16
        const val HALF = 0.5f
        const val QUARTER = 0.25f
        const val NINE = 9f
        const val BYTE = 0xFF
        const val INV_BYTE = 1f / 255f
        const val MID_GREY = 0.18f
        const val MIN_NOISE_SHARE = 0.25f
    }
}
