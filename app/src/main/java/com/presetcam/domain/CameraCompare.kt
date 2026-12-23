package com.presetcam.domain

import com.presetcam.domain.retouch.RetouchSettings

/**
 * What the viewfinder shows while a compare chip is held. [NONE] is the photo as it will be
 * taken, with everything the user set; [NORMAL] is the phone's own camera with nothing of the
 * preset (no look, filter or retouch, no exposure or white balance change); [PRESET] is the
 * preset as it was saved or shipped, without the changes the user made on top of it.
 */
enum class CameraCompare(val label: String) {
    NONE("Your settings"),
    NORMAL("Normal camera"),
    PRESET("Preset only"),
}

/** Builds the preset the viewfinder shows for a [CameraCompare], so each view differs only in what it claims to. */
object CompareView {
    /** True when [a] and [b] would look different in the viewfinder. */
    fun looksDifferent(a: CameraPreset, b: CameraPreset): Boolean =
        a.look != b.look || a.filter != b.filter || a.retouch != b.retouch ||
            a.exposure.evThirds != b.exposure.evThirds || a.whiteBalance != b.whiteBalance

    /**
     * The preset to compare the user's changes with: the saved preset when [working] has unsaved
     * changes, otherwise the preset as it shipped when the saved one was changed. Null when
     * there is nothing to compare: the user changed nothing that shows.
     */
    fun reference(working: CameraPreset, stored: CameraPreset?, shipped: CameraPreset?): CameraPreset? = when {
        stored != null && looksDifferent(stored, working) -> stored
        shipped != null && looksDifferent(shipped, working) -> shipped
        else -> null
    }

    /** [preset] as the phone's own camera would show it: everything else (lens, zoom, focus) stays. */
    fun normal(preset: CameraPreset): CameraPreset = preset.copy(
        look = Look.NONE,
        filter = FilterSettings(),
        retouch = RetouchSettings(),
        exposure = preset.exposure.copy(evThirds = 0),
        whiteBalance = WhiteBalance.Auto,
    )

    /** [preset] with only what shows taken from [reference]. */
    fun presetOnly(preset: CameraPreset, reference: CameraPreset): CameraPreset = preset.copy(
        look = reference.look,
        filter = reference.filter,
        retouch = reference.retouch,
        exposure = preset.exposure.copy(evThirds = reference.exposure.evThirds),
        whiteBalance = reference.whiteBalance,
    )

    /** What the viewfinder shows for [compare]; null means [effective] itself. */
    fun shown(compare: CameraCompare, effective: CameraPreset, reference: CameraPreset?): CameraPreset? = when (compare) {
        CameraCompare.NONE -> null
        CameraCompare.NORMAL -> normal(effective)
        CameraCompare.PRESET -> reference?.let { presetOnly(effective, it) }
    }
}
