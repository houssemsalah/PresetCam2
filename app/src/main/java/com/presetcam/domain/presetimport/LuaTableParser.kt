package com.presetcam.domain.presetimport

/** A value of the small part of Lua that Lightroom writes into .lrtemplate files. */
sealed interface LuaValue {
    data class Num(val value: Double) : LuaValue
    data class Str(val value: String) : LuaValue
    data class Bool(val value: Boolean) : LuaValue
    data object Nil : LuaValue

    /** A table: its positional entries in [array], its named or bracketed keys in [fields]. */
    data class Table(val array: List<LuaValue>, val fields: Map<String, LuaValue>) : LuaValue {
        operator fun get(key: String): LuaValue? = fields[key]
        fun table(key: String): Table? = fields[key] as? Table
        fun string(key: String): String? = (fields[key] as? Str)?.value
    }
}

/**
 * Reads the Lua table literal of an .lrtemplate file. It understands exactly what Lightroom
 * writes (tables, strings in all three quotings, numbers, booleans, nil, comments, and
 * `ZSTR "..."` translated strings) and evaluates nothing, so a preset file can never run code.
 * Depth and size limits stop a hostile file from exhausting memory or the stack.
 */
class LuaTableParser private constructor(private val src: String) {
    private var pos = 0
    private var depth = 0
    private var entries = 0

    companion object {
        const val MAX_DEPTH: Int = 48
        const val MAX_ENTRIES: Int = 200_000

        /**
         * Parses a file of the form `s = { ... }`, `return { ... }` or a bare `{ ... }` and
         * returns its table.
         */
        fun parseDocument(text: String): LuaValue.Table {
            val p = LuaTableParser(text)
            p.skipSpace()
            if (p.peekIdentifier() != null) {
                val word = p.readIdentifier()
                p.skipSpace()
                if (word != "return") {
                    p.expect('=')
                }
            }
            p.skipSpace()
            val value = p.readValue()
            p.skipSpace()
            if (p.pos < p.src.length && p.src[p.pos] == ';') p.pos++
            p.skipSpace()
            if (p.pos != p.src.length) p.fail("unexpected text after the table")
            return value as? LuaValue.Table ?: p.fail("the file doesn't hold a table")
        }
    }

    private fun fail(message: String): Nothing {
        val line = src.substring(0, pos.coerceAtMost(src.length)).count { it == '\n' } + 1
        throw PresetParseException("The .lrtemplate couldn't be read: $message (line $line).")
    }

    private fun readValue(): LuaValue {
        skipSpace()
        if (pos >= src.length) fail("the file ends too early")
        val c = src[pos]
        return when {
            c == '{' -> readTable()
            c == '"' || c == '\'' -> LuaValue.Str(readQuoted())
            c == '[' && isLongBracketStart() -> LuaValue.Str(readLongBracket())
            c == '-' || c == '.' || c.isDigit() -> LuaValue.Num(readNumber())
            isIdentStart(c) -> readWordValue()
            else -> fail("unexpected '$c'")
        }
    }

    private fun readWordValue(): LuaValue {
        val word = readIdentifier()
        return when (word) {
            "true" -> LuaValue.Bool(true)
            "false" -> LuaValue.Bool(false)
            "nil" -> LuaValue.Nil
            else -> {
                // A call with a string argument: Lightroom's ZSTR "$$$/Key=Text". Its text is the value.
                skipSpace()
                if (pos < src.length && (src[pos] == '"' || src[pos] == '\'')) {
                    LuaValue.Str(readQuoted())
                } else if (pos < src.length && src[pos] == '[' && isLongBracketStart()) {
                    LuaValue.Str(readLongBracket())
                } else {
                    fail("unsupported expression '$word'")
                }
            }
        }
    }

    private fun readTable(): LuaValue.Table {
        expect('{')
        if (++depth > MAX_DEPTH) fail("tables nested too deeply")
        val array = ArrayList<LuaValue>()
        val fields = LinkedHashMap<String, LuaValue>()
        while (true) {
            skipSpace()
            if (pos >= src.length) fail("a table isn't closed")
            if (src[pos] == '}') {
                pos++
                break
            }
            if (++entries > MAX_ENTRIES) fail("too many entries")
            val key: String? = when {
                src[pos] == '[' && !isLongBracketStart() -> {
                    pos++
                    val k = when (val kv = readValue()) {
                        is LuaValue.Str -> kv.value
                        is LuaValue.Num -> formatLuaNumber(kv.value)
                        is LuaValue.Bool -> kv.value.toString()
                        else -> fail("unsupported table key")
                    }
                    skipSpace()
                    expect(']')
                    skipSpace()
                    expect('=')
                    k
                }
                isIdentStart(src[pos]) && identifierFollowedByEquals() -> {
                    val k = readIdentifier()
                    skipSpace()
                    expect('=')
                    k
                }
                else -> null
            }
            val value = readValue()
            if (key == null) array.add(value) else fields[key] = value
            skipSpace()
            if (pos < src.length && (src[pos] == ',' || src[pos] == ';')) pos++
        }
        depth--
        return LuaValue.Table(array, fields)
    }

