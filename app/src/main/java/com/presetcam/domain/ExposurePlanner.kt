package com.presetcam.domain

import com.presetcam.domain.settings.UltraHdrPriority
import com.presetcam.domain.settings.VideoStabilization
import com.presetcam.domain.stack.MultiFrame
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Auto-exposure values from the latest capture result; used to derive missing manual values.
 * [aperture] is the f-number the frame was taken with (CaptureResult.LENS_APERTURE), so a plan
 * for another lens can correct for the difference in light (f/2.4 needs 2x more than f/1.7).
 */
@Serializable
data class SceneMetering(val iso: Int, val shutterNanos: Long, val aperture: Float = 0f)

/** Fully resolved sensor values for a manual-exposure request (AE off). */
@Serializable
data class ManualExposure(val iso: Int, val shutterNanos: Long)

/** Session facts the planner needs beyond the preset: global settings and live camera state. */
data class PlanContext(
    val autoLensSwitching: Boolean = false,
    /** Ultra HDR JPEG wanted (global Auto HDR setting). */
    val ultraHdrWanted: Boolean = false,
    /** Global lens-vs-Ultra-HDR choice; a preset's own [PresetOptions.ultraHdrPriority] wins. */
    val ultraHdrPriority: UltraHdrPriority = UltraHdrPriority.ULTRA_HDR,
    val hdrVideo: Boolean = false,
    val stabilization: VideoStabilization = VideoStabilization.STANDARD,
    val protectSkin: Boolean = true,
    /** Focus enhancer: the subject is closer than the locked lens can focus, so the lock is released. */
    val closeUp: Boolean = false,
    /** Physical lenses whose capture results report optical stabilisation ON. */
    val oisActiveLensIds: Set<String> = emptySet(),
    /** Night and Portrait photos get the look's colours after the phone processed them. */
    val gradeVendorPhotos: Boolean = false,
    /** With a look on, keep Ultra HDR and apply the look to the saved photo instead of the viewfinder. */
    val looksKeepUltraHdr: Boolean = false,
    /**
     * A pinch or the zoom ruler is moving the zoom. Each lens lock is a camera restart (a black
     * flash), so while it moves no new lens is locked; only [heldLensId], the lens locked when it
     * began, stays locked while it still serves the zoom. The lock follows the zoom once it ends,
     * so passing through 3x and 5x on a RAW preset no longer restarts the camera at each.
     */
    val zooming: Boolean = false,
    val heldLensId: String? = null,
    /** Pixels of the photo size the session saves at (0: not known). */
    val photoPixels: Long = 0L,
    /** The largest frame a merge fits in memory at full size (0: not known); see [MemoryBudget.maxPixels]. */
    val mergePixelsMax: Long = 0L,
)

data class ExposurePlan(
    /** The preset after every conflict with the hardware or with session rules was resolved. */
    val preset: CameraPreset,
    /** Non-null when the session must run with AE off and these exact sensor values. */
    val manual: ManualExposure?,
    val equivalentFocalMm: Float,
    val warnings: List<PlanWarning>,
    /** The physical lens the session locks, or null when the logical camera picks the lens. */
    val lens: PhysicalLens? = null,
    /**
     * The lens that should take a photo at the planned zoom, locked or not ([LensMap.servingLens]:
     * the lens of a lens stop, the lens a crop zoom is cut from). The read-back compares the saved
     * photo's lens with it, so a photo the camera took from another sensor (close-up, or the
     * logical camera's own choice, IQ2) is never silent. Null for video and without lens data.
     */
    val opticalLens: PhysicalLens? = null,
    /** Photos are saved as Ultra HDR (JPEG + gain map). */
    val ultraHdr: Boolean = false,
    /** The GPU colour stage (look grade, filter) runs. */
    val gpuGrade: Boolean = false,
    val hdrVideo: Boolean = false,
    val stabilization: VideoStabilization = VideoStabilization.OFF,
    /** True when the focus enhancer released the lens lock for a close subject. */
    val closeUp: Boolean = false,
    /** Video runs in a constrained high-speed (slow-motion) session at the preset's fps. */
    val slowMotion: Boolean = false,
    /** The multi-frame merge this shot really gets (OFF when the preset asks for none or cannot have one). */
    val multiFrame: MultiFrame = MultiFrame.OFF,
    /**
     * The look is applied to the saved photo only (no viewfinder effect): Night and Portrait
     * photos, or Ultra HDR kept with a look. See [AfterCaptureGrade].
     */
    val afterCaptureGrade: AfterCaptureGrade? = null,
)

/** Why a photo's look is applied after capture instead of in the viewfinder. */
enum class AfterCaptureGrade {
    /** Night or Portrait: the phone's own processing makes the photo; the look then grades its colours. */
    VENDOR_PHOTO,

    /** Ultra HDR is kept, which CameraX can't combine with a viewfinder effect. */
    ULTRA_HDR,
}

/** Every adjustment or caution the planner reports. The UI renders each one; none is silent. */
sealed interface PlanWarning {
    data class ExtensionUnavailable(val kind: ExtensionKind) : PlanWarning
    /**
     * The vendor extension shoots at 1x only, so a zoomed preset takes its photo with the lens of
     * that zoom instead, without the extension's processing (R24: Portrait 3x saved a 1x photo).
     */
    data class ExtensionDroppedForZoom(val kind: ExtensionKind, val zoom: Float) : PlanWarning
    data object ExtensionIgnoredForVideo : PlanWarning
    data object RawDroppedForExtension : PlanWarning
    data object ManualIgnoredWithExtension : PlanWarning
    data object RawUnsupported : PlanWarning
    data object RawPlusJpegUnsupported : PlanWarning
    /** RAW HDR needs RAW and JPEG together from this lens; the shot is a Smart merge of JPEG frames instead. */
    data object RawFusionUnavailable : PlanWarning
    data object ManualSensorUnsupported : PlanWarning
    data object ManualFocusUnsupported : PlanWarning
    data class ZoomClamped(val requested: Float, val applied: Float) : PlanWarning
    /** [zoom] is an in-sensor crop of the lens whose own view is [lensZoom]. */
    data class CropZoom(val zoom: Float, val lensZoom: Float) : PlanWarning
    data class ZoomMostlyDigital(val zoom: Float) : PlanWarning
    data class IsoAboveMainSensorLimit(val iso: Int, val limit: Int) : PlanWarning
    data class ShutterTooSlowHandheld(val shutterNanos: Long, val minimumNanos: Long) : PlanWarning
    data class ShutterTooSlowForPeople(val shutterNanos: Long, val minimumNanos: Long) : PlanWarning
    data class ManualValueClamped(val parameter: ManualParameter) : PlanWarning
    data class VideoQualityFallback(val requested: VideoQuality, val applied: VideoQuality) : PlanWarning
    data class FpsFallback(val requested: Int, val applied: Int) : PlanWarning

