package com.presetcam.domain.videoedit

import java.util.UUID

/** Which kind of edit made a timeline, so the UI can name it in Undo and Redo. */
enum class EditKind {
    ADD_SOURCE, REMOVE_SOURCE,
    ADD_CLIP, REMOVE_CLIP, DUPLICATE_CLIP, MOVE_CLIP, TRIM_CLIP, SPLIT_CLIP,
    SPEED, VOLUME, MUTE, TRANSITION, DETACH_AUDIO,
    ADD_AUDIO_TRACK, REMOVE_AUDIO_TRACK, ADD_AUDIO_CLIP, REMOVE_AUDIO_CLIP, MOVE_AUDIO_CLIP,
    TRIM_AUDIO_CLIP, SPLIT_AUDIO_CLIP, AUDIO_FADE, AUDIO_VOLUME, TRACK_SETTINGS,
    CANVAS, MASTER_VOLUME,
}

/** Why an edit was refused. The timeline is unchanged when this comes back. */
enum class EditError {
    UNKNOWN_SOURCE,
    UNKNOWN_CLIP,
    UNKNOWN_TRACK,
    DUPLICATE_ID,
    WRONG_SOURCE_KIND,
    NO_AUDIO,
    OUT_OF_SOURCE,
    TOO_SHORT,
    NOT_ON_A_CLIP,
    INSIDE_TRANSITION,
    LAST_CLIP,
    OVERLAPS_AUDIO,
    INDEX_OUT_OF_RANGE,
    SOURCE_IN_USE,
}

/** Outcome of one edit: the new timeline, or the reason it could not be made. */
sealed interface EditResult {
    data class Applied(
        val timeline: Timeline,
        val kind: EditKind,
        /** Id of the clip or track the edit created, if it created one. */
        val createdId: String? = null,
    ) : EditResult

    data class Rejected(val error: EditError, val detail: String = "") : EditResult

    /** The new timeline, or [fallback] when the edit was refused. */
    fun timelineOr(fallback: Timeline): Timeline = (this as? Applied)?.timeline ?: fallback
}

/** Makes ids for new clips and tracks. Tests pass a counter so ids are predictable. */
fun interface IdGenerator {
    fun next(prefix: String): String

    companion object {
        val RANDOM: IdGenerator = IdGenerator { prefix -> "$prefix-${UUID.randomUUID()}" }

        /** prefix-1, prefix-2, ... with one counter for all prefixes. */
        fun sequential(): IdGenerator {
            var n = 0
            return IdGenerator { prefix -> "$prefix-${++n}" }
        }
    }
}
