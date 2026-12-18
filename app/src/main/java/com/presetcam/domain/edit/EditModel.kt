package com.presetcam.domain.edit

import com.presetcam.domain.ai.ModelTask
import kotlinx.serialization.Serializable

/** Which part of the photo an edit may change. */
@Serializable
enum class MaskTarget(val label: String) {
    WHOLE_PHOTO("Whole photo"),
    FACES("Faces only"),
    EXCEPT_FACES("All but faces"),
}

@Serializable
enum class ToolGroup(val label: String) { AI("AI"), PORTRAIT("Portrait") }

/**
 * Every tool in the editor. Portrait tools only change tone and colour inside their own
 * face masks; none of them moves a pixel, so face shape and identity stay exactly as shot.
 */
@Serializable
enum class EditTool(
    val label: String,
    val group: ToolGroup,
    val description: String,
    val modelTask: ModelTask? = null,
    val defaultIntensity: Int = 60,
) {
    AI_DENOISE("AI denoise", ToolGroup.AI, "Removes noise with an on-device model and keeps fine detail", ModelTask.DENOISE, 80),
    AI_UPSCALE_2X("AI 2x detail", ToolGroup.AI, "Doubles width and height with an on-device model", ModelTask.SUPER_RESOLUTION_2X, 100),
    SKIN_SMOOTH("Smooth skin", ToolGroup.PORTRAIT, "Evens skin and keeps pores and texture", defaultIntensity = 40),
    BLEMISHES("Blemishes", ToolGroup.PORTRAIT, "Fills small spots from the skin around them"),
    REDNESS("Redness", ToolGroup.PORTRAIT, "Calms red patches toward the face's own tone", defaultIntensity = 50),
    DARK_CIRCLES("Dark circles", ToolGroup.PORTRAIT, "Lifts shadows under the eyes", defaultIntensity = 45),
    EYES("Eyes", ToolGroup.PORTRAIT, "Clearer, slightly brighter eyes", defaultIntensity = 35),
    TEETH("Teeth", ToolGroup.PORTRAIT, "Removes yellow from teeth, never lips", defaultIntensity = 35),
    FACE_LIGHT("Face light", ToolGroup.PORTRAIT, "Soft fill light on the face", defaultIntensity = 40),
    CONTOUR("Contour", ToolGroup.PORTRAIT, "Subtle light and shade on cheeks and jaw, shape untouched", defaultIntensity = 30),
    ;

    val needsFace: Boolean get() = group == ToolGroup.PORTRAIT

    /** Masks the tool offers. Portrait tools always work on faces through their own masks. */
    val masks: List<MaskTarget>
        get() = if (group == ToolGroup.AI) MaskTarget.entries else listOf(MaskTarget.FACES)
}

/**
 * One applied edit. [intensity] is 0..100: 100 is the tool's full effect, lower values mix the
 * result back with the photo as it was before this step.
 */
@Serializable
data class EditStep(val tool: EditTool, val intensity: Int, val mask: MaskTarget = tool.masks.first()) {
    val amount: Float get() = intensity.coerceIn(0, MAX) / MAX.toFloat()

    companion object {
        const val MAX: Int = 100

        fun of(tool: EditTool): EditStep = EditStep(tool, tool.defaultIntensity)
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

    /** The last step with new settings, as when the user moves its slider. */
    fun replaceLast(step: EditStep): EditHistory {
        require(steps.isNotEmpty()) { "Nothing to change" }
        require(steps.last().tool == step.tool) { "Only the last step's settings can change" }
        return EditHistory(steps.dropLast(1) + step, undone)
    }

    fun undo(): EditHistory = if (!canUndo) this else EditHistory(steps.dropLast(1), undone + steps.last())

    fun redo(): EditHistory = if (!canRedo) this else EditHistory(steps + undone.last(), undone.dropLast(1))

    companion object {
        const val MAX_STEPS: Int = 20
    }
}
