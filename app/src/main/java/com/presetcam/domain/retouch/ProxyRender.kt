package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import kotlin.math.ceil

/**
 * Runs a colour tool (skin smoothing, blemishes, even tone, eyes, teeth...) on a smaller copy of a
 * face crop and adds the change it made, upsampled, to the full-resolution crop.
 *
 * The face tools work in bands measured against the face width (pores, unevenness, the light on the
 * face), and everything they change is wider than a few pixels of a face [WORK_FACE_PX] wide. Working
 * at that size and transferring the *difference* keeps every full-resolution pixel's own fine texture
 * (pores, hair, sensor grain), while the masks, blurs and guided filters run on a fraction of the
 * pixels. On a 12 MP selfie the face crop is about 5 MP: the full-size retouch took 11 s and ran out of
 * memory in the editor (R1, R21); at a 720-pixel face it is a few hundred thousand pixels.
 *
 * Geometric tools (slimming, larger eyes, reshape) move pixels and cannot be expressed as a colour
 * difference; they never go through here.
 */
object ProxyRender {
    /** Face width the colour tools work at when the face is larger. */
    const val WORK_FACE_PX: Float = 720f

    /** Largest reduction: a 2900-pixel face still works at 725 pixels. */
    const val MAX_FACTOR: Int = 4

    /**
     * Integer reduction for a face [faceWidth] pixels wide: 1 (full size) up to [WORK_FACE_PX], then the
     * smallest factor that brings the face to [WORK_FACE_PX] or less, at least [minFactor] (a caller
     * retrying after running out of memory asks for more).
     */
    fun factorFor(faceWidth: Float, minFactor: Int = 1): Int =
        maxOf(minFactor, ceil(faceWidth / WORK_FACE_PX).toInt()).coerceIn(1, MAX_FACTOR)

    /**
     * Runs [tool] on [image] reduced by [factor] and applies its change to [image] in place. [tool]
     * gets the reduced crop and must work in its coordinates (scale landmarks by `1 / factor`).
     * Pixels the tool did not change stay bit-exact. With [factor] 1 the tool runs on [image] itself.
     */
    fun <T> run(image: RgbImage, factor: Int, tool: (RgbImage) -> T): T {
        if (factor <= 1 || image.width < factor * 2 || image.height < factor * 2) return tool(image)
        val small = RgbImage(Raster.downsample(image.r, factor), Raster.downsample(image.g, factor), Raster.downsample(image.b, factor))
        val before = small.channels.map { it.values.copyOf() }
        val result = tool(small)
        // The tool's change, in place of the copy: before[c] = after - before.
        small.channels.forEachIndexed { c, plane ->
            val d = before[c]
            val after = plane.values
            for (i in d.indices) d[i] = after[i] - d[i]
        }
        val deltas = before.map { Plane(small.width, small.height, it) }
        addUpsampled(image, deltas)
        return result
    }

    /**
     * Adds each low-resolution plane of [deltas] to the matching channel of [image], bilinearly
     * upsampled with pixel centres aligned (as [Raster.upsample]), one row at a time. Rows of the
     * reduced image with no change are skipped, so untouched pixels are not even read.
     */
    internal fun addUpsampled(image: RgbImage, deltas: List<Plane>) {
        val w = image.width
        val h = image.height
        val sw = deltas[0].width
        val sh = deltas[0].height
        val sx = sw.toFloat() / w
        val sy = sh.toFloat() / h
        val rowChanged = BooleanArray(sh) { y -> deltas.any { d -> (0 until sw).any { x -> d.values[y * sw + x] != 0f } } }
        val channels = image.channels
        for (y in 0 until h) {
            val fy = ((y + 0.5f) * sy - 0.5f).coerceIn(0f, (sh - 1).toFloat())
            val y0 = fy.toInt()
            val y1 = minOf(y0 + 1, sh - 1)
            if (!rowChanged[y0] && !rowChanged[y1]) continue
            for (x in 0 until w) {
                val fx = (x + 0.5f) * sx - 0.5f
                val i = y * w + x
                for (c in channels.indices) {
                    val d = deltas[c].sample(fx, fy)
                    if (d != 0f) channels[c].values[i] = (channels[c].values[i] + d).coerceIn(0f, 1f)
                }
            }
        }
    }
}
