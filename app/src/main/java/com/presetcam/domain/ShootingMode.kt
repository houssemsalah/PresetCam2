package com.presetcam.domain

import com.presetcam.domain.stack.MultiFrame

/**
 * The mode carousel under the viewfinder. Each mode is a transformation of the working preset,
 * so presets stay the single source of truth for what the camera does.
 */
enum class ShootingMode(val label: String, val requiredExtension: ExtensionKind?) {
    NIGHT("Night", ExtensionKind.NIGHT),
    PORTRAIT("Portrait", ExtensionKind.BOKEH),
    /** PresetCam's own Retouch Studio: face-aware retouch at full resolution, previewed live. Needs no vendor extension. */
    BEAUTY("Beauty", null),
    /** Smart Auto: picks Smart, Night stack or HDR merge and the look for each scene. */
    AUTO("Auto", null),
    PHOTO("Photo", null),
    VIDEO("Video", null),
    PRO("Pro", null),
    PRO_VIDEO("Pro video", null),
    /** Guided sweep: frames are taken as the phone turns and stitched on the phone. Needs no vendor extension. */
    PANORAMA("Panorama", null),
    ;

    val isVideo: Boolean get() = this == VIDEO || this == PRO_VIDEO
    val isPro: Boolean get() = this == PRO || this == PRO_VIDEO

    /** Applies this mode to [preset], keeping every value the mode does not own. */
    fun applyTo(preset: CameraPreset): CameraPreset {
        val auto = preset.exposure.copy(iso = null, shutterNanos = null)
        // Retouch belongs to Beauty: every other mode switches it off so it never runs unnoticed.
        val noRetouch = preset.retouch.copy(enabled = false)
        // The night stack belongs to Night and the pro captures (AEB, focus stack, long exposure,
        // astro) to Pro; other photo modes keep Smart / HDR merge.
        val dayMerge = if (preset.multiFrame == MultiFrame.NIGHT || preset.multiFrame.proOnly) MultiFrame.OFF else preset.multiFrame
        // Smart Auto belongs to Auto: every other mode hands the choices back to the preset.
        val manual = preset.copy(smartAuto = false)
        return when (this) {
            // Look NONE means "Auto picks"; a look chosen by hand in Auto is kept and wins.
            AUTO -> preset.copy(
                mode = CaptureMode.PHOTO,
                extension = ExtensionKind.NONE,
                photoFormat = PhotoFormat.JPEG,
                exposure = auto,
                focus = FocusSetting.Auto,
                look = Look.NONE,
                retouch = noRetouch,
                multiFrame = MultiFrame.SMART,
                smartAuto = true,
            )
            // Night runs either the phone's Night processing or PresetCam's own night stack.
            NIGHT -> manual.copy(
                mode = CaptureMode.PHOTO,
                extension = if (preset.multiFrame == MultiFrame.NIGHT) ExtensionKind.NONE else ExtensionKind.NIGHT,
                multiFrame = if (preset.multiFrame == MultiFrame.NIGHT) MultiFrame.NIGHT else MultiFrame.OFF,
                photoFormat = PhotoFormat.JPEG,
                exposure = auto,
                retouch = noRetouch,
            )
            PORTRAIT -> manual.copy(
                mode = CaptureMode.PHOTO, extension = ExtensionKind.BOKEH, photoFormat = PhotoFormat.JPEG, exposure = auto,
                retouch = noRetouch, multiFrame = MultiFrame.OFF,
            )
            BEAUTY -> manual.copy(
                mode = CaptureMode.PHOTO,
                extension = ExtensionKind.NONE,
                photoFormat = if (preset.photoFormat.includesProcessed) preset.photoFormat else PhotoFormat.JPEG,
                exposure = auto,
                // Keeps the user's own slider values; a fresh preset starts from the Natural style.
                retouch = preset.retouch.copy(enabled = true),
                multiFrame = dayMerge,
            )
            PHOTO -> manual.copy(
                mode = CaptureMode.PHOTO, extension = ExtensionKind.NONE, exposure = auto, focus = FocusSetting.Auto,
                retouch = noRetouch, multiFrame = dayMerge,
            )
            // A RAW or manual night stack (Tripod night RAW) is a Pro preset and keeps its stack there.
            PRO -> manual.copy(
                mode = CaptureMode.PHOTO, extension = ExtensionKind.NONE, retouch = noRetouch,
                multiFrame = when {
                    preset.isProNightStack -> MultiFrame.NIGHT
                    preset.multiFrame.proOnly -> preset.multiFrame
                    else -> dayMerge
                },
            )
            VIDEO -> manual.copy(mode = CaptureMode.VIDEO, extension = ExtensionKind.NONE, exposure = auto, focus = FocusSetting.Auto, retouch = noRetouch)
            PRO_VIDEO -> manual.copy(mode = CaptureMode.VIDEO, extension = ExtensionKind.NONE, retouch = noRetouch)
            // Plain processed frames from the viewfinder stream; the stitcher evens out exposure itself.
            PANORAMA -> manual.copy(
                mode = CaptureMode.PHOTO, extension = ExtensionKind.NONE, photoFormat = PhotoFormat.JPEG, exposure = auto,
                focus = FocusSetting.Auto, retouch = noRetouch, multiFrame = MultiFrame.OFF,
            )
        }
    }

    companion object {
        /** The mode a stored preset naturally opens in. */
        fun of(preset: CameraPreset): ShootingMode = when {
            preset.mode == CaptureMode.VIDEO -> if (preset.exposure.isManual || preset.focus != FocusSetting.Auto) PRO_VIDEO else VIDEO
            preset.smartAuto && preset.extension == ExtensionKind.NONE -> AUTO
            preset.extension == ExtensionKind.NIGHT -> NIGHT
            preset.multiFrame == MultiFrame.NIGHT && preset.extension == ExtensionKind.NONE && !preset.isProNightStack -> NIGHT
            preset.extension == ExtensionKind.BOKEH -> PORTRAIT
            preset.extension == ExtensionKind.FACE_RETOUCH -> BEAUTY
            preset.retouch.enabled && preset.extension == ExtensionKind.NONE -> BEAUTY
            preset.multiFrame.proOnly && preset.extension == ExtensionKind.NONE -> PRO
            preset.exposure.isManual || preset.focus != FocusSetting.Auto || preset.photoFormat.includesRaw -> PRO
            else -> PHOTO
        }

        /** Modes this camera can really run; extension modes are hidden when the vendor does not expose them. */
        fun available(extensions: Set<ExtensionKind>): List<ShootingMode> =
            entries.filter { mode -> mode.requiredExtension == null || mode.requiredExtension in extensions }
    }
}

/** A night stack with RAW frames or manual exposure: it opens in Pro, since Night mode is JPEG on auto exposure. */
private val CameraPreset.isProNightStack: Boolean
    get() = multiFrame == MultiFrame.NIGHT && (exposure.isManual || photoFormat.includesRaw)
