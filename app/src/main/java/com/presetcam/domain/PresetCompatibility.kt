package com.presetcam.domain

import com.presetcam.domain.stack.MultiFrame

/**
 * A combination inside a preset that can never work as saved, on any phone. Presets with one
 * of these are refused on import; a stored one is still applied, with the conflict shown.
 */
enum class PresetConflict(val text: String) {
    EXTENSION_ON_VIDEO("Samsung processing modes are photo only, so a video preset can't use one"),
    EXTENSION_WITH_RAW("Samsung processing modes save JPEG only, so RAW can't be kept"),
    EXTENSION_WITH_MANUAL("Samsung processing modes pick their own exposure, so manual ISO or shutter can't apply"),
    MULTI_FRAME_WITH_EXTENSION("A multi-frame merge can't run on top of a Samsung processing mode"),
    MULTI_FRAME_WITH_RAW("Only the night stack can keep RAW, and only as RAW+JPEG; other merges need JPEG frames"),
    HDR_MERGE_WITH_MANUAL("HDR merge brackets the exposure itself, so manual ISO or shutter can't apply"),
    SLOW_MOTION_WITH_HDR_VIDEO("Slow motion (above 60 fps) can't record HDR video"),
    SLOW_MOTION_WITH_MANUAL("Slow motion (above 60 fps) runs auto exposure only"),
    SMART_AUTO_WITH_MANUAL("Smart Auto picks the exposure itself, so manual ISO or shutter can't apply"),
}

/** What one preset gets on one phone: contradictions, and settings this phone will change. */
data class CompatibilityReport(
    val presetId: String,
    val presetName: String,
    val conflicts: List<PresetConflict>,
    /** Planner adjustments that come from this phone's hardware or from session rules. */
    val adjustments: List<PlanWarning>,
) {
    /** True when the preset contradicts itself and is refused on import. */
    val blocked: Boolean get() = conflicts.isNotEmpty()
    val clean: Boolean get() = conflicts.isEmpty() && adjustments.isEmpty()
}

/**
 * The preset compatibility check the 0.7.0 review asked for: lens, RAW, Ultra HDR, video fps,
 * stabilization and processing combinations, checked before a preset is imported or applied.
 *
 * Two layers. [conflicts] is pure and phone-independent: a preset that asks for two things
 * that exclude each other. [check] adds what the planner would change on this phone, so the
 * person sees it before shooting rather than after.
 */
object PresetCompatibility {

    fun conflicts(preset: CameraPreset): List<PresetConflict> = buildList {
        val photo = preset.mode == CaptureMode.PHOTO
        val vendor = preset.extension != ExtensionKind.NONE
        if (vendor && !photo) add(PresetConflict.EXTENSION_ON_VIDEO)
        if (vendor && photo && preset.photoFormat.includesRaw) add(PresetConflict.EXTENSION_WITH_RAW)
        if (vendor && photo && preset.exposure.isManual) add(PresetConflict.EXTENSION_WITH_MANUAL)
        if (photo && preset.multiFrame != MultiFrame.OFF) {
            if (vendor) add(PresetConflict.MULTI_FRAME_WITH_EXTENSION)
            if (preset.photoFormat != PhotoFormat.JPEG && !preset.multiFrame.savesEachFrame &&
                !ExposurePlanner.rawStackAllowed(preset.multiFrame, preset.photoFormat)
            ) {
                add(PresetConflict.MULTI_FRAME_WITH_RAW)
            }
            if (preset.multiFrame == MultiFrame.HDR && preset.exposure.isManual) add(PresetConflict.HDR_MERGE_WITH_MANUAL)
        }
        if (photo && preset.smartAuto && preset.exposure.isManual) add(PresetConflict.SMART_AUTO_WITH_MANUAL)
        if (!photo && preset.video.fps > ExposurePlanner.MAX_NORMAL_FPS) {
            if (preset.options.hdrVideo == true) add(PresetConflict.SLOW_MOTION_WITH_HDR_VIDEO)
            if (preset.exposure.isManual) add(PresetConflict.SLOW_MOTION_WITH_MANUAL)
        }
    }

