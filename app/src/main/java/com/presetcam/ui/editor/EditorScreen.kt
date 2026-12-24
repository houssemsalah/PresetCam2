package com.presetcam.ui.editor

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import com.presetcam.ui.components.FitText
import com.presetcam.ui.halo.AccentButton
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import com.presetcam.ui.halo.GlassButton
import com.presetcam.ui.halo.PhotoShadow
import com.presetcam.ui.theme.HaloType
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import com.presetcam.ui.share.ShareSheet
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import com.presetcam.processing.WorkingGamut
import com.presetcam.ui.theme.Motion
import com.presetcam.ui.theme.motionTween
import com.presetcam.ui.theme.rememberReduceMotion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.animation.core.animateDpAsState
import com.presetcam.domain.develop.DevelopGroup
import com.presetcam.domain.develop.DevelopSection
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.testTag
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
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.edit.BrushPoint
import com.presetcam.ui.theme.CamColors
import com.presetcam.domain.edit.EditStep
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
    // Editor Style A: a neutral near-black with no coloured light, so photo colours are judged right.
    val Panel = Color(0xFF0A0A0B)
    val PhotoBackground = Color(0xFF0A0A0B)
    val Chip = CamColors.Card
    val ChipPressed = CamColors.CardPressed
    val Track = CamColors.Divider
    val Overlay = CamColors.Scrim
    val Danger = CamColors.Record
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

/** The photo frame's corners. */
private val PHOTO_CORNER = 28.dp

/** Room either side of the photo frame: 366 dp wide on a 412 dp screen. */
private val PHOTO_SIDE = 23.dp
private const val DETAIL_ZOOM = 2f

/**
 * The photo editor. Five tabs (Looks, Adjust, Portrait, AI, Crop) share one panel of a fixed
 * height, so the photo keeps its size whatever tab is open; the panel scrolls inside.
 *
 * [onOpenCrop] opens the crop screen (the Crop tab is off while it is null). [hooks] gives the
 * Looks tab and Share their state; until the view model provides it, a stand-in previews looks on
 * screen only and shares unedited photos only.
 */
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onBack: () -> Unit,
    onOpenCrop: (() -> Unit)? = null,
    hooks: EditorHooks? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var looksOpen by rememberSaveable { mutableStateOf(false) }
    DarkSystemBars()
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.open(uri)
    }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    val standIn = remember { LocalEditorHooks() }
    val editorHooks = hooks ?: standIn
    // The stand-in forgets the look with the photo (the view model resets its own when it opens one).
    LaunchedEffect(state.source) { if (hooks == null) standIn.commitLook(LookChoice()) }
    val look by editorHooks.lookChoice.collectAsStateWithLifecycle()
    val savedCopy by editorHooks.savedCopy.collectAsStateWithLifecycle()
    val copied by viewModel.copiedEdits.collectAsStateWithLifecycle()

    var lastAdjust by rememberSaveable { mutableStateOf(EditorTab.LIGHT) }
    LaunchedEffect(state.tab) { if (state.tab in EditorSections.adjustTabs) lastAdjust = state.tab }
    val section = EditorSections.of(state.tab, looksOpen)
    var areaSheet by remember { mutableStateOf(false) }
    // Off by default, so the photo gets the whole space; More options shows it.
    var showHistogram by rememberSaveable { mutableStateOf(false) }
    // The before and after screen: the photo split in two and the list of changes under it.
    var compareOpen by rememberSaveable { mutableStateOf(false) }
    val closeCompare = {
        if (compareOpen) {
            compareOpen = false
            viewModel.setCompare(CompareMode.OFF)
        }
    }
    // Something else ended the split (a new edit, a version picked): close the list with it.
    LaunchedEffect(state.compare) {
        if (state.compare != CompareMode.SPLIT) compareOpen = false
    }
    BackHandler {
        when {
            state.session != null -> viewModel.cancelTool()
            compareOpen -> closeCompare()
            looksOpen -> looksOpen = false
            else -> onBack()
        }
    }
    // The photo is on screen and the controls can work on it.
    val ready = state.source != null && state.preview != null && !state.loading

    // The tool rows keep their place while a tool is open, and come back with that tool centred.
    val portraitRow = rememberLazyListState()
    val aiRow = rememberLazyListState()
    var lastTool by remember { mutableStateOf<EditTool?>(null) }
    val openTool = state.session?.step?.tool
    LaunchedEffect(openTool) { if (openTool != null) lastTool = openTool }

    val shareAction = EditorShare.action(
        edited = state.edited || look.active,
        source = state.source,
        savedCopy = savedCopy,
        canSave = hooks != null && ready && !state.saving,
    )
    // Photos leave through the one share path, which leaves the location out unless the setting keeps it (R-077).
    val shareScope = rememberCoroutineScope()
    val sendShared: (android.net.Uri) -> Unit = { uri -> ShareSheet.open(context, shareScope, listOf(ShareSheet.Item(uri, null, isVideo = false))) }
    val share: () -> Unit = {
        when (val a = shareAction) {
            is ShareAction.Send -> sendShared(a.uri)
            ShareAction.SaveThenSend -> editorHooks.saveForShare { uri -> sendShared(uri) }
            null -> Unit
        }
    }

    LaunchedEffect(state.message) {
        if (state.message != null) {
            delay(3_500)
            viewModel.dismissMessage()
        }
    }

    MaterialTheme(colorScheme = EditorScheme) {
        Surface(color = EditorColors.Panel, contentColor = EditorColors.Ink, modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                // A screen of its own under Light or Colour (Tone curve, Profile, Colour mix, Grading) gets the taller panel.
                val deepGroup = state.tab.developGroup
                val deep = state.session == null && section == EditorSection.ADJUST && !compareOpen && deepGroup != null &&
                    when (deepGroup) {
                        DevelopGroup.COLOR -> state.colourSection
                        DevelopGroup.LIGHT -> state.lightSection
                        else -> DevelopSection.BASIC
                    } != DevelopSection.BASIC
                val panelHeight by animateDpAsState(
                    EditorSections.panelHeight(maxHeight, deep),
                    motionTween(Motion.MEDIUM_MS),
                    label = "editor panel height",
                )
                Column(Modifier.fillMaxSize()) {
                    TopBar(
                        state = state,
                        onBack = {
                            // The X closes what is open first, as Back does: the tool, then the before and after screen.
                            when {
                                state.session != null -> viewModel.cancelTool()
                                compareOpen -> closeCompare()
                                else -> onBack()
                            }
                        },
                        showHistogram = showHistogram,
                        onHistogram = { showHistogram = !showHistogram },
                        onSideBySide = {
                            compareOpen = false
                            viewModel.setCompare(if (state.compare == CompareMode.SIDE_BY_SIDE) CompareMode.OFF else CompareMode.SIDE_BY_SIDE)
                        },
                        onImport = pick,
                        onHistory = { viewModel.showHistory(true) },
                        onSave = viewModel::save,
                        shareEnabled = ready && shareAction != null && !state.saving,
                        onShare = share,
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onCopyEdits = viewModel::copyEdits,
                        pasteLabel = copied?.label,
                        onPasteEdits = viewModel::pasteEdits,
                    )
                    // The photo in its frame (366 x 488 on a 412 x 892 screen); other shapes fit whole inside it.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = PHOTO_SIDE)
                            .clip(RoundedCornerShape(PHOTO_CORNER))
                            .background(EditorColors.PhotoBackground),
                    ) {
                        when {
                            state.source == null -> Intro(state.loading, pick)
                            state.preview == null -> LoadingPhoto()
                            else -> PhotoArea(
                                state = state,
                                viewModel = viewModel,
                                look = look,
                                showHistogram = showHistogram,
                                onToggleHistogram = { showHistogram = !showHistogram },
                                onCompareTap = {
                                    if (compareOpen) {
                                        closeCompare()
                                    } else {
                                        compareOpen = true
                                        viewModel.setCompare(CompareMode.SPLIT)
                                    }
                                },
                                showAuto = section == EditorSection.ADJUST && !compareOpen,
                                photoTitle = if (section == EditorSection.LOOKS && !compareOpen && look.active) look.lutName ?: look.look.label else null,
                            )
                        }
                        state.message?.let { Toast(it, viewModel::dismissMessage, Modifier.align(Alignment.BottomCenter)) }
                    }
                    if (state.source != null) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(panelHeight)
                                .background(EditorColors.Panel)
                                .then(
                                    if (ready) Modifier else Modifier.clearAndSetSemantics { contentDescription = "Editing controls, ready once the photo is open" },
                                ),
                        ) {
                            BottomPanel(
                                state = state,
                                viewModel = viewModel,
                                section = section,
                                look = look,
                                lookEnabled = ready && !state.saving,
                                lookPreviewOnly = hooks == null,
                                hooks = editorHooks,
                                portraitRow = portraitRow,
                                aiRow = aiRow,
                                lastTool = lastTool,
                                cropEnabled = onOpenCrop != null && ready,
                                compareOpen = compareOpen && state.session == null,
                                onOpenArea = { areaSheet = true },
                                onSection = { s ->
                                    closeCompare()
                                    when (s) {
                                        EditorSection.LOOKS -> looksOpen = true
                                        EditorSection.CROP -> onOpenCrop?.invoke()
                                        else -> {
                                            looksOpen = false
                                            EditorSections.tabFor(s, lastAdjust)?.let(viewModel::selectTab)
                                        }
                                    }
                                },
                            )
                            if (!ready) LoadingShield(Modifier.matchParentSize())
                        }
                    }
                }
            }
            if (state.showModels) ModelsSheet(state, viewModel)
            if (state.showHistory) HistorySheet(state, viewModel)
            if (areaSheet) {
                AreaToolsSheet(state, onDismiss = { areaSheet = false }) { tool ->
                    areaSheet = false
                    viewModel.openTool(tool)
                }
            }
        }
    }
}

