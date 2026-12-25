package com.presetcam.domain.scene

/** One object the detector sees: its box in the frame (0..1) and the detector's id for it across frames. */
data class Subject(val box: TrackBox, val id: Int?)

/** Picks which detected object a tap or a running track means (R 1.23.14). */
object SubjectMatch {
    /** A detected box wider or taller than this share of the frame is the background, not a subject. */
    const val MAX_SUBJECT = 0.85f

    /** The least overlap with the track for a detection with no matching id to continue it. */
    const val MIN_OVERLAP = 0.15f

    /**
     * The subject under a tap at ([x], [y]) (0..1): the smallest box holding the point, so a tap
     * on a face picks the person's box over a larger one behind them. Null when none holds it.
     */
    fun at(subjects: List<Subject>, x: Float, y: Float): Subject? =
        subjects.filter { it.isSubject && x in it.box.left..it.box.right && y in it.box.top..it.box.bottom }
            .minByOrNull { it.box.w * it.box.h }

    /**
     * The subject that continues the track at [current]: the one with [id] when the detector still
     * knows it, else the one overlapping [current] most (at least [MIN_OVERLAP]). Null when none does.
     */
    fun follow(subjects: List<Subject>, id: Int?, current: TrackBox): Subject? {
        val candidates = subjects.filter { it.isSubject }
        if (id != null) candidates.firstOrNull { it.id == id }?.let { return it }
        return candidates.map { it to overlap(it.box, current) }
            .filter { it.second >= MIN_OVERLAP }
            .maxByOrNull { it.second }?.first
    }

    /** Intersection over union of two boxes. */
    fun overlap(a: TrackBox, b: TrackBox): Float {
        val iw = (minOf(a.right, b.right) - maxOf(a.left, b.left)).coerceAtLeast(0f)
        val ih = (minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)).coerceAtLeast(0f)
        val inter = iw * ih
        val union = a.w * a.h + b.w * b.h - inter
        return if (union <= 0f) 0f else inter / union
    }

    private val Subject.isSubject: Boolean get() = box.w < MAX_SUBJECT && box.h < MAX_SUBJECT && box.w > 0f && box.h > 0f
}
