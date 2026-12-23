package com.presetcam.domain.stack

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PixelPoolTest {
    @Test
    fun anArrayGivenBackIsHandedOutAgainForTheSameSizeOnly() {
        val pool = PixelPool()
        val first = pool.take(100)
        pool.give(first)
        assertNotSame(first, pool.take(50))
        assertSame(first, pool.take(100))
        assertEquals(1, pool.reused)
    }

    @Test
    fun keepsAtMostItsLimitAndNeverTheSameArrayTwice() {
        val pool = PixelPool(keep = 2)
        val a = IntArray(4)
        pool.give(a)
        pool.give(a)
        assertEquals(1, pool.held())
        pool.give(IntArray(4))
        pool.give(IntArray(4))
        assertEquals(2, pool.held())
    }

    @Test
    fun clearDropsTheArraysAndRunsItsHook() {
        var cleared = 0
        val pool = PixelPool(onClear = { cleared++ })
        pool.give(IntArray(4))
        pool.clear()
        assertEquals(0, pool.held())
        assertEquals(1, cleared)
    }

    @Test
    fun aPooledStackMergesExactlyAsAnUnpooledOne() {
        val w = 96
        val h = 64
        val random = Random(7)
        val base = IntArray(w * h) { 0xFF000000.toInt() or (random.nextInt(256) shl 16) or (random.nextInt(256) shl 8) or random.nextInt(256) }
        val frames = (0 until 5).map { n ->
            IntArray(w * h) { i ->
                val v = base[i]
                val noise = (n * 31 + i) % 7 - 3
                fun c(shift: Int) = ((((v shr shift) and 0xFF) + noise).coerceIn(0, 255)) shl shift
                0xFF000000.toInt() or c(16) or c(8) or c(0)
            }
        }
        val plain = runBlocking { StackPipeline.stack(MultiFrame.NIGHT, frames.size, 0) { ArgbFrame(w, h, frames[it].copyOf()) } }
        var cleared = false
        val pool = PixelPool(onClear = { cleared = true })
        val pooled = runBlocking {
            StackPipeline.stack(MultiFrame.NIGHT, frames.size, 0, pool = pool) { index ->
                val pixels = pool.take(w * h)
                frames[index].copyInto(pixels)
                ArgbFrame(w, h, pixels)
            }
        }
        assertArrayEquals(plain.frame.pixels, pooled.frame.pixels)
        assertTrue(cleared)
        val stages = requireNotNull(pooled.stages)
        assertTrue("arrays were reused", stages.reusedFrames > 0)
        assertTrue(stages.loadMs >= 0 && stages.addMs >= 0 && stages.waitMs >= 0 && stages.toneMs >= 0)
        assertNotNull(plain.stages)
        assertEquals(0, plain.stages!!.reusedFrames)
    }
}
