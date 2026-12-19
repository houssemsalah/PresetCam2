package com.presetcam.uitest

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import android.net.Uri
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.presetcam.ai.DeviceProfiler
import com.presetcam.ai.ModelStore
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.FilterSettings
import com.presetcam.domain.FilterSupport
import com.presetcam.domain.GradeParams
import com.presetcam.domain.Look
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.processing.DevelopEngine
import com.presetcam.domain.edit.BrushPoint
import com.presetcam.domain.edit.EditorTab
import com.presetcam.domain.edit.Frame
import com.presetcam.domain.edit.Stroke
import com.presetcam.domain.edit.ToolKind
import com.presetcam.domain.edit.ToolMode
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.domain.retouch.RetouchSettings
import com.presetcam.domain.retouch.RetouchStyle
import com.presetcam.processing.PhotoEditor
import com.presetcam.processing.PhotoFilter
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs PresetCam's real image processing on sample photos (faces and scenes) and saves what it
 * produced, so the output can be looked at: every look, Retouch Studio's styles and every photo
 * editor tool, each next to the original. Also measures whether a face tool changed the face
 * and left the rest of the photo alone, and writes that to summary.md.
 *
 * Nothing here judges a real sensor's photo: the inputs are bundled JPEG/PNG samples.
 */
@RunWith(AndroidJUnit4::class)
class ProcessingGalleryTest {
    private val context = Gallery.target
    private val diagnostics = DiagnosticsLog(context)

    @Test
    fun looksOnSamplePhotos() = runBlocking {
        val section = "looks"
        Gallery.note(section, "# Looks applied after capture (PhotoFilter, GPU)\n")
        val filter = PhotoFilter(context, diagnostics)
        Gallery.samples().forEach { sample ->
            val source = Gallery.fit(sample.bitmap, LOOK_SIDE)
            val tiles = mutableListOf("Original" to source)
            val flat = mutableListOf<String>()
            Look.entries.filter { it != Look.NONE }.forEach { look ->
                val grade = GradeParams.combine(look, FilterSettings(), protectSkin = true)
                val file = jpeg(source, "look-${sample.name}-${look.name}")
                val started = SystemClock.elapsedRealtime()
                val result = filter.apply(Uri.fromFile(file), grade)
                val ms = SystemClock.elapsedRealtime() - started
                val out = BitmapFactory.decodeFile(file.path)
                if (out == null) {
                    Gallery.note(section, "- FAIL ${sample.name} / ${look.label}: output could not be decoded ($result)")
                    return@forEach
                }
                val (_, change) = Gallery.diff(source, out, null)
                if (change < MIN_LOOK_CHANGE) flat += look.label
                tiles += "${look.label} ${ms}ms" to out
            }
            Gallery.save(section, sample.name, Gallery.grid(tiles, columns = 4, tile = 420), quality = 88)
            Gallery.note(
                section,
                "- ${sample.name}: ${tiles.size - 1} looks rendered" +
                    if (flat.isEmpty()) "" else ". FAIL looks that changed almost nothing: ${flat.joinToString()}",
            )
        }
    }

