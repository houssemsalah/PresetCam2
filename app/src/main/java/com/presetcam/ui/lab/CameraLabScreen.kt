package com.presetcam.ui.lab

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.presetcam.domain.probe.CameraProfile
import com.presetcam.domain.probe.FeatureRow
import com.presetcam.domain.probe.FeatureStatus
import java.io.File
import java.util.Locale

@Composable
fun CameraLabScreen(viewModel: CameraLabViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    BackHandler(onBack = onBack)

    Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(4.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to camera", tint = Color.White)
            }
            Text("Camera Lab", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
            val done = state as? LabState.Done
            if (done != null) {
                IconButton(onClick = { share(context, listOf(done.jsonFile, done.matrixFile)) }) {
                    Icon(Icons.Outlined.Share, contentDescription = "Share probe JSON and feature matrix", tint = Color.White)
                }
            }
        }

        when (val s = state) {
            LabState.Idle -> Intro(onRun = viewModel::runProbe, benches = { QualityBenches(viewModel) })
            LabState.Running -> Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator()
                Text("Probing every camera…", modifier = Modifier.padding(16.dp))
            }
            is LabState.Failed -> Column(Modifier.padding(16.dp)) {
                Text(s.message, color = MaterialTheme.colorScheme.error)
                Button(onClick = viewModel::runProbe) { Text("Try again") }
            }
            is LabState.Done -> {
                val vendor by viewModel.vendor.collectAsStateWithLifecycle()
                Results(
                    s,
                    vendor = vendor,
                    onRerun = viewModel::runProbe,
                    onShare = { share(context, listOfNotNull(s.jsonFile, s.matrixFile, (vendor as? VendorLabState.Done)?.file)) },
                    onVendorLab = viewModel::runVendorLab,
                    benches = { QualityBenches(viewModel) },
                )
            }
        }
    }
}

