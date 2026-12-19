package com.presetcam.camera

import androidx.camera.core.ImageProxy
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * A stream of viewfinder frames (YUV) beside the photo stream, for features that look at what the
 * camera sees between shots: panorama sweeps and the moments around a motion photo. It is bound
 * only in plain photo sessions (no vendor extension) and only while a feature asks for it.
 */
enum class FrameTap(val width: Int, val height: Int) {
    /** Motion photos: the 1.5 s before and after the shutter, as video. */
    MOTION(1440, 1080),
    /** Panorama: frames stitched into the final image, so the largest size that streams smoothly. */
    PANORAMA(1920, 1440),
}

/** Receives tapped frames on the frame thread. It must not close the image and must return quickly. */
fun interface FrameSink {
    fun onFrame(image: ImageProxy)
}

/**
 * Hands every tapped frame to the registered sinks, then closes it. Frames arrive on one
 * background thread; a slow sink drops frames (CameraX keeps only the latest) instead of
 * backing up the camera.
 */
class FrameHub {
    private val sinks = CopyOnWriteArraySet<FrameSink>()
    val executor: ExecutorService = Executors.newSingleThreadExecutor { r -> Thread(r, "PresetCam-frames") }

    fun add(sink: FrameSink) {
        sinks += sink
    }

    fun remove(sink: FrameSink) {
        sinks -= sink
    }

    internal fun dispatch(image: ImageProxy, onError: (Throwable) -> Unit) {
        try {
            for (sink in sinks) {
                try {
                    sink.onFrame(image)
                } catch (e: RuntimeException) {
                    onError(e)
                }
            }
        } finally {
            image.close()
        }
    }
}

/** Copies a YUV_420_888 frame into NV21 (Y plane, then interleaved V/U), whatever its strides. */
fun ImageProxy.toNv21(): ByteArray {
    val w = width
    val h = height
    val out = ByteArray(w * h * 3 / 2)
    val yPlane = planes[0]
    val yBuf = yPlane.buffer
    val yRow = yPlane.rowStride
    val yPix = yPlane.pixelStride
    var o = 0
    if (yPix == 1) {
        for (row in 0 until h) {
            yBuf.position(row * yRow)
            yBuf.get(out, o, w)
            o += w
        }
    } else {
        for (row in 0 until h) for (col in 0 until w) out[o++] = yBuf.get(row * yRow + col * yPix)
    }
    val u = planes[1]
    val v = planes[2]
    val uBuf = u.buffer
    val vBuf = v.buffer
    val cw = w / 2
    val ch = h / 2
    for (row in 0 until ch) {
        val ur = row * u.rowStride
        val vr = row * v.rowStride
        for (col in 0 until cw) {
            out[o++] = vBuf.get(vr + col * v.pixelStride)
            out[o++] = uBuf.get(ur + col * u.pixelStride)
        }
    }
    yBuf.rewind()
    return out
}
