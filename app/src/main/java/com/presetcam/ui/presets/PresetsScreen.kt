package com.presetcam.ui.presets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.presetcam.domain.CameraCapabilities
import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CompatLevel
import com.presetcam.domain.PhoneLimits
import com.presetcam.domain.PlanContext
import com.presetcam.domain.PresetGroup
import com.presetcam.domain.PresetGroups
import com.presetcam.domain.PresetSearch
import com.presetcam.ui.describe
import com.presetcam.ui.halo.AccentButton
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import com.presetcam.ui.halo.GlassButton
import com.presetcam.ui.halo.HaloChip
import com.presetcam.ui.halo.LightBackdrop
import com.presetcam.ui.halo.PageTop
import com.presetcam.ui.halo.PhotoShade
import com.presetcam.ui.halo.PlainIconButton
import com.presetcam.ui.halo.PresetStyles
import com.presetcam.ui.halo.SceneLight
import com.presetcam.ui.halo.pullToClose
import com.presetcam.ui.halo.rememberPresetPicture
import com.presetcam.ui.theme.Accents
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.CamShapes
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.rememberReduceMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Amber of the "this phone changes it" mark, apart from the gold accent. */
private val AdjustedAmber = Color(0xFFFFA726)

/** What to do with the presets on the page; the host closes the page itself. */
class PresetsActions(
    /** A card or the first card's button was tapped. */
    val onSelect: (CameraPreset) -> Unit,
    /** The heart: on the ring, or off it. */
    val onToggleFavourite: (CameraPreset) -> Unit,
    val onNew: () -> Unit,
    /** Change the preset in use. */
    val onEdit: () -> Unit,
    val onClose: () -> Unit,
)

