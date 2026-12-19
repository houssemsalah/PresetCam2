package com.presetcam.domain.sharing

import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.DataFormatException
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Text for preset QR codes. The preset JSON is deflated, written as [Base45] and split into
 * parts small enough for a code a phone reads at arm's length:
 *
 *     PCQ1:<crc32 of the JSON, 8 hex>:<part>/<parts>:<base45 slice>
 *
 * Every character is QR-alphanumeric. The checksum ties the parts of one share together and
 * proves the joined JSON is the one that was shared; a code from another app, a damaged code or
 * a part of a different share is refused, never half-imported.
 */
object ShareCode {
    const val PREFIX: String = "PCQ1"

    /** Base45 characters in one part: about a version 20 code at medium error correction. */
    const val PART_CHARS: Int = 1200

    /** More parts than this and a file is the better way to share. */
    const val MAX_PARTS: Int = 8

    /** Unpacked size limit, so a crafted code cannot expand into something huge. */
    const val MAX_JSON_BYTES: Int = 256 * 1024

    private const val CRC_HEX_CHARS: Int = 8
    private const val HEADER_FIELDS: Int = 4
    private const val INFLATE_CHUNK: Int = 4096

    sealed interface EncodeResult {
        data class Codes(val parts: List<String>) : EncodeResult
        /** The JSON would need [parts] codes, more than [MAX_PARTS]. */
        data class TooLarge(val parts: Int) : EncodeResult
    }

    fun encode(json: String): EncodeResult {
        val bytes = json.encodeToByteArray()
        val packed = Base45.encode(deflate(bytes))
        val slices = packed.chunked(PART_CHARS).ifEmpty { listOf("") }
        if (slices.size > MAX_PARTS) return EncodeResult.TooLarge(slices.size)
        val crc = crcHex(bytes)
        return EncodeResult.Codes(slices.mapIndexed { i, slice -> "$PREFIX:$crc:${i + 1}/${slices.size}:$slice" })
    }

    /** One scanned part, or null when [text] is not a PresetCam share code. */
    data class Part(val crc: String, val index: Int, val count: Int, val data: String)

    fun parse(text: String): Part? {
        val fields = text.trim().split(':', limit = HEADER_FIELDS)
        if (fields.size != HEADER_FIELDS || fields[0] != PREFIX) return null
        val crc = fields[1].takeIf { it.length == CRC_HEX_CHARS && it.all { c -> c in '0'..'9' || c in 'A'..'F' } } ?: return null
        val position = fields[2].split('/')
        if (position.size != 2) return null
        val index = position[0].toIntOrNull() ?: return null
        val count = position[1].toIntOrNull() ?: return null
        if (count !in 1..MAX_PARTS || index !in 1..count) return null
        return Part(crc, index, count, fields[3])
    }

    fun looksLikeShareCode(text: String): Boolean = text.trimStart().startsWith("$PREFIX:")

    /** Collects scanned parts (in any order, repeats ignored) until one share is complete. */
    class Assembler {
        private var crc: String? = null
        private var count: Int = 0
        private val parts = sortedMapOf<Int, String>()

        sealed interface State {
            data object Empty : State
            data class Collecting(val have: Int, val total: Int) : State
            data class Complete(val json: String) : State
            data class Failed(val message: String) : State
        }

        var state: State = State.Empty
            private set

        val missing: List<Int> get() = (1..count).filter { it !in parts }

        fun reset() {
            crc = null
            count = 0
            parts.clear()
            state = State.Empty
        }

        /** Adds one scanned text; a code of another share starts over with that share. */
        fun add(text: String): State {
            val part = parse(text) ?: return State.Failed("Not a PresetCam preset code").also { failed ->
                if (state is State.Empty) state = failed
            }
            if (part.crc != crc || part.count != count) {
                crc = part.crc
                count = part.count
                parts.clear()
            }
            parts[part.index] = part.data
            state = if (parts.size < count) State.Collecting(parts.size, count) else join(part.crc)
            return state
        }

        private fun join(expectedCrc: String): State {
            val packed = Base45.decode(parts.values.joinToString("")) ?: return State.Failed("The code is damaged").also { resetParts() }
            val bytes = inflate(packed) ?: return State.Failed("The code is damaged or too large").also { resetParts() }
            if (crcHex(bytes) != expectedCrc) return State.Failed("The code doesn't match its checksum").also { resetParts() }
            return State.Complete(bytes.decodeToString())
        }

        private fun resetParts() {
            parts.clear()
        }
    }

    private fun crcHex(bytes: ByteArray): String =
        CRC32().apply { update(bytes) }.value.toString(16).uppercase().padStart(CRC_HEX_CHARS, '0')

    private fun deflate(bytes: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        return try {
            deflater.setInput(bytes)
            deflater.finish()
            val out = ByteArrayOutputStream(bytes.size / 2 + INFLATE_CHUNK)
            val buffer = ByteArray(INFLATE_CHUNK)
            while (!deflater.finished()) {
                val n = deflater.deflate(buffer)
                out.write(buffer, 0, n)
            }
            out.toByteArray()
        } finally {
            deflater.end()
        }
    }

    /** Null when the data is not raw deflate or unpacks past [MAX_JSON_BYTES]. */
    internal fun inflate(bytes: ByteArray): ByteArray? {
        val inflater = Inflater(true)
        return try {
            // Raw (nowrap) inflate wants one spare byte after the data.
            inflater.setInput(bytes + 0)
            val out = ByteArrayOutputStream(bytes.size * 3)
            val buffer = ByteArray(INFLATE_CHUNK)
            while (!inflater.finished()) {
                val n = inflater.inflate(buffer)
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) return null
                out.write(buffer, 0, n)
                if (out.size() > MAX_JSON_BYTES) return null
            }
            out.toByteArray()
        } catch (e: DataFormatException) {
            null
        } finally {
            inflater.end()
        }
    }
}
