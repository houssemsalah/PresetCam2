package com.presetcam.domain.motion

/** One detected face: eye-open and smile chances from the face classifier (null when unknown). */
data class FaceScore(val leftEyeOpen: Float?, val rightEyeOpen: Float?, val smiling: Float?, val sizeShare: Float)

/** A moment of the motion clip (or the photo itself) with the faces seen in it. */
data class Moment(val timeUs: Long, val faces: List<FaceScore>, val sharpness: Float = 1f)

/**
 * Picks the moment where everyone looks their best, the way "best face" works on other phones:
 * the photo stays the photo unless someone in it blinked and a nearby moment has everyone's eyes
 * open. Bigger faces count more (the subject, not a passer-by in the background).
 */
object BestMoment {

    /** True when someone in [moment] has an eye closed. */
    fun hasBlink(moment: Moment): Boolean = moment.faces.any { it.weight > MIN_WEIGHT && it.eyesOpen < CLOSED }

    /** 0..1: how good the faces look (eyes open first, smiles second), weighted by face size. */
    fun score(moment: Moment): Float {
        val faces = moment.faces.filter { it.weight > MIN_WEIGHT }
        if (faces.isEmpty()) return 0f
        var total = 0f
        var weight = 0f
        for (f in faces) {
            val eyes = f.eyesOpen
            // A closed eye costs more than any smile can win back.
            val face = if (eyes < CLOSED) eyes * 0.3f else 0.7f + 0.2f * eyes + 0.1f * (f.smiling ?: 0.5f)
            total += face * f.weight
            weight += f.weight
        }
        return (total / weight) * moment.sharpness.coerceIn(0f, 1f)
    }

    /**
     * The moment worth keeping beside [photo], or null when the photo is already the best:
     * the photo must have a blink, and the candidate must show at least as many faces with
     * everyone's eyes open.
     */
    fun pick(photo: Moment, candidates: List<Moment>): Moment? {
        if (!hasBlink(photo)) return null
        val wanted = photo.faces.count { it.weight > MIN_WEIGHT }
        return candidates
            .filter { m -> m.faces.count { it.weight > MIN_WEIGHT } >= wanted && !hasBlink(m) && m.sharpness >= MIN_SHARPNESS }
            .maxByOrNull { score(it) - DISTANCE_PENALTY * kotlin.math.abs(it.timeUs - photo.timeUs) / 1_000_000f }
            ?.takeIf { score(it) > score(photo) }
    }

    private val FaceScore.eyesOpen: Float
        get() = minOf(leftEyeOpen ?: 1f, rightEyeOpen ?: 1f)

    /** Faces smaller than this share of the frame are background people. */
    private val FaceScore.weight: Float get() = sizeShare

    private const val CLOSED = 0.35f
    private const val MIN_WEIGHT = 0.004f
    private const val MIN_SHARPNESS = 0.5f
    private const val DISTANCE_PENALTY = 0.05f
}
