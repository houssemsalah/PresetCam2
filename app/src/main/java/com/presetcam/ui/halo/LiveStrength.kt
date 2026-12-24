package com.presetcam.ui.halo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.FilterSettings
import com.presetcam.ui.components.ThinSlider
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The preset's strength in the live camera: how much of its look the viewfinder and the photo
 * get, 10 % to 150 %. 100 % is the preset as designed. The floor stays above 0 so the camera
 * keeps its colour pipeline while the finger moves (0 would switch it off and rebind).
 */
object LiveStrength {
    const val MIN: Float = 0.1f
    const val MAX: Float = FilterSettings.MAX_INTENSITY
    const val DEFAULT: Float = 1f

    /** Within this of 100 % the slider rests on 100 %, so the designed look is easy to find again. */
    const val SNAP: Float = 0.04f

    fun clamp(value: Float): Float = value.coerceIn(MIN, MAX)

    fun snap(value: Float): Float = clamp(if (abs(value - DEFAULT) <= SNAP) DEFAULT else value)

    fun percent(value: Float): Int = (clamp(value) * 100f).roundToInt()

    fun label(value: Float): String = "${percent(value)}%"
}

/**
 * Style A: a drop icon and the strength in plain white, beside the preset's name. A tap opens
 * the strength slider in the name's place.
 */
@Composable
internal fun StrengthChip(value: Float, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = LiveStrength.label(value)
    Row(
        modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = "Change strength", onClick = onClick)
            .testTag("preset_strength")
            .clearAndSetSemantics {
                contentDescription = "Preset strength $label"
                stateDescription = label
            }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DuoIcon(Duo.DropHalf, size = 20.dp)
        Text(
            label,
            color = Color.White,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            style = LocalTextStyle.current.copy(shadow = PhotoShadow),
        )
    }
}

/**
 * The strength slider, shown where the preset's name was: drop icon, slider, the value, and a
 * check that puts the name back. A tap on the value goes back to 100 %.
 */
@Composable
internal fun LiveStrengthBar(value: Float, onChange: (Float) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val label = LiveStrength.label(value)
    Row(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 16.dp)
            .testTag("strength_bar"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuoIcon(Duo.DropHalf, size = 22.dp)
        ThinSlider(
            value = value,
            onValueChange = { onChange(LiveStrength.snap(it)) },
            valueRange = LiveStrength.MIN..LiveStrength.MAX,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
                .semantics {
                    contentDescription = "Preset strength"
                    stateDescription = label
                },
        )
        Box(
            Modifier
                .width(56.dp)
                .height(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Back to 100%") { onChange(LiveStrength.DEFAULT) }
                .clearAndSetSemantics { contentDescription = "Strength $label. Reset to 100%" },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                color = Color.White,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                style = LocalTextStyle.current.copy(shadow = PhotoShadow),
            )
        }
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Done", onClick = onDone)
                .testTag("strength_done")
                .clearAndSetSemantics { contentDescription = "Done" },
            contentAlignment = Alignment.Center,
        ) { DuoIcon(Duo.Check, size = 24.dp) }
    }
}
