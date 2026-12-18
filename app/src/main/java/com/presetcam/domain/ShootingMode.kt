package com.presetcam.domain

/**
 * The mode carousel under the viewfinder. Each mode is a transformation of the working preset,
 * so presets stay the single source of truth for what the camera does.
 */
enum class ShootingMode(val label: String, val requiredExtension: ExtensionKind?) {
    NIGHT("Night", ExtensionKind.NIGHT),
    PORTRAIT("Portrait", ExtensionKind.BOKEH),
    /** PresetCam's own Retouch Studio: face-aware retouch at full resolution, previewed live. Needs no vendor extension. */
    BEAUTY("Beauty", null),
    PHOTO("Photo", null),
    VIDEO("Video", null),
    PRO("Pro", null),
    PRO_VIDEO("Pro video", null),
    ;

    val isVideo: Boolean get() = this == VIDEO || this == PRO_VIDEO
    val isPro: Boolean get() = this == PRO || this == PRO_VIDEO

    /** Applies this mode to [preset], keeping every value the mode does not own. */
    fun applyTo(preset: CameraPreset): CameraPreset {
        val auto = preset.exposure.copy(iso = null, shutterNanos = null)
        // Retouch belongs to Beauty: every other mode switches it off so it never runs unnoticed.
        val noRetouch = preset.retouch.copy(enabled = false)
        return when (this) {
            NIGHT -> preset.copy(mode = CaptureMode.PHOTO, extension = ExtensionKind.NIGHT, photoFormat = PhotoFormat.JPEG, exposure = auto, retouch = noRetouch)
            PORTRAIT -> preset.copy(mode = CaptureMode.PHOTO, extension = ExtensionKind.BOKEH, photoFormat = PhotoFormat.JPEG, exposure = auto, retouch = noRetouch)
            BEAUTY -> preset.copy(
                mode = CaptureMode.PHOTO,
                extension = ExtensionKind.NONE,
                photoFormat = if (preset.photoFormat.includesProcessed) preset.photoFormat else PhotoFormat.JPEG,
                exposure = auto,
                // Keeps the user's own slider values; a fresh preset starts from the Natural style.
                retouch = preset.retouch.copy(enabled = true),
            )
            PHOTO -> preset.copy(mode = CaptureMode.PHOTO, extension = ExtensionKind.NONE, exposure = auto, focus = FocusSetting.Auto, retouch = noRetouch)
            PRO -> preset.copy(mode = CaptureMode.PHOTO, extension = ExtensionKind.NONE, retouch = noRetouch)
            VIDEO -> preset.copy(mode = CaptureMode.VIDEO, extension = ExtensionKind.NONE, exposure = auto, focus = FocusSetting.Auto, retouch = noRetouch)
            PRO_VIDEO -> preset.copy(mode = CaptureMode.VIDEO, extension = ExtensionKind.NONE, retouch = noRetouch)
        }
    }

    companion object {
        /** The mode a stored preset naturally opens in. */
        fun of(preset: CameraPreset): ShootingMode = when {
            preset.mode == CaptureMode.VIDEO -> if (preset.exposure.isManual || preset.focus != FocusSetting.Auto) PRO_VIDEO else VIDEO
            preset.extension == ExtensionKind.NIGHT -> NIGHT
            preset.extension == ExtensionKind.BOKEH -> PORTRAIT
            preset.extension == ExtensionKind.FACE_RETOUCH -> BEAUTY
            preset.retouch.enabled && preset.extension == ExtensionKind.NONE -> BEAUTY
            preset.exposure.isManual || preset.focus != FocusSetting.Auto || preset.photoFormat.includesRaw -> PRO
            else -> PHOTO
        }

        /** Modes this camera can really run; extension modes are hidden when the vendor does not expose them. */
        fun available(extensions: Set<ExtensionKind>): List<ShootingMode> =
            entries.filter { mode -> mode.requiredExtension == null || mode.requiredExtension in extensions }
    }
}
