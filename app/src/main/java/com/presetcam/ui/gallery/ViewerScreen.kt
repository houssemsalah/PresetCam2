package com.presetcam.ui.gallery

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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

    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val pager = rememberPagerState(initialPage = startIndex.coerceIn(0, items.lastIndex)) { items.size }
    val page = pager.currentPage.coerceIn(0, items.lastIndex)
    val item = items[page]
    LaunchedEffect(page) { onPageChanged(page) }

    val consentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        viewModel.onConsentResult(result.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(state.consent) {
        state.consent?.let { (_, sender) -> consentLauncher.launch(IntentSenderRequest.Builder(sender).build()) }
    }
    // Delete with Undo: the photo is in the phone's trash until the snackbar goes.
    LaunchedEffect(state.pendingDelete) {
        val pending = state.pendingDelete ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = if (pending.item.isVideo) "Video deleted" else "Photo deleted",
            actionLabel = "Undo",
            withDismissAction = false,
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete() else viewModel.finishDelete()
    }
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

    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), key = { items[it].uri.toString() }, beyondViewportPageCount = 1) { index ->
            ViewerPage(viewModel.library, items[index], context)
        }

        Row(
            Modifier.fillMaxWidth().background(Color(0x66000000)).statusBarsPadding().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
            Column(Modifier.weight(1f)) {
                Text(
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.timeMillis)),
                    color = Color.White,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("${page + 1} of ${items.size}", color = Color(0xFFBBBBBB), fontSize = 12.sp)
            }
            if (onShowAll != null) {
                IconButton(onClick = onShowAll) { Icon(Icons.Filled.GridView, "All photos", tint = Color.White) }
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0x66000000)).navigationBarsPadding().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            if (!item.isVideo) {
                ViewerAction(Icons.Filled.AutoAwesome, "Looks") {
                    looksStart = null
                    looksUri = item.uri
                }
                ViewerAction(Icons.Filled.Edit, "Edit") { onOpenEditor(item.uri) }
            }
            ViewerAction(Icons.Filled.Share, "Share") { share(context, item) }
            if (item.id >= 0) ViewerAction(Icons.Filled.Delete, "Delete") { viewModel.delete(item) }
            ViewerAction(Icons.Filled.OpenInNew, "Phone gallery") {
                if (!openExternally(context, item)) scope.launch { snackbar.showSnackbar("No app can open this file") }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp))
    }
}

@Composable
private fun ViewerPage(library: MediaLibrary, item: GalleryItem, context: Context) {
    var bitmap by remember(item.uri) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(item.uri) { mutableStateOf(false) }
    LaunchedEffect(item.uri) {
        val decoded = if (item.isVideo) library.thumbnail(item.uri, VIDEO_POSTER_PX) else library.decodeForScreen(item.uri, SCREEN_EDGE)
        bitmap = decoded
        failed = decoded == null
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val shown = bitmap
        when {
            shown != null -> Image(
                bitmap = remember(shown) { shown.asImageBitmap() },
                contentDescription = if (item.isVideo) "Video" else "Photo",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            failed -> Text("This file can't be shown", color = Color.White)
            else -> CircularProgressIndicator(color = Color.White)
        }
        if (item.isVideo) {
            Box(
                Modifier
                    .size(72.dp)
                    .background(Color(0x99000000), CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Play video") { openExternally(context, item) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(40.dp))
            }
        }
    }
}

@Composable
private fun ViewerAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .semantics { contentDescription = label },
    ) {
        Icon(icon, contentDescription = null, tint = Color.White)
        Text(label, color = Color.White, fontSize = 11.sp)
    }
}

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
