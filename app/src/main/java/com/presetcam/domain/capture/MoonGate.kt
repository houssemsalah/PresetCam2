package com.presetcam.domain.capture

import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.PresetCaveats

/**
 * The Moon preset's fixed exposure (ISO 50, 1/640 s) is right for the sunlit moon and for nothing
 * darker: pointed at a room or a moonless sky it saved a black photo (1.23.24 run, PRE-SHOT-44: mean
 * luma 1.6 of 255, 54% crushed). Samsung's moon mode only engages when it sees the moon; otherwise
 * the shot is a normal photo. This gate does the same from the viewfinder.
 *
 * While the sunlit exposure is on, the viewfinder shows only what is as bright as a sunlit surface.
 * If nothing is ([MoonView.Seen.NOTHING_LIT]), or what is lit is only a light source (a lamp's core
 * clips at the moon's exposure; the moon's craters are designed not to), the gate turns the preset
 * to auto exposure. In auto exposure a small bright disc on a dark field turns the sunlit exposure
 * back on. Daylight stays on the sunlit exposure, which is correct for it.
 */
object MoonView {
    /** The viewfinder sample's width; the height follows the frame's aspect. */
    const val SAMPLE_WIDTH: Int = 160

    /** Display luma (0..1) above which a pixel reads as sunlit under the moon's exposure. */
    const val LIT: Float = 0.12f

    /** A lit blob needs this many pixels (a thin crescent at 10x covers 8 or more). */
    const val MIN_BLOB_PIXELS: Int = 3

    /** Luma that counts as clipped. */
    const val CLIP: Float = 0.97f

    /** A lit area whose pixels are at least this share clipped is a light source, not the sunlit moon. */
    const val LIGHT_SOURCE_CLIPPED: Float = 0.9f

    /** A light source is small: above this share of the frame, lit pixels are a bright scene. */
    const val LIGHT_SOURCE_MAX_SHARE: Float = 0.02f

    /** In auto exposure the field around the moon is dark: the frame's median stays below this. */
    const val DARK_FIELD_MEDIAN: Float = 0.3f

    /** A disc is brighter than this, and at least [DISC_OVER_MEDIAN] times the median. */
    const val DISC_MIN: Float = 0.6f
    const val DISC_OVER_MEDIAN: Float = 4f

    /** Most of the frame a moon may fill (about 30x on the S25's 5x lens). */
    const val DISC_MAX_SHARE: Float = 0.15f

    enum class Seen {
        /** Sunlit exposure: something is as bright as a sunlit surface (the moon, daylight). */
        LIT,
        /** Sunlit exposure: nothing in view is that bright, so the photo would be black. */
        NOTHING_LIT,
        /** Sunlit exposure: only a small clipped light (a lamp, a street light). */
        LIGHT_ONLY,
        /** Auto exposure: a small bright disc on a dark field. */
        MOON,
        /** Auto exposure: no such disc. */
        NO_MOON,
    }

    /** What the viewfinder [luma] ([width] x [height], 0..1) shows while the sunlit exposure is on. */
    fun underSunlit(luma: FloatArray, width: Int, height: Int): Seen {
        val lit = BooleanArray(luma.size) { luma[it] > LIT }
        val largest = largestBlob(lit, width, height)
        if (largest < MIN_BLOB_PIXELS) return Seen.NOTHING_LIT
        var litCount = 0
        var clipped = 0
        for (i in luma.indices) if (lit[i]) {
            litCount++
            if (luma[i] >= CLIP) clipped++
        }
        val share = litCount.toFloat() / luma.size
        return if (share <= LIGHT_SOURCE_MAX_SHARE && clipped >= LIGHT_SOURCE_CLIPPED * litCount) Seen.LIGHT_ONLY else Seen.LIT
    }

    /** What the viewfinder [luma] shows while the preset is in auto exposure. */
    fun underAuto(luma: FloatArray, width: Int, height: Int): Seen {
        val median = median(luma)
        if (median >= DARK_FIELD_MEDIAN) return Seen.NO_MOON
        val threshold = maxOf(DISC_MIN, DISC_OVER_MEDIAN * median)
        val bright = BooleanArray(luma.size) { luma[it] > threshold }
        val largest = largestBlob(bright, width, height)
        return if (largest >= MIN_BLOB_PIXELS && largest <= DISC_MAX_SHARE * luma.size) Seen.MOON else Seen.NO_MOON
    }

