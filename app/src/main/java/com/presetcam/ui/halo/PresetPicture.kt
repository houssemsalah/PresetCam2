package com.presetcam.ui.halo

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.FilterSupport
import com.presetcam.domain.GradeCpu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Draws the scene through a preset for the ring's little pictures. */
internal object PresetPicture {
    /** Same grain seed as the camera's photo path. */
    private const val SEED = 7.31f

    /** [frame] through [preset]'s look and filter, as a new bitmap. */
    suspend fun render(frame: Bitmap, preset: CameraPreset): Bitmap = withContext(Dispatchers.Default) {
        val width = frame.width
        val height = frame.height
        val pixels = IntArray(width * height)
        frame.getPixels(pixels, 0, width, 0, 0, width, height)
        val grade = FilterSupport.grade(preset, protectSkin = true)
        if (!grade.isIdentity) GradeCpu.apply(pixels, width, height, 0, height, grade, SEED)
        createBitmap(width, height).also { it.setPixels(pixels, 0, width, 0, 0, width, height) }
    }
}