    /** Slow motion runs a constrained high-speed session: auto exposure, no look, no HDR, no lens lock. */
    data object SlowMotionAutoOnly : PlanWarning
    /** Shutter priority: the scene was too dark (or too bright) for the requested speed. */
    data class ShutterAdapted(val requestedNanos: Long, val appliedNanos: Long) : PlanWarning
    /** ISO priority: ISO raised so the shutter stays within the hardware or handheld limit. */
    data class IsoAdapted(val requested: Int, val applied: Int) : PlanWarning
    /**
     * The camera does not list this white-balance preset; the closest one it lists is used
     * ([instead]), or auto white balance when none is close.
     */
    data class WhiteBalanceUnavailable(val illuminant: WbIlluminant, val instead: WbIlluminant? = null) : PlanWarning

    /** The camera takes no manual colour gains, so a Kelvin white balance became the nearest preset (or auto). */
    data class KelvinUnavailable(val kelvin: Int, val instead: WbIlluminant? = null) : PlanWarning
    /** ISO is at its ceiling and the shutter at its limit: the photo will be this many stops dark. */
    data class Underexposed(val stops: Float) : PlanWarning
    /** Even the lowest ISO overexposes at this shutter: an ND filter of about [stops] is needed. */
    data class Overexposed(val stops: Float) : PlanWarning
    /** The locked lens cannot save the camera's own Ultra HDR; photos get Lumora's highlight gain map instead. */
    data class UltraHdrNotOnLens(val lensZoom: Float) : PlanWarning
    /**
     * The locked lens cannot stream RAW through the camera library (its own RAW size is not one the
     * logical camera offers), so the photo is JPEG only, from that lens (R3: a 3x RAW preset saved a 1x DNG).
     */
    data class RawNotOnLens(val lensZoom: Float) : PlanWarning
    /** The lens (1x or wider) is left to the logical camera, which saves Ultra HDR from the same sensor. */
    data class LensUnlockedForUltraHdr(val lensZoom: Float) : PlanWarning
    /** Requested stabilisation is not available on this camera; [applied] is used. */
    data class StabilizationUnavailable(val requested: VideoStabilization, val applied: VideoStabilization) : PlanWarning
    data object HdrVideoUnavailable : PlanWarning
    /** The lens does not report focal length, aperture or sensor size; focus is set to infinity. */
    data object HyperfocalUnknown : PlanWarning
    /** The preset asks for a multi-frame merge that cannot run with its other settings; one frame is taken. */
    data class MultiFrameOff(val mode: MultiFrame, val reason: MultiFrameBlock) : PlanWarning
    /**
     * The photo size is larger than a merge fits in memory, so [mode] merges at [megapixels]
     * (half or quarter width) and saves that size, said before the shot instead of after it.
     */
    data class MergeBelowPhotoSize(val mode: MultiFrame, val megapixels: Int) : PlanWarning
    /** The look is applied to the saved photo; the viewfinder shows the camera's own colours. */
    data class LookAfterCapture(val reason: AfterCaptureGrade) : PlanWarning
}

/** Why a multi-frame merge was switched off for a shot. */
enum class MultiFrameBlock { VENDOR_PROCESSING, RAW_FORMAT, MANUAL_EXPOSURE }

enum class ManualParameter { ISO, SHUTTER }

/**
 * Turns a [CameraPreset] into something the hardware can actually do, applying the agreed
 * S25 Ultra shooting rules:
 *  - keep ISO <= 400 on the main sensor when possible;
 *  - handheld: exposure time <= 1 / (2 x 35 mm-equivalent focal length), relaxed by two stops for
 *    static subjects when the lens reports optical stabilisation on;
 *  - people: exposure time <= 1/125 s; moving subjects: <= 1/250 s; the faster rule wins;
 *  - a locked lens is planned with its own ISO, exposure and aperture limits;
 *  - prefer lens stops, label in-sensor crops, warn past 30x;
 *  - extensions are photo-only and cannot be combined with RAW or manual sensor control;
 *  - 60 fps falls back to 30 fps when the quality cannot do 60.
 */
object ExposurePlanner {
    const val MAIN_SENSOR_ISO_LIMIT: Int = 400

    /** Above this a video preset asks for slow motion (a constrained high-speed session). */
    const val MAX_NORMAL_FPS: Int = 60
    const val PEOPLE_MIN_SHUTTER_NANOS: Long = 8_000_000L // 1/125 s
    const val MOTION_MIN_SHUTTER_NANOS: Long = 2_000_000L // 1/500 s
    const val DIGITAL_ZOOM_WARNING: Float = 30f
    const val NATIVE_STOP_TOLERANCE: Float = 0.02f
    /** Shutter priority keeps ISO at or below this before it relaxes the shutter. */
    const val ADAPTIVE_ISO_CEILING: Int = 1600
    /**
     * Slowest shutter adaptation may pick for a moving subject: 1/200 s, still enough to freeze a
     * running child or pet at normal distances. The phone run showed 1/250 held indoor Kids & pets
     * at ISO 2700, where colour noise is plain at 100%.
     */
    const val ADAPTIVE_MOTION_LIMIT_NANOS: Long = 5_000_000L
    /**
     * Adaptation never slows the shutter by more than this factor (two stops). One stop left
     * indoor Action and Sport 5x at ISO 3200 to 3500 (phone run, Dec 25); two stops bring them
     * to about ISO 1600, the way the phones' own sports modes trade a little speed for clean
     * frames in a room.
     */
    const val ADAPTIVE_MAX_SLOWDOWN: Long = 4L
    /** Two stops of handheld allowance for static subjects on a stabilised lens. */
    const val OIS_STATIC_ALLOWANCE: Long = 4L
    /** Exposure errors smaller than this (a third of a stop) are not reported. */
    const val EXPOSURE_WARNING_STOPS: Float = 0.34f
    /** Circle of confusion as a fraction of the sensor diagonal (the d/1500 convention). */
    private const val COC_DIAGONAL_FRACTION: Double = 1.0 / 1500.0
    private const val NANOS_PER_SECOND: Double = 1_000_000_000.0
    /** Zoom ratios this close to 1x are what a 1x-only vendor extension delivers anyway. */
    private const val EXTENSION_ZOOM_TOLERANCE: Float = 0.05f
    private const val FALLBACK_ISO: Int = MAIN_SENSOR_ISO_LIMIT

