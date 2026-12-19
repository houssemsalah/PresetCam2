package com.presetcam.domain.videoedit

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A gain at one moment. */
data class GainPoint(val timeUs: Long, val gain: Float)

/**
 * Gain over time as straight lines between points; before the first point and after the last,
 * the end values hold. One envelope drives the preview's volume and the exporter's gain
 * processor, so both sound the same.
 */
data class GainEnvelope(val points: List<GainPoint>) {
    init {
        require(points.isNotEmpty()) { "an envelope needs at least one point" }
        require(points.zipWithNext().all { (a, b) -> b.timeUs >= a.timeUs }) { "points must be in time order" }
    }

    fun gainAt(timeUs: Long): Float {
        if (timeUs <= points.first().timeUs) return points.first().gain
        if (timeUs >= points.last().timeUs) return points.last().gain
        val i = points.indexOfLast { it.timeUs <= timeUs }
        val a = points[i]
        val b = points[i + 1]
        if (b.timeUs == a.timeUs) return b.gain
        val f = (timeUs - a.timeUs).toFloat() / (b.timeUs - a.timeUs)
        return a.gain + (b.gain - a.gain) * f
    }

    /** True when the gain never changes, so the exporter can use a fixed volume. */
    val isConstant: Boolean get() = points.all { it.gain == points.first().gain }

    /** The same envelope with every time moved by [deltaUs]. */
    fun shift(deltaUs: Long): GainEnvelope = GainEnvelope(points.map { it.copy(timeUs = it.timeUs + deltaUs) })

    /** This envelope times [other], sampled at both sets of points. */
    operator fun times(other: GainEnvelope): GainEnvelope {
        val times = (points.map { it.timeUs } + other.points.map { it.timeUs }).distinct().sorted()
        return GainEnvelope(times.map { GainPoint(it, gainAt(it) * other.gainAt(it)) }).simplified()
    }

    /** Drops points that lie on the line between their neighbours. */
    fun simplified(): GainEnvelope {
        if (points.size <= 2) return this
        val out = ArrayList<GainPoint>(points.size)
        out += points.first()
        for (i in 1 until points.lastIndex) {
            val a = out.last()
            val p = points[i]
            val b = points[i + 1]
            val onLine = if (b.timeUs == a.timeUs) {
                p.gain == a.gain
            } else {
                val expected = a.gain + (b.gain - a.gain) * (p.timeUs - a.timeUs).toFloat() / (b.timeUs - a.timeUs)
                kotlin.math.abs(expected - p.gain) < 1e-4f
            }
            if (!onLine) out += p
        }
        out += points.last()
        return GainEnvelope(out)
    }

    companion object {
        fun constant(gain: Float): GainEnvelope = GainEnvelope(listOf(GainPoint(0L, gain)))
    }
}

/**
 * Works out the volume of every sound in the edit over time: the clips' own sound (with
 * crossfades at transitions, dips, and ducking under voiceovers) and the extra tracks (with
 * fades). All envelopes are in timeline time; shift them to an item's own time for export.
 */
object AudioMix {
    /** Steps used to draw an equal-power crossfade with straight lines. */
    private const val CURVE_STEPS = 8

    /** Envelope for the own sound of the clip at [clipIndex], over its place on the timeline. */
    fun clipAudioEnvelope(timeline: Timeline, clipIndex: Int): GainEnvelope {
        val placed = timeline.placedClips()
        val pc = placed[clipIndex]
        val clip = pc.clip
        val base = clip.effectiveVolume * timeline.masterVolume
        var env = GainEnvelope(listOf(GainPoint(pc.startUs, base), GainPoint(pc.endUs, base)))

        val transitions = timeline.placedTransitions()
        transitions.firstOrNull { it.outgoingIndex == clipIndex - 1 }?.let { env *= fadeIn(it, placed[clipIndex].startUs) }
        transitions.firstOrNull { it.outgoingIndex == clipIndex }?.let { env *= fadeOut(it, placed[clipIndex + 1].startUs) }

        duckingEnvelope(timeline, pc.range)?.let { env *= it }
        return env
    }

