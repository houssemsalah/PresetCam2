package com.presetcam.ui.editor

import com.presetcam.ui.halo.Duo
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import com.presetcam.ui.theme.Motion
import com.presetcam.ui.theme.motionTween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.develop.DevelopGroup
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSection
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.domain.develop.Histogram
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * The sliders of one develop group, Lightroom style: the value is shown as you drag, a slow
 * drag moves in fine steps, a double tap resets the slider and a tap on the value lets you
 * type it. Sliders under a parent (vignette midpoint, sharpening radius ...) appear once the
 * parent is used. Light has Auto and Enhance; Colour has white balance and, behind one "More"
 * row, its own screens for the colour mix, grading and black and white (UX analysis §F10).
 *
 * The group's name is not repeated here: the Adjust tab's segmented row above says it. The panel
 * fills the height it is given and scrolls inside, so the photo keeps its size whatever the tab.
 * [onOpenArea] opens the group's local tools (area-limited adjustments and fixes) when it has any.
 */
@Composable
internal fun DevelopPanel(
    state: EditorState,
    group: DevelopGroup,
    viewModel: EditorViewModel,
    modifier: Modifier = Modifier,
    onOpenArea: (() -> Unit)? = null,
) {
    var typing by remember { mutableStateOf<DevelopParam?>(null) }
    val section = when (group) {
        DevelopGroup.COLOR -> state.colourSection
        DevelopGroup.LIGHT -> state.lightSection
        else -> DevelopSection.BASIC
    }
    val hasSections = DevelopSection.of(group).size > 1
    val basics = DevelopParam.inGroup(group)
    val resetEnabled = when {
        hasSections && section == DevelopSection.BASIC -> basics.any { state.settings[it] != it.default }
        hasSections -> !state.settings.isDefault(section)
        else -> !state.settings.isDefault(group)
    }
    val resetBasics: () -> Unit = {
        when {
            hasSections && section == DevelopSection.BASIC ->
                viewModel.applySettings("Reset ${group.label}", basics.associateWith { it.default })
            hasSections -> viewModel.resetSection(section)
            else -> viewModel.resetGroup(group)
        }
    }
    if (section == DevelopSection.BASIC) {
        // Editor Style A: the group's tools in one row (icon, name, value) and a straight ruler for
        // the one in use; the group's other screens, area tools and reset are at the row's end.
        BasicTools(
            group = group,
            state = state,
            viewModel = viewModel,
            onOpenArea = onOpenArea,
            resetEnabled = resetEnabled && !state.saving,
            onReset = resetBasics,
            onType = { typing = it },
            modifier = modifier,
        )
        typing?.let { p ->
            TypeValueDialog(p, state.settings, onDismiss = { typing = null }) { v ->
                typing = null
                viewModel.setSlider(p, v)
            }
        }
        return
    }
    Column(modifier.fillMaxWidth().background(EditorColors.Panel)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (section != DevelopSection.BASIC) {
                // Inside a section of its own (Tone curve, Profile, Colour mix ...): the way back, and where you are.
                PanelChip(
                    text = group.label,
                    icon = Duo.ArrowLeft,
                    onClick = { viewModel.selectSection(group, DevelopSection.BASIC) },
                )
                Text(section.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
            } else if (onOpenArea != null) {
                PanelChip(text = "Area & fixes…", icon = Duo.PaintBrush, enabled = !state.saving, onClick = onOpenArea)
            }
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = {
                    when {
                        hasSections && section == DevelopSection.BASIC ->
                            viewModel.applySettings("Reset ${group.label}", basics.associateWith { it.default })
                        hasSections -> viewModel.resetSection(section)
                        else -> viewModel.resetGroup(group)
                    }
                },
                enabled = resetEnabled && !state.saving,
            ) {
                Text("Reset", fontSize = 13.sp)
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f, fill = true)
                .verticalScroll(rememberScrollState())
                // Room under the last slider, so it never sits flush on the tab row.
                .padding(bottom = 16.dp),
        ) {
            val onType: (DevelopParam) -> Unit = { typing = it }
            when (section) {
                DevelopSection.MIX -> ColourMixPanel(state, viewModel, onType)
                DevelopSection.GRADING -> GradingPanel(state, viewModel, onType)
                DevelopSection.MONO -> MonoPanel(state, viewModel, onType)
                DevelopSection.CURVE -> CurvePanel(state, viewModel, onType)
                DevelopSection.PROFILE -> ProfilePanel(state, viewModel, onType)
                DevelopSection.BASIC -> {
                    if (group == DevelopGroup.LIGHT) AutoRow(state, viewModel)
                    if (group == DevelopGroup.COLOR) WhiteBalanceRow(state, viewModel)
                    ParamSliders(DevelopParam.inGroup(group), state, viewModel, onType)
                    if (hasSections) MoreSectionsRow(group, state, viewModel)
                }
            }
        }
    }
    typing?.let { p ->
        TypeValueDialog(p, state.settings, onDismiss = { typing = null }) { v ->
            typing = null
            viewModel.setSlider(p, v)
        }
    }
}

