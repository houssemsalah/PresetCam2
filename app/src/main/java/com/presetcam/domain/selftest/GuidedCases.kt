package com.presetcam.domain.selftest

import com.presetcam.domain.ShootingMode
import com.presetcam.domain.look.LookColor
import java.util.Locale
import kotlin.math.sqrt

/** What a guided case needs from the person: an instruction they follow, then Shoot or Skip. */
interface Guide {
    /**
     * Shows [instruction] over the camera and waits. True when they tap Shoot, false for Skip.
     * With [chart] the colour chart is saved to Downloads first and a frame guide is drawn.
     */
    suspend fun ask(title: String, instruction: String, chart: Boolean = false): Boolean

    /** The newest photo another camera app saved since [sinceMs] (wall clock), or null. */
    suspend fun otherCameraPhoto(sinceMs: Long): OtherPhoto?

    fun now(): Long
}

/** A photo another camera app took, as a 1024 px copy for the measurements and the report. */
data class OtherPhoto(val picture: Picture, val savedImage: String?, val widthPx: Int, val heightPx: Int, val app: String)

/**
 * A colour chart the phone photographs from another screen: 6 x 4 patches with the sRGB values of
 * the classic 24-patch chart, on a mid-grey card, 4:3 so it fills the camera frame.
 */
object ColourChart {
    const val W = 1600
    const val H = 1200
    private const val COLS = 6
    private const val ROWS = 4

    /** sRGB of the 24 patches, row by row (published averages for the classic chart, D65). */
    val PATCHES: List<Int> = listOf(
        0x735244, 0xC29682, 0x627A9D, 0x576C43, 0x8580B1, 0x67BDAA,
        0xD67E2C, 0x505BA6, 0xC15A63, 0x5E3C6C, 0x9DBC40, 0xE0A32E,
        0x383D96, 0x469449, 0xAF363C, 0xE7C71F, 0xBB5695, 0x0885A1,
        0xF3F3F2, 0xC8C8C8, 0xA0A0A0, 0x7A7A79, 0x555555, 0x343434,
    )

    val NAMES: List<String> = listOf(
        "dark skin", "light skin", "blue sky", "foliage", "blue flower", "bluish green",
        "orange", "purplish blue", "moderate red", "purple", "yellow green", "orange yellow",
        "blue", "green", "red", "yellow", "magenta", "cyan",
        "white", "neutral 8", "neutral 6.5", "neutral 5", "neutral 3.5", "black",
    )

    /** Each patch's box as shares of the frame (left, top, right, bottom). */
    fun patchBox(i: Int): DoubleArray {
        val col = i % COLS
        val row = i / COLS
        val mx = 0.06
        val my = 0.08
        val cw = (1.0 - 2 * mx) / COLS
        val ch = (1.0 - 2 * my) / ROWS
        val gap = 0.12
        return doubleArrayOf(mx + col * cw + cw * gap / 2, my + row * ch + ch * gap / 2, mx + (col + 1) * cw - cw * gap / 2, my + (row + 1) * ch - ch * gap / 2)
    }

    fun picture(): Picture {
        val px = IntArray(W * H) { 0xFF767676.toInt() }
        PATCHES.forEachIndexed { i, rgb ->
            val b = patchBox(i)
            for (y in (b[1] * H).toInt() until (b[3] * H).toInt()) for (x in (b[0] * W).toInt() until (b[2] * W).toInt()) px[y * W + x] = (0xFF000000.toInt()) or rgb
        }
        // Corner marks, to line up with the guide on the camera.
        listOf(0 to 0, W - 60 to 0, 0 to H - 60, W - 60 to H - 60).forEach { (ox, oy) ->
            for (y in oy until oy + 60) for (x in ox until ox + 60) if (x - ox < 12 || y - oy < 12 || ox + 60 - x <= 12 || oy + 60 - y <= 12) px[y * W + x] = 0xFFFFFFFF.toInt()
        }
        return Picture("colour_chart", px, W, H)
    }

    data class Reading(val meanDeltaE: Double, val maxDeltaE: Double, val worst: String, val greyNoise: Double, val greyCast: Double, val sharpness: Double, val perPatch: List<Double>, val found: Boolean)

