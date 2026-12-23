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

/**
 * Chooses the frame the ring's pictures are made from. The viewfinder already shows the preset in
 * use, so a frame seen through a strong look would colour every other picture too: the last plain
 * frame is kept for a while, and a black-and-white frame is never used at all.
 */
internal class SourceFrame<T : Any> {
    private var frame: T? = null
    private var takenAt = 0L

    /** [seen] was sampled at [now] through a look ([graded]), which may be [monochrome]. Returns the frame to use. */
    fun offer(seen: T, now: Long, graded: Boolean, monochrome: Boolean): T? {
        val stale = frame == null || now - takenAt > KEEP_MS
        if (!graded || (stale && !monochrome)) {
            frame = seen
            // A graded frame is a stand-in: the next plain or fresher one replaces it at once.
            takenAt = if (graded) now - KEEP_MS else now
        }
        return frame
    }

    fun clear() {
        frame = null
    }

    companion object {
        const val KEEP_MS = 20_000L
    }
}