/**
 * [params] as sliders, each child slider shown only once its parent is used. Children open and
 * close with a short expand and fade once the finger lifts (UX analysis C4), never during the
 * drag, so nothing moves under the finger.
 */
@Composable
internal fun ParamSliders(params: List<DevelopParam>, state: EditorState, viewModel: EditorViewModel, onType: (DevelopParam) -> Unit) {
    // Whether each parent's children were showing when its current drag began. A plain map, not
    // state: it is only read back in the pass that a drag or a value change recomposes anyway.
    val shownAtDragStart = remember { HashMap<DevelopParam, Boolean>() }
    val sizeIn = motionTween<IntSize>(Motion.MEDIUM_MS, Motion.EmphasizedDecelerate)
    val sizeOut = motionTween<IntSize>(Motion.SHORT_MS, Motion.EmphasizedAccelerate)
    val fadeInSpec = motionTween<Float>(Motion.MEDIUM_MS, Motion.Standard)
    val fadeOutSpec = motionTween<Float>(Motion.SHORT_MS, Motion.Standard)
    params.forEach { p ->
        val parent = p.parent
        if (parent == null) {
            ParamSlider(p, state, viewModel, onType)
            return@forEach
        }
        val used = state.settings[parent] != parent.default
        val dragging = state.dragging == parent
        val visible = ChildSliders.visible(used, dragging, shownAtDragStart[parent] ?: used)
        if (!dragging) shownAtDragStart[parent] = used
        key(p) {
            AnimatedVisibility(
                visible = visible,
                enter = expandVertically(animationSpec = sizeIn, expandFrom = Alignment.Top) + fadeIn(animationSpec = fadeInSpec),
                exit = shrinkVertically(animationSpec = sizeOut, shrinkTowards = Alignment.Top) + fadeOut(animationSpec = fadeOutSpec),
            ) {
                ParamSlider(p, state, viewModel, onType)
            }
        }
    }
}

/**
 * When a parent's child sliders (sharpening radius, vignette midpoint ...) show. They follow the
 * parent's value, but never change while the parent is being dragged: the panel keeps the layout
 * it had when the finger went down, so the slider never moves under the finger. They appear or
 * go once it lifts.
 */
internal object ChildSliders {
    fun visible(parentUsed: Boolean, draggingParent: Boolean, shownWhenDragStarted: Boolean): Boolean =
        if (draggingParent) shownWhenDragStarted else parentUsed
}

/** One develop setting's slider, wired to the editor; [track] colours the track (Temp, Tint, the mixers). */
@Composable
internal fun ParamSlider(
    p: DevelopParam,
    state: EditorState,
    viewModel: EditorViewModel,
    onType: (DevelopParam) -> Unit,
    label: String = p.label,
    track: List<Color>? = trackFor(p),
    indent: Boolean = p.parent != null,
) {
    ValueSlider(
        label = label,
        valueText = p.format(state.settings[p]) + p.unit,
        value = state.settings[p],
        low = p.min,
        high = p.max,
        default = p.default,
        snap = p::snap,
        active = state.dragging == p,
        enabled = !state.saving,
        indent = indent,
        track = track,
        onStart = { viewModel.startSlider(p) },
        onMove = { viewModel.moveSlider(p, it) },
        onEnd = { viewModel.endSlider(p) },
        onReset = { viewModel.setSlider(p, p.default) },
        onType = { onType(p) },
    )
}

/** Below this speed (dp per second), measured over the last part of the drag, a drag moves the value in fine steps. */
private const val SLOW_DRAG_DP_S = 120f
private const val FINE_FACTOR = 0.2f
private const val DOUBLE_TAP_MS = 300L

/** The drag speed is judged over this much of the latest movement, so a drag that starts slowly can still speed up. */
private const val SPEED_WINDOW_MS = 100L

