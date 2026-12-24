package com.presetcam.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Style A's one selected-item shape, used by every bar (camera modes, editor tabs, group tabs,
 * crop ratios, control segments): a white capsule of a fixed height inside a 48 dp touch target.
 * The height does not follow the text, so a large phone font or a bold system font can't make the
 * pill taller than its bar, and a short label ("AI", "1x") is still a capsule, never an egg.
 */
object StylePill {
    /** The white pill's height, the same in every bar. */
    val Height: Dp = 36.dp

    /** The touch target around it. */
    val Target: Dp = 48.dp

    /** Space each side of the label inside the pill. */
    val SidePad: Dp = 14.dp

    /** A short label still gets a pill clearly wider than tall. */
    val MinWidth: Dp = Height + 20.dp
}

/**
 * A selectable item drawn as [StylePill]: [modifier] carries the click or selectable and the
 * semantics (it is the 48 dp target); the pill inside is white when [selected].
 */
@Composable
fun StylePillBox(
    selected: Boolean,
    modifier: Modifier = Modifier,
    pillColor: Color = Color.White,
    sidePad: Dp = StylePill.SidePad,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        // Clipped before the caller's click, so the ripple is a capsule too.
        Modifier
            .heightIn(min = StylePill.Target)
            .clip(CircleShape)
            .then(modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .height(StylePill.Height)
                .widthIn(min = StylePill.MinWidth)
                .clip(CircleShape)
                .background(if (selected) pillColor else Color.Transparent)
                .padding(horizontal = sidePad),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}
