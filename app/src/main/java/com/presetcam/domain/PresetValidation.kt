package com.presetcam.domain

/**
 * Clamps every numeric field of a preset to the range the app is built for. Applied to
 * imported presets and stored edits, so a hand-edited or foreign file can never push the camera
 * outside documented values. The planner still validates against the real hardware.
 */
fun CameraPreset.sanitized(): CameraPreset {
    fun Float.finiteOr(fallback: Float): Float = if (isFinite()) this else fallback
    val safeFocus = when (val f = focus) {
        is FocusSetting.Manual -> FocusSetting.Manual(f.diopters.finiteOr(0f).coerceIn(0f, PresetLimits.MAX_DIOPTERS))
        else -> f
    }
    return copy(
        id = PresetIds.canonical(id),
        name = name.trim().take(PresetLimits.MAX_NAME_LENGTH).ifBlank { PresetLimits.FALLBACK_NAME },
        zoomRatio = zoomRatio.finiteOr(1f).coerceIn(PresetLimits.MIN_ZOOM, PresetLimits.MAX_ZOOM),
        exposure = exposure.copy(
            iso = exposure.iso?.coerceIn(PresetLimits.MIN_ISO, PresetLimits.MAX_ISO),
            shutterNanos = exposure.shutterNanos?.coerceIn(PresetLimits.MIN_SHUTTER_NANOS, PresetLimits.MAX_SHUTTER_NANOS),
            evThirds = exposure.evThirds.coerceIn(-PresetLimits.MAX_EV_THIRDS, PresetLimits.MAX_EV_THIRDS),
        ),
        focus = safeFocus,
        video = video.copy(fps = video.fps.coerceIn(PresetLimits.MIN_FPS, PresetLimits.MAX_FPS)),
        filter = filter.normalized(),
        options = options.normalized(),
    )
}

object PresetLimits {
    const val MAX_NAME_LENGTH: Int = 60
    const val FALLBACK_NAME: String = "Preset"
    const val MIN_ZOOM: Float = 0.1f
    const val MAX_ZOOM: Float = 100f
    const val MIN_ISO: Int = 1
    const val MAX_ISO: Int = 409_600
    const val MIN_SHUTTER_NANOS: Long = 1_000L
    const val MAX_SHUTTER_NANOS: Long = 60_000_000_000L
    const val MAX_EV_THIRDS: Int = 12
    const val MAX_DIOPTERS: Float = 50f
    const val MIN_FPS: Int = 1
    const val MAX_FPS: Int = 240
}
