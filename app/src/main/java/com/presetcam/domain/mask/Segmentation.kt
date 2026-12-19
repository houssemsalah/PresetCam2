package com.presetcam.domain.mask

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * Everything around an on-device segmentation model that isn't the model itself: preparing its
 * input, decoding its output into per-class probabilities, mapping classes to mask kinds, and
 * placing the result back on the photo. The runtime (LiteRT) only has to fill a float array.
 */

/** How the photo is fitted into the model's square (or fixed) input. */
enum class ResizeMode {
    /** Squash to the model size (what MediaPipe's Image Segmenter does by default). */
    STRETCH,

    /** Keep the aspect, pad the rest; the padding is cut off the output again. */
    LETTERBOX,
}

/** What the model's output values are. */
enum class Activation {
    /** Already probabilities (0..1, per-pixel sums of 1 for multi-class). */
    PROBABILITIES,
    SOFTMAX,
    SIGMOID,

    /** Probabilities if they look like probabilities, otherwise softmax (multi-class) or sigmoid (one channel). */
    AUTO,
}

/** Tensor layout of a multi-channel output. */
enum class TensorLayout { NHWC, NCHW }

/** Input scaling: model value = (srgb·255 − mean) / std, per channel. */
data class Normalisation(val mean: Float, val std: Float) {
    companion object {
        /** [-1, 1], used by MediaPipe segmenters and DeepLab. */
        val SIGNED: Normalisation = Normalisation(127.5f, 127.5f)

        /** [0, 1]. */
        val UNIT: Normalisation = Normalisation(0f, 255f)
    }
}

/**
 * Where the photo sits inside the model's input of [modelWidth]×[modelHeight]. With
 * [ResizeMode.LETTERBOX] the content is centred and the rest is padding.
 */
data class InputPlan(
    val modelWidth: Int,
    val modelHeight: Int,
    val photoWidth: Int,
    val photoHeight: Int,
    val mode: ResizeMode,
) {
    val contentWidth: Float
    val contentHeight: Float
    val contentLeft: Float
    val contentTop: Float

    init {
        require(modelWidth > 0 && modelHeight > 0 && photoWidth > 0 && photoHeight > 0) { "Sizes must be positive" }
        if (mode == ResizeMode.STRETCH) {
            contentWidth = modelWidth.toFloat()
            contentHeight = modelHeight.toFloat()
        } else {
            val s = min(modelWidth.toFloat() / photoWidth, modelHeight.toFloat() / photoHeight)
            contentWidth = photoWidth * s
            contentHeight = photoHeight * s
        }
        contentLeft = (modelWidth - contentWidth) / 2f
        contentTop = (modelHeight - contentHeight) / 2f
    }

    /**
     * The model's input for [photo] (the whole photo at any size, sRGB 0..1) as a float32 NHWC
     * array of [modelHeight]×[modelWidth]×3. The photo is first box-averaged down close to the
     * model size so fine detail doesn't alias, then sampled bilinearly. Padding is mid-grey.
     */
    fun input(photo: RgbImage, norm: Normalisation): FloatArray {
        val out = FloatArray(modelWidth * modelHeight * 3)
        val factor = max(1, min(photo.width / max(1, contentWidth.roundToInt()), photo.height / max(1, contentHeight.roundToInt())))
        val ch = photo.channels.map { Raster.downsample(it, factor) }
        val sw = ch[0].width.toFloat()
        val sh = ch[0].height.toFloat()
        val pad = (0.5f * 255f - norm.mean) / norm.std
        for (y in 0 until modelHeight) {
            val fy = (y + 0.5f - contentTop) / contentHeight
            for (x in 0 until modelWidth) {
                val fx = (x + 0.5f - contentLeft) / contentWidth
                val o = (y * modelWidth + x) * 3
                if (fx < 0f || fx >= 1f || fy < 0f || fy >= 1f) {
                    out[o] = pad
                    out[o + 1] = pad
                    out[o + 2] = pad
                    continue
                }
                val px = fx * sw - 0.5f
                val py = fy * sh - 0.5f
                for (c in 0..2) out[o + c] = (ch[c].sample(px, py) * 255f - norm.mean) / norm.std
            }
        }
        return out
    }

    /**
     * The part of a model output (of any size, aligned with the model input) that shows the photo,
     * so a letterboxed result maps 1:1 onto the photo again.
     */
    fun photoPart(output: Plane): Plane {
        if (mode == ResizeMode.STRETCH) return output
        val kx = output.width / modelWidth.toFloat()
        val ky = output.height / modelHeight.toFloat()
        val w = max(1, (contentWidth * kx).roundToInt())
        val h = max(1, (contentHeight * ky).roundToInt())
        val left = contentLeft * kx
        val top = contentTop * ky
        val out = Plane(w, h)
        for (y in 0 until h) {
            for (x in 0 until w) out.values[y * w + x] = output.sample(left + x, top + y)
        }
        return out
    }
}

