package com.presetcam.domain.videoedit

/**
 * A timeline turned into the shape Media3 Transformer exports: lanes of items played back to
 * back (one Media3 EditedMediaItemSequence each), gaps between them, and the transition windows a
 * compositor needs. Building the plan is pure Kotlin and fully tested; `MEDIA3_EXPORT_PLAN.md` in
 * this package says how each part maps to Media3 classes.
 *
 * Picture: with no overlapping transition, every clip goes on one lane. With overlapping
 * transitions the clips alternate between two lanes (A/B roll), so the end of one clip and the
 * start of the next play at the same time and the compositor blends them.
 */
data class ExportPlan(
    val settings: ExportSettings,
    val outputSize: OutputSize,
    val videoBitrate: Int,
    val durationUs: Long,
    val videoLanes: List<Lane>,
    /** One lane per extra sound track that has anything audible in the video's span. */
    val audioLanes: List<Lane>,
    val transitions: List<TransitionWindow>,
    val keepHdr: Boolean,
    val warnings: Set<ExportWarning>,
    val estimatedBytes: Long,
) {
    /**
     * How to draw [lane] at [timelineUs]: what a Media3 VideoCompositorSettings returns from
     * getOverlaySettings. [higherLaneOnTop] says which lane the compositor draws last; check it
     * against the Media3 version in use and flip it if lane 0 is drawn on top.
     */
    fun lanePlacement(lane: Int, timelineUs: Long, higherLaneOnTop: Boolean = true): LanePlacement {
        val w = transitions.firstOrNull { timelineUs >= it.startUs && timelineUs < it.endUs } ?: return LanePlacement()
        if (lane != w.outgoingLane && lane != w.incomingLane) return LanePlacement()
        val progress = TransitionMath.ease((timelineUs - w.startUs).toFloat() / (w.endUs - w.startUs))
        val o = TransitionMath.overlay(w.type, progress)
        val incomingOnTop = (w.incomingLane > w.outgoingLane) == higherLaneOnTop
        val fades = TransitionMath.fades(w.type)
        return if (lane == w.incomingLane) {
            LanePlacement(
                // Only the lane on top can fade; with the incoming lane underneath, the outgoing one fades out instead.
                alpha = if (incomingOnTop) o.incomingAlpha else 1f,
                translateX = o.incomingTranslateX,
                translateY = o.incomingTranslateY,
                scale = o.incomingScale,
                wipeFraction = if (incomingOnTop) o.wipeFraction else null,
                wipeFromLeft = o.wipeFromLeft,
            )
        } else {
            LanePlacement(
                alpha = if (!incomingOnTop && fades) 1f - o.incomingAlpha else o.outgoingAlpha,
                translateX = o.outgoingTranslateX,
                translateY = o.outgoingTranslateY,
                // A wipe with the outgoing lane on top shows only the part not yet wiped.
                wipeFraction = if (!incomingOnTop) o.wipeFraction?.let { 1f - it } else null,
                wipeFromLeft = !o.wipeFromLeft,
            )
        }
    }
}

/** Drawing settings for one lane at one moment. */
data class LanePlacement(
    val alpha: Float = 1f,
    val translateX: Float = 0f,
    val translateY: Float = 0f,
    val scale: Float = 1f,
    /** Share of the lane to show, from the [wipeFromLeft] side; null shows all of it. */
    val wipeFraction: Float? = null,
    val wipeFromLeft: Boolean = true,
)

/** A row of items played back to back. */
data class Lane(val index: Int, val items: List<LaneItem>) {
    val durationUs: Long get() = items.sumOf { it.durationUs }
}

sealed interface LaneItem {
    /** Length in the finished video. */
    val durationUs: Long

    /** Silence and nothing on screen (Media3: a gap in the sequence). */
    data class Gap(override val durationUs: Long) : LaneItem

    /**
     * A picture clip. [sourceStartUs]..[sourceEndUs] is the clipping range in the file,
     * played at [speed]. [gain] is in the item's own output time (0 at the item's start);
     * [removeAudio] is set when the clip is silent all through.
     */
    data class Video(
        val clipId: String,
        val sourceUri: String,
        val sourceKind: SourceKind,
        val sourceStartUs: Long,
        val sourceEndUs: Long,
        val speed: Float,
        val timelineStartUs: Long,
        override val durationUs: Long,
        val removeAudio: Boolean,
        val gain: GainEnvelope,
        /** Fade in from a colour over the first part of the item. */
        val dipIn: Dip? = null,
        /** Fade out to a colour over the last part of the item. */
        val dipOut: Dip? = null,
    ) : LaneItem

