package com.presetcam.ui.gallery

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.core.content.ContextCompat
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.pointerInput
import androidx.activity.result.IntentSenderRequest
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.presetcam.processing.DocumentScans
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.presetcam.ui.theme.CamColors
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.presetcam.ui.halo.AccentButton
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import com.presetcam.ui.halo.GlassButton
import com.presetcam.ui.halo.HaloChip
import com.presetcam.ui.halo.HaloMessages
import com.presetcam.ui.halo.LightBackdrop
import com.presetcam.ui.halo.PageTop
import com.presetcam.ui.halo.PlainIconButton
import com.presetcam.ui.halo.SceneLight
import com.presetcam.ui.theme.CamShapes
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.LocalAccent
import com.presetcam.ui.theme.Motion
import com.presetcam.ui.theme.motionTween
import com.presetcam.ui.theme.rememberReduceMotion
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Which list the viewer pages through. */
private enum class ViewerSource { OWN, PICKED }

/**
 * PresetCam's own gallery (UX analysis §B7): a grid of the photos and videos it took, newest
 * first under date headers, with no storage permission; "More photos" opens the system photo
 * picker for anything else. A tap opens the [ViewerScreen] (swipe, Looks, Edit, Share, Delete).
 *
 * [startUri], when given (the camera's thumbnail), opens the viewer on that photo straight away,
 * and Back from there returns to the camera through [onClose]; [onOpenEditor] opens the editor.
 */
@Composable
fun GalleryScreen(
    viewModel: GalleryViewModel,
    onOpenEditor: (Uri) -> Unit,
    onClose: () -> Unit,
    startUri: Uri? = null,
    presets: List<com.presetcam.domain.CameraPreset> = emptyList(),
    onUsePreset: ((String) -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val copied by viewModel.copiedEdits.collectAsStateWithLifecycle()
    // -1 = grid; otherwise the viewer's page. Kept across rotation.
    var viewerIndex by rememberSaveable { mutableStateOf(-1) }
    var source by rememberSaveable { mutableStateOf(ViewerSource.OWN) }
    var openedDirect by rememberSaveable { mutableStateOf(startUri != null) }
    var startHandled by rememberSaveable { mutableStateOf(startUri == null) }

    LaunchedEffect(Unit) { viewModel.refresh() }
    // From the camera's thumbnail: straight into the viewer on that photo, once the list is in.
    LaunchedEffect(startUri, state.loading, state.shown) {
        if (startHandled || startUri == null || state.loading) return@LaunchedEffect
        val index = state.shown.indexOfFirst { it.uri == startUri || it.uri.lastPathSegment == startUri.lastPathSegment }
        if (index >= 0) {
            source = ViewerSource.OWN
            viewerIndex = index
        } else {
            // Not in PresetCam's folders (e.g. just picked): show it on its own.
            viewModel.showPicked(listOf(startUri))
            source = ViewerSource.PICKED
            viewerIndex = 0
        }
        startHandled = true
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PICKED)) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.showPicked(uris)
            source = ViewerSource.PICKED
            viewerIndex = 0
            openedDirect = false
        }
    }
    val pickMore = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val context = LocalContext.current
    val scanner = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.let(viewModel::scanned)
        }
    }
    val scan: () -> Unit = {
        val activity = context.scanActivity()
        if (activity == null) {
            viewModel.scanFailed()
        } else {
            GmsDocumentScanning.getClient(DocumentScans.options())
                .getStartScanIntent(activity)
                .addOnSuccessListener { sender -> scanner.launch(IntentSenderRequest.Builder(sender).build()) }
                .addOnFailureListener { viewModel.scanFailed() }
        }
    }

    val list = if (source == ViewerSource.PICKED) state.picked else state.shown
    val showViewer = viewerIndex >= 0 && list.isNotEmpty()

    // Delete with Undo: the photo is in the phone's trash until this bar goes. It lives here, over
    // both the viewer and the grid, because deleting the last photo closes the viewer.
    val deleteBar = remember { SnackbarHostState() }
    LaunchedEffect(state.pendingDelete) {
        val pending = state.pendingDelete ?: return@LaunchedEffect
        val result = deleteBar.showSnackbar(
            message = when {
                pending.count > 1 -> "${pending.count} items deleted"
                pending.item.isVideo -> "Video deleted"
                else -> "Photo deleted"
            },
            actionLabel = "Undo",
            withDismissAction = false,
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete() else viewModel.finishDelete()
    }

    // Join videos: the chosen clips, in the order they were picked, open in the join screen.
    var joinIds by rememberSaveable { mutableStateOf<List<Long>?>(null) }
    val joinScope = rememberCoroutineScope()
    joinIds?.let { ids ->
        val byId = state.items.associateBy { it.id }
        ClipJoinScreen(
            items = ids.mapNotNull { byId[it] },
            diagnostics = viewModel.diagnostics,
            onClose = { joinIds = null },
            onSaved = { _, summary ->
                joinIds = null
                viewModel.refresh()
                joinScope.launch { deleteBar.showSnackbar("Joined video saved: $summary") }
            },
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
    // §C6: the viewer grows out of the grid and shrinks back into it (a cheap fade and scale).
    AnimatedContent(
        targetState = showViewer,
        transitionSpec = {
            if (targetState) (fadeIn() + scaleIn(initialScale = 0.92f)) togetherWith fadeOut()
            else fadeIn() togetherWith (fadeOut() + scaleOut(targetScale = 0.92f))
        },
        label = "gallery-viewer",
    ) { viewer ->
        if (viewer) {
            ViewerScreen(
                viewModel = viewModel,
                items = list,
                startIndex = viewerIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0)),
                onOpenEditor = onOpenEditor,
                onBack = {
                    if (openedDirect) onClose() else viewerIndex = -1
                },
                onShowAll = {
                    openedDirect = false
                    viewerIndex = -1
                },
                onPageChanged = { viewerIndex = it },
                presets = presets,
                onUsePreset = onUsePreset,
            )
        } else {
            GalleryGrid(
                state = state,
                library = viewModel.library,
                onOpen = { index ->
                    source = ViewerSource.OWN
                    openedDirect = false
                    viewerIndex = index
                },
                onPickMore = pickMore,
                onScan = scan,
                onClose = onClose,
                onDelete = viewModel::deleteMany,
                onAccessChanged = viewModel::refresh,
                onScope = viewModel::selectScope,
                pasteLabel = copied?.label,
                onPasteEdits = viewModel::pasteEdits,
                onBatchMessageShown = viewModel::batchMessageShown,
                onJoin = { ids -> joinIds = ids },
                onQuery = viewModel::setQuery,
                onSearchOpened = viewModel::indexPresets,
            )
        }
    }
    HaloMessages(deleteBar, Modifier.align(Alignment.BottomCenter), bottom = 190.dp)
    }
}

