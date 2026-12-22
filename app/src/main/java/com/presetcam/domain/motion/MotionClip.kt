package com.presetcam.domain.motion

/** One encoded video sample kept for a motion photo. */
class EncodedSample(val data: ByteArray, val ptsUs: Long, val keyFrame: Boolean)

/**
 * The last few seconds of encoded viewfinder video, kept so a motion photo can include the moment
 * before the shutter. Samples are trimmed from the front a whole group of pictures at a time, so
 * the clip always starts on a key frame.
 */
class MotionClip(private val keepUs: Long) {
    private val samples = ArrayDeque<EncodedSample>()

    @Synchronized
    fun add(sample: EncodedSample) {
        samples.addLast(sample)
        trim(sample.ptsUs)
    }

    @Synchronized
    fun clear() = samples.clear()

    @get:Synchronized
    val latestUs: Long? get() = samples.lastOrNull()?.ptsUs

    @get:Synchronized
    val size: Int get() = samples.size

    /**
     * The samples from the last key frame at or before [fromUs] through [toUs]; empty when the
     * clip does not reach back that far with a key frame.
     */
    @Synchronized
    fun slice(fromUs: Long, toUs: Long): List<EncodedSample> {
        val list = samples.toList()
        return ClipWindow.slice(list.map { it.ptsUs }, list.map { it.keyFrame }, fromUs, toUs).map { list[it] }
    }

    /** The clip around a shutter press at [shutterUs] ([ClipWindow.cut]), or null when nothing qualifies. */
    @Synchronized
    fun cut(shutterUs: Long, beforeUs: Long, afterUs: Long): ClipWindow.Cut<EncodedSample>? =
        ClipWindow.cut(samples.toList(), { it.ptsUs }, { it.keyFrame }, shutterUs, beforeUs, afterUs)

    private fun trim(nowUs: Long) {
        // Drop a group of pictures only when the next one still starts early enough.
        while (true) {
            val nextKey = samples.withIndex().firstOrNull { (i, s) -> i > 0 && s.keyFrame }?.index ?: return
            if (samples[nextKey].ptsUs > nowUs - keepUs) return
            repeat(nextKey) { samples.removeFirst() }
        }
    }
}
