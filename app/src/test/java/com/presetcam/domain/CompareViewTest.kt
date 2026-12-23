package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CompareViewTest {
    private val shipped = CameraPreset(id = "p", name = "P", look = Look.entries.first { it != Look.NONE }, exposure = ExposureSettings(evThirds = 1))

    @Test
    fun normalCameraHasNothingOfThePresetButKeepsTheLens() {
        val mine = shipped.copy(zoomRatio = 3f, whiteBalance = WhiteBalance.Locked, exposure = ExposureSettings(evThirds = -2))
        val normal = CompareView.normal(mine)
        assertEquals(Look.NONE, normal.look)
        assertEquals(FilterSettings(), normal.filter)
        assertEquals(0, normal.exposure.evThirds)
        assertEquals(WhiteBalance.Auto, normal.whiteBalance)
        assertEquals(3f, normal.zoomRatio, 0f)
    }

    @Test
    fun presetOnlyTakesWhatShowsFromThePresetAndNothingElse() {
        val mine = shipped.copy(zoomRatio = 2f, look = Look.NONE, exposure = ExposureSettings(evThirds = 3))
        val view = CompareView.presetOnly(mine, shipped)
        assertEquals(shipped.look, view.look)
        assertEquals(1, view.exposure.evThirds)
        assertEquals(2f, view.zoomRatio, 0f)
    }

    @Test
    fun theReferenceIsTheSavedPresetThenTheShippedOneAndNoneWhenNothingChanged() {
        val saved = shipped.copy(exposure = ExposureSettings(evThirds = 2))
        val working = saved.copy(look = Look.NONE)
        assertEquals(saved, CompareView.reference(working, saved, shipped))
        assertEquals(shipped, CompareView.reference(saved, saved, shipped))
        assertNull(CompareView.reference(shipped, shipped, shipped))
        // A change that doesn't show in the viewfinder (the zoom) is nothing to compare.
        assertNull(CompareView.reference(shipped.copy(zoomRatio = 5f), shipped, shipped))
    }

    @Test
    fun releasingShowsThePhotoAsItWillBeTaken() {
        assertNull(CompareView.shown(CameraCompare.NONE, shipped, shipped))
        assertNotNull(CompareView.shown(CameraCompare.NORMAL, shipped, null))
        assertNull(CompareView.shown(CameraCompare.PRESET, shipped, null))
    }
}
