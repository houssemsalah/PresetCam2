package com.presetcam.domain.quality

/**
 * Maps a box found in the upright view of a photo back to the photo's stored pixels. A JPEG is
 * stored as the sensor read it and EXIF says how far to turn it clockwise ([rotation]: 0, 90, 180
 * or 270) to stand it up; face detection runs on the upright view, the finishing pass on the stored
 * pixels. [width] and [height] are the stored size. A mirror flag in EXIF needs no handling here:
 * detection sees the same mirrored pixels it will be mapped back onto.
 */
object UprightBox {
    /** Null when the box falls outside the photo. */
    fun toStored(upright: Region, rotation: Int, width: Int, height: Int): Region? {
        val r = when (((rotation % 360) + 360) % 360) {
            90 -> Region(upright.y0, height - upright.x1, upright.y1, height - upright.x0)
            180 -> Region(width - upright.x1, height - upright.y1, width - upright.x0, height - upright.y0)
            270 -> Region(width - upright.y1, upright.x0, width - upright.y0, upright.x1)
            else -> upright
        }
        val x0 = r.x0.coerceIn(0, width)
        val y0 = r.y0.coerceIn(0, height)
        val x1 = r.x1.coerceIn(0, width)
        val y1 = r.y1.coerceIn(0, height)
        return if (x1 > x0 && y1 > y0) Region(x0, y0, x1, y1) else null
    }

    /** Stored size seen upright. */
    fun uprightSize(rotation: Int, width: Int, height: Int): Pair<Int, Int> {
        val r = ((rotation % 360) + 360) % 360
        return if (r == 90 || r == 270) height to width else width to height
    }
}
