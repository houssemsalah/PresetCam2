package com.presetcam.domain.sharing

/**
 * RFC 9285 Base45. Every character is in the QR alphanumeric set, so a QR code holding Base45
 * text uses alphanumeric mode (5.5 bits a character) and stores about 30% more than Base64 in
 * byte mode: smaller, easier-to-scan codes for the same preset.
 */
object Base45 {
    private const val ALPHABET: String = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:"
    private const val BASE: Int = 45
    private const val BASE_SQUARED: Int = BASE * BASE
    private const val PAIR_MAX: Int = 0xFFFF
    private const val BYTE_MAX: Int = 0xFF
    private const val BITS_PER_BYTE: Int = 8

    private val values: IntArray = IntArray(128) { -1 }.also { table ->
        ALPHABET.forEachIndexed { index, c -> table[c.code] = index }
    }

    fun encode(bytes: ByteArray): String {
        val out = StringBuilder((bytes.size + 1) / 2 * 3)
        var i = 0
        while (i + 1 < bytes.size) {
            val n = ((bytes[i].toInt() and BYTE_MAX) shl BITS_PER_BYTE) or (bytes[i + 1].toInt() and BYTE_MAX)
            out.append(ALPHABET[n % BASE]).append(ALPHABET[(n / BASE) % BASE]).append(ALPHABET[n / BASE_SQUARED])
            i += 2
        }
        if (i < bytes.size) {
            val n = bytes[i].toInt() and BYTE_MAX
            out.append(ALPHABET[n % BASE]).append(ALPHABET[n / BASE])
        }
        return out.toString()
    }

    /** Null when [text] is not valid Base45 (wrong character, length or value). */
    fun decode(text: String): ByteArray? {
        if (text.length % 3 == 1) return null
        val out = java.io.ByteArrayOutputStream(text.length / 3 * 2 + 1)
        var i = 0
        while (i < text.length) {
            val c0 = digit(text[i]) ?: return null
            val c1 = digit(text[i + 1]) ?: return null
            if (i + 2 < text.length) {
                val c2 = digit(text[i + 2]) ?: return null
                val n = c0 + c1 * BASE + c2 * BASE_SQUARED
                if (n > PAIR_MAX) return null
                out.write(n shr BITS_PER_BYTE)
                out.write(n and BYTE_MAX)
                i += 3
            } else {
                val n = c0 + c1 * BASE
                if (n > BYTE_MAX) return null
                out.write(n)
                i += 2
            }
        }
        return out.toByteArray()
    }

    private fun digit(c: Char): Int? = if (c.code < values.size) values[c.code].takeIf { it >= 0 } else null
}
