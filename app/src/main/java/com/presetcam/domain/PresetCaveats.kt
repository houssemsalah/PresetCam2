package com.presetcam.domain

import kotlin.math.roundToLong

/**
 * Plain limits of a preset that the person should know before shooting, so a preset is never
 * presented as a guaranteed result. Built from the preset itself; the Moon preset also gets the
 * reason its exposure reading looks wrong.
 */
object PresetCaveats {
    const val MOON_ID: String = "builtin.moon"

    /** At or above this zoom a manual shutter is checked against the handheld rule here. */
    private const val LONG_LENS_ZOOM: Float = 5f
    private const val NANOS_PER_SECOND: Double = 1_000_000_000.0

    fun of(preset: CameraPreset, caps: CameraCapabilities?): List<String> = buildList {
        if (preset.id == MOON_ID) {
            add("Exposure is set for the sunlit moon, so the sky and any foreground go dark. With no moon in view, Moon takes a normal photo.")
        }
        val shutter = preset.exposure.shutterNanos
        if (shutter != null && !preset.onTripod && preset.mode == CaptureMode.PHOTO && preset.zoomRatio >= LONG_LENS_ZOOM && caps != null) {
            val focal = caps.equivalentFocalMmAt1x * preset.zoomRatio
            if (focal > 0f) {
                val limit = ExposurePlanner.handheldMinShutterNanos(focal)
                if (shutter > limit) {
                    add("At ${LensMap.label(preset.zoomRatio)}x, ${shutterLabel(shutter)} is slower than the ${shutterLabel(limit)} handheld limit. Use a tripod or rest the phone on something.")
                }
            }
        }
        val focus = preset.focus
        if (focus is FocusSetting.Manual && caps != null && caps.supportsManualFocus && caps.focusDistanceApproximate) {
            val metres = if (focus.diopters > 0f) " (${String.format(java.util.Locale.US, "%.1f", 1f / focus.diopters)} m)" else ""
            add("This camera reports focus distances only approximately, so the set distance$metres may be off. Check with focus peaking.")
        }
        if (caps != null && preset.mode == CaptureMode.PHOTO && caps.lenses.isNotEmpty()) {
            val longest = caps.lenses.maxOf { it.zoomBase }
            if (preset.zoomRatio > longest * 1.05f) {
                add("${LensMap.label(preset.zoomRatio)}x is a crop of the ${LensMap.label(longest)}x lens, so fine detail is softer than an optical zoom.")
            }
        }
    }

    /** "1/250 s" for fast speeds, "0.5 s" for slow ones. */
    fun shutterLabel(nanos: Long): String {
        val seconds = nanos / NANOS_PER_SECOND
        return if (seconds >= 0.3) {
            "${(seconds * 10).roundToLong() / 10.0} s"
        } else {
            "1/${(1.0 / seconds).roundToLong()} s"
        }
    }
}
