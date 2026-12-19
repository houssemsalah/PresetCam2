package com.presetcam.ai

import android.graphics.Bitmap
import com.presetcam.domain.ai.Backend
import com.presetcam.domain.ai.Inpaint
import com.presetcam.domain.edit.BrushMask
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.Frame
import com.presetcam.domain.retouch.Box
import com.presetcam.domain.retouch.RgbImage
import java.io.Closeable
import java.io.File
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * The object eraser's model (MI-GAN): RGB plus a mask in, the filled RGB out, at 512 px.
 * Accepts NCHW or NHWC files. Must be created, run and closed on one thread.
 */
class LiteRtInpaintModel(file: File, wanted: Backend, cacheDir: File?, cacheKey: String?) : Closeable {
    private val session = LiteRtSession(file, wanted, cacheDir, cacheKey)
    private val n = Inpaint.SIZE * Inpaint.SIZE
    private val inNchw: Boolean = layout(session.inputShape, 4)
    private val outNchw: Boolean = layout(session.outputShape, 3)
    private val inBytes = LiteRtSession.floatBuffer(4 * n)
    private val outBytes = LiteRtSession.floatBuffer(3 * n)

    val backend: Backend get() = session.backend

    /** [input] is NCHW [1, 4, 512, 512]; returns NCHW [1, 3, 512, 512], both in −1..1. */
    fun fill(input: FloatArray): FloatArray {
        require(input.size == 4 * n) { "Eraser input must be 4 × ${Inpaint.SIZE}²" }
        val staged = if (inNchw) input else toNhwc(input, 4)
        inBytes.asFloatBuffer().put(staged)
        session.run(inBytes, outBytes)
        val out = FloatArray(3 * n)
        outBytes.asFloatBuffer().get(out)
        return if (outNchw) out else toNchw(out, 3)
    }

    override fun close() = session.close()

    private fun toNhwc(a: FloatArray, c: Int): FloatArray = FloatArray(a.size).also { o -> for (i in 0 until n) for (k in 0 until c) o[i * c + k] = a[k * n + i] }

    private fun toNchw(a: FloatArray, c: Int): FloatArray = FloatArray(a.size).also { o -> for (i in 0 until n) for (k in 0 until c) o[k * n + i] = a[i * c + k] }

    private companion object {
        fun layout(shape: IntArray, channels: Int): Boolean {
            val s = Inpaint.SIZE
            return when {
                shape.contentEquals(intArrayOf(1, channels, s, s)) -> true
                shape.contentEquals(intArrayOf(1, s, s, channels)) -> false
                else -> throw IllegalArgumentException("Unexpected eraser tensor ${shape.joinToString("×")}, expected $channels × $s²")
            }
        }
    }
}

/** Runs the object eraser on a bitmap, changing only the painted area. */
object Eraser {
    /** What happened, for the step report. [note] is null when the area was filled. */
    class Outcome(val applied: Boolean, val note: String?)

    /**
     * Fills what [step] painted in [bitmap] (mutable, changed in place). [frame] places the
     * bitmap in the original photo, where the strokes are stored.
     */
    fun erase(bitmap: Bitmap, frame: Frame, step: EditStep, model: LiteRtInpaintModel): Outcome {
        val box = BrushMask.bounds(step.strokes, 1f) ?: return Outcome(false, "Paint over what you want to remove")
        val left = max(0f, floor(frame.toOutputX(box.left)))
        val top = max(0f, floor(frame.toOutputY(box.top)))
        val right = min(bitmap.width.toFloat(), ceil(frame.toOutputX(box.right)))
        val bottom = min(bitmap.height.toFloat(), ceil(frame.toOutputY(box.bottom)))
        // Painted outside this crop of the photo (a zoomed-in detail view): nothing here to fill.
        if (right - left < 1f || bottom - top < 1f) return Outcome(true, null)
        val crop = Inpaint.cropFor(Box(left, top, right, bottom), bitmap.width, bitmap.height)
        val mask = BrushMask.rasterize(step.strokes, frame.shifted(crop.left, crop.top), crop.width, crop.height)
        val image = RgbImage.blank(crop.width, crop.height)
        BitmapSource(bitmap).read(crop.left, crop.top, image)
        val prepared = Inpaint.prepare(image, mask) ?: return Outcome(false, "Paint over what you want to remove")
        if (prepared.holeShare > Inpaint.MAX_HOLE_SHARE) {
            return Outcome(false, "That area is too large to fill naturally. Remove it in smaller parts")
        }
        val output = model.fill(prepared.input)
        val alpha = Inpaint.merge(image, prepared, output, step.amount, seed = step.strokes.hashCode())
        val pixels = IntArray(crop.width * crop.height)
        bitmap.getPixels(pixels, 0, crop.width, crop.left, crop.top, crop.width, crop.height)
        for (i in pixels.indices) {
            if (alpha.values[i] > 0f) pixels[i] = rgb(image.r.values[i], image.g.values[i], image.b.values[i])
        }
        bitmap.setPixels(pixels, 0, crop.width, crop.left, crop.top, crop.width, crop.height)
        return Outcome(true, null)
    }
}