    /**
     * Reads the chart from a photo that fills the frame with it: the middle of each patch, its
     * colour error (CIEDE2000, after matching the exposure on the grey patches), the noise and
     * colour cast of the grey patches, and the sharpness of the whole chart.
     */
    fun read(p: Picture): Reading {
        val means = PATCHES.indices.map { i ->
            val b = patchBox(i)
            val cw = (b[2] - b[0]) * 0.3
            val ch = (b[3] - b[1]) * 0.3
            val cx = (b[0] + b[2]) / 2
            val cy = (b[1] + b[3]) / 2
            val r = PixelRect(((cx - cw) * p.w).toInt(), ((cy - ch) * p.h).toInt(), ((cx + cw) * p.w).toInt(), ((cy + ch) * p.h).toInt()).clampTo(p.w, p.h)
            PixelStats.summary(p.px, p.w, p.h, r) to r
        }
        // Exposure: scale linear light so the grey patches match on average.
        val greys = 18 until 24
        fun lin(v: Double) = LookColor.srgbDecode(v / 255.0)
        val refGrey = greys.map { i -> lin(((PATCHES[i] shr 8) and 0xFF).toDouble()) }.average()
        val gotGrey = greys.map { i -> lin(means[i].first.meanG) }.average().coerceAtLeast(1e-4)
        val gain = (refGrey / gotGrey).coerceIn(0.25, 4.0)
        val a = DoubleArray(3)
        val b = DoubleArray(3)
        val dE = PATCHES.indices.map { i ->
            val ref = PATCHES[i]
            LookColor.srgbToLab(((ref shr 16) and 0xFF) / 255.0, ((ref shr 8) and 0xFF) / 255.0, (ref and 0xFF) / 255.0, a)
            val m = means[i].first
            fun enc(v: Double) = LookColor.srgbEncode((lin(v) * gain).coerceIn(0.0, 1.0))
            LookColor.srgbToLab(enc(m.meanR), enc(m.meanG), enc(m.meanB), b)
            LookColor.deltaE2000(a[0], a[1], a[2], b[0], b[1], b[2])
        }
        val worst = dE.indices.maxByOrNull { dE[it] } ?: 0
        val noise = greys.map { means[it].first.stdLuma }.average()
        val cast = greys.map { i -> val m = means[i].first; sqrt((m.meanR - m.meanG).let { it * it } + (m.meanB - m.meanG).let { it * it }) }.average()
        // A chart in frame has distinct patches; a blank or wrong scene has nearly one colour.
        val spread = means.map { it.first.meanLuma }.let { l -> l.max() - l.min() }
        return Reading(dE.average(), dE.max(), NAMES[worst], noise, cast, PixelStats.sharpness(p.px, p.w, p.h), dE, found = spread > 60.0)
    }
}

/** Cases where the person aims the phone, and the stress cases. */
object GuidedCases {
    suspend fun run(case: TestCase, host: CameraHost?, guide: Guide?): CaseOutcome {
        if (host == null) return CaseOutcome.skip("The camera screen was not open", "Open the camera once and run again")
        if (case.exec != CaseExec.STRESS_SHOTS && case.exec != CaseExec.STRESS_SWITCH && guide == null) return CaseOutcome.skip("The app's window is not open", "Keep PresetCam open")
        if (!host.awaitReady(CameraCases.READY_MS)) return CaseOutcome(Judgement(CaseStatus.FAIL, case.severity, "The camera was not ready", listOf("The camera did not open"), emptyList(), emptyMap()))
        return when (case.exec) {
            CaseExec.GUIDED_CHART -> chart(case, host, guide!!)
            CaseExec.GUIDED_SCENE -> scene(case, host, guide!!)
            CaseExec.GUIDED_COMPARE -> compare(case, host, guide!!)
            CaseExec.STRESS_SHOTS -> shots(case, host)
            CaseExec.STRESS_SWITCH -> switching(case, host)
            else -> CaseOutcome.skip("Not a guided case", "Wrong runner")
        }
    }

    private fun skipped() = CaseOutcome.skip("You skipped this scene", "Run it again from its row when you have the scene")

