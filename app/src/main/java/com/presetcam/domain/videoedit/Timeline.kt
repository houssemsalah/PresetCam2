package com.presetcam.domain.videoedit

import kotlinx.serialization.Serializable

/** Shape of the finished video. ORIGINAL follows the first clip. */
@Serializable
enum class CanvasAspect(val widthRatio: Int, val heightRatio: Int) {
    ORIGINAL(0, 0),
    LANDSCAPE_16_9(16, 9),
    PORTRAIT_9_16(9, 16),
    SQUARE_1_1(1, 1),
    PORTRAIT_4_5(4, 5),
    CINEMA_21_9(21, 9),
}

/** How a clip whose shape differs from the canvas is placed: whole with bars, or cropped to fill. */
@Serializable
enum class FitMode { FIT, FILL }

/** A clip with its place on the timeline worked out. */
data class PlacedClip(
    val index: Int,
    val clip: VideoClip,
    val startUs: Long,
) {
    val endUs: Long get() = startUs + clip.durationUs
    val range: TimeRange get() = TimeRange(startUs, endUs)
}

/** The overlap or dip between two neighbouring clips, placed on the timeline. */
data class PlacedTransition(
    val outgoingIndex: Int,
    val transition: Transition,
    /** Where the transition starts and ends on the timeline. */
    val range: TimeRange,
)

/**
 * The whole edit, as one immutable value. Every edit makes a new [Timeline] (see
 * [TimelineEditor]), which keeps undo simple and lets the preview and the exporter read the same
 * state on any thread.
 */
@Serializable
data class Timeline(
    val sources: List<MediaSource> = emptyList(),
    val clips: List<VideoClip> = emptyList(),
    val audioTracks: List<AudioTrack> = emptyList(),
    val canvas: CanvasAspect = CanvasAspect.ORIGINAL,
    val fitMode: FitMode = FitMode.FIT,
    val masterVolume: Float = 1f,
    val formatVersion: Int = FORMAT_VERSION,
) {
    fun source(id: String): MediaSource? = sources.firstOrNull { it.id == id }

    fun clipIndex(clipId: String): Int = clips.indexOfFirst { it.id == clipId }

    fun clip(clipId: String): VideoClip? = clips.firstOrNull { it.id == clipId }

    fun audioTrack(trackId: String): AudioTrack? = audioTracks.firstOrNull { it.id == trackId }

    /** Clips with their start times. Overlapping transitions pull the next clip earlier. */
    fun placedClips(): List<PlacedClip> {
        val out = ArrayList<PlacedClip>(clips.size)
        var start = 0L
        clips.forEachIndexed { i, clip ->
            out += PlacedClip(i, clip, start)
            val overlap = if (i < clips.lastIndex) clip.transitionOut?.overlapUs ?: 0L else 0L
            start += clip.durationUs - overlap
        }
        return out
    }

    /** Transitions with their place on the timeline. A dip is centred on the cut. */
    fun placedTransitions(): List<PlacedTransition> {
        val placed = placedClips()
        val out = ArrayList<PlacedTransition>()
        for (i in 0 until placed.lastIndex) {
            val t = placed[i].clip.transitionOut ?: continue
            val cut = placed[i + 1].startUs
            val range = if (t.type.overlaps) {
                TimeRange(cut, cut + t.durationUs)
            } else {
                TimeRange(cut - t.durationUs / 2, cut - t.durationUs / 2 + t.durationUs)
            }
            out += PlacedTransition(i, t, range)
        }
        return out
    }

    /** Length of the picture track, which is the length of the finished video. */
    val durationUs: Long get() = placedClips().lastOrNull()?.endUs ?: 0L

    /** True when any clip uses a transition that plays two clips at once. */
    val hasOverlappingTransitions: Boolean
        get() = clips.dropLast(1).any { it.transitionOut?.type?.overlaps == true }

    companion object {
        /** Saved-project format. Raise it when a change is not backwards compatible. */
        const val FORMAT_VERSION: Int = 1
    }
}
