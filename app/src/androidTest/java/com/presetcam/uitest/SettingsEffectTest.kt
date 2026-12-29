package com.presetcam.uitest

import android.Manifest
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.os.SystemClock
import android.provider.MediaStore
import android.view.InputDevice
import android.view.MotionEvent
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.core.Camera
import androidx.camera.core.ImageCapture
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
import com.presetcam.camera.CameraEngine
import com.presetcam.data.PresetCodec
import com.presetcam.data.SettingsRepository
import com.presetcam.domain.Look
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.extras.HoldShutter
import com.presetcam.domain.retouch.RetouchSettings
import com.presetcam.domain.settings.AntiBanding
import com.presetcam.domain.settings.AssistantSettings
import com.presetcam.domain.settings.CapturePriority
import com.presetcam.domain.settings.FlashSetting
import com.presetcam.domain.settings.GridStyle
import com.presetcam.domain.settings.NoiseReduction
import com.presetcam.domain.settings.Sharpening
import com.presetcam.ui.CameraViewModel
import java.io.File
import java.util.regex.Pattern
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Register cases ST01–ST28 (the settings that were only "Partial" on the phone): each setting is
 * changed through the Settings screen as a person would, read back from the settings file on disk
 * and from the Settings screen after the activity is relaunched, and then its effect is checked
 * where an emulator can show one:
 *
 * - sharpening / noise reduction / anti-flicker: the Camera2 options the camera session runs with;
 * - capture priority / flash: the ImageCapture the camera is bound with;
 * - protect skin tones: the GPU grade of a colour-shifting look (its skin protection weight);
 * - grid: line positions measured in viewfinder screenshots;
 * - quick shutter: whether the photo starts while the finger is still down;
 * - keep retouch original: the "_original" copy a Beauty photo leaves in MediaStore.
 *
 * Settings the emulator cannot exercise (no physical lenses, no Ultra HDR, no vendor Night or
 * Portrait) are reported as "persisted only" or "N/A on emulator", never as a pass.
 * The instrumentation runs in the app's process, so "relaunch" is a new activity with the same
 * process: the on-disk read is what proves the value survives a restart.
 *
 * Every original value is restored at the end. One summary row per setting goes to
 * ui-gallery/settings-effect/summary.md; failures are collected and asserted once.
 */
@RunWith(AndroidJUnit4::class)
@SuppressLint("UnsafeOptInUsageError", "RestrictedApi")
class SettingsEffectTest {
    /** Fails the test when a screen, view model or camera object outlives it (docs/design/static-analysis.md). */
    @get:Rule(order = Int.MIN_VALUE)
    val leaks = DetectLeaksAfterTestSuccess()

    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device: UiDevice = UiDevice.getInstance(instrumentation)
    private val section = "settings-effect"
    private var index = 0
    private val failures = mutableListOf<String>()
    private val rows = linkedMapOf<String, Row>()
    private lateinit var scenario: ActivityScenario<MainActivity>

    /** One line of the summary table. */
    private class Row(val case: String, val setting: String) {
        var changedTo = "-"
        var persisted = "-"
        var effect = "-"
        var verdict = "-"
    }

    private fun row(case: String, setting: String): Row = rows.getOrPut(case) { Row(case, setting) }

    /** A UI change to make: [title] of the row, [option] for a choice row (null = a switch). */
    private class Change(val case: String, val field: String, val title: String, val option: String?, val expectOnDisk: (AssistantSettings) -> Boolean)

    @Test
    fun settingsPersistAndTakeEffect() {
        Gallery.note(section, "# Settings: persisted and their effect, on the emulator\n")
        scenario = ActivityScenario.launch(MainActivity::class.java)
        val original = runBlocking { repository().settings.first() }
        var originalMode: ShootingMode? = null
        var originalRetouch: RetouchSettings? = null
        try {
            waitFor("camera ready", 40_000) { camera().uiState.value.cameraReady }
            originalMode = camera().uiState.value.mode
            originalRetouch = camera().uiState.value.working.retouch
            // Start from a plain photo with no look, so each effect is the setting's own.
            onMain { camera().setShootingMode(ShootingMode.PHOTO) }
            waitFor("photo mode", 20_000) { camera().uiState.value.mode == ShootingMode.PHOTO && camera().uiState.value.cameraReady }
            Gallery.note(section, "Starting settings: ${PresetCodec.json.encodeToString(AssistantSettings.serializer(), original)}\n")

            val changes = uiChanges(original)
            changeThroughSettings(changes)
            checkPersisted(changes)

            backToCamera()
            waitFor("camera ready after settings", 30_000) { camera().uiState.value.cameraReady }
            effect("sharpening / noise reduction") { sharpeningAndNoise() }
            effect("anti-flicker") { antiBanding() }
            effect("capture priority") { capturePriority() }
            effect("protect skin tones") { skinProtection() }
            effect("flash") { flash() }
            effect("grid") { grid() }
            effect("quick shutter") { quickShutter() }
            effect("keep retouch original") { keepRetouchOriginal() }
            notObservable()
        } finally {
            runCatching { runBlocking { repository().replace(original) } }
            runCatching {
                onMain {
                    camera().setLook(Look.NONE)
                    originalRetouch?.let { camera().setRetouch(it) }
                    originalMode?.let { camera().setShootingMode(it) }
                }
            }
            pause(1500)
            val restored = runCatching { runBlocking { repository().settings.first() } == original }.getOrDefault(false)
            writeSummary(restored)
            runCatching { scenario.close() }
        }
        assertTrue("Settings checks failed: ${failures.joinToString(" | ")}", failures.isEmpty())
    }

