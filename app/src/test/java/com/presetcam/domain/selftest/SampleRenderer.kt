package com.presetcam.domain.selftest

import com.presetcam.domain.ai.ModelTask
import com.presetcam.domain.edit.BrushMask
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.Frame
import com.presetcam.domain.edit.PortraitTools
import com.presetcam.domain.edit.ToolMode
import com.presetcam.domain.retouch.Box
import com.presetcam.domain.retouch.FaceContours
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.domain.retouch.Pt
import com.presetcam.domain.retouch.RgbImage

/**
 * The editor's portrait path without Android, on the staged self-test face ([FaceStage]): its face
 * box, and face outlines placed from the eyes and mouth measured on the sample (on the phone ML
 * Kit gives them).
 */
object SampleRenderer : ToolRenderer {
    /** Outlines of the staged sample face ([FaceStage]), from shares measured on the 512 px sample. */
    fun contours(): FaceContours {
        val f = ToolCases.SampleFace
        val w = FaceStage.SAMPLE * FaceStage.SCALE
        val h = w
        fun p(x: Float, y: Float) = Pt(FaceStage.x(x), FaceStage.y(y))
        fun line(a: Pt, b: Pt, n: Int) = (0 until n).map { i -> a + (b - a) * (i / (n - 1f)) }
        val eyeRx = 0.5f * f.EYE_WIDTH * w
        val eyeRy = 0.2f * f.EYE_WIDTH * w
        return FaceContours(
            oval = FaceContours.ellipse(p((f.LEFT + f.RIGHT) / 2, (f.TOP + f.BOTTOM) / 2), (f.RIGHT - f.LEFT) / 2 * w, (f.BOTTOM - f.TOP) / 2 * h, 0f, 36),
            leftEye = FaceContours.ellipse(p(f.LEFT_EYE_X, f.LEFT_EYE_Y), eyeRx, eyeRy, 0f, 16),
            rightEye = FaceContours.ellipse(p(f.RIGHT_EYE_X, f.RIGHT_EYE_Y), eyeRx, eyeRy, 0f, 16),
            leftBrowTop = line(p(0.378f, 0.170f), p(0.418f, 0.168f), 5),
            leftBrowBottom = line(p(0.378f, 0.176f), p(0.418f, 0.174f), 5),
            rightBrowTop = line(p(0.462f, 0.172f), p(0.505f, 0.176f), 5),
            rightBrowBottom = line(p(0.462f, 0.178f), p(0.505f, 0.182f), 5),
            upperLipTop = line(p(0.400f, 0.273f), p(0.470f, 0.273f), 11),
            upperLipBottom = line(p(0.404f, 0.280f), p(0.466f, 0.280f), 9),
            lowerLipTop = line(p(0.404f, 0.290f), p(0.466f, 0.290f), 9),
            lowerLipBottom = line(p(0.400f, 0.298f), p(0.470f, 0.298f), 9),
        )
    }

    override suspend fun render(source: Picture, steps: List<EditStep>): ToolRender {
        val image = RgbImage.blank(source.w, source.h)
        for (i in 0 until source.w * source.h) {
            val c = source.px[i]
            image.r.values[i] = (c shr 16 and 0xFF) / 255f
            image.g.values[i] = (c shr 8 and 0xFF) / 255f
            image.b.values[i] = (c and 0xFF) / 255f
        }
        val f = ToolCases.SampleFace
        val face = FaceLandmarks(Box(FaceStage.x(f.LEFT), FaceStage.y(f.TOP), FaceStage.x(f.RIGHT), FaceStage.y(f.BOTTOM)), contours())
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
