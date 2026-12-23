package com.presetcam.ui.gallery

import android.content.Context
import android.content.IntentSender
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.presetcam.PresetCamApp
import com.presetcam.data.EditClipboardStore
import com.presetcam.processing.DocumentScans
import com.presetcam.data.EditStore
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.Look
import com.presetcam.domain.develop.CopiedEdits
import com.presetcam.domain.develop.PhotoDocument
import com.presetcam.processing.BatchEditor
import com.presetcam.processing.LookCopySaver
import kotlinx.coroutines.CoroutineScope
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
    val diagnostics: DiagnosticsLog,
    private val batch: BatchEditor,
    private val clipboard: EditClipboardStore,
    private val saveScan: suspend (GmsDocumentScanningResult) -> DocumentScans.Saved,
    /** Work that must finish after this screen is gone (a delete the snackbar promised). */
    private val outlives: CoroutineScope,
) : ViewModel() {

    /** The edits last copied in the editor, which the selection bar can paste onto several photos. */
    val copiedEdits: StateFlow<CopiedEdits?> = clipboard.copied

    /** A delete waiting for its Undo window to close: each item with the place it had in the list. */
    data class PendingDelete(val entries: List<Pair<GalleryItem, Int>>, val deferred: Boolean) {
        val item: GalleryItem get() = entries.first().first
        val count: Int get() = entries.size
    }

    data class UiState(
        val items: List<GalleryItem> = emptyList(),
        val loading: Boolean = true,
        /** Photos chosen with "More photos"; shown in the viewer, never deleted from here. */
        val picked: List<GalleryItem> = emptyList(),
        val pendingDelete: PendingDelete? = null,
        /** Files that are not PresetCam's: the system's own delete dialog has to be shown. */
        val consent: Pair<List<GalleryItem>, IntentSender>? = null,
        val saving: Boolean = false,
        val message: String? = null,
        /** The copy just saved, so the viewer can jump to it. */
        val savedCopy: Uri? = null,
        /** A heart on a file that is not PresetCam's: the system asks first. */
        val favouriteConsent: FavouriteConsent? = null,
        /** Which photos the grid lists: PresetCam's (the default), all, or one album. */
        val scope: GalleryScope = GalleryScope.Own,
        /** The phone's albums with their counts; empty without read access. */
        val albums: List<Pair<String, Int>> = emptyList(),
        /** "Pasting edits 2 of 5" while a batch paste runs. */
        val batch: String? = null,
        /** How the last batch paste went, shown once over the grid. */
        val batchMessage: String? = null,
        /** The search box's text; blank shows everything in [scope]. */
        val query: String = "",
        /** PresetCam preset of each photo read so far, by item id, for searching by preset. */
        val presets: Map<Long, String> = emptyMap(),
        /** Where each photo read so far was taken, by item id, for searching by place. */
        val places: Map<Long, String> = emptyMap(),
        /** True while presets and places are still being read from the photos. */
        val indexing: Boolean = false,
        /** When the list was loaded, for "today" and "yesterday" in the search. */
        val loadedAt: Long = System.currentTimeMillis(),
    ) {
        /** What the grid and the viewer show: [items] narrowed by [query]. */
        val shown: List<GalleryItem> by lazy { GallerySearch.filter(items, query, presets, loadedAt, places = places) }

        /** Quick searches for the chips under the search box. */
        val suggestions: List<String> by lazy { GallerySearch.suggestions(items, presets, places = places) }
    }

    data class FavouriteConsent(val uri: Uri, val on: Boolean, val request: IntentSender)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            // A photo can be rewritten after capture (its look applied); decode it fresh next time.
            library.forgetScreens()
            val scope = _state.value.scope
            val items = library.loadOwn(scope = scope)
            val albums = library.albums()
            // A newer choice of album wins over this load.
            if (_state.value.scope != scope) return@launch
            _state.update { it.copy(albums = albums) }
            val hidden = _state.value.pendingDelete?.entries.orEmpty().map { it.first.id }.toSet()
            _state.update { s -> s.copy(items = items.filter { it.id !in hidden }, loading = false, loadedAt = System.currentTimeMillis()) }
            // A search already open keeps finding new photos by preset.
            if (_state.value.query.isNotBlank()) indexPresets()
        }
    }

    /** The search box changed; the grid narrows as you type. */
    fun setQuery(query: String) = _state.update { it.copy(query = query) }

    private var indexJob: kotlinx.coroutines.Job? = null

    /** Photos whose preset and place were already read in this session. */
    private val indexed = HashSet<Long>()

    /**
     * Reads the preset and the place of every photo in the list that hasn't been read yet, so
     * the search can find photos by preset and by town. Started when the search opens, not
     * before: it opens every photo.
     */
    fun indexPresets() {
        if (indexJob?.isActive == true) return
        indexJob = viewModelScope.launch {
            val todo = _state.value.items.filter { !it.isVideo && it.id !in indexed }
            if (todo.isEmpty()) return@launch
            _state.update { it.copy(indexing = true) }
            val presets = HashMap<Long, String>()
            val places = HashMap<Long, String>()
            todo.forEachIndexed { index, item ->
                library.presetName(item)?.let { presets[item.id] = it }
                library.placeName(item)?.let { places[item.id] = it }
                indexed += item.id
                if ((index + 1) % INDEX_BATCH == 0 || index == todo.lastIndex) {
                    val presetBatch = HashMap(presets)
                    val placeBatch = HashMap(places)
                    presets.clear()
                    places.clear()
                    _state.update { it.copy(presets = it.presets + presetBatch, places = it.places + placeBatch) }
                }
            }
            _state.update { it.copy(indexing = false) }
        }
    }

    /** Lists PresetCam's photos, every photo, or one album (the last two need read access). */
    fun selectScope(scope: GalleryScope) {
        if (scope == _state.value.scope) return
        _state.update { it.copy(scope = scope, loading = true) }
        refresh()
    }

    /** Photos from the system picker; ids are negative so they never clash with MediaStore's. */
    fun showPicked(uris: List<Uri>) {
        val now = System.currentTimeMillis()
        _state.update { s ->
            s.copy(picked = uris.mapIndexed { i, uri -> GalleryItem(-1L - i, uri, false, now, null, 0, 0, 0L) })
        }
    }

    fun delete(item: GalleryItem) = deleteMany(listOf(item))

    /**
     * Moves [chosen] to the phone's trash with one Undo for all of them. Photos from the picker
     * are left alone; files that are not PresetCam's are asked about in one system dialog.
     */
    fun deleteMany(chosen: List<GalleryItem>) {
        val own = chosen.filter { it.id >= 0 }
        if (own.isEmpty()) {
            _state.update { it.copy(message = "Delete this photo from the phone's gallery") }
            return
        }
        finishDelete()
        viewModelScope.launch {
            val gone = ArrayList<GalleryItem>()
            val ask = ArrayList<GalleryItem>()
            var deferred = false
            var failure: String? = null
            for (item in own) {
                when (val outcome = library.trash(item.uri)) {
                    TrashOutcome.Trashed -> gone += item
                    TrashOutcome.Deferred -> { gone += item; deferred = true }
                    is TrashOutcome.NeedsConsent -> ask += item
                    is TrashOutcome.Failed -> failure = outcome.reason
                }
            }
            if (gone.isNotEmpty()) hide(gone, deferred)
            if (ask.isNotEmpty()) {
                val request = library.trashRequest(ask.map { it.uri })
                if (request != null) _state.update { it.copy(consent = ask to request) }
                else _state.update { it.copy(message = "Not deleted: the phone did not allow it") }
            }
            if (gone.isEmpty() && ask.isEmpty() && failure != null) _state.update { it.copy(message = "Not deleted: $failure") }
        }
    }

    private fun hide(items: List<GalleryItem>, deferred: Boolean) {
        items.forEach { library.forget(it.uri) }
        val ids = items.map { it.id }.toSet()
        _state.update { s ->
            val entries = items.map { item -> item to s.items.indexOfFirst { it.id == item.id }.coerceAtLeast(0) }.sortedBy { it.second }
            s.copy(items = s.items.filter { it.id !in ids }, pendingDelete = PendingDelete(entries, deferred))
        }
    }

    /** The system dialog's answer; a consented trash is final from here (it is in the phone's trash). */
    fun onConsentResult(granted: Boolean) {
        val asked = _state.value.consent?.first.orEmpty()
        _state.update { it.copy(consent = null) }
        if (granted && asked.isNotEmpty()) {
            asked.forEach { library.forget(it.uri) }
            val ids = asked.map { it.id }.toSet()
            _state.update { s -> s.copy(items = s.items.filter { it.id !in ids }, message = "Moved to the phone's trash") }
        }
    }

    fun undoDelete() {
        val pending = _state.value.pendingDelete ?: return
        _state.update { it.copy(pendingDelete = null) }
        viewModelScope.launch {
            val back = pending.entries.filter { (item, _) -> library.restore(item.uri) }
            if (back.isNotEmpty()) {
                _state.update { s ->
                    val list = s.items.toMutableList()
                    // Lowest place first, so each item lands where it was.
                    back.forEach { (item, index) -> list.add(index.coerceIn(0, list.size), item) }
                    s.copy(items = list)
                }
            }
            if (back.size < pending.count) {
                _state.update { it.copy(message = "Could not undo every delete; the rest is in the phone's trash") }
            }
        }
    }

    /** The Undo window closed: on Android 10 the files are deleted now; on 11+ they stay in the trash. */
    fun finishDelete() {
        val pending = _state.value.pendingDelete ?: return
        _state.update { it.copy(pendingDelete = null) }
        if (pending.deferred) viewModelScope.launch { pending.entries.forEach { library.deleteNow(it.first.uri) } }
    }

    /** Pastes the copied edits onto every photo in [chosen] (videos are left out), one after another. */
    fun pasteEdits(chosen: List<GalleryItem>) {
        val copied = clipboard.copied.value ?: return
        if (_state.value.batch != null) return
        val photos = chosen.filter { !it.isVideo }
        if (photos.isEmpty()) {
            _state.update { it.copy(batchMessage = "Edits paste onto photos, not videos") }
            return
        }
        _state.update { it.copy(batch = "Pasting edits 1 of ${photos.size}") }
        viewModelScope.launch {
            val outcome = batch.paste(photos.map { it.uri }, copied) { done, total ->
                _state.update { it.copy(batch = "Pasting edits ${(done + 1).coerceAtMost(total)} of $total") }
            }
            _state.update { it.copy(batch = null, batchMessage = outcome.message) }
            refresh()
        }
    }

    /** Keeps the pages and PDF from the document scanner, then shows them in the grid. */
    fun scanned(result: GmsDocumentScanningResult) {
        viewModelScope.launch {
            val saved = runCatching { saveScan(result) }
                .onFailure { diagnostics.warn(TAG, "Scan not saved: ${it.message.orEmpty()}") }
                .getOrDefault(DocumentScans.Saved(0, false))
            _state.update { it.copy(batchMessage = saved.message) }
            refresh()
        }
    }

    fun scanFailed() = _state.update { it.copy(batchMessage = "The document scanner isn't available on this phone right now") }

    fun batchMessageShown() = _state.update { it.copy(batchMessage = null) }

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
                    val items = library.loadOwn(scope = _state.value.scope)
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
            // Not runBlocking: onCleared runs on the main thread, and each delete is a disk write.
            outlives.launch { pending.entries.forEach { library.deleteNow(it.first.uri) } }
        }
        super.onCleared()
    }

    companion object {
        private const val TAG = "Gallery"

        /** Presets found are shown every this many photos read, so results fill in as it goes. */
        private const val INDEX_BATCH = 40

        fun factory(context: Context, diagnostics: DiagnosticsLog): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = context.applicationContext
                GalleryViewModel(
                    MediaLibrary(app, diagnostics),
                    LookCopySaver(app, diagnostics),
                    EditStore(app),
                    diagnostics,
                    BatchEditor(app, diagnostics),
                    EditClipboardStore.get(app),
                    { result -> DocumentScans.save(app, result) },
                    (app as PresetCamApp).container.appScope,
                )
            }
        }
    }
}
