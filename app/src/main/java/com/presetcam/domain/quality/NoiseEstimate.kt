package com.presetcam.domain.quality

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Measures how much noise a finished photo still carries, so sharpening can follow the photo
 * itself (a clean daylight shot, a merged night shot, a noisy indoor single frame) instead of a
 * guess from the ISO. Works on luma (0..255) and returns a standard deviation in 8-bit levels.
 *
 * Method: Immerkær's fast noise variance estimate (1996). The 3×3 kernel
 * [1 −2 1; −2 4 −2; 1 −2 1] is the difference of two Laplacians, so it cancels flat areas,
 * gradients and most smooth shading (its response grows with the fourth power of frequency),
 * leaving mainly noise. The photo is cut into tiles; each tile's mean absolute response is an
 * upper bound on its noise, so a low percentile of the tile values is a robust estimate of the
 * noise floor: texture raises some tiles, never lowers them. Clipped and crushed tiles (no noise
 * left to see) are skipped.
 */
object NoiseEstimate {
    const val TILE: Int = 48
    private const val STEP: Int = 2
    private const val MIN_SAMPLES: Int = 64
    private const val PERCENTILE: Float = 0.1f
    private const val DARK_LIMIT: Float = 16f
    private const val BRIGHT_LIMIT: Float = 238f

    /** The kernel's response to white noise has σ·6 spread, so E|r| = 6σ·√(2/π). */
    private val MEAN_ABS_TO_SIGMA: Float = (sqrt(Math.PI / 2.0) / 6.0).toFloat()

    /**
     * The noise of a photo the camera enlarged from a crop: the larger of [sigma] (one-pixel grain)
     * and [coarseSigma] (grain two pixels wide). Such a photo (digital zoom with RAW + JPEG,
     * review C2: the Concert 2x frame read 0.7 fine and 3.05 coarse) carries its grain as blobs
     * two or more pixels wide, which the fine kernel cannot see and the texture sharpening would
     * draw into worms. Only for a photo known to be enlarged: in a soft photo taken at full size
     * with texture edge to edge, the texture also reads high at the coarse scale.
     */
    fun effective(source: PixelRows): Float = max(sigma(source), coarseSigma(source))

    /**
     * [sigma] measured on the photo binned 2×2 (each sample the mean of four pixels), in 8-bit
     * luma levels of the binned samples, over the same tiles of the photo. White one-pixel noise
     * of σ reads σ/2 here; grain enlarged 2× from a crop reads about its own σ, as the crop
     * captured it.
     */
    fun coarseSigma(source: PixelRows): Float {
        val w = source.width / 2
        val h = source.height / 2
        if (w < 3 || h < 3) return 0f
        val tile = TILE / 2
        val tilesX = (w + tile - 1) / tile
        val tilesY = (h + tile - 1) / tile
        val sumAbs = FloatArray(tilesX * tilesY)
        val sumLuma = FloatArray(tilesX * tilesY)
        val count = IntArray(tilesX * tilesY)
        val src = IntArray(source.width * 6)
        val bin = FloatArray(w * 3)
        var y = 1
        while (y < h - 1) {
            source.read(2 * (y - 1), 6, src)
            for (r in 0 until 3) {
                val a = 2 * r * source.width
                val b = a + source.width
                for (x in 0 until w) {
                    val i = 2 * x
                    bin[r * w + x] = 0.25f * (luma(src[a + i]) + luma(src[a + i + 1]) + luma(src[b + i]) + luma(src[b + i + 1]))
                }
            }
            val tileRow = (y / tile) * tilesX
            var x = 1
            while (x < w - 1) {
                val c = bin[w + x]
                val edges = bin[w + x - 1] + bin[w + x + 1] + bin[x] + bin[2 * w + x]
                val corners = bin[x - 1] + bin[x + 1] + bin[2 * w + x - 1] + bin[2 * w + x + 1]
                val t = tileRow + x / tile
                sumAbs[t] += abs(4f * c - 2f * edges + corners)
                sumLuma[t] += c
                count[t]++
                x += STEP
            }
            y += STEP
        }
        return floor(sumAbs, sumLuma, count, MIN_SAMPLES / 4)
    }

