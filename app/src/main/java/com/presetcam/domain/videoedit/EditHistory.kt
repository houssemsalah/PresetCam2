package com.presetcam.domain.videoedit

/**
 * Undo and redo for the timeline, as an immutable value.
 *
 * Slider drags send many edits; give them the same [coalesceKey] (for example "volume:clip-3")
 * and they become one undo step. A different key, or [endGesture], starts a new step.
 * Edits that change nothing add no step.
 */
data class EditHistory(
    val present: Timeline,
    private val past: List<Step> = emptyList(),
    private val future: List<Step> = emptyList(),
    private val openKey: String? = null,
    val limit: Int = DEFAULT_LIMIT,
) {
    /** A timeline the user can go back to, and the edit that came after it. */
    data class Step(val timeline: Timeline, val kind: EditKind)

    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    /** The edit Undo would take back, for its label. */
    val undoKind: EditKind? get() = past.lastOrNull()?.kind

    /** The edit Redo would make again. */
    val redoKind: EditKind? get() = future.lastOrNull()?.kind

    val undoDepth: Int get() = past.size

    /** Records a result. A refused edit leaves the history as it was. */
    fun record(result: EditResult, coalesceKey: String? = null): EditHistory = when (result) {
        is EditResult.Rejected -> this
        is EditResult.Applied -> push(result.timeline, result.kind, coalesceKey)
    }

    fun push(timeline: Timeline, kind: EditKind, coalesceKey: String? = null): EditHistory {
        if (timeline == present) return this
        if (coalesceKey != null && coalesceKey == openKey && past.isNotEmpty()) {
            // Same gesture: replace the present, keep the step that was opened for it.
            return copy(present = timeline, future = emptyList())
        }
        val newPast = (past + Step(present, kind)).takeLast(limit)
        return copy(present = timeline, past = newPast, future = emptyList(), openKey = coalesceKey)
    }

    /** Closes a drag so the next edit with the same key is its own step. */
    fun endGesture(): EditHistory = if (openKey == null) this else copy(openKey = null)

    fun undo(): EditHistory {
        val step = past.lastOrNull() ?: return this
        return copy(
            present = step.timeline,
            past = past.dropLast(1),
            future = future + Step(present, step.kind),
            openKey = null,
        )
    }

    fun redo(): EditHistory {
        val step = future.lastOrNull() ?: return this
        return copy(
            present = step.timeline,
            past = past + Step(present, step.kind),
            future = future.dropLast(1),
            openKey = null,
        )
    }

    companion object {
        const val DEFAULT_LIMIT: Int = 100
    }
}
