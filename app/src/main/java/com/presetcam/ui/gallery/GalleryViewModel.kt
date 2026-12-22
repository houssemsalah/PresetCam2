package com.presetcam.ui.gallery

import android.content.Context
import android.content.IntentSender
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.presetcam.data.EditStore
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.Look
import com.presetcam.domain.develop.PhotoDocument
import com.presetcam.processing.LookCopySaver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * PresetCam's in-app gallery (UX analysis §B7): its own photos and videos, photos brought in from
 * the system photo picker, delete with Undo, and saving a swiped look as a copy (§B8, §F12).
 */
class GalleryViewModel(
    val library: MediaLibrary,
    private val saver: LookCopySaver,
    private val edits: EditStore,
    private val diagnostics: DiagnosticsLog,
) : ViewModel() {

    /** A delete waiting for its Undo window to close. */
    data class PendingDelete(val item: GalleryItem, val index: Int, val deferred: Boolean)

    data class UiState(
        val items: List<GalleryItem> = emptyList(),
        val loading: Boolean = true,
        /** Photos chosen with "More photos"; shown in the viewer, never deleted from here. */
        val picked: List<GalleryItem> = emptyList(),
        val pendingDelete: PendingDelete? = null,
        /** A file that is not PresetCam's: the system's own delete dialog has to be shown. */
        val consent: Pair<GalleryItem, IntentSender>? = null,
        val saving: Boolean = false,
        val message: String? = null,
        /** The copy just saved, so the viewer can jump to it. */
        val savedCopy: Uri? = null,
        /** A heart on a file that is not PresetCam's: the system asks first. */
        val favouriteConsent: FavouriteConsent? = null,
    )

    data class FavouriteConsent(val uri: Uri, val on: Boolean, val request: IntentSender)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val items = library.loadOwn()
            val hidden = _state.value.pendingDelete?.item?.id
            _state.update { s -> s.copy(items = items.filter { it.id != hidden }, loading = false) }
        }
    }

    /** Photos from the system picker; ids are negative so they never clash with MediaStore's. */
    fun showPicked(uris: List<Uri>) {
        val now = System.currentTimeMillis()
        _state.update { s ->
            s.copy(picked = uris.mapIndexed { i, uri -> GalleryItem(-1L - i, uri, false, now, null, 0, 0, 0L) })
        }
    }

    fun delete(item: GalleryItem) {
        if (item.id < 0) {
            _state.update { it.copy(message = "Delete this photo from the phone's gallery") }
            return
        }
        finishDelete()
        viewModelScope.launch {
            when (val outcome = library.trash(item.uri)) {
                TrashOutcome.Trashed -> hide(item, deferred = false)
                TrashOutcome.Deferred -> hide(item, deferred = true)
                is TrashOutcome.NeedsConsent -> _state.update { it.copy(consent = item to outcome.request) }
                is TrashOutcome.Failed -> _state.update { it.copy(message = "Not deleted: ${outcome.reason}") }
            }
        }
    }

    private fun hide(item: GalleryItem, deferred: Boolean) {
        library.forget(item.uri)
        _state.update { s ->
            val index = s.items.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
            s.copy(items = s.items.filter { it.id != item.id }, pendingDelete = PendingDelete(item, index, deferred))
        }
    }

    /** The system dialog's answer; a consented trash is final from here (it is in the phone's trash). */
    fun onConsentResult(granted: Boolean) {
        val item = _state.value.consent?.first
        _state.update { it.copy(consent = null) }
        if (granted && item != null) {
            library.forget(item.uri)
            _state.update { s -> s.copy(items = s.items.filter { it.id != item.id }, message = "Moved to the phone's trash") }
        }
    }

    fun undoDelete() {
        val pending = _state.value.pendingDelete ?: return
        _state.update { it.copy(pendingDelete = null) }
        viewModelScope.launch {
            val back = library.restore(pending.item.uri)
            if (back) {
                _state.update { s ->
                    val list = s.items.toMutableList()
                    list.add(pending.index.coerceIn(0, list.size), pending.item)
                    s.copy(items = list)
                }
            } else {
                _state.update { it.copy(message = "Could not undo; the photo is in the phone's trash") }
            }
        }
    }

    /** The Undo window closed: on Android 10 the file is deleted now; on 11+ it stays in the trash. */
    fun finishDelete() {
        val pending = _state.value.pendingDelete ?: return
        _state.update { it.copy(pendingDelete = null) }
        if (pending.deferred) viewModelScope.launch { library.deleteNow(pending.item.uri) }
    }

    fun messageShown() = _state.update { it.copy(message = null, savedCopy = null) }

    /** The viewer's heart: adds the photo to the phone's Favourites or takes it out. */
    fun toggleFavourite(item: GalleryItem) {
        val on = !item.favourite
        viewModelScope.launch {
            when (val outcome = library.setFavourite(item.uri, on)) {
                FavouriteOutcome.Done -> markFavourite(item.uri, on)
                is FavouriteOutcome.NeedsConsent -> _state.update { it.copy(favouriteConsent = FavouriteConsent(item.uri, on, outcome.request)) }
                is FavouriteOutcome.Failed -> _state.update { it.copy(message = "Not changed: ${outcome.reason}") }
            }
        }
    }

    /** The system dialog's answer for a file that is not PresetCam's. */
    fun onFavouriteConsent(granted: Boolean) {
        val asked = _state.value.favouriteConsent ?: return
        _state.update { it.copy(favouriteConsent = null) }
        if (granted) markFavourite(asked.uri, asked.on)
    }

    private fun markFavourite(uri: Uri, on: Boolean) = _state.update { s ->
        val mark = { item: GalleryItem -> if (item.uri == uri) item.copy(favourite = on) else item }
        s.copy(items = s.items.map(mark), picked = s.picked.map(mark))
    }

    /** The look and strength last swiped on [uri], so the looks view opens where it was left. */
    suspend fun rememberedLook(uri: Uri): Pair<Look?, Float> {
        val doc = runCatching { edits.load(uri) }.getOrNull() ?: return null to 1f
        return doc.look to doc.lookStrength
    }

    fun rememberLook(uri: Uri, look: Look?, strength: Float) {
        viewModelScope.launch {
            runCatching {
                val doc = edits.load(uri) ?: PhotoDocument()
                edits.save(uri, doc.withLook(look?.takeIf { it != Look.NONE }, strength))
            }.onFailure { diagnostics.warn(TAG, "Look not remembered: ${it.message.orEmpty()}") }
        }
    }

    /** Saves [look] at [strength] on [uri] as a new photo; the original is not touched. */
    fun saveLookCopy(uri: Uri, look: Look, strength: Float) {
        if (_state.value.saving) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val label = LooksSwipeMath.lookLabel(look, strength)
            when (val outcome = saver.save(uri, look, LooksSwipeMath.clampIntensity(strength), label)) {
                is LookCopySaver.Outcome.Saved -> {
                    rememberLook(uri, look, strength)
                    val items = library.loadOwn()
                    _state.update { it.copy(saving = false, items = items, message = "Saved a copy with $label", savedCopy = outcome.uri) }
                }
                is LookCopySaver.Outcome.Failed ->
                    _state.update { it.copy(saving = false, message = "Copy not saved: ${outcome.reason}") }
            }
        }
    }

    override fun onCleared() {
        // Android 10: a delete still waiting for Undo is carried out, as the snackbar promised.
        val pending = _state.value.pendingDelete
        if (pending?.deferred == true) {
            kotlinx.coroutines.runBlocking { library.deleteNow(pending.item.uri) }
        }
        super.onCleared()
    }

    companion object {
        private const val TAG = "Gallery"

        fun factory(context: Context, diagnostics: DiagnosticsLog): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = context.applicationContext
                GalleryViewModel(MediaLibrary(app, diagnostics), LookCopySaver(app, diagnostics), EditStore(app), diagnostics)
            }
        }
    }
}
