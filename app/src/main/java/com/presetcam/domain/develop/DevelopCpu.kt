package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * The whole develop pipeline in Kotlin: noise reduction, the detail blurs, then
 * [DevelopKernel] on every pixel. It is the reference the GPU is checked against, what the JVM
 * tests run, and the fallback on a phone whose GPU can't run the shaders.
 *
 * Images come in and go out as ARGB pixels. A region carries [DevelopUniforms.pad] pixels of
 * context around the part that is written, so tiles join without seams.
 */
object DevelopCpu {
    /**
     * Develops [pixels] ([width]×[height], sRGB). The region's pixel (0, 0) is pixel
     * ([originX], [originY]) of the whole developed image at the frame's scale. Writes the
     * rectangle [coreLeft], [coreTop], [coreWidth]×[coreHeight] of the region into [out]
     * (row-major, [coreWidth] wide).
     */
    fun develop(
        pixels: IntArray,
        width: Int,
        height: Int,
        originX: Int,
        originY: Int,
        u: DevelopUniforms,
        analysis: DevelopAnalysis,
        out: IntArray,
        coreLeft: Int = 0,
        coreTop: Int = 0,
        coreWidth: Int = width,
        coreHeight: Int = height,
    ) {
        val detail = detailPlanes(pixels, width, height, u, originX, originY)
        val inp = DevelopKernel.Inputs()
        val scratch = DevelopKernel.Scratch()
        val e = FloatArray(3)
        val scale = u.frame.scale
        for (y in coreTop until coreTop + coreHeight) {
            for (x in coreLeft until coreLeft + coreWidth) {
                fill(detail, x, y, u, inp)
                val gx = originX + x
                val gy = originY + y
                inp.x = gx
                inp.y = gy
                inp.u = (gx + 0.5f) / scale / u.frame.photoWidth
                inp.v = (gy + 0.5f) / scale / u.frame.photoHeight
                DevelopKernel.develop(u, analysis, inp, scratch, e)
                out[(y - coreTop) * coreWidth + (x - coreLeft)] = DevelopKernel.quantize(e, gx, gy, u.clipping)
            }
        }
    }

    /** The per-pixel planes the kernel reads, made once per region. */
    class DetailPlanes(
        val width: Int,
        val height: Int,
        val r: FloatArray,
        val g: FloatArray,
        val b: FloatArray,
        val p: FloatArray,
        val textureBlur: FloatArray?,
        val sharpenBlur: FloatArray?,
        val textureFine: FloatArray? = null,
        val dehazeBase: FloatArray? = null,
        /** Linear colour blurred to Dehaze's base scale, the neighbourhood's own colour for [DevelopKernel.capDetail]. */
        val dehazeR: FloatArray? = null,
        val dehazeG: FloatArray? = null,
        val dehazeB: FloatArray? = null,
    )

    fun detailPlanes(pixels: IntArray, w: Int, h: Int, u: DevelopUniforms, originX: Int = 0, originY: Int = 0): DetailPlanes {
        val n = w * h
        val er = FloatArray(n)
        val eg = FloatArray(n)
        val eb = FloatArray(n)
        for (i in 0 until n) {
            val c = pixels[i]
            er[i] = ((c shr 16) and 0xFF) / 255f
            eg[i] = ((c shr 8) and 0xFF) / 255f
            eb[i] = (c and 0xFF) / 255f
        }
        val grid = u.frame.blocks
        if (u.deblock && grid != null) Deblock.apply(er, eg, eb, w, h, originX, originY, grid)
        if (u.nrOn) reduceNoise(er, eg, eb, w, h, u)
        val r = FloatArray(n)
        val g = FloatArray(n)
        val b = FloatArray(n)
        val p = FloatArray(n)
        for (i in 0 until n) {
            r[i] = ColorMath.srgbToLinearExact(er[i])
            g[i] = ColorMath.srgbToLinearExact(eg[i])
            b[i] = ColorMath.srgbToLinearExact(eb[i])
            p[i] = max(ColorMath.luminance(r[i], g[i], b[i]), 0f).pow(DevelopKernel.INV_GAMMA)
        }
        val tex = if (u.texture != 0f) blur(p, w, h, u.textureKernel) else null
        val fine = if (u.texture != 0f) blur(p, w, h, u.textureFineKernel) else null
        val sharp = if (u.sharpen > 0f) blur(p, w, h, u.sharpenKernel) else null
        val haze = if (u.dehaze > 0f) blur(p, w, h, u.dehazeKernel) else null
        val hr = if (u.dehaze > 0f) blur(r, w, h, u.dehazeKernel) else null
        val hg = if (u.dehaze > 0f) blur(g, w, h, u.dehazeKernel) else null
        val hb = if (u.dehaze > 0f) blur(b, w, h, u.dehazeKernel) else null
        return DetailPlanes(w, h, r, g, b, p, tex, sharp, fine, haze, hr, hg, hb)
    }

