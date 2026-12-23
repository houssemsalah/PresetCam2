package com.presetcam.domain.videoedit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipJoinTest {

    private val three = ClipJoin(
        listOf(JoinClip(1, 5_000_000), JoinClip(2, 4_000_000), JoinClip(3, 900_000)),
    )

    @Test
    fun dipsKeepEveryClipWhole() {
        assertEquals(9_900_000L, three.totalUs)
    }

    @Test
    fun dipSplitsTheTransitionBetweenTheTwoClips() {
        assertEquals(500_000L, three.fadeOutUs(0))
        assertEquals(500_000L, three.fadeInUs(1))
        assertEquals(ClipJoin.END_FADE_US, three.fadeInUs(0))
    }

    @Test
    fun shortClipsNeverFadeForMoreThanAThird() {
        assertEquals(300_000L, three.fadeInUs(2))
        assertEquals(300_000L, three.fadeOutUs(2))
    }

    @Test
    fun cutsAndNoEndFadesMeanNoFades() {
        val plain = three.copy(transition = JoinTransition.CUT, fadeEnds = false)
        (0..2).forEach {
            assertEquals(0L, plain.fadeInUs(it))
            assertEquals(0L, plain.fadeOutUs(it))
        }
    }

    @Test
    fun movingAndRemovingKeepTheOthersInOrder() {
        assertEquals(listOf(3L, 1L, 2L), three.moved(2, 0).clips.map { it.id })
        assertEquals(listOf(1L, 3L), three.removed(1).clips.map { it.id })
        assertEquals(three, three.moved(0, 5))
        assertFalse(three.removed(0).removed(0).canJoin)
        assertTrue(three.canJoin)
    }

    @Test
    fun visibilityDipsToZeroAtTheEdgesAndIsFullInTheMiddle() {
        assertEquals(0f, ClipJoin.visibility(0, 4_000_000, 500_000, 500_000), 0.0001f)
        assertEquals(1f, ClipJoin.visibility(2_000_000, 4_000_000, 500_000, 500_000), 0.0001f)
        assertEquals(0f, ClipJoin.visibility(4_000_000, 4_000_000, 500_000, 500_000), 0.0001f)
        assertEquals(0.5f, ClipJoin.visibility(250_000, 4_000_000, 500_000, 500_000), 0.0001f)
        assertEquals(1f, ClipJoin.visibility(0, 4_000_000, 0, 0), 0.0001f)
    }

    @Test
    fun labelsReadNaturally() {
        assertEquals("0.5 s", ClipJoin.lengthLabel(500_000))
        assertEquals("1 s", ClipJoin.lengthLabel(1_000_000))
        assertEquals("1.5 s", ClipJoin.lengthLabel(1_500_000))
        assertTrue(three.summary().startsWith("3 clips · "))
        assertTrue(three.copy(sound = false).summary().endsWith("no sound"))
    }
}
