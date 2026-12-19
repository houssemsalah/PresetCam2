package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.random.Random

class SkinHealerTest {
    private val size = 320
    private val faceWidth = 300f

    /** Even skin with fine pore noise, a dark rough "beard" band at the bottom and a skin mask over the rest. */
    private fun skin(seed: Int = 7): Pair<RgbImage, Plane> {
        val rnd = Random(seed)
        val image = RgbImage.blank(size, size)
        val mask = Plane(size, size)
        for (y in 0 until size) for (x in 0 until size) {
            val i = y * size + x
            val n = (rnd.nextFloat() - 0.5f) * 0.02f
            if (y >= BEARD_TOP) {
                val hair = if (rnd.nextFloat() < 0.5f) 0.12f else 0.3f
                image.r.values[i] = hair; image.g.values[i] = hair * 0.8f; image.b.values[i] = hair * 0.7f
            } else {
                image.r.values[i] = 0.78f + n; image.g.values[i] = 0.6f + n; image.b.values[i] = 0.5f + n
                mask.values[i] = 1f
            }
        }
        return image to mask
    }

    private fun addSpot(image: RgbImage, cx: Float, cy: Float, r: Float) {
        for (y in (cy - 3 * r).toInt()..(cy + 3 * r).toInt()) for (x in (cx - 3 * r).toInt()..(cx + 3 * r).toInt()) {
            val g = exp(-((x - cx) * (x - cx) + (y - cy) * (y - cy)) / (1.2f * r * r))
            val i = y * size + x
            image.r.values[i] += 0.02f * g; image.g.values[i] -= 0.09f * g; image.b.values[i] -= 0.07f * g
        }
    }

    private val spots = listOf(Triple(60f, 60f, 3f), Triple(160f, 70f, 5f), Triple(250f, 90f, 7f), Triple(90f, 170f, 4f), Triple(210f, 180f, 6f))

    @Test
    fun findsEverySpotAndNothingElse() {
        val (image, mask) = skin()
        spots.forEach { (x, y, r) -> addSpot(image, x, y, r) }
        val found = SkinHealer.detect(image, mask, faceWidth, sensitivity = 0.7f)
        spots.forEach { (x, y, r) -> assertTrue("missed spot at $x,$y: $found", found.any { hypot(it.x - x, it.y - y) < r + it.radius }) }
        val extra = found.filter { f -> spots.none { (x, y, r) -> hypot(f.x - x, f.y - y) < r + f.radius } }
        assertTrue("false spots $extra", extra.isEmpty())
        assertTrue("spots are red", found.all { it.red })
    }

    @Test
    fun spotSizeFollowsTheSpot() {
        val (image, mask) = skin()
        addSpot(image, 100f, 100f, 3f)
        addSpot(image, 220f, 110f, 8f)
        val found = SkinHealer.detect(image, mask, faceWidth, sensitivity = 0.7f).sortedBy { it.x }
        assertEquals(2, found.size)
        assertTrue("small ${found[0].radius} vs large ${found[1].radius}", found[1].radius > found[0].radius * 1.8f)
    }

    @Test
    fun linesAndTheBeardEdgeAreNotSpots() {
        val (image, mask) = skin()
        // A wrinkle: a thin dark line across the forehead.
        for (x in 40 until 280) for (dy in -1..1) {
            val i = (120 + dy) * size + x
            image.channels.forEach { it.values[i] -= 0.08f }
        }
        val found = SkinHealer.detect(image, mask, faceWidth, sensitivity = 1f)
        assertTrue("line or beard edge read as spots: $found", found.none { it.y > 110f && it.y < 130f || it.y > BEARD_TOP - 25f })
    }

    @Test
    fun autoHealRemovesSpotsAndLeavesTheRestBitExact() {
        val (clean, mask) = skin()
        val image = RgbImage(clean.r.copy(), clean.g.copy(), clean.b.copy())
        spots.forEach { (x, y, r) -> addSpot(image, x, y, r) }
        val spotted = RgbImage(image.r.copy(), image.g.copy(), image.b.copy())
        val healed = SkinHealer.removeSpots(image, mask, faceWidth, 1f)
        assertEquals(spots.size, healed)
        spots.forEach { (x, y, r) ->
            val depthBefore = meanIn(clean.g, x, y, r) - meanIn(spotted.g, x, y, r)
            val depthAfter = meanIn(clean.g, x, y, r) - meanIn(image.g, x, y, r)
            assertTrue("spot at $x,$y depth $depthBefore -> $depthAfter", depthAfter < depthBefore * 0.3f)
        }
        // Far from every spot nothing changes.
        assertEquals(spotted.g[300, 20], image.g[300, 20], 0f)
        assertEquals(spotted.g[20, 250], image.g[20, 250], 0f)
    }

    @Test
    fun halfStrengthAlreadyHealsMostOfASpot() {
        val (clean, mask) = skin()
        val image = RgbImage(clean.r.copy(), clean.g.copy(), clean.b.copy())
        addSpot(image, 160f, 120f, 6f)
        val depthBefore = meanIn(clean.g, 160f, 120f, 6f) - meanIn(image.g, 160f, 120f, 6f)
        SkinHealer.removeSpots(image, mask, faceWidth, 0.5f)
        val depthAfter = meanIn(clean.g, 160f, 120f, 6f) - meanIn(image.g, 160f, 120f, 6f)
        assertTrue("depth $depthBefore -> $depthAfter", depthAfter < depthBefore * 0.45f)
    }

    @Test
    fun aDabHealsExactlyWhereItWasPainted() {
        val (clean, mask) = skin()
        val image = RgbImage(clean.r.copy(), clean.g.copy(), clean.b.copy())
        addSpot(image, 120f, 100f, 5f)
        addSpot(image, 220f, 100f, 5f)
        val paint = Plane(size, size)
        for (y in 88..112) for (x in 108..132) if (hypot(x - 120f, y - 100f) <= 12f) paint.values[y * size + x] = 1f
        val healed = SkinHealer.healPainted(image, paint, mask, faceWidth, 1f)
        assertEquals(1, healed)
        val painted = meanIn(clean.g, 120f, 100f, 5f) - meanIn(image.g, 120f, 100f, 5f)
        val untouched = meanIn(clean.g, 220f, 100f, 5f) - meanIn(image.g, 220f, 100f, 5f)
        assertTrue("painted spot left $painted", painted < 0.015f)
        assertTrue("unpainted spot stays $untouched", untouched > 0.04f)
    }

    private fun meanIn(p: Plane, cx: Float, cy: Float, r: Float): Float {
        var sum = 0f
        var n = 0
        for (y in (cy - r).toInt()..(cy + r).toInt()) for (x in (cx - r).toInt()..(cx + r).toInt()) {
            if (hypot(x - cx, y - cy) <= r) { sum += p.values[y * p.width + x]; n++ }
        }
        return sum / n
    }

    private companion object {
        const val BEARD_TOP = 260
    }
}
