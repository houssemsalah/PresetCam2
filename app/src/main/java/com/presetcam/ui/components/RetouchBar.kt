package com.presetcam.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.retouch.RetouchSettings
import com.presetcam.domain.retouch.RetouchStyle
import com.presetcam.ui.theme.CamColors
import kotlin.math.roundToInt

/** One adjustable part of the retouch, with how it reads from and writes to [RetouchSettings]. */
enum class RetouchControl(
    val label: String,
    val description: String,
    val read: (RetouchSettings) -> Int,
    val write: (RetouchSettings, Int) -> RetouchSettings,
) {
    SMOOTHING("Smooth", "Skin smoothing", { it.smoothing }, { s, v -> s.copy(smoothing = v) }),
    TEXTURE("Texture", "Pore texture kept on top of the smoothing", { it.texture }, { s, v -> s.copy(texture = v) }),
    BLEMISHES("Spots", "Blemish removal", { it.blemishes }, { s, v -> s.copy(blemishes = v) }),
    EVEN_TONE("Tone", "Even skin tone", { it.evenTone }, { s, v -> s.copy(evenTone = v) }),
    UNDER_EYE("Under-eye", "Dark circle lift", { it.underEye }, { s, v -> s.copy(underEye = v) }),
    EYES("Eyes", "Eye clarity", { it.eyes }, { s, v -> s.copy(eyes = v) }),
    TEETH("Teeth", "Teeth whitening", { it.teeth }, { s, v -> s.copy(teeth = v) }),
    SLIM("Slim", "Slimmer face (shape change)", { it.slimFace }, { s, v -> s.copy(slimFace = v) }),
    BIG_EYES("Big eyes", "Larger eyes (shape change)", { it.enlargeEyes }, { s, v -> s.copy(enlargeEyes = v) }),
}

/**
 * Retouch Studio controls above the shutter in Beauty mode: style chips, and on demand one
 * thin slider for the chosen part of the face. The viewfinder previews the skin smoothing; the
 * saved photo gets the full face-aware retouch.
 */
@Composable
fun RetouchBar(settings: RetouchSettings, onChange: (RetouchSettings) -> Unit) {
    var adjusting by rememberSaveable { mutableStateOf(false) }
    var control by rememberSaveable { mutableStateOf(RetouchControl.SMOOTHING) }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            RetouchStyle.entries.filter { it != RetouchStyle.CUSTOM || settings.style == RetouchStyle.CUSTOM }.forEach { style ->
                Chip(
                    text = style.label,
                    selected = settings.style == style,
                    clickLabel = "Retouch style ${style.label}: ${style.description}",
                ) { if (style != RetouchStyle.CUSTOM) onChange(settings.withStyle(style)) }
            }
            Chip(
                text = if (adjusting) "Done" else "Adjust",
                selected = adjusting,
                clickLabel = if (adjusting) "Hide retouch sliders" else "Show retouch sliders",
            ) { adjusting = !adjusting }
        }
        if (adjusting) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(RetouchControl.entries, key = { it.name }) { item ->
                    Chip(
                        text = "${item.label} ${item.read(settings)}",
                        selected = item == control,
                        clickLabel = "Adjust ${item.description}",
                    ) { control = item }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .background(CamColors.Scrim, RoundedCornerShape(50))
                    .padding(horizontal = 14.dp),
            ) {
                Text(control.label, color = Color.White, fontSize = 12.sp, modifier = Modifier.width(LABEL_WIDTH))
                Slider(
                    value = control.read(settings).toFloat(),
                    onValueChange = { v ->
                        onChange(control.write(settings, v.roundToInt()).copy(style = RetouchStyle.CUSTOM).normalized())
                    },
                    valueRange = 0f..RetouchSettings.MAX.toFloat(),
                    modifier = Modifier.weight(1f).semantics { contentDescription = control.description },
                )
            }
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, clickLabel: String, onClick: () -> Unit) {
    Text(
        text,
        color = if (selected) CamColors.OnAccent else Color.White,
        fontSize = 12.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) CamColors.Accent else CamColors.Scrim)
            .clickable(onClickLabel = clickLabel, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

private val LABEL_WIDTH = 72.dp
