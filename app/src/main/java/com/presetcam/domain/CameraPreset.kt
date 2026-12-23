package com.presetcam.domain

import com.presetcam.domain.retouch.RetouchSettings
import com.presetcam.domain.settings.CapturePriority
import com.presetcam.domain.settings.FlashSetting
import com.presetcam.domain.settings.UltraHdrPriority
import com.presetcam.domain.settings.VideoStabilization
import com.presetcam.domain.stack.MultiFrame
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A complete, serialisable description of how to configure the camera for one kind of shot.
 *
 * The domain layer is pure Kotlin (kotlinx.serialization is a multiplatform library, not an
 * Android one). Every field maps to a real Camera2/CameraX control; nothing here is cosmetic.
 */
@Serializable
data class CameraPreset(
    val id: String,
    val name: String,
    val category: PresetCategory = PresetCategory.CUSTOM,
    val mode: CaptureMode = CaptureMode.PHOTO,
    val zoomRatio: Float = 1.0f,
    val photoFormat: PhotoFormat = PhotoFormat.JPEG,
    val extension: ExtensionKind = ExtensionKind.NONE,
    val exposure: ExposureSettings = ExposureSettings(),
    val whiteBalance: WhiteBalance = WhiteBalance.Auto,
    val focus: FocusSetting = FocusSetting.Auto,
    val video: VideoSettings = VideoSettings(),
    val subject: SubjectHint = SubjectHint.GENERAL,
    val onTripod: Boolean = false,
    val builtIn: Boolean = false,
    /** Which camera the preset is for; selfie presets use the front camera. */
    val facing: CameraFacing = CameraFacing.BACK,
    /** Look: ISP tone curve plus GPU colour grade; NONE keeps the camera's own (vendor) tone. */
    val look: Look = Look.NONE,
    val filter: FilterSettings = FilterSettings(),
    /** Retouch Studio: face-aware retouch applied to the full-resolution photo after capture. */
    val retouch: RetouchSettings = RetouchSettings(),
    /** PresetCam's own multi-frame merge (Smart, Night stack, HDR merge); JPEG photos only. */
    val multiFrame: MultiFrame = MultiFrame.OFF,
    /**
     * Smart Auto: the merge, look, subject and exposure bias are chosen per scene from the live
     * metering, faces, gyroscope and on-device scene labels. A look picked by hand still wins.
     */
    val smartAuto: Boolean = false,
    /** Per-shot choices that belong to the preset rather than to the whole app. */
    val options: PresetOptions = PresetOptions(),
    /** Which physical lens serves the zoom. */
    val lens: LensChoice = LensChoice.FOLLOW_SETTING,
    /** Shown in the favourites row at the start of the preset strip. */
    val favourite: Boolean = false,
    /** Epoch milliseconds when a user preset was created; null for built-ins. */
    val createdAt: Long? = null,
)

/**
 * Settings that work better per preset than globally. A null value follows the global Camera
 * Assistant setting; a value overrides it for this preset only.
 */
@Serializable
data class PresetOptions(
    /** Self-timer before a photo: 0, 2, 3, 5 or 10 seconds. */
    val timerSeconds: Int = 0,
    val capturePriority: CapturePriority? = null,
    val stabilization: VideoStabilization? = null,
    /** 10-bit HLG recording for this preset; null follows the global HDR video setting. */
    val hdrVideo: Boolean? = null,
    val flash: FlashSetting? = null,
    /** Show the horizon level for this preset even when the global level is off. */
    val showLevel: Boolean = false,
    /** Show 9:16 social safe-zone guides (captions, buttons) over the viewfinder. */
    val socialGuides: Boolean = false,
    /** Highlight in-focus edges in the viewfinder (photo sessions only). */
    val focusPeaking: Boolean = false,
    /** Strength of the vendor extension (Portrait blur, Night), 0..100; null = vendor default. */
    val extensionStrength: Int? = null,
    /** Lens or Ultra HDR first when the preset's lens can't save Ultra HDR; null follows the global setting. */
    val ultraHdrPriority: UltraHdrPriority? = null,
) {
    companion object {
        val TIMER_CHOICES: List<Int> = listOf(0, 2, 3, 5, 10)
        const val MAX_EXTENSION_STRENGTH: Int = 100
    }

    /** Values forced into their documented ranges (used on import and edit). */
    fun normalized(): PresetOptions = copy(
        timerSeconds = TIMER_CHOICES.minByOrNull { kotlin.math.abs(it - timerSeconds) } ?: 0,
        extensionStrength = extensionStrength?.coerceIn(0, MAX_EXTENSION_STRENGTH),
    )
}

@Serializable
enum class LensChoice {
    /** Lock the lens of the zoom stop unless "Auto lens switching" is on. */
    FOLLOW_SETTING,
    /** Always lock the lens of the zoom stop, e.g. for its longer exposure limit on a tripod. */
    LOCK,
    /**
     * Never lock: the logical camera picks the lens. Its own lens switching decides what serves a
     * close subject (on many phones the ultra-wide, cropped to the zoom); the status line shows
     * the lens it really uses.
     */
    AUTO,
}

