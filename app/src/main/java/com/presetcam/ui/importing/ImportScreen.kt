@file:OptIn(ExperimentalMaterial3Api::class)

package com.presetcam.ui.importing

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.presetcam.domain.presetimport.DuplicateStatus
import com.presetcam.domain.presetimport.ImportChoice
import com.presetcam.domain.presetimport.SkippedFile
import com.presetcam.domain.presetimport.StyleGroup
import com.presetcam.domain.presetimport.StyleSource

/**
 * Import-first creation (UX analysis §B6): pick Lightroom presets (.xmp, .lrtemplate, .dng),
 * .cube LUTs, a .zip of them or a whole folder; review each on a sample photo; keep the ones
 * wanted. [initialUris] lets a share or "open with" intent start the import straight away.
 */
@Composable
fun ImportScreen(
    onDone: () -> Unit,
    initialUris: List<Uri> = emptyList(),
    viewModel: ImportViewModel = viewModel(factory = ImportViewModel.factory(LocalContext.current)),
) {
    val state by viewModel.state.collectAsState()
    val filesLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.importUris(uris)
    }
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.importTree(uri)
    }
    LaunchedEffect(initialUris) {
        if (initialUris.isNotEmpty() && viewModel.state.value.phase == ImportPhase.PICK) viewModel.importUris(initialUris)
    }
    BackHandler(onBack = onDone)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.phase == ImportPhase.REVIEW) "Review ${state.rows.size} ${if (state.rows.size == 1) "style" else "styles"}" else "Import presets") },
                navigationIcon = {
                    IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                },
            )
        },
        bottomBar = {
            if (state.phase == ImportPhase.REVIEW) {
                Surface(tonalElevation = 3.dp) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { viewModel.setAll(keep = false) }) { Text("Skip all") }
                        TextButton(onClick = { viewModel.setAll(keep = true) }) { Text("Keep all") }
                        Spacer(Modifier.weight(1f))
                        Button(onClick = viewModel::keepSelected, enabled = state.keepCount > 0) { Text("Keep ${state.keepCount}") }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state.phase) {
                ImportPhase.PICK -> PickPane(
                    onFiles = { filesLauncher.launch(arrayOf("*/*")) },
                    onFolder = { folderLauncher.launch(null) },
                )
                ImportPhase.READING, ImportPhase.SAVING -> Busy(state.progress ?: if (state.phase == ImportPhase.SAVING) "Saving…" else "Reading…")
                ImportPhase.REVIEW -> ReviewList(state, viewModel)
                ImportPhase.DONE -> DonePane(state, onMore = viewModel::reset, onDone = onDone)
            }
        }
    }
}

@Composable
private fun PickPane(onFiles: () -> Unit, onFolder: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Bring in looks you already have", style = MaterialTheme.typography.titleLarge)
        Text(
            "Lightroom presets (.xmp, .lrtemplate, or a .dng with a preset), .cube LUTs, a .zip of them, " +
                "or a whole folder. You'll see each one on a sample photo before anything is saved.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = onFiles, modifier = Modifier.fillMaxWidth()) { Text("Choose files or a .zip") }
        OutlinedButton(onClick = onFolder, modifier = Modifier.fillMaxWidth()) { Text("Choose a folder") }
    }
}

@Composable
private fun Busy(text: String) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ReviewList(state: ImportUiState, viewModel: ImportViewModel) {
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(state.rows, key = { it.key }) { row -> StyleRowCard(row, viewModel) }
        if (state.presetCamMessages.isNotEmpty()) {
            item { MessageBlock("PresetCam files", state.presetCamMessages) }
        }
        if (state.failures.isNotEmpty()) {
            item { FailureBlock(state.failures) }
        }
    }
}

