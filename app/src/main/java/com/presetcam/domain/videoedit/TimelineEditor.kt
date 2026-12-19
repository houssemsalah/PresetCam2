package com.presetcam.domain.videoedit

import com.presetcam.domain.videoedit.EditResult.Applied
import com.presetcam.domain.videoedit.EditResult.Rejected

/** Which end of a clip a trim moves. */
enum class Edge { START, END }

/**
 * Every edit to a [Timeline]. Each call takes a timeline and returns a new one (or the reason it
 * can't), so the editor holds no state and is safe to call from any thread.
 *
 * Trims clamp instead of refusing, because they come from finger drags: dragging past the end of
 * the source simply stops at the end. Every result is passed through [normalise], so transitions
 * never get longer than their clips allow and the last clip never keeps a transition.
 */
class TimelineEditor(private val ids: IdGenerator = IdGenerator.RANDOM) {

    // ---- Sources ------------------------------------------------------------------------------

    fun addSource(timeline: Timeline, source: MediaSource): EditResult {
        val existing = timeline.source(source.id)
        if (existing != null) {
            return if (existing == source) Applied(timeline, EditKind.ADD_SOURCE)
            else Rejected(EditError.DUPLICATE_ID, source.id)
        }
        return applied(timeline.copy(sources = timeline.sources + source), EditKind.ADD_SOURCE, source.id)
    }

    /** Removes a source no clip uses any more. */
    fun removeSource(timeline: Timeline, sourceId: String): EditResult {
        if (timeline.source(sourceId) == null) return Rejected(EditError.UNKNOWN_SOURCE, sourceId)
        val used = timeline.clips.any { it.sourceId == sourceId } ||
            timeline.audioTracks.any { t -> t.clips.any { it.sourceId == sourceId } }
        if (used) return Rejected(EditError.SOURCE_IN_USE, sourceId)
        return applied(timeline.copy(sources = timeline.sources.filterNot { it.id == sourceId }), EditKind.REMOVE_SOURCE)
    }

    // ---- Picture clips ------------------------------------------------------------------------

    /**
     * Puts a clip of [sourceId] at [index] (default: the end). Without [sourceRange] the whole
     * video is used, or [MediaSource.DEFAULT_IMAGE_DURATION_US] for a photo.
     */
    fun insertClip(
        timeline: Timeline,
        sourceId: String,
        index: Int = timeline.clips.size,
        sourceRange: TimeRange? = null,
    ): EditResult {
        val source = timeline.source(sourceId) ?: return Rejected(EditError.UNKNOWN_SOURCE, sourceId)
        if (!source.hasVideo) return Rejected(EditError.WRONG_SOURCE_KIND, sourceId)
        if (index !in 0..timeline.clips.size) return Rejected(EditError.INDEX_OUT_OF_RANGE, "$index")
        val range = sourceRange ?: TimeRange(
            0L,
            if (source.kind == SourceKind.IMAGE) MediaSource.DEFAULT_IMAGE_DURATION_US else source.durationUs,
        )
        if (range.startUs < 0 || range.endUs > source.usableDurationUs) return Rejected(EditError.OUT_OF_SOURCE)
        if (range.durationUs < VideoClip.MIN_DURATION_US) return Rejected(EditError.TOO_SHORT)
        val clip = VideoClip(id = ids.next("clip"), sourceId = sourceId, sourceStartUs = range.startUs, sourceEndUs = range.endUs)
        val clips = timeline.clips.toMutableList().apply { add(index, clip) }
        return applied(timeline.copy(clips = clips), EditKind.ADD_CLIP, clip.id)
    }

    /** Removes a clip; the clips after it move up to close the gap. */
    fun removeClip(timeline: Timeline, clipId: String): EditResult {
        val i = timeline.clipIndex(clipId)
        if (i < 0) return Rejected(EditError.UNKNOWN_CLIP, clipId)
        return applied(timeline.copy(clips = timeline.clips.filterIndexed { j, _ -> j != i }), EditKind.REMOVE_CLIP)
    }

    /** Puts a copy of the clip right after it. */
    fun duplicateClip(timeline: Timeline, clipId: String): EditResult {
        val i = timeline.clipIndex(clipId)
        if (i < 0) return Rejected(EditError.UNKNOWN_CLIP, clipId)
        val copy = timeline.clips[i].copy(id = ids.next("clip"))
        val clips = timeline.clips.toMutableList().apply { add(i + 1, copy) }
        return applied(timeline.copy(clips = clips), EditKind.DUPLICATE_CLIP, copy.id)
    }