    private fun identifierFollowedByEquals(): Boolean {
        var i = pos
        while (i < src.length && isIdentPart(src[i])) i++
        while (i < src.length && src[i].isWhitespace()) i++
        return i < src.length && src[i] == '=' && (i + 1 >= src.length || src[i + 1] != '=')
    }

    private fun readQuoted(): String {
        val quote = src[pos++]
        val sb = StringBuilder()
        while (true) {
            if (pos >= src.length) fail("a string isn't closed")
            val c = src[pos++]
            when {
                c == quote -> return sb.toString()
                c == '\n' -> fail("a string runs past the end of its line")
                c == '\\' -> sb.append(readEscape())
                else -> sb.append(c)
            }
        }
    }

    private fun readEscape(): String {
        if (pos >= src.length) fail("a string ends in a backslash")
        val c = src[pos++]
        return when (c) {
            'n' -> "\n"
            't' -> "\t"
            'r' -> "\r"
            'a' -> "\u0007"
            'b' -> "\b"
            'f' -> "\u000C"
            'v' -> "\u000B"
            '\\' -> "\\"
            '"' -> "\""
            '\'' -> "'"
            '\n' -> "\n"
            'x' -> {
                val hex = src.substring(pos, (pos + 2).coerceAtMost(src.length))
                val code = hex.toIntOrNull(16) ?: fail("bad \\x escape")
                pos += 2
                code.toChar().toString()
            }
            'z' -> {
                while (pos < src.length && src[pos].isWhitespace()) pos++
                ""
            }
            in '0'..'9' -> {
                var end = pos
                while (end < src.length && end < pos + 2 && src[end].isDigit()) end++
                val code = (c.toString() + src.substring(pos, end)).toInt()
                if (code > 255) fail("bad decimal escape")
                pos = end
                code.toChar().toString()
            }
            else -> fail("bad escape \\$c")
        }
    }

    private fun isLongBracketStart(): Boolean {
        var i = pos + 1
        while (i < src.length && src[i] == '=') i++
        return i < src.length && src[i] == '['
    }

    private fun readLongBracket(): String {
        pos++ // [
        var level = 0
        while (pos < src.length && src[pos] == '=') {
            level++
            pos++
        }
        if (pos >= src.length) fail("a long string isn't closed")
        pos++ // [
        if (pos < src.length && src[pos] == '\n') pos++
        val close = "]" + "=".repeat(level) + "]"
        val end = src.indexOf(close, pos)
        if (end < 0) fail("a long string isn't closed")
        val text = src.substring(pos, end)
        pos = end + close.length
        return text
    }

    private fun readNumber(): Double {
        val start = pos
        if (src[pos] == '-') pos++
        skipSpaceInline()
        if (pos + 1 < src.length && src[pos] == '0' && (src[pos + 1] == 'x' || src[pos + 1] == 'X')) {
            pos += 2
            val hexStart = pos
            while (pos < src.length && (src[pos].isDigit() || src[pos].lowercaseChar() in 'a'..'f')) pos++
            val magnitude = src.substring(hexStart, pos).toLongOrNull(16)?.toDouble() ?: fail("bad hex number")
            return if (src[start] == '-') -magnitude else magnitude
        }
        val bodyStart = pos
        while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) pos++
        if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
            pos++
            if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
            while (pos < src.length && src[pos].isDigit()) pos++
        }
        val body = src.substring(bodyStart, pos)
        val magnitude = body.toDoubleOrNull() ?: fail("bad number '$body'")
        if (!magnitude.isFinite()) fail("number out of range")
        return if (src[start] == '-') -magnitude else magnitude
    }

    private fun skipSpaceInline() {
        while (pos < src.length && (src[pos] == ' ' || src[pos] == '\t')) pos++
    }

    private fun skipSpace() {
        while (pos < src.length) {
            val c = src[pos]
            when {
                c.isWhitespace() || c == '\uFEFF' -> pos++
                c == '-' && pos + 1 < src.length && src[pos + 1] == '-' -> skipComment()
                else -> return
            }
        }
    }

    private fun skipComment() {
        pos += 2
        if (pos < src.length && src[pos] == '[' && isLongBracketStart()) {
            readLongBracket()
            return
        }
        while (pos < src.length && src[pos] != '\n') pos++
    }

    private fun peekIdentifier(): String? {
        if (pos >= src.length || !isIdentStart(src[pos])) return null
        var i = pos
        while (i < src.length && isIdentPart(src[i])) i++
        return src.substring(pos, i)
    }

    private fun readIdentifier(): String {
        val start = pos
        while (pos < src.length && isIdentPart(src[pos])) pos++
        return src.substring(start, pos)
    }

    private fun expect(c: Char) {
        if (pos >= src.length || src[pos] != c) fail("expected '$c'")
        pos++
    }

    private fun isIdentStart(c: Char): Boolean = c == '_' || c in 'a'..'z' || c in 'A'..'Z'
    private fun isIdentPart(c: Char): Boolean = isIdentStart(c) || c.isDigit()
}

/** Writes a Lua number the way the XMP side writes it: integers without a decimal point. */
internal fun formatLuaNumber(v: Double): String =
    if (v == kotlin.math.floor(v) && kotlin.math.abs(v) < 1e15) v.toLong().toString() else v.toString()
