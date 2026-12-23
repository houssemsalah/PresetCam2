package com.presetcam.domain.upscale

import com.presetcam.domain.ai.BlendWeight
import com.presetcam.domain.ai.FidelityMeter
import com.presetcam.domain.ai.FidelityReport
import com.presetcam.domain.ai.PixelSink
import com.presetcam.domain.ai.PixelSource
import com.presetcam.domain.ai.TileModel
import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.RgbImage

/**
 * Runs a [TileModel] over a whole photo in overlapping windows and cross-fades the overlaps, so
 * no seam shows even for models whose output depends on the whole window.
 *
 * Output is streamed: every finished block goes to the sink as soon as no later window can touch
 * it, in reading order. Besides one window, the runner keeps only the overlap strip carried down
 * to the next row of windows and the overlap column carried to the next window in the row, so
 * scratch memory stays under 20 MB even for a 64 MP result.
 *
 * Each output pixel is finished by exactly one window: the last one (right-most, then
 * bottom-most) whose kept part covers it. Weights are separable raised-cosine ramps that sum to
 * exactly 1 wherever windows overlap.
 */
object SeamBlendRunner {
    /**
     * @param weight how much of the model's result to keep at each source pixel (the tool's
     *   strength times its mask); below 1 the result fades towards the bicubic-enlarged photo.
     * @param texture 0..1, how much of the photo's own fine luminance texture to lay back over the
     *   result (enlarged for an upscale), so skin, fabric and foliage keep real grain instead of
     *   the model's smooth fill. Kept small and clipped, so it can't bring back halos or blocks.
     * @return how far the result drifted from the photo at a coarse scale, for the hallucination
     *   check the editor already runs on AI results.
     */
    fun run(
        source: PixelSource,
        sink: PixelSink,
        model: TileModel,
        plan: BlendTilePlan,
        weight: BlendWeight = BlendWeight.constant(1f),
        texture: Float = 0f,
        progress: (done: Int, total: Int) -> Unit = { _, _ -> },
        cancelled: () -> Boolean = { false },
    ): FidelityReport {
        require(source.width == plan.width && source.height == plan.height) { "Plan does not match the image" }
        val s = model.scale
        require(s >= 1) { "Scale must be at least 1" }
        val outW = plan.width * s
        val tileOut = plan.tile * s
        val ov = plan.overlap * s
        val window = RgbImage.blank(plan.tile, plan.tile)
        val grain = texture.coerceIn(0f, 1f) * MAX_TEXTURE
        val fine = if (grain > 0f) Plane(plan.tile, plan.tile) else null
        val meter = FidelityMeter(s)
        val columnWeights = plan.columns.map { BlendAxis.weights(it, s) }
        val rowWeights = plan.rows.map { BlendAxis.weights(it, s) }
        // Bottom-overlap strip: what the current row of windows hands down to the next row.
        var bandIn = Array(3) { FloatArray(if (ov > 0) outW * ov else 0) }
        var bandOut = Array(3) { FloatArray(if (ov > 0) outW * ov else 0) }
        var done = 0
        plan.rows.forEachIndexed { ri, sy ->
            val wy = rowWeights[ri]
            val keepH = sy.keepLength * s
            var colIn = Array(3) { FloatArray(ov * keepH) }
            var colOut = Array(3) { FloatArray(ov * keepH) }
            val bottomStart = (sy.keepEnd - sy.blendAfter) * s
            val finalH = bottomStart - sy.keepStart * s
            plan.columns.forEachIndexed { ci, sx ->
                if (cancelled()) throw CancelledUpscale()
                source.read(sx.window, sy.window, window)
                if (fine != null) fineTexture(window, fine)
                val result = model.run(window)
                require(result.width == tileOut && result.height == tileOut) {
                    "Model returned ${result.width}×${result.height}, expected $tileOut square"
                }
                val wx = columnWeights[ci]
                val x0 = sx.keepStart * s
                val rightStart = (sx.keepEnd - sx.blendAfter) * s
                val finalW = rightStart - x0
                val leftEnd = (sx.keepStart + sx.blendBefore) * s
                val topEnd = (sy.keepStart + sy.blendBefore) * s
                val block = RgbImage.blank(finalW.coerceAtLeast(1), finalH.coerceAtLeast(1))
                // RgbImage.channels builds a new list on every call; take the arrays once per window.
                val res = Array(3) { result.channels[it].values }
                val inPlanes = window.channels
                val inp = Array(3) { inPlanes[it].values }
                val out = Array(3) { block.channels[it].values }
                for (oy in sy.keepStart * s until sy.keepEnd * s) {
                    val ry = oy - sy.window * s
                    val wRow = wy[oy - sy.keepStart * s]
                    val ly = oy - sy.keepStart * s
                    val syf = (ry + 0.5f) / s - 0.5f
                    for (ox in x0 until sx.keepEnd * s) {
                        val rx = ox - sx.window * s
                        val sxf = (rx + 0.5f) / s - 0.5f
                        val k = weight.at(sx.window + sxf, sy.window + syf).coerceIn(0f, 1f)
                        val w = wRow * wx[ox - x0]
                        val ri = ry * tileOut + rx
                        for (c in 0 until 3) {
                            var v = res[c][ri]
                            if (k < 1f) {
                                val base = if (s == 1) inp[c][ry * plan.tile + rx] else Resample.bicubic(inPlanes[c], sxf, syf)
                                v = base + k * (v - base)
                            }
                            if (fine != null) {
                                val f = if (s == 1) fine.values[ry * plan.tile + rx] else Resample.bicubic(fine, sxf, syf)
                                v += grain * k * f.coerceIn(-TEXTURE_CLIP, TEXTURE_CLIP)
                            }
                            v *= w
                            when {
                                oy >= bottomStart -> bandOut[c][(oy - bottomStart) * outW + ox] += v
                                ox >= rightStart -> colOut[c][ly * ov + (ox - rightStart)] = v
                                else -> {
                                    if (ox < leftEnd) v += colIn[c][ly * ov + (ox - x0)]
                                    if (oy < topEnd) v += bandIn[c][(oy - sy.keepStart * s) * outW + ox]
                                    out[c][ly * finalW + (ox - x0)] = v.coerceIn(0f, 1f)
                                }
                            }
                        }
                    }
                }
                if (finalW > 0 && finalH > 0) {
                    val cx = sx.keepStart - sx.window
                    val cy = sy.keepStart - sy.window
                    meter.add(window, cx, cy, finalW / s, finalH / s, result)
                    sink.write(x0, sy.keepStart * s, block, 0, 0, finalW, finalH)
                }
                val t = colIn
                colIn = colOut
                colOut = t
                colOut.forEach { it.fill(0f) }
                done++
                progress(done, plan.tiles)
            }
            val t = bandIn
            bandIn = bandOut
            bandOut = t
            bandOut.forEach { it.fill(0f) }
        }
        return meter.report()
    }

