package com.presetcam.ui.editor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.MaskTarget
import com.presetcam.domain.edit.ToolGroup
import com.presetcam.processing.StepReport
import com.presetcam.ui.theme.CamColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EditorScreen(viewModel: EditorViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.open(uri)
    }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        TopBar(state, onBack, viewModel::undo, viewModel::redo, viewModel::save)
        if (state.source == null) {
            Intro(state, pick, viewModel)
        } else {
            Preview(state, Modifier.fillMaxWidth().weight(1f), viewModel::setDetail)
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                state.message?.let { Message(it, viewModel::dismissMessage) }
                StepControls(state, viewModel::setIntensity, viewModel::setMask)
                ToolRow("AI", ToolGroup.AI, state, viewModel::addTool)
                ToolRow("Portrait (keeps face shape)", ToolGroup.PORTRAIT, state, viewModel::addTool)
                Reports(state.reports)
                OutlinedButton(onClick = pick) { Text("Choose another photo") }
                Models(state, viewModel)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun TopBar(state: EditorState, onBack: () -> Unit, onUndo: () -> Unit, onRedo: () -> Unit, onSave: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(4.dp)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White)
        }
        Text("Editor", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
        IconButton(onClick = onUndo, enabled = state.history.canUndo && !state.saving) {
            Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
        }
        IconButton(onClick = onRedo, enabled = state.history.canRedo && !state.saving) {
            Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo")
        }
        TextButton(onClick = onSave, enabled = state.source != null && state.history.steps.isNotEmpty() && !state.saving) {
            Text("Save copy")
        }
    }
}

@Composable
private fun Intro(state: EditorState, pick: () -> Unit, viewModel: EditorViewModel) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Edits a copy of a photo on the phone. The original is never changed. AI steps run on this phone only, " +
                "and every result is checked: if a model shifts colours, invents detail or moves a face's features, " +
                "the step is dropped and you're told why.",
            style = MaterialTheme.typography.bodyMedium,
        )
        if (state.loading) CircularProgressIndicator() else Button(onClick = pick) { Text("Choose a photo") }
        state.message?.let { Message(it, viewModel::dismissMessage) }
        Models(state, viewModel)
    }
}

@Composable
private fun Preview(state: EditorState, modifier: Modifier, onDetail: (Boolean) -> Unit) {
    var showBefore by remember { mutableStateOf(false) }
    Column(modifier) {
        Box(
            Modifier.fillMaxWidth().weight(1f).pointerInput(Unit) {
                detectTapGestures(onPress = {
                    showBefore = true
                    tryAwaitRelease()
                    showBefore = false
                })
            },
            contentAlignment = Alignment.Center,
        ) {
            val shown = if (showBefore) state.before else state.preview
            if (shown != null) {
                Image(
                    bitmap = shown.asImageBitmap(),
                    contentDescription = if (showBefore) "Photo before edits" else "Photo with edits",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                CircularProgressIndicator()
            }
            Text(
                if (showBefore) "Before" else "Hold to compare",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    .background(CamColors.Scrim, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        state.busy?.let { busy ->
            Text(busy, style = MaterialTheme.typography.labelSmall, color = CamColors.Secondary, modifier = Modifier.padding(horizontal = 12.dp))
            val p = state.progress
            if (p != null) {
                LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp))
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp))
            }
        }
        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !state.detail, onClick = { onDetail(false) }, label = { Text("Whole photo") })
            FilterChip(selected = state.detail, onClick = { onDetail(true) }, label = { Text("100% detail") })
        }
    }
}

@Composable
private fun Message(text: String, onDismiss: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(CamColors.Card).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        TextButton(onClick = onDismiss) { Text("OK") }
    }
}

