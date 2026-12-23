package com.presetcam.domain.develop

import com.presetcam.domain.Look
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.geometry.GeometrySettings
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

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
    /**
     * The look over the develop settings and its strength 0..1. Part of the state, so undo, redo,
     * the history list and versions bring it back with everything else (R-031). Older entries
     * have none.
     */
    val look: Look? = null,
    val lookStrength: Float = 1f,
    /**
     * An imported .cube style drawn in the look's place, by its style id (R-053); [look] is null
     * while it is set, and [lookStrength] is its strength. Older entries have none.
     */
    val lut: String? = null,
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
     * Where files written before looks joined the history (R-031) kept the look: outside the
     * history, so it applied at every step. It still applies until a look is next picked, which
     * moves it into the history and clears these.
     */
    @SerialName("look") val legacyLook: Look? = null,
    @SerialName("lookStrength") val legacyLookStrength: Float = 1f,
) {
    init {
        require(entries.isNotEmpty()) { "History needs the original" }
        require(position in entries.indices) { "History position out of range" }
    }

    val current: EditState get() = entries[position].state

    /**
     * The look shown now (UX analysis §B8): the current step's, or an older file's look, with its
     * strength 0..1 (the intensity slider only lowers a look). Null when none is picked.
     */
    val look: Look? get() = current.look ?: legacyLook
    val lookStrength: Float get() = if (current.look != null || current.lut != null) current.lookStrength else legacyLookStrength

    /** The imported .cube style shown now, by its style id; null when none (R-053). */
    val lut: String? get() = current.lut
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

    /**
     * Picks [look] at [strength] (clamped to 0..1) as a history step, so it can be undone; null
     * removes the look. Nothing is added when it is already the look shown.
     */
    fun withLook(look: Look?, strength: Float, at: Long = 0L): PhotoDocument {
        val amount = if (strength.isNaN()) 1f else strength.coerceIn(0f, 1f)
        val state = current.copy(look = look, lookStrength = if (look == null) 1f else amount, lut = null)
        val label = if (look == null) "No look" else "${look.label} ${(amount * 100).roundToInt()}%"
        if (current.lut == null && look == this.look && (look == null || amount == lookStrength)) return this
        return copy(legacyLook = null, legacyLookStrength = 1f).commit(label, state, at)
    }

    /**
     * Puts the imported .cube style [id] (called [name]) in the look's place at [strength], as a
     * history step (R-053); null removes it. Nothing is added when it is already shown so.
     */
    fun withLut(id: String?, name: String, strength: Float, at: Long = 0L): PhotoDocument {
        if (id == null) return if (current.lut == null) this else withLook(null, 1f, at)
        val amount = if (strength.isNaN()) 1f else strength.coerceIn(0f, 1f)
        if (id == current.lut && amount == current.lookStrength) return this
        val state = current.copy(look = null, lookStrength = amount, lut = id)
        return copy(legacyLook = null, legacyLookStrength = 1f).commit("$name ${(amount * 100).roundToInt()}%", state, at)
    }

    companion object {
        const val ORIGINAL: String = "Original"
        const val MAX_ENTRIES: Int = 200
        const val MAX_VERSIONS: Int = 30
        private const val MAX_NAME = 40
    }
}
