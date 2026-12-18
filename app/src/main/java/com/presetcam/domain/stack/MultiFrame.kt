package com.presetcam.domain.stack

import kotlinx.serialization.Serializable

/**
 * PresetCam's own multi-frame capture for a photo preset. Frames are taken as a burst, aligned
 * and merged on the phone; the merged photo then goes through the usual look, filter and retouch.
 */
@Serializable
enum class MultiFrame(val label: String, val description: String) {
    OFF("Single", "One frame, as the camera makes it"),
    SMART("Smart", "4 frames merged: cleaner detail, same look"),
    NIGHT("Night stack", "8 frames handheld, 16 on a tripod: cleaner, brighter shadows"),
    HDR("HDR merge", "3 exposures fused: highlights and shadows both kept"),
    ;

    /** Frames in the burst; a tripod allows a longer night stack. */
    fun frames(onTripod: Boolean): Int = when (this) {
        OFF -> 1
        SMART -> SMART_FRAMES
        NIGHT -> if (onTripod) NIGHT_TRIPOD_FRAMES else NIGHT_FRAMES
        HDR -> HDR_BRACKET_EV.size
    }

    companion object {
        const val SMART_FRAMES: Int = 4
        const val NIGHT_FRAMES: Int = 8
        const val NIGHT_TRIPOD_FRAMES: Int = 16

        /** Exposure of each bracket frame in stops; the first (0) is the reference. */
        val HDR_BRACKET_EV: List<Float> = listOf(0f, -2f, 1f)
    }
}
