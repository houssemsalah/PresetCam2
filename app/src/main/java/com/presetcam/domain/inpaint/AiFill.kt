package com.presetcam.domain.inpaint

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The on-device AI fill models PresetCam may download, with what each needs. Only weights whose
 * licence allows commercial use are listed (both are checked against the licence files, Dec 19
 * 2026). Both were trained on Places2 images; the weights' own licences are what apply to
 * shipping them.
 *
 * Before download the files are mirrored to the app's GitHub "models" release by
 * tools/models (the manifest only accepts GitHub hosts), with their SHA-256 pinned there.
 *
 * @property upstream where the weights come from, for the manifest and the About screen.
 * @property input fixed square input side in pixels.
 * @property fileMb download size.
 * @property peakMb measured or published peak working memory while running.
 * @property minRamMb phones with less total memory are not offered the model.
 */
enum class AiFillModel(
    val id: String,
    val label: String,
    val licence: String,
    val upstream: String,
    val input: Int,
    val fileMb: Int,
    val peakMb: Int,
    val minRamMb: Int,
    val layout: AiFillLayout,
) {
    /**
     * MI-GAN 512 Places2 (Picsart AI Research, ICCV 2023), fp16 LiteRT build. MIT code and
     * MIT weights (LICENSE-WEIGHTS). Built for phones: tens of milliseconds on a recent GPU.
     * The default AI fill.
     */
    MI_GAN_512(
        id = "migan-512-places2-fp16",
        label = "AI fill",
        licence = "MIT",
        upstream = "https://huggingface.co/litert-community/MI-GAN-512-Places2-LiteRT (from github.com/Picsart-AI-Research/MI-GAN)",
        input = 512,
        fileMb = 17,
        peakMb = 400,
        minRamMb = 6 * 1024,
        layout = AiFillLayout.MIGAN_NCHW4,
    ),

    /**
     * LaMa-Dilated (Samsung AI Center, advimman/lama, Apache-2.0), float TFLite export from
     * Qualcomm AI Hub (Apache-2.0). Better on large, structured holes; about ten times the
     * download. Offered as the "large objects" option.
     */
    LAMA_DILATED_512(
        id = "lama-dilated-512",
        label = "AI fill, large objects",
        licence = "Apache-2.0",
        upstream = "https://huggingface.co/qualcomm/LaMa-Dilated (from github.com/advimman/lama)",
        input = 512,
        fileMb = 174,
        peakMb = 700,
        minRamMb = 8 * 1024,
        layout = AiFillLayout.LAMA_IMAGE_MASK,
    ),
}

/** How a model wants its input and gives its output. */
enum class AiFillLayout {
    /**
     * One input [1, 4, S, S]: channel 0 is `mask − 0.5`, channels 1..3 are `rgb·mask` with rgb in
     * −1..1; mask is 1 where pixels are known, 0 in the hole. Output [1, 3, S, S] in −1..1.
     */
    MIGAN_NCHW4,

    /**
     * Two inputs: image [1, 3, S, S] in 0..1 and mask [1, 1, S, S] with 1 in the hole. Output
     * [1, 3, S, S] in 0..1. The exporter's actual tensor order is checked when the model loads.
     */
    LAMA_IMAGE_MASK,
}

/** Runs a loaded AI fill model. Implemented on the Android side with LiteRT. */
fun interface AiFillRunner {
    /** [inputs] are the model's input tensors in order, NCHW float32; returns the output tensor. */
    fun run(inputs: List<FloatArray>): FloatArray
}

/**
 * The square part of the work crop that goes through the model: the hole and at least as much
 * context again around it, resized to the model's input.
 *
 * @property rect the square in work-crop coordinates (may be clamped smaller at image edges).
 */
class AiFillWindow(val rect: IntRect, val size: Int)

/**
 * Prepares tensors for an [AiFillModel] and turns its output back into a guide image for
 * [PatchMatchInpainter]. The AI decides what goes in the hole at 512 px; PatchMatch then rebuilds
 * it from real full-resolution photo pixels, so a 50 MP photo never gets a soft 512 px patch.
 */
