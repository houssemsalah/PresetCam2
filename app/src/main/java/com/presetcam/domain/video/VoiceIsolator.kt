package com.presetcam.domain.video

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Voice isolation: steady background noise (traffic, air conditioning, crowd hum, hiss) is turned
 * down while voices stay natural. A short-time spectral noise suppressor: 1024-point frames with
 * half overlap, a per-band noise estimate that follows the quietest level of each band (so it
 * learns the background while people talk), and a smoothed Wiener gain with a floor of
 * [FLOOR_DB], so the background is lowered rather than cut to an unnatural silence. Stereo keeps
 * its image: both channels get the same gain per band.
 *
 * Works in place on interleaved 16-bit PCM with a fixed delay of [LATENCY_FRAMES] frames
 * (about 21 ms at 48 kHz); callers shift timestamps by that much.
 */
class VoiceIsolator(private val channels: Int, private val sampleRate: Int, strength: Float = 1f) {

    private val window = FloatArray(N) { i -> sqrt(0.5f - 0.5f * cos(2.0 * PI * i / N).toFloat()) }
    private val input = Array(channels) { FloatArray(N) }
    private val output = Array(channels) { FloatArray(N) }
    private val re = Array(channels) { FloatArray(N) }
    private val im = Array(channels) { FloatArray(N) }
    private val bins = N / 2 + 1
    private val smoothed = FloatArray(bins)
    private val noise = FloatArray(bins)
    private val prevClean = FloatArray(bins)
    private val gain = FloatArray(bins)
    private val gainSmooth = FloatArray(bins)
    private val floor = AudioMath.dbToGain(FLOOR_DB * strength.coerceIn(0f, 1f))
    // Power, so twice the dB of an amplitude ratio.
    private val rise = AudioMath.dbToGain(2f * NOISE_RISE_DB_PER_S / (sampleRate.toFloat() / HOP))

    // Output delay line (a ring): [HOP] zeros first, then each processed hop.
    private val ring = Array(channels) { FloatArray(RING) }
    private var readPos = 0
    private var writePos = HOP
    private var filled = 0
    private var frames = 0L

    fun process(samples: ShortArray, count: Int) {
        var i = 0
        while (i + channels <= count) {
            for (c in 0 until channels) input[c][N - HOP + filled] = samples[i + c] / FULL_SCALE
            filled++
            if (filled == HOP) {
                processFrame()
                filled = 0
            }
            for (c in 0 until channels) {
                val y = ring[c][readPos]
                samples[i + c] = (y * MAX_SHORT).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            readPos = (readPos + 1) and RING_MASK
            i += channels
        }
    }

    private fun processFrame() {
        for (c in 0 until channels) {
            val frame = input[c]
            val r = re[c]
            val m = im[c]
            for (k in 0 until N) {
                r[k] = frame[k] * window[k]
                m[k] = 0f
            }
            Fft.transform(r, m, inverse = false)
        }
        val first = frames == 0L
        for (k in 0 until bins) {
            var power = 0f
            for (c in 0 until channels) power += re[c][k] * re[c][k] + im[c][k] * im[c][k]
            power /= channels
            smoothed[k] = if (first) power else SMOOTH * smoothed[k] + (1f - SMOOTH) * power
            noise[k] = when {
                first || frames < WARMUP_FRAMES && smoothed[k] < noise[k] -> smoothed[k]
                frames < WARMUP_FRAMES -> noise[k] + (smoothed[k] - noise[k]) * WARMUP_FOLLOW
                smoothed[k] < noise[k] -> smoothed[k]
                else -> noise[k] * rise
            }
            val n = max(noise[k] * NOISE_BIAS, 1e-12f)
            val post = power / n
            val prior = DD * prevClean[k] / n + (1f - DD) * max(post - 1f, 0f)
            var g = prior / (1f + prior)
            if (k * sampleRate / N < SPEECH_LOW_HZ) g *= g // rumble below the voice band is turned down harder
            gain[k] = max(g, floor)
            prevClean[k] = gain[k] * gain[k] * power
        }
        // A little smoothing across neighbouring bands removes the "musical" chirps of raw gains.
        for (k in 0 until bins) {
            val a = gain[max(k - 1, 0)]
            val b = gain[k]
            val d = gain[minOf(k + 1, bins - 1)]
            gainSmooth[k] = 0.25f * a + 0.5f * b + 0.25f * d
        }
        for (c in 0 until channels) {
            val r = re[c]
            val m = im[c]
            for (k in 0 until bins) {
                val g = gainSmooth[k]
                r[k] *= g
                m[k] *= g
                if (k in 1 until N / 2) {
                    r[N - k] *= g
                    m[N - k] *= g
                }
            }
            Fft.transform(r, m, inverse = true)
            val out = output[c]
            for (k in 0 until N) out[k] += r[k] * window[k]
            // Move the finished hop into the delay line.
            val dest = ring[c]
            for (k in 0 until HOP) dest[(writePos + k) and RING_MASK] = out[k]
            System.arraycopy(out, HOP, out, 0, N - HOP)
            java.util.Arrays.fill(out, N - HOP, N, 0f)
            System.arraycopy(input[c], HOP, input[c], 0, N - HOP)
        }
        writePos = (writePos + HOP) and RING_MASK
        frames++
    }

    companion object {
        const val N: Int = 1024
        const val HOP: Int = N / 2
        /** Output frame n is input frame n - [LATENCY_FRAMES]. */
        const val LATENCY_FRAMES: Int = N
        private const val RING = 4 * HOP
        private const val RING_MASK = RING - 1
        /** The background is lowered by up to this much, never removed. */
        const val FLOOR_DB: Float = -18f
        private const val SMOOTH = 0.7f
        private const val DD = 0.96f
        private const val WARMUP_FRAMES = 20
        private const val WARMUP_FOLLOW = 0.1f
        /** How fast the noise estimate may climb when the background gets louder. */
        private const val NOISE_RISE_DB_PER_S = 4f
        private const val SPEECH_LOW_HZ = 90
        /** The tracked minimum sits below the average noise level; this lifts it back. */
        private const val NOISE_BIAS = 1.8f
        private const val FULL_SCALE = 32768f
        private const val MAX_SHORT = 32767f
    }
}

/** In-place radix-2 complex FFT; the inverse is scaled by 1/n. */
object Fft {
    fun transform(re: FloatArray, im: FloatArray, inverse: Boolean) {
        val n = re.size
        require(n == im.size && n and (n - 1) == 0) { "FFT size must be a power of two" }
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                var t = re[i]; re[i] = re[j]; re[j] = t
                t = im[i]; im[i] = im[j]; im[j] = t
            }
        }
        var len = 2
        while (len <= n) {
            val angle = 2.0 * PI / len * if (inverse) 1 else -1
            val wr = cos(angle).toFloat()
            val wi = kotlin.math.sin(angle).toFloat()
            var i = 0
            while (i < n) {
                var cr = 1f
                var ci = 0f
                for (k in 0 until len / 2) {
                    val a = i + k
                    val b = a + len / 2
                    val xr = re[b] * cr - im[b] * ci
                    val xi = re[b] * ci + im[b] * cr
                    re[b] = re[a] - xr
                    im[b] = im[a] - xi
                    re[a] += xr
                    im[a] += xi
                    val nr = cr * wr - ci * wi
                    ci = cr * wi + ci * wr
                    cr = nr
                }
                i += len
            }
            len = len shl 1
        }
        if (inverse) {
            val scale = 1f / n
            for (i in 0 until n) {
                re[i] *= scale
                im[i] *= scale
            }
        }
    }
}