    /** Every built-in preset's after-capture processing (look, filter, Retouch Studio) on the same photos. */
    @Test
    fun presetsOnSamplePhotos() = runBlocking {
        val section = "presets"
        Gallery.note(section, "# Built-in presets on fixed photos (look + filter + Retouch Studio, as after capture)\n")
        Gallery.note(section, "Camera controls (exposure, focus, lens, night, HDR) need a real sensor; presets that only set those show the photo unchanged here.\n")
        val filter = PhotoFilter(context, diagnostics)
        val editor = editor()
        val all = Gallery.samples()
        val portrait = all.firstOrNull { editor.findFaces(Gallery.fit(it.bitmap, PRESET_SIDE)).isNotEmpty() }
        val scene = all.firstOrNull { it != portrait }
        editor.close()
        val cameraOnly = linkedSetOf<String>()
        listOfNotNull(portrait, scene).forEach { sample ->
            val source = Gallery.fit(sample.bitmap, PRESET_SIDE)
            val tiles = mutableListOf("Original" to source)
            val groups = linkedMapOf<String, MutableList<String>>()
            DefaultPresets.ALL.forEach { preset ->
                val grade = FilterSupport.grade(preset, protectSkin = true)
                val retouch = preset.retouch
                if (grade.isIdentity && retouch.isNoOp) {
                    cameraOnly += preset.name
                    return@forEach
                }
                val key = "${preset.look.name}|${preset.filter}|${if (retouch.isNoOp) "-" else retouch.toString()}"
                groups.getOrPut(key) { mutableListOf() } += preset.name
                val file = jpeg(source, "preset-${sample.name}-${preset.id}")
                val input = BitmapFactory.decodeFile(file.path) ?: return@forEach
                val started = SystemClock.elapsedRealtime()
                val result = filter.apply(Uri.fromFile(file), grade.takeIf { !it.isIdentity }, retouch.takeIf { !it.isNoOp })
                val ms = SystemClock.elapsedRealtime() - started
                val out = BitmapFactory.decodeFile(file.path)
                if (out == null) {
                    Gallery.note(section, "- FAIL ${sample.name} / ${preset.name}: output could not be decoded ($result)")
                    input.recycle()
                    return@forEach
                }
                // Compare with the in-memory source, as the looks test does: the decoded copy gave near-zero numbers
                // although the tiles show clear changes.
                val (_, change) = Gallery.diff(source, out, null)
                input.recycle()
                val flat = if (change < MIN_LOOK_CHANGE) " FAIL barely changed" else ""
                Gallery.note(
                    section,
                    "- ${sample.name} / ${preset.name}: look ${preset.look.label}, retouch ${if (retouch.isNoOp) "off" else "on"}, change ${Gallery.fmt(change)}, ${ms} ms$flat",
                )
                tiles += preset.name to out
            }
            Gallery.save(section, sample.name, Gallery.grid(tiles, columns = 5, tile = 360), quality = 88)
            groups.values.filter { it.size > 1 }.forEach {
                Gallery.note(section, "- ${sample.name}: same processing in ${it.joinToString()}")
            }
        }
        Gallery.note(section, "\nCamera-only presets (nothing to show here): ${cameraOnly.joinToString().ifEmpty { "none" }}")
        assertTrue("No sample photo for presets", portrait != null || scene != null)
    }

    @Test
    fun retouchStudioStyles() = runBlocking {
        val section = "retouch-studio"
        Gallery.note(section, "# Retouch Studio (Beauty mode), applied after capture\n")
        Gallery.note(section, "Change = mean RGB difference 0..255 inside the face box / outside it, against the JPEG that went in. Saving a JPEG again adds about 0.5 to 1 everywhere.\n")
        val filter = PhotoFilter(context, diagnostics)
        val editor = editor()
        var anyFace = false
        Gallery.samples().forEach { sample ->
            val faces = editor.findFaces(sample.bitmap)
            if (faces.isEmpty()) {
                Gallery.note(section, "- ${sample.name}: no face found, skipped")
                return@forEach
            }
            anyFace = true
            val box = faces.first().box()
            val full = mutableListOf("Original" to sample.bitmap)
            val crops = mutableListOf("Original" to Gallery.crop(sample.bitmap, box))
            listOf(RetouchStyle.NATURAL, RetouchStyle.SOFT, RetouchStyle.GLAM).forEach { style ->
                val file = jpeg(sample.bitmap, "retouch-${sample.name}-${style.name}")
                // Compare with the JPEG as it went in, so JPEG noise from the sample isn't counted.
                val input = BitmapFactory.decodeFile(file.path) ?: return@forEach
                val result = filter.apply(Uri.fromFile(file), null, RetouchSettings.of(style))
                val out = BitmapFactory.decodeFile(file.path) ?: return@forEach
                val (inside, outside) = Gallery.diff(input, out, box)
                input.recycle()
                val verdict = when {
                    inside < MIN_FACE_CHANGE -> "FAIL face barely changed"
                    outside > MAX_OUTSIDE_CHANGE -> "FAIL changed outside the face"
                    else -> "ok"
                }
                Gallery.note(section, "- ${sample.name} / ${style.label}: change ${Gallery.fmt(inside)} / ${Gallery.fmt(outside)} ($verdict). $result")
                full += style.label to out
                crops += style.label to Gallery.crop(out, box)
            }
            Gallery.save(section, "${sample.name}-full", Gallery.row(full))
            Gallery.save(section, "${sample.name}-face", Gallery.row(crops, height = 640), quality = 95)
        }
        editor.close()
        assertTrue("No sample photo had a face ML Kit could find", anyFace)
    }

