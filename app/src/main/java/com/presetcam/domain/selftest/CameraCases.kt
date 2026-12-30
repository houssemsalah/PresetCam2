package com.presetcam.domain.selftest

import com.presetcam.domain.CaptureMode
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.ShootingMode
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** One photo the self-test asks the camera for. Null fields keep what the camera has. */
data class PhotoRequest(
    val mode: ShootingMode? = null,
    val zoom: Float? = null,
    val presetId: String? = null,
    val front: Boolean = false,
    /** Only the timings: no copy, crops or full-size record (the stress run). */
    val light: Boolean = false,
    /** Wait for the camera to settle after a zoom or lens change; false shoots at once (IQ6 case). */
    val settle: Boolean = true,
)

/** What the camera did with a [PhotoRequest]. Times are milliseconds. */
data class PhotoShot(
    val saved: Boolean,
    val error: String? = null,
    /** True when the camera never answered: no photo and no error. */
    val silent: Boolean = false,
    /** True when the camera never got ready for the shot, so nothing reached it. */
    val unbound: Boolean = false,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    /** A copy at most 1024 px long, for the measurements; null when it couldn't be read. */
    val picture: Picture? = null,
    /** The report's copy of the photo, already saved in the run folder. */
    val savedImage: String? = null,
    /** 100% crops of the full-size photo (centre and a corner), saved in the run folder. */
    val crops: List<String> = emptyList(),
    val timings: Map<String, Long> = emptyMap(),
    val lensId: String? = null,
    val format: String? = null,
    val zoom: Float? = null,
    val note: String? = null,
    /** Which sensor the saved file says took it, against the plan, and the focus wait (IQ2, IQ6). */
    val lensCheck: LensCheck? = null,
    /** Frames the camera took for this photo; 0 when the camera did not say. */
    val frames: Int = 0,
)

/** The report's copy of a saved photo: a small picture for the measurements and the saved file. */
data class PhotoCopy(val picture: Picture?, val savedImage: String?, val widthPx: Int, val heightPx: Int, val crops: List<String> = emptyList())

/** One clip the self-test asks the camera for. */
data class VideoRequest(val mode: ShootingMode, val seconds: Int, val presetId: String? = null)

data class VideoShot(val saved: Boolean, val error: String? = null, val silent: Boolean = false, val timings: Map<String, Long> = emptyMap(), val note: String? = null, val unbound: Boolean = false)

/**
 * The camera, as the self-test drives it. The camera screen provides it while it is open;
 * [awaitReady] waits for it to be ready to shoot.
 */
interface CameraHost {
    suspend fun awaitReady(timeoutMs: Long): Boolean
    val minZoom: Float
    val maxZoom: Float
    val modes: List<ShootingMode>
    val hasFront: Boolean
    suspend fun photo(request: PhotoRequest): PhotoShot
    suspend fun video(request: VideoRequest): VideoShot
    /** Switches to [mode] and waits until the camera is ready again; the time taken, or null when it never was. */
    suspend fun switchTo(mode: ShootingMode): Long?
    /** Puts back the preset, mode and lens the person had before the test. */
    suspend fun restore()

    /** Takes the camera away [during] something, as a call or another app would, gives it back and takes a photo. */
    suspend fun interrupt(during: Interrupt): InterruptShot = InterruptShot(error = "This camera can't be interrupted from the test")

    /**
     * Pro mode with [change.start] set, then each of [change.steps] turned on the dials [ProChange.gapMs]
     * apart; times how long the viewfinder's own frames take to run at the last values.
     */
    suspend fun proChange(change: ProChange): ProTiming = ProTiming(error = "This camera can't turn the Pro dials from the test")
}

/** One Pro dial setting: null values stay as they are; [auto] puts ISO and shutter back on Auto first. */
data class ProSetting(
    val iso: Int? = null,
    val shutterNanos: Long? = null,
    val evThirds: Int? = null,
    val focusDiopters: Float? = null,
    val auto: Boolean = false,
)

