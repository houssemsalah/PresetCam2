package com.presetcam.ui.gallery

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.presetcam.domain.LookGroup
import com.presetcam.ui.halo.Ambience
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import com.presetcam.ui.halo.GlassButton
import com.presetcam.ui.halo.GlassTag
import com.presetcam.ui.halo.HaloChip
import com.presetcam.ui.halo.PhotoFit
import com.presetcam.ui.halo.rememberPhotoLight
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.LocalAccent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.Motion
import com.presetcam.ui.theme.motionTween
import com.presetcam.ui.theme.rememberReduceMotion
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.presetcam.domain.GradeCpu
import com.presetcam.domain.Look
import com.presetcam.processing.LookCopySaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Swipe between looks on a taken photo (UX analysis §B8, V2 Plus "Looks"): the photo in its frame
 * with the page lit by it, a before/after line with a handle (left of it the photo as taken, right
 * of it the look), the look's name large in the corner, filter chips, a strip of every look and a
 * bottom row with close, strength and a tick that saves a copy.
 *
 * A drag that starts on the line moves the line; anywhere else it changes the look: the next look
 * slides in over the current one with a split under the finger, and past 30 % of the width (or a
 * quick flick) it commits, otherwise it springs back. Strength (0–100 %, it only lowers a look) is
 * kept across looks; a double tap on the slider puts it back to 100 %.
 *
 * The preview is the photo at screen size graded on the CPU with the same grade the saved photo
 * gets ([GradeCpu], the shader's twin). Each look is rendered once at full strength and the slider
 * blends it over the original, which matches the look's LUT exactly at any strength; the tick then
 * renders the full photo through the capture pipeline at the chosen strength.
 */
@Composable
fun LooksSwipeView(
    uri: Uri,
    library: MediaLibrary,
    initialLook: Look?,
    initialIntensity: Float,
    saving: Boolean,
    onSaveCopy: (look: Look, intensity: Float) -> Unit,
    onClose: (look: Look, intensity: Float) -> Unit,
) {
    val looks = LooksSwipeMath.looks
    var filter by remember(uri) { mutableStateOf<LookGroup?>(null) }
    val shown = remember(filter) { LooksSwipeMath.visible(filter) }
    var current by remember(uri) { mutableStateOf(initialLook ?: Look.NONE) }
    val index = shown.indexOf(current).coerceAtLeast(0)
    var intensity by remember(uri) { mutableFloatStateOf(LooksSwipeMath.clampIntensity(initialIntensity)) }
    var drag by remember { mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf(false) }
    var split by remember(uri) { mutableFloatStateOf(LooksSwipeMath.SPLIT_START) }
    var movingSplit by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()
    val accent = LocalAccent.current

    var base by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var small by remember(uri) { mutableStateOf<Bitmap?>(null) }
    val full = remember(uri) { mutableStateMapOf<Look, ImageBitmap>() }
    val minis = remember(uri) { mutableStateMapOf<Look, ImageBitmap>() }
    val baseImage = remember(base) { base?.asImageBitmap() }
    val smallImage = remember(small) { small?.asImageBitmap() }
    val light = rememberPhotoLight(small)

    BackHandler { onClose(current, intensity) }

    LaunchedEffect(uri) {
        base = library.decodeForScreen(uri, PREVIEW_EDGE, mutableSoftware = true)
        small = library.decodeForScreen(uri, MINI_EDGE, mutableSoftware = true)
    }
    // The strip's small previews, all looks, once.
    LaunchedEffect(small) {
        val src = small ?: return@LaunchedEffect
        looks.forEach { look ->
            if (look !in minis) renderFullStrength(src, look)?.let { minis[look] = it.asImageBitmap() }
        }
    }
    // The current look and its two neighbours at screen size; far ones are let go to save memory.
    LaunchedEffect(base, current, shown) {
        val src = base ?: return@LaunchedEffect
        val at = shown.indexOf(current)
        val wanted = (listOf(current) + listOf(at + 1, at - 1).filter { at >= 0 && it in shown.indices }.map { shown[it] }).distinct()
        full.keys.filter { it !in wanted }.forEach { full.remove(it) }
        wanted.forEach { look ->
            if (look !in full) renderFullStrength(src, look)?.let { full[look] = it.asImageBitmap() }
        }
    }
    DisposableEffect(uri) {
        onDispose {
            full.clear()
            minis.clear()
        }
    }

    Box(Modifier.fillMaxSize().background(CamColors.Ink)) {
        Ambience(light, opening = { Rect.Zero }, corner = 0.dp)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Spacer(Modifier.height(12.dp))

            // The photo, framed, with the before/after line and the look-swipe.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val photo = baseImage
                val density = LocalDensity.current
                val box = with(density) { Size(maxWidth.toPx(), maxHeight.toPx()) }
                val fitted = PhotoFit.size(photo?.width ?: 3, photo?.height ?: 4, box)
                val frameW = with(density) { fitted.width.toDp() }
                val frameH = with(density) { fitted.height.toDp() }
                val reach = with(density) { SPLIT_REACH.toPx() }
                val currentState = rememberUpdatedState(index)
                val shownState = rememberUpdatedState(shown)
                val splitState = rememberUpdatedState(split)
                val currentLook = current
                val compares = currentLook != Look.NONE && LooksSwipeMath.changesPixels(currentLook, intensity)
                val comparesState = rememberUpdatedState(compares)
                Box(
                    Modifier
                        .size(frameW, frameH)
                        .clip(RoundedCornerShape(PHOTO_CORNER))
                        .background(CamColors.Card)
                        .semantics {
                            contentDescription = "Photo with ${currentLook.label}. Swipe left or right to change the look"
                            customActions = listOf(
                                CustomAccessibilityAction("Next look") {
                                    val i = shown.indexOf(current)
                                    if (i in 0 until shown.lastIndex) { current = shown[i + 1]; true } else false
                                },
                                CustomAccessibilityAction("Previous look") {
                                    val i = shown.indexOf(current)
                                    if (i > 0) { current = shown[i - 1]; true } else false
                                },
                            )
                        }
                        .pointerInput(uri) {
                            val tracker = VelocityTracker()
                            var finger = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { start ->
                                    tracker.resetTracking()
                                    finger = drag
                                    movingSplit = comparesState.value && !settling &&
                                        LooksSwipeMath.grabsSplit(start.x, splitState.value * size.width, reach)
                                },
                                onDragEnd = {
                                    if (movingSplit) {
                                        movingSplit = false
                                        return@detectHorizontalDragGestures
                                    }
                                    val width = size.width.toFloat()
                                    val velocity = tracker.calculateVelocity().x
                                    val at = currentState.value
                                    val list = shownState.value
                                    val dir = LooksSwipeMath.commitDirection(drag, width, velocity, at, list.size)
                                    val target = when (dir) {
                                        1 -> -width
                                        -1 -> width
                                        else -> 0f
                                    }
                                    settling = true
                                    scope.launch {
                                        animate(drag, target, animationSpec = motionTween(reduceMotion, Motion.MEDIUM_MS, Motion.EmphasizedDecelerate)) { value, _ -> drag = value }
                                        if (dir != 0) current = list[(at + dir).coerceIn(0, list.lastIndex)]
                                        drag = 0f
                                        settling = false
                                    }
                                },
                                onDragCancel = {
                                    movingSplit = false
                                    scope.launch {
                                        animate(drag, 0f, animationSpec = motionTween(reduceMotion, Motion.MEDIUM_MS, Motion.EmphasizedDecelerate)) { value, _ -> drag = value }
                                        settling = false
                                    }
                                },
                            ) { change, amount ->
                                if (settling) return@detectHorizontalDragGestures
                                change.consume()
                                if (movingSplit) {
                                    split = LooksSwipeMath.clampSplit(change.position.x / size.width.toFloat())
                                    return@detectHorizontalDragGestures
                                }
                                tracker.addPosition(change.uptimeMillis, change.position)
                                // Past the first or last look the photo moves a third as far as the finger.
                                finger += amount
                                drag = LooksSwipeMath.resistedDrag(finger, size.width.toFloat(), currentState.value, shownState.value.size)
                            }
                        },
                ) {
                    if (photo == null) {
                        CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
                    } else {
                        val neighbourIndex = LooksSwipeMath.neighbour(drag, index, shown.size)
                        val neighbourLook = neighbourIndex?.let { shown[it] }
                        val currentImage = full[currentLook]
                        val neighbourImage = neighbourLook?.let { full[it] }
                        val swiping = neighbourLook != null && drag != 0f
                        Canvas(Modifier.fillMaxSize()) {
                            val fit = IntOffset.Zero to IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
                            val line = 2.dp.toPx()
                            if (swiping) {
                                // The split sits where the finger is: left of it one look, right of it the other.
                                val at = if (drag < 0f) size.width + drag else drag
                                val (left, right) = if (drag < 0f) (currentLook to currentImage) to (neighbourLook!! to neighbourImage)
                                else (neighbourLook!! to neighbourImage) to (currentLook to currentImage)
                                clipRect(right = at) { drawLook(photo, left.second, left.first, intensity, fit) }
                                clipRect(left = at) { drawLook(photo, right.second, right.first, intensity, fit) }
                                drawLine(Color.White, Offset(at, 0f), Offset(at, size.height), strokeWidth = line)
                            } else if (compares) {
                                val at = split * size.width
                                clipRect(right = at) { drawImage(photo, dstOffset = fit.first, dstSize = fit.second) }
                                clipRect(left = at) { drawLook(photo, currentImage, currentLook, intensity, fit) }
                                drawLine(Color.White, Offset(at, 0f), Offset(at, size.height), strokeWidth = line)
                                drawHandle(Offset(at, size.height / 2f), movingSplit)
                            } else {
                                drawLook(photo, currentImage, currentLook, intensity, fit)
                            }
                        }
                        if (compares && !swiping) {
                            GlassTag("Before", Modifier.align(Alignment.TopStart).padding(16.dp))
                            GlassTag("After", Modifier.align(Alignment.TopEnd).padding(16.dp), color = accent)
                        }
                        if (currentLook != Look.NONE && currentImage == null) {
                            CircularProgressIndicator(Modifier.align(Alignment.TopCenter).padding(20.dp).size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        }
                        // The neighbour's name rides on its side of the split while dragging.
                        if (swiping) {
                            GlassTag(
                                neighbourLook!!.label,
                                Modifier.align(if (drag < 0f) Alignment.CenterEnd else Alignment.CenterStart).padding(16.dp),
                            )
                        } else {
                            Text(
                                currentLook.label,
                                style = HaloType.Display.copy(shadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 2f), 16f)),
                                color = Color.White,
                                textAlign = TextAlign.End,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(start = 72.dp, end = 24.dp, bottom = 20.dp)
                                    .clearAndSetSemantics { },
                            )
                        }
                    }
                }
            }

            // Filter chips.
            Spacer(Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(LooksSwipeMath.filters) { group ->
                    HaloChip(LooksSwipeMath.filterLabel(group), active = filter == group) {
                        if (!settling) {
                            filter = group
                            current = LooksSwipeMath.afterFilter(current, group)
                        }
                    }
                }
            }

            // Small previews of the shown looks; a tap jumps there.
            val stripState = rememberLazyListState()
            LaunchedEffect(index, shown) { stripState.animateScrollToItem(max(0, index - 2)) }
            LazyRow(
                state = stripState,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().height(STRIP_SELECTED_H + 16.dp),
            ) {
                itemsIndexed(shown, key = { _, look -> look.name }) { i, look ->
                    val selected = i == index
                    val w by animateDpAsState(if (selected) STRIP_SELECTED_W else STRIP_W, motionTween(reduceMotion, Motion.SHORT_MS, Motion.EmphasizedDecelerate), label = "lookW")
                    val h by animateDpAsState(if (selected) STRIP_SELECTED_H else STRIP_H, motionTween(reduceMotion, Motion.SHORT_MS, Motion.EmphasizedDecelerate), label = "lookH")
                    val shape = RoundedCornerShape(STRIP_CORNER)
                    val mini = if (look == Look.NONE) smallImage else minis[look]
                    Box(
                        Modifier
                            .size(w, h)
                            .clip(shape)
                            .background(CamColors.Card)
                            .then(if (selected) Modifier.border(3.dp, accent, shape) else Modifier)
                            .clickable(onClickLabel = "Show ${look.label}") { if (!settling) current = look }
                            .semantics {
                                contentDescription = look.label
                                if (selected) stateDescription = "Selected"
                            },
                    ) {
                        if (mini != null) {
                            Image(mini, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    }
                }
            }

            // Close, strength and save.
            val spoken = LooksSwipeMath.spokenIntensity(intensity)
            val canSave = !saving && LookCopySaver.gradeFor(current, intensity) != null
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassButton(Duo.X, "Back to the photo", turnWithPhone = false) { onClose(current, intensity) }
                Spacer(Modifier.width(16.dp))
                DuoIcon(Duo.DropHalf, tint = Color.White, size = 22.dp)
                Spacer(Modifier.width(8.dp))
                Slider(
                    value = intensity,
                    onValueChange = { intensity = LooksSwipeMath.clampIntensity(it) },
                    valueRange = 0f..LooksSwipeMath.FULL,
                    enabled = current != Look.NONE,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = accent,
                        inactiveTrackColor = CamColors.GlassHigh,
                        disabledThumbColor = CamColors.TextFaint,
                        disabledActiveTrackColor = CamColors.GlassHigh,
                        disabledInactiveTrackColor = CamColors.GlassLow,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .onDoubleTapPassThrough { intensity = LooksSwipeMath.FULL }
                        .semantics {
                            contentDescription = "Intensity"
                            stateDescription = spoken
                            customActions = listOf(CustomAccessibilityAction("Full intensity") { intensity = LooksSwipeMath.FULL; true })
                        },
                )
                Text(
                    "${LooksSwipeMath.percent(intensity)} %",
                    style = HaloType.Label,
                    color = if (current != Look.NONE) accent else CamColors.TextSoft,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .width(56.dp)
                        .heightIn(min = 48.dp)
                        .wrapContentHeight(Alignment.CenterVertically)
                        .clickable(onClickLabel = "Set intensity to 100 percent") { intensity = LooksSwipeMath.FULL },
                )
                Spacer(Modifier.width(12.dp))
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (canSave || saving) accent else CamColors.GlassHigh)
                        .clickable(enabled = canSave, role = Role.Button) { onSaveCopy(current, intensity) }
                        .semantics { contentDescription = "Save copy" },
                    contentAlignment = Alignment.Center,
                ) {
                    if (saving) CircularProgressIndicator(Modifier.size(20.dp), color = CamColors.OnAccent, strokeWidth = 2.dp)
                    else DuoIcon(Duo.Check, tint = if (canSave) CamColors.OnAccent else CamColors.TextFaint, size = 24.dp)
                }
            }
        }
    }
}

