package com.presetcam.ui

import com.presetcam.domain.AfterCaptureGrade
import com.presetcam.domain.ExposureFormat
import com.presetcam.domain.ExtensionKind
import com.presetcam.domain.LensMap
import com.presetcam.domain.ManualParameter
import com.presetcam.domain.stack.MultiFrame
import com.presetcam.domain.MultiFrameBlock
import com.presetcam.domain.PlanWarning
import com.presetcam.domain.VideoQuality
import com.presetcam.domain.settings.VideoStabilization
import com.presetcam.ui.components.short
import java.util.Locale

/** Every planner warning in plain words: what happens, and what it means for the picture. */
fun PlanWarning.describe(): String = when (this) {
    is PlanWarning.ExtensionUnavailable -> "${kind.label()} processing isn't offered on this camera, so a standard photo is taken"
    PlanWarning.ExtensionIgnoredForVideo -> "Night, Portrait and HDR processing are for photos only, so this video records normally"
    is PlanWarning.ExtensionDroppedForZoom ->
        "${kind.label()} processing on this camera works at 1x only, so this ${zoom(this.zoom)} photo is taken with the ${zoom(this.zoom)} lens without it"
    PlanWarning.RawDroppedForExtension -> "Night and Portrait processing save JPEG only, so RAW is off"
    PlanWarning.ManualIgnoredWithExtension -> "Night and Portrait processing set the exposure themselves, so your ISO and shutter are not used"
    PlanWarning.RawUnsupported -> "This camera doesn't give RAW to apps, so a JPEG is saved"
    PlanWarning.RawPlusJpegUnsupported -> "This camera can't save RAW and JPEG together, so RAW only is saved"
    PlanWarning.RawFusionUnavailable -> "RAW HDR needs RAW frames from this lens, so a Smart merge of 4 frames is used instead"
    PlanWarning.ManualSensorUnsupported -> "This camera doesn't allow manual ISO and shutter, so exposure is automatic"
    PlanWarning.ManualFocusUnsupported -> "This lens has fixed focus, so manual focus is off"
    is PlanWarning.ZoomClamped -> "${zoom(requested)} is outside this camera's range, so ${zoom(applied)} is used"
    is PlanWarning.CropZoom ->
        "${zoom(this.zoom)} is a crop of the ${zoom(lensZoom)} lens: slightly softer detail than the lens's own view"
    is PlanWarning.ZoomMostlyDigital -> "Past 30x the picture is mostly enlarged by software: fine detail is invented, not captured"
    is PlanWarning.IsoAboveMainSensorLimit -> "ISO $iso on the main sensor: some grain. Keep it at $limit or below when you can"
    is PlanWarning.ShutterTooSlowHandheld ->
        "${ExposureFormat.shutter(shutterNanos)} is slow to hold by hand: use ${ExposureFormat.shutter(minimumNanos)} or faster, or a tripod"
    is PlanWarning.ShutterTooSlowForPeople ->
        "${ExposureFormat.shutter(shutterNanos)} may blur moving people: ${ExposureFormat.shutter(minimumNanos)} or faster is safer"
    is PlanWarning.ManualValueClamped -> when (parameter) {
        ManualParameter.ISO -> "That ISO is outside what the sensor allows, so the nearest value is used"
        ManualParameter.SHUTTER -> "That shutter speed is outside what the sensor allows, so the nearest value is used"
    }
    is PlanWarning.VideoQualityFallback -> "${requested.label()} isn't available here, so it records ${applied.label()}"
    is PlanWarning.FpsFallback -> "$requested fps isn't available at this quality, so it records $applied fps"
    PlanWarning.SlowMotionAutoOnly -> "Slow motion runs on auto exposure, white balance and focus, without the look or HDR"
    is PlanWarning.ShutterAdapted ->
        "For this light the shutter is ${ExposureFormat.shutter(appliedNanos)} instead of ${ExposureFormat.shutter(requestedNanos)}, to keep the picture clean"
    is PlanWarning.IsoAdapted -> "ISO goes up from $requested to $applied so the shutter stays fast enough to hold"
    is PlanWarning.KelvinUnavailable ->
        if (instead != null) {
            "This camera can't set $kelvin K exactly, so it uses ${instead.short()}"
        } else {
            "This camera can't set $kelvin K, so white balance is automatic"
        }
    is PlanWarning.WhiteBalanceUnavailable ->
        if (instead != null) {
            "This camera has no ${illuminant.short()} white balance, so it uses ${instead.short()}"
        } else {
            "This camera has no ${illuminant.short()} white balance, so it is automatic"
        }
    is PlanWarning.Underexposed ->
        "Too dark for these settings: the photo will be about ${stops(stops)} dark. Use a tripod preset or Night"
    is PlanWarning.Overexposed ->
        "Too bright for this shutter: about ${stops(stops)} too much light. An ND filter of ${ndStrength(stops)} keeps the motion look"
    // The camera's own pipeline may still add a gain map on this lens (C04: locked 1x and 3x photos
    // carried one), so the app does not promise a standard JPEG; the read-back records which it was.
    is PlanWarning.UltraHdrNotOnLens ->
        "Ultra HDR is decided by the camera on the ${zoom(lensZoom)} lens: PresetCam keeps this lens, and the photo may be saved with or without HDR"
    is PlanWarning.RawNotOnLens ->
        "The ${zoom(lensZoom)} lens can't give RAW to apps here, so this photo is JPEG only, taken with that lens"
    is PlanWarning.LensUnlockedForUltraHdr ->
        "The ${zoom(lensZoom)} lens can't save Ultra HDR. Ultra HDR comes first here, so at the same zoom " +
            "the camera may use another sensor. Set Ultra HDR priority to Lens to keep this lens"
    is PlanWarning.StabilizationUnavailable ->
        "${requested.label()} stabilisation isn't available on this camera, so ${applied.label().lowercase(Locale.US)} is used" +
            if (applied == VideoStabilization.OFF) ": hold the phone steady or use a gimbal" else ""
    PlanWarning.HdrVideoUnavailable -> "This camera can't record HDR (HLG) video, so it records standard video"
    is PlanWarning.MultiFrameOff -> "${mode.label} is off: " + when (reason) {
        MultiFrameBlock.VENDOR_PROCESSING -> "the phone's own Night or Portrait processing makes this photo"
        MultiFrameBlock.RAW_FORMAT ->
            if (mode == MultiFrame.NIGHT) "it needs JPEG frames to merge. Use RAW+JPEG or JPEG" else "it saves JPEG only. Switch the format to JPEG"
        MultiFrameBlock.MANUAL_EXPOSURE -> "the bracket needs auto exposure. Clear manual ISO and shutter"
    }
    is PlanWarning.MergeBelowPhotoSize ->
        "${mode.label} merges at about $megapixels MP: the frames at this photo size don't fit in memory together. Pick a smaller size to merge in full"
    PlanWarning.HyperfocalUnknown -> "This lens doesn't report its optics, so focus is set to infinity instead of the hyperfocal distance"
    is PlanWarning.LookAfterCapture -> when (reason) {
        AfterCaptureGrade.VENDOR_PHOTO ->
            "The look is applied to the saved photo after the phone's Night or Portrait processing. The viewfinder shows the phone's colours"
        AfterCaptureGrade.ULTRA_HDR ->
            "Ultra HDR is kept: the look is applied to the saved photo, so the viewfinder shows the camera's colours"
    }
}

