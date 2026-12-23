package com.presetcam.ui.presets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.presetcam.domain.CameraCapabilities
import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CompatLevel
import com.presetcam.domain.PlanContext
import com.presetcam.domain.PresetGroup
import com.presetcam.domain.PresetGroups
import com.presetcam.domain.PhoneLimits
import com.presetcam.domain.PresetSearch
import com.presetcam.domain.PresetStrip
import com.presetcam.ui.describe
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.rememberReduceMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Amber of the "this phone changes it" mark (the accent is yellow, too close to read as a warning). */
private val AdjustedAmber = Color(0xFFFFA726)

/** What the browser's filter row has chosen: everything, the favourites, or one group. */
private sealed interface BrowserFilter {
    /** About 20 presets, one for each kind of shot, plus favourites and the person's own: where the sheet opens. */
    data object Essentials : BrowserFilter
    data object All : BrowserFilter
    data object Favourites : BrowserFilter
    data class Group(val group: PresetGroup) : BrowserFilter
}

/**
 * The "All presets" sheet (UX analysis §B1, §B2, §B4, A1): every preset of every camera and
 * mode, grouped by what it is for, searchable by name and by setting ("raw", "4k", "60",
 * "slow", "night", "zoom"), each card with its icon, technical tags, a ☆/★ toggle, and what
 * this phone will change BEFORE it is chosen.
 *
 * @param presets all presets (not only the ones for the current camera and mode).
 * @param selectedId the preset in use, marked on its card.
 * @param capabilities the open camera's capabilities; null before it opened (only self-
 *   contradictions are marked then).
 * @param capabilitiesFacing which camera [capabilities] describes; presets for the other camera
 *   get only the phone-independent check. Null treats [capabilities] as valid for all.
 * @param planContext the person's session settings (`state.assistant.planContext()`), so the
 *   marks match the note shown after selection.
 * @param onSelect a card was tapped. The sheet does not close itself: close it from here.
 * @param onToggleFavourite the star was tapped. There is no limit on favourites.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun PresetBrowserSheet(
    presets: List<CameraPreset>,
    selectedId: String?,
    capabilities: CameraCapabilities?,
    onSelect: (CameraPreset) -> Unit,
    onToggleFavourite: (CameraPreset) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    capabilitiesFacing: CameraFacing? = null,
    planContext: PlanContext = PlanContext(),
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, modifier = modifier.semantics { testTagsAsResourceId = true }) {
        PresetBrowser(
            presets = presets,
            selectedId = selectedId,
            capabilities = capabilities,
            onSelect = onSelect,
            onToggleFavourite = onToggleFavourite,
            capabilitiesFacing = capabilitiesFacing,
            planContext = planContext,
        )
    }
}

/**
 * The browser's content without the sheet, for hosts that already have one (the editor's
 * preset tab, a settings page). Same parameters as [PresetBrowserSheet].
 */
