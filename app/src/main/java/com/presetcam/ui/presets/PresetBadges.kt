package com.presetcam.ui.presets

import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.VideoQuality
import com.presetcam.domain.stack.MultiFrame
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The short technical tags on a preset card (RAW, 4K, 60, HDR, the lens): what the preset
 * records, in at most a few characters each. Cards only; strip chips stay a plain name (§B3).
 * Pure, so it is unit-tested without Compose.
 */
object PresetBadges {

    fun of(preset: CameraPreset): List<String> = buildList {
        when (preset.mode) {
            CaptureMode.PHOTO -> {
                if (preset.photoFormat.includesRaw) add("RAW")
                if (preset.multiFrame == MultiFrame.HDR) add("HDR")
            }
            CaptureMode.VIDEO -> {
                when (preset.video.quality) {
                    VideoQuality.UHD -> add("4K")
                    VideoQuality.FHD -> add("1080p")
                    VideoQuality.HD -> add("720p")
                    VideoQuality.SD -> Unit
                }
                if (preset.video.fps >= HIGH_FPS) add("${preset.video.fps}")
                if (preset.options.hdrVideo == true) add("HDR")
            }
        }
        if (preset.facing == CameraFacing.BACK && abs(preset.zoomRatio - 1f) >= ZOOM_TOLERANCE) add(zoom(preset.zoomRatio))
    }

    /** "0.6x", "3x", "5x". */
    fun zoom(ratio: Float): String {
        val tenths = (ratio * 10f).roundToInt()
        return if (tenths % 10 == 0) "${tenths / 10}x" else "${tenths / 10}.${tenths % 10}x"
    }

    private const val HIGH_FPS = 60
    private const val ZOOM_TOLERANCE = 0.05f
}