@Composable
private fun Intro(onRun: () -> Unit, benches: @Composable () -> Unit) {
    LazyColumn(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(
                "Reads every logical and physical camera through Camera2 and CameraX: sensors, max resolution, RAW, " +
                    "manual control, stabilisation, high-speed video, 10-bit profiles, Ultra HDR, extensions, concurrent " +
                    "cameras and feature-group combinations. Nothing is assumed; everything shown comes from the phone.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        item { Button(onClick = onRun) { Text("Run probe") } }
        item { benches() }
    }
}

@Composable
private fun Results(
    done: LabState.Done,
    vendor: VendorLabState,
    onRerun: () -> Unit,
    onShare: () -> Unit,
    onVendorLab: () -> Unit,
    benches: @Composable () -> Unit,
) {
    val profile = done.profile
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Text(
                "${profile.manufacturer} ${profile.model} · Android ${profile.androidRelease} (API ${profile.sdkInt}" +
                    (profile.sdkIntFull?.let { ", full $it" } ?: "") + ") · ${profile.socModel ?: "SoC n/a"}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Saved to ${done.jsonFile.parent}\n(adb pull that folder, or use Share)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                Button(onClick = onShare) { Text("Share JSON + matrix") }
                OutlinedButton(onClick = onRerun) { Text("Run again") }
            }
        }
        item { benches() }
        item { VendorLabSection(vendor, onVendorLab) }
        if (vendor is VendorLabState.Done) {
            items(vendor.report.trials, key = { "vt" + it.key }) { trial ->
                val effect = trial.streamed && trial.findings.none { it == "No measurable change" }
                Card {
                    Mono(trial.key.substringAfterLast('.'), if (effect) Color(0xFF7BD88F) else Color.Unspecified)
                    Mono(
                        when {
                            trial.error != null -> "not usable: ${trial.error}"
                            else -> trial.findings.joinToString() +
                                (trial.echoed?.let { " · camera reports $it" } ?: " · not echoed") +
                                (trial.frame?.let { f -> " · ISO ${f.iso ?: "-"} ${f.width}x${f.height}" } ?: "")
                        },
                    )
                }
            }
        }
        item { SectionTitle("Feature matrix") }
        items(done.rows, key = { it.area + it.feature }) { MatrixRow(it) }
        item { SectionTitle("Cameras (${profile.cameras.size})") }
        items(profile.cameras, key = { (it.logicalParentId ?: "") + "/" + it.id }) { CameraCard(it) }
        item { SectionTitle("CameraX view") }
        items(profile.cameraX, key = { "cx" + it.cameraId }) { cx ->
            Card {
                Mono("CameraX id ${cx.cameraId} (${cx.facing})")
                Mono("extensions: ${cx.extensions.joinToString().ifEmpty { "none" }}")
                Mono("qualities SDR: ${cx.supportedQualities.joinToString()}  HLG10: ${cx.hlg10Qualities.joinToString().ifEmpty { "none" }}")
                Mono("dynamic ranges: ${cx.supportedDynamicRanges.joinToString { "${it.encoding} ${it.bitDepth}-bit" }.ifEmpty { "none" }}")
                cx.featureGroups.forEach { g ->
                    Mono("group ${g.features.joinToString("+")}: ${g.supported ?: "n/a"} ${g.note.orEmpty()}")
                }
            }
        }
        item {
            SectionTitle("Concurrent cameras")
            Mono(profile.concurrentCameraIdSets.joinToString().ifEmpty { "none reported" })
        }
        item {
            SectionTitle("Hidden camera ids (${profile.hiddenCameras.size})")
            if (profile.hiddenCameras.isEmpty()) Mono("No camera answers outside the public list (ids 0-99 asked).")
        }
        items(profile.hiddenCameras, key = { "hidden" + it.id }) { hidden ->
            Card {
                Mono(
                    "id ${hidden.id}: " + if (hidden.opens) "opens for this app" else "not usable: ${hidden.error.orEmpty()}",
                    if (hidden.opens) Color(0xFF7BD88F) else Color(0xFFFF8A80),
                )
                hidden.profile?.let { p ->
                    Mono("${p.facing} sensor ${p.pixelArray} max-res ${p.maxResolutionPixelArray ?: "-"} JPEG ${p.maxJpegSize ?: "-"} RAW ${p.rawSizes.firstOrNull() ?: "-"}")
                }
            }
        }
        if (profile.vendorCharacteristicKeys.isNotEmpty() || profile.vendorRequestKeys.isNotEmpty()) {
            item { SectionTitle("Vendor keys") }
            items(profile.vendorCharacteristicKeys.entries.toList(), key = { "vc" + it.key }) { (id, keys) ->
                Card { Mono("camera $id characteristics (${keys.size}): ${keys.joinToString()}") }
            }
            items(profile.vendorRequestKeys.entries.toList(), key = { "vr" + it.key }) { (id, keys) ->
                Card { Mono("camera $id request keys (${keys.size}): ${keys.joinToString()}") }
            }
        }
        if (profile.errors.isNotEmpty()) {
            item { SectionTitle("Probe errors") }
            items(profile.errors) { Mono(it, Color(0xFFFF8A80)) }
        }
    }
}

@Composable
private fun VendorLabSection(state: VendorLabState, onRun: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle("Vendor Lab (hidden Qualcomm settings)")
        Text(
            "Tests each hidden camera-driver setting that could improve images (multi-frame noise reduction, sensor HDR, " +
                "in-sensor zoom…) and measures noise, detail and clipping against frames without it. Put the phone on a " +
                "tripod or a table facing a still scene with even light. Takes about a minute. Debug and fault-injection " +
                "settings are never touched.",
            style = MaterialTheme.typography.bodySmall,
        )
        when (state) {
            VendorLabState.Idle -> Button(onClick = onRun) { Text("Run Vendor Lab") }
            is VendorLabState.Running -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.padding(end = 12.dp))
                Text(state.step)
            }
            is VendorLabState.Failed -> {
                Text(state.message, color = MaterialTheme.colorScheme.error)
                Button(onClick = onRun) { Text("Try again") }
            }
            is VendorLabState.Done -> {
                val useful = state.report.trials.count { t -> t.streamed && t.findings.none { it == "No measurable change" } }
                Text(
                    "${state.report.trials.size} settings tested, $useful changed the image (green). " +
                        "Baselines: ${state.report.baselines.size}. Share includes vendor_lab.json.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(onClick = onRun) { Text("Run Vendor Lab again") }
            }
        }
    }
}

