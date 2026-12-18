package com.presetcam.camera

import android.annotation.SuppressLint
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.HandlerThread
import com.presetcam.domain.probe.CameraProfile
import com.presetcam.domain.probe.HiddenCamera
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Looks past the public camera list. Some manufacturers keep extra camera ids (full-resolution
 * sensor modes, depth or macro streams) out of [CameraManager.getCameraIdList] and only answer
 * for them when asked by id, sometimes only for allow-listed packages. This scan asks for every
 * id up to [MAX_ID], records what each answers with, and tries a real open so the result says
 * whether this app may actually use it, not only whether it is described.
 */
class HiddenCameraScan(
    private val manager: CameraManager,
    private val describe: (String, CameraCharacteristics) -> CameraProfile,
) {

    suspend fun scan(knownIds: Set<String>): List<HiddenCamera> {
        val thread = HandlerThread("presetcam-hidden-scan").apply { start() }
        val handler = Handler(thread.looper)
        try {
            return (0..MAX_ID).map(Int::toString).filter { it !in knownIds }.mapNotNull { id ->
                val chars = try {
                    manager.getCameraCharacteristics(id)
                } catch (_: IllegalArgumentException) {
                    return@mapNotNull null
                } catch (e: CameraAccessException) {
                    return@mapNotNull HiddenCamera(id, null, false, "characteristics refused: ${e.reason}")
                } catch (e: SecurityException) {
                    return@mapNotNull HiddenCamera(id, null, false, "characteristics refused: ${e.message.orEmpty()}")
                }
                val profile = try {
                    describe(id, chars)
                } catch (e: RuntimeException) {
                    return@mapNotNull HiddenCamera(id, null, false, "unreadable: ${e.javaClass.simpleName}")
                }
                val error = tryOpen(id, handler)
                HiddenCamera(id, profile, error == null, error)
            }
        } finally {
            thread.quitSafely()
        }
    }

    /** Opens and immediately closes the camera. Returns null when it opened, else the reason it did not. */
    @SuppressLint("MissingPermission")
    private suspend fun tryOpen(id: String, handler: Handler): String? = withTimeoutOrNull(OPEN_TIMEOUT_MS) {
        suspendCancellableCoroutine { cont ->
            val callback = object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    camera.close()
                    if (cont.isActive) cont.resume(null)
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    if (cont.isActive) cont.resume("disconnected on open")
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    if (cont.isActive) cont.resume("open error $error")
                }
            }
            try {
                manager.openCamera(id, callback, handler)
            } catch (e: CameraAccessException) {
                cont.resume("open refused: ${e.reason}")
            } catch (e: SecurityException) {
                cont.resume("open refused: ${e.message.orEmpty()}")
            } catch (e: IllegalArgumentException) {
                cont.resume("open refused: ${e.message.orEmpty()}")
            }
        }
    } ?: "open timed out"

    companion object {
        const val MAX_ID: Int = 99
        private const val OPEN_TIMEOUT_MS: Long = 3_000L

        /** Characteristics/request key names outside the public "android." namespace. */
        fun vendorKeyNames(names: List<String>): List<String> =
            names.filterNot { it.startsWith("android.") }.distinct().sorted()
    }
}
