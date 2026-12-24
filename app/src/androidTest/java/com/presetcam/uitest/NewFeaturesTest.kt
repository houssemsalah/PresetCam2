package com.presetcam.uitest

import androidx.compose.ui.semantics.getOrNull
import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.presetcam.MainActivity
import com.presetcam.PresetCamApp
import com.presetcam.camera.LensFacing
import com.presetcam.data.StyleRepository
import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.ExtensionKind
import com.presetcam.domain.Look
import com.presetcam.domain.PresetGroups
import com.presetcam.domain.PresetSearch
import com.presetcam.domain.geometry.AspectPreset
import com.presetcam.domain.geometry.CropRect
import com.presetcam.domain.geometry.GeometrySettings
import com.presetcam.domain.presetimport.StyleSource
import com.presetcam.ui.CameraViewModel
import com.presetcam.ui.editor.EditorViewModel
import com.presetcam.ui.gallery.GalleryViewModel
import com.presetcam.ui.gallery.LooksSwipeMath
import com.presetcam.ui.importing.ImportPhase
import com.presetcam.ui.importing.ImportViewModel
import java.io.File
import java.util.regex.Pattern
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The features added in 0.14/0.15, each check on its own (one failure never stops the others):
 *
 * - [galleryAndLooks]: camera thumbnail → viewer (Looks, Edit, Share, Delete, Phone gallery),
 *   grid with a "Today" header, delete with Undo (own file: no system dialog), swiping between
 *   looks, the reduce-only Intensity slider, Save copy (new photo, original untouched), and the
 *   look remembered by GalleryViewModel when the looks view closes.
 * - [presetBrowser]: search "raw" shows only PresetSearch matches, a group tab filters, a
 *   non-favourite preset from another group is chosen from the sheet, a front preset switches
 *   the camera.
 * - [groupedLooksRow]: the camera's looks row shows group headings.
 * - [importStyles]: a .cube and an .xmp shared together (SEND_MULTIPLE) open the import screen,
 *   both are kept and land in StyleRepository.
 * - [editorCrop]: Crop tab → 1:1 → Apply sets the geometry; Save writes a square copy.
 * - [soundsToggle]: the top-bar speaker flips shutter and recording sounds together.
 *
 * Results: ui-gallery/new-features-<name>/summary.md, one PASS/FAIL row per check.
 */
@RunWith(AndroidJUnit4::class)
class NewFeaturesTest {
    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device: UiDevice = UiDevice.getInstance(instrumentation)
    private val pkg: String get() = Gallery.target.packageName
    private val failures = mutableListOf<String>()
    private var section = "new-features"
    private var index = 0
    private var scenario: ActivityScenario<MainActivity>? = null

    // ---------------------------------------------------------------- 1 + 2: gallery and looks

