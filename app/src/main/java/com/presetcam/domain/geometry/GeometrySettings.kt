package com.presetcam.domain.geometry

import kotlin.math.abs
import kotlinx.serialization.Serializable

/** The crop shapes offered in the crop tool, Lightroom and iPhone style. */
@Serializable
enum class AspectPreset(val label: String, val ratioW: Int, val ratioH: Int) {
    FREE("Free", 0, 0),
    ORIGINAL("Original", 0, 0),
    SQUARE("1:1", 1, 1),
    R4_5("4:5", 4, 5),
    R5_7("5:7", 5, 7),
    R3_4("3:4", 3, 4),
    R2_3("2:3", 2, 3),
    R3_2("3:2", 3, 2),
    R4_3("4:3", 4, 3),
    R7_5("7:5", 7, 5),
    R5_4("5:4", 5, 4),
    R16_9("16:9", 16, 9),
    R9_16("9:16", 9, 16),
    R16_10("16:10", 16, 10),
    R191_100("1.91:1", 191, 100),
    R239_100("2.39:1", 239, 100),
    R65_24("65:24", 65, 24),
    ;

    /** Width over height for this preset, or null for [FREE]. [ORIGINAL] needs the frame size. */
    fun ratio(frameW: Double, frameH: Double): Double? = when (this) {
        FREE -> null
        ORIGINAL -> frameW / frameH
        else -> ratioW.toDouble() / ratioH
    }

    /** The same shape turned on its side (4:5 ↔ 5:4); presets without a twin stay as they are. */
    fun swapped(): AspectPreset = entries.firstOrNull { it.ratioW == ratioH && it.ratioH == ratioW && it.ratioW != it.ratioH } ?: this

    companion object {
        /** The presets the crop tool lists, landscape and portrait twins together. */
        val MENU: List<AspectPreset> = listOf(FREE, ORIGINAL, SQUARE, R4_5, R3_4, R2_3, R5_7, R9_16, R16_9, R3_2, R4_3, R16_10, R191_100, R239_100, R65_24)
    }
}

/** How Upright levelled and squared the photo (Lightroom's buttons). */
@Serializable
enum class UprightMode(val label: String) {
    OFF("Off"),
    AUTO("Auto"),
    LEVEL("Level"),
    VERTICAL("Vertical"),
    FULL("Full"),
    GUIDED("Guided"),
}

/** A line the user drew on the photo for Guided Upright, in normalised source coordinates (0..1). */
@Serializable
data class GuideLine(val x1: Float, val y1: Float, val x2: Float, val y2: Float)

/** Normalised crop rectangle in the transformed frame: 0..1 on each axis. */
@Serializable
data class CropRect(val left: Float = 0f, val top: Float = 0f, val right: Float = 1f, val bottom: Float = 1f) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val isFull: Boolean get() = abs(left) < EPS && abs(top) < EPS && abs(right - 1f) < EPS && abs(bottom - 1f) < EPS

    fun toPixels(frameW: Double, frameH: Double) = RectD(left * frameW, top * frameH, right * frameW, bottom * frameH)

    companion object {
        val FULL = CropRect()
        private const val EPS = 1e-5f

        fun fromPixels(r: RectD, frameW: Double, frameH: Double) = CropRect(
            (r.left / frameW).toFloat(), (r.top / frameH).toFloat(), (r.right / frameW).toFloat(), (r.bottom / frameH).toFloat(),
        )
    }
}

/**
 * Lens corrections for one photo. Amounts follow Lightroom: profile amounts are percentages of
 * the profile's correction (100 = as measured, 0..200), manual sliders are −100..100.
 */
