package com.presetcam.domain.look

import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.FilterSupport
import com.presetcam.domain.GradeCpu
import com.presetcam.domain.GradeParams
import com.presetcam.domain.Look
import com.presetcam.domain.LookGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * IQ11: the Selfie B&W photo (PRE-SHOT-39) crushed the beard, hair and black cloth, and pushed lit
 * skin and the white top up. Cause: the preset ran Rich contrast, a colour look whose S-curve keeps
 * 73% of each shadow value, under the black-and-white switch. In colour the saturation keeps dark
 * areas apart; in black and white the tone is all there is. Selfie B&W now runs Portrait mono.
 * Every colour below is checked against its plain grey (Rec. 709 luma), as an 8-bit level.
 */
class PortraitMonoTest {
    private val grade: GradeParams = FilterSupport.grade(DefaultPresets.SELFIE_MONO, protectSkin = true).copy(grain = 0f)

    private fun plain(c: IntArray): Float = 0.2126f * c[0] + 0.7152f * c[1] + 0.0722f * c[2]

    private fun graded(c: IntArray): Float {
        val px = floatArrayOf(c[0] / 255f, c[1] / 255f, c[2] / 255f)
        GradeCpu.shade(grade, 10, 10, 0f, px, 0, 0)
        assertEquals("black and white: ${c.joinToString()}", px[0], px[2], 1e-3f)
        return px[1] * 255f
    }

    @Test
    fun selfieMonoRunsPortraitMonoWithItsGrain() {
        assertEquals(Look.PORTRAIT_MONO, DefaultPresets.SELFIE_MONO.look)
        assertEquals(LookGroup.BW, Look.PORTRAIT_MONO.group)
        assertTrue(FilterSupport.grade(DefaultPresets.SELFIE_MONO, true).monochrome)
        // The same grain as before the change (0.08: Rich has none, the filter had 0.08).
        assertEquals(0.08f, FilterSupport.grade(DefaultPresets.SELFIE_MONO, true).grain, 1e-4f)
    }

    @Test
    fun beardHairAndBlackClothKeepTheirLevel() {
        // Black cloth, a dark grey top, hair, beard and the gaps between beard strands.
        val dark = listOf(
            intArrayOf(12, 12, 14), intArrayOf(18, 18, 22), intArrayOf(22, 18, 17),
            intArrayOf(34, 26, 22), intArrayOf(14, 11, 10), intArrayOf(24, 19, 16),
        )
        // Rich contrast under black and white gave 0.72 to 0.83 of these.
        dark.forEach { c ->
            val keep = graded(c) / plain(c)
            assertTrue("${c.joinToString()} keeps $keep of its level", keep >= 0.92f)
        }
        // A strand at 24 against a gap at 14: Rich left 6.7 levels between them.
        val strands = graded(intArrayOf(24, 19, 16)) - graded(intArrayOf(14, 11, 10))
        assertTrue("strand contrast $strands", strands >= 0.9f * (plain(intArrayOf(24, 19, 16)) - plain(intArrayOf(14, 11, 10))))
    }

    @Test
    fun litSkinKeepsItsShadingAndWhitesAreNotPushed() {
        val white = intArrayOf(240, 238, 236)
        // Rich pushed a white top from 238 to 245 and squeezed lit skin into it.
        assertTrue("white top ${graded(white)}", graded(white) <= plain(white) + 2f)
        val lit = intArrayOf(220, 180, 155)
        val brightest = intArrayOf(240, 205, 180)
        val gap = graded(brightest) - graded(lit)
        assertTrue("lit skin shading $gap of ${plain(brightest) - plain(lit)}", gap >= 0.7f * (plain(brightest) - plain(lit)))
        assertTrue("skin under the white top", graded(white) - graded(brightest) >= 12f)
    }

    @Test
    fun orangeFilterLightensSkinAndDarkensBlueWithoutCrushingIt() {
        val skin = intArrayOf(190, 140, 115)
        assertTrue("skin ${graded(skin)} over ${plain(skin)}", graded(skin) >= 1.08f * plain(skin))
        val denim = intArrayOf(60, 90, 160)
        val blue = graded(denim) / plain(denim)
        // Rich under the orange channel mix left 0.44 of a blue top.
        assertTrue("blue keeps $blue", blue in 0.75f..0.95f)
        // Greys are not filtered.
        val grey = intArrayOf(128, 128, 128)
        assertEquals(plain(grey), graded(grey), 2f)
    }
}
