package com.presetcam.camera

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import android.os.Handler
import android.os.HandlerThread
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.camera.view.PreviewView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Small copies of what the viewfinder shows, for the histogram, Smart Auto, tracking, peaking,
 * the exposure monitors and the looks strip.
 *
 * PreviewView.getBitmap copies the whole view on the main thread and waits for it there: 118 ms
 * median, 196 ms p90 per copy on the CI emulator (R-043), and the screen takes several copies a
 * second. In PERFORMANCE mode the preview is a SurfaceView, so this asks PixelCopy for a copy no
 * wider than the caller needs and is told on a worker when it is ready; the main thread only reads
 * the view's size and position; the copy's pixels are allocated on a worker. The copy is cropped to the part the person sees and given its
 * on-screen shape, as getBitmap does, so tap and tracking positions keep their meaning. A TextureView preview (the
 * COMPATIBLE fallback) still goes through getBitmap.
 *
 * A copy runs on the window's render thread. The screen's timers ask for several copies a second,
 * and on a slow GPU each takes tens of milliseconds, so they queued there; when the camera screen
 * went behind another screen, the main thread waited for that whole queue before the window could
 * stop (4 to 5 s in HardwareRenderer.nSetStopped on the CI emulator, Dec 29, near the 5 s input
 * limit on a phone). So one copy is asked for at a time ([inFlight]), the others wait their turn
 * here and not on the render thread, and none is asked for once the viewfinder is not on screen.
 */
class ViewfinderCopier(private val previewView: PreviewView) {

    /** What to copy: the surface at [copyWidth] x [copyHeight], then [crop] of that, mirrored if [mirror]. */
    internal data class Plan(val copyWidth: Int, val copyHeight: Int, val crop: android.graphics.Rect, val mirror: Boolean)

    /** One copy at a time: a second caller waits for the first instead of starting its own. */
    private val inFlight = Mutex()

    /** A copy at most [maxWidth] pixels wide of what the viewfinder shows, or null when there is none. Call on the main thread. */
    suspend fun copy(maxWidth: Int): Bitmap? = inFlight.withLock {
        if (!onScreen()) return@withLock null
        copyNow(maxWidth)
    }

    /** True while the viewfinder is attached, shown and its window visible. Main thread. */
    private fun onScreen(): Boolean =
        previewView.isAttachedToWindow && previewView.isShown && previewView.windowVisibility == android.view.View.VISIBLE

    private suspend fun copyNow(maxWidth: Int): Bitmap? {
        val surface = previewView.surfaceView()
            ?: return previewView.bitmap?.let { full -> withContext(Dispatchers.Default) { fit(full, maxWidth) } }
        val plan = plan(surface, maxWidth)
        val fast = plan?.let { p ->
            // The copy's pixels are allocated, and the copy is asked for, on a worker: on the CI emulator
            // the allocation alone held the main thread for two frames in one copy in ten (R-080).
            withContext(Dispatchers.Default) {
                request(surface, p)?.let { copied -> finish(copied, p) }
            }
        }
        if (fast != null) return fast
        // R 1.23.18: a failed copy gave the histogram, tracking, Smart Auto and the looks strip no
        // frame at all (ViewfinderFrameCostTest). It now falls back to getBitmap, as a TextureView
        // preview does; the fallbacks are counted so the test shows how often that happens.
        fallbacks++
        return previewView.bitmap?.let { full -> withContext(Dispatchers.Default) { fit(full, maxWidth) } }
    }

    /** Copies that fell back to getBitmap because PixelCopy gave nothing, for the tests and diagnostics. */
    @Volatile var fallbacks: Int = 0
        private set

    /** The last PixelCopy result other than success, or null; for the tests and diagnostics. */
    @Volatile var lastCopyError: Int? = null
        private set


    /** The sizes for a copy, read from the views on the main thread. */
    private fun plan(surface: SurfaceView, maxWidth: Int): Plan? {
        if (!surface.holder.surface.isValid || surface.width <= 0 || surface.height <= 0) return null
        if (previewView.width <= 0 || previewView.height <= 0) return null
        return planFor(
            surfaceWidth = surface.width,
            surfaceHeight = surface.height,
            surfaceToPreview = Matrix(surface.matrix).apply { postTranslate(surface.left.toFloat(), surface.top.toFloat()) },
            previewWidth = previewView.width,
            previewHeight = previewView.height,
            maxWidth = maxWidth,
        )
    }

