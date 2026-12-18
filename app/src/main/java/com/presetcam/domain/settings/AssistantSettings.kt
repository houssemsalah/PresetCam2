package com.presetcam.domain.settings

import kotlinx.serialization.Serializable

/**
 * PresetCam's own "Camera Assistant". Samsung's Camera Assistant and developer options are
 * private to the stock camera and cannot be read by a third-party app, so every option here is
 * rebuilt on a real Camera2 / CameraX control. The KDoc of each field names that control.
 *
 * Defaults follow the agreed tuning: lighter sharpening, auto lens switching off, quality over
 * shutter speed, auto HDR on.
 */
@Serializable
data class AssistantSettings(
    /** CaptureRequest.EDGE_MODE. */
    val sharpening: Sharpening = Sharpening.LIGHT,
    /** CaptureRequest.NOISE_REDUCTION_MODE. */
    val noiseReduction: NoiseReduction = NoiseReduction.HIGH_QUALITY,
    /**
     * Off = lock the physical lens that serves the selected zoom stop
     * (Camera2Interop.Extender.setPhysicalCameraId), so the HAL cannot jump to another lens
     * in low light or at close range. On = the logical camera picks the lens itself.
     */
    val autoLensSwitching: Boolean = false,
    /** ImageCapture CAPTURE_MODE_MAXIMIZE_QUALITY vs CAPTURE_MODE_MINIMIZE_LATENCY. */
    val capturePriority: CapturePriority = CapturePriority.QUALITY,
    /** ImageCapture.OUTPUT_FORMAT_JPEG_ULTRA_HDR (JPEG + gain map) for JPEG presets when supported. */
    val autoHdr: Boolean = true,
    /** Natural tone: replace the vendor tonemap with our own gentle curve (TONEMAP_MODE_CONTRAST_CURVE). */
    val naturalTone: Boolean = true,
    /** CONTROL_VIDEO_STABILIZATION_MODE via CameraX VideoCapture / Preview stabilization. */
    val videoStabilization: VideoStabilization = VideoStabilization.STANDARD,
    /** 10-bit HLG recording (VideoCapture dynamic range HLG_10_BIT). */
    val hdrVideo: Boolean = false,
    /** Viewfinder composition aid; UI only. */
    val grid: GridStyle = GridStyle.OFF,
    /** Self-timer before a photo, in seconds (0, 3, 5 or 10). */
    val timerSeconds: Int = 0,
    /** ImageCapture flash mode. */
    val flash: FlashSetting = FlashSetting.OFF,
    /** Haptic tick on shutter, zoom stops and dials. */
    val haptics: Boolean = true,
    /** Viewfinder aspect for photos; only ratios the sensor streams natively. */
    val photoAspect: PhotoAspect = PhotoAspect.RATIO_4_3,
) {
    companion object {
        val TIMER_CHOICES: List<Int> = listOf(0, 3, 5, 10)
    }
}

@Serializable
enum class Sharpening { OFF, LIGHT, FULL }

@Serializable
enum class NoiseReduction { MINIMAL, FAST, HIGH_QUALITY }

@Serializable
enum class CapturePriority { QUALITY, SPEED }

@Serializable
enum class VideoStabilization { OFF, STANDARD, SUPER_STEADY }

@Serializable
enum class GridStyle { OFF, THIRDS, SQUARE }

@Serializable
enum class FlashSetting { OFF, AUTO, ON }

@Serializable
enum class PhotoAspect { RATIO_4_3, RATIO_16_9 }