@Composable
fun PresetBrowser(
    presets: List<CameraPreset>,
    selectedId: String?,
    capabilities: CameraCapabilities?,
    onSelect: (CameraPreset) -> Unit,
    onToggleFavourite: (CameraPreset) -> Unit,
    modifier: Modifier = Modifier,
    capabilitiesFacing: CameraFacing? = null,
    planContext: PlanContext = PlanContext(),
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filterKey by rememberSaveable { mutableStateOf(ESSENTIALS_KEY) }
    val keyboard = LocalSoftwareKeyboardController.current
    val reduceMotion = rememberReduceMotion()

    // The planner runs once per preset; off the main thread, and again only when an input changes.
    val limits by produceState(initialValue = emptyMap<String, PhoneLimits>(), presets, capabilities, capabilitiesFacing, planContext) {
        value = withContext(Dispatchers.Default) { PhoneLimits.forAll(presets, capabilities, planContext, capabilitiesFacing) }
    }

    val groups = remember(presets) { PresetGroups.groupsPresent(presets) }
    val hasFavourites = presets.any { it.favourite }
    val tab = remember(filterKey, groups, hasFavourites) { decodeFilter(filterKey, groups, hasFavourites) }
    val searching = query.isNotBlank()
    val shown: List<CameraPreset> = remember(presets, query, tab) {
        when {
            searching -> PresetSearch.search(presets, query)
            tab is BrowserFilter.Favourites -> presets.filter { it.favourite }
            tab is BrowserFilter.Essentials -> presets.filter { PresetGroups.isEssential(it) }
            tab is BrowserFilter.Group -> presets.filter { PresetGroups.groupOf(it) == tab.group }
            else -> presets
        }
    }

    Column(modifier = modifier.fillMaxWidth().navigationBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Presets",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Text("${presets.size}", style = MaterialTheme.typography.labelMedium, color = CamColors.Secondary)
        }

        // One UI search: a filled pill with no outline or underline.
        TextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("preset_search"),
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = CamColors.Card,
                unfocusedContainerColor = CamColors.Card,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                cursorColor = CamColors.Accent,
            ),
            placeholder = { Text("Search: name, raw, 4k, 60, night, zoom…") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = if (searching) {
                {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, contentDescription = "Clear search") }
                }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        )

        // Tabs only when browsing (search covers every group) and only when there is a choice.
        if (!searching && (groups.size >= 2 || hasFavourites)) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = ESSENTIALS_KEY) {
                    BrowserChip("Essentials", tab is BrowserFilter.Essentials, onClick = { filterKey = ESSENTIALS_KEY })
                }
                item(key = ALL_KEY) {
                    BrowserChip("All ${presets.size}", tab is BrowserFilter.All, onClick = { filterKey = ALL_KEY })
                }
                if (hasFavourites) {
                    item(key = FAVOURITES_KEY) {
                        BrowserChip(
                            "Favourites",
                            tab is BrowserFilter.Favourites,
                            onClick = { filterKey = FAVOURITES_KEY },
                            icon = { Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        )
                    }
                }
                if (groups.size >= 2) {
                    items(groups, key = { it.name }) { group ->
                        BrowserChip(
                            group.label,
                            (tab as? BrowserFilter.Group)?.group == group,
                            onClick = { filterKey = group.name },
                            icon = { Icon(PresetIcons.of(group), contentDescription = null, modifier = Modifier.size(18.dp)) },
                        )
                    }
                }
            }
        }

        // Grouped with headers when browsing everything; flat (best match first) when searching.
        val sections: List<Pair<PresetGroup?, List<CameraPreset>>> = remember(shown, searching, tab, groups) {
            if (!searching && (tab is BrowserFilter.All || tab is BrowserFilter.Essentials) && groups.size >= 2) {
                groups.mapNotNull { g -> shown.filter { PresetGroups.groupOf(it) == g }.takeIf { it.isNotEmpty() }?.let { g to it } }
            } else {
                listOf(null to shown)
            }
        }
        if (shown.isEmpty()) {
            Text(
                if (searching) "No preset matches “${query.trim()}”" else "No presets here yet",
                style = MaterialTheme.typography.bodyMedium,
                color = CamColors.Secondary,
                modifier = Modifier.padding(24.dp),
            )
        } else LazyColumn(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(SHEET_LIST_HEIGHT),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        ) {
            sections.forEach { (group, list) ->
                if (group != null) {
                    item(key = "header:${group.name}", contentType = "header") {
                        GroupHeader(group, list.size)
                    }
                }
                itemsIndexed(list, key = { _, p -> p.id }, contentType = { _, _ -> "card" }) { index, preset ->
                    PresetCard(
                        preset = preset,
                        selected = preset.id == selectedId,
                        limits = limits[preset.id],
                        onSelect = { onSelect(preset) },
                        onToggleFavourite = { onToggleFavourite(preset) },
                        modifier = if (reduceMotion) Modifier else Modifier.animateItem(),
                        first = index == 0,
                        last = index == list.lastIndex,
                    )
                }
            }
        }
    }
}

/**
 * One preset as a row of a One UI list card: icon, name, technical tags, this phone's limits in one
 * line, and the favourite star. Rows of one group share a rounded card ([first] and [last] carry its
 * corners) with a hairline between them; the preset in use has the accent icon, an accent name and a
 * tick instead of a heavy outline. The whole row selects; the star is its own 48 dp target.
 */