@Serializable
enum class CameraFacing { BACK, FRONT }

@Serializable
enum class PresetCategory { NATURAL, IPHONE_STYLE, CINEMATIC, PORTRAIT, HDR, FILM, NIGHT, CUSTOM, SELFIE, SOCIAL, SPORT, LANDSCAPE, FOOD }

@Serializable
enum class CaptureMode { PHOTO, VIDEO }

@Serializable
enum class PhotoFormat(val includesRaw: Boolean, val includesProcessed: Boolean) {
    JPEG(includesRaw = false, includesProcessed = true),
    RAW(includesRaw = true, includesProcessed = false),
    RAW_JPEG(includesRaw = true, includesProcessed = true),
}

/** Vendor (OEM) processing exposed to third-party apps through CameraX Extensions. Photo-only. */
@Serializable
enum class ExtensionKind { NONE, AUTO, HDR, NIGHT, BOKEH, FACE_RETOUCH }

/**
 * Auto-exposure metering, as on a pro body: Matrix leaves it to the camera, Centre weighs the
 * middle of the frame, Spot reads a small patch in the centre ([MeteringZones]).
 */
@Serializable
enum class MeteringMode { MATRIX, CENTRE, SPOT }

/** What the shot is of; drives the shutter-speed safety rules in [ExposurePlanner]. */
@Serializable
enum class SubjectHint { GENERAL, PEOPLE, MOTION, STATIC }

/**
 * Manual exposure. `null` means "let auto-exposure decide". When only one of ISO/shutter is
 * set, [ExposurePlanner] derives the other, because Camera2 manual sensor control requires
 * auto-exposure to be off entirely.
 */
@Serializable
data class ExposureSettings(
    val iso: Int? = null,
    val shutterNanos: Long? = null,
    /** Exposure compensation in thirds of a stop (3 = +1 EV). Converted to the camera's own step at apply time. */
    val evThirds: Int = 0,
    /** Which part of the frame auto-exposure reads (Matrix = the camera's own whole-frame metering). */
    val metering: MeteringMode = MeteringMode.MATRIX,
) {
    val isManual: Boolean get() = iso != null || shutterNanos != null
}

@Serializable
sealed interface WhiteBalance {
    @Serializable
    @SerialName("auto")
    data object Auto : WhiteBalance

    /** One of the Camera2 AWB illuminant presets. */
    @Serializable
    @SerialName("preset")
    data class Preset(val illuminant: WbIlluminant) : WhiteBalance

    /** Converge with AWB, then lock (CONTROL_AWB_LOCK) so colour cannot drift mid-clip. */
    @Serializable
    @SerialName("locked")
    data object Locked : WhiteBalance

    /**
     * A colour temperature dialled like a pro body: [kelvin] of the light (2300 to 10000) and
     * [tint] from -50 (green) to +50 (magenta). Sent as manual gains and a colour matrix worked out
     * from the sensor's own calibration ([ManualWhiteBalance]); a camera without manual colour
     * control gets the nearest preset instead.
     */
    @Serializable
    @SerialName("kelvin")
    data class Kelvin(val kelvin: Int, val tint: Int = 0) : WhiteBalance
}

@Serializable
enum class WbIlluminant { INCANDESCENT, FLUORESCENT, WARM_FLUORESCENT, DAYLIGHT, CLOUDY_DAYLIGHT, TWILIGHT, SHADE }

@Serializable
sealed interface FocusSetting {
    @Serializable
    @SerialName("auto")
    data object Auto : FocusSetting

    @Serializable
    @SerialName("infinity")
    data object Infinity : FocusSetting

    /** Lens focus distance in dioptres (1 / metres), as Camera2 LENS_FOCUS_DISTANCE expects. */
    @Serializable
    @SerialName("manual")
    data class Manual(val diopters: Float) : FocusSetting

    /**
     * Hyperfocal distance of the lens in use: everything from half that distance to infinity is
     * acceptably sharp. Worked out from the lens's real focal length, aperture and sensor size.
     */
    @Serializable
    @SerialName("hyperfocal")
    data object Hyperfocal : FocusSetting
}

@Serializable
data class VideoSettings(
    val quality: VideoQuality = VideoQuality.UHD,
    val fps: Int = 30,
    val audio: Boolean = true,
)

@Serializable
enum class VideoQuality { SD, HD, FHD, UHD }

/**
 * The parts of a preset that require a full CameraX rebind when they change. Everything else
 * (zoom, ISO, shutter, WB, focus, EV) is applied live to the running session.
 */
data class SessionKey(
    val mode: CaptureMode,
    val extension: ExtensionKind,
    val photoFormat: PhotoFormat,
    val videoQuality: VideoQuality,
    val fps: Int,
)

fun CameraPreset.sessionKey(): SessionKey = when (mode) {
    CaptureMode.PHOTO -> SessionKey(mode, extension, photoFormat, VideoQuality.UHD, 0)
    // Extensions are photo-only, so video sessions never carry one.
    CaptureMode.VIDEO -> SessionKey(mode, ExtensionKind.NONE, PhotoFormat.JPEG, video.quality, video.fps)
}
