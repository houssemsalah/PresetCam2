package com.presetcam.domain.develop

import com.presetcam.domain.edit.ColorMath
import com.presetcam.domain.image.Plane
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The start-up check that the GPU develops a photo the same way as the Kotlin reference. It
 * uses a small synthetic image with gradients, fine detail, noise, skin and saturated colour,
 * and settings that move almost every slider, so a driver bug in any part shows up.
 */
object DevelopSelfCheck {
    private const val GUARD_W = 40
    private const val GUARD_H = 30
    private const val CHECK_VEIL_SLOPE = 0.05f
    private const val CHECK_NOISE = 0.004f
    private const val CHECK_PEAK = 1.1f
    private val CHECK_AIR = floatArrayOf(0.9f, 0.6f, 0.4f)

    const val WIDTH: Int = 96
    const val HEIGHT: Int = 72

    /**
     * The photo is treated as a 4000 px one, so the detail kernels are their real size. Its
     * vignette frames a tilted crop right of centre, so the GPU's post-crop vignette (R-030) is
     * checked off the photo's own centre and axes.
     */
    val frame: DevelopFrame = DevelopFrame(
        WIDTH / 4000f, 4000f, 3000f,
        VignetteWindow(cx = 2200f, cy = 1400f, ux = 1400f, uy = 120f, vx = -90f, vy = 1100f),
    )

