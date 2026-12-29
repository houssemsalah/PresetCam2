package com.presetcam.domain.raw.superres

import com.presetcam.domain.stack.OffsetField
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * How far each place of an aligned frame can be trusted (Wronski et al. 2019, section 5.2), on the
 * reference's quad grid: 1 where the frame shows what the reference shows, 0 where something moved
 * or the alignment failed, so the merge takes that place from the reference alone and never
 * draws a ghost.
 *
 * The test compares local colour means (3x3 quads) of the reference and of the frame sampled where
 * the aligner put it. A difference is forgiven as far as noise explains it (the camera's noise model
 * for two 3x3 means) and as far as the reference's own local variation does: on texture, sub-pixel
 * shifts and aliasing change a frame's local mean legitimately, and that is exactly the detail the
 * merge recovers. The variation forgiven is the largest of the 3x3 quads around, not only the
 * quad's own: the frame, sampled between its quads, reaches about one quad further than the
 * reference's 3x3, so beside an edge just outside the reference's window it already sees the edge.
 * Judged by the quad's own variation alone, every long edge of a still chart was rejected. The map is then eroded (5x5 minimum), so a moving object's edge is rejected with
 * a margin instead of leaving a fringe.
 */
object Robustness {
    private const val HALF = 0.5f
    private const val NINE = 9f
    private const val BYTE = 255f
    private const val EPS = 1e-9f
    private const val REF_RING = 5

    data class Tuning(
        /** Noise sigmas a difference may reach before it counts against the frame. */
        val noiseSigmas: Float = 3f,
        /** Share of the reference's local variance forgiven as texture. */
        val texture: Float = 1f,
        /** R = clamp(scale x exp(-z²/2) - threshold, 0, 1). */
        val scale: Float = 1.5f,
        val threshold: Float = 0.25f,
        /** Half size of the erosion window. */
        val erode: Int = 2,
    ) {
        companion object {
            val DEFAULT = Tuning()
        }
    }