    /** Moves the clip at [fromIndex] so it ends up at [toIndex]. Its transition goes with it. */
    fun moveClip(timeline: Timeline, fromIndex: Int, toIndex: Int): EditResult {
        val n = timeline.clips.size
        if (fromIndex !in 0 until n || toIndex !in 0 until n) return Rejected(EditError.INDEX_OUT_OF_RANGE, "$fromIndex->$toIndex")
        if (fromIndex == toIndex) return Applied(timeline, EditKind.MOVE_CLIP)
        val clips = timeline.clips.toMutableList()
        val clip = clips.removeAt(fromIndex)
        clips.add(toIndex, clip)
        return applied(timeline.copy(clips = clips), EditKind.MOVE_CLIP)
    }

    /**
     * Moves one end of a clip by [timelineDeltaUs] of timeline time (positive is later). The move
     * is converted to source time with the clip's speed and stops at the source's ends and at
     * [VideoClip.MIN_DURATION_US].
     */
    fun trimClip(timeline: Timeline, clipId: String, edge: Edge, timelineDeltaUs: Long): EditResult {
        val i = timeline.clipIndex(clipId)
        if (i < 0) return Rejected(EditError.UNKNOWN_CLIP, clipId)
        val clip = timeline.clips[i]
        val source = timeline.source(clip.sourceId) ?: return Rejected(EditError.UNKNOWN_SOURCE, clip.sourceId)
        val delta = Speed.sourceDuration(timelineDeltaUs, clip.speed)
        val minSource = Speed.sourceDuration(VideoClip.MIN_DURATION_US, clip.speed)
        val trimmed = when (edge) {
            Edge.START -> clip.copy(
                sourceStartUs = (clip.sourceStartUs + delta).coerceIn(0L, clip.sourceEndUs - minSource),
            )
            Edge.END -> clip.copy(
                sourceEndUs = (clip.sourceEndUs + delta).coerceIn(clip.sourceStartUs + minSource, source.usableDurationUs),
            )
        }
        return applied(timeline.replaceClip(i, trimmed), EditKind.TRIM_CLIP)
    }

    /** Sets exactly which part of the source a clip uses. */
    fun setClipRange(timeline: Timeline, clipId: String, sourceRange: TimeRange): EditResult {
        val i = timeline.clipIndex(clipId)
        if (i < 0) return Rejected(EditError.UNKNOWN_CLIP, clipId)
        val clip = timeline.clips[i]
        val source = timeline.source(clip.sourceId) ?: return Rejected(EditError.UNKNOWN_SOURCE, clip.sourceId)
        if (sourceRange.startUs < 0 || sourceRange.endUs > source.usableDurationUs) return Rejected(EditError.OUT_OF_SOURCE)
        if (Speed.timelineDuration(sourceRange.durationUs, clip.speed) < VideoClip.MIN_DURATION_US) return Rejected(EditError.TOO_SHORT)
        return applied(
            timeline.replaceClip(i, clip.copy(sourceStartUs = sourceRange.startUs, sourceEndUs = sourceRange.endUs)),
            EditKind.TRIM_CLIP,
        )
    }

    /**
     * Cuts the clip under [timelineUs] in two. The second half gets a new id and keeps the
     * original's outgoing transition. Refused inside an overlapping transition, where two clips
     * are on screen, and too close to a clip's ends.
     */
    fun splitAt(timeline: Timeline, timelineUs: Long): EditResult {
        val inTransition = timeline.placedTransitions().any { it.transition.type.overlaps && timelineUs in it.range }
        if (inTransition) return Rejected(EditError.INSIDE_TRANSITION)
        val placed = timeline.placedClips().lastOrNull { timelineUs in it.range }
            ?: return Rejected(EditError.NOT_ON_A_CLIP)
        val offset = timelineUs - placed.startUs
        if (offset < VideoClip.MIN_DURATION_US || placed.clip.durationUs - offset < VideoClip.MIN_DURATION_US) {
            return Rejected(EditError.TOO_SHORT)
        }
        val clip = placed.clip
        val cut = clip.sourceTimeAt(offset)
        val first = clip.copy(sourceEndUs = cut, transitionOut = null)
        val second = clip.copy(id = ids.next("clip"), sourceStartUs = cut)
        val clips = timeline.clips.toMutableList().apply {
            set(placed.index, first)
            add(placed.index + 1, second)
        }
        return applied(timeline.copy(clips = clips), EditKind.SPLIT_CLIP, second.id)
    }

