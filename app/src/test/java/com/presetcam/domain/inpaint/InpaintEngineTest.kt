package com.presetcam.domain.inpaint

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class InpaintEngineTest {
    private fun argbOf(img: InpaintImage): IntArray = img.toArgb()

    private fun redness(px: IntArray, w: Int, rect: IntRect): Float {
        var s = 0.0
        var n = 0
        for (y in rect.top until rect.bottom) for (x in rect.left until rect.right) {
            val p = px[y * w + x]
            s += ((p shr 16) and 0xFF) - (((p shr 8) and 0xFF) + (p and 0xFF)) / 2.0
            n++
        }
        return (s / n / 255.0).toFloat()
    }

    private fun squareStroke(l: Int, t: Int, size: Int): PlacedMask {
        val m = HoleMask(size, size, BooleanArray(size * size) { true })
        return PlacedMask(l, t, m)
    }

    @Test
    fun `remove erases an object and only touches pixels near it`() {
        val img = InpaintTestImages.stripes(200, 160)
        InpaintTestImages.paintSquare(img, 90, 70, 26)
        val px = argbOf(img)
        val before = px.copyOf()
        val result = InpaintEngine().apply(px, 200, 160, squareStroke(90, 70, 26))
        result as InpaintResult.Done
        assertTrue(redness(px, 200, IntRect(90, 70, 116, 96)) < 0.12f)
        assertTrue(result.method == FillMethod.CONTENT_AWARE || result.method == FillMethod.HEAL)
        // Nothing far from the object changed.
        for (y in 0 until 160) for (x in 0 until 200) {
            if (result.changed.contains(x, y)) continue
            assertEquals(before[y * 200 + x], px[y * 200 + x])
        }
        assertTrue(result.changed.left >= 70 && result.changed.right <= 136)
    }

    @Test
    fun `a small spot on an even texture is healed from a nearby source`() {
        val img = InpaintTestImages.ramp(160, 120, seed = 11)
        InpaintTestImages.paintSquare(img, 70, 50, 8, 0.1f, 0.1f, 0.1f)
        val px = argbOf(img)
        val result = InpaintEngine().apply(px, 160, 120, squareStroke(70, 50, 8)) as InpaintResult.Done
        assertEquals(FillMethod.HEAL, result.method)
        // The dark spot is gone: its pixels sit near the ramp's brightness there (~0.45).
        val p = px[54 * 160 + 74]
        val r = ((p shr 16) and 0xFF) / 255f
        assertEquals(0.2f + 0.6f * 74 / 159, r, 0.06f)
    }

    @Test
    fun `clone copies the chosen source`() {
        val img = InpaintTestImages.stripes(120, 120)
        val px = argbOf(img)
        val src = px.copyOf()
        val stroke = squareStroke(60, 60, 12)
        val result = InpaintEngine().apply(px, 120, 120, stroke, InpaintRequest(InpaintMode.CLONE, source = SourceOffset(-30, -20))) as InpaintResult.Done
        assertEquals(FillMethod.CLONE, result.method)
        // Centre of the stroke is a straight copy of the source.
        assertEquals(src[(66 - 20) * 120 + 66 - 30], px[66 * 120 + 66])
    }

    @Test
    fun `heal with a source that overlaps the spot is refused`() {
        val img = InpaintTestImages.ramp(80, 80)
        val px = argbOf(img)
        val result = InpaintEngine().apply(px, 80, 80, squareStroke(30, 30, 10), InpaintRequest(InpaintMode.HEAL, source = SourceOffset(3, 0)))
        assertTrue(result is InpaintResult.Refused)
    }

    @Test
    fun `nothing painted and too much painted are refused`() {
        val px = IntArray(100 * 100) { 0xFF808080.toInt() }
        val none = InpaintEngine().apply(px, 100, 100, PlacedMask(0, 0, HoleMask(10, 10)))
        assertTrue(none is InpaintResult.Refused)
        val huge = InpaintEngine().apply(px, 100, 100, squareStroke(0, 0, 80))
        assertTrue(huge is InpaintResult.Refused)
    }

    @Test
    fun `big areas are filled on a smaller copy with full-size detail carried back`() {
        val img = InpaintTestImages.stripes(240, 240, period = 12f)
        InpaintTestImages.paintSquare(img, 100, 100, 40)
        val px = argbOf(img)
        val settings = InpaintSettings(maxWorkPixels = 12_000, healMaxSide = 0)
        val result = InpaintEngine(settings).apply(px, 240, 240, squareStroke(100, 100, 40)) as InpaintResult.Done
        assertTrue(result.workScale < 1f)
        assertTrue(redness(px, 240, IntRect(100, 100, 140, 140)) < 0.15f)
        // Detail came back: the filled area isn't flat.
        var min = 255
        var max = 0
        for (y in 105 until 135) for (x in 105 until 135) {
            val g = (px[y * 240 + x] shr 8) and 0xFF
            min = minOf(min, g)
            max = maxOf(max, g)
        }
        assertTrue("fill is flat: $min..$max", max - min > 40)
    }

    @Test
    fun `an AI model's layout guides the fill when allowed`() {
        val img = InpaintTestImages.ramp(300, 300, seed = 3)
        InpaintTestImages.paintSquare(img, 100, 100, 130)
        val px = argbOf(img)
        var calls = 0
        val runner = AiFillRunner { inputs ->
            calls++
            assertEquals(1, inputs.size)
            assertEquals(4 * 512 * 512, inputs[0].size)
            FloatArray(3 * 512 * 512) { 0f } // mid grey in −1..1
        }
        val settings = InpaintSettings(aiMinSide = 100, healMaxSide = 0)
        val result = InpaintEngine(settings).apply(px, 300, 300, squareStroke(100, 100, 130), ai = AiFillBackend(AiFillModel.MI_GAN_512, runner)) as InpaintResult.Done
        assertEquals(1, calls)
        assertEquals(FillMethod.AI_GUIDED, result.method)
        assertTrue(redness(px, 300, IntRect(100, 100, 230, 230)) < 0.12f)
    }

    @Test
    fun `ai is skipped when not allowed`() {
        val img = InpaintTestImages.ramp(200, 200, seed = 4)
        InpaintTestImages.paintSquare(img, 50, 50, 60)
        val px = argbOf(img)
        val runner = AiFillRunner { error("must not run") }
        val result = InpaintEngine(InpaintSettings(aiMinSide = 10, healMaxSide = 0)).apply(
            px, 200, 200, squareStroke(50, 50, 60), InpaintRequest(allowAi = false), ai = AiFillBackend(AiFillModel.MI_GAN_512, runner),
        ) as InpaintResult.Done
        assertNotEquals(FillMethod.AI_GUIDED, result.method)
    }

    @Test
    fun `heal source finder avoids the spot and prefers a matching area`() {
        val img = InpaintImage(120, 60)
        val rnd = Random(8)
        // Left half dark, right half light; a spot on the light side.
        for (y in 0 until 60) for (x in 0 until 120) {
            val v = (if (x < 60) 0.2f else 0.8f) + (rnd.nextFloat() - 0.5f) * 0.02f
            img.set(x, y, v, v, v)
        }
        val hole = HoleMask.disc(120, 60, 90f, 30f, 5f)
        val found = HealSourceFinder.find(img, hole)!!
        assertTrue(HealSourceFinder.isUsable(120, 60, hole, found.offset))
        // The source sits on the light side too.
        assertTrue(90 + found.offset.dx >= 66)
    }
}
