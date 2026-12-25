package com.presetcam.domain.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubjectMatchTest {
    private val person = Subject(TrackBox(0.5f, 0.5f, 0.3f, 0.6f), id = 1)
    private val cup = Subject(TrackBox(0.5f, 0.4f, 0.1f, 0.1f), id = 2)
    private val wall = Subject(TrackBox(0.5f, 0.5f, 0.95f, 0.95f), id = 3)

    @Test
    fun `a tap picks the smallest object under the finger`() {
        assertEquals(cup, SubjectMatch.at(listOf(person, cup, wall), 0.5f, 0.4f))
        assertEquals(person, SubjectMatch.at(listOf(person, cup, wall), 0.5f, 0.7f))
    }

    @Test
    fun `a box filling the frame is background, not a subject`() {
        assertNull(SubjectMatch.at(listOf(wall), 0.5f, 0.5f))
        assertNull(SubjectMatch.at(listOf(person), 0.05f, 0.05f))
    }

    @Test
    fun `follow keeps the same id even after a big move`() {
        val moved = person.copy(box = TrackBox(0.2f, 0.5f, 0.3f, 0.6f))
        assertEquals(moved, SubjectMatch.follow(listOf(cup, moved), id = 1, current = TrackBox(0.5f, 0.5f, 0.3f, 0.6f)))
    }

    @Test
    fun `follow falls back to the most overlapping object when the id is gone`() {
        val near = Subject(TrackBox(0.55f, 0.5f, 0.3f, 0.6f), id = 9)
        assertEquals(near, SubjectMatch.follow(listOf(cup, near), id = 1, current = person.box))
        assertNull(SubjectMatch.follow(listOf(Subject(TrackBox(0.1f, 0.1f, 0.05f, 0.05f), null)), id = null, current = person.box))
    }

    @Test
    fun `overlap of identical boxes is one and of apart boxes zero`() {
        assertEquals(1f, SubjectMatch.overlap(person.box, person.box), 1e-5f)
        assertEquals(0f, SubjectMatch.overlap(TrackBox(0.1f, 0.1f, 0.1f, 0.1f), TrackBox(0.9f, 0.9f, 0.1f, 0.1f)), 1e-5f)
    }
}
