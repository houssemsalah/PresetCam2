package com.presetcam.domain.video

/** Frame lines for cinema and social framing, drawn over the video viewfinder. */
enum class FrameLines(val label: String, val ratio: Float) {
    OFF("Off", 0f),
    SCOPE("2.39:1", 2.39f),
    FLAT("1.85:1", 1.85f),
    UNIVISIUM("2:1", 2.0f),
    ACADEMY("4:3", 4f / 3f),
    SQUARE("1:1", 1f),
    VERTICAL("9:16", 9f / 16f),
    ;

    /**
     * The visible rectangle inside a [width] x [height] viewfinder, as (left, top, right, bottom)
     * in viewfinder pixels. [ratio] is the frame's width over height as the scene is seen.
     * [sideways] is true when the phone is held on its side while the screen stays upright (the
     * camera screen is locked to portrait), so the scene's width runs along the screen's height.
     */
    fun rect(width: Float, height: Float, sideways: Boolean): FloatArray {
        if (this == OFF || width <= 0f || height <= 0f) return floatArrayOf(0f, 0f, width, height)
        // Work in scene coordinates, then turn the result back onto the screen.
        val sceneW = if (sideways) height else width
        val sceneH = if (sideways) width else height
        val sceneRatio = sceneW / sceneH
        val fw: Float
        val fh: Float
        if (ratio > sceneRatio) {
            fw = sceneW
            fh = sceneW / ratio
        } else {
            fh = sceneH
            fw = sceneH * ratio
        }
        val screenW = if (sideways) fh else fw
        val screenH = if (sideways) fw else fh
        val left = (width - screenW) / 2f
        val top = (height - screenH) / 2f
        return floatArrayOf(left, top, left + screenW, top + screenH)
    }
}
