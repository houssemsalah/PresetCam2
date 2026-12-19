package com.presetcam.domain.panorama

import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan
import kotlin.math.tanh

/** Per-channel exposure gains applied while warping; [IDENTITY] leaves colours alone. */
data class ChannelGains(val r: Float, val g: Float, val b: Float) {
    val isIdentity: Boolean get() = r == 1f && g == 1f && b == 1f

    operator fun times(other: ChannelGains): ChannelGains = ChannelGains(r * other.r, g * other.g, b * other.b)

    companion object {
        val IDENTITY: ChannelGains = ChannelGains(1f, 1f, 1f)
    }
}

/**
 * Projects a frame onto a cylinder around the camera, so a pure turn of the phone becomes a pure
 * sideways shift and frames line up with a translation. [focalPx] is the focal length in source
 * pixels; [rollRad] is how far the phone was rolled (CameraOrientation.roll), undone here so the
 * horizon stays level; [scale] shrinks the output (alignment runs on a small copy).
 */
object CylinderWarp {

    /** Width and height of [src] once warped at [scale]. */
    fun size(width: Int, height: Int, focalPx: Float, scale: Float): Pair<Int, Int> {
        val halfAngle = atan(((width - 1) / 2f) / focalPx)
        val w = ceil(2f * focalPx * halfAngle * scale).toInt().coerceAtLeast(2)
        val h = ceil(height * scale).toInt().coerceAtLeast(2)
        return w to h
    }

    fun warp(
        src: PanoSource,
        focalPx: Float,
        rollRad: Float = 0f,
        scale: Float = 1f,
        gains: ChannelGains = ChannelGains.IDENTITY,
    ): ArgbImage {
        require(focalPx > 0f && scale > 0f) { "Focal length and scale must be positive" }
        val (outW, outH) = size(src.width, src.height, focalPx, scale)
        val out = ArgbImage(outW, outH)
        val cx = (src.width - 1) / 2f
        val cy = (src.height - 1) / 2f
        val ucx = (outW - 1) / 2f
        val vcy = (outH - 1) / 2f
        val fs = focalPx * scale
        val cosR = cos(rollRad)
        val sinR = sin(rollRad)
        val colX = FloatArray(outW)
        val colInvCos = FloatArray(outW)
        for (u in 0 until outW) {
            val theta = (u - ucx) / fs
            colX[u] = focalPx * tan(theta)
            colInvCos[u] = 1f / cos(theta)
        }
        val px = out.pixels
        for (v in 0 until outH) {
            val hgt = (v - vcy) / fs
            val row = v * outW
            for (u in 0 until outW) {
                val xr = colX[u]
                val yr = focalPx * hgt * colInvCos[u]
                val sx = xr * cosR - yr * sinR + cx
                val sy = xr * sinR + yr * cosR + cy
                val c = src.sample(sx, sy)
                px[row + u] = if (c == PanoSource.OUTSIDE || gains.isIdentity) c else applyGains(c, gains)
            }
        }
        return out
    }

    /** Gains with a soft shoulder, so brightened highlights roll off instead of clipping flat. */
    fun applyGains(c: Int, gains: ChannelGains): Int =
        (c and 0xFF000000.toInt()) or
            (shoulder(((c ushr 16) and 0xFF) * gains.r) shl 16) or
            (shoulder(((c ushr 8) and 0xFF) * gains.g) shl 8) or
            shoulder((c and 0xFF) * gains.b)

    private fun shoulder(v: Float): Int {
        val out = if (v <= KNEE) v else KNEE + (255f - KNEE) * tanh((v - KNEE) / (255f - KNEE))
        return (out + 0.5f).toInt().coerceIn(0, 255)
    }

    private const val KNEE: Float = 224f
}
