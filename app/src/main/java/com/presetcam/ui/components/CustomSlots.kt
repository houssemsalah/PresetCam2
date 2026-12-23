package com.presetcam.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.LocalAccent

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
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .combinedClickable(
                        onClickLabel = if (filled) "Use custom set-up C$slot" else "Save this set-up as C$slot",
                        onLongClickLabel = "Save this set-up as C$slot",
                        onLongClick = { onSave(slot) },
                        onClick = { if (filled) onRecall(slot) else onSave(slot) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(38.dp)
                        .background(if (active) LocalAccent.current else CamColors.Glass, CircleShape)
                        .border(1.dp, if (active) Color.Transparent else CamColors.GlassLine, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "C$slot",
                        style = HaloType.SmallStrong,
                        color = when {
                            active -> CamColors.OnAccent
                            filled -> Color.White
                            else -> CamColors.TextSoft
                        },
                    )
                }
            }
        }
    }
}
