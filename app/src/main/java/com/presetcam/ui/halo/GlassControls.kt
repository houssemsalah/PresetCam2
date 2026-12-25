package com.presetcam.ui.halo

import androidx.compose.material3.LocalTextStyle
import com.presetcam.ui.components.StylePill
import com.presetcam.ui.components.StylePillBox
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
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
import java.util.Locale

/** A bare icon button (style A: no disc, no outline): a 28 dp line icon in a 48 dp touch area. */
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
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        DuoIcon(
            icon,
            if (turnWithPhone) Modifier.rotateWithPhone(turn) else Modifier,
            tint = tint.copy(alpha = fade),
            size = if (size >= 44.dp) ICON else size * 0.55f,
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
    // Style A: no background or border; the mode in use is a white pill with near-black text.
    Row(
        modifier.height(48.dp),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The modes scroll when there are many; the button for the rest stays in sight. On a
        // narrow screen or with large text the names shrink a little first (down to 12 sp), so
        // Video, Photo, Portrait and Pro stay in sight together as in the design.
        val scroll = rememberScrollState()
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val labels = remember(modes) { modes.map { it.label } }
        // Measured in the app's own font, the one the labels are drawn in.
        val labelStyle = LocalTextStyle.current.merge(DOCK_LABEL)
        val widths = remember(labels, measurer, density, labelStyle) {
            labels.map { measurer.measure(it, labelStyle, maxLines = 1, softWrap = false).size.width.toFloat() }
        }
        BoxWithConstraints(Modifier.weight(1f, fill = false)) {
            val fit = with(density) {
                ModeFit.fit(
                    widths = widths,
                    maxWidth = constraints.maxWidth.toFloat(),
                    gap = MODE_GAP.toPx(),
                    pad = MODE_PAD.toPx(),
                    tightPad = MODE_PAD_TIGHT.toPx(),
                    minWidth = StylePill.MinWidth.toPx(),
                    minScale = MIN_LABEL_SP / DOCK_LABEL.fontSize.value,
                )
            }
            val pad = if (fit.tight) MODE_PAD_TIGHT else MODE_PAD
            val fontSize = (DOCK_LABEL.fontSize.value * fit.scale).sp
        Row(
            Modifier
                .clip(CircleShape)
                .scrollFade(scroll)
                .horizontalScroll(scroll)
                .testTag("modes"),
            horizontalArrangement = Arrangement.spacedBy(MODE_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            modes.forEach { mode ->
                val active = mode == current
                val inView = remember(mode) { BringIntoViewRequester() }
                LaunchedEffect(active) { if (active) inView.bringIntoView() }
                StylePillBox(
                    selected = active,
                    sidePad = pad,
                    modifier = Modifier
                        .bringIntoViewRequester(inView)
                        .combinedClickable(
                            enabled = enabled,
                            role = Role.Tab,
                            onClickLabel = if (active) null else "Switch to ${mode.label}",
                            onLongClickLabel = "Arrange modes",
                            onLongClick = onArrange,
                            onClick = { onSelect(mode) },
                        )
                        .testTag("mode_${mode.name.lowercase(Locale.ROOT)}")
                        .semantics { selected = active },
                ) {
                    Text(
                        mode.label,
                        color = (if (active) CamColors.OnAccent else Color.White).copy(alpha = if (enabled) 1f else DISABLED),
                        // Keeps the app's font (Figtree); a bare TextStyle fell back to the phone's own.
                        style = LocalTextStyle.current.copy(shadow = if (active) null else PhotoShadow),
                        fontSize = fontSize,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        }
        // The disc stays 40 dp; the touch area around it is the 48 dp minimum.
        Box(
            Modifier
                .size(48.dp, 48.dp)
                .clip(CircleShape)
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
            Box(Modifier.size(40.dp).clip(CircleShape).background(if (moreOpen) Color.White else Color.Transparent), contentAlignment = Alignment.Center) {
                DuoIcon(Duo.DotsNine, tint = (if (moreOpen) CamColors.OnAccent else Color.White).copy(alpha = if (enabled) 1f else DISABLED), size = 22.dp)
            }
        }
    }
}

private const val DISABLED = 0.4f
private val DOCK_LABEL = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
private val MODE_PAD = 14.dp
private val MODE_PAD_TIGHT = 12.dp
private val MODE_GAP = 1.dp
private const val MIN_LABEL_SP = 12f
private val ICON = 28.dp
private val FADE = 20.dp

/**
 * Fades the row's edge where more of it scrolls on, so a mode name that does not fit reads as
 * "scroll for more" instead of looking cut off.
 */
private fun Modifier.scrollFade(scroll: androidx.compose.foundation.ScrollState): Modifier =
    graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val fade = FADE.toPx().coerceAtMost(size.width / 4)
            if (scroll.value < scroll.maxValue) {
                drawRect(
                    Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - fade, endX = size.width),
                    topLeft = Offset(size.width - fade, 0f),
                    size = androidx.compose.ui.geometry.Size(fade, size.height),
                    blendMode = BlendMode.DstIn,
                )
            }
            if (scroll.value > 0) {
                drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = 0f, endX = fade),
                    size = androidx.compose.ui.geometry.Size(fade, size.height),
                    blendMode = BlendMode.DstIn,
                )
            }
        }

/**
 * How the camera modes fit their row: each pill is its label plus padding, and never narrower than
 * [StylePill.MinWidth]. The normal padding when all fit; otherwise the tighter padding, then the
 * labels shrink (down to [minScale]) so Video, Photo, Portrait and Pro stay in sight together.
 */
internal object ModeFit {
    data class Fit(val tight: Boolean, val scale: Float)

    fun total(widths: List<Float>, scale: Float, pad: Float, minWidth: Float, gap: Float): Float =
        widths.sumOf { maxOf(it * scale + 2 * pad, minWidth).toDouble() }.toFloat() + gap * (widths.size - 1).coerceAtLeast(0)

    fun fit(widths: List<Float>, maxWidth: Float, gap: Float, pad: Float, tightPad: Float, minWidth: Float, minScale: Float): Fit {
        if (widths.isEmpty() || total(widths, 1f, pad, minWidth, gap) <= maxWidth) return Fit(tight = false, scale = 1f)
        var scale = 1f
        while (scale > minScale && total(widths, scale, tightPad, minWidth, gap) > maxWidth) scale -= SCALE_STEP
        return Fit(tight = true, scale = scale.coerceAtLeast(minScale))
    }

    private const val SCALE_STEP = 0.02f
}