@Serializable
data class LensCorrection(
    /** Apply the lens profile (distortion, vignetting, colour fringes) when one is known. */
    val profileEnabled: Boolean = false,
    /** Which profile, by [LensProfile.id]; null picks the best match for the photo automatically. */
    val profileId: String? = null,
    val profileDistortion: Float = 100f,
    val profileVignetting: Float = 100f,
    /** Remove lateral chromatic aberration (red and blue fringes toward the corners). */
    val removeChromaticAberration: Boolean = false,
    /** Manual barrel (+) or pincushion (−) correction, −100..100. */
    val manualDistortion: Float = 0f,
    /** Manual corner brightening (+) or darkening (−), −100..100. */
    val manualVignetting: Float = 0f,
    /** Where the manual vignette correction starts, 0..100 (50 is Lightroom's default). */
    val manualVignettingMidpoint: Float = 50f,
    /** Manual lateral fringe fix: red/cyan and blue/yellow channel scale, −100..100. */
    val manualRedCyan: Float = 0f,
    val manualBlueYellow: Float = 0f,
) {
    val isDefault: Boolean get() = this == NONE

    fun clamped() = copy(
        profileDistortion = profileDistortion.coerceIn(0f, 200f),
        profileVignetting = profileVignetting.coerceIn(0f, 200f),
        manualDistortion = manualDistortion.coerceIn(-100f, 100f),
        manualVignetting = manualVignetting.coerceIn(-100f, 100f),
        manualVignettingMidpoint = manualVignettingMidpoint.coerceIn(0f, 100f),
        manualRedCyan = manualRedCyan.coerceIn(-100f, 100f),
        manualBlueYellow = manualBlueYellow.coerceIn(-100f, 100f),
    )

    companion object {
        val NONE = LensCorrection()
    }
}

/**
 * Every geometric edit of one photo, applied in this order: lens correction (in the sensor's own
 * frame), quarter turns and flips, Upright plus the perspective sliders and straighten (one
 * virtual camera rotation), the Transform scale/aspect/offset, and last the crop.
 *
 * Kept small and serialisable so it can live in the photo's edit state and history.
 */