/** Everything under the photo: the open tool, or the current tab's panel with the tab bar. */
@Composable
private fun BottomPanel(
    state: EditorState,
    viewModel: EditorViewModel,
    section: EditorSection,
    look: LookChoice,
    lookEnabled: Boolean,
    lookPreviewOnly: Boolean,
    hooks: EditorHooks,
    portraitRow: LazyListState,
    aiRow: LazyListState,
    lastTool: EditTool?,
    cropEnabled: Boolean,
    compareOpen: Boolean,
    onOpenArea: () -> Unit,
    onSection: (EditorSection) -> Unit,
) {
    val session = state.session
    if (session != null) {
        ToolPanel(state, session, viewModel, Modifier.fillMaxSize())
        return
    }
    val fade = motionTween<Float>(Motion.SHORT_MS)
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().weight(1f).padding(top = 10.dp)) {
            if (compareOpen) {
                ChangesPanel(state, look, Modifier.fillMaxSize())
            } else AnimatedContent(
                targetState = section,
                transitionSpec = { fadeIn(animationSpec = fade) togetherWith fadeOut(animationSpec = fade) },
                label = "editor tab",
            ) { shown ->
                when (shown) {
                    EditorSection.LOOKS -> {
                        val styles by viewModel.userStyles.collectAsStateWithLifecycle()
                        val styleThumbs by viewModel.styleThumbs.collectAsStateWithLifecycle()
                        LooksPanel(
                            preview = state.preview,
                            wideGamut = state.wideGamut,
                            choice = look,
                            enabled = lookEnabled,
                            previewOnly = lookPreviewOnly,
                            onPreview = hooks::previewLook,
                            onCommit = hooks::commitLook,
                            modifier = Modifier.fillMaxSize(),
                            styles = styles,
                            styleThumbs = styleThumbs,
                            onApplyStyle = viewModel::applyStyle,
                            onNeedStyleThumbs = viewModel::refreshStyleThumbs,
                        )
                    }
                    EditorSection.ADJUST -> Column(Modifier.fillMaxSize()) {
                        AdjustSegments(state, viewModel::selectTab)
                        state.tab.developGroup?.let { group ->
                            DevelopPanel(
                                state = state,
                                group = group,
                                viewModel = viewModel,
                                modifier = Modifier.weight(1f),
                                onOpenArea = if (EditorTools.onTab(state.tab).isNotEmpty()) onOpenArea else null,
                            )
                        }
                    }
                    EditorSection.PORTRAIT -> PortraitPanel(state, viewModel, portraitRow, lastTool, Modifier.fillMaxSize())
                    EditorSection.AI -> AiGrid(state, viewModel, Modifier.fillMaxSize())
                    // Crop is a screen of its own; its tab only opens it.
                    EditorSection.CROP -> Unit
                }
            }
        }
        SectionTabs(section, cropEnabled, onSection)
    }
}

