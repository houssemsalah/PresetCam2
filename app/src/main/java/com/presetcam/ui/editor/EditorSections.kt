package com.presetcam.ui.editor

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.EditorTab

/**
 * The editor's top-level tabs (UX analysis §F9): five instead of six, each one job. Adjust holds
 * the four develop tabs (Light, Colour, Effects, Detail) as a segmented row; Looks and Crop are
 * screens of their own that the view model's [EditorTab] does not know about.
 */
internal enum class EditorSection(val label: String) {
    LOOKS("Looks"),
    ADJUST("Adjust"),
    PORTRAIT("Portrait"),
    AI("AI"),
    CROP("Crop"),
}

/** The portrait tools in four groups, so twenty tools are not one long row. */
internal enum class PortraitGroup(val label: String, val tools: List<EditTool>) {
    SKIN(
        "Skin",
        listOf(
            EditTool.RETOUCH, EditTool.SKIN_SMOOTH, EditTool.BLEMISHES, EditTool.SKIN_TONE, EditTool.REDNESS,
            EditTool.DARK_CIRCLES, EditTool.TEETH, EditTool.EYES, EditTool.FACE_LIGHT, EditTool.RELIGHT,
        ),
    ),
    FACE_SHAPE(
        "Face shape",
        listOf(
            EditTool.SLIM, EditTool.EYE_SIZE, EditTool.DOUBLE_CHIN, EditTool.NOSE, EditTool.FACE_VOLUME,
            EditTool.HEAD_SIZE, EditTool.FIRM, EditTool.CONTOUR,
        ),
    ),
    MAKEUP("Makeup", listOf(EditTool.MAKEUP, EditTool.TEETH_FIX, EditTool.HAIR)),
    BODY("Body", listOf(EditTool.BODY_SLIM)),
}

/** Pure rules of the tab layout, kept apart from Compose so they are unit tested. */
internal object EditorSections {
    /** The develop tabs Adjust switches between, in order. */
    val adjustTabs: List<EditorTab> = listOf(EditorTab.LIGHT, EditorTab.COLOR, EditorTab.EFFECTS, EditorTab.DETAIL)

    /** The section on screen: Looks when it is open, else the one holding the view model's [tab]. */
    fun of(tab: EditorTab, looksOpen: Boolean): EditorSection = when {
        looksOpen -> EditorSection.LOOKS
        tab == EditorTab.PORTRAIT -> EditorSection.PORTRAIT
        tab == EditorTab.AI -> EditorSection.AI
        else -> EditorSection.ADJUST
    }

    /** The view model tab a section opens: Adjust goes back to the develop tab used last. */
    fun tabFor(section: EditorSection, lastAdjust: EditorTab): EditorTab? = when (section) {
        EditorSection.ADJUST -> lastAdjust.takeIf { it in adjustTabs } ?: EditorTab.LIGHT
        EditorSection.PORTRAIT -> EditorTab.PORTRAIT
        EditorSection.AI -> EditorTab.AI
        EditorSection.LOOKS, EditorSection.CROP -> null
    }

    /** The group of a portrait tool; a tool added later and not yet grouped lands in Skin. */
    fun groupOf(tool: EditTool): PortraitGroup = PortraitGroup.entries.firstOrNull { tool in it.tools } ?: PortraitGroup.SKIN

    /**
     * The portrait row: [tools] ordered by group (Skin, Face shape, Makeup, Body), each group in
     * its own order, so a group's chip can scroll to the group's first tool.
     */
    fun portraitOrder(tools: List<EditTool>): List<EditTool> {
        val rank = PortraitGroup.entries.flatMap { it.tools }.withIndex().associate { (i, t) -> t to i }
        return tools.sortedWith(compareBy({ groupOf(it).ordinal }, { rank[it] ?: Int.MAX_VALUE }))
    }

    /** Index in [ordered] of the first tool of [group], or null when the group has none there. */
    fun firstIndexOf(group: PortraitGroup, ordered: List<EditTool>): Int? =
        ordered.indexOfFirst { groupOf(it) == group }.takeIf { it >= 0 }

    /**
     * How far to scroll back after bringing an item to the start of a row so it sits in the
     * middle: half of the space the item leaves free. Never negative (an item wider than the row
     * simply starts at the left).
     */
    fun centreShiftPx(viewportPx: Int, itemPx: Int): Int = ((viewportPx - itemPx) / 2).coerceAtLeast(0)

    /** Share of the editor's height (under the system bars) that the panel under the photo takes. */
    const val PANEL_SHARE: Float = 0.34f
    val PANEL_MIN: Dp = 240.dp
    val PANEL_MAX: Dp = 340.dp

    /** Share of the height for a screen of its own (Tone curve, Profile, Colour mix, Grading): wheels, swatches and rows of sliders need it. */
    const val DEEP_SHARE: Float = 0.52f
    val DEEP_MAX: Dp = 540.dp

    /**
     * The panel's height under the photo. Every tab's first screen shares one height, so switching
     * tabs never resizes the photo: a share of the screen, kept within limits on very short and very
     * tall screens. A screen of its own ([deep]) takes about half the height, and the photo shrinks
     * while it is open, so its wheel or swatches and the first sliders show without scrolling.
     */
    fun panelHeight(available: Dp, deep: Boolean = false, grid: Boolean = false): Dp = when {
        deep -> (available * DEEP_SHARE).coerceIn(PANEL_MIN, DEEP_MAX)
        grid -> (available * GRID_SHARE).coerceIn(PANEL_MIN, GRID_MAX)
        else -> (available * PANEL_SHARE).coerceIn(PANEL_MIN, PANEL_MAX)
    }

    /**
     * Share for the AI screen's grid of tools: a little more than a first screen, so all four rows,
     * Models included, show without scrolling at the S25 Ultra's larger text.
     */
    const val GRID_SHARE: Float = 0.42f
    val GRID_MAX: Dp = 420.dp
}
