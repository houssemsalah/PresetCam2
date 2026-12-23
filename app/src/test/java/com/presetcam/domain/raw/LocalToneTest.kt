package com.presetcam.domain.raw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalToneTest {
    private val cfa = intArrayOf(0, 1, 1, 2)
    private val identity = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

    /** A grey scene, [top] in the upper third (the sky) and [bottom] below it, [w]×[h] photosites. */
    private fun scene(w: Int, h: Int, top: Float, bottom: Float) = FloatArray(w * h) { i -> if (i / w < h / 3) top else bottom }

    @Test
    fun backlitSkyIsDarkenedAndSubjectLiftedWithoutHalo() {
        val w = 384
        val h = 288
        // Sky 4.5 stops over the land, like a camera exposing for a low sun.
        val m = scene(w, h, 0.5f, 0.022f)
        val plan = LocalTone.plan(m, w, h, cfa, identity, 1.0)
        assertNotNull(plan)
        val tone = plan!!
        val sky = tone.gainAt(w / 2, 10, 0.5)
        val land = tone.gainAt(w / 2, h - 10, 0.022)
        assertTrue("sky gain $sky", sky < 0.8)
        assertTrue("land gain $land", land > 1.2)
        // Right under the horizon the land gets the land's gain, not a darker one from the sky.
        val edge = tone.gainAt(w / 2, h / 3 + 2, 0.022)
        assertEquals(land, edge, 0.05 * land)
    }

    @Test
    fun aSceneThatFitsIsLeftAlone() {
        val w = 384
        val h = 288
        // Two stops between sky and land: a photo shows that as it is.
        assertNull(LocalTone.plan(scene(w, h, 0.2f, 0.05f), w, h, cfa, identity, 1.0))
    }

    @Test
    fun nightIsNotLifted() {
        val w = 384
        val h = 288
        // Lamps over a dark street: the lamps are held back, the street stays night-dark.
        val m = scene(w, h, 0.05f, 0.0008f)
        val tone = LocalTone.plan(m, w, h, cfa, identity, 1.0)
        val street = tone?.gainAt(w / 2, h - 10, 0.0008) ?: 1.0
        assertTrue("street gain $street", street <= 1.0001)
    }
}
