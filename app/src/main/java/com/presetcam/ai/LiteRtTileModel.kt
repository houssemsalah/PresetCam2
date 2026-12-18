package com.presetcam.ai

import com.presetcam.domain.ai.Backend
import com.presetcam.domain.retouch.RgbImage
import com.presetcam.domain.ai.TileModel
import java.io.Closeable
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.gpu.CompatibilityList
import org.tensorflow.lite.gpu.GpuDelegate

/**
 * A LiteRT model run on fixed-size RGB tiles. Accepts NHWC ([1, T, T, 3]) or NCHW ([1, 3, T, T])
 * float32 tensors in 0..1, which covers models converted from PyTorch with or without a layout
 * change. Must be created, run and closed on one thread: the GPU delegate requires it.
 */
class LiteRtTileModel(file: File, private val tile: Int, override val scale: Int, wanted: Backend) : TileModel, Closeable {
    private var gpu: GpuDelegate? = null
    private val interpreter: Interpreter

    init {
        var created: Interpreter? = null
        if (wanted == Backend.GPU) {
            val delegate = createGpuDelegate()
            if (delegate != null) {
                // A model with an op the GPU cannot run fails here; it then runs on the CPU instead.
                created = runCatching { Interpreter(file, Interpreter.Options().addDelegate(delegate)) }.getOrNull()
                if (created == null) delegate.close() else gpu = delegate
            }
        }
        interpreter = created ?: Interpreter(file, Interpreter.Options().setNumThreads(CPU_THREADS))
    }

    /** The backend actually in use: the GPU delegate can be refused even when asked for. */
    val backend: Backend get() = if (gpu != null) Backend.GPU else Backend.CPU

    private val inNchw: Boolean
    private val outNchw: Boolean
    private val input: FloatBuffer
    private val output: FloatBuffer
    private val inBytes: ByteBuffer
    private val outBytes: ByteBuffer

    init {
        val inTensor = interpreter.getInputTensor(0)
        val outTensor = interpreter.getOutputTensor(0)
        require(inTensor.dataType() == DataType.FLOAT32 && outTensor.dataType() == DataType.FLOAT32) { "Model must take and return float32" }
        inNchw = layout(inTensor.shape(), tile)
        outNchw = layout(outTensor.shape(), tile * scale)
        inBytes = ByteBuffer.allocateDirect(tile * tile * 3 * FLOAT).order(ByteOrder.nativeOrder())
        outBytes = ByteBuffer.allocateDirect(tile * tile * scale * scale * 3 * FLOAT).order(ByteOrder.nativeOrder())
        input = inBytes.asFloatBuffer()
        output = outBytes.asFloatBuffer()
    }

    override fun run(input: RgbImage): RgbImage {
        require(input.width == tile && input.height == tile) { "Tile must be $tile px" }
        val n = tile * tile
        this.input.clear()
        if (inNchw) {
            for (c in 0 until 3) this.input.put(input.channels[c].values, 0, n)
        } else {
            val r = input.r.values
            val g = input.g.values
            val b = input.b.values
            for (i in 0 until n) {
                this.input.put(r[i])
                this.input.put(g[i])
                this.input.put(b[i])
            }
        }
        inBytes.rewind()
        outBytes.rewind()
        interpreter.run(inBytes, outBytes)
        val size = tile * scale
        val out = RgbImage.blank(size, size)
        val m = size * size
        output.rewind()
        if (outNchw) {
            for (c in 0 until 3) output.get(out.channels[c].values, 0, m)
        } else {
            val r = out.r.values
            val g = out.g.values
            val b = out.b.values
            for (i in 0 until m) {
                r[i] = output.get()
                g[i] = output.get()
                b[i] = output.get()
            }
        }
        out.channels.forEach { p -> for (i in 0 until m) p.values[i] = p.values[i].coerceIn(0f, 1f) }
        return out
    }

    override fun close() {
        interpreter.close()
        gpu?.close()
    }

    private companion object {
        const val FLOAT = 4

        fun createGpuDelegate(): GpuDelegate? = runCatching {
            val list = CompatibilityList()
            try {
                if (list.isDelegateSupportedOnThisDevice) GpuDelegate(list.bestOptionsForThisDevice) else null
            } finally {
                list.close()
            }
        }.getOrNull()
        const val CPU_THREADS = 4

        /** True for NCHW. Refuses any shape that is not one 3-channel square of [side] pixels. */
        fun layout(shape: IntArray, side: Int): Boolean = when {
            shape.contentEquals(intArrayOf(1, side, side, 3)) -> false
            shape.contentEquals(intArrayOf(1, 3, side, side)) -> true
            else -> throw IllegalArgumentException("Unexpected tensor shape ${shape.joinToString("×")}, expected a $side px RGB tile")
        }
    }
}