    private suspend fun chart(case: TestCase, host: CameraHost, guide: Guide): CaseOutcome {
        val ok = guide.ask(
            case.title,
            "Open colour-chart.png (in Download/PresetCam self-test) full screen on a computer or tablet at full brightness. " +
                "Turn off the room's coloured lights, hold the phone straight and fill the camera frame with the chart, lined up with the corner marks. Then tap Shoot.",
            chart = true,
        )
        if (!ok) return skipped()
        val shot = host.photo(PhotoRequest(mode = ShootingMode.PHOTO, zoom = 1f, presetId = CameraCases.BASE_PRESET))
        val pic = shot.picture ?: return CaseOutcome(Judgement(CaseStatus.FAIL, case.severity, "No photo to read", listOf(shot.error ?: "The photo was not saved"), emptyList(), emptyMap()), shot.timings)
        val r = ColourChart.read(pic)
        val metrics = linkedMapOf(
            "colour_error_mean_de2000" to r.meanDeltaE,
            "colour_error_max_de2000" to r.maxDeltaE,
            "grey_noise" to r.greyNoise,
            "grey_cast" to r.greyCast,
            "sharpness" to r.sharpness,
        )
        r.perPatch.forEachIndexed { i, d -> metrics["de_${ColourChart.NAMES[i].replace(' ', '_')}"] = d }
        val problems = mutableListOf<String>()
        var status = CaseStatus.PASS
        var sev: Severity? = null
        if (!r.found) { problems += "The chart was not found in the frame: the patches look alike"; status = CaseStatus.WARN; sev = Severity.P3 }
        else if (r.meanDeltaE > 10) { problems += "Colour is far off: mean error %.1f (aim under 6)".format(Locale.US, r.meanDeltaE); status = CaseStatus.FAIL; sev = Severity.P2 }
        else if (r.meanDeltaE > 6) { problems += "Colour is somewhat off: mean error %.1f (aim under 6)".format(Locale.US, r.meanDeltaE); status = CaseStatus.WARN; sev = Severity.P2 }
        if (r.greyCast > 8) { problems += "Grey patches have a colour cast (%.1f)".format(Locale.US, r.greyCast); if (status == CaseStatus.PASS) { status = CaseStatus.WARN; sev = Severity.P2 } }
        val actual = "Mean colour error %.1f, worst %.1f (%s), grey noise %.1f, grey cast %.1f, sharpness %.1f".format(Locale.US, r.meanDeltaE, r.maxDeltaE, r.worst, r.greyNoise, r.greyCast, r.sharpness)
        val remarks = listOf("A screen's own colours and brightness add to the error, so compare runs made on the same screen", "Error is CIEDE2000 after matching exposure on the grey patches")
        return CaseOutcome(Judgement(status, sev, actual, problems, remarks, metrics), shot.timings, savedImages = listOfNotNull(shot.savedImage) + shot.crops)
    }

    private suspend fun scene(case: TestCase, host: CameraHost, guide: Guide): CaseOutcome {
        if (!guide.ask(case.title, case.params.getValue("say"))) return skipped()
        val mode = ShootingMode.valueOf(case.params.getValue("mode"))
        if (mode !in host.modes) return CaseOutcome.skip("${mode.label} isn't offered on this phone", "The phone lacks what it needs")
        val shot = host.photo(PhotoRequest(mode = mode, zoom = 1f, presetId = CameraCases.BASE_PRESET))
        val pic = shot.picture ?: return CaseOutcome(Judgement(CaseStatus.FAIL, case.severity, "No photo", listOf(shot.error ?: "Not saved"), emptyList(), emptyMap()), shot.timings)
        val s = PixelStats.summary(pic.px, pic.w, pic.h)
        val noise = PixelStats.noise(pic.px, pic.w, pic.h, PixelRect.whole(pic.w, pic.h))
        val metrics = linkedMapOf("brightness" to s.meanLuma, "highlights_clipped_share" to s.clipHigh, "shadows_crushed_share" to s.clipLow, "noise" to noise, "sharpness" to PixelStats.sharpness(pic.px, pic.w, pic.h))
        val problems = mutableListOf<String>()
        var status = CaseStatus.PASS
        var sev: Severity? = null
        when (case.params["scene"]) {
            "low" -> {
                if (s.meanLuma < 35) { problems += "Too dark: brightness %.0f of 255".format(Locale.US, s.meanLuma); status = CaseStatus.WARN; sev = Severity.P2 }
                if (s.clipLow > 0.25) { problems += "%.0f%% of the photo is crushed to black".format(Locale.US, s.clipLow * 100); status = CaseStatus.WARN; sev = Severity.P2 }
            }
            "back" -> {
                if (s.clipHigh > 0.08) { problems += "%.0f%% of the photo is blown to white (the window)".format(Locale.US, s.clipHigh * 100); status = CaseStatus.WARN; sev = Severity.P2 }
                if (s.clipLow > 0.15) { problems += "%.0f%% of the photo is crushed to black (the subject)".format(Locale.US, s.clipLow * 100); status = CaseStatus.WARN; sev = Severity.P2 }
            }
        }
        val actual = "${mode.label}: brightness %.0f, %.1f%% blown, %.1f%% crushed, noise %.1f".format(Locale.US, s.meanLuma, s.clipHigh * 100, s.clipLow * 100, noise)
        return CaseOutcome(Judgement(status, sev, actual, problems, listOfNotNull(shot.note), metrics), shot.timings, savedImages = listOfNotNull(shot.savedImage) + shot.crops)
    }

