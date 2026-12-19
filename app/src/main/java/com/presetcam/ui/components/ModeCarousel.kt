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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.ShootingMode
import com.presetcam.ui.theme.CamColors
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import java.util.Locale

/**
 * The One UI mode strip: uppercase labels in a horizontally scrolling row that snaps the
 * selected mode to the centre. Flinging the row or tapping a label switches modes; a long
 * press on any label opens [onArrange] (order and hide modes), like the stock camera's "More".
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

    LaunchedEffect(current, modes) {
        val index = modes.indexOf(current)
        if (index >= 0) listState.animateScrollToItem(index)
    }
    // A fling that settles on another label selects it.
    LaunchedEffect(listState, modes) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .drop(1)
            .collect { scrolling ->
                if (!scrolling) {
                    val layout = listState.layoutInfo
                    val centre = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
                    val settled = layout.visibleItemsInfo.minByOrNull { kotlin.math.abs(it.offset + it.size / 2 - centre) }
                    val mode = settled?.index?.let(modes::getOrNull)
                    if (mode != null && mode != current && enabled) onSelect(mode)
                }
            }
    }

    BoxWithConstraints(modifier.fillMaxWidth().height(44.dp)) {
        val side = maxWidth / 2 - 44.dp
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
                    label = "modeColor",
                )
                Text(
                    text = mode.label.uppercase(Locale.ROOT),
                    color = color,
                    fontSize = 14.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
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
                        .semantics { selected = active }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
    }
}
