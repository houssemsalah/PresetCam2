package com.presetcam.processing

import android.content.Context
import android.net.Uri
import com.presetcam.domain.storage.RewriteJournal
import java.io.File
import java.io.IOException

/**
 * Rewrites a saved gallery photo in place without risking it. A "wt" rewrite truncates the photo
 * first, so a process killed mid-write used to leave a broken file; the new bytes now go through
 * a [RewriteJournal] and are written again by [recover] on the next start.
 */
object SafeRewrite {

    /** True when the photo now holds [bytes]; false when it couldn't be opened for writing. */
    fun write(context: Context, uri: Uri, bytes: ByteArray): Boolean =
        journal(context).write(uri.toString(), bytes) { data ->
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(data) } != null
        }

    /**
     * Finishes rewrites a killed app left half done, those started before [before] (the app's
     * start), so a rewrite this run is making isn't written twice. Returns how many were restored.
     */
    fun recover(context: Context, before: Long): Int = journal(context).recover(before) { target, bytes ->
        try {
            context.contentResolver.openOutputStream(Uri.parse(target), "wt")?.use { it.write(bytes) }
        } catch (e: SecurityException) {
            throw IOException("No longer writable: $target", e)
        } catch (e: IllegalArgumentException) {
            throw IOException("Gone: $target", e)
        }
    }

    private fun journal(context: Context) = RewriteJournal(File(context.noBackupFilesDir, "rewrite-journal"))
}