private fun zoom(value: Float): String = LensMap.label(value) + "x"

private fun stops(value: Float): String {
    val rounded = Math.round(value * 3f) / 3f
    return String.format(Locale.US, "%.1f stop%s", rounded, if (rounded == 1f) "" else "s")
}

/** ND strength for [stops] of excess light, as filters are sold (ND2, ND4, ND8 …). */
private fun ndStrength(stops: Float): String {
    val whole = Math.ceil(stops.toDouble()).toInt().coerceIn(1, MAX_ND_STOPS)
    return "ND${1 shl whole}"
}

private const val MAX_ND_STOPS: Int = 10

fun VideoStabilization.label(): String = when (this) {
    VideoStabilization.OFF -> "Off"
    VideoStabilization.STANDARD -> "Standard"
    VideoStabilization.SUPER_STEADY -> "Super steady"
}

fun ExtensionKind.label(): String = when (this) {
    ExtensionKind.NONE -> "Standard"
    ExtensionKind.AUTO -> "Auto"
    ExtensionKind.HDR -> "HDR"
    ExtensionKind.NIGHT -> "Night"
    ExtensionKind.BOKEH -> "Portrait"
    ExtensionKind.FACE_RETOUCH -> "Face retouch"
}

fun VideoQuality.label(): String = when (this) {
    VideoQuality.SD -> "480p"
    VideoQuality.HD -> "720p"
    VideoQuality.FHD -> "1080p"
    VideoQuality.UHD -> "4K"
}
