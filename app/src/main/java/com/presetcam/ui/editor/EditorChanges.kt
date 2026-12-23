package com.presetcam.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSection
import com.presetcam.domain.develop.EditState
import com.presetcam.domain.geometry.GeometrySettings
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import com.presetcam.ui.theme.HaloType

/** One line of the before and after list: what changed and by how much. */
internal data class EditChange(val key: String, val icon: Duo, val name: String, val value: String)

/** Pure rules of the before and after list, unit tested. */
internal object EditChanges {
    /**
     * Every change of [edit] against the original, in the order the editor shows its tools:
     * the look, each slider moved, each panel that changed (curve, colour mix ...), each tool
     * applied, then the crop.
     */
    fun of(edit: EditState, look: LookChoice): List<EditChange> = buildList {
        if (look.active) {
            val name = look.lutName ?: look.look.label
            add(EditChange("look", Duo.Swatches, name, "${EditorLookMath.percent(look.strength)}%"))
        }
        val settings = edit.settings
        DevelopParam.entries.filter { it.section == DevelopSection.BASIC }.forEach { p ->
            val v = settings[p]
            if (v != p.default) add(EditChange(p.name, p.icon(), p.label, p.rulerText(v)))
        }
        DevelopSection.entries.filter { it != DevelopSection.BASIC && !settings.isDefault(it) }.forEach { s ->
            add(EditChange(s.name, s.icon(), s.label, "Changed"))
        }
        edit.steps.forEachIndexed { i, step ->
            add(EditChange("step$i", step.tool.icon(), step.tool.label, "${step.intensity}%"))
        }
        if (edit.geometry != GeometrySettings.NONE) add(EditChange("crop", Duo.Crop, "Crop", "Changed"))
    }

    /** "1 change", "4 changes", "No changes". */
    fun title(count: Int): String = when (count) {
        0 -> "No changes"
        1 -> "1 change"
        else -> "$count changes"
    }
}

/** Under the split photo: how many changes, then each one with its icon, name and value. */
@Composable
internal fun ChangesPanel(state: EditorState, look: LookChoice, modifier: Modifier) {
    val edit = state.document.current
    val changes = remember(edit, look) { EditChanges.of(edit, look) }
    LazyColumn(modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        item {
            Text(
                EditChanges.title(changes.size),
                style = HaloType.Label,
                color = EditorColors.Ink,
                modifier = Modifier.padding(vertical = 8.dp).semantics { heading() },
            )
        }
        items(changes, key = { it.key }) { c ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuoIcon(c.icon, tint = EditorColors.Ink, size = 22.dp)
                Spacer(Modifier.width(14.dp))
                Text(
                    c.name,
                    style = HaloType.Body,
                    color = EditorColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(c.value, fontSize = 15.sp, style = HaloType.Body, color = EditorColors.Muted, maxLines = 1)
            }
        }
    }
}
