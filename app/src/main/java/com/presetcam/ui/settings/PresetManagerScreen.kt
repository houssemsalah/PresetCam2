package com.presetcam.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.PresetCategory
import com.presetcam.ui.theme.CamColors
import java.util.Locale

/**
 * All presets in one place, opened from Settings > Presets (UX analysis §4.6). The settings list
 * used to hold one row per preset (51 on a fresh install) and a tap exported the preset straight
 * away. Here the presets are searchable and grouped by category; a tap opens a details sheet where
 * Export, Favourite and Delete (Reset for a built-in) are explicit actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetManagerScreen(
    presets: List<CameraPreset>,
    onBack: () -> Unit,
    onExport: (CameraPreset) -> Unit,
    onDelete: (CameraPreset) -> Unit,
    onToggleFavourite: (CameraPreset) -> Unit,
) {
    BackHandler(onBack = onBack)
    var query by rememberSaveable { mutableStateOf("") }
    // By id, so the sheet shows the live preset after Favourite or Reset changes it.
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val groups = remember(presets, query) { PresetManagerGroups.of(presets, query) }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 4.dp, end = 16.dp).height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White) }
            Text(
                "Presets (${presets.size})",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() },
            )
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text("Search presets") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, contentDescription = "Clear search") }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = CamColors.Switch,
                unfocusedBorderColor = CamColors.Divider,
                focusedContainerColor = CamColors.Card,
                unfocusedContainerColor = CamColors.Card,
            ),
        )
        LazyColumn(Modifier.weight(1f).navigationBarsPadding()) {
            if (groups.isEmpty()) {
                item {
                    Text(
                        "No preset matches “$query”",
                        color = CamColors.Secondary,
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                    )
                }
            }
            items(groups, key = { it.category.name }) { group ->
                SettingsGroup("${categoryLabel(group.category)} (${group.presets.size})") {
                    group.presets.forEachIndexed { index, preset ->
                        if (index > 0) SettingsDivider()
                        ActionRow(
                            title = preset.name,
                            summary = presetSummary(preset),
                            trailing = {
                                if (preset.favourite) Icon(Icons.Filled.Star, contentDescription = "Favourite", tint = CamColors.Accent)
                            },
                        ) { selectedId = preset.id }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    val selected = presets.firstOrNull { it.id == selectedId }
    if (selected != null) {
        PresetDetailsSheet(
            preset = selected,
            onDismiss = { selectedId = null },
            onExport = { onExport(selected) },
            onToggleFavourite = { onToggleFavourite(selected) },
            onDelete = {
                // A built-in is reset in place (the sheet stays, showing the defaults); a custom one is gone.
                if (!isBuiltIn(selected)) selectedId = null
                onDelete(selected)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PresetDetailsSheet(
    preset: CameraPreset,
    onDismiss: () -> Unit,
    onExport: () -> Unit,
    onToggleFavourite: () -> Unit,
    onDelete: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirm by rememberSaveable { mutableStateOf(false) }
    val builtIn = isBuiltIn(preset)
    val edited = isEdited(preset)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = CamColors.Card) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(preset.name, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
            Text(presetSummary(preset), color = CamColors.Secondary, fontSize = 14.sp)
            Detail("Category", categoryLabel(preset.category))
            Detail("For", "${if (preset.mode == CaptureMode.VIDEO) "Video" else "Photo"}, ${if (preset.facing == CameraFacing.FRONT) "front camera" else "back camera"}")
            Detail("Look", preset.look.label)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetAction(
                    if (preset.favourite) "Unfavourite" else "Favourite",
                    { Icon(if (preset.favourite) Icons.Filled.Star else Icons.Outlined.StarBorder, contentDescription = null, tint = CamColors.Accent) },
                    Modifier.weight(1f),
                    onToggleFavourite,
                )
                SheetAction("Export", { Icon(Icons.Outlined.FileUpload, contentDescription = null, tint = Color.White) }, Modifier.weight(1f), onExport)
            }
            if (!builtIn || edited) {
                SheetAction(
                    if (builtIn) "Reset to default" else "Delete",
                    { Icon(if (builtIn) Icons.Outlined.Restore else Icons.Outlined.Delete, contentDescription = null, tint = CamColors.Record) },
                    Modifier.fillMaxWidth(),
                ) { confirm = true }
            } else {
                Text("Built-in presets can't be deleted. Hide it from the strip in Settings > Presets on the strip", color = CamColors.Secondary, fontSize = 13.sp)
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(if (builtIn) "Reset “${preset.name}”?" else "Delete “${preset.name}”?") },
            text = { Text(if (builtIn) "Your changes to this preset are lost; it goes back to this version's defaults." else "The preset is removed from this phone. Export it first to keep a copy.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    onDelete()
                }) { Text(if (builtIn) "Reset" else "Delete") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
            containerColor = CamColors.Card,
        )
    }
}

@Composable
private fun Detail(label: String, value: String) {
    Row {
        Text("$label: ", color = CamColors.Secondary, fontSize = 14.sp)
        Text(value, color = Color.White, fontSize = 14.sp)
    }
}

@Composable
private fun SheetAction(label: String, icon: @Composable () -> Unit, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier.height(52.dp), shape = RoundedCornerShape(26.dp)) {
        icon()
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color.White)
    }
}

/** One category's presets, for the grouped list. */
internal data class PresetManagerGroup(val category: PresetCategory, val presets: List<CameraPreset>)

