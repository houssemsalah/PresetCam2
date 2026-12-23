package com.presetcam.ui.editor.crop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.presetcam.ui.editor.ValueRuler
import com.presetcam.ui.halo.AccentButton
import com.presetcam.ui.theme.HaloType
import androidx.compose.ui.graphics.graphicsLayer
import com.presetcam.ui.theme.LocalAccent
import com.presetcam.ui.halo.DuoIcon
import com.presetcam.ui.halo.Duo
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.presetcam.domain.geometry.AspectPreset
import com.presetcam.domain.geometry.CropGuides
import com.presetcam.domain.geometry.CropHandle
import com.presetcam.domain.geometry.CropOverlay
import com.presetcam.domain.geometry.GeometrySettings
import com.presetcam.domain.geometry.GeometryTransform
import com.presetcam.domain.geometry.RectD
import com.presetcam.domain.geometry.Vec2
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Crop and rotate a photo: a shape (Free, Original, 1:1, 4:5, 3:4, 16:9, each turnable on its
 * side), quarter turns, flips and a straighten slider (±45°) that crops to the largest box with
 * no empty corner. The box is dragged by its corners and sides or moved from inside, a grid
 * shows while anything is dragged, and a double tap on a handle sets the largest box again.
 *
 * [bitmap] is the photo as it is shown (any size; the crop is kept as fractions, so it applies
 * to the full-size photo too). [onApply] gets the new geometry; [onCancel] leaves it as it was.
 */