/** The short line under each AI tool's name on the AI screen. */
private val AI_LINES = mapOf(
    EditTool.REMOVE to "Objects and marks",
    EditTool.HEAL to "Spots and dust",
    EditTool.LENS_BLUR to "Soft background",
    EditTool.AI_ERASE to "Bigger objects",
    EditTool.AI_DENOISE to "Clean night photos",
    EditTool.AI_UPSCALE_2X to "2x size",
    EditTool.AI_UPSCALE_4X to "4x size",
)

/**
 * Editor Style A's AI screen: the AI tools in two columns, each a thin icon, its name and a short
 * line; Models, for the downloads on the phone, comes last. Scrolls when the panel is short.
 */
@Composable
private fun AiGrid(state: EditorState, viewModel: EditorViewModel, modifier: Modifier) {
    val onTab = remember { EditorTools.onTab(EditorTab.AI) }
    val tools = remember(onTab) { AI_LINES.keys.filter { it in onTab } + onTab.filter { it !in AI_LINES } }
    val applied = remember(state.history.steps) { state.history.steps.map { it.tool }.toSet() }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        gridItems(tools, key = { it.name }) { tool ->
            AiCell(
                icon = tool.icon(),
                name = tool.label,
                line = AI_LINES[tool] ?: "",
                dimmed = state.unavailable(tool) != null,
                applied = tool in applied,
                onClick = { viewModel.openTool(tool) },
            )
        }
        item(key = "models") {
            AiCell(Duo.DownloadSimple, "Models", "Downloads on the phone", dimmed = false, applied = false) { viewModel.showModels(true) }
        }
    }
}

@Composable
private fun AiCell(icon: Duo, name: String, line: String, dimmed: Boolean, applied: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (applied) stateDescription = "Applied" else if (dimmed) stateDescription = "Not in use"
            }
            .alpha(if (dimmed) 0.45f else 1f)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(42.dp).clip(CircleShape).background(if (applied) Color.White else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            DuoIcon(icon, tint = if (applied) EditorColors.OnAccent else EditorColors.Ink, size = if (applied) 22.dp else 26.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            FitText(name, style = HaloType.Label, color = EditorColors.Ink, align = TextAlign.Start)
            if (line.isNotEmpty()) {
                Text(line, fontSize = 12.sp, lineHeight = 15.sp, color = EditorColors.Muted, maxLines = 2)
            }
        }
    }
}

/** A short centred line of help in an otherwise empty part of the panel. */
@Composable
private fun PanelNote(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 12.sp, color = EditorColors.Muted, textAlign = TextAlign.Center)
    }
}

/** Shown in the photo area while the photo opens. */
@Composable
private fun LoadingPhoto() {
    Column(
        Modifier.fillMaxSize().semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = EditorColors.Accent)
        Spacer(Modifier.height(12.dp))
        Text("Opening the photo…", fontSize = 13.sp, color = EditorColors.Muted)
    }
}

/** Covers the panel while the photo opens: the controls show, dimmed, and take no touches. */
@Composable
private fun LoadingShield(modifier: Modifier) {
    Box(
        modifier
            .background(EditorColors.Panel.copy(alpha = 0.6f))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false).consume()
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            },
    )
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
private fun TopBar(
    state: EditorState,
    onBack: () -> Unit,
    showHistogram: Boolean,
    onHistogram: () -> Unit,
    onSideBySide: () -> Unit,
    onImport: () -> Unit,
    onHistory: () -> Unit,
    onSave: () -> Unit,
    shareEnabled: Boolean,
    onShare: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onCopyEdits: () -> Unit,
    pasteLabel: String?,
    onPasteEdits: () -> Unit,
) {
    // Editor Style A: close, undo and redo as thin icons on the left; the menu and the white Save
    // pill on the right. History, the histogram, side by side, share and copy and paste are in the menu.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxWidth().height(64.dp).padding(start = 6.dp, end = 16.dp),
    ) {
        GlassButton(Duo.X, "Back", turnWithPhone = false, onClick = onBack)
        GlassButton(Duo.ArrowUUpLeft, "Undo", enabled = state.canUndo && !state.saving, turnWithPhone = false, onClick = onUndo)
        GlassButton(Duo.ArrowUUpRight, "Redo", enabled = state.canRedo && !state.saving, turnWithPhone = false, onClick = onRedo)
        Spacer(Modifier.weight(1f))
        Box {
            var menu by remember { mutableStateOf(false) }
            GlassButton(Duo.DotsThreeVertical, "More options", Modifier.testTag("editor_more"), turnWithPhone = false) { menu = true }
            DropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false },
                shape = RoundedCornerShape(20.dp),
                containerColor = CamColors.Card,
            ) {
                MenuRow("History and versions", Duo.ClockCounterClockwise, state.source != null && !state.saving) { menu = false; onHistory() }
                MenuRow(if (showHistogram) "Hide histogram" else "Show histogram", Duo.ChartBar, state.histogram != null) { menu = false; onHistogram() }
                MenuRow(
                    if (state.compare == CompareMode.SIDE_BY_SIDE) "Stop side by side" else "Side by side",
                    Duo.SplitHorizontal,
                    state.before != null,
                ) { menu = false; onSideBySide() }
                // Sends the photo as it is, or the saved copy of the edit (saving it first when needed).
                MenuRow("Share", Duo.Export, shareEnabled) { menu = false; onShare() }
                MenuRow("Copy edits", Duo.Copy, state.preview != null && state.edited && !state.saving) { menu = false; onCopyEdits() }
                if (pasteLabel != null) {
                    MenuRow("Paste edits", Duo.ClipboardText, state.preview != null && !state.saving) { menu = false; onPasteEdits() }
                }
                MenuRow("Open another photo", Duo.ImageSquare, !state.saving) { menu = false; onImport() }
            }
        }
        val canSave = state.source != null && !state.saving && (state.edited || state.session != null)
        if (state.saving) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(EditorColors.Accent).semantics { contentDescription = "Saving" },
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(strokeWidth = 2.dp, color = EditorColors.OnAccent, modifier = Modifier.size(18.dp))
            }
        } else {
            AccentButton("Save", height = 44.dp, side = 22.dp, enabled = canSave, onClick = onSave)
        }
    }
}

