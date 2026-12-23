package com.presetcam.domain.stack

import com.presetcam.domain.image.MemoryBudget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** R-006: a Super resolution burst keeps only the frames that fit in memory, nearest the reference. */
class SuperResolutionBudgetTest {
    private val mb = 1024L * 1024

    @Test
    fun twelveFrames12MpDoNotAllFitIn512MbHeap() {
        val heap = MemoryBudget.Heap(max = 512 * mb, used = 60 * mb)
        val kept = SuperResolution.framesThatFit(4000, 3000, 12, scale = 1.44f, strips = 4, heap = heap)
        assertTrue("kept $kept of 12", kept in 2..11)
        val frame = MemoryBudget.planeBytes(4000, 3000)
        val out = MemoryBudget.planeBytes(5760, 4320)
        val needed = kept * frame + out + 4 * SuperResolution.STRIP_BYTES + MemoryBudget.RESERVE_BYTES
        assertTrue("$needed bytes over ${heap.free}", needed <= heap.free)
    }

    @Test
    fun smallBurstKeepsEveryFrameAndTinyHeapKeepsOne() {
        val big = MemoryBudget.Heap(max = 4096 * mb, used = 0)
        assertEquals(8, SuperResolution.framesThatFit(2000, 1500, 8, scale = 2f, strips = 4, heap = big))
        val tiny = MemoryBudget.Heap(max = 64 * mb, used = 60 * mb)
        assertEquals(1, SuperResolution.framesThatFit(4000, 3000, 8, scale = 2f, strips = 4, heap = tiny))
    }

    @Test
    fun nearestFramesSurroundTheReferenceInBurstOrder() {
        assertEquals(listOf(3, 4, 5, 6, 7), SuperResolution.nearest(size = 12, referenceIndex = 5, count = 5))
        assertEquals(listOf(0, 1, 2), SuperResolution.nearest(size = 12, referenceIndex = 0, count = 3))
        assertEquals((0 until 4).toList(), SuperResolution.nearest(size = 4, referenceIndex = 2, count = 9))
    }
}
