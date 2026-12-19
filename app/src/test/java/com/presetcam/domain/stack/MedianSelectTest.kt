package com.presetcam.domain.stack

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class MedianSelectTest {
    @Test
    fun selectMatchesAFullSort() {
        val random = Random(7)
        for (size in listOf(1, 2, 3, 10, 101, 4096, 30_001)) {
            repeat(5) { round ->
                // Rounded values give many ties, as 8-bit luma does.
                val values = FloatArray(size) { if (round % 2 == 0) random.nextFloat() else (random.nextInt(256) / 255f) }
                val expected = values.sortedArray()
                for (k in listOf(0, size / 2, size - 1)) {
                    assertEquals("size $size k $k", expected[k], Aligner.Mtb.select(values.copyOf(), k))
                }
            }
        }
    }
}
