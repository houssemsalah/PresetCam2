package com.presetcam.domain.video

/**
 * Exposure monitoring maths on small ARGB viewfinder samples: zebras, false colour, waveform and
 * RGB parade. Values are display-referred: the viewfinder's 8-bit full-range luma on a 0-100 IRE
 * scale (0 = black, 100 = white), which is what a pro monitor shows on a Rec.709 feed.
 */
object ExposureScopes {
    private const val LUMA_R: Int = 2126
    private const val LUMA_G: Int = 7152
    private const val LUMA_B: Int = 722
    private const val LUMA_SCALE: Int = 10000

    /** Rec.709 luma of one ARGB pixel, 0..255. */
    fun luma(argb: Int): Int {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return (LUMA_R * r + LUMA_G * g + LUMA_B * b) / LUMA_SCALE
    }

    /** 0..255 code value to IRE (0..100). */
    fun ire(code: Int): Float = code * 100f / 255f

    /** Lowest 8-bit code at or above [ire] IRE. */
    fun codeForIre(ire: Int): Int = ((ire.coerceIn(0, 100) * 255 + 99) / 100).coerceIn(0, 255)

    /**
     * Zebra mask: 2 where luma is at or above [highIre], 1 where it is at or above [lowIre] (when
     * [lowIre] > 0) and below [highIre], else 0. Clipped highlights also count when [highIre] is
     * 100: any channel at 255 is clipping even if luma is lower (a saturated red sky).
     */
    fun zebraMask(pixels: IntArray, highIre: Int, lowIre: Int = 0): ByteArray {
        val high = codeForIre(highIre)
        val low = if (lowIre > 0) codeForIre(lowIre) else Int.MAX_VALUE
        val anyChannelClip = highIre >= 100
        val out = ByteArray(pixels.size)
        for (i in pixels.indices) {
            val p = pixels[i]
            val y = luma(p)
            val clipped = anyChannelClip && (((p shr 16) and 0xFF) == 255 || ((p shr 8) and 0xFF) == 255 || (p and 0xFF) == 255)
            out[i] = when {
                y >= high || clipped -> 2
                y >= low -> 1
                else -> 0
            }
        }
        return out
    }

    /** Share of pixels at or above [ire]. */
    fun shareAbove(pixels: IntArray, ire: Int): Float {
        if (pixels.isEmpty()) return 0f
        val code = codeForIre(ire)
        var n = 0
        for (p in pixels) if (luma(p) >= code) n++
        return n.toFloat() / pixels.size
    }

    /**
     * False colour bands, in IRE, close to ARRI's and Blackmagic's scales: purple crushed blacks,
     * blue deep shadows, green middle grey (18% card around 41 IRE on Rec.709), pink one stop over
     * grey (light skin), yellow near clipping, red clipped. Everything else is shown in grey so the
     * coloured bands stand out.
     */
    enum class Band(val label: String, val fromIre: Float, val toIre: Float, val argb: Int) {
        CRUSHED("Black clip", 0f, 2.5f, 0xFF7A1FA2.toInt()),
        SHADOW("Deep shadow", 2.5f, 10f, 0xFF1E5BFF.toInt()),
        MIDDLE_GREY("Middle grey", 38f, 46f, 0xFF2EC24A.toInt()),
        SKIN("Skin, +1 stop", 52f, 62f, 0xFFFF7FBF.toInt()),
        NEAR_CLIP("Near clip", 92f, 98.5f, 0xFFFFE01A.toInt()),
        CLIPPED("Clipped", 98.5f, 100.1f, 0xFFFF2020.toInt()),
    }

    private val bandByCode: IntArray = IntArray(256) { code ->
        val ire = ire(code)
        val band = Band.entries.firstOrNull { ire >= it.fromIre && ire < it.toIre }
        if (band != null) {
            band.argb
        } else {
            // Grey ramp, slightly compressed so it never looks like a band colour.
            val g = (40 + code * 175 / 255).coerceIn(0, 255)
            (0xFF shl 24) or (g shl 16) or (g shl 8) or g
        }
    }

    /** False colour of one pixel. */
    fun falseColour(argb: Int): Int = bandByCode[luma(argb)]

    /** False colour image of [pixels]. */
    fun falseColour(pixels: IntArray): IntArray = IntArray(pixels.size) { bandByCode[luma(pixels[it])] }

    /** Which band a code value falls in, or null for the grey ramp. */
    fun bandOf(code: Int): Band? {
        val ire = ire(code)
        return Band.entries.firstOrNull { ire >= it.fromIre && ire < it.toIre }
    }

    /**
     * Waveform: for each of [columns] vertical slices of the [width] x [height] image, how many
     * samples fall in each of [levels] luma levels (row 0 = black). Returns counts as
     * columns * levels, column-major (index = column * levels + level).
     */
    fun waveform(pixels: IntArray, width: Int, height: Int, columns: Int, levels: Int = DEFAULT_LEVELS): IntArray {
        require(width > 0 && height > 0 && columns > 0 && levels > 1)
        val out = IntArray(columns * levels)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val column = x * columns / width
                val level = luma(pixels[row + x]) * (levels - 1) / 255
                out[column * levels + level]++
            }
        }
        return out
    }

    /**
     * RGB parade: three waveforms side by side (red, green, blue), each [columns] wide, so the
     * result is 3 * columns * levels, with red columns first.
     */
    fun parade(pixels: IntArray, width: Int, height: Int, columns: Int, levels: Int = DEFAULT_LEVELS): IntArray {
        require(width > 0 && height > 0 && columns > 0 && levels > 1)
        val out = IntArray(3 * columns * levels)
        val greenBase = columns * levels
        val blueBase = 2 * columns * levels
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val p = pixels[row + x]
                val column = x * columns / width
                val base = column * levels
                out[base + ((p shr 16) and 0xFF) * (levels - 1) / 255]++
                out[greenBase + base + ((p shr 8) and 0xFF) * (levels - 1) / 255]++
                out[blueBase + base + (p and 0xFF) * (levels - 1) / 255]++
            }
        }
        return out
    }

    /**
     * Turns scope counts into 0..255 trace brightness with a log-like curve, so a few samples
     * are still visible next to dense areas (how hardware scopes draw their trace).
     */
    fun traceIntensity(counts: IntArray, samplesPerColumn: Int): IntArray {
        if (counts.isEmpty()) return IntArray(0)
        val scale = 255.0 / Math.log1p(samplesPerColumn.coerceAtLeast(1) / 8.0)
        return IntArray(counts.size) { i ->
            val c = counts[i]
            if (c == 0) 0 else (40 + Math.log1p(c.toDouble()) * scale).toInt().coerceIn(0, 255)
        }
    }

    const val DEFAULT_LEVELS: Int = 101
}
