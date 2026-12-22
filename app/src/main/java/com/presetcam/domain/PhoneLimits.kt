package com.presetcam.domain

/** How a preset fares on this phone, for the badge on its card (UX analysis A1). */
enum class CompatLevel {
    /** Works as saved. */
    CLEAN,

    /** Works, but this phone changes something it asks for (RAW, fps, processing...). */
    ADJUSTED,

    /** Contradicts itself: it can't work as saved on any phone. */
    BLOCKED,
}

/**
 * What a preset will get on this phone, known BEFORE it is chosen: the same check the camera
 * runs when a preset is selected ([PresetCompatibility.check]), so the browser can mark cards
 * and the person isn't surprised after the tap.
 *
 * Ultra HDR and lens trade-offs are left out, as in the apply-time note: the Ultra HDR priority
 * setting already decides them, and they would mark almost every preset on some phones.
 */
data class PhoneLimits(
    val conflicts: List<PresetConflict>,
    /** Hardware adjustments; describe each with `PlanWarning.describe()` in the UI. */
    val changes: List<PlanWarning>,
) {
    val level: CompatLevel
        get() = when {
            conflicts.isNotEmpty() -> CompatLevel.BLOCKED
            changes.isNotEmpty() -> CompatLevel.ADJUSTED
            else -> CompatLevel.CLEAN
        }

    companion object {
        val NONE: PhoneLimits = PhoneLimits(emptyList(), emptyList())

        /** True for warnings the badge leaves to the Ultra HDR priority setting. */
        fun isLeftToUltraHdrSetting(warning: PlanWarning): Boolean =
            warning is PlanWarning.LensUnlockedForUltraHdr || warning is PlanWarning.UltraHdrNotOnLens

        /**
         * Limits of [preset] with [caps] (null before the camera opened: conflicts only).
         * [capsFacing] is the camera [caps] describes; a preset for the other camera gets
         * conflicts only, because the other camera's limits aren't known here.
         */
        fun of(
            preset: CameraPreset,
            caps: CameraCapabilities?,
            context: PlanContext = PlanContext(),
            capsFacing: CameraFacing? = null,
        ): PhoneLimits {
            val usable = caps?.takeIf { capsFacing == null || capsFacing == preset.facing }
            val report = runCatching { PresetCompatibility.check(preset, usable, context) }
                .getOrElse { PresetCompatibility.check(preset, null, context) }
            return PhoneLimits(report.conflicts, report.adjustments.filterNot { isLeftToUltraHdrSetting(it) })
        }

        /** [of] for every preset, keyed by preset id, for a list or sheet to read without re-planning. */
        fun forAll(
            presets: List<CameraPreset>,
            caps: CameraCapabilities?,
            context: PlanContext = PlanContext(),
            capsFacing: CameraFacing? = null,
        ): Map<String, PhoneLimits> = presets.associate { it.id to of(it, caps, context, capsFacing) }
    }
}