/** Pure filtering and grouping, kept apart from the UI so it can be unit tested. */
internal object PresetManagerGroups {
    /**
     * Presets whose name or category matches [query] (case-insensitive, every word must match),
     * grouped by category in [PresetCategory] order; favourites first inside a group, then by name.
     * Empty categories are left out.
     */
    fun of(presets: List<CameraPreset>, query: String): List<PresetManagerGroup> {
        val words = query.trim().lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.isNotEmpty() }
        val matching = presets.filter { preset ->
            val haystack = "${preset.name} ${categoryLabel(preset.category)}".lowercase(Locale.ROOT)
            words.all { it in haystack }
        }
        val byCategory = matching.groupBy { it.category }
        return PresetCategory.entries.mapNotNull { category ->
            byCategory[category]?.let { list ->
                PresetManagerGroup(category, list.sortedWith(compareByDescending<CameraPreset> { it.favourite }.thenBy { it.name.lowercase(Locale.ROOT) }))
            }
        }
    }
}

internal fun categoryLabel(category: PresetCategory): String = when (category) {
    PresetCategory.NATURAL -> "Natural"
    PresetCategory.IPHONE_STYLE -> "Phone style"
    PresetCategory.CINEMATIC -> "Cinematic"
    PresetCategory.PORTRAIT -> "Portrait"
    PresetCategory.HDR -> "HDR"
    PresetCategory.FILM -> "Film"
    PresetCategory.NIGHT -> "Night"
    PresetCategory.CUSTOM -> "Your presets"
    PresetCategory.SELFIE -> "Selfie"
    PresetCategory.SOCIAL -> "Social"
    PresetCategory.SPORT -> "Sport"
    PresetCategory.LANDSCAPE -> "Landscape"
    PresetCategory.FOOD -> "Food"
}

private fun isBuiltIn(preset: CameraPreset): Boolean = DefaultPresets.ALL.any { it.id == preset.id }

/** A built-in changed from its defaults; marking it a favourite alone doesn't count as an edit. */
private fun isEdited(preset: CameraPreset): Boolean {
    val default = DefaultPresets.ALL.firstOrNull { it.id == preset.id } ?: return false
    return preset.copy(favourite = default.favourite) != default
}

private fun presetSummary(preset: CameraPreset): String = when {
    isBuiltIn(preset) && isEdited(preset) -> "Built-in, edited"
    isBuiltIn(preset) -> "Built-in"
    else -> "Your own"
}