    fun pixels(): IntArray = IntArray(WIDTH * HEIGHT) { i ->
        val x = i % WIDTH
        val y = i / WIDTH
        val fx = x / (WIDTH - 1f)
        val fy = y / (HEIGHT - 1f)
        val noise = (hash(x, y) * 0.04f)
        val rgb = when {
            // Skin patch.
            x in 8..30 && y in 8..30 -> floatArrayOf(0.62f, 0.38f, 0.27f)
            // Fine stripes for sharpening and texture.
            x in 40..70 && y in 6..28 -> {
                val s = if ((x / 2) % 2 == 0) 0.75f else 0.25f
                floatArrayOf(s, s * 0.9f, s * 0.8f)
            }
            // Saturated colour wheel band.
            y in 36..50 -> {
                val h = fx * 6f
                floatArrayOf(wave(h), wave(h + 2f), wave(h + 4f))
            }
            // Bright sky with a soft highlight.
            y < 6 -> floatArrayOf(0.9f, 0.95f, 1f)
            // Dark shadow ramp.
            else -> floatArrayOf(fx * 0.3f, fy * 0.2f, 0.05f + 0.1f * sin(fx * 9f).coerceAtLeast(0f))
        }
        fun enc(v: Float) = ((v + noise).coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        (0xFF shl 24) or (enc(rgb[0]) shl 16) or (enc(rgb[1]) shl 8) or enc(rgb[2])
    }

    /** Every slider the check moves, with its value. */
    val moves: List<Pair<DevelopParam, Float>> = listOf(
        DevelopParam.TEMPERATURE to 18f,
        DevelopParam.TINT to -9f,
        DevelopParam.EXPOSURE to 0.4f,
        DevelopParam.CONTRAST to 22f,
        DevelopParam.HIGHLIGHTS to -55f,
        DevelopParam.SHADOWS to 40f,
        DevelopParam.WHITES to 15f,
        DevelopParam.BLACKS to -20f,
        DevelopParam.TEXTURE to 30f,
        DevelopParam.CLARITY to 25f,
        DevelopParam.DEHAZE to 20f,
        DevelopParam.VIBRANCE to 30f,
        DevelopParam.SATURATION to 15f,
        DevelopParam.SHARPENING to 60f,
        DevelopParam.SHARPEN_MASKING to 20f,
        DevelopParam.NOISE_REDUCTION to 30f,
        DevelopParam.COLOR_NOISE to 40f,
        DevelopParam.VIGNETTE to -30f,
        DevelopParam.VIGNETTE_HIGHLIGHTS to 40f,
        DevelopParam.GRAIN to 20f,
        DevelopParam.CURVE_DARKS to 25f,
        DevelopParam.CURVE_HIGHLIGHTS to -20f,
    )

    /** Settings that touch every stage of the kernel at once. */
    val settings: DevelopSettings = moves.fold(DevelopSettings()) { s, (p, v) -> s.with(p, v) }
        .with(PointCurves.NONE.with(CurveChannel.RED, listOf(CurvePoint(0f, 0.03f), CurvePoint(0.5f, 0.54f), CurvePoint(1f, 1f))))
        .with(Profile.LANDSCAPE)

    /**
     * Further start-up cases for the stages [settings] leaves alone (R-036): colour grading with
     * the split curve and the shape sliders, and black and white with its mix. A driver that gets
     * one of these wrong would otherwise pass the check and spoil every photo using them.
     */
    val extraCases: List<Pair<String, DevelopSettings>> = listOf(
        "grading" to DevelopSettings().with(
            mapOf(
                DevelopParam.CURVE_LIGHTS to 20f,
                DevelopParam.CURVE_SHADOWS to -15f,
                DevelopParam.CURVE_SPLIT_SHADOWS to 30f,
                DevelopParam.CURVE_SPLIT_MIDTONES to 45f,
                DevelopParam.CURVE_SPLIT_HIGHLIGHTS to 70f,
                DevelopParam.GRADE_SHADOW_HUE to 210f,
                DevelopParam.GRADE_SHADOW_SAT to 30f,
                DevelopParam.GRADE_SHADOW_LUM to -10f,
                DevelopParam.GRADE_MID_HUE to 35f,
                DevelopParam.GRADE_MID_SAT to 15f,
                DevelopParam.GRADE_MID_LUM to 5f,
                DevelopParam.GRADE_HIGH_HUE to 50f,
                DevelopParam.GRADE_HIGH_SAT to 25f,
                DevelopParam.GRADE_HIGH_LUM to 10f,
                DevelopParam.GRADE_GLOBAL_HUE to 300f,
                DevelopParam.GRADE_GLOBAL_SAT to 10f,
                DevelopParam.GRADE_GLOBAL_LUM to -5f,
                DevelopParam.GRADE_BLENDING to 70f,
                DevelopParam.GRADE_BALANCE to -20f,
                DevelopParam.VIGNETTE to -40f,
                DevelopParam.VIGNETTE_MIDPOINT to 30f,
                DevelopParam.VIGNETTE_FEATHER to 80f,
                DevelopParam.VIGNETTE_ROUNDNESS to 40f,
                DevelopParam.GRAIN to 30f,
                DevelopParam.GRAIN_SIZE to 60f,
                DevelopParam.GRAIN_ROUGHNESS to 80f,
                DevelopParam.SHARPENING to 50f,
                DevelopParam.SHARPEN_RADIUS to 2f,
                DevelopParam.SHARPEN_DETAIL to 60f,
                DevelopParam.NOISE_REDUCTION to 30f,
                DevelopParam.NOISE_DETAIL to 20f,
                DevelopParam.COLOR_NOISE to 40f,
                DevelopParam.COLOR_NOISE_DETAIL to 80f,
            ),
        ).with(Profile.LANDSCAPE).with(DevelopParam.PROFILE_AMOUNT, 150f),
        "blackAndWhite" to DevelopSettings().with(
            mapOf(
                DevelopParam.BW to 1f,
                DevelopParam.BW_RED to 30f,
                DevelopParam.BW_ORANGE to 20f,
                DevelopParam.BW_YELLOW to -10f,
                DevelopParam.BW_GREEN to -30f,
                DevelopParam.BW_AQUA to 15f,
                DevelopParam.BW_BLUE to -40f,
                DevelopParam.BW_PURPLE to 10f,
                DevelopParam.BW_MAGENTA to 25f,
                DevelopParam.CONTRAST to 20f,
            ),
        ),
        // The mixers at their ends, where light colours meet white (Dec 25: Yellow luminance +100
        // went black on the phone's GPU while the reference stayed light).
        "mixerEnds" to DevelopSettings().with(
            mapOf(
                DevelopParam.MIX_YELLOW_LUM to 100f,
                DevelopParam.MIX_GREEN_LUM to 100f,
                DevelopParam.MIX_AQUA_LUM to 100f,
                DevelopParam.MIX_BLUE_LUM to -100f,
                DevelopParam.MIX_RED_SAT to 100f,
                DevelopParam.MIX_ORANGE_HUE to -100f,
                DevelopParam.MIX_PURPLE_SAT to -100f,
            ),
        ),
        "blackAndWhiteEnds" to DevelopSettings().with(
            mapOf(
                DevelopParam.BW to 1f,
                DevelopParam.BW_YELLOW to 100f,
                DevelopParam.BW_GREEN to 100f,
                DevelopParam.BW_RED to -100f,
                DevelopParam.BW_BLUE to -100f,
            ),
        ),
        // The brightness curve stage at its ends, with a channel curve and a profile curve around it
        // (Dec 25: Lights and Darks moved hues; they now run on brightness with the colour kept).
        "curveStages" to DevelopSettings().with(
            mapOf(
                DevelopParam.CURVE_HIGHLIGHTS to 100f,
                DevelopParam.CURVE_LIGHTS to 100f,
                DevelopParam.CURVE_DARKS to -100f,
                DevelopParam.CURVE_SHADOWS to 60f,
            ),
        ).with(
            PointCurves.NONE
                .with(CurveChannel.MASTER, listOf(CurvePoint(0.25f, 0.2f), CurvePoint(0.7f, 0.85f)))
                .with(CurveChannel.BLUE, listOf(CurvePoint(0.5f, 0.56f))),
        ).with(Profile.LANDSCAPE),
        // Texture's band (a fine blur and its own blur, both on the GPU's blur passes) at both
        // ends, with sharpening sharing those passes (Dec 25: Texture +100 doubled the noise).
        "textureUp" to DevelopSettings().with(mapOf(DevelopParam.TEXTURE to 100f, DevelopParam.SHARPENING to 80f)),
        "textureDown" to DevelopSettings().with(mapOf(DevelopParam.TEXTURE to -100f, DevelopParam.NOISE_REDUCTION to 40f)),
        // Dehaze both ends: the haze floor and local veil, and the perceptual veil (Dec 25 review).
        "dehazeUp" to DevelopSettings().with(mapOf(DevelopParam.DEHAZE to 100f)),
        "dehazeDown" to DevelopSettings().with(mapOf(DevelopParam.DEHAZE to -100f)),
        // Dehaze through white balance and exposure: the neighbourhood's colour (passes 3c, 3d)
        // goes through them as the pixel does, and its colour-noise cap reads both (1.23.28).
        "dehazeWarm" to DevelopSettings().with(mapOf(DevelopParam.DEHAZE to 100f, DevelopParam.TEMPERATURE to 30f, DevelopParam.EXPOSURE to 0.5f)),
        // The highlight roll-off (DevelopKernel.rollOff and its GLSL mirror) and Highlights + top.
        "exposureRollOff" to DevelopSettings().with(mapOf(DevelopParam.EXPOSURE to 2.5f)),
        "highlightsUp" to DevelopSettings().with(mapOf(DevelopParam.HIGHLIGHTS to 100f, DevelopParam.WHITES to 40f)),
        "gradeEnds" to DevelopSettings().with(
            mapOf(
                DevelopParam.GRADE_SHADOW_HUE to 200f, DevelopParam.GRADE_SHADOW_SAT to 100f,
                DevelopParam.GRADE_HIGH_HUE to 40f, DevelopParam.GRADE_HIGH_SAT to 100f,
            ),
        ),
        // A film preset's Calibration, folded into the white balance matrix (R-054).
        "calibration" to DevelopSettings().with(
            mapOf(
                DevelopParam.TEMPERATURE to 10f,
                DevelopParam.CAL_RED_HUE to 25f,
                DevelopParam.CAL_RED_SAT to -20f,
                DevelopParam.CAL_GREEN_HUE to -30f,
                DevelopParam.CAL_GREEN_SAT to 15f,
                DevelopParam.CAL_BLUE_HUE to -40f,
                DevelopParam.CAL_BLUE_SAT to 30f,
            ),
        ),
    )

    /**
     * Pass 0 ([Deblock], 1.23.28): a hazy sky made of 8×8 blocks a level or two apart at grid
     * phase (3, 5), over a band of fine stripes it must leave alone, developed at full size with
     * Dehaze +100. Checks the GPU's DEBLOCK_H and DEBLOCK_V passes against [Deblock.apply],
     * including a grid whose phase is not 0 and the region's edges, where neither touches a pixel.
     */
    val deblockFrame: DevelopFrame = DevelopFrame(1f, WIDTH.toFloat(), HEIGHT.toFloat(), blocks = BlockGrid(3, 5))

    val deblockSettings: DevelopSettings = DevelopSettings().with(DevelopParam.DEHAZE, 100f)

    fun deblockPixels(): IntArray = IntArray(WIDTH * HEIGHT) { i ->
        val x = i % WIDTH
        val y = i / WIDTH
        val fy = y / (HEIGHT - 1f)
        val block = (hash(Math.floorDiv(x - 3, 8) + 17, Math.floorDiv(y - 5, 8) + 29) - 0.5f) * 5f / 255f
        val rgb = if (y >= 56) {
            val s = if ((x / 2) % 2 == 0) 0.62f else 0.38f
            floatArrayOf(s, s * 0.92f, s * 0.8f)
        } else {
            floatArrayOf(0.58f + 0.16f * fy + block, 0.66f + 0.11f * fy + block, 0.8f + 0.05f * fy + block * 0.7f)
        }
        fun enc(v: Float) = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        (0xFF shl 24) or (enc(rgb[0]) shl 16) or (enc(rgb[1]) shl 8) or enc(rgb[2])
    }

    fun deblockAnalysis(): DevelopAnalysis = DevelopAnalysis.of(deblockPixels(), WIDTH, HEIGHT)

    /** The Kotlin reference for the deblock case; [blocks] false develops it with no grid. */
    fun deblockReference(analysis: DevelopAnalysis = deblockAnalysis(), blocks: Boolean = true): IntArray {
        val out = IntArray(WIDTH * HEIGHT)
        val frame = if (blocks) deblockFrame else deblockFrame.copy(blocks = null)
        DevelopCpu.develop(deblockPixels(), WIDTH, HEIGHT, 0, 0, DevelopUniforms(deblockSettings, frame), analysis, out)
        return out
    }

    /** The Kotlin reference result for [settings] (by default the check's own). */
    fun reference(analysis: DevelopAnalysis = analysis(), settings: DevelopSettings = this.settings): IntArray {
        val out = IntArray(WIDTH * HEIGHT)
        DevelopCpu.develop(pixels(), WIDTH, HEIGHT, 0, 0, DevelopUniforms(settings, frame), analysis, out)
        return out
    }

    /**
     * When the full check fails: the same check with every slider at its default, then with each
     * slider alone, so the report names the stage the GPU gets wrong instead of only "it differs".
     * [develop] renders settings on the GPU. Returns "name x% off, worst w" for each failing case.
     */
    fun culprits(analysis: DevelopAnalysis, develop: (DevelopSettings) -> IntArray): List<String> {
        val cases = listOf("defaults" to DevelopSettings()) + moves.map { (p, v) -> p.name to DevelopSettings().with(p, v) }
        return cases.mapNotNull { (name, s) ->
            val ref = reference(analysis, s)
            val gpu = develop(s)
            val r = compare(ref, gpu)
            when {
                r.passed -> null
                // With no slider moved, show what the GPU wrote (black, flipped, shifted...) next to the reference.
                name == "defaults" -> "$name ${"%.1f".format(r.farShare * 100)}% off, worst ${r.worst} (reference/GPU: ${samples(ref, gpu)})"
                else -> "$name ${"%.1f".format(r.farShare * 100)}% off, worst ${r.worst}"
            }
        }
    }

    /**
     * When every slider passes alone but the full set does not: the sliders added one at a time (the
     * first prefix that fails names the one that breaks it with those before it), and the full set
     * with each slider left out (leaving out a culprit makes it pass).
     */
    fun combinations(analysis: DevelopAnalysis, develop: (DevelopSettings) -> IntArray): String {
        fun check(s: DevelopSettings): Result = compare(reference(analysis, s), develop(s))
        fun fmt(r: Result) = if (r.passed) "ok" else "%.0f%%/%d".format(r.farShare * 100, r.worst)
        var prefix = DevelopSettings()
        var firstFail = "none"
        for ((p, v) in moves) {
            prefix = prefix.with(p, v)
            val r = check(prefix)
            if (!r.passed) { firstFail = "${p.name} (${fmt(r)})"; break }
        }
        val leaveOut = moves.joinToString(" ") { (left, _) ->
            val s = moves.filter { it.first != left }.fold(DevelopSettings()) { acc, (p, v) -> acc.with(p, v) }
            "-${left.name}:${fmt(check(s))}"
        }
        val base = moves.fold(DevelopSettings()) { acc, (p, v) -> acc.with(p, v) }
        val extras = listOf(
            "-pointCurve" to settings.with(PointCurves.NONE),
            "-profile" to settings.with(Profile.COLOUR),
            "+pointCurveOnly" to base.with(PointCurves.NONE.with(CurveChannel.RED, listOf(CurvePoint(0f, 0.03f), CurvePoint(0.5f, 0.54f), CurvePoint(1f, 1f)))),
            "+profileOnly" to base.with(Profile.LANDSCAPE),
            "profileAlone" to DevelopSettings().with(Profile.LANDSCAPE),
            "curveAlone" to DevelopSettings().with(PointCurves.NONE.with(CurveChannel.RED, listOf(CurvePoint(0f, 0.03f), CurvePoint(0.5f, 0.54f), CurvePoint(1f, 1f)))),
            "+profColourOnly" to Profile.effective(base.with(Profile.LANDSCAPE)).with(Profile.COLOUR),
            "+profVibranceOnly" to base.with(DevelopParam.VIBRANCE, base[DevelopParam.VIBRANCE] + 14f),
            "+profMixOnly" to Profile.effective(DevelopSettings().with(Profile.LANDSCAPE)).with(Profile.COLOUR)
                .let { m -> base.with(DevelopParam.entries.filter { it.name.startsWith("MIX_") }.associateWith { m[it] }) },
            "+mixSatOnly" to base.with(MixColour.entries.associate { it.saturationParam to (Profile.LANDSCAPE.look.mix[it]?.second ?: 0f) }),
            "+mixHueOnly" to base.with(MixColour.entries.associate { it.hueParam to (Profile.LANDSCAPE.look.mix[it]?.first ?: 0f) }),
            "+mixLumOnly" to base.with(MixColour.entries.associate { it.luminanceParam to (Profile.LANDSCAPE.look.mix[it]?.third ?: 0f) }),
            "+mixNoSatVib" to Profile.effective(settings).with(Profile.COLOUR).with(mapOf(DevelopParam.SATURATION to 0f, DevelopParam.VIBRANCE to 0f)),
            "+mixNoExposure" to Profile.effective(settings).with(Profile.COLOUR).with(DevelopParam.EXPOSURE, 0f),
            "+mixNoWb" to Profile.effective(settings).with(Profile.COLOUR).with(mapOf(DevelopParam.TEMPERATURE to 0f, DevelopParam.TINT to 0f)),
            "+profCurveOnly" to base.with(PointCurves.NONE.with(CurveChannel.MASTER, Profile.LANDSCAPE.look.curve)),
        ).joinToString(" ") { (name, s) -> "$name:${fmt(check(s))}" }
        // Where the full check differs most: pixel index, source, CPU and GPU colours.
        val worst = runCatching {
            val ref = reference(analysis, settings)
            val got = develop(settings)
            val src = pixels()
            fun d(i: Int) = intArrayOf(16, 8, 0).maxOf { sh -> abs(((ref[i] shr sh) and 0xFF) - ((got[i] shr sh) and 0xFF)) }
            ref.indices.sortedByDescending { d(it) }.take(8).joinToString(" ") { i ->
                "${i % WIDTH},${i / WIDTH} src %06x cpu %06x gpu %06x".format(src[i] and 0xFFFFFF, ref[i] and 0xFFFFFF, got[i] and 0xFFFFFF)
            }
        }.getOrElse { "failed: ${it.message}" }
        return "first failing as added: $firstFail; leave one out: $leaveOut; extras: $extras; worst pixels: $worst"
    }

    /** A few pixels of both images as RRGGBB, corners and centre. */
    private fun samples(ref: IntArray, gpu: IntArray): String =
        listOf(0, WIDTH - 1, (HEIGHT / 2) * WIDTH + WIDTH / 2, (HEIGHT - 1) * WIDTH, WIDTH * HEIGHT - 1).joinToString(" ") { i ->
            "%06x/%06x".format(ref[i] and 0xFFFFFF, gpu[i] and 0xFFFFFF)
        }

    /**
     * The test picture's analysis, set so every part of Dehaze runs on the GPU too. Its haze floor
     * is that of a lightly hazy photo: the picture has true blacks, so it would read none, and
     * Dehaze's floor step would go unchecked; at this floor Dehaze also blends its clear-photo depth
     * curve with the haze black level ([DevelopKernel.hazeDepth]). The haze regions (1.23.28) are
     * set across the picture rather than read from it: the floor rises down the rows, the evidence
     * runs from none at the left edge to full at the right, a sky fades out over the top third
     * through the matte's soft band, the airlight is a low sun's orange (so skin is let go under
     * it), the white sits past 1 (the model's roll-off) and the noise is a phone's, more in the
     * shadows than the highlights (read per brightness bin), so the noise ceiling caps detail.
     */
    fun analysis(): DevelopAnalysis {
        val a = DevelopAnalysis.of(pixels(), WIDTH, HEIGHT)
        val gw = a.haze.width
        val gh = a.haze.height
        fun plane(f: (Float, Float) -> Float) = Plane(gw, gh, FloatArray(gw * gh) { i -> f((i % gw + 0.5f) / gw, (i / gw + 0.5f) / gh) })
        return DevelopAnalysis(
            a.toneA, a.toneB, a.clarityA, a.clarityB, a.guideCellsX, a.guideCellsY,
            a.haze, a.hazeCellsX, a.hazeCellsY, a.air, a.top, a.clarityEdge, veil = CHECK_VEIL,
            veilA = plane { _, _ -> CHECK_VEIL_SLOPE },
            veilB = plane { _, v -> CHECK_VEIL - 0.08f + 0.16f * v },
            evidence = plane { u, _ -> u },
            skyA = plane { _, _ -> 0f },
            skyB = plane { _, v -> 1f - 3f * v },
            noise = CHECK_NOISE,
            noiseByLuma = FloatArray(DevelopAnalysis.NOISE_BINS) { CHECK_NOISE * (1.6f - 0.15f * it) },
            analysedLong = maxOf(WIDTH, HEIGHT),
            modelAir = CHECK_AIR.copyOf(),
            peak = CHECK_PEAK,
            skyRead = true,
            // Dehaze's skin guard over a feathered disc in the middle (1.23.28), at its own size.
            skinGuard = Plane(GUARD_W, GUARD_H, FloatArray(GUARD_W * GUARD_H) { i ->
                val du = (i % GUARD_W + 0.5f) / GUARD_W - 0.5f
                val dv = (i / GUARD_W + 0.5f) / GUARD_H - 0.5f
                ((0.32f - sqrt(du * du + dv * dv)) / 0.12f).coerceIn(0f, 1f)
            }),
        )
    }

    private const val CHECK_VEIL = 0.22f

    /** How a GPU result compares: the share of channels more than 2 levels off, and the worst. */
    data class Result(val farShare: Float, val worst: Int) {
        val passed: Boolean get() = farShare <= MAX_FAR_SHARE && worst <= MAX_WORST
    }

    fun compare(reference: IntArray, gpu: IntArray): Result {
        require(reference.size == gpu.size) { "Size mismatch" }
        var far = 0
        var worst = 0
        for (i in reference.indices) {
            for (s in intArrayOf(16, 8, 0)) {
                val d = abs(((reference[i] shr s) and 0xFF) - ((gpu[i] shr s) and 0xFF))
                if (d > 2) far++
                if (d > worst) worst = d
            }
        }
        return Result(far / (reference.size * 3f), worst)
    }

    const val MAX_FAR_SHARE: Float = 0.01f
    const val MAX_WORST: Int = 12

    private fun wave(h: Float): Float {
        val t = ((h % 6f) + 6f) % 6f
        val v = when {
            t < 1f -> 1f
            t < 2f -> 2f - t
            t < 4f -> 0f
            t < 5f -> t - 4f
            else -> 1f
        }
        return ColorMath.linearToSrgbExact(0.05f + 0.85f * v)
    }

    private fun hash(x: Int, y: Int): Float = DevelopKernel.hash(x * 31 + 7, y * 17 + 3)
}