object AiFill {
    /** Context around the hole, as a multiple of the hole's larger side. */
    const val CONTEXT: Float = 1.0f

    fun window(bounds: IntRect, imageWidth: Int, imageHeight: Int, model: AiFillModel): AiFillWindow {
        val side = max(bounds.width, bounds.height)
        val want = max(model.input / 2, (side * (1f + 2f * CONTEXT)).roundToInt())
        val s = min(want, min(imageWidth, imageHeight))
        val cx = (bounds.left + bounds.right) / 2
        val cy = (bounds.top + bounds.bottom) / 2
        val left = InpaintMath.clampInt(cx - s / 2, 0, imageWidth - s)
        val top = InpaintMath.clampInt(cy - s / 2, 0, imageHeight - s)
        return AiFillWindow(IntRect(left, top, left + s, top + s), model.input)
    }

    /** Builds the model's input tensors for [image] and [hole] inside [window]. */
    fun prepare(image: InpaintImage, hole: HoleMask, window: AiFillWindow, model: AiFillModel): List<FloatArray> {
        val s = window.size
        val rgb = image.crop(window.rect).resized(s, s)
        val known = resizeMask(hole.crop(window.rect), s)
        val plane = s * s
        return when (model.layout) {
            AiFillLayout.MIGAN_NCHW4 -> {
                val t = FloatArray(4 * plane)
                for (i in 0 until plane) {
                    val m = known[i]
                    t[i] = m - 0.5f
                    t[plane + i] = (rgb.data[i * 3] * 2f - 1f) * m
                    t[2 * plane + i] = (rgb.data[i * 3 + 1] * 2f - 1f) * m
                    t[3 * plane + i] = (rgb.data[i * 3 + 2] * 2f - 1f) * m
                }
                listOf(t)
            }
            AiFillLayout.LAMA_IMAGE_MASK -> {
                val img = FloatArray(3 * plane)
                val msk = FloatArray(plane)
                for (i in 0 until plane) {
                    img[i] = rgb.data[i * 3]
                    img[plane + i] = rgb.data[i * 3 + 1]
                    img[2 * plane + i] = rgb.data[i * 3 + 2]
                    msk[i] = 1f - known[i]
                }
                listOf(img, msk)
            }
        }
    }

    /**
     * Turns the model's output into a guide the size of [image]: the AI's fill inside the window
     * (sized back up), the photo everywhere else.
     */
    fun guide(image: InpaintImage, output: FloatArray, window: AiFillWindow, model: AiFillModel): InpaintImage {
        val s = window.size
        val plane = s * s
        require(output.size == 3 * plane) { "Model output has ${output.size} values, expected ${3 * plane}" }
        val small = InpaintImage(s, s)
        for (i in 0 until plane) {
            for (c in 0 until 3) {
                val v = output[c * plane + i]
                small.data[i * 3 + c] = when (model.layout) {
                    AiFillLayout.MIGAN_NCHW4 -> (v + 1f) * 0.5f
                    AiFillLayout.LAMA_IMAGE_MASK -> v
                }.coerceIn(0f, 1f)
            }
        }
        val out = image.copy()
        out.paste(small.resized(window.rect.width, window.rect.height), window.rect.left, window.rect.top)
        return out
    }

    /** Fraction of known pixels in each output cell (1 = all known), at [s]×[s]. Any hole pixel makes a cell unknown. */
    private fun resizeMask(mask: HoleMask, s: Int): FloatArray {
        val out = FloatArray(s * s) { 1f }
        val sx = mask.width.toFloat() / s
        val sy = mask.height.toFloat() / s
        for (y in 0 until mask.height) for (x in 0 until mask.width) {
            if (!mask[x, y]) continue
            val ox0 = min(s - 1, (x / sx).toInt())
            val oy0 = min(s - 1, (y / sy).toInt())
            val ox1 = min(s - 1, max(ox0, kotlin.math.ceil((x + 1) / sx).toInt() - 1))
            val oy1 = min(s - 1, max(oy0, kotlin.math.ceil((y + 1) / sy).toInt() - 1))
            for (oy in oy0..oy1) for (ox in ox0..ox1) out[oy * s + ox] = 0f
        }
        return out
    }
}
