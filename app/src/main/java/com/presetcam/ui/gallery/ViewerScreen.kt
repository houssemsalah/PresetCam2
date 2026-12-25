package com.presetcam.ui.gallery

import android.content.res.Configuration
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.presetcam.domain.CameraPreset
import com.presetcam.ui.halo.AccentButton
import com.presetcam.ui.halo.Ambience
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import com.presetcam.ui.halo.GlassButton
import com.presetcam.ui.halo.HaloMessages
import com.presetcam.ui.halo.PhotoFit
import com.presetcam.ui.halo.PresetStyles
import com.presetcam.ui.halo.rememberPhotoLight
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.LocalAccent
import com.presetcam.ui.theme.Motion
import com.presetcam.ui.theme.motionTween
import com.presetcam.ui.theme.rememberReduceMotion
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.presetcam.ui.share.ShareSheet
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.motionSpring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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

/**
 * The full-screen viewer (UX analysis §B7): swipe between photos, and for each one Looks (swipe
 * between looks, §B8), Edit, Share, Delete with Undo, and Open in phone gallery.
 *
 * [items] is the list to page through (PresetCam's photos, or photos chosen in the picker);
 * [onBack] leaves the viewer; [onShowAll] opens the grid. [presets] lets the card under a photo
 * offer "Use again" for the preset it was taken with; [onUsePreset] picks that preset (by id) and
 * goes back to the camera.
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
    presets: List<CameraPreset> = emptyList(),
    onUsePreset: ((String) -> Unit)? = null,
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
    var keyFrameFor by remember { mutableStateOf<MotionClip?>(null) }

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
                HaloMessages(snackbar, Modifier.align(Alignment.BottomCenter), bottom = 236.dp)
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

    val keyTarget = keyFrameFor
    if (keyTarget != null) {
        BackHandler { keyFrameFor = null }
        KeyFrameChooser(
            clip = keyTarget,
            onClose = { keyFrameFor = null },
            onSaved = {
                keyFrameFor = null
                viewModel.refresh()
                scope.launch { snackbar.showSnackbar("Saved as a new photo. The original is kept", duration = SnackbarDuration.Short) }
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
    // As in the stock gallery: a tap on the photo hides the bars (photo alone, full screen), another brings them back.
    var chrome by rememberSaveable { mutableStateOf(true) }
    // The photo whose Details sheet is open, as in One UI 9's Gallery (⋮ > Details).
    var detailsFor by remember { mutableStateOf<GalleryItem?>(null) }
    detailsFor?.let { PhotoDetailsSheet(it, onDismiss = { detailsFor = null }) }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val calm = rememberReduceMotion()
    // The page's soft light comes from the photo on show, as around the viewfinder.
    var lightSource by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.uri) { lightSource = viewModel.library.thumbnail(item.uri, LIGHT_PX) ?: lightSource }
    val light = rememberPhotoLight(lightSource)
    // Where the photo sits: under the top row and over the strip and actions; the whole screen
    // when the bars are hidden or the phone is on its side.
    val framed = chrome && !landscape
    val top by animateDpAsState(if (framed) TOP_AREA else 0.dp, motionTween(calm, Motion.MEDIUM_MS, Motion.EmphasizedDecelerate), label = "photo-top")
    val bottom by animateDpAsState(
        if (framed) (if (items.size > 1) BOTTOM_AREA else BOTTOM_AREA_ALONE) else 0.dp,
        motionTween(calm, Motion.MEDIUM_MS, Motion.EmphasizedDecelerate),
        label = "photo-bottom",
    )
    val side by animateDpAsState(if (framed) PHOTO_SIDE else 0.dp, motionTween(calm, Motion.MEDIUM_MS, Motion.EmphasizedDecelerate), label = "photo-side")
    val usable = remember(presets) { presets.associateBy { it.name } }
    Box(Modifier.fillMaxSize().background(CamColors.Ink)) {
        Ambience(light, opening = { Rect.Zero }, corner = 0.dp)
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), key = { items[it].uri.toString() }, beyondViewportPageCount = 1) { index ->
            ViewerPage(
                library = viewModel.library,
                item = items[index],
                context = context,
                framed = framed,
                place = PaddingValues(start = side, end = side, top = top, bottom = bottom),
                showCard = framed,
                usable = usable,
                onUsePreset = onUsePreset,
                onTap = { chrome = !chrome },
                onZoom = { chrome = false },
                active = index == pager.currentPage,
                onKeyFrame = { keyFrameFor = it },
                fullScreen = !chrome,
                onFullScreen = { chrome = !it },
            )
        }

        AnimatedVisibility(chrome, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            // V2 Plus: Back on the left, when and where in the middle, All photos and more on the right.
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(if (landscape) Modifier.background(Brush.verticalGradient(listOf(CamColors.Ink.copy(alpha = 0.55f), Color.Transparent))) else Modifier)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassButton(Duo.ArrowLeft, "Back", turnWithPhone = false, onClick = onBack)
                Column(Modifier.weight(1f).padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val now = remember(item.uri) { System.currentTimeMillis() }
                    Text(
                        GalleryDays.moment(item.timeMillis, now),
                        style = HaloType.Label,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text("${page + 1} of ${items.size}", style = HaloType.Small, color = CamColors.TextSoft, maxLines = 1)
                }
                if (onShowAll != null) {
                    GlassButton(Duo.GridFour, "All photos", turnWithPhone = false, onClick = onShowAll)
                    Spacer(Modifier.width(8.dp))
                }
                // ⋮ holds what the stock gallery keeps there: Details, and open in the phone's own gallery.
                Box {
                    var menu by remember { mutableStateOf(false) }
                    GlassButton(Duo.DotsThreeVertical, "More options", turnWithPhone = false) { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Details") },
                            leadingIcon = { DuoIcon(Duo.Info, size = 20.dp) },
                            onClick = {
                                menu = false
                                detailsFor = item
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Open in phone's gallery") },
                            leadingIcon = { DuoIcon(Duo.ArrowSquareOut, size = 20.dp) },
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

        // V2 Plus bottom: a strip of every photo (the one shown larger, in the accent), then the
        // actions with their names in one floating pill.
        AnimatedVisibility(chrome, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (landscape) Modifier.background(Brush.verticalGradient(listOf(Color.Transparent, CamColors.Ink.copy(alpha = 0.6f)))) else Modifier)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (items.size > 1 && !landscape) {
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
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .height(ACTION_PILL_HEIGHT)
                        // Style A: the action bar has no background or border.
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.id >= 0 && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                        PillAction(
                            Duo.Heart,
                            "Favourite",
                            if (item.favourite) "Remove from favourites" else "Add to favourites",
                            lit = item.favourite,
                        ) { viewModel.toggleFavourite(item) }
                    }
                    if (!item.isVideo) {
                        PillAction(Duo.SlidersHorizontal, "Edit", "Edit") { onOpenEditor(item.uri) }
                        PillAction(Duo.MagicWand, "Looks", "Looks") {
                            looksStart = null
                            looksUri = item.uri
                        }
                    }
                    if (item.isVideo) {
                        PillAction(Duo.Scissors, "Edit", "Edit video") { videoEditFor = item }
                    }
                    PillAction(Duo.Export, "Share", "Share") { share(context, scope, item) }
                    if (item.id >= 0) PillAction(Duo.Trash, "Delete", "Delete") { viewModel.delete(item) }
                }
            }
        }
        HaloMessages(snackbar, Modifier.align(Alignment.BottomCenter), bottom = 190.dp)
    }
}

/** One action of the viewer's pill: a two-tone icon over its name. [lit] fills it in the accent (a favourite). */
@Composable
internal fun PillAction(icon: Duo, name: String, label: String, lit: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier
            .widthIn(min = 56.dp)
            .height(64.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .clearAndSetSemantics { contentDescription = label }
            .padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Style A: a thin white icon over its name; a lit heart is filled.
        DuoIcon(if (lit && icon == Duo.Heart) Duo.HeartFill else icon, size = 28.dp)
        Spacer(Modifier.height(4.dp))
        Text(name, style = HaloType.Small.copy(fontSize = 12.sp, lineHeight = 16.sp), color = Color.White, maxLines = 1, softWrap = false)
    }
}


