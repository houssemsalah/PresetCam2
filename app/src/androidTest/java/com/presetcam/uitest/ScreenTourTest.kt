package com.presetcam.uitest

import android.Manifest
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import android.view.InputDevice
import android.view.MotionEvent
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import com.presetcam.domain.develop.DevelopGroup
import com.presetcam.domain.develop.DevelopParam
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.presetcam.domain.ai.ModelTask
import kotlin.math.abs
import com.presetcam.MainActivity
import com.presetcam.PresetCamApp
import com.presetcam.camera.RecordingState
import com.presetcam.domain.Look
import com.presetcam.domain.ShootingMode
import com.presetcam.ui.CameraViewModel
import com.presetcam.ui.editor.EditorViewModel
import com.presetcam.ui.editor.developGroup
import java.io.File
import java.util.regex.Pattern
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Walks through PresetCam the way a person would, on an emulator, and saves a screenshot of
 * every screen and state: each shooting mode, looks, Beauty, Pro, front camera, capture, video,
 * the preset editor, every page of Settings, Camera Lab and the photo editor with its tools.
 *
 * Steps never stop the tour: a step that fails is written to screens/summary.md as FAIL with a
 * screenshot, and the tour goes on, so one broken screen doesn't hide the others. The test
 * fails at the end if any step failed.
 *
 * The emulator's camera is a virtual scene, so captures show the pipeline works, not how good
 * the S25 Ultra's photos look.
 */
