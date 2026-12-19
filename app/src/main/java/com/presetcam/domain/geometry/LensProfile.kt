package com.presetcam.domain.geometry

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Where a lens profile came from; shown in the Lens panel so the user knows what they apply. */
@Serializable
enum class LensProfileSource(val label: String) {
    /** The phone's own factory calibration (Camera2 LENS_INTRINSIC_CALIBRATION + LENS_DISTORTION). */
    DEVICE_CALIBRATION("Phone calibration"),
    /** The WarpRectilinear / FixVignetteRadial opcodes a DNG carries. */
    DNG_OPCODES("From the RAW file"),
    /** An Adobe Lens Profile (.lcp) file the user imported. */
    LCP_IMPORT("Imported profile"),
    /** Measured or typed by the user. */
    USER("Custom"),
}

/** How lens coordinates are normalised before the polynomial. */
@Serializable
enum class LensNormalization {
    /** Divide by the focal length in pixels (Camera2, OpenCV, Adobe LCP). */
    FOCAL,
    /** Divide by the distance from the centre to the farthest corner (DNG WarpRectilinear). */
    CORNER,
}

/**
 * One calibrated state of a lens (one focal length / focus distance). All pixel values are in
 * the reference frame [LensProfile.referenceWidth] × [LensProfile.referenceHeight].
 *
 * Distortion maps an ideal (corrected) point to where the lens actually put it:
 * with x, y the normalised ideal coordinates and r² = x² + y²,
 * x_d = x·(k0 + k1 r² + k2 r⁴ + k3 r⁶) + 2 p1 x y + p2 (r² + 2x²), and the same for y with p1, p2 swapped.
 * This is the Camera2 LENS_DISTORTION model (k0 = 1) and the DNG WarpRectilinear model.
 *
 * Vignetting is the brightness the lens lets through: V(r) = 1 + v1 r² + v2 r⁴ + v3 r⁶, the
 * Adobe LCP model; the correction divides by it.
 *
 * Lateral chromatic aberration is a radial magnification of red and blue against green:
 * the red channel is sampled at c + (p − c)·[caRedScale] (and blue with [caBlueScale]).
 */
@Serializable
data class LensCalibration(
    val focalMm: Float = 0f,
    /** Focus distance in metres; 0 means unknown or infinity. */
    val focusDistanceM: Float = 0f,
    /** f-number this calibration was measured at; 0 means any (vignetting depends on it most). */
    val aperture: Float = 0f,
    val normalization: LensNormalization = LensNormalization.FOCAL,
    /** Focal lengths and optical centre in reference pixels (only fx/fy matter for [LensNormalization.FOCAL]). */
    val fx: Double,
    val fy: Double,
    val cx: Double,
    val cy: Double,
    val k0: Double = 1.0,
    val k1: Double = 0.0,
    val k2: Double = 0.0,
    val k3: Double = 0.0,
    val p1: Double = 0.0,
    val p2: Double = 0.0,
    val v1: Double = 0.0,
    val v2: Double = 0.0,
    val v3: Double = 0.0,
    val caRedScale: Double = 1.0,
    val caBlueScale: Double = 1.0,
) {
    val hasDistortion: Boolean get() = k0 != 1.0 || k1 != 0.0 || k2 != 0.0 || k3 != 0.0 || p1 != 0.0 || p2 != 0.0
    val hasVignetting: Boolean get() = v1 != 0.0 || v2 != 0.0 || v3 != 0.0
    val hasChromaticAberration: Boolean get() = caRedScale != 1.0 || caBlueScale != 1.0

    /** Linear blend of two calibrations (for focal lengths between two measured ones). */
    fun lerp(o: LensCalibration, t: Double): LensCalibration {
        fun l(a: Double, b: Double) = a + (b - a) * t
        return LensCalibration(
            focalMm = (focalMm + (o.focalMm - focalMm) * t).toFloat(),
            focusDistanceM = (focusDistanceM + (o.focusDistanceM - focusDistanceM) * t).toFloat(),
            aperture = (aperture + (o.aperture - aperture) * t).toFloat(),
            normalization = normalization,
            fx = l(fx, o.fx), fy = l(fy, o.fy), cx = l(cx, o.cx), cy = l(cy, o.cy),
            k0 = l(k0, o.k0), k1 = l(k1, o.k1), k2 = l(k2, o.k2), k3 = l(k3, o.k3), p1 = l(p1, o.p1), p2 = l(p2, o.p2),
            v1 = l(v1, o.v1), v2 = l(v2, o.v2), v3 = l(v3, o.v3),
            caRedScale = l(caRedScale, o.caRedScale), caBlueScale = l(caBlueScale, o.caBlueScale),
        )
    }
}

