package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/** R-054: Lightroom's Calibration primaries, applied as a matrix after white balance. */
class CalibrationTest {
    private fun cal(vararg pairs: Pair<DevelopParam, Float>) = DevelopUniforms(DevelopSettings().with(pairs.toMap()), DevelopFrame(1f, 100f, 100f))

    private fun applied(u: DevelopUniforms, r: Float, g: Float, b: Float): FloatArray {
        val c = floatArrayOf(r, g, b)
        ColorMath.applyMatrix(u.wb, c)
        return c
    }

    private fun chroma(c: FloatArray): Float {
        val m = (c[0] + c[1] + c[2]) / 3f
        return sqrt((c[0] - m) * (c[0] - m) + (c[1] - m) * (c[1] - m) + (c[2] - m) * (c[2] - m))
    }

    @Test
    fun noCalibrationLeavesTheMatrixOff() {
        val u = cal()
        assertFalse(u.wbOn)
        assertArrayEquals(DevelopUniforms.IDENTITY, u.wb, 0f)
    }

    @Test
    fun greyStaysGreyWhateverThePrimariesDo() {
        val u = cal(
            DevelopParam.CAL_RED_HUE to 100f, DevelopParam.CAL_RED_SAT to -100f,
            DevelopParam.CAL_GREEN_HUE to -60f, DevelopParam.CAL_GREEN_SAT to 80f,
            DevelopParam.CAL_BLUE_HUE to 40f, DevelopParam.CAL_BLUE_SAT to 100f,
        )
        assertTrue(u.wbOn)
        for (v in floatArrayOf(0.02f, 0.18f, 0.9f)) {
            val c = applied(u, v, v, v)
            for (ch in c) assertEquals(v, ch, 1e-5f)
        }
    }

    @Test
    fun redHueTurnsRedTowardOrangeOrMagenta() {
        val warm = applied(cal(DevelopParam.CAL_RED_HUE to 50f), 0.8f, 0.1f, 0.1f)
        val cool = applied(cal(DevelopParam.CAL_RED_HUE to -50f), 0.8f, 0.1f, 0.1f)
        assertTrue("plus adds green (orange): ${warm.toList()}", warm[1] > warm[2] + 0.05f)
        assertTrue("minus adds blue (magenta): ${cool.toList()}", cool[2] > cool[1] + 0.05f)
    }

    @Test
    fun greenAndBlueHueTurnTheWayLightroomsDo() {
        val green = applied(cal(DevelopParam.CAL_GREEN_HUE to 60f), 0.1f, 0.8f, 0.1f)
        assertTrue("green plus goes toward cyan: ${green.toList()}", green[2] > green[0] + 0.05f)
        val blue = applied(cal(DevelopParam.CAL_BLUE_HUE to 60f), 0.1f, 0.1f, 0.8f)
        assertTrue("blue plus goes toward purple: ${blue.toList()}", blue[0] > blue[1] + 0.05f)
    }

    @Test
    fun redSaturationMovesRedsMoreThanBlues() {
        val red = floatArrayOf(0.7f, 0.2f, 0.15f)
        val blue = floatArrayOf(0.15f, 0.2f, 0.7f)
        val u = cal(DevelopParam.CAL_RED_SAT to 60f)
        val redGain = chroma(applied(u, red[0], red[1], red[2])) / chroma(red)
        val blueGain = chroma(applied(u, blue[0], blue[1], blue[2])) / chroma(blue)
        assertTrue("red chroma x$redGain", redGain > 1.15f)
        assertTrue("red gains more than blue ($redGain vs $blueGain)", redGain > blueGain + 0.1f)
        val less = cal(DevelopParam.CAL_RED_SAT to -60f)
        assertTrue(chroma(applied(less, red[0], red[1], red[2])) < chroma(red) * 0.85f)
    }

    @Test
    fun calibrationRunsAfterWhiteBalance() {
        val wbOnly = cal(DevelopParam.TEMPERATURE to 30f)
        val both = cal(DevelopParam.TEMPERATURE to 30f, DevelopParam.CAL_BLUE_SAT to 40f)
        val c = DevelopUniforms.calibration(floatArrayOf(0f, 0f, 0f, 0f, 0f, 0.4f))
        assertArrayEquals(DevelopUniforms.multiply(c, wbOnly.wb), both.wb, 1e-6f)
    }
}
