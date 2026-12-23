package com.presetcam.domain.videoedit

/** How one clip hands over to the next when clips are joined into one video. */
enum class JoinTransition(val label: String, val type: TransitionType?) {
    CUT("Cut", null),
    FADE_BLACK("Fade through black", TransitionType.FADE_THROUGH_BLACK),
    FADE_WHITE("Fade through white", TransitionType.FADE_THROUGH_WHITE),
    ;

    /** The colour a dip passes through: 0 for black, 1 for white. */
    val dipColor: Float get() = if (this == FADE_WHITE) 1f else 0f
}

/** One clip in a join, with its length in microseconds. */
data class JoinClip(val id: Long, val durationUs: Long) {
    init {
        require(durationUs > 0) { "clip durationUs must be positive" }
    }
}

/**
 * Several clips joined into one video, in order, like the join in Samsung Gallery's Studio and
 * iMovie's simple timeline. Transitions are dips: the outgoing clip fades to a colour over the
 * first half and the incoming clip fades in from it over the second half, so no clip loses any
 * time and the length is the sum of the clips. Sound dips with the picture, so nothing clicks at
 * a cut. "Fade in and out" also fades the very start and end of the video.
 */
data class ClipJoin(
    val clips: List<JoinClip>,
    val transition: JoinTransition = JoinTransition.FADE_BLACK,
    val transitionUs: Long = LENGTHS_US[1],
    val fadeEnds: Boolean = true,
    val sound: Boolean = true,
) {
    init {
        require(transitionUs > 0) { "transitionUs must be positive" }
    }

    val canJoin: Boolean get() = clips.size >= MIN_CLIPS

    val totalUs: Long get() = clips.sumOf { it.durationUs }

    /** The clip at [from] moved to [to], the others keeping their order. */
    fun moved(from: Int, to: Int): ClipJoin {
        if (from !in clips.indices || to !in clips.indices || from == to) return this
        val list = clips.toMutableList()
        list.add(to, list.removeAt(from))
        return copy(clips = list)
    }

    fun removed(index: Int): ClipJoin = if (index !in clips.indices) this else copy(clips = clips.filterIndexed { i, _ -> i != index })

    /** How long clip [index] fades in from the dip colour at its start; 0 for a straight cut. */
    fun fadeInUs(index: Int): Long {
        val clip = clips.getOrNull(index) ?: return 0L
        val wanted = when {
            index == 0 -> if (fadeEnds) END_FADE_US else 0L
            transition == JoinTransition.CUT -> 0L
            else -> transitionUs / 2
        }
        return wanted.coerceAtMost(clip.durationUs / MAX_FADE_SHARE)
    }

    /** How long clip [index] fades out to the dip colour at its end; 0 for a straight cut. */
    fun fadeOutUs(index: Int): Long {
        val clip = clips.getOrNull(index) ?: return 0L
        val wanted = when {
            index == clips.lastIndex -> if (fadeEnds) END_FADE_US else 0L
            transition == JoinTransition.CUT -> 0L
            else -> transitionUs / 2
        }
        return wanted.coerceAtMost(clip.durationUs / MAX_FADE_SHARE)
    }

    /** The colour the start and end fades go through: the transition's, or black for cuts. */
    val dipColor: Float get() = transition.dipColor

    /** "3 clips · 0:42 · Fade through black". */
    fun summary(): String {
        val parts = mutableListOf("${clips.size} clips", QuickVideoEdit.clock(totalUs / 1_000L))
        parts += transition.label
        if (!sound) parts += "no sound"
        return parts.joinToString(" · ")
    }

    companion object {
        const val MIN_CLIPS = 2
        const val MAX_CLIPS = 20

        /** Transition lengths offered: half a second, one second and a second and a half. */
        val LENGTHS_US = listOf(500_000L, 1_000_000L, 1_500_000L)

        /** The start and end fades, when on. */
        const val END_FADE_US = 600_000L

        /** No fade takes more than a third of its clip, so short clips still show. */
        private const val MAX_FADE_SHARE = 3

        fun lengthLabel(us: Long): String {
            val tenths = us / 100_000L
            return if (tenths % 10 == 0L) "${tenths / 10} s" else "${tenths / 10}.${tenths % 10} s"
        }

        /**
         * How much of the clip shows at [timeUs] into it, from 0 (all dip colour, or silence) to 1,
         * with an eased curve so the dip doesn't look mechanical.
         */
        fun visibility(timeUs: Long, durationUs: Long, fadeInUs: Long, fadeOutUs: Long): Float {
            val t = timeUs.coerceIn(0L, durationUs)
            var v = 1f
            if (fadeInUs > 0 && t < fadeInUs) v = minOf(v, ease(t.toFloat() / fadeInUs))
            val left = durationUs - t
            if (fadeOutUs > 0 && left < fadeOutUs) v = minOf(v, ease(left.toFloat() / fadeOutUs))
            return v
        }

        private fun ease(x: Float): Float {
            val c = x.coerceIn(0f, 1f)
            return c * c * (3f - 2f * c)
        }
    }
}