/**
 * The Presets page: every preset of every camera and mode as a photo seen through its own look.
 * The preset that fits the scene comes first, then groups by what a person wants to shoot. Search
 * finds a preset by name and by setting ("raw", "4k", "slow", "zoom"), and a card says what this
 * phone will change before it is chosen.
 *
 * @param fitsScene the preset the camera suggests for what it sees now.
 * @param capabilities the open camera's capabilities; null before it opened.
 * @param capabilitiesFacing which camera [capabilities] describes; presets for the other camera
 *   get only the phone-independent check.
 * @param planContext the person's session settings, so the marks match the note after selection.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun PresetsScreen(
    presets: List<CameraPreset>,
    selectedId: String?,
    fitsScene: CameraPreset?,
    capabilities: CameraCapabilities?,
    actions: PresetsActions,
    modifier: Modifier = Modifier,
    capabilitiesFacing: CameraFacing? = null,
    planContext: PlanContext = PlanContext(),
) {
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var filterKey by rememberSaveable { mutableStateOf(PresetShelves.FOR_YOU) }
    val calm = rememberReduceMotion()
    val closeSearch = { searching = false; query = "" }
    BackHandler { if (searching) closeSearch() else actions.onClose() }

    // The planner runs once per preset; off the main thread, and again only when an input changes.
    val limits by produceState(emptyMap<String, PhoneLimits>(), presets, capabilities, capabilitiesFacing, planContext) {
        value = withContext(Dispatchers.Default) { PhoneLimits.forAll(presets, capabilities, planContext, capabilitiesFacing) }
    }
    val groups = remember(presets) { PresetShelves.groups(presets) }
    val shown = remember(presets, query, searching, filterKey) {
        if (searching && query.isNotBlank()) PresetSearch.search(presets, query) else PresetShelves.of(presets, if (searching) PresetShelves.ALL else filterKey)
    }
    val grid = rememberLazyStaggeredGridState()
    LaunchedEffect(filterKey, searching, query) { grid.scrollToItem(0) }

    Box(
        modifier
            .fillMaxSize()
            .pullToClose(actions.onClose)
            // Taps between the cards stay on the page instead of focusing the camera behind it.
            .clickable(interactionSource = null, indication = null, onClick = {})
            .semantics { testTagsAsResourceId = true }
            .testTag("presets_screen"),
    ) {
        LightBackdrop(SceneLight.last)
        Column(Modifier.fillMaxSize().imePadding()) {
            if (searching) {
                SearchTop(query, onChange = { query = it }, onCancel = closeSearch)
            } else {
                PageTop {
                    PlainIconButton(Duo.ArrowLeft, "Close presets", Modifier.testTag("presets_close"), onClick = actions.onClose)
                    Text("Presets", style = HaloType.Title, color = Color.White, modifier = Modifier.weight(1f).semantics { heading() })
                    GlassButton(Duo.MagnifyingGlass, "Search presets", Modifier.testTag("preset_search_open"), turnWithPhone = false) { searching = true }
                    GlassButton(Duo.Plus, "New preset", Modifier.testTag("preset_new"), turnWithPhone = false, onClick = actions.onNew)
                }
            }
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Adaptive(CARD_MIN),
                state = grid,
                modifier = Modifier.fillMaxSize().testTag("presets_grid"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalItemSpacing = 12.dp,
            ) {
                if (!searching) {
                    val first = fitsScene ?: presets.firstOrNull { it.id == selectedId }
                    if (first != null) {
                        item(key = "first", span = StaggeredGridItemSpan.FullLine) {
                            FirstCard(first, fits = fitsScene != null, inUse = first.id == selectedId, actions = actions)
                        }
                    }
                    item(key = "groups", span = StaggeredGridItemSpan.FullLine) {
                        ShelfChips(groups, filterKey) { filterKey = it }
                    }
                }
                itemsIndexed(shown, key = { _, p -> p.id }, contentType = { _, _ -> "card" }) { index, preset ->
                    PresetCard(
                        preset = preset,
                        selected = preset.id == selectedId,
                        limits = limits[preset.id],
                        height = PresetShelves.cardHeight(index).dp,
                        onSelect = { actions.onSelect(preset) },
                        onToggleFavourite = { actions.onToggleFavourite(preset) },
                        modifier = if (calm) Modifier else Modifier.animateItem(),
                    )
                }
                if (shown.isEmpty()) {
                    item(key = "none", span = StaggeredGridItemSpan.FullLine) {
                        Text(
                            if (searching) "Nothing found. Try “film” or “night”." else "No presets here yet.",
                            style = HaloType.Body,
                            color = CamColors.TextSoft,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 20.dp),
                        )
                    }
                }
            }
        }
        // The last cards fade out behind the gesture bar.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(92.dp)
                .background(Brush.verticalGradient(listOf(CamColors.Ink.copy(alpha = 0f), CamColors.Ink.copy(alpha = 0.9f)))),
        )
    }
}

@Composable
private fun SearchTop(query: String, onChange: (String) -> Unit, onCancel: () -> Unit) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    PageTop {
        Row(
            Modifier.weight(1f).height(48.dp).clip(CircleShape).background(CamColors.GlassHigh).padding(start = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DuoIcon(Duo.MagnifyingGlass, accent = Accents.Gold, size = 20.dp)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) Text("Name, raw, 4k, night, zoom…", style = HaloType.Body, color = CamColors.TextFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicTextField(
                    value = query,
                    onValueChange = onChange,
                    singleLine = true,
                    textStyle = HaloType.Body.copy(color = Color.White),
                    cursorBrush = SolidColor(Accents.Gold),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("preset_search").semantics { contentDescription = "Search presets" },
                )
            }
            if (query.isNotEmpty()) PlainIconButton(Duo.X, "Clear search", iconSize = 18.dp) { onChange("") } else Spacer(Modifier.width(4.dp))
        }
        Box(
            Modifier.height(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onCancel).testTag("preset_search_cancel").padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) { Text("Cancel", style = HaloType.Label, color = Accents.Gold) }
    }
}

@Composable
private fun ShelfChips(groups: List<PresetGroup>, chosen: String, onChoose: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("preset_groups")) {
        item(key = PresetShelves.FOR_YOU) {
            HaloChip("For you", chosen == PresetShelves.FOR_YOU, color = Accents.Gold, icon = Duo.Heart) { onChoose(PresetShelves.FOR_YOU) }
        }
        items(groups, key = { it.name }) { group ->
            HaloChip(PresetShelves.label(group), chosen == group.name, color = PresetShelves.colour(group), icon = PresetShelves.icon(group)) { onChoose(group.name) }
        }
        item(key = PresetShelves.ALL) {
            HaloChip("All", chosen == PresetShelves.ALL, color = Accents.Mono, icon = Duo.GridFour) { onChoose(PresetShelves.ALL) }
        }
    }
}

/** The large first card: the preset for the scene in front of the camera, or else the one in use. */
@Composable
private fun FirstCard(preset: CameraPreset, fits: Boolean, inUse: Boolean, actions: PresetsActions) {
    val style = PresetStyles.of(preset)
    Box(
        Modifier
            .fillMaxWidth()
            .height(196.dp)
            .clip(CamShapes.Photo)
            .background(CamColors.Card)
            .clickable(role = Role.Button, onClickLabel = "Use ${preset.name}") { actions.onSelect(preset) }
            .testTag("preset_first"),
    ) {
        PresetPhoto(preset, BiasAlignment(0f, -0.4f))
        PhotoShade(136.dp, 0.85f)
        Row(
            Modifier.align(Alignment.TopStart).padding(16.dp).height(30.dp).clip(CircleShape).background(style.accent).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DuoIcon(if (fits) Duo.Sparkle else Duo.Check, tint = CamColors.OnAccent, size = 16.dp)
            Text(if (fits) "Fits this scene" else "In use", style = HaloType.SmallStrong, color = CamColors.OnAccent)
        }
        Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(preset.name, style = HaloType.Title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(style.line, style = HaloType.Small, color = CamColors.TextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (inUse) {
                AccentButton("Edit", Modifier.testTag("preset_edit"), color = style.accent, onClick = actions.onEdit)
            } else {
                AccentButton("Use", Modifier.testTag("preset_use"), color = style.accent) { actions.onSelect(preset) }
            }
        }
    }
}

/**
 * One preset: its photo through its look, its icon in its own colour, its name and what it does,
 * and what this phone changes, if anything. The card chooses it; the heart is its own 48 dp target.
 */
@Composable
fun PresetCard(
    preset: CameraPreset,
    selected: Boolean,
    limits: PhoneLimits?,
    height: Dp,
    onSelect: () -> Unit,
    onToggleFavourite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = PresetStyles.of(preset)
    val level = limits?.level ?: CompatLevel.CLEAN
    val limitLine = remember(limits) {
        limits?.let { l -> l.conflicts.map { it.text } + l.changes.map { it.describe() } }?.takeIf { it.isNotEmpty() }?.joinToString("; ")
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(CamShapes.Card)
            .background(CamColors.Card)
            .then(if (selected) Modifier.border(3.dp, style.accent, CamShapes.Card) else Modifier),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
                .testTag("preset_card_${preset.id}")
                .semantics(mergeDescendants = true) {
                    val words = listOfNotNull(if (selected) "In use" else null, compatStateDescription(level))
                    if (words.isNotEmpty()) stateDescription = words.joinToString(", ")
                }
                .padding(if (selected) 3.dp else 0.dp),
        ) {
            PresetPhoto(preset)
            PhotoShade(if (limitLine == null) 96.dp else 124.dp)
            Row(Modifier.align(Alignment.TopStart).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).background(style.accent, CircleShape), contentAlignment = Alignment.Center) {
                    DuoIcon(if (selected) Duo.Check else style.icon, tint = CamColors.OnAccent, size = 20.dp)
                }
                PresetCompatMark(level)
            }
            Column(Modifier.align(Alignment.BottomStart).padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                Text(preset.name, style = HaloType.Label, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(style.line, style = HaloType.Small, color = CamColors.TextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                limitLine?.let {
                    Text(
                        "On this phone: $it",
                        style = HaloType.Micro,
                        color = if (level == CompatLevel.BLOCKED) MaterialTheme.colorScheme.error else AdjustedAmber,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        val label = if (preset.favourite) "Remove ${preset.name} from favourites" else "Add ${preset.name} to favourites"
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 4.dp, end = 2.dp)
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = label, onClick = onToggleFavourite)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(34.dp).background(CamColors.Ink.copy(alpha = 0.5f), CircleShape), contentAlignment = Alignment.Center) {
                DuoIcon(Duo.Heart, tint = if (preset.favourite) style.accent else Color.White, accent = if (preset.favourite) style.accent else Color.Transparent, size = 20.dp)
            }
        }
    }
}

