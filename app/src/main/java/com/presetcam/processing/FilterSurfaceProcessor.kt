package com.presetcam.processing

import android.graphics.SurfaceTexture
import android.opengl.EGLSurface
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.Surface
import androidx.camera.core.SurfaceOutput
import androidx.camera.core.SurfaceProcessor
import androidx.camera.core.SurfaceRequest
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.FilterSettings
import java.util.concurrent.Executor

/**
 * CameraX [SurfaceProcessor] that runs the filter shader on every camera frame and draws it
 * into each output CameraX hands over (the viewfinder, and the encoder when recording).
 *
 * All callbacks and GL work run on one dedicated thread ([executor]). Filter values are read
 * per frame, so changing them never needs a rebind.
 */
class FilterSurfaceProcessor(private val diagnostics: DiagnosticsLog) : SurfaceProcessor {
    private val thread: HandlerThread = HandlerThread("PresetCamGpuFilter").apply { start() }
    private val handler: Handler = Handler(thread.looper)
    val executor: Executor = Executor { command -> handler.post(command) }

    @Volatile
    private var filter: FilterSettings = FilterSettings()

    private var egl: EglCore? = null
    private var program: FilterProgram? = null
    private var placeholder: EGLSurface? = null
    private var input: InputSlot? = null
    private val outputs: MutableMap<SurfaceOutput, OutputSlot> = LinkedHashMap()
    private val textureMatrix = FloatArray(MATRIX_SIZE)
    private val outputMatrix = FloatArray(MATRIX_SIZE)
    private var frameIndex: Int = 0
    private var reportedFailure: Boolean = false

    private class InputSlot(val texture: Int, val surfaceTexture: SurfaceTexture, val surface: Surface)
    private class OutputSlot(val eglSurface: EGLSurface, val size: Size)

    fun setFilter(settings: FilterSettings) {
        filter = settings.normalized()
    }

    override fun onInputSurface(request: SurfaceRequest) {
        val gl = try {
            ensureGl()
        } catch (e: IllegalStateException) {
            diagnostics.event(TAG, "GPU filter could not start", e)
            request.willNotProvideSurface()
            return
        }
        val texture = gl.createTexture()
        val surfaceTexture = SurfaceTexture(texture).apply {
            setDefaultBufferSize(request.resolution.width, request.resolution.height)
        }
        val surface = Surface(surfaceTexture)
        val slot = InputSlot(texture, surfaceTexture, surface)
        input = slot
        surfaceTexture.setOnFrameAvailableListener({ drawFrame(slot) }, handler)
        request.provideSurface(surface, executor) {
            surfaceTexture.setOnFrameAvailableListener(null)
            surfaceTexture.release()
            surface.release()
            program?.deleteTexture(texture)
            if (input === slot) input = null
        }
        diagnostics.event(TAG, "GPU filter input ${request.resolution}")
    }

    override fun onOutputSurface(surfaceOutput: SurfaceOutput) {
        val core = try {
            ensureGl()
            checkNotNull(egl)
        } catch (e: IllegalStateException) {
            diagnostics.event(TAG, "GPU filter could not start", e)
            surfaceOutput.close()
            return
        }
        val surface = surfaceOutput.getSurface(executor) {
            outputs.remove(surfaceOutput)?.let { core.releaseSurface(it.eglSurface) }
            surfaceOutput.close()
        }
        try {
            outputs[surfaceOutput] = OutputSlot(core.createWindowSurface(surface), surfaceOutput.size)
            diagnostics.event(TAG, "GPU filter output ${surfaceOutput.size} targets=${surfaceOutput.targets}")
        } catch (e: IllegalStateException) {
            diagnostics.event(TAG, "GPU filter output rejected", e)
            surfaceOutput.close()
        }
    }

    private fun ensureGl(): FilterProgram {
        program?.let { return it }
        val core = EglCore(recordable = true)
        val pbuffer = core.createPbufferSurface(1, 1)
        core.makeCurrent(pbuffer)
        val created = FilterProgram(external = true)
        egl = core
        placeholder = pbuffer
        program = created
        return created
    }

    private fun drawFrame(slot: InputSlot) {
        if (slot !== input) return
        val core = egl ?: return
        val gl = program ?: return
        try {
            placeholder?.let { core.makeCurrent(it) }
            slot.surfaceTexture.updateTexImage()
            slot.surfaceTexture.getTransformMatrix(textureMatrix)
            val timestamp = slot.surfaceTexture.timestamp
            val settings = filter
            frameIndex = (frameIndex + 1) % SEED_PERIOD
            // Animated grain on moving pictures, like film.
            val seed = frameIndex * SEED_STEP
            for ((output, target) in outputs) {
                core.makeCurrent(target.eglSurface)
                output.updateTransformMatrix(outputMatrix, textureMatrix)
                gl.draw(slot.texture, outputMatrix, settings, seed, target.size.width, target.size.height)
                core.setPresentationTime(target.eglSurface, timestamp)
                core.swap(target.eglSurface)
            }
        } catch (e: IllegalStateException) {
            // Report once per failure streak; frames keep coming at 30-60 fps.
            if (!reportedFailure) diagnostics.event(TAG, "GPU filter frame failed", e)
            reportedFailure = true
            return
        }
        reportedFailure = false
    }

    private companion object {
        const val TAG = "GpuFilter"
        const val MATRIX_SIZE = 16
        const val SEED_PERIOD = 997
        const val SEED_STEP = 1.37f
    }
}
