package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    private fun <T> assertNotNullAnd(v: T?): T {
        assertNotNull(v)
        return v!!
    }
}
