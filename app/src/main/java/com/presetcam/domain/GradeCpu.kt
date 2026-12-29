package com.presetcam.domain

import com.presetcam.domain.look.LookLuts
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * CPU twin of the photo path of the GPU colour shader (`FilterShaders`): look LUT, tone, white
 * balance, split toning, saturation/vibrance, skin protection, black and white and grain. The
 * viewfinder-only stages (retouch-preview smoothing, focus peaking) are not part of it; photos never
 * use them.
 *
 * Two jobs: it is the reference the GPU output is checked against in tests, and it is the fallback
 * when a GPU render of a photo is rejected by [ImageResemblance] (R23), so a photo is never saved as
 * something that is not the photo.
 *
 * Works on ARGB_8888 pixels in place, one row range at a time, so the caller can process a 12 MP
 * photo in strips without a second full-size buffer.
 */
object GradeCpu {
    private const val LUMA_R = 0.2126f
    private const val LUMA_G = 0.7152f
    private const val LUMA_B = 0.0722f

    /**
     * Grades [argb] in place. [argb] holds rows [firstRow] until `firstRow + rows` of an image that is
     * [width] x [height] in full (the full size sets grain coordinates, exactly as the shader's vPos).
     */
    fun apply(argb: IntArray, width: Int, height: Int, firstRow: Int, rows: Int, grade: GradeParams, seed: Float) {
        require(argb.size >= width * rows) { "Buffer holds fewer than $rows rows of $width" }
        val ctx = Context(grade, width, height, seed)
        val px = FloatArray(3)
        for (row in 0 until rows) {
            val y = firstRow + row
            val base = row * width
            for (x in 0 until width) {
                val c = argb[base + x]
                px[0] = ((c shr 16) and 0xFF) / 255f
                px[1] = ((c shr 8) and 0xFF) / 255f
                px[2] = (c and 0xFF) / 255f
                ctx.shade(px, x, y)
                // Dither below half a step, as the shader does, so smooth skies don't band (R-013).
                val d = ditherAt(x, y)
                argb[base + x] = (c and 0xFF000000.toInt()) or
                    (toByte(px[0] + d) shl 16) or (toByte(px[1] + d) shl 8) or toByte(px[2] + d)
            }
        }
    }

    /** One pixel, 0..1 display RGB in [rgb], graded in place; ([x], [y]) is its position in the full image. */
    fun shade(grade: GradeParams, width: Int, height: Int, seed: Float, rgb: FloatArray, x: Int, y: Int) {
        Context(grade, width, height, seed).shade(rgb, x, y)
    }

    private fun toByte(v: Float): Int = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()

    /** Below half an 8-bit step; the shader's `hash(gl_FragCoord.xy * 1.37 + 11.0)` at the pixel's centre. */
    const val DITHER: Float = 0.4f / 255f

    fun ditherAt(x: Int, y: Int): Float = (hash((x + 0.5f) * 1.37f + 11f, (y + 0.5f) * 1.37f + 11f) * 2f - 1f) * DITHER

    /** Per-image constants of the shader's uniforms, computed once. */
    private class Context(val g: GradeParams, val width: Int, val height: Int, val seed: Float) {
        val lutLook: Look? = g.lut?.takeIf { g.lutOn && LookLuts.has(it) }
        val toneOn = !g.toneIsIdentity
        val tone: FloatArray = FloatArray(LookCurves.TONE_POINTS) { i -> g.tone.getOrElse(i) { i / (LookCurves.TONE_POINTS - 1f) } }
        val mono = g.monoAmount
        val cells: Pair<Float, Float> = grainCells(width, height)
        val graded = FloatArray(3)