    /** A sound clip from an extra track, with its gain in its own output time. */
    data class Audio(
        val clipId: String,
        val sourceUri: String,
        val sourceStartUs: Long,
        val sourceEndUs: Long,
        val speed: Float,
        val timelineStartUs: Long,
        override val durationUs: Long,
        val gain: GainEnvelope,
    ) : LaneItem
}

/** Half of a dip transition, carried by one clip. */
data class Dip(val toWhite: Boolean, val durationUs: Long)

/** An overlapping transition between two lanes. */
data class TransitionWindow(
    val type: TransitionType,
    val startUs: Long,
    val endUs: Long,
    val outgoingLane: Int,
    val incomingLane: Int,
) {
    /** Wipes need a mask shader on top of Media3's overlay settings. */
    val needsMaskShader: Boolean get() = !TransitionMath.drawnByCompositor(type)
}

/** Things the export sheet should tell the user before starting. */
enum class ExportWarning {
    /** Sound clips running past the end of the video were cut at the end. */
    AUDIO_PAST_END_TRIMMED,

    /** HDR was asked for but needs HEVC; the video will be tone-mapped to SDR. */
    HDR_NEEDS_HEVC,

    /** HDR and SDR clips are mixed, so the video is tone-mapped to SDR. */
    HDR_MIXED_TONE_MAPPED,

    /** The export is larger than every clip, so it will look softer than its size suggests. */
    UPSCALED,

    /** The frame rate is higher than every clip's, so frames will repeat. */
    FRAME_RATE_ABOVE_SOURCES,

    /** Over 4 GB. */
    LARGE_FILE,

    /** A wipe needs the mask shader; until it exists the exporter draws a crossfade. */
    WIPE_NEEDS_SHADER,
}

sealed interface ExportPlanResult {
    data class Ready(val plan: ExportPlan) : ExportPlanResult

    data class Invalid(val reason: Reason, val detail: String = "") : ExportPlanResult

    enum class Reason { EMPTY_TIMELINE, MISSING_SOURCE }
}

object ExportPlanner {
    private const val LARGE_FILE_BYTES = 4L * 1024 * 1024 * 1024

