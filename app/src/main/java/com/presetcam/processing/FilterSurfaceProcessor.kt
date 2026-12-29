package com.presetcam.processing

import android.graphics.SurfaceTexture
import android.opengl.EGLSurface
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.Surface
import androidx.camera.core.CameraEffect
import androidx.camera.core.SurfaceOutput
import androidx.camera.core.SurfaceProcessor
import androidx.camera.core.SurfaceRequest
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.GradeParams
import com.presetcam.domain.HorizonLock
import com.presetcam.domain.look.LookLuts
import java.util.concurrent.Executor

/**
 * CameraX [SurfaceProcessor] that runs the filter shader on every camera frame and draws it
 * into each output CameraX hands over (the viewfinder, and the encoder when recording).
 *
 * All callbacks and GL work run on one dedicated thread ([executor]). Filter values are read
 * per frame, so changing them never needs a rebind.
 *
 * Beside the viewfinder it draws the small shared copy the camera screen reads ([frames], see
 * [ViewfinderFrames]), so the screen never has to ask the window for copies of its own.
 */
class FilterSurfaceProcessor(
    private val diagnostics: DiagnosticsLog,
    private val frames: ViewfinderFrames = ViewfinderFrames(),
) : SurfaceProcessor {
    private val thread: HandlerThread = HandlerThread("PresetCamGpuFilter").apply { start() }
    private val handler: Handler = Handler(thread.looper)
    val executor: Executor = Executor { command -> handler.post(command) }

    @Volatile
    private var grade: GradeParams = GradeParams.IDENTITY

    private var egl: EglCore? = null
    private var program: FilterProgram? = null
    private var placeholder: EGLSurface? = null
    private var input: InputSlot? = null
    private val outputs: MutableMap<SurfaceOutput, OutputSlot> = LinkedHashMap()
    private val textureMatrix = FloatArray(MATRIX_SIZE)
    private val outputMatrix = FloatArray(MATRIX_SIZE)
    private var frameIndex: Int = 0
    private var faces: ViewfinderFaces? = null
    private var analysis: ViewfinderAnalysis? = null
    private var reportedFailure: Boolean = false

    private class InputSlot(val texture: Int, val surfaceTexture: SurfaceTexture, val surface: Surface)

    /** EGL surface is created lazily on the first frame and retried, like CameraX's own renderer. */
    private class OutputSlot(val surface: Surface, val size: Size) {
        var eglSurface: EGLSurface? = null
        var failedAttempts: Int = 0
    }

    fun setGrade(params: GradeParams) {
        LookLuts.prewarm(params.lut, params.lutKeepNeutrals)
        grade = params
    }

    /** Horizon lock: frames are turned back by [horizonRoll] and cropped (see HorizonLock). */
    @Volatile
    private var horizonOn: Boolean = false

    @Volatile
    private var horizonRoll: Float = 0f
    private val levelMatrix = FloatArray(MATRIX_SIZE)
    private val leveledMatrix = FloatArray(MATRIX_SIZE)

    fun setHorizonLock(on: Boolean) {
        horizonOn = on
        if (!on) horizonRoll = 0f
    }

    /** The phone's smoothed roll in radians, from the sensor thread. */
    fun setHorizonRoll(radians: Float) {
        horizonRoll = radians
    }

    /** Focus peaking on viewfinder-only outputs; never drawn into a recording. */
    @Volatile
    var peaking: Boolean = false

    override fun onInputSurface(request: SurfaceRequest) {
        val gl = try {
            ensureGl()
        } catch (e: IllegalStateException) {
            diagnostics.error(TAG, "GPU filter could not start (EGL/shader)", e)
            request.willNotProvideSurface()
            return
        }
        val texture = gl.createTexture()
        val surfaceTexture = SurfaceTexture(texture).apply {
            setDefaultBufferSize(request.resolution.width, request.resolution.height)
        }
        val surface = Surface(surfaceTexture)
        val slot = InputSlot(texture, surfaceTexture, surface)
        // A new camera stream: the last session's face, and its copies, are not in it.
        faces?.reset()
        analysis?.reset()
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
        try {
            ensureGl()
        } catch (e: IllegalStateException) {
            diagnostics.error(TAG, "GPU filter could not start (EGL/shader)", e)
            surfaceOutput.close()
            return
        }
        val surface = surfaceOutput.getSurface(executor) {
            outputs.remove(surfaceOutput)?.let { releaseEglSurface(it) }
            surfaceOutput.close()
        }
        outputs[surfaceOutput] = OutputSlot(surface, surfaceOutput.size)
        diagnostics.event(TAG, "GPU filter output ${surfaceOutput.size} targets=${surfaceOutput.targets}")
    }

    private fun ensureGl(): FilterProgram {
        program?.let { return it }
        // ES 3 where the driver has it, for the shared copy's read-back that never waits on the GPU.
        val core = EglCore(recordable = true, preferEs3 = true)
        val pbuffer = core.createPbufferSurface(1, 1)
        core.makeCurrent(pbuffer)
        val created = FilterProgram(external = true)
        egl = core
        placeholder = pbuffer
        program = created
        analysis = ViewfinderAnalysis(frames, es3 = core.glesVersion >= GLES3)
        diagnostics.event(TAG, "GPU filter context OpenGL ES ${core.glesVersion}")
        return created
    }

    /** Never destroy the surface that is current: switch to the 1x1 placeholder first. */
    private fun releaseEglSurface(slot: OutputSlot) {
        val core = egl ?: return
        val eglSurface = slot.eglSurface ?: return
        placeholder?.let { core.makeCurrent(it) }
        core.releaseSurface(eglSurface)
        slot.eglSurface = null
    }

    /**
     * The window can still be held by the previous camera session for a few frames after a
     * rebind, so a failed eglCreateWindowSurface is retried on the next frames.
     */
    private fun eglSurfaceFor(core: EglCore, slot: OutputSlot): EGLSurface? {
        slot.eglSurface?.let { return it }
        if (!slot.surface.isValid) return null
        return try {
            core.createWindowSurface(slot.surface).also {
                if (slot.failedAttempts > 0) diagnostics.event(TAG, "GPU filter output ready after ${slot.failedAttempts} retries")
                slot.eglSurface = it
                slot.failedAttempts = 0
            }
        } catch (e: IllegalStateException) {
            slot.failedAttempts++
            if (slot.failedAttempts == MAX_SILENT_RETRIES) {
                diagnostics.error(TAG, "GPU filter output ${slot.size} still not drawable after $MAX_SILENT_RETRIES frames", e)
            }
            null
        }
    }

    private fun drawFrame(slot: InputSlot) {
        if (slot !== input) return
        val core = egl ?: return
        val gl = program ?: return
        com.presetcam.diagnostics.recorder.CrashRecorder.current?.previewDrawn()
        try {
            placeholder?.let { core.makeCurrent(it) }
            slot.surfaceTexture.updateTexImage()
            slot.surfaceTexture.getTransformMatrix(textureMatrix)
            val timestamp = slot.surfaceTexture.timestamp
            val settings = grade
            frameIndex = (frameIndex + 1) % SEED_PERIOD
            // Animated grain on moving pictures, like film.
            val seed = frameIndex * SEED_STEP
            var copied = false
            for ((output, target) in outputs) {
                val eglSurface = eglSurfaceFor(core, target) ?: continue
                core.makeCurrent(eglSurface)
                output.updateTransformMatrix(outputMatrix, textureMatrix)
                // Both the viewfinder and the recording are levelled, so what you see is what you get.
                val matrix = if (horizonOn) {
                    HorizonLock.levelMatrix(horizonRoll, target.size.width, target.size.height, levelMatrix)
                    Matrix.multiplyMM(leveledMatrix, 0, outputMatrix, 0, levelMatrix, 0)
                    leveledMatrix
                } else {
                    outputMatrix
                }
                val previewOnly = (output.targets and CameraEffect.PREVIEW) != 0 && (output.targets and CameraEffect.VIDEO_CAPTURE) == 0
                // The Portrait tools follow the face on the viewfinder only; photos are retouched in full.
                val face = if (previewOnly && !settings.face.isOff) {
                    val finder = faces ?: ViewfinderFaces(handler).also { faces = it }
                    finder.frame(gl, slot.texture, matrix, target.size.width, target.size.height, settings.face.tone)
                } else {
                    null
                }
                // The shared copy is drawn from the viewfinder's own output (its transform, look and face).
                if (!copied && (output.targets and CameraEffect.PREVIEW) != 0) {
                    copied = true
                    analysis?.frame(gl, slot.texture, matrix, settings, face)
                }
                gl.draw(slot.texture, matrix, settings, seed, target.size.width, target.size.height, peaking && previewOnly, face)
                core.setPresentationTime(eglSurface, timestamp)
                if (!core.swap(eglSurface)) {
                    // Consumer went away (e.g. window resized or encoder stopped): recreate next frame.
                    releaseEglSurface(target)
                }
            }
        } catch (e: IllegalStateException) {
            // Report once per failure streak; frames keep coming at 30-60 fps.
            if (!reportedFailure) diagnostics.error(TAG, "GPU filter frame failed", e)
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
        const val MAX_SILENT_RETRIES = 30
        const val GLES3 = 3
    }
}
