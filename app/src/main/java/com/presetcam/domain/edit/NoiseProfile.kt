package com.presetcam.domain.edit

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.RgbImage
import java.util.Random
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * The photo's luma noise at the scales of [Wavelet]: for each detail level and each of [BINS]
 * brightness bands, the standard deviation (sRGB-encoded 0..1) of that level's coefficients
 * that comes from noise alone.
 *
 * Phone noise depends on brightness (shot noise, then the tone curve), so one number would
 * over-smooth the shadows or leave the highlights noisy. It is also not white: demosaicing and
 * the phone's own processing spread it over neighbouring pixels, so each level is measured, not
 * derived from the finest one.
 *
 * Sharpen uses [at] to leave noise-sized wiggles alone; Noise reduction uses [level] to decide,
 * scale by scale, how much of the detail is noise.
 */
class NoiseProfile internal constructor(private val levels: Array<FloatArray>) {
    /** Per-pixel noise standard deviation at encoded luma [v], as white noise would give the finest level. */
    fun at(v: Float): Float = level(0, v) / Wavelet.FINEST_WHITE_GAIN

    /** Noise standard deviation of detail level [l] at encoded luma [v], interpolated between bands. */
    fun level(l: Int, v: Float): Float {
        val s = levels[l]
        val p = (v.coerceIn(0f, 1f) * BINS - 0.5f).coerceIn(0f, BINS - 1f)
        val i = p.toInt().coerceAtMost(BINS - 2)
        val t = p - i
        return s[i] + (s[i + 1] - s[i]) * t
    }

    /** Per-pixel deviations per band, darkest first (for reports and tests). */
    fun values(): FloatArray = FloatArray(BINS) { levels[0][it] / Wavelet.FINEST_WHITE_GAIN }

    /** Level [l]'s deviations per band, darkest first. */
    fun levelValues(l: Int): FloatArray = levels[l].copyOf()

    companion object {
        const val BINS = 8

        /** Below this, a band is JPEG rounding, not noise: half a level per pixel. */
        const val FLOOR = 0.5f / 255f

        /** Estimated from [image] alone (a painted region, or a whole small image). */
        fun of(image: RgbImage): NoiseProfile = NoiseSampler().also { it.add(image) }.build()

        /** A profile with per-pixel deviation [sigma] everywhere, spread over the levels as white noise is. */
        fun white(sigma: Float): NoiseProfile =
            NoiseProfile(Array(Wavelet.LEVELS) { l -> FloatArray(BINS) { sigma * Wavelet.whiteGain(l) } })
    }
}

/**
 * Builds a [NoiseProfile] from bands of a photo, so the full-size photo never has to be in memory.
 *
 * For each level it takes the local energy of the coefficients (their mean square over a small
 * window) and, per brightness band, its 5th percentile. Edges and texture only ever add energy, and
 * almost every photo has some smooth area at each brightness (sky, wall, skin, a blurred
 * background), so the low tail of the energy is the noise's. The percentile of pure noise's
 * energy sits a known fraction below its mean; that fraction is measured once on synthetic noise
 * with the same windows and histogram ([calibration]), so the estimate is unbiased for noise and
 * only texture can push it up. Coarser levels are capped at a share of the finest, so a photo
 * with no smooth area at all cannot read its texture as coarse noise. Bands with too few pixels
 * borrow from their neighbours.
 */
class NoiseSampler {
    private val hist = Array(Wavelet.LEVELS) { Array(NoiseProfile.BINS) { IntArray(HIST) } }
    private val counts = IntArray(NoiseProfile.BINS)

    /**
     * Adds every second pixel of every second row of [band] that has full filter context (rows
     * nearer the band's edges are sampled by the neighbouring band, which overlaps it). The
     * caller feeds every band of the photo, then [build]s one profile that all bands share.
     */
    fun add(band: RgbImage) {
        val w = band.width
        val h = band.height
        if (w < 8 || h < 8) return
        val full = Wavelet.CONTEXT + 1
        // Images too small for full context (tests, tiny crops) are sampled wherever they can be,
        // and small ones at every pixel so each brightness band still gets enough samples.
        val margin = if (w > 4 * full && h > 4 * full) full else 2
        val step = if (w.toLong() * h < DENSE_BELOW) 1 else 2
        val v = Wavelet.luma(band)
        val d = Wavelet.decompose(v)
        val guide = d.smooth0.values
        for (l in 0 until Wavelet.LEVELS) {
            val e = Wavelet.energy(d.levels[l], l).values
            var y = margin
            while (y < h - margin) {
                var x = margin
                while (x < w - margin) {
                    val i = y * w + x
                    val g = guide[i]
                    // Clipped and black pixels carry no noise information.
                    if (g > 0.01f && g < 0.985f) {
                        val bin = (g * NoiseProfile.BINS).toInt().coerceIn(0, NoiseProfile.BINS - 1)
                        hist[l][bin][histIndex(e[i])]++
                        if (l == 0) counts[bin]++
                    }
                    x += step
                }
                y += step
            }
        }
    }

