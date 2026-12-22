package com.presetcam.domain

/**
 * The auto-exposure frame-rate range that keeps auto exposure at or faster than the "slowest shutter"
 * setting (R4 item 4). An exposure can not last longer than a frame, so a range whose lowest rate is
 * N fps holds every exposure to 1/N s or faster: the limit is enforced by the camera itself on every
 * frame, not only corrected at the shutter.
 *
 * Phones offer ranges up to about 30 or 60 fps, so this reaches 1/30 s (or 1/60 s on some). A faster
 * limit (1/125 s) can not be a frame rate: it gets the closest range up to [MAX_FALLBACK_FPS] (a fixed
 * 60 fps viewfinder would cost power and heat for nothing), and the still is held to the exact limit
 * at the shutter (the Auto ISO limit). A viewfinder cap for heat or battery always wins: no range above
 * it is chosen.
 */
object AeFrameRate {
    /**
     * The range for [slowestPerSecond] (the setting's N in 1/N s; 0 or less = no limit) from the
     * camera's [available] ranges (lower to upper fps), at most [maxFps] (the heat or battery cap; null =
     * none), or null when there is no limit or nothing would change: no range with a lowest rate of at
     * least [MIN_USEFUL_FPS] within the cap.
     *
     * Of the ranges whose lowest rate reaches the limit it takes the lowest such rate (more light per
     * frame), then the highest upper rate (a smooth preview). When none reaches it, the range with the
     * highest lowest rate up to [MAX_FALLBACK_FPS].
     */
    fun forSlowestShutter(slowestPerSecond: Int, available: List<Pair<Int, Int>>, maxFps: Int? = null): Pair<Int, Int>? {
        if (slowestPerSecond <= 0) return null
        val usable = available.filter { (lower, upper) -> lower in MIN_USEFUL_FPS..upper && (maxFps == null || upper <= maxFps) }
        if (usable.isEmpty()) return null
        val reaching = usable.filter { it.first >= slowestPerSecond }
        return if (reaching.isNotEmpty()) {
            reaching.sortedWith(compareBy<Pair<Int, Int>> { it.first }.thenByDescending { it.second }).first()
        } else {
            usable.filter { it.first <= MAX_FALLBACK_FPS }
                .sortedWith(compareByDescending<Pair<Int, Int>> { it.first }.thenByDescending { it.second }).firstOrNull()
        }
    }

    /**
     * Ranges starting below this many fps let exposures run to 1/7 s or longer: no help for a limit,
     * and they are the camera's own low-light ranges.
     */
    const val MIN_USEFUL_FPS: Int = 8

    /** Highest lowest rate taken for a limit no frame rate can reach: 1/30 s, a normal viewfinder. */
    const val MAX_FALLBACK_FPS: Int = 30
}
