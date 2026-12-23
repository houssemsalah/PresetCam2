package com.presetcam.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.stack.MultiFrame
import com.presetcam.ui.theme.CamColors

/** The multi-frame choices a mode offers, with the label each gets there. */
data class MultiFrameChoice(val options: List<Pair<MultiFrame, String>>, val selected: MultiFrame) {
    companion object {
        /** The capture types [mode] offers with [selected] in use, or null where there is no choice. */
        fun of(mode: ShootingMode, selected: MultiFrame): MultiFrameChoice? = when (mode) {
            // Pro adds the brackets and stacks a photographer sets up on purpose.
            ShootingMode.PRO -> MultiFrameChoice(
                (listOf(MultiFrame.OFF, MultiFrame.SMART, MultiFrame.HDR) + MultiFrame.entries.filter { it.proOnly }).map { it to it.label },
                selected,
            )
            ShootingMode.PHOTO, ShootingMode.BEAUTY -> MultiFrameChoice(
                listOf(MultiFrame.OFF to "Single", MultiFrame.SMART to "Smart", MultiFrame.HDR to "HDR merge"),
                selected,
            )
            ShootingMode.NIGHT -> MultiFrameChoice(listOf(MultiFrame.OFF to "Phone Night", MultiFrame.NIGHT to "Night stack"), selected)
            else -> null
        }
    }
}

/** Single / Smart / HDR in photo modes; phone Night vs PresetCam night stack in Night. */
@Composable
fun MultiFrameChips(choice: MultiFrameChoice, onSelect: (MultiFrame) -> Unit) {
    // Pro mode lists ten captures: the row scrolls sideways rather than squeezing them.
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        choice.options.forEach { (mode, label) ->
            val selected = mode == choice.selected
            Text(
                label,
                color = if (selected) CamColors.OnAccent else Color.White,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) CamColors.Accent else CamColors.Scrim)
                    .clickable(enabled = !selected, onClickLabel = "$label: ${mode.description}") { onSelect(mode) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

/** Progress of a burst being captured or merged, centred over the viewfinder. */
@Composable
fun StackBadge(text: String?, modifier: Modifier = Modifier) {
    if (text == null) return
    Text(
        text,
        color = Color.White,
        fontSize = 15.sp,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(CamColors.Scrim)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { contentDescription = "Multi-frame photo: $text" },
    )
}
