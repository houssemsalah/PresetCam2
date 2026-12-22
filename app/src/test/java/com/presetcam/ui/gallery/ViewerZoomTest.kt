package com.presetcam.ui.gallery

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerZoomTest {

    @Test
    fun atFitThePhotoCannotMove() {
        assertEquals(Offset.Zero, ViewerZoom.clamp(Offset(300f, -200f), 1f, 1000f, 2000f))
    }

    @Test
    fun zoomedItPansOnlyAsFarAsItsEdges() {
        // At 2x a 1000 x 2000 screen holds a 2000 x 4000 photo: 500 and 1000 px each way.
        assertEquals(Offset(500f, -1000f), ViewerZoom.clamp(Offset(900f, -5000f), 2f, 1000f, 2000f))
        assertEquals(Offset(120f, 40f), ViewerZoom.clamp(Offset(120f, 40f), 2f, 1000f, 2000f))
    }

    @Test
    fun favouriteColumnOnlyWhereThePhoneHasIt() {
        assertFalse(OwnPhotosQuery.COLUMN_FAVORITE in OwnPhotosQuery.projectionFor(29))
        assertTrue(OwnPhotosQuery.COLUMN_FAVORITE in OwnPhotosQuery.projectionFor(30))
        assertTrue(OwnPhotosQuery.projectionFor(37).toList().containsAll(OwnPhotosQuery.projection.toList()))
    }
}

class GalleryColumnsTest {
    @Test
    fun pinchChangesColumnsWithinLimits() {
        assertEquals(3, GalleryColumns.afterPinch(4, 1.4f))
        assertEquals(3, GalleryColumns.afterPinch(3, 2f))
        assertEquals(5, GalleryColumns.afterPinch(4, 0.7f))
        assertEquals(6, GalleryColumns.afterPinch(6, 0.5f))
        assertEquals(4, GalleryColumns.afterPinch(4, 1.1f))
    }

    @Test
    fun countUnderTheTitle() {
        assertEquals("1 photo", GalleryColumns.count(1, 0))
        assertEquals("2 photos, 1 video", GalleryColumns.count(3, 1))
        assertEquals("1 video", GalleryColumns.count(1, 1))
        assertEquals("", GalleryColumns.count(0, 0))
    }
}
