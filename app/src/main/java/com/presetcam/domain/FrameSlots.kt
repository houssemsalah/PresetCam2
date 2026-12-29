package com.presetcam.domain

/**
 * The latest small copy of the viewfinder, handed from the one thread that makes it (the GPU
 * filter's) to any number of readers (the histogram, tracking, Smart Auto, the looks strip...).
 *
 * The camera screen's timers used to ask the window for their own copies, and the window's render
 * thread worked through them one by one; when the screen went behind another, the main thread
 * waited for that whole queue before the window could stop (4 to 5 s on the CI emulator, Dec 29).
 * Now one copy is made beside the viewfinder's own drawing and every reader reads the newest one.
 *
 * A few items are kept and reused (making a new bitmap 30 times a second would churn memory): the
 * newest ([read] hands it out), the one being written, and ones readers still hold. An item is
 * never written while a reader holds it, and [release] runs only once nobody holds it. Items of an
 * older size are let go as soon as they are free. Thread-safe.
 */
class FrameSlots<T : Any>(private val capacity: Int = DEFAULT_CAPACITY, private val release: (T) -> Unit) {
    private val lock = Any()
    private val slots = ArrayList<Slot<T>>()
    private var front: Slot<T>? = null

    private class Slot<T>(val item: T, val key: Long) {
        var readers: Int = 0
        var claimed: Boolean = false
        var retired: Boolean = false
        var at: Long = 0L
    }

    /** Items made so far, for the tests and diagnostics. */
    var made: Int = 0
        private set

    /** Items alive now (not yet released). */
    val alive: Int get() = synchronized(lock) { slots.size }

    /**
     * An item of size [key] to write the next copy into, made with [make] when none is free, or
     * null when every item is busy (skip this copy). The producer must [publish] or [abandon] it.
     */
    fun claim(key: Long, make: () -> T): T? = synchronized(lock) {
        slots.filter { it.key != key && it !== front && !it.claimed }.forEach(::retire)
        val free = slots.firstOrNull { it.key == key && !it.retired && !it.claimed && it.readers == 0 && it !== front }
        val slot = free ?: if (slots.count { !it.retired } < capacity) Slot(make(), key).also { slots += it; made += 1 } else null
        slot?.claimed = true
        slot?.item
    }

    /** [item], just written at time [at], becomes the newest copy. */
    fun publish(item: T, at: Long) = synchronized(lock) {
        val slot = slots.firstOrNull { it.item === item && it.claimed } ?: return@synchronized
        slot.claimed = false
        slot.at = at
        val old = front
        front = slot
        if (old != null && old.key != slot.key) retire(old)
    }

    /** [item] was claimed but not written (the read-back failed): free it again. */
    fun abandon(item: T) = synchronized(lock) {
        slots.firstOrNull { it.item === item && it.claimed }?.claimed = false
    }

    /** When the newest copy was made, or null when there is none. */
    fun newestAt(): Long? = synchronized(lock) { front?.at }

    /**
     * Runs [block] on the newest copy if it was made at most [maxAgeMs] before [now]; null when there
     * is no such copy. The item stays held, never rewritten or released, until [block] returns, and
     * must not be kept after it.
     */
    fun <R> read(now: Long, maxAgeMs: Long, block: (T) -> R): R? {
        val slot = synchronized(lock) {
            val newest = front?.takeIf { now - it.at in 0..maxAgeMs } ?: return null
            newest.readers += 1
            newest
        }
        try {
            return block(slot.item)
        } finally {
            synchronized(lock) {
                slot.readers -= 1
                if (slot.retired && slot.readers == 0) drop(slot)
            }
        }
    }

    /** Forgets the newest copy and lets every item go once nobody holds it (the camera stopped). */
    fun clear() = synchronized(lock) {
        front = null
        slots.filter { !it.claimed }.forEach(::retire)
    }

    private fun retire(slot: Slot<T>) {
        slot.retired = true
        if (slot === front) front = null
        if (slot.readers == 0) drop(slot)
    }

    private fun drop(slot: Slot<T>) {
        if (slots.remove(slot)) release(slot.item)
    }

    companion object {
        /** The newest, the one being written and one a slow reader still holds. */
        const val DEFAULT_CAPACITY: Int = 3
    }
}
