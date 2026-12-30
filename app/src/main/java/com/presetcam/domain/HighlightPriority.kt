package com.presetcam.domain

import com.presetcam.domain.stack.MultiFrame

/**
 * Highlight-priority metering (spec B-14). The phone's meter averages the frame, so a small
 * bright subject on a dark field (stage lights, neon, a lit face at night) is overexposed. The
 * vendor exposes no highlight-weighted metering to apps, so Lumora reads the viewfinder
 * histogram and lowers exposure compensation in third-stop steps while a share of the frame
 * clips, and gives it back once nothing would clip any more.
 *
 * Two profiles:
 * - [NIGHT]: auto-exposure night photo presets without vendor Night processing.
 * - [PORTRAIT] (IQ11): the phone's Portrait processing (Bokeh). Its own meter weights the face and
 *   nothing after it protects the highlights (the finishing pass is off for vendor photos), so a
 *   white wall behind the face blew out: PRE-SHOT-21, ISO 800 at 1/30 s, 15% of the frame at 255,
 *   where the Photo-mode selfies of the same room 7 s earlier metered ISO 593-605 at 1/30 s
 *   (0.4 EV less) and clipped 0-0.1%. It steps down at most 2/3 EV, about that difference, so the
 *   face stays where the Photo-mode selfies had it, and it comes back up only once the frame would
 *   not clip a third of a stop brighter, so a wall that sits just under white doesn't pump.
 *
 * Manual exposure has nothing to bias (Concert's shutter priority resolves to fixed sensor values,
 * so it keeps its own −⅔ EV design), video would show the steps, and HDR merges handle highlights
 * themselves.
 */
object HighlightPriority {
    /**
     * One way of metering for highlights.
     * @property clipStart clipping above this share lowers exposure by a third.
     * @property clipClear the frame must clip less than this to come back up a third.
     * @property subjectMax above this share the bright part is the scene itself (snow, sky), not a subject.
     * @property darkField the frame must have at least this share in the bottom quarter of the histogram.
     * @property maxBias furthest it goes, in thirds (negative).
     * @property lookAhead come back up only when the frame would still clip less than [clipClear] a
     *   third brighter (read from the histogram above [RETURN_LEVEL]), not merely now.
     */
    data class Profile(
        val clipStart: Float,
        val clipClear: Float,
        val subjectMax: Float,
        val darkField: Float,
        val maxBias: Int,
        val lookAhead: Boolean,
    )

    /** Clipping above this share (with a mostly dark frame) lowers night exposure by a third. */
    const val CLIP_START: Float = 0.004f

    /** Clipping below this share lets night exposure come back up by a third. */
    const val CLIP_CLEAR: Float = 0.0008f

    /** Above this share the bright part is the scene itself (snow, sky), not a small subject. */
    const val SMALL_SUBJECT_MAX: Float = 0.15f

    /** The frame counts as a dark field when at least this share is in the bottom quarter of the histogram. */
    const val DARK_FIELD_SHARE: Float = 0.45f

    /** Furthest night goes: −2 EV. */
    const val MAX_BIAS_THIRDS: Int = -6

    /** Histograms in a row that must agree before a step, so a passing light doesn't pump exposure. */
    const val STABLE_FRAMES: Int = 2

    /**
     * The 8-bit level that reaches [Histogram.CLIP_HIGH] a third of a stop brighter: 250 decoded to
     * light (0.955), divided by 2^(1/3), encoded again. Histogram bins of 4 levels from here up.
     */
    const val RETURN_LEVEL: Int = 228

    /** Furthest Portrait goes: −⅔ EV, about what the Photo-mode meter chose in the same room. */
    const val PORTRAIT_MAX_BIAS_THIRDS: Int = -2

    /** Portrait steps down once this share is blown: the viewfinder's own clipping warning. */
    const val PORTRAIT_CLIP_START: Float = Histogram.WARN_SHARE

    /** Portrait comes back up when less than this share would clip a third brighter. */
    const val PORTRAIT_CLIP_CLEAR: Float = 0.004f

    val NIGHT: Profile = Profile(CLIP_START, CLIP_CLEAR, SMALL_SUBJECT_MAX, DARK_FIELD_SHARE, MAX_BIAS_THIRDS, lookAhead = false)

    /** A bright wall or window behind a face is the case, so neither size nor a dark field limits it. */
    val PORTRAIT: Profile = Profile(PORTRAIT_CLIP_START, PORTRAIT_CLIP_CLEAR, 1f, 0f, PORTRAIT_MAX_BIAS_THIRDS, lookAhead = true)

    /** The profile for [plan], or null when it meters as the phone does. */
    fun profileFor(plan: ExposurePlan): Profile? {
        val preset = plan.preset
        if (preset.mode != CaptureMode.PHOTO || plan.manual != null) return null
        return when {
            preset.extension == ExtensionKind.BOKEH -> PORTRAIT
            plan.multiFrame != MultiFrame.HDR &&
                preset.category == PresetCategory.NIGHT &&
                preset.extension == ExtensionKind.NONE &&
                !preset.onTripod -> NIGHT
            else -> null
        }
    }

    fun appliesTo(plan: ExposurePlan): Boolean = profileFor(plan) != null

    /** Share of the histogram's area in its darkest quarter (bins are normalised to the tallest = 1). */
    fun darkShare(histogram: Histogram): Float {
        val total = histogram.bins.sum()
        if (total <= 0f) return 0f
        return histogram.bins.take(histogram.bins.size / 4).sum() / total
    }

    /** Share of the frame that would clip a third of a stop brighter (at or above [RETURN_LEVEL]). */
    fun clipsBrighter(histogram: Histogram): Float {
        val total = histogram.bins.sum()
        if (total <= 0f) return 0f
        val from = RETURN_LEVEL * histogram.bins.size / 256
        return histogram.bins.drop(from).sum() / total
    }

    /** Follows the viewfinder and keeps the bias, in thirds of a stop (0 or negative). */
    class Controller(val profile: Profile = NIGHT) {
        var biasThirds: Int = 0
            private set
        private var downVotes = 0
        private var upVotes = 0

        /** Starts again at no bias (new preset or new session). */
        fun reset() {
            biasThirds = 0
            downVotes = 0
            upVotes = 0
        }

        /** Feeds one histogram; returns the new bias when it changed, else null. */
        fun update(histogram: Histogram): Int? {
            val p = profile
            val clipped = histogram.clippedHighlights
            val tooBright = clipped >= p.clipStart && clipped <= p.subjectMax && darkShare(histogram) >= p.darkField
            val clear = (if (p.lookAhead) maxOf(clipped, clipsBrighter(histogram)) else clipped) < p.clipClear
            when {
                tooBright && biasThirds > p.maxBias -> {
                    upVotes = 0
                    if (++downVotes >= STABLE_FRAMES) {
                        downVotes = 0
                        biasThirds -= 1
                        return biasThirds
                    }
                }
                clear && biasThirds < 0 -> {
                    downVotes = 0
                    if (++upVotes >= STABLE_FRAMES) {
                        upVotes = 0
                        biasThirds += 1
                        return biasThirds
                    }
                }
                else -> {
                    downVotes = 0
                    upVotes = 0
                }
            }
            return null
        }
    }
}
