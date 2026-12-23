package com.presetcam.ui.components

import com.presetcam.domain.retouch.RetouchSettings

/** One adjustable part of the retouch, with how it reads from and writes to [RetouchSettings]. */
enum class RetouchControl(
    val label: String,
    val description: String,
    val read: (RetouchSettings) -> Int,
    val write: (RetouchSettings, Int) -> RetouchSettings,
) {
    SMOOTHING("Smooth", "Skin smoothing", { it.smoothing }, { s, v -> s.copy(smoothing = v) }),
    TEXTURE("Texture", "Pore texture kept on top of the smoothing", { it.texture }, { s, v -> s.copy(texture = v) }),
    BLEMISHES("Spots", "Blemish removal", { it.blemishes }, { s, v -> s.copy(blemishes = v) }),
    EVEN_TONE("Tone", "Even skin tone", { it.evenTone }, { s, v -> s.copy(evenTone = v) }),
    UNDER_EYE("Under-eye", "Dark circle lift", { it.underEye }, { s, v -> s.copy(underEye = v) }),
    EYES("Eyes", "Eye clarity", { it.eyes }, { s, v -> s.copy(eyes = v) }),
    TEETH("Teeth", "Teeth whitening", { it.teeth }, { s, v -> s.copy(teeth = v) }),
    SLIM("Slim", "Slimmer face (shape change)", { it.slimFace }, { s, v -> s.copy(slimFace = v) }),
    BIG_EYES("Big eyes", "Larger eyes (shape change)", { it.enlargeEyes }, { s, v -> s.copy(enlargeEyes = v) }),
}
