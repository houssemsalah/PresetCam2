package com.presetcam.domain.edit

/**
 * Turns a long job's progress into an honest time left, measured from how fast this job is
 * going on this phone, not from a guess made before it started (R-065). A new label, or a
 * fraction that goes back, starts the clock again, since that is a new stage.
 */
class ProgressClock {
    private var label: String? = null
    private var startedMs = 0L
    private var lastFraction = 0f

    /** [label] with the time left added once enough is done to judge it, e.g. "AI denoise · about 3 min left". */
    fun label(label: String, fraction: Float, nowMs: Long): String {
        if (label != this.label || fraction < lastFraction) {
            this.label = label
            startedMs = nowMs
        }
        lastFraction = fraction
        val left = timeLeft(nowMs - startedMs, fraction) ?: return label
        return "$label · $left"
    }

    companion object {
        /** Below this much done, the first tiles (model start-up) would make the estimate too long. */
        private const val MIN_FRACTION = 0.03f
        private const val MIN_ELAPSED_MS = 2_000L

        /** "a few seconds left", "about 40 s left" or "about 3 min left"; null while too little is done to judge. */
        fun timeLeft(elapsedMs: Long, fraction: Float): String? {
            if (fraction < MIN_FRACTION || fraction >= 1f || elapsedMs < MIN_ELAPSED_MS) return null
            val leftMs = elapsedMs * (1f - fraction) / fraction
            val seconds = ((leftMs + 999f) / 1000f).toLong()
            return when {
                seconds < 10 -> "a few seconds left"
                seconds < 60 -> "about ${(seconds + 4) / 5 * 5} s left"
                else -> "about ${(seconds + 30) / 60} min left"
            }
        }
    }
}