    fun plan(
        preset: CameraPreset,
        caps: CameraCapabilities,
        metering: SceneMetering? = null,
        context: PlanContext = PlanContext(),
    ): ExposurePlan {
        val warnings = mutableListOf<PlanWarning>()
        var resolved = resolveExtension(preset, caps, warnings)
        resolved = resolveFormat(resolved, caps, warnings)
        resolved = resolveRawFusion(resolved, caps, warnings)
        resolved = resolveZoom(resolved, caps, warnings)
        resolved = resolveVideo(resolved, caps, warnings)
        val slowMotion = isSlowMotion(resolved, caps)
        if (slowMotion) {
            val simplified = simplifyForSlowMotion(resolved)
            if (simplified != resolved) warnings += PlanWarning.SlowMotionAutoOnly
            resolved = simplified
        }
        resolved = resolveWhiteBalance(resolved, caps, warnings)
        resolved = resolved.copy(options = resolved.options.normalized())

        val isPhoto = resolved.mode == CaptureMode.PHOTO
        val hdrVideo = !slowMotion && resolveHdrVideo(resolved, caps, context, warnings)
        var gpu = !slowMotion && FilterSupport.active(resolved, hlgVideo = hdrVideo, protectSkin = context.protectSkin)
        var multiFrame = resolveMultiFrame(resolved, warnings)
        // Merged photos are encoded by PresetCam as standard JPEG, so Ultra HDR is off for them.
        val ultraHdrCandidate = multiFrame == MultiFrame.OFF && !preset.smartAuto && isPhoto && resolved.extension == ExtensionKind.NONE &&
            context.ultraHdrWanted && resolved.photoFormat == PhotoFormat.JPEG && caps.supportsUltraHdr
        // A viewfinder effect rules Ultra HDR out, unless the look moves to the saved photo.
        val keepUltraHdr = gpu && ultraHdrCandidate && context.looksKeepUltraHdr
        val ultraHdrPossible = ultraHdrCandidate && (!gpu || keepUltraHdr)
        val lens = if (slowMotion) null else resolveLens(resolved, caps, context, ultraHdrPossible, warnings)
        resolved = resolveRawOnLens(resolved, caps, lens, warnings)
        // A lens that can't stream RAW (resolveRawOnLens) leaves RAW HDR without its DNGs.
        if (multiFrame == MultiFrame.RAW_FUSION && resolved.photoFormat != PhotoFormat.RAW_JPEG) {
            warnings += PlanWarning.RawFusionUnavailable
            multiFrame = MultiFrame.SMART
            resolved = resolved.copy(multiFrame = MultiFrame.SMART)
        }
        // After the fallback above, so the notice names the merge that really runs. RAW HDR develops
        // its photo from the RAW frames, so the memory limit of the JPEG merge does not apply to it.
        val mergesJpegs = multiFrame != MultiFrame.OFF && multiFrame != MultiFrame.RAW_FUSION && !multiFrame.savesEachFrame
        if (isPhoto && resolved.extension == ExtensionKind.NONE && mergesJpegs) {
            mergeMegapixels(context.photoPixels, context.mergePixelsMax)?.let { warnings += PlanWarning.MergeBelowPhotoSize(multiFrame, it) }
        }
        val ultraHdr = ultraHdrPossible && (lens == null || lens.supportsUltraHdr)
        var afterCapture: AfterCaptureGrade? = null
        if (keepUltraHdr && ultraHdr) {
            gpu = false
            afterCapture = AfterCaptureGrade.ULTRA_HDR
        } else if (vendorGradeAllowed(resolved, context)) {
            afterCapture = AfterCaptureGrade.VENDOR_PHOTO
        }
        afterCapture?.let { warnings += PlanWarning.LookAfterCapture(it) }
        resolved = resolveFocus(resolved, caps, lens, warnings)

        val focalMm = lens?.let { it.equivalentFocalMm * (resolved.zoomRatio / it.zoomBase) } ?: (caps.equivalentFocalMmAt1x * resolved.zoomRatio)
        val limits = SensorLimits.of(caps, lens)
        val serving = lens ?: LensMap.servingLens(resolved.zoomRatio, caps.lenses)
        val stabilised = serving != null && serving.id in context.oisActiveLensIds
        val manual = resolveManual(resolved, limits, metering, focalMm, stabilised, serving?.aperture ?: caps.aperture, warnings)
        if (manual == null && resolved.exposure.isManual) {
            resolved = resolved.copy(exposure = resolved.exposure.copy(iso = null, shutterNanos = null))
        }
        if (manual != null) {
            checkShutterRules(manual.shutterNanos, resolved, focalMm, stabilised, warnings)
            if (caps.isMainSensor(resolved.zoomRatio) && manual.iso > MAIN_SENSOR_ISO_LIMIT) {
                warnings += PlanWarning.IsoAboveMainSensorLimit(manual.iso, MAIN_SENSOR_ISO_LIMIT)
            }
        }
        return ExposurePlan(
            preset = resolved,
            manual = manual,
            equivalentFocalMm = focalMm,
            warnings = warnings,
            lens = lens,
            opticalLens = if (isPhoto) LensMap.servingLens(resolved.zoomRatio, caps.lenses) else null,
            ultraHdr = ultraHdr,
            gpuGrade = gpu,
            hdrVideo = hdrVideo,
            stabilization = if (slowMotion) VideoStabilization.OFF else resolveStabilization(resolved, caps, context, warnings),
            closeUp = context.closeUp && lens == null,
            slowMotion = slowMotion,
            multiFrame = multiFrame,
            afterCaptureGrade = afterCapture,
        )
    }

    /**
     * Night and Portrait photos may be graded after capture: opted in, a look that changes colour,
     * and a processed photo to grade. The grade only touches colour, so the phone's depth blur,
     * face rendering and night merge stay as it made them.
     */
    fun vendorGradeAllowed(preset: CameraPreset, context: PlanContext): Boolean =
        context.gradeVendorPhotos && preset.mode == CaptureMode.PHOTO && preset.extension != ExtensionKind.NONE &&
            preset.photoFormat.includesProcessed && !FilterSupport.grade(preset, context.protectSkin).isIdentity

