package com.presetcam.uitest

import android.Manifest
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Xml
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.presetcam.MainActivity
import com.presetcam.PresetCamApp
import com.presetcam.ui.CameraViewModel
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.util.regex.Pattern
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.xmlpull.v1.XmlPullParser

/**
 * Area 9 target "TalkBack labels on 100% of controls", measured: on each main screen state the
 * accessibility tree is read as TalkBack gets it, and every node a person can act on (tap, long
 * press, tick) must carry a name, its own or one of its children's.
 *
 * Results: ui-gallery/control-labels/summary.md, one row per screen state with its counts and any
 * control that has no name (class, tag, place).
 */
@RunWith(AndroidJUnit4::class)
class ControlLabelsTest {
    /** Fails the test when a screen, view model or camera object outlives it (docs/design/static-analysis.md). */
    @get:Rule(order = Int.MIN_VALUE)
    val leaks = DetectLeaksAfterTestSuccess()

    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device: UiDevice = UiDevice.getInstance(instrumentation)
    private var scenario: ActivityScenario<MainActivity>? = null
    private val section = "control-labels"
    private val unnamed = mutableListOf<String>()
    private var controls = 0
    private var settingsPages = 0

    @After
    fun close() {
        runCatching { scenario?.close() }
    }

    @Test
    fun everyControlHasAName() {
        Gallery.note(section, "# Every control has a name for TalkBack (emulator, Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})\n")
        Gallery.note(section, "| Screen | Controls | Without a name |")
        Gallery.note(section, "|---|---|---|")
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor(45_000) { camera().uiState.value.cameraReady }
        pause(2500)
        scan("Camera, as opened")
        if (!device.hasObject(By.res("quick_bar"))) device.findObject(By.res("quick_unfold"))?.click()
        pause(800)
        scan("Camera, quick settings shown")
        tapDesc(Pattern.compile("Show looks.*"))?.let { scan("Camera, looks shown"); tapDesc(Pattern.compile("Hide looks")) }
        device.findObject(By.res("presets_toggle"))?.let { it.click(); pause(1200); scan("Camera, presets shown"); device.findObject(By.res("presets_toggle"))?.click(); pause(800) }
        tapDesc(Pattern.compile("Pro tools"))?.let { scan("Camera, pro tools shown"); tapDesc(Pattern.compile("Hide pro tools")) }
        tapDesc(Pattern.compile("Switch to front camera"))?.let {
            waitFor(15_000) { camera().uiState.value.cameraReady }
            pause(1500)
            scan("Camera, front")
        }
        tapDesc(Pattern.compile("Take photo.*"))?.let {
            pause(4000)
            device.wait(Until.findObject(By.res("thumbnail")), 20_000)?.let { thumb ->
                thumb.click()
                pause(2500)
                scan("Photo viewer")
                device.pressBack()
                pause(1500)
            }
        }
        // The camera's own gear ("Camera settings", R 1.23.8) opens Settings; the controls sheet's
        // Settings row sits at the end of a scrolling list, so it is only the fallback.
        val settings = Pattern.compile("Camera settings|Settings")
        if (!device.hasObject(By.desc(settings))) device.findObject(By.res("quick_unfold"))?.click()
        device.wait(Until.findObject(By.desc(settings)), 5_000)?.let {
            it.click()
            pause(1800)
            // Every page of Settings, not only the first. A row cut by the list's edge is read on the
            // next page, where it is whole: the part showing at the edge may hold none of its text.
            var page = 1
            var before = ""
            while (page <= SETTINGS_PAGES) {
                // The Settings list itself: the tallest scrollable that is taller than wide (it scrolls
                // down), not a row of chips inside it or a page holder around it.
                val list = runCatching {
                    device.findObjects(By.scrollable(true))
                        .filter { o -> o.visibleBounds.let { it.height() > it.width() } }
                        .maxByOrNull { o -> o.visibleBounds.height() }
                }.getOrNull() ?: device.findObject(By.scrollable(true))
                val edge = list?.visibleBounds
                scan(if (page == 1) "Settings" else "Settings, page $page", edge)
                val now = runCatching { device.findObjects(By.textStartsWith("")).joinToString("|") { it.text.orEmpty() } }.getOrDefault("")
                if (list == null || now == before) break
                before = now
                runCatching { list.scroll(Direction.DOWN, 0.8f) }
                pause(700)
                page++
            }
            settingsPages = page
        }
        val verdict = "${unnamed.size} of $controls controls have no name ($settingsPages Settings pages read)"
        Gallery.note(section, "\n$verdict")
        unnamed.forEach { Gallery.note(section, "- $it") }
        instrumentation.sendStatus(0, Bundle().apply { putString("control-labels", "$verdict; " + unnamed.joinToString(" | ")) })
        assertTrue("$verdict: ${unnamed.joinToString("; ")}", unnamed.isEmpty() && controls > 0)
        // Settings runs to about ten screens; reading only the first would miss most of it.
        assertTrue("only $settingsPages page(s) of Settings read", settingsPages >= 4)
    }

