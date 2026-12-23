package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DevelopAutoTest {
    /**
     * A small outdoor-like scene in linear light: sky at the top, a grey wall, grass, a face,
     * a dark doorway, with fine noise so the analysis sees texture. [gain] scales the light
     * (exposure) and [cast] tints it (the light's colour).
     */
    private fun scene(
        gain: Float = 1f,
        cast: FloatArray = floatArrayOf(1f, 1f, 1f),
        w: Int = 240,
        h: Int = 180,
        indoor: Boolean = false,
        skin: FloatArray = floatArrayOf(0.42f, 0.27f, 0.20f),
    ): IntArray {
        val rnd = Random(7)
        val px = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val v = y / h.toFloat()
                val u = x / w.toFloat()
                val c = if (indoor) {
                    when {
                        v < 0.25f -> floatArrayOf(0.55f, 0.55f, 0.55f) // white ceiling
                        u > 0.62f && u < 0.78f && v < 0.62f -> floatArrayOf(0.42f, 0.27f, 0.20f) // face
                        u < 0.35f && v > 0.5f && v < 0.75f -> floatArrayOf(0.05f, 0.07f, 0.15f) // blue sofa
                        v < 0.75f -> floatArrayOf(0.22f, 0.22f, 0.22f) // grey wall
                        else -> floatArrayOf(0.18f, 0.10f, 0.05f) // wooden floor
                    }
                } else when {
                    v < 0.3f -> floatArrayOf(0.30f + 0.2f * v, 0.45f + 0.1f * v, 0.75f) // sky
                    u > 0.62f && u < 0.78f && v < 0.62f -> skin // face / skin
                    u < 0.2f && v > 0.45f -> floatArrayOf(0.025f, 0.025f, 0.03f) // doorway
                    v < 0.7f -> floatArrayOf(0.22f, 0.22f, 0.22f) // grey wall
                    else -> floatArrayOf(0.06f, 0.16f, 0.04f) // grass
                }
                val n = 1f + (rnd.nextFloat() - 0.5f) * 0.12f
                px[y * w + x] = lin(c[0] * gain * cast[0] * n, c[1] * gain * cast[1] * n, c[2] * gain * cast[2] * n)
            }
        }
        return px
    }

    private fun lin(r: Float, g: Float, b: Float): Int {
        fun q(v: Float) = (ColorMath.linearToSrgbExact(v.coerceIn(0f, 1f)) * 255f + 0.5f).toInt()
        return (0xFF shl 24) or (q(r) shl 16) or (q(g) shl 8) or q(b)
    }

    private fun chromaOf(c: FloatArray): Float {
        val lab = FloatArray(3)
        ColorMath.linearToOklab(c[0], c[1], c[2], lab)
        return sqrt(lab[1] * lab[1] + lab[2] * lab[2])
    }

    private fun wallColour(px: IntArray, w: Int = 240, h: Int = 180): FloatArray =
        WhiteBalance.sample(px, w, h, (w * 0.4f).toInt(), (h * 0.5f).toInt(), 6)

    // --- White balance maths ----------------------------------------------------------------

    @Test
    fun greyNeedsNoWhiteBalance() {
        val n = WhiteBalance.neutralise(floatArrayOf(0.2f, 0.2f, 0.2f))
        assertEquals(0f, n.temp, 0.5f)
        assertEquals(0f, n.tint, 0.5f)
        assertFalse(n.outOfRange)
    }

    @Test
    fun eyedropperTurnsAWarmCastGrey() {
        val warm = floatArrayOf(0.27f, 0.22f, 0.15f)
        val n = WhiteBalance.neutralise(warm)
        assertTrue("warm light needs a cooler balance: $n", n.temp < -10f)
        assertFalse("$n", n.outOfRange)
        val ab = FloatArray(2)
        val y = ColorMath.luminance(warm[0], warm[1], warm[2])
        WhiteBalance.chroma(FloatArray(3) { warm[it] / y }, n.temp / 100f, n.tint / 100f, ab)
        assertTrue("left ${sqrt(ab[0] * ab[0] + ab[1] * ab[1])}", sqrt(ab[0] * ab[0] + ab[1] * ab[1]) < 0.004f)
    }

    @Test
    fun eyedropperFixesAGreenCastWithTint() {
        val n = WhiteBalance.neutralise(floatArrayOf(0.18f, 0.24f, 0.18f))
        assertTrue("green light needs magenta tint: $n", n.tint > 5f)
    }

    @Test
    fun aStrongColourIsOutOfRange() {
        val n = WhiteBalance.neutralise(floatArrayOf(0.6f, 0.02f, 0.02f))
        assertTrue(n.outOfRange)
        assertTrue(abs(n.temp) <= 100f && abs(n.tint) <= 100f)
    }

    @Test
    fun presetsAreRecognised() {
        val s = DevelopSettings.DEFAULT.with(mapOf(DevelopParam.TEMPERATURE to 30f, DevelopParam.TINT to 2f))
        assertEquals(WhiteBalancePreset.CLOUDY, WhiteBalancePreset.matching(s, null))
        assertEquals(WhiteBalancePreset.AS_SHOT, WhiteBalancePreset.matching(DevelopSettings.DEFAULT, null))
        val auto = -12f to 3f
        val a = DevelopSettings.DEFAULT.with(mapOf(DevelopParam.TEMPERATURE to -12f, DevelopParam.TINT to 3f))
        assertEquals(WhiteBalancePreset.AUTO, WhiteBalancePreset.matching(a, auto))
        assertEquals(null, WhiteBalancePreset.matching(DevelopSettings.DEFAULT.with(DevelopParam.TEMPERATURE, 17f), null))
    }

    // --- Auto -------------------------------------------------------------------------------

    @Test
    fun autoBrightensADarkPhoto() {
        val work = DevelopAuto.work(scene(gain = 0.25f), 240, 180)
        val auto = DevelopAuto.auto(work)
        assertTrue("exposure ${auto[DevelopParam.EXPOSURE]}", auto.getValue(DevelopParam.EXPOSURE) > 0.8f)
        val after = work.measure(DevelopSettings.DEFAULT.with(auto))
        assertTrue("median ${after.median}", after.median in 0.3f..0.6f)
        assertTrue("clipped ${after.clippedHigh}", after.clippedHigh < 0.01f)
    }

    @Test
    fun autoDarkensABrightPhoto() {
        val work = DevelopAuto.work(scene(gain = 2.6f), 240, 180)
        val before = work.measure(DevelopSettings.DEFAULT)
        val auto = DevelopAuto.auto(work)
        val after = work.measure(DevelopSettings.DEFAULT.with(auto))
        assertTrue("exposure ${auto[DevelopParam.EXPOSURE]}", auto.getValue(DevelopParam.EXPOSURE) < 0f || auto.getValue(DevelopParam.HIGHLIGHTS) < -20f)
        assertTrue("median ${before.median} -> ${after.median}", after.median < before.median)
        assertTrue("clipping ${before.clippedHigh} -> ${after.clippedHigh}", after.clippedHigh <= before.clippedHigh + 0.002f)
    }

    @Test
    fun autoBarelyTouchesAWellExposedPhoto() {
        val work = DevelopAuto.work(scene(gain = 1f), 240, 180)
        val auto = DevelopAuto.auto(work)
        assertTrue("exposure ${auto[DevelopParam.EXPOSURE]}", abs(auto.getValue(DevelopParam.EXPOSURE)) < 0.6f)
        for (p in listOf(DevelopParam.CONTRAST, DevelopParam.WHITES, DevelopParam.BLACKS, DevelopParam.HIGHLIGHTS, DevelopParam.SHADOWS)) {
            assertTrue("$p ${auto[p]}", abs(auto.getValue(p)) <= 60f)
        }
    }

    @Test
    fun autoIsGentleOnAWellExposedPhoto() {
        val work = DevelopAuto.work(scene(gain = 1f), 240, 180)
        val auto = DevelopAuto.auto(work)
        assertTrue("shadows ${auto[DevelopParam.SHADOWS]}", auto.getValue(DevelopParam.SHADOWS) <= 25f)
        assertTrue("highlights ${auto[DevelopParam.HIGHLIGHTS]}", auto.getValue(DevelopParam.HIGHLIGHTS) >= -25f)
        assertTrue("vibrance ${auto[DevelopParam.VIBRANCE]}", auto.getValue(DevelopParam.VIBRANCE) <= 12f)
        assertTrue("saturation ${auto[DevelopParam.SATURATION]}", auto.getValue(DevelopParam.SATURATION) <= 3f)
    }

    @Test
    fun autoNeedsMoreForABadPhotoThanAGoodOne() {
        val good = DevelopAuto.work(scene(gain = 1f), 240, 180)
        val dark = DevelopAuto.work(scene(gain = 0.2f), 240, 180)
        assertTrue(DevelopAuto.need(dark.measure(DevelopSettings.DEFAULT)) > DevelopAuto.need(good.measure(DevelopSettings.DEFAULT)))
    }

    private val faceBox = DevelopAuto.FaceArea(0.62f, 0.05f, 0.78f, 0.6f)

    @Test
    fun autoLiftsABacklitFace() {
        // A dark face in front of a normally lit scene: metering on the scene alone leaves it dark.
        val work = DevelopAuto.work(scene(skin = floatArrayOf(0.04f, 0.026f, 0.019f)), 240, 180)
        val plain = DevelopAuto.auto(work).getValue(DevelopParam.EXPOSURE)
        val withFace = DevelopAuto.auto(work, faces = listOf(faceBox)).getValue(DevelopParam.EXPOSURE)
        assertTrue("exposure $plain -> $withFace", withFace > plain + 0.15f)
    }

    @Test
    fun autoDoesNotLightenDarkerSkin() {
        // Darker skin in a well-lit photo is inside the natural band: the face must not change exposure.
        val work = DevelopAuto.work(scene(skin = floatArrayOf(0.17f, 0.10f, 0.07f)), 240, 180)
        val plain = DevelopAuto.auto(work).getValue(DevelopParam.EXPOSURE)
        val withFace = DevelopAuto.auto(work, faces = listOf(faceBox)).getValue(DevelopParam.EXPOSURE)
        assertEquals(plain, withFace, 0.01f)
    }

    @Test
    fun enhanceKeepsTextureAndClarityLightOnAPortrait() {
        val work = DevelopAuto.work(scene(), 240, 180)
        val landscape = DevelopAuto.enhance(work)
        val portrait = DevelopAuto.enhance(work, faces = listOf(DevelopAuto.FaceArea(0.3f, 0.1f, 0.7f, 0.7f)))
        assertTrue(portrait.getValue(DevelopParam.TEXTURE) < landscape.getValue(DevelopParam.TEXTURE) * 0.5f)
        assertTrue(portrait.getValue(DevelopParam.CLARITY) < landscape.getValue(DevelopParam.CLARITY))
    }

    @Test
    fun autoNeverClipsMoreThanThePhotoDid() {
        for (gain in listOf(0.15f, 0.5f, 1f, 1.8f)) {
            val work = DevelopAuto.work(scene(gain = gain), 240, 180)
            val before = work.measure(DevelopSettings.DEFAULT)
            val after = work.measure(DevelopSettings.DEFAULT.with(DevelopAuto.auto(work)))
            assertTrue("gain $gain clip ${before.clippedHigh} -> ${after.clippedHigh}", after.clippedHigh <= before.clippedHigh * 1.5f + 0.003f)
            assertTrue("gain $gain black clip ${before.clippedLow} -> ${after.clippedLow}", after.clippedLow <= before.clippedLow + 0.01f)
        }
    }

    @Test
    fun autoWritesOnlyToneAndColourAndKeepsTheRest() {
        val base = DevelopSettings.DEFAULT.with(mapOf(DevelopParam.GRADE_SHADOW_SAT to 30f, DevelopParam.TEMPERATURE to 20f))
        val auto = DevelopAuto.auto(DevelopAuto.work(scene(0.4f), 240, 180), base)
        assertEquals(DevelopAuto.TONE_PARAMS.toSet(), auto.keys)
        val s = base.with(auto)
        assertEquals(30f, s[DevelopParam.GRADE_SHADOW_SAT], 0f)
        assertEquals(20f, s[DevelopParam.TEMPERATURE], 0f)
    }

    @Test
    fun autoIsQuickOnTheWorkingCopy() {
        val px = scene(0.4f, w = 1200, h = 900)
        val start = System.nanoTime()
        val work = DevelopAuto.work(px, 1200, 900)
        assertTrue(work.width <= DevelopAuto.WORK_SIZE && work.height <= DevelopAuto.WORK_SIZE)
        DevelopAuto.enhance(work)
        val ms = (System.nanoTime() - start) / 1e6
        assertTrue("took $ms ms", ms < 4000)
    }

    // --- Auto white balance -----------------------------------------------------------------

    @Test
    fun autoWhiteBalanceCorrectsATungstenCast() {
        val cast = floatArrayOf(1.35f, 1.0f, 0.55f)
        val px = scene(cast = cast, indoor = true)
        val work = DevelopAuto.work(px, 240, 180)
        val (temp, tint) = DevelopAuto.whiteBalance(work)
        assertTrue("temp $temp", temp < -40f)
        val s = DevelopSettings.DEFAULT.with(mapOf(DevelopParam.TEMPERATURE to temp, DevelopParam.TINT to tint))
        val out = IntArray(px.size)
        DevelopCpu.develop(px, 240, 180, 0, 0, DevelopUniforms(s, DevelopFrame(1f, 240f, 180f)), DevelopAnalysis.of(px, 240, 180), out)
        val before = chromaOf(wallColour(px))
        val after = chromaOf(wallColour(out))
        // A strong tungsten cast keeps a little warmth on purpose.
        assertTrue("wall chroma $before -> $after", after < before * 0.6f)
    }

    @Test
    fun autoWhiteBalanceCorrectsAWarmCastOutdoors() {
        val (temp, _) = DevelopAuto.whiteBalance(DevelopAuto.work(scene(cast = floatArrayOf(1.2f, 1f, 0.75f)), 240, 180))
        assertTrue("temp $temp", temp < -25f)
    }

    @Test
    fun autoWhiteBalanceWarmsABlueCast() {
        val (temp, _) = DevelopAuto.whiteBalance(DevelopAuto.work(scene(cast = floatArrayOf(0.8f, 1f, 1.25f)), 240, 180))
        assertTrue("temp $temp", temp > 25f)
    }

    @Test
    fun autoWhiteBalanceLeavesANeutralPhotoAlone() {
        val (temp, tint) = DevelopAuto.whiteBalance(DevelopAuto.work(scene(), 240, 180))
        assertTrue("temp $temp tint $tint", abs(temp) <= 6f && abs(tint) <= 6f)
    }

    @Test
    fun autoWhiteBalanceFixesAGreenCast() {
        val (_, tint) = DevelopAuto.whiteBalance(DevelopAuto.work(scene(cast = floatArrayOf(0.85f, 1.1f, 0.85f)), 240, 180))
        assertTrue("tint $tint", tint > 5f)
    }

    // --- Enhance ----------------------------------------------------------------------------

    @Test
    fun enhanceScalesFromNothingToFull() {
        val work = DevelopAuto.work(scene(0.4f, cast = floatArrayOf(1.2f, 1f, 0.75f)), 240, 180)
        val full = DevelopAuto.enhance(work)
        val base = DevelopSettings.DEFAULT
        assertTrue(DevelopAuto.scaled(base, full, 0f).values.isEmpty())
        val all = DevelopAuto.scaled(base, full, 100f)
        for ((p, v) in full) assertEquals("$p", v, all[p], p.step)
        val more = DevelopAuto.scaled(base, full, 150f)
        assertTrue("${more[DevelopParam.EXPOSURE]} vs ${all[DevelopParam.EXPOSURE]}", more[DevelopParam.EXPOSURE] >= all[DevelopParam.EXPOSURE])
        assertTrue("temp ${full[DevelopParam.TEMPERATURE]}", full.getValue(DevelopParam.TEMPERATURE) < 0f)
    }

    @Test
    fun enhanceMovesWhiteBalanceOnlyPartOfTheWay() {
        // Enhance polishes a photo the camera already balanced, so a wrong guess can't flip its
        // colours: it takes part of the full white balance move, in the same direction.
        val work = DevelopAuto.work(scene(cast = floatArrayOf(1.2f, 1f, 0.75f)), 240, 180)
        val (full, _) = DevelopAuto.whiteBalance(work)
        val enhanced = DevelopAuto.enhance(work).getValue(DevelopParam.TEMPERATURE)
        assertTrue("enhance $enhanced vs full $full", enhanced < 0f && enhanced > full && abs(enhanced) < 0.75f * abs(full))
    }

    @Test
    fun enhanceDehazesOnlyAHazyPhoto() {
        val clear = DevelopAuto.enhance(DevelopAuto.work(scene(), 240, 180))
        assertTrue("clear photo dehaze ${clear[DevelopParam.DEHAZE]}", clear.getValue(DevelopParam.DEHAZE) < 10f)
        // Haze: everything lifted toward a pale grey veil.
        val hazy = scene().map { c ->
            fun mix(s: Int) = (((c shr s) and 0xFF) * 0.4f + 200 * 0.6f).toInt()
            (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
        }.toIntArray()
        val h = DevelopAuto.enhance(DevelopAuto.work(hazy, 240, 180))
        assertTrue("hazy photo dehaze ${h[DevelopParam.DEHAZE]}", h.getValue(DevelopParam.DEHAZE) > clear.getValue(DevelopParam.DEHAZE))
    }

    // --- Black and white --------------------------------------------------------------------

    @Test
    fun monoMixIsInRangeAndSeparatesColours() {
        val mix = DevelopAuto.monoMix(DevelopAuto.work(scene(), 240, 180))
        assertEquals(8, mix.size)
        for ((p, v) in mix) assertTrue("$p $v", v in -100f..100f && p.section == DevelopSection.MONO)
        // The sky gets darker than the skin, as in a natural black and white.
        assertTrue(mix.getValue(DevelopParam.BW_BLUE) < mix.getValue(DevelopParam.BW_ORANGE))
    }

    @Test
    fun monoFiltersAreRecognised() {
        val s = DevelopSettings.DEFAULT.with(MonoFilter.RED.settings())
        assertEquals(MonoFilter.RED, MonoFilter.matching(s))
        assertEquals(MonoFilter.NONE, MonoFilter.matching(DevelopSettings.DEFAULT))
        assertTrue(MonoFilter.RED.mix[MixColour.BLUE.ordinal] < 0f && MonoFilter.RED.mix[MixColour.RED.ordinal] > 0f)
    }

    // --- Smart retouch ----------------------------------------------------------------------

    @Test
    fun smartRetouchCleansNoiseInProportionAndNeverOverSharpensNoise() {
        val work = DevelopAuto.work(scene(), 240, 180)
        val clean = DevelopAuto.retouch(work, noise = com.presetcam.domain.ai.NoiseLevel.CLEAN)
        val noisy = DevelopAuto.retouch(work, noise = com.presetcam.domain.ai.NoiseLevel.HIGH)
        assertEquals(0f, clean.getValue(DevelopParam.NOISE_REDUCTION), 0.001f)
        assertTrue(noisy.getValue(DevelopParam.NOISE_REDUCTION) in 30f..50f)
        assertTrue(noisy.getValue(DevelopParam.COLOR_NOISE) > clean.getValue(DevelopParam.COLOR_NOISE))
        // A noisy photo is not sharpened (it would sharpen the grain); a clean one only gently, on edges.
        assertEquals(0f, noisy.getValue(DevelopParam.SHARPENING), 0.001f)
        assertTrue(clean.getValue(DevelopParam.SHARPENING) in 1f..25f)
        assertTrue(clean.getValue(DevelopParam.SHARPEN_MASKING) >= 40f)
    }

    @Test
    fun smartRetouchLeavesNoiseToTheAiModelWhenItRuns() {
        val work = DevelopAuto.work(scene(), 240, 180)
        val withModel = DevelopAuto.retouch(work, noise = com.presetcam.domain.ai.NoiseLevel.HIGH, aiDenoise = true)
        assertEquals(0f, withModel.getValue(DevelopParam.NOISE_REDUCTION), 0.001f)
        assertEquals(0f, withModel.getValue(DevelopParam.COLOR_NOISE), 0.001f)
    }

    @Test
    fun smartRetouchIsGentlerOnSkinThanEnhance() {
        val work = DevelopAuto.work(scene(), 240, 180)
        val face = listOf(DevelopAuto.FaceArea(0.3f, 0.1f, 0.7f, 0.7f))
        val enhance = DevelopAuto.enhance(work, faces = face)
        val retouch = DevelopAuto.retouch(work, faces = face, noise = com.presetcam.domain.ai.NoiseLevel.LOW)
        assertTrue(retouch.getValue(DevelopParam.TEXTURE) <= enhance.getValue(DevelopParam.TEXTURE))
        assertTrue(retouch.getValue(DevelopParam.CLARITY) <= enhance.getValue(DevelopParam.CLARITY))
        // Light and colour stay Enhance's: Smart retouch adds detail work, it doesn't re-grade.
        assertEquals(enhance.getValue(DevelopParam.EXPOSURE), retouch.getValue(DevelopParam.EXPOSURE), 0.01f)
    }
}
