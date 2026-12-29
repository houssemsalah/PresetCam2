package com.presetcam.ui.diagnostics

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.presetcam.diagnostics.recorder.CrashRecorder
import com.presetcam.diagnostics.recorder.DiagnosticsExporter
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface ExportState {
    data class Packing(val done: Long, val total: Long) : ExportState
    data class Ready(val zip: File, val bytes: Long, val versions: Int) : ExportState
    data class Failed(val message: String) : ExportState
}

/**
 * Export diagnostics (docs/design/crash-reporting.md, 9): packs the zip off the main thread with a
 * progress bar and Cancel, then shows its size and shares it only when Share is pressed. Used by
 * Settings and by the "Lumora stopped" screen. [onClose] runs when the dialog goes away.
 */
@Composable
fun ExportDiagnosticsDialog(recorder: CrashRecorder, onClose: () -> Unit) {
    val context = LocalContext.current
    val cancel = remember { AtomicBoolean(false) }
    var state by remember { mutableStateOf<ExportState>(ExportState.Packing(0, 1)) }
    // While the zip is packed, the screen stays on: if it turned off, the phone would stop the
    // app's process (Android freezes an app that is no longer in front) and the export would wait.
    val view = LocalView.current
    val packing = state is ExportState.Packing
    DisposableEffect(view, packing) {
        view.keepScreenOn = packing
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(recorder) {
        state = withContext(Dispatchers.IO) {
            try {
                val (zip, summary) = recorder.export(
                    progress = { done, total -> state = ExportState.Packing(done, total) },
                    cancelled = { cancel.get() },
                )
                ExportState.Ready(zip, zip.length(), summary.versions.size)
            } catch (full: CrashRecorder.NotEnoughSpace) {
                ExportState.Failed(
                    "Not enough free space: the zip needs about ${Formatter.formatShortFileSize(context, full.neededBytes)} " +
                        "and ${Formatter.formatShortFileSize(context, full.freeBytes)} is free.",
                )
            } catch (ignored: DiagnosticsExporter.Cancelled) {
                null
            } catch (e: IOException) {
                ExportState.Failed("Could not write the diagnostics zip (${e.message.orEmpty()}).")
            }
        } ?: run {
            onClose()
            return@LaunchedEffect
        }
    }
    when (val s = state) {
        is ExportState.Packing -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Packing diagnostics") },
            text = {
                Column {
                    LinearProgressIndicator(
                        progress = { if (s.total > 0) (s.done.toFloat() / s.total).coerceIn(0f, 1f) else 0f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("${Formatter.formatShortFileSize(context, s.done)} of about ${Formatter.formatShortFileSize(context, s.total)}")
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { cancel.set(true) }) { Text("Cancel") } },
        )
        is ExportState.Ready -> AlertDialog(
            onDismissRequest = onClose,
            title = { Text("Diagnostics ready") },
            text = {
                Text(
                    "${s.zip.name}, ${Formatter.formatShortFileSize(context, s.bytes)}, ${s.versions} " +
                        "${if (s.versions == 1) "version" else "versions"}. It stays on this phone until you share it.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        shareZip(context, s.zip, s.versions)
                        onClose()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                ) { Text("Share") }
            },
            dismissButton = { TextButton(onClick = onClose) { Text("Close") } },
        )
        is ExportState.Failed -> AlertDialog(
            onDismissRequest = onClose,
            title = { Text("Diagnostics not exported") },
            text = { Text(s.message) },
            confirmButton = { TextButton(onClick = onClose) { Text("OK") } },
        )
    }
}

private fun shareZip(context: Context, zip: File, versions: Int) {
    val uri = FileProvider.getUriForFile(context, context.packageName + ".probe", zip)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/zip")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_SUBJECT, "Lumora diagnostics, $versions ${if (versions == 1) "version" else "versions"}")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(Intent.createChooser(send, "Export diagnostics").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (ignored: ActivityNotFoundException) {
        android.widget.Toast.makeText(context, "No app can receive the file", android.widget.Toast.LENGTH_SHORT).show()
    }
}
