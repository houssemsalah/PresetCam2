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
import com.presetcam.ai.Eraser
import com.presetcam.ai.LiteRtInpaintModel
import com.presetcam.ai.LiteRtSession
import com.presetcam.ai.SegmentationRunner
import com.presetcam.ai.LiteRtTileModel
import com.presetcam.ai.NoiseProbe
import com.presetcam.ai.ModelStore
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.ai.AcceptedModel
import com.presetcam.domain.ai.DeviceGate
import com.presetcam.domain.ai.FidelityReport
import com.presetcam.domain.ai.GateDecision
import com.presetcam.domain.ai.ModelTask
import com.presetcam.domain.upscale.BlendTilePlan
import com.presetcam.domain.upscale.CancelledUpscale
import com.presetcam.domain.upscale.JpegRowSink
import com.presetcam.domain.upscale.JpegSegments
import com.presetcam.domain.upscale.SeamBlendRunner
import com.presetcam.domain.upscale.StreamingJpegWriter
import com.presetcam.domain.ai.NoiseReading
import com.presetcam.domain.ai.TilePlan
import com.presetcam.domain.ai.TiledRunner
import com.presetcam.domain.edit.Adjust
import com.presetcam.domain.edit.AdjustGeometry
import com.presetcam.domain.edit.GridAverager
import com.presetcam.domain.edit.NoiseProfile
import com.presetcam.domain.edit.NoiseSampler
import com.presetcam.domain.edit.Wavelet
import com.presetcam.domain.edit.BrushMask
import com.presetcam.domain.edit.EditArea
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.Frame
import com.presetcam.domain.edit.IdentityGuard
import com.presetcam.domain.edit.Liquify
import com.presetcam.domain.edit.PortraitTools
import com.presetcam.domain.edit.RegionMask
import com.presetcam.domain.edit.ToolKind
import com.presetcam.domain.edit.ToolMode
import com.presetcam.domain.image.Plane
import com.presetcam.domain.retouch.SkinMaskStore
import com.presetcam.domain.retouch.FaceLandmarks
import com.presetcam.domain.retouch.RgbImage
import java.io.Closeable
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.isActive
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