        fun shade(px: FloatArray, x: Int, y: Int) {
            var r = px[0]
            var gr = px[1]
            var b = px[2]
            if (lutLook != null && g.lutStrength > 0f) {
                LookLuts.grade(lutLook, g.lutStrength, r, gr, b, graded, g.lutKeepNeutrals)
                r = graded[0]; gr = graded[1]; b = graded[2]
            }
            if (toneOn) {
                val y0 = luma(r, gr, b)
                val k = toneCurve(y0) / max(y0, 0.0001f)
                val sr = r * k; val sg = gr * k; val sb = b * k
                val edge = max(1f - smoothstep(0f, 0.03f, y0), smoothstep(0.9f, 1.05f, max(max(sr, sg), sb)))
                r = mix(sr, toneCurve(r), edge)
                gr = mix(sg, toneCurve(gr), edge)
                b = mix(sb, toneCurve(b), edge)
            }
            val srcR = r; val srcG = gr; val srcB = b
            val srcLuma = luma(r, gr, b)

            val wbEase = 0.75f * smoothstep(0.7f, 0.98f, srcLuma)
            var cr = r * mix(g.gains.r, 1f, wbEase)
            var cg = gr * mix(g.gains.g, 1f, wbEase)
            var cb = b * mix(g.gains.b, 1f, wbEase)

            var l = luma(cr, cg, cb)
            val preSplit = g.split * (1f - mono)
            val highTone = smoothstep(0.45f, 0.95f, l) * (1f - smoothstep(0.88f, 1f, l))
            val lowTone = (1f - smoothstep(0.05f, 0.55f, l)) * smoothstep(0f, 0.03f, l)
            cr += preSplit * (g.shadowTint.r * lowTone + g.highlightTint.r * highTone)
            cg += preSplit * (g.shadowTint.g * lowTone + g.highlightTint.g * highTone)
            cb += preSplit * (g.shadowTint.b * lowTone + g.highlightTint.b * highTone)

            l = luma(cr, cg, cb)
            val chroma = max(max(cr, cg), cb) - min(min(cr, cg), cb)
            var amount = g.saturation + g.vibrance * (1f - (chroma * 1.6f).coerceIn(0f, 1f))
            val extremes = smoothstep(0.88f, 1f, l) + 1f - smoothstep(0f, 0.06f, l)
            if (amount > 1f) amount = mix(amount, 1f, extremes.coerceIn(0f, 1f))
            val a = max(amount, 0f)
            cr = mix(l, cr, a); cg = mix(l, cg, a); cb = mix(l, cb, a)

            if (g.skinProtect > 0f) {
                val newLuma = max(luma(cr, cg, cb), 0f)
                val k = newLuma / max(srcLuma, 0.001f)
                val w = g.skinProtect * skinMask(srcR, srcG, srcB)
                cr = mix(cr, srcR * k, w); cg = mix(cg, srcG * k, w); cb = mix(cb, srcB * k, w)
            }

            if (mono > 0f) {
                val grey = cr * g.monoWeights.r + cg * g.monoWeights.g + cb * g.monoWeights.b
                cr = mix(cr, grey, mono); cg = mix(cg, grey, mono); cb = mix(cb, grey, mono)
                val post = g.split * mono
                val lo = 1f - smoothstep(0.05f, 0.55f, grey)
                val hi = smoothstep(0.45f, 0.95f, grey)
                cr += post * (g.shadowTint.r * lo + g.highlightTint.r * hi)
                cg += post * (g.shadowTint.g * lo + g.highlightTint.g * hi)
                cb += post * (g.shadowTint.b * lo + g.highlightTint.b * hi)
            }

            if (g.grain > 0f) {
                val lum = luma(cr, cg, cb)
                val px0 = (x + 0.5f) / width * cells.first + seed * 37f
                val py0 = (y + 0.5f) / height * cells.second + seed * 59f
                val noise = (valueNoise(px0, py0) - 0.5f) * 1.4f +
                    (hash(floor(px0 * 2.3f) + seed, floor(py0 * 2.3f) + seed) - 0.5f) * 0.6f
                val t = 2f * lum - 1f
                val midtones = 1f - t * t
                val d = noise * g.grain * 0.2f * (0.25f + 0.75f * midtones)
                cr += d; cg += d; cb += d
            }
            px[0] = cr.coerceIn(0f, 1f)
            px[1] = cg.coerceIn(0f, 1f)
            px[2] = cb.coerceIn(0f, 1f)
        }

        fun toneCurve(v: Float): Float {
            val t = v.coerceIn(0f, 1f) * (tone.size - 1)
            val i = floor(t).toInt().coerceIn(0, tone.size - 2)
            return mix(tone[i], tone[i + 1], t - i)
        }
    }

    internal fun luma(r: Float, g: Float, b: Float): Float = r * LUMA_R + g * LUMA_G + b * LUMA_B

    private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** The shader's skin mask (YCbCr ranges), on the source pixel. */
    internal fun skinMask(r: Float, g: Float, b: Float): Float {
        val y = luma(r, g, b)
        val cb = -0.1687f * r - 0.3313f * g + 0.5f * b
        val cr = 0.5f * r - 0.4187f * g - 0.0813f * b
        val inCr = smoothstep(0.015f, 0.045f, cr) * (1f - smoothstep(0.17f, 0.22f, cr))
        val inCb = smoothstep(-0.20f, -0.15f, cb) * (1f - smoothstep(-0.01f, 0.02f, cb))
        val inY = smoothstep(0.08f, 0.18f, y) * (1f - smoothstep(0.92f, 0.98f, y))
        return inCr * inCb * inY
    }

    private fun fract(v: Float): Float = v - floor(v)

