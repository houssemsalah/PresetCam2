package com.presetcam.ui.editor

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BlurCircular
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Brightness1
import androidx.compose.material.icons.outlined.Brightness4
import androidx.compose.material.icons.outlined.Brightness7
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Details
import androidx.compose.material.icons.outlined.Exposure
import androidx.compose.material.icons.outlined.FaceRetouchingNatural
import androidx.compose.material.icons.outlined.Gradient
import androidx.compose.material.icons.outlined.Grain
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.InvertColors
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoSizeSelectLarge
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.Texture
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.VerticalSplit
import androidx.compose.material.icons.outlined.Vignette
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.FilterCenterFocus
import androidx.compose.material.icons.outlined.Flare
import androidx.compose.material.icons.outlined.FormatColorReset
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.SentimentVerySatisfied
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.edit.BrushPoint
import com.presetcam.ui.theme.CamColors
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.EditorTools
import com.presetcam.domain.edit.EditorTab
import com.presetcam.domain.edit.ToolKind
import com.presetcam.domain.edit.ToolMode
import com.presetcam.domain.edit.ToolSession
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import com.presetcam.domain.retouch.Box as PhotoBox

/** The editor uses the camera's own dark palette: black, graphite panels and the yellow accent. */
internal object EditorColors {
    val Accent = CamColors.Accent
    val OnAccent = CamColors.OnAccent
    val AccentSoft = CamColors.Accent.copy(alpha = 0.16f)
    val Ink = Color.White
    val Muted = CamColors.Secondary
    val Panel = Color.Black
    val PhotoBackground = Color(0xFF0A0A0B)
    val Chip = CamColors.Card
    val ChipPressed = CamColors.CardPressed
    val Track = CamColors.Divider
    val Overlay = Color.Black.copy(alpha = 0.55f)
    val Danger = Color(0xFFFF6B6B)
}

private val EditorScheme = darkColorScheme(
    primary = EditorColors.Accent,
    onPrimary = EditorColors.OnAccent,
    primaryContainer = EditorColors.AccentSoft,
    onPrimaryContainer = EditorColors.Ink,
    secondary = EditorColors.Accent,
    background = EditorColors.Panel,
    onBackground = EditorColors.Ink,
    surface = EditorColors.Panel,
    onSurface = EditorColors.Ink,
    surfaceVariant = EditorColors.Chip,
    onSurfaceVariant = EditorColors.Muted,
    surfaceContainerLow = EditorColors.Chip,
    surfaceContainer = EditorColors.Chip,
    surfaceContainerHigh = EditorColors.Chip,
    outline = EditorColors.Track,
)

/** The furthest the photo can be zoomed, and the zoom from which a sharper full-size patch is rendered. */
private const val MAX_ZOOM = 8f
private const val DETAIL_ZOOM = 2f

@Composable
fun EditorScreen(viewModel: EditorViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BackHandler { if (state.session != null) viewModel.cancelTool() else onBack() }
    DarkSystemBars()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.open(uri)
    }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    LaunchedEffect(state.message) {
        if (state.message != null) {
            delay(3_500)
            viewModel.dismissMessage()
        }
    }

    MaterialTheme(colorScheme = EditorScheme) {
        Surface(color = EditorColors.Panel, contentColor = EditorColors.Ink, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                TopBar(state, onBack, pick, { viewModel.showHistory(true) }, viewModel::save)
                Box(Modifier.fillMaxWidth().weight(1f).background(EditorColors.PhotoBackground)) {
                    if (state.source == null) {
                        Intro(state.loading, pick)
                    } else {
                        PhotoArea(state, viewModel)
                    }
                    state.message?.let { Toast(it, viewModel::dismissMessage, Modifier.align(Alignment.BottomCenter)) }
                }
                if (state.source != null) {
                    val session = state.session
                    val group = state.tab.developGroup
                    when {
                        session != null -> ToolPanel(state, session, viewModel)
                        group != null -> {
                            DevelopPanel(state, group, viewModel)
                            // The tab's tools (area-limited adjustments, Defringe, Moire, Halation)
                            // sit under the global sliders, labelled as local tools so a slider and a
                            // tool of the same name are not confused; without this row they were unreachable.
                            if (EditorTools.rowShown(state.tab)) ToolPicker(state, viewModel, EditorTools.rowTitle(state.tab))
                            TabsRow(state, viewModel)
                        }
                        else -> {
                            ToolPicker(state, viewModel)
                            TabsRow(state, viewModel)
                        }
                    }
                }
            }
            if (state.showModels) ModelsSheet(state, viewModel)
            if (state.showHistory) HistorySheet(state, viewModel)
        }
    }
}

