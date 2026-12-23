package com.presetcam.domain.image

import kotlin.math.ceil

/**
 * Decides, before a memory-heavy job starts, whether it fits in the Java heap, instead of finding
 * out by OutOfMemoryError halfway through (R1: 23 out-of-memory errors in one test round, each
 * one a merge or retouch that fell back or crashed).
 *
 * Jobs describe their peak as a number of full-resolution 4-byte planes (a FloatArray or IntArray
 * the size of the image); the budget compares that with the heap the app may still allocate, keeps
 * [RESERVE_BYTES] free for the camera, the UI and fragmentation, and picks the largest working size
 * that fits. Pure, so the choice can be unit tested with any heap.
 */
object MemoryBudget {
    /** Bytes per pixel of one plane (Float or packed ARGB Int). */
    const val BYTES_PER_PIXEL: Long = 4L

    /** Kept free for the camera pipeline, the UI and allocator fragmentation. */
    const val RESERVE_BYTES: Long = 48L * 1024 * 1024

    /** Working scales tried in order: full size, half, quarter (per side). */
    val SCALES: List<Int> = listOf(1, 2, 4)

    /** The Java heap as the runtime reports it. [used] includes garbage not yet collected, so [free] errs low. */
    data class Heap(val max: Long, val used: Long) {
        val free: Long get() = (max - used).coerceAtLeast(0L)

        companion object {
            fun runtime(): Heap {
                val rt = Runtime.getRuntime()
                return Heap(rt.maxMemory(), rt.totalMemory() - rt.freeMemory())
            }
        }
    }

    fun planeBytes(width: Int, height: Int): Long = width.toLong() * height * BYTES_PER_PIXEL

    /** Bytes of [planes] full planes of a [width] x [height] image ([planes] may be fractional, e.g. 16-bit sums). */
    fun bytes(width: Int, height: Int, planes: Double): Long = ceil(planeBytes(width, height) * planes).toLong()

    /** True when [bytes] more can be allocated from [heap] with [reserve] left over. */
    fun fits(bytes: Long, heap: Heap, reserve: Long = RESERVE_BYTES): Boolean = bytes + reserve <= heap.free

    /**
     * How a job runs: at 1/[scale] of the frame size per side, with or without the optional
     * read-ahead ([prefetch]); [bytes] is its estimated peak.
     */
    data class Plan(val scale: Int, val prefetch: Boolean, val bytes: Long) {
        val reduced: Boolean get() = scale > 1
    }

    /**
     * The best plan for a [width] x [height] job whose peak is [planes]`(prefetch)` full planes:
     * full size with read-ahead, then full size without it, then half and quarter size. When even a
     * quarter does not fit, the quarter plan is returned anyway (the job's own OutOfMemoryError
     * handling is the last line).
     */
    fun plan(width: Int, height: Int, heap: Heap, reserve: Long = RESERVE_BYTES, planes: (prefetch: Boolean) -> Double): Plan {
        for (scale in SCALES) {
            val w = (width / scale).coerceAtLeast(1)
            val h = (height / scale).coerceAtLeast(1)
            for (prefetch in listOf(true, false)) {
                val need = bytes(w, h, planes(prefetch))
                if (fits(need, heap, reserve)) return Plan(scale, prefetch, need)
            }
        }
        val last = SCALES.last()
        return Plan(last, false, bytes((width / last).coerceAtLeast(1), (height / last).coerceAtLeast(1), planes(false)))
    }

    /** The largest working scale (1, 2, 4...) at which [planes] full planes of [width] x [height] fit, or null if none does. */
    fun scaleFor(width: Int, height: Int, planes: Double, heap: Heap, reserve: Long = RESERVE_BYTES): Int? =
        SCALES.firstOrNull { s -> fits(bytes((width / s).coerceAtLeast(1), (height / s).coerceAtLeast(1), planes), heap, reserve) }

    /** Megabytes, for logs. */
    /**
     * The largest frame, in pixels, whose merge needs [planes] full-size planes and still leaves
     * [reserve] of [heap] free: the size a merge runs at full resolution.
     */
    fun maxPixels(heap: Heap, planes: Double, reserve: Long = RESERVE_BYTES): Long {
        val room = heap.free - reserve
        if (room <= 0L || planes <= 0.0) return 0L
        return (room / (BYTES_PER_PIXEL * planes)).toLong()
    }

    fun mb(bytes: Long): Long = bytes / (1024 * 1024)
}
