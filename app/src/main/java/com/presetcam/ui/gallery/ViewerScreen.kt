package com.presetcam.ui.gallery

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.presetcam.ui.theme.CamColors
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.presetcam.domain.Look
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/**
 * The full-screen viewer (UX analysis §B7): swipe between photos, and for each one Looks (swipe
 * between looks, §B8), Edit, Share, Delete with Undo, and Open in phone gallery.
 *
 * [items] is the list to page through (PresetCam's photos, or photos chosen in the picker);
 * [onBack] leaves the viewer; [onShowAll] opens the grid.
 */
@Composable
fun ViewerScreen(
    viewModel: GalleryViewModel,
    items: List<GalleryItem>,
    startIndex: Int,
    onOpenEditor: (Uri) -> Unit,
    onBack: () -> Unit,
    onShowAll: (() -> Unit)?,
    onPageChanged: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // The photo the looks view is on, held by address: saving a copy adds a photo to the list.
    var looksUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var looksStart by remember { mutableStateOf<Pair<Look?, Float>?>(null) }
    // The video open in the video editor (trim, speed, sound, rotate), as in Samsung Gallery.
    var videoEditFor by remember { mutableStateOf<GalleryItem?>(null) }

    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val pager = rememberPagerState(initialPage = startIndex.coerceIn(0, items.lastIndex)) { items.size }
    val page = pager.currentPage.coerceIn(0, items.lastIndex)
    val item = items[page]
    LaunchedEffect(page) { onPageChanged(page) }
    // Decode the photos either side ahead of the swipe, so the next one is sharp the moment it lands.
    LaunchedEffect(page, items) {
        for (next in listOf(page + 1, page - 1)) {
            val neighbour = items.getOrNull(next) ?: continue
            if (!neighbour.isVideo) viewModel.library.screenPhoto(neighbour.uri, SCREEN_EDGE)
        }
    }

    val consentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        viewModel.onConsentResult(result.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(state.consent) {
        state.consent?.let { (_, sender) -> consentLauncher.launch(IntentSenderRequest.Builder(sender).build()) }
    }
    // Delete with Undo is shown by GalleryScreen, above both the viewer and the grid: deleting
    // the last photo closes the viewer, and its Undo must not close with it.
    LaunchedEffect(state.message) {
        val text = state.message ?: return@LaunchedEffect
        viewModel.messageShown()
        snackbar.showSnackbar(text, duration = SnackbarDuration.Short)
    }

    val looksTarget = looksUri
    if (looksTarget != null) {
        val start = looksStart
        if (start == null) {
            LaunchedEffect(looksTarget) { looksStart = viewModel.rememberedLook(looksTarget) }
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
            }
        } else {
            Box(Modifier.fillMaxSize()) {
                LooksSwipeView(
                    uri = looksTarget,
                    library = viewModel.library,
                    initialLook = start.first,
                    initialIntensity = start.second,
                    saving = state.saving,
                    onSaveCopy = { look, k -> viewModel.saveLookCopy(looksTarget, look, k) },
                    onClose = { look, k ->
                        viewModel.rememberLook(looksTarget, look, k)
                        looksUri = null
                        looksStart = null
                    },
                )
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 140.dp))
            }
        }
        return
    }

    val videoTarget = videoEditFor
    if (videoTarget != null) {
        val name = remember(videoTarget.uri) { displayName(context, videoTarget) }
        VideoEditorScreen(
            item = videoTarget,
            name = name,
            diagnostics = viewModel.diagnostics,
            onClose = { videoEditFor = null },
            onSaved = { _, summary ->
                videoEditFor = null
                viewModel.refresh()
                scope.launch { snackbar.showSnackbar("New video saved: $summary", duration = SnackbarDuration.Short) }
            },
        )
        return
    }

    val favouriteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        viewModel.onFavouriteConsent(result.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(state.favouriteConsent) {
        state.favouriteConsent?.let { favouriteLauncher.launch(IntentSenderRequest.Builder(it.request).build()) }
    }

    BackHandler(onBack = onBack)
    // As in the stock gallery: a tap on the photo hides the bars (photo alone on black), another brings them back.
    var chrome by rememberSaveable { mutableStateOf(true) }
    // The photo whose Details sheet is open, as in One UI 9's Gallery (⋮ > Details).
    var detailsFor by remember { mutableStateOf<GalleryItem?>(null) }
    detailsFor?.let { PhotoDetailsSheet(it, onDismiss = { detailsFor = null }) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), key = { items[it].uri.toString() }, beyondViewportPageCount = 1) { index ->
            ViewerPage(viewModel.library, items[index], context, onTap = { chrome = !chrome })
        }

        AnimatedVisibility(chrome, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            // As in One UI 9's viewer: Back in a round button on the left, the rest in a pill on the right.
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(CamColors.Pill).border(0.5.dp, Color.White.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.timeMillis)),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text("${page + 1} of ${items.size}", color = CamColors.Secondary, fontSize = 12.sp)
                }
                Row(
                    Modifier
                        .height(52.dp)
                        .clip(RoundedCornerShape(50))
                        .background(CamColors.Pill)
                        .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onShowAll != null) {
                        IconButton(onClick = onShowAll) { Icon(Icons.Outlined.GridView, "All photos", tint = Color.White) }
                    }
                    // ⋮ holds what the stock gallery keeps there: open in the phone's own gallery.
                    Box {
                        var menu by remember { mutableStateOf(false) }
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More options", tint = Color.White) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Details") },
                                leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                                onClick = {
                                    menu = false
                                    detailsFor = item
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Open in phone's gallery") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
                                onClick = {
                                    menu = false
                                    if (!openExternally(context, item)) scope.launch { snackbar.showSnackbar("No app can open this file") }
                                },
                                modifier = Modifier.semantics { contentDescription = "Phone gallery" },
                            )
                        }
                    }
                }
            }
        }

        // One UI 9's viewer bottom: a strip of every photo to swipe through (the one shown is the
        // larger tile in the middle), then the actions in a floating pill, plain icons, no labels.
        AnimatedVisibility(chrome, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                    .navigationBarsPadding()
                    .padding(top = 12.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (items.size > 1) {
                    Filmstrip(
                        items = items,
                        library = viewModel.library,
                        page = page,
                        onSelect = { index, animate ->
                            scope.launch { if (animate) pager.animateScrollToPage(index) else pager.scrollToPage(index) }
                        },
                    )
                }
                Row(
                    Modifier
                        .padding(start = 24.dp, end = 24.dp, top = 12.dp)
                        .fillMaxWidth()
                        .height(ACTION_PILL_HEIGHT)
                        .clip(RoundedCornerShape(50))
                        .background(CamColors.Pill)
                        .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50)),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.id >= 0 && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                        ViewerAction(
                            if (item.favourite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            if (item.favourite) "Remove from favourites" else "Add to favourites",
                            tint = if (item.favourite) CamColors.Record else Color.White,
                        ) { viewModel.toggleFavourite(item) }
                    }
                    if (!item.isVideo) {
                        ViewerAction(Icons.Outlined.Edit, "Edit") { onOpenEditor(item.uri) }
                        ViewerAction(Icons.Outlined.AutoAwesome, "Looks") {
                            looksStart = null
                            looksUri = item.uri
                        }
                    }
                    if (item.isVideo) {
                        ViewerAction(Icons.Outlined.Edit, "Edit video") { videoEditFor = item }
                    }
                    ViewerAction(Icons.Outlined.Share, "Share") { share(context, item) }
                    if (item.id >= 0) ViewerAction(Icons.Outlined.Delete, "Delete") { viewModel.delete(item) }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 190.dp))
    }
}