    /**
     * The preset's multi-frame merge when it can run: photo, no vendor processing, a JPEG to merge,
     * auto exposure for HDR. The night stack also runs with RAW+JPEG ([rawStackAllowed]): the
     * first frame's DNG is kept and the JPEG frames are merged.
     */
    private fun resolveMultiFrame(preset: CameraPreset, warnings: MutableList<PlanWarning>): MultiFrame {
        val wanted = preset.multiFrame
        if (wanted == MultiFrame.OFF || preset.mode != CaptureMode.PHOTO) return MultiFrame.OFF
        val block = when {
            preset.extension != ExtensionKind.NONE -> MultiFrameBlock.VENDOR_PROCESSING
            // AEB saves each bracket frame in the preset's own format (RAW, RAW+JPEG or JPEG).
            preset.photoFormat != PhotoFormat.JPEG && !wanted.savesEachFrame && !rawStackAllowed(wanted, preset.photoFormat) ->
                MultiFrameBlock.RAW_FORMAT
            wanted == MultiFrame.HDR && preset.exposure.isManual -> MultiFrameBlock.MANUAL_EXPOSURE
            else -> null
        }
        if (block != null) {
            warnings += PlanWarning.MultiFrameOff(wanted, block)
            return MultiFrame.OFF
        }
        return wanted
    }

    /**
     * RAW+JPEG keeps one DNG, merged with the burst's other DNGs ([com.presetcam.domain.raw.RawMerge]),
     * and merges the JPEG frames: the night stack and Smart (a merged RAW in every photo, as Expert RAW does).
     */
    fun rawStackAllowed(mode: MultiFrame, format: PhotoFormat): Boolean =
        (mode == MultiFrame.NIGHT || mode == MultiFrame.SMART || mode == MultiFrame.RAW_FUSION) && format == PhotoFormat.RAW_JPEG

    /**
     * RAW HDR shoots RAW+JPEG frames: the session streams both, whatever format the preset saves.
     * Without RAW and JPEG together the shot becomes a Smart merge of JPEG frames.
     */
    private fun resolveRawFusion(preset: CameraPreset, caps: CameraCapabilities, warnings: MutableList<PlanWarning>): CameraPreset {
        if (preset.multiFrame != MultiFrame.RAW_FUSION || preset.mode != CaptureMode.PHOTO || preset.extension != ExtensionKind.NONE) return preset
        if (caps.supportsRaw && caps.supportsRawPlusJpeg) return preset.copy(photoFormat = PhotoFormat.RAW_JPEG)
        warnings += PlanWarning.RawFusionUnavailable
        return preset.copy(multiFrame = MultiFrame.SMART, photoFormat = PhotoFormat.JPEG)
    }

    /** Slowest handheld shutter for a 35 mm-equivalent focal length: exposure time <= 1 / (2 x f). */
    fun handheldMinShutterNanos(equivalentFocalMm: Float): Long {
        require(equivalentFocalMm > 0f) { "Focal length must be positive" }
        return (NANOS_PER_SECOND / (2.0 * equivalentFocalMm)).roundToLong()
    }

    /**
     * Hyperfocal focus in diopters for a lens of real [focalMm], f-number [aperture] and sensor
     * [diagonalMm]: H = f² / (N·c) + f with c = diagonal / 1500. Null when a value is missing.
     */
    fun hyperfocalDiopters(focalMm: Float, aperture: Float, diagonalMm: Float): Float? {
        if (focalMm <= 0f || aperture <= 0f || diagonalMm <= 0f) return null
        val coc = diagonalMm * COC_DIAGONAL_FRACTION
        val hyperfocalMm = focalMm.toDouble().pow(2) / (aperture * coc) + focalMm
        return (1000.0 / hyperfocalMm).toFloat()
    }

    fun nearestNativeStop(zoom: Float, stops: List<Float>): Float? =
        stops.minByOrNull { abs(it - zoom) }

    fun isNativeStop(zoom: Float, stops: List<Float>): Boolean =
        stops.any { abs(it - zoom) <= it * NATIVE_STOP_TOLERANCE }

    /** Highest fps not above [requested] that the quality supports; 60 -> 30 being the common case. */
    fun resolveFps(requested: Int, available: Set<Int>): Int? =
        available.filter { it <= requested }.maxOrNull() ?: available.minOrNull()

    /** Stops between two exposure products (positive: [target] needs more light than [achieved]). */
    fun stopsBetween(target: Double, achieved: Double): Float =
        if (target <= 0.0 || achieved <= 0.0) 0f else (ln(target / achieved) / ln(2.0)).toFloat()

    /** ISO and exposure-time limits of the camera or of the locked lens. */
    private data class SensorLimits(val iso: IntRange?, val exposure: LongRange?) {
        companion object {
            fun of(caps: CameraCapabilities, lens: PhysicalLens?): SensorLimits =
                SensorLimits(
                    iso = if (caps.isoRange == null) null else lens?.isoRange ?: caps.isoRange,
                    exposure = if (caps.exposureTimeRangeNs == null) null else lens?.exposureTimeRangeNs ?: caps.exposureTimeRangeNs,
                )
        }
    }

    private fun resolveExtension(
        preset: CameraPreset,
        caps: CameraCapabilities,
        warnings: MutableList<PlanWarning>,
    ): CameraPreset {
        if (preset.extension == ExtensionKind.NONE) return preset
        if (preset.mode == CaptureMode.VIDEO) {
            warnings += PlanWarning.ExtensionIgnoredForVideo
            return preset.copy(extension = ExtensionKind.NONE)
        }
        if (preset.extension !in caps.extensions) {
            warnings += PlanWarning.ExtensionUnavailable(preset.extension)
            return preset.copy(extension = ExtensionKind.NONE)
        }
        // A vendor extension that ignores the zoom ratio would save a 1x photo for a zoomed preset:
        // the optical lens of that zoom (locked like any photo) matters more than the vendor processing.
        val zoomed = abs(preset.zoomRatio - 1f) > EXTENSION_ZOOM_TOLERANCE
        if (zoomed && preset.extension !in caps.zoomableExtensions) {
            warnings += PlanWarning.ExtensionDroppedForZoom(preset.extension, preset.zoomRatio)
            return preset.copy(extension = ExtensionKind.NONE)
        }
        // An extension that honours the zoom still runs on the logical camera, which can't be locked
        // to a lens: at a tele framing it crops the main sensor (Portrait 3x on the S25 Ultra: Bokeh
        // at 2.74x saved a main-lens crop, EXIF 6.3 mm). The tele itself wins over the vendor blur.
        val optical = LensMap.servingLens(LensMap.snapNominal(preset.zoomRatio, caps.lenses), caps.lenses)
        if (zoomed && optical != null && !LensMap.logicalCameraServes(optical)) {
            warnings += PlanWarning.ExtensionDroppedForZoom(preset.extension, preset.zoomRatio)
            return preset.copy(extension = ExtensionKind.NONE)
        }
        var result = preset
        if (result.photoFormat.includesRaw) {
            warnings += PlanWarning.RawDroppedForExtension
            result = result.copy(photoFormat = PhotoFormat.JPEG)
        }
        if (result.exposure.isManual) {
            warnings += PlanWarning.ManualIgnoredWithExtension
            result = result.copy(exposure = result.exposure.copy(iso = null, shutterNanos = null))
        }
        return result
    }

