package com.presetcam.domain.selftest

import com.presetcam.domain.CaptureMode
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.ShootingMode
import java.util.Locale
import kotlin.math.roundToLong

/** One photo the self-test asks the camera for. Null fields keep what the camera has. */
data class PhotoRequest(
    val mode: ShootingMode? = null,
    val zoom: Float? = null,
    val presetId: String? = null,
    val front: Boolean = false,
    /** Only the timings: no copy, crops or full-size record (the stress run). */
    val light: Boolean = false,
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
}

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

    /** ISO times seconds below this (ISO 100 at 1/500 s is 0.2) is an exposure for a bright subject. */
    internal const val BRIGHT_EXPOSURE: Double = 0.2

    /** How long a save may take in each mode before it is worth a look. */
    fun budgetMs(mode: ShootingMode?): Long = when (mode) {
        ShootingMode.NIGHT -> 6_000
        ShootingMode.RAW_HDR -> 5_000
        ShootingMode.PORTRAIT, ShootingMode.BEAUTY -> 3_000
        ShootingMode.AUTO -> 2_500
        else -> 1_500
    }

    suspend fun run(case: TestCase, host: CameraHost?): CaseOutcome {
        if (host == null) return CaseOutcome.skip("The camera screen was not open", "Open the camera once (camera permission) and run again")
        if (!host.awaitReady(READY_MS)) {
            return CaseOutcome(Judgement(CaseStatus.FAIL, case.severity, "The camera was not ready within ${READY_MS / 1000} s", listOf("The camera did not open"), emptyList(), mapOf("silent" to 1.0, UNREACHABLE to 1.0)))
        }
        return when (case.exec) {
            CaseExec.CAMERA_PHOTO -> photo(case, host)
            CaseExec.CAMERA_FRONT -> front(case, host)
            CaseExec.CAMERA_VIDEO -> video(case, host)
            CaseExec.CAMERA_SWITCH -> switching(host)
            CaseExec.CAMERA_PANORAMA -> panorama(host)
            CaseExec.PRESET_SHOT -> presetShot(case, host)
            else -> CaseOutcome.skip("Not a camera case", "Wrong runner")
        }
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
        return judgeShot(case, "${mode.label} at ${FullTestPlan.zoomLabel(zoom)}", host.photo(PhotoRequest(mode = mode, zoom = zoom, presetId = BASE_PRESET)), budgetMs(mode), zoom)
    }

    private suspend fun front(case: TestCase, host: CameraHost): CaseOutcome {
        if (!host.hasFront) return CaseOutcome.skip("No front camera found", "The phone reports no front lens")
        return judgeShot(case, "Front camera", host.photo(PhotoRequest(mode = ShootingMode.PHOTO, zoom = 1f, front = true, presetId = BASE_PRESET)), budgetMs(ShootingMode.PHOTO), null)
    }

    private suspend fun presetShot(case: TestCase, host: CameraHost): CaseOutcome {
        val id = case.params.getValue("preset")
        val preset = DefaultPresets.ALL.first { it.id == id }
        if (preset.mode == CaptureMode.VIDEO) {
            val mode = if (ShootingMode.VIDEO in host.modes) ShootingMode.VIDEO else host.modes.firstOrNull { it.isVideo }
                ?: return CaseOutcome.skip("No video mode on this phone", "The phone offers no video mode")
            return judgeClip(case, preset.name, host.video(VideoRequest(mode, 2, presetId = id)))
        }
        return judgeShot(case, preset.name, host.photo(PhotoRequest(presetId = id)), budgetMs(null).coerceAtLeast(2_500), null, brightExposure(preset.exposure))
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

    private fun judgeShot(case: TestCase, what: String, shot: PhotoShot, budget: Long, zoom: Float?, brightExposure: String? = null): CaseOutcome {
        val pic = shot.picture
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
        return CaseOutcome(j.copy(remarks = j.remarks + extra, metrics = metrics), shot.timings, savedImages = listOfNotNull(shot.savedImage) + shot.crops)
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