/** Turns a model's raw float output into probability planes. */
object SegmentationDecoder {
    /** Per-class probability planes from a [classes]-channel output of [width]×[height]. */
    fun classes(
        output: FloatArray,
        width: Int,
        height: Int,
        classes: Int,
        activation: Activation = Activation.AUTO,
        layout: TensorLayout = TensorLayout.NHWC,
    ): List<Plane> {
        val n = width * height
        require(classes >= 1 && output.size == n * classes) { "Output has ${output.size} values, expected ${n * classes}" }
        val planes = List(classes) { FloatArray(n) }
        for (i in 0 until n) {
            for (c in 0 until classes) {
                planes[c][i] = if (layout == TensorLayout.NHWC) output[i * classes + c] else output[c * n + i]
            }
        }
        val act = if (activation == Activation.AUTO) detect(planes, n) else activation
        when (act) {
            Activation.SOFTMAX -> for (i in 0 until n) {
                var m = Float.NEGATIVE_INFINITY
                for (c in 0 until classes) m = max(m, planes[c][i])
                var s = 0f
                for (c in 0 until classes) {
                    val e = exp(planes[c][i] - m)
                    planes[c][i] = e
                    s += e
                }
                for (c in 0 until classes) planes[c][i] /= s
            }
            Activation.SIGMOID -> planes.forEach { p -> for (i in 0 until n) p[i] = sigmoid(p[i]) }
            Activation.PROBABILITIES, Activation.AUTO -> planes.forEach { p -> for (i in 0 until n) p[i] = p[i].coerceIn(0f, 1f) }
        }
        return planes.map { Plane(width, height, it) }
    }

    /** A one-channel output (foreground probability or logit). */
    fun binary(output: FloatArray, width: Int, height: Int, activation: Activation = Activation.AUTO): Plane =
        classes(output, width, height, 1, activation).single()

    /**
     * A model that outputs one class index per pixel (argmax already taken, as some DeepLab exports
     * do) as one hard plane per class in [wanted].
     */
    fun labels(output: IntArray, width: Int, height: Int, wanted: Set<Int>): Plane {
        require(output.size == width * height) { "Label map size mismatch" }
        return Plane(width, height, FloatArray(output.size) { if (output[it] in wanted) 1f else 0f })
    }

    private fun detect(planes: List<FloatArray>, n: Int): Activation {
        var inRange = true
        var sumsToOne = true
        val step = max(1, n / 1024)
        var i = 0
        while (i < n && (inRange || sumsToOne)) {
            var s = 0f
            for (p in planes) {
                val v = p[i]
                if (v < -1e-3f || v > 1.001f) inRange = false
                s += v
            }
            if (s < 0.98f || s > 1.02f) sumsToOne = false
            i += step
        }
        return when {
            planes.size == 1 -> if (inRange) Activation.PROBABILITIES else Activation.SIGMOID
            inRange && sumsToOne -> Activation.PROBABILITIES
            else -> Activation.SOFTMAX
        }
    }

    private fun sigmoid(x: Float): Float = 1f / (1f + exp(-x))
}

/**
 * Which model classes make up each mask kind. [background] is the class whose complement is
 * "people" or "subject" for a person-only model.
 */
data class LabelMap(val kinds: Map<SegmentKind, Set<Int>>, val background: Int? = null)

object LabelMaps {
    /** MediaPipe Selfie Multiclass 256×256: 0 background, 1 hair, 2 body skin, 3 face skin, 4 clothes, 5 accessories. */
    val SELFIE_MULTICLASS: LabelMap = LabelMap(
        kinds = mapOf(
            SegmentKind.HAIR to setOf(1),
            SegmentKind.BODY_SKIN to setOf(2),
            SegmentKind.FACE_SKIN to setOf(3),
            SegmentKind.CLOTHES to setOf(4),
            SegmentKind.ACCESSORIES to setOf(5),
        ),
        background = 0,
    )