    /**
     * The size a merge of [photoPixels] frames runs at when only [mergePixelsMax] fit at full size:
     * the first of the merge's scales (half, quarter width) that fits, in whole megapixels, or null
     * when the full size fits or either figure is unknown.
     */
    internal fun mergeMegapixels(photoPixels: Long, mergePixelsMax: Long): Int? {
        if (photoPixels <= 0L || mergePixelsMax <= 0L || photoPixels <= mergePixelsMax) return null
        val scale = com.presetcam.domain.image.MemoryBudget.SCALES.firstOrNull { photoPixels / (it.toLong() * it) <= mergePixelsMax }
            ?: com.presetcam.domain.image.MemoryBudget.SCALES.last()
        return (photoPixels / (scale.toLong() * scale) / 1_000_000L).toInt().coerceAtLeast(1)
    }

    /**
     * RAW on a locked lens needs a RAW size the camera library can pick: it picks from the logical
     * camera's RAW list, so a lens whose own RAW size is missing there (the S25 Ultra 3x lens streams
     * 4000x3000, the logical list offers 4080x3060) is refused and the photo would come from another
     * lens. The lens wins: the photo is JPEG only, from the lens the preset asked for, with a warning.
     */
    private fun resolveRawOnLens(preset: CameraPreset, caps: CameraCapabilities, lens: PhysicalLens?, warnings: MutableList<PlanWarning>): CameraPreset {
        if (lens == null || preset.mode != CaptureMode.PHOTO || !preset.photoFormat.includesRaw) return preset
        // Acts only on evidence: the lens's own RAW size is known and the logical list lacks it.
        val rawSize = lens.maxRawSize ?: return preset
        if (caps.rawSizes.isEmpty() || caps.rawSizes.any { it.width == rawSize.width && it.height == rawSize.height }) return preset
        warnings += PlanWarning.RawNotOnLens(lens.zoomBase)
        return preset.copy(photoFormat = PhotoFormat.JPEG)
    }

    private fun resolveFormat(
        preset: CameraPreset,
        caps: CameraCapabilities,
        warnings: MutableList<PlanWarning>,
    ): CameraPreset = when {
        preset.mode != CaptureMode.PHOTO || !preset.photoFormat.includesRaw -> preset
        !caps.supportsRaw -> {
            warnings += PlanWarning.RawUnsupported
            preset.copy(photoFormat = PhotoFormat.JPEG)
        }
        preset.photoFormat == PhotoFormat.RAW_JPEG && !caps.supportsRawPlusJpeg -> {
            warnings += PlanWarning.RawPlusJpegUnsupported
            preset.copy(photoFormat = PhotoFormat.RAW)
        }
        else -> preset
    }

    private fun resolveZoom(
        preset: CameraPreset,
        caps: CameraCapabilities,
        warnings: MutableList<PlanWarning>,
    ): CameraPreset {
        // "3x" means the 2.74x tele and "5x" the 5.06x periscope: snap nominal values to the lens.
        val snapped = LensMap.snapNominal(preset.zoomRatio, caps.lenses)
        val tolerance = caps.minZoom * 0.02f
        val applied = if (snapped >= caps.minZoom - tolerance) snapped.coerceAtMost(caps.maxZoom) else caps.minZoom
        if (abs(applied - snapped) > 0.001f) {
            warnings += PlanWarning.ZoomClamped(preset.zoomRatio, applied)
        }
        val lensStops = caps.lensZoomStops
        if (caps.lenses.isNotEmpty() && !isNativeStop(applied, lensStops)) {
            val lens = LensMap.servingLens(applied, caps.lenses)
            if (lens != null) warnings += PlanWarning.CropZoom(applied, lens.zoomBase)
        }
        if (applied > DIGITAL_ZOOM_WARNING) {
            warnings += PlanWarning.ZoomMostlyDigital(applied)
        }
        return if (applied == preset.zoomRatio) preset else preset.copy(zoomRatio = applied)
    }

    /**
     * Which physical lens to lock. Photos only, never with a vendor extension. A FOLLOW_SETTING
     * preset with Ultra HDR first gives the lock up when the lens cannot save the camera's own
     * Ultra HDR, but only where the logical camera then serves the framing from that same sensor
     * ([LensMap.logicalCameraServes]: the 1x lens and wider). A longer lens always keeps its lock:
     * released, the S25 Ultra's logical camera served "3x" from a 1.4 MP crop of the main sensor
     * (IQ2), while the locked lens still gets Lumora's highlight gain map, so nothing is gained by
     * releasing it. A LOCK preset or Lens priority keeps every lock.
     */
    private fun resolveLens(
        preset: CameraPreset,
        caps: CameraCapabilities,
        context: PlanContext,
        ultraHdrPossible: Boolean,
        warnings: MutableList<PlanWarning>,
    ): PhysicalLens? {
        if (preset.mode != CaptureMode.PHOTO || preset.extension != ExtensionKind.NONE || caps.lenses.isEmpty()) return null
        if (context.closeUp) return null
        val wanted = when (preset.lens) {
            LensChoice.FOLLOW_SETTING -> !context.autoLensSwitching
            LensChoice.LOCK -> true
            LensChoice.AUTO -> false
        }
        // RAW is the sensor's own data: a DNG from the logical camera can come from whichever lens
        // it is using. Locking the lens of the chosen zoom makes the 0.6x, 3x and 5x DNGs really
        // come from those lenses, unless the preset asks for automatic lens switching.
        val rawFromLens = preset.photoFormat.includesRaw && preset.lens != LensChoice.AUTO
        if (!wanted && !rawFromLens) return null
        val lens = LensMap.lensAt(preset.zoomRatio, caps.lenses) ?: return null
        if (context.zooming && lens.id != context.heldLensId) return null
        if (!wanted) return lens.takeIf { it.supportsRaw }
        if (ultraHdrPossible && !lens.supportsUltraHdr) {
            // The zoom ratio is never changed here: releasing the lock only lets the logical camera
            // pick the sensor that serves the same framing with Ultra HDR.
            val keepLens = preset.lens == LensChoice.LOCK || ultraHdrPriority(preset, context) == UltraHdrPriority.LENS ||
                !LensMap.logicalCameraServes(lens)
            return if (keepLens) {
                warnings += PlanWarning.UltraHdrNotOnLens(lens.zoomBase)
                lens
            } else {
                warnings += PlanWarning.LensUnlockedForUltraHdr(lens.zoomBase)
                null
            }
        }
        return lens
    }