@Composable
private fun StepControls(state: EditorState, onIntensity: (Int) -> Unit, onMask: (MaskTarget) -> Unit) {
    val history = state.history
    if (history.steps.isEmpty()) {
        Text("Pick a tool below. Each one is a step you can undo.", style = MaterialTheme.typography.bodySmall, color = CamColors.Secondary)
        return
    }
    Text(
        "Steps: " + history.steps.joinToString(" → ") { it.tool.label },
        style = MaterialTheme.typography.bodySmall,
        color = CamColors.Secondary,
    )
    val last = history.steps.last()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CamColors.Card).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(last.tool.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text("${last.intensity}", style = MaterialTheme.typography.titleSmall, color = CamColors.Accent)
        }
        Text(last.tool.description, style = MaterialTheme.typography.bodySmall, color = CamColors.Secondary)
        Slider(
            value = last.intensity.toFloat(),
            onValueChange = { onIntensity(it.roundToInt()) },
            valueRange = 0f..100f,
            enabled = !state.saving,
        )
        if (last.tool.masks.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                last.tool.masks.forEach { mask ->
                    FilterChip(selected = last.mask == mask, onClick = { onMask(mask) }, label = { Text(mask.label) })
                }
            }
        }
    }
}

@Composable
private fun ToolRow(title: String, group: ToolGroup, state: EditorState, onAdd: (EditTool) -> Unit) {
    Text(title, style = MaterialTheme.typography.labelLarge)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EditTool.entries.filter { it.group == group }.forEach { tool ->
            val reason = state.unavailable(tool)
            FilterChip(
                selected = false,
                onClick = { onAdd(tool) },
                enabled = !state.saving,
                label = { Text(tool.label, color = if (reason == null) Color.Unspecified else CamColors.Secondary) },
            )
        }
    }
}

@Composable
private fun Reports(reports: List<StepReport>) {
    if (reports.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Checks", style = MaterialTheme.typography.labelLarge)
        reports.forEach { r ->
            val name = runCatching { EditTool.valueOf(r.tool).label }.getOrDefault(r.tool)
            val head = if (r.applied) "✓ $name ${r.intensity}" else "✗ $name skipped"
            val details = listOfNotNull(
                r.note,
                r.backend?.let { "on $it" },
                r.millis.takeIf { it > 0 }?.let { String.format(Locale.US, "%.1f s", it / 1000.0) },
                r.tiles.takeIf { it > 0 }?.let { "$it tiles" },
                r.fidelity,
                r.identity,
            ).joinToString(" · ")
            Text(
                if (details.isEmpty()) head else "$head · $details",
                style = MaterialTheme.typography.bodySmall,
                color = if (r.applied) Color.Unspecified else MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun Models(state: EditorState, viewModel: EditorViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("AI models (on this phone)", style = MaterialTheme.typography.labelLarge)
        when (val lib = state.library) {
            Library.Loading -> Text("Checking the model list…", style = MaterialTheme.typography.bodySmall, color = CamColors.Secondary)
            Library.NotPublished -> Text(
                "No models are published yet. Portrait tools work without them.",
                style = MaterialTheme.typography.bodySmall,
                color = CamColors.Secondary,
            )
            is Library.Offline -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Couldn't get the model list (${lib.reason}).", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                TextButton(onClick = { viewModel.refreshLibrary(refresh = true) }) { Text("Retry") }
            }
            is Library.Ready -> Text(
                "Only commercially licensed models are offered. Using ${state.usedMb} MB." +
                    if (lib.fromCache) " (saved list; offline)" else "",
                style = MaterialTheme.typography.bodySmall,
                color = CamColors.Secondary,
            )
        }
        state.models.forEach { row -> ModelRowView(row, viewModel) }
        state.rejected.forEach { r ->
            Text("Not offered: ${r.id} (${r.reason})", style = MaterialTheme.typography.bodySmall, color = CamColors.Secondary)
        }
    }
}

@Composable
private fun ModelRowView(row: ModelRow, viewModel: EditorViewModel) {
    val spec = row.model.spec
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(CamColors.Card).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(spec.name, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "${spec.task.label} · ${row.model.licence.spdx} · ${spec.sizeBytes / (1024 * 1024)} MB",
                    style = MaterialTheme.typography.bodySmall,
                    color = CamColors.Secondary,
                )
            }
            Spacer(Modifier.width(8.dp))
            val downloading = row.downloaded != null
            when {
                downloading -> TextButton(onClick = { viewModel.cancelDownload(spec.id) }) { Text("Cancel") }
                row.installed -> TextButton(onClick = { viewModel.deleteModel(spec.id) }) { Text("Delete") }
                else -> TextButton(onClick = { viewModel.download(spec.id) }) { Text("Download") }
            }
        }
        row.downloaded?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
        row.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
}