    @Test
    fun galleryAndLooks() {
        begin("gallery", "Gallery viewer, grid, delete with Undo, look swipe, Intensity, Save copy")
        var photo: Uri? = null
        try {
            launchCamera()
            check("Take a photo") { photo = capture() }
            check("Thumbnail opens the viewer with Favourite, Looks, Edit, Share, Delete, and Phone gallery under ⋮") {
                val uri = photo ?: error("no photo was taken")
                openViewerOn(uri)
                val missing = listOf("Add to favourites", "Looks", "Edit", "Share", "Delete", "More options").filter { device.wait(Until.findObject(By.desc(it)), 3_000) == null }
                shot("viewer")
                if (missing.isNotEmpty()) error("viewer actions missing: $missing (expected all six for an own photo)")
                if (!device.hasObject(By.text(Pattern.compile("1 of \\d+")))) error("expected the viewer on page '1 of N' (the newest photo), saw: ${visibleText().take(200)}")
                click(By.desc("More options"))
                device.wait(Until.findObject(By.text("Open in phone's gallery")), 3_000) ?: error("⋮ has no 'Open in phone's gallery'")
                device.pressBack()
                pause(400)
            }
            check("The heart adds the photo to the phone's Favourites and takes it out") {
                val uri = photo ?: error("no photo was taken")
                click(By.desc("Add to favourites"))
                waitFor("favourite in MediaStore", 8_000) { isFavourite(uri) }
                device.wait(Until.findObject(By.desc("Remove from favourites")), 5_000) ?: error("the heart did not turn on")
                shot("favourite")
                click(By.desc("Remove from favourites"))
                waitFor("favourite cleared in MediaStore", 8_000) { !isFavourite(uri) }
                note("- Heart: IS_FAVORITE set to 1 and back to 0 in MediaStore, no system dialog for an own photo")
            }
            check("A tap hides the bars and another brings them back") {
                val w = device.displayWidth
                val h = device.displayHeight
                device.click(w / 2, h / 2)
                waitFor("bars hidden", 4_000) { !device.hasObject(By.desc("Delete")) }
                shot("bars-hidden")
                device.click(w / 2, h / 2)
                device.wait(Until.findObject(By.desc("Delete")), 4_000) ?: error("a second tap did not bring the bars back")
            }
            check("Grid button shows the grid with a 'Today' header") {
                click(By.desc("All photos"))
                device.wait(Until.findObject(By.text("PresetCam photos")), 8_000) ?: error("grid title 'PresetCam photos' not shown after tapping All photos")
                device.wait(Until.findObject(By.text("Today")), 8_000) ?: error("no 'Today' date header in the grid; texts: ${visibleText().take(200)}")
                shot("grid")
                // The first cell is the newest photo: ours.
                val cells = device.findObjects(By.desc("Photo")).sortedWith(compareBy({ it.visibleBounds.top }, { it.visibleBounds.left }))
                if (cells.isEmpty()) error("grid has no 'Photo' cells")
                cells.first().click()
                device.wait(Until.findObject(By.desc("Looks")), 8_000) ?: error("tapping the first grid cell did not open the viewer")
            }
            check("Delete then Undo keeps the photo in MediaStore") {
                val uri = photo ?: error("no photo was taken")
                val first = gallery().state.value.items.firstOrNull()?.uri
                if (first != uri) openViewerOn(uri)
                if (!inMediaStore(uri)) error("photo not in MediaStore before deleting: $uri")
                click(By.desc("Delete"))
                waitFor("delete to be pending (no system dialog for an own file)", 10_000) { gallery().state.value.pendingDelete != null }
                if (gallery().state.value.consent != null) error("a system consent dialog was asked for PresetCam's own photo")
                val hidden = !inMediaStore(uri)
                shot("deleted-snackbar")
                val undo = device.wait(Until.findObject(By.text("Undo")), 8_000) ?: error("no 'Undo' on the snackbar")
                undo.click()
                waitFor("Undo to finish", 10_000) { gallery().state.value.pendingDelete == null && gallery().state.value.items.any { it.uri == uri } }
                waitFor("photo back in MediaStore", 10_000) { inMediaStore(uri) }
                note("- Delete: trashed (hidden from default queries) = ${yesNo(hidden)}; after Undo back in MediaStore and the gallery list")
                if (!hidden) error("after Delete the photo was still visible in MediaStore (expected it in the trash)")
            }

            var lookAfterSwipes: Look? = null
            check("Swiping across the photo changes the look") {
                val uri = photo ?: error("no photo was taken")
                openViewerOn(uri)
                click(By.desc("Looks"))
                val area = device.wait(Until.findObject(By.descStartsWith("Photo with ")), 15_000) ?: error("looks view did not open")
                pause(2500)
                val looks = LooksSwipeMath.looks
                var current = lookFromDescription() ?: error("cannot read the look from '${area.contentDescription}'")
                repeat(2) { n ->
                    val i = looks.indexOf(current)
                    val expected = looks[i + 1]
                    swipeLook(left = true)
                    if (!waitQuietly(5_000) { lookFromDescription() == expected }) {
                        error("swipe ${n + 1}: expected ${expected.label}, photo says '${device.findObject(By.descStartsWith("Photo with "))?.contentDescription}'")
                    }
                    current = expected
                }
                lookAfterSwipes = current
                // And back one, then forward again: swiping right goes to the previous look.
                val back = looks[looks.indexOf(current) - 1]
                swipeLook(left = false)
                if (!waitQuietly(5_000) { lookFromDescription() == back }) error("swiping right: expected ${back.label}, saw ${lookFromDescription()?.label}")
                swipeLook(left = true)
                if (!waitQuietly(5_000) { lookFromDescription() == current }) error("swiping left again: expected ${current.label}, saw ${lookFromDescription()?.label}")
                pause(2000)
                shot("look-${current.name.lowercase()}")
                note("- Swiped to ${current.label}")
            }
            var chosenPercent = -1
            check("Intensity slider stays within 0..100 % (reduce only)") {
                val slider = device.wait(Until.findObject(By.desc("Intensity")), 5_000) ?: error("no Intensity slider")
                if (!slider.isEnabled) error("Intensity slider disabled on look ${lookFromDescription()?.label}")
                val b = slider.visibleBounds
                val y = b.centerY()
                // Past the right end: must stop at 100, never above.
                device.drag(b.left + b.width() / 2, y, device.displayWidth - 2, y, 20)
                pause(800)
                val high = percentShown() ?: error("no 'NN %' value next to the slider")
                // Past the left end: 0.
                device.drag(b.left + b.width() / 2, y, 1, y, 20)
                pause(800)
                val low = percentShown() ?: error("no 'NN %' value next to the slider")
                // About a third.
                device.click(b.left + (b.width() * 0.35f).toInt(), y)
                pause(800)
                val mid = percentShown() ?: error("no 'NN %' value next to the slider")
                chosenPercent = mid
                shot("intensity-$mid")
                note("- Intensity: dragged past the right end → $high %, past the left end → $low %, tapped at 35 % → $mid %")
                if (high > 100 || high < 95) error("dragging past the right end showed $high % (expected 100, never above)")
                if (low < 0 || low > 5) error("dragging past the left end showed $low % (expected 0)")
                if (mid !in 1..99) error("tapping inside the slider showed $mid % (expected between 1 and 99)")
            }
            check("Save copy writes a new photo and leaves the original unchanged") {
                val uri = photo ?: error("no photo was taken")
                val before = fileInfo(uri) ?: error("original not readable")
                val known = presetCamImages().toSet()
                click(By.text("Save copy"))
                waitFor("copy saved", 180_000) { !gallery().state.value.saving && presetCamImages().any { it !in known } }
                pause(1500)
                val fresh = presetCamImages().filter { it !in known }
                val copy = fresh.firstOrNull() ?: error("no new image in Pictures/PresetCam")
                val dims = bounds(copy)
                val after = fileInfo(uri) ?: error("original gone after Save copy")
                shot("copy-saved")
                note("- Copy ${dims.first}×${dims.second}; original size ${before.first} → ${after.first} bytes, modified ${before.second} → ${after.second}")
                if (dims.first <= 0 || dims.second <= 0) error("the copy does not decode")
                if (before != after) error("the original changed: size/date ${before} → ${after}")
            }
            check("Closing the looks view remembers the look in GalleryViewModel") {
                val uri = photo ?: error("no photo was taken")
                val expected = lookAfterSwipes ?: error("no look was swiped to")
                click(By.desc("Back to the photo"))
                device.wait(Until.findObject(By.desc("Looks")), 8_000) ?: error("did not return to the viewer")
                var remembered: Pair<Look?, Float> = null to 1f
                val ok = waitQuietly(8_000) {
                    remembered = runBlocking { gallery().rememberedLook(uri) }
                    remembered.first == expected
                }
                note("- Remembered: ${remembered.first?.label ?: "none"} at ${LooksSwipeMath.percent(remembered.second)} %")
                if (!ok) error("GalleryViewModel remembers ${remembered.first?.label ?: "no look"}, expected ${expected.label}")
                if (remembered.second > 1f) error("remembered intensity ${remembered.second} is above 100 %")
                if (chosenPercent >= 0 && abs(LooksSwipeMath.percent(remembered.second) - chosenPercent) > 1) {
                    error("remembered intensity ${LooksSwipeMath.percent(remembered.second)} %, the slider showed $chosenPercent %")
                }
            }
        } finally {
            finish()
        }
    }

