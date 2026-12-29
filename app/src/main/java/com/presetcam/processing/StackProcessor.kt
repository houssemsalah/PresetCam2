package com.presetcam.processing

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Location
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.capture.BracketPlanner
import com.presetcam.domain.hdr.HighlightGainMap
import com.presetcam.domain.hdr.SceneGainMap
import com.presetcam.domain.image.MemoryBudget
import com.presetcam.domain.stack.ArgbFrame
import com.presetcam.domain.stack.ExposureFusion
import com.presetcam.domain.stack.FocusStack
import com.presetcam.domain.stack.FrameStats
import com.presetcam.domain.stack.MergeReport
import com.presetcam.domain.stack.MultiFrame
import com.presetcam.domain.stack.StackPipeline
import com.presetcam.domain.stack.StackTone
import com.presetcam.domain.stack.SuperResolution
import com.presetcam.domain.stack.TimeStack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.min

/**
 * Turns a burst of in-memory JPEG frames into one photo: decode, align and merge
 * ([StackPipeline]: StackMerger for Smart and Night, ExposureFusion for HDR), then encode a JPEG that keeps
 * the reference frame's EXIF, and save it to the gallery.
 */
class StackProcessor(
    private val context: Context,
    private val diagnostics: DiagnosticsLog,
    private val mergeLog: MergeLog = MergeLog(context),
) {
    /**
     * One captured frame as the camera delivered it. Long bursts (long exposure, astro) keep their
     * JPEGs in cache files instead of memory: [jpeg] then reads the file each time it is needed.
     */
    class Shot private constructor(
        private val bytes: ByteArray?,
        private val file: java.io.File?,
        val rotationDegrees: Int,
        val ev: Float,
    ) {
        constructor(jpeg: ByteArray, rotationDegrees: Int, ev: Float = 0f) : this(jpeg, null, rotationDegrees, ev)

        val jpeg: ByteArray get() = bytes ?: requireNotNull(file).readBytes()

        /** Deletes the cache file of a file-backed frame, and its burst's folder once that is empty. */
        fun discard() {
            val f = file ?: return
            f.delete()
            f.parentFile?.takeIf { it.list()?.isEmpty() == true }?.delete()
        }

        companion object {
            fun inFile(file: java.io.File, rotationDegrees: Int, ev: Float = 0f): Shot = Shot(null, file, rotationDegrees, ev)
        }
    }

    /** Where the merged photo goes and what it carries. */
    class Target(
        val displayName: String,
        val mirror: Boolean,
        val location: Location?,
        /** Save Ultra HDR with a highlight gain map (Android 14+), as Photo mode does. */
        val ultraHdr: Boolean = false,
    )

    sealed interface Result {
        /** [mergeMs] decode, align and merge; [saveMs] encode (with the gain map) and write. Null for a fallback. */
        data class Saved(val uri: Uri, val frames: Int, val note: String?, val mergeMs: Long? = null, val saveMs: Long? = null) : Result
        data class Failed(val reason: String) : Result
    }

    /**
     * One merge at a time: merges run outside the camera's session lock, so a second burst could start
     * merging while the first still held its planes, and two merges at once exhausted the heap (the
     * 16:53 crash of R1 came 30 s after such a merge ran out of memory).
     */
    private val mergeLock = kotlinx.coroutines.sync.Mutex()

    /** [hiRes]: a Smart burst is merged by super-resolution onto a finer grid (the Hi-Res photo size). */
    suspend fun process(mode: MultiFrame, shots: List<Shot>, target: Target, hiRes: Boolean = false, progress: (String) -> Unit): Result {
        if (shots.isEmpty()) return Result.Failed("No frames were captured")
        if (mergeLock.isLocked) progress("Waiting for the previous merge")
        return mergeLock.withLock { processAlone(mode, shots, target, hiRes, progress) }
    }

    private suspend fun processAlone(mode: MultiFrame, shots: List<Shot>, target: Target, hiRes: Boolean, progress: (String) -> Unit): Result {
        val heap = HeapMonitor.start()
        return try {
            val started = System.currentTimeMillis()
            val result = when {
                mode == MultiFrame.HDR -> fuse(shots, progress)
                mode == MultiFrame.FOCUS_STACK -> focusStack(shots, progress)
                mode.isTimeStack -> timeStack(mode, shots, progress)
                else -> stack(mode, shots, hiRes, progress)
            }
            val (merged, reference, note, out) = result
            val report = MergeReport(
                mode = mode,
                epochMs = System.currentTimeMillis(),
                width = merged.width,
                height = merged.height,
                referenceIndex = out.referenceIndex,
                framesCaptured = shots.size,
                framesMerged = out.framesMerged,
                acceptance = out.acceptance,
                frames = out.frames,
                durationMs = System.currentTimeMillis() - started,
                evs = if (mode == MultiFrame.HDR) shots.map { it.ev } else emptyList(),
                note = out.note,
                stages = out.stages,
            )
            out.stages?.let { t ->
                diagnostics.event(TAG, "$mode steps: load ${t.loadMs} ms, add ${t.addMs} ms, waited ${t.waitMs} ms, finish ${t.toneMs} ms, ${t.reusedFrames} frames reused")
            }
            withContext(Dispatchers.IO) { mergeLog.write(report) }
            progress("Saving")
            val saveStarted = System.currentTimeMillis()
            val stops = if (mode == MultiFrame.HDR) HighlightGainMap.HDR_STOPS else HighlightGainMap.DEFAULT_STOPS
            val uri = save(merged, reference, target, stops, result.gainMap) ?: return Result.Failed("The photo could not be saved")
            val saveMs = System.currentTimeMillis() - saveStarted
            diagnostics.event(TAG, "$mode timings: merge ${report.durationMs} ms, encode and save $saveMs ms, ${heap.summary()}")
            Result.Saved(uri, shots.size, note, report.durationMs, saveMs)
        } catch (e: OutOfMemoryError) {
            diagnostics.error(TAG, "$mode merge out of memory (${heap.summary()})", e)
            saveFallback(shots, target, "Saved one frame: not enough memory to merge")
        } catch (e: IOException) {
            diagnostics.event(TAG, "Merge I/O failed", e)
            Result.Failed("The photo could not be saved: ${e.message.orEmpty()}")
        } catch (e: IllegalArgumentException) {
            diagnostics.event(TAG, "Merge failed", e)
            saveFallback(shots, target, "Frames could not be merged: one frame was saved")
        } finally {
            heap.close()
            shots.forEach(Shot::discard)
        }
    }

    /** A job's memory plan for frames of [width] x [height]; [bytes] sizes extra buffers at the plan's scale. */
    private class Budgeted(val plan: MemoryBudget.Plan, val width: Int, val height: Int) {
        val scale: Int get() = plan.scale

        fun bytes(planes: Double): Long = MemoryBudget.bytes(width / scale, height / scale, planes)

        /** Shown with the photo when the merge had to run below full size. */
        val note: String? get() = if (plan.reduced) "Merged at 1/$scale size: not enough memory for full size" else null
    }

    /**
     * Plans [mode]'s merge before any frame is decoded: full size with read-ahead if the heap allows,
     * otherwise without read-ahead, otherwise at half or quarter size ([MemoryBudget.plan]). [planes]
     * is the engine's peak in full-resolution planes.
     */
    private fun budget(mode: MultiFrame, shot: Shot, planes: (prefetch: Boolean) -> Double): Budgeted {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val jpeg = shot.jpeg
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IllegalArgumentException("Frame could not be decoded")
        val w = bounds.outWidth
        val h = bounds.outHeight
        var plan = MemoryBudget.plan(w, h, MemoryBudget.Heap.runtime(), planes = planes)
        if (plan.reduced || !plan.prefetch) {
            // "Used" heap includes garbage not yet collected: collect once and decide again before
            // giving up read-ahead or resolution.
            Runtime.getRuntime().gc()
            plan = MemoryBudget.plan(w, h, MemoryBudget.Heap.runtime(), planes = planes)
        }
        val free = MemoryBudget.Heap.runtime().free
        diagnostics.event(
            TAG,
            "$mode memory plan: ${w}x$h at 1/${plan.scale}, read-ahead ${plan.prefetch}, needs ${MemoryBudget.mb(plan.bytes)} MB, " +
                "free ${MemoryBudget.mb(free)} MB",
        )
        if (plan.reduced) diagnostics.warn(TAG, "$mode merges at 1/${plan.scale} size: ${MemoryBudget.mb(free)} MB free is not enough for full size")
        return Budgeted(plan, w, h)
    }

    /**
     * Long exposure (average), light trails (brightest pixel) and astro (average, then the night
     * finish). Frames are decoded one ahead of the blend, so memory holds two frames and the sums.
     */
    private suspend fun timeStack(mode: MultiFrame, shots: List<Shot>, progress: (String) -> Unit): Merged = coroutineScope {
        val blend = if (mode == MultiFrame.LIGHT_TRAILS) TimeStack.Blend.LIGHTEN else TimeStack.Blend.MEAN
        val budget = budget(mode, shots.first()) { TimeStack.peakPlanes(it) }
        val scale = budget.scale
        val stack = withContext(Dispatchers.Default) { TimeStack(decode(shots.first(), scale), blend) }
        // Read the next frame ahead of the blend when the plan has room for a second frame.
        fun ahead(index: Int) = shots.getOrNull(index)?.takeIf { budget.plan.prefetch }?.let { shot -> async(Dispatchers.Default) { decode(shot, scale) } }
        var next = ahead(1)
        for (n in 1 until shots.size) {
            progress("Merging ${n + 1}/${shots.size}")
            val frame = next?.await() ?: withContext(Dispatchers.Default) { decode(shots[n], scale) }
            next = ahead(n + 1)
            withContext(Dispatchers.Default) { stack.add(frame) }
        }
        val tone = when (mode) {
            MultiFrame.ASTRO -> StackTone.night(stack.frames)
            MultiFrame.LONG_EXPOSURE -> StackTone(shadowLift = 0f, sharpen = LONG_EXPOSURE_SHARPEN)
            else -> StackTone.NONE
        }
        // Astro frames are as long as the sensor allows and can still be darker than the sky
        // needs; the capture marks that on each frame (ev below 0) and the stack makes it up,
        // up to two stops, now that averaging has cut the noise.
        val gain = if (mode == MultiFrame.ASTRO) BracketPlanner.astroGainFromEv(shots.first().ev) else 0f
        val frame = withContext(Dispatchers.Default) { stack.result(tone, gain) }
        val skippedNote = if (stack.skipped > 0) "${stack.skipped} of ${shots.size} frames moved too much and were left out" else null
        val note = listOfNotNull(skippedNote, budget.note).joinToString(". ").ifEmpty { null }
        diagnostics.event(TAG, "$mode blended ${stack.frames} frames, ${stack.skipped} left out")
        Merged(frame, shots.first(), note, StackPipeline.Output(frame, 0, stack.frames, 1f, note))
    }

    /** Focus stack: each part of the photo from the frame where it is sharpest. */
    private suspend fun focusStack(shots: List<Shot>, progress: (String) -> Unit): Merged = withContext(Dispatchers.Default) {
        val budget = budget(MultiFrame.FOCUS_STACK, shots.first()) { FOCUS_STACK_PLANES }
        val stack = FocusStack(decode(shots.first(), budget.scale))
        shots.drop(1).forEachIndexed { n, shot ->
            progress("Merging ${n + 2}/${shots.size}")
            stack.add(decode(shot, budget.scale))
        }
        val frame = stack.result()
        val skippedNote = if (stack.skipped > 0) "${stack.skipped} frames could not be used" else null
        val note = listOfNotNull(skippedNote, budget.note).joinToString(". ").ifEmpty { null }
        diagnostics.event(TAG, "Focus stack merged ${stack.frames} frames")
        Merged(frame, shots.first(), note, StackPipeline.Output(frame, 0, stack.frames, 1f, note))
    }

    /** [gainMap]: an HDR bracket's map from the scene's real brightness (R-010); others get the highlight map. */
    private data class Merged(
        val frame: ArgbFrame,
        val reference: Shot,
        val note: String?,
        val output: StackPipeline.Output,
        val gainMap: HighlightGainMap.Map? = null,
    )

    private suspend fun stack(mode: MultiFrame, shots: List<Shot>, hiRes: Boolean, progress: (String) -> Unit): Merged {
        // The sharpest of the first frames is the reference: it decides the moment and the detail.
        val sharpness = coroutineScope {
            shots.take(StackPipeline.REFERENCE_CANDIDATES).map { async(Dispatchers.Default) { sharpness(it) } }.awaitAll()
        }
        val referenceIndex = StackPipeline.referenceIndex(sharpness)
        // Only the caller decides: it asks for super-resolution where the chart test passed on the lens (IQ3).
        if (mode == MultiFrame.SMART && shots.size > 1 && hiRes) {
            return superResolve(shots, referenceIndex, progress)
        }
        val budget = budget(mode, shots[referenceIndex]) { StackPipeline.peakPlanes(it) }
        val prefetchBytes = budget.bytes(StackPipeline.PREFETCH_PLANES)
        // Checked before every read-ahead with the live heap, not only once at the start.
        val canPrefetch = { budget.plan.prefetch && MemoryBudget.fits(prefetchBytes, MemoryBudget.Heap.runtime()) }
        // Frames are decoded one at a time here (the read-ahead is a single frame), so one bitmap and
        // two pixel arrays serve the whole burst instead of a new 50 MB pair for every frame.
        val reuse = ReusedBitmap()
        val pool = com.presetcam.domain.stack.PixelPool(onClear = reuse::release)
        val out = try {
            StackPipeline.stack(mode, shots.size, referenceIndex, THREADS, progress, canPrefetch, pool) { decodeReusing(shots[it], budget.scale, reuse, pool) }
        } finally {
            pool.clear()
        }
        diagnostics.event(TAG, "$mode merged ${out.framesMerged} frames, reference #$referenceIndex, used ${(out.acceptance * 100).toInt()}%")
        val note = listOfNotNull(out.note, budget.note).joinToString(". ").ifEmpty { null }
        return Merged(out.frame, shots[referenceIndex], note, out.copy(note = note))
    }

    /**
     * Spec B-29 (lab): the burst merged by multi-frame super-resolution onto a finer grid, up to
     * [SuperResolution.MAX_OUTPUT_PIXELS]. Frames are aligned at full resolution to the reference.
     */
    private suspend fun superResolve(shots: List<Shot>, referenceIndex: Int, progress: (String) -> Unit): Merged = withContext(Dispatchers.Default) {
        val started = System.currentTimeMillis()
        val reference = decode(shots[referenceIndex])
        // Every aligned frame stays decoded until the merge, so a long burst can outgrow the heap
        // (R-006): keep only as many frames, nearest the reference, as fit next to the output.
        val scale = SuperResolution.scaleFor(reference.width, reference.height)
        val strips = min(THREADS, 4)
        val fit = SuperResolution.framesThatFit(reference.width, reference.height, shots.size, scale, strips, MemoryBudget.Heap.runtime())
        val kept = SuperResolution.nearest(shots.size, referenceIndex, fit)
        if (kept.size < shots.size) {
            diagnostics.warn(TAG, "Super-resolution keeps ${kept.size} of ${shots.size} frames: memory for the rest is not free")
        }
        progress("Aligning ${kept.size} frames")
        // Each frame is aligned on its own thread (the alignments are independent), but decoded one
        // at a time: a decode briefly holds a 50 MB bitmap and a 50 MB pixel array, and three at
        // once would not fit in the 512 MB heap next to the frames already held.
        val decodeLock = kotlinx.coroutines.sync.Mutex()
        val referenceLuma = reference.luma(SuperResolution.ALIGN_SCALE)
        val others = coroutineScope {
            kept.filter { it != referenceIndex }.map { i ->
                async(Dispatchers.Default) {
                    val frame = decodeLock.withLock { decode(shots[i]) }
                    if (frame.width != reference.width || frame.height != reference.height) null else SuperResolution.Aligned(frame, SuperResolution.align(referenceLuma, frame))
                }
            }.awaitAll().filterNotNull()
        }
        val aligned = System.currentTimeMillis()
        progress("Super-resolution")
        val sigma = FrameStats.noiseSigma(reference.luma(1)) * 255f
        // Four strips at a time: each holds about 12 MB of accumulators, and the heap is capped at 512 MB.
        val merged = SuperResolution.merge(reference, others, scale, sigma, threads = strips)
        val splatted = System.currentTimeMillis()
        // Too little agreement: no measured detail at the larger size, so keep the frames' own size.
        val keepLarge = SuperResolution.keepsLargeSize(merged)
        val frame = if (keepLarge) merged.frame else SuperResolution.shrink(merged.frame, reference.width, reference.height, THREADS)
        val note = if (keepLarge) {
            String.format(java.util.Locale.US, "Super-resolution %.1f× from %d frames (lab)", scale, merged.framesUsed)
        } else {
            "Merged ${merged.framesUsed} frames at the lens's own size: they lined up too little for more detail"
        }
        diagnostics.event(
            TAG,
            "$note, agreement ${(merged.meanAgreement * 100).toInt()}%, align ${aligned - started} ms, splat ${splatted - aligned} ms" +
                if (keepLarge) "" else ", shrink ${System.currentTimeMillis() - splatted} ms",
        )
        Merged(frame, shots[referenceIndex], note, StackPipeline.Output(frame, referenceIndex, merged.framesUsed, merged.meanAgreement, note))
    }

    private suspend fun fuse(shots: List<Shot>, progress: (String) -> Unit): Merged {
        progress("Merging ${shots.size} exposures")
        // Every exposure is held at once, plus the fused output and the small weight planes.
        val budget = budget(MultiFrame.HDR, shots.first()) { shots.size + HDR_EXTRA_PLANES }
        // The exposures decode side by side; the bracket is only three frames.
        val exposures = coroutineScope {
            shots.map { shot -> async(Dispatchers.Default) { ExposureFusion.Exposure(decode(shot, budget.scale), shot.ev) } }.awaitAll()
        }
        val out = StackPipeline.fuse(exposures)
        diagnostics.event(TAG, "HDR fused ${shots.size} exposures ${shots.map { it.ev }}")
        // The lift on HDR screens comes from how bright the scene was in the darker frame (R-010).
        val gainMap = SceneGainMap.forBracket(out.frame, exposures, out.referenceIndex)
        return Merged(out.frame, shots[out.referenceIndex], budget.note, out.copy(note = budget.note), gainMap)
    }

    /** The one bitmap a burst's frames are decoded into, in turn. */
    private class ReusedBitmap {
        private var bitmap: Bitmap? = null

        @Synchronized
        fun take(): Bitmap? = bitmap?.takeIf { !it.isRecycled }.also { bitmap = null }

        @Synchronized
        fun keep(used: Bitmap) {
            if (bitmap !== used) bitmap?.recycle()
            bitmap = used
        }

        @Synchronized
        fun release() {
            bitmap?.recycle()
            bitmap = null
        }
    }

    /**
     * As [decode], but into [reuse]'s bitmap when it fits and into an array from [pool]; a JPEG of
     * another size, or a bitmap the decoder will not reuse, falls back to a fresh decode.
     */
    private fun decodeReusing(shot: Shot, scale: Int, reuse: ReusedBitmap, pool: com.presetcam.domain.stack.PixelPool): ArgbFrame {
        val jpeg = shot.jpeg
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inSampleSize = scale.coerceAtLeast(1)
            inMutable = true
        }
        val spare = reuse.take()
        val bitmap = try {
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, options.apply { inBitmap = spare })
        } catch (e: IllegalArgumentException) {
            // The spare bitmap is too small for this frame: decode into a new one.
            spare?.recycle()
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, options.apply { inBitmap = null })
        } ?: run {
            spare?.takeIf { !it.isRecycled }?.let(reuse::keep)
            throw IllegalArgumentException("Frame could not be decoded")
        }
        if (spare != null && spare !== bitmap) spare.recycle()
        val pixels = pool.take(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val frame = ArgbFrame(bitmap.width, bitmap.height, pixels)
        reuse.keep(bitmap)
        return frame
    }

    /** Decodes [shot] at 1/[scale] of its size per side (the memory plan's working scale). */
    private fun decode(shot: Shot, scale: Int = 1): ArgbFrame {
        val jpeg = shot.jpeg
        val bitmap = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inSampleSize = scale.coerceAtLeast(1)
        }) ?: throw IllegalArgumentException("Frame could not be decoded")
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val frame = ArgbFrame(bitmap.width, bitmap.height, pixels)
        bitmap.recycle()
        return frame
    }

    /** Mean edge strength of a small decode: higher is sharper (less hand shake). */
    private fun sharpness(shot: Shot): Float {
        val bitmap = BitmapFactory.decodeByteArray(shot.jpeg, 0, shot.jpeg.size, BitmapFactory.Options().apply {
            inSampleSize = SHARPNESS_SAMPLE
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }) ?: return 0f
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val luma = ArgbFrame(bitmap.width, bitmap.height, pixels).luma(1)
        bitmap.recycle()
        return FrameStats.gradient(luma).values.average().toFloat()
    }

    private suspend fun save(frame: ArgbFrame, reference: Shot, target: Target, gainStops: Float, gainMap: HighlightGainMap.Map? = null): Uri? = withContext(Dispatchers.IO) {
        val pixels = if (target.mirror) mirrored(frame, reference.rotationDegrees) else frame.pixels
        val bitmap = Bitmap.createBitmap(pixels, frame.width, frame.height, Bitmap.Config.ARGB_8888)
        // Merged photos are Ultra HDR like single ones: the gain map lifts their highlights on HDR screens.
        if (target.ultraHdr && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (gainMap != null) {
                val flipRows = reference.rotationDegrees == ROTATE_90 || reference.rotationDegrees == ROTATE_270
                UltraHdr.attach(bitmap, if (target.mirror) HighlightGainMap.mirrored(gainMap, flipRows) else gainMap)
            } else {
                UltraHdr.attach(bitmap, ArgbFrame(frame.width, frame.height, pixels), gainStops)
            }
        }
        // The pixels are turned upright before writing, so the photo stands the right way in every
        // app, even one that ignores the EXIF orientation (only a lack of memory keeps the tag).
        val upright = try {
            Upright.turned(bitmap, Upright.orientationOf(reference.rotationDegrees))
        } catch (e: OutOfMemoryError) {
            diagnostics.warn(TAG, "Not enough memory to turn the merged photo upright; the EXIF tag turns it")
            null
        }
        val saved = upright ?: bitmap
        val savedRotation = if (upright != null) 0 else reference.rotationDegrees
        val encoded = ByteArrayOutputStream(reference.jpeg.size).use { out ->
            saved.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            out.toByteArray()
        }
        val savedWidth = saved.width
        val savedHeight = saved.height
        saved.recycle()
        val bytes = JpegExif.extract(reference.jpeg)?.let { JpegExif.insert(encoded, it) } ?: encoded
        write(bytes, savedRotation, target, savedWidth, savedHeight)
    }

    /** The sharpest of the first frames (small decodes, so this works even when memory ran out), else the first. */
    private fun sharpestShot(shots: List<Shot>): Shot = try {
        val candidates = shots.take(StackPipeline.REFERENCE_CANDIDATES)
        candidates[StackPipeline.referenceIndex(candidates.map { sharpness(it) })]
    } catch (e: OutOfMemoryError) {
        shots.first()
    }

    private suspend fun saveFallback(shots: List<Shot>, target: Target, note: String): Result = withContext(Dispatchers.IO) {
        val shot = sharpestShot(shots)
        val uri = try {
            write(shot.jpeg, shot.rotationDegrees, target)
        } catch (e: IOException) {
            diagnostics.event(TAG, "Fallback save failed", e)
            null
        }
        if (uri == null) Result.Failed("The photo could not be saved") else Result.Saved(uri, 1, note)
    }

    /** [width]/[height], when given, replace the copied EXIF's pixel size (super-resolution changes it). */
    private fun write(bytes: ByteArray, rotationDegrees: Int, target: Target, width: Int = 0, height: Int = 0): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, target.displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, MIME_JPEG)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Lumora")
            // Hidden from the gallery until the bytes and EXIF are all in, so a merge cut short
            // never shows as a broken photo; MediaStore removes a pending row that is left over.
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        try {
            writeContents(uri, bytes, rotationDegrees, target, width, height)
        } catch (e: IOException) {
            resolver.delete(uri, null, null)
            throw e
        }
        resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        return uri
    }

    private fun writeContents(uri: Uri, bytes: ByteArray, rotationDegrees: Int, target: Target, width: Int, height: Int) {
        val resolver = context.contentResolver
        resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: throw IOException("Photo not writable")
        resolver.openFileDescriptor(uri, "rw")?.use { fd ->
            val exif = ExifInterface(fd.fileDescriptor)
            exif.setAttribute(ExifInterface.TAG_ORIENTATION, orientationOf(rotationDegrees).toString())
            if (width > 0 && height > 0) {
                exif.setAttribute(ExifInterface.TAG_PIXEL_X_DIMENSION, width.toString())
                exif.setAttribute(ExifInterface.TAG_PIXEL_Y_DIMENSION, height.toString())
            }
            target.location?.let { exif.setGpsInfo(it) }
            exif.saveAttributes()
        }
    }

    /** Mirrors the upright picture left-right, in the stored (unrotated) pixel order. */
    private fun mirrored(frame: ArgbFrame, rotationDegrees: Int): IntArray {
        val w = frame.width
        val h = frame.height
        val src = frame.pixels
        val out = IntArray(src.size)
        val flipRows = rotationDegrees == ROTATE_90 || rotationDegrees == ROTATE_270
        for (y in 0 until h) {
            for (x in 0 until w) {
                out[y * w + x] = if (flipRows) src[(h - 1 - y) * w + x] else src[y * w + (w - 1 - x)]
            }
        }
        return out
    }

    private fun orientationOf(degrees: Int): Int = when (((degrees % FULL_TURN) + FULL_TURN) % FULL_TURN) {
        ROTATE_90 -> ExifInterface.ORIENTATION_ROTATE_90
        ROTATE_180 -> ExifInterface.ORIENTATION_ROTATE_180
        ROTATE_270 -> ExifInterface.ORIENTATION_ROTATE_270
        else -> ExifInterface.ORIENTATION_NORMAL
    }

    private companion object {
        const val TAG = "Stack"
        const val MIME_JPEG = "image/jpeg"
        const val JPEG_QUALITY = 95
        const val SHARPNESS_SAMPLE = 8
        /** Focus stack peak: the merged frame, the reference and the frame being added. */
        const val FOCUS_STACK_PLANES = 3.0
        /** HDR peak on top of one plane per exposure: the fused output and its half-resolution weights. */
        const val HDR_EXTRA_PLANES = 1.5
        /** Long exposure keeps static detail crisp after averaging; moving parts stay smooth. */
        const val LONG_EXPOSURE_SHARPEN = 0.15f
        const val ROTATE_90 = 90
        const val ROTATE_180 = 180
        const val ROTATE_270 = 270
        const val FULL_TURN = 360
        val THREADS: Int = max(2, min(8, Runtime.getRuntime().availableProcessors()))
    }
}