    // ---------------------------------------------------------------- what is changed in the UI

    private fun uiChanges(start: AssistantSettings): List<Change> = listOf(
        Change("ST01", "sharpening", "Sharpening", if (start.sharpening == Sharpening.OFF) "Full" else "Off") {
            it.sharpening == (if (start.sharpening == Sharpening.OFF) Sharpening.FULL else Sharpening.OFF)
        },
        Change("ST02", "noiseReduction", "Noise reduction", if (start.noiseReduction == NoiseReduction.MINIMAL) "High quality" else "Minimal") {
            it.noiseReduction == (if (start.noiseReduction == NoiseReduction.MINIMAL) NoiseReduction.HIGH_QUALITY else NoiseReduction.MINIMAL)
        },
        Change("ST03", "autoLensSwitching", "Auto lens switching", null) { it.autoLensSwitching != start.autoLensSwitching },
        Change("ST04", "capturePriority", "Capture priority", if (start.capturePriority == CapturePriority.SPEED) "Best quality" else "Fastest shot") {
            it.capturePriority != start.capturePriority
        },
        Change("ST06", "ultraHdrPriority", "Ultra HDR priority", null) { it.ultraHdrPriority != start.ultraHdrPriority },
        Change("ST07", "gradeVendorPhotos", "Looks on Night and Portrait photos", null) { it.gradeVendorPhotos != start.gradeVendorPhotos },
        Change("ST08", "looksKeepUltraHdr", "Keep Ultra HDR with looks", null) { it.looksKeepUltraHdr != start.looksKeepUltraHdr },
        Change("ST13", "protectSkinTones", "Protect skin tones", null) { it.protectSkinTones != start.protectSkinTones },
        Change("ST14", "antiBanding", "Anti-flicker", if (start.antiBanding == AntiBanding.HZ_50) "60 Hz" else "50 Hz") {
            it.antiBanding == (if (start.antiBanding == AntiBanding.HZ_50) AntiBanding.HZ_60 else AntiBanding.HZ_50)
        },
        Change("ST28", "focusEnhancer", "Focus enhancer", null) { it.focusEnhancer != start.focusEnhancer },
        Change("ST20", "quickShutter", "Quick shutter", null) { it.quickShutter != start.quickShutter },
        Change("ST26", "keepRetouchOriginal", "Keep original of retouched photos", null) { it.keepRetouchOriginal != start.keepRetouchOriginal },
        Change("ST11", "grid", "Grid lines", if (start.grid == GridStyle.THIRDS) "Square" else "3 × 3") { it.grid != start.grid },
    )

    /** Ultra HDR priority is a choice row with two options: pick the one that is not selected. */
    private fun ultraHdrOption(start: AssistantSettings): String =
        if (start.ultraHdrPriority.name == "LENS") "Ultra HDR first" else "Lens first"

    private fun changeThroughSettings(changes: List<Change>) {
        val start = runBlocking { repository().settings.first() }
        openSettings()
        shot("settings-before")
        changes.forEach { c ->
            val r = row(c.case, c.field)
            try {
                // One failed row (a stale node, a dialog left open) must not take the others with
                // it: make sure the Settings screen is showing before each row.
                if (device.hasObject(By.text("Cancel"))) { device.pressBack(); pause(500) }
                if (!device.hasObject(By.textStartsWith("Camera settings"))) openSettings()
                val obj = runCatching { findRow(c.title).also { it.visibleBounds } }.getOrElse { pause(800); findRow(c.title) }
                // The node found by its title text can be the title Text rather than the row, and
                // reports enabled either way, so the row's state comes from the same capability
                // rule the Settings screen uses (SettingsScreen.kt), checked against the screen.
                val ruleEnabled = enabledByScreenRule(c.field, start)
                if (!ruleEnabled || !enabledOf(obj)) {
                    val stored = runBlocking { repository().settings.first() }
                    obj.click()
                    pause(700)
                    val after = runBlocking { repository().settings.first() }
                    r.changedTo = "row disabled"
                    r.persisted = "-"
                    r.effect = "Row is disabled here (${disabledReason(c.field)}); a tap changed the setting: ${if (after != stored) "YES" else "no"}. " +
                        rowText(obj).take(120)
                    if (after != stored) {
                        r.verdict = "FAIL"
                        fail(c.case, "${c.title}: the row is shown disabled but a tap changed the setting")
                    } else {
                        r.verdict = "N/A on emulator"
                    }
                    return@forEach
                }
                val option = if (c.field == "ultraHdrPriority") ultraHdrOption(start) else c.option
                if (option == null) {
                    val before = checkedOf(obj)
                    obj.click()
                    pause(700)
                    val after = checkedOf(findRow(c.title))
                    r.changedTo = "switch $before → $after"
                    if (before == after) fail(c.case, "${c.title}: the switch did not change on tap ($before)")
                } else {
                    // Rows behind the dialog can start with the same word ("Off: at 0.6x…"): take a
                    // match that appeared only once the dialog opened.
                    val behind = device.findObjects(By.textStartsWith(option)).map { it.visibleBounds }.toSet()
                    obj.click()
                    device.wait(Until.hasObject(By.text("Cancel")), 5_000)
                    pause(500)
                    val choice = device.findObjects(By.textStartsWith(option)).firstOrNull { it.visibleBounds !in behind }
                        ?: device.findObjects(By.textStartsWith(option)).lastOrNull()
                        ?: error("Option '$option' not in the ${c.title} dialog")
                    choice.click()
                    pause(700)
                    r.changedTo = option
                    // The summary under the title updates a moment after the dialog closes.
                    var text = rowText(findRow(c.title))
                    repeat(6) { i ->
                        if (!text.contains(option)) {
                            // A row at the screen's bottom edge can have its summary line cut off: lift the list a little.
                            if (i == 2) device.swipe(device.displayWidth / 2, (device.displayHeight * 0.7).toInt(), device.displayWidth / 2, (device.displayHeight * 0.5).toInt(), 20)
                            pause(500)
                            text = rowText(findRow(c.title))
                        }
                    }
                    if (!text.contains(option)) fail(c.case, "${c.title}: row shows '$text', expected '$option'")
                }
            } catch (e: Throwable) {
                r.verdict = "FAIL"
                fail(c.case, "${c.title}: could not change it in Settings: ${e.javaClass.simpleName}: ${e.message}")
            }
        }
        shot("settings-after-changes")
    }

