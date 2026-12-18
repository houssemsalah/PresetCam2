package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Looks applied to the saved photo: on Night and Portrait (vendor) photos and with Ultra HDR kept. */
class AfterCaptureGradeTest {
    private val caps = s25UltraRear()
    private val goldenNight = DefaultPresets.NIGHT.copy(look = Look.GOLDEN)
    private val goldenDaily = DefaultPresets.DAILY.copy(look = Look.GOLDEN)

    @Test
    fun vendorPhotosStayUngradedUnlessOptedIn() {
        val off = ExposurePlanner.plan(goldenNight, caps)
        assertNull(off.afterCaptureGrade)
        assertFalse(off.gpuGrade)
        assertNotNull(FilterSupport.blockReason(goldenNight, hlgVideo = false))

        val on = ExposurePlanner.plan(goldenNight, caps, context = PlanContext(gradeVendorPhotos = true))
        assertEquals(AfterCaptureGrade.VENDOR_PHOTO, on.afterCaptureGrade)
        assertEquals(ExtensionKind.NIGHT, on.preset.extension)
        assertFalse("the viewfinder keeps the camera's own colours", on.gpuGrade)
        assertTrue(on.warnings.contains(PlanWarning.LookAfterCapture(AfterCaptureGrade.VENDOR_PHOTO)))
        assertNull(FilterSupport.blockReason(goldenNight, hlgVideo = false, gradeVendorPhotos = true))
    }

    @Test
    fun noLookOrNoExtensionMeansNothingToGradeAfterCapture() {
        val plain = DefaultPresets.NIGHT.copy(look = Look.NONE)
        assertNull(ExposurePlanner.plan(plain, caps, context = PlanContext(gradeVendorPhotos = true)).afterCaptureGrade)
        val noExtension = ExposurePlanner.plan(goldenNight, s25UltraRear(extensions = emptySet()), context = PlanContext(gradeVendorPhotos = true))
        assertEquals(ExtensionKind.NONE, noExtension.preset.extension)
        assertTrue(noExtension.afterCaptureGrade != AfterCaptureGrade.VENDOR_PHOTO)
        val rawOnly = goldenNight.copy(photoFormat = PhotoFormat.RAW)
        assertFalse(ExposurePlanner.vendorGradeAllowed(rawOnly, PlanContext(gradeVendorPhotos = true)))
    }

    @Test
    fun aLookPausesUltraHdrByDefault() {
        val plan = ExposurePlanner.plan(goldenDaily, caps, context = PlanContext(ultraHdrWanted = true))
        assertFalse(plan.ultraHdr)
        assertTrue(plan.gpuGrade)
        assertNull(plan.afterCaptureGrade)
    }

    @Test
    fun keepUltraHdrMovesTheLookToTheSavedPhoto() {
        val context = PlanContext(ultraHdrWanted = true, looksKeepUltraHdr = true)
        val plan = ExposurePlanner.plan(goldenDaily, caps, context = context)
        assertTrue(plan.ultraHdr)
        assertFalse(plan.gpuGrade)
        assertEquals(AfterCaptureGrade.ULTRA_HDR, plan.afterCaptureGrade)
        assertNull(FilterSupport.ultraHdrOffReason(goldenDaily, ultraHdrWanted = true, looksKeepUltraHdr = true))
    }

    @Test
    fun keepUltraHdrNeedsUltraHdrToBeOn() {
        val noUltraHdr = ExposurePlanner.plan(goldenDaily, caps, context = PlanContext(ultraHdrWanted = false, looksKeepUltraHdr = true))
        assertTrue(noUltraHdr.gpuGrade)
        assertNull(noUltraHdr.afterCaptureGrade)
        val unsupported = ExposurePlanner.plan(goldenDaily, s25UltraRear(supportsUltraHdr = false), context = PlanContext(ultraHdrWanted = true, looksKeepUltraHdr = true))
        assertTrue(unsupported.gpuGrade)
        assertNull(unsupported.afterCaptureGrade)
    }

    @Test
    fun afterCaptureIsNotAHardwareAdjustment() {
        assertFalse(PlanWarning.LookAfterCapture(AfterCaptureGrade.ULTRA_HDR).isHardwareAdjustment)
    }
}
