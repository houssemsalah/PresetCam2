package com.presetcam.ui.lab

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.presetcam.domain.quality.ComparisonReport
import com.presetcam.domain.quality.Outcome
import com.presetcam.domain.quality.PhotoComparison
import com.presetcam.domain.stack.MergeReport
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private val AHEAD: Color = Color(0xFF7BD88F)
private val BEHIND: Color = Color(0xFFFF8A80)

/**
 * The image-quality benches: noise reduction benchmark, lens consistency, recent merge reports and the
 * PresetCam-versus-other-camera comparison. None of them needs the device probe first.
 */
@Composable
fun QualityBenches(viewModel: CameraLabViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CompareSection(viewModel)
        NrBenchSection(viewModel)
        BurstBenchSection(viewModel)
        RemergeSection(viewModel)
        LensBenchSection(viewModel)
        MergesSection(viewModel)
    }
}

@Composable
private fun CompareSection(viewModel: CameraLabViewModel) {
    val context = LocalContext.current
    val state by viewModel.comparison.collectAsStateWithLifecycle()
    var ours by rememberSaveable { mutableStateOf<Uri?>(null) }
    var theirs by rememberSaveable { mutableStateOf<Uri?>(null) }
    val pickOurs = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { ours = it } }
    val pickTheirs = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { theirs = it } }
    val imagesOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle("Compare with another camera")
        Text(
            "Shoot the same scene with PresetCam and with Samsung Camera from the same spot, seconds apart, both at 12 MP. " +
                "Pick the two photos: noise, detail, clipping, shadows, tonal range and white balance are measured on the " +
                "area they share, and the centres are saved side by side at 100%.",
            style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { pickOurs.launch(imagesOnly) }) { Text(if (ours == null) "PresetCam photo" else "PresetCam ✓") }
            OutlinedButton(onClick = { pickTheirs.launch(imagesOnly) }) { Text(if (theirs == null) "Other camera photo" else "Other ✓") }
        }
        val a = ours
        val b = theirs
        when (val s = state) {
            is BenchState.Running -> Progress(s.step)
            is BenchState.Failed -> {
                Text(s.message, color = MaterialTheme.colorScheme.error)
                if (a != null && b != null) Button(onClick = { viewModel.compare(a, b) }) { Text("Try again") }
            }
            is BenchState.Done -> {
                ComparisonResult(s.result, s.files)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { share(context, s.files, "*/*") }) { Text("Share") }
                    OutlinedButton(onClick = {
                        ours = null
                        theirs = null
                        viewModel.resetComparison()
                    }) { Text("New pair") }
                }
            }
            BenchState.Idle -> Button(enabled = a != null && b != null, onClick = { if (a != null && b != null) viewModel.compare(a, b) }) {
                Text("Compare")
            }
        }
    }
}

@Composable
private fun ComparisonResult(report: ComparisonReport, files: List<File>) {
    Card {
        Text(report.summary, style = MaterialTheme.typography.bodyMedium)
        Mono("Measured on the shared centre, ${report.width}×${report.height}")
        report.results.forEach { r ->
            val color = when (r.outcome) {
                Outcome.AHEAD -> AHEAD
                Outcome.BEHIND -> BEHIND
                Outcome.SAME, Outcome.NOT_SCORED -> Color.Unspecified
            }
            Mono(
                String.format(Locale.US, "%-22s %8.2f vs %8.2f  %s (%s)", r.name, r.presetCam, r.reference, PhotoComparison.label(r.outcome), r.note),
                color,
            )
        }
        report.caveats.forEach { Mono("• $it") }
    }
    val crops = files.firstOrNull { it.extension == "jpg" }
    if (crops != null) {
        val bitmap: ImageBitmap? = remember(crops.path) { BitmapFactory.decodeFile(crops.path)?.asImageBitmap() }
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = "Centre of both photos at 100%, PresetCam on the left",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun NrBenchSection(viewModel: CameraLabViewModel) {
    val context = LocalContext.current
    val state by viewModel.nrBench.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle("Noise reduction benchmark")
        Text(
            "Compares the camera's noise reduction modes with the app's Adaptive choice at ISO 100, 640 and 3200, " +
                "with the brightness held. Put the phone on a tripod or a table facing a still scene with fine texture and a " +
                "plain area, in steady light. Takes about a minute.",
            style = MaterialTheme.typography.bodySmall,
        )
        when (val s = state) {
            BenchState.Idle -> Button(onClick = viewModel::runNrBenchmark) { Text("Run benchmark") }
            is BenchState.Running -> Progress(s.step)
            is BenchState.Failed -> {
                Text(s.message, color = MaterialTheme.colorScheme.error)
                Button(onClick = viewModel::runNrBenchmark) { Text("Try again") }
            }
            is BenchState.Done -> {
                Card { s.result.findings.forEach { Mono(it) } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { share(context, s.files, "text/plain") }) { Text("Share") }
                    OutlinedButton(onClick = viewModel::runNrBenchmark) { Text("Run again") }
                }
            }
        }
    }
}

