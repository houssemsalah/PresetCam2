package com.presetcam.domain

/**
 * The mode carousel under the viewfinder. Each mode is a transformation of the working preset,
 * so presets stay the single source of truth for what the camera does.
 */
enum class ShootingMode(val label: String, val requiredExtension: ExtensionKind?) {
    NIGHT("Night", ExtensionKind.NIGHT),
    PORTRAIT("Portrait", ExtensionKind.BOKEH),
    /** The phone's own face retouch (smoothing), with an adjustable strength where the phone accepts one. */
    BEAUTY("Beauty", ExtensionKind.FACE_RETOUCH),
    PHOTO("Photo", null),
    VIDEO("Video", null),
    PRO("Pro", null),
    PRO_VIDEO("Pro video", null),
    ;

    val isVideo: Boolean get() = this == VIDEO || this == PRO_VIDEO
    val isPro: Boolean get() = this == PRO || this == PRO_VIDEO

    /** Applies this mode to [preset], keeping every value the mode does not own. */
    fun applyTo(preset: CameraPreset): CameraPreset = when (this) {
        NIGHT -> preset.copy(mode = CaptureMode.PHOTO, extension = ExtensionKind.NIGHT, photoFormat = PhotoFormat.JPEG, exposure = preset.exposure.copy(iso = null, shutterNanos = null))
        PORTRAIT -> preset.copy(mode = CaptureMode.PHOTO, extension = ExtensionKind.BOKEH, photoFormat = PhotoFormat.JPEG, exposure = preset.exposure.copy(iso = null, shutterNanos = null))
        BEAUTY -> preset.copy(
            mode = CaptureMode.PHOTO,
            extension = ExtensionKind.FACE_RETOUCH,
            photoFormat = PhotoFormat.JPEG,
            exposure = preset.exposure.copy(iso = null, shutterNanos = null),
            options = preset.options.copy(extensionStrength = preset.options.extensionStrength ?: DEFAULT_BEAUTY_STRENGTH),
        )
        PHOTO -> preset.copy(mode = CaptureMode.PHOTO, extension = ExtensionKind.NONE, exposure = preset.exposure.copy(iso = null, shutterNanos = null), focus = FocusSetting.Auto)
        PRO -> preset.copy(mode = CaptureMode.PHOTO, extension = ExtensionKind.NONE)
        VIDEO -> preset.copy(mode = CaptureMode.VIDEO, extension = ExtensionKind.NONE, exposure = preset.exposure.copy(iso = null, shutterNanos = null), focus = FocusSetting.Auto)
        PRO_VIDEO -> preset.copy(mode = CaptureMode.VIDEO, extension = ExtensionKind.NONE)
    }

    companion object {
        /** A light touch: visible smoothing without a plastic look. The user tunes it live. */
        const val DEFAULT_BEAUTY_STRENGTH: Int = 40

        /** The mode a stored preset naturally opens in. */
        fun of(preset: CameraPreset): ShootingMode = when {
            preset.mode == CaptureMode.VIDEO -> if (preset.exposure.isManual || preset.focus != FocusSetting.Auto) PRO_VIDEO else VIDEO
            preset.extension == ExtensionKind.NIGHT -> NIGHT
            preset.extension == ExtensionKind.BOKEH -> PORTRAIT
            preset.extension == ExtensionKind.FACE_RETOUCH -> BEAUTY
            preset.exposure.isManual || preset.focus != FocusSetting.Auto || preset.photoFormat.includesRaw -> PRO
            else -> PHOTO
        }

        /** Modes this camera can really run; extension modes are hidden when the vendor does not expose them. */
        fun available(extensions: Set<ExtensionKind>): List<ShootingMode> =
            entries.filter { mode -> mode.requiredExtension == null || mode.requiredExtension in extensions }
    }
}