/**
 * A lens profile: one or more [LensCalibration]s for a camera/lens pair, stored as JSON beside
 * the presets. Nothing is bundled: profiles come from the phone's own calibration, from RAW
 * files, or from .lcp files the user imports.
 */
@Serializable
data class LensProfile(
    val id: String,
    val name: String,
    val cameraMake: String = "",
    val cameraModel: String = "",
    val lensModel: String = "",
    val source: LensProfileSource = LensProfileSource.USER,
    /** The image size the calibration pixels refer to (the sensor's active array for phone profiles). */
    val referenceWidth: Int,
    val referenceHeight: Int,
    val calibrations: List<LensCalibration>,
    /** True when the camera's own JPEGs already have this distortion removed (most phones do). */
    val jpegAlreadyCorrected: Boolean = false,
    val formatVersion: Int = FORMAT_VERSION,
) {
    init {
        require(calibrations.isNotEmpty()) { "A lens profile needs at least one calibration" }
        require(referenceWidth > 0 && referenceHeight > 0) { "Reference size must be positive" }
    }

    /**
     * The calibration for [focalMm], interpolated between the two nearest measured focal lengths;
     * at each of those the entry nearest [focusDistanceM] and then [aperture] is used.
     */
    fun calibrationFor(focalMm: Float?, focusDistanceM: Float? = null, aperture: Float? = null): LensCalibration {
        val focals = calibrations.map { it.focalMm }.distinct().sorted()
        fun at(f: Float) = pick(f, focusDistanceM, aperture)
        if (focals.size == 1 || focalMm == null || focalMm <= 0f) return at(focals.first())
        if (focalMm <= focals.first()) return at(focals.first())
        if (focalMm >= focals.last()) return at(focals.last())
        val hi = focals.first { it >= focalMm }
        val lo = focals.last { it <= focalMm }
        if (hi == lo) return at(lo)
        val t = ((focalMm - lo) / (hi - lo)).toDouble()
        return at(lo).lerp(at(hi), t)
    }

    private fun pick(focal: Float, focus: Float?, aperture: Float?): LensCalibration {
        var set = calibrations.filter { it.focalMm == focal }
        if (set.size > 1) {
            // Compare focus in dioptres (1 / metres), so 100 m and infinity count as near each other.
            // Unknown focus means infinity, where most photos are focused.
            fun dioptre(d: Float?) = if (d == null || d <= 0f) 0.0 else 1.0 / d
            val want = dioptre(focus)
            val best = set.minOf { abs(dioptre(it.focusDistanceM) - want) }
            set = set.filter { abs(dioptre(it.focusDistanceM) - want) == best }
        }
        if (set.size > 1) {
            // Unknown aperture: f/5.6, a typical middle stop.
            val want = aperture?.takeIf { it > 0f } ?: 5.6f
            set = listOf(set.minBy { abs((if (it.aperture <= 0f) want else it.aperture) - want) })
        }
        return set.first()
    }

    fun toJson(): String = JSON.encodeToString(serializer(), this)

    companion object {
        const val FORMAT_VERSION = 1
        private val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = false; prettyPrint = true }

        fun fromJson(text: String): LensProfile = JSON.decodeFromString(serializer(), text)

        /**
         * A profile from the phone's own calibration: Camera2's LENS_INTRINSIC_CALIBRATION
         * [fx, fy, cx, cy, s] and LENS_DISTORTION [k1, k2, k3, p1, p2], both in pixels of the
         * active array ([activeWidth] × [activeHeight]). Returns null when the phone reports no
         * distortion at all (nothing to correct).
         */
        fun fromCamera2(
            id: String,
            name: String,
            intrinsics: FloatArray,
            distortion: FloatArray,
            activeWidth: Int,
            activeHeight: Int,
            focalMm: Float,
            cameraMake: String = "",
            cameraModel: String = "",
            jpegAlreadyCorrected: Boolean = true,
        ): LensProfile? {
            if (intrinsics.size < 4 || distortion.size < 5) return null
            if (distortion.all { it == 0f }) return null
            val fx = intrinsics[0].toDouble()
            val fy = intrinsics[1].toDouble()
            if (fx <= 0 || fy <= 0) return null
            return LensProfile(
                id = id, name = name, cameraMake = cameraMake, cameraModel = cameraModel,
                source = LensProfileSource.DEVICE_CALIBRATION,
                referenceWidth = activeWidth, referenceHeight = activeHeight,
                calibrations = listOf(
                    LensCalibration(
                        focalMm = focalMm, fx = fx, fy = fy, cx = intrinsics[2].toDouble(), cy = intrinsics[3].toDouble(),
                        k1 = distortion[0].toDouble(), k2 = distortion[1].toDouble(), k3 = distortion[2].toDouble(),
                        p1 = distortion[3].toDouble(), p2 = distortion[4].toDouble(),
                    ),
                ),
                jpegAlreadyCorrected = jpegAlreadyCorrected,
            )
        }

        /**
         * A profile from a DNG's WarpRectilinear opcode (one plane): [kr] = kr0..kr3, [kt] = kt0, kt1,
         * centre as fractions of the image (cx, cy in 0..1), and optional FixVignetteRadial k0..k4
         * with its own centre. DNG normalises by the distance from the centre to the farthest corner.
         */
        fun fromDngOpcodes(
            id: String,
            name: String,
            width: Int,
            height: Int,
            kr: DoubleArray,
            kt: DoubleArray,
            centerX: Double,
            centerY: Double,
            vignetteK: DoubleArray? = null,
        ): LensProfile {
            require(kr.size >= 4 && kt.size >= 2) { "WarpRectilinear needs kr0..kr3 and kt0..kt1" }
            val cx = centerX * width
            val cy = centerY * height
            val mx = max(cx, width - cx)
            val my = max(cy, height - cy)
            val rMax = sqrt(mx * mx + my * my)
            // FixVignetteRadial is a gain g(r) = 1 + k0 r² + k1 r⁴ + … that brightens; our V(r)
            // is what the lens let through, so V ≈ 1/g. Fit the first three terms of 1/g.
            var v1 = 0.0
            var v2 = 0.0
            var v3 = 0.0
            if (vignetteK != null && vignetteK.isNotEmpty()) {
                val g = DoubleArray(5) { vignetteK.getOrElse(it) { 0.0 } }
                v1 = -g[0]
                v2 = g[0] * g[0] - g[1]
                v3 = -g[0] * g[0] * g[0] + 2 * g[0] * g[1] - g[2]
            }
            return LensProfile(
                id = id, name = name, source = LensProfileSource.DNG_OPCODES,
                referenceWidth = width, referenceHeight = height,
                calibrations = listOf(
                    LensCalibration(
                        normalization = LensNormalization.CORNER, fx = rMax, fy = rMax, cx = cx, cy = cy,
                        k0 = kr[0], k1 = kr[1], k2 = kr[2], k3 = kr[3], p1 = kt[0], p2 = kt[1],
                        v1 = v1, v2 = v2, v3 = v3,
                    ),
                ),
            )
        }
    }
}

