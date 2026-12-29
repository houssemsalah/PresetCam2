package com.presetcam.processing

import com.presetcam.domain.retouch.Pt
import com.presetcam.domain.retouch.SkinField
import java.nio.ByteBuffer

/**
 * The face the viewfinder's face tools follow, in the output's own space: x scaled by [aspect]
 * (width / height) so distances are the same across and down, y from the bottom as in GL.
 * [on] fades from 1 to 0 when the face is lost, so the effect never jumps off. [skin] is Tone's
 * skin field while Tone is on and the face's outline has been measured; without it the shader
 * estimates the skin per pixel.
 */
data class LiveFace(val on: Float, val aspect: Float, val eyeL: Pt, val eyeR: Pt, val mouth: Pt, val skin: LiveSkin? = null)

/**
 * A measured, smoothed [SkinField] and its texels ([SkinField.pack]) ready to upload. A new
 * object for every measurement: the viewfinder uploads when the object changes.
 */
class LiveSkin(val field: SkinField, val texels: ByteBuffer)