    /** Noise standard deviation in 8-bit luma levels; 0 for a photo too small or too flat to tell. */
    fun sigma(source: PixelRows): Float {
        val w = source.width
        val h = source.height
        if (w < 3 || h < 3) return 0f
        val tilesX = (w + TILE - 1) / TILE
        val tilesY = (h + TILE - 1) / TILE
        val sumAbs = FloatArray(tilesX * tilesY)
        val sumLuma = FloatArray(tilesX * tilesY)
        val count = IntArray(tilesX * tilesY)
        val rows = IntArray(w * 3)
        var y = 1
        while (y < h - 1) {
            source.read(y - 1, 3, rows)
            val tileRow = (y / TILE) * tilesX
            var x = 1
            while (x < w - 1) {
                val c = luma(rows[w + x])
                val edges = luma(rows[w + x - 1]) + luma(rows[w + x + 1]) + luma(rows[x]) + luma(rows[2 * w + x])
                val corners = luma(rows[x - 1]) + luma(rows[x + 1]) + luma(rows[2 * w + x - 1]) + luma(rows[2 * w + x + 1])
                val t = tileRow + x / TILE
                sumAbs[t] += abs(4f * c - 2f * edges + corners)
                sumLuma[t] += c
                count[t]++
                x += STEP
            }
            y += STEP
        }
        return floor(sumAbs, sumLuma, count, MIN_SAMPLES)
    }

    /** The low percentile of the tiles' mean kernel response, as a σ: the photo's noise floor. */
    private fun floor(sumAbs: FloatArray, sumLuma: FloatArray, count: IntArray, minSamples: Int): Float {
        val values = ArrayList<Float>(count.size)
        for (t in count.indices) {
            val n = count[t]
            if (n < minSamples) continue
            val meanLuma = sumLuma[t] / n
            if (meanLuma < DARK_LIMIT || meanLuma > BRIGHT_LIMIT) continue
            values += sumAbs[t] / n
        }
        if (values.isEmpty()) return 0f
        values.sort()
        val pick = values[((values.size - 1) * PERCENTILE).toInt()]
        return max(0f, pick * MEAN_ABS_TO_SIGMA)
    }

