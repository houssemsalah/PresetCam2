package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RelightTest {

    private val size = 200
    private val face = FaceLandmarks(Box(60f, 40f, 140f, 150f), null)

    private fun grey(level: Float = 0.5f): RgbImage = RgbImage.blank(size, size).also {
        it.r.values.fill(level); it.g.values.fill(level); it.b.values.fill(level)
    }

    @Test
    fun `light from the right brightens the right cheek and shades the left`() {
        val image = grey()
        assertTrue(Relight.apply(image, face, 1f))
        val right = image.g[120, 100]
        val left = image.g[65, 100]
        assertTrue("right $right", right > 0.55f)
        assertTrue("left $left", left < 0.5f)
    }

    @Test
    fun `sliding left mirrors the light`() {
        val toRight = grey().also { Relight.apply(it, face, 0.8f) }
        val toLeft = grey().also { Relight.apply(it, face, -0.8f) }
        assertEquals(toRight.g[120, 100], toLeft.g[80, 100], 1e-4f)
    }

    @Test
    fun `nothing outside the reach changes and zero does nothing`() {
        val image = grey()
        Relight.apply(image, face, 1f)
        assertEquals(0.5f, image.g[5, 5], 0f)
        assertEquals(0.5f, image.g[195, 195], 0f)
        assertFalse(Relight.apply(grey(), face, 0f))
    }

    @Test
    fun `with a person mask the background next to the head stays put`() {
        val people = Plane(size, size).also { p ->
            for (y in 0 until size) for (x in 70 until 130) p.values[y * size + x] = 1f
        }
        val image = grey()
        Relight.apply(image, face, 1f, people)
        // Just past the face on the lit side, outside the person: untouched.
        assertEquals(0.5f, image.g[150, 95], 0f)
    }

    @Test
    fun `bright skin rolls off instead of clipping`() {
        val image = grey(0.9f)
        Relight.apply(image, face, 1f)
        assertTrue(image.r.values.all { it <= 1f })
        assertTrue(image.g[120, 100] < 0.99f)
    }

    @Test
    fun `a pixel the light barely reaches barely changes, even when bright`() {
        assertEquals(0.95f, Relight.lift(0.95f, 1.0001f), 1e-3f)
        assertEquals(0.5f, Relight.lift(0.5f, 1f), 0f)
        assertTrue(Relight.lift(0.99f, 2f) <= 1f)
    }

    @Test
    fun `the light never moves a pixel, only its brightness`() {
        val image = RgbImage.blank(size, size)
        for (i in image.g.values.indices) {
            val v = if ((i % size) / 10 % 2 == 0) 0.2f else 0.6f
            image.r.values[i] = v; image.g.values[i] = v; image.b.values[i] = v
        }
        val before = image.g.values.copyOf()
        Relight.apply(image, face, 1f)
        for (i in before.indices) {
            if (before[i] == 0.2f) assertTrue(image.g.values[i] < 0.4f) else assertTrue(image.g.values[i] > 0.4f)
        }
    }
}
