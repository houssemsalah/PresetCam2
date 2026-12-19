package com.presetcam.domain.panorama

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * A camera frame the panorama stitcher can sample in display orientation (upright, as the user
 * framed it). [sample] is bilinear and returns an opaque ARGB colour, or [OUTSIDE] when the point
 * falls outside the frame.
 */
interface PanoSource {
    val width: Int
    val height: Int

    fun sample(x: Float, y: Float): Int

    companion object {
        /** Fully transparent: "no pixel here". Every real sample is opaque. */
        const val OUTSIDE: Int = 0
    }
}

/** An ARGB image; pixels with alpha 0 are empty. */
class ArgbImage(val width: Int, val height: Int, val pixels: IntArray = IntArray(width * height)) {
    init {
        require(width > 0 && height > 0) { "Empty image" }
        require(pixels.size == width * height) { "Pixel count ${pixels.size} does not match $width x $height" }
    }

    operator fun get(x: Int, y: Int): Int = pixels[y * width + x]
}

/** An upright ARGB frame (tests, and frames decoded from JPEG). */
class ArgbSource(private val image: ArgbImage) : PanoSource {
    override val width: Int get() = image.width
    override val height: Int get() = image.height

    override fun sample(x: Float, y: Float): Int {
        if (x < 0f || y < 0f || x > width - 1 || y > height - 1) return PanoSource.OUTSIDE
        val x0 = floor(x).toInt().coerceAtMost(width - 2).coerceAtLeast(0)
        val y0 = floor(y).toInt().coerceAtMost(height - 2).coerceAtLeast(0)
        val fx = x - x0
        val fy = y - y0
        val w = image.width
        val p = image.pixels
        val x1 = (x0 + 1).coerceAtMost(width - 1)
        val y1 = (y0 + 1).coerceAtMost(height - 1)
        return bilerpArgb(p[y0 * w + x0], p[y0 * w + x1], p[y1 * w + x0], p[y1 * w + x1], fx, fy)
    }
}

/**
 * An NV21 frame (Y plane, then interleaved V/U at half resolution) as the sensor delivered it,
 * seen upright: [rotationDegrees] is ImageInfo.rotationDegrees, the clockwise turn that makes the
 * sensor image upright. Colours use full-range BT.601, the camera's JPEG matrix.
 */
class Nv21Source(
    private val data: ByteArray,
    private val sensorWidth: Int,
    private val sensorHeight: Int,
    rotationDegrees: Int,
) : PanoSource {
    private val rotation: Int = ((rotationDegrees % 360) + 360) % 360

    init {
        require(sensorWidth > 1 && sensorHeight > 1) { "Frame too small" }
        require(rotation % 90 == 0) { "Rotation must be a multiple of 90" }
        require(data.size >= sensorWidth * sensorHeight * 3 / 2) { "NV21 buffer too small" }
    }

    override val width: Int = if (rotation % 180 == 0) sensorWidth else sensorHeight
    override val height: Int = if (rotation % 180 == 0) sensorHeight else sensorWidth

    override fun sample(x: Float, y: Float): Int {
        if (x < 0f || y < 0f || x > width - 1 || y > height - 1) return PanoSource.OUTSIDE
        // Upright point -> sensor point.
        val sx: Float
        val sy: Float
        when (rotation) {
            90 -> { sx = y; sy = (sensorHeight - 1) - x }
            180 -> { sx = (sensorWidth - 1) - x; sy = (sensorHeight - 1) - y }
            270 -> { sx = (sensorWidth - 1) - y; sy = x }
            else -> { sx = x; sy = y }
        }
        val x0 = floor(sx).toInt().coerceIn(0, sensorWidth - 2)
        val y0 = floor(sy).toInt().coerceIn(0, sensorHeight - 2)
        val fx = (sx - x0).coerceIn(0f, 1f)
        val fy = (sy - y0).coerceIn(0f, 1f)
        val row0 = y0 * sensorWidth
        val row1 = row0 + sensorWidth
        val l00 = data[row0 + x0].toInt() and 0xFF
        val l10 = data[row0 + x0 + 1].toInt() and 0xFF
        val l01 = data[row1 + x0].toInt() and 0xFF
        val l11 = data[row1 + x0 + 1].toInt() and 0xFF
        val luma = lerp(lerp(l00.toFloat(), l10.toFloat(), fx), lerp(l01.toFloat(), l11.toFloat(), fx), fy)
        // Chroma at half resolution: nearest sample is plenty for a stitch at full luma detail.
        val cx = (sx * 0.5f).roundToInt().coerceIn(0, sensorWidth / 2 - 1)
        val cy = (sy * 0.5f).roundToInt().coerceIn(0, sensorHeight / 2 - 1)
        val c = sensorWidth * sensorHeight + cy * sensorWidth + cx * 2
        val v = (data[c].toInt() and 0xFF) - 128f
        val u = (data[c + 1].toInt() and 0xFF) - 128f
        val r = luma + 1.402f * v
        val g = luma - 0.344136f * u - 0.714136f * v
        val b = luma + 1.772f * u
        return argb(r, g, b)
    }
}

internal fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

internal fun argb(r: Float, g: Float, b: Float): Int {
    val ri = (r + 0.5f).toInt().coerceIn(0, 255)
    val gi = (g + 0.5f).toInt().coerceIn(0, 255)
    val bi = (b + 0.5f).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
}

internal fun bilerpArgb(p00: Int, p10: Int, p01: Int, p11: Int, fx: Float, fy: Float): Int {
    fun ch(shift: Int): Float {
        val a = ((p00 ushr shift) and 0xFF).toFloat()
        val b = ((p10 ushr shift) and 0xFF).toFloat()
        val c = ((p01 ushr shift) and 0xFF).toFloat()
        val d = ((p11 ushr shift) and 0xFF).toFloat()
        return lerp(lerp(a, b, fx), lerp(c, d, fx), fy)
    }
    return argb(ch(16), ch(8), ch(0))
}