    /** Starts the copy (returns at once) and resumes on the copy thread when it is done. */
    // R 1.23.18: copies from the SurfaceView, as PreviewView.getBitmap does, not from its Surface.
    // On Android 17 the Surface form answered "no data" (error 3) for many copies of this preview,
    // while the SurfaceView form, which reads what is on screen, kept working.
    private suspend fun request(surface: SurfaceView, plan: Plan): Bitmap? = suspendCancellableCoroutine { cont ->
        val target = Bitmap.createBitmap(plan.copyWidth, plan.copyHeight, Bitmap.Config.ARGB_8888)
        try {
            PixelCopy.request(surface, target, { result ->
                if (result == PixelCopy.SUCCESS && cont.isActive) {
                    cont.resume(target)
                } else {
                    if (result != PixelCopy.SUCCESS) lastCopyError = result
                    target.recycle()
                    if (cont.isActive) cont.resume(null)
                }
            }, copyHandler)
        } catch (e: IllegalArgumentException) {
            // The surface went away between the check and the request.
            target.recycle()
            cont.resume(null)
        }
    }

    internal companion object {
        private val copyHandler: Handler by lazy {
            Handler(HandlerThread("ViewfinderCopy").apply { start() }.looper)
        }

        /**
         * Where the visible part of the surface lies, and how big to copy the surface so that part
         * comes out at most [maxWidth] wide with the shape it has on screen.
         *
         * [surfaceToPreview] maps surface-view pixels to preview-view pixels. CameraX lays the
         * SurfaceView out at the camera's buffer size (landscape) and scales it, by different
         * amounts across and down, to fill the PreviewView; PixelCopy fills the copy upright but
         * squeezed to the surface view's shape. So the copy is made at a different scale across and
         * down, which undoes the squeeze. A mirrored preview has a negative x scale.
         */
        fun planFor(
            surfaceWidth: Int,
            surfaceHeight: Int,
            surfaceToPreview: Matrix,
            previewWidth: Int,
            previewHeight: Int,
            maxWidth: Int,
        ): Plan? {
            val toSurface = Matrix()
            if (!surfaceToPreview.invert(toSurface)) return null
            val seen = RectF(0f, 0f, previewWidth.toFloat(), previewHeight.toFloat())
            toSurface.mapRect(seen)
            if (!seen.intersect(0f, 0f, surfaceWidth.toFloat(), surfaceHeight.toFloat())) return null
            val onScreen = RectF(seen).also(surfaceToPreview::mapRect)
            if (seen.width() <= 0f || seen.height() <= 0f || onScreen.width() <= 0f || onScreen.height() <= 0f) return null
            val values = FloatArray(9).also(surfaceToPreview::getValues)
            val mirror = values[Matrix.MSCALE_X] < 0f
            val outWidth = minOf(maxWidth.coerceAtLeast(1).toFloat(), onScreen.width())
            val outHeight = outWidth * onScreen.height() / onScreen.width()
            val across = outWidth / seen.width()
            val down = outHeight / seen.height()
            val copyWidth = (surfaceWidth * across).roundToInt().coerceAtLeast(1)
            val copyHeight = (surfaceHeight * down).roundToInt().coerceAtLeast(1)
            val left = (seen.left * across).roundToInt().coerceIn(0, copyWidth - 1)
            val top = (seen.top * down).roundToInt().coerceIn(0, copyHeight - 1)
            val right = (seen.right * across).roundToInt().coerceIn(left + 1, copyWidth)
            val bottom = (seen.bottom * down).roundToInt().coerceIn(top + 1, copyHeight)
            return Plan(copyWidth, copyHeight, android.graphics.Rect(left, top, right, bottom), mirror)
        }

        /** Crops the copy to the visible part; recycles [copied] when a new bitmap is made. */
        fun finish(copied: Bitmap, plan: Plan): Bitmap {
            val c = plan.crop
            val whole = c.left == 0 && c.top == 0 && c.width() == copied.width && c.height() == copied.height
            if (whole && !plan.mirror) return copied
            val flip = if (plan.mirror) Matrix().apply { setScale(-1f, 1f) } else null
            val out = Bitmap.createBitmap(copied, c.left, c.top, c.width(), c.height(), flip, false)
            if (out !== copied) copied.recycle()
            return out
        }

        /** [full] scaled down to at most [maxWidth] wide; recycles [full] when a new bitmap is made. */
        fun fit(full: Bitmap, maxWidth: Int): Bitmap {
            if (full.width <= maxWidth) return full
            val h = (full.height.toLong() * maxWidth / full.width).toInt().coerceAtLeast(1)
            val small = Bitmap.createScaledBitmap(full, maxWidth, h, true)
            if (small !== full) full.recycle()
            return small
        }
    }
}

/** The SurfaceView PreviewView draws into in PERFORMANCE mode, or null for a TextureView preview. */
private fun PreviewView.surfaceView(): SurfaceView? {
    for (i in 0 until childCount) {
        val child = getChildAt(i)
        if (child is SurfaceView) return child
    }
    return null
}