@Serializable
data class GeometrySettings(
    /** Clockwise quarter turns, 0..3. */
    val quarterTurns: Int = 0,
    /** Mirror left-right / top-bottom, applied after the quarter turns. */
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    /** Straighten angle in degrees, −45..45; positive turns the picture clockwise. */
    val straighten: Float = 0f,
    /** Lightroom Transform sliders, −100..100. */
    val vertical: Float = 0f,
    val horizontal: Float = 0f,
    /** Small extra roll in degrees, −10..10 (Lightroom "Rotate"). */
    val rotate: Float = 0f,
    /** Stretch: positive makes the picture wider, −100..100. */
    val aspect: Float = 0f,
    /** Zoom in percent, 50..150. */
    val scale: Float = 100f,
    /** Shift in percent of the frame, −100..100. */
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val upright: UprightMode = UprightMode.OFF,
    /** The camera rotation Upright found, in degrees, kept so the photo opens the same way again. */
    val uprightPitch: Float = 0f,
    val uprightYaw: Float = 0f,
    val uprightRoll: Float = 0f,
    val guides: List<GuideLine> = emptyList(),
    /** 35 mm equivalent focal length of the photo (from EXIF); null uses [DEFAULT_FOCAL_35MM]. */
    val focal35mm: Float? = null,
    val crop: CropRect = CropRect.FULL,
    val aspectPreset: AspectPreset = AspectPreset.FREE,
    /** Keep the crop inside the picture so no empty corners show (Lightroom "Constrain crop"). */
    val constrainCrop: Boolean = true,
    val lens: LensCorrection = LensCorrection.NONE,
) {
    val isDefault: Boolean get() = this == NONE

    /** True when the picture needs warping (anything beyond quarter turns, flips and the crop). */
    val needsWarp: Boolean
        get() = straighten != 0f || vertical != 0f || horizontal != 0f || rotate != 0f || aspect != 0f ||
            scale != 100f || offsetX != 0f || offsetY != 0f || hasUpright || lensActive

    val hasUpright: Boolean get() = upright != UprightMode.OFF && (uprightPitch != 0f || uprightYaw != 0f || uprightRoll != 0f)

    val lensActive: Boolean
        get() = lens.profileEnabled || lens.manualDistortion != 0f || lens.manualVignetting != 0f ||
            lens.manualRedCyan != 0f || lens.manualBlueYellow != 0f

    /** Every value inside its slider range, quarter turns folded into 0..3. */
    fun clamped(): GeometrySettings = copy(
        quarterTurns = Math.floorMod(quarterTurns, 4),
        straighten = straighten.coerceIn(-45f, 45f),
        vertical = vertical.coerceIn(-100f, 100f),
        horizontal = horizontal.coerceIn(-100f, 100f),
        rotate = rotate.coerceIn(-10f, 10f),
        aspect = aspect.coerceIn(-100f, 100f),
        scale = scale.coerceIn(50f, 150f),
        offsetX = offsetX.coerceIn(-100f, 100f),
        offsetY = offsetY.coerceIn(-100f, 100f),
        uprightPitch = uprightPitch.coerceIn(-MAX_UPRIGHT_DEG, MAX_UPRIGHT_DEG),
        uprightYaw = uprightYaw.coerceIn(-MAX_UPRIGHT_DEG, MAX_UPRIGHT_DEG),
        uprightRoll = uprightRoll.coerceIn(-45f, 45f),
        focal35mm = focal35mm?.coerceIn(8f, 1200f),
        crop = CropRect(
            crop.left.coerceIn(0f, 1f), crop.top.coerceIn(0f, 1f),
            crop.right.coerceIn(0f, 1f), crop.bottom.coerceIn(0f, 1f),
        ).let { if (it.width <= 0f || it.height <= 0f) CropRect.FULL else it },
        lens = lens.clamped(),
    )

    /** Rotate the photo a quarter turn; the crop turns with it and the aspect preset flips. */
    fun rotatedClockwise(): GeometrySettings = copy(
        quarterTurns = Math.floorMod(quarterTurns + 1, 4),
        crop = CropRect(1f - crop.bottom, crop.left, 1f - crop.top, crop.right),
        aspectPreset = aspectPreset.swapped(),
    )

    fun rotatedCounterClockwise(): GeometrySettings = copy(
        quarterTurns = Math.floorMod(quarterTurns - 1, 4),
        crop = CropRect(crop.top, 1f - crop.right, crop.bottom, 1f - crop.left),
        aspectPreset = aspectPreset.swapped(),
    )

    /** Mirror left-right; the crop mirrors too, and straighten/rotate change sign so the picture stays level. */
    fun flippedHorizontally(): GeometrySettings = copy(
        flipHorizontal = !flipHorizontal,
        crop = CropRect(1f - crop.right, crop.top, 1f - crop.left, crop.bottom),
        straighten = -straighten, rotate = -rotate, horizontal = -horizontal, offsetX = -offsetX,
        uprightYaw = -uprightYaw, uprightRoll = -uprightRoll,
    )

    fun flippedVertically(): GeometrySettings = copy(
        flipVertical = !flipVertical,
        crop = CropRect(crop.left, 1f - crop.bottom, crop.right, 1f - crop.top),
        straighten = -straighten, rotate = -rotate, vertical = -vertical, offsetY = -offsetY,
        uprightPitch = -uprightPitch, uprightRoll = -uprightRoll,
    )

    /** Back to the photo as shot, keeping only the lens correction (Lightroom's Reset keeps profiles too). */
    fun resetTransform(): GeometrySettings = NONE.copy(lens = lens, focal35mm = focal35mm)

    companion object {
        val NONE = GeometrySettings()

        /** A phone main camera is about 23–26 mm; Lightroom assumes similar when EXIF has none. */
        const val DEFAULT_FOCAL_35MM = 26f
        const val MAX_UPRIGHT_DEG = 40f

        /** Degrees of virtual camera tilt at a perspective slider's end (±100). */
        const val PERSPECTIVE_SLIDER_DEG = 30.0
    }
}
