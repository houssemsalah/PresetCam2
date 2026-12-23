package com.presetcam.ui.halo

import com.presetcam.domain.CameraPreset
import com.presetcam.domain.ShootingMode

/** Which modes show the preset ring, and which presets it holds. */
internal object HaloRing {
    /** These have their own controls around the shutter, or choose the preset themselves. */
    private val WITHOUT_RING = setOf(ShootingMode.PRO, ShootingMode.PRO_VIDEO, ShootingMode.PANORAMA, ShootingMode.AUTO)

    /**
     * The mode the screen is laid out for. A preset that fixes one value (Kids & pets holds a fast
     * shutter, Landscape its focus) runs in Pro, but someone who turned the ring to it asked for the
     * preset, not for the dials: those come up only when Pro was chosen ([proChosen]).
     */
    fun screenMode(mode: ShootingMode, proChosen: Boolean): ShootingMode = when {
        proChosen -> mode
        mode == ShootingMode.PRO -> ShootingMode.PHOTO
        mode == ShootingMode.PRO_VIDEO -> ShootingMode.VIDEO
        else -> mode
    }

    fun shows(screenMode: ShootingMode): Boolean = screenMode !in WITHOUT_RING

    /** Portrait and Beauty, chosen by name, put skin and blur beside the shutter instead of the ring. */
    fun showsKnobs(screenMode: ShootingMode, chosen: ShootingMode?): Boolean =
        screenMode == chosen && (screenMode == ShootingMode.PORTRAIT || screenMode == ShootingMode.BEAUTY)

    /** The picture inside the shutter where it is the mode's own, or null where the preset's shows. */
    fun glyph(screenMode: ShootingMode, gathering: Boolean, knobs: Boolean): Duo? = when {
        gathering -> Duo.MoonStars
        screenMode.isPro -> Duo.Aperture
        knobs -> Duo.UserFocus
        screenMode == ShootingMode.AUTO -> Duo.MagicWand
        else -> null
    }

    /** The presets of [shelf] a turn of the ring may land on: those that keep the ring on screen, and the one in use. */
    fun presets(shelf: List<CameraPreset>, selectedId: String?): List<CameraPreset> =
        shelf.filter { it.id == selectedId || shows(screenMode(ShootingMode.of(it), proChosen = false)) }
}
