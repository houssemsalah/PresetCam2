package com.presetcam.domain.selftest

import com.presetcam.domain.ai.ModelTask
import com.presetcam.domain.edit.BrushMask
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.Frame
import com.presetcam.domain.edit.PortraitTools
import com.presetcam.domain.edit.ToolMode
import com.presetcam.domain.retouch.FaceContours
import com.presetcam.domain.retouch.RgbImage

/**
 * The editor's portrait path without Android, on the staged self-test face ([FaceStage]): its face
 * box, and face outlines placed from the eyes and mouth measured on the sample (on the phone ML
 * Kit gives them).
 */
object SampleRenderer : ToolRenderer {
    /** Outlines of the staged sample face ([FaceStage]), from shares measured on the 512 px sample. */
    fun contours(): FaceContours = FaceStage.contours()

    override suspend fun render(source: Picture, steps: List<EditStep>): ToolRender {
        val image = RgbImage.blank(source.w, source.h)
        for (i in 0 until source.w * source.h) {
            val c = source.px[i]
            image.r.values[i] = (c shr 16 and 0xFF) / 255f
            image.g.values[i] = (c shr 8 and 0xFF) / 255f
            image.b.values[i] = (c and 0xFF) / 255f
        }
        val face = FaceStage.landmarks()
        val step = steps.single()
        val result = if (step.mode == ToolMode.MANUAL) {
            PortraitTools.applyPainted(image, BrushMask.rasterize(step.strokes, Frame.IDENTITY, source.w, source.h), step, face.bounds.width, face = face)
        } else PortraitTools.apply(image, face, step)
        val out = IntArray(source.w * source.h) { i ->
            fun q(v: Float) = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            (0xFF shl 24) or (q(image.r.values[i]) shl 16) or (q(image.g.values[i]) shl 8) or q(image.b.values[i])
        }
        return ToolRender(out, result.applied, result.note, "CPU (test)", 1, faces = 1)
    }

    override fun modelReady(task: ModelTask) = false
}