    private fun hash(px: Float, py: Float): Float {
        var x = fract(px * 0.1031f)
        var y = fract(py * 0.1031f)
        var z = fract(px * 0.1031f)
        val d = x * (y + 33.33f) + y * (z + 33.33f) + z * (x + 33.33f)
        x += d; y += d; z += d
        return fract((x + y) * z)
    }

    private fun valueNoise(px: Float, py: Float): Float {
        val ix = floor(px); val iy = floor(py)
        val fx = px - ix; val fy = py - iy
        val ux = fx * fx * (3f - 2f * fx)
        val uy = fy * fy * (3f - 2f * fy)
        val a = hash(ix, iy)
        val b = hash(ix + 1f, iy)
        val c = hash(ix, iy + 1f)
        val d = hash(ix + 1f, iy + 1f)
        return mix(mix(a, b, ux), mix(c, d, ux), uy)
    }

    /** Same as `FilterShaders.grainCells`: grain cells sized against the short side. */
    private fun grainCells(width: Int, height: Int): Pair<Float, Float> {
        val short = min(width, height).coerceAtLeast(1).toFloat()
        return GRAIN_CELLS_SHORT_SIDE * width / short to GRAIN_CELLS_SHORT_SIDE * height / short
    }

    private const val GRAIN_CELLS_SHORT_SIDE = 900f
}

/**
 * Does a processed photo still look like the photo it came from? Compares luminance thumbnails:
 * any colour look, tone curve or black-and-white conversion keeps the picture's structure (high
 * correlation), while a wrong texture (the LUT atlas of R23: horizontal colour stripes), a black
 * frame or a garbled read-back does not.
 */
object ImageResemblance {
    const val THUMB: Int = 16
    private const val SAMPLES_PER_CELL: Int = 6

    /** Below this luminance spread (0..1) a thumbnail counts as flat: correlation means nothing there. */
    private const val FLAT_STD: Float = 0.02f

    /** A processed photo whose structure correlates less than this with its source is rejected. */
    const val MIN_CORRELATION: Float = 0.6f

    /**
     * A [THUMB] x [THUMB] luminance thumbnail of a [width] x [height] image, each cell the mean of a
     * few samples read with [pixel] (ARGB). Reads about 9 000 pixels whatever the image size, so it
     * needs no full-size buffer.
     */
    fun thumbnail(width: Int, height: Int, pixel: (Int, Int) -> Int): FloatArray {
        val out = FloatArray(THUMB * THUMB)
        for (cy in 0 until THUMB) for (cx in 0 until THUMB) {
            var sum = 0f
            for (sy in 0 until SAMPLES_PER_CELL) for (sx in 0 until SAMPLES_PER_CELL) {
                val x = (((cx + (sx + 0.5f) / SAMPLES_PER_CELL) / THUMB) * width).toInt().coerceIn(0, width - 1)
                val y = (((cy + (sy + 0.5f) / SAMPLES_PER_CELL) / THUMB) * height).toInt().coerceIn(0, height - 1)
                val c = pixel(x, y)
                sum += GradeCpu.luma(((c shr 16) and 0xFF) / 255f, ((c shr 8) and 0xFF) / 255f, (c and 0xFF) / 255f)
            }
            out[cy * THUMB + cx] = sum / (SAMPLES_PER_CELL * SAMPLES_PER_CELL)
        }
        return out
    }

    /** Pearson correlation of two thumbnails, or null when either is flat. */
    fun correlation(a: FloatArray, b: FloatArray): Float? {
        require(a.size == b.size && a.isNotEmpty())
        val ma = a.average().toFloat()
        val mb = b.average().toFloat()
        var cov = 0f
        var va = 0f
        var vb = 0f
        for (i in a.indices) {
            val da = a[i] - ma
            val db = b[i] - mb
            cov += da * db
            va += da * da
            vb += db * db
        }
        val sa = kotlin.math.sqrt(va / a.size)
        val sb = kotlin.math.sqrt(vb / b.size)
        if (sa < FLAT_STD || sb < FLAT_STD) return null
        return cov / (a.size * sa * sb)
    }

    /**
     * True when [output] still shows the picture of [input]. A flat source (a wall, a black frame) must
     * give a flat result, since any look keeps flat areas flat apart from grain.
     */
    fun resembles(input: FloatArray, output: FloatArray, minCorrelation: Float = MIN_CORRELATION): Boolean {
        val r = correlation(input, output)
        if (r != null) return r >= minCorrelation
        return spread(input) < FLAT_STD == spread(output) < FLAT_STD * 4
    }

    private fun spread(a: FloatArray): Float {
        val m = a.average().toFloat()
        var v = 0f
        for (x in a) v += (x - m) * (x - m)
        return kotlin.math.sqrt(v / a.size)
    }
}
