package com.presetcam.domain.geometry

import com.presetcam.domain.develop.VignetteWindow
import kotlin.math.roundToInt

/**
 * R-030: Lightroom's vignette is a post-crop vignette. The develop pass runs on the uncropped
 * photo, so this finds where the crop and rotation of [settings] put the finished picture on a
 * [width]×[height] photo, for the vignette to frame.
 */
object CropVignette {
    fun window(width: Float, height: Float, settings: GeometrySettings): VignetteWindow {
        val full = VignetteWindow.full(width, height)
        if (settings.isDefault) return full
        val w = width.roundToInt().coerceAtLeast(1)
        val h = height.roundToInt().coerceAtLeast(1)
        val transform = GeometryTransform(w, h, settings)
        val mapper = PixelMapper(transform)
        val ow = transform.cropRect.width
        val oh = transform.cropRect.height
        val c = DoubleArray(2)
        val r = DoubleArray(2)
        val b = DoubleArray(2)
        if (!mapper.map(ow / 2.0, oh / 2.0, c) || !mapper.map(ow, oh / 2.0, r) || !mapper.map(ow / 2.0, oh, b)) return full
        // Back from the rounded size to the photo's own units.
        val kx = (width / w).toDouble()
        val ky = (height / h).toDouble()
        return VignetteWindow(
            (c[0] * kx).toFloat(), (c[1] * ky).toFloat(),
            ((r[0] - c[0]) * kx).toFloat(), ((r[1] - c[1]) * ky).toFloat(),
            ((b[0] - c[0]) * kx).toFloat(), ((b[1] - c[1]) * ky).toFloat(),
        )
    }
}