    /** Envelope for a sound clip on [track], over its place on the timeline. */
    fun audioClipEnvelope(timeline: Timeline, track: AudioTrack, clip: AudioClip): GainEnvelope {
        val g = clip.volume * track.effectiveVolume * timeline.masterVolume
        val start = clip.timelineStartUs
        val end = clip.timelineEndUs
        val pts = ArrayList<GainPoint>()
        pts += GainPoint(start, if (clip.fadeInUs > 0) 0f else g)
        if (clip.fadeInUs > 0) pts += GainPoint(start + clip.fadeInUs, g)
        if (clip.fadeOutUs > 0) pts += GainPoint(end - clip.fadeOutUs, g)
        pts += GainPoint(end, if (clip.fadeOutUs > 0) 0f else g)
        return GainEnvelope(pts.sortedBy { it.timeUs }).simplified()
    }

    /** The clips' own sound dips under every playing clip of a ducking track. Null when nothing ducks. */
    fun duckingEnvelope(timeline: Timeline, over: TimeRange): GainEnvelope? {
        val ranges = timeline.audioTracks
            .filter { it.ducksClipAudio && it.effectiveVolume > 0f }
            .flatMap { track -> track.clips.filter { it.volume > 0f }.map { it.timelineRange to track.duckGain } }
            .sortedBy { it.first.startUs }
        if (ranges.isEmpty()) return null
        // Merge ranges that touch once the ramps are added, keeping the deepest dip.
        val merged = ArrayList<Pair<TimeRange, Float>>()
        for ((r, g) in ranges) {
            val last = merged.lastOrNull()
            if (last != null && r.startUs - AudioTrack.DUCK_RAMP_US <= last.first.endUs + AudioTrack.DUCK_RAMP_US) {
                merged[merged.lastIndex] = TimeRange(last.first.startUs, maxOf(last.first.endUs, r.endUs)) to minOf(last.second, g)
            } else {
                merged += r to g
            }
        }
        val relevant = merged.filter { (r, _) ->
            r.startUs - AudioTrack.DUCK_RAMP_US < over.endUs && r.endUs + AudioTrack.DUCK_RAMP_US > over.startUs
        }
        if (relevant.isEmpty()) return null
        val pts = ArrayList<GainPoint>()
        for ((r, g) in relevant) {
            pts += GainPoint(r.startUs - AudioTrack.DUCK_RAMP_US, 1f)
            pts += GainPoint(r.startUs, g)
            pts += GainPoint(r.endUs, g)
            pts += GainPoint(r.endUs + AudioTrack.DUCK_RAMP_US, 1f)
        }
        return GainEnvelope(pts)
    }

    private fun fadeIn(t: PlacedTransition, cutUs: Long): GainEnvelope =
        if (t.transition.type.overlaps) {
            curve(t.range) { p -> sin(p * PI / 2).toFloat() }
        } else {
            GainEnvelope(listOf(GainPoint(cutUs, 0f), GainPoint(t.range.endUs, 1f)))
        }

    private fun fadeOut(t: PlacedTransition, cutUs: Long): GainEnvelope =
        if (t.transition.type.overlaps) {
            curve(t.range) { p -> cos(p * PI / 2).toFloat() }
        } else {
            GainEnvelope(listOf(GainPoint(t.range.startUs, 1f), GainPoint(cutUs, 0f)))
        }

    private fun curve(range: TimeRange, f: (Double) -> Float): GainEnvelope =
        GainEnvelope((0..CURVE_STEPS).map { s ->
            val p = s.toDouble() / CURVE_STEPS
            GainPoint(range.startUs + (range.durationUs * p).toLong(), f(p))
        })
}
