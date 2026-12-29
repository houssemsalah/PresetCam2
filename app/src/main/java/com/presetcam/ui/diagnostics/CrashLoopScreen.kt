package com.presetcam.ui.diagnostics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.presetcam.diagnostics.recorder.CrashRecorder

/**
 * Shown before the camera when the last two starts of this version crashed within a minute
 * (docs/design/crash-reporting.md, 9): nothing of the camera, gallery or editor runs, so a phone
 * stuck in a loop can still export what was recorded. Try again opens the camera as usual.
 */
@Composable
fun CrashLoopScreen(recorder: CrashRecorder, onTryAgain: () -> Unit) {
    var exporting by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { recorder.crashLoopShown() }
    Surface(color = Color.Black, contentColor = Color.White, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Lumora stopped",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Lumora ${recorder.version.label} closed twice right after it started. The crash records are on this phone; " +
                    "export them to send them, or try again.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = Color.White.copy(alpha = 0.7f),
            )
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { exporting = true },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            ) { Text("Export diagnostics") }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = {
                recorder.tryAgain()
                onTryAgain()
            }) { Text("Try again", color = Color.White) }
        }
    }
    if (exporting) ExportDiagnosticsDialog(recorder) { exporting = false }
}