@Composable
private fun PresetPhoto(preset: CameraPreset, alignment: Alignment = Alignment.Center) {
    rememberPresetPicture(preset)?.let {
        Image(it, contentDescription = null, contentScale = ContentScale.Crop, alignment = alignment, modifier = Modifier.fillMaxSize())
    }
}

/** ⊘ for a preset that can't work as saved, ⚠ for one this phone changes; nothing when clean. */
@Composable
fun PresetCompatMark(level: CompatLevel, modifier: Modifier = Modifier) {
    if (level == CompatLevel.CLEAN) return
    Box(modifier.size(28.dp).background(CamColors.Ink.copy(alpha = 0.6f), CircleShape), contentAlignment = Alignment.Center) {
    when (level) {
        CompatLevel.BLOCKED -> Icon(Icons.Outlined.Block, contentDescription = "Can't work as saved", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
        CompatLevel.ADJUSTED -> Icon(Icons.Outlined.WarningAmber, contentDescription = "Changed on this phone", tint = AdjustedAmber, modifier = Modifier.size(18.dp))
        CompatLevel.CLEAN -> Unit
    }
    }
}

/** Words for a screen reader: null when the preset is clean. */
fun compatStateDescription(level: CompatLevel): String? = when (level) {
    CompatLevel.BLOCKED -> "Can't work as saved"
    CompatLevel.ADJUSTED -> "Changed on this phone"
    CompatLevel.CLEAN -> null
}

private val CARD_MIN = 160.dp
