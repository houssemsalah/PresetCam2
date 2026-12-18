package com.presetcam.domain.settings

/**
 * What every [AssistantSettings] field means and which values it accepts. Used by the full
 * extract so each setting is exported with its options and the Camera2 / CameraX control behind
 * it. Settings of features that are not built yet are marked inactive, never presented as
 * working. A unit test checks that every field of [AssistantSettings] has an entry here.
 */
object SettingsCatalog {

    /** [active] is false for settings that are stored but whose feature is not built yet. */
    data class Spec(val options: List<String>, val control: String, val active: Boolean = true)

    private val BOOL: List<String> = listOf("true", "false")

    private inline fun <reified E : Enum<E>> names(): List<String> = enumValues<E>().map { it.name }

    val specs: Map<String, Spec> = mapOf(
        "sharpening" to Spec(names<Sharpening>(), "CaptureRequest.EDGE_MODE (OFF / FAST / HIGH_QUALITY); ceiling for adaptive detail"),
        "noiseReduction" to Spec(
            names<NoiseReduction>(),
            "CaptureRequest.NOISE_REDUCTION_MODE; ADAPTIVE follows SENSOR_SENSITIVITY and STATISTICS_FACES",
        ),
        "autoLensSwitching" to Spec(BOOL, "false = Camera2Interop setPhysicalCameraId locks the lens of the chosen zoom stop"),
        "capturePriority" to Spec(names<CapturePriority>(), "ImageCapture CAPTURE_MODE_MAXIMIZE_QUALITY / MINIMIZE_LATENCY"),
        "autoHdr" to Spec(BOOL, "ImageCapture OUTPUT_FORMAT_JPEG_ULTRA_HDR (JPEG + gain map) when supported"),
        "naturalTone" to Spec(BOOL, "TONEMAP_MODE_CONTRAST_CURVE with the Natural curve instead of the vendor tonemap"),
        "videoStabilization" to Spec(names<VideoStabilization>(), "VideoCapture / Preview stabilization (CONTROL_VIDEO_STABILIZATION_MODE)"),
        "hdrVideo" to Spec(BOOL, "VideoCapture dynamic range HLG_10_BIT"),
        "grid" to Spec(names<GridStyle>(), "Viewfinder composition grid (UI only)"),
        "timerSeconds" to Spec(AssistantSettings.TIMER_CHOICES.map { it.toString() }, "Self-timer before a photo, seconds"),
        "flash" to Spec(names<FlashSetting>(), "ImageCapture flash mode; ON also lights the torch in video"),
        "protectSkinTones" to Spec(BOOL, "GPU colour stage keeps skin hue and saturation (skin mask, at least 80%)"),
        "haptics" to Spec(BOOL, "Haptic tick on shutter, zoom stops and dials"),
        "photoAspect" to Spec(names<PhotoAspect>(), "Photo aspect (sensor-native ratios only)"),
        "volumeKeys" to Spec(names<VolumeKeyAction>(), "What the volume keys do on the camera screen", active = false),
        "burstOnHold" to Spec(BOOL, "Hold the photo shutter for continuous shots", active = false),
        "shutterSound" to Spec(BOOL, "MediaActionSound on photo and recording; forced on where required by law", active = false),
        "mirrorSelfies" to Spec(BOOL, "Save front-camera photos and videos mirrored, as previewed", active = false),
        "locationTags" to Spec(BOOL, "Write GPS location into photos and videos (needs location permission)", active = false),
        "focusEnhancer" to Spec(BOOL, "Switch to the closest-focusing lens when the subject is too near", active = false),
        "showLevel" to Spec(BOOL, "Horizon level from the gravity sensor", active = false),
        "showHistogram" to Spec(BOOL, "Live luminance histogram with clipping warnings (ImageAnalysis)", active = false),
        "floatingShutter" to Spec(BOOL, "A second, draggable shutter button", active = false),
    )
}