    /** Changes a clip's speed. The same part of the source is kept, so the clip gets longer or shorter. */
    fun setSpeed(timeline: Timeline, clipId: String, speed: Float): EditResult {
        val i = timeline.clipIndex(clipId)
        if (i < 0) return Rejected(EditError.UNKNOWN_CLIP, clipId)
        val clip = timeline.clips[i]
        val s = Speed.clamp(speed)
        if (Speed.timelineDuration(clip.sourceDurationUs, s) < VideoClip.MIN_DURATION_US) return Rejected(EditError.TOO_SHORT)
        return applied(timeline.replaceClip(i, clip.copy(speed = s)), EditKind.SPEED)
    }

    fun setClipVolume(timeline: Timeline, clipId: String, volume: Float): EditResult =
        updateClip(timeline, clipId, EditKind.VOLUME) { it.copy(volume = Gain.clamp(volume)) }

    fun setClipMuted(timeline: Timeline, clipId: String, muted: Boolean): EditResult =
        updateClip(timeline, clipId, EditKind.MUTE) { it.copy(muted = muted) }

    /**
     * Sets or clears ([transition] null) the transition from this clip to the next. The length is
     * shortened to fit both clips; a transition that can't reach [Transition.MIN_DURATION_US] is
     * refused as too short.
     */
    fun setTransition(timeline: Timeline, clipId: String, transition: Transition?): EditResult {
        val i = timeline.clipIndex(clipId)
        if (i < 0) return Rejected(EditError.UNKNOWN_CLIP, clipId)
        if (transition == null) return applied(timeline.replaceClip(i, timeline.clips[i].copy(transitionOut = null)), EditKind.TRANSITION)
        if (i == timeline.clips.lastIndex) return Rejected(EditError.LAST_CLIP)
        val max = Transition.maxDurationBetween(timeline.clips[i].durationUs, timeline.clips[i + 1].durationUs)
        if (max < Transition.MIN_DURATION_US) return Rejected(EditError.TOO_SHORT)
        val fitted = transition.copy(durationUs = transition.durationUs.coerceIn(Transition.MIN_DURATION_US, max))
        return applied(timeline.replaceClip(i, timeline.clips[i].copy(transitionOut = fitted)), EditKind.TRANSITION)
    }

    /** Puts the same transition on every cut (or clears them all), fitting each one to its clips. */
    fun setTransitionForAll(timeline: Timeline, transition: Transition?): EditResult {
        val clips = timeline.clips.mapIndexed { i, clip ->
            if (transition == null || i == timeline.clips.lastIndex) {
                clip.copy(transitionOut = null)
            } else {
                val max = Transition.maxDurationBetween(clip.durationUs, timeline.clips[i + 1].durationUs)
                if (max < Transition.MIN_DURATION_US) clip.copy(transitionOut = null)
                else clip.copy(transitionOut = transition.copy(durationUs = transition.durationUs.coerceIn(Transition.MIN_DURATION_US, max)))
            }
        }
        return applied(timeline.copy(clips = clips), EditKind.TRANSITION)
    }

    /**
     * Moves a clip's own sound to a new sound track, lined up with the picture, and mutes the
     * clip, so the sound can be trimmed, moved or kept while the picture changes.
     */
    fun detachAudio(timeline: Timeline, clipId: String): EditResult {
        val placed = timeline.placedClips().firstOrNull { it.clip.id == clipId }
            ?: return Rejected(EditError.UNKNOWN_CLIP, clipId)
        val source = timeline.source(placed.clip.sourceId) ?: return Rejected(EditError.UNKNOWN_SOURCE)
        if (!source.hasAudio) return Rejected(EditError.NO_AUDIO, source.id)
        val clip = placed.clip
        val audio = AudioClip(
            id = ids.next("audio"),
            sourceId = clip.sourceId,
            sourceStartUs = clip.sourceStartUs,
            sourceEndUs = clip.sourceEndUs,
            timelineStartUs = placed.startUs,
            volume = clip.volume,
            speed = clip.speed,
        )
        val track = AudioTrack(id = ids.next("track"), kind = AudioTrackKind.EFFECTS, clips = listOf(audio), ducksClipAudio = false)
        val muted = timeline.replaceClip(placed.index, clip.copy(muted = true))
        return applied(muted.copy(audioTracks = timeline.audioTracks + track), EditKind.DETACH_AUDIO, audio.id)
    }