/** One line of the editor's menu, with its two-tone icon. */
@Composable
private fun MenuRow(text: String, icon: Duo, enabled: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, style = HaloType.Body) },
        leadingIcon = { DuoIcon(icon, tint = if (enabled) Color.White else Color.White.copy(alpha = 0.4f), size = 22.dp) },
        enabled = enabled,
        onClick = onClick,
    )
}

@Composable
private fun Intro(loading: Boolean, onPick: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DuoIcon(Duo.ImageSquare, tint = Color.White, accent = EditorColors.Accent, size = 56.dp)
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
private fun PhotoArea(
    state: EditorState,
    viewModel: EditorViewModel,
    look: LookChoice,
    showHistogram: Boolean,
    onToggleHistogram: () -> Unit,
    onCompareTap: () -> Unit,
    showAuto: Boolean,
    photoTitle: String?,
) {
    val density = LocalDensity.current
    var canvasSize by remember { mutableStateOf(Size.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val split = state.compare == CompareMode.SPLIT
    val sideBySide = state.compare == CompareMode.SIDE_BY_SIDE
    var splitAt by remember { mutableFloatStateOf(0.5f) }
    var holding by remember { mutableStateOf(false) }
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

    // A Display P3 photo's working pixels hold P3 values: the screen gets them labelled P3 (R-052).
    val wide = state.wideGamut
    fun shown(b: android.graphics.Bitmap?): ImageBitmap? = b?.let { WorkingGamut.forScreen(it, wide).asImageBitmap() }
    val preview = remember(state.preview, wide) { shown(state.preview) }
    val before = remember(state.before, wide) { shown(state.before) }
    val compared = remember(state.compareImage, wide) { shown(state.compareImage) } ?: before
    val detail = state.detail
    val detailImage = remember(detail, wide) { shown(detail?.bitmap) }
    val detailBefore = remember(detail, wide) { shown(detail?.before) }
    val lookShown = if (look.active) look else LookChoice()
    val lookImage = rememberLookOverlay(state.preview, lookShown, wide)
    val detailLook = rememberLookOverlay(detail?.bitmap, lookShown, wide)
    val lookAlpha = overlayAlpha(look)
    // A section's or tool's "before" keeps the look, so only that section's change shows.
    val compareLook = rememberLookOverlay(state.compareImage?.takeIf { state.compareLooked }, lookShown, wide)

    // The histogram has its own strip above the photo, so it never covers it (UX analysis §F9). The
    // strip is kept while the histogram is on, even before the first one is ready, so the photo
    // does not shrink a moment after it appears.
    Column(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = showHistogram,
            enter = expandVertically(animationSpec = motionTween(Motion.MEDIUM_MS)) + fadeIn(animationSpec = motionTween()),
            exit = shrinkVertically(animationSpec = motionTween(Motion.SHORT_MS)) + fadeOut(animationSpec = motionTween(Motion.SHORT_MS)),
        ) {
            Box(Modifier.fillMaxWidth().height(HISTOGRAM_STRIP)) {
                if (state.showClipping || state.dragging == DevelopParam.WHITES || state.dragging == DevelopParam.BLACKS) {
                    Label("Clipping shown", Modifier.align(Alignment.CenterStart).padding(start = 12.dp))
                }
                val histogram = state.histogram
                if (histogram != null) {
                    HistogramView(histogram, state.showClipping, viewModel::toggleClipping, Modifier.align(Alignment.CenterEnd).padding(end = 10.dp))
                }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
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
                                preread = withTimeoutOrNull(HOLD_TO_COMPARE_MS) {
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
                    if (compareLook != null && lookAlpha > 0f && state.compareImage != null) drawPhoto(compareLook, a, lookAlpha)
                    drawPhoto(preview, b)
                    if (lookImage != null && lookAlpha > 0f) drawPhoto(lookImage, b, lookAlpha)
                    return@Canvas
                }
                if (split && compared != null && preview != null && !holding) {
                    val lineX = rect.left + rect.width * splitAt
                    clipRect(right = lineX) {
                        drawPhoto(compared, rect)
                        if (compareLook != null && lookAlpha > 0f && state.compareImage != null) drawPhoto(compareLook, rect, lookAlpha)
                        if (detail != null && detailBefore != null) drawDetail(detailBefore, detail.area, rect, ow, oh)
                    }
                    clipRect(left = lineX) {
                        drawEdited(preview, lookImage, lookAlpha, detail, detailImage, detailLook, rect, ow, oh)
                    }
                    drawSplitLine(lineX, rect, lineWidth, handleRadius)
                } else if (showBefore) {
                    compared?.let { drawPhoto(it, rect) }
                    if (compareLook != null && lookAlpha > 0f && state.compareImage != null) drawPhoto(compareLook, rect, lookAlpha)
                    if (detail != null && detailBefore != null) drawDetail(detailBefore, detail.area, rect, ow, oh)
                } else if (preview != null) {
                    drawEdited(preview, lookImage, lookAlpha, detail, detailImage, detailLook, rect, ow, oh)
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
                Label(compareLabel(state), Modifier.align(Alignment.TopStart).padding(16.dp))
            } else if (split || sideBySide) {
                Label(compareLabel(state), Modifier.align(Alignment.TopStart).padding(16.dp))
                Label("After", Modifier.align(Alignment.TopEnd).padding(16.dp))
            } else if (!showHistogram && (state.showClipping || state.dragging == DevelopParam.WHITES || state.dragging == DevelopParam.BLACKS)) {
                Label("Clipping shown", Modifier.align(Alignment.TopStart).padding(12.dp))
            }

            // Auto on the left, the compare tools on the right, on glass over the photo.
            if (photoTitle != null && state.session == null && !split && !sideBySide && !holding) {
                // Looks: the look's name large over the photo's lower left, as in the design.
                Text(
                    photoTitle,
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = HaloType.Head.copy(shadow = PhotoShadow),
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 18.dp, end = 64.dp, bottom = 14.dp),
                )
            } else if (showAuto && state.session == null) {
                AutoPill(
                    on = state.auto?.kind == AutoKind.AUTO,
                    busy = state.autoBusy,
                    enabled = !state.autoBusy && !state.saving,
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                    onClick = { viewModel.runAuto(AutoKind.AUTO) },
                )
            }
            // Editor Style A: one compare icon at the photo's lower right. Hold it to see the original;
            // tap it for the before and after screen.
            CompareButton(
                enabled = state.before != null,
                open = split || sideBySide,
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                onHold = { holding = it },
                onTap = onCompareTap,
            )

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
}

/** Height of the strip above the photo that holds the histogram. */
private val HISTOGRAM_STRIP = 72.dp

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

private fun DrawScope.drawPhoto(image: ImageBitmap, rect: Rect, alpha: Float = 1f) {
    drawImage(
        image = image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset(rect.left.roundToInt(), rect.top.roundToInt()),
        dstSize = IntSize(rect.width.roundToInt(), rect.height.roundToInt()),
        alpha = alpha,
        filterQuality = FilterQuality.High,
    )
}

/** Draws the sharper full-size patch over the part of the photo it covers. */
private fun DrawScope.drawDetail(image: ImageBitmap, area: PhotoBox, rect: Rect, ow: Int, oh: Int, alpha: Float = 1f) {
    if (ow <= 0 || oh <= 0) return
    val sx = rect.width / ow
    val sy = rect.height / oh
    drawPhoto(image, Rect(rect.left + area.left * sx, rect.top + area.top * sy, rect.left + area.right * sx, rect.top + area.bottom * sy), alpha)
}

/**
 * The edited photo: the preview, the look over it at its intensity ([look] is the preview through
 * the look at full strength), and the sharper zoomed-in patch with its own look copy.
 */
private fun DrawScope.drawEdited(
    preview: ImageBitmap,
    look: ImageBitmap?,
    lookAlpha: Float,
    detail: DetailPatch?,
    detailImage: ImageBitmap?,
    detailLook: ImageBitmap?,
    rect: Rect,
    ow: Int,
    oh: Int,
) {
    drawPhoto(preview, rect)
    if (look != null && lookAlpha > 0f) drawPhoto(look, rect, lookAlpha)
    // While the patch's look copy is being made, the patch waits, so no square without the look shows.
    val lookOn = look != null && lookAlpha > 0f
    if (detail != null && detailImage != null && (!lookOn || detailLook != null)) {
        drawDetail(detailImage, detail.area, rect, ow, oh)
        if (detailLook != null && lookAlpha > 0f) drawDetail(detailLook, detail.area, rect, ow, oh, lookAlpha)
    }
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

/** A 48 dp glass disc over the photo; [selected] fills it with the accent. */
@Composable
private fun RoundButton(
    icon: Duo,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    selected: Boolean = false,
) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (selected) Color.White else Color.Transparent)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        val ink = when {
            selected -> EditorColors.OnAccent
            enabled -> EditorColors.Ink
            else -> EditorColors.Ink.copy(alpha = 0.3f)
        }
        DuoIcon(icon, tint = ink, size = if (selected) 24.dp else 28.dp)
    }
}

/**
 * The compare icon on the photo: held, it shows the photo as it was (after a short moment, so a tap
 * does not flash the original); tapped, it opens or closes the before and after screen.
 */
@Composable
private fun CompareButton(enabled: Boolean, open: Boolean, modifier: Modifier, onHold: (Boolean) -> Unit, onTap: () -> Unit) {
    val hold by rememberUpdatedState(onHold)
    val tap by rememberUpdatedState(onTap)
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (open) Color.White else Color.Transparent)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        kotlinx.coroutines.coroutineScope {
                            val shown = launch {
                                delay(HOLD_DELAY_MS)
                                hold(true)
                            }
                            try {
                                tryAwaitRelease()
                            } finally {
                                shown.cancel()
                                hold(false)
                            }
                        }
                    },
                    onTap = { tap() },
                )
            }
            .semantics {
                contentDescription = if (open) "Close before and after" else "Before and after. Hold to compare"
                role = Role.Button
                if (enabled) onClick(label = if (open) "Close before and after" else "Open before and after") { tap(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        DuoIcon(
            Duo.SplitHorizontal,
            tint = when {
                open -> EditorColors.OnAccent
                enabled -> EditorColors.Ink
                else -> EditorColors.Ink.copy(alpha = 0.3f)
            },
            size = if (open) 24.dp else 28.dp,
        )
    }
}

/** How long the compare icon is held before the original shows. */
private const val HOLD_DELAY_MS = 150L

/** Shows the photo as it was while it is held. */
@Composable
private fun HoldButton(icon: Duo, description: String, enabled: Boolean, onHold: (Boolean) -> Unit) {
    val hold by rememberUpdatedState(onHold)
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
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
            }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        DuoIcon(
            icon,
            tint = if (enabled) EditorColors.Ink else EditorColors.Ink.copy(alpha = 0.3f),
            accent = EditorColors.Accent.copy(alpha = if (enabled) 1f else 0.3f),
            size = 22.dp,
        )
    }
}

