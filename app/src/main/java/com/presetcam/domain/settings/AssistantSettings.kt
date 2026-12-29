package com.presetcam.domain.settings

import kotlinx.serialization.Serializable

/**
 * PresetCam's own "Camera Assistant". Samsung's Camera Assistant and developer options are
 * private to the stock camera and cannot be read by a third-party app, so every option here is
 * rebuilt on a real Camera2 / CameraX control. The KDoc of each field names that control.
 *
 * Defaults follow the agreed tuning: lighter sharpening, ISO-adaptive noise reduction, auto
 * lens switching off, quality over shutter speed, auto HDR on, auto flash, skin tones protected.
 * Timer, flash, capture priority, stabilisation and HDR video can be overridden per preset
 * ([com.presetcam.domain.PresetOptions]); the self-timer exists only per preset.
 */
@Serializable
data class AssistantSettings(
    /** CaptureRequest.EDGE_MODE. */
    val sharpening: Sharpening = Sharpening.LIGHT,
    /**
     * CaptureRequest.NOISE_REDUCTION_MODE. ADAPTIVE follows the live SENSOR_SENSITIVITY and
     * STATISTICS_FACES (see DetailTuner): minimal at low ISO, high quality at high ISO, with
     * lighter sharpening on faces. MINIMAL, FAST and HIGH_QUALITY are fixed overrides: they apply
     * to every frame and turn the ISO and face adaptation off (CameraEngine drops AdaptiveDetail).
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
    /**
     * What wins when the locked lens can't save the camera's own Ultra HDR: ULTRA_HDR releases the
     * lock where the logical camera serves the framing from that same sensor (the 1x lens and
     * wider), so the camera writes Ultra HDR; LENS keeps every lock. A longer lens (3x, 5x) is
     * always kept: released, the logical camera served the 3x framing from a main-sensor crop
     * (IQ2). Locked photos get Lumora's highlight gain map. Presets may override it. The zoom
     * never changes.
     */
    val ultraHdrPriority: UltraHdrPriority = UltraHdrPriority.ULTRA_HDR,
    /**
     * Night and Portrait photos (vendor extensions) get the look's colours after the phone has
     * processed them. The viewfinder shows the phone's colours. The grade changes colour only,
     * so the depth blur, faces and night merge stay as the phone made them.
     */
    val gradeVendorPhotos: Boolean = false,
    /**
     * With a look on, Ultra HDR is kept: CameraX can't run a viewfinder effect next to Ultra HDR,
     * so the look is applied to the saved photo instead (its gain map is kept) and the
     * viewfinder shows the camera's colours.
     */
    val looksKeepUltraHdr: Boolean = false,
    /** Default video stabilisation (VideoCapture / Preview stabilization); presets may override it. */
    val videoStabilization: VideoStabilization = VideoStabilization.STANDARD,
    /** Default for 10-bit HLG recording (VideoCapture HLG_10_BIT); presets may override it. */
    val hdrVideo: Boolean = false,
    /** Viewfinder composition aid; UI only. */
    val grid: GridStyle = GridStyle.OFF,
    /**
     * ImageCapture flash mode; presets may override it. AUTO fires only when the scene needs it.
     * On the front camera, AUTO and ON light the screen (ImageCapture.FLASH_MODE_SCREEN).
     */
    val flash: FlashSetting = FlashSetting.AUTO,
    /**
     * Keep skin hue and saturation as the camera captured them while a look or filter grades
     * the rest of the frame (skin mask in the GPU colour stage).
     */
    val protectSkinTones: Boolean = true,
    /**
     * CaptureRequest.CONTROL_AE_ANTIBANDING_MODE: auto exposure picks shutter speeds that don't
     * band under lights pulsing at twice the mains frequency (50 Hz in Tunisia and Europe, 60 Hz
     * in the Americas). AUTO lets the camera detect it.
     */
    val antiBanding: AntiBanding = AntiBanding.AUTO,
    /** Haptic tick on shutter, zoom stops and dials. */
    val haptics: Boolean = true,
    /** Photo aspect: 4:3 and 16:9 are sensor streams; 1:1 and 3:2 are exact crops (CameraX ViewPort). */
    val photoAspect: PhotoAspect = PhotoAspect.RATIO_4_3,
    /**
     * Photo size in megapixels, chosen from the JPEG sizes the camera driver lists for apps;
     * 0 = the largest it offers (ResolutionSelector with a ResolutionStrategy otherwise).
     */
    val photoMegapixels: Int = 0,
    /**
     * Hi-Res: plain photos are taken as a short burst and merged onto a twice-finer grid by
     * multi-frame super-resolution (up to 25 MP of measured detail, not upscaled).
     */
    val hiRes: Boolean = false,
    /** What the volume keys do on the camera screen. */
    val volumeKeys: VolumeKeyAction = VolumeKeyAction.SHUTTER,
    /** Hold the photo shutter for continuous shots (sequential ImageCapture.takePicture). */
    val burstOnHold: Boolean = true,
    /** Take the photo the moment the shutter is touched, not when the finger lifts. */
    val quickShutter: Boolean = true,
    /** Wait for autofocus to lock on the centre before each photo (slower, but no soft shots). */
    val focusFirst: Boolean = false,
    /** Auto ISO limit for single photos in auto exposure: highest ISO, 0 = no limit (the camera decides). */
    val autoIsoMax: Int = 0,
    /** Slowest shutter auto exposure may use for single photos, as 1/N s; 0 = the camera decides. */
    val autoSlowestShutter: Int = 0,
    /**
     * Photo sound: MediaActionSound SHUTTER_CLICK on each photo. Off by default; Android plays it
     * anyway where the law requires it (CameraInfo.mustPlayShutterSound()). The key keeps its old
     * name so stored settings carry over.
     */
    val shutterSound: Boolean = false,
    /**
     * Recording sounds: START/STOP_VIDEO_RECORDING beeps. Before the split one switch drove both,
     * so settings saved before this field existed take the photo sound value (default = it).
     */
    val recordingSounds: Boolean = shutterSound,
    /** No camera sounds while the phone is on silent or vibrate (unless the law requires them). */
    val followSilentMode: Boolean = true,
    /** Save front-camera photos and videos as previewed (mirrored): ImageCapture.Metadata / VideoCapture mirror mode. */
    val mirrorSelfies: Boolean = true,
    /** Retouch Studio also saves the untouched photo ("…_original.jpg") next to the retouched one. */
    val keepRetouchOriginal: Boolean = true,
    /** Write GPS location into photos and videos (needs location permission). */
    val locationTags: Boolean = false,
    /** Shared photos keep where they were taken; off: the share sheet gets a copy without it (R-077). */
    val shareLocation: Boolean = false,
    /**
     * Focus enhancer: when a locked lens sits at its closest focus without reaching focus
     * (LENS_INFO_MINIMUM_FOCUS_DISTANCE, CONTROL_AF_STATE), release the lock so the camera can
     * use a closer-focusing lens (ultra-wide crop at 1x, main-lens crop for the teles), and lock
     * again once the subject is far enough.
     */
    val focusEnhancer: Boolean = true,
    /** Horizon level from the gravity sensor. */
    val showLevel: Boolean = false,
    /** Live luminance histogram of the viewfinder image with clipping warnings. */
    val showHistogram: Boolean = false,
    /** A second shutter button that can be dragged anywhere over the viewfinder. */
    val floatingShutter: Boolean = false,
    /**
     * Motion photos: 1.5 s of video before and after each photo, saved inside the JPEG in the
     * Google Motion Photo format (plays in Samsung Gallery and Google Photos), with a "best moment"
     * copy when someone blinked in the photo.
     */
    val motionPhoto: Boolean = false,
    /** Palm shutter: hold an open palm up beside your head to start a 2 s timer. */
    val palmShutter: Boolean = false,
    /** Voice shutter: "cheese", "smile", "capture", "shoot" (and "record" in video). Needs the microphone. */
    val voiceShutter: Boolean = false,
)