@Composable
private fun ViewerPage(library: MediaLibrary, item: GalleryItem, context: Context, onTap: () -> Unit) {
    // The full photo if it was decoded ahead, else the grid's thumbnail as a stand-in while it decodes.
    var bitmap by remember(item.uri) {
        mutableStateOf(
            if (item.isVideo) library.cachedThumbnail(item.uri, VIDEO_POSTER_PX) ?: library.anyCachedThumbnail(item.uri)
            else library.cachedScreen(item.uri, SCREEN_EDGE) ?: library.anyCachedThumbnail(item.uri),
        )
    }
    var failed by remember(item.uri) { mutableStateOf(false) }
    LaunchedEffect(item.uri) {
        val decoded = if (item.isVideo) library.thumbnail(item.uri, VIDEO_POSTER_PX) else library.screenPhoto(item.uri, SCREEN_EDGE)
        if (decoded != null) bitmap = decoded
        failed = decoded == null && bitmap == null
    }
    // Pinch to zoom and double tap (2.5x on the tapped point, again to fit), as in the stock gallery.
    // At fit, one finger is left to the pager; zoomed in, it pans the photo instead.
    var scale by remember(item.uri) { mutableStateOf(1f) }
    var offset by remember(item.uri) { mutableStateOf(Offset.Zero) }
    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(item.uri) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { at ->
                        if (scale > 1.01f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = DOUBLE_TAP_ZOOM
                            val centre = Offset(size.width / 2f, size.height / 2f)
                            offset = ViewerZoom.clamp((centre - at) * (DOUBLE_TAP_ZOOM - 1f), DOUBLE_TAP_ZOOM, size.width.toFloat(), size.height.toFloat())
                        }
                    },
                )
            }
            .pointerInput(item.uri) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2 || scale > 1.01f) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            scale = (scale * zoom).coerceIn(1f, MAX_ZOOM)
                            offset = if (scale <= 1.01f) Offset.Zero else ViewerZoom.clamp(offset + pan, scale, size.width.toFloat(), size.height.toFloat())
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val shown = bitmap
        when {
            shown != null -> Image(
                bitmap = remember(shown) { shown.asImageBitmap() },
                contentDescription = if (item.isVideo) "Video" else "Photo",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
            )
            failed -> Text("This file can't be shown", color = Color.White)
            else -> CircularProgressIndicator(color = Color.White)
        }
        if (item.isVideo) {
            Box(
                Modifier
                    .size(72.dp)
                    .background(CamColors.RoundButton, CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Play video") { openExternally(context, item) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(40.dp))
            }
        }
    }
}

