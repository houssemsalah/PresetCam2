package com.presetcam.domain

import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Human-readable exposure values, shared by the UI and the planner warnings. */
object ExposureFormat {
    private const val NANOS_PER_SECOND: Double = 1_000_000_000.0

    /** 1/1000, 1/125, 0.5s, 2s. Sub-second values are shown as the nearest reciprocal. */
    fun shutter(nanos: Long): String {
        require(nanos > 0) { "Exposure time must be positive" }
        val seconds = nanos / NANOS_PER_SECOND
        return if (seconds >= 0.4) {
            val rounded = (seconds * 10).roundToLong() / 10.0
            if (rounded == rounded.toLong().toDouble()) "${rounded.toLong()}s" else "${rounded}s"
        } else {
            "1/${(1.0 / seconds).roundToInt()}"
        }
    }

    fun ev(thirds: Int): String {
        val whole = thirds / 3
        val rest = kotlin.math.abs(thirds % 3)
        val sign = if (thirds > 0) "+" else if (thirds < 0) "−" else "±"
        val absWhole = kotlin.math.abs(whole)
        return when {
            thirds == 0 -> "±0"
            rest == 0 -> "$sign$absWhole"
            absWhole == 0 -> "$sign$rest/3"
            else -> "$sign$absWhole $rest/3"
        }
    }

    /**
     * Shutter stops offered by the Pro dial, in nanoseconds (fast to slow): third stops as on a
     * pro body, plus 1/50 and 1/100, the flicker-safe speeds under 50 Hz mains lighting (LEDs and
     * fluorescents pulse at 100 Hz there), and 1/60 and 1/120 for 60 Hz countries.
     */
    val SHUTTER_STOPS_NANOS: List<Long> = listOf(
        8000, 6400, 5000, 4000, 3200, 2500, 2000, 1600, 1250, 1000, 800, 640, 500, 400, 320, 250, 200,
        160, 125, 120, 100, 80, 60, 50, 40, 30, 25, 20, 15, 13, 10, 8, 6, 5, 4, 3,
    ).map { (NANOS_PER_SECOND / it).roundToLong() } +
        listOf(0.4, 0.5, 0.6, 0.8, 1.0, 1.3, 1.6, 2.0, 2.5, 3.2, 4.0, 5.0, 6.0, 8.0, 10.0, 13.0, 15.0, 20.0, 25.0, 30.0)
            .map { (it * NANOS_PER_SECOND).roundToLong() }

    /** Speeds that don't band under lights pulsing at twice the mains frequency (100 or 120 Hz). */
    fun isFlickerSafe(nanos: Long, mainsHz: Int): Boolean {
        if (mainsHz <= 0) return false
        val period = NANOS_PER_SECOND.toDouble() / (2 * mainsHz)
        val cycles = nanos / period
        return cycles >= 0.98 && kotlin.math.abs(cycles - kotlin.math.round(cycles)) < 0.02
    }

    val ISO_STOPS: List<Int> = listOf(50, 64, 80, 100, 125, 160, 200, 250, 320, 400, 500, 640, 800, 1000, 1250, 1600, 2000, 2500, 3200)
}