@RunWith(AndroidJUnit4::class)
class ScreenTourTest {
    /** Fails the test when a screen, view model or camera object outlives it (docs/design/static-analysis.md). */
    @get:Rule(order = Int.MIN_VALUE)
    val leaks = DetectLeaksAfterTestSuccess()

    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device: UiDevice = UiDevice.getInstance(instrumentation)
    private val section = "screens"
    private var index = 0
    private val failures = mutableListOf<String>()
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Test
    fun tour() {
        Gallery.note(section, "# Screen tour on the emulator\n")
        scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            cameraTour()
            settingsTour()
            labTour()
            editorTour()
        } finally {
            Gallery.note(section, "\n${failures.size} step(s) failed.")
            scenario.close()
        }
        assertTrue("Steps failed: ${failures.joinToString()}", failures.isEmpty())
    }

    // ---------------------------------------------------------------- camera

    private fun cameraTour() {
        step("Camera opens") {
            waitFor("camera ready", 30_000) { camera().uiState.value.cameraReady }
            pause(2500)
            shot("camera-photo")
        }
        val modes = camera().uiState.value.availableModes
        Gallery.note(section, "Modes offered on this emulator: ${modes.joinToString { it.label }}")
        modes.forEach { mode ->
            step("Mode ${mode.label}") {
                selectMode(mode)
                shot("mode-${mode.name.lowercase()}")
                when (mode) {
                    ShootingMode.VIDEO -> {
                        val shutter = device.findObject(By.desc("Start recording")) ?: error("No Start recording button")
                        val at = shutter.visibleCenter
                        shutter.click()
                        waitFor("recording to start", 10_000) { camera().recording.value is RecordingState.Recording }
                        pause(3500)
                        shot("mode-video-recording")
                        stopRecording(at)
                        pause(3000)
                        shot("mode-video-stopped")
                        newestVideo()?.let { copyOut(it, "captures", "video") }
                    }
                    ShootingMode.PHOTO, ShootingMode.AUTO, ShootingMode.BEAUTY, ShootingMode.PRO -> capture("capture-${mode.name.lowercase()}")
                    else -> Unit
                }
            }
        }
        step("Looks panel") {
            selectMode(ShootingMode.PHOTO)
            clickAgainIfStale { CameraUi.control(device, Pattern.compile("Show looks.*")) }
            pause(1500)
            shot("looks-open")
            listOf(Look.WARM_FILM, Look.TEAL_ORANGE, Look.MONO_RED, Look.VIVID_POP).forEach { look ->
                var tapped = false
                for (attempt in 0 until 3) {
                    try {
                        val chip = scrollRowTo(look.label) ?: break
                        chip.click()
                        tapped = true
                        break
                    } catch (e: androidx.test.uiautomator.StaleObjectException) {
                        // The row redrew under the tap (the preview restyles as a look is chosen): find the chip again.
                        pause(700)
                    }
                }
                if (!tapped) camera().let { vm -> onMain { vm.setLook(look) } }.also { Gallery.note(section, "- ${look.label}: chip not reachable by swiping, set directly") }
                pause(2000)
                shot("look-${look.name.lowercase()}")
            }
            capture("capture-look-mono-red-teal")
            clickAgainIfStale { CameraUi.control(device, "Hide looks") }
            CameraUi.closeControls(device)
            camera().let { vm -> onMain { vm.setLook(Look.NONE) } }
            pause(1000)
        }
        step("Front camera") {
            // The shutter must be visible to accessibility on both cameras (R10: on the front camera
            // a full-screen flash view hid every control from TalkBack and UI automation).
            check(device.findObject(By.descStartsWith("Take photo")) != null) { "Back camera: the shutter has no accessible description" }
            click(By.desc("Switch to front camera"))
            pause(4000)
            shot("front-camera")
            check(device.findObject(By.descStartsWith("Take photo")) != null) { "Front camera: the shutter has no accessible description" }
            check(device.findObject(By.desc("Switch to back camera")) != null) { "Front camera: the camera switch is not accessible" }
            click(By.desc("Switch to back camera"))
            pause(4000)
        }
        step("Live sensor info") {
            CameraUi.control(device, "Show live sensor info").click()
            CameraUi.closeControls(device)
            pause(2000)
            shot("sensor-info")
            CameraUi.control(device, "Hide live sensor info").click()
            CameraUi.closeControls(device)
            // Off means the overlay (its 3A line: "AE …  AF …  AWB …") is gone from the viewfinder.
            if (!device.wait(Until.gone(By.textContains("AWB ")), 5_000)) error("Live sensor info did not turn off")
        }
        step("Preset editor sheet") {
            CameraUi.control(device, "Edit preset").click()
            pause(1500)
            shot("preset-editor-1")
            repeat(3) { i ->
                swipeUp()
                shot("preset-editor-${i + 2}")
            }
            device.pressBack()
            pause(1500)
        }
    }

    private fun selectMode(mode: ShootingMode) {
        if (camera().uiState.value.mode == mode) return
        val label = CameraUi.mode(device, mode)
        if (label != null) label.click() else camera().let { vm -> onMain { vm.setShootingMode(mode) } }.also { Gallery.note(section, "- ${mode.label}: label not on screen, set directly") }
        waitFor("mode ${mode.label}", 5_000) { camera().uiState.value.mode == mode }
        waitFor("camera ready in ${mode.label}", 20_000) { camera().uiState.value.cameraReady }
        pause(2500)
    }

    /** Presses the shutter and copies the saved photo into the gallery. */
    private fun capture(name: String) {
        val before = camera().uiState.value.lastCapture
        val started = SystemClock.elapsedRealtime()
        click(By.desc(Pattern.compile("Take photo.*")))
        // Smart modes merge several frames; the emulator renders in software and took 31 s on a good run.
        waitFor("photo saved", 90_000) { camera().uiState.value.lastCapture != before && !camera().uiState.value.busy }
        val ms = SystemClock.elapsedRealtime() - started
        pause(800)
        shot("$name-after")
        val uri = camera().uiState.value.lastCapture ?: return
        val file = copyOut(uri, "captures", name)
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(file.path, it) }
        Gallery.note(section, "- $name: saved ${size.outWidth}×${size.outHeight} in $ms ms. Message: ${camera().uiState.value.message ?: "none"}")
    }

    // ---------------------------------------------------------------- settings and lab

    private fun settingsTour() {
        step("Settings pages") {
            openSettings()
            pages("settings", max = 20)
        }
    }

    private fun labTour() {
        step("Camera Lab") {
            openSettings()
            scrollToText("Camera Lab").click()
            pause(1500)
            shot("lab-start")
            device.findObject(By.text("Run probe"))?.click()
            waitFor("probe done", 120_000) { device.hasObject(By.text("Run again")) || device.hasObject(By.text("Try again")) }
            pause(1000)
            pages("lab", max = 8)
            device.pressBack()
            pause(1500)
        }
    }

    // ---------------------------------------------------------------- editor

    private var face: android.graphics.RectF? = null

    private fun editorTour() {
        step("Gallery opens from the camera thumbnail, Edit opens the editor") {
            backToCamera()
            selectMode(ShootingMode.PHOTO)
            capture("capture-for-editor")
            // The thumbnail is labelled "Gallery, last capture" once the new photo is indexed.
            device.wait(Until.hasObject(By.res("thumbnail")), 20_000)
            click(By.res("thumbnail"))
            waitFor("gallery viewer open", 15_000) { device.hasObject(By.desc("Edit")) }
            pause(1500)
            shot("gallery-viewer")
            click(By.desc("Edit"))
            waitFor("editor open", 15_000) { device.hasObject(By.text("Save")) }
            pause(1500)
            shot("editor-from-thumbnail")
            Gallery.note(section, "- Editor from the camera thumbnail: opened with ${editor().state.value.originalWidth}x${editor().state.value.originalHeight}")
        }
        step("Editor opens from Settings") {
            if (!device.hasObject(By.text("Save"))) {
                openSettings()
                scrollToText("Photo editor").click()
                pause(2000)
            }
            shot("editor-intro")
        }
        step("Editor loads a portrait") {
            val sample = Gallery.samples().filter { it.name != "coffee" && it.name != "chelsea" && it.name != "rocket" }
                .maxByOrNull { it.bitmap.width * it.bitmap.height } ?: error("No portrait sample")
            face = runCatching { findFace(sample.bitmap) }.getOrNull()
            val uri = insertPhoto(sample.bitmap, "presetcam-test-${sample.name}.jpg")
            editor().let { vm -> onMain { vm.open(uri) } }
            waitFor("photo rendered", 60_000) { editor().state.value.preview != null && editor().state.value.busy == null }
            pause(1000)
            Gallery.note(section, "- Editor: ${sample.name} ${sample.bitmap.width}x${sample.bitmap.height}, faces found by the editor: ${editor().state.value.faces}")
            shot("editor-loaded")
        }
        step("Portrait tab") {
            tabTo("Portrait")
            waitFor("Portrait tools", 6_000) { editor().state.value.tab.name == "PORTRAIT" }
            shot("editor-portrait-tab")
        }
        // Portrait tab: every tool opens, its slider goes to 100, then most are cancelled and a few applied.
        val apply = setOf("Smooth", "Whiten", "Eye size", "Slim")
        listOf("Smooth", "Acne", "Skin tone", "Redness", "Dark circles", "Whiten", "Eyes", "Eye size", "Slim", "Face light", "Contour").forEach { tool ->
            step("Portrait tool $tool") { tryTool(tool, right = true, apply = tool in apply) }
        }
        step("Portrait Manual brush and eraser (Smooth)") {
            (toolRowTo("Smooth") ?: error("No Smooth tool")).click()
            waitRendered()
            click(By.text("Manual"))
            pause(600)
            shot("editor-smooth-manual-empty")
            val area = photoArea()
            val f = face ?: error("No face box to paint on")
            val y = f.top + f.height() * 0.62f
            val a = toScreen(area, f.left + f.width() * 0.18f, y)
            val b = toScreen(area, f.left + f.width() * 0.48f, y)
            device.swipe(a.x, a.y, b.x, b.y, 40)
            waitRendered()
            val strokes = editor().state.value.session?.step?.strokes?.size ?: 0
            Gallery.note(section, "- Manual Smooth: strokes after one drag over the cheek: $strokes")
            shot("editor-smooth-manual-painted")
            click(By.desc("Eraser"))
            pause(400)
            val mid = toScreen(area, f.left + f.width() * 0.33f, y)
            device.swipe(mid.x, mid.y, b.x, b.y, 30)
            waitRendered()
            shot("editor-smooth-manual-erased")
            val erased = editor().state.value.session?.step?.strokes?.count { it.erase } ?: 0
            Gallery.note(section, "- Manual Smooth: eraser strokes: $erased")
            click(By.desc("Undo"))
            waitRendered()
            Gallery.note(section, "- Manual Smooth: Undo inside the tool leaves ${editor().state.value.session?.step?.strokes?.size} stroke(s)")
            click(By.desc("Apply Smooth"))
            waitRendered()
            if (strokes == 0) error("The drag didn't paint anything")
        }
        // Light, Colour, Effects and Detail: the 0.13 develop sliders. Each one is dragged to its
        // ends like a finger; most are reset by double tap, a few are kept for the save.
        val keep = setOf(DevelopParam.EXPOSURE, DevelopParam.SHADOWS, DevelopParam.TEMPERATURE, DevelopParam.VIBRANCE, DevelopParam.CLARITY, DevelopParam.SHARPENING)
        DevelopGroup.entries.forEach { group ->
            step("${group.label} tab") {
                tabTo(group.label)
                waitFor("${group.label} sliders", 6_000) { editor().state.value.tab.developGroup == group }
                pause(800)
                shot("editor-${group.name.lowercase()}-tab")
            }
            DevelopParam.inGroup(group).filter { it.parent == null }.forEach { p ->
                step("${group.label} slider ${p.label}") { tryDevelopSlider(p, keepAt = if (p in keep) p.default + (p.max - p.default) * 0.3f else null) }
            }
            step("${group.label} sub-sliders appear under a used slider") {
                val children = DevelopParam.inGroup(group).filter { it.parent != null }
                if (children.isEmpty()) return@step
                val parent = children.first().parent!!
                editor().let { vm -> onMain { vm.setSlider(parent, parent.default + (parent.max - parent.default) * 0.5f) } }
                waitRendered()
                // Editor Style A: a used slider's sub-sliders join the tool row after it.
                val shown = children.count { c -> searchToolRow(c.label) != null }
                shot("editor-${group.name.lowercase()}-children")
                Gallery.note(section, "- ${parent.label} used: ${shown} of ${children.size} sub-sliders show (${children.joinToString { it.label }})")
                if (parent !in keep) editor().let { vm -> onMain { vm.setSlider(parent, parent.default) } }
                waitRendered()
            }
        }
        step("Type a value: tap the Exposure value") {
            tabTo("Light")
            waitRendered()
            (searchToolRow("Exposure") ?: error("No Exposure in the tool row (shows: ${panelTexts()})")).click()
            pause(600)
            val ruler = device.wait(Until.findObject(By.desc("Exposure slider")), 5_000)?.visibleBounds ?: error("No Exposure ruler")
            // The ruler's value sits just above its ticks (the tool row shows a smaller copy higher up).
            val value = device.findObjects(By.text(Pattern.compile("[+-]?[0-9]+\\.[0-9]+( EV)?")))
                .filter { it.visibleCenter.y < ruler.top + 4 }
                .maxByOrNull { it.visibleCenter.y } ?: error("No Exposure value")
            value.click()
            val field = device.wait(Until.findObject(By.clazz("android.widget.EditText")), 5_000) ?: error("No typing box")
            shot("editor-type-value")
            field.text = "1.25"
            click(By.text("Set"))
            waitRendered()
            Gallery.note(section, "- Typed 1.25 into Exposure: slider now ${editor().state.value.settings[DevelopParam.EXPOSURE]}")
        }
        step("Group Reset button") {
            tabTo("Effects")
            editor().let { vm -> onMain { vm.setSlider(DevelopParam.VIGNETTE, -40f); vm.setSlider(DevelopParam.GRAIN, 30f) } }
            waitRendered()
            (searchToolRow("Reset") ?: error("No Reset in the tool row")).click()
            waitRendered()
            Gallery.note(section, "- Effects Reset: Effects is default again: ${editor().state.value.settings.isDefault(DevelopGroup.EFFECTS)}")
        }
        step("AI tab: download the denoise model and run it") {
            click(By.text("AI"))
            pause(800)
            shot("editor-ai-tab")
            val denoise = toolRowTo("AI denoise") ?: device.findObject(By.text(Pattern.compile("AI denoise.*")))
            if (denoise != null) denoise.click() else (toolRowTo("Models") ?: error("No AI denoise tool and no Models button")).click()
            pause(1500)
            Gallery.note(section, "- AI denoise without a model says: ${editor().state.value.message}; models sheet open: ${editor().state.value.showModels}")
            if (editor().state.value.showModels) {
                waitFor("model list", 30_000) { device.hasObject(By.text("Download")) || device.hasObject(By.text("Delete")) }
                pause(800)
                shot("editor-models-sheet")
                val label = device.findObject(By.text(Pattern.compile("AI denoise ·.*"))) ?: error("No denoise model in the list")
                val y = label.visibleCenter.y
                val button = device.findObjects(By.text("Download")).minByOrNull { abs(it.visibleCenter.y - y) }
                if (button != null) {
                    val started = SystemClock.elapsedRealtime()
                    button.click()
                    pause(3000)
                    shot("editor-model-downloading")
                    waitFor("denoise model installed", 300_000) { ModelTask.DENOISE in editor().state.value.installed }
                    Gallery.note(section, "- Denoise model downloaded from the app in ${(SystemClock.elapsedRealtime() - started) / 1000} s")
                    pause(800)
                    shot("editor-model-installed")
                }
                device.pressBack()
                pause(1000)
            }
            (toolRowTo("AI denoise") ?: error("No AI denoise tool after download")).click()
            val started = SystemClock.elapsedRealtime()
            pause(1500)
            waitFor("AI denoise render", 420_000) { editor().state.value.busy == null }
            Gallery.note(section, "- AI denoise preview took ${(SystemClock.elapsedRealtime() - started) / 1000} s on the emulator's CPU; note: ${editor().state.value.toolNote ?: editor().state.value.message}")
            pause(800)
            shot("editor-ai-denoise")
            // Cancelled so the full-size save later doesn't run the model over the whole photo on the emulator's CPU.
            click(By.desc("Cancel AI denoise"))
            waitRendered()
        }
        step("Compare: before and after, side by side, off") {
            // Editor Style A: tapping the compare icon opens the before and after screen (split photo
            // and the list of changes); side by side is in More options.
            click(By.desc(Pattern.compile("Before and after.*")))
            pause(1200)
            shot("editor-compare-split")
            val area = photoArea()
            val cy = (area.top + area.bottom) / 2
            device.drag(area.centerX(), cy, area.left + area.width() / 4, cy, 30)
            pause(800)
            shot("editor-compare-split-dragged")
            click(By.desc("Close before and after"))
            pause(600)
            click(By.desc("More options"))
            click(By.text("Side by side"))
            pause(1200)
            shot("editor-compare-side-by-side")
            Gallery.note(section, "- Compare mode now ${editor().state.value.compare}, against: ${editor().state.value.compareTitle}")
            click(By.desc("More options"))
            click(By.text("Stop side by side"))
            pause(600)
        }
        step("Histogram and clipping") {
            val hist = editor().state.value.histogram
            Gallery.note(section, "- Histogram shown: ${hist != null}; shadows clipped ${hist?.shadowClip}, highlights clipped ${hist?.highlightClip}")
            editor().let { vm -> onMain { vm.toggleClipping() } }
            waitRendered()
            shot("editor-clipping-shown")
            Gallery.note(section, "- Clipping view on: ${editor().state.value.showClipping}, label shown: ${device.hasObject(By.text("Clipping shown"))}")
            editor().let { vm -> onMain { vm.toggleClipping() } }
            // The histogram starts hidden for a clean photo: show it, then hide it again.
            click(By.desc("More options"))
            click(By.text("Show histogram"))
            pause(500)
            shot("editor-histogram-shown")
            click(By.desc("More options"))
            click(By.text("Hide histogram"))
            pause(400)
        }
        step("Hold to compare (button and long press on the photo)") {
            // The photo redraws as it renders, so the icon found can go stale: find it again.
            val c = (1..5).firstNotNullOfOrNull {
                freshTree()
                runCatching { device.wait(Until.findObject(By.desc(Pattern.compile("Before and after.*"))), 3_000)?.visibleCenter }.getOrNull()
                    ?: run { pause(500); null }
            } ?: error("No compare icon")
            // Every press is let go, even when a step inside fails, so no finger stays down for the next steps.
            device.executeShellCommand("input motionevent DOWN ${c.x} ${c.y}")
            try {
                pause(900)
                shot("editor-hold-before")
            } finally {
                device.executeShellCommand("input motionevent UP ${c.x} ${c.y}")
            }
            pause(800)
            val area = photoArea()
            device.executeShellCommand("input motionevent DOWN ${area.centerX()} ${area.centerY()}")
            val label = try {
                pause(1200)
                runCatching { device.findObjects(By.text(Pattern.compile("Original|Before .*|Version .*"))).joinToString { it.text } }.getOrDefault("")
                    .also { shot("editor-longpress-before") }
            } finally {
                device.executeShellCommand("input motionevent UP ${area.centerX()} ${area.centerY()}")
            }
            pause(500)
            Gallery.note(section, "- Long press on the photo shows: ${label.ifEmpty { "no Before label" }}")
        }
        step("History and versions") {
            // Close a before and after view left open, then open the menu (twice if the first tap is lost).
            device.findObject(By.desc("Close before and after"))?.let { runCatching { it.click() }; pause(600) }
            click(By.desc("More options"))
            if (device.wait(Until.findObject(By.text("History and versions")), 3_000) == null) click(By.desc("More options"))
            click(By.text("History and versions"))
            waitFor("history sheet", 6_000) { editor().state.value.showHistory }
            pause(1000)
            shot("editor-history")
            val doc = editor().state.value.document
            Gallery.note(section, "- History: ${doc.entries.size} entries (${doc.entries.takeLast(6).joinToString { it.label }}), at ${doc.position}")
            editor().let { vm -> onMain { vm.saveVersion("Test version") } }
            pause(800)
            val mid = (doc.entries.size / 2).coerceAtLeast(1)
            editor().let { vm -> onMain { vm.jumpTo(mid) } }
            waitRendered()
            shot("editor-history-jumped")
            editor().let { vm -> onMain { vm.restoreVersion("Test version") } }
            waitRendered()
            Gallery.note(section, "- Saved a version, jumped to step $mid, restored the version: settings back to ${editor().state.value.settings.changed.size} changed sliders; versions ${editor().state.value.document.versions.map { it.name }}")
            device.pressBack()
            pause(800)
            if (editor().state.value.showHistory) editor().let { vm -> onMain { vm.showHistory(false) } }
        }
        step("Pinch zoom and full-size detail") {
            val area = photoArea()
            val f = face
            val center = if (f != null) toScreen(area, f.centerX(), f.centerY()) else android.graphics.Point(area.centerX(), area.centerY())
            pinch(center.x, center.y, 40, area.width() / 3)
            // The app renders a full-size patch only when the zoom goes past 1.3x the preview's own resolution.
            waitFor("editor idle after zoom", 30_000) { editor().state.value.busy == null }
            val gotDetail = runCatching { waitFor("full-size detail patch", 30_000) { editor().state.value.detail != null }; true }.getOrDefault(false)
            Gallery.note(section, "- Detail patch while zoomed in: $gotDetail")
            pause(800)
            shot("editor-zoomed-detail")
            pinch(center.x, center.y, area.width() / 3, 30)
            pause(1200)
            Gallery.note(section, "- Detail patch after zooming out: ${editor().state.value.detail != null}")
        }
        step("Editor undo and redo") {
            val before = editor().state.value.document.current
            click(By.desc("Undo"))
            waitRendered()
            shot("editor-undo")
            val undone = editor().state.value.document.current != before
            click(By.desc("Redo"))
            waitRendered()
            Gallery.note(section, "- Undo changed the photo: $undone; Redo brought it back: ${editor().state.value.document.current == before}")
        }
        step("Editor save") {
            Gallery.note(section, "- Before save: tools ${editor().state.value.history.steps.joinToString { "${it.tool.label} ${it.intensity} ${it.mode.label}" }}; sliders ${editor().state.value.settings.summary()}")
            click(By.text("Save"))
            waitFor("saved", 180_000) { !editor().state.value.saving && editor().state.value.message != null }
            pause(800)
            shot("editor-saved")
            Gallery.note(section, "- Save says: ${editor().state.value.message}")
            newestPhoto()?.let { copyOut(it, "captures", "editor-saved-copy") }
        }
        listOf("SEND" to "Gallery Share to PresetCam", "EDIT" to "Gallery Edit with PresetCam").forEach { (action, title) ->
            step(title) {
                val sample = Gallery.samples().first { it.name == "astronaut" }
                val uri = insertPhoto(sample.bitmap, "presetcam-share-${action.lowercase()}.jpg")
                val handlers = device.executeShellCommand("cmd package query-activities -a android.intent.action.$action -t image/jpeg")
                Gallery.note(section, "- PresetCam offered for $action of a photo: ${handlers.contains(APP_PACKAGE)}")
                val extra = if (action == "SEND") "--eu android.intent.extra.STREAM $uri" else "-d $uri"
                device.executeShellCommand("am start -a android.intent.action.$action -t image/jpeg $extra --grant-read-uri-permission -n $APP_PACKAGE/com.presetcam.MainActivity")
                waitFor("editor opened with the shared photo", 30_000) { editor().state.value.source == uri && editor().state.value.preview != null }
                pause(1500)
                shot("editor-from-${action.lowercase()}")
                Gallery.note(section, "- $title: editor opened ${editor().state.value.originalWidth}x${editor().state.value.originalHeight}")
            }
        }
    }

    /** Opens [label] from the tool row, moves its strength slider to one end, then applies or cancels it. */
    private fun tryTool(label: String, right: Boolean, apply: Boolean) {
        (toolRowTo(label) ?: error("No $label in the tool row")).click()
        waitRendered()
        val session = editor().state.value.session ?: error("$label didn't open: ${editor().state.value.message}")
        val slug = label.lowercase().replace(' ', '-')
        shot("editor-$slug")
        val slider = findSlider() ?: error("No slider for $label")
        dragSlider(slider, session.step.intensity, session.step.tool.minIntensity, right)
        pause(600)
        waitRendered()
        val now = editor().state.value
        Gallery.note(section, "- $label (${session.step.mode.label}) slider to the ${if (right) "right" else "left"} end: ${now.session?.step?.intensity}" +
            (now.toolNote?.let { "; note: $it" } ?: ""))
        shot("editor-$slug-end")
        click(By.desc(if (apply) "Apply $label" else "Cancel $label"))
        waitRendered()
    }

    /**
     * Moves a ruler (editor Style A) to one end, as a finger would: the ticks are dragged, so the value
     * rises as they move left. Two strokes across cover the whole range.
     */
    @Suppress("UNUSED_PARAMETER")
    private fun dragSlider(slider: UiObject2, value: Int, min: Int, right: Boolean) = dragRuler(slider.visibleBounds, right)

    private fun dragRuler(b: android.graphics.Rect, up: Boolean) {
        val inset = (16 * Gallery.target.resources.displayMetrics.density).toInt()
        repeat(3) {
            if (up) device.drag(b.right - inset, b.centerY(), b.left + inset, b.centerY(), 20)
            else device.drag(b.left + inset, b.centerY(), b.right - inset, b.centerY(), 20)
            pause(250)
        }
    }

    /** The photo area on screen: between the top bar and the compare icon at the photo's lower right. */
    private fun photoArea(): android.graphics.Rect {
        // The photo redraws as it renders, so a found view can go stale: read the screen afresh and try again.
        fun bounds(selector: androidx.test.uiautomator.BySelector, what: String): android.graphics.Rect {
            repeat(6) {
                freshTree()
                runCatching { device.findObject(selector)?.visibleBounds }.getOrNull()?.let { return it }
                pause(400)
            }
            error("No $what")
        }
        val back = bounds(By.desc("Back"), "Back button")
        val compare = bounds(By.desc(Pattern.compile("Before and after.*|Close before and after")), "compare icon")
        val dp = Gallery.target.resources.displayMetrics.density
        return android.graphics.Rect(0, back.bottom + (4 * dp).toInt(), device.displayWidth, compare.bottom + (6 * dp).toInt())
    }

    /** Where photo pixel ([x], [y]) is on screen while the photo is fitted (not zoomed). */
    private fun toScreen(area: android.graphics.Rect, x: Float, y: Float): android.graphics.Point {
        val s = editor().state.value
        val k = minOf(area.width().toFloat() / s.originalWidth, area.height().toFloat() / s.originalHeight)
        val left = area.left + (area.width() - s.originalWidth * k) / 2f
        val top = area.top + (area.height() - s.originalHeight * k) / 2f
        return android.graphics.Point((left + x * k).toInt(), (top + y * k).toInt())
    }

    private fun findFace(bitmap: Bitmap): android.graphics.RectF? = kotlinx.coroutines.runBlocking {
        val diagnostics = com.presetcam.diagnostics.DiagnosticsLog(Gallery.target)
        val pe = com.presetcam.processing.PhotoEditor(Gallery.target, com.presetcam.ai.ModelStore(Gallery.target, diagnostics), com.presetcam.ai.DeviceProfiler(Gallery.target), diagnostics)
        try {
            pe.findFaces(bitmap).firstOrNull()?.bounds?.let { android.graphics.RectF(it.left, it.top, it.right, it.bottom) }
        } finally {
            pe.close()
        }
    }

    /** Two fingers moving apart (or together) around ([cx], [cy]), from [fromGap] to [toGap] pixels each side. */
    private fun pinch(cx: Int, cy: Int, fromGap: Int, toGap: Int) {
        val ui = instrumentation.uiAutomation
        val down = SystemClock.uptimeMillis()
        val props = Array(2) { i -> MotionEvent.PointerProperties().apply { id = i; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        fun coords(gap: Int) = Array(2) { i -> MotionEvent.PointerCoords().apply { x = (cx + if (i == 0) -gap else gap).toFloat(); y = cy.toFloat(); pressure = 1f; size = 1f } }
        fun send(action: Int, count: Int, gap: Int, t: Long) {
            val e = MotionEvent.obtain(down, t, action, count, props, coords(gap), 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
            ui.injectInputEvent(e, true)
            e.recycle()
        }
        var t = down
        send(MotionEvent.ACTION_DOWN, 1, fromGap, t)
        t += 10
        send(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2, fromGap, t)
        val steps = 20
        for (i in 1..steps) {
            t += 16
            send(MotionEvent.ACTION_MOVE, 2, fromGap + (toGap - fromGap) * i / steps, t)
            SystemClock.sleep(16)
        }
        t += 10
        send(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2, toGap, t)
        t += 10
        send(MotionEvent.ACTION_UP, 1, toGap, t)
    }

    /**
     * Selects the editor tab [label]. Looks, Adjust, Portrait, AI and Crop are in the tab bar at the
     * bottom; Light, Colour, Effects and Detail are segments of Adjust, at the top of its panel.
     */
    private fun tabTo(label: String) {
        val segment = label in setOf("Light", "Colour", "Effects", "Detail")
        // After a tool's Apply the tool panel slides away first: wait for the tab row to come back.
        freshTree()
        val tabsTop = device.wait(Until.findObject(By.text("AI")), 6_000)?.visibleBounds?.top ?: error("No tab row")
        val tabLabel = if (segment) "Adjust" else label
        val tab = device.findObjects(By.text(tabLabel)).filter { it.visibleCenter.y >= tabsTop - 4 }.maxByOrNull { it.visibleCenter.y }
            ?: error("No $tabLabel tab")
        tab.click()
        pause(600)
        if (segment) {
            // The segment row is the panel's top row; a "Colour" back chip can sit lower down.
            device.wait(Until.hasObject(By.text(label)), 3_000)
            val seg = device.findObjects(By.text(label)).filter { it.visibleCenter.y < tabsTop }.minByOrNull { it.visibleCenter.y }
                ?: error("No $label segment in Adjust")
            seg.click()
            pause(600)
        }
    }

    /** Bounds of the label of slider [label] in the develop panel, scrolled into view; [below] skips labels above that y. */
    /**
     * Drops UI automation's cached view of the screen. The editor re-renders the photo all the time and
     * the cache kept slider rows from before a scroll or a tab change (rows on screen read as missing).
     */
    private fun freshTree() {
        if (Build.VERSION.SDK_INT >= 34) runCatching { instrumentation.uiAutomation.clearCache() }
    }

    private fun labelRow(label: String, below: Int? = null): android.graphics.Rect? {
        val dp = Gallery.target.resources.displayMetrics.density
        // The panel is scrolled towards its top first (where most sliders are), then towards its end.
        var scrolls = 0
        repeat(16) {
            // The panel recomposes while the photo renders: a node can go stale between finding it and
            // reading it, so each read stands alone, and a stale or half-built screen is just looked at
            // again (it is not a reason to scroll).
            freshTree()
            val area = panelArea()
            if (area == null) {
                pause(600)
                return@repeat
            }
            val (top, listBottom) = area
            // The label's own text, else the slider (its track sits right under the label, so its
            // top stands in for the label's bottom).
            val labels = runCatching { device.findObjects(By.text(label)) }.getOrDefault(emptyList())
                .mapNotNull { o -> runCatching { o.visibleBounds }.getOrNull() }
            val tracks = runCatching { device.findObjects(By.desc("$label slider")) }.getOrDefault(emptyList())
                .mapNotNull { o -> runCatching { o.visibleBounds }.getOrNull() }
                .filter { it.height() >= 20 * dp }
                .map { b -> android.graphics.Rect(b.left, b.top - (22 * dp).toInt(), b.right, b.top) }
            val hits = (labels + tracks)
                .filter { b -> b.centerY() > top && b.bottom < listBottom && (below == null || b.top > below) }
            // The slider is drawn just under its label; it only needs to be inside the list to be touched.
            hits.firstOrNull { it.height() >= 8 * dp && it.bottom + 24 * dp <= listBottom }?.let { return it }
            lastLabelLook = "label '$label' at ${runCatching { device.findObjects(By.text(label)).map { it.visibleBounds.toShortString() } }.getOrDefault(emptyList<String>())}, list $top..$listBottom"
            if (scrolls >= 8) return null
            val toTop = scrolls < 4
            scrollPanel(toTop, top, listBottom)
            scrolls++
            pause(500)
        }
        return null
    }

    /** The develop panel's slider list on screen: (Reset's centre, top of the tool row or the tabs), or null while it isn't laid out. */
    private fun panelArea(): Pair<Int, Int>? = runCatching {
        // "AI" is the label under its icon in the bottom bar: the bar (and its touch targets) starts
        // about an icon's height above that text, so the list must end there, not at the text.
        val dpx = Gallery.target.resources.displayMetrics.density
        val tabsTop = device.findObject(By.text("AI"))?.visibleBounds?.top?.let { it - (36 * dpx).toInt() } ?: return null
        // The slider list ends where the tab's tool row starts (its title), else at the tabs: a
        // swipe over the tool row scrolls the row sideways, never the sliders.
        val listBottom = device.findObject(By.textStartsWith("Local tools"))?.visibleBounds?.top ?: tabsTop
        // Reset's touch area reaches down over the first label, so its centre marks the panel top.
        val reset = device.findObject(By.text("Reset"))?.visibleBounds?.centerY() ?: 0
        reset to listBottom
    }.getOrNull()

    /**
     * Scrolls the slider list one step towards its top ([toTop]) or its end. The list scrolls itself when
     * UI automation sees it as scrollable; else a swipe at the left margin, clear of the slider thumbs
     * (they sit in the middle at their default) so no slider is dragged by the scroll.
     */
    private fun scrollPanel(toTop: Boolean, top: Int, listBottom: Int) {
        val dp = Gallery.target.resources.displayMetrics.density
        val list = runCatching {
            device.findObjects(By.scrollable(true)).filter { o ->
                val b = o.visibleBounds
                b.top >= top - (40 * dp).toInt() && b.bottom <= listBottom + (8 * dp).toInt() && b.height() > (60 * dp).toInt()
            }.maxByOrNull { it.visibleBounds.height() }
        }.getOrNull()
        val dir = if (toTop) androidx.test.uiautomator.Direction.UP else androidx.test.uiautomator.Direction.DOWN
        if (list != null && runCatching { list.scroll(dir, 0.7f); true }.getOrDefault(false)) return
        val x = (40 * dp).toInt().coerceAtMost(device.displayWidth / 4)
        val upper = top + (24 * dp).toInt()
        val lower = listBottom - (20 * dp).toInt()
        if (toTop) device.swipe(x, upper, x, lower, 20) else device.swipe(x, lower, x, upper, 20)
    }

    /** The texts in the develop panel, for a failure message that shows what was there instead. */
    private fun panelTexts(): String {
        freshTree()
        val area = panelArea() ?: return "no panel"
        return runCatching {
            device.findObjects(By.textContains("")).mapNotNull { o ->
                runCatching { if (o.visibleBounds.centerY() in area.first..area.second) o.text else null }.getOrNull()
            }.joinToString(", ")
        }.getOrDefault("?")
    }

    /**
     * Drags develop slider [p] from its default to each end, as a finger would (fast, so no fine
     * steps), reads the value the app took, then double taps to reset it or leaves it at [keepAt].
     */
    private fun tryDevelopSlider(p: DevelopParam, keepAt: Float?) {
        val dp = Gallery.target.resources.displayMetrics.density
        // The panel can scroll or grow child rows between gestures, so find the slider's row again each time.
        // Editor Style A: the slider's name is in the tool row; picking it shows its ruler under the row.
        fun rowY(): Int {
            device.findObject(By.desc("${p.label} slider"))?.let { return it.visibleCenter.y }
            (searchToolRow(p.label) ?: error("No ${p.label} in the tool row (shows: ${panelTexts()})")).click()
            pause(500)
            // Read the screen afresh each try: a cached tree can still show the last tool's ruler.
            repeat(8) {
                freshTree()
                runCatching { device.findObject(By.desc("${p.label} slider"))?.visibleCenter?.y }.getOrNull()?.let { return it }
                pause(400)
            }
            error("No ${p.label} ruler")
        }
        // A slider that comes into use shows its child sliders and the panel grows (Detail grows up to
        // its height limit), so the row moves: wait for it to stand still before a tap lands on it.
        fun settledRowY(): Int {
            var y = rowY()
            repeat(6) {
                pause(300)
                val again = rowY()
                if (again == y) return y
                y = again
            }
            return y
        }
        /** Double taps the slider to reset it; if the first double tap misses, one more is made and noted. */
        fun resetSlider(): Boolean {
            doubleTap(device.displayWidth / 2, settledRowY())
            waitRendered()
            if (editor().state.value.settings[p] == p.default) return true
            missedTaps += p.label
            pause(800)
            doubleTap(device.displayWidth / 2, settledRowY())
            waitRendered()
            return editor().state.value.settings[p] == p.default
        }
        val left = (16 * dp).toInt()
        val right = device.displayWidth - (16 * dp).toInt()
        val mid = (left + right) / 2
        val ends = if (p.bipolar) listOf(p.max to (mid to device.displayWidth - 2), p.min to (mid to 2)) else listOf(p.max to (left + 4 to device.displayWidth - 2))
        val got = ends.mapIndexed { i, (end, _) ->
            // The drag is relative to the current value, so start each end from the default.
            if (i > 0) resetSlider()
            val y = settledRowY()
            // The ruler's ticks move under a fixed line: dragging left raises the value.
            dragRuler(android.graphics.Rect(0, y - 10, device.displayWidth, y + 10), up = end == p.max)
            waitRendered()
            val v = editor().state.value.settings[p]
            if (i == 0) shot("editor-slider-${p.name.lowercase()}-end")
            "${p.format(end)} -> ${p.format(v)}"
        }
        // A slow drag should move in fine steps: 0.2x the finger's travel.
        val missedBefore = missedTaps.size
        resetSlider()
        val reset = editor().state.value.settings[p]
        val start = if (p.bipolar) mid else left + 4
        val y2 = settledRowY()
        device.drag(start, y2, start + (60 * dp).toInt(), y2, 400)
        waitRendered()
        val fine = editor().state.value.settings[p]
        resetSlider()
        val after = editor().state.value.settings[p]
        val failed = after != p.default || reset != p.default
        val missed = missedTaps.size - missedBefore
        if (failed || missed > 0) shot("editor-slider-${p.name.lowercase()}-reset-${if (failed) "failed" else "second-try"}")
        if (keepAt != null) editor().let { vm -> onMain { vm.setSlider(p, keepAt) } }
        waitRendered()
        Gallery.note(section, "- ${p.group.label} / ${p.label}: drag to the ends ${got.joinToString()}; double tap reset to ${p.format(reset)}; slow 60 dp drag gave ${p.format(fine)}; reset again ${p.format(after)}" +
            (if (missed > 0) " ($missed double tap(s) missed the first time)" else "") + (if (failed) " (FAIL double tap didn't reset)" else ""))
        if (failed) error("Double tap didn't reset ${p.label}: ${p.format(reset)} / ${p.format(after)}")
    }

    private fun doubleTap(x: Int, y: Int) {
        val ui = instrumentation.uiAutomation
        fun tap(at: Long) {
            listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).forEachIndexed { i, action ->
                val e = MotionEvent.obtain(at, at + i * 40L, action, x.toFloat(), y.toFloat(), 0)
                e.source = InputDevice.SOURCE_TOUCHSCREEN
                ui.injectInputEvent(e, true)
                e.recycle()
            }
        }
        val t = SystemClock.uptimeMillis()
        tap(t)
        SystemClock.sleep(120)
        tap(SystemClock.uptimeMillis())
    }

    private fun findSlider(): UiObject2? {
        repeat(4) {
            device.wait(Until.findObject(By.clazz("android.widget.SeekBar")), 3_000)?.let { return it }
            val w = device.displayWidth
            val h = device.displayHeight
            device.swipe(w / 2, (h * 0.6).toInt(), w / 2, (h * 0.9).toInt(), 15)
            pause(700)
        }
        return null
    }

    private fun waitRendered() {
        pause(400)
        waitFor("render", 60_000) { editor().state.value.busy == null }
        pause(600)
    }

    // ---------------------------------------------------------------- helpers

    private fun step(name: String, block: () -> Unit) {
        try {
            dismissSystemDialogs()
            block()
            Gallery.note(section, "- ok: $name")
        } catch (e: Throwable) {
            failures += name
            Gallery.note(section, "- FAIL: $name: ${e.javaClass.simpleName}: ${e.message}")
            runCatching { shot("FAIL-${name.lowercase().replace(Regex("[^a-z0-9]+"), "-")}") }
            // Leave no models sheet, history sheet or tool panel open, or every later step fails for the same reason.
            runCatching {
                val st = editor().state.value
                if (st.showModels || st.showHistory) {
                    device.pressBack()
                    pause(800)
                    editor().let { vm -> onMain { vm.showModels(false); vm.showHistory(false) } }
                    pause(500)
                    Gallery.note(section, "- (closed the open sheet)")
                }
            }
            runCatching {
                device.findObject(By.desc(Pattern.compile("Cancel .+")))?.let {
                    it.click()
                    pause(800)
                    Gallery.note(section, "- (closed the open tool panel: ${it.contentDescription})")
                }
            }
        }
    }

    /**
     * The emulator's own launcher sometimes stalls and Android shows "isn't responding" over
     * PresetCam. That is the test machine, not the app: answer Wait and note it.
     */
    private fun dismissSystemDialogs() {
        repeat(3) {
            val title = device.findObject(By.text(Pattern.compile(".*isn.t responding.*"))) ?: return
            Gallery.note(section, "- Note: the emulator showed \"${title.text}\"; answered Wait (not PresetCam)")
            (device.findObject(By.text("Wait")) ?: device.findObject(By.text("Close app")))?.click()
            pause(1500)
        }
    }

    /** Presses Back until the viewfinder is on screen, so the next part of the tour starts from a known place. */
    private fun backToCamera() {
        ensureAppOpen()
        if (camera().recording.value is RecordingState.Recording) stopRecording(null)
        repeat(4) {
            if (onCamera()) return
            // Back on the camera screen closes the app, so never press it there.
            if (device.currentPackageName != APP_PACKAGE) {
                ensureAppOpen()
                return@repeat
            }
            device.pressBack()
            pause(1200)
        }
    }

    private fun openSettings() {
        backToCamera()
        CameraUi.control(device, "Settings").click()
        pause(1500)
    }

    private fun onCamera(): Boolean = device.hasObject(By.desc(Pattern.compile("Take photo.*|Start recording.*|Stop recording.*")))

    /** Stops a recording by its button, or by tapping where the shutter was if the button isn't found by name. */
    private fun stopRecording(shutterAt: android.graphics.Point?) {
        val byName = device.wait(androidx.test.uiautomator.Until.findObject(By.desc(Pattern.compile("Stop recording.*"))), 5_000)
        if (byName != null) {
            byName.click()
        } else {
            Gallery.note(section, "- Note: the shutter was not found by the name 'Stop recording' while recording; tapped it by position")
            val at = shutterAt ?: error("Recording, and no Stop recording button")
            device.click(at.x, at.y)
        }
        waitFor("recording to stop", 15_000) { camera().recording.value !is RecordingState.Recording }
    }

    /** Relaunches PresetCam if a step left it (for example Back on the camera screen). */
    private fun ensureAppOpen() {
        if (device.currentPackageName == APP_PACKAGE) return
        Gallery.note(section, "- Note: PresetCam was not in front (${device.currentPackageName}); relaunched it")
        runCatching { scenario.close() }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("camera after relaunch", 20_000) { onCamera() }
    }

    private fun newestVideo(): Uri? {
        Gallery.target.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Video.Media._ID),
            null,
            null,
            "${MediaStore.Video.Media.DATE_ADDED} DESC",
        )?.use { c ->
            if (c.moveToFirst()) return android.content.ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
        }
        return null
    }

    private fun shot(name: String) {
        device.waitForIdle(2_000)
        val label = String.format(java.util.Locale.US, "%03d-%s", ++index, name)
        // The emulator's screenshot fails now and then while the screen redraws: retry, then use the
        // device's own capture, which goes through a different path.
        repeat(5) {
            instrumentation.uiAutomation.takeScreenshot()?.let { Gallery.save(section, label, it); return }
            pause(400)
        }
        val file = File(Gallery.dir(section), "$label.png")
        if (!device.takeScreenshot(file)) error("Screenshot failed")
    }

    /** Screenshots of a scrolling screen, page by page, until it stops moving. */
    private fun pages(prefix: String, max: Int) {
        var last: Bitmap? = null
        for (page in 1..max) {
            val now = instrumentation.uiAutomation.takeScreenshot() ?: break
            if (last != null && Gallery.diff(last, now, null).second < 0.5) break
            Gallery.save(section, String.format(java.util.Locale.US, "%03d-%s-%02d", ++index, prefix, page), now)
            last = now
            swipeUp()
        }
    }

    /** Waits up to 6 s for [selector], then taps it; retries when the screen redraws under the tap. */
    /** Clicks what [find] returns, finding it again when the screen redrew under the tap. */
    private fun clickAgainIfStale(find: () -> UiObject2) {
        repeat(3) { attempt ->
            try {
                find().click()
                return
            } catch (e: androidx.test.uiautomator.StaleObjectException) {
                if (attempt == 2) throw e
                pause(700)
            }
        }
    }

    private fun click(selector: androidx.test.uiautomator.BySelector) {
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

    /**
     * A swipe that holds still at its end before lifting, so the list moves exactly as far as the
     * finger and does not fling on (a fling can carry the row being looked for past the screen).
     */
    private fun noFlingSwipe(x1: Int, y1: Int, x2: Int, y2: Int) {
        device.swipe(arrayOf(android.graphics.Point(x1, y1), android.graphics.Point(x2, y2), android.graphics.Point(x2, y2)), 25)
        pause(500)
    }

    private fun swipeUp() {
        val w = device.displayWidth
        val h = device.displayHeight
        device.swipe(w / 2, (h * 0.72).toInt(), w / 2, (h * 0.32).toInt(), 25)
        pause(900)
    }

    private fun scrollToTop() {
        val w = device.displayWidth
        val h = device.displayHeight
        repeat(6) { device.swipe(w / 2, (h * 0.55).toInt(), w / 2, (h * 0.93).toInt(), 15) }
        pause(800)
    }

    /**
     * Scrolls a vertical list down, then back up, looking at every stop, until [text] is on screen.
     * Looking on the way up matters: a list opened where it was left (at its end) has the row above.
     */
    /**
     * Finds the row whose text starts with [text] (a settings row merges its title and summary):
     * back to the top first, then slow drags down that stop before the finger lifts, so a long
     * list (Settings lists every preset) is searched to the end without flinging past a row.
     */
    private fun scrollToText(text: String): UiObject2 {
        fun find(): UiObject2? = device.findObject(By.text(text)) ?: device.wait(Until.findObject(By.textStartsWith(text)), 1_200L) // waits for the list to settle
        find()?.let { return it }
        val w = device.displayWidth
        val h = device.displayHeight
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
        find()?.let { return it }
        error("'$text' not found after scrolling to both ends")
    }

    /** The text on screen, to tell whether a swipe still moved the page. */
    private fun visibleText(): String =
        // Positions too: a drag inside a tall card moves the page without changing which text shows.
        runCatching { device.findObjects(By.textContains("")).joinToString("|") { o -> "${o.text}@${runCatching { o.visibleBounds.top }.getOrDefault(-1)}" } }.getOrDefault("")

    private fun swipeDown() {
        val w = device.displayWidth
        val h = device.displayHeight
        device.swipe(w / 2, (h * 0.32).toInt(), w / 2, (h * 0.72).toInt(), 25)
        pause(900)
    }

    /** Swipes the row holding the look chips left until [text] shows. */
    /** Finds [text] in the editor's tool row, swiping the row left, then back right. */
    private fun toolRowTo(text: String): UiObject2? {
        // After Apply or Cancel the tool panel slides away; wait for the row to come back.
        freshTree()
        device.wait(Until.findObject(By.text(text)), 5_000)?.let { return it }
        searchToolRow(text)?.let { return it }
        // Portrait tools sit in groups (Skin, Face shape, Makeup, Body): look in each one.
        for (group in listOf("Skin", "Face shape", "Makeup", "Body")) {
            val tab = device.findObject(By.text(group)) ?: continue
            tab.click()
            pause(700)
            freshTree()
            searchToolRow(text)?.let { return it }
        }
        return null
    }

    private fun searchToolRow(text: String): UiObject2? {
        device.findObject(By.text(text))?.let { return it }
        device.wait(Until.hasObject(By.text("Portrait")), 5_000)
        val tabs = device.findObject(By.text("Portrait"))?.visibleBounds ?: return null
        val dp = Gallery.target.resources.displayMetrics.density
        // The tool labels sit just above the tab row.
        // The tools sit in a horizontally scrolling row just above the tabs; scroll that row itself.
        fun row(): UiObject2? = runCatching {
            device.findObjects(By.scrollable(true))
                .filter { it.visibleBounds.bottom <= tabs.top + (4 * dp).toInt() && it.visibleBounds.height() < (160 * dp).toInt() }
                .maxByOrNull { it.visibleBounds.bottom }
        }.getOrNull()
        val y = runCatching { row()?.visibleCenter?.y }.getOrNull() ?: (tabs.top - (40 * dp).toInt())
        val w = device.displayWidth
        // Half a screen per step, without a fling (a fling skipped Slim, two tools after Eye size, in
        // both directions): the row is searched to its end, then back to its start.
        for (forward in listOf(true, false)) {
            var last = ""
            for (i in 0 until 14) {
                freshTree()
                device.findObject(By.text(text))?.let { return it }
                val now = visibleText()
                if (now == last) break
                last = now
                if (forward) noFlingSwipe((w * 0.75).toInt(), y, (w * 0.25).toInt(), y)
                else noFlingSwipe((w * 0.25).toInt(), y, (w * 0.75).toInt(), y)
            }
        }
        return device.findObject(By.text(text))
    }

    private fun scrollRowTo(text: String): UiObject2? {
        // The looks are picture thumbnails (look_<name>) named by their description; the row's
        // height is read once from any thumbnail on screen.
        val y = runCatching {
            device.findObject(By.res(Pattern.compile("look_.*")))?.visibleCenter?.y
        }.getOrNull() ?: looksRowY ?: return device.findObject(By.desc(text))
        looksRowY = y
        val w = device.displayWidth
        // Forward first, then back: a row left scrolled past the chip (by the look before) has it behind.
        for (forward in listOf(true, false)) {
            repeat(12) {
                device.findObject(By.desc(text))?.let { return it }
                if (forward) device.swipe((w * 0.8).toInt(), y, (w * 0.3).toInt(), y, 20)
                else device.swipe((w * 0.3).toInt(), y, (w * 0.8).toInt(), y, 20)
                pause(500)
            }
        }
        return device.findObject(By.desc(text))
    }

    /** The looks row's height on screen, kept once seen: after the row scrolls, None and Natural are off screen. */
    private var looksRowY: Int? = null

    /** Develop sliders whose first double tap did not reset them (each gets a second one). */
    private val missedTaps = mutableListOf<String>()

    /** What the last failed slider-label search saw, for the failure message. */
    private var lastLabelLook = ""

    private fun waitFor(what: String, timeoutMs: Long, condition: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            if (condition()) return
            pause(250)
        }
        error("Timed out after ${timeoutMs / 1000}s waiting for $what")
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

    private fun editor(): EditorViewModel {
        var vm: EditorViewModel? = null
        scenario.onActivity { activity ->
            val app = activity.application as PresetCamApp
            vm = ViewModelProvider(activity, EditorViewModel.factory(activity.applicationContext, app.container.diagnostics))[EditorViewModel::class.java]
        }
        return requireNotNull(vm)
    }

    private fun insertPhoto(bitmap: Bitmap, name: String): Uri {
        val resolver = Gallery.target.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PresetCamTests")
        }
        val uri = requireNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)) { "MediaStore insert failed" }
        resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) } ?: error("Could not write $uri")
        return uri
    }

    private fun newestPhoto(): Uri? {
        val resolver = Gallery.target.contentResolver
        resolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media._ID),
            null,
            null,
            "${MediaStore.Images.Media.DATE_ADDED} DESC",
        )?.use { c ->
            if (c.moveToFirst()) return android.content.ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
        }
        return null
    }

    private fun copyOut(uri: Uri, folder: String, name: String): File {
        val ext = if (Gallery.target.contentResolver.getType(uri)?.contains("mp4") == true) "mp4" else "jpg"
        val file = File(Gallery.dir(folder), "$name.$ext")
        Gallery.target.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } }
            ?: error("Could not read $uri")
        return file
    }

    private companion object {
        /** The app under test, whichever package this build gives it. */
        val APP_PACKAGE: String get() = InstrumentationRegistry.getInstrumentation().targetContext.packageName
    }
}
