package com.presetcam.domain

import com.presetcam.domain.stack.MultiFrame

/**
 * Highlight-priority metering (spec B-14). The phone's meter averages the frame, so a small
 * bright subject on a dark field (stage lights, neon, a lit face at night) is overexposed. The
 * vendor exposes no highlight-weighted metering to apps, so PresetCam reads the viewfinder
 * histogram and lowers exposure compensation in third-stop steps while a small share of the
 * frame clips, and gives it back once nothing clips any more.
 *
 * It runs only for auto-exposure night photo presets without vendor Night processing. Manual
 * exposure has nothing to bias (Concert's shutter priority resolves to fixed sensor values, so it
 * keeps its own −⅔ EV design), video would show the steps, and HDR merges handle highlights
 * themselves.
 */
object HighlightPriority {
    /** Clipping above this share (with a mostly dark frame) lowers exposure by a third. */
    const val CLIP_START: Float = 0.004f

    /** Clipping below this share lets exposure come back up by a third. */
    const val CLIP_CLEAR: Float = 0.0008f

    /** Above this share the bright part is the scene itself (snow, sky), not a small subject. */
    const val SMALL_SUBJECT_MAX: Float = 0.15f

    /** The frame counts as a dark field when at least this share is in the bottom quarter of the histogram. */
    const val DARK_FIELD_SHARE: Float = 0.45f

    /** Furthest it goes: −2 EV. */
    const val MAX_BIAS_THIRDS: Int = -6

    /** Histograms in a row that must agree before a step, so a passing light doesn't pump exposure. */
    const val STABLE_FRAMES: Int = 2

    fun appliesTo(plan: ExposurePlan): Boolean {
        val preset = plan.preset
        return preset.mode == CaptureMode.PHOTO &&
            plan.manual == null &&
            plan.multiFrame != MultiFrame.HDR &&
            preset.category == PresetCategory.NIGHT &&
            preset.extension == ExtensionKind.NONE &&
            !preset.onTripod
    }

    /** Share of the histogram's area in its darkest quarter (bins are normalised to the tallest = 1). */
    fun darkShare(histogram: Histogram): Float {
        val total = histogram.bins.sum()
        if (total <= 0f) return 0f
        return histogram.bins.take(histogram.bins.size / 4).sum() / total
    }

    /** Follows the viewfinder and keeps the bias, in thirds of a stop (0 or negative). */
    class Controller {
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
            val clipped = histogram.clippedHighlights
            val smallBrightOnDark = clipped >= CLIP_START && clipped <= SMALL_SUBJECT_MAX && darkShare(histogram) >= DARK_FIELD_SHARE
            when {
                smallBrightOnDark && biasThirds > MAX_BIAS_THIRDS -> {
                    upVotes = 0
                    if (++downVotes >= STABLE_FRAMES) {
                        downVotes = 0
                        biasThirds -= 1
                        return biasThirds
                    }
                }
                clipped < CLIP_CLEAR && biasThirds < 0 -> {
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
