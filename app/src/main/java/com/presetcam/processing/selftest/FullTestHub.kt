package com.presetcam.processing.selftest

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import com.presetcam.BuildConfig
import com.presetcam.ai.DeviceProfiler
import com.presetcam.ai.ModelStore
import com.presetcam.camera.CameraEngine
import com.presetcam.camera.LensFacing
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.ai.ModelTask
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.Frame
import com.presetcam.domain.selftest.CameraCases
import com.presetcam.domain.selftest.CameraHost
import com.presetcam.domain.selftest.CaseExec
import com.presetcam.domain.selftest.CaseExecutor
import com.presetcam.domain.selftest.CaseOutcome
import com.presetcam.domain.selftest.EngineCases
import com.presetcam.domain.selftest.EngineProbe
import com.presetcam.domain.selftest.Encoded
import com.presetcam.domain.selftest.FullTestPlan
import com.presetcam.domain.selftest.FullTestRunner
import com.presetcam.domain.selftest.ImageCases
import com.presetcam.domain.selftest.PhotoCopy
import com.presetcam.domain.selftest.Picture
import com.presetcam.domain.selftest.PictureDeveloper
import com.presetcam.domain.selftest.RunInfo
import com.presetcam.domain.selftest.ScreenProbe
import com.presetcam.domain.selftest.TestCase
import com.presetcam.domain.selftest.TestChart
import com.presetcam.domain.selftest.ToolCases
import com.presetcam.domain.selftest.ToolRender
import com.presetcam.domain.selftest.ToolRenderer
import com.presetcam.domain.selftest.UxCases
import com.presetcam.domain.selftest.Verdicts
import com.presetcam.processing.DevelopEngine
import com.presetcam.processing.PhotoEditor
import com.presetcam.processing.Upright
import com.presetcam.ui.describe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The full self-test for the whole app (Settings > Diagnostics > Full self-test): the plan, the
 * runner that works through it, the store on disk and the phone's side of every case. It lives
 * as long as the app, so a run carries on while the screens change; the camera screen and the
 * app's window plug in their parts ([camera], [screens]) while they are open.
 */
