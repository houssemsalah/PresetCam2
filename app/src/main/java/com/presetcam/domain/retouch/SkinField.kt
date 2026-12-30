package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The face's own frame for the viewfinder's skin field: the middle of the eyes, the unit vector
 * from the eyes toward the mouth, and the eye distance. Positions are in any space where the two
 * axes have the same scale (the viewfinder's output with x times its aspect, or frame pixels).
 * Across is [down] turned a quarter turn, exactly as the viewfinder shader builds it.
 */
data class FaceAxes(val eyeMid: Pt, val down: Pt, val eyeDistance: Float) {
    val across: Pt get() = Pt(-down.y, down.x)

    /** The point at [u] eye distances across and [v] down from the middle of the eyes. */
    fun at(u: Float, v: Float): Pt = Pt(
        eyeMid.x + (u * across.x + v * down.x) * eyeDistance,
        eyeMid.y + (u * across.y + v * down.y) * eyeDistance,
    )

    companion object {
        /** The frame of a face with eyes [eyeL], [eyeR] and mouth centre [mouth]; null when the eyes coincide. */
        fun of(eyeL: Pt, eyeR: Pt, mouth: Pt): FaceAxes? {
            val mid = Pt((eyeL.x + eyeR.x) * 0.5f, (eyeL.y + eyeR.y) * 0.5f)
            val d = sqrt((eyeR.x - eyeL.x) * (eyeR.x - eyeL.x) + (eyeR.y - eyeL.y) * (eyeR.y - eyeL.y))
            if (d < 1e-4f) return null
            val dx = mouth.x - mid.x
            val dy = mouth.y - mid.y
            val len = sqrt(dx * dx + dy * dy)
            val down = if (len > 1e-4f) Pt(dx / len, dy / len) else Pt(0f, -1f)
            return FaceAxes(mid, down, d)
        }
    }
}

/**
 * What the viewfinder's Tone needs from the whole face (T4, supervisor's changes for R 1.24.0),
 * measured on the small frame the face detector reads, with the saved photo's own code: its skin
 * mask (face outline less eyes, brows and lips, skin colour, not dark or rough like hair), the
 * typical skin each blotch is judged against ([RetouchEngine.evenTone]), the zone colour that
 * the unify step moves toward, and the redness field and typical skin ([FaceTone.reduceRedness]),
 * read after those steps as the saved photo reads them.
 *
 * Before this the viewfinder estimated all of these per pixel from a few taps around it, and told
 * hair from skin by hue: on a paler face the band above the brows (yellower than the cheeks) was
 * left out, though the saved photo's mask keeps it, so the preview came out 0.27 L darker than the saved photo there,
 * and the taps' baseline sat 0.025 browner than the saved one. With this field the preview is
 * within 0.05 L of the saved photo on every test face.
 *
 * The field is kept on a grid in the face's own frame ([FaceAxes]: [U_MIN]..[U_MAX] eye distances
 * across, [V_MIN]..[V_MAX] down), so it stays on the face while the face moves between
 * measurements and can be smoothed over time ([SkinFieldSmoother]) without smearing.
 */
class SkinField internal constructor(
    /** [CHANNELS] values per cell, cell (i, j) at `(j * COLS + i) * CHANNELS`, j going down the face. */
    val cells: FloatArray,
    /** The face's typical skin for redness, ln R, G, B (a weighted median, as the saved photo). */
    val typicalRed: FloatArray,
    /** The face's mean zone colour, Cb and Cr. */
    val meanCb: Float,
    val meanCr: Float,
    /** The Tone setting (0..1) the field was measured for: the redness field depends on it. */
    val amount: Float,
) {
    init {
        require(cells.size == COLS * ROWS * CHANNELS) { "Skin field size" }
        require(typicalRed.size == 3) { "Typical red needs three channels" }
    }

    fun value(i: Int, j: Int, channel: Int): Float = cells[(j * COLS + i) * CHANNELS + channel]

    /**
     * The field as one RGBA8 texture, [COLS] wide and [TILES] times [ROWS] tall: tile k holds
     * channels 2k and 2k + 1 as 16-bit values, high byte then low byte, mapped from their range
     * ([RANGES]). Linear filtering of the two bytes is linear in the 16-bit value, so the shader's
     * bilinear read decodes to the bilinear field: `(hi * 65280 + lo * 255) / 65535`.
     */
    fun pack(): ByteArray {
        val out = ByteArray(COLS * ROWS * TILES * BYTES_PER_TEXEL)
        for (k in 0 until TILES) {
            for (j in 0 until ROWS) {
                for (i in 0 until COLS) {
                    val o = ((k * ROWS + j) * COLS + i) * BYTES_PER_TEXEL
                    for (half in 0..1) {
                        val c = 2 * k + half
                        val n = if (c < CHANNELS) encode(value(i, j, c), c) else 0
                        out[o + 2 * half] = (n shr 8).toByte()
                        out[o + 2 * half + 1] = (n and 0xFF).toByte()
                    }
                }
            }
        }
        return out
    }

    companion object {
        private const val MIN_CROP = 16
        /** Below this the outline's cut-outs (eyes, brows, lips) are only a few pixels: no field. */
        private const val MIN_FACE_PX = 40f

        const val COLS: Int = 136
        const val ROWS: Int = 192
        const val U_MIN: Float = -1.7f
        const val U_MAX: Float = 1.7f
        const val V_MIN: Float = -2.0f
        const val V_MAX: Float = 2.8f

        /** Skin weight; typical skin ln R, G, B; redness field ln R, G, B; zone Cb, Cr. */
        const val CHANNELS: Int = 9
        const val MASK: Int = 0
        const val TYPICAL: Int = 1
        const val RED_FIELD: Int = 4
        const val ZONE: Int = 7
        const val TILES: Int = (CHANNELS + 1) / 2
        const val BYTES_PER_TEXEL: Int = 4

        /** Encoding range per channel, low to high: the shader decodes with the same numbers. */
        const val LOG_LOW: Float = -4.5f
        const val LOG_HIGH: Float = 0.25f
        const val CHROMA_LOW: Float = -0.5f
        const val CHROMA_HIGH: Float = 0.5f
        private const val FULL: Int = 65535

        private fun range(channel: Int): Pair<Float, Float> = when {
            channel == MASK -> 0f to 1f
            channel < ZONE -> LOG_LOW to LOG_HIGH
            else -> CHROMA_LOW to CHROMA_HIGH
        }

        internal fun encode(v: Float, channel: Int): Int {
            val (lo, hi) = range(channel)
            return (((v - lo) / (hi - lo)).coerceIn(0f, 1f) * FULL).roundToInt()
        }

        internal fun decode(n: Float, channel: Int): Float {
            val (lo, hi) = range(channel)
            return lo + (hi - lo) * n / FULL
        }

        /** Grid position (i + 0.5, j + 0.5) in eye distances across and down. */
        fun cellU(i: Int): Float = U_MIN + (i + 0.5f) * (U_MAX - U_MIN) / COLS
        fun cellV(j: Int): Float = V_MIN + (j + 0.5f) * (V_MAX - V_MIN) / ROWS

        /**
         * Measures the field on an RGBA8 frame ([width] x [height], rows in any order as long as
         * [face] and [axes] use the same pixel coordinates) at Tone [amount]. Null without the
         * face's outline (the saved photo's mask needs it), with Tone off or with too little face
         * in the frame.
         */
        fun measure(rgba: ByteArray, width: Int, height: Int, face: FaceLandmarks, axes: FaceAxes, amount: Float): SkinField? {
            val contours = face.contours ?: return null
            if (amount <= 0f || width <= 0 || height <= 0 || rgba.size < width * height * BYTES_PER_TEXEL) return null
            // Only the grid's part of the frame is needed: the saved photo's blurs are weighted
            // by the skin mask, so nothing beyond the face's outline changes what is measured.
            val corners = listOf(axes.at(U_MIN, V_MIN), axes.at(U_MAX, V_MIN), axes.at(U_MIN, V_MAX), axes.at(U_MAX, V_MAX))
            // The crop follows the face even where the grid runs past the frame's edge: the part
            // beyond the edge repeats the edge's pixels and is no skin. Clamped to the frame, the
            // crop's corner stopped at the edge while the face moved on, so every grid the saved
            // photo's Tone lays over the skin (the shine white's cells) sat elsewhere on the face
            // and the field changed as the face moved (0.12%, SkinFieldTest, Dec 29).
            val x0 = floor(corners.minOf { it.x }).toInt() - 1
            val y0 = floor(corners.minOf { it.y }).toInt() - 1
            val x1 = corners.maxOf { it.x }.toInt() + 2
            val y1 = corners.maxOf { it.y }.toInt() + 2
            val cw = x1 - x0
            val ch = y1 - y0
            if (cw < MIN_CROP || ch < MIN_CROP || x1 <= 0 || y1 <= 0 || x0 >= width || y0 >= height) return null
            val image = RgbImage.blank(cw, ch)
            for (y in 0 until ch) {
                val row = (y0 + y).coerceIn(0, height - 1) * width
                var d = y * cw
                for (x in 0 until cw) {
                    val s = (row + (x0 + x).coerceIn(0, width - 1)) * BYTES_PER_TEXEL
                    image.r.values[d] = (rgba[s].toInt() and 0xFF) / 255f
                    image.g.values[d] = (rgba[s + 1].toInt() and 0xFF) / 255f
                    image.b.values[d] = (rgba[s + 2].toInt() and 0xFF) / 255f
                    d++
                }
            }
            val local = face.translated(-x0.toFloat(), -y0.toFloat())
            val outline = local.contours ?: return null
            val faceWidth = outline.faceWidth
            if (faceWidth < MIN_FACE_PX) return null
            val skin = RetouchEngine.skinMask(image, local, outline, faceWidth)
            for (y in 0 until ch) {
                val outRow = y0 + y < 0 || y0 + y >= height
                for (x in 0 until cw) if (outRow || x0 + x < 0 || x0 + x >= width) skin.values[y * cw + x] = 0f
            }
            if (skin.values.none { it >= 0.5f }) return null
            // The saved photo's Tone, step by step on a copy: its melanin baseline and zone colour,
            // then the redness field read on what those steps left.
            val work = RgbImage(image.r.copy(), image.g.copy(), image.b.copy())
            val stages = RetouchEngine.evenToneStages(work, skin, faceWidth, amount) ?: return null
            val (small, reach) = FaceTone.rednessRadii(faceWidth)
            val low = SkinPigment.LogRgb(work).channels.map { RetouchEngine.maskedBlur(it, skin, small) }
            val redField = low.map { RetouchEngine.maskedBlur(it, skin, reach) }
            val typicalRed = FloatArray(3) { SkinPigment.weightedMedian(low[it], skin) }
            val planes: List<Plane> = listOf(skin) + stages.typical + redField + listOf(stages.cbFar, stages.crFar)
            val cells = FloatArray(COLS * ROWS * CHANNELS)
            for (j in 0 until ROWS) {
                val v = cellV(j)
                for (i in 0 until COLS) {
                    val p = axes.at(cellU(i), v)
                    val px = p.x - x0
                    val py = p.y - y0
                    val o = (j * COLS + i) * CHANNELS
                    val inside = px >= 0f && py >= 0f && px <= cw - 1f && py <= ch - 1f && p.x >= 0f && p.y >= 0f && p.x <= width - 1f && p.y <= height - 1f
                    for (c in 0 until CHANNELS) {
                        cells[o + c] = if (c == MASK && !inside) 0f else planes[c].sample(px, py)
                    }
                }
            }
            return SkinField(cells, typicalRed, stages.meanCb, stages.meanCr, amount)
        }
    }
}

/**
 * Smooths the skin field over time (T4 flicker): each new measurement moves the kept field part
 * way toward it, by `1 - exp(-dt / TAU_MS)`, so the sensor's noise and the detector's pixel-or-two
 * of wobble average out over about a quarter second. A new face, a changed Tone setting (the
 * redness field depends on it) or a long gap takes the new measurement as it is.
 *
 * Measured on the test face with fresh noise and 1.5 px of landmark jitter every frame: the
 * blotch-scale flicker of the Tone correction went from 0.62 (the old per-pixel estimate) and
 * 0.25 (the field unsmoothed) to 0.10 OKLab L at the 95th percentile.
 */
class SkinFieldSmoother {
    private var kept: SkinField? = null
    private var keptAt: Long = 0L

    val field: SkinField? get() = kept

    /** How many measurements have changed the kept field; the viewfinder re-uploads when it moves. */
    var version: Int = 0
        private set

    fun reset() {
        kept = null
        version++
    }

    /** Adds the measurement [next] taken at [atMs]; returns the smoothed field. */
    fun update(next: SkinField, atMs: Long): SkinField {
        val old = kept
        val dt = (atMs - keptAt).toFloat()
        val fresh = old == null || kotlin.math.abs(old.amount - next.amount) > AMOUNT_STEP || dt > GAP_MS || dt <= 0f
        val result = if (fresh || old == null) {
            next
        } else {
            val k = 1f - exp(-dt / TAU_MS)
            val cells = FloatArray(old.cells.size) { old.cells[it] + k * (next.cells[it] - old.cells[it]) }
            val red = FloatArray(3) { old.typicalRed[it] + k * (next.typicalRed[it] - old.typicalRed[it]) }
            SkinField(cells, red, old.meanCb + k * (next.meanCb - old.meanCb), old.meanCr + k * (next.meanCr - old.meanCr), next.amount)
        }
        kept = result
        keptAt = atMs
        version++
        return result
    }

    companion object {
        const val TAU_MS: Float = 250f
        /** A Tone change this large (of 0..1) starts the field again rather than easing into it. */
        const val AMOUNT_STEP: Float = 0.02f
        const val GAP_MS: Float = 1000f
    }
}