    private fun fill(d: DetailPlanes, x: Int, y: Int, u: DevelopUniforms, inp: DevelopKernel.Inputs) {
        val w = d.width
        val i = y * w + x
        inp.r = d.r[i]
        inp.g = d.g[i]
        inp.b = d.b[i]
        inp.p = d.p[i]
        inp.textureBlur = d.textureBlur?.get(i) ?: d.p[i]
        inp.textureFine = d.textureFine?.get(i) ?: d.p[i]
        inp.sharpenBlur = d.sharpenBlur?.get(i) ?: d.p[i]
        inp.dehazeBase = d.dehazeBase?.get(i) ?: d.p[i]
        inp.dehazeR = d.dehazeR?.get(i) ?: d.r[i]
        inp.dehazeG = d.dehazeG?.get(i) ?: d.g[i]
        inp.dehazeB = d.dehazeB?.get(i) ?: d.b[i]
        if (d.sharpenBlur != null) {
            var lo = Float.MAX_VALUE
            var hi = -Float.MAX_VALUE
            for (dy in -1..1) {
                val yy = (y + dy).coerceIn(0, d.height - 1)
                for (dx in -1..1) {
                    val v = d.p[yy * w + (x + dx).coerceIn(0, w - 1)]
                    lo = min(lo, v)
                    hi = max(hi, v)
                }
            }
            inp.pMin = lo
            inp.pMax = hi
            if (u.maskingOn) {
                val s = d.sharpenBlur
                val gx = s[y * w + (x + 1).coerceAtMost(w - 1)] - s[y * w + (x - 1).coerceAtLeast(0)]
                val gy = s[(y + 1).coerceAtMost(d.height - 1) * w + x] - s[(y - 1).coerceAtLeast(0) * w + x]
                inp.gradient = 0.5f * sqrt(gx * gx + gy * gy)
            } else {
                inp.gradient = 0f
            }
        } else {
            inp.pMin = d.p[i]
            inp.pMax = d.p[i]
            inp.gradient = 0f
        }
    }