    /** The preset's own lens-vs-Ultra-HDR choice, or the global one. */
    fun ultraHdrPriority(preset: CameraPreset, context: PlanContext): UltraHdrPriority =
        preset.options.ultraHdrPriority ?: context.ultraHdrPriority

    private fun resolveFocus(
        preset: CameraPreset,
        caps: CameraCapabilities,
        lens: PhysicalLens?,
        warnings: MutableList<PlanWarning>,
    ): CameraPreset {
        val focus = preset.focus
        if (focus is FocusSetting.Auto) return preset
        val minFocus = lens?.minFocusDiopters?.takeIf { it > 0f } ?: caps.minFocusDistanceDiopters
        if (minFocus <= 0f) {
            warnings += PlanWarning.ManualFocusUnsupported
            return preset.copy(focus = FocusSetting.Auto)
        }
        return when (focus) {
            is FocusSetting.Manual -> {
                val clamped = focus.diopters.coerceIn(0f, minFocus)
                if (clamped == focus.diopters) preset else preset.copy(focus = FocusSetting.Manual(clamped))
            }
            FocusSetting.Hyperfocal -> {
                val serving = lens ?: LensMap.servingLens(preset.zoomRatio, caps.lenses)
                val diopters = hyperfocalDiopters(
                    focalMm = serving?.focalLengthMm ?: caps.focalLengthMm,
                    aperture = serving?.aperture ?: caps.aperture,
                    diagonalMm = serving?.sensorDiagonalMm ?: caps.sensorDiagonalMm,
                )
                if (diopters == null) {
                    warnings += PlanWarning.HyperfocalUnknown
                    preset.copy(focus = FocusSetting.Infinity)
                } else {
                    preset.copy(focus = FocusSetting.Manual(diopters.coerceIn(0f, minFocus)))
                }
            }
            else -> preset
        }
    }

    private fun resolveWhiteBalance(
        preset: CameraPreset,
        caps: CameraCapabilities,
        warnings: MutableList<PlanWarning>,
    ): CameraPreset {
        val wb = preset.whiteBalance
        if (wb is WhiteBalance.Kelvin) {
            if (caps.wbCalibration != null) return preset
            val near = ManualWhiteBalance.nearestPreset(wb.kelvin, caps.awbPresets)
            warnings += PlanWarning.KelvinUnavailable(wb.kelvin, near)
            return preset.copy(whiteBalance = near?.let { WhiteBalance.Preset(it) } ?: WhiteBalance.Auto)
        }
        val available = caps.awbPresets ?: return preset
        if (wb !is WhiteBalance.Preset || wb.illuminant in available) return preset
        val instead = closestWhiteBalance(wb.illuminant, available)
        warnings += PlanWarning.WhiteBalanceUnavailable(wb.illuminant, instead)
        return preset.copy(whiteBalance = instead?.let { WhiteBalance.Preset(it) } ?: WhiteBalance.Auto)
    }

    /** White-balance presets in the order a pro body lists them, warm light first. */
    private val WB_ORDER: List<WbIlluminant> = listOf(
        WbIlluminant.INCANDESCENT,
        WbIlluminant.WARM_FLUORESCENT,
        WbIlluminant.FLUORESCENT,
        WbIlluminant.DAYLIGHT,
        WbIlluminant.CLOUDY_DAYLIGHT,
        WbIlluminant.SHADE,
        WbIlluminant.TWILIGHT,
    )

    /**
     * The white-balance presets to offer: only those the camera lists in
     * CONTROL_AWB_AVAILABLE_MODES (all of them when that list couldn't be read).
     */
    fun whiteBalanceChoices(caps: CameraCapabilities?): List<WbIlluminant> {
        val available = caps?.awbPresets ?: return WB_ORDER
        return WB_ORDER.filter { it in available }
    }

    /**
     * The listed preset nearest in colour temperature: Shade (about 7500 K) falls back to Cloudy
     * (6500 K) and Warm fluorescent (about 3000 K) to Tungsten (2850 K). Twilight has no close
     * neighbour, so it goes to auto white balance.
     */
    fun closestWhiteBalance(wanted: WbIlluminant, available: Set<WbIlluminant>): WbIlluminant? {
        if (wanted in available) return wanted
        val neighbours = when (wanted) {
            WbIlluminant.SHADE -> listOf(WbIlluminant.CLOUDY_DAYLIGHT)
            WbIlluminant.CLOUDY_DAYLIGHT -> listOf(WbIlluminant.SHADE)
            WbIlluminant.WARM_FLUORESCENT -> listOf(WbIlluminant.INCANDESCENT)
            WbIlluminant.INCANDESCENT -> listOf(WbIlluminant.WARM_FLUORESCENT)
            WbIlluminant.FLUORESCENT, WbIlluminant.DAYLIGHT, WbIlluminant.TWILIGHT -> emptyList()
        }
        return neighbours.firstOrNull { it in available }
    }

    private fun resolveVideo(
        preset: CameraPreset,
        caps: CameraCapabilities,
        warnings: MutableList<PlanWarning>,
    ): CameraPreset {
        if (preset.mode != CaptureMode.VIDEO) return preset
        if (preset.video.fps > MAX_NORMAL_FPS && caps.highSpeedFps.isNotEmpty()) return resolveSlowMotion(preset, caps, warnings)
        val requested = preset.video.quality
        val quality = if (requested in caps.videoFps.keys) {
            requested
        } else {
            VideoQuality.entries
                .filter { it.ordinal < requested.ordinal && it in caps.videoFps.keys }
                .maxByOrNull { it.ordinal }
                ?: caps.videoFps.keys.maxByOrNull { it.ordinal }
                ?: requested
        }
        if (quality != requested) warnings += PlanWarning.VideoQualityFallback(requested, quality)

        val fpsAvailable = caps.videoFps[quality].orEmpty()
        val fps = resolveFps(preset.video.fps, fpsAvailable) ?: preset.video.fps
        if (fps != preset.video.fps) warnings += PlanWarning.FpsFallback(preset.video.fps, fps)
        return preset.copy(video = preset.video.copy(quality = quality, fps = fps))
    }