/**
 * The grid as in the stock gallery: a large title that scrolls away under a small pinned bar,
 * square photos with hairline gaps in 4 columns (pinch to show 3 to 6), bold date headings, and
 * a heart on favourites. A long press starts selecting (tap to add or remove, All, then Share or
 * Delete from the bar at the bottom), as in One UI's Gallery.
 */
@Composable
private fun GalleryGrid(
    state: GalleryViewModel.UiState,
    library: MediaLibrary,
    onOpen: (Int) -> Unit,
    onPickMore: () -> Unit,
    onScan: () -> Unit,
    onClose: () -> Unit,
    onDelete: (List<GalleryItem>) -> Unit,
    onAccessChanged: () -> Unit,
    onScope: (GalleryScope) -> Unit,
    pasteLabel: String?,
    onPasteEdits: (List<GalleryItem>) -> Unit,
    onBatchMessageShown: () -> Unit,
    onJoin: (List<Long>) -> Unit,
    onQuery: (String) -> Unit,
    onSearchOpened: () -> Unit,
) {
    val context = LocalContext.current
    // The search box, as in the stock gallery: open from the magnifier, closed with Back.
    var searching by rememberSaveable { mutableStateOf(state.query.isNotEmpty()) }
    val closeSearch = {
        searching = false
        onQuery("")
    }
    val shown = state.shown
    var selectMode by rememberSaveable { mutableStateOf(false) }
    val batchBar = remember { SnackbarHostState() }
    LaunchedEffect(state.batchMessage) {
        val text = state.batchMessage ?: return@LaunchedEffect
        onBatchMessageShown()
        batchBar.showSnackbar(text, duration = SnackbarDuration.Long)
    }
    var selectedIds by rememberSaveable { mutableStateOf(listOf<Long>()) }
    val selected = remember(selectedIds) { selectedIds.toSet() }
    // A photo deleted or gone from the list leaves the selection too.
    LaunchedEffect(state.items) {
        val present = state.items.mapTo(HashSet()) { it.id }
        if (selectedIds.any { it !in present }) selectedIds = selectedIds.filter { it in present }
    }
    val endSelect = {
        selectMode = false
        selectedIds = emptyList()
    }
    BackHandler { if (selectMode) endSelect() else if (searching) closeSearch() else onClose() }

    // Older photos (before a reinstall) need read access; asked only when the user taps Allow.
    val sdk = Build.VERSION.SDK_INT
    val checkAccess = { GalleryAccess.hasFullAccess(sdk) { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED } }
    var fullAccess by remember { mutableStateOf(checkAccess()) }
    var accessDismissed by rememberSaveable { mutableStateOf(false) }
    val accessLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        fullAccess = checkAccess()
        onAccessChanged()
    }
    val askAccess = { accessLauncher.launch(GalleryAccess.permissions(sdk)) }
    val showAccess = !fullAccess && !accessDismissed && !selectMode

    val now = remember { System.currentTimeMillis() }
    val groups = remember(shown) { GalleryDays.group(shown.withIndex().toList(), { it.value.timeMillis }, now) }
    var columns by rememberSaveable { mutableIntStateOf(GalleryColumns.DEFAULT) }
    val gridState = rememberLazyGridState()
    var menu by remember { mutableStateOf(false) }
    val title = when (val s = state.scope) {
        GalleryScope.Own -> TITLE
        GalleryScope.AllPhotos -> "All photos"
        is GalleryScope.Album -> s.name
    }
    Box(Modifier.fillMaxSize()) {
    LightBackdrop(SceneLight.last, veil = CamColors.Scrim85)
    Column(Modifier.fillMaxSize()) {
        PageTop {
            if (selectMode) {
                GlassButton(Duo.X, "Cancel selection", turnWithPhone = false, onClick = endSelect)
                Text(
                    if (selected.isEmpty()) "Select items" else "${selected.size} selected",
                    style = HaloType.Head,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                val all = selected.size == shown.size && shown.isNotEmpty()
                HaloChip(if (all) "None" else "All", active = all) {
                    selectedIds = if (all) emptyList() else shown.map { it.id }
                }
            } else if (searching) {
                GlassButton(Duo.ArrowLeft, "Close search", turnWithPhone = false, onClick = closeSearch)
                SearchField(query = state.query, onQuery = onQuery, modifier = Modifier.weight(1f))
            } else {
                GlassButton(Duo.ArrowLeft, "Back to the camera", turnWithPhone = false, onClick = onClose)
                Text(
                    title,
                    style = HaloType.Title,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
                )
                if (state.items.isNotEmpty()) {
                    GlassButton(
                        Duo.MagnifyingGlass,
                        "Search photos",
                        Modifier.semantics { this.testTag = "gallerySearch" },
                        turnWithPhone = false,
                    ) {
                        searching = true
                        onSearchOpened()
                    }
                }
                Box {
                    GlassButton(Duo.DotsThreeVertical, "More options", turnWithPhone = false) { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (state.items.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Select") },
                                leadingIcon = { DuoIcon(Duo.Check, size = 20.dp) },
                                onClick = {
                                    menu = false
                                    selectMode = true
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Scan a document") },
                            leadingIcon = { DuoIcon(Duo.Scan, size = 20.dp) },
                            onClick = {
                                menu = false
                                onScan()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("More photos") },
                            leadingIcon = { DuoIcon(Duo.Images, size = 20.dp) },
                            onClick = {
                                menu = false
                                onPickMore()
                            },
                        )
                    }
                }
            }
        }
        // Albums, as in the stock gallery: PresetCam's photos, every photo, then the phone's folders.
        // Every photo and the folders need read access, asked for on the first tap.
        if (searching && !selectMode) {
            SuggestionRow(
                suggestions = state.suggestions,
                query = state.query,
                indexing = state.indexing,
                onPick = { word ->
                    val words = GallerySearch.words(state.query)
                    onQuery(if (GallerySearch.fold(word) in words) state.query else (state.query.trim() + " " + word).trim())
                },
            )
        }
        if (!selectMode && !searching) {
            AlbumRow(
                scope = state.scope,
                albums = if (fullAccess) state.albums else emptyList(),
                onScope = { scope ->
                    if (scope == GalleryScope.Own || fullAccess) onScope(scope) else askAccess()
                },
            )
        }
        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
            state.items.isNotEmpty() && shown.isEmpty() -> EmptyNote(
                Duo.MagnifyingGlass,
                "No results",
                if (state.indexing) "Still reading presets and places from your photos" else "Try a preset, a place, an album, a month or a year",
            )
            state.items.isEmpty() -> EmptyNote(
                Duo.Images,
                if (state.scope == GalleryScope.Own) "No PresetCam photos yet" else "No photos here",
                "Photos you take with PresetCam show here. Use More photos to open others.",
            ) {
                if (!fullAccess) {
                    AccentButton("Show older PresetCam photos", Modifier.padding(top = 20.dp), onClick = askAccess)
                }
                HaloChip("More photos", active = false, modifier = Modifier.padding(top = 8.dp), icon = Duo.Images, onClick = onPickMore)
            }
            else -> LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(columns),
                horizontalArrangement = Arrangement.spacedBy(GAP),
                verticalArrangement = Arrangement.spacedBy(GAP),
                contentPadding = PaddingValues(start = SIDE, end = SIDE, bottom = if (selectMode) 120.dp else 32.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        // Two fingers apart or together change the column count; one finger still scrolls.
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var zoom = 1f
                            do {
                                val event = awaitPointerEvent()
                                if (event.changes.count { it.pressed } >= 2) {
                                    zoom *= event.calculateZoom()
                                    val next = GalleryColumns.afterPinch(columns, zoom)
                                    if (next != columns) {
                                        columns = next
                                        zoom = 1f
                                    }
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    },
            ) {
                // How many photos and videos are shown, under the title.
                item(key = "count", span = { GridItemSpan(maxLineSpan) }, contentType = "count") {
                    Text(
                        GalleryColumns.count(shown.size, shown.count { it.isVideo }),
                        style = HaloType.Small,
                        color = CamColors.TextSoft,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp),
                    )
                }
                if (showAccess) {
                    item(key = "access", span = { GridItemSpan(maxLineSpan) }, contentType = "access") {
                        AccessCard(onAllow = askAccess, onDismiss = { accessDismissed = true })
                    }
                }
                groups.forEach { (header, entries) ->
                    item(key = "h-$header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                        Text(
                            header,
                            style = HaloType.Head,
                            color = Color.White,
                            modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
                        )
                    }
                    items(entries, key = { it.value.uri.toString() }, contentType = { "photo" }) { entry ->
                        val id = entry.value.id
                        GridCell(
                            library = library,
                            item = entry.value,
                            corner = GalleryColumns.corner(columns),
                            selecting = selectMode,
                            selected = id in selected,
                            onClick = {
                                if (selectMode) selectedIds = if (id in selected) selectedIds - id else selectedIds + id
                                else onOpen(entry.index)
                            },
                            onLongClick = {
                                if (!selectMode) selectMode = true
                                if (id !in selected) selectedIds = selectedIds + id
                            },
                        )
                    }
                }
            }
        }
    }
    // The selection bar: a floating glass pill with what can be done to everything chosen.
    androidx.compose.animation.AnimatedVisibility(
        selectMode && selected.isNotEmpty(),
        enter = fadeIn() + scaleIn(initialScale = 0.9f),
        exit = fadeOut() + scaleOut(targetScale = 0.9f),
        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp),
    ) {
        val chosen = shown.filter { it.id in selected }
        Row(
            Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .height(ACTION_PILL_HEIGHT)
                .clip(RoundedCornerShape(36.dp))
                .background(CamColors.Glass)
                .border(1.dp, CamColors.GlassLine, RoundedCornerShape(36.dp)),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillAction(Duo.Export, "Share", "Share selected") { shareMany(context, chosen) }
            // Lightroom's batch paste: the edits copied in the editor, onto every photo chosen.
            if (pasteLabel != null && state.batch == null && chosen.any { !it.isVideo }) {
                PillAction(Duo.ClipboardText, "Paste edits", "Paste edits ($pasteLabel)") {
                    onPasteEdits(chosen)
                    endSelect()
                }
            }
            // Join two or more videos into one, in the order they were picked.
            if (chosen.count { it.isVideo } >= 2) {
                PillAction(Duo.FilmStrip, "Join", "Join videos") {
                    val videoIds = chosen.filter { it.isVideo }.map { it.id }.toSet()
                    onJoin(selectedIds.filter { it in videoIds })
                    endSelect()
                }
            }
            PillAction(Duo.Trash, "Delete", "Delete selected") {
                onDelete(chosen)
                endSelect()
            }
        }
    }
    state.batch?.let { progress ->
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
                .clip(CircleShape)
                .background(CamColors.Glass)
                .border(1.dp, CamColors.GlassLine, CircleShape)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
            Text(progress, style = HaloType.Body, color = Color.White)
        }
    }
    HaloMessages(batchBar, Modifier.align(Alignment.BottomCenter), bottom = 96.dp)
    }
}

