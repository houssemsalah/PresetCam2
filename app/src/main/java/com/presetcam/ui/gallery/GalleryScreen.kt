package com.presetcam.ui.gallery

import android.graphics.Bitmap
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.activity.result.IntentSenderRequest
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.presetcam.processing.DocumentScans
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.presetcam.ui.theme.CamColors
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    SnackbarHost(deleteBar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 140.dp))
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
    // The small title shows in the pinned bar once the large one has scrolled away.
    val titleGone by remember { derivedStateOf { gridState.firstVisibleItemIndex > 0 } }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selectMode) {
                IconButton(onClick = endSelect) { Icon(Icons.Filled.Close, "Cancel selection", tint = Color.White) }
                Text(
                    if (selected.isEmpty()) "Select items" else "${selected.size} selected",
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                val all = selected.size == shown.size && shown.isNotEmpty()
                TextButton(onClick = { selectedIds = if (all) emptyList() else shown.map { it.id } }) {
                    Text(if (all) "None" else "All", color = Color.White)
                }
            } else if (searching) {
                IconButton(onClick = closeSearch) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close search", tint = Color.White) }
                SearchField(query = state.query, onQuery = onQuery, modifier = Modifier.weight(1f))
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { onQuery("") }) { Icon(Icons.Filled.Close, "Clear search", tint = Color.White) }
                }
            } else {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to the camera", tint = Color.White) }
                Box(Modifier.weight(1f)) {
                    androidx.compose.animation.AnimatedVisibility(titleGone || state.items.isEmpty(), enter = fadeIn(), exit = fadeOut()) {
                        Text(TITLE, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (state.items.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            searching = true
                            onSearchOpened()
                        },
                        modifier = Modifier.semantics { this.testTag = "gallerySearch" },
                    ) { Icon(Icons.Outlined.Search, "Search photos", tint = Color.White) }
                    TextButton(onClick = { selectMode = true }) { Text("Select", color = Color.White) }
                }
                IconButton(onClick = onScan) {
                    Icon(Icons.Outlined.DocumentScanner, "Scan a document", tint = Color.White)
                }
                TextButton(onClick = onPickMore) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Text("  More photos", color = Color.White)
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
        if (!selectMode) {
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
            state.items.isNotEmpty() && shown.isEmpty() -> Column(
                Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("No results", color = Color.White, fontSize = 18.sp)
                Text(
                    if (state.indexing) "Still reading presets and places from your photos" else "Try a preset, a place, an album, a month or a year",
                    color = CamColors.Secondary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            state.items.isEmpty() -> Column(
                Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(if (state.scope == GalleryScope.Own) "No PresetCam photos yet" else "No photos here", color = Color.White, fontSize = 18.sp)
                Text(
                    "Photos you take with PresetCam show here. Use More photos to open others.",
                    color = CamColors.Secondary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
                if (!fullAccess) {
                    TextButton(onClick = askAccess, modifier = Modifier.padding(top = 12.dp)) { Text("Show older PresetCam photos") }
                }
                TextButton(onClick = onPickMore, modifier = Modifier.padding(top = 4.dp)) { Text("More photos") }
            }
            else -> LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(columns),
                horizontalArrangement = Arrangement.spacedBy(GAP),
                verticalArrangement = Arrangement.spacedBy(GAP),
                contentPadding = PaddingValues(bottom = if (selectMode) 110.dp else 24.dp),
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
                // The large One UI title, part of the scrolling content.
                item(key = "title", span = { GridItemSpan(maxLineSpan) }, contentType = "title") {
                    Column(
                        Modifier.fillMaxWidth().height(LARGE_TITLE_HEIGHT).padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(TITLE, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Normal, modifier = Modifier.semantics { heading() })
                        Text(
                            GalleryColumns.count(shown.size, shown.count { it.isVideo }),
                            color = CamColors.Secondary,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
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
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 16.dp, top = 18.dp, bottom = 8.dp).semantics { heading() },
                        )
                    }
                    items(entries, key = { it.value.uri.toString() }, contentType = { "photo" }) { entry ->
                        val id = entry.value.id
                        GridCell(
                            library = library,
                            item = entry.value,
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
    // One UI's selection bar: a floating pill with Share and Delete for everything chosen.
    androidx.compose.animation.AnimatedVisibility(
        selectMode && selected.isNotEmpty(),
        enter = fadeIn() + scaleIn(initialScale = 0.9f),
        exit = fadeOut() + scaleOut(targetScale = 0.9f),
        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp),
    ) {
        val chosen = shown.filter { it.id in selected }
        Row(
            Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .height(ACTION_PILL_HEIGHT)
                .clip(RoundedCornerShape(50))
                .background(CamColors.Pill)
                .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50)),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ViewerAction(Icons.Outlined.Share, "Share selected") { shareMany(context, chosen) }
            // Lightroom's batch paste: the edits copied in the editor, onto every photo chosen.
            if (pasteLabel != null && state.batch == null && chosen.any { !it.isVideo }) {
                ViewerAction(Icons.Outlined.ContentPaste, "Paste edits ($pasteLabel)") {
                    onPasteEdits(chosen)
                    endSelect()
                }
            }
            // Join two or more videos into one, in the order they were picked.
            if (chosen.count { it.isVideo } >= 2) {
                ViewerAction(Icons.Outlined.VideoLibrary, "Join videos") {
                    val videoIds = chosen.filter { it.isVideo }.map { it.id }.toSet()
                    onJoin(selectedIds.filter { it in videoIds })
                    endSelect()
                }
            }
            ViewerAction(Icons.Outlined.Delete, "Delete selected") {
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
                .clip(RoundedCornerShape(50))
                .background(CamColors.Pill)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
            Text(progress, color = Color.White, fontSize = 14.sp)
        }
    }
    SnackbarHost(batchBar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp))
    }
}

/** Why older photos may be missing, and the one tap that brings them in. */
@Composable
private fun AccessCard(onAllow: () -> Unit, onDismiss: () -> Unit) {
    Column(
        Modifier
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CamColors.Card)
            .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
    ) {
        Text("Show all your PresetCam photos", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "Photos and videos taken before PresetCam was reinstalled need access to show here.",
            color = CamColors.Secondary,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp, end = 10.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Not now", color = CamColors.Secondary) }
            TextButton(onClick = onAllow) { Text("Allow", color = CamColors.Accent, fontWeight = FontWeight.SemiBold) }
        }
    }
}

/** The search box's text field, white on the black bar, with its hint while empty. */
@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Box(modifier.padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) {
        if (query.isEmpty()) Text("Search presets, places, dates", color = CamColors.Secondary, fontSize = 17.sp)
        androidx.compose.foundation.text.BasicTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 17.sp),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
            modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { this.testTag = "gallerySearchField" },
        )
    }
}

