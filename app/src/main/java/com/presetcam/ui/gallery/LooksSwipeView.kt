package com.presetcam.ui.gallery

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
 * Swipe between looks on a taken photo (UX analysis §B8): LOOKS ONLY, Original first. A drag
 * shows the next look sliding in over the current one with a split line under the finger; past
 * 30 % of the width (or a quick flick) it commits, otherwise it springs back. A strip of small
 * previews below jumps straight to a look, and the Intensity slider (0–100 %, it only lowers a
 * look) is kept across swipes; a double tap on it puts it back to 100 %.
 *
 * The preview is the photo at screen size graded on the CPU with the same grade the saved photo
 * gets ([GradeCpu], the shader's twin). Each look is rendered once at full strength and the
 * slider blends it over the original, which matches the look's LUT exactly at any strength (the
 * skin hold scales linearly up to 100 %); "Save copy" then renders the full photo through the
 * capture pipeline at the chosen strength.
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
    var current by remember(uri) { mutableIntStateOf(looks.indexOf(initialLook ?: Look.NONE).coerceAtLeast(0)) }
    var intensity by remember(uri) { mutableFloatStateOf(LooksSwipeMath.clampIntensity(initialIntensity)) }
    var drag by remember { mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()

    var base by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var small by remember(uri) { mutableStateOf<Bitmap?>(null) }
    val full = remember(uri) { mutableStateMapOf<Look, ImageBitmap>() }
    val minis = remember(uri) { mutableStateMapOf<Look, ImageBitmap>() }
    val baseImage = remember(base) { base?.asImageBitmap() }
    val smallImage = remember(small) { small?.asImageBitmap() }

    BackHandler { onClose(looks[current], intensity) }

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
    LaunchedEffect(base, current) {
        val src = base ?: return@LaunchedEffect
        val wanted = listOf(current, current + 1, current - 1).filter { it in looks.indices }.map { looks[it] }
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

    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onClose(looks[current], intensity) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to the photo", tint = Color.White)
            }
            Text(
                text = LooksSwipeMath.lookLabel(looks[current], intensity),
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val canSave = !saving && LookCopySaver.gradeFor(looks[current], intensity) != null
            TextButton(onClick = { onSaveCopy(looks[current], intensity) }, enabled = canSave) {
                if (saving) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                else Text("Save copy", color = if (canSave) Color.White else Color.Gray)
            }
        }

        // The photo with the split-swipe.
        val currentState = rememberUpdatedState(current)
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .semantics {
                    contentDescription = "Photo with ${looks[current].label}. Swipe left or right to change the look"
                    customActions = listOf(
                        CustomAccessibilityAction("Next look") {
                            if (current < looks.lastIndex) { current += 1; true } else false
                        },
                        CustomAccessibilityAction("Previous look") {
                            if (current > 0) { current -= 1; true } else false
                        },
                    )
                }
                .pointerInput(uri) {
                    val tracker = VelocityTracker()
                    var finger = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            tracker.resetTracking()
                            finger = drag
                        },
                        onDragEnd = {
                            val width = size.width.toFloat()
                            val velocity = tracker.calculateVelocity().x
                            val index = currentState.value
                            val dir = LooksSwipeMath.commitDirection(drag, width, velocity, index, looks.size)
                            val target = when (dir) {
                                1 -> -width
                                -1 -> width
                                else -> 0f
                            }
                            settling = true
                            scope.launch {
                                animate(drag, target, animationSpec = motionTween(reduceMotion, Motion.MEDIUM_MS, Motion.EmphasizedDecelerate)) { value, _ -> drag = value }
                                if (dir != 0) current = (index + dir).coerceIn(0, looks.lastIndex)
                                drag = 0f
                                settling = false
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                animate(drag, 0f, animationSpec = motionTween(reduceMotion, Motion.MEDIUM_MS, Motion.EmphasizedDecelerate)) { value, _ -> drag = value }
                                settling = false
                            }
                        },
                    ) { change, amount ->
                        if (settling) return@detectHorizontalDragGestures
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        // Past the first or last look the photo moves a third as far as the finger.
                        finger += amount
                        drag = LooksSwipeMath.resistedDrag(finger, size.width.toFloat(), currentState.value, looks.size)
                    }
                },
        ) {
            val photo = baseImage
            if (photo == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
            } else {
                val currentLook = looks[current]
                val neighbourIndex = LooksSwipeMath.neighbour(drag, current, looks.size)
                val neighbourLook = neighbourIndex?.let { looks[it] }
                val currentImage = full[currentLook]
                val neighbourImage = neighbourLook?.let { full[it] }
                Canvas(Modifier.fillMaxSize()) {
                    val fit = fitRect(photo.width, photo.height, size.width, size.height)
                    // The split sits where the finger is: left of it one look, right of it the other.
                    val split = if (drag < 0f) size.width + drag else drag
                    if (neighbourLook == null || drag == 0f) {
                        drawLook(photo, currentImage, currentLook, intensity, fit)
                    } else if (drag < 0f) {
                        clipRect(right = split) { drawLook(photo, currentImage, currentLook, intensity, fit) }
                        clipRect(left = split) { drawLook(photo, neighbourImage, neighbourLook, intensity, fit) }
                        drawLine(Color.White, Offset(split, 0f), Offset(split, size.height), strokeWidth = 2.dp.toPx())
                    } else {
                        clipRect(right = split) { drawLook(photo, neighbourImage, neighbourLook, intensity, fit) }
                        clipRect(left = split) { drawLook(photo, currentImage, currentLook, intensity, fit) }
                        drawLine(Color.White, Offset(split, 0f), Offset(split, size.height), strokeWidth = 2.dp.toPx())
                    }
                }
                if (currentLook != Look.NONE && currentImage == null) {
                    CircularProgressIndicator(Modifier.align(Alignment.TopEnd).padding(12.dp).size(20.dp), color = Color.White, strokeWidth = 2.dp)
                }
                // The neighbour's name rides on its side of the split while dragging.
                if (neighbourLook != null && drag != 0f) {
                    Text(
                        neighbourLook.label,
                        color = Color.White,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .align(if (drag < 0f) Alignment.CenterEnd else Alignment.CenterStart)
                            .padding(16.dp)
                            .background(CamColors.RoundButton, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Intensity: 0–100 %, kept across swipes; double tap = 100 %.
        val spoken = LooksSwipeMath.spokenIntensity(intensity)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Intensity", color = Color.White, fontSize = 13.sp, modifier = Modifier.width(72.dp))
            Slider(
                value = intensity,
                onValueChange = { intensity = LooksSwipeMath.clampIntensity(it) },
                valueRange = 0f..LooksSwipeMath.FULL,
                enabled = looks[current] != Look.NONE,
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
                color = Color.White,
                fontSize = 13.sp,
                textAlign = TextAlign.End,
                modifier = Modifier.width(48.dp).clickable(onClickLabel = "Set intensity to 100 percent") { intensity = LooksSwipeMath.FULL },
            )
        }

        // Small previews of every look; a tap jumps there.
        val stripState = rememberLazyListState()
        LaunchedEffect(current) { stripState.animateScrollToItem(max(0, current - 2)) }
        LazyRow(
            state = stripState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            itemsIndexed(looks) { index, look ->
                val selected = index == current
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(64.dp)
                        .clickable(onClickLabel = "Show ${look.label}") { if (!settling) current = index }
                        .semantics { if (selected) stateDescription = "Selected" },
                ) {
                    val mini = if (look == Look.NONE) smallImage else minis[look]
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CamColors.Card)
                            .then(if (selected) Modifier.border(2.dp, Color.White, RoundedCornerShape(8.dp)) else Modifier),
                    ) {
                        if (mini != null) {
                            Image(mini, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        look.label,
                        color = if (selected) Color.White else CamColors.Secondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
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

/** Where an image of [w]×[h] sits, fitted and centred, in a box of [boxW]×[boxH]. */
private fun fitRect(w: Int, h: Int, boxW: Float, boxH: Float): Pair<IntOffset, IntSize> {
    if (w <= 0 || h <= 0 || boxW <= 0f || boxH <= 0f) return IntOffset.Zero to IntSize(1, 1)
    val scale = min(boxW / w, boxH / h)
    val dw = (w * scale).roundToInt().coerceAtLeast(1)
    val dh = (h * scale).roundToInt().coerceAtLeast(1)
    return IntOffset(((boxW - dw) / 2f).roundToInt(), ((boxH - dh) / 2f).roundToInt()) to IntSize(dw, dh)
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

private const val PREVIEW_EDGE = 1600
private const val MINI_EDGE = 160
private const val MIN_BAND_ROWS = 64
