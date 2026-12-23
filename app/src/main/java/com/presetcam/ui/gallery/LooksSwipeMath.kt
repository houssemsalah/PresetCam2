package com.presetcam.ui.gallery

import com.presetcam.domain.Look
import com.presetcam.domain.LookGroup
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The pure rules behind swiping between looks on a taken photo (UX analysis §B8), kept apart from
 * Compose so they are unit tested: when a swipe commits, which look it lands on, and how the
 * intensity slider (0–100 %, it only takes a look down, never past the look) is clamped, labelled
 * and reset.
 */
object LooksSwipeMath {
    /** A swipe past this share of the photo's width moves to the next look; less springs back. */
    const val COMMIT_FRACTION: Float = 0.30f

    /** A quick flick commits even when short, as in a pager. Pixels per second. */
    const val FLING_VELOCITY: Float = 1_200f

    /** A flick still has to travel a little, so a tap-with-wobble does not change the look. */
    const val FLING_MIN_FRACTION: Float = 0.06f

    /** Only looks: Original first, then every look in the order the camera lists them. */
    val looks: List<Look> = Look.entries.toList()

    /**
     * Where a finished drag lands. [dragPx] is how far the finger moved (negative = to the left,
     * which shows the next look), [widthPx] the photo's width on screen and [velocityPxPerSec] the
     * release speed. Returns +1 for the next look, -1 for the previous one and 0 to spring back.
     * There is no wrap: the first and last looks resist.
     */
    fun commitDirection(dragPx: Float, widthPx: Float, velocityPxPerSec: Float, current: Int, count: Int): Int {
        if (widthPx <= 0f || count <= 1 || dragPx == 0f) return 0
        val fraction = abs(dragPx) / widthPx
        val direction = if (dragPx < 0f) 1 else -1
        val flung = abs(velocityPxPerSec) >= FLING_VELOCITY &&
            fraction >= FLING_MIN_FRACTION &&
            (velocityPxPerSec < 0f) == (dragPx < 0f)
        if (fraction < COMMIT_FRACTION && !flung) return 0
        val target = current + direction
        return if (target in 0 until count) direction else 0
    }

    /**
     * How far a drag shows on screen: free inside the list, and only a third of the finger's
     * travel past the first or last look, so the edge is felt without a hard stop.
     */
    fun resistedDrag(dragPx: Float, widthPx: Float, current: Int, count: Int): Float {
        if (widthPx <= 0f) return 0f
        val clamped = dragPx.coerceIn(-widthPx, widthPx)
        val pastEnd = (clamped < 0f && current >= count - 1) || (clamped > 0f && current <= 0)
        return if (pastEnd) clamped * EDGE_RESISTANCE else clamped
    }

    /** The neighbour a drag reveals, or null at the ends (or with no drag). */
    fun neighbour(dragPx: Float, current: Int, count: Int): Int? {
        if (dragPx == 0f) return null
        val index = if (dragPx < 0f) current + 1 else current - 1
        return index.takeIf { it in 0 until count }
    }

    /** The intensity slider runs 0..1 (0–100 %); it only takes a look down, never past full. */
    fun clampIntensity(value: Float): Float = if (value.isNaN()) FULL else value.coerceIn(0f, FULL)

    /** Whole percent, as TalkBack and the label say it. */
    fun percent(intensity: Float): Int = (clampIntensity(intensity) * 100f).roundToInt()

    /** What TalkBack reads for the slider: "Intensity 60 percent". */
    fun spokenIntensity(intensity: Float): String = "Intensity ${percent(intensity)} percent"

    /** "Warm film 60 %", or just "Warm film" at full; used in the saved copy's EXIF and the summary. */
    fun lookLabel(look: Look, intensity: Float): String {
        val p = percent(intensity)
        return if (p >= 100) look.label else "${look.label} $p %"
    }

    /** The slider's double tap sets full intensity. */
    const val FULL: Float = 1f

    /** Two taps count as a double tap when the second goes down soon enough after the first lifts. */
    fun isDoubleTap(previousUpMs: Long, downMs: Long, timeoutMs: Long): Boolean =
        previousUpMs > 0L && downMs >= previousUpMs && downMs - previousUpMs <= timeoutMs

    /** Whether a look has anything to grade: Original is the photo itself. */
    fun changesPixels(look: Look, intensity: Float): Boolean = look != Look.NONE && clampIntensity(intensity) > 0f

    /** The filter chips over the strip, in order: All (null) first, then five groups. */
    val filters: List<LookGroup?> = listOf(null, LookGroup.WARM, LookGroup.VIVID, LookGroup.SOFT, LookGroup.CINEMATIC, LookGroup.BW)

    /** A chip's name: short, so six fit across a phone. */
    fun filterLabel(group: LookGroup?): String = when (group) {
        null -> "All"
        LookGroup.BW -> "B&W"
        else -> group.label
    }

    /** The looks a filter shows: Original always first, so there is always a way back to the photo itself. */
    fun visible(group: LookGroup?): List<Look> =
        if (group == null) looks else listOf(Look.NONE) + looks.filter { it != Look.NONE && it.group == group }

    /** The look to show after picking a filter: the current one if the filter has it, else the filter's first look. */
    fun afterFilter(current: Look, group: LookGroup?): Look {
        val shown = visible(group)
        return if (current in shown) current else shown.getOrElse(1) { Look.NONE }
    }

    /** Where the before/after line starts, as a share of the photo's width (the design's 36 %). */
    const val SPLIT_START: Float = 0.36f

    /** The line never goes right to an edge, so its handle stays on the photo. */
    fun clampSplit(value: Float): Float = if (value.isNaN()) SPLIT_START else value.coerceIn(SPLIT_MIN, 1f - SPLIT_MIN)

    /** A drag that starts this close to the line (in pixels, half the handle plus a margin) moves the line, not the look. */
    fun grabsSplit(fingerX: Float, splitX: Float, reachPx: Float): Boolean = abs(fingerX - splitX) <= reachPx

    private const val SPLIT_MIN = 0.04f
    private const val EDGE_RESISTANCE = 1f / 3f
}