/** What the page says when there is nothing to show: an icon, a line and a hint, centred. */
@Composable
private fun EmptyNote(icon: Duo, title: String, hint: String, actions: @Composable () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(CamColors.GlassLow), contentAlignment = Alignment.Center) {
            DuoIcon(icon, tint = CamColors.TextSoft, size = 32.dp)
        }
        Text(title, style = HaloType.Head, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
        Text(hint, style = HaloType.Body, color = CamColors.TextSoft, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        actions()
    }
}

/** Why older photos may be missing, and the one tap that brings them in. */
@Composable
private fun AccessCard(onAllow: () -> Unit, onDismiss: () -> Unit) {
    Column(
        Modifier
            .padding(vertical = 6.dp)
            .fillMaxWidth()
            .clip(CamShapes.Card)
            .background(CamColors.Glass)
            .border(1.dp, CamColors.GlassLine, CamShapes.Card)
            .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 12.dp),
    ) {
        Text("Show all your PresetCam photos", style = HaloType.Label, color = Color.White)
        Text(
            "Photos and videos taken before PresetCam was reinstalled need access to show here.",
            style = HaloType.Small,
            color = CamColors.TextSoft,
            modifier = Modifier.padding(top = 4.dp, end = 8.dp),
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Not now", style = HaloType.Label, color = CamColors.TextSoft) }
            AccentButton("Allow", height = 40.dp, side = 18.dp, onClick = onAllow)
        }
    }
}

