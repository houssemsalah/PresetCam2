package com.presetcam.domain

/**
 * Built-in preset ids that were renamed. Saved selections, built-in edits and imported files may
 * still carry an old id, so every place that reads an id maps it through [canonical]; the old id
 * is only used to find the defaults of the release that wrote it.
 */
object PresetIds {
    const val VIDEO_4K30: String = "builtin.video_4k30"

    /** Old id to current id. "builtin.video_4k60" named a 30 fps preset, so it was renamed in 0.7.1. */
    private val RENAMED: Map<String, String> = mapOf("builtin.video_4k60" to VIDEO_4K30)

    /** The current id for [id]: itself, or the id it was renamed to. */
    fun canonical(id: String): String = RENAMED[id] ?: id

    /** Ids [id] was known by in earlier releases. */
    fun legacyIdsOf(id: String): List<String> = RENAMED.filterValues { it == id }.keys.toList()
}
