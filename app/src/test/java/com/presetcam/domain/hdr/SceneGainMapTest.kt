package com.presetcam.domain.hdr

import com.presetcam.domain.stack.ArgbFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

class SceneGainMapTest {
    private val w = 64
    private val h = 32

    private fun grey(v: Float) = (v * 255f).roundToInt().coerceIn(0, 255).let { (0xFF shl 24) or (it shl 16) or (it shl 8) or it }

    /** Left half [left], right half [right] (0..1 grey). */
    private fun halves(left: Float, right: Float, split: Int = w / 2) =
        ArgbFrame(w, h, IntArray(w * h) { i -> if (i % w < split) grey(left) else grey(right) })

    private fun stopsAt(map: HighlightGainMap.Map, x: Int, y: Int): Float {
        val g = HighlightGainMap.gain(map.values[y * map.width + x], map.metadata)
        return ln(g) / ln(2f)
    }

    @Test
    fun `a bright area the reference held is not lifted, unlike the guessed map`() {
        // A white shirt at 0.90: the reference held it, the merge kept it.
        val frame = halves(0.5f, 0.90f)
        val dark = halves(0.5f.pow(2.2f).div(4f).pow(1 / 2.2f), (0.90f.pow(2.2f) / 4f).pow(1 / 2.2f))
        val scene = SceneGainMap.build(frame, frame, dark, 2f, 0, 0)
        val guessed = HighlightGainMap.build(frame, HighlightGainMap.HDR_STOPS)
        assertEquals(0f, stopsAt(scene, scene.width - 2, 4), 0.05f)
        assertTrue("guessed map lifts it ${stopsAt(guessed, guessed.width - 2, 4)}", stopsAt(guessed, guessed.width - 2, 4) > 0.5f)
    }

    @Test
    fun `a sky the merge pulled down gets its real brightness back`() {
        // Reference clipped at white; the frame 2 stops darker shows the sky at 0.6 (scene 1.3 stops
        // above SDR white); the merge drew it at 0.8.
        val reference = halves(0.4f, 1f)
        val dark = halves(0.2f, 0.6f)
        val fused = halves(0.4f, 0.8f)
        val map = SceneGainMap.build(fused, reference, dark, 2f, 0, 0)
        val expected = ln(0.6f.pow(2.2f) * 4f / 0.8f.pow(2.2f)) / ln(2f)
        assertEquals(expected, stopsAt(map, map.width - 2, 4), 0.05f)
        assertEquals(0f, stopsAt(map, 1, 4), 0.01f)
    }

    @Test
    fun `the sun, clipped in every frame, gets the full lift`() {
        val reference = halves(0.4f, 1f)
        val map = SceneGainMap.build(halves(0.4f, 0.95f), reference, halves(0.2f, 1f), 2f, 0, 0)
        assertEquals(HighlightGainMap.HDR_STOPS, stopsAt(map, map.width - 2, 4), 0.02f)
    }

    @Test
    fun `shadows the merge brightened get no lift`() {
        val reference = halves(0.1f, 0.5f)
        val fused = halves(0.25f, 0.5f)
        val map = SceneGainMap.build(fused, reference, halves(0.05f, 0.3f), 2f, 0, 0)
        assertEquals(0f, stopsAt(map, 1, 4), 0.01f)
        assertEquals(0f, stopsAt(map, map.width - 2, 4), 0.01f)
    }

    @Test
    fun `the darker frame is read where the merge aligned it`() {
        // The clipped area starts at x 32 in the reference; the darker frame shows the sun 8 px further right.
        val reference = halves(0.4f, 1f)
        val fused = halves(0.4f, 0.9f)
        val dark = ArgbFrame(w, h, IntArray(w * h) { i -> if (i % w < 40) grey(0.3f) else grey(1f) })
        val aligned = SceneGainMap.build(fused, reference, dark, 2f, 8, 0)
        val ignored = SceneGainMap.build(fused, reference, dark, 2f, 0, 0)
        // Just inside the clipped area (map column 9 = pixels 36..39): aligned, the darker frame is clipped there.
        assertEquals(HighlightGainMap.HDR_STOPS, stopsAt(aligned, 10, 4), 0.02f)
        assertTrue("unaligned reads the wrong place ${stopsAt(ignored, 9, 4)}", stopsAt(ignored, 9, 4) < HighlightGainMap.HDR_STOPS - 0.5f)
    }

    @Test
    fun `a bracket uses its darkest frame, and none darker means the highlight map`() {
        val reference = halves(0.4f, 1f)
        val fused = halves(0.4f, 0.8f)
        val bracket = listOf(
            com.presetcam.domain.stack.ExposureFusion.Exposure(halves(0.7f, 1f), 2f),
            com.presetcam.domain.stack.ExposureFusion.Exposure(reference, 0f),
            com.presetcam.domain.stack.ExposureFusion.Exposure(halves(0.2f, 0.6f), -2f),
        )
        val map = SceneGainMap.forBracket(fused, bracket, 1) ?: error("no map")
        val expected = ln(0.6f.pow(2.2f) * 4f / 0.8f.pow(2.2f)) / ln(2f)
        assertEquals(expected, stopsAt(map, map.width - 2, 4), 0.05f)
        assertEquals(null, SceneGainMap.forBracket(fused, bracket, 2))
    }

    @Test
    fun `a selfie's map is mirrored with its pixels`() {
        val map = SceneGainMap.build(halves(0.4f, 0.95f), halves(0.4f, 1f), halves(0.2f, 1f), 2f, 0, 0)
        val flipped = HighlightGainMap.mirrored(map, rows = false)
        assertEquals(stopsAt(map, map.width - 2, 4), stopsAt(flipped, 1, 4), 0.001f)
        assertEquals(stopsAt(map, 1, 4), stopsAt(flipped, map.width - 2, 4), 0.001f)
    }
}
