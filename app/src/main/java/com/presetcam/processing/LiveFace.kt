package com.presetcam.processing

import com.presetcam.domain.retouch.Pt

/**
 * The face the viewfinder's face tools follow, in the output's own space: x scaled by [aspect]
 * (width / height) so distances are the same across and down, y from the bottom as in GL.
 * [on] fades from 1 to 0 when the face is lost, so the effect never jumps off.
 */
data class LiveFace(val on: Float, val aspect: Float, val eyeL: Pt, val eyeR: Pt, val mouth: Pt)