    fun build(): NoiseProfile {
        val cal = calibration
        val raw = Array(Wavelet.LEVELS) { FloatArray(NoiseProfile.BINS) { Float.NaN } }
        for (bin in 0 until NoiseProfile.BINS) {
            if (counts[bin] < MIN_SAMPLES) continue
            for (l in 0 until Wavelet.LEVELS) raw[l][bin] = sqrt(percentile(hist[l][bin], QUANTILE) / cal[l])
        }
        val floor0 = NoiseProfile.FLOOR * Wavelet.FINEST_WHITE_GAIN
        val sigma = Array(Wavelet.LEVELS) { l ->
            val filled = fill(raw[l], DEFAULT_SIGMA * Wavelet.whiteGain(l))
            if (l == 0) FloatArray(NoiseProfile.BINS) { max(floor0, filled[it]) } else filled
        }
        // Coarser levels: at least the white-noise share of the finest, at most COARSE_CAP of it.
        for (l in 1 until Wavelet.LEVELS) for (b in 0 until NoiseProfile.BINS) {
            val s0 = sigma[0][b]
            sigma[l][b] = sigma[l][b].coerceIn(s0 * Wavelet.whiteGain(l) / Wavelet.FINEST_WHITE_GAIN, s0 * COARSE_CAP[l])
        }
        return NoiseProfile(sigma)
    }

    private fun fill(raw: FloatArray, fallback: Float): FloatArray {
        val known = raw.indices.filter { !raw[it].isNaN() }
        return FloatArray(raw.size) { i ->
            when {
                known.isEmpty() -> fallback
                !raw[i].isNaN() -> raw[i]
                else -> {
                    val lo = known.lastOrNull { it < i }
                    val hi = known.firstOrNull { it > i }
                    when {
                        lo == null -> raw[hi!!]
                        hi == null -> raw[lo]
                        else -> raw[lo] + (raw[hi] - raw[lo]) * (i - lo).toFloat() / (hi - lo)
                    }
                }
            }
        }
    }

    internal companion object {
        /** Log-spaced histogram of local energy: 2^-40 (none) to 2^0 (a full-scale swing). */
        const val HIST = 1600
        private const val LOG2_MIN = -40.0
        private const val PER_OCTAVE = HIST / 40.0
        const val QUANTILE = 0.05
        const val MIN_SAMPLES = 400

        /** Bands smaller than this (about a 512 px square) are sampled at every pixel. */
        const val DENSE_BELOW = 262_144L

        /** A clean phone JPEG: about one level per pixel. */
        const val DEFAULT_SIGMA = 1f / 255f

        /**
         * Largest share of the finest level's noise a coarser level may claim (index = level).
         * Phone JPEGs measure 0.4-0.9 (demosaicing and the phone's own noise reduction spread
         * grain over a few pixels); digital zoom upscales the noise and reaches 1.3-1.5 at level 1
         * and about 1.1 at level 2 (PRE-SHOT-45 at 5x, PRE-SHOT-15 at 2x). The caps sit just above
         * that, so a photo with no smooth area cannot read coarse texture as much larger noise.
         */
        private val COARSE_CAP = floatArrayOf(1f, 1.5f, 1.2f)
        private const val LN2 = 0.6931471805599453

        fun histIndex(e: Float): Int {
            if (e <= 0f) return 0
            val k = ((ln(e.toDouble()) / LN2 - LOG2_MIN) * PER_OCTAVE).toInt()
            return k.coerceIn(0, HIST - 1)
        }

        private fun binValue(k: Int): Double = 2.0.pow(LOG2_MIN + (k + 0.5) / PER_OCTAVE)

        fun percentile(h: IntArray, q: Double): Float {
            val total = h.sum()
            if (total == 0) return 0f
            val target = total * q
            var acc = 0
            for (k in h.indices) {
                acc += h[k]
                if (acc >= target) return binValue(k).toFloat()
            }
            return binValue(h.size - 1).toFloat()
        }

        /**
         * For each level, the [QUANTILE] of pure white noise's local energy divided by its true
         * variance, measured on a fixed synthetic field with the very windows and histogram used
         * on photos, so histogram rounding cancels too.
         */
        val calibration: FloatArray by lazy {
            val s = CAL_SIZE
            val rnd = Random(CAL_SEED)
            val noise = Plane(s, s, FloatArray(s * s) { (rnd.nextGaussian() * CAL_SIGMA).toFloat() + 0.5f })
            val d = Wavelet.decompose(noise)
            val m = Wavelet.CONTEXT + 1
            FloatArray(Wavelet.LEVELS) { l ->
                val c = d.levels[l].values
                var sum = 0.0
                var n = 0
                for (y in m until s - m) for (x in m until s - m) { val v = c[y * s + x]; sum += v * v; n++ }
                val e = Wavelet.energy(d.levels[l], l).values
                val h = IntArray(HIST)
                var y = m
                while (y < s - m) {
                    var x = m
                    while (x < s - m) { h[histIndex(e[y * s + x])]++; x += 2 }
                    y += 2
                }
                (percentile(h, QUANTILE) / (sum / n)).toFloat()
            }
        }
        private const val CAL_SIZE = 384
        private const val CAL_SEED = 20261228L
        private const val CAL_SIGMA = 0.01
    }
}

