package com.presetcam.domain.presetimport

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * A 3D colour lookup table: [size]³ RGB entries, red changing fastest (the .cube order).
 * Values are display-referred 0..1 (inputs and outputs), as .cube files from Lightroom,
 * Resolve, Photoshop and phone apps write them.
 */
class CubeLut(val size: Int, val title: String?, val data: FloatArray) {
    init {
        require(size in CubeLutParser.MIN_SIZE..CubeLutParser.MAX_SIZE) { "LUT size $size out of range" }
        require(data.size == size * size * size * 3) { "LUT data has ${data.size} values, expected ${size * size * size * 3}" }
    }

    /** Maps one colour (0..1 each) through the table with trilinear interpolation, into [out] (3 values). */
    fun apply(r: Float, g: Float, b: Float, out: FloatArray) {
        val n = size - 1
        val fr = r.coerceIn(0f, 1f) * n
        val fg = g.coerceIn(0f, 1f) * n
        val fb = b.coerceIn(0f, 1f) * n
        val r0 = floor(fr).toInt().coerceAtMost(n - 1).coerceAtLeast(0)
        val g0 = floor(fg).toInt().coerceAtMost(n - 1).coerceAtLeast(0)
        val b0 = floor(fb).toInt().coerceAtMost(n - 1).coerceAtLeast(0)
        val tr = fr - r0
        val tg = fg - g0
        val tb = fb - b0
        for (c in 0 until 3) {
            val c000 = at(r0, g0, b0, c)
            val c100 = at(r0 + 1, g0, b0, c)
            val c010 = at(r0, g0 + 1, b0, c)
            val c110 = at(r0 + 1, g0 + 1, b0, c)
            val c001 = at(r0, g0, b0 + 1, c)
            val c101 = at(r0 + 1, g0, b0 + 1, c)
            val c011 = at(r0, g0 + 1, b0 + 1, c)
            val c111 = at(r0 + 1, g0 + 1, b0 + 1, c)
            val x00 = c000 + (c100 - c000) * tr
            val x10 = c010 + (c110 - c010) * tr
            val x01 = c001 + (c101 - c001) * tr
            val x11 = c011 + (c111 - c011) * tr
            val y0 = x00 + (x10 - x00) * tg
            val y1 = x01 + (x11 - x01) * tg
            out[c] = y0 + (y1 - y0) * tb
        }
    }