@Composable
private fun StyleRowCard(row: ImportRow, viewModel: ImportViewModel) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BeforeAfter(row, viewModel)
            OutlinedTextField(
                value = row.name,
                onValueChange = { viewModel.rename(row.key, it) },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GroupPicker(row.group) { viewModel.setGroup(row.key, it) }
                Text(
                    if (row.candidate.source == StyleSource.CUBE) "LUT" else "Lightroom",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(row.candidate.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(row.candidate.fileName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            AmountSlider(row, viewModel)
            DuplicateNote(row)
            ChoiceChips(row) { viewModel.setChoice(row.key, it) }
        }
    }
}

@Composable
private fun BeforeAfter(row: ImportRow, viewModel: ImportViewModel) {
    val preview by produceState<PreviewPixels?>(null, row.candidate, row.amount) {
        value = viewModel.preview(row)
    }
    val images = remember(preview) {
        preview?.let { p ->
            Bitmap.createBitmap(p.before, p.width, p.height, Bitmap.Config.ARGB_8888).asImageBitmap() to
                Bitmap.createBitmap(p.after, p.width, p.height, Bitmap.Config.ARGB_8888).asImageBitmap()
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val shape = RoundedCornerShape(8.dp)
        val mod = Modifier.weight(1f).aspectRatio(SamplePhoto.WIDTH.toFloat() / SamplePhoto.HEIGHT).clip(shape)
        if (images == null) {
            Box(mod, contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(24.dp)) }
            Box(mod)
        } else {
            Column(Modifier.weight(1f)) {
                Image(images.first, contentDescription = "Sample photo, original", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(SamplePhoto.WIDTH.toFloat() / SamplePhoto.HEIGHT).clip(shape))
                Text("Before", style = MaterialTheme.typography.labelSmall)
            }
            Column(Modifier.weight(1f)) {
                Image(images.second, contentDescription = "Sample photo with ${row.name}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(SamplePhoto.WIDTH.toFloat() / SamplePhoto.HEIGHT).clip(shape))
                Text("After", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun GroupPicker(group: StyleGroup, onPick: (StyleGroup) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        AssistChip(onClick = { open = true }, label = { Text(group.label) }, modifier = Modifier.semantics { contentDescription = "Group: ${group.label}. Change group" })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            StyleGroup.values().forEach { g ->
                DropdownMenuItem(text = { Text(g.label) }, onClick = {
                    onPick(g)
                    open = false
                })
            }
        }
    }
}

@Composable
private fun AmountSlider(row: ImportRow, viewModel: ImportViewModel) {
    var amount by remember(row.key) { mutableStateOf(row.amount) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Amount", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(64.dp))
        Slider(
            value = amount,
            onValueChange = { amount = it },
            onValueChangeFinished = { viewModel.setAmount(row.key, amount) },
            valueRange = 0f..1f,
            modifier = Modifier.weight(1f).semantics { contentDescription = "Amount ${(amount * 100).toInt()} percent" },
        )
        Text("${(amount * 100).toInt()} %", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(48.dp))
    }
}

@Composable
private fun DuplicateNote(row: ImportRow) {
    val text = when (row.status) {
        DuplicateStatus.NEW -> return
        DuplicateStatus.ALREADY_IMPORTED ->
            if (row.existingId != null) "Already imported as \u201c${row.existingName}\u201d" else "Same as another file in this import"
        DuplicateStatus.NAME_CLASH -> "You already have a style called \u201c${row.existingName}\u201d"
    }
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
}

@Composable
private fun ChoiceChips(row: ImportRow, onChoice: (ImportChoice) -> Unit) {
    val options = when (row.status) {
        DuplicateStatus.NEW -> listOf(ImportChoice.KEEP to "Keep", ImportChoice.SKIP to "Skip")
        DuplicateStatus.ALREADY_IMPORTED, DuplicateStatus.NAME_CLASH -> buildList {
            if (row.existingId != null) add(ImportChoice.REPLACE to "Replace")
            add(ImportChoice.KEEP_BOTH to "Keep both")
            add(ImportChoice.SKIP to "Skip")
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (choice, label) ->
            FilterChip(selected = row.choice == choice, onClick = { onChoice(choice) }, label = { Text(label) })
        }
    }
}

@Composable
private fun MessageBlock(title: String, lines: List<String>) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun FailureBlock(failures: List<SkippedFile>) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Not imported (${failures.size})", style = MaterialTheme.typography.titleSmall)
        failures.forEach { f ->
            Text("${f.name}: ${f.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun DonePane(state: ImportUiState, onMore: () -> Unit, onDone: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(state.summary ?: "Nothing imported", style = MaterialTheme.typography.titleMedium) }
        if (state.editorStyles > 0) {
            item { Text("In the editor, open Looks: your styles are under Your styles.", style = MaterialTheme.typography.bodyMedium) }
        }
        if (state.lutStyles > 0) {
            item {
                Text(
                    "${state.lutStyles} .cube ${if (state.lutStyles == 1) "LUT is" else "LUTs are"} kept, but the editor can't apply LUTs yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (state.presetCamMessages.isNotEmpty()) item { MessageBlock("PresetCam files", state.presetCamMessages) }
        if (state.failures.isNotEmpty()) item { FailureBlock(state.failures) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onMore) { Text("Import more") }
                Button(onClick = onDone) { Text("Done") }
            }
        }
    }
}