    /** Strongest texture lift at 100%: the photo's fine detail at full strength would bring its noise back too. */
    private const val MAX_TEXTURE = 0.8f
    private const val TEXTURE_CLIP = 0.06f

    /** The window's fine luminance detail: luma minus a small Gaussian blur of it. */
    internal fun fineTexture(window: RgbImage, into: Plane) {
        val w = window.width
        val h = window.height
        val r = window.r.values
        val g = window.g.values
        val b = window.b.values
        val luma = FloatArray(w * h) { 0.2126f * r[it] + 0.7152f * g[it] + 0.0722f * b[it] }
        val tmp = FloatArray(w * h)
        // Separable 1-2-1 kernel, twice: close to a Gaussian of radius about 1.4 pixels.
        fun pass(src: FloatArray, dst: FloatArray, horizontal: Boolean) {
            for (y in 0 until h) for (x in 0 until w) {
                val (a, c) = if (horizontal) {
                    src[y * w + (x - 1).coerceAtLeast(0)] to src[y * w + (x + 1).coerceAtMost(w - 1)]
                } else {
                    src[(y - 1).coerceAtLeast(0) * w + x] to src[(y + 1).coerceAtMost(h - 1) * w + x]
                }
                dst[y * w + x] = 0.25f * a + 0.5f * src[y * w + x] + 0.25f * c
            }
        }
        val blur = FloatArray(w * h)
        pass(luma, tmp, true)
        pass(tmp, blur, false)
        pass(blur, tmp, true)
        pass(tmp, blur, false)
        for (i in 0 until w * h) into.values[i] = luma[i] - blur[i]
    }

    /** Scratch memory the runner keeps besides the model, in bytes, for the memory check. */
    fun workingBytes(width: Int, tile: Int, overlap: Int, scale: Int): Long {
        val outW = width.toLong() * scale
        val ov = overlap.toLong() * scale
        val tileOut = tile.toLong() * scale
        val bands = 2L * 3 * outW * ov
        val columns = 2L * 3 * ov * tileOut
        val windowAndBlock = 3L * tile * tile + 3L * tileOut * tileOut
        return (bands + columns + windowAndBlock) * Float.SIZE_BYTES
    }
}

class CancelledUpscale : RuntimeException("Cancelled")
