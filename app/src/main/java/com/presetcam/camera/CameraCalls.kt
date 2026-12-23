package com.presetcam.camera

import androidx.camera.core.CameraControl
import kotlinx.coroutines.CancellationException

/** How a call to the camera that may fail on its own (a newer request, a closed session) ended. */
enum class CameraCallEnd { DONE, SUPERSEDED, DROPPED, FAILED }

/**
 * Runs one camera control call and reports how it ended, so a failed request never ends the app.
 * Cancellation and real errors (out of memory and the like) still go up.
 *
 * CameraX can drop a request without answering it when the session closes under it; its future
 * then fails with CallbackToFutureAdapter.FutureGarbageCollectedException, which is a bare
 * Throwable, not an Exception. A catch of Exception missed it, and the 30-minute stress run
 * crashed on it after 1,339 taps (R-062).
 */
suspend fun runCameraCall(block: suspend () -> Unit, onEnd: (CameraCallEnd, Throwable?) -> Unit) {
    val end: CameraCallEnd
    var failure: Throwable? = null
    try {
        block()
        end = CameraCallEnd.DONE
    } catch (e: CancellationException) {
        throw e
    } catch (e: Error) {
        throw e
    } catch (e: CameraControl.OperationCanceledException) {
        failure = e
        end = CameraCallEnd.SUPERSEDED
    } catch (e: Exception) {
        failure = e
        end = CameraCallEnd.FAILED
    } catch (e: Throwable) {
        failure = e
        end = CameraCallEnd.DROPPED
    }
    onEnd(end, failure)
}
