package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Teeth correction, beyond whitening: stains and odd-coloured teeth take the colour of the teeth
 * around them, single darker teeth come up toward their neighbours, and narrow dark gaps between
 * two teeth close a little. The dark of the open mouth, the lips and the gums never change, and
 * the shading between teeth stays, so the smile keeps its shape.
 */
object TeethTools {
    fun correct(image: RgbImage, c: FaceContours, amount: Float): Boolean {
        if (amount <= 0f) return false
        val mouth = c.mouthPolygon()
        val box = Box.around(mouth)
        if (box.width < MIN_MOUTH_PX) return false
        val a = amount.coerceIn(0f, 1f)
        val area = Plane(image.width, image.height).also { Raster.fillPolygon(it, mouth, 1f) }
        val ycc = RetouchEngine.Ycc.of(image)
        val teeth = Plane(image.width, image.height)
        var count = 0
        for (i in 0 until area.size) {
            if (area.values[i] <= 0f) continue
            val g = toothLikelihood(ycc.y.values[i], ycc.cb.values[i], ycc.cr.values[i])
            teeth.values[i] = g
            if (g > 0.5f) count++
        }
        if (count < MIN_TOOTH_PIXELS) return false
        val r = max(2, (box.width * NEIGHBOURHOOD).roundToInt())
        val yRef = RetouchEngine.maskedBlur(ycc.y, teeth, r)
        val cbRef = RetouchEngine.maskedBlur(ycc.cb, teeth, r)
        val crRef = RetouchEngine.maskedBlur(ycc.cr, teeth, r)
        val gap = gapMask(ycc.y, teeth, area, max(1, (box.width * GAP_WIDTH).roundToInt()))
        val mask = Raster.softBlur(area, max(1, (box.width * 0.02f).roundToInt()))
        for (i in 0 until area.size) {
            val m = mask.values[i]
            if (m <= 0f) continue
            val t = teeth.values[i]
            val y = ycc.y.values[i]
            // Stains: colour toward the teeth around, brightness up only where it is darker.
            if (t > 0f) {
                val k = m * t * a
                ycc.cb.values[i] += k * STAIN_COLOUR * (cbRef.values[i] - ycc.cb.values[i])
                ycc.cr.values[i] += k * STAIN_COLOUR * (crRef.values[i] - ycc.cr.values[i])
                ycc.y.values[i] = y + k * STAIN_LIFT * max(0f, yRef.values[i] - y)
            }
            // Gaps: narrow dark slots between bright teeth are filled part-way from their neighbours.
            val g = gap.values[i] * m * a
            if (g > 0f) {
                ycc.y.values[i] += g * GAP_FILL * max(0f, yRef.values[i] - ycc.y.values[i])
                ycc.cb.values[i] += g * GAP_FILL * (cbRef.values[i] - ycc.cb.values[i])
                ycc.cr.values[i] += g * GAP_FILL * (crRef.values[i] - ycc.cr.values[i])
            }
        }
        ycc.writeTo(image, mask)
        // A light whitening pass on top, so "correct" also reads as a cleaner smile.
        RetouchEngine.whiten(image, mask, a * WHITEN_SHARE)
        return true
    }

    /** Same gate whitening uses: fairly bright, low colour, not red. */
    fun toothLikelihood(y: Float, cb: Float, cr: Float): Float {
        val chroma = sqrt(cb * cb + cr * cr)
        return Raster.smoothstep(0.24f, 0.4f, y) * (1f - Raster.smoothstep(0.13f, 0.21f, chroma)) * (1f - Raster.smoothstep(0.045f, 0.085f, cr))
    }

    /**
     * Pixels darker than the teeth with bright teeth on both sides within [reach] along the
     * row: the slot between two teeth. The open mouth's corners fail the both-sides test.
     */
    private fun gapMask(y: Plane, teeth: Plane, area: Plane, reach: Int): Plane {
        val w = y.width
        val out = Plane(w, y.height)
        for (row in 0 until y.height) {
            for (x in 0 until w) {
                val i = row * w + x
                if (area.values[i] <= 0f || teeth.values[i] > 0.5f) continue
                var left = 0f
                var right = 0f
                for (d in 1..reach) {
                    if (x - d >= 0) left = max(left, teeth.values[i - d])
                    if (x + d < w) right = max(right, teeth.values[i + d])
                }
                val both = min(left, right)
                if (both < 0.5f) continue
                out.values[i] = Raster.smoothstep(0.5f, 0.85f, both)
            }
        }
        return Raster.boxBlur(out, 1)
    }

    private const val MIN_MOUTH_PX = 12f
    private const val MIN_TOOTH_PIXELS = 12
    private const val NEIGHBOURHOOD = 0.12f
    private const val GAP_WIDTH = 0.025f
    private const val STAIN_COLOUR = 0.9f
    private const val STAIN_LIFT = 0.88f
    private const val GAP_FILL = 0.55f
    private const val WHITEN_SHARE = 0.35f
}
