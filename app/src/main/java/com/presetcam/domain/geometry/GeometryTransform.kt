package com.presetcam.domain.geometry

import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The whole geometric edit of one photo as maps between three spaces:
 * - **source**: pixels of the photo as stored (the sensor's frame), [sourceWidth] × [sourceHeight];
 * - **frame**: the turned/flipped photo after Upright, perspective, straighten and Transform,
 *   [frameWidth] × [frameHeight] (the turned photo's own size); the crop lives here;
 * - **output**: pixels of the cropped result, origin at the crop's top-left corner.
 *
 * Coordinates are continuous: pixel (i, j) covers [i, i+1) × [j, j+1), so its centre is (i+0.5, j+0.5).
 */
class GeometryTransform(
    val sourceWidth: Int,
    val sourceHeight: Int,
    val settings: GeometrySettings,
    val lens: LensModel = LensModel.identity(sourceWidth, sourceHeight),
) {
    init {
        require(sourceWidth > 0 && sourceHeight > 0) { "Image must not be empty" }
    }

    private val turns = Math.floorMod(settings.quarterTurns, 4)

    val frameWidth: Int = if (turns % 2 == 0) sourceWidth else sourceHeight
    val frameHeight: Int = if (turns % 2 == 0) sourceHeight else sourceWidth

    /** Focal length in frame pixels for the virtual camera. */
    val focalPixels: Double = focalPixels(frameWidth, frameHeight, settings.focal35mm)

    /** Source (undistorted) pixel → turned/flipped pixel. */
    val orientation: Mat3 = orientationMatrix(sourceWidth, sourceHeight, turns, settings.flipHorizontal, settings.flipVertical)
    private val orientationInv: Mat3 = orientation.inverse()

    /** The combined virtual camera rotation (Upright + sliders + straighten). */
    val rotation: Mat3 = cameraRotation(settings)

    /** Turned pixel → frame pixel. */
    val homography: Mat3 = buildHomography()
    private val homographyInv: Mat3 = homography.inverse()

    /** The crop in frame pixels. */
    val cropRect: RectD = settings.crop.toPixels(frameWidth.toDouble(), frameHeight.toDouble())

    val outputWidth: Int get() = max(1, cropRect.width.roundToInt())
    val outputHeight: Int get() = max(1, cropRect.height.roundToInt())

    /** True when output pixels are just source pixels moved around (no resampling needed). */
    val isPixelExact: Boolean
        get() = !settings.needsWarp && lens.isIdentity

    private fun buildHomography(): Mat3 {
        val f = focalPixels
        val k = Mat3.scale(f, f)
        val kInv = Mat3.scale(1 / f, 1 / f)
        val camera = k * rotation * kInv
        val s = settings.scale / 100.0
        val stretch = 2.0.pow(settings.aspect / 200.0)
        val affine = Mat3.translate(settings.offsetX / 100.0 * frameWidth / 2, settings.offsetY / 100.0 * frameHeight / 2) *
            Mat3.scale(s * stretch, s / stretch)
        val cx = frameWidth / 2.0
        val cy = frameHeight / 2.0
        return (Mat3.translate(cx, cy) * affine * camera * Mat3.translate(-cx, -cy)).normalized()
    }

    /** Frame pixel → source pixel the output reads from (with lens distortion); null outside the virtual camera's view. */
    fun frameToSource(fx: Double, fy: Double): Vec2? {
        val turned = homographyInv.applyFront(Vec2(fx, fy)) ?: return null
        val src = orientationInv.apply(turned) ?: return null
        return lens.distort(src.x, src.y)
    }

    /** Output pixel → source pixel. */
    fun outputToSource(ox: Double, oy: Double): Vec2? = frameToSource(cropRect.left + ox, cropRect.top + oy)

    /** Source pixel → frame pixel (for moving faces, masks and guides into the edited picture). */
    fun sourceToFrame(sx: Double, sy: Double): Vec2? {
        val u = lens.undistort(sx, sy)
        val turned = orientation.apply(u) ?: return null
        return homography.applyFront(turned)
    }

    fun sourceToOutput(sx: Double, sy: Double): Vec2? =
        sourceToFrame(sx, sy)?.let { Vec2(it.x - cropRect.left, it.y - cropRect.top) }

    /** Source pixel → turned pixel after lens correction only (where Upright measures lines). */
    fun sourceToTurned(sx: Double, sy: Double): Vec2? = orientation.apply(lens.undistort(sx, sy))

    /**
     * The outline of the picture in frame pixels: the source rectangle's edges, lens-corrected
     * and warped, sampled [perEdge] times per side. Points that the virtual camera cannot see
     * are left out.
     */
    fun outline(perEdge: Int = if (lens.hasWarp) 24 else 1): Polygon {
        val w = sourceWidth.toDouble()
        val h = sourceHeight.toDouble()
        val pts = ArrayList<Vec2>(perEdge * 4)
        fun edge(ax: Double, ay: Double, bx: Double, by: Double) {
            for (i in 0 until perEdge) {
                val t = i.toDouble() / perEdge
                sourceToFrame(ax + (bx - ax) * t, ay + (by - ay) * t)?.let { pts += it }
            }
        }
        edge(0.0, 0.0, w, 0.0)
        edge(w, 0.0, w, h)
        edge(w, h, 0.0, h)
        edge(0.0, h, 0.0, 0.0)
        if (pts.size < 3) return Polygon(listOf(Vec2(0.0, 0.0), Vec2(1e-6, 0.0), Vec2(0.0, 1e-6)))
        return Polygon(pts)
    }

    /** Where the picture's centre lands in the frame (the natural centre for a fitted crop). */
    fun pictureCenterInFrame(): Vec2 =
        sourceToFrame(lens.centerX, lens.centerY) ?: Vec2(frameWidth / 2.0, frameHeight / 2.0)

    /**
     * Resampling scale: how many source pixels one output pixel spans around [ox], [oy]
     * (> 1 means the output shrinks the source there, so a prefiltered sample is wiser).
     */
    fun footprint(ox: Double, oy: Double): Double {
        val a = outputToSource(ox, oy) ?: return 1.0
        val b = outputToSource(ox + 1, oy) ?: return 1.0
        val c = outputToSource(ox, oy + 1) ?: return 1.0
        return max((b - a).length, (c - a).length)
    }

    companion object {
        /** Diagonal of a 36 × 24 mm frame. */
        const val FULL_FRAME_DIAGONAL_MM = 43.266615

        fun focalPixels(width: Int, height: Int, focal35mm: Float?): Double {
            val f35 = (focal35mm ?: GeometrySettings.DEFAULT_FOCAL_35MM).toDouble()
            return f35 / FULL_FRAME_DIAGONAL_MM * sqrt(width.toDouble() * width + height.toDouble() * height)
        }

        /**
         * Source → turned pixels for [turns] clockwise quarter turns and then flips. Continuous
         * coordinates, so pixel edges map onto pixel edges exactly.
         */
        fun orientationMatrix(w: Int, h: Int, turns: Int, flipH: Boolean, flipV: Boolean): Mat3 {
            val t = Math.floorMod(turns, 4)
            val wd = w.toDouble()
            val hd = h.toDouble()
            val rot = when (t) {
                0 -> Mat3.IDENTITY
                // (x, y) → (h − y, x)
                1 -> Mat3(doubleArrayOf(0.0, -1.0, hd, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0))
                // (x, y) → (w − x, h − y)
                2 -> Mat3(doubleArrayOf(-1.0, 0.0, wd, 0.0, -1.0, hd, 0.0, 0.0, 1.0))
                // (x, y) → (y, w − x)
                else -> Mat3(doubleArrayOf(0.0, 1.0, 0.0, -1.0, 0.0, wd, 0.0, 0.0, 1.0))
            }
            val ow = if (t % 2 == 0) wd else hd
            val oh = if (t % 2 == 0) hd else wd
            var m = rot
            if (flipH) m = Mat3(doubleArrayOf(-1.0, 0.0, ow, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)) * m
            if (flipV) m = Mat3(doubleArrayOf(1.0, 0.0, 0.0, 0.0, -1.0, oh, 0.0, 0.0, 1.0)) * m
            return m
        }

        /**
         * The virtual camera rotation: roll (straighten + rotate + Upright roll) first, then pitch
         * (Upright + Vertical slider), then yaw (Upright + Horizontal slider), so Upright's vertical
         * alignment survives the yaw. Positive Vertical widens the top (fixes a camera tilted up).
         */
        fun cameraRotation(s: GeometrySettings): Mat3 {
            val roll = (s.straighten + s.rotate + s.uprightRoll) * DEG
            val pitch = s.uprightPitch * DEG + s.vertical / 100.0 * GeometrySettings.PERSPECTIVE_SLIDER_DEG * DEG
            val yaw = s.uprightYaw * DEG + s.horizontal / 100.0 * GeometrySettings.PERSPECTIVE_SLIDER_DEG * DEG
            return Mat3.rotY(yaw) * Mat3.rotX(pitch) * Mat3.rotZ(roll)
        }

        /**
         * EXIF orientation (1..8) as quarter turns and a mirror, so a photo whose pixels are stored
         * sideways can be shown upright by the same engine.
         */
        fun fromExifOrientation(orientation: Int): Triple<Int, Boolean, Boolean> = when (orientation) {
            2 -> Triple(0, true, false)
            3 -> Triple(2, false, false)
            4 -> Triple(0, false, true)
            5 -> Triple(1, true, false)
            6 -> Triple(1, false, false)
            7 -> Triple(3, true, false)
            8 -> Triple(3, false, false)
            else -> Triple(0, false, false)
        }
    }
}