@Composable
fun PresetCard(
    preset: CameraPreset,
    selected: Boolean,
    limits: PhoneLimits?,
    onSelect: () -> Unit,
    onToggleFavourite: () -> Unit,
    modifier: Modifier = Modifier,
    first: Boolean = true,
    last: Boolean = true,
) {
    val level = limits?.level ?: CompatLevel.CLEAN
    val corner = 22.dp
    val shape = RoundedCornerShape(
        topStart = if (first) corner else 0.dp,
        topEnd = if (first) corner else 0.dp,
        bottomStart = if (last) corner else 0.dp,
        bottomEnd = if (last) corner else 0.dp,
    )
    Column(modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)) {
    if (!first) HorizontalDivider(Modifier.padding(start = 64.dp, end = 16.dp), thickness = 0.5.dp, color = CamColors.Divider)
    val limitLines = remember(limits) { limits?.let { l -> l.conflicts.map { it.text } + l.changes.map { it.describe() } }.orEmpty() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .testTag("preset_card_${preset.id}")
            .semantics {
                val words = listOfNotNull(if (selected) "In use" else null, compatStateDescription(level))
                if (words.isNotEmpty()) stateDescription = words.joinToString(", ")
            }
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(if (selected) CamColors.Accent else MaterialTheme.colorScheme.surfaceVariant, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                PresetIcons.of(preset),
                contentDescription = null,
                tint = if (selected) CamColors.OnAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    preset.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) CamColors.Accent else Color.Unspecified,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (level != CompatLevel.CLEAN) {
                    Spacer(Modifier.width(6.dp))
                    PresetCompatMark(level, Modifier.size(18.dp))
                }
            }
            val badges = remember(preset) { PresetBadges.of(preset) }
            val group = PresetGroups.groupOf(preset)
            val tagLine = (listOf(group.label) + badges).joinToString("  ·  ")
            Text(tagLine, style = MaterialTheme.typography.labelMedium, color = CamColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (limitLines.isNotEmpty()) {
                Text(
                    "On this phone: " + limitLines.joinToString("; "),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (level == CompatLevel.BLOCKED) MaterialTheme.colorScheme.error else AdjustedAmber,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = CamColors.Accent, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onToggleFavourite) {
            Icon(
                if (preset.favourite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = if (preset.favourite) "Remove ${preset.name} from favourites" else "Add ${preset.name} to favourites",
                tint = if (preset.favourite) CamColors.Accent else CamColors.Secondary,
            )
        }
    }
    }
}

/** ⊘ for a preset that can't work as saved, ⚠ for one this phone changes; nothing when clean. */
@Composable
fun PresetCompatMark(level: CompatLevel, modifier: Modifier = Modifier) {
    when (level) {
        CompatLevel.BLOCKED -> Icon(Icons.Outlined.Block, contentDescription = "Can't work as saved", tint = MaterialTheme.colorScheme.error, modifier = modifier)
        CompatLevel.ADJUSTED -> Icon(Icons.Outlined.WarningAmber, contentDescription = "Changed on this phone", tint = AdjustedAmber, modifier = modifier)
        CompatLevel.CLEAN -> Unit
    }
}

/**
 * The 6 dp dot a strip chip carries when its preset isn't clean on this phone (§A1): amber
 * when the phone changes something, red when it can't work as saved. Decorative; the chip's
 * own semantics should say it (use [compatStateDescription]).
 */
@Composable
fun PresetCompatDot(level: CompatLevel, modifier: Modifier = Modifier) {
    val colour = when (level) {
        CompatLevel.BLOCKED -> MaterialTheme.colorScheme.error
        CompatLevel.ADJUSTED -> AdjustedAmber
        CompatLevel.CLEAN -> null
    }
    if (colour != null) Box(modifier.size(6.dp).background(colour, CircleShape))
}

/** Words for a screen reader: null when the preset is clean. */
fun compatStateDescription(level: CompatLevel): String? = when (level) {
    CompatLevel.BLOCKED -> "Can't work as saved"
    CompatLevel.ADJUSTED -> "Changed on this phone"
    CompatLevel.CLEAN -> null
}

/**
 * The camera's preset strip (§B1): favourites (no limit) and the selected preset, each with
 * its icon and a compatibility dot, then "All N" which opens [PresetBrowserSheet].
 *
 * @param visible presets for the current camera and mode (`state.visiblePresets`).
 * @param allCount how many presets the All sheet holds (`state.presets.size`).
 * @param limits from [PhoneLimits.forAll]; empty hides the dots.
 */
@Composable
fun PresetFavouritesStrip(
    visible: List<CameraPreset>,
    selectedId: String?,
    allCount: Int,
    onSelect: (CameraPreset) -> Unit,
    onOpenAll: () -> Unit,
    modifier: Modifier = Modifier,
    limits: Map<String, PhoneLimits> = emptyMap(),
    onLongPress: ((CameraPreset) -> Unit)? = null,
) {
    val entries = remember(visible, selectedId) { PresetStrip.entries(visible, selectedId) }
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // "All N" comes first, so the full list is one tap away without scrolling past every chip.
        item(key = "all") {
            StripChip(
                tag = "presets_all",
                label = "All $allCount",
                selected = false,
                outlinedOnly = true,
                onClick = onOpenAll,
                onLongClick = null,
                icon = null,
                dot = {},
                state = "",
                description = "All presets, $allCount",
            )
        }
        items(entries, key = { it.preset.id }) { entry ->
            val preset = entry.preset
            val level = limits[preset.id]?.level ?: CompatLevel.CLEAN
            StripChip(
                tag = "preset_${preset.id}",
                label = preset.name,
                selected = preset.id == selectedId,
                outlinedOnly = !entry.starred,
                onClick = { onSelect(preset) },
                onLongClick = onLongPress?.let { press -> { press(preset) } },
                icon = { Icon(PresetIcons.of(preset), contentDescription = null, modifier = Modifier.size(18.dp)) },
                dot = { PresetCompatDot(level) },
                state = listOfNotNull(if (entry.starred) "Favourite" else null, compatStateDescription(level)).joinToString(", "),
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun StripChip(
    tag: String,
    label: String,
    selected: Boolean,
    outlinedOnly: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    icon: (@Composable () -> Unit)?,
    dot: @Composable () -> Unit,
    state: String,
    description: String = label,
) {
    val shape = RoundedCornerShape(22.dp)
    val shortLabel = if (label.length > STRIP_NAME_MAX) label.take(STRIP_NAME_MAX - 1).trimEnd() + "…" else label
    Row(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .testTag(tag)
            .background(
                when {
                    selected -> CamColors.Accent
                    outlinedOnly -> Color.Transparent
                    else -> CamColors.Scrim
                },
                shape,
            )
            .border(1.dp, if (selected) CamColors.Accent else CamColors.Divider, shape)
            .combinedClickable(
                role = Role.RadioButton,
                onClickLabel = if (selected) null else "Use",
                onLongClickLabel = if (onLongClick != null) "Favourite" else null,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = description
                if (state.isNotEmpty()) stateDescription = state
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val tint = if (selected) CamColors.OnAccent else Color.White
        if (icon != null) {
            CompositionLocalProvider(LocalContentColor provides tint) { icon() }
        }
        Text(shortLabel, style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1)
        dot()
    }
}

@Composable
private fun BrowserChip(label: String, selected: Boolean, onClick: () -> Unit, icon: (@Composable () -> Unit)? = null) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = icon,
        modifier = Modifier.heightIn(min = 48.dp),
        shape = CircleShape,
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = CamColors.Card,
            selectedContainerColor = CamColors.Accent,
            selectedLabelColor = CamColors.OnAccent,
            selectedLeadingIconColor = CamColors.OnAccent,
        ),
    )
}

@Composable
private fun GroupHeader(group: PresetGroup, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 18.dp, bottom = 8.dp).semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(PresetIcons.of(group), contentDescription = null, tint = CamColors.Secondary, modifier = Modifier.size(18.dp))
        Text(group.label, style = MaterialTheme.typography.labelLarge, color = CamColors.Secondary)
        Text("$count", style = MaterialTheme.typography.labelMedium, color = CamColors.Secondary)
    }
}

private fun decodeFilter(key: String, groups: List<PresetGroup>, hasFavourites: Boolean): BrowserFilter = when (key) {
    FAVOURITES_KEY -> if (hasFavourites) BrowserFilter.Favourites else BrowserFilter.All
    ALL_KEY -> BrowserFilter.All
    ESSENTIALS_KEY -> BrowserFilter.Essentials
    else -> groups.firstOrNull { it.name == key }?.let { BrowserFilter.Group(it) } ?: BrowserFilter.All
}

private const val ALL_KEY = "all"
private const val ESSENTIALS_KEY = "essentials"
private const val FAVOURITES_KEY = "favourites"
private const val STRIP_NAME_MAX = 14
private const val SHEET_LIST_HEIGHT = 0.85f