/** A finger this close to either end of the track (dp) takes the slider all the way there. */
private const val END_SNAP_DP = 6f

/**
 * A Lightroom-style slider: [value] in [min]..[max], filled from [default]. A slow drag moves
 * in fine steps, a fast one follows the finger, and reaching the end of the track reaches the
 * end of the range. Double tap resets; a tap on the value lets you type it.
 */
@Composable
internal fun ValueSlider(
    label: String,
    valueText: String,
    value: Float,
    low: Float,
    high: Float,
    default: Float,
    snap: (Float) -> Float,
    active: Boolean,
    enabled: Boolean,
    onStart: () -> Unit,
    onMove: (Float) -> Unit,
    onEnd: () -> Unit,
    onReset: () -> Unit,
    onType: (() -> Unit)?,
    indent: Boolean = false,
    track: List<Color>? = null,
) {
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(value)
    val move by rememberUpdatedState(onMove)
    val start by rememberUpdatedState(onStart)
    val end by rememberUpdatedState(onEnd)
    val reset by rememberUpdatedState(onReset)
    var lastTap by remember { mutableLongStateOf(0L) }
    var fine by remember { mutableStateOf(false) }
    val changed = snap(value) != default

    Column(Modifier.fillMaxWidth().padding(start = if (indent) 32.dp else 16.dp, end = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(22.dp)) {
            Text(
                label,
                fontSize = if (indent) 12.sp else 13.sp,
                color = if (changed || active) EditorColors.Ink else EditorColors.Muted,
                modifier = Modifier.weight(1f),
            )
            if (active && fine) {
                Text("Fine", fontSize = 10.sp, color = EditorColors.Accent, modifier = Modifier.padding(end = 8.dp))
            }
            Text(
                valueText,
                fontSize = 13.sp,
                fontWeight = if (changed) FontWeight.SemiBold else FontWeight.Normal,
                color = if (changed || active) EditorColors.Accent else EditorColors.Muted,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = enabled && onType != null) { onType?.invoke() }
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(30.dp)
                // A real slider for TalkBack and UI automation: its name, value and range, and it can be set.
                .semantics {
                    contentDescription = "$label slider"
                    stateDescription = valueText
                    progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(low, high), low..high)
                    if (enabled) {
                        setProgress { target ->
                            start()
                            move(snap(target.coerceIn(low, high)))
                            end()
                            true
                        }
                    }
                }
                .pointerInput(low, high, default, enabled) {
                    if (!enabled) return@pointerInput
                    val slop = viewConfiguration.touchSlop
                    val slowPx = SLOW_DRAG_DP_S * density
                    val endPx = END_SNAP_DP * density
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var dragging = false
                        var travelled = 0f
                        var v = current
                        var lastSide = sign(snap(v) - default)
                        val width = max(1f, size.width.toFloat())
                        // Recent movement, to judge speed over the last moment rather than the whole drag.
                        val times = ArrayDeque<Long>()
                        val moves = ArrayDeque<Float>()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val dx = change.positionChange().x
                            if (!change.pressed) {
                                // The lift can carry the last bit of movement: count it, so a quick
                                // flick to the edge still lands at the end of the range.
                                if (dragging && dx != 0f) {
                                    v = SliderDrag.step(v, dx, change.position.x, width, low, high, fine, endPx, FINE_FACTOR)
                                    move(v)
                                }
                                break
                            }
                            if (change.isConsumed && !dragging) break
                            if (!dragging) {
                                travelled += dx
                                if (abs(travelled) > slop) {
                                    dragging = true
                                    start()
                                }
                            }
                            if (dragging) {
                                val now = change.uptimeMillis
                                times.addLast(now)
                                moves.addLast(dx)
                                while (times.size > 1 && now - times.first() > SPEED_WINDOW_MS) {
                                    times.removeFirst()
                                    moves.removeFirst()
                                }
                                val span = max(16L, now - times.first() + max(1L, change.uptimeMillis - change.previousUptimeMillis))
                                val speed = abs(moves.sum()) / span * 1000f
                                fine = speed < slowPx
                                // A finger that reaches an end of the track reaches that end of the range.
                                v = SliderDrag.step(v, dx, change.position.x, width, low, high, fine, endPx, FINE_FACTOR)
                                val side = sign(snap(v) - default)
                                if (side != lastSide) {
                                    // A tick when the slider passes its default.
                                    if (lastSide != 0f || side == 0f) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    lastSide = side
                                }
                                move(v)
                                change.consume()
                            }
                        }
                        if (dragging) {
                            fine = false
                            end()
                        } else {
                            val now = down.uptimeMillis
                            if (now - lastTap < DOUBLE_TAP_MS) {
                                lastTap = 0L
                                reset()
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else {
                                lastTap = now
                            }
                        }
                    }
                },
        ) {
            drawTrack(low, high, default, value, active, changed, track)
        }
    }
}

