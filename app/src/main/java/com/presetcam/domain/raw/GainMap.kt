package com.presetcam.domain.raw

import kotlin.math.max
import kotlin.math.min

/**
 * One DNG GainMap opcode (DNG 1.3+, OpcodeList2, opcode 9): a grid of gains that multiplies the
 * raw pixels it covers, as DngCreator writes it from the camera's lens shading map (one map per
 * Bayer position, pitch 2). It corrects the darker, colour-shifted corners RAW_SENSOR pixels carry,
 * which the camera's own JPEG corrects in the ISP.
 *
 * Map coordinates are relative to the image: 0 at the top or left edge, 1 at the bottom or right.
 */
class GainMap(
    val top: Int,
    val left: Int,
    val bottom: Int,
    val right: Int,
    val rowPitch: Int,
    val colPitch: Int,
    val pointsV: Int,
    val pointsH: Int,
    val spacingV: Double,
    val spacingH: Double,
    val originV: Double,
    val originH: Double,
    /** pointsV × pointsH gains, row by row (the first map plane only). */
    val gains: FloatArray,
) {
    /** Whether this map covers pixel ([x], [y]). */
    fun covers(x: Int, y: Int): Boolean =
        y in top until bottom && x in left until right && (y - top) % rowPitch == 0 && (x - left) % colPitch == 0

    /** The gain at relative position ([v], [u]), bilinear between map points and flat past the edges. */
    fun gainAt(v: Double, u: Double): Float {
        val fy = ((v - originV) / spacingV).coerceIn(0.0, (pointsV - 1).toDouble())
        val fx = ((u - originH) / spacingH).coerceIn(0.0, (pointsH - 1).toDouble())
        val y0 = fy.toInt()
        val x0 = fx.toInt()
        val y1 = min(y0 + 1, pointsV - 1)
        val x1 = min(x0 + 1, pointsH - 1)
        val ty = (fy - y0).toFloat()
        val tx = (fx - x0).toFloat()
        val a = gains[y0 * pointsH + x0] + (gains[y0 * pointsH + x1] - gains[y0 * pointsH + x0]) * tx
        val b = gains[y1 * pointsH + x0] + (gains[y1 * pointsH + x1] - gains[y1 * pointsH + x0]) * tx
        return a + (b - a) * ty
    }

    companion object {
        private const val OPCODE_GAIN_MAP = 9
        private const val FIXED_PARAMS = 76
        private const val MAX_POINTS = 1 shl 16

        /**
         * The GainMaps in an OpcodeList2 value. Opcode lists are big-endian whatever the file's byte
         * order. Other opcodes are skipped; a malformed list gives the maps read before the fault.
         */
        fun parseOpcodeList(data: ByteArray): List<GainMap> {
            val maps = mutableListOf<GainMap>()
            if (data.size < 4) return maps
            val count = u32(data, 0)
            var pos = 4
            for (i in 0 until count) {
                if (pos + 16 > data.size) break
                val id = u32(data, pos)
                val size = u32(data, pos + 12)
                val start = pos + 16
                if (size < 0 || start + size > data.size) break
                if (id == OPCODE_GAIN_MAP && size >= FIXED_PARAMS) parseGainMap(data, start, size)?.let(maps::add)
                pos = start + size
            }
            return maps
        }

        private fun parseGainMap(d: ByteArray, p: Int, size: Int): GainMap? {
            val pointsV = u32(d, p + 32)
            val pointsH = u32(d, p + 36)
            val mapPlanes = u32(d, p + 72)
            if (pointsV < 1 || pointsH < 1 || mapPlanes < 1 || pointsV.toLong() * pointsH > MAX_POINTS) return null
            if (FIXED_PARAMS + pointsV.toLong() * pointsH * mapPlanes * 4 > size) return null
            val gains = FloatArray(pointsV * pointsH) { k -> java.lang.Float.intBitsToFloat(u32(d, p + FIXED_PARAMS + k * mapPlanes * 4)) }
            if (gains.any { !it.isFinite() || it <= 0f }) return null
            val spacingV = f64(d, p + 40)
            val spacingH = f64(d, p + 48)
            if (!(spacingV > 0.0) || !(spacingH > 0.0)) return null
            return GainMap(
                top = u32(d, p), left = u32(d, p + 4), bottom = u32(d, p + 8), right = u32(d, p + 12),
                rowPitch = max(1, u32(d, p + 24)), colPitch = max(1, u32(d, p + 28)),
                pointsV = pointsV, pointsH = pointsH, spacingV = spacingV, spacingH = spacingH,
                originV = f64(d, p + 56), originH = f64(d, p + 64), gains = gains,
            )
        }

        /**
         * GainMaps from a Camera2 lens shading map (LENS_SHADING_CORRECTION_MAP: [rows]×[cols] points
         * of R, G on the even row, G on the odd row, B), laid out the way DngCreator writes them for
         * a [width]×[height] mosaic with Bayer layout [cfa] (0 red, 1 green, 2 blue, row by row).
         */
        fun fromCameraMap(map: FloatArray, cols: Int, rows: Int, width: Int, height: Int, cfa: IntArray): List<GainMap> {
            require(map.size >= cols * rows * 4) { "Map has ${map.size} values for ${cols}x$rows" }
            return (0 until 4).map { k ->
                val channel = when (cfa[k]) {
                    0 -> 0
                    2 -> 3
                    else -> if (k < 2) 1 else 2
                }
                GainMap(
                    top = k / 2, left = k % 2, bottom = height, right = width, rowPitch = 2, colPitch = 2,
                    pointsV = rows, pointsH = cols,
                    spacingV = 1.0 / max(1, rows - 1), spacingH = 1.0 / max(1, cols - 1), originV = 0.0, originH = 0.0,
                    gains = FloatArray(rows * cols) { i -> map[i * 4 + channel] },
                )
            }
        }

        /** Multiplies each photosite of the [width]×[height] [mosaic] by the map that covers it. */
        fun applyTo(maps: List<GainMap>, mosaic: FloatArray, width: Int, height: Int) {
            val dv = 1.0 / max(1, height - 1)
            val du = 1.0 / max(1, width - 1)
            for (m in maps) {
                var y = m.top
                while (y < min(m.bottom, height)) {
                    var x = m.left
                    val row = y * width
                    while (x < min(m.right, width)) {
                        mosaic[row + x] *= m.gainAt(y * dv, x * du)
                        x += m.colPitch
                    }
                    y += m.rowPitch
                }
            }
        }

        private fun u32(d: ByteArray, p: Int): Int =
            ((d[p].toInt() and 0xFF) shl 24) or ((d[p + 1].toInt() and 0xFF) shl 16) or ((d[p + 2].toInt() and 0xFF) shl 8) or (d[p + 3].toInt() and 0xFF)

        private fun f64(d: ByteArray, p: Int): Double =
            java.lang.Double.longBitsToDouble(((u32(d, p).toLong() and 0xFFFFFFFFL) shl 32) or (u32(d, p + 4).toLong() and 0xFFFFFFFFL))
    }
}
