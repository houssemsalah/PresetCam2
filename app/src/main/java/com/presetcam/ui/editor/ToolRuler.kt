package com.presetcam.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sign

/**
 * One tool in the editor's tool row (editor Style A): a thin icon, its name and, when it has one,
 * its value. The tool in use sits on a white 42 dp disc.
 */
internal data class StripTool(
    val key: String,
    val icon: Duo,
    val label: String,
    val value: String? = null,
    val selected: Boolean = false,
    val changed: Boolean = false,
    val dimmed: Boolean = false,
    val description: String = label,
    val onClick: () -> Unit,
)

/** Width of one tool in the row: six fit across a 412 dp screen. */
internal val STRIP_ITEM_WIDTH: Dp = 66.dp
private val STRIP_DISC: Dp = 42.dp

/**
 * The tool row: one line that scrolls sideways, so every tool of a group stays reachable. The
 * selected tool is brought into view when it changes.
 */
@Composable
internal fun ToolStrip(tools: List<StripTool>, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()
    val selectedIndex = tools.indexOfFirst { it.selected }
    LaunchedEffect(selectedIndex) {
        if (selectedIndex < 0) return@LaunchedEffect
        val visible = list.layoutInfo.visibleItemsInfo
        val shown = visible.firstOrNull { it.index == selectedIndex }
        val viewport = list.layoutInfo.viewportEndOffset
        if (shown == null || shown.offset < 0 || shown.offset + shown.size > viewport) list.scrollToItem(selectedIndex)
    }
    LazyRow(
        state = list,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 6.dp),
    ) {
        items(tools, key = { it.key }) { tool -> StripCell(tool) }
    }
}