@Composable
fun CropScreen(
    bitmap: Bitmap,
    geometry: GeometrySettings,
    onApply: (GeometrySettings) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = remember(bitmap.width, bitmap.height) { CropModel(bitmap.width, bitmap.height) }
    var settings by remember(model, geometry) { mutableStateOf(model.start(geometry)) }
    var dragging by remember { mutableStateOf(false) }
    // Undo and redo inside the crop screen: each turn, flip, shape, drag or straighten is one step.
    val past = remember(model, geometry) { mutableStateListOf<GeometrySettings>() }
    val ahead = remember(model, geometry) { mutableStateListOf<GeometrySettings>() }
    val first = remember(model, geometry) { model.start(geometry) }
    fun change(next: GeometrySettings) {
        if (next == settings) return
        past.add(settings)
        ahead.clear()
        settings = next
    }

    BackHandler(onBack = onCancel)

    // Editor Style A: the editor's near-black page, thin icons, the photo in its rounded frame,
    // the shapes as text with the chosen one a white pill, and a straight ruler for straighten.
    Column(
        modifier
            .fillMaxSize()
            .background(CROP_PAGE)
            .safeDrawingPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(start = 6.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            BarIcon(Duo.X, "Cancel crop", "crop.cancel", onClick = onCancel)
            BarIcon(Duo.ArrowUUpLeft, "Undo", "crop.undo", enabled = past.isNotEmpty()) {
                ahead.add(settings)
                settings = past.removeAt(past.lastIndex)
            }
            BarIcon(Duo.ArrowUUpRight, "Redo", "crop.redo", enabled = ahead.isNotEmpty()) {
                past.add(settings)
                settings = ahead.removeAt(ahead.lastIndex)
            }
            Box(Modifier.weight(1f))
            if (settings != first) {
                // A second action: white text, no box.
                Text(
                    "Reset",
                    color = Color.White,
                    style = HaloType.Label,
                    modifier = Modifier
                        .testTag("crop.reset")
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { change(model.reset(settings)) }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                )
            }
            AccentButton(
                "Done",
                height = 44.dp,
                side = 22.dp,
                modifier = Modifier.testTag("crop.apply").semantics { contentDescription = "Apply crop" },
                onClick = { onApply(settings) },
            )
        }

        CropCanvas(
            bitmap = bitmap,
            model = model,
            settings = settings,
            showGrid = dragging,
            onChange = { settings = it },
            onDragging = { on ->
                // A drag is one step: keep where it started.
                if (on && !dragging) {
                    past.add(settings)
                    ahead.clear()
                }
                dragging = on
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 23.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(CROP_FRAME)
                .padding(16.dp),
        )

        Spacer(Modifier.height(12.dp))
        ShapeRow(
            selected = CropModel.ASPECTS.firstOrNull { it == settings.aspectPreset || it == settings.aspectPreset.swapped() },
            selectedLabel = settings.aspectPreset.label,
        ) { preset ->
            // Tapping the chosen shape again turns it on its side (4:5 to 5:4).
            if (preset == settings.aspectPreset || preset == settings.aspectPreset.swapped()) {
                if (settings.aspectPreset.swapped() != settings.aspectPreset) change(model.swapOrientation(settings))
            } else {
                change(model.withAspect(settings, preset))
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            ToolButton(Duo.ArrowsClockwise, "Left", "Rotate left", "crop.rotateLeft", mirror = true) { change(model.rotatedCounterClockwise(settings)) }
            ToolButton(Duo.ArrowsClockwise, "Right", "Rotate right", "crop.rotateRight") { change(model.rotatedClockwise(settings)) }
            ToolButton(Duo.FlipHorizontal, "Mirror", "Flip left to right", "crop.flipH") { change(model.flippedHorizontally(settings)) }
            ToolButton(Duo.FlipVertical, "Flip", "Flip upside down", "crop.flipV") { change(model.flippedVertically(settings)) }
        }

        var straightenStart by remember { mutableStateOf<GeometrySettings?>(null) }
        ValueRuler(
            label = "Straighten",
            valueText = "%.1f°".format(java.util.Locale.US, settings.straighten),
            value = settings.straighten,
            low = -CropModel.MAX_STRAIGHTEN,
            high = CropModel.MAX_STRAIGHTEN,
            default = 0f,
            snap = ::snap,
            enabled = true,
            onStart = {
                straightenStart = settings
                dragging = true
            },
            onMove = { settings = model.straightened(settings, snap(it)) },
            onEnd = {
                dragging = false
                straightenStart?.let { start ->
                    if (start != settings) {
                        past.add(start)
                        ahead.clear()
                    }
                }
                straightenStart = null
            },
            onReset = { change(model.straightened(settings, 0f)) },
            onType = null,
            modifier = Modifier.testTag("crop.straighten").padding(bottom = 12.dp),
        )
    }
}

/** The editor page and the photo frame behind the picture: the same near-black, no coloured light. */
private val CROP_PAGE = Color(0xFF0A0A0B)
private val CROP_FRAME = Color(0xFF0A0A0B)

/** Within a quarter of a degree of level counts as level, so the ruler finds 0 easily. */
private fun snap(degrees: Float): Float = if (abs(degrees) < 0.25f) 0f else (degrees * 10f).roundToInt() / 10f

/** Free, Original, 1:1, 4:5, 3:4 and 16:9 as text in one row; the chosen one is a white pill. */
@Composable
private fun ShapeRow(selected: AspectPreset?, selectedLabel: String, onPick: (AspectPreset) -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (preset in CropModel.ASPECTS) {
                val on = preset == selected
                Box(
                    Modifier
                        .testTag("crop.aspect.${preset.name}")
                        .heightIn(min = 48.dp)
                        .selectable(selected = on, role = Role.Tab) { onPick(preset) }
                        .semantics { stateDescription = if (on) "Selected" else "Not selected" },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (on) selectedLabel else preset.label,
                        color = if (on) Color(0xFF111111) else Color.White,
                        fontSize = 15.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (on) Color.White else Color.Transparent)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

/** A thin icon in the top bar, no disc behind it; 48 dp to touch. */
@Composable
private fun BarIcon(icon: Duo, description: String, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .testTag(tag)
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        DuoIcon(icon, tint = if (enabled) Color.White else Color.White.copy(alpha = 0.35f), size = 28.dp)
    }
}

/** A turn or flip: a thin icon with its short name under it. */
@Composable
private fun ToolButton(icon: Duo, name: String, description: String, tag: String, mirror: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier
            .testTag(tag)
            .widthIn(min = 64.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DuoIcon(icon, Modifier.graphicsLayer { scaleX = if (mirror) -1f else 1f }, tint = Color.White, size = 26.dp)
        Spacer(Modifier.height(4.dp))
        Text(name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

/** Where the frame sits on the canvas: frame pixel × [scale] + ([dx], [dy]) = canvas pixel. */
internal data class FrameFit(val scale: Float, val dx: Float, val dy: Float) {
    fun toCanvas(p: Vec2) = Offset((p.x * scale + dx).toFloat(), (p.y * scale + dy).toFloat())
    fun toFrame(o: Offset) = Vec2(((o.x - dx) / scale).toDouble(), ((o.y - dy) / scale).toDouble())

    companion object {
        fun of(canvas: Size, frameW: Int, frameH: Int): FrameFit {
            val s = min(canvas.width / frameW, canvas.height / frameH).coerceAtLeast(1e-6f)
            return FrameFit(s, (canvas.width - frameW * s) / 2f, (canvas.height - frameH * s) / 2f)
        }
    }
}

@Composable
private fun CropCanvas(
    bitmap: Bitmap,
    model: CropModel,
    settings: GeometrySettings,
    showGrid: Boolean,
    onChange: (GeometrySettings) -> Unit,
    onDragging: (Boolean) -> Unit,
    modifier: Modifier,
) {
    val current by rememberUpdatedState(settings)
    val change by rememberUpdatedState(onChange)
    val drag by rememberUpdatedState(onDragging)
    val reachPx = with(LocalDensity.current) { 28.dp.toPx() }
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG) }

    Box(
        modifier
            .semantics { contentDescription = "Crop box. Drag a corner or side to resize, drag inside to move, double tap a corner to fill the photo again" }
            .pointerInput(model) {
                detectTapGestures(
                    onDoubleTap = { pos ->
                        val s = current
                        val t = model.transform(s)
                        val fit = FrameFit.of(Size(size.width.toFloat(), size.height.toFloat()), t.frameWidth, t.frameHeight)
                        if (CropModel.handleAt(screenRect(fit, t.cropRect), Vec2(pos.x.toDouble(), pos.y.toDouble()), reachPx.toDouble()) != null) {
                            change(model.resetCrop(s))
                        }
                    },
                )
            }
            .pointerInput(model) {
                var handle: CropHandle? = null
                var start: GeometrySettings = current
                var grab = Vec2(0.0, 0.0)
                var finger = Offset.Zero
                var fit = FrameFit(1f, 0f, 0f)
                detectDragGestures(
                    onDragStart = { pos ->
                        start = current
                        val t = model.transform(start)
                        fit = FrameFit.of(Size(size.width.toFloat(), size.height.toFloat()), t.frameWidth, t.frameHeight)
                        val r = t.cropRect
                        handle = CropModel.handleAt(screenRect(fit, r), Vec2(pos.x.toDouble(), pos.y.toDouble()), reachPx.toDouble())
                        finger = pos
                        // Keep the handle where it was grabbed relative to the finger, so it doesn't jump.
                        grab = handle?.let { anchorOf(r, it) - fit.toFrame(pos) } ?: Vec2(0.0, 0.0)
                        drag(true)
                    },
                    onDragEnd = { drag(false) },
                    onDragCancel = { drag(false) },
                    onDrag = { pointer, amount ->
                        pointer.consume()
                        finger += amount
                        val h = handle
                        if (h != null) {
                            change(model.resized(start, h, fit.toFrame(finger) + grab))
                        } else {
                            change(model.moved(current, amount.x / fit.scale.toDouble(), amount.y / fit.scale.toDouble()))
                        }
                    },
                )
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val t = model.transform(settings)
            val fit = FrameFit.of(size, t.frameWidth, t.frameHeight)
            drawPicture(bitmap, t, fit, paint)
            val crop = screenRect(fit, t.cropRect)
            drawShade(crop)
            drawGuides(crop, if (showGrid) CropOverlay.GRID else CropOverlay.THIRDS, if (showGrid) 0.45f else 0.3f)
            drawBox(crop)
        }
    }
}

private fun screenRect(fit: FrameFit, r: RectD): RectD {
    val a = fit.toCanvas(Vec2(r.left, r.top))
    val b = fit.toCanvas(Vec2(r.right, r.bottom))
    return RectD(a.x.toDouble(), a.y.toDouble(), b.x.toDouble(), b.y.toDouble())
}

private fun anchorOf(r: RectD, h: CropHandle): Vec2 = when (h) {
    CropHandle.TOP_LEFT -> Vec2(r.left, r.top)
    CropHandle.TOP -> Vec2(r.centerX, r.top)
    CropHandle.TOP_RIGHT -> Vec2(r.right, r.top)
    CropHandle.RIGHT -> Vec2(r.right, r.centerY)
    CropHandle.BOTTOM_RIGHT -> Vec2(r.right, r.bottom)
    CropHandle.BOTTOM -> Vec2(r.centerX, r.bottom)
    CropHandle.BOTTOM_LEFT -> Vec2(r.left, r.bottom)
    CropHandle.LEFT -> Vec2(r.left, r.centerY)
}

/** The photo with its turns, flips, straighten and perspective, mapped corner to corner. */
private fun DrawScope.drawPicture(bitmap: Bitmap, t: GeometryTransform, fit: FrameFit, paint: Paint) {
    val w = bitmap.width.toDouble()
    val h = bitmap.height.toDouble()
    val src = listOf(Vec2(0.0, 0.0), Vec2(w, 0.0), Vec2(w, h), Vec2(0.0, h))
    val dst = src.map { p -> t.sourceToFrame(p.x, p.y) }
    if (dst.any { it == null }) return
    val from = FloatArray(8)
    val to = FloatArray(8)
    src.forEachIndexed { i, p ->
        from[i * 2] = p.x.toFloat(); from[i * 2 + 1] = p.y.toFloat()
        val c = fit.toCanvas(dst[i]!!)
        to[i * 2] = c.x; to[i * 2 + 1] = c.y
    }
    val m = Matrix()
    if (!m.setPolyToPoly(from, 0, to, 0, 4)) return
    drawIntoCanvas { it.nativeCanvas.drawBitmap(bitmap, m, paint) }
}

/** Darkens everything outside the crop box. */
private fun DrawScope.drawShade(crop: RectD) {
    val path = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
        addRect(androidx.compose.ui.geometry.Rect(crop.left.toFloat(), crop.top.toFloat(), crop.right.toFloat(), crop.bottom.toFloat()))
    }
    drawPath(path, Color.Black.copy(alpha = 0.6f))
}

private fun DrawScope.drawGuides(crop: RectD, overlay: CropOverlay, alpha: Float) {
    val w = crop.width
    val h = crop.height
    for ((a, b) in CropGuides.lines(overlay, w, h)) {
        drawLine(
            Color.White.copy(alpha = alpha),
            Offset((crop.left + a.x * w).toFloat(), (crop.top + a.y * h).toFloat()),
            Offset((crop.left + b.x * w).toFloat(), (crop.top + b.y * h).toFloat()),
            strokeWidth = 1.dp.toPx(),
        )
    }
}

/** The box outline with L-shaped corners and short bars on the sides. */
private fun DrawScope.drawBox(crop: RectD) {
    val l = crop.left.toFloat()
    val t = crop.top.toFloat()
    val r = crop.right.toFloat()
    val b = crop.bottom.toFloat()
    drawRect(Color.White, Offset(l, t), Size(r - l, b - t), style = Stroke(1.dp.toPx()))
    val arm = min(20.dp.toPx(), min(r - l, b - t) / 3f)
    val thick = 3.dp.toPx()
    val c = Color.White
    // Corners.
    for ((x, sx) in listOf(l to 1f, r to -1f)) {
        for ((y, sy) in listOf(t to 1f, b to -1f)) {
            drawLine(c, Offset(x, y), Offset(x + arm * sx, y), thick)
            drawLine(c, Offset(x, y), Offset(x, y + arm * sy), thick)
        }
    }
    // Sides.
    val cx = (l + r) / 2f
    val cy = (t + b) / 2f
    val half = arm / 2f
    drawLine(c, Offset(cx - half, t), Offset(cx + half, t), thick)
    drawLine(c, Offset(cx - half, b), Offset(cx + half, b), thick)
    drawLine(c, Offset(l, cy - half), Offset(l, cy + half), thick)
    drawLine(c, Offset(r, cy - half), Offset(r, cy + half), thick)
}
