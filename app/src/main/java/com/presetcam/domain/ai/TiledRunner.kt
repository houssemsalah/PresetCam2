package com.presetcam.domain.ai

import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.RgbImage
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Reads RGB 0..1 from a full-size image. Coordinates outside it repeat the nearest edge pixel. */
interface PixelSource {
    val width: Int
    val height: Int

    /** Fills [into] with the [into].width × [into].height block starting at [x], [y]. */
    fun read(x: Int, y: Int, into: RgbImage)
}

/** Receives finished blocks of the output image. */
fun interface PixelSink {
    /** Writes the block of [from] starting at [fromX], [fromY], [width] × [height], at [x], [y] of the output. */
    fun write(x: Int, y: Int, from: RgbImage, fromX: Int, fromY: Int, width: Int, height: Int)
}

/** A model run on one window. Input is size × size, output is size·[scale] square. */
interface TileModel {
    val scale: Int

    fun run(input: RgbImage): RgbImage
}

/**
 * How much of the model's result to keep at each source pixel, 0..1: the tool's intensity
 * times its mask. 1 keeps the model's output, 0 keeps the photo as it was (smoothly enlarged
 * for an upscale).
 */
fun interface BlendWeight {
    fun at(x: Float, y: Float): Float

    companion object {
        fun constant(value: Float): BlendWeight = BlendWeight { _, _ -> value }
    }
}

/**
 * Runs a [TileModel] over a whole image tile by tile, so memory stays bounded whatever the
 * photo's size, and measures how far the result drifted from the photo while it goes.
 */
object TiledRunner {
    fun run(
        source: PixelSource,
        sink: PixelSink,
        model: TileModel,
        plan: TilePlan,
        weight: BlendWeight = BlendWeight.constant(1f),
        progress: (done: Int, total: Int) -> Unit = { _, _ -> },
        cancelled: () -> Boolean = { false },
    ): FidelityReport {
        require(source.width == plan.width && source.height == plan.height) { "Plan does not match the image" }
        val scale = model.scale
        val window = RgbImage.blank(plan.tile, plan.tile)
        val meter = FidelityMeter(scale)
        plan.tiles.forEachIndexed { index, tile ->
            if (cancelled()) throw CancelledRun()
            source.read(tile.x, tile.y, window)
            val result = model.run(window)
            require(result.width == plan.tile * scale && result.height == plan.tile * scale) {
                "Model returned ${result.width}×${result.height}, expected ${plan.tile * scale} square"
            }
            val ox = (tile.coreX - tile.x) * scale
            val oy = (tile.coreY - tile.y) * scale
            val ow = tile.coreWidth * scale
            val oh = tile.coreHeight * scale
            meter.add(window, tile.coreX - tile.x, tile.coreY - tile.y, tile.coreWidth, tile.coreHeight, result)
            blend(window, result, ox, oy, ow, oh, scale, tile, weight)
            sink.write(tile.coreX * scale, tile.coreY * scale, result, ox, oy, ow, oh)
            progress(index + 1, plan.tiles.size)
        }
        return meter.report()
    }

    class CancelledRun : RuntimeException("Cancelled")

    /** Mixes the model's output with the (enlarged) input where [weight] is below 1, in place. */
    private fun blend(input: RgbImage, output: RgbImage, ox: Int, oy: Int, ow: Int, oh: Int, scale: Int, tile: Tile, weight: BlendWeight) {
        val inv = 1f / scale
        for (y in oy until oy + oh) {
            val sy = (y + 0.5f) * inv - 0.5f
            for (x in ox until ox + ow) {
                val sx = (x + 0.5f) * inv - 0.5f
                val w = weight.at(tile.x + sx, tile.y + sy).coerceIn(0f, 1f)
                if (w >= 1f) continue
                val i = y * output.width + x
                for (c in 0 until 3) {
                    val o = output.channels[c]
                    val base = if (scale == 1) input.channels[c].values[i] else input.channels[c].sample(sx, sy)
                    o.values[i] = base + w * (o.values[i] - base)
                }
            }
        }
    }
}

/**
 * How far an AI result is from the photo it came from, at a scale where the model should not
 * have changed anything: both are averaged over blocks of [BLOCK] source pixels and compared.
 * Real detail recovery adds fine texture and leaves these block averages alone; a model that
 * hallucinates shapes, shifts colour or misaligns shows up here.
 *
 * @property meanError mean absolute difference of the block averages (0..1).
 * @property worstBlock the largest single-block difference.
 * @property colourShift mean signed difference per channel, R, G, B.
 * @property outliers how many blocks differ by more than [MAX_WORST].
 *
 * A result passes when it is close on average, shifts no colour, has no block past
 * [HARD_WORST] and at most one block in [OUTLIER_SHARE] past [MAX_WORST]. A photo of millions of
 * pixels has tens of thousands of blocks, and a few dozen of them a little over the line (grain
 * clusters or specular points the denoiser smoothed, 0.2 % at most) are no reason to throw a
 * minutes-long result away;
 * an invented shape differs by far more, or over many blocks, and still fails.
 */