/** The one-tap Auto on the photo: a glass pill that lights up while Auto is applied. */
@Composable
private fun AutoPill(on: Boolean, busy: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(if (on) Color.White else Color.Transparent)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Auto adjust the photo", onClick = onClick)
            .semantics { if (on) stateDescription = "On" }
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (on) EditorColors.OnAccent else Color.White
        if (busy) {
            CircularProgressIndicator(strokeWidth = 2.dp, color = ink, modifier = Modifier.size(16.dp))
        } else {
            DuoIcon(Duo.Sparkle, tint = ink, accent = if (on) EditorColors.OnAccent else EditorColors.Accent, size = 20.dp)
        }
        Text("Auto", style = if (on) HaloType.Label else HaloType.Label.copy(shadow = PhotoShadow), color = ink.copy(alpha = if (enabled || on) 1f else 0.5f))
    }
}

@Composable
private fun Label(text: String, modifier: Modifier) {
    // Style A: white text with a soft shadow on the photo, no pill behind it.
    Text(
        text,
        color = Color.White,
        style = HaloType.Label.copy(shadow = PhotoShadow),
        modifier = modifier,
    )
}

@Composable
private fun BusyPill(label: String, progress: Float?, modifier: Modifier) {
    Row(
        modifier
            .clip(CircleShape)
            .background(EditorColors.Chip)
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
            .clickable(onClick = onDismiss)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

internal fun EditTool.icon(): Duo = when (this) {
    EditTool.SKIN_SMOOTH -> Duo.FlowerLotus
    EditTool.BLEMISHES -> Duo.Bandaids
    EditTool.SKIN_TONE -> Duo.Palette
    EditTool.REDNESS -> Duo.Drop
    EditTool.DARK_CIRCLES -> Duo.Moon
    EditTool.TEETH -> Duo.Smiley
    EditTool.EYES -> Duo.Eye
    EditTool.EYE_SIZE -> Duo.MagnifyingGlass
    EditTool.SLIM -> Duo.ArrowsIn
    EditTool.FACE_LIGHT -> Duo.Sun
    EditTool.RELIGHT -> Duo.Lightbulb
    EditTool.CONTOUR -> Duo.Gradient
    EditTool.RETOUCH -> Duo.MagicWand
    EditTool.MAKEUP -> Duo.PaintBrush
    EditTool.TEETH_FIX -> Duo.Sparkle
    EditTool.HAIR -> Duo.User
    EditTool.FIRM -> Duo.CaretUp
    EditTool.DOUBLE_CHIN -> Duo.CaretDown
    EditTool.NOSE -> Duo.Polygon
    EditTool.FACE_VOLUME -> Duo.ArrowsOut
    EditTool.HEAD_SIZE -> Duo.FrameCorners
    EditTool.BODY_SLIM -> Duo.PersonSimpleRun
    EditTool.EXPOSURE -> Duo.Aperture
    EditTool.BRIGHTNESS -> Duo.SunDim
    EditTool.CONTRAST -> Duo.CircleHalf
    EditTool.HIGHLIGHTS -> Duo.Sun
    EditTool.SHADOWS -> Duo.Moon
    EditTool.WHITES -> Duo.SunHorizon
    EditTool.BLACKS -> Duo.MoonStars
    EditTool.VIBRANCE -> Duo.Sparkle
    EditTool.TEXTURE -> Duo.Intersect
    EditTool.CLARITY -> Duo.CubeFocus
    EditTool.DEHAZE -> Duo.Cloud
    EditTool.NOISE_REDUCTION -> Duo.Waveform
    EditTool.COLOR_NOISE -> Duo.CirclesFour
    EditTool.VIGNETTE -> Duo.SelectionBackground
    EditTool.GRAIN -> Duo.DotsNine
    EditTool.DEFRINGE -> Duo.Prohibit
    EditTool.HALATION -> Duo.StarFour
    EditTool.MOIRE -> Duo.GridFour
    EditTool.SATURATION -> Duo.DropHalf
    EditTool.WARMTH -> Duo.ThermometerSimple
    EditTool.TINT -> Duo.Swatches
    EditTool.SHARPEN -> Duo.Triangle
    EditTool.AI_DENOISE -> Duo.MagicWand
    EditTool.AI_UPSCALE_2X -> Duo.ArrowsOut
    EditTool.AI_UPSCALE_4X -> Duo.FrameCorners
    EditTool.AI_ERASE -> Duo.Eraser
    EditTool.HEAL -> Duo.Bandaids
    EditTool.REMOVE -> Duo.Eraser
    EditTool.LENS_BLUR -> Duo.CirclesThreePlus
}

/** What to do with the brush for each tool, in plain words. */
/**
 * Where a Light, Colour or Detail tool works (spec B-49): the AI areas first (Subject, Sky,
 * People…, found on the phone like Lightroom's Select Subject), then the drawn ones (gradients,
 * oval, tonal ranges), as two rows so neither list gets long.
 */
@Composable
private fun AreaChips(selected: com.presetcam.domain.edit.EditArea, enabled: Boolean, onPick: (com.presetcam.domain.edit.EditArea) -> Unit) {
    val (ai, drawn) = com.presetcam.domain.edit.EditArea.entries.partition { it.isAi }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("Select" to ai, "Area" to drawn).forEach { (title, areas) ->
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, fontSize = 11.sp, color = EditorColors.Ink.copy(alpha = 0.6f), modifier = Modifier.padding(end = 2.dp))
                areas.forEach { area ->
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
    EditTool.HEAL -> "Paint over the spot, a little wider than it"
    EditTool.REMOVE -> "Paint over the object and its shadow"
    EditTool.BODY_SLIM -> "Paint over the waist, arm or leg to slim it"
    else -> "Paint where you want the change"
}

/**
 * A row of tools. When the panel comes back after a tool was used, the row is where it was with
 * that tool in the middle ([lastTool]). [groupStart] marks the tools that begin a new group, with a
 * thin divider before them.
 */
@Composable
private fun ToolPicker(
    state: EditorState,
    viewModel: EditorViewModel,
    tools: List<EditTool>,
    listState: LazyListState,
    lastTool: EditTool?,
    showModels: Boolean,
    groupStart: (EditTool) -> Boolean = { false },
) {
    val applied = remember(state.history.steps) { state.history.steps.map { it.tool }.toSet() }
    LaunchedEffect(lastTool) {
        val index = tools.indexOf(lastTool)
        if (index < 0) return@LaunchedEffect
        // Wait for the row's first layout, bring the tool to the start, then back by half the free space.
        snapshotFlow { listState.layoutInfo.viewportSize.width }.first { it > 0 }
        listState.scrollToItem(index)
        val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return@LaunchedEffect
        val shift = EditorSections.centreShiftPx(listState.layoutInfo.viewportSize.width, item.size)
        if (shift > 0) listState.scrollBy(-shift.toFloat())
    }
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxWidth().background(EditorColors.Panel),
    ) {
        items(tools, key = { it.name }) { tool ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (groupStart(tool)) {
                    Box(Modifier.padding(horizontal = 6.dp).size(width = 1.dp, height = 44.dp).background(EditorColors.Track))
                }
                ToolItem(
                    icon = tool.icon(),
                    label = tool.label,
                    dimmed = state.unavailable(tool) != null,
                    applied = tool in applied,
                    onClick = { viewModel.openTool(tool) },
                )
            }
        }
        if (showModels) {
            item(key = "models") {
                ToolItem(Duo.DownloadSimple, "Models", dimmed = false, applied = false) { viewModel.showModels(true) }
            }
        }
    }
}

/**
 * The editor's tab bar: Looks, Adjust, Portrait, AI and Crop (UX analysis §F9). The tabs share the
 * width equally, so none is pushed off a narrow screen; TalkBack says "Adjust, tab, selected, 2 of 5".
 */
/** The editor's sections on one glass pill along the bottom; the one in use sits on a lighter segment. */
@Composable
private fun SectionTabs(selected: EditorSection, cropEnabled: Boolean, onSelect: (EditorSection) -> Unit) {
    // Editor Style A: the sections as text with no box around the row; the open one is a white pill.
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(top = 6.dp, bottom = 8.dp)
            .height(48.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EditorSection.entries.forEach { section ->
            val on = section == selected
            val enabled = section != EditorSection.CROP || cropEnabled
            Box(
                Modifier
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(if (on) Color.White else Color.Transparent)
                    .selectable(selected = on, enabled = enabled, role = Role.Tab) { onSelect(section) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                // One size for all five, as in the design; only a very large font shrinks the last.
                FitText(
                    section.label,
                    size = 14.sp,
                    weight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    color = when {
                        on -> EditorColors.OnAccent
                        enabled -> EditorColors.Ink
                        else -> EditorColors.Ink.copy(alpha = 0.35f)
                    },
                )
            }
        }
    }
}

/**
 * Adjust's segmented row: Light, Colour, Effects and Detail, the develop tabs. A dot marks a
 * group with changes.
 */
@Composable
private fun AdjustSegments(state: EditorState, onSelect: (EditorTab) -> Unit) {
    SegmentRow(
        labels = EditorSections.adjustTabs.map { it.label },
        selected = EditorSections.adjustTabs.indexOf(state.tab),
        marked = EditorSections.adjustTabs.map { tab -> tab.developGroup?.let { !state.settings.isDefault(it) } ?: false },
        onSelect = { onSelect(EditorSections.adjustTabs[it]) },
    )
}

/**
 * Group tabs (Light, Colour, Effects, Detail; Skin, Face shape ...) in editor Style A: text, the one
 * in use a white pill with near-black text. A changed group says so to TalkBack.
 */
@Composable
private fun SegmentRow(labels: List<String>, selected: Int, marked: List<Boolean>, onSelect: (Int) -> Unit) {
    // Centred when the tabs fit; scrolls sideways when they do not.
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            val changed = marked.getOrElse(i) { false }
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .selectable(selected = on, role = Role.Tab) { onSelect(i) }
                    .semantics { if (changed) stateDescription = if (on) "Selected, changed" else "Changed" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontSize = 14.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    color = if (on) EditorColors.OnAccent else EditorColors.Ink,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (on) Color.White else Color.Transparent)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    } }
}

