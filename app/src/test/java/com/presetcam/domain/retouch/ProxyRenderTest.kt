package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** R1/R21: face colour tools run on a reduced copy and their change is added back at full size. */
class ProxyRenderTest {
    private fun textured(w: Int, h: Int, seed: Int): RgbImage {
        val random = Random(seed)
        fun plane() = Plane(w, h, FloatArray(w * h) { 0.4f + (random.nextFloat() - 0.5f) * 0.1f })
        return RgbImage(plane(), plane(), plane())
    }

    @Test
    fun factorKeepsTheFaceNearTheWorkingSize() {
        assertEquals(1, ProxyRender.factorFor(300f))
        assertEquals(1, ProxyRender.factorFor(720f))
        assertEquals(2, ProxyRender.factorFor(1200f))
        assertEquals(3, ProxyRender.factorFor(2100f))
        assertEquals(ProxyRender.MAX_FACTOR, ProxyRender.factorFor(9000f))
        assertEquals(ProxyRender.MAX_FACTOR, ProxyRender.factorFor(300f, minFactor = ProxyRender.MAX_FACTOR))
    }

    @Test
    fun factorOneRunsTheToolOnTheImageItself() {
        val image = textured(20, 20, 1)
        var seen: RgbImage? = null
        ProxyRender.run(image, 1) { seen = it }
        assertSame(image, seen)
    }

    @Test
    fun aChangeInsideAnAreaIsTransferredAndEverythingElseStaysBitExact() {
        val image = textured(120, 90, 2)
        val original = image.channels.map { it.values.copyOf() }
        ProxyRender.run(image, 3) { small ->
            assertEquals(40, small.width)
            assertEquals(30, small.height)
            // Lift a block in the middle of the reduced copy by 0.1.
            for (y in 10 until 20) for (x in 14 until 26) small.r.values[y * small.width + x] += 0.1f
        }
        // Far from the block: untouched, bit for bit, on every channel.
        for (c in 0 until 3) for (y in 0 until 15) for (x in 0 until 120) {
            assertEquals(original[c][y * 120 + x], image.channels[c].values[y * 120 + x], 0f)
        }
        assertTrue(image.g.values.contentEquals(original[1]))
        // Inside the block: lifted by the same 0.1, with the full-resolution texture kept on top.
        for (y in 40 until 50) for (x in 50 until 70) {
            val i = y * 120 + x
            assertEquals(original[0][i] + 0.1f, image.r.values[i], 1e-5f)
        }
    }

    @Test
    fun scaledLandmarksMatchTheReducedImage() {
        val face = FaceLandmarks(Box(30f, 60f, 330f, 420f), null)
        val small = face.scaled(1f / 3f)
        assertEquals(10f, small.bounds.left, 1e-4f)
        assertEquals(140f, small.bounds.bottom, 1e-4f)
    }
}