/** What a Pro case turns: where it starts and the dial stops it then passes through. */
data class ProChange(val start: ProSetting, val steps: List<ProSetting>, val gapMs: Long = 0L)

/** How long the viewfinder took to show a Pro change, and what it ran at. */
data class ProTiming(
    val ms: Long? = null,
    val wantedIso: Int? = null,
    val wantedShutterNanos: Long? = null,
    val gotIso: Int? = null,
    val gotShutterNanos: Long? = null,
    val wantedFocus: Float? = null,
    val gotFocus: Float? = null,
    val error: String? = null,
)

/** The camera cases: they ask the [CameraHost] for photos and clips and judge what came back. */
object CameraCases {
    const val READY_MS: Long = 15_000L

    /** Metric set when the camera never got ready for a case: nothing reached it. */
    const val UNREACHABLE: String = "camera_unreachable"

    /**
     * The preset every mode and zoom case starts from: auto exposure, auto white balance, the
     * Natural look. Without it the cases took on whatever preset was picked last (on the phone,
     * Golden hour: daylight white balance and −2/3 EV made every Auto, Photo and Pro shot green and dark).
     */
    const val BASE_PRESET: String = "builtin.daily"

    /** Case parameter: shoot right after switching to the case's zoom, then once settled, and compare (IQ6). */
    const val FOCUS_AFTER_SWITCH: String = "focusAfterSwitch"

    /** ISO times seconds below this (ISO 100 at 1/500 s is 0.2) is an exposure for a bright subject. */
    internal const val BRIGHT_EXPOSURE: Double = 0.2

    /**
     * How long a photo may take from shutter to saved photo; over it the case fails. As agreed on
     * Dec 25: a merged photo (several frames) 2.5 s, a single frame 1 s. Night, RAW HDR, Portrait
     * and Beauty gather more frames or a depth map, so they get longer. Second review of 1.23.26
     * (S6): the limit follows the [frames] the camera took, not the mode name, so a Smart or Hi-Res
     * merge in Photo mode is no longer held to 1 s. [frames] 0 (not reported) falls back to the mode.
     */
    fun budgetMs(mode: ShootingMode?, frames: Int = 0): Long = when {
        mode == ShootingMode.NIGHT -> 6_000
        mode == ShootingMode.RAW_HDR -> 5_000
        mode == ShootingMode.PORTRAIT || mode == ShootingMode.BEAUTY -> 3_000
        frames > 1 -> MERGED_MS
        frames == 1 -> SINGLE_MS
        mode == ShootingMode.AUTO -> MERGED_MS
        else -> SINGLE_MS
    }

    const val MERGED_MS: Long = 2_500
    const val SINGLE_MS: Long = 1_000

    suspend fun run(case: TestCase, host: CameraHost?): CaseOutcome {
        if (host == null) return CaseOutcome.skip("The camera screen was not open", "Open the camera once (camera permission) and run again")
        if (!host.awaitReady(READY_MS)) {
            return CaseOutcome(Judgement(CaseStatus.FAIL, case.severity, "The camera was not ready within ${READY_MS / 1000} s", listOf("The camera did not open"), emptyList(), mapOf("silent" to 1.0, UNREACHABLE to 1.0)))
        }
        return when (case.exec) {
            CaseExec.CAMERA_PHOTO -> if (case.params[FOCUS_AFTER_SWITCH] != null) focusAfterSwitch(case, host) else photo(case, host)
            CaseExec.CAMERA_FRONT -> front(case, host)
            CaseExec.CAMERA_VIDEO -> video(case, host)
            CaseExec.CAMERA_SWITCH -> switching(host)
            CaseExec.CAMERA_PANORAMA -> panorama(host)
            CaseExec.PRESET_SHOT -> presetShot(case, host)
            CaseExec.PRO_LIVE -> proLive(case, host)
            else -> CaseOutcome.skip("Not a camera case", "Wrong runner")
        }
    }

