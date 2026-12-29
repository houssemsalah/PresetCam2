package com.presetcam.domain

import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * GPU filter applied after the ISP: saturation, black & white and film grain. Tone curves
 * ([Look]) run in the ISP; these run in an OpenGL shader on preview, video and photo.
 *
 * @property saturation 0 = no colour, 1 = unchanged, 2 = double.
 * @property monochrome black and white; overrides [saturation].
 * @property monoFilter the colour filter of the black-and-white mix (red darkens skies, ...).
 * @property grain film-grain strength, 0 (off) to 1 (heavy).
 * @property warmth -1 (cooler) .. 1 (warmer), added to the look's own warmth.
 * @property tint -1 (green) .. 1 (magenta).
 * @property vibrance -1..1, raises muted colours more than saturated ones.
 * @property intensity 0..1.5, the look's strength: 0 = the camera's own image, 1 = the look as
 *   designed, 1.5 = pushed further (skin is never pushed past the designed look).
 * @property keepNeutrals greys, whites and pale creams keep their own colour under the look (a
 *   preset's signature look: walls, paper and snow stay neutral, skin and sky take the look).
 */
@Serializable
data class FilterSettings(
    val saturation: Float = NEUTRAL_SATURATION,
    val monochrome: Boolean = false,
    val monoFilter: MonoFilter = MonoFilter.NEUTRAL,
    val grain: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val vibrance: Float = 0f,
    val intensity: Float = 1f,
    val keepNeutrals: Boolean = false,
) {
    val isIdentity: Boolean
        get() = !monochrome && abs(saturation - NEUTRAL_SATURATION) < EPSILON && grain < EPSILON &&
            abs(warmth) < EPSILON && abs(tint) < EPSILON && abs(vibrance) < EPSILON

    /** Values clamped to the ranges the shader is built for. */
    fun normalized(): FilterSettings = copy(
        saturation = saturation.coerceIn(MIN_SATURATION, MAX_SATURATION),
        grain = grain.coerceIn(0f, MAX_GRAIN),
        warmth = warmth.coerceIn(-1f, 1f),
        tint = tint.coerceIn(-1f, 1f),
        vibrance = vibrance.coerceIn(-1f, 1f),
        intensity = intensity.coerceIn(0f, MAX_INTENSITY),
    )

    companion object {
        const val NEUTRAL_SATURATION: Float = 1f
        const val MIN_SATURATION: Float = 0f
        const val MAX_SATURATION: Float = 2f
        const val MAX_GRAIN: Float = 1f
        /** Top of the strength slider: 150%. */
        const val MAX_INTENSITY: Float = 1.5f
        private const val EPSILON: Float = 0.01f
    }
}

/** Where the GPU filter can run, and why not elsewhere. Pure so it can be unit tested. */
object FilterSupport {
    /**
     * @return null when the filter can run for [preset], otherwise the reason shown to the user.
     * @param hlgVideo true when the session would record 10-bit HLG.
     */
    fun blockReason(preset: CameraPreset, hlgVideo: Boolean, gradeVendorPhotos: Boolean = false): String? = when {
        preset.mode == CaptureMode.PHOTO && preset.extension != ExtensionKind.NONE && !gradeVendorPhotos ->
            "Colour grading and filters are off in Night and Portrait (the phone's own processing makes those photos); " +
                "the look's tone curve is passed to it when it accepts one. Settings > Looks on Night and Portrait photos grades them after capture"
        preset.mode == CaptureMode.PHOTO && !preset.photoFormat.includesProcessed ->
            "RAW-only photos are never filtered. Switch to JPEG or RAW + JPEG"
        preset.mode == CaptureMode.VIDEO && hlgVideo ->
            "Filters run in 8-bit and are off while HDR (HLG) video is on"
        else -> null
    }

    /**
     * Why a photo with [preset] is saved as standard JPEG instead of Ultra HDR, or null.
     * CameraX does not allow a CameraEffect next to an Ultra HDR ImageCapture, and the live
     * look needs the effect, so the look wins while it is on.
     */
    fun ultraHdrOffReason(
        preset: CameraPreset,
        ultraHdrWanted: Boolean,
        protectSkin: Boolean = true,
        looksKeepUltraHdr: Boolean = false,
    ): String? =
        if (ultraHdrWanted && !looksKeepUltraHdr && preset.mode == CaptureMode.PHOTO && active(preset, hlgVideo = false, protectSkin)) {
            "Ultra HDR is paused while a look or filter is on (Android's camera library can't combine them). " +
                "Settings > Keep Ultra HDR with looks applies the look after capture instead"
        } else {
            null
        }

    /** The shader parameters for [preset]: its look's colour grade plus its own filter and the retouch preview. */
    fun grade(preset: CameraPreset, protectSkin: Boolean): GradeParams =
        GradeParams.combine(preset.look, preset.filter, protectSkin, preset.retouch.previewSmoothing, preset.retouch.previewFace)

    /**
     * What the viewfinder's shader shows for [preset]. Night and Portrait photos keep the phone's
     * own colours unless [gradeVendorPhotos] grades them after capture, so then only the retouch
     * preview runs: the viewfinder never shows a colour the saved photo won't have.
     */
    fun viewGrade(preset: CameraPreset, protectSkin: Boolean, gradeVendorPhotos: Boolean): GradeParams =
        if (preset.mode == CaptureMode.PHOTO && preset.extension != ExtensionKind.NONE && !gradeVendorPhotos) {
            GradeParams.combine(Look.NONE, FilterSettings(), protectSkin = false, preset.retouch.previewSmoothing, preset.retouch.previewFace)
        } else {
            grade(preset, protectSkin)
        }

    /**
     * True when the viewfinder previews Retouch Studio for [preset]. Portrait keeps the stage ready
     * even with retouching off, so the first move of a face tool changes the picture at once
     * instead of restarting the camera.
     */
    fun previewsRetouch(preset: CameraPreset): Boolean =
        preset.mode == CaptureMode.PHOTO && preset.photoFormat.includesProcessed &&
            (preset.extension == ExtensionKind.BOKEH || !preset.retouch.isNoOp)

    /** True when the session should run the GPU stage (look colour grade, filter or retouch preview). */
    fun active(preset: CameraPreset, hlgVideo: Boolean, protectSkin: Boolean = true): Boolean =
        (!grade(preset, protectSkin).isIdentity && blockReason(preset, hlgVideo) == null) || previewsRetouch(preset)
}
