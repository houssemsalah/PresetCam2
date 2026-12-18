package com.presetcam.processing

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.presetcam.ai.BitmapSink
import com.presetcam.ai.BitmapSource
import com.presetcam.ai.DeviceProfiler
import com.presetcam.ai.LiteRtTileModel
import com.presetcam.ai.ModelStore
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.ai.AcceptedModel
import com.presetcam.domain.ai.DeviceGate
import com.presetcam.domain.ai.FidelityReport
import com.presetcam.domain.ai.GateDecision
import com.presetcam.domain.ai.ModelTask
import com.presetcam.domain.ai.TilePlan
import com.presetcam.domain.ai.TiledRunner
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.IdentityGuard
import com.presetcam.domain.edit.PortraitTools
import com.presetcam.domain.edit.RegionMask
import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.domain.retouch.RgbImage
import java.io.Closeable
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/** What happened to one step when the photo was rendered. */
@Serializable
data class StepReport(
    val tool: String,
    val intensity: Int,
    val applied: Boolean,
    val note: String? = null,
    val backend: String? = null,
    val millis: Long = 0,
    val tiles: Int = 0,
    val fidelity: String? = null,
    val identity: String? = null,
)

class RenderResult(val bitmap: Bitmap, val faces: List<FaceLandmarks>, val reports: List<StepReport>)

/**
 * The photo editor's engine. Every render starts from the untouched original and replays the
 * edit recipe, so undo is exact and the original file is never written to.
 *
 * AI steps run tile by tile through LiteRT on one dedicated thread (the GPU delegate needs
 * that), and their results are checked before they are kept: the block averages must match
 * the photo ([FidelityReport]) and every face's features must still be where they were
 * ([IdentityGuard]). A result that fails is thrown away and the step is reported as skipped,
 * rather than saving a photo the model has changed.
 */
