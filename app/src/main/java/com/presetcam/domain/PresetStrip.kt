package com.presetcam.domain

/**
 * What the camera's preset strip shows (UX analysis §B1): the favourites, with no limit, and
 * the selected preset when it isn't one, so the preset in use never disappears. Everything
 * else is in the All sheet.
 */
object PresetStrip {

    data class Entry(val preset: CameraPreset, val starred: Boolean)

    /**
     * Strip entries from [visible] (the presets for the current camera and mode), in their
     * order. A selected preset that isn't a favourite comes first, unstarred.
     */
    fun entries(visible: List<CameraPreset>, selectedId: String?): List<Entry> {
        val starred = visible.filter { it.favourite }
        val selected = visible.firstOrNull { it.id == selectedId }?.takeIf { !it.favourite }
        return listOfNotNull(selected?.let { Entry(it, starred = false) }) + starred.map { Entry(it, starred = true) }
    }
}