/** The search box: a glass pill with the magnifier, the field and a clear button. */
@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(CamColors.Glass)
            .border(1.dp, CamColors.GlassLine, CircleShape)
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuoIcon(Duo.MagnifyingGlass, tint = CamColors.TextSoft, size = 20.dp)
        Box(Modifier.weight(1f).padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) Text("Presets, places, dates", style = HaloType.Body, color = CamColors.TextFaint, maxLines = 1)
            androidx.compose.foundation.text.BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = HaloType.Body.copy(color = Color.White),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(LocalAccent.current),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { this.testTag = "gallerySearchField" },
            )
        }
        if (query.isNotEmpty()) {
            PlainIconButton(Duo.X, "Clear search", iconSize = 20.dp) { onQuery("") }
        }
    }
}

/** Quick searches under the search box: Videos, Favourites, RAW, the towns and the presets used most. */
@Composable
private fun SuggestionRow(suggestions: List<String>, query: String, indexing: Boolean, onPick: (String) -> Unit) {
    val words = remember(query) { GallerySearch.words(query).toSet() }
    androidx.compose.foundation.lazy.LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = SIDE),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(suggestions.size) { i ->
            val label = suggestions[i]
            HaloChip(label, active = GallerySearch.fold(label) in words) { onPick(label) }
        }
        if (indexing) {
            item { CircularProgressIndicator(color = CamColors.TextSoft, strokeWidth = 2.dp, modifier = Modifier.size(16.dp)) }
        }
    }
}