    @Test
    fun photoEditorTools() = runBlocking {
        val section = "editor-tools"
        Gallery.note(section, "# Photo editor Portrait tab (Settings > Editing > Photo editor)\n")
        Gallery.note(section, "Change = mean RGB difference 0..255 inside the face box / outside it. Reshape tools are measured against a face box grown by 40%.\n")
        val editor = editor()
        val portrait = EditTool.entries.filter { it.tab == EditorTab.PORTRAIT }
        Gallery.samples().forEach { sample ->
            val faces = editor.findFaces(sample.bitmap)
            Gallery.note(section, "\n## ${sample.name}: ${faces.size} face(s), contours on first: ${faces.firstOrNull()?.contours != null}\n")
            if (faces.isEmpty()) return@forEach
            val box = faces.first().box()
            val crops = mutableListOf("Original" to Gallery.crop(sample.bitmap, box))
            portrait.forEach { tool ->
                listOf(tool.defaultIntensity, EditStep.MAX).forEach { intensity ->
                    val result = editor.render(sample.bitmap, Frame.IDENTITY, faces, listOf(EditStep(tool, intensity)), emptyMap(), checkIdentity = false)
                    val report = result.reports.single()
                    val measured = if (tool.kind == ToolKind.RESHAPE) grow(box, 0.4f, sample.bitmap) else box
                    val (inside, outside) = Gallery.diff(sample.bitmap, result.bitmap, measured)
                    val verdict = when {
                        !report.applied -> "FAIL not applied: ${report.note}"
                        inside < MIN_TOOL_CHANGE -> "FAIL face barely changed"
                        outside > MAX_OUTSIDE_CHANGE -> "FAIL changed outside the face"
                        else -> "ok"
                    }
                    Gallery.note(section, "- ${tool.label} $intensity: change ${Gallery.fmt(inside)} / ${Gallery.fmt(outside)} ($verdict)")
                    if (intensity == EditStep.MAX) {
                        Gallery.save(
                            section,
                            "${sample.name}-${tool.name.lowercase()}",
                            Gallery.row(listOf("Before" to Gallery.crop(sample.bitmap, box), "${tool.label} 100" to Gallery.crop(result.bitmap, box)), height = 640),
                            quality = 95,
                        )
                        crops += "${tool.label} 100" to Gallery.crop(result.bitmap, box)
                    }
                    result.bitmap.recycle()
                }
            }
            Gallery.save(section, "${sample.name}-all-tools", Gallery.grid(crops, columns = 4, tile = 400), quality = 92)
            // Every portrait tool at its default strength, stacked, as a user would try them.
            val stack = portrait.map { EditStep.of(it) }
            val stacked = editor.render(sample.bitmap, Frame.IDENTITY, faces, stack, emptyMap(), checkIdentity = false)
            val (inside, outside) = Gallery.diff(sample.bitmap, stacked.bitmap, grow(box, 0.4f, sample.bitmap))
            Gallery.note(section, "- All Portrait tools at default: change ${Gallery.fmt(inside)} / ${Gallery.fmt(outside)}; skipped: " +
                stacked.reports.filter { !it.applied }.joinToString { "${it.tool} (${it.note})" }.ifEmpty { "none" })
            Gallery.save(section, "${sample.name}-stack", Gallery.row(listOf("Before" to sample.bitmap, "All Portrait tools, default" to stacked.bitmap)))
            Gallery.save(
                section,
                "${sample.name}-stack-face",
                Gallery.row(listOf("Before" to Gallery.crop(sample.bitmap, box), "All Portrait tools, default" to Gallery.crop(stacked.bitmap, box)), height = 640),
                quality = 95,
            )
            stacked.bitmap.recycle()
            manualBrush(editor, section, sample, faces, box)
        }
        editor.close()
    }

    /** Manual mode: paint one cheek, erase half of it, and check nothing changes outside the paint. */
    private suspend fun manualBrush(editor: PhotoEditor, section: String, sample: Gallery.Sample, faces: List<FaceLandmarks>, box: RectF) {
        val w = box.width()
        val cy = box.top + box.height() * 0.62f
        val radius = w * 0.09f
        val line = (0..12).map { BrushPoint(box.left + w * (0.18f + 0.025f * it), cy) }
        val paint = Stroke(line, radius)
        val paintRect = RectF(line.first().x - radius, cy - radius, line.last().x + radius, cy + radius)
        val half = Stroke(line.takeLast(7), radius * 1.2f, erase = true)
        Gallery.note(section, "\n### Manual brush on ${sample.name} (one cheek, then half erased)\n")
        val rows = mutableListOf("Before" to Gallery.crop(sample.bitmap, box))
        listOf(EditTool.SKIN_SMOOTH, EditTool.FACE_LIGHT, EditTool.SLIM).forEach { tool ->
            listOf(listOf(paint), listOf(paint, half)).forEachIndexed { i, strokes ->
                val step = EditStep(tool, EditStep.MAX, mode = ToolMode.MANUAL, strokes = strokes)
                val result = editor.render(sample.bitmap, Frame.IDENTITY, faces, listOf(step), emptyMap(), checkIdentity = false)
                val report = result.reports.single()
                val allowed = if (tool.kind == ToolKind.RESHAPE) grow(paintRect, 0.8f, sample.bitmap) else grow(paintRect, 0.15f, sample.bitmap)
                val (inside, outside) = Gallery.diff(sample.bitmap, result.bitmap, allowed)
                val verdict = when {
                    !report.applied -> "FAIL not applied: ${report.note}"
                    inside < MIN_TOOL_CHANGE -> "FAIL painted area barely changed"
                    outside > MAX_PAINT_OUTSIDE -> "FAIL changed outside the paint"
                    else -> "ok"
                }
                val label = if (i == 0) "painted" else "half erased"
                Gallery.note(section, "- ${tool.label} manual, $label: change ${Gallery.fmt(inside)} / ${Gallery.fmt(outside)} ($verdict)")
                rows += "${tool.label} $label" to Gallery.crop(result.bitmap, box)
                result.bitmap.recycle()
            }
        }
        Gallery.save(section, "${sample.name}-manual-brush", Gallery.grid(rows, columns = 3, tile = 420), quality = 92)
    }

