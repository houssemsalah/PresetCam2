package com.presetcam.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.ui.theme.CamColors

/**
 * Pro mode's C1 to C3 custom slots. [filled] says which slots hold a set-up, [active] which one
 * is in use (0 = none). A tap on a filled slot recalls it, a tap on an empty one saves the
 * current set-up there, and a long press saves over it.
 */
data class CustomSlotsState(val filled: List<Boolean>, val active: Int)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CustomSlots(state: CustomSlotsState, onRecall: (Int) -> Unit, onSave: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        state.filled.forEachIndexed { index, filled ->
            val slot = index + 1
            val active = slot == state.active
            Text(
                "C$slot",
                color = when {
                    active -> CamColors.OnAccent
                    filled -> Color.White
                    else -> Color.White.copy(alpha = EMPTY_ALPHA)
                },
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (active) CamColors.Accent else CamColors.Scrim)
                    .border(1.dp, if (filled || active) Color.Transparent else Color.White.copy(alpha = EMPTY_ALPHA), RoundedCornerShape(14.dp))
                    .combinedClickable(
                        onClickLabel = if (filled) "Use custom set-up C$slot" else "Save this set-up as C$slot",
                        onLongClickLabel = "Save this set-up as C$slot",
                        onLongClick = { onSave(slot) },
                        onClick = { if (filled) onRecall(slot) else onSave(slot) },
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

private const val EMPTY_ALPHA = 0.5f
