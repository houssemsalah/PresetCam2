package com.presetcam.ai

import com.presetcam.domain.ai.Backend
import com.presetcam.domain.ai.TileModel
import com.presetcam.domain.ai.ValueRange
import com.presetcam.domain.retouch.RgbImage
import java.io.Closeable
import java.io.File
import java.nio.ByteBuffer
import java.nio.FloatBuffer

/**
 * A LiteRT model run on fixed-size RGB tiles. Accepts NHWC ([1, T, T, 3]) or NCHW ([1, 3, T, T])
 * float32 tensors in [range], which covers models converted from PyTorch with or without a layout
 * change. Must be created, run and closed on one thread: the GPU delegate requires it.
 */
class LiteRtTileModel(
    file: File,
    private val tile: Int,
    override val scale: Int,
    wanted: Backend,
    private val range: ValueRange = ValueRange.UNIT,
    cacheDir: File? = null,
    cacheKey: String? = null,
) : TileModel, Closeable {
    private val session = LiteRtSession(file, wanted, cacheDir, cacheKey)

    /** The backend actually in use: the GPU delegate can be refused even when asked for. */
    val backend: Backend get() = session.backend

    private val inNchw: Boolean = layout(session.inputShape, tile)
    private val outNchw: Boolean = layout(session.outputShape, tile * scale)
    private val inBytes: ByteBuffer = LiteRtSession.floatBuffer(tile * tile * 3)
    private val outBytes: ByteBuffer = LiteRtSession.floatBuffer(tile * tile * scale * scale * 3)
    private val input: FloatBuffer = inBytes.asFloatBuffer()
    private val output: FloatBuffer = outBytes.asFloatBuffer()

    // Staging arrays: one bulk copy per tile instead of a buffer call per value.
    private val inStage = FloatArray(tile * tile * 3)
    private val outStage = FloatArray(tile * tile * scale * scale * 3)

    override fun run(input: RgbImage): RgbImage {
        require(input.width == tile && input.height == tile) { "Tile must be $tile px" }
        val n = tile * tile
        val signed = range == ValueRange.SIGNED
        val r = input.r.values
        val g = input.g.values
        val b = input.b.values
        if (inNchw) {
            for (i in 0 until n) {
                inStage[i] = enc(r[i], signed)
                inStage[n + i] = enc(g[i], signed)
                inStage[2 * n + i] = enc(b[i], signed)
            }
        } else {
            for (i in 0 until n) {
                inStage[3 * i] = enc(r[i], signed)
                inStage[3 * i + 1] = enc(g[i], signed)
                inStage[3 * i + 2] = enc(b[i], signed)
            }
        }
        this.input.clear()
        this.input.put(inStage)
        session.run(inBytes, outBytes)
        output.rewind()
        output.get(outStage)
        val size = tile * scale
        val out = RgbImage.blank(size, size)
        val m = size * size
        val outR = out.r.values
        val outG = out.g.values
        val outB = out.b.values
        if (outNchw) {
            for (i in 0 until m) {
                outR[i] = dec(outStage[i], signed)
                outG[i] = dec(outStage[m + i], signed)
                outB[i] = dec(outStage[2 * m + i], signed)
            }
        } else {
            for (i in 0 until m) {
                outR[i] = dec(outStage[3 * i], signed)
                outG[i] = dec(outStage[3 * i + 1], signed)
                outB[i] = dec(outStage[3 * i + 2], signed)
            }
        }
        return out
    }

    override fun close() = session.close()

    private companion object {
        fun enc(v: Float, signed: Boolean): Float = if (signed) v * 2f - 1f else v

        fun dec(v: Float, signed: Boolean): Float = (if (signed) (v + 1f) * 0.5f else v).coerceIn(0f, 1f)

        /** True for NCHW. Refuses any shape that is not one 3-channel square of [side] pixels. */
        fun layout(shape: IntArray, side: Int): Boolean = when {
            shape.contentEquals(intArrayOf(1, side, side, 3)) -> false
            shape.contentEquals(intArrayOf(1, 3, side, side)) -> true
            else -> throw IllegalArgumentException("Unexpected tensor shape ${shape.joinToString("×")}, expected a $side px RGB tile")
        }
    }
}
