package com.presetcam.processing

import android.graphics.Bitmap
import android.os.SystemClock
import com.presetcam.domain.FrameSlots

/**
 * The small copy of the viewfinder that the GPU filter makes beside its own drawing (supervisor
 * L10, Dec 29), read by every part of the camera screen that looks at the picture: the looks strip,
 * the Halo, the histogram, Smart Auto, tracking, scene suggestions, face frames and the monitors.
 *
 * Asking the window for copies (PixelCopy) put work on its render thread, and when the screen
 * stopped the main thread waited for every copy queued there. This copy is drawn on the filter's
 * own GL thread, read back a frame late through a pixel-pack buffer, and shared, so the window's
 * render thread does nothing extra and stopping the screen waits for nothing.
 *
 * The copy is made only while someone has asked for one in the last [IDLE_MS] ([want]), at the size
 * last asked for. Its pixels are in the viewfinder surface's own layout (what PixelCopy of that
 * surface gives), bottom row first, as OpenGL reads them; [com.presetcam.camera.ViewfinderCopier]
 * turns, crops and scales it to what the person sees. Thread-safe.
 */
class ViewfinderFrames {
    private val slots = FrameSlots<Bitmap>(release = Bitmap::recycle)

    /** Width and height asked for, packed (width in the high half), and when. */
    @Volatile private var wanted: Long = 0L

    @Volatile private var wantedAt: Long = Long.MIN_VALUE / 2

    /** Copies made so far, for the tests and the diagnostics. */
    @Volatile var made: Int = 0
        internal set

    /** Mean and worst time the GL thread spent per copy (draw, read-back issue and collection), in ms. */
    @Volatile var meanMs: Float = 0f
        internal set

    @Volatile var worstMs: Float = 0f
        internal set

    /** The size of the last copy, in pixels (0 before the first). */
    @Volatile var lastWidth: Int = 0
        internal set

    @Volatile var lastHeight: Int = 0
        internal set

    /** True when the GL context could read back without waiting (OpenGL ES 3 pixel-pack buffer). */
    @Volatile var asyncReadback: Boolean = false
        internal set

    /** Asks for copies of [width] x [height] (surface layout) for the next [IDLE_MS]. Any thread. */
    fun want(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        wanted = (width.toLong() shl Int.SIZE_BITS) or height.toLong()
        wantedAt = SystemClock.uptimeMillis()
    }

    /** The size asked for if a copy is still wanted at [now], as width to height; null when nobody asked lately. */
    internal fun wantedSize(now: Long): Pair<Int, Int>? {
        if (now - wantedAt > IDLE_MS) return null
        val packed = wanted
        val w = (packed ushr Int.SIZE_BITS).toInt()
        val h = (packed and LOW_HALF).toInt()
        return if (w > 0 && h > 0) w to h else null
    }

    /**
     * Runs [block] on the newest copy when it is at most [maxAgeMs] old; null when there is none
     * (the GPU filter is not running, or nobody asked yet). The bitmap is only lent: [block] must not
     * keep, change or recycle it.
     */
    fun <R> read(maxAgeMs: Long = FRESH_MS, block: (Bitmap) -> R): R? = slots.read(SystemClock.uptimeMillis(), maxAgeMs, block)

    /** True when a copy at most [maxAgeMs] old is there. */
    fun fresh(maxAgeMs: Long = FRESH_MS): Boolean = slots.newestAt()?.let { SystemClock.uptimeMillis() - it in 0..maxAgeMs } == true

    internal fun claim(width: Int, height: Int): Bitmap? =
        slots.claim((width.toLong() shl Int.SIZE_BITS) or height.toLong()) { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888) }

    internal fun publish(bitmap: Bitmap, at: Long) = slots.publish(bitmap, at)

    internal fun abandon(bitmap: Bitmap) = slots.abandon(bitmap)

    /** The camera stream ended: no copy of it may be handed out any more. */
    fun clear() = slots.clear()

    companion object {
        /** Copies stop this long after the last ask (the screen went away, or nothing samples any more). */
        const val IDLE_MS: Long = 1_000L

        /** A copy older than this is not handed out: made every 33 ms and read back a frame late, it is normally 33 to 70 ms old. */
        const val FRESH_MS: Long = 150L
        private const val LOW_HALF: Long = 0xFFFF_FFFFL
    }
}
