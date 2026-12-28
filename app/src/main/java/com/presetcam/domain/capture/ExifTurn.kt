package com.presetcam.domain.capture

/**
 * How each EXIF orientation (1 to 8) stands a stored image up: turn it clockwise by [Step.degrees],
 * then mirror it left to right when [Step.flip] is set. One table for the saved photos (Upright)
 * and the self-test's report copies, checked pixel by pixel against the EXIF definitions in
 * ExifTurnTest, so a sideways or mirrored copy shows up in a test and not in his report.
 */
object ExifTurn {
    data class Step(val degrees: Int, val flip: Boolean)

    const val NORMAL = 1
    const val FLIP_HORIZONTAL = 2
    const val ROTATE_180 = 3
    const val FLIP_VERTICAL = 4
    const val TRANSPOSE = 5
    const val ROTATE_90 = 6
    const val TRANSVERSE = 7
    const val ROTATE_270 = 8

    fun step(orientation: Int): Step = when (orientation) {
        FLIP_HORIZONTAL -> Step(0, true)
        ROTATE_180 -> Step(180, false)
        FLIP_VERTICAL -> Step(180, true)
        TRANSPOSE -> Step(90, true)
        ROTATE_90 -> Step(90, false)
        TRANSVERSE -> Step(270, true)
        ROTATE_270 -> Step(270, false)
        else -> Step(0, false)
    }

    /** True when standing it up swaps width and height. */
    fun isSideways(orientation: Int): Boolean = step(orientation).degrees % 180 != 0

    /** The upright size of a [width] x [height] stored image. */
    fun uprightSize(orientation: Int, width: Int, height: Int): Pair<Int, Int> =
        if (isSideways(orientation)) height to width else width to height

    /** [pixels] (row by row, [width] wide) stood upright, as the Matrix in Upright does it. */
    fun turn(pixels: IntArray, width: Int, height: Int, orientation: Int): IntArray {
        val s = step(orientation)
        val (w, h) = uprightSize(orientation, width, height)
        val out = IntArray(pixels.size)
        for (y in 0 until height) for (x in 0 until width) {
            var nx: Int
            val ny: Int
            when (s.degrees) {
                90 -> { nx = height - 1 - y; ny = x }
                180 -> { nx = width - 1 - x; ny = height - 1 - y }
                270 -> { nx = y; ny = width - 1 - x }
                else -> { nx = x; ny = y }
            }
            if (s.flip) nx = w - 1 - nx
            out[ny * w + nx] = pixels[y * width + x]
        }
        check(w * h == out.size)
        return out
    }
}
