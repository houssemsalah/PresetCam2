package com.presetcam.domain.motion

/**
 * Which of the buffered viewfinder samples form a motion photo's clip (R14 / ST32): the moment
 * [before] the shutter press through [after] it, starting on a key frame so the clip decodes from
 * its first frame. Pure, over sample timestamps and key-frame flags only, so the window is tested
 * without a camera or an encoder.
 */
object ClipWindow {
    /**
     * The chosen samples, in buffer order. [firstUs] is the first sample's timestamp: the muxer
     * rebases every sample by it, so the clip starts at 0. [presentationUs] is where the still sits in
     * the clip; [preRollUs] how much video really precedes the shutter (negative when the buffer
     * starts after it); [lengthUs] the clip's length from its first to its last sample.
     */
    data class Cut<T>(
        val samples: List<T>,
        val firstUs: Long,
        val presentationUs: Long,
        val preRollUs: Long,
        val lengthUs: Long,
    ) {
        /** A sample's timestamp in the clip: rebased so the first sample is at 0. */
        fun rebasedUs(ptsUs: Long): Long = ptsUs - firstUs
    }

    /**
     * Indices of [ptsUs]/[keyFrame] (one entry per buffered sample, oldest first) from the last key
     * frame at or before [fromUs] through the last sample at or before [toUs]. When no key frame is
     * that early (the buffer starts late, e.g. just after motion photos were turned on) the clip
     * starts at the first key frame there is; with no key frame at all it is empty.
     */
    fun slice(ptsUs: List<Long>, keyFrame: List<Boolean>, fromUs: Long, toUs: Long): List<Int> {
        require(ptsUs.size == keyFrame.size) { "One key-frame flag per sample" }
        var start = -1
        for (i in ptsUs.indices) if (keyFrame[i] && ptsUs[i] <= fromUs) start = i
        if (start < 0) start = keyFrame.indexOfFirst { it }
        if (start < 0) return emptyList()
        return (start until ptsUs.size).filter { ptsUs[it] <= toUs }
    }

    /**
     * The clip of [samples] around a shutter press at [shutterUs]: [beforeUs] before it through
     * [afterUs] after it ([slice]); null when no sample qualifies.
     */
    fun <T> cut(
        samples: List<T>,
        ptsUs: (T) -> Long,
        keyFrame: (T) -> Boolean,
        shutterUs: Long,
        beforeUs: Long,
        afterUs: Long,
    ): Cut<T>? {
        val times = samples.map(ptsUs)
        val picked = slice(times, samples.map(keyFrame), shutterUs - beforeUs, shutterUs + afterUs)
        if (picked.isEmpty()) return null
        val firstUs = times[picked.first()]
        return Cut(
            samples = picked.map { samples[it] },
            firstUs = firstUs,
            presentationUs = (shutterUs - firstUs).coerceAtLeast(0L),
            preRollUs = shutterUs - firstUs,
            lengthUs = times[picked.last()] - firstUs,
        )
    }

    /**
     * True when the clip holds less than two thirds of the wanted [beforeUs] before the shutter (the
     * ST32 finding: no pre-roll at all), compared in whole milliseconds as the log reports them.
     */
    fun shortPreRoll(preRollUs: Long, beforeUs: Long): Boolean = preRollUs / 1000 < beforeUs / 1000 * 2 / 3
}
