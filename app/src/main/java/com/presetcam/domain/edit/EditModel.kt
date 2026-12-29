package com.presetcam.domain.edit

import com.presetcam.domain.ai.ModelTask
import kotlinx.serialization.Serializable

/** Which part of the photo an AI edit may change. */
@Serializable
enum class MaskTarget(val label: String) {
    WHOLE_PHOTO("Whole photo"),
    FACES("Faces only"),
    EXCEPT_FACES("All but faces"),
}

/** The editor's bottom tabs. */
@Serializable
enum class EditorTab(val label: String) { LIGHT("Light"), COLOR("Colour"), EFFECTS("Effects"), DETAIL("Detail"), PORTRAIT("Portrait"), AI("AI") }

/** How a tool changes the photo, which decides how the engine runs it. */
@Serializable
enum class ToolKind {
    /** An on-device model, run tile by tile. */
    AI,

    /** Tone and colour inside a face or painted area; no pixel moves. */
    PORTRAIT,

    /** Moves pixels (slimming, eye size). Only ever where and as much as the user asks. */
    RESHAPE,

    /** A global or painted adjustment such as brightness or warmth. */
    ADJUST,
}

/** Auto works from the faces the app found; Manual works where the user paints. */
@Serializable
enum class ToolMode(val label: String) { AUTO("Auto"), MANUAL("Manual") }

/**
 * Every tool in the editor. [bipolar] tools have a slider from -100 to 100 that starts at 0;
 * the others go from 0 to 100 and start at [defaultIntensity].
 */