/** Quick searches under the search box: Videos, Favourites, RAW, the towns and the presets used most. */
@Composable
private fun SuggestionRow(suggestions: List<String>, query: String, indexing: Boolean, onPick: (String) -> Unit) {
    val words = remember(query) { GallerySearch.words(query).toSet() }
    androidx.compose.foundation.lazy.LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        items(suggestions.size) { i ->
            val label = suggestions[i]
            val on = GallerySearch.fold(label) in words
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .border(1.dp, Color.White.copy(alpha = if (on) 0.9f else 0.3f), RoundedCornerShape(50))
                    .clickable(role = Role.Button, onClickLabel = "Search $label") { onPick(label) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(label, color = Color.White, fontSize = 14.sp)
            }
        }
        if (indexing) {
            item { CircularProgressIndicator(color = CamColors.Secondary, strokeWidth = 2.dp, modifier = Modifier.size(16.dp)) }
        }
    }
}

@Composable
private fun AlbumRow(scope: GalleryScope, albums: List<Pair<String, Int>>, onScope: (GalleryScope) -> Unit) {
    val choices = buildList {
        add(GalleryScope.Own to "PresetCam")
        add(GalleryScope.AllPhotos to "All photos")
        albums.filter { it.first != OwnPhotosQuery.PHOTO_FOLDER.substringAfterLast('/') }.forEach { (name, count) ->
            add(GalleryScope.Album(name) to "$name  $count")
        }
    }
    androidx.compose.foundation.lazy.LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        items(choices.size) { i ->
            val (choice, label) = choices[i]
            val on = choice == scope
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (on) Color.White else Color.White.copy(alpha = 0.12f))
                    .clickable(role = Role.Tab, onClickLabel = "Show $label") { onScope(choice) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(label, color = if (on) Color.Black else Color.White, fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun GridCell(
    library: MediaLibrary,
    item: GalleryItem,
    selecting: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val px = with(LocalDensity.current) { THUMB_DP.dp.roundToPx() }
    // Scrolling back shows cells from memory on their first frame instead of a blank tile.
    var thumb by remember(item.uri) { mutableStateOf(library.cachedThumbnail(item.uri, px)) }
    LaunchedEffect(item.uri) { if (thumb == null) thumb = library.thumbnail(item.uri, px) }
    // A chosen photo shrinks into a rounded tile, as in One UI.
    val inset by animateDpAsState(if (selected) 8.dp else 0.dp, label = "cell-inset")
    Box(
        Modifier
            .aspectRatio(1f)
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
                .clip(RoundedCornerShape(if (selected) 10.dp else 0.dp))
                .background(CamColors.Card),
        ) {
            val shown = thumb
            if (shown != null) {
                Image(remember(shown) { shown.asImageBitmap() }, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            if (item.isVideo) {
                Row(
                    Modifier.align(Alignment.TopEnd).padding(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.durationMs > 0) Text(duration(item.durationMs), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
            if (item.favourite) {
                Icon(
                    Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.align(Alignment.BottomStart).padding(5.dp).size(14.dp),
                )
            }
        }
        if (selecting) {
            Icon(
                if (selected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                contentDescription = null,
                tint = if (selected) CamColors.Accent else Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .size(22.dp)
                    .background(if (selected) Color.Black else Color.Black.copy(alpha = 0.25f), CircleShape),
            )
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
private val LARGE_TITLE_HEIGHT = 200.dp
private val GAP = 1.5.dp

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
