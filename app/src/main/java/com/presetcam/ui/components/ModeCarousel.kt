package com.presetcam.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.ShootingMode
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.Motion
import com.presetcam.ui.theme.motionTween
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import java.util.Locale

/**
 * The One UI mode strip: uppercase labels in a horizontally scrolling row that keeps the selected
 * mode in the exact centre, whatever the label's width ("PRO VIDEO" is wider than "PRO"). The row
 * fades out at both edges, so a label cut by the screen edge reads as "more this way". Flinging the
 * row or tapping a label switches modes; a long press on any label opens [onArrange] (order and
 * hide modes), like the stock camera's "More".
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ModeCarousel(
    modes: List<ShootingMode>,
    current: ShootingMode,
    enabled: Boolean,
    onSelect: (ShootingMode) -> Unit,
    modifier: Modifier = Modifier,
    onArrange: (() -> Unit)? = null,
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = modes.indexOf(current).coerceAtLeast(0))
    val fling = rememberSnapFlingBehavior(listState)
    val currentMode by rememberUpdatedState(current)
    val currentEnabled by rememberUpdatedState(enabled)
    val select by rememberUpdatedState(onSelect)

    LaunchedEffect(current, modes) {
        val index = modes.indexOf(current)
        if (index >= 0) listState.centre(index, animate = true)
    }
    // A fling that settles on another label selects it; one that settles back is re-centred.
    LaunchedEffect(listState, modes) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .drop(1)
            .collect { scrolling ->
                if (scrolling) return@collect
                val index = ModeCentring.nearestToCentre(listState) ?: return@collect
                val mode = modes.getOrNull(index)
                if (mode != null && mode != currentMode && currentEnabled) {
                    select(mode)
                } else {
                    val selected = modes.indexOf(currentMode)
                    if (selected >= 0) listState.centre(selected, animate = true)
                }
            }
    }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .testTag("modes")
            // Edge fades: the row is drawn off-screen, then masked by a horizontal gradient.
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.horizontalGradient(
                        0f to Color.Transparent,
                        EDGE_FADE to Color.Black,
                        1f - EDGE_FADE to Color.Black,
                        1f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        // Half the width on each side, so the first and last labels can reach the centre too.
        val side = maxWidth / 2
        LazyRow(
            state = listState,
            flingBehavior = fling,
            userScrollEnabled = enabled,
            contentPadding = PaddingValues(horizontal = side),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(modes, key = { _, mode -> mode.name }) { _, mode ->
                val active = mode == current
                val color by animateColorAsState(
                    when {
                        active -> Color.White
                        enabled -> CamColors.Secondary
                        else -> CamColors.Secondary.copy(alpha = 0.4f)
                    },
                    animationSpec = motionTween(Motion.SHORT_MS),
                    label = "modeColor",
                )
                Text(
                    text = ModeCentring.label(mode),
                    color = color,
                    fontSize = 14.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .combinedClickable(
                            enabled = enabled,
                            role = Role.Tab,
                            onClickLabel = if (active) null else "Switch to ${mode.label}",
                            onLongClickLabel = if (onArrange != null) "Arrange modes" else null,
                            onLongClick = onArrange,
                            onClick = { if (!active) onSelect(mode) },
                        )
                        .testTag("mode_${mode.name.lowercase(Locale.ROOT)}")
                        .semantics { selected = active }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
    }
}

/** Share of the strip's width, at each edge, over which labels fade out. */
private const val EDGE_FADE = 0.12f

/** Pure helpers of the mode strip (label text, centring, which item sits nearest the centre). */
internal object ModeCentring {
    /** The strip's label: the mode's full name in capitals, never shortened ("PRO VIDEO"). */
    fun label(mode: ShootingMode): String = mode.label.uppercase(Locale.ROOT)

    /**
     * Scroll offset (px) that puts the centre of an item of [itemSize] at the centre of the
     * viewport, given content padding of half the viewport before the first item.
     */
    fun centringOffset(itemSize: Int): Int = itemSize / 2

    /** The index of the item whose centre is nearest [centre], from (index, offset, size) triples. */
    fun nearest(items: List<Triple<Int, Int, Int>>, centre: Int): Int? =
        items.minByOrNull { (_, offset, size) -> kotlin.math.abs(offset + size / 2 - centre) }?.first

    fun nearestToCentre(state: LazyListState): Int? {
        val layout = state.layoutInfo
        val centre = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
        return nearest(layout.visibleItemsInfo.map { Triple(it.index, it.offset, it.size) }, centre)
    }
}

/** Scrolls so the item at [index] sits in the exact centre; brings it on screen first to measure it. */
private suspend fun LazyListState.centre(index: Int, animate: Boolean) {
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    // Already centred: no scroll, so the settle watcher above is not woken again.
    val centre = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
    if (item != null && kotlin.math.abs(item.offset + item.size / 2 - centre) <= 1) return
    val known = item?.size
    if (known == null) scrollToItem(index)
    val size = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.size ?: return
    val offset = ModeCentring.centringOffset(size)
    if (animate && known != null) animateScrollToItem(index, offset) else scrollToItem(index, offset)
}