    /** One-channel person models (MediaPipe Selfie Segmenter): the channel is the person. */
    val PERSON_BINARY: LabelMap = LabelMap(mapOf(SegmentKind.PEOPLE to setOf(0)))

    /** MediaPipe Hair Segmenter: one hair channel after softmax over (background, hair). */
    val HAIR_BINARY: LabelMap = LabelMap(mapOf(SegmentKind.HAIR to setOf(1)), background = 0)

    /** A one-channel sky model (U²-Net sky). */
    val SKY_BINARY: LabelMap = LabelMap(mapOf(SegmentKind.SKY to setOf(0)))

    /** A one-channel salient-object model (BiRefNet, U²-Net, IS-Net): the channel is the subject. */
    val SUBJECT_BINARY: LabelMap = LabelMap(mapOf(SegmentKind.SUBJECT to setOf(0)))

    /**
     * DeepLab v3 trained on ADE20K (151 outputs: 0 "other", then the 150 SceneParsing classes in
     * objectInfo150 order). Indices to check against the exported model's label file.
     */
    val ADE20K: LabelMap = LabelMap(
        kinds = mapOf(
            SegmentKind.SKY to setOf(3),
            SegmentKind.VEGETATION to setOf(5, 10, 18, 67, 73),
            SegmentKind.WATER to setOf(22, 27, 61),
            SegmentKind.MOUNTAINS to setOf(17, 35, 69),
            SegmentKind.ARCHITECTURE to setOf(2, 26, 49, 62),
            SegmentKind.GROUND to setOf(7, 12, 14, 30, 47, 53),
            SegmentKind.PEOPLE to setOf(13),
        ),
    )
}

/** Builds mask-kind probability maps from class planes. */
object SegmentComposer {
    /**
     * One plane per kind in [map] (the sum of its classes' probabilities), plus, when the map has
     * a background class, People and Background (its complement) — and Subject as People when no
     * other model supplied a subject.
     */
    fun compose(classes: List<Plane>, map: LabelMap): Map<SegmentKind, Plane> {
        require(classes.isNotEmpty()) { "No class planes" }
        val w = classes[0].width
        val h = classes[0].height
        val out = LinkedHashMap<SegmentKind, Plane>()
        map.kinds.forEach { (kind, ids) ->
            val p = FloatArray(w * h)
            ids.filter { it in classes.indices }.forEach { c ->
                val v = classes[c].values
                for (i in p.indices) p[i] += v[i]
            }
            for (i in p.indices) p[i] = p[i].coerceIn(0f, 1f)
            out[kind] = Plane(w, h, p)
        }
        map.background?.takeIf { it in classes.indices }?.let { bg ->
            val b = classes[bg].values
            out[SegmentKind.BACKGROUND] = Plane(w, h, FloatArray(w * h) { b[it].coerceIn(0f, 1f) })
            out[SegmentKind.PEOPLE] = Plane(w, h, FloatArray(w * h) { (1f - b[it]).coerceIn(0f, 1f) })
            if (SegmentKind.SUBJECT !in out) out[SegmentKind.SUBJECT] = out.getValue(SegmentKind.PEOPLE)
        }
        if (SegmentKind.SUBJECT in out && SegmentKind.BACKGROUND !in out) {
            val s = out.getValue(SegmentKind.SUBJECT).values
            out[SegmentKind.BACKGROUND] = Plane(w, h, FloatArray(w * h) { 1f - s[it] })
        }
        return out
    }
}

/** Depth models output relative inverse depth (bigger is nearer); this normalises it to closeness 0..1. */
object DepthDecoder {
    /**
     * Closeness 0 (farthest) .. 1 (nearest), stretched between the 1st and 99th percentiles so a
     * few outliers (a lamp, a sliver of sky) don't squash the rest of the range.
     */
    fun closeness(output: FloatArray, width: Int, height: Int, inverseDepth: Boolean = true): Plane {
        require(output.size == width * height) { "Depth map size mismatch" }
        val sorted = output.copyOf().also { it.sort() }
        val lo = sorted[((sorted.size - 1) * 0.01f).toInt()]
        val hi = sorted[((sorted.size - 1) * 0.99f).toInt()]
        val span = max(hi - lo, 1e-6f)
        return Plane(width, height, FloatArray(output.size) {
            val t = ((output[it] - lo) / span).coerceIn(0f, 1f)
            if (inverseDepth) t else 1f - t
        })
    }
}
