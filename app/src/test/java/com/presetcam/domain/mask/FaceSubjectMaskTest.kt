package com.presetcam.domain.mask

import com.presetcam.domain.retouch.Box
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceSubjectMaskTest {
    // A 1000 x 1000 portrait with the face in the upper middle, like the astronaut sample.
    private val face = Box(400f, 200f, 560f, 400f)
    private val mask = requireNotNull(FaceSubjectMask.of(listOf(face), 1000, 1000))

    private fun at(x: Float, y: Float): Float {
        val k = mask.width / 1000f
        return mask.values[(y * k).toInt() * mask.width + (x * k).toInt()]
    }

    @Test
    fun maskIsSmallerThanThePhoto() {
        assertEquals(FaceSubjectMask.LONG_SIDE, mask.width)
        assertEquals(FaceSubjectMask.LONG_SIDE, mask.height)
    }

    @Test
    fun faceAndBodyAreSubject() {
        assertTrue(at(480f, 300f) > 0.99f)   // the face
        assertTrue(at(480f, 190f) > 0.9f)    // hair just above the box
        assertTrue(at(480f, 950f) > 0.99f)   // the chest, at the bottom
        assertTrue(at(300f, 800f) > 0.99f)   // a shoulder
    }

    @Test
    fun cornersAndBesideTheHeadAreBackground() {
        assertTrue(at(50f, 50f) < 0.01f)
        assertTrue(at(950f, 50f) < 0.01f)
        assertTrue(at(250f, 300f) < 0.01f)   // beside the head, above the shoulders
        assertTrue(at(50f, 950f) < 0.01f)    // bottom corner, past the shoulders
    }

    @Test
    fun noFaceGivesNoMask() {
        assertNull(FaceSubjectMask.of(emptyList(), 1000, 1000))
    }
}