/**
 * Portrait: the tools in one row ordered by group (Skin, Face shape, Makeup, Body), with the
 * groups as a segmented row above. A segment scrolls the row to its group; scrolling the row
 * moves the segment, so every tool is still one swipe away.
 */
@Composable
private fun PortraitPanel(state: EditorState, viewModel: EditorViewModel, listState: LazyListState, lastTool: EditTool?, modifier: Modifier) {
    val tools = remember { EditorSections.portraitOrder(EditorTools.onTab(EditorTab.PORTRAIT)) }
    val groups = remember(tools) { PortraitGroup.entries.filter { g -> tools.any { EditorSections.groupOf(it) == g } } }
    val applied = remember(state.history.steps) { state.history.steps.associate { it.tool to it.intensity } }
    // Editor Style A: the groups (Skin, Face shape, Makeup, Body) as text tabs, then the group's
    // tools in one row that scrolls sideways: a thin icon, the name and the amount applied.
    var groupIndex by rememberSaveable { mutableIntStateOf(lastTool?.let { groups.indexOf(EditorSections.groupOf(it)) }?.coerceAtLeast(0) ?: 0) }
    val group = groups.getOrElse(groupIndex) { groups.first() }
    Column(modifier) {
        SegmentRow(
            labels = groups.map { it.label },
            selected = groupIndex,
            marked = groups.map { g -> g.tools.any { it in applied } },
            onSelect = { groupIndex = it },
        )
        ToolStrip(portraitStrip(tools, group, state, applied, lastTool, viewModel::openTool))
        PanelNote(
            if (state.faces == 0) "No face found. Auto needs a face; Manual paints the change by hand."
            else "Tap a tool, then set how much. Hold the compare icon to see the photo without.",
            Modifier.weight(1f),
        )
    }
}

