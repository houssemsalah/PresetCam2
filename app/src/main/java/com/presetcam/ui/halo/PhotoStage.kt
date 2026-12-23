package com.presetcam.ui.halo

import android.graphics.Bitmap
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.CamShapes
import com.presetcam.ui.theme.LocalAccent
import kotlin.math.min

/** Where a taken photo sits on its page: whole, as large as its place allows. */
internal object PhotoFit {
    /** The size of a [photoWidth] x [photoHeight] photo inside [box]; [box] itself while the photo isn't known. */
    fun size(photoWidth: Int, photoHeight: Int, box: Size): Size {
        if (photoWidth <= 0 || photoHeight <= 0 || box.width <= 0f || box.height <= 0f) return box
        val scale = min(box.width / photoWidth, box.height / photoHeight)
        return Size(photoWidth * scale, photoHeight * scale)
    }
}

/** The soft light of [photo] for the page around it. The last light stays until the next is ready, so pages cross-fade. */
@Composable
internal fun rememberPhotoLight(photo: Bitmap?): ImageBitmap? {
    var light by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(photo) {
        val source = photo ?: return@LaunchedEffect
        // Photos decoded for the screen may live in graphics memory, which the CPU can't read.
        val readable = if (source.config == Bitmap.Config.HARDWARE) source.copy(Bitmap.Config.ARGB_8888, false) else source
        if (readable != null) light = AmbientLight.of(readable)
    }
    return light
}

/** Messages in the app's own shape and the accent of the page. */
@Composable
internal fun HaloMessages(state: SnackbarHostState, modifier: Modifier = Modifier, bottom: Dp = 0.dp) {
    SnackbarHost(state, modifier.navigationBarsPadding().padding(bottom = bottom)) { data ->
        Snackbar(data, shape = CamShapes.Card, containerColor = CamColors.Card, contentColor = Color.White, actionColor = LocalAccent.current)
    }
}
