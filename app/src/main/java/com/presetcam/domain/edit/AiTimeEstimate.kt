package com.presetcam.domain.edit

import kotlin.math.ceil

/**
 * How long an AI tool will take on the whole photo, from what it just took on the preview on
 * this phone. Both runs use the same model on the same chip with the same tile size, so the time
 * per tile carries over; it is a measurement, not a table figure (R-069).
 */
object AiTimeEstimate {
    /** Milliseconds for [fullTiles] at the pace of [previewMs] for [previewTiles], or null without a pace. */
    fun fullPhotoMs(previewMs: Long, previewTiles: Int, fullTiles: Int): Long? {
        if (previewMs <= 0 || previewTiles <= 0 || fullTiles <= 0) return null
        return previewMs * fullTiles / previewTiles
    }

    /** "about 40 s" or "about 3 min", rounded up, as the editor says it. */
    fun duration(ms: Long): String {
        val seconds = ms / 1000.0
        return when {
            seconds < 10 -> "a few seconds"
            seconds < 60 -> "about ${(ceil(seconds / 5) * 5).toInt()} s"
            else -> "about ${ceil(seconds / 60).toInt()} min"
        }
    }

    /**
     * The line shown under an AI tool once its preview is drawn. [background] is true for a tool
     * the editor runs on the whole photo as soon as it is applied, false for one a save runs.
     */
    fun note(ms: Long, background: Boolean): String = if (background) {
        "The whole photo takes ${duration(ms)} on this phone. It starts when you tap Apply and goes on while you edit"
    } else {
        "The whole photo takes ${duration(ms)} on this phone, when you save"
    }
}
