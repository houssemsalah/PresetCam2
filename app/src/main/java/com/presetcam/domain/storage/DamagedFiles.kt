package com.presetcam.domain.storage

import java.io.File

/**
 * Keeps a file the app could not read instead of letting the next save replace it. A saved edit
 * that fails to decode (a newer format, a cut-short write) would otherwise be treated as "no
 * edits yet", and the next slider move would overwrite every setting, version and history entry.
 * The file is renamed beside the original so it can be recovered; only the newest [KEEP] are kept.
 */
object DamagedFiles {
    const val KEEP: Int = 20
    private const val MARK = ".damaged-"

    /** Renames [file] to `<name>.damaged-<now>` and returns the new file, or null if it could not be moved. */
    fun setAside(file: File, now: Long = System.currentTimeMillis()): File? {
        if (!file.exists()) return null
        val parent = file.parentFile ?: return null
        val kept = File(parent, file.name + MARK + now)
        if (!file.renameTo(kept)) return null
        val all = parent.listFiles { f -> f.name.contains(MARK) } ?: return kept
        all.sortedByDescending { it.name.substringAfterLast(MARK).toLongOrNull() ?: 0L }.drop(KEEP).forEach { it.delete() }
        return kept
    }
}