    /**
     * Viewfinder time for one Pro change. Samsung Pro shows a dial turn within the camera's own
     * pipeline (four or five frames, about 150 ms at 30 fps); slow shutters scale with the frame time.
     */
    const val PRO_TARGET_MS: Double = 200.0
    const val PRO_LIMIT_MS: Double = 500.0
    private const val PRO_TARGET_FRAMES = 5
    private const val PRO_LIMIT_FRAMES = 8

    /** The changes the Pro cases make, by case id; the plan and the runner share them. */
    fun proChange(id: String): ProChange? {
        val s = 1_000_000_000L
        val manual = ProSetting(iso = 200, shutterNanos = s / 100)
        return when (id) {
            "PRO-LIVE-01" -> ProChange(manual, listOf(ProSetting(iso = 800)))
            "PRO-LIVE-02" -> ProChange(manual, listOf(ProSetting(shutterNanos = s / 30)))
            "PRO-LIVE-03" -> ProChange(manual, listOf(ProSetting(iso = 1600, shutterNanos = s / 500)))
            // A quick turn through eight ISO stops: the last one must show, not get lost on the way.
            "PRO-LIVE-04" -> ProChange(manual, listOf(250, 320, 400, 500, 640, 800, 1000, 1250).map { ProSetting(iso = it) }, gapMs = 40L)
            // ISO set, shutter on Auto: EV moves the shutter.
            "PRO-LIVE-05" -> ProChange(ProSetting(auto = true, iso = 400), listOf(ProSetting(evThirds = 3)))
            "PRO-LIVE-06" -> ProChange(ProSetting(auto = true, shutterNanos = s / 125), listOf(ProSetting(shutterNanos = s / 250)))
            // Slow shutter: each frame takes a quarter second, so every extra wait is long.
            "PRO-LIVE-07" -> ProChange(ProSetting(iso = 50, shutterNanos = s / 4), listOf(ProSetting(iso = 100)))
            "PRO-LIVE-08" -> ProChange(manual, listOf(ProSetting(focusDiopters = 2f)))
            "PRO-LIVE-09" -> ProChange(manual, listOf(ProSetting(auto = true)))
            else -> null
        }
    }

    private suspend fun proLive(case: TestCase, host: CameraHost): CaseOutcome {
        val change = proChange(case.id) ?: return CaseOutcome.skip("No Pro change for ${case.id}", "Update the app")
        val t = host.proChange(change)
        val metrics = buildMap {
            t.ms?.let { put("viewfinder_ms", it.toDouble()) }
            t.gotIso?.let { put("iso", it.toDouble()) }
            t.gotShutterNanos?.let { put("shutter_ms", it / 1e6) }
            t.gotFocus?.let { put("focus_diopters", it.toDouble()) }
        }
        val wanted = listOfNotNull(
            t.wantedIso?.let { "ISO $it" },
            t.wantedShutterNanos?.let { "1/${(1e9 / it).roundToInt()} s" },
            t.wantedFocus?.let { "focus %.1f D".format(Locale.US, it) },
        ).joinToString(", ").ifEmpty { "auto exposure" }
        val got = listOfNotNull(
            t.gotIso?.let { "ISO $it" },
            t.gotShutterNanos?.let { "1/${(1e9 / it).roundToInt()} s" },
            t.gotFocus?.let { "focus %.1f D".format(Locale.US, it) },
        ).joinToString(", ")
        if (t.error != null) {
            return CaseOutcome(Judgement(CaseStatus.FAIL, case.severity, "${case.title}: $wanted never showed in the viewfinder", listOf(t.error), listOf("Frames ran at: ${got.ifEmpty { "unknown" }}"), metrics))
        }
        val ms = t.ms?.toDouble() ?: Double.NaN
        val frameMs = maxOf(1000.0 / 30, (t.gotShutterNanos ?: 0L) / 1e6)
        val target = maxOf(PRO_TARGET_MS, PRO_TARGET_FRAMES * frameMs)
        val limit = maxOf(PRO_LIMIT_MS, PRO_LIMIT_FRAMES * frameMs)
        val timing = Verdicts.timing("Viewfinder shows $wanted", ms, target, limit, case.severity)
        val remark = "Frames ran at $got"
        return CaseOutcome(timing.copy(remarks = timing.remarks + remark, metrics = timing.metrics + metrics), timingsMs = t.ms?.let { mapOf("viewfinder" to it) } ?: emptyMap())
    }

