package com.presetcam.domain.videoedit

/**
 * The one-clip edit the gallery's video editor makes, like Samsung Gallery's and Photos' video
 * editors: trim, speed, sound off and rotate, plus the photo editor's look, Light and Colour tools
 * ([grade]) and a crop to a shape ([aspect]). Times are in the source video's milliseconds.
 * The original video is never changed; saving writes a new one.
 */
data class QuickVideoEdit(
    val durationMs: Long,
    val startMs: Long = 0L,
    val endMs: Long = durationMs,
    val speed: Float = 1f,
    val muted: Boolean = false,
    /** Clockwise, 0, 90, 180 or 270. */
    val rotation: Int = 0,
    /** Look, Light and Colour, as in the photo editor. */
    val grade: VideoGrade = VideoGrade.NONE,
    /** Shape of the saved video, cropped from the centre. */
    val aspect: VideoAspect = VideoAspect.ORIGINAL,
) {
    init {
        require(durationMs > 0L) { "A video has a length" }
    }

    /** How long the saved video will be. */
    val outputMs: Long get() = ((endMs - startMs) / speed).toLong()

    val trimmed: Boolean get() = startMs > 0L || endMs < durationMs

    val changed: Boolean get() = trimmed || speed != 1f || muted || rotation != 0 || !grade.isIdentity || aspect != VideoAspect.ORIGINAL

    /** Moves the start, keeping at least [MIN_LENGTH_MS] before the end. */
    fun withStart(ms: Long): QuickVideoEdit =
        copy(startMs = ms.coerceIn(0L, (endMs - minLength).coerceAtLeast(0L)))

    /** Moves the end, keeping at least [MIN_LENGTH_MS] after the start. */
    fun withEnd(ms: Long): QuickVideoEdit =
        copy(endMs = ms.coerceIn((startMs + minLength).coerceAtMost(durationMs), durationMs))

    fun withSpeed(value: Float): QuickVideoEdit = copy(speed = SPEEDS.minBy { kotlin.math.abs(it - value) })

    fun rotated(): QuickVideoEdit = copy(rotation = (rotation + 90) % 360)

    fun reset(): QuickVideoEdit = QuickVideoEdit(durationMs)

    /** Very short videos can still be trimmed, just not below half their length. */
    private val minLength: Long get() = MIN_LENGTH_MS.coerceAtMost(durationMs / 2)

    /** "What changed" for the save message, e.g. "Trimmed, 2x, no sound". */
    fun summary(): String = buildList {
        if (trimmed) add("trimmed")
        if (speed != 1f) add(speedLabel(speed))
        if (muted) add("no sound")
        if (rotation != 0) add("rotated")
        if (aspect != VideoAspect.ORIGINAL) add("cropped ${aspect.label}")
        addAll(grade.summary())
    }.joinToString(", ").replaceFirstChar { it.uppercase() }

    companion object {
        const val MIN_LENGTH_MS: Long = 500L
        val SPEEDS: List<Float> = listOf(0.25f, 0.5f, 1f, 1.5f, 2f, 4f)

        fun speedLabel(speed: Float): String =
            if (speed == speed.toInt().toFloat()) "${speed.toInt()}x" else "${speed}x"

        /** "1:05" or "0:07.4" under ten seconds, so a short trim still reads exactly. */
        fun clock(ms: Long): String {
            val total = ms.coerceAtLeast(0L)
            val minutes = total / 60_000
            val seconds = (total % 60_000) / 1_000
            return if (total < 10_000) {
                String.format(java.util.Locale.US, "%d:%02d.%d", minutes, seconds, (total % 1_000) / 100)
            } else {
                String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
            }
        }
    }
}