class FullTestHub(
    private val context: Context,
    private val scope: CoroutineScope,
    private val diagnostics: DiagnosticsLog,
    private val cameraEngine: CameraEngine,
) {
    val plan: List<TestCase> = FullTestPlan.build()
    val store: FullTestStore = FullTestStore(context)

    /** The camera, while the camera screen is open. */
    @Volatile var camera: CameraHost? = null

    /** Reads the app's screens, while the window is open. */
    @Volatile var screens: ScreenProbe? = null

    private val develop = DevelopEngine(diagnostics)
    private val models = ModelStore(context, diagnostics)
    private val editor by lazy { PhotoEditor(context, models, DeviceProfiler(context), diagnostics, allowDownloads = false) }
    private val pictures = Mutex()
    private var chart: Picture? = null
    private var samples: List<Picture>? = null
    private var installed: Set<ModelTask>? = null

    val runner: FullTestRunner = FullTestRunner(plan, store, scope, ::executorFor, ::newInfo, watch = CaseWatcher(context, diagnostics))

    /** Reads the last run; one that was running when the app closed shows as paused. */
    fun start() {
        scope.launch(Dispatchers.IO) { runner.restore() }
        // The camera is put back as the person had it as soon as the run leaves the camera cases.
        scope.launch {
            runner.screen.collect { s ->
                if (s != FullTestPlan.Screen.CAMERA) runCatching { camera?.restore() }
            }
        }
        scope.launch {
            runner.snapshot.collect { snap -> if (snap != null && !runner.running) runCatching { camera?.restore() } }
        }
    }

    /** Writes the reports and packs the run, as it is now, into one zip to share. */
    suspend fun export(): File? = withContext(Dispatchers.IO) {
        val snap = runner.snapshot.value ?: return@withContext null
        store.export(plan, snap, diagnostics.report(DIAGNOSTICS_CHARS), phoneState())
    }

    suspend fun reportFile(): File? = withContext(Dispatchers.IO) {
        val snap = runner.snapshot.value ?: return@withContext null
        store.reportFile(plan, snap)
    }

    private fun newInfo(): RunInfo {
        val m = context.resources.displayMetrics
        return RunInfo(
            runId = store.newRunId(),
            startedAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()),
            appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}, ${BuildConfig.BUILD_TYPE} build)",
            device = "${Build.MANUFACTURER} ${Build.MODEL}",
            android = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            screen = "${m.widthPixels} x ${m.heightPixels} px, ${m.densityDpi} dpi",
            planVersion = FullTestPlan.VERSION,
            caseCount = plan.size,
            phoneAtStart = phoneState(),
            buildNote = if (BuildConfig.DEBUG) DEBUG_BUILD_NOTE else "",
        )
    }

    private val robustSettings by lazy { RobustSettingsProbe(context) }
    private val robustStorage by lazy { RobustStorageProbe(context) }

    /** Shows a guided case's instruction over the camera; null until the app's window sets it. */
    @Volatile var guide: com.presetcam.domain.selftest.Guide? = null

    private fun executorFor(exec: CaseExec): CaseExecutor? = when (exec) {
        CaseExec.CAMERA_PHOTO, CaseExec.CAMERA_VIDEO, CaseExec.CAMERA_FRONT, CaseExec.CAMERA_SWITCH,
        CaseExec.CAMERA_PANORAMA, CaseExec.PRESET_SHOT, CaseExec.PRO_LIVE,
        -> CaseExecutor { case, _ -> CameraCases.run(case, camera) }
        CaseExec.PRESET_CHECK -> CaseExecutor { case, _ ->
            ImageCases.presetCheck(case, cameraEngine.capabilities(LensFacing.BACK)) { it.describe() }
        }
        CaseExec.PRESET_RENDER -> CaseExecutor { case, _ -> withContext(Dispatchers.Default) { ImageCases.presetRender(case, chart(), samples(), protectSkin = true) } }
        CaseExec.LOOK_RENDER -> CaseExecutor { case, _ -> withContext(Dispatchers.Default) { ImageCases.look(case, chart(), samples()) } }
        CaseExec.DEVELOP_PARAM -> CaseExecutor { case, _ -> ImageCases.developParam(case, gpu, chart()) }
        CaseExec.DEVELOP_COMBO -> CaseExecutor { case, _ -> ImageCases.developCombo(case, gpu, chart(), samples()) }
        CaseExec.TOOL_RENDER -> CaseExecutor { case, _ -> ToolCases.run(case, tools, chart(), sample("astronaut"), sample("coffee")) }
        CaseExec.EXPORT_FORMAT, CaseExec.ENGINE_GPU, CaseExec.ENGINE_LARGE, CaseExec.ENGINE_REPEAT, CaseExec.ENGINE_MEMORY ->
            CaseExecutor { case, _ -> EngineCases.run(case, probe, chart(), sample("rocket")) }
        CaseExec.UX_SCREEN -> CaseExecutor { case, _ ->
            val screen = FullTestPlan.Screen.valueOf(case.params.getValue("screen"))
            val probe = screens ?: return@CaseExecutor CaseOutcome.skip("The app's window is not open", "Keep Lumora open while the test runs")
            UxCases.run(case, probe.read(screen))
        }
        CaseExec.USABILITY_RULE -> CaseExecutor { case, context ->
            CaseOutcome(Verdicts.usability(FullTestPlan.Rule.valueOf(case.params.getValue("rule")), context.results))
        }
        CaseExec.ROBUST_SETTINGS, CaseExec.ROBUST_DAMAGED, CaseExec.ROBUST_INTERRUPT, CaseExec.ROBUST_STORAGE ->
            CaseExecutor { case, _ -> com.presetcam.domain.selftest.RobustCases.run(case, camera, robustSettings, robustStorage) }
        CaseExec.GUIDED_CHART, CaseExec.GUIDED_SCENE, CaseExec.GUIDED_COMPARE, CaseExec.STRESS_SHOTS, CaseExec.STRESS_SWITCH ->
            CaseExecutor { case, _ -> com.presetcam.domain.selftest.GuidedCases.run(case, camera, guide) }
        CaseExec.LOGIC -> CaseExecutor { case, _ -> withContext(Dispatchers.Default) { com.presetcam.domain.selftest.LogicCases.run(case) } }
        CaseExec.SCENE -> CaseExecutor { case, _ -> sceneProbe.run(case.params["side"] != "ordinary") }
    }

    private val sceneProbe by lazy { SceneProbe(context) }

    // --- Pictures ---------------------------------------------------------------------------------------------

    private suspend fun chart(): Picture = pictures.withLock {
        chart ?: Picture("chart", TestChart.render(CHART_W, CHART_H), CHART_W, CHART_H).also { chart = it }
    }

    private suspend fun samples(): List<Picture> = pictures.withLock {
        samples ?: withContext(Dispatchers.IO) {
            SAMPLES.mapNotNull { name -> decodeAsset(name)?.let { toPicture(name.substringBefore('.'), it, SAMPLE_SIDE) } }
        }.also { samples = it }
    }

    private suspend fun sample(name: String): Picture? = samples().firstOrNull { it.name == name }

    private fun decodeAsset(name: String): Bitmap? = runCatching {
        context.assets.open("selftest/$name").use { BitmapFactory.decodeStream(it) }
    }.getOrNull()

    /**
     * A copy of a saved camera photo: a small picture to measure, a JPEG for the report and two
     * 100% crops of the full-size photo (centre and top-left corner). Every file the shot saved
     * (JPEG, and DNG with RAW) is listed in the run, so Full-size photos can pack the originals.
     */
    suspend fun copyPhoto(uris: List<Uri>, name: String): PhotoCopy? = withContext(Dispatchers.IO) {
        val runId = runner.snapshot.value?.info?.runId ?: return@withContext null
        val caseId = runner.snapshot.value?.current ?: "shot"
        uris.forEachIndexed { i, u -> runCatching { store.addOriginal(runId, caseId, if (i == 0) name else "${name}_$i", u.toString()) } }
        val uri = uris.firstOrNull() ?: return@withContext null
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) return@runCatching null
            var sample = 1
            while (maxOf(w, h) / (sample * 2) >= PHOTO_SIDE) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return@runCatching null
            // BitmapFactory ignores the EXIF orientation: Night and Portrait photos (saved with
            // a turn in EXIF) came out sideways in the Dec 25 report. Turn the copies upright.
            val orientation = runCatching {
                context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
            }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
            val scaled = scaleDown(bmp, PHOTO_SIDE)
            if (scaled !== bmp) bmp.recycle()
            val small = Upright.turned(scaled, orientation)
            val saved = store.saveJpeg(runId, "${runner.snapshot.value?.current ?: "shot"}_$name", small)
            val picture = toPicture(name, small, PHOTO_SIDE)
            small.recycle()
            val crops = listOf("centre" to android.graphics.Rect((w - CROP) / 2, (h - CROP) / 2, (w + CROP) / 2, (h + CROP) / 2), "corner" to android.graphics.Rect(0, 0, CROP, CROP))
                .mapNotNull { (where, r) -> crop(uri, r, w, h)?.let { c -> Upright.turned(c, orientation).let { u -> store.saveJpeg(runId, "${caseId}_${name}_100pct_$where", u, CROP_QUALITY).also { u.recycle() } } } }
            val (uprightW, uprightH) = com.presetcam.domain.capture.ExifTurn.uprightSize(orientation, w, h)
            PhotoCopy(picture, saved, uprightW, uprightH, crops)
        }.getOrNull()
    }

    /** A full-resolution piece of the photo, for the 100% crops. */
    private fun crop(uri: Uri, r: android.graphics.Rect, w: Int, h: Int): Bitmap? = runCatching {
        val box = android.graphics.Rect(r.left.coerceAtLeast(0), r.top.coerceAtLeast(0), r.right.coerceAtMost(w), r.bottom.coerceAtMost(h))
        context.contentResolver.openInputStream(uri)?.use { input ->
            val decoder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                android.graphics.BitmapRegionDecoder.newInstance(input)
            } else {
                @Suppress("DEPRECATION")
                android.graphics.BitmapRegionDecoder.newInstance(input, false)
            } ?: return@use null
            try { decoder.decodeRegion(box, null) } finally { decoder.recycle() }
        }
    }.getOrNull()

    /**
     * The results with every picture at full size, in Downloads/PresetCam self-test: one HTML file
     * when it fits under 28 MB, otherwise numbered zips under 28 MB, each with its own index.
     */
    suspend fun exportResults(): FullTestStore.ResultsExport? = withContext(Dispatchers.IO) {
        val snap = runner.snapshot.value ?: return@withContext null
        store.exportResults(plan, snap, phoneState(), diagnostics.report(DIAGNOSTICS_CHARS))
    }

    /** Battery level, charging, battery temperature, heat status and free memory, in one line. */
    fun phoneState(): String = runCatching {
        val b = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        val level = b?.let { it.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) * 100 / it.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1) } ?: -1
        val plugged = (b?.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        val temp = (b?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
        val pm = context.getSystemService(android.os.PowerManager::class.java)
        val heat = when (pm?.currentThermalStatus) {
            android.os.PowerManager.THERMAL_STATUS_NONE -> "none"
            android.os.PowerManager.THERMAL_STATUS_LIGHT -> "light"
            android.os.PowerManager.THERMAL_STATUS_MODERATE -> "moderate"
            android.os.PowerManager.THERMAL_STATUS_SEVERE -> "severe"
            android.os.PowerManager.THERMAL_STATUS_CRITICAL -> "critical"
            android.os.PowerManager.THERMAL_STATUS_EMERGENCY, android.os.PowerManager.THERMAL_STATUS_SHUTDOWN -> "emergency"
            else -> "unknown"
        }
        val mem = android.app.ActivityManager.MemoryInfo().also { context.getSystemService(android.app.ActivityManager::class.java)?.getMemoryInfo(it) }
        val rt = Runtime.getRuntime()
        "battery $level%${if (plugged) " charging" else ""}, battery ${"%.1f".format(Locale.US, temp)} C, heat $heat, " +
            "phone memory free ${mem.availMem / 1_000_000} MB of ${mem.totalMem / 1_000_000} MB, app heap ${(rt.totalMemory() - rt.freeMemory()) / 1_000_000} MB, " +
            "at ${SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())}"
    }.getOrDefault("")

    // --- The phone's engine ------------------------------------------------------------------------------------

    /** The editor's develop engine (GPU when it starts), as the picture cases use it. */
    private val gpu = object : PictureDeveloper {
        override val name: String get() = develop.mode
        override val isReference: Boolean = false

        override suspend fun develop(source: Picture, settings: DevelopSettings): IntArray {
            develop.start()
            val bmp = toBitmap(source)
            val analysis = develop.analyse(bmp)
            val out = develop.develop(bmp, settings, analysis, source.w, source.h)
            val px = pixelsOf(out)
            bmp.recycle()
            out.recycle()
            return px
        }
    }

    private val probe = object : EngineProbe {
        override suspend fun mode(): String {
            develop.start()
            return develop.mode
        }

        override suspend fun developTimed(w: Int, h: Int, settings: DevelopSettings): Long {
            develop.start()
            val bmp = withContext(Dispatchers.Default) {
                val small = TestChart.render(CHART_W, CHART_H)
                val src = Bitmap.createBitmap(small, CHART_W, CHART_H, Bitmap.Config.ARGB_8888)
                Bitmap.createScaledBitmap(src, w, h, true).also { if (it !== src) src.recycle() }
            }
            val analysis = develop.analyse(bmp)
            val t = System.nanoTime()
            val out = develop.develop(bmp, settings, analysis, w, h, tile = LARGE_TILE)
            val ms = (System.nanoTime() - t) / 1_000_000
            out.recycle()
            bmp.recycle()
            develop.trim()
            return ms
        }

        override suspend fun develop(source: Picture, settings: DevelopSettings): IntArray = gpu.develop(source, settings)

        override suspend fun dehazeTimed(w: Int, h: Int): Map<String, Long> {
            develop.start()
            val clean = withContext(Dispatchers.Default) {
                val small = TestChart.render(CHART_W, CHART_H)
                val src = Bitmap.createBitmap(small, CHART_W, CHART_H, Bitmap.Config.ARGB_8888)
                Bitmap.createScaledBitmap(src, w, h, true).also { if (it !== src) src.recycle() }
            }
            // A messaging app's recompression: quality 40 leaves a block grid to find and smooth.
            val jpeg = withContext(Dispatchers.Default) {
                val bytes = java.io.ByteArrayOutputStream()
                clean.compress(Bitmap.CompressFormat.JPEG, 40, bytes)
                val b = bytes.toByteArray()
                BitmapFactory.decodeByteArray(b, 0, b.size, BitmapFactory.Options().apply { inMutable = false })
            }
            val settings = DevelopSettings().with(com.presetcam.domain.develop.DevelopParam.DEHAZE, 100f)
            val times = linkedMapOf<String, Long>()
            try {
                val preview = withContext(Dispatchers.Default) { Bitmap.createScaledBitmap(jpeg, 1440, 1080, true) }
                var t = System.nanoTime()
                val analysis = develop.analyse(preview)
                times["analysis"] = (System.nanoTime() - t) / 1_000_000
                t = System.nanoTime()
                withContext(Dispatchers.Default) {
                    com.presetcam.domain.develop.BlockGrid.detect(w, h, 0, 0) { y, row -> jpeg.getPixels(row, 0, w, 0, y, w, 1) }
                }
                times["detect"] = (System.nanoTime() - t) / 1_000_000
                t = System.nanoTime()
                develop.develop(jpeg, settings, analysis, w, h, tile = LARGE_TILE).recycle()
                times["full"] = (System.nanoTime() - t) / 1_000_000
                t = System.nanoTime()
                develop.develop(clean, settings, analysis, w, h, tile = LARGE_TILE).recycle()
                times["full_no_blocks"] = (System.nanoTime() - t) / 1_000_000
                t = System.nanoTime()
                develop.develop(preview, settings, analysis, w, h).recycle()
                times["preview"] = (System.nanoTime() - t) / 1_000_000
                preview.recycle()
            } finally {
                jpeg.recycle()
                clean.recycle()
                withContext(NonCancellable) { develop.trim() }
            }
            return times
        }

        override fun usedMemory(): Long {
            val rt = Runtime.getRuntime()
            System.gc()
            return rt.totalMemory() - rt.freeMemory() + android.os.Debug.getNativeHeapAllocatedSize()
        }

        override suspend fun encode(source: Picture, format: String, quality: Int): Encoded? = withContext(Dispatchers.Default) {
            // The photo is enlarged to 12 MP so the times are those of a real save.
            val small = toBitmap(source)
            val big = Bitmap.createScaledBitmap(small, EXPORT_W, EXPORT_H, true)
            small.recycle()
            val fmt = when (format) {
                "PNG" -> Bitmap.CompressFormat.PNG
                "WEBP_LOSSLESS" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSLESS else return@withContext null
                "WEBP_LOSSY" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else return@withContext null
                else -> Bitmap.CompressFormat.JPEG
            }
            val bytes = ByteArrayOutputStream()
            val t0 = System.nanoTime()
            val ok = big.compress(fmt, quality, bytes)
            val encodeMs = (System.nanoTime() - t0) / 1_000_000
            if (!ok) {
                big.recycle()
                return@withContext null
            }
            val data = bytes.toByteArray()
            val t1 = System.nanoTime()
            val back = BitmapFactory.decodeByteArray(data, 0, data.size)
            val decodeMs = (System.nanoTime() - t1) / 1_000_000
            // Compared at the source's size: the encoder's error, not the enlargement's.
            val original = Bitmap.createScaledBitmap(big, source.w, source.h, true)
            val decoded = back?.let { Bitmap.createScaledBitmap(it, source.w, source.h, true) }
            val px = decoded?.let { pixelsOf(it) }
            val ref = pixelsOf(original)
            big.recycle()
            back?.recycle()
            original.recycle()
            decoded?.recycle()
            // The decoded copy is judged against the original after the same resize.
            Encoded(data.size.toLong(), encodeMs, decodeMs, px?.let { remap(it, ref, source.px) })
        }
    }

    /** Expresses [decoded] relative to [source] by the resize's own difference, so only the codec's error is left. */
    private fun remap(decoded: IntArray, resized: IntArray, source: IntArray): IntArray = IntArray(decoded.size) { i ->
        fun ch(c: Int, s: Int) = (c shr s) and 255
        val a = decoded[i]
        val b = resized[i]
        val c = source[i]
        val r = (ch(c, 16) + ch(a, 16) - ch(b, 16)).coerceIn(0, 255)
        val g = (ch(c, 8) + ch(a, 8) - ch(b, 8)).coerceIn(0, 255)
        val bl = (ch(c, 0) + ch(a, 0) - ch(b, 0)).coerceIn(0, 255)
        (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
    }

    private val tools = object : ToolRenderer {
        override suspend fun render(source: Picture, steps: List<EditStep>): ToolRender {
            val bmp = toBitmap(source)
            val faces = editor.findFaces(bmp)
            val accepted = installedModels()
            val t = System.nanoTime()
            val result = editor.render(bmp, Frame(0f, 0f, 1f), faces, steps, accepted, checkIdentity = true)
            val ms = (System.nanoTime() - t) / 1_000_000
            val out = if (result.bitmap.width == source.w && result.bitmap.height == source.h) result.bitmap else Bitmap.createScaledBitmap(result.bitmap, source.w, source.h, true)
            val px = pixelsOf(out)
            val report = result.reports.lastOrNull()
            if (out !== result.bitmap) out.recycle()
            result.bitmap.recycle()
            bmp.recycle()
            return ToolRender(
                pixels = px,
                applied = report?.applied ?: true,
                note = listOfNotNull(report?.note, report?.fidelity, report?.identity).joinToString("; ").ifBlank { null },
                backend = report?.backend,
                millis = report?.millis?.takeIf { it > 0 } ?: ms,
                faces = result.faces.size,
            )
        }

        override fun modelReady(task: ModelTask): Boolean = installed?.contains(task) == true
    }

    private val installedLock = Mutex()
    private var installedMap: Map<ModelTask, com.presetcam.domain.ai.AcceptedModel>? = null

    /** The AI models already on the phone; the test reads the saved list and never downloads. */
    private suspend fun installedModels(): Map<ModelTask, com.presetcam.domain.ai.AcceptedModel> = installedLock.withLock {
        installedMap ?: run {
            val ready = runCatching { models.manifest(refresh = false) }.getOrNull() as? ModelStore.ManifestResult.Ready
            val map = ready?.check?.accepted?.filter { models.isInstalled(it) }?.associateBy { it.spec.task }.orEmpty()
            installed = map.keys
            installedMap = map
            map
        }
    }

    init {
        scope.launch(Dispatchers.IO) { runCatching { installedModels() } }
    }

    private companion object {
        const val CHART_W = 384
        const val CHART_H = 288
        const val SAMPLE_SIDE = 512
        const val DEBUG_BUILD_NOTE = "Debug build: Android runs it without full compilation, so merges, edits and saving take several times longer " +
            "than in the APK without \"debug\" in its name. Read every speed result here as too slow."
        const val PHOTO_SIDE = 1024

        const val CROP = 1024
        const val CROP_QUALITY = 95
        const val EXPORT_W = 4000
        const val EXPORT_H = 3000
        const val LARGE_TILE = 1024
        const val DIAGNOSTICS_CHARS = 200_000
        val SAMPLES = listOf("astronaut.png", "coffee.png", "chelsea.png", "rocket.jpg")

        fun toBitmap(p: Picture): Bitmap = Bitmap.createBitmap(p.px, 0, p.w, p.w, p.h, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true)

        fun pixelsOf(b: Bitmap): IntArray = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }

        fun scaleDown(b: Bitmap, side: Int): Bitmap {
            val long = maxOf(b.width, b.height)
            if (long <= side) return b
            val k = side.toFloat() / long
            return Bitmap.createScaledBitmap(b, (b.width * k).toInt().coerceAtLeast(1), (b.height * k).toInt().coerceAtLeast(1), true)
        }

        fun toPicture(name: String, b: Bitmap, side: Int): Picture {
            val s = scaleDown(b, side)
            val px = pixelsOf(s)
            val p = Picture(name, px, s.width, s.height)
            if (s !== b) s.recycle()
            return p
        }
    }
}
