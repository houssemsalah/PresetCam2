package com.presetcam.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R-073: a photo taken while the camera was being reconfigured waited for it inside the session
 * lock, so the rebind to a configuration the camera accepts could never run. The engine now waits
 * for the camera before it takes the lock, and does not send a request to a camera that reports an
 * error.
 */
class CaptureWaitsOutsideLockSourceTest {
    private fun engine(): String {
        val path = "com/presetcam/camera/CameraEngine.kt"
        val file = listOf(File("src/main/java/$path"), File("app/src/main/java/$path")).first { it.exists() }
        return file.readText()
    }

    @Test
    fun aPhotoWaitsForTheCameraBeforeTakingTheSessionLock() {
        val source = engine()
        val body = source.substringAfter("suspend fun takePhoto(").substringBefore("if (captured !is CaptureOutcome.Saved)")
        val preWait = body.indexOf("awaitCameraOpen(log = false)")
        val lock = body.indexOf("sessionLock.withLock")
        assertTrue("takePhoto waits for the camera outside the lock", preWait in 0 until lock)
        assertTrue("takePhoto checks for a camera error before sending", body.contains("openWait.sendAfterGiveUp(open, cameraReportsError())"))
    }

    @Test
    fun aRecordingDoesNotStartOnACameraThatReportsAnError() {
        assertTrue(engine().contains("openWait.sendAfterGiveUp(awaitCameraOpen(), cameraReportsError())"))
    }
}