    /** Reads the values back from the settings file and from the Settings screen of a new activity. */
    private fun checkPersisted(changes: List<Change>) {
        pause(1500)
        val onDisk = readSettingsFile()
        Gallery.note(section, "Settings file after the changes: ${onDisk?.let { PresetCodec.json.encodeToString(AssistantSettings.serializer(), it) } ?: "unreadable"}\n")
        // A new activity: the screen reads the settings from the store again.
        runCatching { scenario.close() }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("camera after relaunch", 40_000) { camera().uiState.value.cameraReady }
        openSettings()
        changes.forEach { c ->
            val r = row(c.case, c.field)
            if (r.changedTo == "row disabled" || r.verdict == "FAIL") return@forEach
            val disk = onDisk?.let(c.expectOnDisk)
            val ui = runCatching {
                val obj = findRow(c.title)
                if (c.option == null && c.field != "ultraHdrPriority") {
                    "switch ${checkedOf(obj)}"
                } else {
                    var text = rowText(obj)
                    if (!text.contains(r.changedTo)) {
                        // A row at the list's edge can show its title with its value line cut off
                        // below (or above) the screen, which UiAutomator then leaves out. Bring the
                        // row towards the middle and read it again.
                        text = rowText(centred(obj, c.title))
                    }
                    if (text.contains(r.changedTo)) "shows ${r.changedTo}" else "shows '$text'"
                }
            }.getOrElse { "row not found: ${it.message}" }
            val uiOk = when {
                c.option == null && c.field != "ultraHdrPriority" -> r.changedTo.endsWith("→ ${ui.removePrefix("switch ")}")
                else -> ui == "shows ${r.changedTo}"
            }
            r.persisted = "file ${if (disk == true) "yes" else "NO"}; screen after relaunch: $ui"
            if (disk != true) fail(c.case, "${c.title}: not in the settings file after the change")
            if (!uiOk) fail(c.case, "${c.title}: Settings screen after relaunch $ui, expected ${r.changedTo}")
        }
        shot("settings-after-relaunch")
    }

    // ---------------------------------------------------------------- effects

    private fun sharpeningAndNoise() {
        val sharp = row("ST01", "sharpening")
        val nr = row("ST02", "noiseReduction")
        val edgeModes = characteristic(CameraCharacteristics.EDGE_AVAILABLE_EDGE_MODES)?.toList().orEmpty()
        val nrModes = characteristic(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES)?.toList().orEmpty()
        Gallery.note(section, "Camera lists edge modes $edgeModes, noise reduction modes $nrModes")
        val variants = listOf(
            Triple(Sharpening.OFF, NoiseReduction.MINIMAL, CaptureRequest.EDGE_MODE_OFF to CaptureRequest.NOISE_REDUCTION_MODE_MINIMAL),
            Triple(Sharpening.FULL, NoiseReduction.HIGH_QUALITY, CaptureRequest.EDGE_MODE_HIGH_QUALITY to CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY),
            Triple(Sharpening.LIGHT, NoiseReduction.FAST, CaptureRequest.EDGE_MODE_FAST to CaptureRequest.NOISE_REDUCTION_MODE_FAST),
        )
        val sharpSeen = mutableListOf<String>()
        val nrSeen = mutableListOf<String>()
        var sharpChecked = 0
        var nrChecked = 0
        variants.forEach { (s, n, expected) ->
            setStored { it.copy(sharpening = s, noiseReduction = n) }
            val (edge, noise) = expected
            val edgeListed = edge in edgeModes
            val nrListed = noise in nrModes
            val ok = pollUntil(10_000) {
                val o = liveOptions() ?: return@pollUntil false
                (!edgeListed || o.getCaptureRequestOption(CaptureRequest.EDGE_MODE) == edge) &&
                    (!nrListed || o.getCaptureRequestOption(CaptureRequest.NOISE_REDUCTION_MODE) == noise)
            }
            val o = liveOptions()
            val gotEdge = o?.getCaptureRequestOption(CaptureRequest.EDGE_MODE)
            val gotNr = o?.getCaptureRequestOption(CaptureRequest.NOISE_REDUCTION_MODE)
            sharpSeen += "$s→EDGE_MODE $gotEdge${if (edgeListed) "" else " (mode $edge not listed)"}"
            nrSeen += "$n→NR_MODE $gotNr${if (nrListed) "" else " (mode $noise not listed)"}"
            if (edgeListed) {
                sharpChecked++
                if (!ok || gotEdge != edge) fail("ST01", "Sharpening $s: session EDGE_MODE $gotEdge, expected $edge")
            }
            if (nrListed) {
                nrChecked++
                if (!ok || gotNr != noise) fail("ST02", "Noise reduction $n: session NOISE_REDUCTION_MODE $gotNr, expected $noise")
            }
        }
        sharp.effect = "Camera2 session: " + sharpSeen.joinToString("; ")
        nr.effect = "Camera2 session: " + nrSeen.joinToString("; ")
        sharp.verdict = verdictFor("ST01", sharpChecked)
        nr.verdict = verdictFor("ST02", nrChecked)
    }

