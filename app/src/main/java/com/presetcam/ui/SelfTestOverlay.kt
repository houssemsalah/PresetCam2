package com.presetcam.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File

/**
 * The photo self-test over the viewfinder: a small progress card while it shoots (the viewfinder
 * stays visible so the scene can be held), then the result with one Share button.
 */
@Composable
fun SelfTestOverlay(viewModel: CameraViewModel) {
    val state by viewModel.selfTest.collectAsStateWithLifecycle()
    val context = LocalContext.current
    when (val s = state) {
        SelfTestState.Idle -> Unit
        is SelfTestState.Running -> Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            Row(
                Modifier
                    .padding(top = 56.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                Column {
                    val counter = if (s.step > 0) "${s.step} of ${s.total} · " else ""
                    Text("Photo self-test", color = Color.White, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    Text(counter + s.text, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                }
                TextButton(onClick = viewModel::cancelSelfTest) { Text("Stop", color = Color.White) }
            }
        }
        is SelfTestState.Done -> ResultCard {
            val failed = s.report.shots.count { it.error != null }
            Text("Self-test done", color = Color.White, fontWeight = FontWeight.Medium, fontSize = 17.sp)
            Text(
                "${s.photos.size} photos and ${s.raws.size} RAW files saved" +
                    (if (failed > 0) ", $failed shots failed" else "") +
                    ". Share sends the photos with their timings in one message.",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 14.sp,
            )
            SamsungPhotoButton(s.dir, onTaken = viewModel::refreshSelfTestFiles)
            Button(
                onClick = { sharePhotos(context, s.photos, s.report.toText()) },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Share photos") }
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { shareFiles(context, s.raws + s.reportFile + File(s.dir, "diagnostics.txt")) }) {
                    Text("Share RAW files", color = Color.White)
                }
                TextButton(onClick = viewModel::dismissSelfTest) { Text("Close", color = Color.White) }
            }
        }
        is SelfTestState.Failed -> ResultCard {
            Text("Self-test stopped", color = Color.White, fontWeight = FontWeight.Medium, fontSize = 17.sp)
            Text(s.message, color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = viewModel::startSelfTest) { Text("Try again", color = Color.White) }
                TextButton(onClick = viewModel::dismissSelfTest) { Text("Close", color = Color.White) }
            }
        }
    }
}

@Composable
private fun ResultCard(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .padding(24.dp)
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF1C1C1E))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { content() }
    }
}

/**
 * Optional: the phone's own camera app takes one photo of the same scene into the test folder,
 * so the review can put PresetCam beside it. Takes the shutter press and a confirm in that app.
 */
@Composable
private fun SamsungPhotoButton(dir: File, onTaken: () -> Unit) {
    val context = LocalContext.current
    val target = File(dir, "phonecamera_1x.jpg")
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) onTaken() else target.delete()
    }
    if (target.exists()) {
        Text("Phone camera photo added", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
        return
    }
    TextButton(onClick = {
        try {
            launcher.launch(uriFor(context, target))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No camera app for the comparison photo", e)
        }
    }) { Text("Add one photo from the phone's own camera (optional)", color = Color.White) }
}

private fun uriFor(context: Context, file: File): Uri = FileProvider.getUriForFile(context, context.packageName + ".probe", file)

private fun sharePhotos(context: Context, photos: List<File>, text: String) {
    if (photos.isEmpty()) return
    val uris = ArrayList(photos.map { uriFor(context, it) })
    val intent = Intent(Intent.ACTION_SEND_MULTIPLE)
        .setType("image/jpeg")
        .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        .putExtra(Intent.EXTRA_TEXT, text)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    start(context, Intent.createChooser(intent, "Share self-test photos"))
}

private fun shareFiles(context: Context, files: List<File>) {
    val present = files.filter { it.exists() }
    if (present.isEmpty()) return
    val uris = ArrayList(present.map { uriFor(context, it) })
    val intent = Intent(Intent.ACTION_SEND_MULTIPLE)
        .setType("*/*")
        .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    start(context, Intent.createChooser(intent, "Share RAW files"))
}

private fun start(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "No share target", e)
    }
}

private const val TAG = "SelfTest"
