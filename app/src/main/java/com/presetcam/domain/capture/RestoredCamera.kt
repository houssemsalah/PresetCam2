package com.presetcam.domain.capture

import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CameraPreset

/**
 * Which camera the app opens on after a restart (R-074). The last preset is restored, so the camera
 * it was made for opens with it: a selfie preset reopens on the front camera, as Samsung and iPhone
 * reopen on the camera last used. Without a front camera the preset cannot run, and the app starts
 * on the default preset instead.
 */
object RestoredCamera {
    enum class Choice { BACK, FRONT, DEFAULT_PRESET }

    fun choose(restored: CameraPreset, hasFront: Boolean): Choice = when {
        restored.facing != CameraFacing.FRONT -> Choice.BACK
        hasFront -> Choice.FRONT
        else -> Choice.DEFAULT_PRESET
    }
}