private fun DrawScope.drawTrack(low: Float, high: Float, default: Float, value: Float, active: Boolean, changed: Boolean, track: List<Color>?) {
    val cy = size.height / 2f
    val h = (if (track != null) 4.dp else 3.dp).toPx()
    val range = high - low
    fun x(v: Float) = (v - low) / range * size.width
    val corner = androidx.compose.ui.geometry.CornerRadius(h)
    if (track != null) {
        drawRoundRect(Brush.horizontalGradient(track), topLeft = Offset(0f, cy - h / 2f), size = Size(size.width, h), cornerRadius = corner)
    } else {
        drawRoundRect(EditorColors.Track, topLeft = Offset(0f, cy - h / 2f), size = Size(size.width, h), cornerRadius = corner)
    }
    val from = x(default)
    val to = x(value)
    if (track == null && abs(to - from) > 0.5f) {
        drawRect(EditorColors.Accent, topLeft = Offset(minOf(from, to), cy - h / 2f), size = Size(abs(to - from), h))
    }
    if (low < 0f || default != low) {
        drawLine(EditorColors.Muted, Offset(from, cy - 6.dp.toPx()), Offset(from, cy + 6.dp.toPx()), strokeWidth = 1.dp.toPx())
    }
    val r = (if (active) 10.dp else 8.dp).toPx()
    drawCircle(Color.Black.copy(alpha = 0.3f), radius = r + 1.5f, center = Offset(to, cy + 1f))
    drawCircle(if (changed || active) EditorColors.Accent else EditorColors.Ink, radius = r, center = Offset(to, cy))
    if (track != null) drawCircle(Color.White, radius = r, center = Offset(to, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
}

@Composable
private fun TypeValueDialog(param: DevelopParam, settings: DevelopSettings, onDismiss: () -> Unit, onDone: (Float) -> Unit) {
    var text by remember(param) { mutableStateOf(param.format(settings[param]).removePrefix("+")) }
    val parsed = param.parse(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(DevelopSettings.fullLabel(param)) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(8) },
                    singleLine = true,
                    isError = parsed == null,
                    suffix = { if (param.unit.isNotBlank()) Text(param.unit.trim()) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    keyboardActions = KeyboardActions(onDone = { parsed?.let(onDone) }),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "From ${param.format(param.min)} to ${param.format(param.max)}",
                    fontSize = 12.sp,
                    color = if (parsed == null) EditorColors.Danger else EditorColors.Muted,
                )
            }
        },
        confirmButton = { TextButton(onClick = { parsed?.let(onDone) }, enabled = parsed != null) { Text("Set") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * The red, green and blue histogram of the photo on screen, with a triangle at each end that
 * lights up when shadows or highlights are clipped; tapping either shows the clipped pixels.
 */
@Composable
internal fun HistogramView(histogram: Histogram, clipping: Boolean, onToggleClipping: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(width = 150.dp, height = 64.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .border(1.dp, if (clipping) EditorColors.Accent else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onToggleClipping)
            .semantics {
                contentDescription = histogram.spokenSummary(CLIP_SHOWN)
                stateDescription = if (clipping) "Clipped pixels shown" else "Clipped pixels hidden"
            },
    ) {
        Canvas(Modifier.matchParentSize().padding(horizontal = 8.dp, vertical = 6.dp)) {
            val peak = histogram.peak.toFloat()
            drawChannel(histogram.red, peak, Color(0xFFFF4D4D))
            drawChannel(histogram.green, peak, Color(0xFF4DFF6A))
            drawChannel(histogram.blue, peak, Color(0xFF4D8BFF))
            val t = 6.dp.toPx()
            val shadowHot = histogram.shadowClip > CLIP_SHOWN
            val highHot = histogram.highlightClip > CLIP_SHOWN
            drawPath(Path().apply { moveTo(0f, 0f); lineTo(t, 0f); lineTo(0f, t); close() }, if (shadowHot) Color(0xFF4D8BFF) else Color.White.copy(alpha = 0.3f))
            drawPath(Path().apply { moveTo(size.width, 0f); lineTo(size.width - t, 0f); lineTo(size.width, t); close() }, if (highHot) Color(0xFFFF4D4D) else Color.White.copy(alpha = 0.3f))
        }
    }
}

/** A share of clipped pixels the eye would notice. */
private const val CLIP_SHOWN = 0.0005f

private fun DrawScope.drawChannel(bins: IntArray, peak: Float, color: Color) {
    val n = Histogram.LEVELS
    val path = Path()
    path.moveTo(0f, size.height)
    for (i in 0 until n) {
        val x = i / (n - 1f) * size.width
        val y = size.height * (1f - (bins[i] / peak).coerceAtMost(1f))
        path.lineTo(x, y)
    }
    path.lineTo(size.width, size.height)
    path.close()
    drawPath(path, color.copy(alpha = 0.45f), blendMode = androidx.compose.ui.graphics.BlendMode.Screen)
}

/** The compare choices shown in the history sheet, and the photo against which it compares. */
internal fun compareLabel(state: EditorState): String = state.compareTitle

/** The thin icon of each develop setting in the tool row. */
internal fun DevelopParam.icon(): Duo = when (this) {
    DevelopParam.EXPOSURE -> Duo.Sun
    DevelopParam.CONTRAST -> Duo.CircleHalf
    DevelopParam.HIGHLIGHTS, DevelopParam.VIGNETTE_HIGHLIGHTS -> Duo.SunDim
    DevelopParam.SHADOWS -> Duo.Moon
    DevelopParam.WHITES -> Duo.StarFour
    DevelopParam.BLACKS -> Duo.Drop
    DevelopParam.TEMPERATURE -> Duo.ThermometerSimple
    DevelopParam.TINT -> Duo.DropHalf
    DevelopParam.VIBRANCE -> Duo.Sparkle
    DevelopParam.SATURATION -> Duo.Palette
    DevelopParam.TEXTURE -> Duo.Waveform
    DevelopParam.CLARITY -> Duo.CubeFocus
    DevelopParam.DEHAZE -> Duo.Cloud
    DevelopParam.VIGNETTE -> Duo.FrameCorners
    DevelopParam.VIGNETTE_MIDPOINT -> Duo.Intersect
    DevelopParam.VIGNETTE_FEATHER -> Duo.Wind
    DevelopParam.VIGNETTE_ROUNDNESS -> Duo.Polygon
    DevelopParam.GRAIN -> Duo.DotsNine
    DevelopParam.GRAIN_SIZE -> Duo.CirclesFour
    DevelopParam.GRAIN_ROUGHNESS -> Duo.Mountains
    DevelopParam.SHARPENING -> Duo.Triangle
    DevelopParam.SHARPEN_RADIUS -> Duo.Ruler
    DevelopParam.NOISE_REDUCTION -> Duo.Snowflake
    DevelopParam.COLOR_NOISE -> Duo.Swatches
    else -> Duo.Faders
}

/** Thin icons of a group's other screens, at the end of its tool row. */
internal fun DevelopSection.icon(): Duo = when (this) {
    DevelopSection.CURVE -> Duo.Gradient
    DevelopSection.PROFILE -> Duo.Stack
    DevelopSection.MIX -> Duo.Palette
    DevelopSection.GRADING -> Duo.CirclesThreePlus
    DevelopSection.MONO -> Duo.DropHalf
    DevelopSection.BASIC -> Duo.Sliders
}

private val SECTION_SHORT = mapOf(
    DevelopSection.CURVE to "Curve",
    DevelopSection.PROFILE to "Profile",
    DevelopSection.MIX to "Colour mix",
    DevelopSection.GRADING to "Grading",
    DevelopSection.MONO to "B&W",
)

private const val KEY_AUTO = "auto"
private const val KEY_WB = "white_balance"

/** The value shown on the ruler: the setting's number, with % or ° but without " EV". */
internal fun DevelopParam.rulerText(value: Float): String = format(value) + if (unit.startsWith(" ")) "" else unit

/**
 * A develop group's main screen in editor Style A: the tool row and, under it, the ruler of the
 * tool in use (or, for Auto and white balance, their own short controls).
 */
@Composable
private fun BasicTools(
    group: DevelopGroup,
    state: EditorState,
    viewModel: EditorViewModel,
    onOpenArea: (() -> Unit)?,
    resetEnabled: Boolean,
    onReset: () -> Unit,
    onType: (DevelopParam) -> Unit,
    modifier: Modifier,
) {
    val basics = DevelopParam.inGroup(group)
    // A setting that refines another (vignette midpoint, sharpening radius ...) joins the row once that one is used.
    val shown = basics.filter { p -> p.parent?.let { state.settings[it] != it.default } ?: true }
    var chosen by androidx.compose.runtime.saveable.rememberSaveable(group) { mutableStateOf(basics.first().name) }
    // A refining setting that left the row (its parent went back to zero) hands back to its parent.
    val selectedKey = when {
        chosen == KEY_AUTO || chosen == KEY_WB || shown.any { it.name == chosen } -> chosen
        else -> basics.firstOrNull { it.name == chosen }?.parent?.name ?: basics.first().name
    }
    val selectedParam = shown.firstOrNull { it.name == selectedKey }
    val tools = buildList {
        shown.forEach { p ->
            val v = state.settings[p]
            add(
                StripTool(
                    key = p.name,
                    icon = p.icon(),
                    label = p.label,
                    value = p.format(v),
                    selected = p.name == selectedKey,
                    changed = p.snap(v) != p.default,
                    description = p.label,
                    onClick = { chosen = p.name },
                ),
            )
        }
        if (group == DevelopGroup.LIGHT) {
            add(
                StripTool(
                    key = KEY_AUTO,
                    icon = Duo.MagicWand,
                    label = "Auto",
                    value = state.auto?.let { "${it.amount.roundToInt()}%" },
                    selected = selectedKey == KEY_AUTO,
                    changed = state.auto != null,
                    description = "Auto, Enhance and Smart retouch",
                    onClick = { chosen = KEY_AUTO },
                ),
            )
        }
        if (group == DevelopGroup.COLOR) {
            add(
                StripTool(
                    key = KEY_WB,
                    icon = Duo.Eyedropper,
                    label = "Balance",
                    value = com.presetcam.domain.develop.WhiteBalancePreset.matching(state.settings, state.autoWhiteBalance)?.label ?: "Custom",
                    selected = selectedKey == KEY_WB,
                    description = "White balance presets and picker",
                    onClick = { chosen = KEY_WB },
                ),
            )
        }
        DevelopSection.of(group).filter { it != DevelopSection.BASIC }.forEach { s ->
            add(
                StripTool(
                    key = "section_${s.name}",
                    icon = s.icon(),
                    label = SECTION_SHORT.getValue(s),
                    value = if (!state.settings.isDefault(s)) "Edited" else null,
                    changed = !state.settings.isDefault(s),
                    dimmed = state.saving,
                    description = s.label,
                    onClick = { if (!state.saving) viewModel.selectSection(group, s) },
                ),
            )
        }
        if (onOpenArea != null) {
            add(StripTool("area", Duo.PaintBrush, "Area", description = "Area & fixes…", dimmed = state.saving, onClick = { if (!state.saving) onOpenArea() }))
        }
        add(StripTool("reset", Duo.ArrowsClockwise, "Reset", description = "Reset ${group.label}", dimmed = !resetEnabled, onClick = { if (resetEnabled) onReset() }))
    }
    Column(modifier.fillMaxWidth().background(EditorColors.Panel)) {
        ToolStrip(tools)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().weight(1f, fill = true)) {
            when {
                selectedKey == KEY_AUTO -> Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) { AutoRow(state, viewModel) }
                selectedKey == KEY_WB -> Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) { WhiteBalanceRow(state, viewModel) }
                selectedParam != null -> {
                    val p = selectedParam
                    val v = state.settings[p]
                    // A fresh ruler for each tool, so TalkBack and UI tests see the new name at once
                    // and a drag never carries from one tool to the next.
                    key(p) { ValueRuler(
                        label = p.label,
                        valueText = p.rulerText(v),
                        value = v,
                        low = p.min,
                        high = p.max,
                        default = p.default,
                        snap = p::snap,
                        enabled = !state.saving,
                        onStart = { viewModel.startSlider(p) },
                        onMove = { viewModel.moveSlider(p, it) },
                        onEnd = { viewModel.endSlider(p) },
                        onReset = { viewModel.setSlider(p, p.default) },
                        onType = { onType(p) },
                    ) }
                }
            }
        }
    }
}