    /** Maps packed ARGB pixels through the table at [amount] (0..1 mixes original and graded). */
    fun applyTo(pixels: IntArray, out: IntArray = IntArray(pixels.size), amount: Float = 1f): IntArray {
        val a = amount.coerceIn(0f, 1f)
        val rgb = FloatArray(3)
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = ((p shr 16) and 0xFF) / 255f
            val g = ((p shr 8) and 0xFF) / 255f
            val b = (p and 0xFF) / 255f
            apply(r, g, b, rgb)
            val nr = r + (rgb[0] - r) * a
            val ng = g + (rgb[1] - g) * a
            val nb = b + (rgb[2] - b) * a
            out[i] = (p and 0xFF000000.toInt()) or (enc(nr) shl 16) or (enc(ng) shl 8) or enc(nb)
        }
        return out
    }

    /** The same table sampled at [newSize]³ (trilinear); returns this when already that size. */
    fun resample(newSize: Int = STORAGE_SIZE): CubeLut {
        if (newSize == size) return this
        val out = FloatArray(newSize * newSize * newSize * 3)
        val rgb = FloatArray(3)
        val n = (newSize - 1).toFloat()
        var i = 0
        for (b in 0 until newSize) for (g in 0 until newSize) for (r in 0 until newSize) {
            apply(r / n, g / n, b / n, rgb)
            out[i++] = rgb[0]
            out[i++] = rgb[1]
            out[i++] = rgb[2]
        }
        return CubeLut(newSize, title, out)
    }

    /** 16-bit little-endian storage: 4-byte size header then the values (33³ ≈ 216 KB). */
    fun toBytes(): ByteArray {
        val bytes = ByteArray(4 + data.size * 2)
        bytes[0] = (size and 0xFF).toByte()
        bytes[1] = ((size shr 8) and 0xFF).toByte()
        for (i in data.indices) {
            val v = (data[i].coerceIn(0f, 1f) * 65535f).roundToInt()
            bytes[4 + i * 2] = (v and 0xFF).toByte()
            bytes[5 + i * 2] = ((v shr 8) and 0xFF).toByte()
        }
        return bytes
    }

    /** A stable hash of the table contents (after quantising to 16 bits), for duplicate detection. */
    fun contentHash(): String = ContentHash.of(toBytes())

    private fun at(r: Int, g: Int, b: Int, c: Int): Float = data[((b * size + g) * size + r) * 3 + c]

    companion object {
        /** Imported LUTs are stored at this size so every style costs the same memory and GPU upload. */
        const val STORAGE_SIZE: Int = 33

        fun fromBytes(bytes: ByteArray, title: String? = null): CubeLut? {
            if (bytes.size < 4) return null
            val size = (bytes[0].toInt() and 0xFF) or ((bytes[1].toInt() and 0xFF) shl 8)
            if (size !in CubeLutParser.MIN_SIZE..CubeLutParser.MAX_SIZE) return null
            val count = size * size * size * 3
            if (bytes.size != 4 + count * 2) return null
            val data = FloatArray(count) { i ->
                val v = (bytes[4 + i * 2].toInt() and 0xFF) or ((bytes[5 + i * 2].toInt() and 0xFF) shl 8)
                v / 65535f
            }
            return CubeLut(size, title, data)
        }

        /** The identity table of [size]³ (each colour maps to itself). */
        fun identity(size: Int): CubeLut {
            val n = (size - 1).toFloat()
            val data = FloatArray(size * size * size * 3)
            var i = 0
            for (b in 0 until size) for (g in 0 until size) for (r in 0 until size) {
                data[i++] = r / n
                data[i++] = g / n
                data[i++] = b / n
            }
            return CubeLut(size, null, data)
        }

        private fun enc(v: Float): Int = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
    }
}

/** Why a .cube file could not be read; each becomes a per-file error, never a crash. */
sealed interface CubeParseResult {
    data class Ok(val lut: CubeLut) : CubeParseResult
    data class Failed(val reason: ImportFailure, val message: String) : CubeParseResult
}

/** Reads Adobe/Resolve .cube files (3D only). */
object CubeLutParser {
    const val MIN_SIZE: Int = 2
    const val MAX_SIZE: Int = 65
    const val MAX_BYTES: Int = 16 * 1024 * 1024

    private val SIZE_LINE = Regex("""^\s*LUT_(?:3D|1D)_SIZE\s+\d+""", RegexOption.MULTILINE)

    /** True when [text] looks like a .cube file (has a LUT size line). */
    fun looksLikeCube(text: String): Boolean = SIZE_LINE.containsMatchIn(text)

    fun parse(bytes: ByteArray, fileName: String? = null): CubeParseResult {
        if (bytes.isEmpty()) return CubeParseResult.Failed(ImportFailure.EMPTY, "The file is empty.")
        if (bytes.size > MAX_BYTES) return CubeParseResult.Failed(ImportFailure.TOO_LARGE, "The LUT is larger than 16 MB.")
        return parse(bytes.decodeToString(), fileName)
    }

