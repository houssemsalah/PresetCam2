package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkinMaskStoreTest {
    private fun flat(w: Int, h: Int, v: Float) = Plane(w, h, FloatArray(w * h) { v })

    @Test
    fun theModelRunsOncePerFacePerPhotoHoweverManyRendersFollow() = runBlocking {
        val store = SkinMaskStore()
        val photo = Any()
        val crop = SkinMaskStore.Crop(10, 10, 100, 100)
        repeat(20) { store.ensure(photo, 400, 300, listOf(crop)) { c -> SkinMaskStore.Entry(c, flat(64, 64, 1f), null) } }
        assertEquals(1, store.runs)
        // A face whose model can't run is asked once too.
        val other = SkinMaskStore.Crop(200, 10, 80, 80)
        repeat(5) { store.ensure(photo, 400, 300, listOf(other)) { null } }
        assertEquals(2, store.runs)
        assertNull(store.skinFor(photo, 400, 300, SkinMaskStore.Crop(290, 200, 50, 50)))
    }

    @Test
    fun overlappingFacesTakeTheLargerMaskNotTheSum() = runBlocking {
        val store = SkinMaskStore()
        val photo = Any()
        val a = SkinMaskStore.Crop(0, 0, 100, 100)
        val b = SkinMaskStore.Crop(50, 0, 100, 100)
        store.ensure(photo, 200, 100, listOf(a, b)) { c -> SkinMaskStore.Entry(c, flat(32, 32, if (c == a) 0.7f else 0.6f), null) }
        val skin = assertNotNullAnd(store.skinFor(photo, 200, 100, a))
        assertEquals(0.7f, skin.face[25, 50], 1e-4f)
        assertEquals(0.7f, skin.face[75, 50], 1e-4f) // overlap: max(0.7, 0.6), not 1.3
        val right = assertNotNullAnd(store.skinFor(photo, 200, 100, b))
        assertEquals(0.7f, right.face[10, 50], 1e-4f)
        assertEquals(0.6f, right.face[90, 50], 1e-4f)
    }

    @Test
    fun aDifferentPhotoNeverGetsAnotherPhotosMasks() = runBlocking {
        val store = SkinMaskStore(capacity = 2)
        val one = Any()
        val two = Any()
        val crop = SkinMaskStore.Crop(0, 0, 50, 50)
        store.ensure(one, 100, 100, listOf(crop)) { c -> SkinMaskStore.Entry(c, flat(8, 8, 1f), null) }
        assertNull(store.skinFor(two, 100, 100, crop))
        assertNull(store.skinFor(one, 200, 200, crop))
        store.ensure(two, 100, 100, listOf(crop)) { c -> SkinMaskStore.Entry(c, flat(8, 8, 0.5f), null) }
        store.ensure(Any(), 100, 100, listOf(crop)) { c -> SkinMaskStore.Entry(c, flat(8, 8, 0.2f), null) }
        // Capacity 2: the oldest photo's masks are dropped.
        assertNull(store.skinFor(one, 100, 100, crop))
        assertEquals(0.5f, assertNotNullAnd(store.skinFor(two, 100, 100, crop)).face[10, 10], 1e-4f)
    }

    /**
     * Dehaze's guard: face and body skin over the whole photo at the guard's size, full inside the
     * skin, ramped inwards from the skin's edge, and nothing two cells or more outside it.
     */
    @Test
    fun theDehazeGuardCoversFaceAndBodySkinAndStopsAtItsEdge() = runBlocking {
        val store = SkinMaskStore()
        val photo = Any()
        val crop = SkinMaskStore.Crop(800, 400, 1600, 1600)
        // Face skin on the crop's left half, body skin on the bottom quarter, nothing elsewhere.
        val face = Plane(64, 64, FloatArray(64 * 64) { i -> if (i % 64 < 32) 1f else 0f })
        val body = Plane(64, 64, FloatArray(64 * 64) { i -> if (i / 64 >= 48) 1f else 0f })
        store.ensure(photo, 4000, 3000, listOf(crop)) { c -> SkinMaskStore.Entry(c, face, body) }
        val g = assertNotNullAnd(store.guardFor(photo, 4000, 3000))
        assertEquals(SkinMaskStore.GUARD_LONG, g.width)
        assertEquals(240, g.height)
        // The crop covers cells 64..192 across and 32..160 down (12.5 photo pixels a cell).
        assertEquals(1f, g[90, 80], 1e-4f) // well inside the face skin
        assertEquals(1f, g[170, 150], 1e-4f) // well inside the body skin
        assertEquals(0f, g[170, 80], 1e-4f) // the crop's right half above the body: no skin
        assertEquals(0f, g[30, 80], 1e-4f) // outside the crop
        assertEquals(0f, g[61, 80], 1e-4f) // three cells left of the skin's edge
        val edge = g[64, 80]
        assertTrue("the edge cell holds $edge, a ramp", edge in 0.2f..0.8f)
        assertNull(SkinMaskStore().guardFor(photo, 4000, 3000))
    }

    private fun <T> assertNotNullAnd(v: T?): T {
        assertNotNull(v)
        return v!!
    }
}
