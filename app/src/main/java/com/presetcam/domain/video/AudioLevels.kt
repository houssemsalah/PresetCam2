package com.presetcam.domain.video

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/** One meter reading per channel, in dBFS (0 = full scale, [SILENCE_DB] = silence). */
data class AudioLevel(
    val peakDb: FloatArray,
    val rmsDb: FloatArray,
    /** Peak held for [AudioMeter.HOLD_NANOS], then falling. */
    val holdDb: FloatArray,
    /** True if any sample reached full scale since the last reading's clip latch cleared. */
    val clipped: Boolean,
) {
    val channels: Int get() = peakDb.size

    override fun equals(other: Any?): Boolean = other is AudioLevel && peakDb.contentEquals(other.peakDb) &&
        rmsDb.contentEquals(other.rmsDb) && holdDb.contentEquals(other.holdDb) && clipped == other.clipped

    override fun hashCode(): Int = (peakDb.contentHashCode() * 31 + rmsDb.contentHashCode()) * 31 + clipped.hashCode()

    companion object {
        const val SILENCE_DB: Float = -60f
        fun silent(channels: Int): AudioLevel =
            AudioLevel(FloatArray(channels) { SILENCE_DB }, FloatArray(channels) { SILENCE_DB }, FloatArray(channels) { SILENCE_DB }, false)
    }
}

object AudioMath {
    fun dbToGain(db: Float): Float = 10f.pow(db / 20f)

    fun gainToDb(gain: Float): Float = if (gain <= 0f) AudioLevel.SILENCE_DB else max(AudioLevel.SILENCE_DB, 20f * log10(gain))

    /**
     * Soft limiter: transparent below [KNEE] of full scale, then a tanh curve that never goes past
     * [CEILING] (-0.1 dBFS), so +20 dB of gain on a shout bends instead of clipping hard.
     */
    fun softLimit(x: Float): Float {
        val a = abs(x)
        if (a <= KNEE) return x
        val range = CEILING - KNEE
        val shaped = KNEE + range * tanh((a - KNEE) / range)
        return if (x < 0f) -shaped else shaped
    }

    private const val KNEE: Float = 0.8f
    const val CEILING: Float = 0.988f
}

/**
 * Peak / RMS meter with peak hold, fed with interleaved 16-bit PCM. Not thread-safe: one audio
 * thread feeds it and reads [snapshot].
 */
class AudioMeter(private val channels: Int, private val sampleRate: Int) {
    private val peak = FloatArray(channels)
    private val sumSquares = DoubleArray(channels)
    private var frames = 0
    private val hold = FloatArray(channels) { AudioLevel.SILENCE_DB }
    private val holdSince = LongArray(channels)
    private var clipLatch = false

    /** Adds [count] interleaved samples (count = frames * channels). Samples are already gain-processed. */
    fun feed(samples: ShortArray, count: Int) {
        var i = 0
        while (i + channels <= count) {
            for (c in 0 until channels) {
                val s = samples[i + c].toInt()
                val v = abs(s) / FULL_SCALE
                if (v > peak[c]) peak[c] = v
                sumSquares[c] += (v * v).toDouble()
                if (s >= Short.MAX_VALUE || s <= Short.MIN_VALUE + 1) clipLatch = true
            }
            frames++
            i += channels
        }
    }

    /** Reading since the last call (then resets the window). [nowNanos] drives the peak hold. */
    fun snapshot(nowNanos: Long): AudioLevel {
        val peakDb = FloatArray(channels)
        val rmsDb = FloatArray(channels)
        val holdDb = FloatArray(channels)
        for (c in 0 until channels) {
            peakDb[c] = AudioMath.gainToDb(peak[c])
            rmsDb[c] = if (frames == 0) AudioLevel.SILENCE_DB else AudioMath.gainToDb(sqrt(sumSquares[c] / frames).toFloat())
            if (peakDb[c] >= hold[c]) {
                hold[c] = peakDb[c]
                holdSince[c] = nowNanos
            } else if (nowNanos - holdSince[c] > HOLD_NANOS) {
                val fallen = hold[c] - FALL_DB_PER_SECOND * ((nowNanos - holdSince[c] - HOLD_NANOS) / 1e9f)
                hold[c] = max(peakDb[c], max(AudioLevel.SILENCE_DB, fallen))
            }
            holdDb[c] = hold[c]
            peak[c] = 0f
            sumSquares[c] = 0.0
        }
        frames = 0
        val clipped = clipLatch
        clipLatch = false
        return AudioLevel(peakDb, rmsDb, holdDb, clipped)
    }

    val rate: Int get() = sampleRate

    companion object {
        const val HOLD_NANOS: Long = 1_500_000_000L
        const val FALL_DB_PER_SECOND: Float = 20f
        private const val FULL_SCALE: Float = 32768f
    }
}

/**
 * The pro audio path's processing, in place on interleaved 16-bit PCM: optional 80 Hz high-pass
 * (2nd-order Butterworth biquad per channel), gain, then the soft limiter or a hard clamp.
 */
class AudioProcessor(
    private val channels: Int,
    sampleRate: Int,
    gainDb: Float,
    private val lowCut: Boolean,
    private val limiter: Boolean,
) {
    private val gain = AudioMath.dbToGain(gainDb)
    private val b0: Float
    private val b1: Float
    private val b2: Float
    private val a1: Float
    private val a2: Float
    private val x1 = FloatArray(channels)
    private val x2 = FloatArray(channels)
    private val y1 = FloatArray(channels)
    private val y2 = FloatArray(channels)

    init {
        val w0 = 2.0 * Math.PI * LOW_CUT_HZ / sampleRate
        val q = 1.0 / sqrt(2.0)
        val alpha = sin(w0) / (2.0 * q)
        val cosW = cos(w0)
        val a0 = 1.0 + alpha
        b0 = (((1.0 + cosW) / 2.0) / a0).toFloat()
        b1 = ((-(1.0 + cosW)) / a0).toFloat()
        b2 = b0
        a1 = ((-2.0 * cosW) / a0).toFloat()
        a2 = ((1.0 - alpha) / a0).toFloat()
    }

    fun process(samples: ShortArray, count: Int) {
        var i = 0
        while (i < count) {
            val c = i % channels
            var x = samples[i] / FULL_SCALE
            if (lowCut) {
                val y = b0 * x + b1 * x1[c] + b2 * x2[c] - a1 * y1[c] - a2 * y2[c]
                x2[c] = x1[c]
                x1[c] = x
                y2[c] = y1[c]
                y1[c] = y
                x = y
            }
            x *= gain
            x = if (limiter) AudioMath.softLimit(x) else x.coerceIn(-1f, 1f)
            samples[i] = (x * MAX_SHORT).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            i++
        }
    }

    companion object {
        const val LOW_CUT_HZ: Double = 80.0
        private const val FULL_SCALE: Float = 32768f
        private const val MAX_SHORT: Float = 32767f
    }
}
