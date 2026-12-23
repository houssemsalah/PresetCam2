package com.presetcam.domain.geometry

import com.presetcam.domain.develop.DevelopAnalysis
import com.presetcam.domain.develop.DevelopCpu
import com.presetcam.domain.develop.DevelopFrame
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.domain.develop.DevelopUniforms
import com.presetcam.domain.develop.VignetteWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * R-030: the vignette is a post-crop vignette, as in Lightroom. Develop runs on the whole
 * photo before the crop, so the vignette has to be drawn around where the crop will be.
 */
class CropVignetteTest {

    private val w = 400
    private val h = 300
    private val grey = (0xFF shl 24) or (118 shl 16) or (118 shl 8) or 118

    private fun develop(geometry: GeometrySettings): IntArray {
        val px = IntArray(w * h) { grey }
        val out = IntArray(px.size)
        val frame = DevelopFrame(1f, w.toFloat(), h.toFloat(), CropVignette.window(w.toFloat(), h.toFloat(), geometry))
        val s = DevelopSettings.DEFAULT.with(DevelopParam.VIGNETTE, -80f)
        DevelopCpu.develop(px, w, h, 0, 0, DevelopUniforms(s, frame), DevelopAnalysis.of(px, w, h), out)
        return out
    }

    private fun level(px: IntArray, x: Int, y: Int): Int = (px[y * w + x] shr 8) and 0xFF

    @Test
    fun noCropFramesTheWholePhotoAsBefore() {
        assertEquals(VignetteWindow.full(w.toFloat(), h.toFloat()), CropVignette.window(w.toFloat(), h.toFloat(), GeometrySettings.NONE))
        val u = DevelopUniforms(DevelopSettings.DEFAULT, DevelopFrame(1f, w.toFloat(), h.toFloat()))
        assertEquals(w / 2f, u.vigCx, 1e-4f)
        assertEquals(h / 2f, u.vigCy, 1e-4f)
        assertEquals(2f / w, u.vigInv[0], 1e-6f)
        assertEquals(0f, u.vigInv[1], 1e-6f)
        assertEquals(0f, u.vigInv[2], 1e-6f)
        assertEquals(2f / h, u.vigInv[3], 1e-6f)
        val out = develop(GeometrySettings.NONE)
        assertTrue("The middle stays as it was", abs(level(out, w / 2, h / 2) - 118) <= 1)
        assertTrue("The corners darken", level(out, 0, 0) < 100)
    }

    @Test
    fun theVignetteCentresOnTheCrop() {
        val right = GeometrySettings(crop = CropRect(0.5f, 0f, 1f, 1f))
        val out = develop(right)
        val full = develop(GeometrySettings.NONE)
        // The crop's middle is a quarter of the way in from the right: untouched once cropped,
        // though the uncropped vignette darkens it.
        assertTrue("Crop middle ${level(out, 3 * w / 4, h / 2)}", abs(level(out, 3 * w / 4, h / 2) - 118) <= 1)
        assertTrue("Uncropped, the same spot is darker", level(full, 3 * w / 4, h / 2) < level(out, 3 * w / 4, h / 2))
        // Both of the crop's top corners darken alike, the left one at the photo's middle.
        val topLeft = level(out, w / 2 + 1, 0)
        val topRight = level(out, w - 1, 0)
        assertTrue("Crop corners $topLeft and $topRight", topLeft < 100 && abs(topLeft - topRight) <= 2)
        // The photo's own middle is the crop's left edge, so it darkens too.
        assertTrue("The crop's left edge darkens", level(out, w / 2 + 1, h / 2) < 116)
    }

    @Test
    fun aQuarterTurnSwapsTheVignettesShape() {
        val window = CropVignette.window(w.toFloat(), h.toFloat(), GeometrySettings(quarterTurns = 1))
        assertEquals(w / 2f, window.cx, 0.5f)
        assertEquals(h / 2f, window.cy, 0.5f)
        // The turned picture is h wide and w tall.
        assertEquals(h.toFloat(), window.width, 1f)
        assertEquals(w.toFloat(), window.height, 1f)
    }

    @Test
    fun straightenTurnsTheVignetteWithTheCrop() {
        val window = CropVignette.window(w.toFloat(), h.toFloat(), GeometrySettings(straighten = 10f))
        // The step to the right edge leans by the straighten angle (either way, by the convention).
        val angle = Math.toDegrees(kotlin.math.atan2(window.uy.toDouble(), window.ux.toDouble()))
        assertEquals(10.0, abs(angle), 0.5)
        assertEquals(w / 2f, window.cx, 1f)
        assertEquals(h / 2f, window.cy, 1f)
    }
}
