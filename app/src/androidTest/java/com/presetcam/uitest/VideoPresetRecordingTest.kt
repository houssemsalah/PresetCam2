package com.presetcam.uitest

import android.Manifest
import android.content.ContentUris
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.presetcam.MainActivity
import com.presetcam.PresetCamApp
import com.presetcam.camera.RecordingState
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.ExposurePlan
import com.presetcam.domain.PlanWarning
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.VideoQuality
import com.presetcam.ui.CameraViewModel
import java.io.File
import java.util.Locale
import java.util.regex.Pattern
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records a short clip with every built-in video preset and reads the saved file back
 * (register cases P24, P26–P31, P40–P43, V02 and V08).
 *
 * The app records the way a person would make it: the preset is picked in the strip, the
 * shutter is tapped once to start ("Start recording") and tapped again to stop ("Stop
 * recording"); see CameraViewModel.shutter, which toggles on each tap for CaptureMode.VIDEO.
 *
 * Each file is checked for: a video track (H.264 or HEVC), a duration over 1 s, its size, its
 * frame rate (nominal and measured from the samples), an audio track when the preset records
 * sound, the HDR transfer when the plan records HLG, and the bitrate.
 *
 * The emulator's virtual camera can't do 4K, 120/240 fps or HLG. A preset passes there only if
 * a valid file was saved and the downgrade is visible to the user: a planner warning, the
 * apply-time note, the app's own read-back notice ("Video read-back: … planned …") or its
 * fallback log line. A silent downgrade, no file, a short file, a crash or a recording that
 * doesn't stop is a failure. Every preset is reported on its own row in
 * video-presets/summary.md, and the test fails once at the end with the full list.
 */
@RunWith(AndroidJUnit4::class)
class VideoPresetRecordingTest {
    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device: UiDevice = UiDevice.getInstance(instrumentation)
    private val section = "video-presets"
    private val appPackage: String = Gallery.target.packageName
    private val failures = mutableListOf<String>()
    private var index = 0
    private lateinit var scenario: ActivityScenario<MainActivity>

    /** Normal-speed presets (register case id to preset). */
    @Test
    fun normalSpeedPresets() = recordAll(
        "Normal-speed video presets",
        listOf(
            "P24" to DefaultPresets.REELS,
            "P26" to DefaultPresets.CINEMATIC_24,
            "P27" to DefaultPresets.CINEMATIC_FLAT,
            "P28" to DefaultPresets.CINEMATIC_NIGHT,
            "P29" to DefaultPresets.SMOOTH_60,
            "P40" to DefaultPresets.CINEMATIC_MONO,
            "P41" to DefaultPresets.CINEMATIC_FILM,
            "P42" to DefaultPresets.HDR_60,
            "P43" to DefaultPresets.VLOG_WALK,
        ),
    )

    /** Slow motion runs on its own high-speed path (Camera2), so it gets its own emulator. */
    @Test
    fun slowMotionPresets() = recordAll(
        "Slow-motion presets",
        listOf(
            "P30" to DefaultPresets.SLOW_MO_240,
            "P31" to DefaultPresets.SLOW_MO_120,
        ),
    )

    private fun recordAll(title: String, presets: List<Pair<String, CameraPreset>>) {
        Gallery.note(section, "\n# $title on the emulator (API ${android.os.Build.VERSION.SDK_INT})\n")
        Gallery.note(section, "| Case | Preset | Asked | Plan | File | Audio | Transfer | Bitrate | Verdict | Notes |")
        Gallery.note(section, "|---|---|---|---|---|---|---|---|---|---|")
        scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            waitFor("camera ready", 40_000) { camera().uiState.value.cameraReady }
            pause(2500)
            presets.forEach { (case, preset) -> recordOne(case, preset) }
        } finally {
            Gallery.note(section, "\n${failures.size} of ${presets.size} preset(s) failed.")
            runCatching { if (camera().recording.value is RecordingState.Recording) stopRecording() }
            scenario.close()
        }
        assertTrue("Video presets failed:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    // ---------------------------------------------------------------- one preset

    private class Row(val case: String, val preset: CameraPreset) {
        var plan = "?"
        var file = "no file"
        var audio = "?"
        var transfer = "?"
        var bitrate = "?"
        val problems = mutableListOf<String>()
        val notes = mutableListOf<String>()
    }

    private fun recordOne(case: String, preset: CameraPreset) {
        val row = Row(case, preset)
        val crashesBefore = diagnostics().counts.value.crashes
        val mark = timeline().size
        val startedWall = System.currentTimeMillis()
        try {
            ensureAppOpen()
            row.notes += choose(preset)
            waitFor("camera ready with ${preset.name}", 40_000) { camera().uiState.value.cameraReady && camera().uiState.value.plan != null }
            pause(2500)
            val state = camera().uiState.value
            val plan = requireNotNull(state.plan) { "No plan for ${preset.name}" }
            val applyNote = state.message
            row.plan = describePlan(plan)
            if (plan.slowMotion) {
                val streaming = waitUntil(20_000) { camera().highSpeedStreaming.value }
                if (!streaming) row.notes += "high-speed preview did not report streaming within 20 s"
            }
            shot("${preset.id.substringAfter('.')}-ready")

            // Start: one tap on the shutter, as a person would.
            val start = device.wait(Until.findObject(By.desc(Pattern.compile("Start recording.*"))), 10_000)
                // Right after a high-speed or Pro video session starts the shutter can be drawn but missing its
                // label in the accessibility tree; its id is there, and the mode says it records.
                ?: device.findObject(By.res("shutter"))?.takeIf { camera().uiState.value.mode.isVideo }
                ?: error("No 'Start recording' shutter in ${state.mode.label} mode")
            start.click()
            if (!waitUntil(15_000) { camera().recording.value is RecordingState.Recording }) {
                error("Recording did not start within 15 s (message: ${camera().uiState.value.message ?: "none"})")
            }
            pause(RECORD_MS)
            shot("${preset.id.substringAfter('.')}-recording")
            if (!stopRecording()) row.problems += "recording did not stop within 20 s of tapping Stop"

            // The engine logs where it saved the clip ("Recording saved <uri>" / "Slow motion saved <uri>").
            var newLines: List<String> = emptyList()
            val savedUri = run {
                var found: Uri? = null
                waitUntil(40_000) {
                    newLines = timeline().let { if (it.size >= mark) it.drop(mark) else it }
                    found = savedUriIn(newLines)
                    found != null
                }
                found ?: newestVideoSince(startedWall).also { if (it != null) row.notes += "uri found in MediaStore, not in the log" }
            }
            // The app reads the file back itself and shows a notice when it differs from the plan; give it time.
            waitUntil(15_000) {
                newLines = timeline().let { if (it.size >= mark) it.drop(mark) else it }
                newLines.any { "Video read-back" in it } || plan.slowMotion
            }
            shot("${preset.id.substringAfter('.')}-after")

            if (savedUri == null) {
                row.problems += "no video file saved"
            } else {
                inspect(row, preset, plan, savedUri, newLines, applyNote)
            }
            val crashes = diagnostics().counts.value.crashes
            if (crashes > crashesBefore) row.problems += "app recorded ${crashes - crashesBefore} crash(es)"
            if (device.currentPackageName != appPackage) row.problems += "PresetCam left the screen (${device.currentPackageName})"
            newLines.filter { " ERROR " in it || "WARN" in it }.take(4).forEach { row.notes += it.substringAfter("] ").take(160) }
        } catch (e: Throwable) {
            row.problems += "${e.javaClass.simpleName}: ${e.message}"
            runCatching { shot("FAIL-${preset.id.substringAfter('.')}") }
            runCatching { if (camera().recording.value is RecordingState.Recording) stopRecording() }
        }
        val verdict = if (row.problems.isEmpty()) "PASS" else "FAIL"
        if (row.problems.isNotEmpty()) failures += "${row.case} ${preset.name}: ${row.problems.joinToString("; ")}"
        Gallery.note(
            section,
            "| ${row.case} | ${preset.name} | ${asked(preset)} | ${row.plan} | ${row.file} | ${row.audio} | ${row.transfer} | ${row.bitrate} | " +
                "**$verdict**${if (row.problems.isEmpty()) "" else ": " + row.problems.joinToString("; ")} | ${row.notes.joinToString("; ").replace("|", "/")} |",
        )
    }

    /** Reads the saved clip and checks it against the preset and the plan. */
    private fun inspect(row: Row, preset: CameraPreset, plan: ExposurePlan, uri: Uri, log: List<String>, applyNote: String?) {
        val info = readVideo(uri)
        if (info.videoMime == null) {
            row.problems += "file has no video track ($uri)"
            return
        }
        val fpsText = buildString {
            append(info.nominalFps?.let { fmt(it) } ?: "?")
            append(" nominal / ")
            append(info.measuredFps?.let { fmt(it) } ?: "?")
            append(" measured")
        }
        row.file = "${info.width}×${info.height} ${info.videoMime.substringAfter('/')}, ${info.durationMs} ms, $fpsText fps, ${info.sizeBytes / 1024} KiB"
        row.audio = info.audioMime?.substringAfter('/') ?: "none"
        row.transfer = transferName(info.transfer)
        row.bitrate = info.bitrate?.let { "${it / 1000} kb/s" } ?: "?"

        if (info.videoMime != MediaFormat.MIMETYPE_VIDEO_AVC && info.videoMime != MediaFormat.MIMETYPE_VIDEO_HEVC) {
            row.problems += "unexpected video codec ${info.videoMime}"
        }
        if (info.durationMs < 1000) row.problems += "clip is ${info.durationMs} ms long (recorded for $RECORD_MS ms)"
        if (info.sizeBytes <= 0) row.problems += "file is empty"

        // What the user could see about a change: planner warnings, the note shown when the preset
        // was chosen, the app's own read-back of the file, and its fallback log lines.
        val readBack = log.lastOrNull { "Video read-back" in it }
        val readBackDiffers = readBack != null && !readBack.trimEnd().endsWith("as planned")
        val fallbackLog = log.filter { FALLBACK_LOG.matcher(it).find() }
        val warnings = plan.warnings
        fun visible(kind: String, warned: Boolean): Boolean {
            val noted = applyNote?.contains(preset.name) == true
            val how = listOfNotNull(
                if (warned) "plan warning" else null,
                if (readBackDiffers) "read-back notice" else null,
                if (fallbackLog.isNotEmpty()) "fallback log" else null,
                if (noted) "apply note" else null,
            )
            if (how.isNotEmpty()) row.notes += "$kind change shown (" + how.joinToString() + ")"
            return how.isNotEmpty()
        }
        readBack?.let { row.notes += it.substringAfter("] ").take(200) }

        // Size: the short side of the frame against the asked quality.
        val shortSide = min(info.width, info.height)
        val askedSide = shortSide(preset.video.quality)
        if (shortSide < askedSide * 0.9) {
            val warned = warnings.any { it is PlanWarning.VideoQualityFallback }
            if (!visible("size", warned)) row.problems += "silent size downgrade: asked ${preset.video.quality} (${askedSide}p), saved ${shortSide}p"
        }

        // Frame rate. Slow motion is written for 30 fps playback, so its file reads about 30.
        val fileFps = info.nominalFps ?: info.measuredFps
        val expectedFileFps = if (plan.slowMotion) SLOW_MOTION_PLAYBACK_FPS else preset.video.fps.toDouble()
        if (fileFps == null) {
            row.problems += "frame rate unreadable"
        } else if (fileFps < expectedFileFps * 0.8 || fileFps > expectedFileFps * 1.25) {
            val warned = warnings.any { it is PlanWarning.FpsFallback || it == PlanWarning.SlowMotionAutoOnly }
            if (!visible("frame-rate", warned)) row.problems += "silent frame-rate change: asked ${preset.video.fps}, file ${fmt(fileFps)} fps"
        }
        if (preset.video.fps > SLOW_MOTION_PLAYBACK_FPS * 2 && !plan.slowMotion) {
            val warned = warnings.any { it is PlanWarning.FpsFallback || it == PlanWarning.SlowMotionAutoOnly }
            if (!visible("slow-motion", warned)) row.problems += "slow motion dropped without a word (plan is not slow motion)"
        }
        info.measuredFps?.let { m ->
            if (info.nominalFps != null && m < info.nominalFps * 0.6) row.notes += "measured ${fmt(m)} fps is well under the nominal ${fmt(info.nominalFps)} (emulator encoder dropping frames?)"
        }

        // Sound: presets that record audio must save an audio track (RECORD_AUDIO is granted).
        if (preset.video.audio && plan.preset.video.audio && !plan.slowMotion && info.audioMime == null) {
            row.problems += "no audio track although the preset records sound"
        }
        if (!preset.video.audio && info.audioMime != null) row.notes += "audio track present although the preset records none"

        // HDR: an HLG plan must save HLG; an HDR preset that can't must say so.
        val askedHdr = preset.options.hdrVideo == true
        if (plan.hdrVideo && info.transfer != MediaFormat.COLOR_TRANSFER_HLG) {
            row.problems += "plan records HLG but the file's transfer is ${transferName(info.transfer)}"
        }
        if (askedHdr && !plan.hdrVideo) {
            val warned = warnings.any { it == PlanWarning.HdrVideoUnavailable }
            if (!visible("HDR", warned)) row.problems += "HDR asked, SDR saved, and nothing said so"
        }

        // A frame of the clip, for whoever reviews the run.
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(Gallery.target, uri)
                retriever.getFrameAtTime(min(1_000_000L, info.durationMs * 500L))?.let {
                    Gallery.save(section, String.format(Locale.US, "%03d-%s-frame", ++index, preset.id.substringAfter('.')), Gallery.fit(it, 1280))
                }
            } finally {
                retriever.release()
            }
        }
    }

    private class VideoInfo(
        val videoMime: String?,
        val audioMime: String?,
        val width: Int,
        val height: Int,
        val durationMs: Long,
        val nominalFps: Double?,
        val measuredFps: Double?,
        val transfer: Int?,
        val bitrate: Int?,
        val sizeBytes: Long,
    )

    private fun readVideo(uri: Uri): VideoInfo {
        val resolver = Gallery.target.contentResolver
        val size = runCatching { resolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L }.getOrDefault(-1L)
        val extractor = MediaExtractor()
        var videoMime: String? = null
        var audioMime: String? = null
        var width = 0
        var height = 0
        var nominal: Double? = null
        var transfer: Int? = null
        var measured: Double? = null
        var durationUs = 0L
        try {
            extractor.setDataSource(Gallery.target, uri, null)
            var videoTrack = -1
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") && videoTrack < 0) {
                    videoTrack = i
                    videoMime = mime
                    width = format.getInteger(MediaFormat.KEY_WIDTH)
                    height = format.getInteger(MediaFormat.KEY_HEIGHT)
                    if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        nominal = try {
                            format.getInteger(MediaFormat.KEY_FRAME_RATE).toDouble()
                        } catch (e: ClassCastException) {
                            format.getFloat(MediaFormat.KEY_FRAME_RATE).toDouble()
                        }
                    }
                    if (format.containsKey(MediaFormat.KEY_COLOR_TRANSFER)) transfer = format.getInteger(MediaFormat.KEY_COLOR_TRANSFER)
                    if (format.containsKey(MediaFormat.KEY_DURATION)) durationUs = format.getLong(MediaFormat.KEY_DURATION)
                } else if (mime.startsWith("audio/") && audioMime == null) {
                    audioMime = mime
                }
            }
            if (videoTrack >= 0) {
                extractor.selectTrack(videoTrack)
                var count = 0
                var first = -1L
                var last = -1L
                while (true) {
                    val t = extractor.sampleTime
                    if (t < 0) break
                    if (first < 0) first = t
                    last = max(last, t)
                    count++
                    if (!extractor.advance()) break
                }
                if (count > 1 && last > first) measured = (count - 1) * 1_000_000.0 / (last - first)
            }
        } finally {
            extractor.release()
        }
        var bitrate: Int? = null
        var durationMs = durationUs / 1000
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(Gallery.target, uri)
            bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { durationMs = it }
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rotation % 180 != 0) {
                val w = width
                width = height
                height = w
            }
        } catch (e: RuntimeException) {
            // MediaExtractor's values stand.
        } finally {
            retriever.release()
        }
        return VideoInfo(videoMime, audioMime, width, height, durationMs, nominal, measured, transfer, bitrate, size)
    }

    // ---------------------------------------------------------------- choosing a preset

    /** Picks [preset] in the strip like a person; sets it directly (and says so) if the chip can't be reached. */
    private fun choose(preset: CameraPreset): String {
        selectVideoMode()
        if (camera().uiState.value.selectedPresetId == preset.id) return "already selected"
        val chip = findInStrip(preset.name)
        if (chip != null) {
            runCatching { chip.click() }
            if (waitUntil(8_000) { camera().uiState.value.selectedPresetId == preset.id }) return "picked in the strip"
        }
        camera().let { vm -> onMain { vm.selectPreset(preset.id) } }
        if (!waitUntil(8_000) { camera().uiState.value.selectedPresetId == preset.id }) error("Could not select ${preset.name}")
        return "chip not reachable in the strip; selected directly"
    }

    private fun selectVideoMode() {
        if (camera().uiState.value.mode.isVideo) return
        val label = device.findObject(By.text(ShootingMode.VIDEO.label.uppercase()))
        if (label != null) label.click() else camera().let { vm -> onMain { vm.setShootingMode(ShootingMode.VIDEO) } }
        waitFor("video mode", 8_000) { camera().uiState.value.mode.isVideo }
        waitFor("camera ready in video", 30_000) { camera().uiState.value.cameraReady }
        pause(2000)
    }

    /** Swipes the preset strip each way until [name] shows. */
    private fun findInStrip(name: String): UiObject2? {
        device.findObject(By.text(name))?.let { return it }
        val names = camera().uiState.value.visiblePresets.map { it.name }
        val y = names.firstNotNullOfOrNull { n -> runCatching { device.findObject(By.text(n))?.visibleCenter?.y }.getOrNull() } ?: return null
        val w = device.displayWidth
        for (forward in listOf(true, false)) {
            repeat(10) {
                device.findObject(By.text(name))?.let { return it }
                if (forward) device.swipe((w * 0.8).toInt(), y, (w * 0.3).toInt(), y, 20)
                else device.swipe((w * 0.3).toInt(), y, (w * 0.8).toInt(), y, 20)
                pause(500)
            }
        }
        return device.findObject(By.text(name))
    }

    // ---------------------------------------------------------------- recording helpers

    /** Taps Stop (or the shutter by the view model if the button isn't found); true once the recorder is idle. */
    private fun stopRecording(): Boolean {
        val stop = device.wait(Until.findObject(By.desc(Pattern.compile("Stop recording.*"))), 5_000)
        if (stop != null) {
            runCatching { stop.click() }
        } else {
            Gallery.note(section, "- Note: no 'Stop recording' button found while recording; stopped through the shutter action")
            camera().let { vm -> onMain { vm.shutter(withAudio = true) } }
        }
        if (waitUntil(20_000) { camera().recording.value !is RecordingState.Recording }) return true
        // Stuck: try once more so the next preset starts clean.
        camera().let { vm -> onMain { vm.shutter(withAudio = true) } }
        waitUntil(10_000) { camera().recording.value !is RecordingState.Recording }
        return false
    }

    private fun savedUriIn(lines: List<String>): Uri? {
        for (line in lines.asReversed()) {
            val m = SAVED.matcher(line)
            if (m.find()) return runCatching { Uri.parse(m.group(1)) }.getOrNull()
        }
        return null
    }

    private fun newestVideoSince(wallMs: Long): Uri? {
        Gallery.target.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.DATE_ADDED),
            null,
            null,
            "${MediaStore.Video.Media.DATE_ADDED} DESC",
        )?.use { c ->
            if (c.moveToFirst() && c.getLong(1) >= wallMs / 1000 - 2) {
                return ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
            }
        }
        return null
    }

    private fun timeline(): List<String> =
        diagnostics().report().substringAfter("## Event timeline (oldest first)", "").lines().filter { it.isNotBlank() }

    private fun ensureAppOpen() {
        if (device.currentPackageName == appPackage) return
        Gallery.note(section, "- Note: PresetCam was not in front (${device.currentPackageName}); relaunched it")
        runCatching { scenario.close() }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("camera after relaunch", 40_000) { camera().uiState.value.cameraReady }
        pause(2000)
    }

    // ---------------------------------------------------------------- text

    private fun asked(p: CameraPreset): String =
        "${p.video.quality.name}@${p.video.fps}${if (p.video.audio) " +audio" else ""}${if (p.options.hdrVideo == true) " HDR" else ""}"

    private fun describePlan(plan: ExposurePlan): String {
        val v = plan.preset.video
        val flags = listOfNotNull(
            if (plan.slowMotion) "slow-mo" else null,
            if (plan.hdrVideo) "HLG" else null,
            plan.stabilization.name.takeIf { it != "OFF" },
        )
        val warnings = plan.warnings.filter {
            it is PlanWarning.FpsFallback || it is PlanWarning.VideoQualityFallback || it == PlanWarning.HdrVideoUnavailable ||
                it == PlanWarning.SlowMotionAutoOnly || it is PlanWarning.StabilizationUnavailable
        }
        return "${v.quality.name}@${v.fps}" + (if (flags.isEmpty()) "" else " " + flags.joinToString(" ")) +
            (if (warnings.isEmpty()) "" else " ⚠ " + warnings.joinToString(", ").replace("|", "/"))
    }

    private fun shortSide(q: VideoQuality): Int = when (q) {
        VideoQuality.SD -> 480
        VideoQuality.HD -> 720
        VideoQuality.FHD -> 1080
        VideoQuality.UHD -> 2160
    }

    private fun transferName(t: Int?): String = when (t) {
        null -> "unset"
        MediaFormat.COLOR_TRANSFER_HLG -> "HLG"
        MediaFormat.COLOR_TRANSFER_ST2084 -> "PQ"
        MediaFormat.COLOR_TRANSFER_SDR_VIDEO -> "SDR"
        MediaFormat.COLOR_TRANSFER_LINEAR -> "linear"
        else -> "code $t"
    }

    private fun fmt(v: Double): String = String.format(Locale.US, "%.1f", v)

    // ---------------------------------------------------------------- plumbing

    private fun shot(name: String) {
        device.waitForIdle(2_000)
        val label = String.format(Locale.US, "%03d-%s", ++index, name)
        repeat(5) {
            instrumentation.uiAutomation.takeScreenshot()?.let { Gallery.save(section, label, it); return }
            pause(400)
        }
        device.takeScreenshot(File(Gallery.dir(section), "$label.png"))
    }

    private fun waitUntil(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            if (runCatching(condition).getOrDefault(false)) return true
            pause(250)
        }
        return runCatching(condition).getOrDefault(false)
    }

    private fun waitFor(what: String, timeoutMs: Long, condition: () -> Boolean) {
        if (!waitUntil(timeoutMs, condition)) error("Timed out after ${timeoutMs / 1000}s waiting for $what")
    }

    private fun pause(ms: Long) = SystemClock.sleep(ms)

    private fun onMain(block: () -> Unit) = instrumentation.runOnMainSync(block)

    private fun camera(): CameraViewModel {
        var vm: CameraViewModel? = null
        scenario.onActivity { activity ->
            vm = ViewModelProvider(activity, CameraViewModel.factory((activity.application as PresetCamApp).container))[CameraViewModel::class.java]
        }
        return requireNotNull(vm)
    }

    private fun diagnostics(): DiagnosticsLog = (Gallery.target.applicationContext as PresetCamApp).container.diagnostics

    private companion object {
        const val RECORD_MS = 3500L
        const val SLOW_MOTION_PLAYBACK_FPS = 30.0

        /** "Recording saved <uri> after …" or "Slow motion saved <uri>". */
        val SAVED: Pattern = Pattern.compile("(?:Recording|Slow motion) saved (\\S+)")

        /** The engine's own fallback lines (CameraEngine): the user sees these as notices or in the report. */
        val FALLBACK_LOG: Pattern = Pattern.compile("fell back|Slow-motion session rejected|No camera lists|Slow motion unsupported|uses Camera2")
    }
}