    /** Conflicts plus what this phone changes, planned with the person's own session [context]. */
    fun check(preset: CameraPreset, caps: CameraCapabilities?, context: PlanContext = PlanContext()): CompatibilityReport {
        val adjustments = caps?.let { capabilities ->
            ExposurePlanner.plan(preset, capabilities, metering = null, context = context).warnings.filter { it.isHardwareAdjustment }
        }.orEmpty()
        return CompatibilityReport(preset.id, preset.name, conflicts(preset), adjustments)
    }

    /** Splits imported presets into the ones kept and the ones refused, with why. */
    fun screen(presets: List<CameraPreset>): Screened {
        val (refused, kept) = presets.map { it to conflicts(it) }.partition { it.second.isNotEmpty() }
        return Screened(kept.map { it.first }, refused.map { (preset, conflicts) -> Refusal(preset.name, conflicts) })
    }

    data class Screened(val kept: List<CameraPreset>, val refused: List<Refusal>)
    data class Refusal(val presetName: String, val conflicts: List<PresetConflict>)
}

/**
 * Warnings that say the phone or a session rule changed what the preset asked for (lens, RAW,
 * Ultra HDR, fps, stabilization, processing). Scene warnings (exposure, shake) are left out:
 * they depend on the light at the moment, not on the preset.
 */
val PlanWarning.isHardwareAdjustment: Boolean
    get() = when (this) {
        is PlanWarning.ExtensionUnavailable,
        is PlanWarning.ExtensionDroppedForZoom,
        PlanWarning.ExtensionIgnoredForVideo,
        PlanWarning.RawDroppedForExtension,
        PlanWarning.ManualIgnoredWithExtension,
        PlanWarning.RawUnsupported,
        PlanWarning.RawPlusJpegUnsupported,
        PlanWarning.RawFusionUnavailable,
        PlanWarning.ManualSensorUnsupported,
        PlanWarning.ManualFocusUnsupported,
        is PlanWarning.ZoomClamped,
        is PlanWarning.ManualValueClamped,
        is PlanWarning.VideoQualityFallback,
        is PlanWarning.FpsFallback,
        PlanWarning.SlowMotionAutoOnly,
        is PlanWarning.WhiteBalanceUnavailable,
        is PlanWarning.KelvinUnavailable,
        is PlanWarning.UltraHdrNotOnLens,
        is PlanWarning.RawNotOnLens,
        is PlanWarning.LensUnlockedForUltraHdr,
        is PlanWarning.StabilizationUnavailable,
        PlanWarning.HdrVideoUnavailable,
        is PlanWarning.MultiFrameOff,
        is PlanWarning.MergeBelowPhotoSize,
        -> true
        is PlanWarning.CropZoom,
        is PlanWarning.ZoomMostlyDigital,
        is PlanWarning.IsoAboveMainSensorLimit,
        is PlanWarning.ShutterTooSlowHandheld,
        is PlanWarning.ShutterTooSlowForPeople,
        is PlanWarning.ShutterAdapted,
        is PlanWarning.IsoAdapted,
        is PlanWarning.Underexposed,
        is PlanWarning.Overexposed,
        PlanWarning.HyperfocalUnknown,
        is PlanWarning.LookAfterCapture,
        -> false
    }

/**
 * Warnings that change how the photo will look: shown in full and prominently in the
 * viewfinder, never folded behind a "+N".
 */
val PlanWarning.isResultRisk: Boolean
    get() = this is PlanWarning.Underexposed ||
        this is PlanWarning.Overexposed ||
        this is PlanWarning.ShutterTooSlowHandheld ||
        this is PlanWarning.ShutterTooSlowForPeople ||
        this is PlanWarning.ZoomMostlyDigital