/** The tools of [group] for the tool row; [selected] sits on the white disc. */
private fun portraitStrip(
    tools: List<EditTool>,
    group: PortraitGroup,
    state: EditorState,
    applied: Map<EditTool, Int>,
    selected: EditTool?,
    onPick: (EditTool) -> Unit,
): List<StripTool> = tools.filter { EditorSections.groupOf(it) == group }.map { t ->
    val amount = applied[t]
    StripTool(
        key = t.name,
        icon = t.icon(),
        label = t.label,
        value = amount?.let { if (t.bipolar && it > 0) "+$it" else "$it" } ?: "0",
        selected = t == selected,
        changed = amount != null,
        dimmed = state.unavailable(t) != null,
        description = t.label,
        onClick = { onPick(t) },
    )
}

/**
 * The develop tab's local tools in a sheet (UX analysis §F9 "Area…"): a light, colour or detail
 * change limited to an area, and the fixes for fringes, moiré and glow. In a sheet of their own
 * they no longer sit as a second row of the slider names under the sliders.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AreaToolsSheet(state: EditorState, onDismiss: () -> Unit, onOpen: (EditTool) -> Unit) {
    val tools = EditorTools.onTab(state.tab)
    val applied = remember(state.history.steps) { state.history.steps.map { it.tool }.toSet() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = EditorColors.Panel,
        contentColor = EditorColors.Ink,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text("${state.tab.label}: area and fixes", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(4.dp))
            Text(
                "Change part of the photo only: pick a tool, then choose the area or paint it.",
                fontSize = 13.sp,
                color = EditorColors.Muted,
            )
            Spacer(Modifier.height(12.dp))
            tools.chunked(AREA_COLUMNS).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { tool ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            ToolItem(
                                icon = tool.icon(),
                                label = tool.label,
                                dimmed = state.unavailable(tool) != null,
                                applied = tool in applied,
                                onClick = { onOpen(tool) },
                            )
                        }
                    }
                    repeat(AREA_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

private const val AREA_COLUMNS = 4

@Composable
private fun ToolItem(icon: Duo, label: String, dimmed: Boolean, applied: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            // Long names ("Noise reduction", "Colour noise") widen their own item instead of being cut.
            .widthIn(min = 70.dp)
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
                    // Style A: no disc behind a tool; a white disc once it is applied.
                    .background(if (applied) Color.White else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                DuoIcon(icon, tint = if (applied) EditorColors.OnAccent else EditorColors.Ink, size = if (applied) 22.dp else 28.dp)
            }
            if (applied) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(EditorColors.Accent))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            maxLines = 1,
            softWrap = false,
            color = if (applied) EditorColors.Accent else EditorColors.Ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}

/**
 * The open tool: mode, strength, brush and the cancel / apply bar. It fills the panel; its
 * controls scroll if they do not fit, and the cancel / apply bar stays at the bottom.
 */