    /** Reads the tree once and records every actionable node with no name on itself or below it. */
    private fun scan(screen: String, edge: Rect? = null) {
        val xml = ByteArrayOutputStream().also { device.dumpWindowHierarchy(it) }.toString("UTF-8")
        val parser = Xml.newPullParser().apply { setInput(StringReader(xml)) }
        // Each open node: whether it acts, whether it or a child is named, and how to describe it.
        data class Open(val acts: Boolean, var named: Boolean, val describe: String, val cut: Boolean, val short: String, val kids: MutableList<String> = mutableListOf())
        val minWhole = (48 * Gallery.target.resources.displayMetrics.density).toInt()
        var cutSkipped = 0
        // The last words read before each node, so a control with no name can be found on screen.
        var lastText = ""
        val stack = ArrayDeque<Open>()
        var here = 0
        val missing = mutableListOf<String>()
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> if (parser.name == "node") {
                    fun attr(name: String) = parser.getAttributeValue(null, name).orEmpty()
                    val ours = attr("package") == Gallery.target.packageName
                    val acts = ours && attr("enabled") == "true" &&
                        (attr("clickable") == "true" || attr("long-clickable") == "true" || attr("checkable") == "true")
                    val named = attr("text").isNotBlank() || attr("content-desc").isNotBlank()
                    val r = bounds(attr("bounds"))
                    // Shown only in part at the list's top or bottom edge: read again on the next page.
                    val cut = edge != null && r != null && r.height() < minWhole && (r.bottom >= edge.bottom - 1 || r.top <= edge.top + 1)
                    val describe = "${attr("class").substringAfterLast('.')} ${attr("resource-id")} ${attr("bounds")}".trim() +
                        (if (lastText.isNotEmpty()) " (after '${lastText.take(40)}')" else "") +
                        (if (edge != null) " list ${edge.toShortString()}" else "")
                    attr("text").ifBlank { attr("content-desc") }.takeIf { it.isNotBlank() }?.let { lastText = it }
                    val flags = listOf("clickable", "long-clickable", "checkable", "focusable", "enabled", "selected")
                        .filter { attr(it) == "true" }.joinToString(",")
                    val short = "${attr("class").substringAfterLast('.')}[$flags]${attr("bounds")}"
                    stack.addLast(Open(acts, named, "$describe {$flags}", cut, short))
                }
                XmlPullParser.END_TAG -> if (parser.name == "node") {
                    val node = stack.removeLast()
                    if (node.named) stack.lastOrNull()?.let { it.named = true }
                    stack.lastOrNull()?.kids?.add(node.short)
                    if (node.acts) {
                        if (!node.named && node.cut) {
                            cutSkipped++
                        } else {
                            here++
                            if (!node.named) missing += node.describe + " children: " + node.kids.take(6).ifEmpty { listOf("none") }.joinToString(" ")
                        }
                    }
                }
            }
        }
        controls += here
        unnamed += missing.map { "$screen: $it" }
        val cutNote = if (cutSkipped > 0) " ($cutSkipped cut at the list's edge, read on the next page)" else ""
        Gallery.note(section, "| $screen | $here | ${missing.size}${if (missing.isEmpty()) "" else ": " + missing.joinToString("; ")}$cutNote |")
        instrumentation.uiAutomation.takeScreenshot()?.let { Gallery.save(section, screen.lowercase().replace(Regex("[^a-z]+"), "-").trim('-'), it) }
    }

    /** "[l,t][r,b]" from the tree dump. */
    private fun bounds(text: String): Rect? = Regex("""\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]""").find(text)?.destructured?.let { (l, t, r, b) ->
        Rect(l.toInt(), t.toInt(), r.toInt(), b.toInt())
    }

    private fun tapDesc(pattern: Pattern): Any? {
        val target = device.findObject(By.desc(pattern)) ?: return null
        runCatching { target.click() }.getOrElse { return null }
        pause(1200)
        return target
    }

    private fun camera(): CameraViewModel {
        var vm: CameraViewModel? = null
        requireNotNull(scenario).onActivity { activity ->
            vm = ViewModelProvider(activity, CameraViewModel.factory((activity.application as PresetCamApp).container))[CameraViewModel::class.java]
        }
        return requireNotNull(vm)
    }

    private fun waitFor(timeoutMs: Long, condition: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            if (runCatching(condition).getOrDefault(false)) return
            pause(250)
        }
        error("Timed out after ${timeoutMs / 1000}s")
    }

    private fun pause(ms: Long) = SystemClock.sleep(ms)

    private companion object {
        /** Settings is read a page at a time, up to this many pages (it has about ten). */
        const val SETTINGS_PAGES = 25
    }
}
