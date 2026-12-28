package com.presetcam.uitest

import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.sp
import android.Manifest
import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.presetcam.MainActivity
import com.presetcam.PresetCamApp
import com.presetcam.camera.RecordingState
import com.presetcam.domain.ShootingMode
import com.presetcam.ui.CameraViewModel
import java.util.regex.Pattern
import kotlinx.coroutines.flow.MutableStateFlow
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * One screenshot of each of the 14 V2 Plus screens, on a screen the size of the design frame
 * (412 x 892 dp at 3.5 px per dp, like docs/v2-plus reference renders), so each can be laid next to
 * its design and compared. Steps never stop the walk: a step that fails is noted and the walk goes on.
 */
@RunWith(AndroidJUnit4::class)
class V2PlusScreensTest {
    /** Fails the test when a screen, view model or camera object outlives it (docs/design/static-analysis.md). */
    @get:Rule(order = Int.MIN_VALUE)
    val leaks = DetectLeaksAfterTestSuccess()

    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device: UiDevice = UiDevice.getInstance(instrumentation)
    private val section = "v2plus"
    private lateinit var scenario: ActivityScenario<MainActivity>

    private fun shell(command: String) {
        instrumentation.uiAutomation.executeShellCommand(command).use { fd ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).use { it.readBytes() }
        }
    }

    private fun shellOut(command: String): String =
        instrumentation.uiAutomation.executeShellCommand(command).use { fd ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).use { String(it.readBytes()).trim() }
        }

    /** True when the runner set the Galaxy S25 Ultra profile ("S25:1"): its screen size stays as set. */
    private val s25 by lazy { shellOut("wm density").contains("640") }

    @Before
    fun frame() {
        if (!s25) {
            shell("wm size 1442x3122")
            shell("wm density 560")
        }
        shell("settings put global presetcam_skip_first_run 0")
        pause(1500)
    }

    @After
    fun reset() {
        runCatching { scenario.close() }
        shell("settings put global presetcam_skip_first_run 1")
        if (!s25) {
            shell("wm size reset")
            shell("wm density reset")
        }
    }

    @Test
    fun screens() {
        Gallery.note(section, if (s25) "# V2 Plus screens as a Galaxy S25 Ultra: 1440 x 3120, 360 dp wide, text 1.1x, bold font\n" else "# V2 Plus screens at 412 x 892 dp\n")
        scenario = ActivityScenario.launch(MainActivity::class.java)
        if (s25 && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            step("00-bold-font") { boldFontNote() }
        }
        step("01-welcome") {
            device.wait(Until.hasObject(By.text(Pattern.compile("What do you love.*", Pattern.DOTALL))), 15_000)
            pause(1500)
            shot("01-welcome")
            val start = device.findObject(By.text("Start shooting")) ?: device.findObject(By.text(Pattern.compile("Skip|Done|Start.*")))
            if (start != null) start.click() else device.pressBack()
            pause(1500)
        }
        step("02-camera") {
            waitFor("camera ready", 30_000) { camera().uiState.value.cameraReady }
            pause(2500)
            shot("02-camera")
        }
        step("02b-camera-strength") {
            // The chosen preset's strength: a tap on its value beside the name opens a slider.
            if (!device.hasObject(By.res("preset_strength"))) {
                val graded = camera().uiState.value.visiblePresets.firstOrNull { it.look != com.presetcam.domain.Look.NONE }
                    ?: error("no preset with a look to show the strength")
                instrumentation.runOnMainSync { camera().selectPreset(graded.id) }
                pause(2500)
            }
            (device.wait(Until.findObject(By.res("preset_strength")), 5_000) ?: error("no strength beside the preset name")).click()
            val bar = device.wait(Until.findObject(By.res("strength_bar")), 5_000) ?: error("the strength slider did not open")
            pause(800)
            shot("02b-camera-strength")
            // Drag toward the low end: the preset's strength in the viewfinder follows.
            val b = bar.visibleBounds
            device.swipe(b.left + b.width() * 6 / 10, b.centerY(), b.left + b.width() * 3 / 10, b.centerY(), 30)
            pause(1200)
            val strength = camera().uiState.value.working.filter.intensity
            shot("02c-camera-strength-low")
            if (strength >= 0.95f) error("the strength stayed at ${(strength * 100).toInt()}% after the drag")
            (device.findObject(By.res("strength_done")) ?: error("no Done on the strength slider")).click()
            // The name fades back in and is announced politely, so the tree can lag a moment.
            if (!device.wait(Until.hasObject(By.res("preset_name")), 4_000)) error("the preset name did not come back after Done")
        }
        step("06-controls") {
            (device.wait(Until.findObject(By.res("quick_unfold")), 5_000) ?: error("no controls button")).click()
            device.wait(Until.findObject(By.res("controls_sheet")), 5_000)
            pause(1200)
            shot("06-controls")
            device.findObject(By.res("controls_close"))?.click() ?: device.pressBack()
            pause(1200)
        }
        step("07-presets") {
            (device.wait(Until.findObject(By.res("preset_name")), 5_000) ?: error("no preset name")).click()
            device.wait(Until.findObject(By.res("presets_screen")), 5_000) ?: error("presets page did not open")
            pause(1500)
            shot("07-presets")
            device.findObject(By.res("preset_new"))?.let {
                it.click()
                if (device.wait(Until.findObject(By.res("preset_editor")), 5_000) == null) {
                    device.findObject(By.res("preset_new"))?.click()
                    device.wait(Until.findObject(By.res("preset_editor")), 5_000)
                }
                pause(1500)
                val opened = camera().uiState.value.editorOpen
                shot("16-make-preset")
                device.pressBack()
                pause(1200)
                if (device.hasObject(By.res("presets_screen"))) device.pressBack()
                pause(1200)
                if (!opened) error("the New preset button did not open the preset page")
            }
        }
        step("12-portrait") {
            mode(ShootingMode.PORTRAIT)
            shot("12-portrait")
        }
        step("12b-portrait-tools") {
            // The skin dial opens every retouch slider; the chip row scrolls to its last tools.
            (device.findObject(By.desc("Skin")) ?: error("no Skin dial")).click()
            pause(1200)
            device.findObject(By.text("Big eyes"))?.click()
            pause(1500)
            shot("12b-portrait-tools")
            device.findObject(By.desc("Skin"))?.click()
            pause(800)
        }
        step("11-pro") {
            mode(ShootingMode.PRO)
            shot("11-pro")
        }
        step("11b-pro-monitors") {
            for (label in listOf("False colour", "Waveform", "RGB")) {
                (device.findObject(By.text(label)) ?: error("no $label chip")).click()
                pause(700)
            }
            pause(2000)
            shot("11b-pro-monitors")
            for (label in listOf("False colour", "Parade", "RGB")) device.findObject(By.text(label))?.click()
            device.findObject(By.text("Waveform"))?.click()
            pause(800)
        }
        step("18-more-modes") {
            mode(ShootingMode.PHOTO)
            (device.findObject(By.desc("More modes")) ?: error("no More modes button")).click()
            device.wait(Until.findObject(By.res("more_modes")), 5_000)
            pause(1200)
            shot("18-more-modes")
            (device.findObject(By.desc("Arrange modes")) ?: error("no Arrange modes button")).click()
            pause(1500)
            shot("19-arrange-modes")
            device.findObject(By.text("Done"))?.click() ?: device.pressBack()
            pause(800)
            device.findObject(By.desc("Close more modes"))?.click()
            pause(1200)
        }
        step("09-night") {
            mode(ShootingMode.NIGHT)
            val engine = (Gallery.target.applicationContext as PresetCamApp).container.cameraEngine
            @Suppress("UNCHECKED_CAST")
            val hold = engine.javaClass.getDeclaredField("_stackProgress").apply { isAccessible = true }.get(engine) as MutableStateFlow<String?>
            hold.value = "Hold still 5/9"
            pause(1500)
            shot("09-night")
            hold.value = null
            pause(800)
        }
        step("10-video") {
            mode(ShootingMode.VIDEO)
            val shutter = device.findObject(By.desc(Pattern.compile("Start recording.*"))) ?: error("No Start recording button")
            shutter.click()
            waitFor("recording", 10_000) { camera().recording.value is RecordingState.Recording }
            pause(2500)
            shot("10-video")
            stopRecording()
            pause(2000)
        }
        step("13-viewer") {
            mode(ShootingMode.PHOTO)
            val before = camera().uiState.value.lastCapture
            (device.findObject(By.desc(Pattern.compile("Take photo.*"))) ?: error("no shutter")).click()
            waitFor("photo saved", 90_000) { camera().uiState.value.lastCapture != before && !camera().uiState.value.busy }
            device.wait(Until.hasObject(By.res("thumbnail")), 20_000)
            pause(1500)
            device.findObject(By.res("thumbnail"))?.click() ?: error("no thumbnail")
            waitFor("viewer", 15_000) { device.hasObject(By.desc("Edit")) || device.hasObject(By.text("Edit")) }
            pause(2000)
            shot("13-viewer")
        }
        step("08-looks") {
            (device.findObject(By.desc("Looks")) ?: device.findObject(By.text("Looks")) ?: error("no Looks")).click()
            pause(2500)
            shot("08-looks")
            device.pressBack()
            pause(1500)
        }
        step("14-editor") {
            // The viewer redraws as its photo loads, so a found button can go stale: find it again.
            for (attempt in 1..5) {
                val edit = device.findObject(By.desc("Edit")) ?: device.findObject(By.text("Edit")) ?: error("no Edit")
                if (runCatching { edit.click() }.isSuccess) break
                pause(600)
            }
            waitFor("editor", 15_000) { device.hasObject(By.text("Save")) }
            // The compare icon shows once the photo has opened.
            device.wait(Until.findObject(By.desc(Pattern.compile("Before and after.*"))), 20_000)
            pause(1500)
            shot("14-editor")
            // The other editor screens with the longest labels: Adjust > Detail, Portrait and AI.
            tapText("Adjust")
            pause(1000)
            tapText("Detail")
            pause(1200)
            shot("14b-editor-detail")
            tapText("Portrait")
            pause(1500)
            shot("14c-editor-portrait")
            tapText("AI")
            pause(1500)
            shot("14d-editor-ai")
            // Colour's screens of their own (Colour mix, Grading) need the taller panel: open them
            // from the end of the Colour tools row.
            tapText("Adjust")
            pause(1000)
            tapText("Colour")
            pause(1200)
            for (name in listOf("Colour mix", "Grading")) {
                var chip = device.findObject(By.desc(name))
                repeat(6) {
                    if (chip != null) return@repeat
                    val anchor = device.findObject(By.text("Saturation")) ?: device.findObject(By.text("Vibrance"))
                    val y = anchor?.visibleCenter?.y ?: (device.displayHeight * 0.8).toInt()
                    device.swipe((device.displayWidth * 0.85).toInt(), y, (device.displayWidth * 0.15).toInt(), y, 20)
                    pause(600)
                    chip = device.findObject(By.desc(name))
                }
                runCatching { (chip ?: error("no $name on the Colour row")).click() }.onFailure { if (it is IllegalStateException) throw it; device.findObject(By.desc(name))?.click() }
                pause(1800)
                shot(if (name == "Grading") "14f-editor-grading" else "14e-editor-colour-mix")
                // Back to Colour's tools row through the panel's back chip.
                // Two "Colour" labels show: the Adjust tab and, under it, the back chip.
                runCatching { device.findObjects(By.text("Colour")).maxByOrNull { it.visibleBounds.top }?.click() }
                pause(1200)
            }
            tapText("Looks")
            pause(1000)
        }
        step("15-compare") {
            // The compare icon shows once the photo has opened.
            (device.wait(Until.findObject(By.desc(Pattern.compile("Before and after.*"))), 20_000) ?: error("no compare icon on the photo")).click()
            pause(2000)
            shot("15-compare")
            repeat(3) { if (!onCamera()) { device.pressBack(); pause(1000) } }
            device.findObject(By.text(Pattern.compile("Discard|Leave|Don.t save")))?.click()
            pause(1000)
        }
        step("17-settings") {
            repeat(3) { if (!onCamera()) { device.pressBack(); pause(1000) } }
            CameraUi.control(device, "Settings").click()
            pause(2000)
            shot("17-settings")
        }
    }

    /** Taps the text [label]; the editor redraws as the photo renders, so a found label can go stale: find it again. */
    private fun tapText(label: String) {
        repeat(5) {
            val found = device.findObject(By.text(label)) ?: return@repeat pause(400)
            if (runCatching { found.click() }.isSuccess) return
            pause(400)
        }
    }

    private fun onCamera(): Boolean = device.hasObject(By.desc(Pattern.compile("Take photo.*|Start recording.*|Stop recording.*")))

    private fun mode(mode: ShootingMode) {
        if (camera().uiState.value.mode != mode) {
            val label = CameraUi.mode(device, mode)
            if (label != null) label.click() else camera().let { vm -> instrumentation.runOnMainSync { vm.setShootingMode(mode) } }
            waitFor("mode ${mode.label}", 5_000) { camera().uiState.value.mode == mode }
        }
        waitFor("camera ready", 20_000) { camera().uiState.value.cameraReady }
        pause(2500)
    }

    private fun step(name: String, block: () -> Unit) {
        try {
            block()
            Gallery.note(section, "- ok: $name")
        } catch (e: Throwable) {
            Gallery.note(section, "- FAIL: $name: ${e.javaClass.simpleName}: ${e.message}")
            runCatching { shot("FAIL-$name") }
        }
    }

    private fun shot(name: String) {
        device.waitForIdle(2_000)
        repeat(5) {
            instrumentation.uiAutomation.takeScreenshot()?.let { Gallery.save(section, name, it, quality = 92); return }
            pause(400)
        }
    }

    private fun waitFor(what: String, timeoutMs: Long, condition: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            if (condition()) return
            pause(250)
        }
        error("Timed out after ${timeoutMs / 1000}s waiting for $what")
    }

    private fun pause(ms: Long) = SystemClock.sleep(ms)

    /**
     * Taps Stop; if the emulator's recorder is still going (a tap during a recomposition can miss),
     * stops it through the shutter as the button would, so the screens after it start clean.
     */
    private fun stopRecording() {
        fun stopped() = camera().recording.value !is RecordingState.Recording
        device.wait(Until.findObject(By.desc(Pattern.compile("Stop recording.*"))), 5_000)?.let { runCatching { it.click() } }
        repeat(40) { if (stopped()) return; pause(250) }
        val vm = camera()
        instrumentation.runOnMainSync { vm.shutter(withAudio = true) }
        waitFor("recording to stop", 20_000) { stopped() }
    }

    /**
     * Where the phone's Bold font setting reaches the app: the setting as each context sees it, and
     * how wide a line of the app's font measures through each, against plain regular and bold.
     */
    @androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.S)
    private fun boldFontNote() {
        var lines = ""
        scenario.onActivity { activity ->
            val plainConfig = android.content.res.Configuration(activity.resources.configuration).apply { fontWeightAdjustment = 0 }
            val plain = activity.createConfigurationContext(plainConfig)
            fun width(ctx: android.content.Context, weight: androidx.compose.ui.text.font.FontWeight): Int =
                androidx.compose.ui.text.TextMeasurer(
                    androidx.compose.ui.text.font.createFontFamilyResolver(ctx),
                    androidx.compose.ui.unit.Density(ctx),
                    androidx.compose.ui.unit.LayoutDirection.Ltr,
                ).measure(
                    "Camera settings, presets and backup",
                    androidx.compose.ui.text.TextStyle(fontFamily = com.presetcam.ui.theme.PresetCamFont, fontSize = 15.sp, fontWeight = weight),
                ).size.width
            val normal = androidx.compose.ui.text.font.FontWeight.Normal
            // Ink drawn, not just width: tells whether bold comes from font choice or from drawing.
            fun ink(ctx: android.content.Context, weight: androidx.compose.ui.text.font.FontWeight): Int {
                val layout = androidx.compose.ui.text.TextMeasurer(
                    androidx.compose.ui.text.font.createFontFamilyResolver(ctx),
                    androidx.compose.ui.unit.Density(ctx),
                    androidx.compose.ui.unit.LayoutDirection.Ltr,
                ).measure(
                    "Camera settings, presets and backup",
                    androidx.compose.ui.text.TextStyle(fontFamily = com.presetcam.ui.theme.PresetCamFont, fontSize = 15.sp, fontWeight = weight, color = androidx.compose.ui.graphics.Color.Black),
                )
                val bmp = android.graphics.Bitmap.createBitmap(layout.size.width + 4, layout.size.height + 4, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = androidx.compose.ui.graphics.Canvas(bmp.asImageBitmap())
                androidx.compose.ui.text.TextPainter.paint(canvas, layout)
                val px = IntArray(bmp.width * bmp.height); bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
                return px.sumOf { (it ushr 24) and 0xFF } / 255
            }
            val textView = android.widget.TextView(activity).apply { textSize = 15f; text = "Camera settings, presets and backup" }
            textView.measure(0, 0)
            lines = listOf(
                "- ink: plain ${ink(plain, normal)}, plain bold ${ink(plain, androidx.compose.ui.text.font.FontWeight.Bold)}, app ${ink(activity.applicationContext, normal)}; TextView typeface weight ${textView.typeface?.weight}, width ${textView.measuredWidth}",
                "- adjustment: activity ${activity.resources.configuration.fontWeightAdjustment}, app ${activity.applicationContext.resources.configuration.fontWeightAdjustment}, system ${android.content.res.Resources.getSystem().configuration.fontWeightAdjustment}",
                "- regular text width: activity ${width(activity, normal)}, app ${width(activity.applicationContext, normal)}, plain ${width(plain, normal)}, plain bold ${width(plain, androidx.compose.ui.text.font.FontWeight.Bold)}",
            ).joinToString("\n")
        }
        Gallery.note(section, lines)
    }

    private fun camera(): CameraViewModel {
        var vm: CameraViewModel? = null
        scenario.onActivity { activity ->
            vm = ViewModelProvider(activity, CameraViewModel.factory((activity.application as PresetCamApp).container))[CameraViewModel::class.java]
        }
        return requireNotNull(vm)
    }
}
