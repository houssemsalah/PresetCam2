package com.presetcam.domain

import com.presetcam.domain.image.MemoryBudget
import com.presetcam.domain.stack.MultiFrame
import com.presetcam.domain.stack.StackPipeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** R-005: a Night merge at 50 or 200 MP used to save a quarter-size photo with no word before the shot. */
class MergeSizeWarningTest {
    private val caps = s25UltraRear()
    private val night = DefaultPresets.ALL.first { it.multiFrame == MultiFrame.NIGHT && it.mode == CaptureMode.PHOTO && it.extension == ExtensionKind.NONE }

    /** What a 512 MB heap with 120 MB in use leaves a stacked merge, as the view model computes it. */
    private val mergeMax = MemoryBudget.maxPixels(
        MemoryBudget.Heap(max = 512L * 1024 * 1024, used = 120L * 1024 * 1024),
        StackPipeline.peakPlanes(prefetch = false),
    )

    private fun warning(photoPixels: Long) = ExposurePlanner.plan(
        night,
        caps,
        context = PlanContext(photoPixels = photoPixels, mergePixelsMax = mergeMax),
    ).warnings.filterIsInstance<PlanWarning.MergeBelowPhotoSize>().singleOrNull()

    @Test
    fun `a 12 MP Night photo merges at full size with no warning`() {
        assertTrue("12 MP must fit, got $mergeMax", mergeMax >= 4080L * 3060)
        assertNull(warning(4080L * 3060))
    }

    @Test
    fun `a 50 and a 200 MP Night photo say before the shot what size they merge at`() {
        val fifty = warning(8160L * 6120)
        assertEquals(MultiFrame.NIGHT, fifty?.mode)
        assertEquals(12, fifty?.megapixels)
        assertEquals(12, warning(16320L * 12240)?.megapixels)
    }

    @Test
    fun `nothing is claimed when the photo size or the memory is unknown`() {
        assertNull(ExposurePlanner.mergeMegapixels(0L, mergeMax))
        assertNull(ExposurePlanner.mergeMegapixels(200_000_000L, 0L))
    }

    @Test
    fun `memory left for a merge excludes the reserve`() {
        val heap = MemoryBudget.Heap(max = 100L * 1024 * 1024 + MemoryBudget.RESERVE_BYTES, used = 0L)
        assertEquals(100L * 1024 * 1024 / 8, MemoryBudget.maxPixels(heap, planes = 2.0))
        assertEquals(0L, MemoryBudget.maxPixels(MemoryBudget.Heap(max = 10L, used = 0L), planes = 2.0))
    }
}