    // ---------------------------------------------------------------- 3: preset browser

    @Test
    fun presetBrowser() {
        begin("presets", "Preset browser: search, group tab, choosing, front camera")
        try {
            launchCamera()
            check("Search 'raw' shows only matching presets") {
                openBrowser()
                val search = device.findObject(By.res("preset_search")) ?: error("no search field")
                search.click()
                search.text = "raw"
                pause(1200)
                val expected = PresetSearch.search(camera().uiState.value.presets, "raw").map { it.id }
                val shown = visibleCards()
                shot("search-raw")
                note("- 'raw': ${expected.size} expected (${expected.take(6).joinToString()}…), on screen: ${shown.joinToString()}")
                if (expected.isEmpty()) error("PresetSearch finds no RAW preset in the built-ins (expected at least one)")
                if (shown.isEmpty()) error("no preset cards shown for 'raw'")
                val wrong = shown.filter { it !in expected }
                if (wrong.isNotEmpty()) error("cards not matching 'raw' are shown: $wrong")
                if (shown.first() != expected.first()) error("best match should be first: expected ${expected.first()}, top card is ${shown.first()}")
                closeBrowser()
            }
            val current = camera().uiState.value.selectedPresetId
            val currentGroup = PresetGroups.groupOf(preset(current))
            val candidate = camera().uiState.value.presets.firstOrNull {
                !it.favourite && it.mode == CaptureMode.PHOTO && it.facing == CameraFacing.BACK &&
                    it.extension == ExtensionKind.NONE && PresetGroups.groupOf(it) != currentGroup && it.id != current
            }
            check("A group tab lists only that group's presets") {
                val p = candidate ?: error("no non-favourite back photo preset outside group ${currentGroup.label}")
                val group = PresetGroups.groupOf(p)
                openBrowser()
                // Group tabs hide while a search is typed: clear any search left from before.
                device.findObject(By.desc("Clear search"))?.click()
                pause(800)
                val chip = findGroupChip(group.label) ?: error("no '${group.label}' tab in the browser")
                chip.click()
                pause(1000)
                val shown = visibleCards()
                shot("group-${group.name.lowercase()}")
                note("- Tab ${group.label}: ${shown.joinToString()}")
                if (shown.isEmpty()) error("the ${group.label} tab shows no cards")
                val wrong = shown.filter { id -> PresetGroups.groupOf(preset(id)) != group }
                if (wrong.isNotEmpty()) error("the ${group.label} tab shows presets of other groups: $wrong")
            }
            check("A non-favourite preset from another group is chosen from the browser") {
                val p = candidate ?: error("no candidate preset")
                if (device.findObject(By.res("preset_search")) == null) openBrowser()
                var card = device.findObject(By.res("preset_card_${p.id}"))
                if (card == null) {
                    searchFor(p.name)
                    card = device.wait(Until.findObject(By.res("preset_card_${p.id}")), 5_000)
                }
                (card ?: error("card preset_card_${p.id} (${p.name}) not found")).click()
                waitFor("${p.name} selected", 10_000) { camera().uiState.value.selectedPresetId == p.id }
                device.wait(Until.gone(By.res("preset_search")), 5_000)
                waitFor("camera ready", 45_000) { camera().uiState.value.cameraReady }
                if (device.hasObject(By.res("preset_search"))) error("the browser stayed open after choosing")
                if (device.findObject(By.res("preset_${p.id}")) == null) error("chosen preset not on the strip (the preset in use should be there)")
                shot("chosen-${p.id}")
                note("- Chose ${p.name} (${PresetGroups.groupOf(p).label}, not a favourite) from ${preset(current).name} (${currentGroup.label})")
            }
            check("A front-camera preset chosen in the browser switches to the front camera") {
                if (!camera().uiState.value.hasFrontCamera) error("the emulator reports no front camera")
                val front = camera().uiState.value.presets.firstOrNull { it.facing == CameraFacing.FRONT && it.mode == CaptureMode.PHOTO }
                    ?: error("no front photo preset")
                openBrowser()
                searchFor(front.name)
                (device.wait(Until.findObject(By.res("preset_card_${front.id}")), 5_000) ?: error("card for ${front.name} not found")).click()
                waitFor("${front.name} selected on the front camera", 20_000) {
                    camera().uiState.value.selectedPresetId == front.id && camera().uiState.value.facing == LensFacing.FRONT
                }
                waitFor("front camera ready", 45_000) { camera().uiState.value.cameraReady }
                pause(1500)
                shot("front-${front.id}")
                note("- ${front.name}: facing ${camera().uiState.value.facing}")
            }
        } finally {
            runCatching { closeBrowser() }
            runCatching { onMain { camera().selectPreset(DefaultPresets.DAILY.id) } }
            finish()
        }
    }

    // ---------------------------------------------------------------- 4: grouped looks row