    private suspend fun compare(case: TestCase, host: CameraHost, guide: Guide): CaseOutcome {
        val since = guide.now()
        val say = case.params.getValue("say") + " First take it with Samsung's camera app, come back to PresetCam, keep the same spot and tap Shoot."
        if (!guide.ask(case.title, say)) return skipped()
        val shot = host.photo(PhotoRequest(mode = ShootingMode.PHOTO, zoom = 1f, presetId = CameraCases.BASE_PRESET))
        val ours = shot.picture
        val theirs = guide.otherCameraPhoto(since)
        if (ours == null) return CaseOutcome(Judgement(CaseStatus.FAIL, case.severity, "No PresetCam photo", listOf(shot.error ?: "Not saved"), emptyList(), emptyMap()), shot.timings)
        val images = listOfNotNull(shot.savedImage) + shot.crops + listOfNotNull(theirs?.savedImage)
        if (theirs == null) {
            return CaseOutcome(Judgement(CaseStatus.WARN, Severity.P3, "PresetCam photo taken; no new photo from another camera app was found", listOf("Take the Samsung photo first, then tap Shoot"), emptyList(), emptyMap()), shot.timings, savedImages = images)
        }
        fun stats(p: Picture) = Triple(PixelStats.summary(p.px, p.w, p.h), PixelStats.sharpness(p.px, p.w, p.h), PixelStats.noise(p.px, p.w, p.h, PixelRect.whole(p.w, p.h)))
        val (a, aSharp, aNoise) = stats(ours)
        val (b, bSharp, bNoise) = stats(theirs.picture)
        val metrics = linkedMapOf(
            "presetcam_brightness" to a.meanLuma, "samsung_brightness" to b.meanLuma,
            "presetcam_saturation" to a.meanSat, "samsung_saturation" to b.meanSat,
            "presetcam_warmth" to a.warmth, "samsung_warmth" to b.warmth,
            "presetcam_sharpness" to aSharp, "samsung_sharpness" to bSharp,
            "presetcam_noise" to aNoise, "samsung_noise" to bNoise,
            "presetcam_blown_share" to a.clipHigh, "samsung_blown_share" to b.clipHigh,
            "presetcam_width_px" to shot.widthPx.toDouble(), "samsung_width_px" to theirs.widthPx.toDouble(),
        )
        val notes = buildList {
            add("Compared with ${theirs.app}, ${theirs.widthPx} x ${theirs.heightPx} px")
            if (aSharp < bSharp * 0.85) add("PresetCam is softer (%.1f vs %.1f)".format(Locale.US, aSharp, bSharp))
            if (aNoise > bNoise * 1.25) add("PresetCam is noisier (%.1f vs %.1f)".format(Locale.US, aNoise, bNoise))
            if (kotlin.math.abs(a.meanLuma - b.meanLuma) > 20) add("Brightness differs: %.0f vs %.0f".format(Locale.US, a.meanLuma, b.meanLuma))
        }
        val actual = "PresetCam vs Samsung: brightness %.0f / %.0f, sharpness %.1f / %.1f, noise %.1f / %.1f".format(Locale.US, a.meanLuma, b.meanLuma, aSharp, bSharp, aNoise, bNoise)
        return CaseOutcome(Judgement(CaseStatus.PASS, null, actual, emptyList(), notes, metrics), shot.timings, savedImages = images)
    }

