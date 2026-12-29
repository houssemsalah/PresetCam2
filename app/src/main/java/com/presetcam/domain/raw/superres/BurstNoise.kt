package com.presetcam.domain.raw.superres

import kotlin.math.max

/**
 * Noise of a burst frame's balanced mosaic ([BurstFrame]): the variance of a photosite of colour c
 * (0 red, 1 green, 2 blue) at balanced value v is s[c] v + o[c].
 *
 * The camera's noise profile (DNG NoiseProfile, S and O) is for the raw signal x, before white
 * balance. Balancing divides a photosite by its colour's neutral n (the raw value of white), so at
 * balanced v = x / n the variance is (S n v + O) / n^2 = (S / n) v + O / n^2: red and blue, which
 * collect less of a grey's light, are noisier than green by 1 / n in shot noise and 1 / n^2 in read
 * noise (about 2x and 4x in daylight). Judging every colour by green's noise read that extra noise
 * as motion and rejected half of a still chart.
 */
class BurstNoise(private val s: FloatArray, private val o: FloatArray) {
    init {
        require(s.size == 3 && o.size == 3)
    }

    /** Variance of one photosite of colour [c] at balanced value [v]. */
    fun variance(c: Int, v: Float): Float = max(0f, s[c] * max(0f, v) + o[c])

    /** Variance of a quad's grey (the mean of its red, two greens and blue) at a neutral level [v]. */
    fun grey(v: Float): Float = (variance(0, v) + 2f * variance(1, v) + variance(2, v)) / SIXTEEN

    /** Variance of the merge's brightness (r + 2g + b) / 4 from one frame, at a neutral level [v]. */
    fun luma(v: Float): Float = grey(v)

    companion object {
        private const val COLOURS = 3
        private const val SIXTEEN = 16f
        private const val MIN_NEUTRAL = 1e-3

        /** No noise (synthetic tests). */
        val NONE: BurstNoise = BurstNoise(FloatArray(COLOURS), FloatArray(COLOURS))

        /** From the raw profile's [rawS] and [rawO] and the white balance [neutral] (raw value of white per colour). */
        fun of(rawS: Double, rawO: Double, neutral: DoubleArray): BurstNoise {
            require(neutral.size >= COLOURS)
            val n = DoubleArray(COLOURS) { max(MIN_NEUTRAL, neutral[it]) }
            return BurstNoise(FloatArray(COLOURS) { (rawS / n[it]).toFloat() }, FloatArray(COLOURS) { (rawO / (n[it] * n[it])).toFloat() })
        }
    }
}
