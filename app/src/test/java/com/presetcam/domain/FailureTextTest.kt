package com.presetcam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.FileNotFoundException
import java.io.IOException

/** R-050: the editor names a plain cause, not the exception's own text. */
class FailureTextTest {
    @Test
    fun knownCausesReadPlainly() {
        assertEquals("the photo was moved or deleted", FailureText.cause(FileNotFoundException("/storage/emulated/0/DCIM/x.jpg: open failed: ENOENT")))
        assertEquals("the phone ran out of memory for this photo", FailureText.cause(OutOfMemoryError("Failed to allocate 201326592 bytes")))
        assertEquals("PresetCam no longer has access to this photo", FailureText.cause(SecurityException("Permission Denial: reading com.android.providers.media")))
        assertEquals("the photo could not be read or written", FailureText.cause(IOException("EIO")))
    }

    @Test
    fun exceptionTextNeverReachesTheUser() {
        val raw = "Failed to decode stream: android.graphics.ImageDecoder\$DecodeException"
        assertFalse(FailureText.cause(IllegalStateException(raw)).contains("ImageDecoder"))
    }
}
