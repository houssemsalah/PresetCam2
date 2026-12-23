package com.presetcam.ui.halo

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.ShootingMode
import com.presetcam.ui.components.LocalIconRotation
import com.presetcam.ui.components.rotateWithPhone
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.LocalAccent
import java.util.Locale

/** A round dark-glass button with a two-tone icon: 48 dp, so it is easy to hit without looking. */
@Composable
internal fun GlassButton(
    icon: Duo,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 48.dp,
    tint: Color = Color.White,
    turnWithPhone: Boolean = true,
    onClick: () -> Unit,
) {
    val turn = LocalIconRotation.current
    val fade = if (enabled) 1f else DISABLED
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(CamColors.Glass)
            .border(1.dp, CamColors.GlassLine, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        DuoIcon(
            icon,
            if (turnWithPhone) Modifier.rotateWithPhone(turn) else Modifier,
            tint = tint.copy(alpha = fade),
            accent = LocalAccent.current.copy(alpha = fade),
        )
    }
}

/**
 * The modes, always in the same place: the one in use lights up where it is instead of the row
 * moving. A long press arranges them; the dots at the end hold the other modes.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ModeDock(
    modes: List<ShootingMode>,
    current: ShootingMode,
    enabled: Boolean,
    moreOpen: Boolean,
    onSelect: (ShootingMode) -> Unit,
    onMore: () -> Unit,
    onArrange: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccent.current
    Row(
        modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(CamColors.Glass)
            .border(1.dp, CamColors.GlassLine, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The modes scroll when there are many; the button for the rest stays in sight.
        Row(
            Modifier.weight(1f, fill = false).clip(CircleShape).horizontalScroll(rememberScrollState()).testTag("modes"),
            horizontalArrangement = Arrangement.spacedBy(1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            modes.forEach { mode ->
                val active = mode == current
                val inView = remember(mode) { BringIntoViewRequester() }
                LaunchedEffect(active) { if (active) inView.bringIntoView() }
                Box(
                    Modifier
                        .bringIntoViewRequester(inView)
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(if (active) CamColors.GlassHigh else Color.Transparent)
                        .combinedClickable(
                            enabled = enabled,
                            role = Role.Tab,
                            onClickLabel = if (active) null else "Switch to ${mode.label}",
                            onLongClickLabel = "Arrange modes",
                            onLongClick = onArrange,
                            onClick = { if (!active) onSelect(mode) },
                        )
                        .testTag("mode_${mode.name.lowercase(Locale.ROOT)}")
                        .semantics { selected = active }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        mode.label,
                        color = (if (active) accent else Color.White).copy(alpha = if (enabled) 1f else DISABLED),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        Box(
            Modifier
                .size(32.dp, 40.dp)
                .clip(CircleShape)
                .background(if (moreOpen) CamColors.GlassHigh else Color.Transparent)
                .combinedClickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = if (moreOpen) "Close more modes" else "More modes",
                    onLongClickLabel = "Arrange modes",
                    onLongClick = onArrange,
                    onClick = onMore,
                )
                .testTag("mode_more")
                .semantics { contentDescription = if (moreOpen) "Close more modes" else "More modes" },
            contentAlignment = Alignment.Center,
        ) {
            DuoIcon(Duo.DotsNine, tint = (if (moreOpen) accent else Color.White).copy(alpha = if (enabled) 1f else DISABLED), size = 20.dp)
        }
    }
}

private const val DISABLED = 0.4f