class RenderResult(val bitmap: Bitmap, val faces: List<FaceLandmarks>, val frame: Frame, val reports: List<StepReport>)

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
    /** False for the self-test, which promises never to download: a missing mask model is reported, not fetched. */
    private val allowDownloads: Boolean = true,
) : Closeable {
    // A delayed idle check must not keep the thread (and this editor) alive after close().
    private val aiExecutor = java.util.concurrent.ScheduledThreadPoolExecutor(1) { r -> Thread(r, "presetcam-ai") }.apply {
        executeExistingDelayedTasksAfterShutdownPolicy = false
        removeOnCancelPolicy = true
    }
    private val aiThread = aiExecutor.asCoroutineDispatcher()
    private val openModels = mutableMapOf<String, LiteRtTileModel>()
    private val openErasers = mutableMapOf<String, LiteRtInpaintModel>()

    /**
     * Closes every open model once none has run for [MODEL_IDLE_MS] since the last run ended. An
     * open model keeps its weights and GPU buffers: in the Dec 25 phone run the four AI tools added
     * 226 MB of native memory that stayed for the remaining 400 cases. The compiled-program cache
     * keeps the next open quick. Used on the AI thread only.
     */
    private val idle = com.presetcam.domain.ai.IdleClose(MODEL_IDLE_MS) { System.currentTimeMillis() }

    /** Runs [block] on the AI thread as one model run, for the idle close. */
    private suspend fun <T> onAiThread(block: suspend kotlinx.coroutines.CoroutineScope.() -> T): T = withContext(aiThread) {
        idle.begin()
        try {
            block()
        } finally {
            if (idle.end()) scheduleIdleCheck(MODEL_IDLE_MS)
        }
    }

    private fun scheduleIdleCheck(delayMs: Long) {
        runCatching {
            aiExecutor.schedule({
                val next = idle.check()
                when {
                    next == com.presetcam.domain.ai.IdleClose.CLOSE -> if (openModels.isNotEmpty() || openErasers.isNotEmpty()) {
                        closeOpenModels()
                        diagnostics.event(TAG, "AI models closed after ${MODEL_IDLE_MS / 1000} s unused")
                    }
                    next > 0 -> scheduleIdleCheck(next)
                }
            }, delayMs, java.util.concurrent.TimeUnit.MILLISECONDS)
        }
    }

    /** Closes every open model. Call on the AI thread. */
    private fun closeOpenModels() {
        openModels.values.forEach { runCatching { it.close() } }
        openModels.clear()
        openErasers.values.forEach { runCatching { it.close() } }
        openErasers.clear()
    }

    /** Compiled GPU programs, so a model's second open skips the slow shader build. */
    private val gpuCache = File(context.noBackupFilesDir, "gpu-cache")
    private val faceFinder = FaceFinder()
    private val segmenter = SegmentationRunner(context, diagnostics)

    /**
     * Gets the AI model behind [area] (Subject, Sky, People…) onto the phone the first time it is
     * picked. Null when it is ready, otherwise why not.
     */
    suspend fun prepareArea(area: EditArea, progress: (Float) -> Unit = {}): String? =
        if (area.isAi) prepareMasks(area.kinds, progress) else null

    /** [SegmentationRunner.prepare], or, where downloads are off, a note when a model isn't on the phone. */
    private suspend fun prepareMasks(kinds: Collection<com.presetcam.domain.mask.SegmentKind>, progress: (Float) -> Unit = {}): String? =
        if (allowDownloads) segmenter.prepare(kinds, progress) else NO_DOWNLOAD

    init {
        com.presetcam.ai.NpuSupport.init(context)
    }

    /** The photo at [uri], upright (EXIF rotation applied), as a mutable ARGB_8888 bitmap. */
    suspend fun load(uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        loadOwnRaw(uri)?.also { wideSources.remove(uri) } ?: loadDecoded(uri)
    }

    private val wideSources: MutableSet<Uri> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    /**
     * Spec B-08: a DNG developed by PresetCam's own RAW developer, when that lab switch is on.
     * Null (the phone's decoder is used) when the switch is off, the file is not a plain Bayer
     * DNG, it carries no colour matrix, or it is too large.
     */
    private fun loadOwnRaw(uri: Uri): Bitmap? {
        if (!com.presetcam.data.LabFlags(context).ownRawDeveloper) return null
        val resolver = context.contentResolver
        val type = resolver.getType(uri)
        if (type != "image/x-adobe-dng" && uri.lastPathSegment?.endsWith(".dng", ignoreCase = true) != true) return null
        return try {
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val dng = com.presetcam.domain.raw.RawDng.parse(bytes) ?: return null
            if (dng.width.toLong() * dng.height > MAX_SOURCE_PIXELS) return null
            val started = android.os.SystemClock.elapsedRealtime()
            val developed = com.presetcam.domain.raw.RawDevelop.develop(dng) ?: return null
            val bitmap = Bitmap.createBitmap(developed.width, developed.height, Bitmap.Config.ARGB_8888)
            bitmap.setPixels(developed.argb, 0, developed.width, 0, 0, developed.width, developed.height)
            diagnostics.event(TAG, "DNG developed by Lumora in ${android.os.SystemClock.elapsedRealtime() - started} ms")
            bitmap
        } catch (e: java.io.IOException) {
            diagnostics.warn(TAG, "Own RAW developer failed, using the phone's decoder: ${e.message}")
            null
        } catch (e: OutOfMemoryError) {
            diagnostics.warn(TAG, "Own RAW developer ran out of memory, using the phone's decoder")
            null
        }
    }

    private fun loadDecoded(uri: Uri): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        var wide = false
        val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = true
            // A Display P3 photo (iPhone, Pixel) keeps its P3 values, labelled sRGB while it is
            // edited and Display P3 again on screen and in the saved file (R-052); converting it
            // to sRGB here clipped its most saturated colours.
            val target = WorkingGamut.decodeTo(info.colorSpace)
            wide = target == WorkingGamut.P3
            decoder.setTargetColorSpace(target)
            val pixels = info.size.width.toLong() * info.size.height
            if (pixels > MAX_SOURCE_PIXELS) {
                val k = kotlin.math.sqrt(MAX_SOURCE_PIXELS.toDouble() / pixels)
                decoder.setTargetSize((info.size.width * k).toInt(), (info.size.height * k).toInt())
            }
        }.let { if (it.config == Bitmap.Config.ARGB_8888) it else it.copy(Bitmap.Config.ARGB_8888, true).also { _ -> it.recycle() } }
        val upright = if (isDng(uri)) uprightDng(uri, decoded) else decoded
        if (wide) wideSources.add(uri) else wideSources.remove(uri)
        return WorkingGamut.asWorking(upright)
    }

    /** True when the photo at [uri], as last loaded, holds Display P3 values (R-052). */
    fun isWideGamut(uri: Uri): Boolean = uri in wideSources

    private fun isDng(uri: Uri): Boolean =
        context.contentResolver.getType(uri) == "image/x-adobe-dng" || uri.lastPathSegment?.endsWith(".dng", ignoreCase = true) == true

    /**
     * The platform decoder ignores a DNG's Orientation tag (R15: an edited DNG exported sideways next to
     * the camera's JPEG). Reads the tag and turns [decoded] upright when it is not yet.
     */
    private fun uprightDng(uri: Uri, decoded: Bitmap): Bitmap {
        val orientation = try {
            context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        } catch (e: java.io.IOException) {
            diagnostics.warn(TAG, "DNG orientation unreadable: ${e.message.orEmpty()}")
            null
        } ?: return decoded
        val fix = com.presetcam.domain.raw.DecodedOrientation.correction(orientation, decoded.width, decoded.height) ?: return decoded
        val matrix = android.graphics.Matrix().apply {
            if (fix.mirror) postScale(-1f, 1f)
            postRotate(fix.degrees.toFloat())
        }
        val upright = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        val mutable = if (upright.isMutable) upright else upright.copy(Bitmap.Config.ARGB_8888, true).also { upright.recycle() }
        if (mutable !== decoded) decoded.recycle()
        diagnostics.event(TAG, "DNG turned upright: orientation $orientation (${fix.degrees} degrees${if (fix.mirror) ", mirrored" else ""})")
        return mutable
    }

    /** A copy of [bitmap] no longer than [longSide], for fast previews. */
    fun downscale(bitmap: Bitmap, longSide: Int): Bitmap {
        val k = min(1f, longSide.toFloat() / max(bitmap.width, bitmap.height))
        if (k >= 1f) return bitmap.copy(Bitmap.Config.ARGB_8888, true)
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * k).roundToInt(), (bitmap.height * k).roundToInt(), true)
    }

    /** As [findFaces], on a smaller copy of a very large photo, with the faces scaled back to it. */
    suspend fun findFacesOnLarge(bitmap: Bitmap): List<FaceLandmarks> {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= FACE_CHECK_LONG_SIDE) return findFaces(bitmap)
        val small = downscale(bitmap, FACE_CHECK_LONG_SIDE)
        val back = bitmap.width.toFloat() / small.width
        return try {
            findFaces(small).map { FaceFinder.scaled(it, back) }
        } finally {
            if (small !== bitmap) small.recycle()
        }
    }

    suspend fun findFaces(bitmap: Bitmap): List<FaceLandmarks> = runCatching { faceFinder.find(bitmap) }.getOrElse {
        diagnostics.warn(TAG, "Face detection failed: ${it.message}")
        emptyList()
    }

    /**
     * Renders [steps] onto a copy of [base]. [frame] says where [base] sits in the original
     * photo (brush strokes are stored in original pixels), and [faces] are in [base] pixels.
     * [models] holds the installed model for each AI task; a step whose model is missing is
     * skipped with a note.
     */
    suspend fun render(
        base: Bitmap,
        frame: Frame,
        faces: List<FaceLandmarks>,
        steps: List<EditStep>,
        models: Map<ModelTask, AcceptedModel>,
        checkIdentity: Boolean,
        upscaleLongSide: Int = Int.MAX_VALUE,
        progress: (String, Float) -> Unit = { _, _ -> },
    ): RenderResult {
        var current = base.copy(Bitmap.Config.ARGB_8888, true)
        var currentFaces = faces
        var currentFrame = frame.withPhotoSizeOf(base.width, base.height)
        // AI areas are found on the unedited photo, so the mask doesn't move as the edit changes.
        val segmentBase = base
        val segmentFrame = currentFrame
        val reports = mutableListOf<StepReport>()
        // The steps so far that moved pixels or filled them with other content: Contour's skin
        // masks are read on the photo as those steps left it, not on the unedited one.
        val moved = ArrayList<EditStep>()
        steps.forEachIndexed { index, step ->
            val label = "${index + 1}/${steps.size} ${step.tool.label}"
            currentCoroutineContext().ensureActive()
            if (step.isNoOp) {
                reports += StepReport(step.tool.name, step.intensity, false, "No change")
                return@forEachIndexed
            }
            if (step.tool.changesWhereSkinIs) moved += step
            if (step.tool.builtIn) {
                progress(label, 0f)
                val bitmap = current
                val stepFrame = currentFrame
                reports += withContext(Dispatchers.Default) {
                    if (step.tool == EditTool.LENS_BLUR) applyLensBlur(bitmap, step, segmentBase) else applyFill(bitmap, stepFrame, step)
                }
                return@forEachIndexed
            }
            if (step.tool.kind == ToolKind.AI) {
                val task = requireNotNull(step.tool.modelTask)
                val model = models[task]
                if (model == null) {
                    reports += StepReport(step.tool.name, step.intensity, false, "Model not downloaded")
                    return@forEachIndexed
                }
                if (task == ModelTask.INPAINT) {
                    progress(label, 0f)
                    reports += applyErase(current, currentFrame, step, model)
                    return@forEachIndexed
                }
                // The preview asks for an upscaler's output no larger than the screen needs: the model
                // then runs on a smaller copy, in seconds rather than minutes, and the preview stays
                // light to develop. The save still upscales the full photo.
                val shrink = if (model.scale > 1) {
                    min(1f, upscaleLongSide.toFloat() / (max(current.width, current.height) * model.scale))
                } else {
                    1f
                }
                val input = if (shrink < 1f) downscale(current, (max(current.width, current.height) * shrink).roundToInt()) else current
                val inputFaces = if (shrink < 1f) currentFaces.map { FaceFinder.scaled(it, shrink) } else currentFaces
                val outcome = applyModel(input, inputFaces, step, model, checkIdentity) { f -> progress(label, f) }
                if (input !== current) input.recycle()
                reports += outcome.report
                if (outcome.bitmap != null) {
                    current.recycle()
                    current = outcome.bitmap
                    currentFaces = outcome.faces
                    currentFrame = currentFrame.scaledBy(shrink * model.scale)
                }
                return@forEachIndexed
            }
            progress(label, 0f)
            val bitmap = current
            val stepFrame = currentFrame
            val stepFaces = currentFaces
            reports += withContext(Dispatchers.Default) {
                when {
                    step.needsFace && step.tool == EditTool.RELIGHT -> applyPortrait(bitmap, stepFaces, step, peopleFor(segmentBase))
                    step.needsFace && step.tool == EditTool.CONTOUR -> {
                        val skin = if (moved.isEmpty()) contourSkin(segmentBase, segmentBase, bitmap, stepFaces, step) else contourSkin(MovedPhoto(PhotoRef(segmentBase), moved.toList()), bitmap, bitmap, stepFaces, step)
                        applyPortrait(bitmap, stepFaces, step, skin = skin)
                    }
                    step.needsFace -> applyPortrait(bitmap, stepFaces, step)
                    step.tool.kind == ToolKind.ADJUST -> applyAdjust(bitmap, stepFrame, step, segmentBase, segmentFrame)
                    step.tool.kind == ToolKind.RESHAPE -> applyLiquify(bitmap, stepFrame, step)
                    else -> applyPainted(bitmap, stepFrame, stepFaces, step)
                }
            }
        }
        return RenderResult(current, currentFaces, currentFrame, reports)
    }

    /** A rectangle of [bitmap] in its own pixels. */
    private class Region(val left: Int, val top: Int, val width: Int, val height: Int)

    /** The bitmap area the paint strokes of [step] cover, grown by [extra] output pixels. */
    private fun paintedRegion(bitmap: Bitmap, frame: Frame, step: EditStep, radii: Float, extra: Int): Region? {
        val box = BrushMask.bounds(step.strokes, radii) ?: return null
        val left = max(0, floor(frame.toOutputX(box.left)).toInt() - extra)
        val top = max(0, floor(frame.toOutputY(box.top)).toInt() - extra)
        val right = min(bitmap.width, ceil(frame.toOutputX(box.right)).toInt() + extra)
        val bottom = min(bitmap.height, ceil(frame.toOutputY(box.bottom)).toInt() + extra)
        if (right - left < 2 || bottom - top < 2) return null
        return Region(left, top, right - left, bottom - top)
    }

    private fun read(bitmap: Bitmap, r: Region): Pair<IntArray, RgbImage> {
        val pixels = IntArray(r.width * r.height)
        bitmap.getPixels(pixels, 0, r.width, r.left, r.top, r.width, r.height)
        val n = pixels.size
        val image = RgbImage(
            Plane(r.width, r.height, FloatArray(n) { ((pixels[it] shr 16) and 0xFF) * INV_255 }),
            Plane(r.width, r.height, FloatArray(n) { ((pixels[it] shr 8) and 0xFF) * INV_255 }),
            Plane(r.width, r.height, FloatArray(n) { (pixels[it] and 0xFF) * INV_255 }),
        )
        return pixels to image
    }

    /** Writes rows [fromRow] until [toRow] of [image] back into [bitmap] at [r]. */
    private fun write(bitmap: Bitmap, r: Region, pixels: IntArray, image: RgbImage, fromRow: Int = 0, toRow: Int = r.height) {
        for (y in fromRow until toRow) {
            for (x in 0 until r.width) {
                val i = y * r.width + x
                pixels[i] = com.presetcam.ai.rgb(image.r.values[i], image.g.values[i], image.b.values[i])
            }
        }
        bitmap.setPixels(pixels, fromRow * r.width, r.width, r.left, r.top + fromRow, r.width, toRow - fromRow)
    }

    /** Auto portrait and reshape tools: on each face, through the tool's own masks. */
    /**
     * The People mask of the unedited photo for tools that light or shape around a person, or null
     * when the mask model can't be had (the tool then stays on the face).
     */
    private suspend fun peopleFor(base: Bitmap): com.presetcam.domain.image.Plane? {
        val kind = com.presetcam.domain.mask.SegmentKind.PEOPLE
        return runCatching {
            segmenter.planes(base, listOf(kind))[kind]
                ?: if (prepareMasks(listOf(kind)) == null) segmenter.planes(base, listOf(kind))[kind] else null
        }.onFailure { diagnostics.warn(TAG, "People mask unavailable: ${it.message.orEmpty()}") }.getOrNull()
    }

    /** [plane] (any size, covering the whole photo) sampled for the crop [r] of [bitmap]. */
    private fun cropPlane(plane: com.presetcam.domain.image.Plane, bitmap: Bitmap, r: Region): com.presetcam.domain.image.Plane {
        val sx = plane.width.toFloat() / bitmap.width
        val sy = plane.height.toFloat() / bitmap.height
        return com.presetcam.domain.image.Plane(r.width, r.height, FloatArray(r.width * r.height) { i ->
            plane.sample((r.left + i % r.width + 0.5f) * sx - 0.5f, (r.top + i / r.width + 0.5f) * sy - 0.5f)
        })
    }

    /** The crop a portrait tool works on for [face]: the face box and a margin around it. */
    private fun portraitRegion(bitmap: Bitmap, face: FaceLandmarks, step: EditStep): Region? {
        val b = face.bounds
        val margin = if (step.tool.name in WIDE_CROP) WIDE_MARGIN else CROP_MARGIN
        val mx = b.width * margin
        val my = b.height * margin
        val left = max(0, (b.left - mx).roundToInt())
        val top = max(0, (b.top - my).roundToInt())
        val right = min(bitmap.width, (b.right + mx).roundToInt())
        val bottom = min(bitmap.height, (b.bottom + my).roundToInt())
        if (right - left < 2 || bottom - top < 2) return null
        return Region(left, top, right - left, bottom - top)
    }

    /**
     * A photo's identity for the skin store: the same bitmap object with unchanged pixels. Held
     * weakly, so a kept mask never keeps a photo alive, and two photos can never share masks.
     */
    private class PhotoRef(bitmap: Bitmap) {
        private val ref = java.lang.ref.WeakReference(bitmap)
        private val generation = bitmap.generationId
        private val identity = System.identityHashCode(bitmap)

        /** Equal refs name one live bitmap at one pixel generation; the identity hash only rejects early. */
        override fun equals(other: Any?): Boolean =
            other is PhotoRef && identity == other.identity && generation == other.generation && sameLiveBitmap(other)

        override fun hashCode(): Int = identity * 31 + generation

        /** A collected bitmap equals nothing, so a stale ref never matches a new photo at a reused address. */
        private fun sameLiveBitmap(other: PhotoRef): Boolean {
            val mine = ref.get() ?: return false
            return mine === other.ref.get()
        }
    }

    /**
     * The photo [photo] after the pixel-moving [steps] (Slim, reshape, Body slim, eraser, Heal,
     * Remove) that ran before a Contour: its skin masks are kept apart from the unedited photo's,
     * and change only when one of those steps does, not when Contour's own slider moves.
     */
    private data class MovedPhoto(val photo: PhotoRef, val steps: List<EditStep>)

    /** Face and body skin per face crop, kept for the editing session (see [SkinMaskStore]). */
    private val skinMasks = SkinMaskStore(capacity = 4)
    private val skinMasksLock = kotlinx.coroutines.sync.Mutex()

    /**
     * Face skin, body skin and hair (Selfie Multiclass) for Contour. The model runs on each face's
     * own crop of [base], so the face fills the model's input instead of a few dozen of its
     * pixels, and only once per face for the photo [photo]: every later render (each slider move)
     * reads the kept masks. [base] is the unedited photo, or, when a step before Contour moved
     * pixels (Slim, a reshape, Body slim) or filled them (eraser, Heal, Remove), the photo as those
     * steps left it, kept under [photo] = that photo and those steps, so the mask always fits the
     * pixels Contour shades. Where two faces' crops overlap, the larger mask value is used. A face
     * whose mask can't be had (model not on the phone and downloads off, or no connection) is left
     * out, and Contour then finds skin by colour and says so in its note.
     */
    private suspend fun contourSkin(photo: Any, base: Bitmap, bitmap: Bitmap, faces: List<FaceLandmarks>, step: EditStep): Map<FaceLandmarks, PortraitTools.SkinParts> {
        val faceKind = com.presetcam.domain.mask.SegmentKind.FACE_SKIN
        val bodyKind = com.presetcam.domain.mask.SegmentKind.BODY_SKIN
        val hairKind = com.presetcam.domain.mask.SegmentKind.HAIR
        val kinds = listOf(faceKind, bodyKind, hairKind)
        val key = if (photo is Bitmap) PhotoRef(photo) else photo
        val sx = base.width.toFloat() / bitmap.width
        val sy = base.height.toFloat() / bitmap.height
        val regions = faces.mapNotNull { f -> portraitRegion(bitmap, f, step)?.let { f to it } }
        fun baseCrop(r: Region): SkinMaskStore.Crop {
            val left = (r.left * sx).toInt().coerceIn(0, base.width - 1)
            val top = (r.top * sy).toInt().coerceIn(0, base.height - 1)
            val right = ((r.left + r.width) * sx).roundToInt().coerceIn(left + 1, base.width)
            val bottom = ((r.top + r.height) * sy).roundToInt().coerceIn(top + 1, base.height)
            return SkinMaskStore.Crop(left, top, right - left, bottom - top)
        }
        val out = HashMap<FaceLandmarks, PortraitTools.SkinParts>()
        skinMasksLock.withLock {
            var ready = true
            val started = System.nanoTime()
            val before = skinMasks.runs
            skinMasks.ensure(key, base.width, base.height, regions.map { baseCrop(it.second) }) { c ->
                val crop = Bitmap.createBitmap(base, c.left, c.top, c.width, c.height)
                try {
                    val planes = runCatching {
                        segmenter.planes(crop, kinds).takeIf { faceKind in it }
                            ?: if (ready && prepareMasks(kinds) == null) segmenter.planes(crop, kinds) else { ready = false; emptyMap() }
                    }.onFailure { diagnostics.warn(TAG, "Skin mask unavailable for Contour: ${it.message.orEmpty()}") }.getOrNull().orEmpty()
                    planes[faceKind]?.let { SkinMaskStore.Entry(c, it, planes[bodyKind], planes[hairKind]) }
                } finally {
                    // Frees the segmenter's buffers even when the edit was cancelled mid-mask.
                    withContext(NonCancellable) { segmenter.forget() }
                    crop.recycle()
                }
            }
            if (skinMasks.runs > before) {
                diagnostics.event(TAG, "Contour skin masks: ${skinMasks.runs - before} face(s) in ${(System.nanoTime() - started) / 1_000_000} ms")
            }
            for ((face, r) in regions) {
                val skin = skinMasks.skinFor(key, base.width, base.height, baseCrop(r), r.width, r.height) ?: continue
                out[face] = PortraitTools.SkinParts(skin.face, skin.body, skin.hair)
            }
        }
        return out
    }

    /** Face and body skin per face for Dehaze's guard, kept apart from Contour's (other crops). */
    private val guardMasks = SkinMaskStore(capacity = 2)

    /**
     * Where [bitmap]'s people's skin is, for Dehaze's skin guard
     * ([com.presetcam.domain.develop.DevelopAnalysis.skinGuard]): the skin model's face and body
     * skin on each face's wide crop (the face, neck and shoulders), over the whole photo at the
     * guard's own size ([SkinMaskStore.guardFor]). The model runs once per face of this bitmap;
     * later calls read the kept masks. Null with no face, or when the model can't run (not on the
     * phone and downloads off): Dehaze then tells skin by its colour alone, as before.
     */
    suspend fun dehazeSkinGuard(bitmap: Bitmap, faces: List<FaceLandmarks>): com.presetcam.domain.image.Plane? {
        if (faces.isEmpty()) return null
        val faceKind = com.presetcam.domain.mask.SegmentKind.FACE_SKIN
        val bodyKind = com.presetcam.domain.mask.SegmentKind.BODY_SKIN
        val kinds = listOf(faceKind, bodyKind)
        val key = PhotoRef(bitmap)
        val crops = faces.mapNotNull { f ->
            val b = f.bounds
            val left = max(0, (b.left - b.width * WIDE_MARGIN).roundToInt())
            val top = max(0, (b.top - b.height * WIDE_MARGIN).roundToInt())
            val right = min(bitmap.width, (b.right + b.width * WIDE_MARGIN).roundToInt())
            val bottom = min(bitmap.height, (b.bottom + b.height * (WIDE_MARGIN + GUARD_BELOW)).roundToInt())
            if (right - left < 2 || bottom - top < 2) null else SkinMaskStore.Crop(left, top, right - left, bottom - top)
        }
        return skinMasksLock.withLock {
            var ready = true
            val started = System.nanoTime()
            val before = guardMasks.runs
            guardMasks.ensure(key, bitmap.width, bitmap.height, crops) { c ->
                val crop = Bitmap.createBitmap(bitmap, c.left, c.top, c.width, c.height)
                try {
                    val planes = runCatching {
                        segmenter.planes(crop, kinds).takeIf { faceKind in it }
                            ?: if (ready && prepareMasks(kinds) == null) segmenter.planes(crop, kinds) else { ready = false; emptyMap() }
                    }.onFailure { diagnostics.warn(TAG, "Skin mask unavailable for Dehaze: ${it.message.orEmpty()}") }.getOrNull().orEmpty()
                    planes[faceKind]?.let { SkinMaskStore.Entry(c, it, planes[bodyKind]) }
                } finally {
                    // Frees the segmenter's buffers even when the edit was cancelled mid-mask.
                    withContext(NonCancellable) { segmenter.forget() }
                    crop.recycle()
                }
            }
            if (guardMasks.runs > before) {
                diagnostics.event(TAG, "Dehaze skin masks: ${guardMasks.runs - before} face(s) in ${(System.nanoTime() - started) / 1_000_000} ms")
            }
            guardMasks.guardFor(key, bitmap.width, bitmap.height)
        }
    }

    private fun applyPortrait(
        bitmap: Bitmap,
        faces: List<FaceLandmarks>,
        step: EditStep,
        people: com.presetcam.domain.image.Plane? = null,
        skin: Map<FaceLandmarks, PortraitTools.SkinParts>? = null,
    ): StepReport {
        if (faces.isEmpty()) return StepReport(step.tool.name, step.intensity, false, "No face found")
        var applied = 0
        var note: String? = null
        var detail: String? = null
        faces.forEach { face ->
            val region = portraitRegion(bitmap, face, step) ?: return@forEach
            val local = face.translated(-region.left.toFloat(), -region.top.toFloat())
            val (pixels, image, result) = portraitWithMemoryFallback(bitmap, region, local, step, people?.let { cropPlane(it, bitmap, region) }, skin?.get(face))
            if (!result.applied || pixels == null || image == null) {
                note = result.note
                return@forEach
            }
            write(bitmap, region, pixels, image)
            applied++
            result.note?.let { detail = it }
        }
        val done = if (applied > 0) "$applied of ${faces.size} faces" + (detail?.let { ", $it" } ?: "") else note
        return StepReport(step.tool.name, step.intensity, applied > 0, done)
    }

    private data class PortraitRun(val pixels: IntArray?, val image: RgbImage?, val result: PortraitTools.Result)

    /**
     * Runs one portrait tool on the crop [region]. A tool that runs out of memory (a large face on a
     * 12 MP photo crashed the editor in R1) is retried on a fresh read of the crop at the smallest
     * working size; a tool that cannot work reduced (it moves pixels) reports it instead of crashing.
     */
    private fun portraitWithMemoryFallback(
        bitmap: Bitmap,
        region: Region,
        face: FaceLandmarks,
        step: EditStep,
        people: com.presetcam.domain.image.Plane? = null,
        skin: PortraitTools.SkinParts? = null,
    ): PortraitRun {
        try {
            val (pixels, image) = read(bitmap, region)
            return PortraitRun(pixels, image, PortraitTools.apply(image, face, step, people, skin = skin))
        } catch (e: OutOfMemoryError) {
            val first = PortraitTools.workFactor(face, step)
            val retry = PortraitTools.workFactor(face, step, minFactor = com.presetcam.domain.retouch.ProxyRender.MAX_FACTOR)
            diagnostics.error(TAG, "${step.tool.name} out of memory on a ${region.width}x${region.height} face crop at 1/$first", e)
            if (retry <= first) return PortraitRun(null, null, PortraitTools.Result(false, "Not enough memory for this tool on a face this large"))
            return try {
                // The bitmap is written only after a tool succeeds, so a fresh read is the untouched crop.
                val (pixels, image) = read(bitmap, region)
                PortraitRun(pixels, image, PortraitTools.apply(image, face, step, people, minFactor = retry, skin = skin))
                    .also { diagnostics.event(TAG, "${step.tool.name} retried at 1/$retry after running out of memory") }
            } catch (again: OutOfMemoryError) {
                diagnostics.error(TAG, "${step.tool.name} out of memory again at 1/$retry", again)
                PortraitRun(null, null, PortraitTools.Result(false, "Not enough memory for this tool on a face this large"))
            }
        }
    }

    /** Manual portrait tools: only inside the painted area. */
    private fun applyPainted(bitmap: Bitmap, frame: Frame, faces: List<FaceLandmarks>, step: EditStep): StepReport {
        val brush = step.strokes.filter { !it.erase }.maxOfOrNull { it.radius * frame.scale } ?: 0f
        val region = paintedRegion(bitmap, frame, step, 1f, (brush * 2f).roundToInt() + CONTEXT_PX)
            ?: return StepReport(step.tool.name, step.intensity, false, "Paint over the area first")
        val (pixels, image) = read(bitmap, region)
        val paint = BrushMask.rasterize(step.strokes, frame.shifted(region.left, region.top), region.width, region.height)
        val cx = region.left + region.width / 2f
        val cy = region.top + region.height / 2f
        val face = faces.firstOrNull { cx in it.bounds.left..it.bounds.right && cy in it.bounds.top..it.bounds.bottom }
        val scale = face?.let { it.contours?.faceWidth ?: it.bounds.width } ?: (brush * BRUSH_TO_FACE)
        val result = PortraitTools.applyPainted(image, paint, step, scale, face = face?.translated(-region.left.toFloat(), -region.top.toFloat()))
        if (!result.applied) return StepReport(step.tool.name, step.intensity, false, result.note)
        write(bitmap, region, pixels, image)
        return StepReport(step.tool.name, step.intensity, true, result.note ?: "Painted area")
    }

    /** Manual slimming: pushes pixels along the brush drags. */
    private fun applyLiquify(bitmap: Bitmap, frame: Frame, step: EditStep): StepReport {
        val region = paintedRegion(bitmap, frame, step, LIQUIFY_REACH, CONTEXT_PX)
            ?: return StepReport(step.tool.name, step.intensity, false, "Drag on the photo to push")
        val (pixels, image) = read(bitmap, region)
        Liquify.apply(image, step.strokes, frame.shifted(region.left, region.top), step.amount)
        write(bitmap, region, pixels, image)
        return StepReport(step.tool.name, step.intensity, true, "Pushed by hand")
    }

    /**
     * Adjust tools: the whole photo band by band, or only the painted area. Tools that look at
     * the whole photo (local tone, clarity, dehaze) first average it into a coarse grid, also
     * band by band, so the full-size photo never has to sit in memory as floats.
     */
    private suspend fun applyAdjust(bitmap: Bitmap, frame: Frame, step: EditStep, base: Bitmap, baseFrame: Frame): StepReport {
        if (step.mode == ToolMode.MANUAL) {
            val pad = Adjust.padFor(step.tool, AdjustGeometry(bitmap.width, bitmap.height, frame))
            val region = paintedRegion(bitmap, frame, step, 1f, pad + CONTEXT_PX)
                ?: return StepReport(step.tool.name, step.intensity, false, "Paint over the area first")
            val (pixels, image) = read(bitmap, region)
            val regionFrame = frame.shifted(region.left, region.top)
            val geometry = AdjustGeometry(region.width, region.height, regionFrame)
            val analysis = Adjust.analysisFactor(step.tool, geometry)?.let { f -> GridAverager(region.width, region.height, f).also { it.add(image, 0) }.build() }
            val paint = BrushMask.rasterize(step.strokes, regionFrame, region.width, region.height)
            val noise = if (Adjust.needsNoise(step.tool)) NoiseProfile.of(image) else null
            Adjust.apply(image, Adjust.plan(step.tool, step.amount, geometry, analysis, noise), paint)
            write(bitmap, region, pixels, image)
            return StepReport(step.tool.name, step.intensity, true, "Painted area")
        }
        val w = bitmap.width
        val h = bitmap.height
        val geometry = AdjustGeometry(w, h, frame)
        val analysis = Adjust.analysisFactor(step.tool, geometry)?.let { factor ->
            val grid = GridAverager(w, h, factor)
            var top = 0
            while (top < h) {
                currentCoroutineContext().ensureActive()
                val bottom = min(h, top + BAND_ROWS)
                val (_, band) = read(bitmap, Region(0, top, w, bottom - top))
                grid.add(band, top)
                top = bottom
            }
            grid.build()
        }
        val noise = if (Adjust.needsNoise(step.tool)) noiseProfile(bitmap) else null
        val plan = Adjust.plan(step.tool, step.amount, geometry, analysis, noise)
        // Spec B-49: a region (gradient, oval or tonal range) limits the tool; drawn per band.
        val areaMask = step.area.mask(geometry.photoWidth, geometry.photoHeight)
        val segments = if (step.area.isAi) {
            val planes = segmenter.planes(base, step.area.kinds)
            if (planes.isEmpty()) return StepReport(step.tool.name, step.intensity, false, "The ${step.area.label} mask isn't ready yet")
            val extentW = base.width / baseFrame.scale
            val extentH = base.height / baseFrame.scale
            com.presetcam.domain.mask.SegmentLookup { ref ->
                planes[ref.kind]?.let { com.presetcam.domain.mask.PhotoPlane(it, extentW, extentH, baseFrame.left, baseFrame.top) }
            }
        } else {
            com.presetcam.domain.mask.SegmentLookup.NONE
        }
        // Every band reads its context rows from the untouched photo, so sharpening one band
        // never sees the sharpened rows of the band above it.
        val source = if (plan.pad > 0) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
        try {
            var top = 0
            while (top < h) {
                currentCoroutineContext().ensureActive()
                val bottom = min(h, top + BAND_ROWS)
                val readTop = max(0, top - plan.pad)
                val readBottom = min(h, bottom + plan.pad)
                val region = Region(0, readTop, w, readBottom - readTop)
                val (pixels, image) = read(source, region)
                val bandMask = areaMask?.let { m ->
                    val canvas = com.presetcam.domain.mask.MaskCanvas(frame.shifted(0, readTop), w, readBottom - readTop, geometry.photoWidth, geometry.photoHeight)
                    val sources = com.presetcam.domain.mask.MaskSources(image = if (step.area.needsImage) image else null, segments = segments)
                    com.presetcam.domain.mask.MaskRenderer.render(m, canvas, sources)
                }
                Adjust.apply(image, plan, bandMask, top - readTop, bottom - readTop, 0, readTop)
                write(bitmap, region, pixels, image, top - readTop, bottom - readTop)
                top = bottom
            }
        } finally {
            if (source !== bitmap) source.recycle()
        }
        return StepReport(step.tool.name, step.intensity, true)
    }

    /**
     * Sharpen and Noise reduction measure the photo's own noise first, per brightness and per
     * scale, over the whole photo, so every band uses the same reading and no seam appears
     * where two bands meet. Bands overlap by the filter's context; the sampler skips the rows
     * nearest each band's edges, which the neighbouring band covers.
     */
    private suspend fun noiseProfile(bitmap: Bitmap): NoiseProfile {
        val w = bitmap.width
        val h = bitmap.height
        val overlap = Wavelet.CONTEXT + 1
        val sampler = NoiseSampler()
        var top = 0
        while (top < h) {
            currentCoroutineContext().ensureActive()
            val bottom = min(h, top + BAND_ROWS)
            val readTop = max(0, top - overlap)
            val readBottom = min(h, bottom + overlap)
            val (_, band) = read(bitmap, Region(0, readTop, w, readBottom - readTop))
            sampler.add(band)
            top = bottom
        }
        return sampler.build()
    }

    /**
     * Heal and Remove without a model (Lightroom's Heal and Remove): the stroke plus generous
     * context is filled by [com.presetcam.domain.inpaint.InpaintEngine], patch match with a
     * Poisson tone blend, or healed from the best nearby source for small spots.
     */
    private suspend fun applyFill(bitmap: Bitmap, frame: Frame, step: EditStep): StepReport {
        val box = BrushMask.bounds(step.strokes, 1f) ?: return StepReport(step.tool.name, step.intensity, false, "Paint over the area first")
        val side = max(frame.toOutputX(box.right) - frame.toOutputX(box.left), frame.toOutputY(box.bottom) - frame.toOutputY(box.top))
        val region = paintedRegion(bitmap, frame, step, 1f, max(FILL_MIN_CONTEXT, (side * FILL_CONTEXT).roundToInt()))
            ?: return StepReport(step.tool.name, step.intensity, false, "Paint over the area first")
        val pixels = IntArray(region.width * region.height)
        bitmap.getPixels(pixels, 0, region.width, region.left, region.top, region.width, region.height)
        val paint = BrushMask.rasterize(step.strokes, frame.shifted(region.left, region.top), region.width, region.height)
        val stroke = com.presetcam.domain.inpaint.PlacedMask.fromAlpha(0, 0, region.width, region.height, paint.values, 0.35f)
        val mode = if (step.tool == EditTool.HEAL) com.presetcam.domain.inpaint.InpaintMode.HEAL else com.presetcam.domain.inpaint.InpaintMode.REMOVE
        val job = currentCoroutineContext()
        val result = com.presetcam.domain.inpaint.InpaintEngine().apply(
            pixels, region.width, region.height, stroke,
            com.presetcam.domain.inpaint.InpaintRequest(mode = mode, allowAi = false),
            cancel = { !job.isActive },
        )
        return when (result) {
            is com.presetcam.domain.inpaint.InpaintResult.Refused -> StepReport(step.tool.name, step.intensity, false, result.reason)
            is com.presetcam.domain.inpaint.InpaintResult.Done -> {
                bitmap.setPixels(pixels, 0, region.width, region.left, region.top, region.width, region.height)
                diagnostics.event(TAG, "${step.tool.label}: ${result.method.label} in ${result.millis} ms, match ${(result.quality * 100).roundToInt()} %")
                StepReport(step.tool.name, step.intensity, true, result.note ?: result.method.label, millis = result.millis)
            }
        }
    }

    /**
     * Background blur like a wide-aperture lens: the Subject mask is the focus plane, the rest is
     * pushed back with a little depth from bottom (near) to top (far), and the blur runs on a
     * copy of at most [LENS_BLUR_WORK_PIXELS]; the full-size subject is laid back in sharp.
     */
    private suspend fun applyLensBlur(bitmap: Bitmap, step: EditStep, base: Bitmap): StepReport {
        fun skipped(note: String) = StepReport(step.tool.name, step.intensity, false, note)
        val kind = com.presetcam.domain.mask.SegmentKind.SUBJECT
        var problem: String? = null
        val subject = segmenter.planes(base, listOf(kind))[kind]
            ?: run {
                problem = prepareMasks(listOf(kind))
                if (problem == null) segmenter.planes(base, listOf(kind))[kind] else null
            }
            // No mask model, or it found no one: the faces the editor finds itself mark the person.
            ?: faceSubject(base)
            ?: return skipped(problem ?: "Couldn't find the subject")
        val started = System.currentTimeMillis()
        val k = min(1f, kotlin.math.sqrt(LENS_BLUR_WORK_PIXELS.toFloat() / (bitmap.width.toLong() * bitmap.height)))
        val ww = max(1, (bitmap.width * k).roundToInt())
        val wh = max(1, (bitmap.height * k).roundToInt())
        val work = if (k >= 1f) bitmap else Bitmap.createScaledBitmap(bitmap, ww, wh, true)
        val px = IntArray(ww * wh)
        work.getPixels(px, 0, ww, 0, 0, ww, wh)
        if (work !== bitmap) work.recycle()
        val matte = com.presetcam.domain.image.Raster.upsample(subject, ww, wh).values
        val disparity = FloatArray(ww * wh) { i ->
            val y = i / ww
            val background = LENS_FAR + (LENS_NEAR_GROUND - LENS_FAR) * (y.toFloat() / wh)
            matte[i] * LENS_FOCUS + (1f - matte[i]) * background
        }
        val t = step.intensity / 100f
        val settings = com.presetcam.domain.inpaint.LensBlurSettings(
            fNumber = LENS_F_MAX * (LENS_F_MIN / LENS_F_MAX).pow(t),
            focusDisparity = LENS_FOCUS,
        )
        val job = currentCoroutineContext()
        val result = com.presetcam.domain.inpaint.LensBlur.render(
            com.presetcam.domain.inpaint.InpaintImage.fromArgb(px, ww, wh), disparity, settings, matte, cancel = { !job.isActive },
        )
        // Blurred background scaled up, the full-size photo kept wherever the subject is.
        val blurredSmall = Bitmap.createBitmap(result.image.toArgb(), ww, wh, Bitmap.Config.ARGB_8888)
        val blurred = if (k >= 1f) blurredSmall else Bitmap.createScaledBitmap(blurredSmall, bitmap.width, bitmap.height, true).also { blurredSmall.recycle() }
        val w = bitmap.width
        val h = bitmap.height
        val fullMatte = com.presetcam.domain.image.Raster.upsample(subject, w, h).values
        val sharpRow = IntArray(w)
        val blurRow = IntArray(w)
        for (y in 0 until h) {
            bitmap.getPixels(sharpRow, 0, w, 0, y, w, 1)
            blurred.getPixels(blurRow, 0, w, 0, y, w, 1)
            for (x in 0 until w) {
                val m = fullMatte[y * w + x].coerceIn(0f, 1f)
                if (m >= 0.999f) continue
                val a = sharpRow[x]
                val b = blurRow[x]
                fun mix(shift: Int): Int = (((a shr shift) and 0xFF) * m + ((b shr shift) and 0xFF) * (1f - m)).roundToInt().coerceIn(0, 255)
                sharpRow[x] = (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
            }
            bitmap.setPixels(sharpRow, 0, w, 0, y, w, 1)
        }
        blurred.recycle()
        val millis = System.currentTimeMillis() - started
        diagnostics.event(TAG, "Lens blur f/${String.format(Locale.US, "%.1f", settings.fNumber)} in $millis ms")
        return StepReport(step.tool.name, step.intensity, true, "f/${String.format(Locale.US, "%.1f", settings.fNumber)}", millis = millis)
    }

    /** A person mask from the faces alone, snapped to the photo's edges; null with no face. */
    private suspend fun faceSubject(base: Bitmap): com.presetcam.domain.image.Plane? {
        val faces = findFacesOnLarge(base)
        val coarse = com.presetcam.domain.mask.FaceSubjectMask.of(faces.map { it.bounds }, base.width, base.height) ?: return null
        return withContext(Dispatchers.Default) {
            val k = min(1f, FACE_SUBJECT_GUIDE.toFloat() / max(base.width, base.height))
            val gw = max(1, (base.width * k).roundToInt())
            val gh = max(1, (base.height * k).roundToInt())
            val small = if (k >= 1f) base else Bitmap.createScaledBitmap(base, gw, gh, true)
            val px = IntArray(gw * gh)
            small.getPixels(px, 0, gw, 0, 0, gw, gh)
            if (small !== base) small.recycle()
            val guide = com.presetcam.domain.retouch.RgbImage(
                com.presetcam.domain.image.Plane(gw, gh, FloatArray(px.size) { ((px[it] shr 16) and 0xFF) / 255f }),
                com.presetcam.domain.image.Plane(gw, gh, FloatArray(px.size) { ((px[it] shr 8) and 0xFF) / 255f }),
                com.presetcam.domain.image.Plane(gw, gh, FloatArray(px.size) { (px[it] and 0xFF) / 255f }),
            )
            diagnostics.event(TAG, "Lens blur: subject from ${faces.size} face(s), no mask model")
            com.presetcam.domain.mask.MaskRefine.refineSegmentation(coarse, guide)
        }
    }

    private class ModelOutcome(val bitmap: Bitmap?, val faces: List<FaceLandmarks>, val report: StepReport)

    private fun cacheKey(model: AcceptedModel): String = LiteRtSession.cacheKeyOf(model.spec.id, model.spec.version, model.spec.sha256)

    /** How noisy [bitmap] is at full size, for AI denoise's starting strength. */
    suspend fun measureNoise(bitmap: Bitmap): NoiseReading = withContext(Dispatchers.Default) { NoiseProbe.read(bitmap) }

    /**
     * The object eraser: fills only what the step painted, in place in [bitmap], from a crop
     * around it. Nothing outside the painted area (grown by a few pixels) changes.
     */
    private suspend fun applyErase(bitmap: Bitmap, frame: Frame, step: EditStep, model: AcceptedModel): StepReport {
        fun skipped(note: String) = StepReport(step.tool.name, step.intensity, false, note)
        if (!store.isInstalled(model)) return skipped("Model not downloaded")
        val decision = DeviceGate.decide(model, profiler.profile(), bitmap.width, bitmap.height)
        val backend = when (decision) {
            is GateDecision.Blocked -> return skipped(decision.reason)
            is GateDecision.Allowed -> decision.backend
        }
        val started = System.currentTimeMillis()
        return try {
            onAiThread {
                val eraser = openErasers.getOrPut(model.spec.id) { LiteRtInpaintModel(store.file(model), backend, gpuCache, cacheKey(model)) }
                val outcome = Eraser.erase(bitmap, frame, step, eraser)
                val millis = System.currentTimeMillis() - started
                diagnostics.event(TAG, "${model.spec.id} on ${eraser.backend.label}: ${if (outcome.applied) "filled" else outcome.note} in $millis ms")
                StepReport(step.tool.name, step.intensity, outcome.applied, outcome.note, backend = eraser.backend.label, millis = millis, tiles = 1)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            diagnostics.warn(TAG, "${model.spec.id} failed: ${e.message}")
            skipped("The eraser failed on this phone: ${e.message}")
        }
    }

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
        val compatibility = runCatching { store.compatibility(model) }.getOrElse { return skipped(it.message ?: "Model file is damaged") }
        if (!compatibility.loads) return skipped(compatibility.summary)
        val decision = DeviceGate.decide(model, profiler.profile(), bitmap.width, bitmap.height)
        val allowed = when (decision) {
            is GateDecision.Blocked -> return skipped(decision.reason)
            is GateDecision.Allowed -> decision
        }
        val scale = model.scale
        val output = Bitmap.createBitmap(bitmap.width * scale, bitmap.height * scale, Bitmap.Config.ARGB_8888)
        val started = System.currentTimeMillis()
        // Overlapping windows cross-faded at the seams: NAFNet's channel attention and GAN
        // upscalers give each window slightly different colours, which butted tiles show as lines.
        val plan = BlendTilePlan(bitmap.width, bitmap.height, model.spec.tile, model.spec.pad, BlendTilePlan.defaultOverlap(model.spec.tile, model.spec.pad))
        val weight = RegionMask(faces.map { it.bounds }, step.mask).weight(step.amount)
        val context = currentCoroutineContext()
        // The run's own time, after the model is open, so the whole-photo estimate (R-069) is not
        // inflated by opening the model the first time.
        var runStarted = started
        val (fidelity, backend) = try {
            onAiThread {
                val runner = openModels.getOrPut(model.spec.id) {
                    LiteRtTileModel(store.file(model), model.spec.tile, scale, allowed.backend, model.spec.range, gpuCache, cacheKey(model))
                }
                runStarted = System.currentTimeMillis()
                val report = SeamBlendRunner.run(
                    BitmapSource(bitmap), BitmapSink(output), com.presetcam.domain.ai.ColourAnchoredModel(runner), plan, weight, texture = step.detail / 100f,
                    progress = { done, total -> progress(done.toFloat() / total) },
                    cancelled = { !context.isActive },
                )
                report to runner.backend
            }
        } catch (e: CancelledUpscale) {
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
        val millis = System.currentTimeMillis() - runStarted
        val base = StepReport(step.tool.name, step.intensity, true, backend = backend.label, millis = millis, tiles = plan.tiles, fidelity = fidelity.summary)
        diagnostics.event(TAG, "${model.spec.id} on ${backend.label}: ${plan.tiles} tiles in $millis ms (model opened in ${runStarted - started} ms), ${fidelity.summary}")
        if (!fidelity.passed) {
            output.recycle()
            return ModelOutcome(null, faces, base.copy(applied = false, note = "Kept the photo: the model changed colours or shapes too much"))
        }
        val scaledFaces = faces.map { FaceFinder.scaled(it, scale.toFloat()) }
        if (!checkIdentity || faces.none { it.contours != null }) return ModelOutcome(output, scaledFaces, base)
        val found = findFacesOnLarge(output)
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
     * not touched. Returns the new photo's uri. [reframe], when the edit cropped, rotated or
     * flipped the photo, applies that same change to the original's Ultra HDR gain map, so the
     * brightened highlights stay on the right parts of the picture.
     */
    suspend fun saveCopy(
        bitmap: Bitmap,
        original: Uri,
        summary: String,
        xmp: String? = null,
        reframe: (suspend (Bitmap) -> Bitmap)? = null,
    ): Uri = withContext(Dispatchers.IO) {
        val temp = File(context.cacheDir, "edit-${System.nanoTime()}.jpg")
        try {
            val hdr = attachGainmap(bitmap, original, reframe)
            // A Display P3 photo is written with its P3 profile, so its colours stay as shot (R-052).
            WorkingGamut.labelledWhile(bitmap, isWideGamut(original)) {
                temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            }
            copyExif(original, temp, bitmap.width, bitmap.height, summary)
            // After the EXIF rewrite, which would not keep a segment it does not know. An Ultra HDR
            // file's own XMP (it tells viewers where the gain map is) keeps its fields; ours join
            // the same packet, since readers take only the first XMP segment.
            if (xmp != null) temp.writeBytes(com.presetcam.domain.edit.JpegXmp.merge(temp.readBytes(), xmp))
            if (hdr) checkGainmap(temp)
            publish(temp)
        } finally {
            temp.delete()
        }
    }

    /**
     * Keeps an Ultra HDR photo HDR after editing (One UI's and Google Photos' editors do too): the
     * original's gain map goes onto the edited picture, so its highlights still light up on an HDR
     * screen. Only when the picture still has the original's shape; a crop would misplace it.
     * True when a gain map was attached.
     */
    private suspend fun attachGainmap(bitmap: Bitmap, original: Uri, reframe: (suspend (Bitmap) -> Bitmap)?): Boolean {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        if (bitmap.hasGainmap()) return true
        return try {
            val source = ImageDecoder.createSource(context.contentResolver, original)
            var ratio = 0f
            val small = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                ratio = info.size.width.toFloat() / info.size.height
                val k = min(1f, GAINMAP_PROBE_SIDE.toFloat() / max(info.size.width, info.size.height))
                decoder.setTargetSize(max(1, (info.size.width * k).roundToInt()), max(1, (info.size.height * k).roundToInt()))
            }
            val probeMap = small.gainmap ?: return false
            val gainmap = if (reframe != null) reframed(probeMap, reframe) else probeMap
            val mapRatio = if (reframe != null) gainmap.gainmapContents.width.toFloat() / gainmap.gainmapContents.height else ratio
            val edited = bitmap.width.toFloat() / bitmap.height
            if (kotlin.math.abs(edited - mapRatio) / mapRatio > ASPECT_TOLERANCE) {
                diagnostics.event(TAG, "Ultra HDR not kept: the edit changed the photo's shape")
                return false
            }
            bitmap.gainmap = gainmap
            diagnostics.event(TAG, if (reframe != null) "Ultra HDR kept: gain map cropped and turned with the photo" else "Ultra HDR kept: original gain map attached")
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            diagnostics.warn(TAG, "Gain map not read: ${e.message}")
            false
        }
    }

    /**
     * [map] with the edit's crop and rotation applied to its picture, its HDR settings kept. A
     * single-channel map goes through the warp in its alpha channel and comes back as one channel.
     */
    @androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private suspend fun reframed(map: android.graphics.Gainmap, reframe: suspend (Bitmap) -> Bitmap): android.graphics.Gainmap {
        val contents = map.gainmapContents
        val single = contents.config == Bitmap.Config.ALPHA_8
        val argb = if (single) contents.copy(Bitmap.Config.ARGB_8888, false) else contents
        val framed = reframe(argb)
        val result = if (single) framed.extractAlpha().also { if (framed !== argb) framed.recycle() } else framed
        if (argb !== contents && argb !== framed) argb.recycle()
        return android.graphics.Gainmap(result).apply {
            val min = map.ratioMin
            val max = map.ratioMax
            val gamma = map.gamma
            val epsSdr = map.epsilonSdr
            val epsHdr = map.epsilonHdr
            setRatioMin(min[0], min[1], min[2])
            setRatioMax(max[0], max[1], max[2])
            setGamma(gamma[0], gamma[1], gamma[2])
            setEpsilonSdr(epsSdr[0], epsSdr[1], epsSdr[2])
            setEpsilonHdr(epsHdr[0], epsHdr[1], epsHdr[2])
            displayRatioForFullHdr = map.displayRatioForFullHdr
            minDisplayRatioForHdrTransition = map.minDisplayRatioForHdrTransition
        }
    }

    /** Logs whether the written file still reads as Ultra HDR after the EXIF and XMP rewrites. */
    private fun checkGainmap(file: File) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        val probe = runCatching {
            android.graphics.BitmapFactory.decodeFile(file.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = 16 })
        }.getOrNull()
        if (probe?.hasGainmap() != true) diagnostics.warn(TAG, "Saved edit lost its gain map")
        probe?.recycle()
    }

    /** Copies a finished JPEG into Pictures/PresetCam and returns its gallery address. */
    private fun publish(temp: File): Uri {
        val name = "PC_EDIT_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Lumora")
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
        return uri
    }

    /** What a streamed upscale save gives back: the new photo, or null when it was refused, and the step's report. */
    class StreamedSave(val uri: Uri?, val report: StepReport, val width: Int, val height: Int)

    /**
     * Saves an AI upscale larger than Android can hold as one photo (about 536 MP): the model's
     * blocks go to a JPEG encoder a band of rows at a time, so the full result never sits in
     * memory. [bitmap] is the photo with every other edit already applied; the upscale is the
     * last step. EXIF and XMP are written into the file's header as for any copy.
     */
    suspend fun saveUpscaleStreamed(
        bitmap: Bitmap,
        faces: List<FaceLandmarks>,
        step: EditStep,
        model: AcceptedModel,
        original: Uri,
        summary: String,
        xmp: String?,
        progress: (Float) -> Unit,
    ): StreamedSave {
        val scale = model.scale
        val outW = bitmap.width * scale
        val outH = bitmap.height * scale
        fun refused(note: String) = StreamedSave(null, StepReport(step.tool.name, step.intensity, false, note), outW, outH)
        if (!store.isInstalled(model)) return refused("Model not downloaded")
        val compatibility = runCatching { store.compatibility(model) }.getOrElse { return refused(it.message ?: "Model file is damaged") }
        if (!compatibility.loads) return refused(compatibility.summary)
        val allowed = when (val d = DeviceGate.decide(model, profiler.profile(), bitmap.width, bitmap.height, streamToFile = true)) {
            is GateDecision.Blocked -> return refused(d.reason)
            is GateDecision.Allowed -> d
        }
        val needed = DeviceGate.streamedStorageBytes(outW, outH)
        val free = runCatching { android.os.StatFs(context.cacheDir.path).availableBytes }.getOrDefault(Long.MAX_VALUE)
        if (free < needed) {
            return refused("Not enough free storage for a ${outW.toLong() * outH / 1_000_000} MP photo (about ${needed / (1024 * 1024)} MB needed, ${free / (1024 * 1024)} MB free)")
        }
        val temp = File(context.cacheDir, "upscale-${System.nanoTime()}.jpg")
        val started = System.currentTimeMillis()
        val job = currentCoroutineContext()
        try {
            val segments = withContext(Dispatchers.IO) { headerSegments(original, outW, outH, summary, xmp) }
            val plan = BlendTilePlan(bitmap.width, bitmap.height, model.spec.tile, model.spec.pad, BlendTilePlan.defaultOverlap(model.spec.tile, model.spec.pad))
            val weight = RegionMask(faces.map { it.bounds }, step.mask).weight(step.amount)
            val (fidelity, backend) = onAiThread {
                val runner = openModels.getOrPut(model.spec.id) {
                    LiteRtTileModel(store.file(model), model.spec.tile, scale, allowed.backend, model.spec.range, gpuCache, cacheKey(model))
                }
                temp.outputStream().buffered(1 shl 20).use { out ->
                    StreamingJpegWriter(out, outW, outH, JPEG_QUALITY, segments).use { jpeg ->
                        val sink = JpegRowSink(jpeg, outW, outH)
                        val report = SeamBlendRunner.run(
                            BitmapSource(bitmap), sink, com.presetcam.domain.ai.ColourAnchoredModel(runner), plan, weight, texture = step.detail / 100f,
                            progress = { done, total -> progress(done.toFloat() / total) },
                            cancelled = { !job.isActive },
                        )
                        check(sink.complete) { "The upscale stopped before the last row" }
                        jpeg.finish()
                        report to runner.backend
                    }
                }
            }
            val millis = System.currentTimeMillis() - started
            val base = StepReport(step.tool.name, step.intensity, true, backend = backend.label, millis = millis, tiles = plan.tiles, fidelity = fidelity.summary)
            diagnostics.event(TAG, "${model.spec.id} streamed ${outW}x$outH on ${backend.label}: ${plan.tiles} tiles in $millis ms, ${fidelity.summary}")
            if (!fidelity.passed) {
                return StreamedSave(null, base.copy(applied = false, note = "Kept the photo: the model changed colours or shapes too much"), outW, outH)
            }
            val uri = withContext(Dispatchers.IO) { publish(temp) }
            return StreamedSave(uri, base, outW, outH)
        } catch (e: CancelledUpscale) {
            throw CancellationException("Save cancelled")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            diagnostics.warn(TAG, "${model.spec.id} streamed save failed: ${e.message}")
            return refused("The upscale failed on this phone: ${e.message}")
        } finally {
            temp.delete()
        }
    }

    /** EXIF and XMP for a streamed save, taken from a one-pixel JPEG written the usual way. */
    private fun headerSegments(original: Uri, width: Int, height: Int, summary: String, xmp: String?): ByteArray {
        val probe = File(context.cacheDir, "header-${System.nanoTime()}.jpg")
        // The dot's colour profile (sRGB or Display P3) is one of the segments the streamed photo takes.
        val space = if (isWideGamut(original)) WorkingGamut.P3 else WorkingGamut.SRGB
        val dot = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888, true, space)
        return try {
            probe.outputStream().use { dot.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            copyExif(original, probe, width, height, summary)
            var bytes = probe.readBytes()
            if (xmp != null) bytes = com.presetcam.domain.edit.JpegXmp.insert(bytes, xmp)
            JpegSegments.leadingApp(bytes)
        } finally {
            dot.recycle()
            probe.delete()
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
        out.setAttribute(ExifInterface.TAG_SOFTWARE, "Lumora editor")
        out.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, summary.take(MAX_DESCRIPTION))
        out.saveAttributes()
    }

    override fun close() {
        aiExecutor.execute { closeOpenModels() }
        aiExecutor.shutdown()
        faceFinder.close()
    }

    /** Closes loaded models (on their own thread) so their memory goes back, e.g. after a delete. */
    fun releaseModels() {
        aiExecutor.execute { closeOpenModels() }
    }

    companion object {
        /** Why an AI mask was skipped where downloads are off (the self-test). */
        const val NO_DOWNLOAD: String = "The mask model isn't on this phone (the self-test never downloads)"
        private const val TAG = "Editor"
        private const val GAINMAP_PROBE_SIDE = 2048
        private const val FILL_MIN_CONTEXT = 96
        private const val FILL_CONTEXT = 1.5f
        private const val LENS_BLUR_WORK_PIXELS = 2_500_000
        private const val LENS_FOCUS = 0.85f
        private const val LENS_FAR = 0.15f
        private const val LENS_NEAR_GROUND = 0.45f
        private const val LENS_F_MAX = 8f
        private const val LENS_F_MIN = 1.4f
        private const val ASPECT_TOLERANCE = 0.01f
        private const val CROP_MARGIN = 0.35f
        /** Head size and hair reach well past the face box. */
        private const val WIDE_MARGIN = 0.8f

        /** Dehaze's guard crop reaches this many face heights further down, for the neck and chest. */
        private const val GUARD_BELOW = 0.7f
        private val WIDE_CROP = setOf("HEAD_SIZE", "HAIR", "RELIGHT")
        private const val INV_255 = 1f / 255f
        private const val BAND_ROWS = 256
        /** Extra pixels around a painted area so the tools' filters see real surroundings. */
        private const val CONTEXT_PX = 24
        /** With no face under the brush, a face is guessed at this many brush radii wide. */
        private const val BRUSH_TO_FACE = 6f
        /** How far beyond a drag the push can reach, in brush radii. */
        private const val LIQUIFY_REACH = 1.7f
        private const val JPEG_QUALITY = 95

        /** How long an AI model stays open with nothing running: long enough for a run of edits on one photo. */
        private const val MODEL_IDLE_MS = 90_000L
        private const val MAX_DESCRIPTION = 900
        /**
         * Photos are opened at full size, a 200 MP shot included. Only one bigger than Android can
         * hold as a single photo is decoded smaller.
         */
        private const val MAX_SOURCE_PIXELS = DeviceGate.MAX_OUTPUT_PIXELS
        /** Long side of the guide that snaps the face-built subject mask to the photo. */
        private const val FACE_SUBJECT_GUIDE: Int = 768
        /** Face checks on a bigger result run on a copy this long, then scale back: same answer, far less memory. */
        private const val FACE_CHECK_LONG_SIDE = 6000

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