    // ---- Sound tracks -------------------------------------------------------------------------

    fun addAudioTrack(timeline: Timeline, kind: AudioTrackKind): EditResult {
        val track = AudioTrack(id = ids.next("track"), kind = kind)
        return applied(timeline.copy(audioTracks = timeline.audioTracks + track), EditKind.ADD_AUDIO_TRACK, track.id)
    }

    fun removeAudioTrack(timeline: Timeline, trackId: String): EditResult {
        if (timeline.audioTrack(trackId) == null) return Rejected(EditError.UNKNOWN_TRACK, trackId)
        return applied(timeline.copy(audioTracks = timeline.audioTracks.filterNot { it.id == trackId }), EditKind.REMOVE_AUDIO_TRACK)
    }

    fun setTrackVolume(timeline: Timeline, trackId: String, volume: Float): EditResult =
        updateTrack(timeline, trackId) { it.copy(volume = Gain.clamp(volume)) }

    fun setTrackMuted(timeline: Timeline, trackId: String, muted: Boolean): EditResult =
        updateTrack(timeline, trackId) { it.copy(muted = muted) }

    /** Turns ducking on or off for a track; [duckGain] is the level the clips' own sound drops to. */
    fun setTrackDucking(timeline: Timeline, trackId: String, enabled: Boolean, duckGain: Float = AudioTrack.DEFAULT_DUCK_GAIN): EditResult =
        updateTrack(timeline, trackId) { it.copy(ducksClipAudio = enabled, duckGain = duckGain.coerceIn(0f, 1f)) }

    /** Places sound from [sourceId] at [timelineStartUs] on a track. Refused if it would overlap a clip there. */
    fun addAudioClip(
        timeline: Timeline,
        trackId: String,
        sourceId: String,
        timelineStartUs: Long,
        sourceRange: TimeRange? = null,
    ): EditResult {
        val track = timeline.audioTrack(trackId) ?: return Rejected(EditError.UNKNOWN_TRACK, trackId)
        val source = timeline.source(sourceId) ?: return Rejected(EditError.UNKNOWN_SOURCE, sourceId)
        if (!source.hasAudio) return Rejected(EditError.NO_AUDIO, sourceId)
        val range = sourceRange ?: TimeRange(0L, source.durationUs)
        if (range.startUs < 0 || range.endUs > source.durationUs) return Rejected(EditError.OUT_OF_SOURCE)
        if (range.durationUs < VideoClip.MIN_DURATION_US) return Rejected(EditError.TOO_SHORT)
        val clip = AudioClip(
            id = ids.next("audio"),
            sourceId = sourceId,
            sourceStartUs = range.startUs,
            sourceEndUs = range.endUs,
            timelineStartUs = timelineStartUs.coerceAtLeast(0L),
        )
        if (track.overlapsAny(clip)) return Rejected(EditError.OVERLAPS_AUDIO)
        return applied(timeline.replaceTrack(track.copy(clips = track.clips + clip)), EditKind.ADD_AUDIO_CLIP, clip.id)
    }

    fun removeAudioClip(timeline: Timeline, audioClipId: String): EditResult {
        val track = timeline.trackOf(audioClipId) ?: return Rejected(EditError.UNKNOWN_CLIP, audioClipId)
        return applied(timeline.replaceTrack(track.copy(clips = track.clips.filterNot { it.id == audioClipId })), EditKind.REMOVE_AUDIO_CLIP)
    }

    /** Moves a sound clip to [newStartUs], on another track when [toTrackId] is given. */
    fun moveAudioClip(timeline: Timeline, audioClipId: String, newStartUs: Long, toTrackId: String? = null): EditResult {
        val from = timeline.trackOf(audioClipId) ?: return Rejected(EditError.UNKNOWN_CLIP, audioClipId)
        val clip = from.clips.first { it.id == audioClipId }
        val moved = clip.copy(timelineStartUs = newStartUs.coerceAtLeast(0L))
        val targetId = toTrackId ?: from.id
        val strippedFrom = from.copy(clips = from.clips.filterNot { it.id == audioClipId })
        val base = timeline.replaceTrack(strippedFrom)
        val target = base.audioTrack(targetId) ?: return Rejected(EditError.UNKNOWN_TRACK, targetId)
        if (target.overlapsAny(moved)) return Rejected(EditError.OVERLAPS_AUDIO)
        return applied(base.replaceTrack(target.copy(clips = target.clips + moved)), EditKind.MOVE_AUDIO_CLIP)
    }

