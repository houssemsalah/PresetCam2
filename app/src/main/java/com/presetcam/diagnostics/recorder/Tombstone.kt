package com.presetcam.diagnostics.recorder

/**
 * Turns the tombstone Android 12+ hands back for a native crash (`ApplicationExitInfo
 * .getTraceInputStream()`, the protobuf of AOSP's system/core/debuggerd/proto/tombstone.proto)
 * into text: signal, fault address, abort message, cause, then the crashing thread's backtrace
 * (library, offset, function, BuildId) and every other thread's. Only the fields read below are
 * decoded; anything else is skipped by its wire type, so a newer Android with more fields still
 * reads. If the bytes are not a tombstone at all (an older text tombstone, or damage), the
 * printable text in them is kept instead, so a record is never empty.
 */
object Tombstone {
    private class Reader(private val b: ByteArray, private var pos: Int, private val end: Int) {
        fun more(): Boolean = pos < end
        fun varint(): Long {
            var shift = 0
            var out = 0L
            while (true) {
                if (pos >= end || shift > 63) throw IllegalArgumentException("bad varint")
                val x = b[pos++].toInt() and 0xFF
                out = out or ((x and 0x7F).toLong() shl shift)
                if (x and 0x80 == 0) return out
                shift += 7
            }
        }
        fun bytes(): Reader {
            val n = varint()
            if (n < 0 || pos + n > end) throw IllegalArgumentException("bad length")
            val r = Reader(b, pos, pos + n.toInt())
            pos += n.toInt()
            return r
        }
        fun string(): String { val r = bytes(); return String(b, r.pos, r.end - r.pos, Charsets.UTF_8) }
        fun skip(wire: Int) {
            when (wire) {
                0 -> varint()
                1 -> pos += 8
                2 -> bytes()
                5 -> pos += 4
                else -> throw IllegalArgumentException("wire type $wire")
            }
            if (pos > end) throw IllegalArgumentException("past the end")
        }
        /** Calls [f] with (field, wire) for each field; [f] reads the value or returns false to skip it. */
        fun fields(f: (Int, Int) -> Boolean) {
            while (more()) {
                val key = varint()
                val field = (key ushr 3).toInt()
                val wire = (key and 7).toInt()
                if (!f(field, wire)) skip(wire)
            }
        }
    }

    private data class Frame(val relPc: Long, val function: String, val offset: Long, val file: String, val buildId: String)
    private data class Thread(val id: Long, val name: String, val frames: List<Frame>)

    fun decode(bytes: ByteArray, maxThreads: Int = 40, maxFrames: Int = 48): String {
        if (bytes.isEmpty()) return "(the system kept no tombstone for this crash)"
        return try {
            decodeProto(bytes, maxThreads, maxFrames)
        } catch (ignored: IllegalArgumentException) {
            printable(bytes)
        } catch (ignored: IndexOutOfBoundsException) {
            printable(bytes)
        }
    }

    private fun decodeProto(bytes: ByteArray, maxThreads: Int, maxFrames: Int): String {
        var fingerprint = ""
        var pid = 0L
        var tid = 0L
        var signal = ""
        var fault = ""
        var abort = ""
        val causes = mutableListOf<String>()
        val threads = mutableListOf<Thread>()
        val command = mutableListOf<String>()
        val top = Reader(bytes, 0, bytes.size)
        top.fields { field, wire ->
            when {
                field == 2 && wire == 2 -> { fingerprint = top.string(); true }
                field == 5 && wire == 0 -> { pid = top.varint(); true }
                field == 6 && wire == 0 -> { tid = top.varint(); true }
                field == 9 && wire == 2 -> { command += top.string(); true }
                field == 10 && wire == 2 -> { val s = signalText(top.bytes()); signal = s.first; fault = s.second; true }
                field == 14 && wire == 2 -> { abort = top.string(); true }
                field == 15 && wire == 2 -> { causeText(top.bytes())?.let { c -> causes += c }; true }
                field == 16 && wire == 2 -> { threadEntry(top.bytes(), maxFrames)?.let { t -> threads += t }; true }
                else -> false
            }
        }
        if (signal.isEmpty() && threads.isEmpty() && fingerprint.isEmpty()) throw IllegalArgumentException("no tombstone fields")
        return buildString {
            appendLine("Signal: ${signal.ifEmpty { "(not given)" }}${if (fault.isNotEmpty()) ", fault address $fault" else ""}")
            if (abort.isNotEmpty()) appendLine("Abort message: ${Scrubber.clean(abort)}")
            causes.forEach { appendLine("Cause: ${Scrubber.clean(it)}") }
            appendLine("Process $pid, crashing thread $tid${if (command.isNotEmpty()) " (" + command.joinToString(" ") + ")" else ""}")
            if (fingerprint.isNotEmpty()) appendLine("Build fingerprint: $fingerprint")
            val (crashing, others) = threads.partition { it.id == tid }
            (crashing + others.sortedBy { it.id }).take(maxThreads).forEach { t ->
                appendLine()
                appendLine("Thread ${t.id} \"${t.name}\"${if (t.id == tid) "  <- crashed" else ""}")
                t.frames.forEachIndexed { i, f ->
                    val fn = if (f.function.isNotEmpty()) " (${f.function}+${f.offset})" else ""
                    val id = if (f.buildId.isNotEmpty()) " (BuildId: ${f.buildId})" else ""
                    appendLine(String.format(java.util.Locale.US, "  #%02d pc %016x  %s%s%s", i, f.relPc, libraryOf(f.file), fn, id))
                }
            }
            if (threads.size > maxThreads) appendLine("\n(${threads.size - maxThreads} more threads left out)")
        }
    }