    private fun antiBanding() {
        val r = row("ST14", "antiBanding")
        val modes = characteristic(CameraCharacteristics.CONTROL_AE_AVAILABLE_ANTIBANDING_MODES)?.toList().orEmpty()
        val seen = mutableListOf<String>()
        var checked = 0
        listOf(
            AntiBanding.HZ_50 to CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_50HZ,
            AntiBanding.HZ_60 to CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_60HZ,
            AntiBanding.OFF to CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_OFF,
            AntiBanding.AUTO to CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_AUTO,
        ).forEach { (setting, mode) ->
            setStored { it.copy(antiBanding = setting) }
            val listed = mode in modes
            val ok = pollUntil(10_000) { !listed || liveOptions()?.getCaptureRequestOption(CaptureRequest.CONTROL_AE_ANTIBANDING_MODE) == mode }
            val got = liveOptions()?.getCaptureRequestOption(CaptureRequest.CONTROL_AE_ANTIBANDING_MODE)
            seen += "$setting→$got${if (listed) "" else " (not listed)"}"
            if (listed) {
                checked++
                if (!ok) fail("ST14", "Anti-flicker $setting: session CONTROL_AE_ANTIBANDING_MODE $got, expected $mode")
            }
        }
        r.effect = "Camera lists $modes. Session: ${seen.joinToString("; ")}"
        r.verdict = verdictFor("ST14", checked)
    }

    private fun capturePriority() {
        val r = row("ST04", "capturePriority")
        val override = camera().uiState.value.working.options.capturePriority
        if (override != null) {
            r.effect = "The current preset sets its own priority ($override); the global default does not apply to it"
            r.verdict = "persisted only"
            return
        }
        val seen = mutableListOf<String>()
        setStored { it.copy(capturePriority = CapturePriority.SPEED) }
        val speedOk = pollUntil(15_000) { imageCapture()?.captureMode.let { it == ImageCapture.CAPTURE_MODE_ZERO_SHUTTER_LAG || it == ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY } }
        seen += "SPEED→captureMode ${modeName(imageCapture()?.captureMode)}"
        setStored { it.copy(capturePriority = CapturePriority.QUALITY) }
        val qualityOk = pollUntil(15_000) { imageCapture()?.captureMode == ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY }
        seen += "QUALITY→captureMode ${modeName(imageCapture()?.captureMode)}"
        if (!speedOk) fail("ST04", "Speed priority: ImageCapture mode ${modeName(imageCapture()?.captureMode)}, expected zero shutter lag or minimum latency")
        if (!qualityOk) fail("ST04", "Quality priority: ImageCapture mode not MAXIMIZE_QUALITY")
        r.effect = "Bound ImageCapture: ${seen.joinToString("; ")}"
        r.verdict = verdictFor("ST04", 1)
    }

    private fun skinProtection() {
        val r = row("ST13", "protectSkinTones")
        // Looks carry their skin protection inside their baked LUT (always on, checked by the
        // MonkSkinTest unit tests); the GPU stage's skin weight, which this setting drives, only
        // comes into play for a hue-shifting filter (GradeParams.combine: warmth/tint/split). So
        // the probe is a warm filter with no look.
        val originalFilter = camera().uiState.value.working.filter
        onMain { camera().setLook(Look.NONE) }
        onMain { camera().setFilter { it.copy(warmth = 0.6f, intensity = 1f) } }
        pause(1500)
        setStored { it.copy(protectSkinTones = true) }
        pollUntil(10_000) { skinProtect()?.let { it > 0f } == true }
        val on = skinProtect()
        shot("skin-protect-on-warm-filter")
        setStored { it.copy(protectSkinTones = false) }
        pollUntil(10_000) { skinProtect() == 0f }
        val off = skinProtect()
        shot("skin-protect-off-warm-filter")
        onMain { camera().setFilter { originalFilter } }
        r.effect = "Viewfinder GPU grade with a warm filter (warmth 0.6): skin protection weight on=$on, off=$off. " +
            "Looks keep skin protection in their LUT whatever this setting says"
        if (on == null || off == null) fail("ST13", "GPU grade not readable (on=$on, off=$off)")
        else if (!(on > 0f && off < on)) fail("ST13", "Skin protection weight did not follow the setting (on=$on, off=$off)")
        r.verdict = verdictFor("ST13", 1)
    }

