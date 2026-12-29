package com.presetcam.diagnostics.recorder

/**
 * Drawn frames per screen (docs/design/crash-reporting.md, 6b): how many, how many took over 32 ms
 * (two frames at 60 Hz, a visible hitch) and how many over 700 ms (a frozen frame). Counted in
 * memory from the system's frame metrics and added to the version's counts at each heartbeat.
 */
class FrameCounts {
    private val byScreen = HashMap<String, LongArray>()

    @Synchronized
    fun add(screen: String, frameMs: Double) {
        val c = byScreen.getOrPut(key(screen)) { LongArray(3) }
        c[0]++
        if (frameMs > SLOW_MS) c[1]++
        if (frameMs > FROZEN_MS) c[2]++
    }

    /** The counts since the last drain, as "frames_<screen>_..." keys; zero counts are left out. */
    @Synchronized
    fun drain(): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        byScreen.forEach { (s, c) ->
            if (c[0] > 0) out["frames_${s}_all"] = c[0].toInt()
            if (c[1] > 0) out["frames_${s}_over_32ms"] = c[1].toInt()
            if (c[2] > 0) out["frames_${s}_over_700ms"] = c[2].toInt()
        }
        byScreen.clear()
        return out
    }

    companion object {
        const val SLOW_MS = 32.0
        const val FROZEN_MS = 700.0

        private fun key(screen: String): String = screen.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(24).ifEmpty { "other" }
    }
}
