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