    private fun flash() {
        val r = row("ST12", "flash")
        r.changedTo = "OFF, ON, AUTO (settings store)"
        r.persisted = "No Settings row for the global flash: it can only be set per preset from the camera screen"
        val override = camera().uiState.value.working.options.flash
        if (override != null) {
            r.effect = "The current preset sets its own flash ($override); the global default does not apply to it"
            r.verdict = "persisted only"
            return
        }
        val seen = mutableListOf<String>()
        var ok = true
        // The quick-bar flash icon is shown only when the back camera has a flash unit
        // (CameraScreen: hasFlash || front photo). The emulator's back camera has none, so there
        // the icon must be absent and only the bound ImageCapture flash mode is checked.
        val hasFlash = camera().uiState.value.capabilities?.hasFlash == true
        if (!hasFlash) seen += "camera has no flash unit: icon hidden by design, ImageCapture mode checked"
        listOf(
            FlashSetting.OFF to ImageCapture.FLASH_MODE_OFF,
            FlashSetting.ON to ImageCapture.FLASH_MODE_ON,
            FlashSetting.AUTO to ImageCapture.FLASH_MODE_AUTO,
        ).forEach { (setting, mode) ->
            setStored { it.copy(flash = setting) }
            val bound = pollUntil(10_000) { imageCapture()?.flashMode == mode }
            val icon = device.wait(Until.findObject(By.desc(Pattern.compile("(Flash|Torch|Screen flash) .* for this preset"))), 3_000)?.contentDescription
            seen += "$setting→flashMode ${imageCapture()?.flashMode}, icon '$icon'"
            val iconOk = if (!hasFlash) {
                icon == null
            } else {
                icon?.startsWith(
                    when (setting) {
                        FlashSetting.OFF -> "Flash off"
                        FlashSetting.ON -> "Flash on"
                        FlashSetting.AUTO -> "Flash auto"
                    },
                ) == true
            }
            if (!bound) fail("ST12", "Global flash $setting: ImageCapture flash mode ${imageCapture()?.flashMode}, expected $mode")
            if (!iconOk) fail("ST12", "Global flash $setting: camera screen icon '$icon'")
            ok = ok && bound && iconOk
        }
        r.effect = seen.joinToString("; ")
        r.verdict = if (ok) "PASS (effect); no Settings row" else "FAIL"
    }

    private fun grid() {
        val r = row("ST11", "grid")
        setStored { it.copy(grid = GridStyle.OFF) }
        pause(2000)
        val off = screenshot() ?: error("No screenshot")
        Gallery.save(section, String.format(java.util.Locale.US, "%03d-grid-off", ++index), off)
        val w = off.width
        val notes = mutableListOf<String>()
        var ok = true
        for (style in listOf(GridStyle.THIRDS, GridStyle.SQUARE)) {
            setStored { it.copy(grid = style) }
            pause(2000)
            val on = screenshot() ?: error("No screenshot")
            Gallery.save(section, String.format(java.util.Locale.US, "%03d-grid-%s", ++index, style.name.lowercase()), on)
            val cols = peaks(on, off, vertical = true)
            val lines = peaks(on, off, vertical = false)
            val third = w / 3.0
            val colsOk = cols.size == 2 && abs(cols[1] - cols[0] - third) < 0.04 * w
            val rowsOk = when (style) {
                GridStyle.THIRDS -> lines.size == 2
                // Square: the square's top and bottom edges plus its two inner lines, a third of the width apart.
                else -> lines.size == 4 && lines.zipWithNext().all { (a, b) -> abs(b - a - third) < 0.04 * w }
            }
            notes += "$style: vertical lines at x=$cols, horizontal at y=$lines (screen ${w}x${on.height}, a third of the width = ${third.toInt()} px)"
            if (!colsOk || !rowsOk) {
                ok = false
                fail("ST11", "Grid $style: lines at x=$cols, y=$lines do not match the ${style.name.lowercase()} layout")
            }
        }
        r.effect = notes.joinToString("; ")
        r.verdict = if (ok) "PASS" else "FAIL"
    }

    private fun quickShutter() {
        val r = row("ST20", "quickShutter")
        // Quick shutter fires the photo on touch-down (ShutterButton fireOnPress), but only when
        // holding the shutter does nothing else: by default a hold in photo mode records a quick
        // video (CameraExtras.holdShutter = RECORD_VIDEO), which turns fireOnPress off and makes a
        // long press a video. So hold is set to "Nothing" (and hold-for-burst off) for this check:
        // then quick on = the photo starts while the finger is down, quick off = on release.
        val extras = container().cameraExtras
        val originalHold = extras.extras.value.holdShutter
        extras.update { it.copy(holdShutter = HoldShutter.NOTHING) }
        pollUntil(5_000) { extras.extras.value.holdShutter == HoldShutter.NOTHING }
        val seen = mutableListOf<String>()
        var ok = true
        try {
        for (quick in listOf(false, true)) {
            setStored { it.copy(quickShutter = quick, burstOnHold = false) }
            pause(1500)
            waitFor("camera idle", 60_000) { camera().uiState.value.cameraReady && !camera().uiState.value.busy }
            val shutter = device.wait(Until.findObject(By.desc(Pattern.compile("Take photo.*"))), 6_000) ?: error("No shutter")
            val at = shutter.visibleCenter
            val before = camera().uiState.value.lastCapture
            val down = SystemClock.uptimeMillis()
            inject(MotionEvent.ACTION_DOWN, down, at.x.toFloat(), at.y.toFloat())
            var startedWhileDown = false
            val holdEnd = SystemClock.elapsedRealtime() + 2_000
            while (SystemClock.elapsedRealtime() < holdEnd) {
                val s = camera().uiState.value
                if (s.busy || s.lastCapture != before) startedWhileDown = true
                pause(50)
            }
            inject(MotionEvent.ACTION_UP, down, at.x.toFloat(), at.y.toFloat())
            val saved = pollUntil(90_000) { camera().uiState.value.lastCapture != before && !camera().uiState.value.busy }
            seen += "quick shutter $quick: photo started while the finger was down = $startedWhileDown, saved = $saved"
            if (startedWhileDown != quick) {
                ok = false
                fail("ST20", "Quick shutter $quick: photo started during the 2 s press = $startedWhileDown")
            }
            if (!saved) {
                ok = false
                fail("ST20", "Quick shutter $quick: no photo saved after the press")
            }
        }
        } finally {
            extras.update { it.copy(holdShutter = originalHold) }
        }
        seen += "hold the shutter set to Nothing for the check (was $originalHold), restored"
        r.effect = seen.joinToString("; ")
        r.verdict = if (ok) "PASS" else "FAIL"
    }

