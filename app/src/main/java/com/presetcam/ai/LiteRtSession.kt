package com.presetcam.ai

import com.presetcam.domain.ai.Backend
import java.io.Closeable
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.gpu.CompatibilityList
import org.tensorflow.lite.gpu.GpuDelegate
import org.tensorflow.lite.gpu.GpuDelegateFactory

/**
 * One loaded LiteRT model with float32 input and output, on the phone's GPU when it can run there.
 *
 * GPU settings, chosen for photo models run many times in a row:
 * - FP16 arithmetic ("precision loss allowed"): about twice as fast on mobile GPUs, and far below
 *   what a photo shows; every AI result is still checked against the photo afterwards.
 * - Sustained speed: the delegate is built once and reused for every tile.
 * - A compiled-program cache in [cacheDir], keyed by [cacheKey]: the GPU kernels are compiled the
 *   first time only, so later opens take a fraction of a second instead of several.
 *
 * Must be created, run and closed on one thread: the GPU delegate requires it.
 */
class LiteRtSession(file: File, wanted: Backend, cacheDir: File?, cacheKey: String?) : Closeable {
    private var gpu: GpuDelegate? = null
    private val interpreter: Interpreter

    init {
        var created: Interpreter? = null
        if (wanted == Backend.GPU) {
            val delegate = createGpuDelegate(cacheDir, cacheKey)
            if (delegate != null) {
                // A model with an op the GPU cannot run fails here; it then runs on the CPU instead.
                created = runCatching { Interpreter(file, Interpreter.Options().addDelegate(delegate)) }.getOrNull()
                if (created == null) delegate.close() else gpu = delegate
            }
        }
        interpreter = created ?: Interpreter(file, Interpreter.Options().setNumThreads(CPU_THREADS).setUseXNNPACK(true))
        require(interpreter.getInputTensor(0).dataType() == DataType.FLOAT32 && interpreter.getOutputTensor(0).dataType() == DataType.FLOAT32) {
            "Model must take and return float32"
        }
    }

    /** The backend actually in use: the GPU delegate can be refused even when asked for. */
    val backend: Backend get() = if (gpu != null) Backend.GPU else Backend.CPU

    val inputShape: IntArray get() = interpreter.getInputTensor(0).shape()
    val outputShape: IntArray get() = interpreter.getOutputTensor(0).shape()

    /** Runs the model on direct, native-order buffers sized for its input and output. */
    fun run(input: ByteBuffer, output: ByteBuffer) {
        input.rewind()
        output.rewind()
        interpreter.run(input, output)
        output.rewind()
    }

    override fun close() {
        interpreter.close()
        gpu?.close()
    }

    companion object {
        /**
         * CPU fallback threads: the phone's big and middle cores (6 of 8 on a Snapdragon 8 Elite),
         * leaving the rest for the camera and the screen. XNNPACK runs the float kernels.
         */
        private val CPU_THREADS: Int = (Runtime.getRuntime().availableProcessors() - 2).coerceIn(2, 6)

        fun floatBuffer(floats: Int): ByteBuffer = ByteBuffer.allocateDirect(floats * 4).order(ByteOrder.nativeOrder())

        private fun createGpuDelegate(cacheDir: File?, cacheKey: String?): GpuDelegate? = runCatching {
            val list = CompatibilityList()
            try {
                if (!list.isDelegateSupportedOnThisDevice) return@runCatching null
                val options: GpuDelegateFactory.Options = list.bestOptionsForThisDevice
                options.setPrecisionLossAllowed(true)
                options.setInferencePreference(GpuDelegateFactory.Options.INFERENCE_PREFERENCE_SUSTAINED_SPEED)
                if (cacheDir != null && cacheKey != null && (cacheDir.isDirectory || cacheDir.mkdirs())) {
                    options.setSerializationParams(cacheDir.absolutePath, cacheKey)
                }
                GpuDelegate(options)
            } finally {
                list.close()
            }
        }.getOrNull()

        /** A cache key the GPU delegate accepts: letters, digits, dots, dashes and underscores. */
        fun cacheKeyOf(id: String, version: String, sha256: String): String =
            "$id-$version-${sha256.take(16)}".replace(Regex("[^A-Za-z0-9._-]"), "_")
    }
}
