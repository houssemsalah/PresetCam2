package com.presetcam.ui.halo

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Parsed once per icon and kept: the camera screen shows the same handful all the time. */
private object DuoPaths {
    private val lines = HashMap<Duo, Path>()
    private val fills = HashMap<Duo, Path>()

    fun line(icon: Duo): Path = lines.getOrPut(icon) { parse(icon.line) }

    fun fill(icon: Duo): Path? = icon.fill?.let { data -> fills.getOrPut(icon) { parse(data) } }

    private fun parse(data: String): Path = PathParser().parsePathString(data).toPath().apply { fillType = PathFillType.NonZero }
}

/** Draws [icon] with its outline in [tint] and its soft shape in [accent]. Decorative: the caller names the control. */
@Composable
internal fun DuoIcon(icon: Duo, modifier: Modifier = Modifier, tint: Color = Color.White, accent: Color = tint, size: Dp = 24.dp) {
    val line = remember(icon) { DuoPaths.line(icon) }
    val fill = remember(icon) { DuoPaths.fill(icon) }
    Canvas(modifier.size(size)) {
        scale(this.size.minDimension / GRID, pivot = Offset.Zero) {
            fill?.let { drawPath(it, accent, alpha = FILL_ALPHA) }
            drawPath(line, tint)
        }
    }
}

private const val GRID = 256f
private const val FILL_ALPHA = 0.62f
