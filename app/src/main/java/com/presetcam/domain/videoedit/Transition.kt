package com.presetcam.domain.videoedit

import kotlinx.serialization.Serializable

/**
 * The look of a change from one clip to the next.
 *
 * Overlapping transitions play the end of the outgoing clip and the start of the incoming clip at
 * the same time, so the timeline gets shorter by the transition's length. Dips do not overlap:
 * the outgoing clip fades to a colour over the first half and the incoming clip fades in from it
 * over the second half, so the timeline length does not change and the exporter needs no second
 * video lane for them.
 */
@Serializable
enum class TransitionType(val overlaps: Boolean) {
    CROSSFADE(overlaps = true),
    FADE_THROUGH_BLACK(overlaps = false),
    FADE_THROUGH_WHITE(overlaps = false),
    SLIDE_LEFT(overlaps = true),
    SLIDE_RIGHT(overlaps = true),
    SLIDE_UP(overlaps = true),
    SLIDE_DOWN(overlaps = true),
    WIPE_LEFT(overlaps = true),
    WIPE_RIGHT(overlaps = true),
    ZOOM_IN(overlaps = true),
}

/** A transition from the clip that owns it to the clip after it. */
@Serializable
data class Transition(
    val type: TransitionType,
    val durationUs: Long = DEFAULT_DURATION_US,
) {
    init {
        require(durationUs > 0) { "transition durationUs must be positive" }
    }

    /** Time the transition takes off the timeline (0 for dips). */
    val overlapUs: Long get() = if (type.overlaps) durationUs else 0L

    companion object {
        const val MIN_DURATION_US: Long = 100L * Us.PER_MS
        const val DEFAULT_DURATION_US: Long = 500L * Us.PER_MS
        const val MAX_DURATION_US: Long = 3L * Us.PER_SECOND

        /**
         * Longest transition that fits between clips of these lengths. Each side may give at most
         * half its length, so a clip with transitions at both ends never has them overlap.
         */
        fun maxDurationBetween(outgoingDurationUs: Long, incomingDurationUs: Long): Long =
            minOf(outgoingDurationUs / 2, incomingDurationUs / 2, MAX_DURATION_US)
    }
}
