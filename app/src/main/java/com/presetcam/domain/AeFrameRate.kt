package com.presetcam.domain

/**
 * The auto-exposure frame-rate range that keeps auto exposure at or faster than the "slowest shutter"
 * setting (R4 item 4). An exposure can not last longer than a frame, so a range whose lowest rate is
 * N fps holds every exposure to 1/N s or faster: the limit is enforced by the camera itself on every
 * frame, not only corrected at the shutter.
 *
 * Phones offer ranges up to about 30 or 60 fps, so this reaches 1/30 s (or 1/60 s on some): a faster
 * limit (1/125 s) gets the range with the highest lowest rate the camera has, the closest it can come,
 * and the still is still held to the exact limit at the shutter (the Auto ISO limit).
 */
object AeFrameRate {
    /**
     * The range for [slowestPerSecond] (the setting's N in 1/N s; 0 or less = no limit) from the
     * camera's [available] ranges (lower to upper fps), or null when there is no limit or nothing
     * would change: no range with a lowest rate of at least [MIN_USEFUL_FPS].
     *
     * Of the ranges whose lowest rate reaches the limit it takes the lowest such rate (more light per
     * frame), then the highest upper rate (a smooth preview). When none reaches it, the range with the
     * highest lowest rate.
     */
    fun forSlowestShutter(slowestPerSecond: Int, available: List<Pair<Int, Int>>): Pair<Int, Int>? {
        if (slowestPerSecond <= 0) return null
        val usable = available.filter { (lower, upper) -> lower in MIN_USEFUL_FPS..upper }
        if (usable.isEmpty()) return null
        val reaching = usable.filter { it.first >= slowestPerSecond }
        return if (reaching.isNotEmpty()) {
            reaching.sortedWith(compareBy<Pair<Int, Int>> { it.first }.thenByDescending { it.second }).first()
        } else {
            usable.sortedWith(compareByDescending<Pair<Int, Int>> { it.first }.thenByDescending { it.second }).first()
        }
    }

    /**
     * Ranges starting below this many fps let exposures run to 1/7 s or longer: no help for a limit,
     * and they are the camera's own low-light ranges.
     */
    const val MIN_USEFUL_FPS: Int = 8
}