    private suspend fun shots(case: TestCase, host: CameraHost): CaseOutcome {
        val count = case.params["count"]?.toIntOrNull() ?: 100
        val times = mutableListOf<Long>()
        var failed = 0
        val start = System.currentTimeMillis()
        repeat(count) {
            val shot = host.photo(PhotoRequest(mode = ShootingMode.PHOTO, zoom = 1f, light = true, presetId = CameraCases.BASE_PRESET))
            val t = shot.timings["shutter_to_saved"]
            if (!shot.saved || t == null) failed++ else times += t
        }
        val total = System.currentTimeMillis() - start
        val sorted = times.sorted()
        fun pct(p: Double) = sorted.getOrNull(((sorted.size - 1) * p).toInt())?.toDouble() ?: Double.NaN
        val first = times.take(10).average()
        val last = times.takeLast(10).average()
        val slowdown = if (first > 0) last / first else Double.NaN
        val metrics = linkedMapOf(
            "shots" to count.toDouble(), "failed" to failed.toDouble(), "total_s" to total / 1000.0,
            "median_ms" to pct(0.5), "p95_ms" to pct(0.95), "max_ms" to (sorted.lastOrNull()?.toDouble() ?: Double.NaN),
            "first_10_avg_ms" to first, "last_10_avg_ms" to last, "slowdown_ratio" to slowdown,
        )
        val problems = mutableListOf<String>()
        var status = CaseStatus.PASS
        var sev: Severity? = null
        if (failed > 0) { problems += "$failed of $count shots failed"; status = CaseStatus.FAIL; sev = Severity.P1 }
        if (slowdown > 1.5) { problems += "The last 10 shots took %.1fx as long as the first 10".format(Locale.US, slowdown); if (status == CaseStatus.PASS) { status = CaseStatus.WARN; sev = Severity.P2 } }
        val actual = "%d shots in %.0f s, median %.0f ms, 95%% under %.0f ms, slowest %.0f ms, %d failed".format(Locale.US, count, total / 1000.0, pct(0.5), pct(0.95), metrics.getValue("max_ms"), failed)
        return CaseOutcome(Judgement(status, sev, actual, problems, listOf("These $count photos are saved in your gallery like any other"), metrics), emptyMap())
    }

    private suspend fun switching(case: TestCase, host: CameraHost): CaseOutcome {
        val rounds = case.params["rounds"]?.toIntOrNull() ?: 3
        val modes = host.modes.filter { it != ShootingMode.PANORAMA }
        val times = mutableListOf<Long>()
        val failed = mutableListOf<String>()
        repeat(rounds) { modes.forEach { m -> val t = host.switchTo(m); if (t == null) failed += m.label else times += t } }
        val avg = times.average()
        val first = times.take(modes.size).average()
        val last = times.takeLast(modes.size).average()
        val metrics = linkedMapOf("switches" to times.size.toDouble(), "failed" to failed.size.toDouble(), "average_ms" to avg, "slowest_ms" to (times.maxOrNull()?.toDouble() ?: Double.NaN), "first_round_avg_ms" to first, "last_round_avg_ms" to last)
        val problems = mutableListOf<String>()
        var status = CaseStatus.PASS
        var sev: Severity? = null
        if (failed.isNotEmpty()) { problems += "Never ready after switching to ${failed.distinct().joinToString()}"; status = CaseStatus.FAIL; sev = Severity.P1 }
        if (last > first * 1.5 && last > 500) { problems += "Switching got slower: %.0f ms then %.0f ms".format(Locale.US, first, last); if (status == CaseStatus.PASS) { status = CaseStatus.WARN; sev = Severity.P2 } }
        return CaseOutcome(Judgement(status, sev, "%d switches, %.0f ms on average, %d failed".format(Locale.US, times.size, avg, failed.size), problems, emptyList(), metrics))
    }
}