@Serializable
enum class EditTool(
    val label: String,
    val kind: ToolKind,
    val description: String,
    val manual: Boolean,
    val modelTask: ModelTask? = null,
    val defaultIntensity: Int = 60,
    val bipolar: Boolean = false,
    /** The Adjust tab a light, colour or detail tool sits in. */
    val group: EditorTab? = null,
    /** Works only where the user paints: there is nothing for an Auto mode to pick. */
    val brushOnly: Boolean = false,
) {
    // Portrait
    SKIN_SMOOTH("Smooth", ToolKind.PORTRAIT, "Evens skin and keeps pores and texture", true, defaultIntensity = 55),
    BLEMISHES("Acne", ToolKind.PORTRAIT, "Fills spots and blemishes from the skin around them", true, defaultIntensity = 70),
    SKIN_TONE("Skin tone", ToolKind.PORTRAIT, "Evens patchy colour across the skin", true, defaultIntensity = 50),
    REDNESS("Redness", ToolKind.PORTRAIT, "Calms red patches toward the face's own tone", true, defaultIntensity = 50),
    DARK_CIRCLES("Dark circles", ToolKind.PORTRAIT, "Lifts shadows under the eyes", true, defaultIntensity = 55),
    TEETH("Whiten", ToolKind.PORTRAIT, "Removes yellow from teeth, never lips", true, defaultIntensity = 45),
    EYES("Eyes", ToolKind.PORTRAIT, "Clearer, slightly brighter eyes", true, defaultIntensity = 55),
    EYE_SIZE("Eye size", ToolKind.RESHAPE, "Makes the eyes slightly larger", false, defaultIntensity = 30),
    SLIM("Slim", ToolKind.RESHAPE, "Auto slims the jaw; Manual pushes what you drag", true, defaultIntensity = 35),
    FACE_LIGHT("Face light", ToolKind.PORTRAIT, "Soft fill light on the face", true, defaultIntensity = 40),
    CONTOUR("Contour", ToolKind.PORTRAIT, "Subtle light and shade on cheeks and jaw", false, defaultIntensity = 35),
    RETOUCH("Retouch", ToolKind.PORTRAIT, "One tap: reads the face and applies just the fixes it needs", false, defaultIntensity = 70),
    MAKEUP("Makeup", ToolKind.PORTRAIT, "Natural lip colour, blush, fuller brows and lash line", false, defaultIntensity = 45),
    TEETH_FIX("Teeth fix", ToolKind.PORTRAIT, "Evens stains and softens small gaps", false, defaultIntensity = 50),
    HAIR("Hair", ToolKind.PORTRAIT, "Shinier, more defined hair", false, defaultIntensity = 50),
    FIRM("Firm", ToolKind.RESHAPE, "Lifts the jawline and softens folds", false, defaultIntensity = 40),
    DOUBLE_CHIN("Chin", ToolKind.RESHAPE, "Tightens a double chin; the background stays put", false, defaultIntensity = 45),
    NOSE("Nose", ToolKind.RESHAPE, "Slimmer nose wings and bridge", false, defaultIntensity = 35),
    FACE_VOLUME("Volume", ToolKind.RESHAPE, "Fuller or more sculpted cheeks", false, defaultIntensity = 0, bipolar = true),
    HEAD_SIZE("Head", ToolKind.RESHAPE, "Head a little smaller or larger", false, defaultIntensity = 0, bipolar = true),
    RELIGHT("Relight", ToolKind.PORTRAIT, "A soft key light on the face: slide left to light from the left, right from the right", false, defaultIntensity = 40, bipolar = true),
    // Brush only: there is no Auto for the body, so the editor doesn't offer one that does nothing.
    BODY_SLIM("Body", ToolKind.PORTRAIT, "Paint a waist, arm or leg to slim it; walls stay straight", true, defaultIntensity = 40, brushOnly = true),

    // Light
    EXPOSURE("Exposure", ToolKind.ADJUST, "The whole photo brighter or darker, in stops", true, defaultIntensity = 0, bipolar = true, group = EditorTab.LIGHT),
    BRIGHTNESS("Brightness", ToolKind.ADJUST, "Midtones lighter or darker; black and white stay put", true, defaultIntensity = 0, bipolar = true, group = EditorTab.LIGHT),
    CONTRAST("Contrast", ToolKind.ADJUST, "An S-curve around mid grey, or a softer, flatter look", true, defaultIntensity = 0, bipolar = true, group = EditorTab.LIGHT),
    HIGHLIGHTS("Highlights", ToolKind.ADJUST, "Recover bright areas such as skies without flattening them", true, defaultIntensity = 0, bipolar = true, group = EditorTab.LIGHT),
    SHADOWS("Shadows", ToolKind.ADJUST, "Open up dark areas without halos", true, defaultIntensity = 0, bipolar = true, group = EditorTab.LIGHT),
    WHITES("Whites", ToolKind.ADJUST, "Sets how bright the brightest parts get", true, defaultIntensity = 0, bipolar = true, group = EditorTab.LIGHT),
    BLACKS("Blacks", ToolKind.ADJUST, "Deeper blacks, or a lifted matte black", true, defaultIntensity = 0, bipolar = true, group = EditorTab.LIGHT),

    // Colour
    WARMTH("Temperature", ToolKind.ADJUST, "Cooler or warmer white balance", true, defaultIntensity = 0, bipolar = true, group = EditorTab.COLOR),
    TINT("Tint", ToolKind.ADJUST, "White balance toward green or magenta", true, defaultIntensity = 0, bipolar = true, group = EditorTab.COLOR),
    VIBRANCE("Vibrance", ToolKind.ADJUST, "Boosts muted colours and protects skin", true, defaultIntensity = 0, bipolar = true, group = EditorTab.COLOR),
    SATURATION("Saturation", ToolKind.ADJUST, "Every colour stronger or softer, without clipping", true, defaultIntensity = 0, bipolar = true, group = EditorTab.COLOR),

    // Detail and effects
    TEXTURE("Texture", ToolKind.ADJUST, "Fine detail such as skin, fabric and foliage", true, defaultIntensity = 0, bipolar = true, group = EditorTab.DETAIL),
    CLARITY("Clarity", ToolKind.ADJUST, "Midtone local contrast", true, defaultIntensity = 0, bipolar = true, group = EditorTab.DETAIL),
    DEHAZE("Dehaze", ToolKind.ADJUST, "Cuts or adds atmospheric haze", true, defaultIntensity = 0, bipolar = true, group = EditorTab.DETAIL),
    SHARPEN("Sharpen", ToolKind.ADJUST, "Crisper edges with halo control", true, defaultIntensity = 30, group = EditorTab.DETAIL),
    NOISE_REDUCTION("Noise", ToolKind.ADJUST, "Smooths grain in flat areas and keeps edges", true, defaultIntensity = 40, group = EditorTab.DETAIL),
    COLOR_NOISE("Colour noise", ToolKind.ADJUST, "Removes coloured speckles in low light", true, defaultIntensity = 50, group = EditorTab.DETAIL),
    VIGNETTE("Vignette", ToolKind.ADJUST, "Darker or lighter corners", false, defaultIntensity = 0, bipolar = true, group = EditorTab.DETAIL),
    GRAIN("Grain", ToolKind.ADJUST, "Fine film grain", false, defaultIntensity = 25, group = EditorTab.DETAIL),
    DEFRINGE("Defringe", ToolKind.ADJUST, "Removes purple and green fringes along high-contrast edges", true, defaultIntensity = 60, group = EditorTab.DETAIL),
    HALATION("Halation", ToolKind.ADJUST, "Film-style warm glow around bright lights", false, defaultIntensity = 30, group = EditorTab.DETAIL),
    MOIRE("Moiré", ToolKind.ADJUST, "Removes colour moiré on fine fabric, screens and patterns", true, defaultIntensity = 60, group = EditorTab.DETAIL),

    // AI
    AI_DENOISE("AI denoise", ToolKind.AI, "Removes noise with an on-device model and keeps fine detail", false, ModelTask.DENOISE, 80),
    AI_UPSCALE_2X("AI 2x detail", ToolKind.AI, "Doubles width and height with an on-device model", false, ModelTask.SUPER_RESOLUTION_2X, 100),
    AI_UPSCALE_4X("AI 4x detail", ToolKind.AI, "Four times the width and height, for small photos and crops that need 2K or 4K", false, ModelTask.SUPER_RESOLUTION_4X, 100),
    AI_ERASE("AI eraser", ToolKind.AI, "Paint over people, objects or marks and they're filled from what's around them", true, ModelTask.INPAINT, 100, brushOnly = true),

    // Fixes that need no download: patch-based, like Lightroom's Heal and Remove.
    HEAL("Heal", ToolKind.AI, "Paint over a spot, dust or a mark; texture from close by covers it and matches its tone", true, defaultIntensity = 100, brushOnly = true),
    REMOVE("Remove", ToolKind.AI, "Paint over a small object; it's filled from the scene around it, no download needed", true, defaultIntensity = 100, brushOnly = true),
    LENS_BLUR("Lens blur", ToolKind.AI, "Blurs the background like a wide-aperture lens; the subject stays sharp", false, defaultIntensity = 50),
    ;

    /** Runs on the phone without a downloaded model. */
    val builtIn: Boolean get() = this == HEAL || this == REMOVE || this == LENS_BLUR

    /**
     * Moves pixels (reshape, Body slim) or fills them with other content (eraser, Heal, Remove):
     * a skin mask read before such a step no longer fits the photo after it.
     */
    val changesWhereSkinIs: Boolean get() = kind == ToolKind.RESHAPE || this == BODY_SLIM || this == AI_ERASE || this == HEAL || this == REMOVE

    val modes: List<ToolMode>
        get() = when {
            brushOnly -> listOf(ToolMode.MANUAL)
            manual -> listOf(ToolMode.AUTO, ToolMode.MANUAL)
            else -> listOf(ToolMode.AUTO)
        }

    val tab: EditorTab
        get() = when (kind) {
            ToolKind.AI -> EditorTab.AI
            ToolKind.PORTRAIT, ToolKind.RESHAPE -> EditorTab.PORTRAIT
            ToolKind.ADJUST -> group ?: EditorTab.LIGHT
        }

    val minIntensity: Int get() = if (bipolar) -EditStep.MAX else 0

    /** Masks an AI tool offers. The other tools use their own face masks or the painted area. */
    val masks: List<MaskTarget> get() = if (kind == ToolKind.AI && !brushOnly) MaskTarget.entries else emptyList()
}