    private fun keepRetouchOriginal() {
        val r = row("ST26", "keepRetouchOriginal")
        onMain { camera().setShootingMode(ShootingMode.BEAUTY) }
        waitFor("Beauty mode", 30_000) { camera().uiState.value.mode == ShootingMode.BEAUTY && camera().uiState.value.cameraReady }
        onMain { camera().setRetouch(RetouchSettings.of(com.presetcam.domain.retouch.RetouchStyle.NATURAL)) }
        pause(2000)
        val counts = mutableMapOf<Boolean, Int>()
        for (keep in listOf(false, true)) {
            setStored { it.copy(keepRetouchOriginal = keep, quickShutter = true) }
            pause(1500)
            waitFor("camera idle", 60_000) { camera().uiState.value.cameraReady && !camera().uiState.value.busy }
            val before = originals()
            val last = camera().uiState.value.lastCapture
            device.wait(Until.findObject(By.desc(Pattern.compile("Take photo.*"))), 6_000)?.click() ?: error("No shutter in Beauty")
            if (!pollUntil(120_000) { camera().uiState.value.lastCapture != last && !camera().uiState.value.busy }) error("Beauty photo not saved (keep=$keep)")
            pause(2500)
            counts[keep] = originals() - before
            shot("beauty-keep-original-$keep")
        }
        onMain { camera().setShootingMode(ShootingMode.PHOTO) }
        val off = counts[false] ?: 0
        val on = counts[true] ?: 0
        r.effect = "Beauty photo with Natural retouch: new '_original' copies with the setting off = $off, on = $on"
        when {
            off > 0 -> {
                fail("ST26", "An original was kept with the setting off ($off)")
                r.verdict = "FAIL"
            }
            on == 1 -> r.verdict = "PASS"
            on == 0 -> {
                r.effect += ". No original either way: the retouch did not run on the emulator's scene (no face), so the effect is not observable here"
                r.verdict = "persisted only"
            }
            else -> {
                fail("ST26", "Setting on kept $on originals for one photo")
                r.verdict = "FAIL"
            }
        }
    }

    /** Settings whose effect needs hardware the emulator does not have. */
    private fun notObservable() {
        val modes = camera().uiState.value.availableModes
        val lenses = "the emulator camera has no separate physical lenses"
        mapOf(
            "ST03" to "Lens lock needs physical lenses; $lenses",
            "ST28" to "Focus enhancer moves between physical lenses; $lenses",
            "ST06" to "Ultra HDR priority matters only when the camera saves Ultra HDR",
            "ST08" to "Keeping Ultra HDR with looks needs Ultra HDR capture",
            "ST07" to "Vendor Night/Portrait processing; modes offered here: ${modes.joinToString { it.label }}",
        ).forEach { (case, why) ->
            val r = rows[case] ?: return@forEach
            if (r.effect == "-") r.effect = why
            if (r.verdict == "-") r.verdict = "persisted only"
        }
    }

    // ---------------------------------------------------------------- summary

    private fun verdictFor(case: String, checked: Int): String = when {
        failures.any { it.startsWith("$case:") } -> "FAIL"
        checked == 0 -> "persisted only"
        else -> "PASS"
    }

    private fun writeSummary(restored: Boolean) {
        Gallery.note(section, "| Case | Setting | Changed to | Persisted | Effect checked | Verdict |")
        Gallery.note(section, "|---|---|---|---|---|---|")
        rows.values.sortedBy { it.case }.forEach { r ->
            if (r.verdict == "-" && failures.any { it.startsWith("${r.case}:") }) r.verdict = "FAIL"
            Gallery.note(section, "| ${r.case} | ${r.setting} | ${cell(r.changedTo)} | ${cell(r.persisted)} | ${cell(r.effect)} | ${r.verdict} |")
        }
        Gallery.note(section, "\nOriginal settings restored: ${if (restored) "yes" else "NO"}")
        if (!restored) failures += "restore: the original settings were not restored"
        Gallery.note(section, "\n${failures.size} problem(s):")
        failures.forEach { Gallery.note(section, "- $it") }
    }

    private fun cell(s: String): String = s.replace("|", "/").replace("\n", " ")

    private fun fail(case: String, message: String) {
        failures += "$case: $message"
        runCatching { shot("FAIL-$case") }
    }

    /** Runs one effect check; an exception fails it without stopping the others. */
    private fun effect(name: String, block: () -> Unit) {
        try {
            backToCamera()
            block()
        } catch (e: Throwable) {
            failures += "$name: ${e.javaClass.simpleName}: ${e.message}"
            Gallery.note(section, "- FAIL: $name: ${e.javaClass.simpleName}: ${e.message}")
            runCatching { shot("FAIL-${name.replace(Regex("[^a-z0-9]+"), "-")}") }
        }
    }

    // ---------------------------------------------------------------- app internals

    private fun container() = (Gallery.target.applicationContext as PresetCamApp).container

    private fun repository(): SettingsRepository = container().settingsRepository

    private fun engine(): CameraEngine = container().cameraEngine

    private fun setStored(transform: (AssistantSettings) -> AssistantSettings) {
        runBlocking { repository().update(transform) }
        pause(800)
    }

