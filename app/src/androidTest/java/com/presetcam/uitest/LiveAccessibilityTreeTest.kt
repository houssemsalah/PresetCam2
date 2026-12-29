package com.presetcam.uitest

import android.Manifest
import android.graphics.Rect
import android.graphics.Region
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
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
import com.presetcam.ui.CameraViewModel
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * R-078: TalkBack must be able to land on every look thumbnail and every quick-bar icon.
 *
 * UiAutomator found these nodes in its (cached) tree dump but could not read any of them again
 * ("stale", 7 of 7 and 84 of 84). This test asks the app itself, in its own process, the way a
 * screen reader's request is answered: for each look thumbnail and quick-bar icon on screen it
 * reads the Compose semantics tree and asks the screen's accessibility provider for that node,
 * 20 times over 5 s. A node the provider does not answer for is one TalkBack cannot reach.
 * For each such node it names what the provider's "is it covered?" rule says lies over it
 * (a node later in drawing order, read by screen readers, whose bounds hold the node's own), and
 * whether the node's id changed between samples (the node being rebuilt).
 *
 * Results: ui-gallery/live-a11y/summary.md.
 */
@RunWith(AndroidJUnit4::class)
class LiveAccessibilityTreeTest {
    /** Fails the test when a screen, view model or camera object outlives it (docs/design/static-analysis.md). */
    @get:Rule(order = Int.MIN_VALUE)
    val leaks = DetectLeaksAfterTestSuccess()

    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device: UiDevice = UiDevice.getInstance(instrumentation)
    private var scenario: ActivityScenario<MainActivity>? = null
    private val section = "live-a11y"

    @After
    fun close() {
        runCatching { scenario?.close() }
    }

    @Test
    fun looksAndQuickBarReachable() {
        Gallery.note(section, "# Looks and quick bar as a screen reader reaches them (emulator, Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})\n")
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor(45_000) { camera().uiState.value.cameraReady }
        pause(2500)
        if (!device.hasObject(By.res("quick_bar")) && !device.hasObject(By.res("controls_sheet"))) device.findObject(By.res("quick_unfold"))?.click()
        pause(2000)

        val problems = mutableListOf<String>()
        val missing = linkedMapOf<String, Int>()
        val seen = linkedMapOf<String, Int>()
        val ids = linkedMapOf<String, MutableSet<Int>>()
        val coverers = linkedMapOf<String, MutableSet<String>>()
        val samples = 20
        val root = composeRoot()
        if (root == null) problems += "no Compose view found"
        // First the quick bar as the camera opens, then again with the looks row open.
        repeat(samples) { sample ->
            if (sample == samples / 2) {
                device.wait(Until.findObject(By.desc("Show looks (filters)")), 5_000)?.click()
                device.wait(Until.findObject(By.desc("Hide looks")), 5_000)
                pause(3000)
            }
            onMain {
                root ?: return@onMain
                val provider = (root as View).accessibilityNodeProvider
                val tree = root.semanticsOwner.unmergedRootSemanticsNode
                val order = mutableListOf<SemanticsNode>()
                fun walk(n: SemanticsNode) { order += n; n.children.forEach(::walk) }
                walk(tree)
                val targets = order.filter { n -> isTarget(n, order) && !n.boundsInRoot.isEmpty }
                val covered = uncovered(tree)
                for (n in targets) {
                    val name = label(n)
                    seen[name] = (seen[name] ?: 0) + 1
                    ids.getOrPut(name) { mutableSetOf() } += n.id
                    val answered = provider?.createAccessibilityNodeInfo(n.id) != null
                    if (!answered) missing[name] = (missing[name] ?: 0) + 1
                    covered[n.id]?.let { by -> coverers.getOrPut(name) { mutableSetOf() } += by }
                }
                if (provider == null) problems += "the Compose view has no accessibility provider"
            }
            pause(250)
        }

        Gallery.note(section, "Samples 1 to ${samples / 2}: camera as opened; the rest: looks row open.\n")
        Gallery.note(section, "| Node | Seen in samples | Provider answered | Ids seen | Covered by |")
        Gallery.note(section, "|---|---|---|---|---|")
        for ((name, count) in seen) {
            val miss = missing[name] ?: 0
            Gallery.note(section, "| $name | $count of $samples | ${count - miss} of $count | ${ids[name]?.size ?: 0} | ${coverers[name]?.joinToString("; ") ?: "-"} |")
        }
        instrumentation.uiAutomation.takeScreenshot()?.let { Gallery.save(section, "looks-and-quick-bar", it) }
        val unreachable = seen.filter { (name, count) -> (missing[name] ?: 0) * 4 > count }.keys
        val looks = seen.keys.count { it.startsWith("look_") }
        Gallery.note(section, "\nLook thumbnails on screen: $looks. Unreachable in over a quarter of samples: ${unreachable.size} (${unreachable.joinToString()})")
        instrumentation.sendStatus(0, android.os.Bundle().apply {
            putString("live-a11y", "looks $looks, nodes ${seen.size}, unreachable ${unreachable.size}: ${unreachable.joinToString()}; covered: ${coverers.entries.joinToString { "${it.key} by ${it.value}" }}")
        })
        assertTrue("no Compose semantics read: $problems", problems.isEmpty())
        assertTrue("no look thumbnail found on screen", looks > 0)
        assertTrue("no quick-bar control found on screen", seen.keys.any { !it.startsWith("look_") })
        assertTrue("screen readers cannot reach: ${unreachable.joinToString()}; covered: ${coverers.entries.joinToString { "${it.key} by ${it.value}" }}", unreachable.isEmpty())
    }

    /** A look thumbnail, or a quick-bar control (a node with a click action under the quick bar). */
    private fun isTarget(n: SemanticsNode, order: List<SemanticsNode>): Boolean {
        val tag = n.config.getOrNull(SemanticsProperties.TestTag).orEmpty()
        if (tag.startsWith("look_")) return true
        if (n.config.getOrNull(androidx.compose.ui.semantics.SemanticsActions.OnClick) == null) return false
        var p = n.parent
        while (p != null) {
            // The quick bar became the controls sheet in the One UI 9 camera (it opens from "Show controls").
            if (p.config.getOrNull(SemanticsProperties.TestTag).let { it == "quick_bar" || it == "controls_sheet" }) return true
            p = p.parent
        }
        return false
    }

    private fun label(n: SemanticsNode): String {
        val tag = n.config.getOrNull(SemanticsProperties.TestTag)
        val desc = n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
        val text = n.config.getOrNull(SemanticsProperties.Text)?.joinToString()
        return tag ?: desc ?: text ?: n.children.firstNotNullOfOrNull { label(it).takeUnless { l -> l.startsWith("node ") } } ?: "node ${n.id}"
    }

    /**
     * The accessibility provider's own "uncovered" rule, done again here to say who covers whom:
     * walking the tree with later siblings (drawn on top) first, a node that screen readers read
     * takes its bounds out of the space left; a node whose bounds find no space left is covered,
     * and the map says by which nodes (those that took the space it needed).
     */
    private fun uncovered(root: SemanticsNode): Map<Int, String> {
        val result = mutableMapOf<Int, String>()
        val space = Region(root.boundsInRoot.toRect())
        val takers = mutableListOf<Pair<Rect, String>>()
        fun visit(n: SemanticsNode) {
            val own = n.boundsInRoot.toRect()
            val r = Region(own)
            if (n.id != root.id && !r.op(space, Region.Op.INTERSECT)) {
                result[n.id] = takers.filter { (b, _) -> Rect.intersects(b, own) }.take(3).joinToString { (b, name) -> "$name $b" }.ifEmpty { "nothing found" }
                return
            }
            n.children.asReversed().forEach(::visit)
            if (n.id != root.id && important(n)) {
                space.op(own, Region.Op.DIFFERENCE)
                takers += own to label(n)
            }
        }
        visit(root)
        return result
    }

    private fun important(n: SemanticsNode): Boolean =
        n.config.isMergingSemanticsOfDescendants || n.config.any { (key, _) -> key.name != SemanticsProperties.TestTag.name }

    private fun androidx.compose.ui.geometry.Rect.toRect() = Rect(left.toInt(), top.toInt(), right.toInt(), bottom.toInt())

    private fun composeRoot(): ViewRootForTest? {
        var found: ViewRootForTest? = null
        requireNotNull(scenario).onActivity { activity ->
            fun search(v: View) {
                if (found != null) return
                if (v is ViewRootForTest) { found = v; return }
                if (v is ViewGroup) for (i in 0 until v.childCount) search(v.getChildAt(i))
            }
            search(activity.window.decorView)
        }
        return found
    }

    private fun camera(): CameraViewModel {
        var vm: CameraViewModel? = null
        requireNotNull(scenario).onActivity { activity ->
            vm = ViewModelProvider(activity, CameraViewModel.factory((activity.application as PresetCamApp).container))[CameraViewModel::class.java]
        }
        return requireNotNull(vm)
    }

    private fun onMain(block: () -> Unit) = instrumentation.runOnMainSync(block)

    private fun waitFor(timeoutMs: Long, condition: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            if (runCatching(condition).getOrDefault(false)) return
            pause(250)
        }
        error("Timed out after ${timeoutMs / 1000}s")
    }

    private fun pause(ms: Long) = SystemClock.sleep(ms)
}
