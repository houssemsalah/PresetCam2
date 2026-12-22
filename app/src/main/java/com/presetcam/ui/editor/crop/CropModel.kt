package com.presetcam.ui.editor.crop

import com.presetcam.domain.geometry.AspectPreset
import com.presetcam.domain.geometry.CropHandle
import com.presetcam.domain.geometry.CropRect
import com.presetcam.domain.geometry.CropSolver
import com.presetcam.domain.geometry.GeometrySettings
import com.presetcam.domain.geometry.GeometryTransform
import com.presetcam.domain.geometry.RectD
import com.presetcam.domain.geometry.Vec2
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The crop screen's logic, without any drawing: every user action turns the current
 * [GeometrySettings] into the next one through [CropSolver], so the crop always stays inside
 * the picture after a straighten, a turn or a change of shape. Positions are in frame pixels
 * of a [sourceWidth] × [sourceHeight] photo (the frame is the photo after quarter turns).
 */
internal class CropModel(val sourceWidth: Int, val sourceHeight: Int) {
    init {
        require(sourceWidth > 0 && sourceHeight > 0) { "The photo must have a size" }
    }

    fun transform(s: GeometrySettings): GeometryTransform = GeometryTransform(sourceWidth, sourceHeight, s)

    fun solver(s: GeometrySettings): CropSolver = CropSolver(transform(s))

    /** The crop box of [s] in frame pixels. */
    fun cropPixels(s: GeometrySettings): RectD = transform(s).cropRect

    /** Settings as the screen opens them: in range, and with a crop that fits the picture. */
    fun start(s: GeometrySettings): GeometrySettings {
        val c = s.clamped()
        return if (solver(c).fits(cropPixels(c))) c else refit(c)
    }

    /** A new shape: the largest box of that shape. Free keeps the box as it is. */
    fun withAspect(s: GeometrySettings, preset: AspectPreset): GeometrySettings =
        if (preset == AspectPreset.FREE) s.copy(aspectPreset = preset) else refit(s.copy(aspectPreset = preset))

    /** The chosen shape turned on its side (4:5 to 5:4); shapes without a twin stay. */
    fun swapOrientation(s: GeometrySettings): GeometrySettings {
        val turned = s.aspectPreset.swapped()
        return if (turned == s.aspectPreset) s else withAspect(s, turned)
    }

    /** Straighten to [degrees] (±45) and crop to the largest box that leaves no empty corner. */
    fun straightened(s: GeometrySettings, degrees: Float): GeometrySettings =
        refit(s.copy(straighten = degrees.coerceIn(-MAX_STRAIGHTEN, MAX_STRAIGHTEN)))

    fun rotatedClockwise(s: GeometrySettings): GeometrySettings = refitIfOutside(s.rotatedClockwise())

    fun rotatedCounterClockwise(s: GeometrySettings): GeometrySettings = refitIfOutside(s.rotatedCounterClockwise())

    fun flippedHorizontally(s: GeometrySettings): GeometrySettings = refitIfOutside(s.flippedHorizontally())

    fun flippedVertically(s: GeometrySettings): GeometrySettings = refitIfOutside(s.flippedVertically())

    /** Back to the photo as shot (lens correction kept), uncropped. */
    fun reset(s: GeometrySettings): GeometrySettings = s.resetTransform()

    /** The largest box of the current shape again; a double tap on a handle does this. */
    fun resetCrop(s: GeometrySettings): GeometrySettings = refit(s.copy(crop = CropRect.FULL))

    /** Moves the box by ([dx], [dy]) frame pixels, stopping at the picture's edge. */
    fun moved(s: GeometrySettings, dx: Double, dy: Double): GeometrySettings {
        val t = transform(s)
        val r = CropSolver(t).moved(t.cropRect, dx, dy)
        return s.copy(crop = CropRect.fromPixels(r, t.frameWidth.toDouble(), t.frameHeight.toDouble()))
    }

    /** Drags [handle] of [start]'s box to [p] (frame pixels), keeping the chosen shape. */
    fun resized(start: GeometrySettings, handle: CropHandle, p: Vec2): GeometrySettings {
        val t = transform(start)
        val solver = CropSolver(t)
        val r = solver.resized(t.cropRect, handle, p, solver.ratioOf(start.aspectPreset))
        return start.copy(crop = CropRect.fromPixels(r, t.frameWidth.toDouble(), t.frameHeight.toDouble()))
    }

    private fun refit(s: GeometrySettings): GeometrySettings = CropSolver.refit(s, sourceWidth, sourceHeight)

    private fun refitIfOutside(s: GeometrySettings): GeometrySettings = if (solver(s).fits(cropPixels(s))) s else refit(s)

    companion object {
        const val MAX_STRAIGHTEN: Float = 45f

        /** The shapes offered on the crop screen, in order. */
        val ASPECTS: List<AspectPreset> = listOf(
            AspectPreset.FREE, AspectPreset.ORIGINAL, AspectPreset.SQUARE, AspectPreset.R4_5, AspectPreset.R3_4, AspectPreset.R16_9,
        )

        /**
         * The handle under [p] for the box [r], all in the same units, within [reach]: corners
         * first, then edges (anywhere along the middle of a side). Null when none is in reach.
         */
        fun handleAt(r: RectD, p: Vec2, reach: Double): CropHandle? {
            val corners = listOf(
                CropHandle.TOP_LEFT to Vec2(r.left, r.top), CropHandle.TOP_RIGHT to Vec2(r.right, r.top),
                CropHandle.BOTTOM_RIGHT to Vec2(r.right, r.bottom), CropHandle.BOTTOM_LEFT to Vec2(r.left, r.bottom),
            )
            corners.map { (h, c) -> h to hypot(p.x - c.x, p.y - c.y) }.filter { it.second <= reach }.minByOrNull { it.second }?.let { return it.first }
            val alongX = p.x > r.left + reach && p.x < r.right - reach
            val alongY = p.y > r.top + reach && p.y < r.bottom - reach
            val edges = listOfNotNull(
                (CropHandle.TOP to abs(p.y - r.top)).takeIf { alongX },
                (CropHandle.BOTTOM to abs(p.y - r.bottom)).takeIf { alongX },
                (CropHandle.LEFT to abs(p.x - r.left)).takeIf { alongY },
                (CropHandle.RIGHT to abs(p.x - r.right)).takeIf { alongY },
            )
            return edges.filter { it.second <= reach }.minByOrNull { it.second }?.first
        }

        /** Width ÷ height the box takes for [preset] in a [frameW] × [frameH] frame; null for Free. */
        fun ratio(preset: AspectPreset, frameW: Double, frameH: Double): Double? = preset.ratio(frameW, frameH)
    }
}
