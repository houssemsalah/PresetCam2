package com.presetcam.domain.videoedit

import kotlinx.serialization.Serializable
import kotlin.math.roundToLong

/** Allowed playback speeds, as in phone editors: 0.1x slow motion up to 10x fast forward. */
object Speed {
    const val MIN: Float = 0.1f
    const val MAX: Float = 10f
    const val NORMAL: Float = 1f

    /** Speeds offered as one-tap chips. */
    val PRESETS: List<Float> = listOf(0.25f, 0.5f, 1f, 1.5f, 2f, 4f)

    fun clamp(speed: Float): Float = if (speed.isNaN()) NORMAL else speed.coerceIn(MIN, MAX)

    /** Timeline length of [sourceDurationUs] played at [speed]. */
    fun timelineDuration(sourceDurationUs: Long, speed: Float): Long = (sourceDurationUs / speed.toDouble()).roundToLong()

    /** Source length that plays for [timelineDurationUs] at [speed]. */
    fun sourceDuration(timelineDurationUs: Long, speed: Float): Long = (timelineDurationUs * speed.toDouble()).roundToLong()
}

/** Gain values: 0 is silent, 1 is as recorded, up to 2 (+6 dB) for quiet recordings. */
object Gain {
    const val MAX: Float = 2f

    fun clamp(gain: Float): Float = if (gain.isNaN()) 1f else gain.coerceIn(0f, MAX)
}

/**
 * One piece of a source on the main (picture) track. [sourceStartUs]..[sourceEndUs] is the part
 * of the file used; the clip lasts that long divided by [speed]. [transitionOut] leads into the
 * next clip and is dropped when the clip is last.
 */
@Serializable
data class VideoClip(
    val id: String,
    val sourceId: String,
    val sourceStartUs: Long,
    val sourceEndUs: Long,
    val speed: Float = Speed.NORMAL,
    /** Gain for the clip's own sound. */
    val volume: Float = 1f,
    val muted: Boolean = false,
    val transitionOut: Transition? = null,
) {
    init {
        require(sourceEndUs > sourceStartUs) { "clip $id must have a positive length" }
        require(sourceStartUs >= 0) { "clip $id must not start before the source" }
    }

    val sourceRange: TimeRange get() = TimeRange(sourceStartUs, sourceEndUs)
    val sourceDurationUs: Long get() = sourceEndUs - sourceStartUs

    /** Length on the timeline, after speed. */
    val durationUs: Long get() = Speed.timelineDuration(sourceDurationUs, speed)

    /** Source time shown [offsetUs] after the clip starts on the timeline. */
    fun sourceTimeAt(offsetUs: Long): Long =
        (sourceStartUs + Speed.sourceDuration(offsetUs, speed)).coerceIn(sourceStartUs, sourceEndUs)

    /** Effective gain of the clip's own sound. */
    val effectiveVolume: Float get() = if (muted) 0f else volume

    companion object {
        /** Shortest clip a trim or split may leave: three frames at 30 fps. */
        const val MIN_DURATION_US: Long = 100L * Us.PER_MS
    }
}

/** What an extra sound track is for. Voiceovers lower the clips' own sound by default. */
@Serializable
enum class AudioTrackKind { MUSIC, VOICEOVER, EFFECTS }

/** A piece of sound placed at [timelineStartUs] on an [AudioTrack]. */
@Serializable
data class AudioClip(
    val id: String,
    val sourceId: String,
    val sourceStartUs: Long,
    val sourceEndUs: Long,
    val timelineStartUs: Long,
    val volume: Float = 1f,
    val fadeInUs: Long = 0L,
    val fadeOutUs: Long = 0L,
    val speed: Float = Speed.NORMAL,
) {
    init {
        require(sourceEndUs > sourceStartUs) { "audio clip $id must have a positive length" }
        require(sourceStartUs >= 0) { "audio clip $id must not start before the source" }
        require(timelineStartUs >= 0) { "audio clip $id must not start before the timeline" }
        require(fadeInUs >= 0 && fadeOutUs >= 0) { "fades must not be negative" }
    }

    val durationUs: Long get() = Speed.timelineDuration(sourceEndUs - sourceStartUs, speed)
    val timelineEndUs: Long get() = timelineStartUs + durationUs
    val timelineRange: TimeRange get() = TimeRange(timelineStartUs, timelineEndUs)
}

/**
 * A row of sound under the picture. Clips on one track never overlap and are kept in time order.
 * When [ducksClipAudio] is set, the clips' own sound drops by [duckGain] while this track plays.
 */
@Serializable
data class AudioTrack(
    val id: String,
    val kind: AudioTrackKind,
    val clips: List<AudioClip> = emptyList(),
    val volume: Float = 1f,
    val muted: Boolean = false,
    val ducksClipAudio: Boolean = kind == AudioTrackKind.VOICEOVER,
    val duckGain: Float = DEFAULT_DUCK_GAIN,
) {
    val effectiveVolume: Float get() = if (muted) 0f else volume

    companion object {
        /** About -12 dB, the usual level for music under speech. */
        const val DEFAULT_DUCK_GAIN: Float = 0.25f

        /** Time the clips' own sound takes to dip and recover around a ducking clip. */
        const val DUCK_RAMP_US: Long = 250L * Us.PER_MS
    }
}
