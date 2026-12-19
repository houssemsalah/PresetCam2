package com.presetcam.ai

import android.graphics.Bitmap
import com.presetcam.domain.ai.NoiseEstimate
import com.presetcam.domain.ai.NoiseReading
import com.presetcam.domain.retouch.RgbImage

/** Measures a photo's noise from a few full-resolution patches spread over the frame. */
object NoiseProbe {
    private const val PATCH = 160

    fun read(bitmap: Bitmap): NoiseReading {
        val size = minOf(PATCH, bitmap.width, bitmap.height)
        val source = BitmapSource(bitmap)
        // A 3×3 grid of patches, inset from the edges where lenses are softest.
        val spots = listOf(0.25f, 0.5f, 0.75f)
        val patches = spots.flatMap { fy ->
            spots.map { fx ->
                val x = ((bitmap.width - size) * fx).toInt()
                val y = ((bitmap.height - size) * fy).toInt()
                RgbImage.blank(size, size).also { source.read(x, y, it) }
            }
        }
        return NoiseEstimate.of(patches)
    }
}