    @Test
    fun groupedLooksRow() {
        begin("looks-row", "Camera looks row grouped by feel")
        try {
            launchCamera()
            check("Looks row shows group headings") {
                if (camera().uiState.value.selectedPresetId != DefaultPresets.DAILY.id) {
                    onMain { camera().selectPreset(DefaultPresets.DAILY.id) }
                    waitFor("Daily ready", 45_000) { camera().uiState.value.cameraReady }
                }
                val toggle = device.wait(Until.findObject(By.desc("Show looks (filters)")), 5_000)
                    ?: error("no 'Show looks (filters)' button (desc now: ${device.findObject(By.descStartsWith("Looks"))?.contentDescription})")
                toggle.click()
                device.wait(Until.findObject(By.desc("Hide looks")), 5_000) ?: error("looks did not open")
                pause(1200)
                // Headings are not clickable; the chips are. "Natural" is both a heading and a look,
                // so only the other groups are counted.
                val labels = listOf("Vivid", "Warm", "Soft", "Cinematic", "Black & white", "Pro")
                val seen = linkedSetOf<String>()
                // The looks are picture thumbnails (look_<name>), the one in use named above it.
                val chip = device.wait(Until.findObject(By.res(Pattern.compile("look_.*"))), 5_000)
                // A group label sits above the look chips (the row labels the group in view), so
                // a label counts when its text ends above the chips' top edge. Exact text, so
                // "Vivid" does not match a "Vivid pop" chip; Pro carries a caption.
                // The strip redraws as each look's picture arrives: read the chip's place once, from a fresh node if it went stale.
                val chipBounds = runCatching { chip?.visibleBounds }.getOrNull()
                    ?: runCatching { device.findObject(By.res(Pattern.compile("look_.*")))?.visibleBounds }.getOrNull()
                val chipTop = chipBounds?.top ?: Int.MAX_VALUE
                fun look() = labels.filter { label ->
                    val selector = if (label == "Pro") By.textStartsWith("Pro") else By.text(label)
                    device.findObjects(selector).any { o -> runCatching { o.visibleBounds.bottom <= chipTop + 4 }.getOrDefault(false) }
                }.forEach { seen += it }
                look()
                shot("looks-row")
                if (chipBounds != null) {
                    val y = chipBounds.centerY()
                    // Slow, short drags (no fling), so every group passes under the label.
                    repeat(16) {
                        device.swipe((device.displayWidth * 0.7).toInt(), y, (device.displayWidth * 0.3).toInt(), y, 60)
                        pause(600)
                        look()
                    }
                    shot("looks-row-end")
                }
                note("- Group headings seen: ${seen.joinToString()}")
                if (seen.isEmpty()) error("no group heading (Vivid, Warm, …) in the looks row")
                if (chipBounds != null && seen.size < 3) error("only ${seen.size} heading(s) seen after scrolling the row: $seen")
                // A thumbnail picks its look, and its name shows above it.
                if (!device.hasObject(By.desc("Hide looks"))) {
                    note("- The looks row had closed after scrolling; opened it again")
                    device.findObject(By.desc("Show looks (filters)"))?.click()
                    device.wait(Until.findObject(By.desc("Hide looks")), 5_000) ?: error("looks did not open again")
                }
                // Each thumbnail's node is replaced faster than UiAutomator can read it (R-078: 7 of 7
                // stale over 3.6 s while the strip's own node stayed put), so the tap is made where a
                // person would: along the thumbnails' row in the strip, until a look other than the
                // one in use is chosen. How many thumbnail reads went stale is noted for R-078.
                val before = camera().uiState.value.working.look
                val nodes = device.findObjects(By.res(Pattern.compile("look_.*")))
                val stale = nodes.count { o -> runCatching { o.visibleBounds }.isFailure }
                note("- Thumbnail nodes read: ${nodes.size}, stale on reading: $stale (R-078)")
                // R-078 measure: 12 reads 500 ms apart (two picture refreshes and more), each finding
                // the thumbnails afresh and reading every one, as a screen reader does when it moves on.
                var found = 0
                var unreadable = 0
                repeat(12) {
                    val now = device.findObjects(By.res(Pattern.compile("look_.*")))
                    found += now.size
                    unreadable += now.count { o -> runCatching { o.visibleBounds; o.contentDescription }.isFailure }
                    pause(500)
                }
                note("- Over 12 reads: $found thumbnail nodes found, $unreadable could not be read (R-078)")
                InstrumentationRegistry.getInstrumentation().sendStatus(0, android.os.Bundle().apply {
                    putString("looks-read", "found $found, unreadable $unreadable over 12 reads")
                })
                val strip = device.findObject(By.res("looks_strip"))?.let { runCatching { it.visibleBounds }.getOrNull() }
                    ?: error("the looks strip has no place on screen")
                if (stale > 0) {
                    // For R-078: five dumps 300 ms apart, each listing in tree order (depth, id or text,
                    // bounds) every node that overlaps the strip, to see which thumbnails the tree
                    // leaves out and what lies over them.
                    repeat(5) { round ->
                        val xml = java.io.ByteArrayOutputStream().also { device.dumpWindowHierarchy(it) }.toString("UTF-8")
                        val parser = android.util.Xml.newPullParser().apply { setInput(java.io.StringReader(xml)) }
                        val lines = mutableListOf<String>()
                        var looks = 0
                        while (parser.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                            if (parser.eventType != org.xmlpull.v1.XmlPullParser.START_TAG || parser.name != "node") continue
                            val bounds = parser.getAttributeValue(null, "bounds").orEmpty()
                            val n = Regex("""\d+""").findAll(bounds).map { it.value.toInt() }.toList()
                            if (n.size != 4 || n[3] <= strip.top || n[1] >= strip.bottom) continue
                            val id = parser.getAttributeValue(null, "resource-id").orEmpty()
                            if (id.startsWith("look_")) looks++
                            val label = id.ifEmpty { parser.getAttributeValue(null, "content-desc").orEmpty() }
                                .ifEmpty { parser.getAttributeValue(null, "text").orEmpty() }
                                .ifEmpty { parser.getAttributeValue(null, "class").orEmpty().substringAfterLast('.') }
                            lines += "${parser.depth}:$label$bounds"
                        }
                        InstrumentationRegistry.getInstrumentation().sendStatus(0, android.os.Bundle().apply {
                            putString("looks-tree", "round $round, stale $stale of ${nodes.size}, look nodes in dump $looks; " + lines.joinToString(" "))
                        })
                        pause(300)
                    }
                }
                val density = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
                // The strip is padded 6 dp and its thumbnails (58 dp) sit on its bottom edge.
                val y = strip.bottom - ((6 + 29) * density).toInt()
                var chosen: Look? = null
                for (fraction in listOf(0.5f, 0.3f, 0.7f, 0.15f, 0.85f, 0.4f, 0.6f)) {
                    if (chosen != null) break
                    device.click((strip.left + strip.width() * fraction).toInt(), y)
                    pause(700)
                    camera().uiState.value.working.look.takeIf { it != before }?.let { chosen = it }
                }
                val name = (chosen ?: error("tapping along the thumbnails' row (y $y in strip ${strip.toShortString()}) chose no other look")).label
                waitFor("look '$name' chosen", 8_000) { camera().uiState.value.working.look.label == name }
                device.wait(Until.findObject(By.text(name)), 5_000) ?: error("the chosen look's name '$name' is not shown above it")
                shot("look-picked")
                note("- Tapping the '$name' thumbnail chose it; its name shows above it")
                device.findObject(By.desc("Hide looks"))?.click()
            }
        } finally {
            finish()
        }
    }

