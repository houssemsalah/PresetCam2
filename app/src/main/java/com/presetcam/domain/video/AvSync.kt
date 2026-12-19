package com.presetcam.domain.video

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Lines up the pro audio track with the video when the two are mixed into one file after
 * recording. The camera's own audio track (recorded by CameraX next to the video, so already in
 * sync with it) is the reference: the pro track is slid against it until their loudness
 * envelopes match best. When the reference is silent or the match is weak, the clock offset
 * measured at start is used instead.
 */
object AvSync {
    /** Envelope resolution: one value per millisecond. */
    const val ENVELOPE_RATE: Int = 1000

    /** RMS envelope of interleaved 16-bit PCM at [ENVELOPE_RATE] values per second (channels mixed). */
    fun envelope(samples: ShortArray, count: Int, channels: Int, sampleRate: Int): FloatArray {
        val framesPerBin = (sampleRate / ENVELOPE_RATE).coerceAtLeast(1)
        val frames = count / channels
        val bins = frames / framesPerBin
        val out = FloatArray(bins)
        var frame = 0
        for (b in 0 until bins) {
            var sum = 0.0
            for (f in 0 until framesPerBin) {
                val base = (frame + f) * channels
                var mix = 0.0
                for (c in 0 until channels) mix += samples[base + c]
                mix /= channels
                sum += mix * mix
            }
            out[b] = sqrt(sum / framesPerBin).toFloat()
            frame += framesPerBin
        }
        return out
    }

    data class Match(
        /** Milliseconds to delay the candidate so it lines up with the reference (negative = advance). */
        val lagMs: Int,
        /** Normalised correlation at the best lag, 0..1. */
        val score: Float,
    ) {
        val reliable: Boolean get() = score >= MIN_SCORE
    }

    /**
     * Finds the lag in [-maxLagMs, maxLagMs] where [candidate] best matches [reference], using the
     * mean-removed, normalised cross-correlation of the two envelopes over their first
     * [windowMs] milliseconds. Returns null when either envelope is too short or flat (silence).
     */
    fun match(reference: FloatArray, candidate: FloatArray, maxLagMs: Int = 500, windowMs: Int = 20_000): Match? {
        val n = minOf(reference.size, candidate.size, windowMs)
        if (n < MIN_OVERLAP_MS + maxLagMs) return null
        val ref = centred(reference, n)
        val cand = centred(candidate, n)
        if (ref == null || cand == null) return null
        var bestLag = 0
        var best = -1.0
        for (lag in -maxLagMs..maxLagMs) {
            // candidate[i] corresponds to reference[i + lag].
            var dot = 0.0
            var er = 0.0
            var ec = 0.0
            val start = maxOf(0, -lag)
            val end = minOf(n, n - lag)
            if (end - start < MIN_OVERLAP_MS) continue
            for (i in start until end) {
                val r = ref[i + lag]
                val c = cand[i]
                dot += r * c
                er += r * r
                ec += c * c
            }
            if (er <= 0.0 || ec <= 0.0) continue
            val score = dot / sqrt(er * ec)
            if (score > best) {
                best = score
                bestLag = lag
            }
        }
        if (best < 0.0) return null
        return Match(lagMs = bestLag, score = best.toFloat())
    }

    private fun centred(e: FloatArray, n: Int): DoubleArray? {
        var mean = 0.0
        for (i in 0 until n) mean += e[i]
        mean /= n
        val out = DoubleArray(n) { e[it] - mean }
        var energy = 0.0
        for (v in out) energy += v * v
        // Flat envelope (silence or a steady hum): nothing to lock onto.
        if (energy / n < MIN_VARIANCE) return null
        return out
    }

    /**
     * Offset in microseconds to add to every pro audio timestamp, given both start clocks on the
     * same timebase ([videoStartNanos] = first video frame, [audioStartNanos] = first audio frame)
     * plus the user's manual correction.
     */
    fun clockOffsetUs(videoStartNanos: Long, audioStartNanos: Long, manualMs: Int): Long =
        (audioStartNanos - videoStartNanos) / 1000L + manualMs * 1000L

    /** Picks the correlation result when it is reliable and close to the clock estimate, else the clock. */
    fun chooseOffsetUs(clockUs: Long, match: Match?, manualMs: Int): Long {
        if (match == null || !match.reliable) return clockUs
        val matchUs = match.lagMs * 1000L + manualMs * 1000L
        // A correlation peak far from the clock estimate is more likely a repeated sound than the truth.
        return if (abs(matchUs - clockUs) <= MAX_DISAGREEMENT_US) matchUs else clockUs
    }

    const val MIN_SCORE: Float = 0.6f
    private const val MIN_OVERLAP_MS: Int = 1000
    private const val MIN_VARIANCE: Double = 4.0
    private const val MAX_DISAGREEMENT_US: Long = 400_000L
}