    /**
     * Moves one end of a sound clip by [timelineDeltaUs]. Trimming the start keeps the rest of the
     * sound where it was on the timeline. Stops at the source's ends; refused if the longer clip
     * would run into a neighbour.
     */
    fun trimAudioClip(timeline: Timeline, audioClipId: String, edge: Edge, timelineDeltaUs: Long): EditResult {
        val track = timeline.trackOf(audioClipId) ?: return Rejected(EditError.UNKNOWN_CLIP, audioClipId)
        val clip = track.clips.first { it.id == audioClipId }
        val source = timeline.source(clip.sourceId) ?: return Rejected(EditError.UNKNOWN_SOURCE, clip.sourceId)
        val minSource = Speed.sourceDuration(VideoClip.MIN_DURATION_US, clip.speed)
        val trimmed = when (edge) {
            Edge.START -> {
                // The timeline start can't go below 0, so cap the delta there first.
                val lowest = -Speed.timelineDuration(clip.sourceStartUs, clip.speed)
                val d = timelineDeltaUs.coerceAtLeast(maxOf(lowest, -clip.timelineStartUs))
                val newSourceStart = (clip.sourceStartUs + Speed.sourceDuration(d, clip.speed))
                    .coerceIn(0L, clip.sourceEndUs - minSource)
                val shift = Speed.timelineDuration(newSourceStart - clip.sourceStartUs, clip.speed)
                clip.copy(sourceStartUs = newSourceStart, timelineStartUs = (clip.timelineStartUs + shift).coerceAtLeast(0L))
            }
            Edge.END -> clip.copy(
                sourceEndUs = (clip.sourceEndUs + Speed.sourceDuration(timelineDeltaUs, clip.speed))
                    .coerceIn(clip.sourceStartUs + minSource, source.durationUs),
            )
        }
        val others = track.copy(clips = track.clips.filterNot { it.id == audioClipId })
        if (others.overlapsAny(trimmed)) return Rejected(EditError.OVERLAPS_AUDIO)
        return applied(timeline.replaceTrack(others.copy(clips = others.clips + fitFades(trimmed))), EditKind.TRIM_AUDIO_CLIP)
    }

    /** Cuts a sound clip in two at [timelineUs]. The fade-in stays on the first part, the fade-out on the second. */
    fun splitAudioClip(timeline: Timeline, audioClipId: String, timelineUs: Long): EditResult {
        val track = timeline.trackOf(audioClipId) ?: return Rejected(EditError.UNKNOWN_CLIP, audioClipId)
        val clip = track.clips.first { it.id == audioClipId }
        if (timelineUs !in clip.timelineRange) return Rejected(EditError.NOT_ON_A_CLIP)
        val offset = timelineUs - clip.timelineStartUs
        if (offset < VideoClip.MIN_DURATION_US || clip.durationUs - offset < VideoClip.MIN_DURATION_US) return Rejected(EditError.TOO_SHORT)
        val cut = clip.sourceStartUs + Speed.sourceDuration(offset, clip.speed)
        val first = fitFades(clip.copy(sourceEndUs = cut, fadeOutUs = 0L))
        val second = fitFades(clip.copy(id = ids.next("audio"), sourceStartUs = cut, timelineStartUs = timelineUs, fadeInUs = 0L))
        val clips = track.clips.filterNot { it.id == audioClipId } + first + second
        return applied(timeline.replaceTrack(track.copy(clips = clips)), EditKind.SPLIT_AUDIO_CLIP, second.id)
    }

    fun setAudioClipVolume(timeline: Timeline, audioClipId: String, volume: Float): EditResult =
        updateAudioClip(timeline, audioClipId, EditKind.AUDIO_VOLUME) { it.copy(volume = Gain.clamp(volume)) }

