package com.presetcam.domain.video

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Wind noise reduction. Wind on a phone's microphones is loud, low-pitched rumble that each mic
 * picks up differently (it is turbulence at the mic, not sound travelling through the air), while
 * real low sounds such as a voice, music or traffic reach both mics almost identically. The filter
 * measures how much of the signal is low-pitched and, in stereo, how little the two mics agree
 * there, and only then raises a steep low cut (4th order, up to [MAX_CUTOFF_HZ]). With no wind the
 * cut sits at [IDLE_CUTOFF_HZ], below anything audible, so normal sound is untouched.
 *
 * Works in place on interleaved 16-bit PCM, any block size; zero latency.
 */
class WindFilter(private val channels: Int, private val sampleRate: Int) {

    private val blockFrames = sampleRate / BLOCKS_PER_SECOND
    private val lowAlpha = (1.0 - kotlin.math.exp(-2.0 * PI * DETECT_LOW_HZ / sampleRate)).toFloat()
    private val lowState = FloatArray(channels)

    // Block statistics.
    private var frames = 0
    private var sumTotal = 0.0
    private var sumLow = 0.0
    private val sumLowSq = DoubleArray(2)
    private var sumLowCross = 0.0

    /** 0 = no wind, 1 = strong wind; smoothed. */
    var windAmount: Float = 0f
        private set

    private var cutoffHz = IDLE_CUTOFF_HZ
    private val stages = Array(STAGES) { Biquad(channels) }

    init {
        setCutoff(cutoffHz)
    }

    fun process(samples: ShortArray, count: Int) {
        var i = 0
        while (i + channels <= count) {
            for (c in 0 until channels) {
                val x = samples[i + c] / FULL_SCALE
                val low = lowState[c] + lowAlpha * (x - lowState[c])
                lowState[c] = low
                sumTotal += x * x
                sumLow += low * low
                if (c < 2) sumLowSq[c] += low.toDouble() * low
                var y = x
                for (stage in stages) y = stage.run(c, y)
                samples[i + c] = (y * MAX_SHORT).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            if (channels >= 2) sumLowCross += lowState[0].toDouble() * lowState[1]
            frames++
            if (frames >= blockFrames) endBlock()
            i += channels
        }
    }

    private fun endBlock() {
        val n = frames.toDouble() * channels
        val total = sumTotal / n
        val low = sumLow / n
        val ratio = if (total > 1e-12) (low / total).toFloat() else 0f
        val loud = low > LOW_FLOOR_POWER
        val target = if (!loud) {
            0f
        } else if (channels >= 2) {
            val denominator = sqrt(sumLowSq[0] * sumLowSq[1])
            val coherence = if (denominator > 1e-12) (sumLowCross / denominator).toFloat() else 1f
            ramp(ratio, RATIO_START, RATIO_FULL) * ramp(-coherence, -COHERENCE_START, -COHERENCE_FULL)
        } else {
            // One mic can't tell wind from a low voice, so mono only reacts to clear, heavy rumble.
            ramp(ratio, MONO_RATIO_START, MONO_RATIO_FULL)
        }
        val rate = if (target > windAmount) ATTACK else RELEASE
        windAmount += (target - windAmount) * rate
        val wanted = IDLE_CUTOFF_HZ + windAmount * (MAX_CUTOFF_HZ - IDLE_CUTOFF_HZ)
        if (kotlin.math.abs(wanted - cutoffHz) > CUTOFF_STEP_HZ) {
            cutoffHz = wanted
            setCutoff(cutoffHz)
        }
        frames = 0
        sumTotal = 0.0
        sumLow = 0.0
        sumLowSq[0] = 0.0
        sumLowSq[1] = 0.0
        sumLowCross = 0.0
    }

    /** The current low cut in Hz, for meters and tests. */
    val cutoff: Float get() = cutoffHz

    private fun setCutoff(hz: Float) {
        // Two Butterworth sections at Q 0.54 and 1.31 make one 4th-order Butterworth high-pass.
        stages[0].highPass(hz.toDouble(), sampleRate, 0.5412)
        stages[1].highPass(hz.toDouble(), sampleRate, 1.3066)
    }

    private fun ramp(value: Float, start: Float, full: Float): Float = ((value - start) / (full - start)).coerceIn(0f, 1f)

    private class Biquad(channels: Int) {
        var b0 = 1f
        var b1 = 0f
        var b2 = 0f
        var a1 = 0f
        var a2 = 0f
        val x1 = FloatArray(channels)
        val x2 = FloatArray(channels)
        val y1 = FloatArray(channels)
        val y2 = FloatArray(channels)

        fun highPass(hz: Double, sampleRate: Int, q: Double) {
            val w0 = 2.0 * PI * hz / sampleRate
            val alpha = sin(w0) / (2.0 * q)
            val cosW = cos(w0)
            val a0 = 1.0 + alpha
            b0 = (((1.0 + cosW) / 2.0) / a0).toFloat()
            b1 = ((-(1.0 + cosW)) / a0).toFloat()
            b2 = b0
            a1 = ((-2.0 * cosW) / a0).toFloat()
            a2 = ((1.0 - alpha) / a0).toFloat()
        }

        fun run(c: Int, x: Float): Float {
            val y = b0 * x + b1 * x1[c] + b2 * x2[c] - a1 * y1[c] - a2 * y2[c]
            x2[c] = x1[c]
            x1[c] = x
            y2[c] = y1[c]
            y1[c] = y
            return y
        }
    }

    companion object {
        const val IDLE_CUTOFF_HZ: Float = 25f
        const val MAX_CUTOFF_HZ: Float = 240f
        private const val DETECT_LOW_HZ = 180.0
        private const val BLOCKS_PER_SECOND = 100
        private const val STAGES = 2
        /** Low band power below about -50 dBFS is never treated as wind. */
        private const val LOW_FLOOR_POWER = 1e-5
        private const val RATIO_START = 0.45f
        private const val RATIO_FULL = 0.85f
        private const val MONO_RATIO_START = 0.75f
        private const val MONO_RATIO_FULL = 0.95f
        private const val COHERENCE_START = 0.85f
        private const val COHERENCE_FULL = 0.35f
        /** Per 10 ms block: reacts within about 50 ms, lets go over about half a second. */
        private const val ATTACK = 0.2f
        private const val RELEASE = 0.02f
        private const val CUTOFF_STEP_HZ = 2f
        private const val FULL_SCALE = 32768f
        private const val MAX_SHORT = 32767f
    }
}
