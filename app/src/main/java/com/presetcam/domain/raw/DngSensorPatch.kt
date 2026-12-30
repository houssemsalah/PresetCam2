package com.presetcam.domain.raw

/**
 * Puts the colour description of the sensor that really took a RAW into its DNG (ledger IQ1).
 *
 * CameraX writes every DNG with Android's DngCreator from the characteristics of the camera it
 * opened, and Lumora opens the logical back camera and picks a lens with
 * Camera2Interop.setPhysicalCameraId. So a DNG from the 5x periscope (or the 3x or 0.6x) carries
 * the main sensor's CFAPattern, ColorMatrix, ForwardMatrix, CameraCalibration and illuminants: on
 * the S25 Ultra every DNG says GBRG with the main sensor's matrices, whichever lens shot it (phone
 * run 20261225_202200: the 1x, 0.6x and 2x DNGs have identical matrices). A sensor whose 2×2 layout
 * differs then develops with red and blue photosites read as each other, in Lumora's developer and
 * in Lightroom alike.
 *
 * The fix is made in the file, once, right after the camera writes it, so every reader agrees: the
 * gallery DNG, the RAW HDR and night merges ([RawMerge] keeps the reference file's tags) and
 * [RawDevelop]. Only values whose tag already exists with the same type and count are written, in
 * place, so the file keeps its size and every offset; pixels are never touched.
 *
 * What depends on the layout is rewritten with it:
 * - CFAPattern: the physical sensor's.
 * - Lens shading (OpcodeList2 GainMaps): DngCreator placed each colour's map on the photosites the
 *   wrong layout gave that colour; each map moves to its colour's position in the real layout
 *   (green maps keep their row: the even-row green map stays on the even-row green).
 * - NoiseProfile: DngCreator gave each colour plane the coefficients of the CFA positions it
 *   believed had that colour; each plane now takes those of the positions that really have it.
 * Colour calibration is the physical sensor's own: ColorMatrix1/2, ForwardMatrix1/2,
 * CameraCalibration1/2 and CalibrationIlluminant1/2. A sensor with one calibration gets it in both
 * slots, so no reader interpolates towards another sensor's matrix.
 */
object DngSensorPatch {
    /** Bytes of a file to read for [plan]: DngCreator's IFD and tag values come well before this. */
    const val HEADER_BYTES: Int = 256 * 1024

    private const val ARRANGEMENT_RGGB = 0
    private const val ARRANGEMENT_GRBG = 1
    private const val ARRANGEMENT_GBRG = 2
    private const val ARRANGEMENT_BGGR = 3
    private const val RATIONALS = 9
    private const val MASK32 = 0xFFFFFFFFL
    private const val TIFF_MAGIC = 42
    private const val MAX_IFDS = 16
    private const val OPCODE_GAIN_MAP = 9
    private const val OPCODE_HEADER = 16
    private const val GAIN_MAP_FIXED = 76
    private const val TYPE_BYTE = 1
    private const val TYPE_SHORT = 3
    private const val TYPE_LONG = 4
    private const val TYPE_RATIONAL = 5
    private const val TYPE_UNDEFINED = 7
    private const val TYPE_SSHORT = 8
    private const val TYPE_SLONG = 9
    private const val TYPE_SRATIONAL = 10
    private const val TYPE_FLOAT = 11
    private const val TYPE_DOUBLE = 12
    private const val TAG_NEW_SUBFILE_TYPE = 254
    private const val TAG_IMAGE_WIDTH = 256
    private const val TAG_IMAGE_LENGTH = 257
    private const val TAG_BITS = 258
    private const val TAG_COMPRESSION = 259
    private const val TAG_PHOTOMETRIC = 262
    private const val TAG_SUB_IFDS = 330
    private const val TAG_CFA_REPEAT = 33421
    private const val TAG_CFA_PATTERN = 33422
    private const val TAG_COLOR_MATRIX_1 = 50721
    private const val TAG_COLOR_MATRIX_2 = 50722
    private const val TAG_CAMERA_CALIBRATION_1 = 50723
    private const val TAG_CAMERA_CALIBRATION_2 = 50724
    private const val TAG_ILLUMINANT_1 = 50778
    private const val TAG_ILLUMINANT_2 = 50779
    private const val TAG_FORWARD_MATRIX_1 = 50964
    private const val TAG_FORWARD_MATRIX_2 = 50965
    private const val TAG_OPCODE_LIST_2 = 51009
    private const val TAG_NOISE_PROFILE = 51041
    private const val PHOTOMETRIC_CFA = 32803

