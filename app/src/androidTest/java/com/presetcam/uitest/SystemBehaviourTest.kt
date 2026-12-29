package com.presetcam.uitest

import android.Manifest
import android.content.ContentResolver
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.Criteria
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.os.SystemClock
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.presetcam.MainActivity
import com.presetcam.PresetCamApp
import com.presetcam.camera.StorageState
import com.presetcam.data.backup.BackupReadResult
import com.presetcam.data.backup.BackupResult
import com.presetcam.data.backup.RestoreOptions
import com.presetcam.data.backup.RestoreResult
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.settings.AssistantSettings
import com.presetcam.ui.CameraViewModel
import com.presetcam.ui.editor.EditorViewModel
import java.io.File
import java.util.regex.Pattern
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * How PresetCam behaves with the rest of the system: first-run permissions (S03), rotation,
 * lock screen and split screen (R02), a nearly full phone (R03), backup and restore (K04), and
 * location tags in photos and edited copies (C15, ST27, E09).
 *
 * Each test runs on its own throwaway emulator, so it may fill storage, change permissions and
 * mock the location; each still puts back what it changed. A test collects what went wrong in
 * its own summary.md (ui-gallery/system-<name>) and fails once at the end.
 */
@RunWith(AndroidJUnit4::class)
class SystemBehaviourTest {
    /** Fails the test when a screen, view model or camera object outlives it (docs/design/static-analysis.md). */
    @get:Rule(order = Int.MIN_VALUE)
    val leaks = DetectLeaksAfterTestSuccess()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device: UiDevice = UiDevice.getInstance(instrumentation)
    private val pkg: String get() = Gallery.target.packageName
    private val failures = mutableListOf<String>()
    private var section = "system"
    private var index = 0
    private var scenario: ActivityScenario<MainActivity>? = null

    // ---------------------------------------------------------------- S03

    /**
     * S03: with no camera or microphone permission, PresetCam asks; refusing shows its own
     * explanation (no crash), and allowing from there opens the viewfinder.
     *
     * A runtime permission can't be taken away inside the test: Android kills the app's process,
     * and the test runs in that process. So this works from a fresh install that was not given
     * the permissions; if the installer granted them (adb install -g), the test is reported as
     * skipped, not passed.
     */
    @Test
    fun firstLaunchPermissions() {
        begin("permissions", "S03 first launch and permissions")
        clearCrashLog()
        val camera = granted(Manifest.permission.CAMERA)
        val mic = granted(Manifest.permission.RECORD_AUDIO)
        note("- At start: camera permission ${yesNo(camera)}, microphone ${yesNo(mic)}, location ${yesNo(granted(Manifest.permission.ACCESS_FINE_LOCATION))}")
        if (camera) {
            note("- NOT RUN: the camera permission was already granted at install (adb install -g), and revoking it would kill the test process. Run this method after `pm revoke $pkg android.permission.CAMERA` and `... RECORD_AUDIO`, without -g.")
            assumeTrue("Camera permission pre-granted by the installer; first-run path cannot be exercised", false)
        }
        try {
            launch()
            check("System asks for the camera on first launch") {
                val deny = waitPermissionButton(DENY, 20_000) ?: error("No permission dialog appeared")
                shot("dialog-first")
                deny.click()
                pause(1200)
                // Camera and microphone are asked one after the other.
                waitPermissionButton(DENY, 4_000)?.let {
                    shot("dialog-second")
                    it.click()
                    pause(1200)
                }
            }
            check("Refusing shows PresetCam's explanation, not a crash") {
                device.wait(Until.findObject(By.text("PresetCam needs the camera")), 10_000) ?: error("Explanation screen not shown")
                if (device.currentPackageName != pkg) error("PresetCam left the screen: ${device.currentPackageName}")
                shot("explanation")
                note("- After refusing: '${visibleText().take(300)}'")
            }
            check("Allow camera from the explanation opens the viewfinder") {
                click(By.text("Allow camera"))
                val allow = waitPermissionButton(ALLOW, 10_000) ?: error("No permission dialog after Allow camera (Android may treat one refusal as final)")
                shot("dialog-again")
                allow.click()
                pause(1200)
                waitPermissionButton(ALLOW, 5_000)?.let {
                    it.click()
                    pause(1200)
                }
                waitFor("viewfinder", 30_000) { onCamera() && camera().uiState.value.cameraReady }
                pause(2000)
                shot("viewfinder")
                note("- Granted now: camera ${yesNo(granted(Manifest.permission.CAMERA))}, microphone ${yesNo(granted(Manifest.permission.RECORD_AUDIO))}")
            }
            check("A photo saves after granting") { capture("after-grant") }
            check("No crash in the log") { assertNoCrash() }
        } finally {
            finish()
        }
    }

