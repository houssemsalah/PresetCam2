package com.presetcam.ui.editor

import android.net.Uri

/** What the editor's Share sends; ShareSheet opens the sheet. */
internal object EditorShare {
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
