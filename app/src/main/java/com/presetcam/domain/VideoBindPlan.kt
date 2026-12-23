package com.presetcam.domain

import kotlin.math.min

/**
 * R-020: photos while recording add a third stream, and on some cameras the only way to fit three
 * is a smaller video (4K comes out as 1440p). The video size the user picked matters more than
 * the photos, so a bind that shrinks the video is tried again without the photo stream.
 */
object VideoBindPlan {
    fun shortSide(quality: VideoQuality): Int = when (quality) {
        VideoQuality.SD -> 480
        VideoQuality.HD -> 720
        VideoQuality.FHD -> 1080
        VideoQuality.UHD -> 2160
    }

    /** True when the bound video is at least [requested], or its size isn't known. */
    fun deliversQuality(requested: VideoQuality, width: Int?, height: Int?): Boolean {
        if (width == null || height == null || width <= 0 || height <= 0) return true
        return min(width, height) >= shortSide(requested)
    }
}
