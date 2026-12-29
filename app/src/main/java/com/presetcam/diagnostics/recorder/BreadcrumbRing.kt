package com.presetcam.diagnostics.recorder

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import java.util.zip.CRC32

/** One app action kept for a crash record. */
data class Breadcrumb(val seq: Long, val uptimeMs: Long, val level: Char, val text: String)

/** What a ring file held when it was read: the last heartbeat and the last actions, oldest first. */
data class RingSnapshot(val heartbeat: String?, val heartbeatUptimeMs: Long, val crumbs: List<Breadcrumb>)

/**
 * The last [SLOTS] app actions and the latest heartbeat of one process, in a 64 KB memory-mapped
 * file (docs/design/crash-reporting.md, 4). A write is a copy into the page cache: the kernel keeps
 * a shared file mapping's dirty pages when the process dies, SIGSEGV and the low-memory killer
 * included, so the next start reads them with no fsync and no file I/O on the caller's thread.
 * Each slot carries a sequence number and a CRC, so a slot the crash tore in half is skipped.
 */
class BreadcrumbRing private constructor(private val map: MappedByteBuffer?) {
    private var nextSeq: Long = 1
    private val crc = CRC32()
    private val scratch = ByteArray(SLOT_SIZE)

    val isMapped: Boolean get() = map != null

    /** Keeps one action. Never throws. The text is kept as given (app storage) and scrubbed when read out ([format]). */
    @Synchronized
    fun add(uptimeMs: Long, level: Char, text: String) {
        val m = map ?: return
        val seq = nextSeq++
        val slot = HEADER + HEARTBEAT_SIZE + ((seq - 1) % SLOTS).toInt() * SLOT_SIZE
        val payload = utf8(text, SLOT_SIZE - SLOT_FIXED)
        // Invalidate first (seq 0), then the body, then the CRC, then the real seq: a crash at any
        // point leaves a slot that is either the old one, or fails its check.
        m.putLong(slot, 0L)
        m.putLong(slot + 8, uptimeMs)
        m.put(slot + 16, level.code.toByte())
        m.putShort(slot + 17, payload.size.toShort())
        for (i in payload.indices) m.put(slot + SLOT_FIXED + i, payload[i])
        m.putInt(slot + 19, checksum(seq, uptimeMs, level.code.toByte(), payload))
        m.putLong(slot, seq)
        m.putLong(8, nextSeq)
    }

    /** Replaces the heartbeat (memory, thermal, screen...); scrubbed when read out, like the actions. */
    @Synchronized
    fun heartbeat(uptimeMs: Long, text: String) {
        val m = map ?: return
        val payload = utf8(text, HEARTBEAT_SIZE - 16)
        val at = HEADER
        m.putLong(at, 0L)
        m.putShort(at + 8, payload.size.toShort())
        for (i in payload.indices) m.put(at + 16 + i, payload[i])
        m.putInt(at + 10, checksum(uptimeMs, 0L, 0, payload))
        m.putLong(at, uptimeMs)
    }

    private fun checksum(a: Long, b: Long, c: Byte, payload: ByteArray): Int = synchronized(crc) {
        crc.reset()
        val head = ByteBuffer.allocate(17).order(ByteOrder.LITTLE_ENDIAN).putLong(a).putLong(b).put(c).array()
        crc.update(head)
        crc.update(payload)
        crc.value.toInt()
    }

    private fun utf8(text: String, max: Int): ByteArray {
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (bytes.size <= max) return bytes
        // Cut at a character boundary.
        var end = max
        while (end > 0 && (bytes[end].toInt() and 0xC0) == 0x80) end--
        return bytes.copyOf(end)
    }

    companion object {
        const val FILE_SIZE = 64 * 1024
        const val SLOTS = 64
        const val SLOT_SIZE = 1000
        private const val HEADER = 64
        private const val HEARTBEAT_SIZE = 1024
        private const val SLOT_FIXED = 23 // seq 8, uptime 8, level 1, length 2, crc 4
        private val MAGIC = "LRING01\u0000".toByteArray(Charsets.US_ASCII)

        init {
            check(HEADER + HEARTBEAT_SIZE + SLOTS * SLOT_SIZE <= FILE_SIZE)
        }

        /** Maps [file] (created if needed). If mapping fails, the ring keeps nothing and never throws. */
        fun open(file: File): BreadcrumbRing = try {
            file.parentFile?.mkdirs()
            RandomAccessFile(file, "rw").use { raf ->
                raf.setLength(FILE_SIZE.toLong())
                val m = raf.channel.map(FileChannel.MapMode.READ_WRITE, 0, FILE_SIZE.toLong())
                m.order(ByteOrder.LITTLE_ENDIAN)
                for (i in MAGIC.indices) m.put(i, MAGIC[i])
                BreadcrumbRing(m).also { ring -> m.getLong(8).takeIf { it > 0 }?.let { ring.nextSeq = it } }
            }
        } catch (ignored: IOException) {
            BreadcrumbRing(null)
        } catch (ignored: RuntimeException) {
            BreadcrumbRing(null)
        }

        /** Reads a ring file written by a process that may have died at any point. Null if it is not one. */
        fun read(file: File): RingSnapshot? = try {
            if (!file.exists() || file.length() < FILE_SIZE) {
                null
            } else {
                val bytes = file.readBytes()
                val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                if (!bytes.copyOf(MAGIC.size).contentEquals(MAGIC)) {
                    null
                } else {
                    val reader = BreadcrumbRing(null)
                    val hbUptime = b.getLong(HEADER)
                    val hbLen = b.getShort(HEADER + 8).toInt()
                    val heartbeat = if (hbUptime > 0 && hbLen in 0..(HEARTBEAT_SIZE - 16)) {
                        val p = bytes.copyOfRange(HEADER + 16, HEADER + 16 + hbLen)
                        if (reader.checksum(hbUptime, 0L, 0, p) == b.getInt(HEADER + 10)) String(p, Charsets.UTF_8) else null
                    } else {
                        null
                    }
                    val crumbs = (0 until SLOTS).mapNotNull { i ->
                        val at = HEADER + HEARTBEAT_SIZE + i * SLOT_SIZE
                        val seq = b.getLong(at)
                        val len = b.getShort(at + 17).toInt()
                        if (seq <= 0 || len !in 0..(SLOT_SIZE - SLOT_FIXED)) return@mapNotNull null
                        val uptime = b.getLong(at + 8)
                        val level = b.get(at + 16)
                        val p = bytes.copyOfRange(at + SLOT_FIXED, at + SLOT_FIXED + len)
                        if (reader.checksum(seq, uptime, level, p) != b.getInt(at + 19)) return@mapNotNull null
                        Breadcrumb(seq, uptime, level.toInt().toChar(), String(p, Charsets.UTF_8))
                    }.sortedBy { it.seq }
                    RingSnapshot(heartbeat, hbUptime, crumbs)
                }
            }
        } catch (ignored: IOException) {
            null
        }

        fun format(s: RingSnapshot?): String = buildString {
            if (s == null) {
                appendLine("(no breadcrumbs: the ring file of this process was not found)")
                return@buildString
            }
            appendLine("## State (last heartbeat)")
            appendLine(s.heartbeat?.let { Scrubber.clean(it) } ?: "(none saved)")
            appendLine()
            appendLine("## Last ${s.crumbs.size} actions (oldest first; uptime in s)")
            s.crumbs.forEach { c -> appendLine(String.format(java.util.Locale.US, "%10.3f %c %s", c.uptimeMs / 1000.0, c.level, Scrubber.clean(c.text))) }
        }
    }
}
