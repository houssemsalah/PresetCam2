package com.presetcam.ui.gallery

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryAccessTest {
    @Test
    fun asksForTheRightPermissionsOnEachAndroidVersion() {
        assertArrayEquals(arrayOf(GalleryAccess.READ_STORAGE, GalleryAccess.MEDIA_LOCATION), GalleryAccess.permissions(29))
        assertArrayEquals(arrayOf(GalleryAccess.READ_STORAGE, GalleryAccess.MEDIA_LOCATION), GalleryAccess.permissions(32))
        assertArrayEquals(
            arrayOf(GalleryAccess.READ_IMAGES, GalleryAccess.READ_VIDEO, GalleryAccess.MEDIA_LOCATION),
            GalleryAccess.permissions(33),
        )
        assertArrayEquals(
            arrayOf(GalleryAccess.READ_IMAGES, GalleryAccess.READ_VIDEO, GalleryAccess.READ_SELECTED, GalleryAccess.MEDIA_LOCATION),
            GalleryAccess.permissions(34),
        )
    }

    @Test
    fun selectedPhotosOnlyIsNotFullAccess() {
        val onlySelected = setOf(GalleryAccess.READ_SELECTED)
        assertFalse(GalleryAccess.hasFullAccess(34) { it in onlySelected })
        assertTrue(GalleryAccess.hasFullAccess(34) { it == GalleryAccess.READ_IMAGES })
        assertTrue(GalleryAccess.hasFullAccess(30) { it == GalleryAccess.READ_STORAGE })
        assertFalse(GalleryAccess.hasFullAccess(30) { false })
    }
}

class FilmstripMathTest {
    @Test
    fun theTileUnderTheCentreMovesOnAtHalfASlot() {
        assertEquals(3, FilmstripMath.centred(3, 0, 100f))
        assertEquals(3, FilmstripMath.centred(3, 50, 100f))
        assertEquals(4, FilmstripMath.centred(3, 51, 100f))
        assertEquals(0, FilmstripMath.centred(0, 10, 0f))
    }
}
