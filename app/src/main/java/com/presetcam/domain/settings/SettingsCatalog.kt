package com.presetcam.domain.settings

/**
 * What every [AssistantSettings] field means and which values it accepts. Used by the full
 * extract so each setting is exported with its options and the Camera2 / CameraX control behind
 * it. A unit test checks that every field of [AssistantSettings] has an entry here.
 */
object SettingsCatalog {

    /** [perPreset] is true when presets can override the value (PresetOptions). */
    data class Spec(val options: List<String>, val control: String, val perPreset: Boolean = false)

    private val BOOL: List<String> = listOf("true", "false")

    /** Choices for [AssistantSettings.autoIsoMax]; 0 = no limit. */
    val AUTO_ISO_MAX_OPTIONS: List<Int> = listOf(0, 200, 400, 800, 1600, 3200)

    /** Choices for [AssistantSettings.autoSlowestShutter] as 1/N s; 0 = no limit. */
    val AUTO_SLOWEST_SHUTTER_OPTIONS: List<Int> = listOf(0, 15, 30, 60, 125, 250)

    private inline fun <reified E : Enum<E>> names(): List<String> = enumValues<E>().map { it.name }

    val specs: Map<String, Spec> = mapOf(
        "sharpening" to Spec(names<Sharpening>(), "CaptureRequest.EDGE_MODE (OFF / FAST / HIGH_QUALITY); ceiling for adaptive detail"),
        "noiseReduction" to Spec(
            names<NoiseReduction>(),
            "CaptureRequest.NOISE_REDUCTION_MODE; ADAPTIVE follows SENSOR_SENSITIVITY and STATISTICS_FACES. " +
                "MINIMAL, FAST and HIGH_QUALITY are fixed for every frame and turn the adaptive ISO and face rules off",
        ),
        "autoLensSwitching" to Spec(BOOL, "false = Camera2Interop setPhysicalCameraId locks the lens of the chosen zoom stop"),
        "capturePriority" to Spec(names<CapturePriority>(), "ImageCapture CAPTURE_MODE_MAXIMIZE_QUALITY / MINIMIZE_LATENCY", perPreset = true),
        "autoHdr" to Spec(BOOL, "ImageCapture OUTPUT_FORMAT_JPEG_ULTRA_HDR (JPEG + gain map) when the camera and lens support it"),
        "ultraHdrPriority" to Spec(
            names<UltraHdrPriority>(),
            "Lens without Ultra HDR: LENS keeps setPhysicalCameraId (standard JPEG); ULTRA_HDR releases it at the same zoom ratio",
            perPreset = true,
        ),
        "gradeVendorPhotos" to Spec(
            BOOL,
            "Night / Portrait (CameraX extensions): the look's GPU grade runs on the saved JPEG after the extension processed it; colour only",
        ),
        "looksKeepUltraHdr" to Spec(
            BOOL,
            "With a look: no CameraEffect (it can't sit next to OUTPUT_FORMAT_JPEG_ULTRA_HDR); the grade runs on the saved JPEG and keeps its gain map",
        ),
        "videoStabilization" to Spec(names<VideoStabilization>(), "VideoCapture / Preview stabilization", perPreset = true),
        "hdrVideo" to Spec(BOOL, "VideoCapture dynamic range HLG_10_BIT", perPreset = true),
        "grid" to Spec(names<GridStyle>(), "Viewfinder composition grid (UI only)"),
        "flash" to Spec(names<FlashSetting>(), "ImageCapture flash mode (screen flash on the front camera); ON lights the torch in video", perPreset = true),
        "protectSkinTones" to Spec(BOOL, "GPU colour stage keeps skin hue and saturation when a grade shifts hues (at least 80%)"),
        "antiBanding" to Spec(names<AntiBanding>(), "CaptureRequest.CONTROL_AE_ANTIBANDING_MODE (AUTO / 50HZ / 60HZ / OFF) when the camera lists the mode"),
        "haptics" to Spec(BOOL, "Haptic tick on shutter, zoom stops and dials"),
        "photoAspect" to Spec(names<PhotoAspect>(), "4:3 / 16:9 sensor streams; 1:1 and 3:2 exact crops via CameraX ViewPort"),
        "photoMegapixels" to Spec(
            listOf("0 (largest the camera offers)", "any megapixel count the camera lists"),
            "ImageCapture ResolutionSelector + ResolutionStrategy from the SCALER_STREAM_CONFIGURATION_MAP JPEG sizes (high-resolution sizes allowed when listed)",
        ),
        "hiRes" to Spec(
            BOOL,
            "Single photos become a burst merged by multi-frame super-resolution onto a finer grid, only on a lens where SuperResGate lists a passed chart test " +
                "(MTF50 +15%, Siemens star, closer to a higher-resolution reference than Lanczos, readable text); every other lens saves at its own size (IQ3)",
        ),
        "volumeKeys" to Spec(names<VolumeKeyAction>(), "Volume keys on the camera screen: shutter, zoom or system volume"),
        "burstOnHold" to Spec(BOOL, "Hold the photo shutter: sequential ImageCapture.takePicture at minimum latency"),
        "quickShutter" to Spec(BOOL, "Photo shutter fires on touch-down (zero-shutter-lag frame) instead of on release"),
        "focusFirst" to Spec(BOOL, "Before each photo: centre FocusMeteringAction (AF) and wait up to 1.2 s for the lock"),
        "autoIsoMax" to Spec(
            AUTO_ISO_MAX_OPTIONS.map { it.toString() },
            "0 = off. Above it, the shot is taken with CONTROL_AE_MODE_OFF at this SENSOR_SENSITIVITY and a slower SENSOR_EXPOSURE_TIME (darker rather than noisier past the slowest shutter)",
        ),
        "autoSlowestShutter" to Spec(
            AUTO_SLOWEST_SHUTTER_OPTIONS.map { it.toString() },
            "0 = off; else 1/N s. When auto exposure picks a slower shutter, the shot is taken at 1/N s with SENSOR_SENSITIVITY raised (up to autoIsoMax)",
        ),
        "shutterSound" to Spec(BOOL, "Photo sound: MediaActionSound.SHUTTER_CLICK on each photo; Android plays it anyway where CameraInfo.mustPlayShutterSound()"),
        "recordingSounds" to Spec(BOOL, "MediaActionSound START/STOP_VIDEO_RECORDING when recording starts and stops"),
        "followSilentMode" to Spec(BOOL, "No camera sounds while AudioManager ringer mode is silent or vibrate (unless the law requires them)"),
        "mirrorSelfies" to Spec(BOOL, "Front camera: ImageCapture.Metadata.isReversedHorizontal and VideoCapture mirror mode"),
        "keepRetouchOriginal" to Spec(BOOL, "Retouch Studio also saves the untouched JPEG as <name>_original.jpg in Pictures/Lumora"),
        "locationTags" to Spec(BOOL, "ImageCapture.Metadata.location / MediaStoreOutputOptions location (needs location permission)"),
        "shareLocation" to Spec(BOOL, "Share sheet: off sends photos as a copy with the EXIF GPS tags removed (the saved photo keeps them)"),
        "focusEnhancer" to Spec(BOOL, "Releases the lens lock while the subject is closer than the locked lens can focus"),
        "showLevel" to Spec(BOOL, "Horizon level from the gravity sensor (presets can also turn it on)"),
        "showHistogram" to Spec(BOOL, "Live luminance histogram of the viewfinder with clipping warnings"),
        "floatingShutter" to Spec(BOOL, "A second, draggable shutter button over the viewfinder"),
        "motionPhoto" to Spec(BOOL, "Save 1.5 s of video before and after each photo inside the JPEG (Google Motion Photo)"),
        "palmShutter" to Spec(BOOL, "Hold an open palm up to start a 2 s timer"),
        "voiceShutter" to Spec(BOOL, "Take the photo when you say cheese, smile, capture or shoot"),
    )
}