@Composable
private fun ToolPanel(state: EditorState, session: ToolSession, viewModel: EditorViewModel, modifier: Modifier = Modifier) {
    val step = session.step
    val tool = step.tool
    val manual = step.mode == ToolMode.MANUAL
    val portrait = tool.tab == EditorTab.PORTRAIT
    Column(modifier.background(EditorColors.Panel)) {
        if (portrait) {
            // The group's tools stay in view with this one on the white disc; picking another
            // applies this one first, as moving on in the stock editor keeps the change.
            val tools = remember { EditorSections.portraitOrder(EditorTools.onTab(EditorTab.PORTRAIT)) }
            val applied = remember(state.history.steps) { state.history.steps.associate { it.tool to it.intensity } + (tool to step.intensity) }
            ToolStrip(
                portraitStrip(tools, EditorSections.groupOf(tool), state, applied, tool) { next ->
                    if (next != tool) {
                        viewModel.applyTool()
                        if (viewModel.state.value.session == null) viewModel.openTool(next)
                    }
                },
                Modifier.padding(top = 6.dp),
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(if (portrait) 2.dp else 12.dp))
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

            IntensityRuler("${tool.label} strength", step.intensity, tool.minIntensity, tool.bipolar, tool.defaultIntensity, enabled = !state.saving, onChange = viewModel::setIntensity)

            if (EditStep.hasDetail(tool)) {
                Text(
                    "Real texture",
                    fontSize = 12.sp,
                    color = EditorColors.Muted,
                    modifier = Modifier.padding(top = 4.dp),
                )
                IntensityRow("Real texture", step.detail, 0, false, enabled = !state.saving, onChange = viewModel::setDetail)
            }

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
        }

        Row(
            Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = viewModel::cancelTool) {
                DuoIcon(Duo.X, Modifier.semantics { contentDescription = "Cancel ${tool.label}" }, tint = EditorColors.Ink)
            }
            Text(
                tool.label,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = viewModel::applyTool, enabled = !state.saving && !state.toolFailed) {
                DuoIcon(Duo.Check, Modifier.semantics { contentDescription = "Apply ${tool.label}" }, tint = EditorColors.Accent)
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

/**
 * A tool's strength on the straight ruler of editor Style A: drag the ticks, double tap to go back
 * to the tool's starting amount. [label] is what TalkBack says it sets.
 */
@Composable
private fun IntensityRuler(label: String, value: Int, minValue: Int, bipolar: Boolean, start: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    // The ruler follows the finger at once; the photo re-renders a moment later.
    var local by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val shown = local.roundToInt()
    val text = if (bipolar && shown > 0) "+$shown" else "$shown"
    ValueRuler(
        label = label,
        valueText = text,
        value = local,
        low = minValue.toFloat(),
        high = 100f,
        default = start.toFloat().coerceIn(minValue.toFloat(), 100f),
        snap = { it.roundToInt().toFloat() },
        enabled = enabled,
        onStart = {},
        onMove = {
            local = it
            onChange(it.roundToInt())
        },
        onEnd = {},
        onReset = {
            local = start.toFloat()
            onChange(start)
        },
        onType = null,
    )
}

/** [label] is what a screen reader says the slider sets; the number beside it is read as its value (R-061). */
@Composable
private fun IntensityRow(label: String, value: Int, minValue: Int, bipolar: Boolean, enabled: Boolean, onChange: (Int) -> Unit) {
    // The slider follows the finger at once; the photo re-renders a moment later.
    var local by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val shown = local.roundToInt()
    val text = if (bipolar && shown > 0) "+$shown" else "$shown"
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
            modifier = Modifier.weight(1f).semantics {
                contentDescription = label
                stateDescription = text
            },
        )
        Text(
            text,
            modifier = Modifier.width(44.dp).clearAndSetSemantics { },
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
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
            modifier = Modifier.weight(1f).semantics { contentDescription = "Brush size" },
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
            .background(if (selected) Color.White else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = if (selected) EditorColors.OnAccent else EditorColors.Ink, modifier = Modifier.size(22.dp))
    }
}

@Composable
internal fun accentSlider() = SliderDefaults.colors(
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

/** How long a still finger on the photo waits before showing "before": quicker than a long press. */
private const val HOLD_TO_COMPARE_MS = 200L
