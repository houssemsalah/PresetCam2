package com.presetcam.domain.selftest

import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Head size on the self-test face, whose hair runs to the top of the picture like a close selfie.
 * Dec 28: a smaller head stretched the hair into streaks, and once the head's outline took in the
 * hair the warp pulled the picture's top row down as a band of stripes.
 */
class HeadSizeTest {
    private val face = FaceStage.of(TestPng.read(File("src/main/assets/selftest/astronaut.png")))

    private fun render(amount: Int) = runBlocking { SampleRenderer.render(face, listOf(EditStep(EditTool.HEAD_SIZE, amount))).pixels }

    private fun luma(c: Int) = 0.299f * (c shr 16 and 255) + 0.587f * (c shr 8 and 255) + 0.114f * (c and 255)

    /** Up-and-down detail of the hair at the top of the picture: streaks and copied rows have none. */
    private fun hairDetail(px: IntArray): Float {
        val w = face.w
        val rows = face.h / 6
        var sum = 0f
        for (y in 0 until rows) for (x in w / 4 until 3 * w / 4) sum += kotlin.math.abs(luma(px[(y + 1) * w + x]) - luma(px[y * w + x]))
        return sum / (rows * (w / 2))
    }

    @Test
    fun aSmallerHeadKeepsTheHairDetailAtThePhotosEdge() {
        val before = hairDetail(face.px)
        for (amount in listOf(-100, -50, 50, 100)) {
            val after = hairDetail(render(amount))
            assertTrue("Head $amount: hair detail at the top fell from $before to $after", after > before * 0.85f)
        }
    }

    @Test
    fun theHeadVisiblyChanges() {
        val small = render(-100)
        val w = face.w
        var moved = 0
        for (i in small.indices) if (kotlin.math.abs(luma(small[i]) - luma(face.px[i])) > 12f) moved++
        assertTrue("Head -100 moved only $moved of ${small.size} pixels", moved > small.size / 20)
        // The top rows stay where they are: the photo has nothing above them to pull in.
        var topChange = 0f
        for (x in 0 until w) topChange += kotlin.math.abs(luma(small[x]) - luma(face.px[x]))
        assertTrue("Head -100 changed the top row by ${topChange / w}", topChange / w < 3f)
    }
}