data class FidelityReport(
    val meanError: Float,
    val worstBlock: Float,
    val colourShift: List<Float>,
    val blocks: Int,
    val outliers: Int = if (worstBlock > MAX_WORST) 1 else 0,
) {
    val passed: Boolean
        get() = blocks == 0 || (
            meanError <= MAX_MEAN &&
                worstBlock <= HARD_WORST &&
                outliers <= allowedOutliers(blocks) &&
                colourShift.all { abs(it) <= MAX_SHIFT }
            )

    val summary: String
        get() = "mean %.4f, worst %.3f, %d over %.2f, shift R%+.4f G%+.4f B%+.4f over %d blocks".format(
            meanError, worstBlock, outliers, MAX_WORST, colourShift[0], colourShift[1], colourShift[2], blocks,
        )

    companion object {
        const val MAX_MEAN: Float = 0.015f
        const val MAX_WORST: Float = 0.12f
        const val HARD_WORST: Float = 0.2f
        const val OUTLIER_SHARE: Int = 500

        /** Smallest image, in blocks, that may have any block past [MAX_WORST] (about 2 MP). */
        const val MIN_BLOCKS_FOR_OUTLIERS: Int = 30_000

        /** Blocks allowed past [MAX_WORST]: none in a small image, one per [OUTLIER_SHARE] in a large one. */
        fun allowedOutliers(blocks: Int): Int = if (blocks < MIN_BLOCKS_FOR_OUTLIERS) 0 else blocks / OUTLIER_SHARE
        const val MAX_SHIFT: Float = 0.008f
    }
}

internal class FidelityMeter(private val scale: Int) {
    private var sumAbs = 0.0
    private var worst = 0f
    private var outliers = 0
    private val shift = DoubleArray(3)
    private var count = 0

    fun add(input: RgbImage, cx: Int, cy: Int, cw: Int, ch: Int, output: RgbImage) {
        val bx = cw / BLOCK
        val by = ch / BLOCK
        for (j in 0 until by) {
            for (i in 0 until bx) {
                var blockErr = 0f
                for (c in 0 until 3) {
                    val a = mean(input.channels[c], cx + i * BLOCK, cy + j * BLOCK, BLOCK)
                    val b = mean(output.channels[c], (cx + i * BLOCK) * scale, (cy + j * BLOCK) * scale, BLOCK * scale)
                    val d = b - a
                    shift[c] += d
                    blockErr += abs(d)
                }
                blockErr /= 3f
                sumAbs += blockErr
                worst = max(worst, blockErr)
                if (blockErr > FidelityReport.MAX_WORST) outliers++
                count++
            }
        }
    }

    fun report(): FidelityReport =
        if (count == 0) FidelityReport(0f, 0f, listOf(0f, 0f, 0f), 0)
        else FidelityReport((sumAbs / count).toFloat(), worst, shift.map { (it / count).toFloat() }, count, outliers)

    private fun mean(plane: Plane, x0: Int, y0: Int, n: Int): Float {
        var s = 0f
        val x1 = min(plane.width, x0 + n)
        val y1 = min(plane.height, y0 + n)
        for (y in y0 until y1) for (x in x0 until x1) s += plane.values[y * plane.width + x]
        return s / ((x1 - x0) * (y1 - y0)).coerceAtLeast(1)
    }
}

internal const val BLOCK: Int = 8

/** A [PixelSource] over an in-memory image, for tests and small previews. */
class ImageSource(private val image: RgbImage) : PixelSource {
    override val width: Int get() = image.width
    override val height: Int get() = image.height

    override fun read(x: Int, y: Int, into: RgbImage) {
        for (j in 0 until into.height) {
            val sy = (y + j).coerceIn(0, height - 1)
            for (i in 0 until into.width) {
                val sx = (x + i).coerceIn(0, width - 1)
                val src = sy * width + sx
                val dst = j * into.width + i
                for (c in 0 until 3) into.channels[c].values[dst] = image.channels[c].values[src]
            }
        }
    }
}

/** A [PixelSink] into an in-memory image. */
class ImageSink(val image: RgbImage) : PixelSink {
    override fun write(x: Int, y: Int, from: RgbImage, fromX: Int, fromY: Int, width: Int, height: Int) {
        for (j in 0 until height) {
            for (i in 0 until width) {
                val src = (fromY + j) * from.width + fromX + i
                val dst = (y + j) * image.width + x + i
                for (c in 0 until 3) image.channels[c].values[dst] = from.channels[c].values[src]
            }
        }
    }
}