    /**
     * Slow motion: the requested quality if it has high-speed modes, else the best one that does;
     * the fps is the highest high-speed rate not above the request.
     */
    private fun resolveSlowMotion(preset: CameraPreset, caps: CameraCapabilities, warnings: MutableList<PlanWarning>): CameraPreset {
        val requested = preset.video.quality
        val quality = if (requested in caps.highSpeedFps.keys) {
            requested
        } else {
            caps.highSpeedFps.keys.maxByOrNull { it.ordinal } ?: requested
        }
        if (quality != requested) warnings += PlanWarning.VideoQualityFallback(requested, quality)
        val fps = resolveFps(preset.video.fps, caps.highSpeedFps[quality].orEmpty()) ?: preset.video.fps
        if (fps != preset.video.fps) warnings += PlanWarning.FpsFallback(preset.video.fps, fps)
        return preset.copy(video = preset.video.copy(quality = quality, fps = fps))
    }

    fun isSlowMotion(preset: CameraPreset, caps: CameraCapabilities): Boolean =
        preset.mode == CaptureMode.VIDEO && preset.video.fps > MAX_NORMAL_FPS &&
            caps.highSpeedFps[preset.video.quality]?.contains(preset.video.fps) == true

    /** High-speed sessions only take the basic 3A controls; manual sensor values, looks and HDR are dropped. */
    private fun simplifyForSlowMotion(preset: CameraPreset): CameraPreset = preset.copy(
        exposure = preset.exposure.copy(iso = null, shutterNanos = null),
        whiteBalance = if (preset.whiteBalance is WhiteBalance.Preset || preset.whiteBalance is WhiteBalance.Kelvin) WhiteBalance.Auto else preset.whiteBalance,
        focus = FocusSetting.Auto,
        options = preset.options.copy(hdrVideo = false),
    )

    private fun resolveHdrVideo(preset: CameraPreset, caps: CameraCapabilities, context: PlanContext, warnings: MutableList<PlanWarning>): Boolean {
        if (preset.mode != CaptureMode.VIDEO) return false
        val wanted = preset.options.hdrVideo ?: context.hdrVideo
        if (wanted && !caps.supportsHlgVideo) {
            warnings += PlanWarning.HdrVideoUnavailable
            return false
        }
        return wanted
    }

    private fun resolveStabilization(
        preset: CameraPreset,
        caps: CameraCapabilities,
        context: PlanContext,
        warnings: MutableList<PlanWarning>,
    ): VideoStabilization {
        if (preset.mode != CaptureMode.VIDEO) return VideoStabilization.OFF
        val wanted = preset.options.stabilization ?: context.stabilization
        val applied = when (wanted) {
            VideoStabilization.OFF -> VideoStabilization.OFF
            VideoStabilization.STANDARD -> if (caps.supportsVideoStabilization) VideoStabilization.STANDARD else VideoStabilization.OFF
            VideoStabilization.SUPER_STEADY -> when {
                caps.supportsPreviewStabilization -> VideoStabilization.SUPER_STEADY
                caps.supportsVideoStabilization -> VideoStabilization.STANDARD
                else -> VideoStabilization.OFF
            }
        }
        if (applied != wanted) warnings += PlanWarning.StabilizationUnavailable(wanted, applied)
        return applied
    }

    private fun resolveManual(
        preset: CameraPreset,
        limits: SensorLimits,
        metering: SceneMetering?,
        focalMm: Float,
        stabilised: Boolean,
        aperture: Float,
        warnings: MutableList<PlanWarning>,
    ): ManualExposure? {
        val exposure = preset.exposure
        if (!exposure.isManual) return null
        val isoRange = limits.iso
        val shutterRange = limits.exposure
        if (isoRange == null || shutterRange == null) {
            warnings += PlanWarning.ManualSensorUnsupported
            return null
        }
        // With AE off, EV compensation is ignored by the HAL, so apply it to the derived value.
        val evFactor = 2.0.pow(exposure.evThirds / 3.0)
        // Metering from another lens is corrected for the difference in aperture: (N_target / N_metered)².
        val apertureFactor = if (metering != null && metering.aperture > 0f && aperture > 0f) {
            (aperture.toDouble() / metering.aperture).pow(2)
        } else {
            1.0
        }
        val targetProduct: Double? = metering?.let { it.iso.toDouble() * it.shutterNanos * evFactor * apertureFactor }

        val requestedIso = exposure.iso
        val requestedShutter = exposure.shutterNanos
        val result: ManualExposure = when {
            requestedIso != null && requestedShutter != null -> {
                val iso = requestedIso.coerceIn(isoRange)
                val shutter = requestedShutter.coerceIn(shutterRange)
                if (iso != requestedIso) warnings += PlanWarning.ManualValueClamped(ManualParameter.ISO)
                if (shutter != requestedShutter) warnings += PlanWarning.ManualValueClamped(ManualParameter.SHUTTER)
                ManualExposure(iso, shutter)
            }
            requestedIso != null -> if (targetProduct == null) {
                val iso = requestedIso.coerceIn(isoRange)
                if (iso != requestedIso) warnings += PlanWarning.ManualValueClamped(ManualParameter.ISO)
                ManualExposure(iso, defaultShutter(preset, focalMm, stabilised).coerceIn(shutterRange))
            } else {
                val adapted = adaptIsoPriority(requestedIso, targetProduct, preset, focalMm, stabilised, isoRange, shutterRange)
                if (adapted.iso != requestedIso) warnings += PlanWarning.IsoAdapted(requestedIso, adapted.iso)
                adapted
            }
            requestedShutter != null -> if (targetProduct == null) {
                val shutter = requestedShutter.coerceIn(shutterRange)
                if (shutter != requestedShutter) warnings += PlanWarning.ManualValueClamped(ManualParameter.SHUTTER)
                ManualExposure(FALLBACK_ISO.coerceIn(isoRange), shutter)
            } else {
                val adapted = if (preset.mode == CaptureMode.VIDEO) {
                    adaptVideoShutter(requestedShutter, targetProduct, preset.video.fps, isoRange, shutterRange)
                } else {
                    adaptShutterPriority(requestedShutter, targetProduct, preset, focalMm, stabilised, isoRange, shutterRange)
                }
                if (adapted.shutterNanos != requestedShutter) {
                    warnings += PlanWarning.ShutterAdapted(requestedShutter, adapted.shutterNanos)
                }
                adapted
            }
            else -> return null
        }
        if (targetProduct != null) {
            val error = stopsBetween(targetProduct, result.iso.toDouble() * result.shutterNanos)
            when {
                error >= EXPOSURE_WARNING_STOPS -> warnings += PlanWarning.Underexposed(error)
                error <= -EXPOSURE_WARNING_STOPS -> warnings += PlanWarning.Overexposed(-error)
            }
        }
        return result
    }