    /** Sets fade lengths. Together they are shortened to fit the clip. */
    fun setAudioFades(timeline: Timeline, audioClipId: String, fadeInUs: Long, fadeOutUs: Long): EditResult =
        updateAudioClip(timeline, audioClipId, EditKind.AUDIO_FADE) {
            fitFades(it.copy(fadeInUs = fadeInUs.coerceAtLeast(0L), fadeOutUs = fadeOutUs.coerceAtLeast(0L)))
        }

    // ---- Project ------------------------------------------------------------------------------

    fun setCanvas(timeline: Timeline, canvas: CanvasAspect, fitMode: FitMode = timeline.fitMode): EditResult =
        applied(timeline.copy(canvas = canvas, fitMode = fitMode), EditKind.CANVAS)

    fun setMasterVolume(timeline: Timeline, volume: Float): EditResult =
        applied(timeline.copy(masterVolume = Gain.clamp(volume)), EditKind.MASTER_VOLUME)

    // ---- Helpers ------------------------------------------------------------------------------

    private fun applied(timeline: Timeline, kind: EditKind, createdId: String? = null): Applied =
        Applied(normalise(timeline), kind, createdId)

    private fun updateClip(timeline: Timeline, clipId: String, kind: EditKind, change: (VideoClip) -> VideoClip): EditResult {
        val i = timeline.clipIndex(clipId)
        if (i < 0) return Rejected(EditError.UNKNOWN_CLIP, clipId)
        return applied(timeline.replaceClip(i, change(timeline.clips[i])), kind)
    }

    private fun updateTrack(timeline: Timeline, trackId: String, change: (AudioTrack) -> AudioTrack): EditResult {
        val track = timeline.audioTrack(trackId) ?: return Rejected(EditError.UNKNOWN_TRACK, trackId)
        return applied(timeline.replaceTrack(change(track)), EditKind.TRACK_SETTINGS)
    }

    private fun updateAudioClip(timeline: Timeline, audioClipId: String, kind: EditKind, change: (AudioClip) -> AudioClip): EditResult {
        val track = timeline.trackOf(audioClipId) ?: return Rejected(EditError.UNKNOWN_CLIP, audioClipId)
        return applied(timeline.replaceTrack(track.copy(clips = track.clips.map { if (it.id == audioClipId) change(it) else it })), kind)
    }

    companion object {
        /**
         * Makes a timeline consistent: the last clip has no transition, every transition fits its
         * two clips (or is dropped if it can't reach the minimum length), and sound clips are in
         * time order with fades that fit.
         */
        fun normalise(timeline: Timeline): Timeline {
            val clips = timeline.clips.mapIndexed { i, clip ->
                val t = clip.transitionOut ?: return@mapIndexed clip
                if (i == timeline.clips.lastIndex) return@mapIndexed clip.copy(transitionOut = null)
                val max = Transition.maxDurationBetween(clip.durationUs, timeline.clips[i + 1].durationUs)
                when {
                    max < Transition.MIN_DURATION_US -> clip.copy(transitionOut = null)
                    t.durationUs > max -> clip.copy(transitionOut = t.copy(durationUs = max))
                    else -> clip
                }
            }
            val tracks = timeline.audioTracks.map { track ->
                track.copy(clips = track.clips.map(::fitFades).sortedBy { it.timelineStartUs })
            }
            return timeline.copy(clips = clips, audioTracks = tracks)
        }

        /** Shortens fades so the fade-in and fade-out together fit in the clip. */
        internal fun fitFades(clip: AudioClip): AudioClip {
            val total = clip.fadeInUs + clip.fadeOutUs
            if (total <= clip.durationUs) return clip
            if (total == 0L) return clip
            val fadeIn = clip.fadeInUs * clip.durationUs / total
            return clip.copy(fadeInUs = fadeIn, fadeOutUs = clip.durationUs - fadeIn)
        }

        private fun Timeline.replaceClip(index: Int, clip: VideoClip): Timeline =
            copy(clips = clips.toMutableList().apply { set(index, clip) })

        private fun Timeline.replaceTrack(track: AudioTrack): Timeline =
            copy(audioTracks = audioTracks.map { if (it.id == track.id) track else it })

        private fun Timeline.trackOf(audioClipId: String): AudioTrack? =
            audioTracks.firstOrNull { t -> t.clips.any { it.id == audioClipId } }

        private fun AudioTrack.overlapsAny(clip: AudioClip): Boolean =
            clips.any { it.id != clip.id && it.timelineRange.overlaps(clip.timelineRange) }
    }
}