    /** Pixels in the largest 8-connected blob of [mask]. */
    internal fun largestBlob(mask: BooleanArray, width: Int, height: Int): Int {
        val seen = BooleanArray(mask.size)
        val queue = IntArray(mask.size)
        var best = 0
        for (start in mask.indices) {
            if (!mask[start] || seen[start]) continue
            var head = 0
            var tail = 0
            queue[tail++] = start
            seen[start] = true
            while (head < tail) {
                val p = queue[head++]
                val x = p % width
                val y = p / width
                for (dy in -1..1) for (dx in -1..1) {
                    val nx = x + dx
                    val ny = y + dy
                    if (nx < 0 || ny < 0 || nx >= width || ny >= height) continue
                    val q = ny * width + nx
                    if (mask[q] && !seen[q]) {
                        seen[q] = true
                        queue[tail++] = q
                    }
                }
            }
            if (tail > best) best = tail
        }
        return best
    }

    private fun median(values: FloatArray): Float {
        if (values.isEmpty()) return 0f
        val copy = values.copyOf()
        copy.sort()
        return copy[copy.size / 2]
    }
}

/**
 * Holds the Moon preset's exposure choice steady. [sunlit] true keeps the preset's fixed sunlit
 * exposure; false runs auto exposure. Votes in a row decide, so one odd frame (a passing cloud, a
 * bird) does not flip the exposure; the first sample after [reset] decides at once, so a shutter
 * press right after picking Moon in a room is already a normal photo.
 *
 * A lamp reads as a moon in auto exposure and as a light source in the sunlit one. Each time that
 * happens the gate asks for twice as many moon samples before it tries the sunlit exposure again
 * (up to [MAX_MOON_VOTES], about 10 s), so it does not pump; it starts over once no disc is seen.
 */
class MoonGate {
    var sunlit: Boolean = true
        private set
    private var samples = 0
    private var offVotes = 0
    private var onVotes = 0
    private var bounces = 0
    private var noDisc = 0

    /** Starts again on the sunlit exposure (Moon picked again, or a new session). */
    fun reset() {
        sunlit = true
        samples = 0
        offVotes = 0
        onVotes = 0
        bounces = 0
        noDisc = 0
    }

    /** Moon samples in a row needed to turn the sunlit exposure back on. */
    val moonVotesNeeded: Int
        get() = minOf(MOON_VOTES shl bounces, MAX_MOON_VOTES)

    /** Feeds one viewfinder reading; returns the new [sunlit] when it changed, else null. */
    fun update(seen: MoonView.Seen): Boolean? {
        val first = samples++ == 0
        if (sunlit) {
            when (seen) {
                MoonView.Seen.LIT -> offVotes = 0
                MoonView.Seen.NOTHING_LIT, MoonView.Seen.LIGHT_ONLY -> {
                    if (first || ++offVotes >= OFF_VOTES) {
                        if (seen == MoonView.Seen.LIGHT_ONLY && !first) bounces++
                        offVotes = 0
                        onVotes = 0
                        noDisc = 0
                        sunlit = false
                        return false
                    }
                }
                MoonView.Seen.MOON, MoonView.Seen.NO_MOON -> Unit
            }
        } else {
            when (seen) {
                MoonView.Seen.MOON -> {
                    noDisc = 0
                    if (++onVotes >= moonVotesNeeded) {
                        onVotes = 0
                        offVotes = 0
                        sunlit = true
                        return true
                    }
                }
                MoonView.Seen.NO_MOON -> {
                    onVotes = 0
                    if (++noDisc >= OFF_VOTES) bounces = 0
                }
                MoonView.Seen.LIT, MoonView.Seen.NOTHING_LIT, MoonView.Seen.LIGHT_ONLY -> Unit
            }
        }
        return null
    }

    companion object {
        const val OFF_VOTES: Int = 2
        const val MOON_VOTES: Int = 2
        const val MAX_MOON_VOTES: Int = 30

        /** Whether [preset] is the Moon preset in photo mode, which the gate looks after. */
        fun watches(preset: CameraPreset): Boolean = preset.id == PresetCaveats.MOON_ID && preset.mode == CaptureMode.PHOTO

        /** [preset] as the gate wants it: the Moon preset in auto exposure while [sunlit] is false. */
        fun applyTo(preset: CameraPreset, sunlit: Boolean): CameraPreset =
            if (sunlit || !watches(preset)) preset else preset.copy(exposure = preset.exposure.copy(iso = null, shutterNanos = null))

        const val AUTO_MESSAGE: String = "No moon in view: normal exposure"
        const val SUNLIT_MESSAGE: String = "Moon in view: exposure set for the moon"
    }
}
