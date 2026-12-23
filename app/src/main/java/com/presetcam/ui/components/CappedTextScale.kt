package com.presetcam.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.presetcam.domain.CameraTextScale

/** The current density with its text size capped at [CameraTextScale.MAX] (R-046). */
@Composable
fun cappedTextDensity(): Density {
    val density = LocalDensity.current
    val capped = CameraTextScale.cap(density.fontScale)
    return if (capped == density.fontScale) density else Density(density.density, capped)
}

/** Text inside follows the phone's text size up to [CameraTextScale.MAX] (R-046). */
@Composable
fun CappedTextScale(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDensity provides cappedTextDensity(), content = content)
}