    private suspend fun photo(case: TestCase, host: CameraHost): CaseOutcome {
        val mode = ShootingMode.valueOf(case.params.getValue("mode"))
        val zoom = case.params["zoom"]?.toFloatOrNull() ?: 1f
        if (mode !in host.modes) return CaseOutcome.skip("${mode.label} isn't offered on this phone", "The phone lacks what ${mode.label} needs")
        if (zoom > host.maxZoom + 0.01f || zoom < host.minZoom - 0.01f) {
            return CaseOutcome.skip(
                "This phone's zoom runs from ${FullTestPlan.zoomLabel(host.minZoom)} to ${FullTestPlan.zoomLabel(host.maxZoom)}",
                "${FullTestPlan.zoomLabel(zoom)} is outside it",
            )
        }
        return judgeShot(case, "${mode.label} at ${FullTestPlan.zoomLabel(zoom)}", host.photo(PhotoRequest(mode = mode, zoom = zoom, presetId = BASE_PRESET)), { budgetMs(mode, it) }, zoom)
    }

    /**
     * IQ6: from the 1x lens, switch to [zoom] and shoot at once (no settle wait: the 1.23.24 shutter
     * came 564 ms after the ultra-wide's first frame), then again after [LensChecks.SETTLED_WAIT_MS]
     * on the same lens. The first must be as sharp as the second: the focus gate holds the shutter.
     */
    private suspend fun focusAfterSwitch(case: TestCase, host: CameraHost): CaseOutcome {
        val mode = ShootingMode.valueOf(case.params.getValue("mode"))
        val zoom = case.params["zoom"]?.toFloatOrNull() ?: 1f
        if (zoom < host.minZoom - 0.01f) return CaseOutcome.skip("This phone's zoom starts at ${FullTestPlan.zoomLabel(host.minZoom)}", "${FullTestPlan.zoomLabel(zoom)} is outside it")
        val what = "${mode.label} at ${FullTestPlan.zoomLabel(zoom)} right after the lens switch"
        val away = host.photo(PhotoRequest(mode = mode, zoom = 1f, presetId = BASE_PRESET, light = true))
        if (!away.saved) return judgeShot(case, "${mode.label} at 1x before the switch", away, { budgetMs(mode, it) }, 1f)
        val first = host.photo(PhotoRequest(mode = mode, zoom = zoom, presetId = BASE_PRESET, settle = false))
        kotlinx.coroutines.delay(LensChecks.SETTLED_WAIT_MS)
        val settled = host.photo(PhotoRequest(mode = mode, zoom = zoom, presetId = BASE_PRESET))
        fun sharp(s: PhotoShot) = s.picture?.let { PixelStats.sharpness(it.px, it.w, it.h) }
        val pair = LensChecks.focusAfterSwitch(what, sharp(first), sharp(settled), first.lensCheck, case.severity)
        // The first photo is also judged as any photo (time to save, lens that took it).
        val own = judgeShot(case, what, first, { budgetMs(mode, it) }, zoom).judgement
        val worse = if (own.status == CaseStatus.FAIL && pair.status != CaseStatus.FAIL) own else pair
        val merged = worse.copy(
            problems = (pair.problems + own.problems).distinct(),
            remarks = (pair.remarks + own.remarks).distinct(),
            metrics = own.metrics + pair.metrics,
        )
        val images = listOfNotNull(first.savedImage) + first.crops + listOfNotNull(settled.savedImage) + settled.crops
        return CaseOutcome(merged, first.timings, savedImages = images)
    }