/** A point in the original photo's pixels. */
@Serializable
data class BrushPoint(val x: Float, val y: Float)

/**
 * One brush stroke, in the original photo's pixels, so it lands in the same place at preview
 * size, at full size and on a zoomed-in crop. [erase] strokes take paint away.
 */
@Serializable
data class Stroke(val points: List<BrushPoint>, val radius: Float, val erase: Boolean = false)

/**
 * One applied edit. [intensity] is 0..100, or -100..100 for bipolar tools. In [ToolMode.MANUAL]
 * the tool only works inside the painted [strokes].
 */
@Serializable
data class EditStep(
    val tool: EditTool,
    val intensity: Int,
    val mask: MaskTarget = MaskTarget.WHOLE_PHOTO,
    val mode: ToolMode = ToolMode.AUTO,
    val strokes: List<Stroke> = emptyList(),
    /** Where a Light, Colour or Detail tool works in Auto mode (spec B-49); edits saved before it default to the whole photo. */
    val area: EditArea = EditArea.WHOLE,
    /**
     * AI denoise and AI upscale only, 0..100: how much of the photo's own fine texture (pores,
     * fabric, foliage) is laid back over the model's result, so it doesn't look plastic.
     */
    val detail: Int = 0,
) {
    /** 0..1, or -1..1 for bipolar tools. */
    val amount: Float get() = intensity.coerceIn(tool.minIntensity, MAX) / MAX.toFloat()

    /** Auto portrait and reshape tools work from the faces the app found. */
    val needsFace: Boolean get() = mode == ToolMode.AUTO && (tool.kind == ToolKind.PORTRAIT || tool.kind == ToolKind.RESHAPE)

    val painted: Boolean get() = strokes.any { !it.erase }

    /** True when the step would leave the photo exactly as it is. */
    val isNoOp: Boolean get() = amount == 0f || (mode == ToolMode.MANUAL && !painted)

    companion object {
        const val MAX: Int = 100

        fun of(tool: EditTool, mode: ToolMode = tool.modes.first()): EditStep {
            require(mode in tool.modes) { "${tool.label} has no ${mode.label} mode" }
            return EditStep(tool, tool.defaultIntensity, mode = mode, detail = defaultDetail(tool))
        }

        /** Real texture a fresh AI step starts with: a little for denoise, more for upscales, whose models smooth fine detail. */
        fun defaultDetail(tool: EditTool): Int = when (tool.modelTask) {
            com.presetcam.domain.ai.ModelTask.DENOISE -> 15
            com.presetcam.domain.ai.ModelTask.SUPER_RESOLUTION_2X, com.presetcam.domain.ai.ModelTask.SUPER_RESOLUTION_4X -> 30
            else -> 0
        }

        /** True for the tools that offer the real texture slider. */
        fun hasDetail(tool: EditTool): Boolean = defaultDetail(tool) > 0
    }
}