    /** Signal {number 1, name 2, code 3, code_name 4, ..., has_fault_address 8, fault_address 9}. */
    private fun signalText(r: Reader): Pair<String, String> {
        var number = 0L
        var name = ""
        var codeName = ""
        var hasFault = false
        var fault = 0L
        r.fields { field, wire ->
            when {
                field == 1 && wire == 0 -> { number = r.varint(); true }
                field == 2 && wire == 2 -> { name = r.string(); true }
                field == 4 && wire == 2 -> { codeName = r.string(); true }
                field == 8 && wire == 0 -> { hasFault = r.varint() != 0L; true }
                field == 9 && wire == 0 -> { fault = r.varint(); true }
                else -> false
            }
        }
        val text = "${name.ifEmpty { "signal" }} ($number)${if (codeName.isNotEmpty()) ", $codeName" else ""}"
        return text to (if (hasFault) "0x" + java.lang.Long.toHexString(fault) else "")
    }

    /** Cause {human_readable 1, ...}. */
    private fun causeText(r: Reader): String? {
        var text: String? = null
        r.fields { field, wire -> if (field == 1 && wire == 2) { text = r.string(); true } else false }
        return text
    }

    /** map<uint32, Thread> entry {key 1, value 2}; Thread {id 1, name 2, current_backtrace 4}. */
    private fun threadEntry(r: Reader, maxFrames: Int): Thread? {
        var thread: Thread? = null
        r.fields { field, wire ->
            if (field == 2 && wire == 2) {
                val t = r.bytes()
                var id = 0L
                var name = ""
                val frames = mutableListOf<Frame>()
                t.fields { f, w ->
                    when {
                        f == 1 && w == 0 -> { id = t.varint(); true }
                        f == 2 && w == 2 -> { name = t.string(); true }
                        f == 4 && w == 2 -> {
                            val fr = frame(t.bytes())
                            if (frames.size < maxFrames) frames.add(fr)
                            true
                        }
                        else -> false
                    }
                }
                thread = Thread(id, name, frames)
                true
            } else {
                false
            }
        }
        return thread
    }

    /** BacktraceFrame {rel_pc 1, pc 2, sp 3, function_name 4, function_offset 5, file_name 6, file_map_offset 7, build_id 8}. */
    private fun frame(r: Reader): Frame {
        var relPc = 0L
        var fn = ""
        var off = 0L
        var file = ""
        var id = ""
        r.fields { field, wire ->
            when {
                field == 1 && wire == 0 -> { relPc = r.varint(); true }
                field == 4 && wire == 2 -> { fn = r.string(); true }
                field == 5 && wire == 0 -> { off = r.varint(); true }
                field == 6 && wire == 2 -> { file = r.string(); true }
                field == 8 && wire == 2 -> { id = r.string(); true }
                else -> false
            }
        }
        return Frame(relPc, fn, off, file, id)
    }

    /** Library paths name the app's install folder; only the library's own name is kept. */
    private fun libraryOf(path: String): String = when {
        path.isEmpty() -> "<unknown>"
        path.endsWith(".so") || path.contains(".so ") || path.endsWith(".oat") || path.endsWith(".odex") || path.endsWith(".vdex") ||
            path.endsWith(".apk") || path.endsWith(".jar") -> path.substringAfterLast('/')
        else -> Scrubber.clean(path)
    }

    private fun printable(bytes: ByteArray): String {
        val runs = mutableListOf<String>()
        val cur = StringBuilder()
        for (x in bytes) {
            val c = x.toInt() and 0xFF
            if (c in 0x20..0x7E || c == 0x0A || c == 0x09) {
                cur.append(c.toChar())
            } else {
                if (cur.length >= 6) runs += cur.toString()
                cur.setLength(0)
            }
        }
        if (cur.length >= 6) runs += cur.toString()
        return "(the tombstone could not be decoded; its readable text follows)\n" + Scrubber.clean(runs.joinToString("\n"))
    }
}
