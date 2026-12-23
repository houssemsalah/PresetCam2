package com.presetcam.uitest

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.presetcam.ai.DeviceProfiler
import com.presetcam.ai.ModelStore
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.ai.AcceptedModel
import com.presetcam.domain.ai.ModelTask
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.Frame
import com.presetcam.processing.PhotoEditor
import com.presetcam.processing.DevelopEngine
import com.presetcam.domain.develop.DevelopFrame
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Checks the 0.13 editor at a professional bar, with the engine the app uses:
 * extreme tone and colour (clipping, halos, flat colour) at 100 % crops, whether the preview,
 * the zoomed detail and the saved photo agree, and the AI models downloaded and run.
 */
@RunWith(AndroidJUnit4::class)
class EditorQualityTest {
    private val context = Gallery.target
    private val diagnostics = DiagnosticsLog(context)
    private val store = ModelStore(context, diagnostics)

    private fun editor() = PhotoEditor(context, store, DeviceProfiler(context), diagnostics)

    @Test
    fun extremeToneAndColour() = runBlocking {
        val section = "extreme-adjust"
        val engine = DevelopEngine(diagnostics).also { it.start() }
        Gallery.note(section, "# Every Light, Colour, Effects and Detail slider at its ends, 100 % crops at the photo's strongest edge\n")
        Gallery.note(section, "Develop engine on the emulator: ${engine.mode}. Clipped = share of pixels with a channel at 0 or 255, before -> after. A big jump means flat, blown or crushed areas.\n")
        val cases = DevelopParam.entries.filter { it.parent == null }.flatMap { p ->
            if (p.bipolar) listOf(p to p.min, p to p.max) else listOf(p to p.max)
        }
        Gallery.samples().forEach { sample ->
            val photo = Gallery.fit(sample.bitmap, EXTREME_SIDE)
            val window = strongestEdge(photo, 400)
            val before = clipped(photo)
            val analysis = engine.analyse(photo)
            Gallery.note(section, "\n## ${sample.name} (${photo.width}x${photo.height})\n")
            val tiles = mutableListOf("Original" to Gallery.crop(photo, window))
            cases.forEach { (p, v) ->
                val settings = DevelopSettings.DEFAULT.with(p, v)
                val started = SystemClock.elapsedRealtime()
                val out = engine.develop(photo, settings, analysis, photo.width, photo.height)
                val ms = SystemClock.elapsedRealtime() - started
                val after = clipped(out)
                val flat = after - before > FLAT_JUMP
                val name = "${p.label} ${p.format(v)}"
                Gallery.note(section, "- $name: clipped ${pct(before)} -> ${pct(after)}${if (flat) " (FAIL large clipped area)" else ""}, ${ms} ms")
                tiles += name to Gallery.crop(out, window)
                out.recycle()
            }
            Gallery.save(section, "${sample.name}-crops", Gallery.grid(tiles, columns = 6, tile = 400), quality = 95)
        }
        engine.close()
    }

    /** A flipped Ultra HDR photo keeps its gain map, flipped too, so the bright side stays bright. */
    @Test
    fun flippedUltraHdrKeepsItsGainMapInPlace() = runBlocking {
        org.junit.Assume.assumeTrue(android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
        val base = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(120, 120, 120)) }
        val map = Bitmap.createBitmap(200, 100, Bitmap.Config.ALPHA_8)
        android.graphics.Canvas(map).drawRect(0f, 0f, 100f, 100f, android.graphics.Paint().apply { color = Color.BLACK })
        base.gainmap = android.graphics.Gainmap(map).apply { setRatioMax(4f, 4f, 4f); displayRatioForFullHdr = 4f }
        val file = java.io.File(context.cacheDir, "uhdr-sample.jpg")
        file.outputStream().use { base.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        val flip = com.presetcam.domain.geometry.GeometrySettings(flipHorizontal = true)
        val edited = com.presetcam.ui.editor.crop.GeometryBitmap.apply(base.copy(Bitmap.Config.ARGB_8888, true), flip)
        val saved = editor().saveCopy(edited, android.net.Uri.fromFile(file), "PresetCam edits: Crop & rotate", reframe = {
            com.presetcam.ui.editor.crop.GeometryBitmap.apply(it, flip)
        })
        val back = android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(context.contentResolver, saved)) { d, _, _ ->
            d.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val gain = back.gainmap?.gainmapContents
        context.contentResolver.delete(saved, null, null)
        file.delete()
        assertTrue("saved edit has no gain map", gain != null)
        gain!!
        fun level(x: Int): Int {
            val c = gain.getPixel(x, gain.height / 2)
            return if (gain.config == Bitmap.Config.ALPHA_8) Color.alpha(c) else Color.red(c)
        }
        val left = level(gain.width / 8)
        val right = level(gain.width * 7 / 8)
        Gallery.note("colour-space", "- Flipped Ultra HDR: gain map left $left, right $right (bright side was left before the flip)")
        assertTrue("the bright half follows the flip (left $left, right $right)", right > left + 100)
    }

