package com.presetcam.domain.hdr

import com.presetcam.domain.FilterSettings
import com.presetcam.domain.GradeParams
import com.presetcam.domain.Look
import com.presetcam.domain.Rgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ln

class GainMapMathTest {
    private val flat = Rgb(1f, 1f, 1f)

    private fun metadata(min: Rgb, max: Rgb, gamma: Rgb = flat) = GainMapMetadata(min, max, gamma, Rgb(1f / 64, 1f / 64, 1f / 64), Rgb(1f / 64, 1f / 64, 1f / 64))

    private fun grade(filter: FilterSettings): GradeParams = GradeParams.combine(Look.NONE, filter, protectSkin = false)

    private fun argb(r: Int, g: Int, b: Int): Int = -0x1000000 or (r shl 16) or (g shl 8) or b

    @Test
    fun onlyBlackAndWhiteLooksConvertTheMap() {
        assertEquals(GainMapHandling.KEEP, GainMapMath.handling(null))
        assertEquals(GainMapHandling.KEEP, GainMapMath.handling(grade(FilterSettings(saturation = 1.2f))))
        assertEquals(GainMapHandling.LUMINANCE, GainMapMath.handling(grade(FilterSettings(monochrome = true))))
        assertEquals(GainMapHandling.LUMINANCE, GainMapMath.handling(grade(FilterSettings(saturation = 0.1f))))
    }

    @Test
    fun equalChannelsKeepTheirGain() {
        val meta = metadata(Rgb(1f, 1f, 1f), Rgb(4f, 4f, 4f))
        val values = listOf(0, 64, 128, 200, 255)
        val lum = GainMapMath.toLuminance(values.map { argb(it, it, it) }.toIntArray(), meta)
        values.forEachIndexed { i, v ->
            val before = GainMapMath.decode(v, 1f, 4f, 1f)
            val after = GainMapMath.decode(lum.values[i].toInt() and 0xFF, lum.metadata.ratioMin.r, lum.metadata.ratioMax.r, lum.metadata.gamma.r)
            assertEquals("value $v", before, after, before * 0.02f)
        }
    }

    @Test
    fun colourGainsCombineByLuminanceInTheLogDomain() {
        val meta = metadata(Rgb(1f, 1f, 1f), Rgb(2f, 4f, 8f), Rgb(1f, 2.2f, 1f))
        val pixel = argb(255, 128, 0)
        val lum = GainMapMath.toLuminance(intArrayOf(pixel), meta)
        val expectedLog = GainMapMath.LUMA_WEIGHTS.r * ln(GainMapMath.decode(255, 1f, 2f, 1f)) +
            GainMapMath.LUMA_WEIGHTS.g * ln(GainMapMath.decode(128, 1f, 4f, 2.2f)) +
            GainMapMath.LUMA_WEIGHTS.b * ln(GainMapMath.decode(0, 1f, 8f, 1f))
        val m = lum.metadata
        val got = GainMapMath.decode(lum.values[0].toInt() and 0xFF, m.ratioMin.r, m.ratioMax.r, m.gamma.r)
        assertEquals(expectedLog, ln(got), 0.02f)
        assertEquals(1f, m.ratioMin.r, 1e-4f)
        assertEquals(8f, m.ratioMax.r, 1e-3f)
        assertTrue(m.ratioMax.r == m.ratioMax.g && m.ratioMax.g == m.ratioMax.b)
    }
}
