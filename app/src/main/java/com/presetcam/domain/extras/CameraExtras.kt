package com.presetcam.domain.extras

import kotlinx.serialization.Serializable

/**
 * Camera and video extras: what holding the shutter does, the preset shelf, the mode order, and
 * the extra video kinds (time-lapse, dual camera) with their options. Saved as JSON beside the
 * pro video settings; unknown or missing fields fall back to these defaults.
 */
@Serializable
data class CameraExtras(
    /** What a long press on the shutter does in the photo modes. */
    val holdShutter: HoldShutter = HoldShutter.RECORD_VIDEO,
    /** Built-in presets the user added to the shelf on top of [PresetShelf.DEFAULT_IDS]. */
    val shownPresets: Set<String> = emptySet(),
    /** Presets the user took off the shelf (built-in or their own). */
    val hiddenPresets: Set<String> = emptySet(),
    /** The mode strip's order by mode name; modes not listed keep their place after the listed ones. */
    val modeOrder: List<String> = emptyList(),
    /** Modes off the strip (in MORE) by name. Photo and Video can never be hidden. */
    val hiddenModes: Set<String> = ModeOrder.IN_MORE,
    /** What the Video mode records. */
    val videoKind: VideoKind = VideoKind.NORMAL,
    /** Time-lapse speed-up, 0 = automatic (see [TimeLapsePlan]). */
    val timeLapseSpeed: Int = 0,
    /** Dual recording: where the second camera's picture sits. */
    val dualLayout: DualLayout = DualLayout.PIP_SMALL,
    /** Dual recording: the front camera fills the frame and the back camera is the small picture. */
    val dualFrontMain: Boolean = false,
    /** Video on auto exposure may lower the frame rate in the dark (down to half) for a cleaner picture. */
    val autoFrameRate: Boolean = true,
    /** Back camera video stays level when the phone tilts (up to 25 degrees), cropped in a little. */
    val horizonLock: Boolean = false,
    /** Front camera video uses the camera's own stabilisation, like the back camera does. */
    val steadySelfie: Boolean = true,
    /** A small button takes a photo while a video records. */
    val photosWhileRecording: Boolean = true,
    /** Photo mode merges the next shots into one picture. */
    val multiExposure: Boolean = false,
    /** How many shots one multiple exposure merges. */
    val multiExposureShots: Int = 2,
    /** How the shots are merged. */
    val multiExposureBlend: ExposureBlend = ExposureBlend.AVERAGE,
) {
    fun normalized(): CameraExtras = copy(
        timeLapseSpeed = if (timeLapseSpeed == 0) 0 else timeLapseSpeed.coerceIn(TimeLapsePlan.MIN_SPEED, TimeLapsePlan.MAX_SPEED),
        multiExposureShots = multiExposureShots.coerceIn(MIN_EXPOSURES, MAX_EXPOSURES),
        hiddenModes = hiddenModes - ModeOrder.FIXED,
    ).let(ModeOrder::migrated)

    companion object {
        const val MIN_EXPOSURES: Int = 2
        const val MAX_EXPOSURES: Int = 9

        /** Time-lapse speeds offered besides Auto. */
        val TIME_LAPSE_SPEEDS: List<Int> = listOf(4, 8, 15, 30, 60, 120)
    }
}

enum class HoldShutter(val label: String) {
    /** Hold to record a video, slide to lock, like the stock cameras' quick video. */
    RECORD_VIDEO("Record a video"),
    BURST("Burst photos"),
    NOTHING("Nothing"),
}

enum class VideoKind(val label: String) {
    NORMAL("Normal"),
    TIME_LAPSE("Time-lapse"),
    /** Back and front cameras together in one video. */
    DUAL("Dual"),
}

enum class DualLayout(val label: String, val scale: Float) {
    /** The second camera as a small picture in a corner. */
    PIP_SMALL("Small inset", 0.3f),
    /** The second camera as a larger picture in a corner, for a reaction or a talking head. */
    PIP_LARGE("Large inset", 0.42f),
}

enum class ExposureBlend(val label: String, val description: String) {
    AVERAGE("Average", "Every shot counts the same, like film exposed several times at reduced exposure"),
    LIGHTEN("Lighten", "Keeps the brightest of the shots: light trails, a bright subject on a dark background"),
    DARKEN("Darken", "Keeps the darkest of the shots: silhouettes on a bright sky"),
    SCREEN("Screen", "Adds light without burning out, like a double exposure on film"),
}
