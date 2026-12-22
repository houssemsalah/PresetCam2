package com.presetcam.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.presetcam.ui.theme.CamColors

/**
 * What a screen shows when it has nothing to list yet: an icon, a title, one line saying what to
 * do, and optionally the button that does it (docs/UX_ANALYSIS.md section 4 §2.3, F16).
 *
 * The icon is decorative (the title says it all to TalkBack); the title is a heading so TalkBack
 * users can jump to it; the layout wraps and grows with large fonts instead of clipping.
 */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size(72.dp).background(CamColors.Card, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = CamColors.Accent, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(6.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = CamColors.Secondary,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(containerColor = CamColors.Accent, contentColor = CamColors.OnAccent),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(actionLabel, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

/** The texts and icons of the app's empty states, kept together so they read as one voice. */
object EmptyStates {
    data class Content(val icon: ImageVector, val title: String, val message: String, val actionLabel: String?)

    /** The gallery before PresetCam has saved a photo. Action: back to the camera. */
    val GALLERY = Content(
        icon = Icons.Outlined.CameraAlt,
        title = "Take your first photo",
        message = "Photos you take with PresetCam appear here, ready to edit or try looks on.",
        actionLabel = "Open the camera",
    )

    /** Imported styles before anything was imported. Action: open the import screen. */
    val IMPORTED_STYLES = Content(
        icon = Icons.Outlined.FileUpload,
        title = "Import from Lightroom",
        message = "Bring your presets: .xmp, .lrtemplate, DNG or .cube files, several at once, a folder or a zip.",
        actionLabel = "Import presets",
    )

    /** The favourites view with no favourite yet. No button: the gesture is the action. */
    val NO_FAVOURITES = Content(
        icon = Icons.Outlined.StarBorder,
        title = "No favourites yet",
        message = "Long-press a preset and tap the star to keep it on the camera strip.",
        actionLabel = null,
    )
}

/** [EmptyState] filled from one of [EmptyStates]; [onAction] is ignored when it has no button. */
@Composable
fun EmptyState(content: EmptyStates.Content, modifier: Modifier = Modifier, onAction: (() -> Unit)? = null) {
    EmptyState(
        icon = content.icon,
        title = content.title,
        message = content.message,
        modifier = modifier,
        actionLabel = content.actionLabel,
        onAction = onAction,
    )
}