    /**
     * One sensor's colour description, as Camera2 lists it for that (physical) camera. Matrices are
     * row-major 3×3 rationals, numerator then denominator (ColorSpaceTransform.copyElements).
     */
    class Sensor(
        /** Colour of each photosite of the 2×2 pattern, row by row: 0 red, 1 green, 2 blue. */
        val cfa: IntArray,
        val colorMatrix1: IntArray? = null,
        val colorMatrix2: IntArray? = null,
        val forwardMatrix1: IntArray? = null,
        val forwardMatrix2: IntArray? = null,
        val calibration1: IntArray? = null,
        val calibration2: IntArray? = null,
        /** EXIF LightSource codes of the two calibrations (SENSOR_REFERENCE_ILLUMINANT1/2). */
        val illuminant1: Int? = null,
        val illuminant2: Int? = null,
    ) {
        init {
            require(isBayer(cfa)) { "Not a 2x2 Bayer layout: ${cfa.toList()}" }
            listOf(colorMatrix1, colorMatrix2, forwardMatrix1, forwardMatrix2, calibration1, calibration2).forEach { m ->
                require(m == null || m.size == RATIONALS * 2) { "A matrix needs 9 rationals" }
            }
        }
    }

    /** One write: [bytes] at [offset] in the file. */
    class Write(val offset: Long, val bytes: ByteArray)

    /**
     * What [plan] found: the layout the file claimed and the sensor's, which tags change and the
     * byte writes that make them (empty when the file already describes this sensor).
     */
    class Plan(val cfaBefore: IntArray, val cfaAfter: IntArray, val changed: List<String>, val writes: List<Write>) {
        val needed: Boolean get() = writes.isNotEmpty()
    }

    /**
     * The DNG CFAPattern of a Camera2 SENSOR_INFO_COLOR_FILTER_ARRANGEMENT (0 RGGB, 1 GRBG, 2 GBRG,
     * 3 BGGR); null for RGB, monochrome, NIR or an unknown value, which have no 2×2 Bayer layout.
     */
    fun cfaOf(arrangement: Int): IntArray? = when (arrangement) {
        ARRANGEMENT_RGGB -> intArrayOf(0, 1, 1, 2)
        ARRANGEMENT_GRBG -> intArrayOf(1, 0, 2, 1)
        ARRANGEMENT_GBRG -> intArrayOf(1, 2, 0, 1)
        ARRANGEMENT_BGGR -> intArrayOf(2, 1, 1, 0)
        else -> null
    }

    /** A 2×2 layout with one red, one blue and one green on each row. */
    fun isBayer(cfa: IntArray): Boolean =
        cfa.size == 4 && cfa.count { it == 0 } == 1 && cfa.count { it == 2 } == 1 && (cfa[0] == 1) != (cfa[1] == 1) &&
            (cfa[2] == 1) != (cfa[3] == 1)

