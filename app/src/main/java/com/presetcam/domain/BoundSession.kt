package com.presetcam.domain

/**
 * Warnings that only the bound camera session can tell (spec B-12). The planner already warns
 * when a frame rate is known to be unavailable; this adds the case where the camera still refused
 * the planned rate when the session was bound and the engine fell back to a lower one.
 */
object BoundSession {
    /**
     * [planned] plus an [PlanWarning.FpsFallback] when the session runs at [boundFps], below the
     * plan's [plannedFps]. A time-lapse binds at its own low rate on purpose, so it never warns.
     */
    fun warnings(planned: List<PlanWarning>, plannedFps: Int?, boundFps: Int?, timeLapse: Boolean): List<PlanWarning> {
        if (timeLapse || plannedFps == null || boundFps == null || boundFps >= plannedFps) return planned
        val fallback = PlanWarning.FpsFallback(plannedFps, boundFps)
        return if (planned.any { it is PlanWarning.FpsFallback && it.applied == boundFps }) planned else planned + fallback
    }
}