    /** A Display P3 photo is read into the sRGB the develop engine and the saved JPEG use, colours kept. */
    @Test
    fun displayP3PhotoKeepsItsColours() = runBlocking<Unit> {
        // R-052: a Display P3 photo keeps its P3 values while it is edited (labelled sRGB, so
        // getPixels and setPixels leave them alone), including a green sRGB cannot show.
        val p3 = android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.DISPLAY_P3)
        val srgb = android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB)
        val source = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888, false, p3)
        val colour = Color.pack(0.20f, 0.80f, 0.25f, 1f, p3)
        source.eraseColor(colour)
        val file = java.io.File(context.cacheDir, "p3-sample.png")
        file.outputStream().use { source.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = android.net.Uri.fromFile(file)
        val photos = editor()
        val loaded = photos.load(uri)
        val got = loaded.getPixel(32, 32)
        val inSrgb = Color.convert(colour, srgb)
        Gallery.note("colour-space", "- Display P3 (0.20, 0.80, 0.25) opened with values (%d, %d, %d), wide %s; as sRGB it would be (%.3f, %.3f, %.3f)".format(
            Color.red(got), Color.green(got), Color.blue(got), photos.isWideGamut(uri), Color.red(inSrgb), Color.green(inSrgb), Color.blue(inSrgb)))
        assertTrue("labelled ${loaded.colorSpace?.name}", loaded.colorSpace == srgb)
        assertTrue("not marked wide", photos.isWideGamut(uri))
        assertTrue("red ${Color.red(got)}", abs(Color.red(got) - 51) <= 2)
        assertTrue("green ${Color.green(got)}", abs(Color.green(got) - 204) <= 2)
        assertTrue("blue ${Color.blue(got)}", abs(Color.blue(got) - 64) <= 2)
        file.delete()
    }

    @Test
    fun editedDisplayP3PhotoIsSavedAsDisplayP3() = runBlocking<Unit> {
        // R-052: the saved copy carries the P3 profile and the colour sRGB cannot show, after an
        // edit on the GPU path, as Samsung's and Apple's editors keep it.
        val p3 = android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.DISPLAY_P3)
        val source = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888, false, p3)
        source.eraseColor(Color.pack(0.20f, 0.80f, 0.25f, 1f, p3))
        val file = java.io.File(context.cacheDir, "p3-edit.png")
        file.outputStream().use { source.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = android.net.Uri.fromFile(file)
        val photos = editor()
        val loaded = photos.load(uri)
        val gpu = DevelopEngine(diagnostics).also { it.start() }
        val settings = DevelopSettings.DEFAULT.with(DevelopParam.EXPOSURE, 0.3f)
        val edited = gpu.develop(loaded, settings, gpu.analyse(loaded), loaded.width, loaded.height)
        val editedPixel = edited.getPixel(32, 32)
        val saved = photos.saveCopy(edited, uri, "PresetCam edits: Exposure 0.3")
        var savedSpace: android.graphics.ColorSpace? = null
        val back = android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(context.contentResolver, saved)) { d, info, _ ->
            savedSpace = info.colorSpace
            d.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
            d.setTargetColorSpace(p3)
        }
        val px = back.getColor(32, 32)
        Gallery.note("colour-space", "- Edited P3 photo (${gpu.mode}) saved as ${savedSpace?.name}: P3 (%.3f, %.3f, %.3f); edited values (%d, %d, %d)".format(
            px.red(), px.green(), px.blue(), Color.red(editedPixel), Color.green(editedPixel), Color.blue(editedPixel)))
        context.contentResolver.delete(saved, null, null)
        file.delete()
        assertTrue("saved as ${savedSpace?.name}", savedSpace?.isWideGamut == true && savedSpace?.name == p3.name)
        // The saved P3 values are the edited ones (JPEG rounding aside), not an sRGB-clipped copy.
        assertTrue("red ${px.red()}", abs(px.red() * 255f - Color.red(editedPixel)) <= 4f)
        assertTrue("green ${px.green()}", abs(px.green() * 255f - Color.green(editedPixel)) <= 4f)
        assertTrue("blue ${px.blue()}", abs(px.blue() * 255f - Color.blue(editedPixel)) <= 4f)
        assertTrue("edit brightened green ${Color.green(editedPixel)}", Color.green(editedPixel) > 204)
    }

    @Test
    fun hdrBracketSceneMapIsWrittenIntoTheJpeg() {
        // R-010: the map built from the bracket's darker frame is the one Android writes and reads back.
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        val w = 256
        val h = 128
        fun halves(left: Int, right: Int) = com.presetcam.domain.stack.ArgbFrame(w, h, IntArray(w * h) { i ->
            val v = if (i % w < w / 2) left else right
            (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        })
        val fused = halves(102, 204)
        val bracket = listOf(
            com.presetcam.domain.stack.ExposureFusion.Exposure(halves(102, 255), 0f),
            com.presetcam.domain.stack.ExposureFusion.Exposure(halves(51, 153), -2f),
        )
        val map = com.presetcam.domain.hdr.SceneGainMap.forBracket(fused, bracket, 0) ?: error("no scene map")
        val bitmap = Bitmap.createBitmap(fused.pixels, w, h, Bitmap.Config.ARGB_8888)
        com.presetcam.processing.UltraHdr.attach(bitmap, map)
        val bytes = java.io.ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
            out.toByteArray()
        }
        val back = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertTrue("no gain map after encoding", back.hasGainmap())
        val contents = back.gainmap!!.gainmapContents
        fun level(x: Int): Int {
            val c = contents.getPixel(x, contents.height / 2)
            return if (contents.config == Bitmap.Config.ALPHA_8) Color.alpha(c) else Color.red(c)
        }
        val sky = level(contents.width - 4)
        val ground = level(3)
        val expected = (map.values[(map.height / 2) * map.width + map.width - 2].toInt() and 0xFF)
        Gallery.note("gain-map", "- HDR bracket scene map read back: sky $sky (built $expected), ground $ground")
        assertTrue("sky lift $sky, built $expected", kotlin.math.abs(sky - expected) <= 8 && sky > 60)
        assertTrue("ground lift $ground", ground <= 2)
    }

    @Test
    fun previewDetailAndSaveAgree() = runBlocking {
        val section = "preview-vs-save"
        Gallery.note(section, "# Does the saved photo look like the preview and the 100 % zoom?\n")
        Gallery.note(section, "Done the way the 0.13 editor does it: the guides come from the 2048 px preview, the preview is developed on the GPU, the save is developed at full size in 1024 px tiles, the zoom patch is a 100 % region. Mean RGB difference 0..255; above $MAX_MISMATCH reads as a visible mismatch. GPU vs CPU compares the same preview on both engines.\n")
        val gpu = DevelopEngine(diagnostics).also { it.start() }
        val cpu = DevelopEngine(diagnostics)
        Gallery.note(section, "Engines: preview ${gpu.mode}, reference ${cpu.mode}.\n")
        val sample = Gallery.samples().maxByOrNull { it.bitmap.width * it.bitmap.height } ?: error("No sample")
        val photo = sample.bitmap
        val w = photo.width
        val h = photo.height
        val small = Gallery.fit(photo, 2048)
        val analysis = gpu.analyse(small)
        val sets: List<Pair<String, DevelopSettings>> =
            DevelopParam.entries.filter { it.parent == null }.map { p ->
                val v = if (p.bipolar) p.max * 0.7f else p.max * 0.7f
                "${p.label} ${p.format(v)}" to DevelopSettings.DEFAULT.with(p, v)
            } + listOf(
                "Everyday edit" to DevelopSettings.DEFAULT
                    .with(DevelopParam.EXPOSURE, 0.4f).with(DevelopParam.HIGHLIGHTS, -60f).with(DevelopParam.SHADOWS, 45f)
                    .with(DevelopParam.TEMPERATURE, 12f).with(DevelopParam.VIBRANCE, 30f).with(DevelopParam.CLARITY, 20f)
                    .with(DevelopParam.SHARPENING, 50f).with(DevelopParam.VIGNETTE, -25f).with(DevelopParam.GRAIN, 20f),
            )
        val half = min(400, min(w, h) / 3)
        val left = (w / 2 - half).coerceIn(0, w - 2 * half)
        val top = (h / 2 - half).coerceIn(0, h - 2 * half)
        val crop = Bitmap.createBitmap(photo, left, top, 2 * half, 2 * half)
        var mismatches = 0
        sets.forEach { (name, settings) ->
            val preview = gpu.develop(small, settings, analysis, w, h)
            val full = gpu.develop(photo, settings, analysis, w, h, tile = 1024)
            val zoom = gpu.developRegion(crop, left, top, DevelopFrame(1f, w.toFloat(), h.toFloat()), settings, analysis)
            val reference = cpu.develop(small, settings, analysis, w, h)
            val fullSmall = Bitmap.createScaledBitmap(full, preview.width, preview.height, true)
            val (_, previewDiff) = Gallery.diff(fullSmall, preview, null)
            val fullCrop = Bitmap.createBitmap(full, left, top, 2 * half, 2 * half)
            val (zoomDiff, _) = Gallery.diff(fullCrop, zoom, border(fullCrop, 0.12f))
            val (_, engineDiff) = Gallery.diff(preview, reference, null)
            val bad = previewDiff > MAX_MISMATCH || zoomDiff > MAX_MISMATCH || engineDiff > MAX_MISMATCH
            if (bad) {
                mismatches++
                Gallery.save(
                    section,
                    "mismatch-${name.lowercase().replace(Regex("[^a-z0-9]+"), "-")}",
                    Gallery.row(listOf("Saved, 100 %" to fullCrop, "Zoom patch" to zoom, "Preview (GPU)" to Gallery.fit(preview, 900), "Preview (CPU)" to Gallery.fit(reference, 900)), height = 640),
                    quality = 92,
                )
            }
            Gallery.note(section, "- $name: preview ${Gallery.fmt(previewDiff)}, zoom ${Gallery.fmt(zoomDiff)}, GPU vs CPU ${Gallery.fmt(engineDiff)}${if (bad) " (FAIL visible mismatch)" else " (ok)"}")
            listOf(full, preview, zoom, reference, fullSmall, fullCrop).forEach { it.recycle() }
        }
        Gallery.note(section, "\n${sets.size - mismatches} of ${sets.size} edits match.")

        // Portrait tools still run on the older engine; check they keep matching too.
        val editor = editor()
        val faces = editor.findFaces(photo)
        val steps = listOf(EditStep(EditTool.SKIN_SMOOTH, 55), EditStep(EditTool.FACE_LIGHT, 40), EditStep(EditTool.SLIM, 35))
        val k = small.width.toFloat() / w
        val fullP = editor.render(photo, Frame.IDENTITY, faces, steps, emptyMap(), checkIdentity = false).bitmap
        val previewP = editor.render(small, Frame(0f, 0f, k), editor.findFaces(small), steps, emptyMap(), checkIdentity = false).bitmap
        val (_, pd) = Gallery.diff(Bitmap.createScaledBitmap(fullP, previewP.width, previewP.height, true), previewP, null)
        Gallery.note(section, "- Portrait Smooth + Face light + Slim (older engine): preview ${Gallery.fmt(pd)}${if (pd > MAX_MISMATCH) " (FAIL visible mismatch)" else " (ok)"}")
        editor.close()
        gpu.close()
        cpu.close()
    }

    @Test
    fun aiModelsDownloadAndRun() = runBlocking {
        val section = "ai-models"
        Gallery.note(section, "# AI models: download from the published list and run on a noisy crop\n")
        val result = store.manifest(refresh = true)
        Gallery.note(section, "- Model list: ${result::class.simpleName}")
        val ready = result as? ModelStore.ManifestResult.Ready
        if (ready == null) {
            Gallery.note(section, "- FAIL the model list could not be read: $result")
            assertTrue("Model list not ready: $result", false)
            return@runBlocking
        }
        ready.check.rejected.forEach { Gallery.note(section, "- Not offered: ${it.id} (${it.reason})") }
        val installed = mutableMapOf<ModelTask, AcceptedModel>()
        ready.check.accepted.forEach { model ->
            val started = SystemClock.elapsedRealtime()
            val ok = withTimeoutOrNull(DOWNLOAD_TIMEOUT_MS) {
                runCatching { if (!store.isInstalled(model)) store.download(model) { _, _ -> } }
            }
            val s = (SystemClock.elapsedRealtime() - started) / 1000
            when {
                ok == null -> Gallery.note(section, "- FAIL ${model.spec.name}: download took over ${DOWNLOAD_TIMEOUT_MS / 1000} s")
                ok.isFailure -> Gallery.note(section, "- FAIL ${model.spec.name}: download failed: ${ok.exceptionOrNull()?.message}")
                else -> {
                    installed[model.spec.task] = model
                    Gallery.note(section, "- ${model.spec.name}: ${model.spec.sizeBytes / (1024 * 1024)} MB downloaded and checked in $s s")
                }
            }
        }
        val editor = editor()
        val sample = Gallery.samples().maxByOrNull { it.bitmap.width * it.bitmap.height } ?: error("No sample")
        val faces = editor.findFaces(sample.bitmap)
        val b = faces.firstOrNull()?.bounds
        val cx = b?.let { ((it.left + it.right) / 2).roundToInt() } ?: (sample.bitmap.width / 2)
        val cy = b?.let { ((it.top + it.bottom) / 2).roundToInt() } ?: (sample.bitmap.height / 2)
        val side = min(AI_CROP, min(sample.bitmap.width, sample.bitmap.height))
        val clean = Bitmap.createBitmap(sample.bitmap, (cx - side / 2).coerceIn(0, sample.bitmap.width - side), (cy - side / 2).coerceIn(0, sample.bitmap.height - side), side, side)
        val noisy = addNoise(clean, NOISE_SIGMA)
        val tiles = mutableListOf("Clean" to clean, "Noisy (sigma $NOISE_SIGMA)" to noisy)
        listOf(EditTool.AI_DENOISE to noisy, EditTool.AI_UPSCALE_2X to clean).forEach { (tool, input) ->
            val task = tool.modelTask ?: return@forEach
            if (task !in installed) {
                Gallery.note(section, "- ${tool.label}: skipped, no model installed")
                return@forEach
            }
            val started = SystemClock.elapsedRealtime()
            val r = withTimeoutOrNull(RUN_TIMEOUT_MS) {
                editor.render(input, Frame.IDENTITY, emptyList(), listOf(EditStep.of(tool)), installed, checkIdentity = true)
            }
            val s = (SystemClock.elapsedRealtime() - started) / 1000.0
            if (r == null) {
                Gallery.note(section, "- FAIL ${tool.label}: took over ${RUN_TIMEOUT_MS / 1000} s on the emulator's CPU")
                return@forEach
            }
            val report = r.reports.single()
            val line = if (tool == EditTool.AI_DENOISE) {
                val (_, noisyErr) = Gallery.diff(clean, noisy, null)
                val (_, outErr) = Gallery.diff(clean, r.bitmap, null)
                "error against the clean photo ${Gallery.fmt(noisyErr)} -> ${Gallery.fmt(outErr)}" + if (outErr >= noisyErr) " (FAIL no better than the noisy input)" else ""
            } else {
                "output ${r.bitmap.width}x${r.bitmap.height} from ${input.width}x${input.height}"
            }
            Gallery.note(section, "- ${tool.label}: applied ${report.applied}${report.note?.let { " ($it)" } ?: ""}, ${"%.1f".format(s)} s on the emulator's CPU, $line")
            tiles += tool.label to r.bitmap
        }
        Gallery.save(section, "ai-crops", Gallery.row(tiles, height = 512), quality = 95)
        editor.close()
        assertTrue("No AI model could be installed", installed.isNotEmpty())
    }

    // ------------------------------------------------------------------ helpers

    /** Share of pixels with any channel at 0 or 255, 0..1. */
    private fun clipped(b: Bitmap): Double {
        val s = Gallery.fit(b, 800)
        val px = IntArray(s.width * s.height)
        s.getPixels(px, 0, s.width, 0, 0, s.width, s.height)
        val n = px.count { p ->
            val r = Color.red(p); val g = Color.green(p); val bl = Color.blue(p)
            r == 0 || g == 0 || bl == 0 || r == 255 || g == 255 || bl == 255
        }
        return n.toDouble() / px.size
    }

    private fun pct(v: Double) = "%.1f%%".format(v * 100)

    /** The [side] x [side] window (in [b]'s pixels) with the most luminance edges. */
    private fun strongestEdge(b: Bitmap, side: Int): RectF {
        val s = Gallery.fit(b, 256)
        val f = s.width.toFloat() / b.width
        val w = s.width; val h = s.height
        val px = IntArray(w * h)
        s.getPixels(px, 0, w, 0, 0, w, h)
        fun lum(i: Int) = 0.3 * Color.red(px[i]) + 0.59 * Color.green(px[i]) + 0.11 * Color.blue(px[i])
        val win = max(8, (side * f).roundToInt()).coerceAtMost(min(w, h))
        var best = 0.0
        var bx = 0; var by = 0
        var y = 0
        while (y + win <= h) {
            var x = 0
            while (x + win <= w) {
                var sum = 0.0
                for (yy in y until y + win - 1) for (xx in x until x + win - 1) {
                    val i = yy * w + xx
                    sum += abs(lum(i) - lum(i + 1)) + abs(lum(i) - lum(i + w))
                }
                if (sum > best) { best = sum; bx = x; by = y }
                x += max(1, win / 4)
            }
            y += max(1, win / 4)
        }
        val l = bx / f; val t = by / f
        return RectF(l, t, min(b.width.toFloat(), l + side), min(b.height.toFloat(), t + side))
    }

    private fun border(b: Bitmap, by: Float) = RectF(b.width * by, b.height * by, b.width * (1 - by), b.height * (1 - by))

    private fun addNoise(b: Bitmap, sigma: Double): Bitmap {
        val r = java.util.Random(7)
        val w = b.width; val h = b.height
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val p = px[i]
            val l = r.nextGaussian() * sigma * 0.7
            fun ch(c: Int) = (c + l + r.nextGaussian() * sigma * 0.5).roundToInt().coerceIn(0, 255)
            px[i] = Color.rgb(ch(Color.red(p)), ch(Color.green(p)), ch(Color.blue(p)))
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    private companion object {
        const val FLAT_JUMP = 0.08
        const val MAX_MISMATCH = 2.0
        const val DOWNLOAD_TIMEOUT_MS = 300_000L
        const val RUN_TIMEOUT_MS = 420_000L
        const val AI_CROP = 512
        const val EXTREME_SIDE = 1600
        const val NOISE_SIGMA = 18.0
    }
}