@Composable
internal fun ViewerAction(icon: ImageVector, label: String, tint: Color = Color.White, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
    }
}

/**
 * The strip of thumbnails under the photo, as in One UI's Gallery. Tapping a tile goes to that
 * photo; dragging the strip shows whichever photo is under its centre, and it snaps to a tile.
 * When the photo changes another way (swiping the photo), the strip follows it.
 */
@Composable
private fun Filmstrip(
    items: List<GalleryItem>,
    library: MediaLibrary,
    page: Int,
    onSelect: (index: Int, animate: Boolean) -> Unit,
) {
    val strip = rememberLazyListState(initialFirstVisibleItemIndex = page)
    val dragged by strip.interactionSource.collectIsDraggedAsState()
    // True from the moment the user drags the strip until it comes to rest.
    var scrubbing by remember { mutableStateOf(false) }
    LaunchedEffect(dragged) { if (dragged) scrubbing = true }
    LaunchedEffect(strip.isScrollInProgress) { if (!strip.isScrollInProgress) scrubbing = false }
    val slotPx = with(LocalDensity.current) { (STRIP_TILE + STRIP_GAP).toPx() }
    val latestItems by rememberUpdatedState(items)
    val latestSelect by rememberUpdatedState(onSelect)
    LaunchedEffect(strip) {
        snapshotFlow { FilmstripMath.centred(strip.firstVisibleItemIndex, strip.firstVisibleItemScrollOffset, slotPx) }
            .collect { centred -> if (scrubbing) latestSelect(centred.coerceIn(0, latestItems.lastIndex), false) }
    }
    LaunchedEffect(page) { if (!scrubbing) strip.animateScrollToItem(page.coerceIn(0, items.lastIndex)) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val side = ((maxWidth - STRIP_TILE) / 2).coerceAtLeast(0.dp)
        LazyRow(
            state = strip,
            contentPadding = PaddingValues(horizontal = side),
            horizontalArrangement = Arrangement.spacedBy(STRIP_GAP),
            flingBehavior = rememberSnapFlingBehavior(strip, SnapPosition.Center),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(STRIP_HEIGHT).semantics { contentDescription = "Photo strip" },
        ) {
            itemsIndexed(items, key = { _, it -> it.uri.toString() }, contentType = { _, _ -> "tile" }) { index, item ->
                StripTile(library, item, selected = index == page) { latestSelect(index, true) }
            }
        }
    }
}