/**
 * A three-level undecimated ("à trous") B3-spline decomposition of a luma plane:
 * v = levels[0] + levels[1] + levels[2] + base. Level l holds detail about 2^l pixels across:
 * level 0 single-pixel grain, level 1 the blotches phone processing turns grain into, level 2
 * coarse mottle. Undecimated, so it has no blocking or shift artefacts.
 */
object Wavelet {
    const val LEVELS = 3

    /** Rows of context a pixel's levels and their local energies need on each side. */
    const val CONTEXT = 2 + 4 + 8 + 2

    class Decomposition(val levels: Array<Plane>, val base: Plane, val smooth0: Plane)

    fun luma(image: RgbImage): Plane =
        Plane(image.width, image.height, FloatArray(image.r.size) { ColorMath.luminance(image.r.values[it], image.g.values[it], image.b.values[it]) })

    fun decompose(v: Plane): Decomposition {
        var cur = v
        var smooth0 = v
        val levels = Array(LEVELS) { l ->
            val next = blur(cur, 1 shl l)
            if (l == 0) smooth0 = next
            val c = cur.values
            val nv = next.values
            Plane(v.width, v.height, FloatArray(v.size) { c[it] - nv[it] }).also { cur = next }
        }
        return Decomposition(levels, cur, smooth0)
    }

    /** Local energy of level [l]: mean square over a window that grows with the level, up to 5x5. */
    fun energy(level: Plane, l: Int): Plane {
        val c = level.values
        return Raster.boxBlur(Plane(level.width, level.height, FloatArray(level.size) { c[it] * c[it] }), ENERGY_RADIUS[l])
    }

    private val ENERGY_RADIUS = intArrayOf(1, 2, 2)

    /** Separable [1 4 6 4 1]/16 with taps [step] apart, mirrored at the borders. */
    fun blur(src: Plane, step: Int): Plane {
        val w = src.width
        val h = src.height
        val s = src.values
        val tmp = FloatArray(src.size)
        val out = FloatArray(src.size)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                tmp[row + x] = K0 * s[row + x] +
                    K1 * (s[row + mirror(x - step, w)] + s[row + mirror(x + step, w)]) +
                    K2 * (s[row + mirror(x - 2 * step, w)] + s[row + mirror(x + 2 * step, w)])
            }
        }
        for (y in 0 until h) {
            val up1 = mirror(y - step, h) * w
            val dn1 = mirror(y + step, h) * w
            val up2 = mirror(y - 2 * step, h) * w
            val dn2 = mirror(y + 2 * step, h) * w
            val row = y * w
            for (x in 0 until w) {
                out[row + x] = K0 * tmp[row + x] + K1 * (tmp[up1 + x] + tmp[dn1 + x]) + K2 * (tmp[up2 + x] + tmp[dn2 + x])
            }
        }
        return Plane(w, h, out)
    }

    private fun mirror(i: Int, n: Int): Int {
        if (n == 1) return 0
        var j = i
        while (j < 0 || j >= n) j = if (j < 0) -j else 2 * n - 2 - j
        return j
    }

    /** Deviation of level [l] for unit white noise, exact from the filter taps. */
    fun whiteGain(l: Int): Float = WHITE_GAINS[l]

    private val WHITE_GAINS: FloatArray by lazy {
        val n = 81
        val c = n / 2
        val d = decompose(Plane(n, n, FloatArray(n * n).also { it[c * n + c] = 1f }))
        FloatArray(LEVELS) { l -> sqrt(d.levels[l].values.sumOf { (it * it).toDouble() }).toFloat() }
    }

    /** Level 0's deviation for unit white noise (about 0.89). */
    val FINEST_WHITE_GAIN: Float get() = whiteGain(0)

    private const val K0 = 6f / 16f
    private const val K1 = 4f / 16f
    private const val K2 = 1f / 16f
}
