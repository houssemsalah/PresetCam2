package com.presetcam.domain.quality

import com.presetcam.domain.settings.NoiseReduction
import com.presetcam.domain.settings.Sharpening
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * What the capture finishing pass may do to a photo, from the camera settings.
 *
 * @property detail sharpening ceiling, 0 = off ([LIGHT_DETAIL] or [FULL_DETAIL] from the
 *   Sharpening setting); the photo's own noise lowers it further.
 * @property skinTone balance skin tones on the faces found (Protect skin tones, auto white balance).
 * @property highlightRolloff near-white highlights fade to clean white instead of a coloured band.
 * @property colourNoise remove the colour speckle a high-ISO single frame keeps after the
 *   camera's own noise reduction (Lightroom's Color noise reduction), measured per photo.
 * @property greenCast take out the green cast a fixed white balance leaves under LED and
 *   fluorescent light ([TintCast]), measured per photo.
 * @property lumaNoise clean the luma grain a single frame still carries after the phone's own
 *   noise reduction ([CaptureDenoise]), measured per photo; a clean photo is left as it is.
 * @property restoreThirds the photo was taken this many thirds darker to keep its highlights
 *   (Portrait's highlight priority); [ExposureRestore] develops the middle tones back. 0 = none.
 * @property enlargedCrop the camera made this photo by enlarging a crop (RAW + JPEG at a zoom
 *   between lenses, [com.presetcam.domain.LensMap.rawStreamEnlargement]), so its grain is blobs two
 *   pixels wide: noise is read at both scales ([NoiseEstimate.effective]), review C2.
 */
data class FinishSettings(
    val detail: Float = 0f,
    val skinTone: Boolean = false,
    val highlightRolloff: Boolean = true,
    val colourNoise: Boolean = false,
    val greenCast: Boolean = false,
    val lumaNoise: Boolean = false,
    val restoreThirds: Int = 0,
    val enlargedCrop: Boolean = false,
) {
    val isNoOp: Boolean get() = detail <= 0f && !skinTone && !highlightRolloff && !colourNoise && !greenCast && !lumaNoise && restoreThirds >= 0

    /** Worth reading and rewriting a photo for on its own (the highlight step only rides along). */
    val worthAPass: Boolean get() = detail > 0f || skinTone || colourNoise || greenCast || lumaNoise || restoreThirds < 0

    companion object {
        const val LIGHT_DETAIL: Float = 0.3f
        const val FULL_DETAIL: Float = 0.5f

        val NONE: FinishSettings = FinishSettings(detail = 0f, skinTone = false, highlightRolloff = false)

        /**
         * Settings for one capture. Original ([original]) stays exactly the phone's photo, and so
         * do the phone's own Night, Portrait and other vendor modes ([vendorMode]). Black and white
         * looks ([mono]) skip the skin step; a white balance the user chose ([autoWhiteBalance]
         * false) is their colour, so skin is left alone too. A merged photo ([merged]: Night,
         * Smart Auto stacks) was already sharpened to its frame count by the merge, so it only
         * gets the colour steps. Luma noise reduction ([lumaNoise]) is for single frames only (a merge
         * averaged its grain away), and never with the Minimal noise reduction setting
         * ([noiseReduction]), whose promise is the grain kept on every shot.
         *
         * The amounts are deliberately gentler than Lightroom's defaults: the phone's own edge
         * enhancement (EDGE_MODE from the same setting) already lifts the finest edges, so this
         * pass mainly brings back the texture that noise reduction flattens.
         */
        fun forCapture(
            original: Boolean,
            mono: Boolean,
            sharpening: Sharpening,
            protectSkinTones: Boolean,
            autoWhiteBalance: Boolean,
            vendorMode: Boolean,
            merged: Boolean = false,
            /** The preset fixes the white balance to an illuminant or a colour temperature with no tint of its own. */
            fixedWhiteBalance: Boolean = false,
            noiseReduction: NoiseReduction,
            /**
             * Thirds of a stop the vendor photo was taken darker by highlight priority (0 or
             * negative). The develop step is the only one a vendor photo gets: it gives back the
             * middle tones that Lumora's own exposure change took, so the photo stays the phone's.
             */
            vendorRestoreThirds: Int = 0,
        ): FinishSettings {
            if (vendorMode) return NONE.copy(restoreThirds = vendorRestoreThirds.coerceAtMost(0))
            if (original) return NONE
            return FinishSettings(
                detail = if (merged) 0f else when (sharpening) {
                    Sharpening.OFF -> 0f
                    Sharpening.LIGHT -> LIGHT_DETAIL
                    Sharpening.FULL -> FULL_DETAIL
                },
                skinTone = protectSkinTones && autoWhiteBalance && !mono,
                highlightRolloff = true,
                // A merged photo averaged its colour noise away already; a mono look has no colour.
                colourNoise = !merged && !mono,
                greenCast = fixedWhiteBalance && !mono,
                lumaNoise = !merged && noiseReduction != NoiseReduction.MINIMAL,
            )
        }
    }
}

/** The finishing pass measured for one photo. */
data class FinishPlan(
    /** Sharpening amount after the noise gate. */
    val detail: Float,
    /** Detail smaller than this (8-bit luma levels) is treated as noise and left alone. */
    val coring: Float,
    /** Measured noise, 8-bit luma levels. */
    val noise: Float,
    val skin: SkinCorrection?,
    val highlight: Boolean,
    /** Measured colour noise, 8-bit Cb/Cr levels; colour noise reduction runs when above [CaptureFinish.CHROMA_MIN]. */
    val chromaNoise: Float = 0f,
    /** Linear-light gain on green that takes out a fixed white balance's green cast; 1 = none ([TintCast]). */
    val greenGain: Float = 1f,
    /** Luma noise reduction drawn first ([CaptureDenoise]); 0 = none. */
    val lumaAmount: Float = 0f,
    /** Noise measured before that reduction, 8-bit luma levels (equal to [noise] when there was none). */
    val noiseBefore: Float = noise,
    /** [FinishSettings.restoreThirds]: the develop step, drawn before every other step. */
    val restoreThirds: Int = 0,
) {
    val colourNoise: Boolean get() = chromaNoise >= CaptureFinish.CHROMA_MIN

    /** Nothing left for [CaptureFinish.apply] (the luma pass, [lumaAmount], runs before it in [CaptureFinish.run]). */
    val isNoOp: Boolean get() = detail <= 0f && skin == null && !highlight && !colourNoise && greenGain >= 1f && restoreThirds >= 0
}

/**
 * The finishing pass every photo gets after capture (ledger 6.6), before the look:
 *
 * 1. **Detail**: luma-only two-band sharpening (fine detail at radius about 1 px, texture at
 *    about 2 px) in the style of Lightroom's capture sharpening, never on colour, so no colour
 *    fringes. Detail under the photo's measured noise level is cored out, so noise is not
 *    sharpened; the amount drops as noise rises; skin gets 40% (pores stay, no crunch); deep
 *    shadows and near-white highlights get less. Every result is held within the 3×3
 *    neighbourhood's range plus [OVERSHOOT] levels, so edges get crisper without halos.
 * 1b. **Colour noise**: Cb and Cr are smoothed with a Gaussian (σ 4 px) and the difference
 *    from the smooth colour is cored at about 4× the measured colour noise, so speckle within the
 *    noise goes while real colour edges (a red label on white) pass whole. Luma is never touched,
 *    so no detail is lost; this is what Lightroom's Color noise reduction and the phones' own
 *    chroma denoise do, and what a fast-shutter indoor shot most visibly lacks.
 * 2. **Skin tones**: [SkinToneBalance] when the faces' skin is outside the natural band.
 * 3. **Highlight roll-off**: where a bright, pale colour approaches white (sunlit skin shine,
 *    sky by the sun, a white shirt in warm light), clipping of one channel makes a yellow,
 *    cyan or pink band at the edge of the white. Those colours fade smoothly into white, as
 *    film's shoulder does; saturated bright colours (a yellow flower, a red sign) keep theirs.
 *
 * Works strip by strip, so memory stays small at 50 MP and strips can run in parallel.
 */
object CaptureFinish {
    /** Noise level (8-bit) at which sharpening is halved. */
    const val NOISE_HALF: Float = 3f

    /** Sharpening's coring, as a multiple of the measured noise: detail smaller than this is left alone. */
    const val CORING_PER_NOISE: Float = 2f
    const val OVERSHOOT: Float = 2.5f
    const val SKIN_DETAIL: Float = 0.4f
    const val TEXTURE_BAND: Float = 0.8f
    const val ROLLOFF: Float = 0.5f
    const val STRIP_ROWS: Int = 96

    /**
     * Colour noise (8-bit Cb/Cr σ, [NoiseEstimate.chromaSigma]) below which colour noise reduction
     * is skipped: clean shots measure 0.6 to 1.2, so they keep every colour exactly.
     */
    const val CHROMA_MIN: Float = 1.8f

    /** Colour differences up to this many times the colour noise count as noise. */
    const val CHROMA_CORING: Float = 4f

    private const val SIGMA_FINE: Double = 0.9
    private const val SIGMA_TEXTURE: Double = 2.2
    private val KERNEL_FINE: FloatArray = gaussian(SIGMA_FINE)
    private val KERNEL_TEXTURE: FloatArray = gaussian(SIGMA_TEXTURE)

    /**
     * Box radius for the colour blur: three box passes of width 2·4+1 make a near-Gaussian of
     * σ ≈ 4.5 px at a constant cost per pixel (a true 25-tap Gaussian took 2.4 s per 12 MP photo).
     */
    const val CHROMA_BOX_RADIUS: Int = 4

    /** Rows above and below a strip needed by the widest blur plus the 3×3 range. */
    val MARGIN: Int = max(KERNEL_TEXTURE.size / 2, 3 * CHROMA_BOX_RADIUS) + 1

    /**
     * Bytes [apply] needs on top of the photo itself with [threads] strips in flight: the boundary
     * snapshot plus each strip's pixels and its luma, blurs and output.
     */
    fun workingBytes(width: Int, height: Int, threads: Int, stripRows: Int = STRIP_ROWS): Long {
        val strips = (height + stripRows - 1) / stripRows
        val snapshot = (strips - 1).coerceAtLeast(0).toLong() * 2 * MARGIN * width * 4
        val stripPixels = (stripRows + 2L * MARGIN) * width
        // ext + own ints, luma + two blur results + one blur scratch floats, two chroma planes and
        // their two blurs, and headroom.
        val perStrip = stripPixels * 4 * 11
        return snapshot + perStrip * threads.coerceAtLeast(1)
    }

    /** Measures [source] and decides what to do; [faces] are photo pixel boxes (may be empty). */
    fun plan(source: PixelRows, settings: FinishSettings, faces: List<Region>): FinishPlan {
        // An enlarged crop hides its grain from the one-pixel reading (review C2); a photo taken at
        // full size keeps that reading, so texture edge to edge is never mistaken for grain.
        val noise = when {
            settings.detail <= 0f && !settings.lumaNoise -> 0f
            settings.enlargedCrop -> NoiseEstimate.effective(source)
            else -> NoiseEstimate.sigma(source)
        }
        val gate = 1f / (1f + (noise / NOISE_HALF) * (noise / NOISE_HALF))
        val skin = if (settings.skinTone && faces.isNotEmpty()) SkinToneBalance.measure(source, faces) else null
        val chromaNoise = if (settings.colourNoise) NoiseEstimate.chromaSigma(source) else 0f
        val greenGain = if (settings.greenCast) TintCast.greenGain(source) else 1f
        return FinishPlan(
            detail = settings.detail * gate,
            coring = max(0.8f, CORING_PER_NOISE * noise),
            noise = noise,
            skin = skin,
            highlight = settings.highlightRolloff,
            chromaNoise = chromaNoise,
            greenGain = greenGain,
            lumaAmount = if (settings.lumaNoise) CaptureDenoise.amountFor(noise) else 0f,
            restoreThirds = settings.restoreThirds.coerceAtMost(0),
        )
    }

    /**
     * The whole pass on [target] in place: measures, reduces the luma noise first when the photo
     * needs it ([CaptureDenoise]), measures again (so sharpening's noise gate and the colour step
     * see the cleaned photo, not the grain that was removed), then [apply]. Returns what was done,
     * or null when nothing was.
     */
    fun run(
        target: PixelRows,
        settings: FinishSettings,
        faces: List<Region>,
        stripRows: Int = STRIP_ROWS,
        parallel: (count: Int, task: (Int) -> Unit) -> Unit = { n, task -> for (i in 0 until n) task(i) },
    ): FinishPlan? {
        val first = plan(target, settings, faces)
        val done = if (first.lumaAmount > 0f) {
            CaptureDenoise.apply(target, first.lumaAmount, first.noise, parallel)
            val cleaned = plan(target, settings.copy(lumaNoise = false), faces)
            // Coring stays at the grain the photo had: the few outliers noise reduction leaves are
            // of that size, and sharpening cored at the new, lower level would draw them back as
            // specks. The gain still follows the cleaned photo, which brings back the texture.
            cleaned.copy(coring = max(cleaned.coring, CORING_PER_NOISE * first.noise), lumaAmount = first.lumaAmount, noiseBefore = first.noise)
        } else {
            first
        }
        if (done.isNoOp && done.lumaAmount <= 0f) return null
        apply(target, done, stripRows, parallel)
        return done
    }

    /**
     * Applies [plan] to [target] in place. [parallel] runs `task(i)` for i in 0 until count, in any
     * order and on any threads (default: one after another). Reads and writes of [target] are
     * serialised, so it need not be thread-safe.
     */
    fun apply(
        target: PixelRows,
        plan: FinishPlan,
        stripRows: Int = STRIP_ROWS,
        parallel: (count: Int, task: (Int) -> Unit) -> Unit = { n, task -> for (i in 0 until n) task(i) },
    ) {
        if (plan.isNoOp) return
        val w = target.width
        val h = target.height
        val strips = (h + stripRows - 1) / stripRows
        val m = MARGIN
        // Rows next to a strip boundary as captured, so a strip never reads a neighbour's output.
        val boundary = HashMap<Int, IntArray>()
        for (s in 1 until strips) {
            val y = s * stripRows
            for (yy in max(0, y - m) until min(h, y + m)) {
                if (yy !in boundary) boundary[yy] = IntArray(w).also { target.read(yy, 1, it) }
            }
        }
        val lock = Any()
        parallel(strips) { s ->
            val y0 = s * stripRows
            val y1 = min(h, y0 + stripRows)
            val e0 = max(0, y0 - m)
            val e1 = min(h, y1 + m)
            val ext = IntArray((e1 - e0) * w)
            // Own rows from the target, margin rows from the snapshot.
            val own = IntArray((y1 - y0) * w)
            synchronized(lock) { target.read(y0, y1 - y0, own) }
            for (yy in e0 until e1) {
                val dst = (yy - e0) * w
                if (yy in y0 until y1) {
                    System.arraycopy(own, (yy - y0) * w, ext, dst, w)
                } else {
                    System.arraycopy(boundary.getValue(yy), 0, ext, dst, w)
                }
            }
            processStrip(ext, w, e0, e1, y0, y1, plan, own)
            synchronized(lock) { target.write(y0, y1 - y0, own) }
        }
    }

    /** Finishes rows [y0, y1) into [out], reading [ext] (rows [e0, e1)). */
    private fun processStrip(ext: IntArray, w: Int, e0: Int, e1: Int, y0: Int, y1: Int, plan: FinishPlan, out: IntArray) {
        val rows = e1 - e0
        // The develop step first (ext is this strip's own copy), so every later step sees the developed photo.
        if (plan.restoreThirds < 0) {
            val curve = ExposureRestore.lut(plan.restoreThirds)
            for (i in ext.indices) {
                val p = ext[i]
                ext[i] = (p and ALPHA) or (to8(curve[(p shr 16) and 0xFF]) shl 16) or (to8(curve[(p shr 8) and 0xFF]) shl 8) or to8(curve[p and 0xFF])
            }
        }
        val sharpen = plan.detail > 0f
        val luma = FloatArray(rows * w)
        for (i in luma.indices) luma[i] = NoiseEstimate.luma(ext[i])
        var fine: FloatArray? = null
        var texture: FloatArray? = null
        if (sharpen) {
            fine = blur(luma, w, rows, KERNEL_FINE, y0 - e0, y1 - e0)
            texture = blur(luma, w, rows, KERNEL_TEXTURE, y0 - e0, y1 - e0)
        }
        var cbSmooth: FloatArray? = null
        var crSmooth: FloatArray? = null
        var cbRaw: FloatArray? = null
        var crRaw: FloatArray? = null
        if (plan.colourNoise) {
            val cb = FloatArray(rows * w)
            val cr = FloatArray(rows * w)
            for (i in cb.indices) {
                cb[i] = NoiseEstimate.chroma(ext[i], 0)
                cr[i] = NoiseEstimate.chroma(ext[i], 1)
            }
            cbRaw = cb
            crRaw = cr
            cbSmooth = boxBlur3(cb, w, rows, CHROMA_BOX_RADIUS)
            crSmooth = boxBlur3(cr, w, rows, CHROMA_BOX_RADIUS)
        }
        val t4Chroma = pow4(CHROMA_CORING * plan.chromaNoise)
        val lab = FloatArray(3)
        val ab = FloatArray(2)
        val rgb = FloatArray(3)
        val amount = plan.detail
        val t4Fine = pow4(plan.coring)
        val t4Texture = pow4(plan.coring * 0.7f)
        val skin = plan.skin
        val greenK = TintCast.encodedGain(plan.greenGain)
        for (y in y0 until y1) {
            val ry = y - e0
            for (x in 0 until w) {
                val i = ry * w + x
                val p = ext[i]
                var r = ((p shr 16) and 0xFF).toFloat()
                var g = ((p shr 8) and 0xFF).toFloat()
                var b = (p and 0xFF).toFloat()

                if (cbRaw != null) {
                    // Cored colour difference: within the noise it goes, beyond it it stays.
                    val dCb = cbRaw[i] - cbSmooth!![i]
                    val dCr = crRaw!![i] - crSmooth!![i]
                    val q = pow4(kotlin.math.sqrt(dCb * dCb + dCr * dCr))
                    val keep = q / (q + t4Chroma)
                    val nCb = cbSmooth[i] + dCb * keep
                    val nCr = crSmooth!![i] + dCr * keep
                    val yy = 0.299f * r + 0.587f * g + 0.114f * b
                    r = yy + 1.402f * nCr
                    g = yy - 0.344136f * nCb - 0.714136f * nCr
                    b = yy + 1.772f * nCb
                }

                // Before skin and highlights, so both see the colour without the lamp's green.
                if (greenK < 1f) g *= greenK

                var skinW = 0f
                if (skin != null && r >= b && r >= g * 0.95f) {
                    FastOklab.fromArgb(p, lab)
                    skinW = SkinToneBalance.weight(skin, lab[0], lab[1], lab[2])
                    if (skinW > 0.01f) {
                        SkinToneBalance.shift(skin, skinW, lab[1], lab[2], ab)
                        FastOklab.toSrgb(lab[0], ab[0], ab[1], rgb)
                        r = rgb[0]
                        g = rgb[1]
                        b = rgb[2]
                    }
                }

                if (sharpen) {
                    val yv = luma[i]
                    val d1 = yv - fine!![i]
                    val d2 = fine[i] - texture!![i]
                    // Soft coring with a steep knee: detail well above the noise passes whole,
                    // detail at the noise level is mostly dropped.
                    val q1 = pow4(d1)
                    val q2 = pow4(d2)
                    val c1 = d1 * q1 / (q1 + t4Fine)
                    val c2 = d2 * q2 / (q2 + t4Texture)
                    val skinMask = if (skin != null) max(skinW, quickSkin(p)) else quickSkin(p)
                    val mask = SkinToneBalance.smoothstep(4f, 30f, yv) * (1f - SkinToneBalance.smoothstep(215f, 252f, yv)) *
                        (1f - (1f - SKIN_DETAIL) * skinMask)
                    val delta = amount * (c1 + TEXTURE_BAND * c2) * mask
                    if (delta != 0f) {
                        var lo = yv
                        var hi = yv
                        for (dy in -1..1) {
                            val row = (ry + dy).coerceIn(0, rows - 1) * w
                            for (dx in -1..1) {
                                val v = luma[row + (x + dx).coerceIn(0, w - 1)]
                                if (v < lo) lo = v
                                if (v > hi) hi = v
                            }
                        }
                        val ny = (yv + delta).coerceIn(lo - OVERSHOOT, hi + OVERSHOOT)
                        val dyv = ny - yv
                        r += dyv
                        g += dyv
                        b += dyv
                    }
                }

                if (plan.highlight) {
                    val mx = max(r, max(g, b))
                    if (mx > HIGHLIGHT_START) {
                        val mn = min(r, min(g, b))
                        val k = ROLLOFF * SkinToneBalance.smoothstep(HIGHLIGHT_START, 255f, mx) *
                            SkinToneBalance.smoothstep(0.45f, 0.8f, mn / mx)
                        r += (mx - r) * k
                        g += (mx - g) * k
                        b += (mx - b) * k
                    }
                }

                out[(y - y0) * w + x] = (p and ALPHA) or (to8(r) shl 16) or (to8(g) shl 8) or to8(b)
            }
        }
    }

    /** Max channel above which pale colours start fading to white. */
    const val HIGHLIGHT_START: Float = 229f

    private const val ALPHA: Int = -0x1000000

    private fun pow4(v: Float): Float {
        val s = v * v
        return s * s
    }

    private fun to8(v: Float): Int = (v + 0.5f).toInt().coerceIn(0, 255)

    /**
     * Rough skin likelihood from YCbCr (Chai and Ngan's skin cluster), 0..1, cheap enough for
     * every pixel. Only used to soften sharpening on skin.
     */
    fun quickSkin(p: Int): Float {
        val r = ((p shr 16) and 0xFF).toFloat()
        val g = ((p shr 8) and 0xFF).toFloat()
        val b = (p and 0xFF).toFloat()
        val cb = 128f - 0.168736f * r - 0.331264f * g + 0.5f * b
        val cr = 128f + 0.5f * r - 0.418688f * g - 0.081312f * b
        val inCb = SkinToneBalance.smoothstep(72f, 80f, cb) * (1f - SkinToneBalance.smoothstep(124f, 132f, cb))
        val inCr = SkinToneBalance.smoothstep(130f, 138f, cr) * (1f - SkinToneBalance.smoothstep(170f, 178f, cr))
        return inCb * inCr
    }

    /**
     * Separable Gaussian of [src] ([w]×[rows]); the vertical pass only fills rows [r0, r1)
     * (the rest of the result is unused). Edges repeat the border pixel.
     */
    private fun blur(src: FloatArray, w: Int, rows: Int, k: FloatArray, r0: Int, r1: Int): FloatArray {
        val radius = k.size / 2
        val tmp = FloatArray(src.size)
        for (y in 0 until rows) {
            val row = y * w
            for (x in 0 until w) {
                var s = 0f
                for (j in k.indices) s += k[j] * src[row + (x + j - radius).coerceIn(0, w - 1)]
                tmp[row + x] = s
            }
        }
        val out = FloatArray(src.size)
        for (y in r0 until r1) {
            for (x in 0 until w) {
                var s = 0f
                for (j in k.indices) s += k[j] * tmp[(y + j - radius).coerceIn(0, rows - 1) * w + x]
                out[y * w + x] = s
            }
        }
        return out
    }

    /**
     * Three passes of a box filter of radius [radius] each way (running sums, edges repeat the
     * border), a close match to a Gaussian of σ = √(3·((2r+1)² − 1)/12) at constant cost.
     */
    private fun boxBlur3(src: FloatArray, w: Int, rows: Int, radius: Int): FloatArray {
        var a = src.copyOf()
        var b = FloatArray(src.size)
        val norm = 1f / (2 * radius + 1)
        repeat(3) {
            for (y in 0 until rows) {
                val row = y * w
                var sum = 0f
                for (j in -radius..radius) sum += a[row + j.coerceIn(0, w - 1)]
                for (x in 0 until w) {
                    b[row + x] = sum * norm
                    sum += a[row + (x + radius + 1).coerceAtMost(w - 1)] - a[row + (x - radius).coerceAtLeast(0)]
                }
            }
            val t = a; a = b; b = t
        }
        repeat(3) {
            for (x in 0 until w) {
                var sum = 0f
                for (j in -radius..radius) sum += a[j.coerceIn(0, rows - 1) * w + x]
                for (y in 0 until rows) {
                    b[y * w + x] = sum * norm
                    sum += a[(y + radius + 1).coerceAtMost(rows - 1) * w + x] - a[(y - radius).coerceAtLeast(0) * w + x]
                }
            }
            val t = a; a = b; b = t
        }
        return a
    }

    private fun gaussian(sigma: Double): FloatArray {
        val radius = kotlin.math.ceil(sigma * 3.0).toInt()
        val k = FloatArray(radius * 2 + 1) { i -> exp(-((i - radius) * (i - radius)) / (2.0 * sigma * sigma)).toFloat() }
        val sum = k.sum()
        for (i in k.indices) k[i] /= sum
        return k
    }
}
