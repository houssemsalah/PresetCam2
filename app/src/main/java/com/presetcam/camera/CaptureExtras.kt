package com.presetcam.camera

import android.content.Context
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.ExtensionKind
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.settings.AssistantSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Panorama, motion photos and the palm and voice shutter: everything that works from the
 * viewfinder frame stream ([FrameHub]) next to the normal photo path. One instance for the app.
 */
class CaptureExtras(context: Context, engine: CameraEngine, diagnostics: DiagnosticsLog) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val appContext = context.applicationContext

    val panorama = PanoramaCapture(appContext, engine.frameHub, diagnostics, scope)
    val motion = MotionPhotoRecorder(appContext, engine.frameHub, diagnostics)
    val gestures = GestureShutter(appContext, engine.frameHub, diagnostics)

    companion object {
        /**
         * The frame stream a session needs: full-size frames for a panorama, smaller ones for motion
         * photos and the palm shutter. Vendor extension modes (Night, Portrait) can't add a stream.
         */
        fun frameTapFor(mode: ShootingMode, extension: ExtensionKind, assistant: AssistantSettings, facing: LensFacing): FrameTap? {
            if (mode.isVideo || extension != ExtensionKind.NONE) return null
            if (mode == ShootingMode.PANORAMA) return if (facing == LensFacing.BACK) FrameTap.PANORAMA else null
            return if (assistant.motionPhoto || assistant.palmShutter) FrameTap.MOTION else null
        }
    }
}