    /**
     * Shutter priority with metering (photos). In good light the requested speed is kept and ISO
     * follows. When ISO would pass [ADAPTIVE_ISO_CEILING], the shutter slows by at most two stops
     * and never past the faster of the subject and handheld limits. When the scene is so bright
     * that even the lowest ISO overexposes, the shutter speeds up instead.
     */
    private fun adaptShutterPriority(
        requested: Long,
        product: Double,
        preset: CameraPreset,
        focalMm: Float,
        stabilised: Boolean,
        isoRange: IntRange,
        shutterRange: LongRange,
    ): ManualExposure {
        val start = requested.coerceIn(shutterRange)
        val isoAtStart = product / start
        val ceiling = minOf(ADAPTIVE_ISO_CEILING, isoRange.last)
        val shutter = when {
            isoAtStart < isoRange.first -> (product / isoRange.first).roundToLong().coerceIn(shutterRange.first, start)
            isoAtStart > ceiling -> {
                var slowest = start * ADAPTIVE_MAX_SLOWDOWN
                subjectLimit(preset.subject)?.let { slowest = minOf(slowest, it) }
                if (!preset.onTripod) slowest = minOf(slowest, handheldLimit(focalMm, preset.subject, stabilised))
                val wanted = (product / ceiling).roundToLong()
                wanted.coerceIn(start, maxOf(start, slowest)).coerceIn(shutterRange)
            }
            else -> start
        }
        val iso = (product / shutter).roundToLong().toInt().coerceIn(isoRange)
        return ManualExposure(iso, shutter)
    }

    /**
     * Shutter priority for video: the shutter keeps its motion look (180° rule), so bright light
     * is never fixed by a faster shutter (an ND filter is needed instead, reported as
     * [PlanWarning.Overexposed]). In the dark, past the ISO ceiling, the shutter may open up to
     * the whole frame time (1/fps, a 360° shutter) and no further.
     */
    private fun adaptVideoShutter(
        requested: Long,
        product: Double,
        fps: Int,
        isoRange: IntRange,
        shutterRange: LongRange,
    ): ManualExposure {
        val start = requested.coerceIn(shutterRange)
        val ceiling = minOf(ADAPTIVE_ISO_CEILING, isoRange.last)
        val frameTime = (NANOS_PER_SECOND / fps.coerceAtLeast(1)).roundToLong()
        val shutter = if (product / start > ceiling) {
            (product / ceiling).roundToLong().coerceIn(start, maxOf(start, frameTime)).coerceIn(shutterRange)
        } else {
            start
        }
        val iso = (product / shutter).roundToLong().toInt().coerceIn(isoRange)
        return ManualExposure(iso, shutter)
    }

    /**
     * ISO priority with metering. The requested ISO is a floor: when the shutter it needs would be
     * longer than the sensor allows, or (handheld) than the handheld limit, ISO rises to keep the
     * exposure, up to the sensor's maximum (handheld: up to [ADAPTIVE_ISO_CEILING]).
     */
    private fun adaptIsoPriority(
        requested: Int,
        product: Double,
        preset: CameraPreset,
        focalMm: Float,
        stabilised: Boolean,
        isoRange: IntRange,
        shutterRange: LongRange,
    ): ManualExposure {
        val baseIso = requested.coerceIn(isoRange)
        val wantedShutter = (product / baseIso).roundToLong()
        val limit = if (preset.onTripod) shutterRange.last else minOf(shutterRange.last, handheldLimit(focalMm, preset.subject, stabilised))
        if (wantedShutter <= limit) return ManualExposure(baseIso, wantedShutter.coerceIn(shutterRange))
        val isoCap = if (preset.onTripod) isoRange.last else maxOf(baseIso, minOf(ADAPTIVE_ISO_CEILING, isoRange.last))
        val iso = (product / limit).roundToLong().toInt().coerceIn(baseIso, isoCap)
        return ManualExposure(iso, (product / iso).roundToLong().coerceIn(shutterRange.first, limit))
    }

    /** Handheld limit, two stops longer for static subjects when the lens's OIS is reported on. */
    private fun handheldLimit(focalMm: Float, subject: SubjectHint, stabilised: Boolean): Long {
        val base = handheldMinShutterNanos(focalMm)
        return if (stabilised && subject == SubjectHint.STATIC) base * OIS_STATIC_ALLOWANCE else base
    }

    private fun subjectLimit(subject: SubjectHint): Long? = when (subject) {
        SubjectHint.MOTION -> ADAPTIVE_MOTION_LIMIT_NANOS
        SubjectHint.PEOPLE -> PEOPLE_MIN_SHUTTER_NANOS
        SubjectHint.GENERAL, SubjectHint.STATIC -> null
    }

    /** Default shutter for ISO priority without metering: the faster of the subject and handheld rules. */
    private fun defaultShutter(preset: CameraPreset, focalMm: Float, stabilised: Boolean): Long {
        val handheld = handheldLimit(focalMm, preset.subject, stabilised)
        return when (preset.subject) {
            SubjectHint.PEOPLE -> minOf(handheld, PEOPLE_MIN_SHUTTER_NANOS)
            SubjectHint.MOTION -> minOf(handheld, MOTION_MIN_SHUTTER_NANOS)
            SubjectHint.GENERAL, SubjectHint.STATIC -> handheld
        }
    }

    private fun checkShutterRules(
        shutterNanos: Long,
        preset: CameraPreset,
        focalMm: Float,
        stabilised: Boolean,
        warnings: MutableList<PlanWarning>,
    ) {
        if (!preset.onTripod) {
            val handheld = handheldLimit(focalMm, preset.subject, stabilised)
            if (shutterNanos > handheld) warnings += PlanWarning.ShutterTooSlowHandheld(shutterNanos, handheld)
        }
        if (preset.subject == SubjectHint.PEOPLE && shutterNanos > PEOPLE_MIN_SHUTTER_NANOS) {
            warnings += PlanWarning.ShutterTooSlowForPeople(shutterNanos, PEOPLE_MIN_SHUTTER_NANOS)
        }
    }
}