    // ---------------------------------------------------------------- 5: import

    @Test
    fun importStyles() {
        begin("import", "Shared .cube and .xmp open the import screen and are kept")
        val stamp = System.currentTimeMillis() % 1_000_000
        val cubeTitle = "UiTest Cube $stamp"
        val xmpName = "UiTest Punchy $stamp"
        val inserted = mutableListOf<Uri>()
        val repo = StyleRepository.get(Gallery.target)
        try {
            check("Write a .cube and an .xmp into Downloads") {
                inserted += download("uitest-$stamp.cube", cube(cubeTitle))
                inserted += download("uitest-$stamp.xmp", xmp(xmpName, stamp))
                note("- Inserted ${inserted.joinToString()}")
            }
            check("SEND_MULTIPLE opens the import screen with both styles") {
                if (inserted.size != 2) error("files not written")
                val intent = Intent(Intent.ACTION_SEND_MULTIPLE)
                    .setClass(Gallery.target, MainActivity::class.java)
                    .setType("application/octet-stream")
                    .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(inserted))
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                scenario = ActivityScenario.launch<MainActivity>(intent)
                waitFor("review phase", 30_000) { importer().state.value.phase != ImportPhase.PICK && importer().state.value.phase != ImportPhase.READING }
                val st = importer().state.value
                shot("review")
                note("- Phase ${st.phase}, rows: ${st.rows.joinToString { "${it.name} (${it.candidate.source}, ${it.status})" }}, failures: ${st.failures.joinToString { "${it.name}: ${it.reason}" }}")
                if (st.phase != ImportPhase.REVIEW) error("expected the review list, phase is ${st.phase} (failures: ${st.failures.joinToString { it.reason }})")
                device.wait(Until.findObject(By.text("Review 2 styles")), 8_000) ?: error("title 'Review 2 styles' not shown; texts: ${visibleText().take(200)}")
                val names = st.rows.map { it.name }
                if (cubeTitle !in names || xmpName !in names) error("rows $names, expected '$cubeTitle' and '$xmpName'")
            }
            check("Keep all saves both into StyleRepository") {
                if (importer().state.value.phase != ImportPhase.REVIEW) error("not on the review list")
                click(By.text("Keep all"))
                pause(500)
                click(By.text("Keep 2"))
                waitFor("import done", 30_000) { importer().state.value.phase == ImportPhase.DONE }
                shot("done")
                val summary = importer().state.value.summary.orEmpty()
                val styles = runBlocking { repo.load() }
                val cubeStyle = styles.firstOrNull { it.name == cubeTitle }
                val xmpStyle = styles.firstOrNull { it.name == xmpName }
                note("- Summary '$summary'; repository has ${styles.size} styles; cube ${cubeStyle?.source}/${cubeStyle?.lutFile}, xmp ${xmpStyle?.source}")
                if (!summary.startsWith("2 kept")) error("summary '$summary', expected '2 kept…'")
                if (cubeStyle == null || cubeStyle.source != StyleSource.CUBE || cubeStyle.lutFile == null) error("cube style missing or without its LUT: $cubeStyle")
                if (xmpStyle == null || xmpStyle.source != StyleSource.LIGHTROOM) error("Lightroom style missing: $xmpStyle")
                device.findObject(By.text("Done"))?.click()
            }
        } finally {
            runCatching {
                runBlocking { repo.load().filter { it.name == cubeTitle || it.name == xmpName }.forEach { repo.delete(it.id) } }
            }
            inserted.forEach { runCatching { Gallery.target.contentResolver.delete(it, null, null) } }
            finish()
        }
    }

    // ---------------------------------------------------------------- 6: editor crop

    @Test
    fun editorCrop() {
        begin("crop", "Editor crop 1:1, Apply, Save a square copy")
        var photo: Uri? = null
        try {
            launchCamera()
            check("Take a photo") { photo = capture() }
            check("Edit opens the editor on the photo") {
                val uri = photo ?: error("no photo")
                openViewerOn(uri)
                click(By.desc("Edit"))
                waitFor("editor ready", 120_000) {
                    val s = editor().state.value
                    s.source == uri && s.preview != null && !s.loading && s.busy == null && editor().cropSource != null
                }
                shot("editor")
            }
            check("Crop tab, 1:1, Apply sets a square crop") {
                val before = editor().state.value.document.current.geometry
                click(By.text("Crop"))
                device.wait(Until.findObject(By.desc("Apply crop")), 8_000) ?: error("crop screen did not open (no 'Apply crop')")
                click(By.text("1:1"))
                pause(800)
                shot("crop-square")
                click(By.desc("Apply crop"))
                device.wait(Until.gone(By.desc("Apply crop")), 5_000)
                waitFor("geometry set", 8_000) { editor().state.value.document.current.geometry != before }
                val g = editor().state.value.document.current.geometry
                val src = editor().cropSource ?: error("no crop source")
                val ratio = (g.crop.width * src.width) / (g.crop.height * src.height)
                note("- Geometry: aspect ${g.aspectPreset}, crop ${g.crop}, on a ${src.width}×${src.height} preview → ratio ${Gallery.fmt(ratio.toDouble())}")
                if (g == GeometrySettings.NONE) error("geometry still default after Apply")
                if (g.aspectPreset != AspectPreset.SQUARE) error("aspect preset ${g.aspectPreset}, expected SQUARE")
                if (g.crop == CropRect.FULL) error("crop rect is still the full picture")
                if (abs(ratio - 1f) > 0.01f) error("crop box is ${Gallery.fmt(ratio.toDouble())}:1 on the preview, expected 1:1")
            }
            check("Save writes a square copy") {
                if (editor().state.value.document.current.geometry.aspectPreset != AspectPreset.SQUARE) error("no square crop to save")
                val before = editor().savedCopy.value
                click(By.text("Save"))
                waitFor("copy saved", 240_000) {
                    val s = editor().state.value
                    !s.saving && (s.message?.startsWith("Saved a copy") == true || editor().savedCopy.value != before)
                }
                val copy = editor().savedCopy.value ?: error("no saved copy; editor says '${editor().state.value.message}'")
                if (copy == before || copy == photo) error("savedCopy did not change ($copy)")
                val (w, h) = bounds(copy)
                shot("saved")
                note("- Saved copy $copy: ${w}×$h")
                if (w <= 0 || h <= 0) error("saved copy does not decode")
                if (abs(w - h) > 2) error("saved copy is ${w}×$h, expected square (±2 px)")
            }
        } finally {
            finish()
        }
    }

    // ---------------------------------------------------------------- 7: sounds toggle

    @Test
    fun soundsToggle() {
        begin("sounds", "Top-bar speaker flips shutter and recording sounds together")
        var original: Pair<Boolean, Boolean>? = null
        try {
            launchCamera()
            check("Speaker toggles both sounds") {
                val a = camera().uiState.value.assistant
                original = a.shutterSound to a.recordingSounds
                // The quick bar scrolls when its icons do not fit; the speaker is its last icon.
                var sound = device.wait(Until.findObject(By.res("sounds")), 5_000)
                if (sound == null) {
                    if (!device.hasObject(By.res("quick_bar"))) device.findObject(By.res("quick_unfold"))?.click()
                    repeat(4) {
                        if (sound == null) {
                            // The bar's own place, read fresh each time: its icons' nodes can go stale (R-078).
                            runCatching { device.wait(Until.findObject(By.res("quick_bar")), 3_000)?.visibleBounds }.getOrNull()?.let { r ->
                                device.swipe(r.right - r.width() / 6, r.centerY(), r.left + r.width() / 6, r.centerY(), 25)
                            }
                            sound = device.wait(Until.findObject(By.res("sounds")), 1_500)
                        }
                    }
                    if (sound != null) note("- The speaker was past the end of the quick bar; scrolled the bar to reach it")
                }
                // UiAutomator can keep handing back stale copies of the quick bar's icons while the app
                // answers for them every time (LiveAccessibilityTreeTest, R-078). Then the speaker's
                // place is read from the app itself and tapped there, as a finger would.
                val inApp = if (sound == null) tagOnScreen("sounds")?.takeIf { p -> tagOnScreen("quick_bar")?.contains(p.x, p.y) == true } else null
                if (inApp != null) note("- UiAutomator's copy of the bar was stale; tapped the speaker at its place read from the app")
                if (sound == null && inApp == null) error(
                    "no 'sounds' button on the top bar (quick bar ${if (device.hasObject(By.res("quick_bar"))) "shown" else "not shown"}, " +
                        "facing ${camera().uiState.value.facing}, mode ${camera().uiState.value.mode}, preset ${camera().uiState.value.selectedPresetId}; " +
                        "bar shows: ${runCatching { device.findObject(By.res("quick_bar"))?.findObjects(By.descStartsWith(""))?.mapNotNull { it.contentDescription } }.exceptionOrNull() ?: "read"})",
                )
                val desc = runCatching { sound?.contentDescription }.getOrNull() ?: "read from the app"
                note("- Before: shutter ${a.shutterSound}, recording ${a.recordingSounds}, button '$desc'")
                if (camera().systemPlaysShutterSound()) {
                    note("- NOT TESTED: this device plays the shutter sound by law; the button only explains why")
                    return@check
                }
                val anyOn = a.shutterSound || a.recordingSounds
                val tapSpeaker = {
                    val at = tagOnScreen("sounds")?.takeIf { p -> tagOnScreen("quick_bar")?.contains(p.x, p.y) == true }
                    if (at != null) device.click(at.x, at.y) else click(By.res("sounds"))
                }
                if (inApp != null) tapSpeaker() else runCatching { sound!!.click() }.getOrElse { tapSpeaker() }
                waitFor("both sounds ${!anyOn}", 5_000) {
                    val s = camera().uiState.value.assistant
                    s.shutterSound == !anyOn && s.recordingSounds == !anyOn
                }
                shot("sounds-${if (anyOn) "off" else "on"}")
                // The IconButton node (tagged) and its icon (labelled) can be separate nodes to
                // UiAutomator: look the label up on its own.
                val want = if (anyOn) "Camera sounds off" else "Camera sounds on"
                if (device.wait(Until.findObject(By.descStartsWith(want)), 3_000) == null) {
                    val other = device.findObject(By.descStartsWith("Camera sounds"))?.contentDescription
                    error("button label after the tap is '${other ?: "not found"}', expected '$want…'")
                }
                tapSpeaker()
                waitFor("both sounds $anyOn", 5_000) {
                    val s = camera().uiState.value.assistant
                    s.shutterSound == anyOn && s.recordingSounds == anyOn
                }
                note("- Tap 1 → both ${!anyOn}; tap 2 → both $anyOn")
            }
        } finally {
            original?.let { (shutter, rec) ->
                runCatching {
                    val vm = camera()
                    onMain { vm.updateAssistant { it.copy(shutterSound = shutter, recordingSounds = rec) } }
                    pause(800)
                }
            }
            finish()
        }
    }

    // ---------------------------------------------------------------- helpers: gallery and looks

    /** From anywhere: back to the camera, then the thumbnail, so the viewer opens on [uri]. */
    private fun openViewerOn(uri: Uri) {
        backToCamera()
        if (camera().uiState.value.lastCapture != uri) error("last capture is ${camera().uiState.value.lastCapture}, not $uri")
        click(By.res("thumbnail"))
        device.wait(Until.findObject(By.desc("Looks")), 15_000) ?: error("viewer did not open from the thumbnail")
        pause(800)
    }

    private fun lookFromDescription(): Look? {
        val d = device.findObject(By.descStartsWith("Photo with "))?.contentDescription ?: return null
        val label = d.removePrefix("Photo with ").substringBefore(". Swipe")
        return LooksSwipeMath.looks.firstOrNull { it.label == label }
    }

    /** A slow drag over 60 % of the photo: past the 30 % commit point without a fling. */
    private fun swipeLook(left: Boolean) {
        val area = device.findObject(By.descStartsWith("Photo with ")) ?: error("looks photo not on screen")
        val b = area.visibleBounds
        val y = b.centerY()
        val from = b.left + (b.width() * if (left) 0.8f else 0.2f).toInt()
        val to = b.left + (b.width() * if (left) 0.2f else 0.8f).toInt()
        device.swipe(from, y, to, y, 40)
        pause(1200)
    }

    private fun percentShown(): Int? =
        device.findObject(By.text(Pattern.compile("\\d+ %")))?.text?.substringBefore(' ')?.toIntOrNull()

    /** The photo's IS_FAVORITE flag in MediaStore. */
    private fun isFavourite(uri: Uri): Boolean =
        Gallery.target.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.IS_FAVORITE), null, null, null)?.use { c ->
            c.moveToFirst() && c.getInt(0) == 1
        } ?: false

    /**
     * True when [uri] is in MediaStore and not in the trash. A query on one item's address also
     * returns trashed rows, so the IS_TRASHED flag is read rather than the row count.
     */
    private fun inMediaStore(uri: Uri): Boolean {
        val args = android.os.Bundle().apply { putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE) }
        return Gallery.target.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.IS_TRASHED), args, null)?.use { c ->
            c.moveToFirst() && c.getInt(0) == 0
        } ?: false
    }

    /** Size in bytes and DATE_MODIFIED of [uri]. */
    private fun fileInfo(uri: Uri): Pair<Long, Long>? =
        Gallery.target.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_MODIFIED), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getLong(0) to c.getLong(1) else null
        }

    private fun bounds(uri: Uri): Pair<Int, Int> {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        Gallery.target.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
        return o.outWidth to o.outHeight
    }

    private fun presetCamImages(): List<Uri> {
        val out = mutableListOf<Uri>()
        Gallery.target.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
            arrayOf("Pictures/PresetCam%"),
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { c ->
            while (c.moveToNext()) out += ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
        }
        return out
    }

    // ---------------------------------------------------------------- helpers: presets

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

    private fun openBrowser() {
        if (device.findObject(By.res("preset_search")) != null) return
        showPresetStrip()
        (device.wait(Until.findObject(By.res("presets_all")), 5_000) ?: error("no 'All' chip on the strip")).click()
        device.wait(Until.findObject(By.res("preset_search")), 5_000) ?: error("preset browser did not open")
        pause(600)
    }

    private fun searchFor(text: String) {
        val search = device.wait(Until.findObject(By.res("preset_search")), 5_000) ?: error("no search field")
        search.click()
        search.text = text
        pause(800)
    }

    private fun closeBrowser() {
        if (device.findObject(By.res("preset_search")) != null) {
            device.pressBack()
            pause(400)
            if (device.findObject(By.res("preset_search")) != null) device.pressBack()
            device.wait(Until.gone(By.res("preset_search")), 3_000)
        }
    }

    /** Preset ids of the cards on screen, top first. */
    /** Card ids top to bottom; read again when the list was still settling (stale nodes). */
    private fun visibleCards(): List<String> {
        repeat(5) {
            try {
                return device.findObjects(By.res(Pattern.compile("(.*:id/)?preset_card_.*")))
                    .map { it.visibleBounds.top to it.resourceName }
                    .sortedBy { it.first }
                    .mapNotNull { it.second?.substringAfter("preset_card_") }
            } catch (e: StaleObjectException) {
                pause(500)
            }
        }
        error("the preset list kept changing while it was read")
    }

    /** The browser's tab for [label] (clickable; the group headers are not), swiping the tab row if needed. */
    private fun findGroupChip(label: String): UiObject2? {
        // A FilterChip's text sits in a child node and the clickable parent carries none, so the
        // tab is told from the group headers by its row: the same height as the "Essentials" tab
        // (the first tab; "All" now reads "All 51" and the strip behind the sheet has one too).
        // The row's height and position are read once: the tab scrolls away with the first swipe.
        val all = device.findObject(By.text("Essentials")) ?: return null
        val y = all.visibleBounds.centerY()
        val tolerance = all.visibleBounds.height()
        fun find(): UiObject2? = device.findObjects(By.text(label)).firstOrNull { o ->
            runCatching { kotlin.math.abs(o.visibleBounds.centerY() - y) < tolerance }.getOrDefault(false)
        }
        find()?.let { return it }
        // Short, slow drags (no fling), so no tab is skipped; then back the other way.
        val w = device.displayWidth
        for (forward in listOf(true, false)) repeat(10) {
            if (forward) device.swipe((w * 0.7).toInt(), y, (w * 0.35).toInt(), y, 80)
            else device.swipe((w * 0.35).toInt(), y, (w * 0.7).toInt(), y, 80)
            pause(500)
            find()?.let { return it }
        }
        return null
    }

    private fun preset(id: String): CameraPreset =
        camera().uiState.value.presets.firstOrNull { it.id == id } ?: DefaultPresets.ALL.first { it.id == id }

    // ---------------------------------------------------------------- helpers: import

    private fun cube(title: String): String = buildString {
        appendLine("TITLE \"$title\"")
        appendLine("DOMAIN_MIN 0 0 0")
        appendLine("DOMAIN_MAX 1 1 1")
        appendLine("LUT_3D_SIZE 2")
        appendLine("0.10 0.05 0.00")
        appendLine("1.00 0.05 0.00")
        appendLine("0.10 1.00 0.00")
        appendLine("1.00 1.00 0.00")
        appendLine("0.10 0.05 0.85")
        appendLine("1.00 0.05 0.85")
        appendLine("0.10 1.00 0.85")
        appendLine("1.00 1.00 0.85")
    }

    private fun xmp(name: String, stamp: Long): String {
        val uuid = "%032d".format(stamp)
        return """
            <x:xmpmeta xmlns:x="adobe:ns:meta/">
             <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
              <rdf:Description rdf:about="" xmlns:crs="http://ns.adobe.com/camera-raw-settings/1.0/"
               crs:PresetType="Normal"
               crs:UUID="$uuid"
               crs:Exposure2012="+0.20"
               crs:Contrast2012="+35"
               crs:Vibrance="+30">
               <crs:Name>
                <rdf:Alt>
                 <rdf:li xml:lang="x-default">$name</rdf:li>
                </rdf:Alt>
               </crs:Name>
              </rdf:Description>
             </rdf:RDF>
            </x:xmpmeta>
        """.trimIndent()
    }

    /** Writes [text] to Download/PresetCamUiTest as the app (so the app owns and can read it). */
    private fun download(name: String, text: String): Uri {
        val resolver = Gallery.target.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/PresetCamUiTest")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("MediaStore refused $name")
        resolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } ?: error("cannot write $name")
        resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        return uri
    }

    // ---------------------------------------------------------------- shared plumbing

    private fun begin(name: String, title: String) {
        section = "new-features-$name"
        Gallery.note(section, "# $title (emulator, Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})\n")
        Gallery.note(section, "| Check | Verdict | Detail |")
        Gallery.note(section, "|---|---|---|")
    }

    private fun finish() {
        Gallery.note(section, "\n${failures.size} check(s) failed.")
        failures.forEach { Gallery.note(section, "- $it") }
        runCatching { scenario?.close() }
        scenario = null
        assertTrue("Checks failed: ${failures.joinToString("; ")}", failures.isEmpty())
    }

    /** One independent check: a PASS or FAIL row, and the test carries on either way. */
    private fun check(name: String, block: () -> Unit) {
        try {
            dismissSystemDialogs()
            block()
            Gallery.note(section, "| $name | PASS | - |")
        } catch (e: Throwable) {
            val why = "${e.javaClass.simpleName}: ${e.message}".replace("|", "/").replace("\n", " ")
            failures += "$name: $why"
            Gallery.note(section, "| $name | FAIL | $why |")
            runCatching { shot("FAIL-${name.lowercase().replace(Regex("[^a-z0-9]+"), "-").take(40)}") }
        }
    }

    private fun note(line: String) = Gallery.note(section, line)

    private fun launchCamera() {
        runCatching { scenario?.close() }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("camera ready", 45_000) { camera().uiState.value.cameraReady }
        pause(2500)
    }

    private fun capture(): Uri {
        backToCamera()
        val before = camera().uiState.value.lastCapture
        click(By.desc(Pattern.compile("Take photo.*")))
        waitFor("photo saved", 120_000) { camera().uiState.value.lastCapture != before && !camera().uiState.value.busy }
        val uri = requireNotNull(camera().uiState.value.lastCapture)
        device.wait(Until.findObject(By.res("thumbnail")), 15_000) ?: error("thumbnail 'Gallery, last capture' not shown after the photo")
        pause(1000)
        note("- Photo: $uri")
        return uri
    }

    private fun onCamera(): Boolean = device.hasObject(By.desc(Pattern.compile("Take photo.*|Start recording.*|Stop recording.*")))

    private fun backToCamera() {
        repeat(6) {
            if (onCamera()) return
            if (device.currentPackageName != pkg) {
                launchCamera()
                return
            }
            device.pressBack()
            pause(1200)
        }
        if (!onCamera()) error("could not get back to the camera")
    }

    private fun yesNo(b: Boolean) = if (b) "yes" else "no"

    private fun visibleText(): String =
        runCatching { device.findObjects(By.textContains("")).joinToString("|") { it.text ?: "" } }.getOrDefault("")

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

    /**
     * Where the node tagged [tag] sits on screen, read from the app's own semantics tree (the place a
     * finger would tap), or null when it is not on screen: its centre for a point, its bounds for [contains].
     */
    private fun tagOnScreen(tag: String): android.graphics.Rect? {
        var found: android.graphics.Rect? = null
        requireNotNull(scenario) { "App not launched" }.onActivity { activity ->
            fun search(v: android.view.View): androidx.compose.ui.platform.ViewRootForTest? {
                if (v is androidx.compose.ui.platform.ViewRootForTest) return v
                if (v is android.view.ViewGroup) for (i in 0 until v.childCount) search(v.getChildAt(i))?.let { return it }
                return null
            }
            val root = search(activity.window.decorView) ?: return@onActivity
            val origin = IntArray(2).also { (root as android.view.View).getLocationOnScreen(it) }
            fun walk(n: androidx.compose.ui.semantics.SemanticsNode) {
                if (found != null) return
                if (n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag) == tag && !n.boundsInRoot.isEmpty) {
                    val b = n.boundsInRoot
                    found = android.graphics.Rect(b.left.toInt() + origin[0], b.top.toInt() + origin[1], b.right.toInt() + origin[0], b.bottom.toInt() + origin[1])
                    return
                }
                n.children.forEach(::walk)
            }
            walk(root.semanticsOwner.unmergedRootSemanticsNode)
        }
        return found
    }

    private val android.graphics.Rect.x get() = centerX()
    private val android.graphics.Rect.y get() = centerY()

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

    /** Same key and factory as MainActivity's `by viewModels { GalleryViewModel.factory(...) }`. */
    private fun gallery(): GalleryViewModel {
        var vm: GalleryViewModel? = null
        requireNotNull(scenario) { "App not launched" }.onActivity { activity ->
            val app = activity.application as PresetCamApp
            vm = ViewModelProvider(activity, GalleryViewModel.factory(activity.applicationContext, app.container.diagnostics))[GalleryViewModel::class.java]
        }
        return requireNotNull(vm)
    }

    /** ImportScreen's `viewModel(factory = ImportViewModel.factory(...))`, scoped to the activity under the default key. */
    private fun importer(): ImportViewModel {
        var vm: ImportViewModel? = null
        requireNotNull(scenario) { "App not launched" }.onActivity { activity ->
            vm = ViewModelProvider(activity, ImportViewModel.factory(activity))[ImportViewModel::class.java]
        }
        return requireNotNull(vm)
    }
}