    /**
     * Plans the writes that make the DNG whose first bytes are [header] describe [sensor]. [header]
     * must hold the IFDs and tag values (DngCreator writes them all before the pixels; 256 KB is
     * plenty). Null when it is not an uncompressed 16-bit Bayer DNG, or its own CFAPattern is
     * missing or out of reach: then nothing is safe to change.
     */
    fun plan(header: ByteArray, sensor: Sensor): Plan? {
        val tiff = Tiff.of(header) ?: return null
        val raw = tiff.rawIfd() ?: return null
        val ifd0 = tiff.ifd0
        fun entry(tag: Int): Tiff.Entry? = raw[tag] ?: ifd0[tag]
        val patternEntry = entry(TAG_CFA_PATTERN)?.takeIf { it.count == 4 && it.type in setOf(TYPE_BYTE, TYPE_UNDEFINED) } ?: return null
        val repeat = entry(TAG_CFA_REPEAT)?.let { tiff.ints(it) }
        if (repeat != null && repeat != listOf(2, 2)) return null
        val before = tiff.bytesAt(patternEntry, 4)?.map { it.toInt() and 0xFF }?.toIntArray() ?: return null
        if (!isBayer(before)) return null
        val after = sensor.cfa
        val writes = mutableListOf<Write>()
        val changed = mutableListOf<String>()
        fun write(name: String, offset: Long, bytes: ByteArray) {
            val now = tiff.slice(offset, bytes.size) ?: return
            if (now.contentEquals(bytes)) return
            writes += Write(offset, bytes)
            if (name !in changed) changed += name
        }
        if (!before.contentEquals(after)) {
            // The lens shading maps move with the layout or neither changes: a layout fixed under maps
            // left on the wrong photosites would shade one colour with another's falloff.
            val opcodes = entry(TAG_OPCODE_LIST_2)
            if (opcodes != null && tiff.slice(tiff.valueOffset(opcodes), opcodes.count) == null) return null
            write("CFAPattern", tiff.valueOffset(patternEntry), ByteArray(4) { after[it].toByte() })
            opcodes?.let { gainMapWrites(tiff, it, before, after).forEach { w -> write("GainMaps", w.offset, w.bytes) } }
            entry(TAG_NOISE_PROFILE)?.let { noise -> noiseWrite(tiff, noise, before, after)?.let { write("NoiseProfile", it.offset, it.bytes) } }
        }
        // One calibration only: the same one in both slots.
        val second = sensor.colorMatrix2 != null
        val matrices = listOf(
            Triple("ColorMatrix1", TAG_COLOR_MATRIX_1, sensor.colorMatrix1),
            Triple("ColorMatrix2", TAG_COLOR_MATRIX_2, if (second) sensor.colorMatrix2 else sensor.colorMatrix1),
            Triple("ForwardMatrix1", TAG_FORWARD_MATRIX_1, sensor.forwardMatrix1),
            Triple("ForwardMatrix2", TAG_FORWARD_MATRIX_2, if (second) sensor.forwardMatrix2 else sensor.forwardMatrix1),
            Triple("CameraCalibration1", TAG_CAMERA_CALIBRATION_1, sensor.calibration1),
            Triple("CameraCalibration2", TAG_CAMERA_CALIBRATION_2, if (second) sensor.calibration2 else sensor.calibration1),
        )
        // A sensor without a colour matrix keeps the file's: a half-replaced calibration is worse.
        if (sensor.colorMatrix1 != null) {
            for ((name, tag, values) in matrices) {
                val e = entry(tag)?.takeIf { it.type in setOf(TYPE_SRATIONAL, TYPE_RATIONAL) && it.count == RATIONALS } ?: continue
                if (values == null) continue
                write(name, tiff.valueOffset(e), tiff.encodeInts(values))
            }
            val illuminants = listOf(
                Triple("CalibrationIlluminant1", TAG_ILLUMINANT_1, sensor.illuminant1),
                Triple("CalibrationIlluminant2", TAG_ILLUMINANT_2, if (second) sensor.illuminant2 else sensor.illuminant1),
            )
            for ((name, tag, value) in illuminants) {
                val e = entry(tag)?.takeIf { it.type == TYPE_SHORT && it.count == 1 } ?: continue
                if (value == null) continue
                write(name, tiff.valueOffset(e), tiff.encodeShort(value))
            }
        }
        return Plan(before, after.copyOf(), changed, writes)
    }

    /**
     * Width and height of the full-resolution CFA image of the DNG whose first bytes are [header]
     * (the same IFD [plan] reads); null when it is not an uncompressed 16-bit Bayer DNG. The
     * self-test compares a RAW+JPEG photo's JPEG with it (IQ4: a 3.1 MP JPEG beside a 12.5 MP DNG).
     */
    fun rawSize(header: ByteArray): Pair<Int, Int>? {
        val tiff = Tiff.of(header) ?: return null
        val raw = tiff.rawIfd() ?: return null
        val w = raw[TAG_IMAGE_WIDTH]?.let { tiff.ints(it)?.firstOrNull() } ?: return null
        val h = raw[TAG_IMAGE_LENGTH]?.let { tiff.ints(it)?.firstOrNull() } ?: return null
        return if (w > 0 && h > 0) w to h else null
    }

    /** The 2x2 layout the DNG whose first bytes are [header] claims; null when it is not a Bayer DNG [plan] can read. */
    fun claimedLayout(header: ByteArray): IntArray? {
        val tiff = Tiff.of(header) ?: return null
        val raw = tiff.rawIfd() ?: return null
        val e = (raw[TAG_CFA_PATTERN] ?: tiff.ifd0[TAG_CFA_PATTERN])?.takeIf { it.count == 4 && it.type in setOf(TYPE_BYTE, TYPE_UNDEFINED) } ?: return null
        return tiff.bytesAt(e, 4)?.map { it.toInt() and 0xFF }?.toIntArray()?.takeIf(::isBayer)
    }

    /** [bytes] with [plan]'s writes made (a copy). */
    fun apply(bytes: ByteArray, plan: Plan): ByteArray {
        val out = bytes.copyOf()
        for (w in plan.writes) {
            require(w.offset >= 0 && w.offset + w.bytes.size <= out.size) { "Write past the end of the file" }
            w.bytes.copyInto(out, w.offset.toInt())
        }
        return out
    }

