package com.presetcam.domain.quality

import com.presetcam.domain.stack.ArgbFrame

/**
 * Row access to a photo's packed ARGB pixels, so the finishing pass can work strip by strip on
 * a full-resolution bitmap without a second full-size copy of it. Implementations need not be
 * thread-safe: [CaptureFinish] reads and writes under one lock and computes outside it.
 */
interface PixelRows {
    val width: Int
    val height: Int

    /** Copies rows [y0, y0 + rows) into [dst] (row-major, [width] pixels per row). */
    fun read(y0: Int, rows: Int, dst: IntArray)

    /** Writes rows [y0, y0 + rows) from [src]. */
    fun write(y0: Int, rows: Int, src: IntArray)
}

/** [PixelRows] over an [ArgbFrame], for tests and for frames already in memory. */
class FrameRows(private val frame: ArgbFrame) : PixelRows {
    override val width: Int get() = frame.width
    override val height: Int get() = frame.height

    override fun read(y0: Int, rows: Int, dst: IntArray) {
        System.arraycopy(frame.pixels, y0 * frame.width, dst, 0, rows * frame.width)
    }

    override fun write(y0: Int, rows: Int, src: IntArray) {
        System.arraycopy(src, 0, frame.pixels, y0 * frame.width, rows * frame.width)
    }
}
