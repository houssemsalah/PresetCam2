package com.presetcam.camera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.camera.view.PreviewView
import com.presetcam.domain.Coalescer
import com.presetcam.processing.ViewfinderFrames
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Small copies of what the viewfinder shows, for the histogram, Smart Auto, tracking, peaking,
 * the exposure monitors, face frames and the looks strip.
 *
 * Where the GPU look runs (most presets), every copy comes from the one small frame the GPU filter
 * draws beside the viewfinder and reads back a frame late ([frames], see [ViewfinderFrames]): the
 * window is never asked for anything, so its render thread does no extra work and the screen can
 * stop at once (supervisor L10, Dec 29). The frame is in the surface's own layout; each caller gets
 * its own bitmap of it, turned, cropped to the part the person sees and scaled to its width.
 *
 * Otherwise (a plain preview with no look, or before the first shared frame) the copy comes from
 * the window. PreviewView.getBitmap copies the whole view on the main thread and waits for it there
 * (118 ms median, 196 ms p90 on the CI emulator, R-043), so in PERFORMANCE mode this asks PixelCopy
 * of the SurfaceView, no wider than needed, and is told on a worker. A PixelCopy runs on the window's
 * render thread, where queued copies once held the main thread 4 to 5 s when the screen stopped
 * (HardwareRenderer.nSetStopped, Dec 29). So only one is ever in flight, and every caller that asks
 * meanwhile shares its result ([windowCopies]): the queue there is never longer than one. A
 * TextureView preview (the COMPATIBLE fallback) still goes through getBitmap. Nothing is copied once
 * the viewfinder is off screen. Call [copy] on the main thread; [close] when the screen goes.
 */
class ViewfinderCopier(private val previewView: PreviewView, private val frames: ViewfinderFrames? = null) {

    /** What to copy: the surface at [copyWidth] x [copyHeight], then [crop] of that, mirrored if [mirror]. */
    internal data class Plan(val copyWidth: Int, val copyHeight: Int, val crop: android.graphics.Rect, val mirror: Boolean)

    /** Window copies run here, so a caller that is cancelled never cancels a copy others share. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** One window copy at a time, shared by every caller that asks while it runs. */
    private val windowCopies = Coalescer<Bitmap?>(scope)

    /** The widest copy asked for lately: shared copies are made that wide, so they serve every caller. */
    private var widest: Int = 0
    private var widestAt: Long = 0L

    /** Copies served from the GPU filter's shared frame, for the tests and diagnostics. */
    @Volatile var sharedCopies: Int = 0
        private set

    /** Copies asked of the window (PixelCopy or getBitmap), for the tests and diagnostics. */
    val windowRequests: Int get() = windowCopies.started

    /** Copies that fell back to getBitmap because PixelCopy gave nothing, for the tests and diagnostics. */
    @Volatile var fallbacks: Int = 0
        private set

    /** The last PixelCopy result other than success, or null; for the tests and diagnostics. */
    @Volatile var lastCopyError: Int? = null
        private set

    /** A copy at most [maxWidth] pixels wide of what the viewfinder shows, or null when there is none. Call on the main thread. */
    suspend fun copy(maxWidth: Int): Bitmap? {
        if (!onScreen()) return null
        val width = noteWidth(maxWidth)
        val surface = previewView.surfaceView()
            ?: return previewView.bitmap?.let { full -> withContext(Dispatchers.Default) { fit(full, maxWidth) } }
        val plan = plan(surface, maxWidth) ?: return null
        if (frames != null) {
            // Keep the GPU filter making frames wide enough for every caller, and use its newest one.
            plan(surface, width)?.let { wide -> frames.want(wide.copyWidth, wide.copyHeight) }
            val fromGpu = withContext(Dispatchers.Default) { frames.read { surfaceFrame -> fromSurfaceFrame(surfaceFrame, plan) } }
            if (fromGpu != null) {
                sharedCopies += 1
                return fromGpu
            }
        }
        val shared = windowCopies.get(width) { w -> windowCopy(w) } ?: return null
        return withContext(Dispatchers.Default) { ownCopy(shared, maxWidth) }
    }

    /** Stops any window copy in flight; the copier is not used after this. */
    fun close() = scope.cancel()

    /** True while the viewfinder is attached, shown and its window visible. Main thread. */
    private fun onScreen(): Boolean =
        previewView.isAttachedToWindow && previewView.isShown && previewView.windowVisibility == android.view.View.VISIBLE

    private fun noteWidth(maxWidth: Int): Int {
        val now = SystemClock.uptimeMillis()
        if (maxWidth >= widest || now - widestAt > WIDEST_KEEP_MS) {
            widest = maxWidth
            widestAt = now
        }
        return widest.coerceIn(1, MAX_SHARED_WIDTH).coerceAtLeast(maxWidth)
    }

    /** One window copy [width] wide, on the main thread's turn; shared by every caller waiting for it. */
    private suspend fun windowCopy(width: Int): Bitmap? {
        if (!onScreen()) return null
        val surface = previewView.surfaceView() ?: return null
        val fast = plan(surface, width)?.let { p ->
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
        if (!onScreen()) return null
        fallbacks++
        return previewView.bitmap?.let { full -> withContext(Dispatchers.Default) { fit(full, width) } }
    }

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
        /** A wide ask (the looks strip, a capture's flight) keeps shared copies that wide this long. */
        private const val WIDEST_KEEP_MS = 2_000L
        /** Wider copies than this are not worth sharing: only CPU focus peaking asks for more. */
        private const val MAX_SHARED_WIDTH = 720

        private val copyHandler: Handler by lazy {
            Handler(HandlerThread("ViewfinderCopy").apply { start() }.looper)
        }

        /**
         * The caller's own bitmap from [surfaceFrame] (the surface's layout, bottom row first, as the
         * GPU reads it): flipped upright, scaled as [plan] scales a window copy, cropped and mirrored as
         * [finish] does, in one draw. [surfaceFrame] is only read.
         */
        fun fromSurfaceFrame(surfaceFrame: Bitmap, plan: Plan): Bitmap {
            val crop = plan.crop
            val out = Bitmap.createBitmap(crop.width(), crop.height(), Bitmap.Config.ARGB_8888)
            val toOut = Matrix().apply {
                setScale(plan.copyWidth.toFloat() / surfaceFrame.width, -plan.copyHeight.toFloat() / surfaceFrame.height)
                postTranslate(-crop.left.toFloat(), plan.copyHeight.toFloat() - crop.top)
                if (plan.mirror) {
                    postScale(-1f, 1f)
                    postTranslate(crop.width().toFloat(), 0f)
                }
            }
            Canvas(out).drawBitmap(surfaceFrame, toOut, Paint(Paint.FILTER_BITMAP_FLAG))
            return out
        }

        /** The caller's own bitmap at most [maxWidth] wide from a [shared] copy, which stays as it is. */
        fun ownCopy(shared: Bitmap, maxWidth: Int): Bitmap {
            if (shared.width <= maxWidth) return shared.copy(Bitmap.Config.ARGB_8888, false)
            val h = (shared.height.toLong() * maxWidth / shared.width).toInt().coerceAtLeast(1)
            // A different size, so always a new bitmap.
            return Bitmap.createScaledBitmap(shared, maxWidth, h, true)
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
