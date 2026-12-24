package com.presetcam.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.presetcam.domain.ShootingMode
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import com.presetcam.ui.halo.PlainIconButton
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.CamShapes
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.LocalAccent
import java.util.Locale

/** "More": the other modes as discs with their names. A tap switches; holding one adds it to the dock. */
@Composable
fun MoreModesPanel(
    modes: List<ShootingMode>,
    current: ShootingMode,
    onSelect: (ShootingMode) -> Unit,
    onAddToStrip: (ShootingMode) -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val turn = LocalIconRotation.current
    // A solid dark panel under the grid, so the names read clearly over any viewfinder.
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(CamShapes.Card)
            .background(CamColors.Ink.copy(alpha = 0.86f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("more_modes"),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("More modes", style = HaloType.Head, color = Color.White, modifier = Modifier.weight(1f).semantics { heading() })
            PlainIconButton(Duo.PencilSimple, "Arrange modes", accent = LocalAccent.current, onClick = onEdit)
        }
        if (modes.isEmpty()) {
            Text(
                "Every mode is in the dock. Use the pencil to move some back here.",
                style = HaloType.Body,
                color = CamColors.TextSoft,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        }
        modes.chunked(MORE_COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                row.forEach { mode ->
                    val active = mode == current
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(CamShapes.Card)
                            .combinedClickable(
                                role = Role.Button,
                                onClickLabel = "Switch to ${mode.label}",
                                onLongClickLabel = "Add ${mode.label} to the dock",
                                onLongClick = { onAddToStrip(mode) },
                                onClick = { onSelect(mode) },
                            )
                            .testTag("more_${mode.name.lowercase(Locale.ROOT)}")
                            .semantics { selected = active }
                            .padding(vertical = 6.dp),
                    ) {
                        Box(
                            Modifier.size(56.dp).background(if (active) LocalAccent.current else CamColors.GlassLow, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            DuoIcon(
                                ModeIcons.of(mode),
                                Modifier.rotateWithPhone(turn),
                                tint = if (active) CamColors.OnAccent else Color.White,
                                accent = if (active) CamColors.OnAccent else LocalAccent.current,
                                size = 26.dp,
                            )
                        }
                        FitText(mode.label, style = HaloType.Small, color = if (active) LocalAccent.current else Color.White, modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp))
                    }
                }
                // Keeps the last row's items the same width as the full rows above.
                repeat(MORE_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** The icon of each mode. */
internal object ModeIcons {
    fun of(mode: ShootingMode): Duo = when (mode) {
        ShootingMode.NIGHT -> Duo.MoonStars
        ShootingMode.PORTRAIT -> Duo.UserFocus
        ShootingMode.BEAUTY -> Duo.Sparkle
        ShootingMode.AUTO -> Duo.MagicWand
        ShootingMode.PHOTO -> Duo.Camera
        ShootingMode.RAW_HDR -> Duo.StarFour
        ShootingMode.VIDEO -> Duo.VideoCamera
        ShootingMode.PANORAMA -> Duo.Mountains
        ShootingMode.SLOW_MOTION -> Duo.Timer
        ShootingMode.PRO -> Duo.SlidersHorizontal
        ShootingMode.PRO_VIDEO -> Duo.FilmSlate
    }
}

private const val MORE_COLUMNS = 4