@Serializable
enum class Sharpening { OFF, LIGHT, FULL }

/** Mains flicker the auto exposure avoids; [OFF] lets it use any shutter speed. */
@Serializable
enum class AntiBanding(val mainsHz: Int?) { AUTO(null), HZ_50(50), HZ_60(60), OFF(null) }

@Serializable
enum class NoiseReduction { ADAPTIVE, MINIMAL, FAST, HIGH_QUALITY }

@Serializable
enum class CapturePriority { QUALITY, SPEED }

/** Lens lock against Ultra HDR when the locked lens can't save Ultra HDR. */
@Serializable
enum class UltraHdrPriority { LENS, ULTRA_HDR }

@Serializable
enum class VideoStabilization { OFF, STANDARD, SUPER_STEADY }

@Serializable
enum class GridStyle { OFF, THIRDS, SQUARE, GOLDEN }

@Serializable
enum class FlashSetting { OFF, AUTO, ON }

@Serializable
enum class PhotoAspect(val label: String, val width: Int, val height: Int) {
    RATIO_4_3("3:4", 3, 4),
    RATIO_16_9("9:16", 9, 16),
    RATIO_1_1("1:1", 1, 1),
    RATIO_3_2("2:3", 2, 3),
    ;

    /** True when the sensor streams this ratio itself; the others are crops of the 4:3 stream. */
    val isSensorRatio: Boolean get() = this == RATIO_4_3 || this == RATIO_16_9
}

@Serializable
enum class VolumeKeyAction { SHUTTER, ZOOM, SYSTEM_VOLUME }