@Composable
private fun AlbumRow(scope: GalleryScope, albums: List<Pair<String, Int>>, onScope: (GalleryScope) -> Unit) {
    val choices = buildList<Triple<GalleryScope, String, Duo?>> {
        add(Triple(GalleryScope.Own, "PresetCam", Duo.Camera))
        add(Triple(GalleryScope.AllPhotos, "All photos", Duo.Images))
        albums.filter { it.first != OwnPhotosQuery.PHOTO_FOLDER.substringAfterLast('/') }.forEach { (name, count) ->
            add(Triple(GalleryScope.Album(name), "$name · $count", null))
        }
    }
    androidx.compose.foundation.lazy.LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = SIDE),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(choices.size) { i ->
            val (choice, label, icon) = choices[i]
            HaloChip(label, active = choice == scope, icon = icon) { onScope(choice) }
        }
    }
}

@Composable
private fun GridCell(
    library: MediaLibrary,
    item: GalleryItem,
    corner: Dp,
    selecting: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val px = with(LocalDensity.current) { THUMB_DP.dp.roundToPx() }
    val accent = LocalAccent.current
    // Scrolling back shows cells from memory on their first frame instead of a blank tile.
    var thumb by remember(item.uri) { mutableStateOf(library.cachedThumbnail(item.uri, px)) }
    LaunchedEffect(item.uri) { if (thumb == null) thumb = library.thumbnail(item.uri, px) }
    // A chosen photo shrinks a little inside an accent ring, as in One UI.
    val calm = rememberReduceMotion()
    val inset by animateDpAsState(if (selected) 6.dp else 0.dp, motionTween(calm, Motion.SHORT_MS, Motion.EmphasizedDecelerate), label = "cell-inset")
    val shape = RoundedCornerShape(corner)
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(shape)
            .then(if (selected) Modifier.border(2.dp, accent, shape) else Modifier)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = if (selecting) "Select" else "Open",
                onLongClickLabel = "Select",
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .semantics {
                contentDescription = if (item.isVideo) "Video" else "Photo"
                if (selecting) this.selected = selected
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(inset)
                .clip(RoundedCornerShape((corner - inset).coerceAtLeast(4.dp)))
                .background(CamColors.Card),
        ) {
            val shown = thumb
            if (shown != null) {
                Image(remember(shown) { shown.asImageBitmap() }, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            if (item.isVideo) {
                Row(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(CamColors.Scrim60)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (item.durationMs > 0) Text(duration(item.durationMs), style = HaloType.Micro, color = Color.White)
                    DuoIcon(Duo.Play, tint = Color.White, size = 12.dp)
                }
            }
            if (item.favourite) {
                DuoIcon(Duo.Heart, Modifier.align(Alignment.BottomStart).padding(6.dp), tint = Color.White, accent = accent, size = 16.dp)
            }
        }
        if (selecting) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) accent else Color.Black.copy(alpha = 0.3f))
                    .border(1.5.dp, if (selected) accent else Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) DuoIcon(Duo.Check, tint = CamColors.OnAccent, size = 14.dp)
            }
        }
    }
}