/**
 * The edits on one photo, kept as a recipe and replayed from the untouched original, so every
 * step can be undone, redone or changed and the original file is never written to.
 */
@Serializable
data class EditHistory(val steps: List<EditStep> = emptyList(), val undone: List<EditStep> = emptyList()) {
    val canUndo: Boolean get() = steps.isNotEmpty()
    val canRedo: Boolean get() = undone.isNotEmpty()

    /** Output size multiplier of all steps together. */
    val scale: Int get() = steps.fold(1) { acc, s -> acc * (s.tool.modelTask?.scale ?: 1) }

    /** Why [tool] cannot be added now, or null when it can. */
    fun refusal(tool: EditTool): String? {
        val upscaled = steps.any { (it.tool.modelTask?.scale ?: 1) > 1 }
        return when {
            steps.size >= MAX_STEPS -> "Up to $MAX_STEPS edits per photo"
            upscaled && (tool.modelTask?.scale ?: 1) > 1 -> "The photo is already upscaled"
            upscaled && tool == EditTool.AI_DENOISE -> "Denoise before upscaling: undo the upscale first"
            else -> null
        }
    }

    fun add(step: EditStep): EditHistory {
        require(refusal(step.tool) == null) { refusal(step.tool).orEmpty() }
        return EditHistory(steps + step, emptyList())
    }