    private suspend fun front(case: TestCase, host: CameraHost): CaseOutcome {
        if (!host.hasFront) return CaseOutcome.skip("No front camera found", "The phone reports no front lens")
        return judgeShot(case, "Front camera", host.photo(PhotoRequest(mode = ShootingMode.PHOTO, zoom = 1f, front = true, presetId = BASE_PRESET)), { budgetMs(ShootingMode.PHOTO, it) }, null)
    }

    private suspend fun presetShot(case: TestCase, host: CameraHost): CaseOutcome {
        val id = case.params.getValue("preset")
        val preset = DefaultPresets.ALL.first { it.id == id }
        if (preset.mode == CaptureMode.VIDEO) {
            val mode = if (ShootingMode.VIDEO in host.modes) ShootingMode.VIDEO else host.modes.firstOrNull { it.isVideo }
                ?: return CaseOutcome.skip("No video mode on this phone", "The phone offers no video mode")
            return judgeClip(case, preset.name, host.video(VideoRequest(mode, 2, presetId = id)))
        }
        return judgeShot(case, preset.name, host.photo(PhotoRequest(presetId = id)), { budgetMs(null, it).coerceAtLeast(MERGED_MS) }, null, brightExposure(preset.exposure))
    }

    /**
     * A fixed ISO and shutter that let in less light than a sunny day needs (ISO x seconds under
     * [BRIGHT_EXPOSURE]) is meant for a bright subject, such as Moon at ISO 50, 1/640 s.
     */
    internal fun brightExposure(e: com.presetcam.domain.ExposureSettings): String? {
        val iso = e.iso ?: return null
        val nanos = e.shutterNanos ?: return null
        if (iso * nanos / 1e9 >= BRIGHT_EXPOSURE) return null
        return "ISO $iso, 1/${(1e9 / nanos).roundToLong()} s"
    }

    private suspend fun video(case: TestCase, host: CameraHost): CaseOutcome {
        val mode = ShootingMode.valueOf(case.params.getValue("mode"))
        if (mode !in host.modes) return CaseOutcome.skip("${mode.label} isn't offered on this phone", "The phone lacks what ${mode.label} needs")
        val seconds = case.params["seconds"]?.toIntOrNull() ?: 3
        return judgeClip(case, mode.label, host.video(VideoRequest(mode, seconds)))
    }

    private fun judgeClip(case: TestCase, what: String, clip: VideoShot): CaseOutcome {
        val metrics = linkedMapOf("silent" to if (clip.silent) 1.0 else 0.0)
        if (clip.unbound) metrics[UNREACHABLE] = 1.0
        val problems = mutableListOf<String>()
        val remarks = listOfNotNull(clip.note)
        var status = CaseStatus.PASS
        var sev: Severity? = null
        when {
            clip.silent -> { problems += "The camera never confirmed the recording"; status = CaseStatus.FAIL; sev = case.severity }
            !clip.saved -> { problems += clip.error ?: "The clip was not saved"; status = CaseStatus.FAIL; sev = case.severity }
        }
        val start = clip.timings["start_recording"]
        val stop = clip.timings["stop_to_saved"]
        if (start != null && start > 1_500) {
            problems += "Recording took $start ms to start (aim under 1000 ms)"
            if (status == CaseStatus.PASS) { status = CaseStatus.WARN; sev = Severity.P2 }
        }
        if (stop != null && stop > 3_000) {
            problems += "The clip took $stop ms to save after stopping (aim under 2000 ms)"
            if (status == CaseStatus.PASS) { status = CaseStatus.WARN; sev = Severity.P2 }
        }
        start?.let { metrics["start_recording_ms"] = it.toDouble() }
        stop?.let { metrics["stop_to_saved_ms"] = it.toDouble() }
        val actual = if (clip.saved) {
            "$what: clip saved" + (start?.let { ", started in $it ms" } ?: "") + (stop?.let { ", saved $it ms after stop" } ?: "")
        } else {
            "$what: no clip (${clip.error ?: "no answer"})"
        }
        return CaseOutcome(Judgement(status, sev, actual, problems, remarks, metrics), clip.timings)
    }