class PhotoEditor(
    private val context: Context,
    private val store: ModelStore,
    private val profiler: DeviceProfiler,
    private val diagnostics: DiagnosticsLog,
) : Closeable {
    private val aiExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "presetcam-ai") }
    private val aiThread = aiExecutor.asCoroutineDispatcher()
    private val openModels = mutableMapOf<String, LiteRtTileModel>()
    private val faceFinder = FaceFinder()

    /** The photo at [uri], upright (EXIF rotation applied), as a mutable ARGB_8888 bitmap. */
    suspend fun load(uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = true
            val pixels = info.size.width.toLong() * info.size.height
            if (pixels > MAX_SOURCE_PIXELS) {
                val k = kotlin.math.sqrt(MAX_SOURCE_PIXELS.toDouble() / pixels)
                decoder.setTargetSize((info.size.width * k).toInt(), (info.size.height * k).toInt())
            }
        }.let { if (it.config == Bitmap.Config.ARGB_8888) it else it.copy(Bitmap.Config.ARGB_8888, true).also { _ -> it.recycle() } }
    }

    /** A copy of [bitmap] no longer than [longSide], for fast previews. */
    fun downscale(bitmap: Bitmap, longSide: Int): Bitmap {
        val k = min(1f, longSide.toFloat() / max(bitmap.width, bitmap.height))
        if (k >= 1f) return bitmap.copy(Bitmap.Config.ARGB_8888, true)
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * k).roundToInt(), (bitmap.height * k).roundToInt(), true)
    }

    suspend fun findFaces(bitmap: Bitmap): List<FaceLandmarks> = runCatching { faceFinder.find(bitmap) }.getOrElse {
        diagnostics.warn(TAG, "Face detection failed: ${it.message}")
        emptyList()
    }

    /**
     * Renders [steps] onto a copy of [base]. [faces] are in [base] pixels. [models] holds the
     * installed model for each AI task; a step whose model is missing is skipped with a note.
     */
    suspend fun render(
        base: Bitmap,
        faces: List<FaceLandmarks>,
        steps: List<EditStep>,
        models: Map<ModelTask, AcceptedModel>,
        checkIdentity: Boolean,
        progress: (String, Float) -> Unit = { _, _ -> },
    ): RenderResult {
        var current = base.copy(Bitmap.Config.ARGB_8888, true)
        var currentFaces = faces
        val reports = mutableListOf<StepReport>()
        steps.forEachIndexed { index, step ->
            val label = "${index + 1}/${steps.size} ${step.tool.label}"
            val task = step.tool.modelTask
            if (task == null) {
                progress(label, 0f)
                reports += withContext(Dispatchers.Default) { applyPortrait(current, currentFaces, step) }
            } else {
                val model = models[task]
                if (model == null) {
                    reports += StepReport(step.tool.name, step.intensity, false, "Model not downloaded")
                    return@forEachIndexed
                }
                val outcome = applyModel(current, currentFaces, step, model, checkIdentity) { f -> progress(label, f) }
                reports += outcome.report
                if (outcome.bitmap != null) {
                    current.recycle()
                    current = outcome.bitmap
                    currentFaces = outcome.faces
                }
            }
        }
        return RenderResult(current, currentFaces, reports)
    }

    private fun applyPortrait(bitmap: Bitmap, faces: List<FaceLandmarks>, step: EditStep): StepReport {
        if (faces.isEmpty()) return StepReport(step.tool.name, step.intensity, false, "No face found")
        var applied = 0
        var note: String? = null
        faces.forEach { face ->
            val b = face.bounds
            val mx = b.width * CROP_MARGIN
            val my = b.height * CROP_MARGIN
            val left = max(0, (b.left - mx).roundToInt())
            val top = max(0, (b.top - my).roundToInt())
            val right = min(bitmap.width, (b.right + mx).roundToInt())
            val bottom = min(bitmap.height, (b.bottom + my).roundToInt())
            val w = right - left
            val h = bottom - top
            if (w < 2 || h < 2) return@forEach
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, left, top, w, h)
            val image = RgbImage(
                Plane(w, h, FloatArray(w * h) { ((pixels[it] shr 16) and 0xFF) / 255f }),
                Plane(w, h, FloatArray(w * h) { ((pixels[it] shr 8) and 0xFF) / 255f }),
                Plane(w, h, FloatArray(w * h) { (pixels[it] and 0xFF) / 255f }),
            )
            val result = PortraitTools.apply(image, face.translated(-left.toFloat(), -top.toFloat()), step)
            if (!result.applied) {
                note = result.note
                return@forEach
            }
            for (i in pixels.indices) pixels[i] = com.presetcam.ai.rgb(image.r.values[i], image.g.values[i], image.b.values[i])
            bitmap.setPixels(pixels, 0, w, left, top, w, h)
            applied++
        }
        return StepReport(step.tool.name, step.intensity, applied > 0, if (applied > 0) "$applied of ${faces.size} faces" else note)
    }

    private class ModelOutcome(val bitmap: Bitmap?, val faces: List<FaceLandmarks>, val report: StepReport)

    private suspend fun applyModel(
        bitmap: Bitmap,
        faces: List<FaceLandmarks>,
        step: EditStep,
        model: AcceptedModel,
        checkIdentity: Boolean,
        progress: (Float) -> Unit,
    ): ModelOutcome {
        fun skipped(note: String) = ModelOutcome(null, faces, StepReport(step.tool.name, step.intensity, false, note))
        if (!store.isInstalled(model)) return skipped("Model not downloaded")
        val decision = DeviceGate.decide(model, profiler.profile(), bitmap.width, bitmap.height)
        val allowed = when (decision) {
            is GateDecision.Blocked -> return skipped(decision.reason)
            is GateDecision.Allowed -> decision
        }
        val scale = model.scale
        val output = Bitmap.createBitmap(bitmap.width * scale, bitmap.height * scale, Bitmap.Config.ARGB_8888)
        val started = System.currentTimeMillis()
        val plan = TilePlan.of(bitmap.width, bitmap.height, model.spec.tile, model.spec.pad)
        val weight = RegionMask(faces.map { it.bounds }, step.mask).weight(step.amount)
        val context = currentCoroutineContext()
        val (fidelity, backend) = try {
            withContext(aiThread) {
                val runner = openModels.getOrPut(model.spec.id) {
                    LiteRtTileModel(store.file(model), model.spec.tile, scale, allowed.backend)
                }
                val report = TiledRunner.run(
                    BitmapSource(bitmap), BitmapSink(output), runner, plan, weight,
                    progress = { done, total -> progress(done.toFloat() / total) },
                    cancelled = { !context.isActive },
                )
                report to runner.backend
            }
        } catch (e: TiledRunner.CancelledRun) {
            output.recycle()
            throw CancellationException("Render cancelled")
        } catch (e: CancellationException) {
            output.recycle()
            throw e
        } catch (e: Exception) {
            output.recycle()
            diagnostics.warn(TAG, "${model.spec.id} failed: ${e.message}")
            return skipped("The model failed on this phone: ${e.message}")
        }
        val millis = System.currentTimeMillis() - started
        val base = StepReport(step.tool.name, step.intensity, true, backend = backend.label, millis = millis, tiles = plan.tiles.size, fidelity = fidelity.summary)
        diagnostics.event(TAG, "${model.spec.id} on ${backend.label}: ${plan.tiles.size} tiles in $millis ms, ${fidelity.summary}")
        if (!fidelity.passed) {
            output.recycle()
            return ModelOutcome(null, faces, base.copy(applied = false, note = "Kept the photo: the model changed colours or shapes too much"))
        }
        val scaledFaces = faces.map { FaceFinder.scaled(it, scale.toFloat()) }
        if (!checkIdentity || faces.none { it.contours != null }) return ModelOutcome(output, scaledFaces, base)
        val found = findFaces(output)
        val checks = faces.mapNotNull { before ->
            val c = before.contours ?: return@mapNotNull null
            val centre = before.bounds.center
            val match = found.minByOrNull { (it.bounds.center - com.presetcam.domain.retouch.Pt(centre.x * scale, centre.y * scale)).length() }
            val after = match?.contours ?: return@mapNotNull IdentityGuard.Check(1f, 1f, 0)
            IdentityGuard.compare(c, after, scale.toFloat())
        }
        val worst = checks.maxByOrNull { it.faceMove }
        if (worst != null && !worst.passed) {
            output.recycle()
            val why = if (worst.compared == 0) "a face was no longer found" else worst.summary
            return ModelOutcome(null, faces, base.copy(applied = false, note = "Kept the photo: the model changed a face ($why)", identity = worst.summary))
        }
        return ModelOutcome(output, scaledFaces, base.copy(identity = worst?.summary))
    }

    /**
     * Saves [bitmap] as a new photo next to the original, with the original's date, camera and
     * location kept and its orientation reset (the pixels are already upright). The original is
     * not touched. Returns the new photo's uri.
     */
    suspend fun saveCopy(bitmap: Bitmap, original: Uri, summary: String): Uri = withContext(Dispatchers.IO) {
        val temp = File(context.cacheDir, "edit-${System.nanoTime()}.jpg")
        try {
            temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            copyExif(original, temp, bitmap.width, bitmap.height, summary)
            val name = "PC_EDIT_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/PresetCam")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("The gallery refused the new photo")
            try {
                resolver.openOutputStream(uri)?.use { out -> temp.inputStream().use { it.copyTo(out) } } ?: error("Could not write the new photo")
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            uri
        } finally {
            temp.delete()
        }
    }

    private fun copyExif(original: Uri, target: File, width: Int, height: Int, summary: String) {
        val source = runCatching { context.contentResolver.openInputStream(original)?.use { ExifInterface(it) } }.getOrNull()
        val out = ExifInterface(target)
        if (source != null) {
            KEPT_TAGS.forEach { tag -> source.getAttribute(tag)?.let { out.setAttribute(tag, it) } }
        }
        out.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
        out.setAttribute(ExifInterface.TAG_IMAGE_WIDTH, width.toString())
        out.setAttribute(ExifInterface.TAG_IMAGE_LENGTH, height.toString())
        out.setAttribute(ExifInterface.TAG_SOFTWARE, "PresetCam editor")
        out.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, summary.take(MAX_DESCRIPTION))
        out.saveAttributes()
    }

    override fun close() {
        aiExecutor.execute {
            openModels.values.forEach { runCatching { it.close() } }
            openModels.clear()
        }
        aiExecutor.shutdown()
        faceFinder.close()
    }

    /** Closes loaded models (on their own thread) so their memory goes back, e.g. after a delete. */
    fun releaseModels() {
        aiExecutor.execute {
            openModels.values.forEach { runCatching { it.close() } }
            openModels.clear()
        }
    }

    companion object {
        private const val TAG = "Editor"
        private const val CROP_MARGIN = 0.35f
        private const val JPEG_QUALITY = 95
        private const val MAX_DESCRIPTION = 900
        /** Photos above 64 MP are decoded smaller; PresetCam writes at most that. */
        private const val MAX_SOURCE_PIXELS = DeviceGate.MAX_OUTPUT_MP * 1_000_000L

        private val KEPT_TAGS = listOf(
            ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME, ExifInterface.TAG_DATETIME_DIGITIZED,
            ExifInterface.TAG_OFFSET_TIME_ORIGINAL, ExifInterface.TAG_OFFSET_TIME, ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
            ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL, ExifInterface.TAG_LENS_MAKE, ExifInterface.TAG_LENS_MODEL,
            ExifInterface.TAG_F_NUMBER, ExifInterface.TAG_EXPOSURE_TIME, ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
            ExifInterface.TAG_FOCAL_LENGTH, ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, ExifInterface.TAG_WHITE_BALANCE,
            ExifInterface.TAG_FLASH, ExifInterface.TAG_EXPOSURE_BIAS_VALUE,
            ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF, ExifInterface.TAG_GPS_LONGITUDE,
            ExifInterface.TAG_GPS_LONGITUDE_REF, ExifInterface.TAG_GPS_ALTITUDE, ExifInterface.TAG_GPS_ALTITUDE_REF,
        )
    }
}