    @Test
    fun adjustTools() = runBlocking {
        val section = "adjust-tools"
        val engine = DevelopEngine(null).also { it.start() }
        Gallery.note(section, "# Photo editor Light, Colour, Effects and Detail sliders (0.13 develop engine), whole photo\n")
        Gallery.note(section, "Engine: ${engine.mode}. Change = mean RGB difference 0..255 over the whole photo, at a quarter, half and full travel each way. Even = the change at half travel is 35..65 % of the change at full travel.\n")
        Gallery.samples().forEach { sample ->
            val small = Gallery.fit(sample.bitmap, LOOK_SIDE)
            val analysis = engine.analyse(small)
            Gallery.note(section, "\n## ${sample.name}\n")
            val tiles = mutableListOf("Original" to small)
            DevelopParam.entries.filter { it.parent == null }.forEach { p ->
                val ends = if (p.bipolar) listOf(p.min, p.max) else listOf(p.max)
                ends.forEach { end ->
                    val changes = listOf(0.25f, 0.5f, 1f).map { f ->
                        val v = p.default + (end - p.default) * f
                        val out = engine.develop(small, DevelopSettings.DEFAULT.with(p, v), analysis, small.width, small.height)
                        val (_, change) = Gallery.diff(small, out, null)
                        if (f == 1f) tiles += "${p.label} ${p.format(end)}" to out else out.recycle()
                        change
                    }
                    val full = changes[2]
                    val ratio = if (full > 0.0) changes[1] / full else 0.0
                    val verdict = when {
                        full < MIN_ADJUST_CHANGE -> "FAIL barely changed"
                        ratio < 0.35 || ratio > 0.65 -> "uneven: half travel gives ${(ratio * 100).roundToInt()} % of the full change"
                        else -> "ok"
                    }
                    Gallery.note(section, "- ${p.group.label} / ${p.label} ${p.format(end)}: change ${changes.joinToString(" / ") { Gallery.fmt(it) }} ($verdict)")
                }
            }
            Gallery.save(section, "${sample.name}-adjust", Gallery.grid(tiles, columns = 6, tile = 320), quality = 90)
            tiles.drop(1).forEach { it.second.recycle() }
        }
        engine.close()
    }

    private fun grow(r: RectF, by: Float, bitmap: Bitmap): RectF {
        val dx = r.width() * by / 2f
        val dy = r.height() * by / 2f
        return RectF(
            (r.left - dx).coerceAtLeast(0f),
            (r.top - dy).coerceAtLeast(0f),
            (r.right + dx).coerceAtMost(bitmap.width.toFloat()),
            (r.bottom + dy).coerceAtMost(bitmap.height.toFloat()),
        )
    }

    private fun editor(): PhotoEditor {
        val store = ModelStore(context, diagnostics)
        return PhotoEditor(context, store, DeviceProfiler(context), diagnostics)
    }

    private fun jpeg(bitmap: Bitmap, name: String): File {
        val dir = File(context.cacheDir, "gallery-work").apply { mkdirs() }
        val file = File(dir, "$name.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        return file
    }

    private fun FaceLandmarks.box(): RectF = RectF(bounds.left, bounds.top, bounds.right, bounds.bottom)

    private companion object {
        const val LOOK_SIDE = 1600
        const val PRESET_SIDE = 1200
        const val JPEG_QUALITY = 95
        const val MIN_LOOK_CHANGE = 1.0
        const val MIN_FACE_CHANGE = 0.5
        const val MIN_TOOL_CHANGE = 0.15
        const val MAX_OUTSIDE_CHANGE = 1.0
        const val MAX_PAINT_OUTSIDE = 0.6
        const val MIN_ADJUST_CHANGE = 1.0
    }
}
