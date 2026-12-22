package com.presetcam.domain.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RAW + JPEG: a camera that cannot write the DNG still keeps the photo's JPEG. */
class RawJpegPairTest {
    @Test
    fun bothFilesSaved() {
        val pair = RawJpegPair<String>()
        pair.saved("dng")
        assertFalse(pair.complete)
        pair.saved("jpg")
        assertTrue(pair.complete)
        assertEquals(RawJpegPair.Result.Saved(listOf("dng", "jpg")), pair.result())
    }

    @Test
    fun dngFailsThenJpegSaved() {
        // The Android 17 emulator: DngCreator fails first, the JPEG arrives just after.
        val pair = RawJpegPair<String>()
        pair.failed("Image with an unsupported format was used")
        assertFalse(pair.complete)
        pair.saved("jpg")
        assertTrue(pair.complete)
        assertEquals(RawJpegPair.Result.Partial(listOf("jpg"), "Image with an unsupported format was used"), pair.result())
    }

    @Test
    fun jpegSavedThenDngFails() {
        val pair = RawJpegPair<String>()
        pair.saved("jpg")
        pair.failed("dng error")
        assertEquals(RawJpegPair.Result.Partial(listOf("jpg"), "dng error"), pair.result())
    }

    @Test
    fun bothFail() {
        val pair = RawJpegPair<String>()
        pair.failed("first")
        pair.failed("second")
        assertTrue(pair.complete)
        assertEquals(RawJpegPair.Result.Failed<String>("first"), pair.result())
    }

    @Test
    fun secondReportNeverCame() {
        // The grace period ran out: keep what was saved, or fail clearly when nothing was.
        val one = RawJpegPair<String>().apply { saved("jpg") }
        assertFalse(one.complete)
        assertEquals(RawJpegPair.Result.Partial(listOf("jpg"), null), one.result())

        val none = RawJpegPair<String>().apply { failed("dng error") }
        assertEquals(RawJpegPair.Result.Failed<String>("dng error"), none.result())
    }

    @Test
    fun savedWithoutUrisStillCountsAsSaved() {
        // CameraX may not say where a file went: two successes are still a saved photo.
        val pair = RawJpegPair<String>()
        pair.saved(null)
        pair.saved(null)
        assertEquals(RawJpegPair.Result.Saved(emptyList<String>()), pair.result())
    }
}
