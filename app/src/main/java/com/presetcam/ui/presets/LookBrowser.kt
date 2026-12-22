package com.presetcam.ui.presets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.presetcam.domain.Look
import com.presetcam.domain.LookGroup
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.rememberReduceMotion

/**
 * Looks grouped by feel (Natural, Vivid, Warm, Soft, Cinematic, Black & white, then Pro), as one
 * horizontal row: each group is a small labelled block of chips, so the row reads as sections
 * instead of 20 identical chips. The selected look is scrolled into view when it changes.
 *
 * @param selected the look in use.
 * @param onSelect a look was tapped.
 * @param looks the looks to offer (all by default), in any order; the groups set the order.
 */
@Composable
fun LookBrowser(
    selected: Look,
    onSelect: (Look) -> Unit,
    modifier: Modifier = Modifier,
    looks: List<Look> = Look.entries,
) {
    val sections = remember(looks) { LookGroup.grouped(looks) }
    val listState = rememberLazyListState()
    val reduceMotion = rememberReduceMotion()
    LaunchedEffect(selected, sections) {
        val index = sections.indexOfFirst { (_, inGroup) -> selected in inGroup }
        if (index >= 0) {
            if (reduceMotion) listState.scrollToItem(index) else listState.animateScrollToItem(index)
        }
    }
    LazyRow(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(sections, key = { it.first.name }) { (group, inGroup) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.padding(start = 4.dp).semantics(mergeDescendants = true) { heading() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(PresetIcons.of(group), contentDescription = null, tint = CamColors.Secondary, modifier = Modifier.size(14.dp))
                    Text(group.label, style = MaterialTheme.typography.labelMedium, color = CamColors.Secondary)
                    group.caption?.let { Text("· $it", style = MaterialTheme.typography.labelMedium, color = CamColors.Secondary) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    inGroup.forEach { look ->
                        FilterChip(
                            selected = look == selected,
                            onClick = { onSelect(look) },
                            label = { Text(look.label, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CamColors.Accent,
                                selectedLabelColor = CamColors.OnAccent,
                            ),
                        )
                    }
                }
            }
        }
    }
}
