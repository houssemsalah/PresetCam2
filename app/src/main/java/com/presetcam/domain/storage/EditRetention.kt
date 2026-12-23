package com.presetcam.domain.storage

/**
 * Which saved edit files to let go of (R-032). Each photo's edits are a few kilobytes, and
 * losing them means the photo reopens with every slider back at zero. They used to be cut to
 * the newest 500, so a busy month of editing threw away older work without a word. Now only a
 * store past [BUDGET_BYTES] (thousands of photos) loses its oldest files, never the newest
 * [KEEP_ALWAYS].
 */
object EditRetention {
    data class Doc(val name: String, val bytes: Long, val modified: Long)

    const val BUDGET_BYTES: Long = 64L * 1024 * 1024
    const val KEEP_ALWAYS: Int = 2000

    fun toRemove(docs: List<Doc>): List<String> {
        var total = docs.sumOf { it.bytes }
        if (total <= BUDGET_BYTES) return emptyList()
        val oldestFirst = docs.sortedByDescending { it.modified }.drop(KEEP_ALWAYS).reversed()
        val out = ArrayList<String>()
        for (d in oldestFirst) {
            if (total <= BUDGET_BYTES) break
            out += d.name
            total -= d.bytes
        }
        return out
    }
}