/**
 * One photo of the viewer. With the bars shown ([framed]) it sits whole inside [place] with
 * rounded corners and its recipe card over its lower edge; hidden, it fills the screen.
 */
@Composable
private fun ViewerPage(
    library: MediaLibrary,
    item: GalleryItem,
    context: Context,
    framed: Boolean,
    place: PaddingValues,
    showCard: Boolean,
    usable: Map<String, CameraPreset>,
    onUsePreset: ((String) -> Unit)?,
    onTap: () -> Unit,
    onZoom: () -> Unit,
    active: Boolean,
    onKeyFrame: (MotionClip) -> Unit,
    fullScreen: Boolean,
    onFullScreen: (Boolean) -> Unit,
) {
    // A video plays here, in the gallery's own player, once its play button is tapped.
    var videoOn by remember(item.uri) { mutableStateOf(false) }
    // A motion photo plays its clip while it is held, as in Samsung Gallery and on an iPhone.
    var motion by remember(item.uri) { mutableStateOf<MotionClip?>(null) }
    var holding by remember(item.uri) { mutableStateOf(false) }
    LaunchedEffect(item.uri) { if (!item.isVideo) motion = MotionPhotos.load(context, item.uri) }
    LaunchedEffect(active) { if (!active) holding = false }
    val pressScope = rememberCoroutineScope()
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
    var recipe by remember(item.uri) { mutableStateOf<PhotoRecipe?>(null) }
    LaunchedEffect(item.uri) { recipe = library.recipe(item) }
    // Pinch to zoom and double tap (2.5x on the tapped point, again to fit), as in the stock gallery.
    // At fit, one finger is left to the pager; zoomed in, it pans the photo instead.
    var scale by remember(item.uri) { mutableStateOf(1f) }
    var offset by remember(item.uri) { mutableStateOf(Offset.Zero) }
    val zoomed by rememberUpdatedState(onZoom)
    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(item.uri, motion != null) {
                val hasMotion = motion != null
                // With a clip, a long press is the hold that plays it, so it isn't also a tap.
                val swallowLongPress: ((Offset) -> Unit)? = if (hasMotion) { _ -> } else null
                detectTapGestures(
                    onPress = {
                        if (hasMotion) {
                            val hold = pressScope.launch {
                                kotlinx.coroutines.delay(viewConfiguration.longPressTimeoutMillis)
                                if (scale <= 1.01f) holding = true
                            }
                            tryAwaitRelease()
                            hold.cancel()
                            holding = false
                        }
                    },
                    onLongPress = swallowLongPress,
                    onTap = { onTap() },
                    onDoubleTap = { at ->
                        if (scale > 1.01f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = DOUBLE_TAP_ZOOM
                            val centre = Offset(size.width / 2f, size.height / 2f)
                            offset = ViewerZoom.clamp((centre - at) * (DOUBLE_TAP_ZOOM - 1f), DOUBLE_TAP_ZOOM, size.width.toFloat(), size.height.toFloat())
                            zoomed()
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
                            val was = scale
                            scale = (scale * zoom).coerceIn(1f, MAX_ZOOM)
                            offset = if (scale <= 1.01f) Offset.Zero else ViewerZoom.clamp(offset + pan, scale, size.width.toFloat(), size.height.toFloat())
                            if (was <= 1.01f && scale > 1.01f) zoomed()
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(place), contentAlignment = Alignment.Center) {
            val shown = bitmap
            val box = with(LocalDensity.current) { Size(maxWidth.toPx(), maxHeight.toPx()) }
            val fit = if (shown != null) PhotoFit.size(shown.width, shown.height, box) else box
            val fitW = with(LocalDensity.current) { fit.width.toDp() }
            val fitH = with(LocalDensity.current) { fit.height.toDp() }
            val corner by animateDpAsState(if (framed && scale <= 1.01f) PHOTO_CORNER else 0.dp, motionTween(), label = "photo-corner")
            when {
                shown != null -> Box(Modifier.size(fitW, fitH)) {
                    Image(
                        bitmap = remember(shown) { shown.asImageBitmap() },
                        contentDescription = if (item.isVideo) "Video" else "Photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                                shape = RoundedCornerShape(corner)
                                clip = true
                            },
                    )
                    motion?.let { clip ->
                        MotionPlayback(clip, holding && scale <= 1.01f, Modifier.clip(RoundedCornerShape(corner)))
                        if (scale <= 1.01f && !holding) {
                            MotionBadge(
                                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                                onPlay = { holding = !holding },
                                onKeyFrame = { onKeyFrame(clip) },
                            )
                        }
                    }
                    val card = recipe
                    AnimatedVisibility(
                        showCard && card != null && scale <= 1.01f,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        if (card != null) RecipeCard(card, shown, usable, onUsePreset)
                    }
                }
                failed -> Text("This file can't be shown", style = HaloType.Body, color = Color.White)
                else -> CircularProgressIndicator(color = Color.White)
            }
        }
        if (item.isVideo && videoOn) {
            Box(Modifier.fillMaxSize().padding(place)) {
                InlineVideoPlayer(
                    uri = item.uri,
                    active = active,
                    fullScreen = fullScreen,
                    onFullScreen = onFullScreen,
                    onClose = { videoOn = false },
                )
            }
        } else if (item.isVideo) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(72.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Play video") { videoOn = true }
                    .semantics { contentDescription = "Play video" },
                contentAlignment = Alignment.Center,
            ) {
                DuoIcon(Duo.Play, size = 36.dp)
            }
        }
    }
}

