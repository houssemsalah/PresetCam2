package com.presetcam.domain.videoedit

/** A clip and the source time to show from it. */
data class ClipFrame(val clip: VideoClip, val sourceUs: Long)

/** What the preview shows at one moment of the timeline. */
sealed interface FrameAt {
    /** Nothing: before 0, past the end, or an empty timeline. */
    data object Empty : FrameAt

    /** One clip, shown as is. */
    data class Single(val frame: ClipFrame) : FrameAt

    /**
     * Two clips at once during an overlapping transition. [progress] runs 0 to 1 and is already
     * eased; see [TransitionMath.overlay] for where to draw [incoming].
     */
    data class Blend(
        val outgoing: ClipFrame,
        val incoming: ClipFrame,
        val type: TransitionType,
        val progress: Float,
    ) : FrameAt

    /** One clip faded toward a colour during a dip; [amount] is 0 (clip) to 1 (solid colour). */
    data class Dip(val frame: ClipFrame, val toWhite: Boolean, val amount: Float) : FrameAt
}

/** Reads the timeline at a moment, for the preview, scrubbing and thumbnails. */
object TimelineQuery {

    fun frameAt(timeline: Timeline, timelineUs: Long): FrameAt {
        if (timelineUs < 0 || timelineUs >= timeline.durationUs) return FrameAt.Empty
        val placed = timeline.placedClips()
        for (pt in timeline.placedTransitions()) {
            if (timelineUs !in pt.range) continue
            val out = placed[pt.outgoingIndex]
            val inc = placed[pt.outgoingIndex + 1]
            val linear = (timelineUs - pt.range.startUs).toFloat() / pt.range.durationUs
            if (pt.transition.type.overlaps) {
                return FrameAt.Blend(
                    outgoing = ClipFrame(out.clip, out.clip.sourceTimeAt(timelineUs - out.startUs)),
                    incoming = ClipFrame(inc.clip, inc.clip.sourceTimeAt(timelineUs - inc.startUs)),
                    type = pt.transition.type,
                    progress = TransitionMath.ease(linear),
                )
            }
            val white = pt.transition.type == TransitionType.FADE_THROUGH_WHITE
            return if (timelineUs < inc.startUs) {
                FrameAt.Dip(ClipFrame(out.clip, out.clip.sourceTimeAt(timelineUs - out.startUs)), white, (linear * 2f).coerceIn(0f, 1f))
            } else {
                FrameAt.Dip(ClipFrame(inc.clip, inc.clip.sourceTimeAt(timelineUs - inc.startUs)), white, ((1f - linear) * 2f).coerceIn(0f, 1f))
            }
        }
        val pc = placed.lastOrNull { timelineUs >= it.startUs && timelineUs < it.endUs } ?: return FrameAt.Empty
        return FrameAt.Single(ClipFrame(pc.clip, pc.clip.sourceTimeAt(timelineUs - pc.startUs)))
    }

    /** Index of the clip under [timelineUs] (the incoming one inside a transition), or -1. */
    fun clipIndexAt(timeline: Timeline, timelineUs: Long): Int =
        timeline.placedClips().lastOrNull { timelineUs >= it.startUs && timelineUs < it.endUs }?.index ?: -1

    /** Timeline time where the clip starts, for jumping the playhead to it. */
    fun startOf(timeline: Timeline, clipId: String): Long? =
        timeline.placedClips().firstOrNull { it.clip.id == clipId }?.startUs

    /**
     * Times for a strip of [count] thumbnails across the timeline, one at the middle of each
     * equal slice, with the clip and source time each one shows.
     */
    fun thumbnailTimes(timeline: Timeline, count: Int): List<Pair<Long, ClipFrame>> {
        val duration = timeline.durationUs
        if (count <= 0 || duration <= 0) return emptyList()
        return (0 until count).mapNotNull { i ->
            val t = duration * (2L * i + 1) / (2L * count)
            val frame = when (val f = frameAt(timeline, t)) {
                is FrameAt.Single -> f.frame
                is FrameAt.Blend -> if (f.progress < 0.5f) f.outgoing else f.incoming
                is FrameAt.Dip -> f.frame
                FrameAt.Empty -> null
            }
            frame?.let { t to it }
        }
    }
}

/** Snaps a dragged time to nearby edges so clips line up exactly. */
object Snapping {
    /** Default pull distance: about a tenth of a second. */
    const val DEFAULT_TOLERANCE_US: Long = 100L * Us.PER_MS

    /** Times worth snapping to: 0, the end, clip and sound clip edges, and the playhead. */
    fun targets(timeline: Timeline, playheadUs: Long? = null, excludeAudioClipId: String? = null): List<Long> {
        val out = sortedSetOf(0L, timeline.durationUs)
        timeline.placedClips().forEach { out += it.startUs; out += it.endUs }
        timeline.audioTracks.forEach { track ->
            track.clips.filter { it.id != excludeAudioClipId }.forEach { out += it.timelineStartUs; out += it.timelineEndUs }
        }
        if (playheadUs != null) out += playheadUs
        return out.toList()
    }

    /** The nearest target within [toleranceUs] of [timeUs], or [timeUs] itself. */
    fun snap(timeUs: Long, targets: List<Long>, toleranceUs: Long = DEFAULT_TOLERANCE_US): Long {
        var best = timeUs
        var bestDistance = toleranceUs + 1
        for (t in targets) {
            val d = kotlin.math.abs(t - timeUs)
            if (d < bestDistance) {
                best = t
                bestDistance = d
            }
        }
        return best
    }
}
