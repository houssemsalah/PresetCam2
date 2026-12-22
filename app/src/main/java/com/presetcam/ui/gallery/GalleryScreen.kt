package com.presetcam.ui.gallery

import android.graphics.Bitmap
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
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // -1 = grid; otherwise the viewer's page. Kept across rotation.
    var viewerIndex by rememberSaveable { mutableStateOf(-1) }
    var source by rememberSaveable { mutableStateOf(ViewerSource.OWN) }
    var openedDirect by rememberSaveable { mutableStateOf(startUri != null) }
    var startHandled by rememberSaveable { mutableStateOf(startUri == null) }

    LaunchedEffect(Unit) { viewModel.refresh() }
    // From the camera's thumbnail: straight into the viewer on that photo, once the list is in.
    LaunchedEffect(startUri, state.loading, state.items) {
        if (startHandled || startUri == null || state.loading) return@LaunchedEffect
        val index = state.items.indexOfFirst { it.uri == startUri || it.uri.lastPathSegment == startUri.lastPathSegment }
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

    val list = if (source == ViewerSource.PICKED) state.picked else state.items
    val showViewer = viewerIndex >= 0 && list.isNotEmpty()

    // Delete with Undo: the photo is in the phone's trash until this bar goes. It lives here, over
    // both the viewer and the grid, because deleting the last photo closes the viewer.
    val deleteBar = remember { SnackbarHostState() }
    LaunchedEffect(state.pendingDelete) {
        val pending = state.pendingDelete ?: return@LaunchedEffect
        val result = deleteBar.showSnackbar(
            message = if (pending.item.isVideo) "Video deleted" else "Photo deleted",
            actionLabel = "Undo",
            withDismissAction = false,
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete() else viewModel.finishDelete()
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
                onClose = onClose,
            )
        }
    }
    SnackbarHost(deleteBar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 140.dp))
    }
}

/**
 * The grid as in the stock gallery: a large title that scrolls away under a small pinned bar,
 * square photos with hairline gaps in 4 columns (pinch to show 3 to 6), bold date headings, and
 * a heart on favourites.
 */
@Composable
private fun GalleryGrid(
    state: GalleryViewModel.UiState,
    library: MediaLibrary,
    onOpen: (Int) -> Unit,
    onPickMore: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val now = remember { System.currentTimeMillis() }
    val groups = remember(state.items) { GalleryDays.group(state.items.withIndex().toList(), { it.value.timeMillis }, now) }
    var columns by rememberSaveable { mutableIntStateOf(GalleryColumns.DEFAULT) }
    val gridState = rememberLazyGridState()
    // The small title shows in the pinned bar once the large one has scrolled away.
    val titleGone by remember { derivedStateOf { gridState.firstVisibleItemIndex > 0 } }
    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to the camera", tint = Color.White) }
            Box(Modifier.weight(1f)) {
                androidx.compose.animation.AnimatedVisibility(titleGone || state.items.isEmpty(), enter = fadeIn(), exit = fadeOut()) {
                    Text(TITLE, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            TextButton(onClick = onPickMore) {
                Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Text("  More photos", color = Color.White)
            }
        }
        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
            state.items.isEmpty() -> Column(
                Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("No PresetCam photos yet", color = Color.White, fontSize = 18.sp)
                Text(
                    "Photos you take with PresetCam show here. Use More photos to open others.",
                    color = CamColors.Secondary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
                TextButton(onClick = onPickMore, modifier = Modifier.padding(top = 12.dp)) { Text("More photos") }
            }
            else -> LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(columns),
                horizontalArrangement = Arrangement.spacedBy(GAP),
                verticalArrangement = Arrangement.spacedBy(GAP),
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
                            GalleryColumns.count(state.items.size, state.items.count { it.isVideo }),
                            color = CamColors.Secondary,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(top = 6.dp),
                        )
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
                        GridCell(library, entry.value) { onOpen(entry.index) }
                    }
                }
            }
        }
    }
}

@Composable
private fun GridCell(library: MediaLibrary, item: GalleryItem, onClick: () -> Unit) {
    val px = with(LocalDensity.current) { THUMB_DP.dp.roundToPx() }
    var thumb by remember(item.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.uri) { thumb = library.thumbnail(item.uri, px) }
    Box(
        Modifier
            .aspectRatio(1f)
            .background(CamColors.Card)
            .clickable(role = Role.Button, onClickLabel = "Open", onClick = onClick)
            .semantics { contentDescription = if (item.isVideo) "Video" else "Photo" },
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
private val LARGE_TITLE_HEIGHT = 200.dp
private val GAP = 1.5.dp

private fun duration(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

private const val THUMB_DP = 128
private const val MAX_PICKED = 50
