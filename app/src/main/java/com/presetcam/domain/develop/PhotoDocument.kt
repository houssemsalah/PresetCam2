package com.presetcam.domain.develop

import com.presetcam.domain.Look
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.geometry.GeometrySettings
import kotlinx.serialization.Serializable

/**
 * Everything that has been done to one photo: the global [settings], the retouch and AI
 * [steps] that change pixels before them, and the history and named versions. Kept beside the
 * photo, so reopening it brings every slider back exactly where it was.
 */
@Serializable
data class EditState(
    val settings: DevelopSettings = DevelopSettings.DEFAULT,
    val steps: List<EditStep> = emptyList(),
    /** Crop, turns, flips and straighten, applied last. Older files have none and read back uncropped. */
    val geometry: GeometrySettings = GeometrySettings.NONE,
) {
    val isOriginal: Boolean get() = settings.isDefault && steps.isEmpty() && geometry == GeometrySettings.NONE
}

/** One entry of the history list: what changed, and the whole state after it. */
@Serializable
data class HistoryEntry(val label: String, val state: EditState, val at: Long = 0L)

/** A named snapshot the user can go back to or compare with. */
@Serializable
data class Version(val name: String, val state: EditState, val at: Long = 0L)

/**
 * The photo's edits with their history. [entries] runs oldest first and always starts with the
 * original; [position] is the entry shown now, so undo and redo move it and any new change
 * drops the entries after it, as in Lightroom.
 */
@Serializable
data class PhotoDocument(
    val entries: List<HistoryEntry> = listOf(HistoryEntry(ORIGINAL, EditState())),
    val position: Int = 0,
    val versions: List<Version> = emptyList(),
    /**
     * The look last picked by swiping on this photo in the viewer (UX analysis §B8), with its
     * strength 0..1 (the intensity slider only lowers a look). Null when none was picked. Older
     * files have neither field and read back as null and full strength.
     */
    val look: Look? = null,
    val lookStrength: Float = 1f,
) {
    init {
        require(entries.isNotEmpty()) { "History needs the original" }
        require(position in entries.indices) { "History position out of range" }
    }

    val current: EditState get() = entries[position].state
    val canUndo: Boolean get() = position > 0
    val canRedo: Boolean get() = position < entries.lastIndex

    /** Adds [state] as a new step labelled [label]; nothing happens when it equals the current state. */
    fun commit(label: String, state: EditState, at: Long = 0L): PhotoDocument {
        if (state == current) return this
        val kept = entries.take(position + 1)
        val next = (kept + HistoryEntry(label, state, at)).let { list ->
            // The original always stays first; the oldest steps after it go when the list is full.
            if (list.size <= MAX_ENTRIES) list else listOf(list.first()) + list.drop(list.size - MAX_ENTRIES + 1)
        }
        return copy(entries = next, position = next.lastIndex)
    }

    /** Commits one finished slider move (a drag, a typed value or a reset) as its own step. */
    fun commitSlider(param: DevelopParam, state: EditState, at: Long = 0L): PhotoDocument =
        commit("${DevelopSettings.fullLabel(param)} ${param.format(state.settings[param])}", state, at)

    fun undo(): PhotoDocument = if (canUndo) copy(position = position - 1) else this
    fun redo(): PhotoDocument = if (canRedo) copy(position = position + 1) else this

    /** Shows history entry [index]; later entries stay until the next change. */
    fun jumpTo(index: Int): PhotoDocument = if (index in entries.indices) copy(position = index) else this

    fun saveVersion(name: String, at: Long = 0L): PhotoDocument {
        val clean = name.trim().ifEmpty { "Version ${versions.size + 1}" }.take(MAX_NAME)
        return copy(versions = (versions.filter { it.name != clean } + Version(clean, current, at)).takeLast(MAX_VERSIONS))
    }

    fun deleteVersion(name: String): PhotoDocument = copy(versions = versions.filter { it.name != name })

    /** Applies [version] as a new history step, so going back to it can be undone too. */
    fun restore(version: Version, at: Long = 0L): PhotoDocument = commit("Restored ${version.name}", version.state, at)

    /** Remembers the swiped [look] and its [strength] (clamped to 0..1); null forgets it. */
    fun withLook(look: Look?, strength: Float): PhotoDocument =
        copy(look = look, lookStrength = if (strength.isNaN()) 1f else strength.coerceIn(0f, 1f))

    companion object {
        const val ORIGINAL: String = "Original"
        const val MAX_ENTRIES: Int = 200
        const val MAX_VERSIONS: Int = 30
        private const val MAX_NAME = 40
    }
}