/** Shares one or several photos and videos in one go. */
internal fun shareMany(context: Context, items: List<GalleryItem>) {
    if (items.isEmpty()) return
    val uris = ArrayList(items.map { it.uri })
    val type = when {
        items.none { it.isVideo } -> "image/*"
        items.all { it.isVideo } -> "video/*"
        else -> "*/*"
    }
    val send = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).setType(items[0].mimeType ?: type).putExtra(Intent.EXTRA_STREAM, uris[0])
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).setType(type).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    }
    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(Intent.createChooser(send, null))
    } catch (e: ActivityNotFoundException) {
        // Nothing to share with; the chooser itself is always there on a phone.
    }
}

/** The grid's column count: 4 by default, pinched between 3 and 6, and the count under the title. */
internal object GalleryColumns {
    const val DEFAULT = 4
    const val MIN = 3
    const val MAX = 6

    /** Fingers apart (zoom > 1.25) shows bigger photos (fewer columns); together (< 0.8) more. */
    fun afterPinch(columns: Int, zoom: Float): Int = when {
        zoom > 1.25f -> (columns - 1).coerceAtLeast(MIN)
        zoom < 0.8f -> (columns + 1).coerceAtMost(MAX)
        else -> columns
    }

    /** Rounder cells while they are big, tighter when many share a row. */
    fun corner(columns: Int): Dp = when {
        columns <= 3 -> 16.dp
        columns == 4 -> 12.dp
        else -> 8.dp
    }

    fun count(total: Int, videos: Int): String {
        val photos = total - videos
        return listOfNotNull(
            photos.takeIf { it > 0 }?.let { if (it == 1) "1 photo" else "$it photos" },
            videos.takeIf { it > 0 }?.let { if (it == 1) "1 video" else "$it videos" },
        ).joinToString(", ")
    }
}

private const val TITLE = "PresetCam photos"
internal val ACTION_PILL_HEIGHT = 64.dp
private val GAP = 4.dp
private val SIDE = 12.dp

private fun duration(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

private const val THUMB_DP = 128
private const val MAX_PICKED = 50

private tailrec fun Context.scanActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.scanActivity()
    else -> null
}
