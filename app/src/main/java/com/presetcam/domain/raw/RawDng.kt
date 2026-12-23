package com.presetcam.domain.raw

import kotlin.math.roundToLong

/**
 * An uncompressed 16-bit CFA DNG, as Android's DngCreator writes it: just enough TIFF reading to
 * get the Bayer pixels out and to write merged pixels back into a copy of the same file, so every
 * tag (colour matrices, lens shading, orientation, location) stays the camera's own.
 */
class RawDng private constructor(
    private val bytes: ByteArray,
    private val little: Boolean,
    val width: Int,
    val height: Int,
    private val strips: List<Pair<Int, Int>>,
    /** Black level per CFA position (the repeat pattern, usually 2x2), in raw units. */
    val blackLevels: FloatArray,
    val whiteLevel: Int,
    private val blackEntry: Entry?,
    private val whiteEntry: Entry?,
    /**
     * The camera's noise model (DNG NoiseProfile, from Camera2 SENSOR_NOISE_PROFILE): pairs (S, O)
     * per colour plane, so a pixel's noise variance is S·x + O for its signal x normalised to
     * 0..1 between black and white. Null when the file has none.
     */
    val noiseProfile: DoubleArray? = null,
    /** Colour data for development (spec B-08); see [DngColour]. */
    val colour: DngColour = DngColour(),
    /** Lens shading the camera wrote as OpcodeList2 GainMaps; empty when the file has none. */
    val gainMaps: List<GainMap> = emptyList(),
) {
    /** One IFD entry: where its value (or the pointer to it) sits in the file. */
    private class Entry(val type: Int, val count: Int, val valuePos: Int)

    /** Lowest black level: the floor of real signal. */
    val black: Float get() = blackLevels.minOrNull() ?: 0f

    /** The Bayer pixels, row by row. */
    fun pixels(): ShortArray {
        val out = ShortArray(width * height)
        var index = 0
        for ((offset, count) in strips) {
            var pos = offset
            val end = offset + count
            while (pos + 1 < end && index < out.size) {
                out[index++] = u16(pos).toShort()
                pos += 2
            }
        }
        return out
    }

    /**
     * A copy of the file with [pixels] in place of the captured ones. [scale] (1, 2 or 4) is how
     * much the pixel values were multiplied to keep the precision an average gains; black and
     * white levels are scaled with them so the DNG still reads the same brightness.
     */
    fun withPixels(pixels: ShortArray, scale: Int = 1): ByteArray {
        require(pixels.size == width * height) { "Pixel count ${pixels.size} does not match ${width}x$height" }
        val out = bytes.copyOf()
        var index = 0
        for ((offset, count) in strips) {
            var pos = offset
            val end = offset + count
            while (pos + 1 < end && index < pixels.size) {
                put16(out, pos, pixels[index++].toInt() and MASK16)
                pos += 2
            }
        }
        if (scale > 1) {
            whiteEntry?.let { scaleInteger(out, it, scale) }
            blackEntry?.let { scaleBlack(out, it, scale) }
        }
        return out
    }

    private fun withColour(colour: DngColour, gainMaps: List<GainMap>): RawDng =
        RawDng(bytes, little, width, height, strips, blackLevels, whiteLevel, blackEntry, whiteEntry, noiseProfile, colour, gainMaps)

    /** The same file with [maps] as its lens shading (for development and tests). */
    fun withGainMaps(maps: List<GainMap>): RawDng = withColour(colour, maps)

    /** Largest scale (1, 2 or 4) the white level and the 16-bit range allow. */
    fun precisionScale(): Int = listOf(4, 2).firstOrNull { scale ->
        whiteEntry != null && whiteLevel.toLong() * scale <= MASK16 &&
            (whiteEntry.type == TYPE_LONG || whiteEntry.type == TYPE_SHORT) &&
            (blackEntry == null || blackEntry.type in setOf(TYPE_SHORT, TYPE_LONG, TYPE_RATIONAL))
    } ?: 1

    private fun scaleInteger(out: ByteArray, entry: Entry, scale: Int) {
        val size = typeSize(entry.type)
        val base = if (entry.count * size <= 4) entry.valuePos else u32(entry.valuePos)
        for (i in 0 until entry.count) {
            val pos = base + i * size
            when (entry.type) {
                TYPE_SHORT -> put16(out, pos, (read16(out, pos) * scale).coerceAtMost(MASK16))
                TYPE_LONG -> put32(out, pos, read32(out, pos) * scale)
            }
        }
    }

    private fun scaleBlack(out: ByteArray, entry: Entry, scale: Int) {
        if (entry.type != TYPE_RATIONAL) {
            scaleInteger(out, entry, scale)
            return
        }
        val base = u32(entry.valuePos)
        for (i in 0 until entry.count) {
            val pos = base + i * RATIONAL_SIZE
            val numerator = read32(out, pos).toLong() and MASK32
            val denominator = read32(out, pos + 4).toLong() and MASK32
            val scaled = numerator * scale
            if (scaled <= MASK32) {
                put32(out, pos, scaled.toInt())
            } else if (denominator > 0) {
                // Some cameras store the level as a huge fraction (4294967295 / 82138896): times 4 it
                // overflowed 32 bits, black came out wrong and the whole photo turned purple.
                put32(out, pos, (scaled.toDouble() / denominator * BLACK_DENOMINATOR).roundToLong().coerceIn(0, MASK32).toInt())
                put32(out, pos + 4, BLACK_DENOMINATOR)
            }
        }
    }

    private fun u16(pos: Int): Int = read16(bytes, pos)
    private fun u32(pos: Int): Int = read32(bytes, pos)

    private fun read16(b: ByteArray, pos: Int): Int {
        val a = b[pos].toInt() and MASK8
        val c = b[pos + 1].toInt() and MASK8
        return if (little) a or (c shl 8) else (a shl 8) or c
    }

    private fun read32(b: ByteArray, pos: Int): Int {
        val lo = read16(b, if (little) pos else pos + 2)
        val hi = read16(b, if (little) pos + 2 else pos)
        return lo or (hi shl 16)
    }

    private fun put16(b: ByteArray, pos: Int, value: Int) {
        if (little) {
            b[pos] = value.toByte()
            b[pos + 1] = (value shr 8).toByte()
        } else {
            b[pos] = (value shr 8).toByte()
            b[pos + 1] = value.toByte()
        }
    }

    private fun put32(b: ByteArray, pos: Int, value: Int) {
        put16(b, if (little) pos else pos + 2, value and MASK16)
        put16(b, if (little) pos + 2 else pos, (value ushr 16) and MASK16)
    }

    companion object {
        private const val MASK8 = 0xFF
        private const val MASK16 = 0xFFFF
        private const val MASK32 = 0xFFFFFFFFL

        /** Denominator for black levels rewritten as a fraction: 1/65536 of a raw step is plenty. */
        private const val BLACK_DENOMINATOR = 65536
        private const val TYPE_SHORT = 3
        private const val TYPE_LONG = 4
        private const val TYPE_RATIONAL = 5
        private const val TYPE_SRATIONAL = 10
        private const val TYPE_DOUBLE = 12
        private const val RATIONAL_SIZE = 8
        private const val TAG_NOISE_PROFILE = 51041
        private const val TAG_OPCODE_LIST_2 = 51009
        private const val TAG_ORIENTATION = 274
        private const val TAG_CFA_REPEAT = 33421
        private const val TAG_CFA_PATTERN = 33422
        private const val TAG_COLOR_MATRIX_1 = 50721
        private const val TAG_COLOR_MATRIX_2 = 50722
        private const val TAG_AS_SHOT_NEUTRAL = 50728
        private const val TAG_BASELINE_EXPOSURE = 50730
        private const val TAG_ILLUMINANT_1 = 50778
        private const val TAG_ILLUMINANT_2 = 50779
        private const val TAG_FORWARD_MATRIX_1 = 50964
        private const val TAG_FORWARD_MATRIX_2 = 50965
        private const val TAG_NEW_SUBFILE_TYPE = 254
        private const val TAG_WIDTH = 256
        private const val TAG_HEIGHT = 257
        private const val TAG_BITS = 258
        private const val TAG_COMPRESSION = 259
        private const val TAG_PHOTOMETRIC = 262
        private const val TAG_STRIP_OFFSETS = 273
        private const val TAG_SAMPLES = 277
        private const val TAG_STRIP_COUNTS = 279
        private const val TAG_SUB_IFDS = 330
        private const val TAG_BLACK_LEVEL = 50714
        private const val TAG_WHITE_LEVEL = 50717
        private const val PHOTOMETRIC_CFA = 32803
        private const val MAX_IFDS = 16

        private fun typeSize(type: Int): Int = when (type) {
            1, 2, 6, 7 -> 1
            3, 8 -> 2
            4, 9, 11 -> 4
            5, 10, 12 -> 8
            else -> 1
        }

        /** Null when the file is not an uncompressed 16-bit single-plane CFA DNG. */
        fun parse(bytes: ByteArray): RawDng? {
            if (bytes.size < 8) return null
            val little = when {
                bytes[0] == 'I'.code.toByte() && bytes[1] == 'I'.code.toByte() -> true
                bytes[0] == 'M'.code.toByte() && bytes[1] == 'M'.code.toByte() -> false
                else -> return null
            }
            val reader = Reader(bytes, little)
            if (reader.u16(2) != 42) return null
            val firstIfd = reader.u32(4)
            val pending = ArrayDeque<Int>().apply { add(firstIfd) }
            val seen = mutableSetOf<Int>()
            var ifd0: Map<Int, Entry>? = null
            while (pending.isNotEmpty() && seen.size < MAX_IFDS) {
                val ifd = pending.removeFirst()
                if (ifd <= 0 || ifd + 2 > bytes.size || !seen.add(ifd)) continue
                val entries = reader.entries(ifd) ?: continue
                if (ifd == firstIfd) ifd0 = entries
                entries[TAG_SUB_IFDS]?.let { sub -> pending.addAll(reader.values(sub).map { it.toInt() }) }
                val next = ifd + 2 + entries.size * 12
                if (next + 4 <= bytes.size) pending.add(reader.u32(next))
                reader.raw(bytes, entries)?.let { found ->
                    return found.withColour(reader.colourOf(entries, ifd0), reader.gainMapsOf(entries, ifd0))
                }
            }
            return null
        }

        /** Values of [tag] in the raw IFD, or else in IFD0 (DNG keeps colour tags in IFD0 when the raw is a sub-IFD). */
        private fun Reader.pick(raw: Map<Int, Entry>, ifd0: Map<Int, Entry>?, tag: Int): List<Double>? =
            (raw[tag] ?: ifd0?.get(tag))?.let { values(it) }?.takeIf { it.isNotEmpty() }

        private fun Reader.gainMapsOf(raw: Map<Int, Entry>, ifd0: Map<Int, Entry>?): List<GainMap> {
            val entry = raw[TAG_OPCODE_LIST_2] ?: ifd0?.get(TAG_OPCODE_LIST_2) ?: return emptyList()
            if (entry.count <= 4) return emptyList()
            val base = u32(entry.valuePos)
            if (base < 0 || base.toLong() + entry.count > bytes.size) return emptyList()
            return GainMap.parseOpcodeList(bytes.copyOfRange(base, base + entry.count))
        }

        private fun Reader.colourOf(raw: Map<Int, Entry>, ifd0: Map<Int, Entry>?): DngColour {
            fun matrix(tag: Int) = pick(raw, ifd0, tag)?.takeIf { it.size == 9 }?.toDoubleArray()
            val repeat = pick(raw, ifd0, TAG_CFA_REPEAT)
            val pattern = pick(raw, ifd0, TAG_CFA_PATTERN)
                ?.takeIf { repeat == null || (repeat.size == 2 && repeat[0] == 2.0 && repeat[1] == 2.0) }
                ?.takeIf { it.size == 4 && it.all { v -> v in 0.0..2.0 } }
                ?.map { it.toInt() }?.toIntArray()
            return DngColour(
                cfa = pattern ?: DngColour.RGGB,
                asShotNeutral = pick(raw, ifd0, TAG_AS_SHOT_NEUTRAL)?.takeIf { it.size == 3 && it.all { v -> v > 0.0 } }?.toDoubleArray(),
                colorMatrix1 = matrix(TAG_COLOR_MATRIX_1),
                colorMatrix2 = matrix(TAG_COLOR_MATRIX_2),
                forwardMatrix1 = matrix(TAG_FORWARD_MATRIX_1),
                forwardMatrix2 = matrix(TAG_FORWARD_MATRIX_2),
                illuminant1 = pick(raw, ifd0, TAG_ILLUMINANT_1)?.firstOrNull()?.toInt() ?: 0,
                illuminant2 = pick(raw, ifd0, TAG_ILLUMINANT_2)?.firstOrNull()?.toInt() ?: 0,
                baselineExposure = pick(raw, ifd0, TAG_BASELINE_EXPOSURE)?.firstOrNull() ?: 0.0,
                orientation = pick(raw, ifd0, TAG_ORIENTATION)?.firstOrNull()?.toInt() ?: 1,
            )
        }

        private class Reader(val bytes: ByteArray, val little: Boolean) {
            fun u16(pos: Int): Int {
                val a = bytes[pos].toInt() and MASK8
                val b = bytes[pos + 1].toInt() and MASK8
                return if (little) a or (b shl 8) else (a shl 8) or b
            }

            fun u32(pos: Int): Int = if (little) u16(pos) or (u16(pos + 2) shl 16) else (u16(pos) shl 16) or u16(pos + 2)

            fun entries(ifd: Int): Map<Int, Entry>? {
                val count = u16(ifd)
                if (ifd + 2 + count * 12 > bytes.size) return null
                return (0 until count).associate { i ->
                    val pos = ifd + 2 + i * 12
                    u16(pos) to Entry(u16(pos + 2), u32(pos + 4), pos + 8)
                }
            }

            fun values(entry: Entry): List<Double> {
                val size = typeSize(entry.type)
                val base = if (entry.count * size <= 4) entry.valuePos else u32(entry.valuePos)
                if (base < 0 || base + entry.count * size > bytes.size) return emptyList()
                return (0 until entry.count).map { i ->
                    val pos = base + i * size
                    when (entry.type) {
                        TYPE_SHORT -> u16(pos).toDouble()
                        TYPE_LONG -> (u32(pos).toLong() and 0xFFFFFFFFL).toDouble()
                        TYPE_RATIONAL -> {
                            val den = u32(pos + 4).toLong() and 0xFFFFFFFFL
                            if (den == 0L) 0.0 else (u32(pos).toLong() and 0xFFFFFFFFL).toDouble() / den
                        }
                        TYPE_SRATIONAL -> {
                            val den = u32(pos + 4)
                            if (den == 0) 0.0 else u32(pos).toDouble() / den
                        }
                        TYPE_DOUBLE -> {
                            val a = u32(pos).toLong() and 0xFFFFFFFFL
                            val b = u32(pos + 4).toLong() and 0xFFFFFFFFL
                            java.lang.Double.longBitsToDouble(if (little) (b shl 32) or a else (a shl 32) or b)
                        }
                        else -> (bytes[pos].toInt() and MASK8).toDouble()
                    }
                }
            }

            fun first(entries: Map<Int, Entry>, tag: Int): Int? = entries[tag]?.let { values(it).firstOrNull()?.toInt() }

            fun raw(bytes: ByteArray, entries: Map<Int, Entry>): RawDng? {
                if ((first(entries, TAG_NEW_SUBFILE_TYPE) ?: 0) != 0) return null
                if (first(entries, TAG_PHOTOMETRIC) != PHOTOMETRIC_CFA) return null
                if ((first(entries, TAG_COMPRESSION) ?: 1) != 1) return null
                if (first(entries, TAG_BITS) != 16 || (first(entries, TAG_SAMPLES) ?: 1) != 1) return null
                val width = first(entries, TAG_WIDTH) ?: return null
                val height = first(entries, TAG_HEIGHT) ?: return null
                val offsets = entries[TAG_STRIP_OFFSETS]?.let { values(it) } ?: return null
                val counts = entries[TAG_STRIP_COUNTS]?.let { values(it) } ?: return null
                if (offsets.size != counts.size || offsets.isEmpty()) return null
                val strips = offsets.zip(counts).map { (o, c) -> o.toInt() to c.toInt() }
                if (strips.any { (o, c) -> o < 0 || o + c > bytes.size }) return null
                if (strips.sumOf { it.second.toLong() } < width.toLong() * height * 2) return null
                val black = entries[TAG_BLACK_LEVEL]?.let { values(it).map(Double::toFloat).toFloatArray() } ?: floatArrayOf(0f)
                val white = first(entries, TAG_WHITE_LEVEL) ?: MASK16
                val noise = entries[TAG_NOISE_PROFILE]?.takeIf { it.type == TYPE_DOUBLE }?.let { values(it) }
                    ?.takeIf { it.size >= 2 && it.size % 2 == 0 && it.all { v -> v.isFinite() && v >= 0.0 } }
                    ?.toDoubleArray()
                return RawDng(bytes, little, width, height, strips, black, white, entries[TAG_BLACK_LEVEL], entries[TAG_WHITE_LEVEL], noise)
            }
        }
    }
}