    /**
     * Each GainMap with a 2×2 pitch sits on one CFA position: its colour under [before], and for
     * green its row. The writes move it to the position with that colour (and row) under [after].
     */
    private fun gainMapWrites(tiff: Tiff, entry: Tiff.Entry, before: IntArray, after: IntArray): List<Write> {
        val start = tiff.valueOffset(entry)
        val data = tiff.slice(start, entry.count) ?: return emptyList()
        val writes = mutableListOf<Write>()
        if (data.size < 4) return writes
        val count = be32(data, 0)
        var pos = 4
        for (i in 0 until count) {
            if (pos + OPCODE_HEADER > data.size) break
            val id = be32(data, pos)
            val size = be32(data, pos + 12)
            val params = pos + OPCODE_HEADER
            if (size < 0 || params + size > data.size) break
            if (id == OPCODE_GAIN_MAP && size >= GAIN_MAP_FIXED) {
                val top = be32(data, params)
                val left = be32(data, params + 4)
                val rowPitch = be32(data, params + 24)
                val colPitch = be32(data, params + 28)
                if (rowPitch == 2 && colPitch == 2 && top >= 0 && left >= 0) {
                    val from = (top and 1) * 2 + (left and 1)
                    val to = positionOf(after, before[from], top and 1)
                    if (to != null && to != from) {
                        val moved = ByteArray(8)
                        putBe32(moved, 0, (top and 1.inv()) or (to / 2))
                        putBe32(moved, 4, (left and 1.inv()) or (to % 2))
                        writes += Write(start + params, moved)
                    }
                }
            }
            pos = params + size
        }
        return writes
    }

    /** Where [colour] sits in [cfa]; green, which sits twice, on [row]. */
    private fun positionOf(cfa: IntArray, colour: Int, row: Int): Int? =
        if (colour == 1) (0 until 4).firstOrNull { cfa[it] == 1 && it / 2 == row } else (0 until 4).firstOrNull { cfa[it] == colour }

    /**
     * DngCreator gives plane c the (S, O) of the CFA positions it believed were colour c, keeping
     * the largest S. Under the real layout plane c is made of other positions; their planes under the
     * old layout hold their coefficients, so plane c takes the noisiest of those.
     */
    private fun noiseWrite(tiff: Tiff, entry: Tiff.Entry, before: IntArray, after: IntArray): Write? {
        if (entry.type != TYPE_DOUBLE || entry.count != 6) return null
        val start = tiff.valueOffset(entry)
        val old = tiff.doubles(start, 6) ?: return null
        val planes = DoubleArray(6)
        for (c in 0 until 3) {
            val sources = (0 until 4).filter { after[it] == c }.map { before[it] }
            val pick = sources.maxByOrNull { old[it * 2] } ?: return null
            planes[c * 2] = old[pick * 2]
            planes[c * 2 + 1] = old[pick * 2 + 1]
        }
        return Write(start, tiff.encodeDoubles(planes))
    }

    /** Just enough TIFF reading to find the raw IFD and its tags' values. */
    private class Tiff(val data: ByteArray, val little: Boolean, val ifd0: Map<Int, Entry>, val ifds: List<Map<Int, Entry>>) {
        class Entry(val type: Int, val count: Int, val valuePos: Int)

        fun u16(p: Int): Int {
            val a = data[p].toInt() and 0xFF
            val b = data[p + 1].toInt() and 0xFF
            return if (little) a or (b shl 8) else (a shl 8) or b
        }

        fun u32(p: Int): Int = if (little) u16(p) or (u16(p + 2) shl 16) else (u16(p) shl 16) or u16(p + 2)

        fun valueOffset(e: Entry): Long = if (typeSize(e.type).toLong() * e.count <= 4) e.valuePos.toLong() else u32(e.valuePos).toLong() and MASK32

        fun slice(offset: Long, size: Int): ByteArray? =
            if (offset < 0 || size < 0 || offset + size > data.size) null else data.copyOfRange(offset.toInt(), offset.toInt() + size)

        fun bytesAt(e: Entry, size: Int): ByteArray? = slice(valueOffset(e), size)

        fun ints(e: Entry): List<Int>? {
            val base = valueOffset(e)
            val size = typeSize(e.type)
            if (base < 0 || base + size.toLong() * e.count > data.size) return null
            return (0 until e.count).map { i ->
                val p = (base + i * size).toInt()
                when (e.type) {
                    TYPE_SHORT -> u16(p)
                    TYPE_LONG -> u32(p)
                    else -> data[p].toInt() and 0xFF
                }
            }
        }

