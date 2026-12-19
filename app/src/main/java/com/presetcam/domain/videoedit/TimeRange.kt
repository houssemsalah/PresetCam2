package com.presetcam.domain.videoedit

import kotlinx.serialization.Serializable
import kotlin.math.roundToLong

/**
 * Time on the video timeline is kept in microseconds as [Long], the unit Media3 uses, so values
 * pass to the exporter without conversion or rounding.
 */
object Us {
    const val PER_MS: Long = 1_000L
    const val PER_SECOND: Long = 1_000_000L

    fun ms(ms: Long): Long = ms * PER_MS
    fun seconds(s: Double): Long = (s * PER_SECOND).roundToLong()
    fun toMs(us: Long): Long = us / PER_MS
}

/** A half-open span of time `[startUs, endUs)`. */
@Serializable
data class TimeRange(val startUs: Long, val endUs: Long) {
    init {
        require(endUs >= startUs) { "endUs ($endUs) must not be before startUs ($startUs)" }
    }

    val durationUs: Long get() = endUs - startUs

    operator fun contains(timeUs: Long): Boolean = timeUs >= startUs && timeUs < endUs

    /** True when the two spans share any time (touching ends do not overlap). */
    fun overlaps(other: TimeRange): Boolean = startUs < other.endUs && other.startUs < endUs

    fun shift(deltaUs: Long): TimeRange = TimeRange(startUs + deltaUs, endUs + deltaUs)
}
