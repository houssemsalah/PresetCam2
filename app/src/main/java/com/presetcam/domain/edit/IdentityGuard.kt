package com.presetcam.domain.edit

import com.presetcam.domain.retouch.FaceContours
import com.presetcam.domain.retouch.Pt
import kotlin.math.abs
import kotlin.math.max

/**
 * Checks that an edit kept every face's geometry: the face is found again in the result and its
 * features (eyes, brows, lips, outline) are compared with the photo before the edit, after
 * scaling for an upscale. The detector itself wobbles by a little under 1% of the face width
 * between two runs on the same face, so the limits sit above that.
 */
object IdentityGuard {
    /** Above this mean movement (fraction of face width) the result is refused. */
    const val MAX_MOVE: Float = 0.035f

    /** Above this the result is kept but reported, so a slow drift gets noticed. */
    const val WARN_MOVE: Float = 0.02f

    /** Above this change in the face's height-to-width ratio the result is refused. */
    const val MAX_PROPORTION: Float = 0.03f

    data class Check(val faceMove: Float, val proportionChange: Float, val compared: Int) {
        val passed: Boolean get() = faceMove <= MAX_MOVE && proportionChange <= MAX_PROPORTION
        val warning: Boolean get() = passed && faceMove > WARN_MOVE
        val summary: String
            get() = "features moved %.1f%% of face width, proportions %.1f%%".format(faceMove * 100f, proportionChange * 100f)
    }

    /**
     * Compares [before] with [after], whose coordinates are [scale] times larger. Each outline
     * is compared by its centroid and by its points when both have the same count.
     */
    fun compare(before: FaceContours, after: FaceContours, scale: Float = 1f): Check {
        val inv = 1f / scale
        val a = before
        val b = after
        val width = a.faceWidth
        val pairs = listOf(
            a.oval to b.oval, a.leftEye to b.leftEye, a.rightEye to b.rightEye,
            a.leftBrowTop to b.leftBrowTop, a.rightBrowTop to b.rightBrowTop,
            a.upperLipTop to b.upperLipTop, a.lowerLipBottom to b.lowerLipBottom,
        )
        var total = 0f
        var n = 0
        pairs.forEach { (p, q) ->
            if (p.isEmpty() || q.isEmpty()) return@forEach
            val scaled = q.map { Pt(it.x * inv, it.y * inv) }
            total += (FaceContours.centroid(p) - FaceContours.centroid(scaled)).length()
            n++
            if (p.size == scaled.size) {
                total += p.indices.sumOf { (p[it] - scaled[it]).length().toDouble() }.toFloat() / p.size
                n++
            }
        }
        val move = if (n == 0) 0f else total / n / width
        val ratioBefore = height(a) / width
        val ratioAfter = height(b) * inv / max(1e-3f, b.faceWidth * inv)
        return Check(move, abs(ratioAfter - ratioBefore) / ratioBefore, n)
    }

    private fun height(c: FaceContours): Float {
        val axis = c.axis
        val up = Pt(-axis.y, axis.x)
        val proj = c.oval.map { it.x * up.x + it.y * up.y }
        return (proj.max() - proj.min()).coerceAtLeast(1f)
    }
}