@Composable
private fun MatrixRow(row: FeatureRow) {
    val color = when (row.status) {
        FeatureStatus.SUPPORTED -> Color(0xFF7BD88F)
        FeatureStatus.PARTIAL -> Color(0xFFFFC94A)
        FeatureStatus.NOT_EXPOSED -> Color(0xFFFF8A80)
    }
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text(row.status.label, color = color, fontSize = 11.sp, modifier = Modifier.width(92.dp))
        Column(Modifier.weight(1f)) {
            Text("${row.feature} (${row.priority})", fontSize = 13.sp)
            Text(row.evidence, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CameraCard(camera: CameraProfile) {
    Card {
        val title = buildString {
            append("Camera ${camera.id} · ${camera.facing} · ${camera.hardwareLevel}")
            camera.logicalParentId?.let { append(" · physical of $it") }
        }
        Text(title, style = MaterialTheme.typography.titleSmall)
        if (camera.physicalIds.isNotEmpty()) Mono("physical: ${camera.physicalIds.joinToString()}")
        Mono("caps: ${camera.capabilities.joinToString()}")
        Mono(
            "focal ${camera.focalLengthsMm.joinToString()} mm" +
                (camera.equivalentFocalMm?.let { String.format(Locale.US, " (≈%.0f mm eq.)", it) } ?: "") +
                "  f/${camera.apertures.joinToString()}",
        )
        Mono("sensor ${camera.sensorWidthMm}×${camera.sensorHeightMm} mm, array ${camera.pixelArray}, max-res ${camera.maxResolutionPixelArray}")
        Mono("JPEG max ${camera.maxJpegSize}, max-res JPEG ${camera.maxResolutionJpegSize}")
        Mono("JPEG sizes: ${camera.jpegSizes.take(6).joinToString { "${it.width}x${it.height}" }.ifEmpty { "none" }}")
        Mono("high-res JPEG: ${camera.highResolutionJpegSizes.joinToString { "${it.width}x${it.height}" }.ifEmpty { "none" }}")
        Mono("RAW ${camera.rawSizes.joinToString()}  max-res RAW ${camera.maxResolutionRawSizes.joinToString()}")
        Mono("ISO ${camera.isoMin}–${camera.isoMax}, exposure ${camera.exposureMinNs}–${camera.exposureMaxNs} ns, min focus ${camera.minFocusDistanceDiopters} D")
        Mono("zoom ${camera.zoomRatioMin}–${camera.zoomRatioMax}, OIS ${camera.opticalStabilization}, EIS ${camera.videoStabilization}")
        Mono("video ${camera.videoMaxFps.take(6).joinToString { "${it.size}@${it.maxFps}" }}")
        Mono("high-speed ${camera.highSpeedVideo.joinToString { "${it.size}:${it.fpsRanges.joinToString("/")}" }.ifEmpty { "none" }}")
        Mono("10-bit ${camera.dynamicRangeProfiles.joinToString().ifEmpty { "none" }} (recommended ${camera.recommendedTenBitProfile})")
        Mono("formats ${camera.outputFormats.joinToString()}")
        Mono("colour correction ${camera.colorCorrectionModes.joinToString().ifEmpty { "n/a" }} CCT ${camera.colorTemperatureMin}–${camera.colorTemperatureMax}")
        Mono("tonemap ${camera.tonemapModes.joinToString()}  colour spaces ${camera.colorSpaces.joinToString().ifEmpty { "n/a" }}")
        if (camera.camera2Extensions.isNotEmpty()) {
            Mono("Camera2 extensions ${camera.camera2Extensions.joinToString { it.name + "(" + it.maxJpegSize + ")" }}")
        }
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp).semantics { heading() },
    )
}

@Composable
internal fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) { content() }
}

@Composable
internal fun Mono(text: String, color: Color = Color.Unspecified) {
    Text(text, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = color)
}

internal fun share(context: Context, files: List<File>, mime: String = "text/plain") {
    val authority = context.packageName + ".probe"
    val uris = ArrayList(files.map { FileProvider.getUriForFile(context, authority, it) })
    val intent = Intent(Intent.ACTION_SEND_MULTIPLE)
        .setType(mime)
        .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(Intent.createChooser(intent, "Share probe results"))
    } catch (e: ActivityNotFoundException) {
        Log.w("CameraLab", "No share target", e)
    }
}