    /** The last step with new settings. */
    fun replaceLast(step: EditStep): EditHistory {
        require(steps.isNotEmpty()) { "Nothing to change" }
        require(steps.last().tool == step.tool) { "Only the last step's settings can change" }
        return EditHistory(steps.dropLast(1) + step, undone)
    }

    fun undo(): EditHistory = if (!canUndo) this else EditHistory(steps.dropLast(1), undone + steps.last())

    fun redo(): EditHistory = if (!canRedo) this else EditHistory(steps + undone.last(), undone.dropLast(1))

    companion object {
        const val MAX_STEPS: Int = 30
    }
}

/**
 * The tool that is open in the editor: a step that is not in the history yet, with its own
 * stroke undo. Applying it adds the step to the history; cancelling drops it.
 */
data class ToolSession(val step: EditStep, val redoStrokes: List<Stroke> = emptyList()) {
    val canUndoStroke: Boolean get() = step.strokes.isNotEmpty()
    val canRedoStroke: Boolean get() = redoStrokes.isNotEmpty()

    fun withIntensity(value: Int): ToolSession = copy(step = step.copy(intensity = value.coerceIn(step.tool.minIntensity, EditStep.MAX)))

    fun withDetail(value: Int): ToolSession = copy(step = step.copy(detail = value.coerceIn(0, EditStep.MAX)))

    /** A mode change starts the painting over, since Auto ignores strokes. */
    fun withMode(mode: ToolMode): ToolSession {
        require(mode in step.tool.modes) { "${step.tool.label} has no ${mode.label} mode" }
        return if (mode == step.mode) this else ToolSession(step.copy(mode = mode, strokes = emptyList()))
    }

    fun addStroke(stroke: Stroke): ToolSession {
        require(step.mode == ToolMode.MANUAL) { "Painting needs Manual mode" }
        if (stroke.points.isEmpty() || stroke.radius <= 0f) return this
        return ToolSession(step.copy(strokes = step.strokes + stroke))
    }

    fun undoStroke(): ToolSession =
        if (!canUndoStroke) this else ToolSession(step.copy(strokes = step.strokes.dropLast(1)), redoStrokes + step.strokes.last())

    fun redoStroke(): ToolSession =
        if (!canRedoStroke) this else ToolSession(step.copy(strokes = step.strokes + redoStrokes.last()), redoStrokes.dropLast(1))

    fun withMask(mask: MaskTarget): ToolSession = if (mask in step.tool.masks) copy(step = step.copy(mask = mask)) else this

    /** Only Light, Colour and Detail tools take an area. */
    fun withArea(area: EditArea): ToolSession = if (step.tool.kind == ToolKind.ADJUST) copy(step = step.copy(area = area)) else this
}

/**
 * Which tools each editor tab shows, and where (R2). The develop tabs (Light, Colour, Effects, Detail)
 * show their global sliders with the tab's local tools in a labelled row underneath; Portrait and AI
 * show only tools. Every tool must be reachable from its own tab: tools on a develop tab were hidden
 * behind the sliders until build 59c4825, so Defringe, Moire, Halation and the area tools could not be opened.
 */
object EditorTools {
    /** The tools listed on [tab], in their declared order. */
    fun onTab(tab: EditorTab): List<EditTool> = EditTool.entries.filter { it.tab == tab }

    /** True when [tab] shows a row of tools (AI always does: it carries the Models entry). */
    fun rowShown(tab: EditorTab): Boolean = tab == EditorTab.AI || onTab(tab).isNotEmpty()

    /** True for the tabs that show develop sliders above their tools. */
    fun hasSliders(tab: EditorTab): Boolean = tab != EditorTab.PORTRAIT && tab != EditorTab.AI

    /** The heading of the tool row: on a develop tab it says these are local tools, unlike the sliders above. */
    fun rowTitle(tab: EditorTab): String? = if (hasSliders(tab)) LOCAL_TOOLS_TITLE else null

    const val LOCAL_TOOLS_TITLE: String = "Local tools: limit an adjustment to an area, or fix fringes, moiré and glow"
}
