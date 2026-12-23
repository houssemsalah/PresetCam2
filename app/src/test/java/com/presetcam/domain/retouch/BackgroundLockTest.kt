package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundLockTest {
    private val w = 120
    private val h = 80
    private val edgeX = 60
    private val skin = 0.6f
    private val wall = 0.3f
    private val line = 0.9f

    /** A person filling the left half, a plain wall with a bright frame two pixels from them. */
    private fun scene(): RgbImage {
        fun plane() = Plane(w, h, FloatArray(w * h) { i ->
            val x = i % w
            when {
                x < edgeX -> skin
                x in edgeX + 2..edgeX + 4 -> line
                else -> wall
            }
        })
        return RgbImage(plane(), plane(), plane())
    }

    private fun person() = Plane(w, h, FloatArray(w * h) { if (it % w < edgeX) 1f else 0f })

    /** The person's edge pulled in by 8 px, held still far inside them. */
    private fun shrink(): MlsWarp.Field {
        val handles = (10..70 step 10).flatMap { y ->
            listOf(Handle(Pt(edgeX - 1f, y.toFloat()), Pt(edgeX - 9f, y.toFloat())), Handle.anchor(Pt(10f, y.toFloat())))
        }
        return MlsWarp.field(w, h, handles, 2, 4f)
    }

    @Test
    fun theWallBehindStaysExact() {
        val image = scene()
        BackgroundLock.warp(image, shrink(), person())
        val before = scene()
        for (y in 0 until h) for (x in edgeX until w) assertEquals(before.r[x, y], image.r[x, y], 0f)
    }

    @Test
    fun theUncoveredStripIsWallWithoutASecondCopyOfTheFrame() {
        val image = scene()
        BackgroundLock.warp(image, shrink(), person())
        var peak = 0f
        var sum = 0f
        var n = 0
        for (y in 30..50) for (x in edgeX - 6 until edgeX - 1) {
            val v = image.r[x, y]
            peak = maxOf(peak, v)
            sum += v
            n++
        }
        val mean = sum / n
        assertTrue("strip is filled from the wall, not the face, mean $mean", mean < skin - 0.05f)
        assertTrue("the frame is not repeated at full strength, peak $peak", peak < wall + (line - wall) * 0.7f)
    }
}