/**
 * The lens model for one photo: a calibration scaled to the photo's size, plus the user's
 * amounts and manual sliders. All coordinates are pixels of the photo as stored (sensor frame,
 * before quarter turns).
 */
class LensModel private constructor(
    private val width: Int,
    private val height: Int,
    private val cal: LensCalibration?,
    /** Calibration pixels → photo pixels: p_photo = p_ref · scale + offset. */
    private val refScale: Double,
    private val refOffX: Double,
    private val refOffY: Double,
    private val distortionAmount: Double,
    private val vignetteAmount: Double,
    private val caEnabled: Boolean,
    private val manualK1: Double,
    private val manualVignette: Double,
    private val manualMidpoint: Double,
    private val manualCaRed: Double,
    private val manualCaBlue: Double,
) {
    private val hasProfileWarp = cal != null && cal.hasDistortion && distortionAmount != 0.0
    private val halfDiag = sqrt(width * width + height * height.toDouble()) / 2

    /** Optical centre in photo pixels. */
    val centerX: Double = if (cal != null) cal.cx * refScale + refOffX else width / 2.0
    val centerY: Double = if (cal != null) cal.cy * refScale + refOffY else height / 2.0
    private val sx = if (cal != null) cal.fx * refScale else halfDiag
    private val sy = if (cal != null) cal.fy * refScale else halfDiag

    val isIdentity: Boolean
        get() = !hasProfileWarp && manualK1 == 0.0 && !hasVignetteCorrection && redScale == 1.0 && blueScale == 1.0

    val hasWarp: Boolean get() = hasProfileWarp || manualK1 != 0.0
    val hasVignetteCorrection: Boolean
        get() = (cal != null && cal.hasVignetting && vignetteAmount != 0.0) || manualVignette != 0.0

    /** Red and blue sampling scales about the optical centre (1 = no change). */
    val redScale: Double = (if (caEnabled && cal != null) cal.caRedScale else 1.0) * (1 + manualCaRed)
    val blueScale: Double = (if (caEnabled && cal != null) cal.caBlueScale else 1.0) * (1 + manualCaBlue)

    /** Flat parameters for the GPU shader (see [GeometryShaders]). */
    internal fun params(): LensParams {
        val c = cal
        return LensParams(
            centerX = centerX, centerY = centerY, scaleX = sx, scaleY = sy,
            k0 = c?.k0 ?: 1.0, k1 = c?.k1 ?: 0.0, k2 = c?.k2 ?: 0.0, k3 = c?.k3 ?: 0.0, p1 = c?.p1 ?: 0.0, p2 = c?.p2 ?: 0.0,
            distortionAmount = if (hasProfileWarp) distortionAmount else 0.0,
            manualK1 = manualK1, width = width, height = height, halfDiag = halfDiag,
            redScale = redScale, blueScale = blueScale,
            v1 = c?.v1 ?: 0.0, v2 = c?.v2 ?: 0.0, v3 = c?.v3 ?: 0.0,
            vignetteAmount = if (c != null && c.hasVignetting) vignetteAmount else 0.0,
            manualVignette = manualVignette, manualMidpoint = manualMidpoint,
        )
    }

    /**
     * Where the lens put the ideal (corrected) point [ux], [uy]: the source pixel a corrected
     * output pixel reads from. Cheap; this direction is what rendering needs.
     */
    fun distort(ux: Double, uy: Double): Vec2 {
        var x = ux
        var y = uy
        if (hasProfileWarp) {
            val c = cal!!
            val nx = (x - centerX) / sx
            val ny = (y - centerY) / sy
            val r2 = nx * nx + ny * ny
            val radial = c.k0 + r2 * (c.k1 + r2 * (c.k2 + r2 * c.k3))
            val dx = nx * radial + 2 * c.p1 * nx * ny + c.p2 * (r2 + 2 * nx * nx)
            val dy = ny * radial + c.p1 * (r2 + 2 * ny * ny) + 2 * c.p2 * nx * ny
            // Blend the measured correction with "no correction" by the amount (0..2).
            val a = distortionAmount
            x = centerX + (nx + (dx - nx) * a) * sx
            y = centerY + (ny + (dy - ny) * a) * sy
        }
        if (manualK1 != 0.0) {
            val mx = (x - width / 2.0) / halfDiag
            val my = (y - height / 2.0) / halfDiag
            val f = 1 + manualK1 * (mx * mx + my * my)
            x = width / 2.0 + mx * f * halfDiag
            y = height / 2.0 + my * f * halfDiag
        }
        return Vec2(x, y)
    }

    /**
     * The inverse of [distort]: where a source pixel ends up after correction. Used to move
     * points (faces, masks, guide lines) into the corrected picture. Newton iterations.
     */
    fun undistort(dx: Double, dy: Double): Vec2 {
        if (!hasWarp) return Vec2(dx, dy)
        var u = Vec2(dx, dy)
        val h = 0.5
        repeat(25) {
            val f = distort(u.x, u.y)
            val ex = f.x - dx
            val ey = f.y - dy
            if (ex * ex + ey * ey < 1e-10) return u
            val fxp = distort(u.x + h, u.y)
            val fyp = distort(u.x, u.y + h)
            val j00 = (fxp.x - f.x) / h
            val j10 = (fxp.y - f.y) / h
            val j01 = (fyp.x - f.x) / h
            val j11 = (fyp.y - f.y) / h
            val det = j00 * j11 - j01 * j10
            if (abs(det) < 1e-12) return u
            u = Vec2(u.x - (j11 * ex - j01 * ey) / det, u.y - (-j10 * ex + j00 * ey) / det)
        }
        return u
    }

    /** Brightness gain for the source pixel at [sx0], [sy0] (multiply linear light by it). */
    fun vignetteGain(sx0: Double, sy0: Double): Double {
        var g = 1.0
        if (cal != null && cal.hasVignetting && vignetteAmount != 0.0) {
            val nx = (sx0 - centerX) / sx
            val ny = (sy0 - centerY) / sy
            val r2 = nx * nx + ny * ny
            val v = 1 + r2 * (cal.v1 + r2 * (cal.v2 + r2 * cal.v3))
            if (v > 0.05) g *= (1 / v).pow(vignetteAmount)
        }
        if (manualVignette != 0.0) {
            val nx = (sx0 - width / 2.0) / halfDiag
            val ny = (sy0 - height / 2.0) / halfDiag
            val r = sqrt(nx * nx + ny * ny).coerceAtMost(1.0)
            // Smooth ramp from the midpoint to the corner, like Lightroom's manual vignetting.
            val start = manualMidpoint * 0.9
            val t = if (r <= start) 0.0 else ((r - start) / (1 - start)).coerceIn(0.0, 1.0)
            val s = t * t * (3 - 2 * t)
            g *= 2.0.pow(manualVignette * 1.5 * s)
        }
        return g
    }

    companion object {
        /** No lens correction at all. */
        fun identity(width: Int, height: Int) = LensModel(width, height, null, 1.0, 0.0, 0.0, 0.0, 0.0, false, 0.0, 0.0, 0.5, 0.0, 0.0)

        /**
         * The model for a [width] × [height] photo with the user's [lens] settings and the matching
         * [profile] (null when none is known; manual sliders still apply). [focalMm] picks the
         * calibration of a zoom lens.
         */
        fun of(
            width: Int,
            height: Int,
            lens: LensCorrection,
            profile: LensProfile?,
            focalMm: Float? = null,
            focusDistanceM: Float? = null,
            aperture: Float? = null,
        ): LensModel {
            val useProfile = lens.profileEnabled && profile != null
            val cal = if (useProfile) profile!!.calibrationFor(focalMm, focusDistanceM, aperture) else null
            var scale = 1.0
            var offX = 0.0
            var offY = 0.0
            if (cal != null) {
                // The photo is the calibrated frame scaled and centre-cropped (16:9 from a 4:3 sensor).
                scale = max(width.toDouble() / profile!!.referenceWidth, height.toDouble() / profile.referenceHeight)
                offX = (width - profile.referenceWidth * scale) / 2
                offY = (height - profile.referenceHeight * scale) / 2
            }
            return LensModel(
                width, height, cal, scale, offX, offY,
                distortionAmount = if (useProfile) lens.profileDistortion / 100.0 else 0.0,
                vignetteAmount = if (useProfile) lens.profileVignetting / 100.0 else 0.0,
                caEnabled = lens.removeChromaticAberration && useProfile,
                // +100 removes barrel: k < 0 samples nearer the centre, which pushes the corners out.
                manualK1 = lens.manualDistortion / 100.0 * MANUAL_DISTORTION_K1,
                manualVignette = lens.manualVignetting / 100.0,
                manualMidpoint = lens.manualVignettingMidpoint / 100.0,
                manualCaRed = lens.manualRedCyan / 100.0 * MANUAL_CA_SCALE,
                manualCaBlue = lens.manualBlueYellow / 100.0 * MANUAL_CA_SCALE,
            )
        }

        /** k1 at a manual distortion slider's end, in half-diagonal units. */
        const val MANUAL_DISTORTION_K1 = -0.25

        /** Channel magnification at a manual fringe slider's end (0.3 %, about 6 px at the corner of a 12 MP photo). */
        const val MANUAL_CA_SCALE = 0.003
    }
}

/** [LensModel] flattened for uniforms; mirrors the shader's math one to one. */
internal data class LensParams(
    val centerX: Double, val centerY: Double, val scaleX: Double, val scaleY: Double,
    val k0: Double, val k1: Double, val k2: Double, val k3: Double, val p1: Double, val p2: Double,
    val distortionAmount: Double,
    val manualK1: Double, val width: Int, val height: Int, val halfDiag: Double,
    val redScale: Double, val blueScale: Double,
    val v1: Double, val v2: Double, val v3: Double, val vignetteAmount: Double,
    val manualVignette: Double, val manualMidpoint: Double,
)