    fun parse(text: String, fileName: String? = null): CubeParseResult {
        var title: String? = null
        var size = -1
        var domainMin = floatArrayOf(0f, 0f, 0f)
        var domainMax = floatArrayOf(1f, 1f, 1f)
        var values: FloatArray? = null
        var count = 0
        var lineNo = 0
        for (raw in text.lineSequence()) {
            lineNo++
            val line = raw.substringBefore('#').trim()
            if (line.isEmpty()) continue
            val first = line[0]
            if (first.isDigit() || first == '-' || first == '+' || first == '.') {
                val arr = values ?: return fail(ImportFailure.MALFORMED, "Colour values come before LUT_3D_SIZE (line $lineNo).")
                val parts = line.split(WHITESPACE)
                if (parts.size != 3) return fail(ImportFailure.MALFORMED, "Line $lineNo should have 3 numbers.")
                if (count >= arr.size / 3) return fail(ImportFailure.MALFORMED, "More colour rows than LUT_3D_SIZE allows.")
                for (c in 0 until 3) {
                    val v = parts[c].toFloatOrNull()
                    if (v == null || v.isNaN() || v.isInfinite()) return fail(ImportFailure.MALFORMED, "Line $lineNo has a value that isn't a number.")
                    arr[count * 3 + c] = v
                }
                count++
                continue
            }
            val key = line.substringBefore(' ').substringBefore('\t').uppercase()
            val rest = line.substring(key.length).trim()
            when (key) {
                "TITLE" -> title = rest.trim('"').takeIf { it.isNotBlank() }
                "LUT_1D_SIZE" -> return fail(ImportFailure.UNKNOWN_FORMAT, "This is a 1D LUT; only 3D .cube LUTs are supported.")
                "LUT_3D_SIZE" -> {
                    if (values != null) return fail(ImportFailure.MALFORMED, "LUT_3D_SIZE appears twice.")
                    val n = rest.toIntOrNull() ?: return fail(ImportFailure.MALFORMED, "LUT_3D_SIZE isn't a number.")
                    if (n !in MIN_SIZE..MAX_SIZE) return fail(ImportFailure.MALFORMED, "LUT_3D_SIZE $n is outside $MIN_SIZE to $MAX_SIZE.")
                    size = n
                    values = FloatArray(n * n * n * 3)
                }
                "DOMAIN_MIN", "DOMAIN_MAX" -> {
                    if (values != null && count > 0) return fail(ImportFailure.MALFORMED, "$key must come before the colour rows.")
                    val parts = rest.split(WHITESPACE).mapNotNull { it.toFloatOrNull() }
                    if (parts.size != 3) return fail(ImportFailure.MALFORMED, "$key needs 3 numbers.")
                    if (key == "DOMAIN_MIN") domainMin = parts.toFloatArray() else domainMax = parts.toFloatArray()
                }
                "LUT_1D_INPUT_RANGE", "LUT_3D_INPUT_RANGE" -> {
                    val parts = rest.split(WHITESPACE).mapNotNull { it.toFloatOrNull() }
                    if (parts.size != 2) return fail(ImportFailure.MALFORMED, "$key needs 2 numbers.")
                    domainMin = floatArrayOf(parts[0], parts[0], parts[0])
                    domainMax = floatArrayOf(parts[1], parts[1], parts[1])
                }
                else -> Unit // Unknown keywords (e.g. LUT_IN_VIDEO_RANGE from Resolve) are ignored.
            }
        }
        val arr = values ?: return fail(ImportFailure.MALFORMED, "No LUT_3D_SIZE line.")
        val expected = size * size * size
        if (count != expected) return fail(ImportFailure.MALFORMED, "Has $count colour rows, LUT_3D_SIZE $size needs $expected.")
        if (!domainMin.contentEquals(floatArrayOf(0f, 0f, 0f)) || !domainMax.contentEquals(floatArrayOf(1f, 1f, 1f))) {
            return fail(ImportFailure.UNKNOWN_FORMAT, "Only LUTs with a 0 to 1 input range are supported (this one is for log or HDR footage).")
        }
        for (i in arr.indices) arr[i] = arr[i].coerceIn(0f, 1f)
        val name = title ?: fileName?.substringAfterLast('/')?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
        return CubeParseResult.Ok(CubeLut(size, name, arr))
    }

    private fun fail(reason: ImportFailure, message: String) = CubeParseResult.Failed(reason, message)

    private val WHITESPACE = Regex("""\s+""")
}