@Composable
private fun StripCell(tool: StripTool) {
    Column(
        Modifier
            // A long name ("Dark circles") widens its own cell instead of being cut short.
            .widthIn(min = STRIP_ITEM_WIDTH)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Tab, onClick = tool.onClick)
            .semantics {
                contentDescription = tool.description
                selected = tool.selected
                role = Role.Tab
                tool.value?.let { stateDescription = it }
            }
            .alpha(if (tool.dimmed) 0.4f else 1f)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(STRIP_DISC)
                .clip(CircleShape)
                .background(if (tool.selected) Color.White else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            DuoIcon(tool.icon, tint = if (tool.selected) EditorColors.OnAccent else EditorColors.Ink, size = if (tool.selected) 24.dp else 26.dp)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            tool.label,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Medium,
            color = EditorColors.Ink,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        Text(
            tool.value ?: " ",
            fontSize = 11.sp,
            lineHeight = 14.sp,
            color = if (tool.changed) EditorColors.Ink else EditorColors.Muted,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

/** Pure rules of the ruler, kept apart from Compose so they are unit tested. */
internal object RulerMath {
    /** Spacing of the ruler's ticks on screen. */
    const val TICK_DP: Float = 9f

    /** Ticks across a whole range: the full range is about this many ticks of drag. */
    const val TICKS_PER_RANGE: Int = 50

    /** Every this many ticks one is long. */
    const val MAJOR_EVERY: Int = 5

    /** Value of one tick for a range [low]..[high]. */
    fun tickValue(low: Float, high: Float): Float = (high - low) / TICKS_PER_RANGE

    /**
     * The value after a drag of [dx] px with ticks [tickPx] apart: dragging the ruler left moves the
     * value up, as on a phone's camera dial. The result stays in [low]..[high].
     */
    fun drag(value: Float, dx: Float, tickPx: Float, low: Float, high: Float): Float {
        val perPx = tickValue(low, high) / max(1f, tickPx)
        return (value - dx * perPx).coerceIn(low, high)
    }

    /** Index of the first tick at or below [value], counted from [low]. */
    fun firstTick(value: Float, low: Float, high: Float): Int = floor((value - low) / tickValue(low, high)).toInt()
}

/**
 * A straight ruler with the value above it (editor Style A): the ticks slide under a fixed white
 * centre line. Drag sideways to change the value, double tap to reset it, tap the number to type it.
 * TalkBack and UI tests see a slider named "[label] slider".
 */
@Composable
internal fun ValueRuler(
    label: String,
    valueText: String,
    value: Float,
    low: Float,
    high: Float,
    default: Float,
    snap: (Float) -> Float,
    enabled: Boolean,
    onStart: () -> Unit,
    onMove: (Float) -> Unit,
    onEnd: () -> Unit,
    onReset: () -> Unit,
    onType: (() -> Unit)?,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(value)
    val start by rememberUpdatedState(onStart)
    val move by rememberUpdatedState(onMove)
    val end by rememberUpdatedState(onEnd)
    val reset by rememberUpdatedState(onReset)
    val snapNow by rememberUpdatedState(snap)
    var lastTap by remember { mutableLongStateOf(0L) }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().height(28.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(48.dp), contentAlignment = Alignment.CenterStart) { leading?.invoke() }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                // The row is only 28 dp tall, but the value's tap area is a full 48 x 48 dp, centred on it
                // (the phone run measured it at 55 x 22 dp); the ruler keeps its place.
                Box(
                    Modifier
                        .requiredHeight(48.dp)
                        .widthIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = enabled && onType != null, onClickLabel = "Type the $label value") { onType?.invoke() }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(valueText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = EditorColors.Ink)
                }
            }
            Box(Modifier.width(48.dp), contentAlignment = Alignment.CenterEnd) { trailing?.invoke() }
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(36.dp)
                .padding(horizontal = 16.dp)
                .semantics {
                    contentDescription = "$label slider"
                    stateDescription = valueText
                    progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(low, high), low..high)
                    if (enabled) {
                        setProgress { target ->
                            start()
                            move(snapNow(target.coerceIn(low, high)))
                            end()
                            true
                        }
                    }
                }
                .pointerInput(low, high, default, enabled) {
                    if (!enabled) return@pointerInput
                    val slop = viewConfiguration.touchSlop
                    val tickPx = RulerMath.TICK_DP * density
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var dragging = false
                        var travelled = 0f
                        var v = current
                        var lastSide = sign(snapNow(v) - default)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val dx = change.positionChange().x
                            if (!dragging) {
                                travelled += dx
                                if (abs(travelled) > slop) {
                                    dragging = true
                                    start()
                                }
                            }
                            if (dragging) {
                                v = RulerMath.drag(v, dx, tickPx, low, high)
                                val side = sign(snapNow(v) - default)
                                if (side != lastSide) {
                                    // A tick when the value passes its default.
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    lastSide = side
                                }
                                move(snapNow(v))
                                change.consume()
                            }
                        }
                        if (dragging) {
                            end()
                        } else {
                            val now = down.uptimeMillis
                            if (now - lastTap < RULER_DOUBLE_TAP_MS) {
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
            val tick = RulerMath.TICK_DP.dp.toPx()
            val cx = size.width / 2f
            val per = RulerMath.tickValue(low, high)
            val first = RulerMath.firstTick(value, low, high)
            val across = (size.width / 2f / tick).toInt() + 2
            val bottom = size.height - 2.dp.toPx()
            for (i in (first - across)..(first + across)) {
                if (i < 0 || i > RulerMath.TICKS_PER_RANGE) continue
                val tv = low + i * per
                val x = cx + (tv - value) / per * tick
                if (x < 0f || x > size.width) continue
                val major = i % RulerMath.MAJOR_EVERY == 0
                // Ticks fade towards the ends of the ruler.
                val edge = (1f - abs(x - cx) / cx).coerceIn(0f, 1f)
                val h = (if (major) 18.dp else 11.dp).toPx()
                drawLine(
                    Color.White.copy(alpha = (if (major) 0.7f else 0.4f) * (0.25f + 0.75f * edge)),
                    Offset(x, bottom - h),
                    Offset(x, bottom),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            drawLine(
                Color.White,
                Offset(cx, bottom - 30.dp.toPx()),
                Offset(cx, bottom),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

private const val RULER_DOUBLE_TAP_MS = 300L

/** A value with its sign: "+12", "-28", "0". */
internal fun signed(text: String, value: Float): String = if (value > 0f && !text.startsWith("+")) "+$text" else text