/** The 44 dp disc on the before/after line, with arrows that say it moves sideways. */
private fun DrawScope.drawHandle(centre: Offset, held: Boolean) {
    val r = HANDLE.toPx() / 2f
    drawCircle(Color.Black.copy(alpha = if (held) 0.55f else 0.38f), r, centre)
    drawCircle(Color.White.copy(alpha = 0.6f), r, centre, style = Stroke(1.dp.toPx()))
    val a = 5.dp.toPx()
    val gap = 4.dp.toPx()
    val stroke = 2.dp.toPx()
    listOf(-1f, 1f).forEach { side ->
        val tip = Offset(centre.x + side * (gap + a * 1.4f), centre.y)
        val back = centre.x + side * gap
        drawLine(Color.White, Offset(back, centre.y), tip, strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(Color.White, tip, Offset(tip.x - side * a, centre.y - a), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(Color.White, tip, Offset(tip.x - side * a, centre.y + a), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

/** Draws the original, then [graded] (the look at full strength) over it at [intensity]. */
private fun DrawScope.drawLook(original: ImageBitmap, graded: ImageBitmap?, look: Look, intensity: Float, fit: Pair<IntOffset, IntSize>) {
    val (offset, size) = fit
    drawImage(original, dstOffset = offset, dstSize = size)
    if (graded != null && LooksSwipeMath.changesPixels(look, intensity)) {
        drawImage(graded, dstOffset = offset, dstSize = size, alpha = LooksSwipeMath.clampIntensity(intensity))
    }
}

/**
 * [src] graded with [look] at full strength on the CPU, in row bands on every core. Null for a
 * look that changes nothing (Original). Strength is applied by blending when drawn.
 */
private suspend fun renderFullStrength(src: Bitmap, look: Look): Bitmap? = withContext(Dispatchers.Default) {
    val grade = LookCopySaver.gradeFor(look, 1f) ?: return@withContext null
    val w = src.width
    val h = src.height
    val out = IntArray(w * h)
    src.getPixels(out, 0, w, 0, 0, w, h)
    val bands = max(1, min(Runtime.getRuntime().availableProcessors(), h / MIN_BAND_ROWS))
    val rowsPerBand = (h + bands - 1) / bands
    try {
        coroutineScope {
            (0 until bands).map { b ->
                async {
                    val first = b * rowsPerBand
                    val rows = min(rowsPerBand, h - first)
                    if (rows > 0) {
                        val band = out.copyOfRange(first * w, (first + rows) * w)
                        GradeCpu.apply(band, w, h, first, rows, grade, 0f)
                        System.arraycopy(band, 0, out, first * w, band.size)
                    }
                }
            }.awaitAll()
        }
        Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    } catch (e: OutOfMemoryError) {
        null
    }
}

/**
 * Double tap on the slider without taking the taps from it: watched in the Initial pass and never
 * consumed, so the slider still moves to the tapped point and then the second tap sets 100 %.
 */
private fun Modifier.onDoubleTapPassThrough(action: () -> Unit): Modifier = pointerInput(Unit) {
    var lastUp = 0L
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val up = waitForUpOrCancellation(PointerEventPass.Initial)
        if (up == null || (up.position - down.position).getDistance() > viewConfiguration.touchSlop) {
            lastUp = 0L
        } else if (LooksSwipeMath.isDoubleTap(lastUp, down.uptimeMillis, viewConfiguration.doubleTapTimeoutMillis)) {
            action()
            lastUp = 0L
        } else {
            lastUp = up.uptimeMillis
        }
    }
}

private val PHOTO_CORNER = 36.dp
private val HANDLE = 44.dp
private val SPLIT_REACH = 36.dp
private val STRIP_W = 60.dp
private val STRIP_H = 80.dp
private val STRIP_SELECTED_W = 72.dp
private val STRIP_SELECTED_H = 96.dp
private val STRIP_CORNER = 18.dp
private const val PREVIEW_EDGE = 1600
private const val MINI_EDGE = 160
private const val MIN_BAND_ROWS = 64
