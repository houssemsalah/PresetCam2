package com.presetcam.ui.editor

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DateFormat
import java.util.Date

/**
 * The photo's history and versions. Every finished change is a step you can go back to;
 * a version is a named state you can restore or compare the photo with.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HistorySheet(state: EditorState, viewModel: EditorViewModel) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    val document = state.document
    ModalBottomSheet(
        onDismissRequest = { viewModel.showHistory(false) },
        sheetState = sheet,
        containerColor = EditorColors.Chip,
        contentColor = EditorColors.Ink,
    ) {
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 560.dp).padding(horizontal = 16.dp)) {
            item {
                Text("Versions", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(40) },
                        singleLine = true,
                        placeholder = { Text("Version ${document.versions.size + 1}") },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            viewModel.saveVersion(name)
                            name = ""
                        },
                        enabled = state.edited && document.versions.size < 30,
                    ) { Text("Save") }
                }
                Spacer(Modifier.height(4.dp))
                CompareRow("Original", "The photo as taken", selected = state.compare != CompareMode.OFF && state.compareWith == EditorViewModel.COMPARE_ORIGINAL) {
                    viewModel.compareWith(EditorViewModel.COMPARE_ORIGINAL)
                    viewModel.showHistory(false)
                }
            }
            itemsIndexed(document.versions.reversed(), key = { _, v -> "v-" + v.name }) { _, version ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(version.name, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            describe(version.state.settings.summary(), version.state.steps.size, version.at),
                            fontSize = 11.sp,
                            color = EditorColors.Muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = { viewModel.compareWith(version.name); viewModel.showHistory(false) }) {
                        Text(if (state.compareWith == version.name && state.compare != CompareMode.OFF) "Comparing" else "Compare", fontSize = 13.sp)
                    }
                    TextButton(onClick = { viewModel.restoreVersion(version.name) }) { Text("Restore", fontSize = 13.sp) }
                    IconButton(onClick = { viewModel.deleteVersion(version.name) }, modifier = Modifier.size(48.dp)) {
                        DuoIcon(Duo.Trash, Modifier.semantics { contentDescription = "Delete ${version.name}" }, tint = EditorColors.Muted, size = 18.dp)
                    }
                }
            }
            item {
                Spacer(Modifier.height(16.dp))
                Text("History", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("Tap a step to go back to it. A new change after that replaces the later steps.", fontSize = 12.sp, color = EditorColors.Muted)
                Spacer(Modifier.height(6.dp))
            }
            val entries = document.entries.withIndex().reversed()
            itemsIndexed(entries, key = { _, e -> "h-${e.index}" }) { _, entry ->
                val current = entry.index == document.position
                val later = entry.index > document.position
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (current) EditorColors.AccentSoft else EditorColors.Chip)
                        .clickable { viewModel.jumpTo(entry.index) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        entry.value.label,
                        fontSize = 14.sp,
                        color = when {
                            current -> EditorColors.Accent
                            later -> EditorColors.Muted
                            else -> EditorColors.Ink
                        },
                        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    if (entry.value.at > 0L) {
                        Text(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(entry.value.at)), fontSize = 11.sp, color = EditorColors.Muted)
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun CompareRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, fontSize = 11.sp, color = EditorColors.Muted)
        }
        Text(if (selected) "Comparing" else "Compare", fontSize = 13.sp, color = EditorColors.Accent, modifier = Modifier.padding(horizontal = 12.dp))
    }
}

private fun describe(summary: String, steps: Int, at: Long): String {
    val parts = buildList {
        if (steps > 0) add(if (steps == 1) "1 retouch" else "$steps retouches")
        if (summary.isNotEmpty()) add(summary)
        if (isEmpty()) add("No edits")
    }
    val time = if (at > 0L) DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(at)) + " · " else ""
    return time + parts.joinToString(", ")
}
