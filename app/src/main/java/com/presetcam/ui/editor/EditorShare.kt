package com.presetcam.ui.editor

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri

/** The system share sheet for one photo. */
internal object EditorShare {
    /** Opens the share sheet for [uri]; the receiving app is allowed to read it. False when nothing can take it. */
    fun share(context: Context, uri: Uri, mime: String? = null): Boolean {
        val type = mime ?: context.contentResolver.getType(uri) ?: "image/jpeg"
        val send = Intent(Intent.ACTION_SEND).apply {
            this.type = type
            putExtra(Intent.EXTRA_STREAM, uri)
            // The clip carries the read grant to the app chosen in the sheet, not only to the sheet.
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, null).apply {
            if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(chooser) }.isSuccess
    }

    /**
     * What Share does now: send the photo as it is when nothing is edited, send the saved copy when
     * it matches the screen, or save first. Null when Share is not possible yet.
     */
    fun action(edited: Boolean, source: Uri?, savedCopy: Uri?, canSave: Boolean): ShareAction? = when {
        source == null -> null
        !edited -> ShareAction.Send(source)
        savedCopy != null -> ShareAction.Send(savedCopy)
        canSave -> ShareAction.SaveThenSend
        else -> null
    }
}

internal sealed interface ShareAction {
    data class Send(val uri: Uri) : ShareAction
    data object SaveThenSend : ShareAction
}
