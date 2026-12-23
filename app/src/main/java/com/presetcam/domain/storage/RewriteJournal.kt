package com.presetcam.domain.storage

import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicLong

/**
 * Makes an in-place rewrite of a saved photo safe. A gallery photo can't be swapped atomically
 * (MediaStore has no rename-over), and a rewrite truncates the file before writing it, so an app
 * killed in between left a broken or empty photo. The new bytes are first kept in [dir], marked
 * with their target; only then is the target rewritten. If the app dies before the rewrite ends,
 * [recover] writes them again on the next start.
 */
class RewriteJournal(private val dir: File) {

    /**
     * Rewrites [target] with [bytes] through [sink]. When [sink] returns, normally or with a
     * "not opened" result, the entry is removed; when it throws, the entry stays for [recover].
     */
    fun <T> write(target: String, bytes: ByteArray, sink: (ByteArray) -> T): T {
        dir.mkdirs()
        val id = "${System.currentTimeMillis()}-${counter.incrementAndGet()}"
        val data = File(dir, "$id$DATA")
        val mark = File(dir, "$id$MARK")
        durable(data, bytes)
        // The mark comes last: an entry without one never touched its target and is just dropped.
        durable(mark, target.encodeToByteArray())
        val result = sink(bytes)
        mark.delete()
        data.delete()
        return result
    }

    /**
     * Finishes rewrites a killed app left half done: each is written again through [sink] once and
     * then removed, whether that write works or not, so a photo that can no longer be written
     * isn't retried on every start. Only entries made before [before] are touched, so a rewrite
     * this run has just started is left to finish. Returns how many were written again.
     */
    fun recover(before: Long = Long.MAX_VALUE, sink: (target: String, bytes: ByteArray) -> Unit): Int {
        val files = dir.listFiles()?.filter { it.lastModified() < before } ?: return 0
        var recovered = 0
        files.filter { it.name.endsWith(MARK) }.forEach { mark ->
            val data = File(dir, mark.name.removeSuffix(MARK) + DATA)
            try {
                if (data.isFile && data.length() > 0) {
                    sink(mark.readText(), data.readBytes())
                    recovered++
                }
            } catch (e: java.io.IOException) {
                // Left as it is: the target may be gone. The entry is removed below either way.
            } finally {
                mark.delete()
                data.delete()
            }
        }
        // Data without a mark: the app died before the target was touched.
        files.filter { it.name.endsWith(DATA) && it.exists() }.forEach { it.delete() }
        return recovered
    }

    private fun durable(file: File, bytes: ByteArray) {
        FileOutputStream(file).use { out ->
            out.write(bytes)
            out.fd.sync()
        }
    }

    private companion object {
        const val DATA = ".bytes"
        const val MARK = ".target"
        val counter = AtomicLong()
    }
}