/** The editor is dark, so the system bar icons stay light while it is open. */
@Composable
private fun DarkSystemBars() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val status = controller?.isAppearanceLightStatusBars
        val navigation = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (controller != null) {
                if (status != null) controller.isAppearanceLightStatusBars = status
                if (navigation != null) controller.isAppearanceLightNavigationBars = navigation
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun TopBar(state: EditorState, onBack: () -> Unit, onImport: () -> Unit, onHistory: () -> Unit, onSave: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onHistory, enabled = state.source != null && !state.saving) {
            Icon(Icons.Outlined.History, contentDescription = "History and versions")
        }
        IconButton(onClick = onImport, enabled = !state.saving) {
            Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = "Open another photo")
        }
        val canSave = state.source != null && !state.saving && (state.edited || state.session != null)
        Button(
            onClick = onSave,
            enabled = canSave,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 6.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = EditorColors.Accent,
                contentColor = EditorColors.OnAccent,
                disabledContainerColor = EditorColors.Track,
                disabledContentColor = EditorColors.Muted,
            ),
            modifier = Modifier.padding(end = 8.dp).height(36.dp),
        ) {
            if (state.saving) {
                CircularProgressIndicator(strokeWidth = 2.dp, color = EditorColors.OnAccent, modifier = Modifier.size(16.dp))
            } else {
                Text("Save", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun Intro(loading: Boolean, onPick: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Outlined.FaceRetouchingNatural,
            contentDescription = null,
            tint = EditorColors.Accent,
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text("Edit a photo", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(8.dp))
        Text(
            "Retouch faces, adjust light and colour, and paint edits by hand. Your original is never changed.",
            style = MaterialTheme.typography.bodyMedium,
            color = EditorColors.Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        if (loading) {
            CircularProgressIndicator(color = EditorColors.Accent)
        } else {
            Button(
                onClick = onPick,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = EditorColors.Accent, contentColor = EditorColors.OnAccent),
                contentPadding = PaddingValues(horizontal = 32.dp, vertical = 14.dp),
            ) {
                Text("Open a photo", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Where the photo sits on screen at the current zoom and pan. */
private fun photoRect(canvas: Size, photoW: Int, photoH: Int, zoom: Float, offset: Offset): Rect {
    if (photoW <= 0 || photoH <= 0 || canvas.width <= 0f || canvas.height <= 0f) return Rect.Zero
    val fit = min(canvas.width / photoW, canvas.height / photoH)
    val w = photoW * fit * zoom
    val h = photoH * fit * zoom
    val cx = canvas.width / 2f + offset.x
    val cy = canvas.height / 2f + offset.y
    return Rect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
}

/** Keeps the zoomed photo from being dragged off screen. */
private fun clampOffset(canvas: Size, photoW: Int, photoH: Int, zoom: Float, offset: Offset): Offset {
    val r = photoRect(canvas, photoW, photoH, zoom, Offset.Zero)
    val maxX = max(0f, (r.width - canvas.width) / 2f)
    val maxY = max(0f, (r.height - canvas.height) / 2f)
    return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
}

/** The part of the photo that is on screen, in original pixels. */
private fun visibleArea(canvas: Size, rect: Rect, photoW: Int, photoH: Int): PhotoBox? {
    if (rect.width <= 0f || rect.height <= 0f) return null
    val left = max(0f, rect.left)
    val top = max(0f, rect.top)
    val right = min(canvas.width, rect.right)
    val bottom = min(canvas.height, rect.bottom)
    if (right <= left || bottom <= top) return null
    val sx = photoW / rect.width
    val sy = photoH / rect.height
    return PhotoBox((left - rect.left) * sx, (top - rect.top) * sy, (right - rect.left) * sx, (bottom - rect.top) * sy)
}

private class GestureInputs(
    val manual: Boolean,
    val split: Boolean,
    val splitAt: Float,
    val ow: Int,
    val oh: Int,
    val brushPx: Float,
    val canvas: Size,
    val zoom: Float,
    val offset: Offset,
)

private enum class GestureAction { PAINT, PAN, SPLIT, TRANSFORM }

@Composable
private fun PhotoArea(state: EditorState, viewModel: EditorViewModel) {
    val density = LocalDensity.current
    var canvasSize by remember { mutableStateOf(Size.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val split = state.compare == CompareMode.SPLIT
    val sideBySide = state.compare == CompareMode.SIDE_BY_SIDE
    var splitAt by remember { mutableFloatStateOf(0.5f) }
    var holding by remember { mutableStateOf(false) }
    var showHistogram by remember { mutableStateOf(true) }
    var cursor by remember { mutableStateOf<Offset?>(null) }
    val stroke = remember { mutableStateListOf<Offset>() }

    // A new photo starts fitted to the screen.
    LaunchedEffect(state.source) {
        zoom = 1f
        offset = Offset.Zero
        stroke.clear()
    }

    val session = state.session
    val manual = session?.step?.mode == ToolMode.MANUAL
    val reshape = session?.step?.tool?.kind == ToolKind.RESHAPE
    val ow = state.originalWidth
    val oh = state.originalHeight
    val minBrush = with(density) { 8.dp.toPx() }
    val maxBrush = with(density) { 64.dp.toPx() }
    val brushPx = minBrush + (maxBrush - minBrush) * state.brushSize
    val splitGrab = with(density) { 28.dp.toPx() }
    val lineWidth = with(density) { 2.dp.toPx() }
    val handleRadius = with(density) { 14.dp.toPx() }

    val inputs = GestureInputs(manual, split, splitAt, ow, oh, brushPx, canvasSize, zoom, offset)
    val current by rememberUpdatedState(inputs)
    val requestDetail by rememberUpdatedState<(Float, Offset) -> Unit>({ z, o ->
        if (z < DETAIL_ZOOM) {
            viewModel.requestDetail(null)
        } else {
            val r = photoRect(canvasSize, ow, oh, z, o)
            viewModel.requestDetail(visibleArea(canvasSize, r, ow, oh))
        }
    })

    val preview = remember(state.preview) { state.preview?.asImageBitmap() }
    val before = remember(state.before) { state.before?.asImageBitmap() }
    val compared = remember(state.compareImage) { state.compareImage?.asImageBitmap() } ?: before
    val detail = state.detail
    val detailImage = remember(detail) { detail?.bitmap?.asImageBitmap() }

    Box(Modifier.fillMaxSize()) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = Size(it.width.toFloat(), it.height.toFloat()) }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val g = current
                        val rectAtDown = photoRect(g.canvas, g.ow, g.oh, g.zoom, g.offset)
                        val lineX = rectAtDown.left + rectAtDown.width * g.splitAt
                        var action = when {
                            g.split && abs(down.position.x - lineX) < splitGrab -> GestureAction.SPLIT
                            g.manual -> GestureAction.PAINT
                            else -> GestureAction.PAN
                        }
                        // Holding a finger still on the photo shows the original until it lifts.
                        var preread: PointerEvent? = null
                        if (action == GestureAction.PAN) {
                            val slop = viewConfiguration.touchSlop
                            preread = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                var moved = 0f
                                var result: PointerEvent? = null
                                while (result == null) {
                                    val e = awaitPointerEvent()
                                    val c = e.changes.firstOrNull { it.id == down.id }
                                    moved += c?.positionChange()?.getDistance() ?: 0f
                                    if (c == null || !c.pressed || e.changes.count { it.pressed } >= 2 || moved > slop) result = e
                                }
                                result
                            }
                            if (preread == null) {
                                holding = true
                                do {
                                    val e = awaitPointerEvent()
                                    e.changes.forEach { it.consume() }
                                } while (e.changes.any { it.pressed })
                                holding = false
                                return@awaitEachGesture
                            }
                        }
                        if (action == GestureAction.PAINT) {
                            stroke.clear()
                            stroke.add(down.position)
                            cursor = down.position
                        }
                        var z = g.zoom
                        var o = g.offset
                        do {
                            val event = preread ?: awaitPointerEvent()
                            preread = null
                            val pressed = event.changes.count { it.pressed }
                            if (pressed >= 2) {
                                // A second finger always means zoom and pan; a stroke in progress is dropped.
                                if (action == GestureAction.PAINT) {
                                    stroke.clear()
                                    cursor = null
                                }
                                action = GestureAction.TRANSFORM
                                val centroid = event.calculateCentroid(useCurrent = true)
                                val nextZoom = (z * event.calculateZoom()).coerceIn(1f, MAX_ZOOM)
                                if (centroid != Offset.Unspecified) {
                                    val anchor = centroid - Offset(g.canvas.width / 2f, g.canvas.height / 2f)
                                    o = anchor - (anchor - o) * (nextZoom / z) + event.calculatePan()
                                }
                                z = nextZoom
                                o = clampOffset(g.canvas, g.ow, g.oh, z, o)
                                zoom = z
                                offset = o
                                event.changes.forEach { it.consume() }
                            } else {
                                val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.first()
                                when (action) {
                                    GestureAction.PAINT -> if (change.pressed) {
                                        stroke.add(change.position)
                                        cursor = change.position
                                        change.consume()
                                    }
                                    GestureAction.PAN -> if (z > 1f && change.pressed) {
                                        o = clampOffset(g.canvas, g.ow, g.oh, z, o + change.positionChange())
                                        offset = o
                                        change.consume()
                                    }
                                    GestureAction.SPLIT -> if (change.pressed) {
                                        val r = photoRect(g.canvas, g.ow, g.oh, z, o)
                                        if (r.width > 0f) splitAt = ((change.position.x - r.left) / r.width).coerceIn(0f, 1f)
                                        change.consume()
                                    }
                                    GestureAction.TRANSFORM -> Unit
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        if (action == GestureAction.PAINT && stroke.isNotEmpty()) {
                            val r = photoRect(g.canvas, g.ow, g.oh, z, o)
                            if (r.width > 0f && r.height > 0f && g.ow > 0 && g.oh > 0) {
                                val toPhotoX = g.ow / r.width
                                val toPhotoY = g.oh / r.height
                                val points = stroke.map { p -> BrushPoint((p.x - r.left) * toPhotoX, (p.y - r.top) * toPhotoY) }
                                viewModel.addStroke(points, g.brushPx * toPhotoX)
                            }
                        }
                        stroke.clear()
                        cursor = null
                        if (action == GestureAction.TRANSFORM || action == GestureAction.PAN) requestDetail(z, o)
                    }
                },
        ) {
            val rect = photoRect(size, ow, oh, zoom, offset)
            if (rect == Rect.Zero) return@Canvas
            val showBefore = holding && compared != null
            if (sideBySide && compared != null && preview != null && !holding) {
                val (a, b) = sideBySideRects(size, ow, oh)
                drawPhoto(compared, a)
                drawPhoto(preview, b)
                return@Canvas
            }
            if (split && compared != null && preview != null && !holding) {
                val lineX = rect.left + rect.width * splitAt
                clipRect(right = lineX) { drawPhoto(compared, rect) }
                clipRect(left = lineX) {
                    drawPhoto(preview, rect)
                    if (detail != null && detailImage != null) drawDetail(detailImage, detail.area, rect, ow, oh)
                }
                drawSplitLine(lineX, rect, lineWidth, handleRadius)
            } else {
                val image = if (showBefore) compared else preview
                if (image != null) drawPhoto(image, rect)
                if (!showBefore && detail != null && detailImage != null) drawDetail(detailImage, detail.area, rect, ow, oh)
            }

            if (session != null && manual && !holding) {
                if (state.eraser && session.step.strokes.isNotEmpty()) drawPaintMask(session, rect, ow, oh)
                if (stroke.isNotEmpty() && !reshape) {
                    val path = Path().apply {
                        moveTo(stroke[0].x, stroke[0].y)
                        for (i in 1 until stroke.size) lineTo(stroke[i].x, stroke[i].y)
                        if (stroke.size == 1) lineTo(stroke[0].x + 0.1f, stroke[0].y)
                    }
                    drawPath(
                        path,
                        color = if (state.eraser) Color.White.copy(alpha = 0.45f) else EditorColors.Accent.copy(alpha = 0.35f),
                        style = DrawStroke(width = brushPx * 2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
                cursor?.let { drawBrushCursor(it, brushPx) }
            }
        }

        state.busy?.let { BusyPill(it, state.progress, Modifier.align(Alignment.TopCenter).padding(top = 10.dp)) }

        if (holding) {
            Label(compareLabel(state), Modifier.align(Alignment.TopStart).padding(12.dp))
        } else if (split || sideBySide) {
            Label(compareLabel(state), Modifier.align(Alignment.TopStart).padding(12.dp))
            Label("Edited", Modifier.align(Alignment.TopEnd).padding(12.dp))
        } else {
            val histogram = state.histogram
            if (showHistogram && histogram != null) {
                HistogramView(histogram, state.showClipping, viewModel::toggleClipping, Modifier.align(Alignment.TopEnd).padding(10.dp))
            }
            if (state.showClipping || state.dragging == DevelopParam.WHITES || state.dragging == DevelopParam.BLACKS) {
                Label("Clipping shown", Modifier.align(Alignment.TopStart).padding(12.dp))
            }
        }

        Row(
            Modifier.align(Alignment.BottomStart).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RoundButton(Icons.AutoMirrored.Outlined.Undo, "Undo", state.canUndo && !state.saving, viewModel::undo)
            RoundButton(Icons.AutoMirrored.Outlined.Redo, "Redo", state.canRedo && !state.saving, viewModel::redo)
        }
        Row(
            Modifier.align(Alignment.BottomEnd).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RoundButton(
                Icons.Outlined.BarChart,
                if (showHistogram) "Hide histogram" else "Show histogram",
                enabled = state.histogram != null,
                onClick = { showHistogram = !showHistogram },
                selected = showHistogram && state.compare == CompareMode.OFF,
            )
            RoundButton(
                if (sideBySide) Icons.Outlined.ViewColumn else Icons.Outlined.VerticalSplit,
                when (state.compare) {
                    CompareMode.OFF -> "Compare with a split view"
                    CompareMode.SPLIT -> "Compare side by side"
                    CompareMode.SIDE_BY_SIDE -> "Stop comparing"
                },
                enabled = state.before != null,
                onClick = {
                    viewModel.setCompare(
                        when (state.compare) {
                            CompareMode.OFF -> CompareMode.SPLIT
                            CompareMode.SPLIT -> CompareMode.SIDE_BY_SIDE
                            CompareMode.SIDE_BY_SIDE -> CompareMode.OFF
                        },
                    )
                },
                selected = split || sideBySide,
            )
            HoldButton(Icons.Outlined.Compare, "Hold to compare", enabled = state.before != null) { holding = it }
        }

        // The white balance and colour mix eyedroppers: tap the photo to pick.
        state.picking?.let { target ->
            PickOverlay(
                target = target,
                image = preview,
                photo = photoRect(canvasSize, ow, oh, zoom, offset),
                onPick = viewModel::pickAt,
                onCancel = { viewModel.startPick(null) },
            )
        }
    }
}

/** Two copies of the photo fitted next to each other, or one above the other on a tall screen. */
private fun sideBySideRects(canvas: Size, photoW: Int, photoH: Int): Pair<Rect, Rect> {
    val gap = 4f
    val across = min((canvas.width - gap) / 2f / photoW, canvas.height / photoH)
    val stacked = min(canvas.width / photoW, (canvas.height - gap) / 2f / photoH)
    return if (across >= stacked) {
        val w = photoW * across
        val h = photoH * across
        val top = (canvas.height - h) / 2f
        val left = (canvas.width - 2f * w - gap) / 2f
        Rect(left, top, left + w, top + h) to Rect(left + w + gap, top, left + 2f * w + gap, top + h)
    } else {
        val w = photoW * stacked
        val h = photoH * stacked
        val left = (canvas.width - w) / 2f
        val top = (canvas.height - 2f * h - gap) / 2f
        Rect(left, top, left + w, top + h) to Rect(left, top + h + gap, left + w, top + 2f * h + gap)
    }
}

private fun DrawScope.drawPhoto(image: ImageBitmap, rect: Rect) {
    drawImage(
        image = image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset(rect.left.roundToInt(), rect.top.roundToInt()),
        dstSize = IntSize(rect.width.roundToInt(), rect.height.roundToInt()),
        filterQuality = FilterQuality.High,
    )
}

/** Draws the sharper full-size patch over the part of the photo it covers. */
private fun DrawScope.drawDetail(image: ImageBitmap, area: PhotoBox, rect: Rect, ow: Int, oh: Int) {
    if (ow <= 0 || oh <= 0) return
    val sx = rect.width / ow
    val sy = rect.height / oh
    drawPhoto(image, Rect(rect.left + area.left * sx, rect.top + area.top * sy, rect.left + area.right * sx, rect.top + area.bottom * sy))
}

private fun DrawScope.drawSplitLine(x: Float, rect: Rect, width: Float, handle: Float) {
    val top = max(0f, rect.top)
    val bottom = min(size.height, rect.bottom)
    drawLine(Color.White, Offset(x, top), Offset(x, bottom), strokeWidth = width)
    val cy = (top + bottom) / 2f
    drawCircle(Color.Black.copy(alpha = 0.18f), radius = handle + 2f, center = Offset(x, cy + 1.5f))
    drawCircle(Color.White, radius = handle, center = Offset(x, cy))
    val a = handle * 0.38f
    val arrows = Path().apply {
        moveTo(x - a * 0.35f, cy - a)
        lineTo(x - a * 1.35f, cy)
        lineTo(x - a * 0.35f, cy + a)
        moveTo(x + a * 0.35f, cy - a)
        lineTo(x + a * 1.35f, cy)
        lineTo(x + a * 0.35f, cy + a)
    }
    drawPath(arrows, Color.Black, style = DrawStroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Shows where the open tool has been painted, so the eraser has something to aim at. */
private fun DrawScope.drawPaintMask(session: ToolSession, rect: Rect, ow: Int, oh: Int) {
    if (ow <= 0 || oh <= 0) return
    val sx = rect.width / ow
    val sy = rect.height / oh
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(Offset.Zero, size), Paint())
        session.step.strokes.forEach { s ->
            if (s.points.isEmpty()) return@forEach
            val first = s.points[0]
            val path = Path().apply {
                moveTo(rect.left + first.x * sx, rect.top + first.y * sy)
                for (i in 1 until s.points.size) lineTo(rect.left + s.points[i].x * sx, rect.top + s.points[i].y * sy)
                if (s.points.size == 1) lineTo(rect.left + first.x * sx + 0.1f, rect.top + first.y * sy)
            }
            drawPath(
                path,
                color = EditorColors.Accent.copy(alpha = 0.3f),
                style = DrawStroke(width = s.radius * sx * 2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                blendMode = if (s.erase) BlendMode.Clear else BlendMode.SrcOver,
            )
        }
        canvas.restore()
    }
}

private fun DrawScope.drawBrushCursor(at: Offset, radius: Float) {
    drawCircle(Color.Black.copy(alpha = 0.35f), radius = radius + 1.5f, center = at, style = DrawStroke(width = 3f))
    drawCircle(Color.White, radius = radius, center = at, style = DrawStroke(width = 2f))
}

@Composable
private fun RoundButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    selected: Boolean = false,
) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (selected) EditorColors.Accent else EditorColors.Overlay)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = when {
                selected -> EditorColors.OnAccent
                enabled -> EditorColors.Ink
                else -> EditorColors.Ink.copy(alpha = 0.3f)
            },
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun HoldButton(icon: ImageVector, description: String, enabled: Boolean, onHold: (Boolean) -> Unit) {
    val hold by rememberUpdatedState(onHold)
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(EditorColors.Overlay)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(onPress = {
                    hold(true)
                    try {
                        tryAwaitRelease()
                    } finally {
                        hold(false)
                    }
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (enabled) EditorColors.Ink else EditorColors.Ink.copy(alpha = 0.3f),
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun Label(text: String, modifier: Modifier) {
    Text(
        text,
        color = Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun BusyPill(label: String, progress: Float?, modifier: Modifier) {
    Row(
        modifier
            .clip(CircleShape)
            .background(EditorColors.Chip)
            .border(1.dp, EditorColors.Track, CircleShape)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (progress != null) {
            CircularProgressIndicator(
                progress = { progress },
                strokeWidth = 2.dp,
                color = EditorColors.Accent,
                trackColor = EditorColors.Track,
                modifier = Modifier.size(14.dp),
            )
        } else {
            CircularProgressIndicator(strokeWidth = 2.dp, color = EditorColors.Accent, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 12.sp, color = EditorColors.Ink)
    }
}

@Composable
private fun Toast(text: String, onDismiss: () -> Unit, modifier: Modifier) {
    Text(
        text,
        color = Color.White,
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
        modifier = modifier
            .padding(start = 24.dp, end = 24.dp, bottom = 64.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(EditorColors.Chip)
            .border(1.dp, EditorColors.Track, RoundedCornerShape(14.dp))
            .clickable(onClick = onDismiss)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

private fun EditTool.icon(): ImageVector = when (this) {
    EditTool.SKIN_SMOOTH -> Icons.Outlined.FaceRetouchingNatural
    EditTool.BLEMISHES -> Icons.Outlined.Healing
    EditTool.SKIN_TONE -> Icons.Outlined.Palette
    EditTool.REDNESS -> Icons.Outlined.InvertColors
    EditTool.DARK_CIRCLES -> Icons.Outlined.DarkMode
    EditTool.TEETH -> Icons.Outlined.SentimentSatisfied
    EditTool.EYES -> Icons.Outlined.RemoveRedEye
    EditTool.EYE_SIZE -> Icons.Outlined.ZoomIn
    EditTool.SLIM -> Icons.Outlined.Compress
    EditTool.FACE_LIGHT -> Icons.Outlined.LightMode
    EditTool.CONTOUR -> Icons.Outlined.Gradient
    EditTool.RETOUCH -> Icons.Outlined.AutoFixNormal
    EditTool.MAKEUP -> Icons.Outlined.Brush
    EditTool.TEETH_FIX -> Icons.Outlined.SentimentVerySatisfied
    EditTool.HAIR -> Icons.Outlined.Face
    EditTool.FIRM -> Icons.Outlined.ArrowUpward
    EditTool.DOUBLE_CHIN -> Icons.Outlined.UnfoldLess
    EditTool.NOSE -> Icons.Outlined.FilterCenterFocus
    EditTool.FACE_VOLUME -> Icons.Outlined.OpenInFull
    EditTool.HEAD_SIZE -> Icons.Outlined.ZoomOutMap
    EditTool.BODY_SLIM -> Icons.Outlined.Accessibility
    EditTool.EXPOSURE -> Icons.Outlined.Exposure
    EditTool.BRIGHTNESS -> Icons.Outlined.BrightnessMedium
    EditTool.CONTRAST -> Icons.Outlined.Contrast
    EditTool.HIGHLIGHTS -> Icons.Outlined.WbSunny
    EditTool.SHADOWS -> Icons.Outlined.Brightness4
    EditTool.WHITES -> Icons.Outlined.Brightness7
    EditTool.BLACKS -> Icons.Outlined.Brightness1
    EditTool.VIBRANCE -> Icons.Outlined.AutoAwesome
    EditTool.TEXTURE -> Icons.Outlined.Texture
    EditTool.CLARITY -> Icons.Outlined.CenterFocusStrong
    EditTool.DEHAZE -> Icons.Outlined.Cloud
    EditTool.NOISE_REDUCTION -> Icons.Outlined.BlurOn
    EditTool.COLOR_NOISE -> Icons.Outlined.BlurCircular
    EditTool.VIGNETTE -> Icons.Outlined.Vignette
    EditTool.GRAIN -> Icons.Outlined.Grain
    EditTool.DEFRINGE -> Icons.Outlined.FormatColorReset
    EditTool.HALATION -> Icons.Outlined.Flare
    EditTool.MOIRE -> Icons.Outlined.GridOn
    EditTool.SATURATION -> Icons.Outlined.ColorLens
    EditTool.WARMTH -> Icons.Outlined.Thermostat
    EditTool.TINT -> Icons.Outlined.Opacity
    EditTool.SHARPEN -> Icons.Outlined.Details
    EditTool.AI_DENOISE -> Icons.Outlined.AutoFixHigh
    EditTool.AI_UPSCALE_2X -> Icons.Outlined.PhotoSizeSelectLarge
    EditTool.AI_ERASE -> Icons.Outlined.AutoFixNormal
}

/** What to do with the brush for each tool, in plain words. */
/** Where a Light, Colour or Detail tool works: whole photo, a gradient, an oval or a tonal range (spec B-49). */
@Composable
private fun AreaChips(selected: com.presetcam.domain.edit.EditArea, enabled: Boolean, onPick: (com.presetcam.domain.edit.EditArea) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        com.presetcam.domain.edit.EditArea.entries.forEach { area ->
            val on = area == selected
            Text(
                area.label,
                fontSize = 12.sp,
                color = if (on) EditorColors.OnAccent else EditorColors.Ink,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (on) EditorColors.Accent else EditorColors.Chip)
                    .clickable(enabled = enabled) { onPick(area) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

private fun EditTool.paintHint(): String = when (this) {
    EditTool.SKIN_SMOOTH -> "Paint over skin to smooth it"
    EditTool.BLEMISHES -> "Paint over spots to clear them"
    EditTool.SKIN_TONE -> "Paint over patchy skin to even it"
    EditTool.REDNESS -> "Paint over red areas to calm them"
    EditTool.DARK_CIRCLES -> "Paint under the eyes to lift shadows"
    EditTool.TEETH -> "Paint over the teeth to whiten them"
    EditTool.EYES -> "Paint over the eyes to brighten them"
    EditTool.FACE_LIGHT -> "Paint where you want more light"
    EditTool.SLIM -> "Drag from an edge inward to slim it"
    EditTool.AI_ERASE -> "Paint over what to remove, with its shadow and a little margin"
    EditTool.BODY_SLIM -> "Paint over the waist, arm or leg to slim it"
    else -> "Paint where you want the change"
}

/** The tool row and the tab bar, shown when no tool is open. */
@Composable
private fun ToolPicker(state: EditorState, viewModel: EditorViewModel, title: String? = null) {
    val applied = remember(state.history.steps) { state.history.steps.map { it.tool }.toSet() }
    Column(Modifier.fillMaxWidth().background(EditorColors.Panel)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(EditorColors.Track))
        title?.let {
            Text(
                it,
                color = EditorColors.Muted,
                fontSize = 11.sp,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp).semantics { heading() },
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(EditorTools.onTab(state.tab), key = { it.name }) { tool ->
                ToolItem(
                    icon = tool.icon(),
                    label = tool.label,
                    dimmed = state.unavailable(tool) != null,
                    applied = tool in applied,
                    onClick = { viewModel.openTool(tool) },
                )
            }
            if (state.tab == EditorTab.AI) {
                item(key = "models") {
                    ToolItem(Icons.Outlined.CloudDownload, "Models", dimmed = false, applied = false) { viewModel.showModels(true) }
                }
            }
        }
    }
}

/** Light, Colour, Effects and Detail hold the develop sliders; Portrait and AI hold tools. */
@Composable
private fun TabsRow(state: EditorState, viewModel: EditorViewModel) {
    Column(Modifier.fillMaxWidth().background(EditorColors.Panel)) {
        // The tabs share the width equally, so none is pushed off a narrow screen.
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(bottom = 6.dp).selectableGroup()) {
            EditorTab.entries.forEach { tab ->
                val selected = tab == state.tab
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        // A tab, so TalkBack says "Light, tab, selected, 1 of 6".
                        .selectable(selected = selected, role = Role.Tab) { viewModel.selectTab(tab) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        tab.label,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) EditorColors.Accent else EditorColors.Muted,
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier
                            .size(width = 18.dp, height = 3.dp)
                            .clip(CircleShape)
                            .background(if (selected) EditorColors.Accent else Color.Transparent),
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolItem(icon: ImageVector, label: String, dimmed: Boolean, applied: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .width(70.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            // The accent ring and dot say "in use" by colour only; say it in words too.
            .semantics {
                role = Role.Button
                if (applied) stateDescription = "Applied" else if (dimmed) stateDescription = "Not in use"
            }
            .alpha(if (dimmed) 0.4f else 1f)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(EditorColors.Chip)
                    .border(1.dp, if (applied) EditorColors.Accent else EditorColors.Track, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = if (applied) EditorColors.Accent else EditorColors.Ink, modifier = Modifier.size(22.dp))
            }
            if (applied) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(EditorColors.Accent))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (applied) EditorColors.Accent else EditorColors.Ink,
            textAlign = TextAlign.Center,
        )
    }
}

/** The open tool: mode, strength, brush and the cancel / apply bar. */
@Composable
private fun ToolPanel(state: EditorState, session: ToolSession, viewModel: EditorViewModel) {
    val step = session.step
    val tool = step.tool
    val manual = step.mode == ToolMode.MANUAL
    Box(Modifier.fillMaxWidth().height(1.dp).background(EditorColors.Track))
    Column(
        Modifier
            .fillMaxWidth()
            .background(EditorColors.Panel)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        if (tool.modes.size > 1 || tool.masks.size > 1) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (tool.modes.size > 1) {
                    Segmented(tool.modes.map { it.label }, tool.modes.indexOf(step.mode)) { viewModel.setMode(tool.modes[it]) }
                }
                if (tool.masks.size > 1) {
                    Segmented(tool.masks.map { it.label }, tool.masks.indexOf(step.mask)) { viewModel.setMask(tool.masks[it]) }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        if (tool.kind == ToolKind.ADJUST && !manual) {
            AreaChips(step.area, enabled = !state.saving, onPick = viewModel::setArea)
            Spacer(Modifier.height(8.dp))
        }

        IntensityRow(step.intensity, tool.minIntensity, tool.bipolar, enabled = !state.saving, onChange = viewModel::setIntensity)

        if (manual) BrushRow(state.eraser, state.brushSize, viewModel::setEraser, viewModel::setBrushSize)

        val hint = state.toolNote ?: when {
            manual && state.eraser -> "Drag over the painted area to remove it"
            manual && step.strokes.isEmpty() -> tool.paintHint()
            manual -> "Paint more, or use the eraser to take some back"
            else -> tool.description
        }
        Text(
            hint,
            fontSize = 12.sp,
            color = EditorColors.Muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        )

        Row(
            Modifier.fillMaxWidth().height(52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = viewModel::cancelTool) {
                Icon(Icons.Outlined.Close, contentDescription = "Cancel ${tool.label}", tint = EditorColors.Ink)
            }
            Text(
                tool.label,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = viewModel::applyTool, enabled = !state.saving && !state.toolFailed) {
                Icon(Icons.Outlined.Check, contentDescription = "Apply ${tool.label}", tint = EditorColors.Accent)
            }
        }
    }
}

@Composable
private fun Segmented(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 4.dp)
            .clip(CircleShape)
            .background(EditorColors.Chip)
            .padding(3.dp),
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Text(
                label,
                fontSize = 13.sp,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                color = if (on) EditorColors.OnAccent else EditorColors.Muted,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (on) EditorColors.Accent else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun IntensityRow(value: Int, minValue: Int, bipolar: Boolean, enabled: Boolean, onChange: (Int) -> Unit) {
    // The slider follows the finger at once; the photo re-renders a moment later.
    var local by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Slider(
            value = local,
            onValueChange = {
                local = it
                onChange(it.roundToInt())
            },
            valueRange = minValue.toFloat()..100f,
            enabled = enabled,
            colors = accentSlider(),
            modifier = Modifier.weight(1f),
        )
        val shown = local.roundToInt()
        Text(
            if (bipolar && shown > 0) "+$shown" else "$shown",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = Modifier.width(44.dp),
        )
    }
}

@Composable
private fun BrushRow(eraser: Boolean, size: Float, onEraser: (Boolean) -> Unit, onSize: (Float) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val dragging by interaction.collectIsDraggedAsState()
    val pressing by interaction.collectIsPressedAsState()
    val density = LocalDensity.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        BrushToggle(Icons.Outlined.Brush, "Brush", selected = !eraser) { onEraser(false) }
        Spacer(Modifier.width(8.dp))
        BrushToggle(EraserIcon, "Eraser", selected = eraser) { onEraser(true) }
        Spacer(Modifier.width(12.dp))
        Slider(
            value = size,
            onValueChange = onSize,
            interactionSource = interaction,
            colors = accentSlider(),
            modifier = Modifier.weight(1f),
        )
        // A dot that shows the brush size while the size slider is moved.
        val radius = with(density) { (8f + 56f * size).dp.toPx() }
        val cap = with(density) { 20.dp.toPx() }
        val big = dragging || pressing
        Canvas(Modifier.size(44.dp)) {
            drawCircle(
                color = if (big) EditorColors.Accent.copy(alpha = 0.4f) else EditorColors.Track,
                radius = max(3f, min(radius, cap) * (if (big) 1f else 0.7f)),
            )
        }
    }
}

@Composable
private fun BrushToggle(icon: ImageVector, description: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (selected) EditorColors.AccentSoft else EditorColors.Chip)
            .border(1.5.dp, if (selected) EditorColors.Accent else Color.Transparent, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = if (selected) EditorColors.Accent else EditorColors.Ink, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun accentSlider() = SliderDefaults.colors(
    thumbColor = EditorColors.Accent,
    activeTrackColor = EditorColors.Accent,
    inactiveTrackColor = EditorColors.Track,
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
)

/** An eraser: a tilted block with a band near its tip, drawn as an outline. */
private val EraserIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Eraser",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
        ) {
            moveTo(14.5f, 3.5f)
            lineTo(20.5f, 9.5f)
            lineTo(11f, 19f)
            lineTo(7f, 19f)
            lineTo(3.5f, 15.5f)
            close()
            moveTo(9.5f, 8.5f)
            lineTo(15.5f, 14.5f)
            moveTo(7f, 19f)
            lineTo(20f, 19f)
        }
    }.build()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelsSheet(state: EditorState, viewModel: EditorViewModel) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = { viewModel.showModels(false) },
        sheetState = sheetState,
        containerColor = EditorColors.Panel,
        contentColor = EditorColors.Ink,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("AI models", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "They run on this phone only and download when you ask. Commercially licensed models are always offered; " +
                    "personal-use models (non-commercial licences) only when you turn them on below.",
                fontSize = 13.sp,
                color = EditorColors.Muted,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Personal-use models", fontSize = 15.sp)
                    Text("Non-commercial licences (CC BY-NC, S-Lab). For private use only.", fontSize = 12.sp, color = EditorColors.Muted)
                }
                Switch(checked = state.allowPersonalModels, onCheckedChange = viewModel::setAllowPersonalModels)
            }
            when (val lib = state.library) {
                Library.Loading -> Text("Checking the model list…", fontSize = 13.sp, color = EditorColors.Muted)
                Library.NotPublished -> Text(
                    "No models are published yet. Portrait and Adjust tools work without them.",
                    fontSize = 13.sp,
                    color = EditorColors.Muted,
                )
                is Library.Offline -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Couldn't get the model list (${lib.reason}).", fontSize = 13.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.refreshLibrary(refresh = true) }) { Text("Retry", color = EditorColors.Accent) }
                }
                is Library.Ready -> Text(
                    "Using ${state.usedMb} MB." + if (lib.fromCache) " Saved list, offline." else "",
                    fontSize = 13.sp,
                    color = EditorColors.Muted,
                )
            }
            state.models.forEach { row -> ModelRowView(row, viewModel) }
            state.rejected.forEach { r ->
                Text("Not offered: ${r.id} (${r.reason})", fontSize = 12.sp, color = EditorColors.Muted)
            }
        }
    }
}

@Composable
private fun ModelRowView(row: ModelRow, viewModel: EditorViewModel) {
    val spec = row.model.spec
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(EditorColors.Chip)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(spec.name, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(
                    "${spec.task.label} · ${row.model.licenceSpdx}${if (row.model.personalUseOnly) " (personal use)" else ""} · ${spec.sizeBytes / (1024 * 1024)} MB",
                    fontSize = 12.sp,
                    color = EditorColors.Muted,
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                row.downloaded != null -> TextButton(onClick = { viewModel.cancelDownload(spec.id) }) {
                    Text("Cancel", color = EditorColors.Ink)
                }
                row.installed -> TextButton(onClick = { viewModel.deleteModel(spec.id) }) {
                    Text("Delete", color = EditorColors.Ink)
                }
                else -> Button(
                    onClick = { viewModel.download(spec.id) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = EditorColors.Accent, contentColor = EditorColors.OnAccent),
                ) {
                    Text(if (row.error != null) "Resume" else "Download")
                }
            }
        }
        row.downloaded?.let { done ->
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { done },
                color = EditorColors.Accent,
                trackColor = EditorColors.Track,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        row.error?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error) }
    }
}
