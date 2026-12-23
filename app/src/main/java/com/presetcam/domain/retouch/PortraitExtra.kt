package com.presetcam.domain.retouch

/**
 * The BeautyPlus-level portrait tools. Each name matches the editor tool that runs it, so the
 * editor can hand a step over by name. [bipolar] tools go both ways from 0 (smaller or bigger
 * head, sculpted or fuller face); [reshape] tools move pixels and run under Background Lock;
 * [needsOutline] tools need the face's contours; [painted] tools work on what the user paints.
 */
enum class PortraitExtra(
    val label: String,
    val description: String,
    val defaultIntensity: Int,
    val bipolar: Boolean = false,
    val reshape: Boolean = false,
    val needsOutline: Boolean = true,
    val painted: Boolean = false,
) {
    RETOUCH("Retouch", "One tap: heals, smooths and brightens only what this face needs", 70, needsOutline = false),
    MAKEUP("Makeup", "Tinted lips, soft blush, fuller brows and a fine lash line", 45),
    TEETH_FIX("Teeth", "Evens stained or darker teeth and closes small gaps", 50),
    HAIR("Hair", "Glossier hair with defined strands and richer colour", 50, needsOutline = false),
    FIRM("Firm", "Lifts jowls and softens the folds beside the mouth", 40, reshape = true),
    DOUBLE_CHIN("Chin", "Tightens the area under the chin and defines the jaw", 45, reshape = true),
    NOSE("Nose", "A slimmer nose with a slightly lifted tip", 35, reshape = true),
    FACE_VOLUME("Volume", "Fuller cheeks and temples, or a more sculpted face", 0, bipolar = true, reshape = true),
    HEAD_SIZE("Head", "The whole head a little smaller or larger", 0, bipolar = true, reshape = true),
    BODY_SLIM("Body", "Slims the body part you paint over", 40, reshape = true, needsOutline = false, painted = true),
    TALLER("Taller", "Longer legs: stretches the photo below the hips", 30, reshape = true, needsOutline = false),
    RELIGHT("Relight", "A soft key light from the left or right; the face itself never changes", 40, bipolar = true, needsOutline = false),
    ;

    companion object {
        fun of(name: String): PortraitExtra? = entries.firstOrNull { it.name == name }
    }
}
