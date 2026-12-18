package com.presetcam.domain.settings

import kotlinx.serialization.Serializable

/**
 * PresetCam's own "Camera Assistant". Samsung's Camera Assistant and developer options are
 * private to the stock camera and cannot be read by a third-party app, so every option here is
 * rebuilt on a real Camera2 / CameraX control. The KDoc of each field names that control.
 *
 * Defaults follow the agreed tuning: lighter sharpening, ISO-adaptive noise reduction, auto
 * lens switching off, quality over shutter speed, auto HDR on, auto flash, skin tones protected.
 */
@Serializable
data class AssistantSettings(
    /** CaptureRequest.EDGE_MODE. */
    val sharpening: Sharpening = Sharpening.LIGHT,
    /**
     * CaptureRequest.NOISE_REDUCTION_MODE. ADAPTIVE follows the live SENSOR_SENSITIVITY and
     * STATISTICS_FACES (see DetailTuner): minimal at low ISO, high quality at high ISO, with
     * lighter sharpening on faces.
     */
    val noiseReduction: NoiseReduction = NoiseReduction.ADAPTIVE,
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
    /** ImageCapture flash mode. AUTO: CONTROL_AE_MODE_ON_AUTO_FLASH fires only when the scene needs it. */
    val flash: FlashSetting = FlashSetting.AUTO,
    /**
     * Keep skin hue and saturation as the camera captured them while a look or filter grades
     * the rest of the frame (skin mask in the GPU colour stage).
     */
    val protectSkinTones: Boolean = true,
    /** Haptic tick on shutter, zoom stops and dials. */
    val haptics: Boolean = true,
    /** Viewfinder aspect for photos; only ratios the sensor streams natively. */
    val photoAspect: PhotoAspect = PhotoAspect.RATIO_4_3,
    /** What the volume keys do on the camera screen. */
    val volumeKeys: VolumeKeyAction = VolumeKeyAction.SHUTTER,
    /** Hold the photo shutter for continuous shots (sequential ImageCapture.takePicture). */
    val burstOnHold: Boolean = true,
    /** MediaActionSound on photo and recording; forced on where the law requires it. */
    val shutterSound: Boolean = true,
    /** Save front-camera photos and videos as previewed (mirrored): ImageCapture.Metadata / VideoCapture mirror mode. */
    val mirrorSelfies: Boolean = true,
    /** Write GPS location into photos and videos (needs location permission). */
    val locationTags: Boolean = false,
    /**
     * Focus enhancer: when the subject is closer than the active lens can focus
     * (LENS_INFO_MINIMUM_FOCUS_DISTANCE), switch to the lens that focuses closest (0.6x) and back.
     */
    val focusEnhancer: Boolean = true,
    /** Horizon level from the gravity sensor. */
    val showLevel: Boolean = false,
    /** Live luminance histogram with clipping warnings (CameraX ImageAnalysis). */
    val showHistogram: Boolean = false,
    /** A second shutter button that can be dragged anywhere over the viewfinder. */
    val floatingShutter: Boolean = false,
) {
    companion object {
        val TIMER_CHOICES: List<Int> = listOf(0, 3, 5, 10)
    }
}

@Serializable
enum class Sharpening { OFF, LIGHT, FULL }

@Serializable
enum class NoiseReduction { ADAPTIVE, MINIMAL, FAST, HIGH_QUALITY }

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

@Serializable
enum class VolumeKeyAction { SHUTTER, ZOOM, SYSTEM_VOLUME }