        fun doubles(offset: Long, n: Int): DoubleArray? {
            if (offset < 0 || offset + n * 8L > data.size) return null
            return DoubleArray(n) { i ->
                val p = (offset + i * 8).toInt()
                val a = u32(p).toLong() and MASK32
                val b = u32(p + 4).toLong() and MASK32
                java.lang.Double.longBitsToDouble(if (little) (b shl 32) or a else (a shl 32) or b)
            }
        }

        fun encodeInts(values: IntArray): ByteArray {
            val out = ByteArray(values.size * 4)
            values.forEachIndexed { i, v ->
                for (k in 0 until 4) {
                    val shift = if (little) 8 * k else 8 * (3 - k)
                    out[i * 4 + k] = (v ushr shift).toByte()
                }
            }
            return out
        }

        fun encodeShort(value: Int): ByteArray =
            if (little) byteArrayOf(value.toByte(), (value shr 8).toByte()) else byteArrayOf((value shr 8).toByte(), value.toByte())

        fun encodeDoubles(values: DoubleArray): ByteArray {
            val out = ByteArray(values.size * 8)
            values.forEachIndexed { i, v ->
                val bits = java.lang.Double.doubleToLongBits(v)
                for (k in 0 until 8) {
                    val shift = if (little) 8 * k else 8 * (7 - k)
                    out[i * 8 + k] = (bits ushr shift).toByte()
                }
            }
            return out
        }

        /** The full-resolution CFA image's IFD: IFD0 or a sub-IFD, as DNG allows. */
        fun rawIfd(): Map<Int, Entry>? = ifds.firstOrNull { e ->
            val subfile = e[TAG_NEW_SUBFILE_TYPE]?.let { ints(it)?.firstOrNull() } ?: 0
            subfile == 0 && e[TAG_PHOTOMETRIC]?.let { ints(it)?.firstOrNull() } == PHOTOMETRIC_CFA &&
                (e[TAG_COMPRESSION]?.let { ints(it)?.firstOrNull() } ?: 1) == 1 && e[TAG_BITS]?.let { ints(it)?.firstOrNull() } == 16
        }

        companion object {
            fun of(data: ByteArray): Tiff? {
                if (data.size < 8) return null
                val little = when {
                    data[0] == 'I'.code.toByte() && data[1] == 'I'.code.toByte() -> true
                    data[0] == 'M'.code.toByte() && data[1] == 'M'.code.toByte() -> false
                    else -> return null
                }
                val probe = Tiff(data, little, emptyMap(), emptyList())
                if (probe.u16(2) != TIFF_MAGIC) return null
                val first = probe.u32(4)
                val pending = ArrayDeque<Int>().apply { add(first) }
                val seen = mutableSetOf<Int>()
                val ifds = mutableListOf<Map<Int, Entry>>()
                var ifd0: Map<Int, Entry>? = null
                while (pending.isNotEmpty() && seen.size < MAX_IFDS) {
                    val at = pending.removeFirst()
                    if (at <= 0 || at + 2 > data.size || !seen.add(at)) continue
                    val count = probe.u16(at)
                    if (at + 2 + count * 12 + 4 > data.size) continue
                    val entries = (0 until count).associate { i ->
                        val p = at + 2 + i * 12
                        probe.u16(p) to Entry(probe.u16(p + 2), probe.u32(p + 4), p + 8)
                    }
                    if (at == first) ifd0 = entries
                    ifds += entries
                    val withEntries = Tiff(data, little, entries, emptyList())
                    entries[TAG_SUB_IFDS]?.let { sub -> withEntries.ints(sub)?.let(pending::addAll) }
                    pending.add(probe.u32(at + 2 + count * 12))
                }
                return ifd0?.let { Tiff(data, little, it, ifds) }
            }
        }
    }

    private fun typeSize(type: Int): Int = when (type) {
        TYPE_SHORT, TYPE_SSHORT -> 2
        TYPE_LONG, TYPE_SLONG, TYPE_FLOAT -> 4
        TYPE_RATIONAL, TYPE_SRATIONAL, TYPE_DOUBLE -> 8
        else -> 1
    }

    private fun be32(d: ByteArray, p: Int): Int =
        ((d[p].toInt() and 0xFF) shl 24) or ((d[p + 1].toInt() and 0xFF) shl 16) or ((d[p + 2].toInt() and 0xFF) shl 8) or (d[p + 3].toInt() and 0xFF)

    private fun putBe32(d: ByteArray, p: Int, v: Int) {
        d[p] = (v ushr 24).toByte()
        d[p + 1] = (v ushr 16).toByte()
        d[p + 2] = (v ushr 8).toByte()
        d[p + 3] = v.toByte()
    }
}
