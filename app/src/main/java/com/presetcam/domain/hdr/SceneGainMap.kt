package com.presetcam.domain.hdr

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.stack.Aligner
import com.presetcam.domain.stack.ArgbFrame
import com.presetcam.domain.stack.ExposureFusion
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow

/**
 * The gain map of an HDR (bracketed) merge, from how bright the scene really was (R-010), not
 * guessed from the merged photo's brightness as [HighlightGainMap] does.
 *
 * Where the reference exposure held detail, the scene was as bright as the reference shows; where
 * it clipped, the darker frame says how much brighter it was. The lift is that scene brightness
 * over the merged photo's, in stops: a white shirt the reference held is not lifted, a sky the merge
 * pulled down gets its brightness back on an HDR screen, and the sun, clipped even in the darker
 * frame, gets the full [maxStops]. Below [HighlightGainMap.KNEE] nothing is lifted, so faces and
 * midtones look the same on any screen.
 */
object SceneGainMap {
    /** Reference luma (0..1) at or above which the reference has clipped. */
    const val CLIPPED: Float = 0.92f

    /** Darker-frame luma at or above which that frame has clipped too: the full lift. */
    const val DARK_CLIPPED: Float = 0.97f

    private const val GAMMA: Float = 2.2f
    private const val TINY: Float = 1e-4f

    /**
     * [fused] is the merged photo; [reference] the exposure it is anchored to; [darker] a frame
     * [stopsDarker] stops darker, which lies [shiftX], [shiftY] full-size pixels off the reference
     * (as the merge aligned it). All three are the same size.
     */
    fun build(
        fused: ArgbFrame,
        reference: ArgbFrame,
        darker: ArgbFrame,
        stopsDarker: Float,
        shiftX: Int,
        shiftY: Int,
        maxStops: Float = HighlightGainMap.HDR_STOPS,
    ): HighlightGainMap.Map {
        require(stopsDarker > 0f) { "The darker frame must be darker" }
        require(fused.width == reference.width && fused.height == reference.height) { "Frames differ in size" }
        require(darker.width == reference.width && darker.height == reference.height) { "Frames differ in size" }
        val s = HighlightGainMap.SCALE
        val f = fused.luma(s)
        val r = reference.luma(s)
        val d = darker.luma(s)
        val gain = 2f.pow(stopsDarker)
        val stops = Plane(f.width, f.height, FloatArray(f.size) { i ->
            val x = i % f.width
            val y = i / f.width
            val ref = r.values[i]
            // Faces and midtones stay exactly as in the SDR photo, as with the highlight map.
            if (ref < HighlightGainMap.KNEE) return@FloatArray 0f
            val scene = if (ref < CLIPPED) {
                linear(ref)
            } else {
                val dark = d.sample(x + shiftX.toFloat() / s, y + shiftY.toFloat() / s)
                if (dark >= DARK_CLIPPED) Float.MAX_VALUE else max(linear(ref), linear(dark) * gain)
            }
            if (scene == Float.MAX_VALUE) maxStops else (ln(scene / max(linear(f.values[i]), TINY)) / LN2).coerceIn(0f, maxStops)
        })
        // As the highlight map: no lift spills onto dark detail next to a bright area, no blocky edges.
        return HighlightGainMap.fromStops(Raster.boxBlur(Raster.minFilter(stops, 1), 1), maxStops)
    }

    /**
     * The map for a bracket merged into [fused] around [exposures]`[referenceIndex]`, from its darkest
     * frame aligned to the reference as the merge aligns it; null when no frame is darker than the
     * reference (then the merged photo gets the highlight map).
     */
    fun forBracket(fused: ArgbFrame, exposures: List<ExposureFusion.Exposure>, referenceIndex: Int, maxStops: Float = HighlightGainMap.HDR_STOPS): HighlightGainMap.Map? {
        val reference = exposures.getOrNull(referenceIndex) ?: return null
        val darkest = exposures.minByOrNull { it.ev } ?: return null
        val stops = reference.ev - darkest.ev
        if (stops <= 0f || darkest.frame.width != reference.frame.width || darkest.frame.height != reference.frame.height) return null
        val field = Aligner.alignExposures(reference.frame.luma(ALIGN_SCALE), darkest.frame.luma(ALIGN_SCALE), ALIGN_SCALE)
        return build(fused, reference.frame, darkest.frame, stops, field.dx[0].toInt(), field.dy[0].toInt(), maxStops)
    }

    private const val ALIGN_SCALE = 2

    private fun linear(v: Float): Float = v.coerceIn(0f, 1f).pow(GAMMA)

    private val LN2 = ln(2f)
}