    /**
     * Colour (chroma) noise in 8-bit Cb/Cr levels. After the camera's own noise reduction, colour
     * noise in a phone JPEG is blotches 4 to 8 pixels wide (colour is stored at half resolution and
     * smoothed), which the fine-scale kernel of [sigma] barely sees. So each sampled tile is
     * compared with its own Gaussian-smoothed colour (σ [CHROMA_BLUR_SIGMA], the scale colour noise
     * reduction works at), and the RMS difference of a low percentile of tiles is the estimate:
     * colourful detail raises some tiles, never lowers them. Measured on the phone run (Dec 25):
     * clean daylight-room shots 0.6 to 1.2, ISO 2700 to 3500 single frames 3 to 5.
     */
    fun chromaSigma(source: PixelRows): Float {
        val w = source.width
        val h = source.height
        val k = CHROMA_KERNEL
        val r = k.size / 2
        val span = TILE + 2 * r
        if (w < span || h < span) return 0f
        val bands = min(CHROMA_SAMPLE_ROWS, max(1, (h - span) / TILE + 1))
        val cols = min(CHROMA_SAMPLE_COLS, max(1, (w - span) / TILE + 1))
        val band = IntArray(w * span)
        val cb = FloatArray(span * span)
        val cr = FloatArray(span * span)
        val tmpB = FloatArray(span * TILE)
        val tmpR = FloatArray(span * TILE)
        val values = ArrayList<Float>(bands * cols)
        for (by in 0 until bands) {
            val top = if (bands == 1) 0 else (h - span).toLong().times(by).div(bands - 1).toInt()
            source.read(top, span, band)
            for (bx in 0 until cols) {
                val left = if (cols == 1) 0 else (w - span).toLong().times(bx).div(cols - 1).toInt()
                var lumaSum = 0f
                for (yy in 0 until span) {
                    val row = yy * w + left
                    for (xx in 0 until span) {
                        val p = band[row + xx]
                        cb[yy * span + xx] = chroma(p, 0)
                        cr[yy * span + xx] = chroma(p, 1)
                        if (yy >= r && yy < r + TILE && xx >= r && xx < r + TILE) lumaSum += luma(p)
                    }
                }
                val meanLuma = lumaSum / (TILE * TILE)
                if (meanLuma < DARK_LIMIT || meanLuma > BRIGHT_LIMIT) continue
                // Horizontal pass for the inner columns, then vertical for the inner rows.
                for (yy in 0 until span) {
                    for (xx in 0 until TILE) {
                        var sb = 0f
                        var sr = 0f
                        for (j in k.indices) {
                            val i = yy * span + xx + j
                            sb += k[j] * cb[i]
                            sr += k[j] * cr[i]
                        }
                        tmpB[yy * TILE + xx] = sb
                        tmpR[yy * TILE + xx] = sr
                    }
                }
                var sq = 0.0
                for (yy in 0 until TILE) {
                    for (xx in 0 until TILE) {
                        var sb = 0f
                        var sr = 0f
                        for (j in k.indices) {
                            val i = (yy + j) * TILE + xx
                            sb += k[j] * tmpB[i]
                            sr += k[j] * tmpR[i]
                        }
                        val c = (yy + r) * span + xx + r
                        val db = cb[c] - sb
                        val dr = cr[c] - sr
                        sq += db * db + dr * dr
                    }
                }
                values += sqrt(sq / (TILE * TILE)).toFloat()
            }
        }
        if (values.isEmpty()) return 0f
        values.sort()
        // Both channels count, so the RMS of the pair is √2 times one channel's σ.
        return values[((values.size - 1) * CHROMA_PERCENTILE).toInt()] / sqrt(2f)
    }

    /** Scale (pixels) of colour noise reduction and of its noise measurement. */
    const val CHROMA_BLUR_SIGMA: Double = 4.0

    /** Normalised Gaussian of σ [CHROMA_BLUR_SIGMA], radius 3σ. */
    val CHROMA_KERNEL: FloatArray = run {
        val radius = kotlin.math.ceil(CHROMA_BLUR_SIGMA * 3.0).toInt()
        val k = FloatArray(radius * 2 + 1) { i -> kotlin.math.exp(-((i - radius) * (i - radius)) / (2.0 * CHROMA_BLUR_SIGMA * CHROMA_BLUR_SIGMA)).toFloat() }
        val sum = k.sum()
        for (i in k.indices) k[i] /= sum
        k
    }

    private const val CHROMA_SAMPLE_ROWS: Int = 16
    private const val CHROMA_SAMPLE_COLS: Int = 20
    private const val CHROMA_PERCENTILE: Float = 0.25f

    /** BT.601 Cb ([channel] 0) or Cr (1) of a packed sRGB pixel, centred on 0. */
    fun chroma(argb: Int, channel: Int): Float {
        val r = ((argb shr 16) and 0xFF).toFloat()
        val g = ((argb shr 8) and 0xFF).toFloat()
        val b = (argb and 0xFF).toFloat()
        return if (channel == 0) -0.168736f * r - 0.331264f * g + 0.5f * b else 0.5f * r - 0.418688f * g - 0.081312f * b
    }

    /** Rec. 709 luma of a packed sRGB pixel, 0..255. */
    fun luma(argb: Int): Float =
        ((argb shr 16) and 0xFF) * 0.2126f + ((argb shr 8) and 0xFF) * 0.7152f + (argb and 0xFF) * 0.0722f
}
