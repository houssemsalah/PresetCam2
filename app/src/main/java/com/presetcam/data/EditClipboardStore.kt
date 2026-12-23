package com.presetcam.data

import android.content.Context
import com.presetcam.domain.develop.CopiedEdits
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

/**
 * The edits last copied in the editor, kept across screens and restarts, so a look made on one
 * photo can be pasted in the editor or onto several photos picked in the gallery.
 */
class EditClipboardStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _copied = MutableStateFlow(read())
    val copied: StateFlow<CopiedEdits?> = _copied.asStateFlow()

    fun put(edits: CopiedEdits) {
        prefs.edit().putString(KEY, JSON.encodeToString(CopiedEdits.serializer(), edits)).apply()
        _copied.value = edits
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
        _copied.value = null
    }

    private fun read(): CopiedEdits? = prefs.getString(KEY, null)?.let {
        runCatching { JSON.decodeFromString(CopiedEdits.serializer(), it) }.getOrNull()
    }

    companion object {
        private const val PREFS = "edit_clipboard"
        private const val KEY = "copied"
        private val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = false }

        @Volatile private var instance: EditClipboardStore? = null

        fun get(context: Context): EditClipboardStore =
            instance ?: synchronized(this) { instance ?: EditClipboardStore(context.applicationContext).also { instance = it } }
    }
}