    fun plan(timeline: Timeline, settings: ExportSettings): ExportPlanResult {
        if (timeline.clips.isEmpty()) return ExportPlanResult.Invalid(ExportPlanResult.Reason.EMPTY_TIMELINE)
        val missing = (timeline.clips.map { it.sourceId } + timeline.audioTracks.flatMap { t -> t.clips.map { it.sourceId } })
            .firstOrNull { timeline.source(it) == null }
        if (missing != null) return ExportPlanResult.Invalid(ExportPlanResult.Reason.MISSING_SOURCE, missing)

        val warnings = linkedSetOf<ExportWarning>()
        val duration = timeline.durationUs
        val placed = timeline.placedClips()
        val transitions = timeline.placedTransitions()

        // A/B roll: switch lanes at every overlapping transition.
        val laneOf = IntArray(placed.size)
        for (i in 1 until placed.size) {
            val overlaps = placed[i - 1].clip.transitionOut?.type?.overlaps == true
            laneOf[i] = if (overlaps) 1 - laneOf[i - 1] else laneOf[i - 1]
        }

        val videoItems = placed.map { pc ->
            val source = timeline.source(pc.clip.sourceId)!!
            val gain = AudioMix.clipAudioEnvelope(timeline, pc.index).shift(-pc.startUs)
            val silent = !source.hasAudio || gain.points.all { it.gain == 0f }
            val inT = transitions.firstOrNull { it.outgoingIndex == pc.index - 1 }?.transition
            val outT = transitions.firstOrNull { it.outgoingIndex == pc.index }?.transition
            LaneItem.Video(
                clipId = pc.clip.id,
                sourceUri = source.uri,
                sourceKind = source.kind,
                sourceStartUs = pc.clip.sourceStartUs,
                sourceEndUs = pc.clip.sourceEndUs,
                speed = pc.clip.speed,
                timelineStartUs = pc.startUs,
                durationUs = pc.clip.durationUs,
                removeAudio = silent,
                gain = gain,
                dipIn = inT?.takeIf { !it.type.overlaps }?.let { Dip(it.type == TransitionType.FADE_THROUGH_WHITE, it.durationUs / 2) },
                dipOut = outT?.takeIf { !it.type.overlaps }?.let { Dip(it.type == TransitionType.FADE_THROUGH_WHITE, it.durationUs - it.durationUs / 2) },
            )
        }
        val laneCount = if (laneOf.any { it == 1 }) 2 else 1
        val videoLanes = (0 until laneCount).map { lane ->
            Lane(lane, withGaps(videoItems.filterIndexed { i, _ -> laneOf[i] == lane }.map { it.timelineStartUs to it }))
        }

        val windows = transitions.filter { it.transition.type.overlaps }.map {
            TransitionWindow(it.transition.type, it.range.startUs, it.range.endUs, laneOf[it.outgoingIndex], laneOf[it.outgoingIndex + 1])
        }
        if (windows.any { it.needsMaskShader }) warnings += ExportWarning.WIPE_NEEDS_SHADER

        val audioLanes = timeline.audioTracks.filter { it.effectiveVolume > 0f }.mapNotNull { track ->
            val items = track.clips.mapNotNull { clip ->
                if (clip.timelineStartUs >= duration) {
                    warnings += ExportWarning.AUDIO_PAST_END_TRIMMED
                    return@mapNotNull null
                }
                val source = timeline.source(clip.sourceId)!!
                var end = clip.sourceEndUs
                var length = clip.durationUs
                if (clip.timelineEndUs > duration) {
                    warnings += ExportWarning.AUDIO_PAST_END_TRIMMED
                    length = duration - clip.timelineStartUs
                    end = clip.sourceStartUs + Speed.sourceDuration(length, clip.speed)
                }
                val gain = AudioMix.audioClipEnvelope(timeline, track, clip).shift(-clip.timelineStartUs)
                clip.timelineStartUs to LaneItem.Audio(clip.id, source.uri, clip.sourceStartUs, end, clip.speed, clip.timelineStartUs, length, gain)
            }
            if (items.isEmpty()) null else items
        }.mapIndexed { i, items -> Lane(i, withGaps(items)) }

        val keepHdr = decideHdr(timeline, settings, warnings)
        val size = ExportMath.outputSize(timeline, settings.resolution)
        val bitrate = settings.videoBitrate ?: ExportMath.autoBitrate(size, settings.frameRate, settings.codec)
        val usedVideo = placed.mapNotNull { timeline.source(it.clip.sourceId) }.filter { it.kind == SourceKind.VIDEO }
        if (usedVideo.isNotEmpty()) {
            val largestShort = usedVideo.maxOf { minOf(it.displayWidth, it.displayHeight) }
            if (largestShort in 1 until minOf(size.width, size.height)) warnings += ExportWarning.UPSCALED
            val fastest = usedVideo.maxOf { it.frameRate }
            if (fastest > 0f && settings.frameRate > fastest + 0.5f) warnings += ExportWarning.FRAME_RATE_ABOVE_SOURCES
        }
        val bytes = ExportMath.estimatedBytes(duration, bitrate, settings.audioBitrate)
        if (bytes > LARGE_FILE_BYTES) warnings += ExportWarning.LARGE_FILE

        return ExportPlanResult.Ready(
            ExportPlan(
                settings = settings,
                outputSize = size,
                videoBitrate = bitrate,
                durationUs = duration,
                videoLanes = videoLanes,
                audioLanes = audioLanes,
                transitions = windows,
                keepHdr = keepHdr,
                warnings = warnings,
                estimatedBytes = bytes,
            ),
        )
    }

    private fun decideHdr(timeline: Timeline, settings: ExportSettings, warnings: MutableSet<ExportWarning>): Boolean {
        val used = timeline.clips.mapNotNull { timeline.source(it.sourceId) }
        val anyHdr = used.any { it.isHdr }
        val allHdr = used.isNotEmpty() && used.all { it.isHdr }
        return when (settings.hdrMode) {
            HdrMode.TONE_MAP_TO_SDR -> false
            HdrMode.AUTO -> {
                if (anyHdr && !allHdr) warnings += ExportWarning.HDR_MIXED_TONE_MAPPED
                allHdr && settings.codec == VideoCodec.HEVC
            }
            HdrMode.KEEP_HDR -> when {
                !anyHdr -> false
                settings.codec != VideoCodec.HEVC -> {
                    warnings += ExportWarning.HDR_NEEDS_HEVC
                    false
                }
                !allHdr -> {
                    warnings += ExportWarning.HDR_MIXED_TONE_MAPPED
                    false
                }
                else -> true
            }
        }
    }

    /** Lays items out back to back, putting a gap wherever an item starts later than the last one ended. */
    private fun withGaps(items: List<Pair<Long, LaneItem>>): List<LaneItem> {
        val out = ArrayList<LaneItem>()
        var cursor = 0L
        for ((start, item) in items.sortedBy { it.first }) {
            if (start > cursor) out += LaneItem.Gap(start - cursor)
            out += item
            cursor = start + item.durationUs
        }
        return out
    }
}