@Composable
private fun BurstBenchSection(viewModel: CameraLabViewModel) {
    val context = LocalContext.current
    val state by viewModel.burstBench.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle("Burst formats")
        Text(
            "Checks whether the main camera can deliver full-size 10-bit (P010), 8-bit YUV and RAW bursts with its own " +
                "noise reduction turned down, and how fast. This decides how PresetCam's merges can improve. Any steady " +
                "scene; takes about 10 seconds.",
            style = MaterialTheme.typography.bodySmall,
        )
        when (val s = state) {
            BenchState.Idle -> Button(onClick = viewModel::runBurstBench) { Text("Test bursts") }
            is BenchState.Running -> Progress(s.step)
            is BenchState.Failed -> {
                Text(s.message, color = MaterialTheme.colorScheme.error)
                Button(onClick = viewModel::runBurstBench) { Text("Try again") }
            }
            is BenchState.Done -> {
                Card { s.result.findings.forEach { Mono(it) } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { share(context, s.files, "text/plain") }) { Text("Share") }
                    OutlinedButton(onClick = viewModel::runBurstBench) { Text("Run again") }
                }
            }
        }
    }
}

@Composable
private fun RemergeSection(viewModel: CameraLabViewModel) {
    val state by viewModel.remerge.collectAsStateWithLifecycle()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        // Nothing picked is a cancel; one frame gets a message from the view model.
        if (uris.isNotEmpty()) viewModel.remergeBurst(uris)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle("Re-merge a kept burst")
        Text(
            "With \"Keep RAW bursts\" on, Night RAW stacks keep every frame in Pictures/PresetCam/Bursts. Pick the frames " +
                "(the first one picked is the reference) to merge them again into a new DNG.",
            style = MaterialTheme.typography.bodySmall,
        )
        when (val s = state) {
            is BenchState.Running -> Progress(s.step)
            is BenchState.Failed -> Text(s.message, color = MaterialTheme.colorScheme.error)
            is BenchState.Done -> Card { Mono(s.result) }
            BenchState.Idle -> Unit
        }
        if (state !is BenchState.Running) {
            Button(onClick = { pick.launch(arrayOf("image/x-adobe-dng", "image/*", "application/octet-stream")) }) { Text("Pick DNG frames") }
        }
    }
}

@Composable
private fun LensBenchSection(viewModel: CameraLabViewModel) {
    val context = LocalContext.current
    val state by viewModel.lensBench.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle("Lens consistency")
        Text(
            "Checks that every rear lens gives the same brightness and colour, so zooming does not jump. Point the phone " +
                "at a plain, evenly lit wall or a grey card close enough to fill the frame of every lens. Takes about 15 seconds.",
            style = MaterialTheme.typography.bodySmall,
        )
        when (val s = state) {
            BenchState.Idle -> Button(onClick = viewModel::runLensBench) { Text("Check lenses") }
            is BenchState.Running -> Progress(s.step)
            is BenchState.Failed -> {
                Text(s.message, color = MaterialTheme.colorScheme.error)
                Button(onClick = viewModel::runLensBench) { Text("Try again") }
            }
            is BenchState.Done -> {
                Card {
                    s.result.findings.forEach { Mono(it) }
                    s.result.differences.forEach { d ->
                        Mono(
                            String.format(
                                java.util.Locale.US,
                                "%s: %+.2f EV, warmth %+.1f%%, tint %+.1f%%",
                                d.name,
                                d.brightnessEv,
                                d.warmthPercent,
                                d.tintPercent,
                            ),
                            if (d.matches) AHEAD else BEHIND,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { share(context, s.files, "text/plain") }) { Text("Share") }
                    OutlinedButton(onClick = viewModel::runLensBench) { Text("Run again") }
                }
            }
        }
    }
}

@Composable
private fun MergesSection(viewModel: CameraLabViewModel) {
    val context = LocalContext.current
    val merges by viewModel.merges.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.loadMerges() }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle("Recent merges (ghosting and alignment)")
        Text(
            "How the last ${com.presetcam.processing.MergeLog.KEEP} Smart, Night and HDR shots were aligned and how much of " +
                "each frame was rejected as motion. To test ghosting, shoot Night with someone walking through the frame.",
            style = MaterialTheme.typography.bodySmall,
        )
        if (merges.isEmpty()) {
            Mono("No merged photos yet.")
        } else {
            merges.forEach { MergeCard(it) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { share(context, viewModel.mergeFiles(), "text/plain") }) { Text("Share") }
                OutlinedButton(onClick = viewModel::loadMerges) { Text("Refresh") }
            }
        }
    }
}

@Composable
private fun MergeCard(report: MergeReport) {
    Card {
        Mono(
            "${report.mode.label} · ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(report.epochMs))} · " +
                "${report.framesMerged}/${report.framesCaptured} frames · ${report.durationMs} ms",
            if (report.acceptance < MergeReport.LOW_FRAME_ACCEPTANCE) BEHIND else Color.Unspecified,
        )
        report.findings().forEach { Mono("• $it") }
    }
}

@Composable
private fun Progress(step: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        CircularProgressIndicator(Modifier.padding(end = 12.dp))
        Text(step)
    }
}