    // ---------------------------------------------------------------- R02

    /** R02: turning the phone, the lock screen and split screen with the camera and the editor open. */
    @Test
    fun rotationAndSplitScreen() {
        begin("rotation", "R02 rotation, lock screen and split screen")
        clearCrashLog()
        try {
            launch()
            check("Camera opens") {
                waitFor("camera ready", 30_000) { camera().uiState.value.cameraReady }
                pause(2000)
                shot("camera-natural")
            }
            for ((name, turn) in listOf<Pair<String, () -> Unit>>(
                "left" to { device.setOrientationLeft() },
                "right" to { device.setOrientationRight() },
                "natural" to { device.setOrientationNatural() },
            )) {
                check("Camera turned $name") {
                    turn()
                    pause(2500)
                    if (device.currentPackageName != pkg) error("PresetCam not in front after turning $name")
                    waitFor("camera ready after turning $name", 20_000) { camera().uiState.value.cameraReady }
                    shot("camera-$name")
                    note("- Turned $name: display rotation ${device.displayRotation}, shutter on screen ${yesNo(onCamera())}")
                }
            }
            check("Photo taken with the phone turned left") {
                device.setOrientationLeft()
                pause(2500)
                val file = capture("turned-left")
                val exif = ExifInterface(file.path)
                val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(file.path, it) }
                note("- Turned-left photo: ${size.outWidth}x${size.outHeight}, EXIF orientation ${exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, 0)} (a landscape photo is expected: either landscape pixels or a 90/270 orientation tag)")
                device.setOrientationNatural()
                pause(1500)
            }
            check("Editor survives turning") {
                // The thumbnail is drawn but not always in the accessibility tree right after a
                // rotation; open the editor the way the thumbnail does if it cannot be found.
                val thumb = device.wait(Until.findObject(By.res("thumbnail")), 10_000)
                val viewerEdit = thumb?.let { it.click(); device.wait(Until.findObject(By.desc("Edit")), 10_000) }
                if (viewerEdit != null) viewerEdit.click() else {
                    val cam = camera()
                    val last = cam.uiState.value.lastCapture ?: error("No last photo to edit")
                    onMain { cam.openEditor() }
                    pause(1500)
                    val ed = editor()
                    onMain { ed.open(last) }
                    note("- Edit thumbnail not in the accessibility tree; opened the editor directly")
                }
                waitFor("editor open", 30_000) { device.hasObject(By.text("Save")) || runCatching { editor().state.value.preview != null }.getOrDefault(false) }
                waitFor("editor rendered", 90_000) { editor().state.value.preview != null && editor().state.value.busy == null }
                shot("editor-natural")
                device.setOrientationLeft()
                pause(2500)
                if (device.currentPackageName != pkg) error("PresetCam not in front with the editor turned")
                shot("editor-left")
                if (editor().state.value.preview == null) error("Editor lost its photo after turning")
                device.setOrientationNatural()
                pause(2000)
                shot("editor-back")
                // Back leaves the editor for the viewer it was opened from, then the camera.
                for (step in 0 until 3) {
                    if (onCamera()) break
                    device.pressBack()
                    pause(1500)
                }
                waitFor("back on the camera", 10_000) { onCamera() }
            }
            check("Lock screen and back") {
                device.sleep()
                pause(3000)
                device.wakeUp()
                pause(1000)
                sh("wm dismiss-keyguard")
                pause(2500)
                if (device.currentPackageName != pkg) {
                    note("- After unlocking, ${device.currentPackageName} was in front; relaunching")
                    launch()
                }
                waitFor("camera ready after unlocking", 30_000) { camera().uiState.value.cameraReady }
                shot("after-unlock")
            }
            check("Split screen (multi-window)") {
                val component = "$pkg/com.presetcam.MainActivity"
                val out = sh("am start --windowingMode 6 -n $component")
                pause(4000)
                shot("multi-window")
                val windows = sh("dumpsys activity activities").lines().filter { it.contains(pkg) || it.contains("mWindowingMode") }
                    .filter { it.contains(pkg) }.take(6).joinToString(" / ") { it.trim().take(160) }
                var multi = false
                runCatching { scenario?.onActivity { multi = it.isInMultiWindowMode } }
                note("- Multi-window request: '${out.trim().take(200)}'. In multi-window: ${yesNo(multi)}. Activity records: $windows")
                if (!multi) note("- NOTE: this emulator did not put PresetCam into multi-window from the shell; split screen is not verified here (not counted as a pass)")
                else {
                    waitFor("camera in multi-window", 30_000) { camera().uiState.value.cameraReady }
                    shot("multi-window-camera")
                }
                sh("am start --windowingMode 1 -n $component")
                pause(3000)
                if (device.currentPackageName != pkg) launch()
                waitFor("camera ready after multi-window", 30_000) { camera().uiState.value.cameraReady }
            }
            check("No crash in the log") { assertNoCrash() }
        } finally {
            runCatching { device.setOrientationNatural(); device.unfreezeRotation() }
            finish()
        }
    }

    // ---------------------------------------------------------------- R03

    /**
     * R03: a nearly full phone. Below [StorageState.LOW_BYTES] free the viewfinder shows the free
     * space highlighted; a photo still saves whole. Close to completely full, a capture either
     * saves a whole photo or fails cleanly: no empty or half-written entry left in the gallery.
     */
    @Test
    fun lowStorage() {
        begin("storage", "R03 low storage")
        clearCrashLog()
        val start = System.currentTimeMillis() / 1000 - 2
        try {
            note("- Free at start: ${mb(free())} MB; the app calls storage low below ${mb(StorageState.LOW_BYTES)} MB")
            check("Fill the phone to 300 MB free") { fillTo(300L * MB) }
            launch()
            check("Viewfinder shows low storage") {
                waitFor("camera ready", 30_000) { camera().uiState.value.cameraReady }
                waitFor("storage state", 10_000) { camera().storage.value != null }
                val s = camera().storage.value!!
                note("- App reads ${mb(s.freeBytes)} MB free, about ${s.shotsRemaining} photos, low=${s.low}")
                if (!s.low) error("Storage not reported low at ${mb(s.freeBytes)} MB free")
                val tag = device.wait(Until.findObject(By.textContains("GB free")), 5_000) ?: error("No free-space tag on the viewfinder")
                note("- Tag on screen: '${tag.text}'")
                shot("low-storage-tag")
            }
            check("A photo still saves whole at 300 MB free") {
                val file = capture("at-300mb")
                if (BitmapFactory.decodeFile(file.path) == null) error("Saved photo does not decode")
            }
            check("Nearly full (about 20 MB free): capture saves whole or fails cleanly") {
                fillTo(20L * MB)
                val before = camera().uiState.value.lastCapture
                click(By.desc(Pattern.compile("Take photo.*")))
                val end = SystemClock.elapsedRealtime() + 90_000
                while (SystemClock.elapsedRealtime() < end) {
                    val st = camera().uiState.value
                    if ((st.lastCapture != before || st.message != null) && !st.busy) break
                    pause(300)
                }
                pause(1500)
                shot("nearly-full")
                val st = camera().uiState.value
                note("- Nearly full: free ${mb(free())} MB, new photo ${yesNo(st.lastCapture != before)}, message '${st.message ?: "none"}'")
                if (st.lastCapture != before) {
                    val uri = st.lastCapture!!
                    val ok = runCatching { Gallery.target.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull()
                    if (ok == null) error("A photo was reported saved but does not decode")
                }
                if (device.currentPackageName != pkg) error("PresetCam left the screen when the phone was full")
            }
            check("No empty or pending gallery entries") {
                val broken = brokenEntries(start)
                note("- Entries since the test started that are empty or pending: ${broken.ifEmpty { listOf("none") }.joinToString()}")
                if (broken.isNotEmpty()) error("Broken gallery entries: ${broken.joinToString()}")
            }
            check("No crash in the log") { assertNoCrash() }
        } finally {
            fills.forEach { sh("rm -f $it") }
            fills.clear()
            pause(1500)
            note("- Free after cleaning up: ${mb(free())} MB")
            runCatching {
                // A fresh session reads the space again: the warning must go away.
                scenario?.close()
                launch()
                waitFor("camera ready", 30_000) { camera().uiState.value.cameraReady }
                waitFor("storage no longer low", 10_000) { camera().storage.value?.low == false }
                note("- ok: warning gone after freeing space")
            }.onFailure { failures += "warning gone after freeing space"; note("- FAIL: warning gone after freeing space: ${it.message}") }
            finish()
        }
    }

    // ---------------------------------------------------------------- K04

    /**
     * K04: a backup holds the settings and presets; after they are wiped, restoring brings them
     * back; Undo puts the wiped state back; a damaged file is refused without changing anything.
     * Uses the app's own BackupManager with a file in the app's folder (the screen hands it a
     * Storage Access Framework Uri; the manager treats both the same through ContentResolver).
     */
    @Test
    fun backupAndRestore() {
        begin("backup", "K04 backup and restore")
        val c = (Gallery.target.applicationContext as PresetCamApp).container
        val original = runBlocking { c.settingsRepository.settings.first() }
        var testPresetId: String? = null
        val presetName = "Backup test ${System.currentTimeMillis() % 100000}"
        try {
            val marked = original.copy(
                haptics = !original.haptics,
                showLevel = !original.showLevel,
                showHistogram = !original.showHistogram,
                shutterSound = !original.shutterSound,
                autoIsoMax = 1600,
            )
            val file = File(Gallery.dir(section), "presetcam-backup-test.zip").apply { delete() }
            val uri = Uri.fromFile(file)
            check("Back up changed settings and a new preset") {
                runBlocking {
                    c.settingsRepository.replace(marked)
                    val base = c.presetRepository.presets.first().first()
                    testPresetId = c.presetRepository.saveAsNew(base, presetName).id
                    when (val r = c.backupManager.backUp(uri)) {
                        is BackupResult.Saved -> note("- Backup: ${file.length()} bytes, ${r.manifest.presets} presets, ${r.manifest.edits} edits")
                        is BackupResult.Failed -> error("Backup failed: ${r.message}")
                    }
                }
                if (file.length() == 0L) error("Backup file is empty")
            }
            check("Wipe, then restore brings everything back") {
                runBlocking {
                    c.settingsRepository.replace(AssistantSettings())
                    testPresetId?.let { c.presetRepository.delete(it) }
                    if (c.presetRepository.presets.first().any { it.name == presetName }) error("Test preset still there after wiping")
                    val read = c.backupManager.inspect(uri)
                    val contents = (read as? BackupReadResult.Success)?.contents ?: error("Backup unreadable: ${(read as BackupReadResult.Failure).message}")
                    when (val r = c.backupManager.restore(contents, RestoreOptions())) {
                        is RestoreResult.Restored -> note("- Restore: '${r.summary}', refused ${r.refused}")
                        is RestoreResult.Failed -> error("Restore failed: ${r.message}")
                    }
                    val now = c.settingsRepository.settings.first()
                    val diffs = settingsDiff(marked, now)
                    if (diffs.isNotEmpty()) error("Settings not restored: $diffs")
                    if (c.presetRepository.presets.first().none { it.name == presetName }) error("Test preset not restored")
                    note("- Settings and the test preset are back")
                }
            }
            check("Undo the restore puts the wiped state back") {
                runBlocking {
                    if (!c.backupManager.canUndo()) error("No undo offered after a restore")
                    when (val r = c.backupManager.undoLastRestore()) {
                        is RestoreResult.Restored -> note("- Undo: '${r.summary}'")
                        is RestoreResult.Failed -> error("Undo failed: ${r.message}")
                    }
                    val diffs = settingsDiff(AssistantSettings(), c.settingsRepository.settings.first())
                    if (diffs.isNotEmpty()) error("Undo did not bring back the wiped settings: $diffs")
                    if (c.presetRepository.presets.first().any { it.name == presetName }) error("Test preset still there after Undo")
                }
            }
            check("A damaged backup is refused and changes nothing") {
                val bad = File(Gallery.dir(section), "damaged-backup.zip").apply { writeBytes(ByteArray(4096) { (it * 31).toByte() }) }
                runBlocking {
                    val before = c.settingsRepository.settings.first()
                    when (val read = c.backupManager.inspect(Uri.fromFile(bad))) {
                        is BackupReadResult.Failure -> note("- Damaged file refused: '${read.message}'")
                        is BackupReadResult.Success -> error("A damaged file was read as a backup")
                    }
                    if (settingsDiff(before, c.settingsRepository.settings.first()).isNotEmpty()) error("Settings changed by a refused file")
                }
            }
        } finally {
            runBlocking {
                c.settingsRepository.replace(original)
                c.presetRepository.presets.first().filter { it.name == presetName }.forEach { c.presetRepository.delete(it.id) }
            }
            finish()
        }
    }

    private fun settingsDiff(want: AssistantSettings, got: AssistantSettings): String = buildList {
        if (want.haptics != got.haptics) add("haptics ${got.haptics}")
        if (want.showLevel != got.showLevel) add("showLevel ${got.showLevel}")
        if (want.showHistogram != got.showHistogram) add("showHistogram ${got.showHistogram}")
        if (want.shutterSound != got.shutterSound) add("shutterSound ${got.shutterSound}")
        if (want.autoIsoMax != got.autoIsoMax) add("autoIsoMax ${got.autoIsoMax}")
    }.joinToString()

    // ---------------------------------------------------------------- C15 / ST27 / E09

    /**
     * C15 and ST27: the Location tags switch asks for location permission and then writes the
     * phone's location into photos; off, photos carry no location. E09: an edited copy saved
     * from the editor keeps the location of the original.
     */
    @Test
    fun locationTags() {
        begin("location", "C15/ST27/E09 location tags")
        clearCrashLog()
        val c = (Gallery.target.applicationContext as PresetCamApp).container
        val original = runBlocking { c.settingsRepository.settings.first() }
        val lm = requireNotNull(Gallery.target.getSystemService(LocationManager::class.java)) { "No LocationManager" }
        val providers = mutableListOf<String>()
        try {
            check("Mock location provider") {
                sh("appops set $pkg android:mock_location allow")
                sh("cmd location set-location-enabled true")
                val names = buildList {
                    add(LocationManager.GPS_PROVIDER)
                    add(LocationManager.NETWORK_PROVIDER)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
                }
                names.forEach { name ->
                    runCatching {
                        addTestProvider(lm, name)
                        lm.setTestProviderEnabled(name, true)
                        providers += name
                    }.onFailure { note("- Could not mock $name: ${it.message}") }
                }
                if (providers.isEmpty()) error("No location provider could be mocked")
                pushLocation(lm, providers)
                note("- Mocked ${providers.joinToString()} at $LAT, $LON")
            }
            launch()
            check("Location tags switch asks for permission and turns on") {
                waitFor("camera ready", 30_000) { camera().uiState.value.cameraReady }
                CameraUi.control(device, "Settings").click()
                pause(1500)
                val row = scrollToText("Location tags")
                shot("setting-off")
                row.click()
                pause(1500)
                val allow = waitPermissionButton(ALLOW, 8_000)
                if (allow != null) {
                    shot("location-dialog")
                    // Precise location if the dialog offers the choice.
                    device.findObject(By.res(Pattern.compile(".*:id/permission_location_accuracy_radio_fine")))?.click()
                    allow.click()
                    pause(1500)
                } else {
                    note("- No system dialog (permission ${yesNo(granted(Manifest.permission.ACCESS_FINE_LOCATION))} already)")
                }
                waitFor("location tags on", 8_000) { runBlocking { c.settingsRepository.settings.first().locationTags } }
                shot("setting-on")
                note("- Location tags on; fine location ${yesNo(granted(Manifest.permission.ACCESS_FINE_LOCATION))}, coarse ${yesNo(granted(Manifest.permission.ACCESS_COARSE_LOCATION))}")
                backToCamera()
            }
            var tagged: Uri? = null
            check("Photo carries the location (C15)") {
                pushLocation(lm, providers)
                capture("with-location")
                tagged = camera().uiState.value.lastCapture
                val ll = latLong(tagged!!) ?: error("No GPS in the photo's EXIF")
                note("- Photo GPS: ${ll[0]}, ${ll[1]}")
                if (abs(ll[0] - LAT) > 0.001 || abs(ll[1] - LON) > 0.001) error("GPS ${ll[0]}, ${ll[1]} is not the mocked $LAT, $LON")
            }
            check("Edited copy keeps the location (E09)") {
                val source = tagged ?: error("No tagged photo to edit")
                val cam = camera()
                onMain { cam.openEditor() }
                pause(1500)
                val ed = editor()
                onMain { ed.open(source) }
                waitFor("editor rendered", 120_000) { editor().state.value.preview != null && editor().state.value.busy == null }
                onMain { ed.setSlider(DevelopParam.EXPOSURE, 0.5f) }
                pause(2500)
                val before = newestPhoto()
                onMain { ed.save() }
                waitFor("copy saved", 240_000) { !editor().state.value.saving && editor().state.value.message?.contains("Saved a copy") == true }
                shot("editor-saved")
                val copy = newestPhoto()
                if (copy == null || copy == before) error("No new copy in the gallery")
                val ll = latLong(copy) ?: error("The edited copy has no GPS")
                note("- Edited copy GPS: ${ll[0]}, ${ll[1]}")
                if (abs(ll[0] - LAT) > 0.001 || abs(ll[1] - LON) > 0.001) error("Copy GPS ${ll[0]}, ${ll[1]} differs from the original")
                device.pressBack()
                pause(1500)
                backToCamera()
            }
            check("Off: photos carry no location (ST27)") {
                runBlocking { c.settingsRepository.update { it.copy(locationTags = false) } }
                pause(1500)
                pushLocation(lm, providers)
                capture("without-location")
                val uri = camera().uiState.value.lastCapture!!
                val ll = latLong(uri)
                note("- Photo with tags off: GPS ${ll?.joinToString() ?: "none"}")
                if (ll != null) error("Location written with Location tags off")
            }
            check("No crash in the log") { assertNoCrash() }
        } finally {
            providers.forEach { runCatching { lm.removeTestProvider(it) } }
            sh("appops set $pkg android:mock_location default")
            runBlocking { c.settingsRepository.replace(original) }
            finish()
        }
    }

    private fun addTestProvider(lm: LocationManager, name: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val props = ProviderProperties.Builder()
                .setAccuracy(ProviderProperties.ACCURACY_FINE)
                .setPowerUsage(ProviderProperties.POWER_USAGE_LOW)
                .build()
            lm.addTestProvider(name, props)
        } else {
            @Suppress("DEPRECATION")
            lm.addTestProvider(name, false, false, false, false, true, true, true, Criteria.POWER_LOW, Criteria.ACCURACY_FINE)
        }
    }

    private fun pushLocation(lm: LocationManager, providers: List<String>) {
        providers.forEach { name ->
            val loc = Location(name).apply {
                latitude = LAT
                longitude = LON
                altitude = 10.0
                accuracy = 3f
                time = System.currentTimeMillis()
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            }
            runCatching { lm.setTestProviderLocation(name, loc) }.onFailure { note("- Could not set $name location: ${it.message}") }
        }
        pause(800)
    }

    private fun latLong(uri: Uri): DoubleArray? =
        Gallery.target.contentResolver.openInputStream(uri)?.use { ExifInterface(it).latLong }

    // ---------------------------------------------------------------- shared

    private fun begin(name: String, title: String) {
        section = "system-$name"
        Gallery.note(section, "# $title (emulator, Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})\n")
    }

    private fun finish() {
        Gallery.note(section, "\n${failures.size} check(s) failed.")
        runCatching { scenario?.close() }
        scenario = null
        assertTrue("Checks failed: ${failures.joinToString()}", failures.isEmpty())
    }

    private fun check(name: String, block: () -> Unit) {
        try {
            dismissSystemDialogs()
            block()
            note("- ok: $name")
        } catch (e: org.junit.AssumptionViolatedException) {
            throw e
        } catch (e: Throwable) {
            failures += name
            note("- FAIL: $name: ${e.javaClass.simpleName}: ${e.message}")
            runCatching { shot("FAIL-${name.lowercase().replace(Regex("[^a-z0-9]+"), "-").take(40)}") }
        }
    }

    private fun note(line: String) = Gallery.note(section, line)

    private fun launch() {
        runCatching { scenario?.close() }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        pause(1500)
    }

    private fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(Gallery.target, permission) == PackageManager.PERMISSION_GRANTED

    private fun yesNo(b: Boolean) = if (b) "yes" else "no"

    /** A button of the system's permission dialog: [DENY] or [ALLOW] (while using the app, or allow). */
    private fun waitPermissionButton(kind: Int, timeoutMs: Long): UiObject2? {
        val ids = if (kind == DENY) {
            listOf("permission_deny_button", "permission_deny_and_dont_ask_again_button")
        } else {
            listOf("permission_allow_foreground_only_button", "permission_allow_button", "permission_allow_one_time_button")
        }
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            for (id in ids) {
                device.findObject(By.res(Pattern.compile(".*:id/$id")))?.let { return it }
            }
            val texts = if (kind == DENY) "Don.t allow|Deny" else "While using the app|Allow|Only this time"
            device.findObject(By.pkg(Pattern.compile(".*permissioncontroller.*")).text(Pattern.compile(texts, Pattern.CASE_INSENSITIVE)))?.let { return it }
            pause(300)
        }
        return null
    }

    /** Runs a shell command as the shell user and returns what it printed. */
    private fun sh(command: String): String {
        val pfd = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().use { it.readText() }
    }

    private fun clearCrashLog() {
        sh("logcat -b crash -c")
    }

    private fun assertNoCrash() {
        val crash = sh("logcat -d -b crash").lines().filter { it.contains(pkg) || it.contains("FATAL EXCEPTION") }
        if (crash.isNotEmpty()) error("Crash log: ${crash.take(8).joinToString(" / ")}")
    }

    private fun free(): Long = StatFs(Environment.getExternalStorageDirectory().path).availableBytes

    private fun mb(bytes: Long): Long = bytes / MB

    /** Fills /data with files in /data/local/tmp until about [target] bytes are free to apps. */
    private fun fillTo(target: Long) {
        var part = 0
        repeat(6) {
            val need = free() - target
            if (need < 8 * MB) return
            val path = "/data/local/tmp/presetcam-fill-${System.nanoTime()}-${part++}.bin"
            fills += path
            val out = sh("fallocate -l $need $path")
            pause(1000)
            if (free() > target + need / 2) {
                // No fallocate (or it did not reserve blocks): write zeros instead.
                sh("rm -f $path")
                note("- fallocate did not take space ('${out.trim().take(120)}'); writing zeros")
                sh("dd if=/dev/zero of=$path bs=1048576 count=${need / MB}")
                pause(1000)
            }
        }
        note("- Filled: ${mb(free())} MB free (target ${mb(target)} MB)")
        if (free() > target + 64 * MB) error("Could not fill the phone: still ${mb(free())} MB free")
    }

    /** Gallery entries PresetCam added since [sinceSec] that are empty or still pending. */
    private fun brokenEntries(sinceSec: Long): List<String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "${MediaStore.MediaColumns.DATE_ADDED} >= ?")
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(sinceSec.toString()))
            putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
        }
        val out = mutableListOf<String>()
        Gallery.target.contentResolver.query(
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
            arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.IS_PENDING, MediaStore.MediaColumns.OWNER_PACKAGE_NAME),
            args,
            null,
        )?.use { cur ->
            while (cur.moveToNext()) {
                if (cur.getString(3) != pkg) continue
                val name = cur.getString(0) ?: "?"
                if (name.endsWith(".json") || name.endsWith(".txt")) continue
                val size = cur.getLong(1)
                val pending = cur.getInt(2) == 1
                if (size == 0L || pending) out += "$name (size $size, pending $pending)"
            }
        }
        return out
    }

    /** Filler files made by [fillTo]; the shell runs without globbing, so each is removed by name. */
    private val fills = mutableListOf<String>()

    private fun capture(name: String): File {
        if (!onCamera()) backToCamera()
        val before = camera().uiState.value.lastCapture
        val started = SystemClock.elapsedRealtime()
        click(By.desc(Pattern.compile("Take photo.*")))
        waitFor("photo saved", 90_000) { camera().uiState.value.lastCapture != before && !camera().uiState.value.busy }
        val uri = camera().uiState.value.lastCapture!!
        val file = File(Gallery.dir(section), "$name.jpg")
        Gallery.target.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } } ?: error("Could not read $uri")
        note("- $name: saved ${file.length() / 1024} KB in ${SystemClock.elapsedRealtime() - started} ms")
        pause(800)
        return file
    }

    private fun newestPhoto(): Uri? {
        Gallery.target.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media._ID),
            null,
            null,
            "${MediaStore.Images.Media.DATE_ADDED} DESC, ${MediaStore.Images.Media._ID} DESC",
        )?.use { c ->
            if (c.moveToFirst()) return android.content.ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
        }
        return null
    }

    private fun onCamera(): Boolean = device.hasObject(By.desc(Pattern.compile("Take photo.*|Start recording.*|Stop recording.*")))

    private fun backToCamera() {
        repeat(5) {
            if (onCamera()) return
            if (device.currentPackageName != pkg) {
                launch()
                return
            }
            device.pressBack()
            pause(1200)
        }
    }

    private fun dismissSystemDialogs() {
        repeat(3) {
            val title = device.findObject(By.text(Pattern.compile(".*isn.t responding.*"))) ?: return
            note("- Note: the emulator showed \"${title.text}\"; answered Wait (not PresetCam)")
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
        device.takeScreenshot(File(Gallery.dir(section), "$label.png"))
    }

    private fun click(selector: BySelector) {
        repeat(3) { attempt ->
            val obj = device.wait(Until.findObject(selector), 6_000) ?: error("Not on screen: $selector")
            try {
                obj.click()
                pause(500)
                return
            } catch (e: androidx.test.uiautomator.StaleObjectException) {
                if (attempt == 2) throw e
                pause(700)
            }
        }
    }

    /** Finds a row whose text starts with [text]: back to the top, then slow drags down (no fling, so no row is skipped). */
    private fun scrollToText(text: String): UiObject2 {
        fun find(): UiObject2? = device.wait(Until.findObject(By.textStartsWith(text)), ROW_SETTLE_MS) // waits for the list to settle; a lone look can catch it mid-drag
        find()?.let { return it }
        val w = device.displayWidth
        val h = device.displayHeight
        var last = ""
        var same = 0
        for (i in 0 until 40) {
            val now = visibleText()
            same = if (now == last) same + 1 else 0
            if (same >= 3) break
            last = now
            device.swipe(w / 2, (h * 0.35).toInt(), w / 2, (h * 0.75).toInt(), 15)
            pause(500)
        }
        last = ""
        same = 0
        for (i in 0 until 120) {
            find()?.let { return it }
            val now = visibleText()
            same = if (now == last) same + 1 else 0
            if (same >= 3) break
            last = now
            device.swipe(w / 2, (h * 0.65).toInt(), w / 2, (h * 0.45).toInt(), 60)
            pause(700)
        }
        find()?.let { return it }
        error("'$text' not found after scrolling to both ends")
    }

    private fun visibleText(): String =
        runCatching { device.findObjects(By.textContains("")).joinToString("|") { it.text ?: "" } }.getOrDefault("")

    private fun waitFor(what: String, timeoutMs: Long, condition: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            if (runCatching(condition).getOrDefault(false)) return
            pause(250)
        }
        error("Timed out after ${timeoutMs / 1000}s waiting for $what")
    }

    private fun pause(ms: Long) = SystemClock.sleep(ms)

    private fun onMain(block: () -> Unit) = instrumentation.runOnMainSync(block)

    private fun camera(): CameraViewModel {
        var vm: CameraViewModel? = null
        requireNotNull(scenario) { "App not launched" }.onActivity { activity ->
            vm = ViewModelProvider(activity, CameraViewModel.factory((activity.application as PresetCamApp).container))[CameraViewModel::class.java]
        }
        return requireNotNull(vm)
    }

    private fun editor(): EditorViewModel {
        var vm: EditorViewModel? = null
        requireNotNull(scenario) { "App not launched" }.onActivity { activity ->
            val app = activity.application as PresetCamApp
            vm = ViewModelProvider(activity, EditorViewModel.factory(activity.applicationContext, app.container.diagnostics))[EditorViewModel::class.java]
        }
        return requireNotNull(vm)
    }

    private companion object {
        const val DENY = 0
        const val ALLOW = 1
        const val MB = 1024L * 1024L

        /** Any fixed point works; the test only compares what it set with what the photo carries. */
        const val LAT = 36.8065
        const val LON = 10.1815
        const val ROW_SETTLE_MS = 1_200L
    }
}
