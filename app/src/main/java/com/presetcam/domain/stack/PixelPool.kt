package com.presetcam.domain.stack

/**
 * Reuses the pixel arrays of a burst's frames. Each 12 MP frame needs a 50 MB array; making a new one
 * for every frame of a 12-frame Night burst left the collector freeing 600 MB during the merge. A
 * merged frame's array goes back here and the next frame is decoded into it. [keep] caps how many
 * spare arrays are held, and [clear] drops them (and runs [onClear], where the app frees its reused
 * bitmap) before the finishing step needs the memory.
 */
class PixelPool(private val keep: Int = DEFAULT_KEEP, private val onClear: () -> Unit = {}) {
    private val free = ArrayDeque<IntArray>()

    /** Arrays handed out again instead of made new; for the merge report. */
    var reused: Int = 0
        private set

    /** An array of exactly [size] pixels, reused when one is free. Its old contents are not cleared. */
    @Synchronized
    fun take(size: Int): IntArray {
        val iterator = free.iterator()
        while (iterator.hasNext()) {
            val array = iterator.next()
            if (array.size == size) {
                iterator.remove()
                reused++
                return array
            }
        }
        return IntArray(size)
    }

    /** Hands [array] back once nothing reads it any more. */
    @Synchronized
    fun give(array: IntArray) {
        if (keep <= 0 || free.any { it === array }) return
        if (free.size >= keep) free.removeFirst()
        free.addLast(array)
    }

    /** Spare arrays held now. */
    @Synchronized
    fun held(): Int = free.size

    @Synchronized
    fun clear() {
        free.clear()
        onClear()
    }

    companion object {
        /** The frame being merged and the one read ahead: two arrays cover a whole burst. */
        const val DEFAULT_KEEP: Int = 2
    }
}