    /** Separable Gaussian, edge-clamped, exactly as the GPU blur passes do it. */
    fun blur(src: FloatArray, w: Int, h: Int, k: BlurKernel): FloatArray {
        val tmp = FloatArray(w * h)
        val out = FloatArray(w * h)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var sum = k.weights[0] * src[row + x]
                for (t in 1..k.taps) {
                    val d = t * k.stride
                    sum += k.weights[t] * (src[row + (x - d).coerceAtLeast(0)] + src[row + (x + d).coerceAtMost(w - 1)])
                }
                tmp[row + x] = sum
            }
        }
        for (y in 0 until h) {
            for (x in 0 until w) {
                var sum = k.weights[0] * tmp[y * w + x]
                for (t in 1..k.taps) {
                    val d = t * k.stride
                    sum += k.weights[t] * (tmp[(y - d).coerceAtLeast(0) * w + x] + tmp[(y + d).coerceAtMost(h - 1) * w + x])
                }
                out[y * w + x] = sum
            }
        }
        return out
    }

    /**
     * Noise reduction on sRGB-encoded luma and colour difference: a separable bilateral filter
     * on luma (edges kept by the range), and a wider filter on colour that only takes colour
     * from neighbours of similar luma, so colour never bleeds across an edge.
     */
    private fun reduceNoise(er: FloatArray, eg: FloatArray, eb: FloatArray, w: Int, h: Int, u: DevelopUniforms) {
        val n = w * h
        val y0 = FloatArray(n)
        val cb0 = FloatArray(n)
        val cr0 = FloatArray(n)
        for (i in 0 until n) {
            y0[i] = ColorMath.luminance(er[i], eg[i], eb[i])
            cb0[i] = eb[i] - y0[i]
            cr0[i] = er[i] - y0[i]
        }
        val hy = FloatArray(n)
        val hcb = FloatArray(n)
        val hcr = FloatArray(n)
        bilateralPass(y0, cb0, cr0, hy, hcb, hcr, w, h, horizontal = true, u)
        val vy = FloatArray(n)
        val vcb = FloatArray(n)
        val vcr = FloatArray(n)
        bilateralPass(hy, hcb, hcr, vy, vcb, vcr, w, h, horizontal = false, u)
        for (i in 0 until n) {
            val yy = y0[i] + (vy[i] - y0[i]) * u.lumaBlend
            val cb = cb0[i] + (vcb[i] - cb0[i]) * u.chromaBlend
            val cr = cr0[i] + (vcr[i] - cr0[i]) * u.chromaBlend
            val r = (yy + cr).coerceIn(0f, 1f)
            val b = (yy + cb).coerceIn(0f, 1f)
            er[i] = r
            eb[i] = b
            eg[i] = ((yy - ColorMath.LR * r - ColorMath.LB * b) / ColorMath.LG).coerceIn(0f, 1f)
        }
    }

    private fun bilateralPass(
        y: FloatArray, cb: FloatArray, cr: FloatArray,
        oy: FloatArray, ocb: FloatArray, ocr: FloatArray,
        w: Int, h: Int, horizontal: Boolean, u: DevelopUniforms,
    ) {
        val kl = u.lumaKernel
        val kc = u.chromaKernel
        val invL = 1f / (2f * u.lumaRange * u.lumaRange)
        val invC = 1f / (2f * u.chromaRange * u.chromaRange)
        for (row in 0 until h) {
            for (col in 0 until w) {
                val i = row * w + col
                val ref = y[i]
                fun at(d: Int): Int = if (horizontal) row * w + (col + d).coerceIn(0, w - 1) else (row + d).coerceIn(0, h - 1) * w + col
                if (u.lumaNoise > 0f) {
                    var sum = 0f
                    var wsum = 0f
                    for (t in -kl.taps..kl.taps) {
                        val j = at(t * kl.stride)
                        val dy = y[j] - ref
                        val wt = kl.weights[abs(t)] * exp(-dy * dy * invL)
                        sum += wt * y[j]
                        wsum += wt
                    }
                    oy[i] = sum / wsum
                } else {
                    oy[i] = ref
                }
                if (u.colorNoise > 0f) {
                    var sb = 0f
                    var sr = 0f
                    var wsum = 0f
                    for (t in -kc.taps..kc.taps) {
                        val j = at(t * kc.stride)
                        val dy = y[j] - ref
                        val wt = kc.weights[abs(t)] * exp(-dy * dy * invC)
                        sb += wt * cb[j]
                        sr += wt * cr[j]
                        wsum += wt
                    }
                    ocb[i] = sb / wsum
                    ocr[i] = sr / wsum
                } else {
                    ocb[i] = cb[i]
                    ocr[i] = cr[i]
                }
            }
        }
    }
}