@Composable
private fun StripTile(library: MediaLibrary, item: GalleryItem, selected: Boolean, onClick: () -> Unit) {
    val px = with(LocalDensity.current) { STRIP_HEIGHT.roundToPx() }
    var thumb by remember(item.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.uri) { thumb = library.thumbnail(item.uri, px) }
    val grow by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 500f), label = "tile")
    Box(
        Modifier
            .width(STRIP_TILE)
            .height(STRIP_HEIGHT * (0.78f + 0.22f * grow))
            .graphicsLayer {
                scaleX = 1f + 0.16f * grow
                alpha = 0.7f + 0.3f * grow
            }
            .clip(RoundedCornerShape(6.dp))
            .background(CamColors.Card)
            .clickable(role = Role.Button, onClickLabel = "Show", onClick = onClick)
            .semantics { contentDescription = if (item.isVideo) "Video" else "Photo"; this.selected = selected },
    ) {
        val shown = thumb
        if (shown != null) {
            Image(remember(shown) { shown.asImageBitmap() }, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (item.isVideo) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.align(Alignment.Center).size(16.dp))
        }
    }
}

/** Which strip tile sits under the centre: the first visible one, or the next once it is half past. */
internal object FilmstripMath {
    fun centred(firstIndex: Int, firstOffsetPx: Int, slotPx: Float): Int =
        if (slotPx > 0f && firstOffsetPx > slotPx / 2f) firstIndex + 1 else firstIndex
}

private val STRIP_TILE = 44.dp
private val STRIP_GAP = 6.dp
private val STRIP_HEIGHT = 58.dp

/** Keeps a zoomed photo covering the screen: it can pan only as far as its enlarged edges. */
internal object ViewerZoom {
    fun clamp(offset: Offset, scale: Float, width: Float, height: Float): Offset {
        if (scale <= 1f) return Offset.Zero
        val maxX = width * (scale - 1f) / 2f
        val maxY = height * (scale - 1f) / 2f
        return Offset(offset.x.coerceIn(-maxX, maxX) + 0f, offset.y.coerceIn(-maxY, maxY) + 0f) // + 0f turns -0f into 0f
    }
}

private const val DOUBLE_TAP_ZOOM = 2.5f
private const val MAX_ZOOM = 6f

private fun share(context: Context, item: GalleryItem) {
    val type = item.mimeType ?: context.contentResolver.getType(item.uri) ?: if (item.isVideo) "video/*" else "image/*"
    val send = Intent(Intent.ACTION_SEND)
        .setType(type)
        .putExtra(Intent.EXTRA_STREAM, item.uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(Intent.createChooser(send, null))
    } catch (e: ActivityNotFoundException) {
        // Nothing to share with; the chooser itself is always there on a phone.
    }
}

/** Opens [item] in the phone's own gallery or player. False when no app can. */
private fun openExternally(context: Context, item: GalleryItem): Boolean {
    val type = item.mimeType ?: context.contentResolver.getType(item.uri)
    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(item.uri, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}

private const val SCREEN_EDGE = 2048
private const val VIDEO_POSTER_PX = 1024

/** The file's own name ("VID_20261223.mp4"), or a name from its date when the phone doesn't say. */
private fun displayName(context: Context, item: GalleryItem): String {
    val fromStore = runCatching {
        context.contentResolver.query(item.uri, arrayOf(android.provider.MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
    return fromStore?.takeIf { it.isNotBlank() }
        ?: "Video " + java.text.SimpleDateFormat("yyyy-MM-dd HH.mm.ss", java.util.Locale.US).format(java.util.Date(item.timeMillis))
}
