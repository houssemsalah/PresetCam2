package com.presetcam.ui.components

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * One line of text that shrinks (down to [minSize]) to fit its space instead of being cut with
 * "..." or clipped at the edge: a label in a fixed row stays whole on a narrow or zoomed screen.
 */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    size: TextUnit = TextUnit.Unspecified,
    weight: FontWeight? = null,
    align: TextAlign = TextAlign.Center,
    style: TextStyle = LocalTextStyle.current,
    minSize: TextUnit = 9.sp,
) {
    val base = style.merge(
        TextStyle(
            color = if (color != Color.Unspecified) color else style.color,
            fontSize = if (size != TextUnit.Unspecified) size else style.fontSize,
            fontWeight = weight ?: style.fontWeight,
            textAlign = align,
        ),
    )
    val max = if (base.fontSize != TextUnit.Unspecified) base.fontSize else 14.sp
    BasicText(
        text = text,
        modifier = modifier,
        style = base,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        autoSize = TextAutoSize.StepBased(minFontSize = minOf(minSize.value, max.value).sp, maxFontSize = max, stepSize = 0.5.sp),
    )
}
