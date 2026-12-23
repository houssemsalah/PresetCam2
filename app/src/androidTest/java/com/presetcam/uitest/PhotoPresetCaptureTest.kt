package com.presetcam.uitest

import android.Manifest
import android.content.ContentUris
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.presetcam.MainActivity
import com.presetcam.PresetCamApp
import com.presetcam.camera.LensFacing
import com.presetcam.camera.RecordingState
import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.ShootingMode
import com.presetcam.ui.CameraViewModel
import java.io.File
import java.util.regex.Pattern
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Register photo preset cases on the emulator: each preset is chosen from the preset strip the
 * way a person would, a photo is taken, and the saved files are checked (JPEG decodes, plausible
 * size, EXIF orientation and camera model, the app's "PresetCam preset: <name>" tag, a DNG for
 * RAW presets or the planner's documented fallback when this camera has no RAW).
 *
 * Back camera: P01 P02 P04 P06 P10 P11 P12 P14 P15 P16 P44 P46 P47 P48 P51.
 * Front camera: P18 P21 P23 (photo) and P25 (Vlog selfie, a short front video).
 * C17: long-press on a strip chip stars and unstars a preset, in both directions.
 *
 * The emulator's camera is a virtual scene: this proves the pipeline saves a correct file for
 * every preset, not how good the S25 Ultra's photos look. Results go to
 * ui-gallery/preset-captures/summary.md; all failures are collected and asserted at the end.
 */
@RunWith(AndroidJUnit4::class)
class PhotoPresetCaptureTest {
    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device: UiDevice = UiDevice.getInstance(instrumentation)
    private val section = "preset-captures"
    private var index = 0
    private val failures = mutableListOf<String>()
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Test
    fun backCameraPresets() = run("Back camera photo presets") {
        BACK_CASES.forEach { (case, id) -> photoCase(case, preset(id)) }
    }

    @Test
    fun frontCameraPresets() = run("Front camera presets") {
        if (!camera().uiState.value.hasFrontCamera) {
            failures += "the emulator reports no front camera"
            return@run
        }
        FRONT_PHOTO_CASES.forEach { (case, id) -> photoCase(case, preset(id)) }
        videoCase("P25", preset(DefaultPresets.ALL.first { it.name == "Vlog selfie" }.id))
    }

    @Test
    fun favouriteLongPress() = run("C17 favourite long-press") {
        // The app reopens on the camera of the last preset (R-074): the strip cases are on the back camera.
        if (camera().uiState.value.facing == LensFacing.FRONT) {
            onMain { camera().selectPreset(DefaultPresets.DAILY.id) }
            waitFor("back camera ready", 45_000) { camera().uiState.value.facing == LensFacing.BACK && camera().uiState.value.cameraReady }
            pause(1500)
        }
        // Unfavourite -> favourite on a preset that is not starred by default, then back.
        val plain = DefaultPresets.ALL.first { it.mode == CaptureMode.PHOTO && it.facing == CameraFacing.BACK && !it.favourite }
        toggleByLongPress("C17", plain, expectFavourite = true)
        toggleByLongPress("C17", plain, expectFavourite = false)
        // Favourite -> unfavourite on a starred one, then restore its star.
        val starred = DefaultPresets.ALL.first { it.mode == CaptureMode.PHOTO && it.facing == CameraFacing.BACK && it.favourite }
        toggleByLongPress("C17", starred, expectFavourite = false)
        toggleByLongPress("C17", starred, expectFavourite = true)
    }

    // ---------------------------------------------------------------- cases

    private fun run(title: String, block: () -> Unit) {
        Gallery.note(section, "\n## $title\n")
        Gallery.note(section, "| Case | Preset | Camera | Strip | Files saved | Dimensions | Preset tag | Verdict | Note |")
        Gallery.note(section, "|---|---|---|---|---|---|---|---|---|")
        scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            waitFor("camera ready", 45_000) { camera().uiState.value.cameraReady }
            pause(2500)
            block()
        } catch (e: Throwable) {
            failures += "$title stopped: ${e.javaClass.simpleName}: ${e.message}"
            runCatching { shot("FAIL-stopped") }
        } finally {
            Gallery.note(section, "\n${failures.size} failure(s) in \"$title\".")
            failures.forEach { Gallery.note(section, "- $it") }
            runCatching { scenario.close() }
        }
        assertTrue("$title: ${failures.joinToString("; ")}", failures.isEmpty())
    }

    private fun photoCase(case: String, preset: CameraPreset) {
        val problems = mutableListOf<String>()
        val notes = mutableListOf<String>()
        var strip = "-"
        var saved = "-"
        var dims = "-"
        var tag = "-"
        try {
            dismissSystemDialogs()
            val errorsBefore = camera().diagnosticsCounts.value
            strip = choose(preset)
            val plan = camera().uiState.value.plan
            val rawWanted = preset.photoFormat.includesRaw
            val rawPlanned = plan?.preset?.photoFormat?.includesRaw == true
            if (rawWanted && !rawPlanned) notes += "RAW fallback: this camera has no RAW, planner saves ${plan?.preset?.photoFormat ?: "?"}"
            camera().uiState.value.message?.let { notes += "message: ${it.take(140)}" }
            shot("$case-ready")

            val known = presetCamImages().map { it.id }.toSet()
            val before = camera().uiState.value.lastCapture
            val started = SystemClock.elapsedRealtime()
            click(By.desc(Pattern.compile("Take photo.*")))
            // Merging modes render in software on the emulator: allow two minutes.
            waitFor("photo saved", 120_000) { camera().uiState.value.lastCapture != before && !camera().uiState.value.busy }
            val ms = SystemClock.elapsedRealtime() - started
            pause(1500)
            shot("$case-saved")
            val fresh = presetCamImages().filter { it.id !in known }
            saved = if (fresh.isEmpty()) "none" else fresh.joinToString(" + ") { it.mime.substringAfter('/') } + " in ${ms / 1000.0}s"
            if (fresh.isEmpty()) problems += "no new file in Pictures/PresetCam"

            val jpegs = fresh.filter { it.mime == "image/jpeg" && !it.name.contains("_BEST") && !it.name.contains("_original") }
            val dngs = fresh.filter { it.mime == "image/x-adobe-dng" }
            if (preset.photoFormat.includesProcessed && jpegs.isEmpty()) problems += "no JPEG saved"
            if (rawPlanned && dngs.isEmpty()) {
                // A camera that lists RAW but cannot write a DNG (the emulator): the app keeps the
                // JPEG and says so. Without that visible note, a missing DNG is a failure.
                val said = camera().uiState.value.message.orEmpty()
                if (said.contains("RAW (DNG)")) notes += "RAW fallback after capture: ${said.take(140)}"
                else problems += "RAW planned but no DNG saved, and the app did not say why"
            }
            dngs.forEach { dng -> if (size(dng.uri) <= 0L) problems += "empty DNG ${dng.name}" }

            jpegs.firstOrNull()?.let { jpeg ->
                val bytes = size(jpeg.uri)
                if (bytes <= 0L) problems += "empty JPEG"
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                Gallery.target.contentResolver.openInputStream(jpeg.uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                dims = "${bounds.outWidth}×${bounds.outHeight}"
                val longSide = max(bounds.outWidth, bounds.outHeight)
                val shortSide = min(bounds.outWidth, bounds.outHeight)
                if (shortSide < MIN_SIDE) problems += "JPEG does not decode or is too small ($dims)"
                else if (longSide.toFloat() / shortSide > MAX_ASPECT) problems += "implausible aspect $dims"
                Gallery.target.contentResolver.openInputStream(jpeg.uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    if (exif.getAttribute(ExifInterface.TAG_ORIENTATION) == null) problems += "no EXIF orientation"
                    if (exif.getAttribute(ExifInterface.TAG_MODEL) == null && exif.getAttribute(ExifInterface.TAG_MAKE) == null) problems += "no EXIF make/model"
                    val description = exif.getAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION)
                    val expected = "PresetCam preset: ${plan?.preset?.name ?: preset.name}"
                    tag = description ?: "missing"
                    if (description != expected) problems += "preset tag '${description ?: "missing"}', expected '$expected'"
                }
                copyOut(jpeg.uri, "$case-${slug(preset.name)}.jpg")
            }

            val errorsAfter = camera().diagnosticsCounts.value
            if (errorsAfter.crashes > errorsBefore.crashes) problems += "app recorded ${errorsAfter.crashes - errorsBefore.crashes} crash(es)"
            if (errorsAfter.errors > errorsBefore.errors) problems += "app logged ${errorsAfter.errors - errorsBefore.errors} new error(s): ${lastErrors()}"
            if (device.currentPackageName != APP_PACKAGE) problems += "PresetCam left the screen (${device.currentPackageName})"
        } catch (e: Throwable) {
            problems += "${e.javaClass.simpleName}: ${e.message}" + (runCatching { camera().uiState.value.message }.getOrNull()?.let { " (app says: ${it.take(160)})" } ?: "")
            runCatching { shot("$case-FAIL") }
            recover()
        }
        row(case, preset, strip, saved, dims, tag, problems, notes)
    }

    private fun videoCase(case: String, preset: CameraPreset) {
        val problems = mutableListOf<String>()
        val notes = mutableListOf<String>()
        var strip = "-"
        var saved = "-"
        var dims = "-"
        try {
            dismissSystemDialogs()
            val errorsBefore = camera().diagnosticsCounts.value
            if (!camera().uiState.value.mode.isVideo) selectMode(ShootingMode.VIDEO)
            strip = choose(preset)
            camera().uiState.value.message?.let { notes += "message: ${it.take(140)}" }
            shot("$case-ready")
            val before = newestVideo()
            click(By.desc(Pattern.compile("Start recording.*")))
            waitFor("recording to start", 15_000) { camera().recording.value is RecordingState.Recording }
            pause(4000)
            shot("$case-recording")
            // While the timer ticks, the accessibility tree can miss the Stop button for a moment:
            // fall back to the shutter action the button runs, and say so.
            val stop = device.wait(Until.findObject(By.desc(Pattern.compile("Stop recording.*"))), 8_000)
            if (stop != null) stop.click() else {
                notes += "Stop button not in the accessibility tree; stopped through the shutter action"
                camera().let { vm -> onMain { vm.shutter(withAudio = true) } }
            }
            waitFor("recording to stop", 20_000) { camera().recording.value !is RecordingState.Recording }
            waitFor("video saved", 30_000) { newestVideo().let { it != null && it != before } }
            pause(1500)
            val video = requireNotNull(newestVideo())
            val bytes = size(video)
            val retriever = MediaMetadataRetriever()
            try {
                Gallery.target.contentResolver.openFileDescriptor(video, "r")?.use { fd ->
                    retriever.setDataSource(fd.fileDescriptor)
                    val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    dims = "${w}×$h, ${duration / 1000.0}s"
                    if (w == null || h == null) problems += "video has no video track"
                    if (duration < MIN_VIDEO_MS) problems += "video only ${duration} ms long"
                }
            } finally {
                retriever.release()
            }
            saved = "mp4 ${bytes / 1024} KB"
            if (bytes <= 0L) problems += "empty video"
            copyOut(video, "$case-${slug(preset.name)}.mp4")
            val errorsAfter = camera().diagnosticsCounts.value
            if (errorsAfter.crashes > errorsBefore.crashes) problems += "app recorded a crash"
            if (errorsAfter.errors > errorsBefore.errors) problems += "app logged ${errorsAfter.errors - errorsBefore.errors} new error(s): ${lastErrors()}"
        } catch (e: Throwable) {
            problems += "${e.javaClass.simpleName}: ${e.message}" + (runCatching { camera().uiState.value.message }.getOrNull()?.let { " (app says: ${it.take(160)})" } ?: "")
            runCatching { shot("$case-FAIL") }
            recover()
        }
        row(case, preset, strip, saved, dims, "-", problems, notes)
    }

    /**
     * Stars or unstars [preset]: a long press on its strip chip when it is on the strip, otherwise
     * the star button on its card in the "All" browser. Then checks the strip itself: a favourite
     * is always on it, an unstarred preset only while it is the one in use.
     */
    private fun toggleByLongPress(case: String, preset: CameraPreset, expectFavourite: Boolean) {
        val what = "${preset.name} → ${if (expectFavourite) "favourite" else "not favourite"}"
        try {
            if (camera().uiState.value.mode.isVideo) selectMode(ShootingMode.PHOTO)
            showPresetStrip()
            val onStrip = device.findObject(By.res(stripTag(preset)))
            val how: String
            if (onStrip != null) {
                onStrip.longClick()
                how = "long-press"
            } else {
                openBrowserOn(preset)
                val star = if (expectFavourite) "Add ${preset.name} to favourites" else "Remove ${preset.name} from favourites"
                (device.wait(Until.findObject(By.desc(star)), 5_000) ?: error("star button '$star' not in the browser")).click()
                how = "browser star"
            }
            waitFor("favourite to become $expectFavourite", 8_000) {
                camera().presets.value.firstOrNull { it.id == preset.id }?.favourite == expectFavourite
            }
            closeBrowser()
            val inUse = camera().uiState.value.selectedPresetId == preset.id
            val shouldShow = expectFavourite || inUse
            // A chip leaving the strip animates out and stays in the tree until it has gone: wait for that.
            val shown = if (shouldShow) device.wait(Until.findObject(By.res(stripTag(preset))), 5_000) != null
            else device.wait(Until.gone(By.res(stripTag(preset))), 5_000) != true
            if (shown != (expectFavourite || inUse)) {
                error(if (shown) "still on the strip after unstarring" else "not on the strip after starring")
            }
            shot("$case-${slug(preset.name)}-${if (expectFavourite) "starred" else "unstarred"}")
            Gallery.note(section, "| $case | ${preset.name} | back | $how | - | - | - | PASS | $what |")
        } catch (e: Throwable) {
            failures += "$case $what: ${e.message}"
            Gallery.note(section, "| $case | ${preset.name} | back | - | - | - | - | FAIL | $what: ${e.message} |")
            runCatching { closeBrowser() }
            runCatching { shot("$case-FAIL") }
        }
    }

    private fun row(case: String, preset: CameraPreset, strip: String, saved: String, dims: String, tag: String, problems: List<String>, notes: List<String>) {
        val cameraName = if (preset.facing == CameraFacing.FRONT) "front" else "back"
        val verdict = if (problems.isEmpty()) "PASS" else "FAIL"
        if (problems.isNotEmpty()) failures += "$case ${preset.name}: ${problems.joinToString(", ")}"
        val note = (problems + notes).joinToString("; ").replace("|", "/").ifEmpty { "-" }
        Gallery.note(section, "| $case | ${preset.name} | $cameraName | $strip | $saved | $dims | ${tag.replace("|", "/")} | $verdict | $note |")
    }

    // ---------------------------------------------------------------- choosing a preset

    /**
     * Picks [preset] on the strip: right camera first, "All" opened when only favourites show,
     * then the strip swiped until the chip is on screen. Returns how it was chosen. A chip that
     * can't be reached is chosen through the view model and reported in the Strip column.
     */
    private fun choose(preset: CameraPreset): String {
        val wantFront = preset.facing == CameraFacing.FRONT
        val facing = camera().uiState.value.facing
        if (wantFront && facing != LensFacing.FRONT) {
            click(By.desc("Switch to front camera"))
            waitFor("front camera", 20_000) { camera().uiState.value.facing == LensFacing.FRONT && camera().uiState.value.cameraReady }
            pause(2500)
        } else if (!wantFront && facing == LensFacing.FRONT) {
            click(By.desc("Switch to back camera"))
            waitFor("back camera", 20_000) { camera().uiState.value.facing == LensFacing.BACK && camera().uiState.value.cameraReady }
            pause(2500)
        }
        if (camera().uiState.value.selectedPresetId == preset.id) return "already selected"
        var how = "strip"
        var tapped = false
        for (attempt in 0 until 3) {
            try {
                val chip = findChip(preset) ?: break
                chip.click()
                tapped = true
                break
            } catch (e: StaleObjectException) {
                pause(700)
            }
        }
        if (!tapped || !waitQuietly(6_000) { camera().uiState.value.selectedPresetId == preset.id }) {
            how = "direct (chip not reachable)"
            onMain { camera().selectPreset(preset.id) }
        }
        waitFor("${preset.name} selected", 10_000) { camera().uiState.value.selectedPresetId == preset.id }
        waitFor("camera ready with ${preset.name}", 45_000) { camera().uiState.value.cameraReady }
        pause(3000)
        return how
    }

    /**
     * The control that chooses [preset]: its strip chip (favourites and the preset in use), or else
     * its card in the "All" browser, found with the browser's search.
     */
    private fun findChip(preset: CameraPreset): UiObject2? {
        showPresetStrip()
        device.findObject(By.res(stripTag(preset)))?.let { return it }
        openBrowserOn(preset)
        return device.wait(Until.findObject(By.res("preset_card_${preset.id}")), 5_000)
    }

    private fun stripTag(preset: CameraPreset) = "preset_${preset.id}"

    /** The presets strip is closed by default: open it from the preset mark at the top, else the quick-settings pill. */
    private fun showPresetStrip() {
        if (device.hasObject(By.res("presets_all")) || device.hasObject(By.res("preset_search"))) return
        val mark = device.findObject(By.desc(Pattern.compile("Preset .*Show presets")))
        if (mark != null) {
            mark.click()
        } else {
            if (!device.hasObject(By.res("presets_toggle"))) device.findObject(By.res("quick_unfold"))?.click()
            (device.wait(Until.findObject(By.res("presets_toggle")), 5_000) ?: error("no presets button in the quick settings")).click()
        }
        device.wait(Until.findObject(By.res("presets_all")), 5_000) ?: error("presets strip did not open")
        pause(400)
    }

    /** Opens "All N" and searches for [preset] by name, so its card is on screen. */
    private fun openBrowserOn(preset: CameraPreset) {
        showPresetStrip()
        if (device.findObject(By.res("preset_search")) == null) {
            (device.wait(Until.findObject(By.res("presets_all")), 5_000) ?: error("no 'All' chip on the strip")).click()
        }
        val search = device.wait(Until.findObject(By.res("preset_search")), 5_000) ?: error("preset browser did not open")
        search.click()
        search.text = preset.name
        pause(800)
        device.pressBack() // hide the keyboard; the sheet stays open
        pause(500)
        if (device.findObject(By.res("preset_search")) == null) {
            // Back closed the sheet instead (no keyboard was up): open it again and search.
            device.findObject(By.res("presets_all"))?.click()
            (device.wait(Until.findObject(By.res("preset_search")), 5_000) ?: error("preset browser did not reopen")).text = preset.name
            pause(800)
        }
    }

    /** Closes the "All" browser if it is open. */
    private fun closeBrowser() {
        if (device.findObject(By.res("preset_search")) != null) {
            device.pressBack()
            if (device.findObject(By.res("preset_search")) != null) device.pressBack()
            device.wait(Until.gone(By.res("preset_search")), 3_000)
        }
    }

    private fun selectMode(mode: ShootingMode) {
        if (camera().uiState.value.mode == mode) return
        val label = device.findObject(By.text(mode.label.uppercase()))
        if (label != null) label.click() else onMain { camera().setShootingMode(mode) }
        waitFor("mode ${mode.label}", 8_000) { camera().uiState.value.mode == mode }
        waitFor("camera ready in ${mode.label}", 30_000) { camera().uiState.value.cameraReady }
        pause(2500)
    }

    // ---------------------------------------------------------------- files

    private class Saved(val id: Long, val uri: Uri, val name: String, val mime: String)

    /** Every image in Pictures/PresetCam the app can see, newest first. */
    private fun presetCamImages(): List<Saved> {
        val out = mutableListOf<Saved>()
        Gallery.target.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.MIME_TYPE),
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
            arrayOf("Pictures/PresetCam%"),
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                out += Saved(id, ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id), c.getString(1) ?: "", c.getString(2) ?: "")
            }
        }
        return out
    }

    private fun newestVideo(): Uri? {
        Gallery.target.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Video.Media._ID),
            null,
            null,
            "${MediaStore.Video.Media.DATE_ADDED} DESC",
        )?.use { c ->
            if (c.moveToFirst()) return ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
        }
        return null
    }

    private fun size(uri: Uri): Long =
        runCatching { Gallery.target.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L }.getOrDefault(-1L)

    private fun copyOut(uri: Uri, name: String) {
        runCatching {
            val file = File(Gallery.dir("$section/files"), name)
            Gallery.target.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } }
        }
    }

    /** The end of the app's own diagnostics report, where the newest errors are. */
    private fun lastErrors(): String = runCatching {
        kotlinx.coroutines.runBlocking { camera().diagnosticsReport(4000) }
            .lines().filter { it.contains("error", ignoreCase = true) || it.contains("Exception") }
            .takeLast(3).joinToString(" / ").take(400)
    }.getOrDefault("(report unavailable)")

    // ---------------------------------------------------------------- plumbing

    private fun recover() {
        runCatching {
            if (camera().recording.value is RecordingState.Recording) {
                device.findObject(By.desc(Pattern.compile("Stop recording.*")))?.click()
                pause(3000)
            }
        }
        runCatching {
            if (device.currentPackageName != APP_PACKAGE) {
                runCatching { scenario.close() }
                scenario = ActivityScenario.launch(MainActivity::class.java)
                waitFor("camera after relaunch", 45_000) { camera().uiState.value.cameraReady }
                pause(2500)
            }
        }
    }

    private fun dismissSystemDialogs() {
        repeat(3) {
            val title = device.findObject(By.text(Pattern.compile(".*isn.t responding.*"))) ?: return
            Gallery.note(section, "- Note: the emulator showed \"${title.text}\"; answered Wait")
            (device.findObject(By.text("Wait")) ?: device.findObject(By.text("Close app")))?.click()
            pause(1500)
        }
    }

    private fun shot(name: String) {
        device.waitForIdle(2_000)
        val label = String.format(java.util.Locale.US, "%03d-%s", ++index, name)
        repeat(5) {
            instrumentation.uiAutomation.takeScreenshot()?.let { Gallery.save(section, label, it); return }
            pause(400)
        }
        val file = File(Gallery.dir(section), "$label.png")
        if (!device.takeScreenshot(file)) error("Screenshot failed")
    }

    private fun click(selector: androidx.test.uiautomator.BySelector) {
        repeat(3) { attempt ->
            val obj = device.wait(Until.findObject(selector), 8_000) ?: error("Not on screen: $selector")
            try {
                obj.click()
                pause(500)
                return
            } catch (e: StaleObjectException) {
                if (attempt == 2) throw e
                pause(700)
            }
        }
    }

    private fun waitFor(what: String, timeoutMs: Long, condition: () -> Boolean) {
        if (!waitQuietly(timeoutMs, condition)) error("Timed out after ${timeoutMs / 1000}s waiting for $what")
    }

    private fun waitQuietly(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            if (runCatching(condition).getOrDefault(false)) return true
            pause(250)
        }
        return false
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

    private fun preset(id: String): CameraPreset =
        camera().presets.value.firstOrNull { it.id == id } ?: DefaultPresets.ALL.first { it.id == id }

    private fun slug(name: String) = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

    private companion object {
        const val APP_PACKAGE = "com.presetcam.debug"
        const val MIN_SIDE = 320
        const val MAX_ASPECT = 3.5f
        const val MIN_VIDEO_MS = 1500L

        /** Register case -> built-in preset id (names checked against DefaultPresets). */
        val BACK_CASES = listOf(
            "P01" to "builtin.daily",
            "P02" to "builtin.daylight_raw",
            "P04" to "builtin.night",
            "P06" to "builtin.action",
            "P10" to "builtin.landscape",
            "P11" to "builtin.architecture",
            "P12" to "builtin.portrait_natural",
            "P14" to "builtin.macro",
            "P15" to "builtin.concert",
            "P16" to "builtin.kids_pets",
            "P44" to "builtin.moon",
            "P46" to "builtin.street_zone",
            "P47" to "builtin.backlit_portrait",
            "P48" to "builtin.snow_beach",
            "P51" to "builtin.hdr_merge",
        )

        val FRONT_PHOTO_CASES = listOf(
            "P18" to "builtin.selfie_natural",
            "P21" to "builtin.selfie_portrait",
            "P23" to "builtin.selfie_night",
        )
    }
}