    private inline fun <reified T> engineField(name: String): T? = runCatching {
        val f = CameraEngine::class.java.getDeclaredField(name)
        f.isAccessible = true
        f.get(engine()) as T?
    }.getOrNull()

    private fun liveOptions(): CaptureRequestOptions? = engineField("liveOptions")

    private fun imageCapture(): ImageCapture? = engineField("imageCapture")

    private fun boundCamera(): Camera? = engineField("camera")

    private fun skinProtect(): Float? = runCatching {
        val grade = engineField<Any>("activeGrade") ?: return null
        grade.javaClass.getMethod("getSkinProtect").invoke(grade) as Float
    }.getOrNull()

    private fun characteristic(key: CameraCharacteristics.Key<IntArray>): IntArray? = runCatching {
        val cam = boundCamera() ?: return null
        Camera2CameraInfo.from(cam.cameraInfo).getCameraCharacteristic(key)
    }.getOrNull()

    private fun modeName(mode: Int?): String = when (mode) {
        ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY -> "MAXIMIZE_QUALITY"
        ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY -> "MINIMIZE_LATENCY"
        ImageCapture.CAPTURE_MODE_ZERO_SHUTTER_LAG -> "ZERO_SHUTTER_LAG"
        else -> "$mode"
    }

    /**
     * The settings as stored on disk (DataStore "settings"): the JSON value of assistant_json,
     * cut out of the preferences protobuf and decoded with the app's own codec.
     */
    private fun readSettingsFile(): AssistantSettings? = runCatching {
        val file = File(Gallery.target.filesDir, "datastore/settings.preferences_pb")
        val text = String(file.readBytes(), Charsets.ISO_8859_1)
        val keyAt = text.indexOf("assistant_json")
        val start = text.indexOf('{', if (keyAt >= 0) keyAt else 0)
        var depth = 0
        var inString = false
        var end = -1
        var i = start
        while (i < text.length) {
            val ch = text[i]
            if (inString) {
                if (ch == '\\') i++ else if (ch == '"') inString = false
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            end = i
                            break
                        }
                    }
                }
            }
            i++
        }
        val json = String(text.substring(start, end + 1).toByteArray(Charsets.ISO_8859_1), Charsets.UTF_8)
        PresetCodec.json.decodeFromString(AssistantSettings.serializer(), json)
    }.getOrNull()

    private fun originals(): Int {
        Gallery.target.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media._ID),
            "${MediaStore.Images.Media.DISPLAY_NAME} LIKE ?",
            arrayOf("%_original%"),
            null,
        )?.use { return it.count }
        return 0
    }

    // ---------------------------------------------------------------- screen helpers

    /** Columns (vertical lines) or rows (horizontal lines) where [on] is clearly brighter than [off]. */
    private fun peaks(on: Bitmap, off: Bitmap, vertical: Boolean): List<Int> {
        val w = on.width
        val h = on.height
        val length = if (vertical) w else h
        val profile = DoubleArray(length)
        val across = if (vertical) h else w
        val step = 2
        for (p in 0 until length) {
            var sum = 0.0
            var n = 0
            var q = 0
            while (q < across) {
                val (x, y) = if (vertical) p to q else q to p
                sum += luma(on.getPixel(x, y)) - luma(off.getPixel(x, y))
                n++
                q += step
            }
            profile[p] = sum / n
        }
        val sorted = profile.sorted()
        val median = sorted[sorted.size / 2]
        val mad = profile.map { abs(it - median) }.sorted()[profile.size / 2]
        // A 35% white line over the whole length lifts its column or row by tens of levels; live preview noise does not.
        val threshold = median + maxOf(6.0, 8 * mad)
        val found = mutableListOf<Int>()
        var p = 0
        while (p < length) {
            if (profile[p] > threshold) {
                var end = p
                while (end + 1 < length && profile[end + 1] > threshold) end++
                if (end - p < 12) found += (p + end) / 2
                p = end + 1
            } else {
                p++
            }
        }
        return found
    }

    private fun luma(c: Int): Double = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)

    private fun inject(action: Int, downTime: Long, x: Float, y: Float) {
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        instrumentation.uiAutomation.injectInputEvent(event, true)
        event.recycle()
    }

    private fun openSettings() {
        backToCamera()
        CameraUi.control(device, "Settings").click()
        device.wait(Until.hasObject(By.textStartsWith("Camera settings")), 8_000)
        pause(1000)
    }

    private fun onCamera(): Boolean = device.hasObject(By.desc(Pattern.compile("Take photo.*|Start recording.*|Stop recording.*")))

    private fun backToCamera() {
        repeat(5) {
            if (onCamera()) return
            if (device.currentPackageName != APP_PACKAGE) {
                runCatching { scenario.close() }
                scenario = ActivityScenario.launch(MainActivity::class.java)
                pause(3000)
                return@repeat
            }
            device.pressBack()
            pause(1200)
        }
        if (!onCamera()) error("Could not get back to the camera screen")
    }

    /**
     * The settings row whose text starts with [title]: back to the top, then slow drags down that
     * stop before the finger lifts, so no row is flung past between two looks.
     */
    private fun findRow(title: String): UiObject2 {
        fun find(): UiObject2? = device.wait(Until.findObject(By.textStartsWith(title)), ROW_SETTLE_MS) // waits for the list to settle; a lone look can catch it mid-drag
        find()?.let { return it }
        val w = device.displayWidth
        val h = device.displayHeight
        // The screen counts as still only after three looks in a row show the same text: one
        // unchanged look can be a drag the list did not take (a frame dropped mid-gesture).
        var last = ""
        var same = 0
        for (i in 0 until 60) {
            val now = visibleText()
            same = if (now == last) same + 1 else 0
            if (same >= 3) break
            last = now
            device.swipe(w / 2, (h * 0.35).toInt(), w / 2, (h * 0.75).toInt(), 15)
            pause(500)
        }
        last = ""
        same = 0
        for (i in 0 until 250) {
            find()?.let { return it }
            val now = visibleText()
            same = if (now == last) same + 1 else 0
            if (same >= 3) break
            last = now
            device.swipe(w / 2, (h * 0.65).toInt(), w / 2, (h * 0.45).toInt(), 60)
            pause(600)
        }
        return find() ?: error("Settings row '$title' not found")
    }

    /** All text of a row: its own (merged) text and that of its parent's children. */
    /** [obj] moved a quarter of the screen towards the middle, found again by its [title]. */
    private fun centred(obj: UiObject2, title: String): UiObject2 {
        val w = device.displayWidth
        val h = device.displayHeight
        val y = runCatching { obj.visibleBounds.centerY() }.getOrDefault(h / 2)
        if (y > h / 2) device.swipe(w / 2, (h * 0.70).toInt(), w / 2, (h * 0.45).toInt(), 20)
        else device.swipe(w / 2, (h * 0.40).toInt(), w / 2, (h * 0.65).toInt(), 20)
        SystemClock.sleep(ROW_SETTLE_MS)
        return device.wait(Until.findObject(By.textStartsWith(title)), ROW_SETTLE_MS) ?: obj
    }

    private fun rowText(obj: UiObject2): String {
        val parts = mutableListOf<String>()
        fun collect(o: UiObject2, depth: Int) {
            o.text?.let { parts += it }
            if (depth < 3) o.children.forEach { collect(it, depth + 1) }
        }
        collect(runCatching { obj.parent }.getOrNull() ?: obj, 0)
        return parts.distinct().joinToString(" | ")
    }

    /** Checked state of a switch row: on the row itself or on its parent or children. */
    /**
     * Whether the Settings screen enables the row for [field], by the same rule as SettingsScreen.kt:
     * auto lens switching needs physical lenses; focus enhancer is off only when the lens list is
     * known to be empty; Ultra HDR rows need Ultra HDR capture with Auto HDR on.
     */
    private fun enabledByScreenRule(field: String, start: AssistantSettings): Boolean {
        val caps = camera().uiState.value.capabilities
        return when (field) {
            "autoLensSwitching" -> caps?.lenses?.isNotEmpty() == true
            "focusEnhancer" -> caps?.lenses?.isNotEmpty() != false
            "ultraHdrPriority", "looksKeepUltraHdr" -> start.autoHdr && caps?.supportsUltraHdr == true
            else -> true
        }
    }

    private fun disabledReason(field: String): String = when (field) {
        "autoLensSwitching", "focusEnhancer" -> "the emulator camera lists no physical lenses"
        "ultraHdrPriority", "looksKeepUltraHdr" -> "the emulator camera cannot save Ultra HDR"
        else -> "disabled on this camera"
    }

    /**
     * False when the found node or a switch inside it reports disabled. Ancestors are not read: above
     * the row is the whole card, whose other rows may be disabled.
     */
    private fun enabledOf(obj: UiObject2): Boolean =
        obj.isEnabled && (obj.findObject(By.checkable(true))?.isEnabled ?: true)

    private fun checkedOf(obj: UiObject2): Boolean? {
        if (obj.isCheckable) return obj.isChecked
        obj.parent?.let { if (it.isCheckable) return it.isChecked }
        obj.parent?.children?.firstOrNull { it.isCheckable }?.let { return it.isChecked }
        obj.findObject(By.checkable(true))?.let { return it.isChecked }
        return null
    }

    private fun visibleText(): String =
        // Positions too: a drag inside a tall card moves the page without changing which text shows.
        runCatching { device.findObjects(By.textContains("")).joinToString("|") { o -> "${o.text}@${runCatching { o.visibleBounds.top }.getOrDefault(-1)}" } }.getOrDefault("")

    private fun swipe(down: Boolean) {
        val w = device.displayWidth
        val h = device.displayHeight
        if (down) device.swipe(w / 2, (h * 0.72).toInt(), w / 2, (h * 0.32).toInt(), 25)
        else device.swipe(w / 2, (h * 0.32).toInt(), w / 2, (h * 0.72).toInt(), 25)
        pause(800)
    }

    private fun screenshot(): Bitmap? {
        device.waitForIdle(2_000)
        repeat(5) {
            instrumentation.uiAutomation.takeScreenshot()?.let { return it }
            pause(400)
        }
        return null
    }

    private fun shot(name: String) {
        val label = String.format(java.util.Locale.US, "%03d-%s", ++index, name)
        screenshot()?.let { Gallery.save(section, label, it); return }
        device.takeScreenshot(File(Gallery.dir(section), "$label.png"))
    }

    private fun pollUntil(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            if (runCatching(condition).getOrDefault(false)) return true
            pause(250)
        }
        return runCatching(condition).getOrDefault(false)
    }

    private fun waitFor(what: String, timeoutMs: Long, condition: () -> Boolean) {
        if (!pollUntil(timeoutMs, condition)) error("Timed out after ${timeoutMs / 1000}s waiting for $what")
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

    private companion object {
        /** The app under test, whichever package this build gives it. */
        val APP_PACKAGE: String get() = InstrumentationRegistry.getInstrumentation().targetContext.packageName
        const val ROW_SETTLE_MS = 1_200L
    }
}