    /**
     * Robustness of [frame] (aligned by [field]) against [reference], 0..255 per reference quad.
     * [noise] is the frames' noise. Also returns the mean.
     */
    fun of(reference: BurstFrame, frame: BurstFrame, field: OffsetField, noise: BurstNoise, tuning: Tuning = Tuning.DEFAULT): Pair<ByteArray, Float> {
        val qw = reference.quadWidth
        val qh = reference.quadHeight
        val raw = FloatArray(qw * qh)
        // Rolling rows (3 colours per quad): the reference's quads (rows y-2..y+2), its local variance
        // (rows y-1..y+1) and the aligned frame's quads (rows y-1..y+1).
        val refRows = Array(REF_RING) { FloatArray(3 * qw) }
        val varRows = Array(3) { FloatArray(3 * qw) }
        val frmRows = Array(3) { FloatArray(3 * qw) }
        val px = FloatArray(3)
        val corner = Array(4) { FloatArray(3) }
        fun slot(qy: Int, ring: Int) = ((qy % ring) + ring) % ring
        fun fillRef(qy: Int) {
            val cy = min(qh - 1, max(0, qy))
            val rr = refRows[slot(qy, REF_RING)]
            for (qx in 0 until qw) {
                reference.quadColour(qx, cy, px)
                rr[3 * qx] = px[0]
                rr[3 * qx + 1] = px[1]
                rr[3 * qx + 2] = px[2]
            }
        }
        fun fillFrame(qy: Int) {
            val cy = min(qh - 1, max(0, qy))
            val fr = frmRows[slot(qy, 3)]
            for (qx in 0 until qw) {
                // The frame where the aligner says it shows this quad: photosite offsets halved onto the quad grid.
                val bx = 2f * qx + HALF
                val by = 2f * cy + HALF
                val u = qx + field.dxAt(bx, by) * HALF
                val v = cy + field.dyAt(bx, by) * HALF
                val u0 = floor(u).toInt()
                val v0 = floor(v).toInt()
                val fu = u - u0
                val fv = v - v0
                frame.quadColour(u0, v0, corner[0])
                frame.quadColour(u0 + 1, v0, corner[1])
                frame.quadColour(u0, v0 + 1, corner[2])
                frame.quadColour(u0 + 1, v0 + 1, corner[3])
                for (c in 0 until 3) {
                    val top = corner[0][c] + (corner[1][c] - corner[0][c]) * fu
                    val bottom = corner[2][c] + (corner[3][c] - corner[2][c]) * fu
                    fr[3 * qx + c] = top + (bottom - top) * fv
                }
            }
        }
        // Local variance of the reference's 3x3 quads around each quad of row qy (reference rows qy-1..qy+1 filled).
        fun fillVariance(qy: Int) {
            val out = varRows[slot(qy, 3)]
            for (qx in 0 until qw) for (c in 0 until 3) {
                var m = 0f
                var m2 = 0f
                for (dy in -1..1) {
                    val rr = refRows[slot(qy + dy, REF_RING)]
                    for (dx in -1..1) {
                        val a = rr[3 * min(qw - 1, max(0, qx + dx)) + c]
                        m += a
                        m2 += a * a
                    }
                }
                m /= NINE
                out[3 * qx + c] = max(0f, m2 / NINE - m * m)
            }
        }
        for (k in -2..2) fillRef(k)
        for (k in -1..1) {
            fillVariance(k)
            fillFrame(k)
        }
        val mr = FloatArray(3)
        val mf = FloatArray(3)
        val tex = FloatArray(3)
        for (qy in 0 until qh) {
            if (qy > 0) {
                fillRef(qy + 2)
                fillVariance(qy + 1)
                fillFrame(qy + 1)
            }
            for (qx in 0 until qw) {
                java.util.Arrays.fill(mr, 0f)
                java.util.Arrays.fill(mf, 0f)
                java.util.Arrays.fill(tex, 0f)
                for (dy in -1..1) {
                    val rr = refRows[slot(qy + dy, REF_RING)]
                    val fr = frmRows[slot(qy + dy, 3)]
                    val vr = varRows[slot(qy + dy, 3)]
                    for (dx in -1..1) {
                        val x = 3 * min(qw - 1, max(0, qx + dx))
                        for (c in 0 until 3) {
                            mr[c] += rr[x + c]
                            mf[c] += fr[x + c]
                            tex[c] = max(tex[c], vr[x + c])
                        }
                    }
                }
                var z = 0f
                for (c in 0 until 3) {
                    val mean = mr[c] / NINE
                    // Photosites per quad: 1 red, 2 green, 1 blue; a 3x3 mean of each, and a difference of two such means.
                    val perSite = noise.variance(c, mean) / if (c == 1) 2f else 1f
                    val meanNoise = 2f * perSite / NINE
                    val d = mean - mf[c] / NINE
                    val allowed = tuning.noiseSigmas * tuning.noiseSigmas * meanNoise + tuning.texture * tex[c] + EPS
                    z = max(z, d * d / allowed)
                }
                raw[qy * qw + qx] = (tuning.scale * exp(-HALF * z) - tuning.threshold).coerceIn(0f, 1f)
            }
        }
        val eroded = erode(raw, qw, qh, tuning.erode)
        var sum = 0.0
        val out = ByteArray(qw * qh) { i ->
            sum += eroded[i]
            (eroded[i] * BYTE).roundToInt().toByte()
        }
        return out to (sum / max(1, out.size)).toFloat()
    }

    /** Minimum over a (2r+1)² window, as two passes. */
    private fun erode(src: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        if (r <= 0) return src
        val tmp = FloatArray(src.size)
        for (y in 0 until h) for (x in 0 until w) {
            var m = 1f
            for (d in -r..r) m = min(m, src[y * w + min(w - 1, max(0, x + d))])
            tmp[y * w + x] = m
        }
        val out = FloatArray(src.size)
        for (y in 0 until h) for (x in 0 until w) {
            var m = 1f
            for (d in -r..r) m = min(m, tmp[min(h - 1, max(0, y + d)) * w + x])
            out[y * w + x] = m
        }
        return out
    }

}