/**
 * What the photo was made with, over its lower edge: a small round copy of it in the preset's
 * colour, the name and what it is, and "Use again" when that preset still exists.
 */
@Composable
private fun RecipeCard(recipe: PhotoRecipe, photo: Bitmap, usable: Map<String, CameraPreset>, onUsePreset: ((String) -> Unit)?) {
    val preset = recipe.preset?.let { usable[it] }
    val accent = Color.White
    Row(
        Modifier
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
            .widthIn(max = 364.dp)
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(CamColors.Glass)
            .padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            remember(photo) { photo.asImageBitmap() },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(44.dp).clip(CircleShape).border(2.dp, accent, CircleShape),
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(recipe.title, style = HaloType.Label, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(recipe.detail, style = HaloType.Small, color = CamColors.TextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (preset != null && onUsePreset != null) {
            AccentButton("Use again", height = 40.dp, side = 16.dp) { onUsePreset(preset.id) }
        }
    }
}

/**
 * The strip of thumbnails under the photo. It starts at the left, and the tile at the left is the
 * photo shown (larger, in the accent). Tapping a tile goes to that photo; dragging the strip shows
 * whichever photo reaches the left, and it snaps to a tile. When the photo changes another way
 * (swiping the photo), the strip follows it.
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
    val gapPx = with(LocalDensity.current) { STRIP_GAP.toPx() }
    val latestItems by rememberUpdatedState(items)
    val latestSelect by rememberUpdatedState(onSelect)
    LaunchedEffect(strip) {
        snapshotFlow {
            val first = strip.layoutInfo.visibleItemsInfo.firstOrNull()
            FilmstripMath.centred(strip.firstVisibleItemIndex, strip.firstVisibleItemScrollOffset, (first?.size ?: 0) + gapPx)
        }.collect { at -> if (scrubbing) latestSelect(at.coerceIn(0, latestItems.lastIndex), false) }
    }
    LaunchedEffect(page) { if (!scrubbing) strip.animateScrollToItem(page.coerceIn(0, items.lastIndex)) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Room after the last tile, so the last photo can reach the left too.
        val end = (maxWidth - STRIP_START - STRIP_SELECTED).coerceAtLeast(STRIP_START)
        LazyRow(
            state = strip,
            contentPadding = PaddingValues(start = STRIP_START, end = end),
            horizontalArrangement = Arrangement.spacedBy(STRIP_GAP),
            flingBehavior = rememberSnapFlingBehavior(strip, SnapPosition.Start),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(STRIP_SELECTED).semantics { contentDescription = "Photo strip" },
        ) {
            itemsIndexed(items, key = { _, it -> it.uri.toString() }, contentType = { _, _ -> "tile" }) { index, item ->
                StripTile(library, item, selected = index == page) { latestSelect(index, true) }
            }
        }
    }
}

@Composable
private fun StripTile(library: MediaLibrary, item: GalleryItem, selected: Boolean, onClick: () -> Unit) {
    val px = with(LocalDensity.current) { STRIP_SELECTED.roundToPx() }
    var thumb by remember(item.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.uri) { thumb = library.thumbnail(item.uri, px) }
    val grow by animateFloatAsState(if (selected) 1f else 0f, motionSpring(), label = "tile")
    val edge = STRIP_TILE + (STRIP_SELECTED - STRIP_TILE) * grow
    val shape = RoundedCornerShape(16.dp + 4.dp * grow)
    val accent = LocalAccent.current
    Box(
        Modifier
            .size(edge)
            .clip(shape)
            .background(CamColors.Card)
            .then(if (selected) Modifier.border(3.dp, accent, shape) else Modifier)
            .clickable(role = Role.Button, onClickLabel = "Show", onClick = onClick)
            .semantics { contentDescription = if (item.isVideo) "Video" else "Photo"; this.selected = selected },
    ) {
        val shown = thumb
        if (shown != null) {
            Image(
                remember(shown) { shown.asImageBitmap() },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().padding(if (selected) 3.dp else 0.dp).clip(RoundedCornerShape(14.dp + 3.dp * grow)),
            )
        }
        if (item.isVideo) {
            DuoIcon(Duo.Play, Modifier.align(Alignment.Center), size = 16.dp)
        }
    }
}

/** Which strip tile sits under the centre: the first visible one, or the next once it is half past. */
internal object FilmstripMath {
    fun centred(firstIndex: Int, firstOffsetPx: Int, slotPx: Float): Int =
        if (slotPx > 0f && firstOffsetPx > slotPx / 2f) firstIndex + 1 else firstIndex
}

private val STRIP_TILE = 48.dp
private val STRIP_SELECTED = 64.dp
private val STRIP_GAP = 8.dp
private val STRIP_START = 16.dp

/** The top row: 48 dp of buttons and the status bar above them. */
private val TOP_AREA = 96.dp
/** Strip, actions and the gaps between them. */
private val BOTTOM_AREA = 196.dp
private val BOTTOM_AREA_ALONE = 124.dp
private val PHOTO_SIDE = 12.dp
private val PHOTO_CORNER = 36.dp
private const val LIGHT_PX = 256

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

private fun share(context: Context, scope: kotlinx.coroutines.CoroutineScope, item: GalleryItem) {
    ShareSheet.open(context, scope, listOf(ShareSheet.Item(item.uri, item.mimeType, item.isVideo)))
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
