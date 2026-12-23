package com.presetcam.domain.stack

import kotlinx.serialization.Serializable

/**
 * PresetCam's own multi-frame capture for a photo preset. Frames are taken as a burst, aligned
 * and merged on the phone; the merged photo then goes through the usual look, filter and retouch.
 * [proOnly] captures belong to Pro mode: other modes switch them off.
 */
@Serializable
enum class MultiFrame(val label: String, val description: String, val proOnly: Boolean = false) {
    OFF("Single", "One frame, as the camera makes it"),
    SMART("Smart", "4 frames merged: cleaner detail, same look"),
    NIGHT("Night stack", "8 frames handheld, 16 on a tripod: cleaner, brighter shadows"),
    HDR("HDR merge", "3 exposures fused: highlights and shadows both kept"),
    AEB_3("AEB 3", "3 photos 1 stop apart (-1, 0, +1), each saved, to merge later in an editor", proOnly = true),
    AEB_5("AEB 5", "5 photos 1 stop apart (-2 to +2), each saved, to merge later in an editor", proOnly = true),
    AEB_7("AEB 7", "7 photos 1 stop apart (-3 to +3), each saved, to merge later in an editor", proOnly = true),
    FOCUS_STACK("Focus stack", "8 photos focused from near to far, merged so all of it is sharp. Use a tripod", proOnly = true),
    LONG_EXPOSURE("Long exposure", "Frames over 2 to 10 seconds averaged: silky water, smooth crowds and clouds", proOnly = true),
    LIGHT_TRAILS("Light trails", "Frames over 2 to 12 seconds, the brightest of each pixel kept: car lights, fireworks", proOnly = true),
    ASTRO("Astro", "Up to 64 of the longest frames the sensor allows, aligned and averaged. Needs a tripod", proOnly = true),
    /**
     * RAW HDR mode: a burst of RAW frames merged ([com.presetcam.domain.raw.RawMerge]) and developed
     * by PresetCam's own developer ([com.presetcam.domain.raw.RawDevelop]) into the saved JPEG.
     */
    RAW_FUSION("RAW HDR", "8 RAW frames merged and developed by PresetCam: cleaner shadows, more highlight detail"),
    ;

    /** Exposure brackets saved one by one (AEB), not merged. */
    val savesEachFrame: Boolean get() = this == AEB_3 || this == AEB_5 || this == AEB_7

    /** Captures that average or blend frames over time: kept in cache files, merged one at a time. */
    val isTimeStack: Boolean get() = this == LONG_EXPOSURE || this == LIGHT_TRAILS || this == ASTRO

    /** Frames in the burst; a tripod allows a longer night stack, long exposure and astro. */
    fun frames(onTripod: Boolean): Int = when (this) {
        OFF -> 1
        SMART -> SMART_FRAMES
        NIGHT -> if (onTripod) NIGHT_TRIPOD_FRAMES else NIGHT_FRAMES
        HDR -> HDR_BRACKET_EV.size
        AEB_3 -> 3
        AEB_5 -> 5
        AEB_7 -> 7
        FOCUS_STACK -> FOCUS_STACK_FRAMES
        LONG_EXPOSURE -> if (onTripod) LONG_TRIPOD_FRAMES else LONG_FRAMES
        LIGHT_TRAILS -> if (onTripod) TRAILS_TRIPOD_FRAMES else TRAILS_FRAMES
        ASTRO -> if (onTripod) ASTRO_TRIPOD_FRAMES else ASTRO_FRAMES
        RAW_FUSION -> RAW_FUSION_FRAMES
    }

    companion object {
        const val SMART_FRAMES: Int = 4
        const val NIGHT_FRAMES: Int = 8
        const val NIGHT_TRIPOD_FRAMES: Int = 16
        const val FOCUS_STACK_FRAMES: Int = 8
        const val LONG_FRAMES: Int = 24
        const val LONG_TRIPOD_FRAMES: Int = 40
        const val TRAILS_FRAMES: Int = 24
        const val TRAILS_TRIPOD_FRAMES: Int = 48
        const val ASTRO_FRAMES: Int = 16
        const val ASTRO_TRIPOD_FRAMES: Int = 64
        /** RAW frames of a RAW HDR shot: noise falls by about 1.5 stops, memory stays within one merge. */
        const val RAW_FUSION_FRAMES: Int = 8

        /** Exposure of each bracket frame in stops; the first (0) is the reference. */
        val HDR_BRACKET_EV: List<Float> = listOf(0f, -2f, 1f)
    }
}