    private fun judgeShot(case: TestCase, what: String, shot: PhotoShot, budgetFor: (Int) -> Long, zoom: Float?, brightExposure: String? = null): CaseOutcome {
        val pic = shot.picture
        val budget = budgetFor(shot.frames)
        val facts = PhotoFacts(
            saved = shot.saved,
            error = shot.error,
            silent = shot.silent,
            widthPx = shot.widthPx,
            heightPx = shot.heightPx,
            summary = pic?.let { PixelStats.summary(it.px, it.w, it.h) },
            sharpness = pic?.let { PixelStats.sharpness(it.px, it.w, it.h) },
            shutterToSavedMs = shot.timings["shutter_to_saved"],
            budgetMs = budget,
            expectedZoom = zoom,
            actualZoom = shot.zoom,
            brightSubjectExposure = brightExposure,
        )
        val j = Verdicts.photo(what, facts, case.severity)
        val extra = buildList {
            shot.lensId?.let { add("Lens $it") }
            shot.format?.let { add("Saved as $it") }
            shot.note?.let { add(it) }
            if (pic != null) add("Noise %.1f".format(Locale.US, PixelStats.noise(pic.px, pic.w, pic.h, PixelRect.whole(pic.w, pic.h))))
        }
        val metrics = j.metrics + ("silent" to if (shot.silent) 1.0 else 0.0) + (if (shot.unbound) mapOf(UNREACHABLE to 1.0) else emptyMap())
        val judged = LensChecks.judge(j.copy(remarks = j.remarks + extra, metrics = metrics), shot.lensCheck)
        return CaseOutcome(judged, shot.timings, savedImages = listOfNotNull(shot.savedImage) + shot.crops)
    }

    private suspend fun switching(host: CameraHost): CaseOutcome {
        val modes = host.modes.filter { it != ShootingMode.PANORAMA }
        val times = linkedMapOf<String, Long>()
        val failed = mutableListOf<String>()
        for (m in modes + modes.first()) {
            val t = host.switchTo(m)
            if (t == null) failed += m.label else times["to_${m.name.lowercase(Locale.US)}"] = t
            // Two misses with no switch at all: the camera is not answering, so stop here.
            if (times.isEmpty() && failed.size >= 2) break
        }
        val avg = if (times.isEmpty()) Double.NaN else times.values.average()
        val worst = times.maxByOrNull { it.value }
        val problems = mutableListOf<String>()
        var status = CaseStatus.PASS
        var sev: Severity? = null
        if (failed.isNotEmpty()) { problems += "Never ready after switching to ${failed.joinToString()}"; status = CaseStatus.FAIL; sev = Severity.P1 }
        times.filterValues { it > 2_500 }.forEach { (k, v) -> problems += "Switch ${k.removePrefix("to_")} took $v ms"; if (status == CaseStatus.PASS) { status = CaseStatus.WARN; sev = Severity.P2 } }
        val actual = "%d switches, %.0f ms on average".format(Locale.US, times.size, avg) + (worst?.let { ", slowest ${it.key.removePrefix("to_")} at ${it.value} ms" } ?: "")
        val metrics = linkedMapOf("average_ms" to avg, "switches" to times.size.toDouble())
        if (times.isEmpty() && failed.isNotEmpty()) metrics[UNREACHABLE] = 1.0
        return CaseOutcome(Judgement(status, sev, actual, problems, emptyList(), metrics), times)
    }

    private fun panorama(host: CameraHost): CaseOutcome =
        if (ShootingMode.PANORAMA in host.modes) {
            CaseOutcome(Judgement(CaseStatus.PASS, null, "Panorama is on the mode strip", emptyList(), listOf("The sweep needs the phone to turn: test it by hand"), emptyMap()))
        } else {
            CaseOutcome(Judgement(CaseStatus.WARN, Severity.P3, "Panorama isn't offered", listOf("Panorama is missing from the mode strip"), emptyList(), emptyMap()))
        }
}
