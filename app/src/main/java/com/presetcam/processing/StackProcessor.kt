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

        /** Deletes the cache file of a file-backed frame. */
        fun discard() {
            file?.delete()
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

    suspend fun process(mode: MultiFrame, shots: List<Shot>, target: Target, progress: (String) -> Unit): Result {
        if (shots.isEmpty()) return Result.Failed("No frames were captured")
        return try {
            val started = System.currentTimeMillis()
            val (merged, reference, note, out) = when {
                mode == MultiFrame.HDR -> fuse(shots, progress)
                mode == MultiFrame.FOCUS_STACK -> focusStack(shots, progress)
                mode.isTimeStack -> timeStack(mode, shots, progress)
                else -> stack(mode, shots, progress)
            }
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
            )
            withContext(Dispatchers.IO) { mergeLog.write(report) }
            progress("Saving")
            val saveStarted = System.currentTimeMillis()
            val stops = if (mode == MultiFrame.HDR) HighlightGainMap.HDR_STOPS else HighlightGainMap.DEFAULT_STOPS
            val uri = save(merged, reference, target, stops) ?: return Result.Failed("The photo could not be saved")
            val saveMs = System.currentTimeMillis() - saveStarted
            diagnostics.event(TAG, "$mode timings: merge ${report.durationMs} ms, encode and save $saveMs ms")
            Result.Saved(uri, shots.size, note, report.durationMs, saveMs)
        } catch (e: OutOfMemoryError) {
            diagnostics.event(TAG, "Merge out of memory", e)
            saveFallback(shots, target, "Not enough memory to merge: the sharpest single frame was saved")
        } catch (e: IOException) {
            diagnostics.event(TAG, "Merge I/O failed", e)
            Result.Failed("The photo could not be saved: ${e.message.orEmpty()}")
        } catch (e: IllegalArgumentException) {
            diagnostics.event(TAG, "Merge failed", e)
            saveFallback(shots, target, "Frames could not be merged: one frame was saved")
        } finally {
            shots.forEach(Shot::discard)
        }
    }

    /**
     * Long exposure (average), light trails (brightest pixel) and astro (average, then the night
     * finish). Frames are decoded one ahead of the blend, so memory holds two frames and the sums.
     */
    private suspend fun timeStack(mode: MultiFrame, shots: List<Shot>, progress: (String) -> Unit): Merged = coroutineScope {
        val blend = if (mode == MultiFrame.LIGHT_TRAILS) TimeStack.Blend.LIGHTEN else TimeStack.Blend.MEAN
        val stack = withContext(Dispatchers.Default) { TimeStack(decode(shots.first()), blend) }
        var next = shots.getOrNull(1)?.let { shot -> async(Dispatchers.Default) { decode(shot) } }
        for (n in 1 until shots.size) {
            progress("Merging ${n + 1}/${shots.size}")
            val frame = requireNotNull(next).await()
            next = shots.getOrNull(n + 1)?.let { shot -> async(Dispatchers.Default) { decode(shot) } }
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
        val note = if (stack.skipped > 0) "${stack.skipped} of ${shots.size} frames moved too much and were left out" else null
        diagnostics.event(TAG, "$mode blended ${stack.frames} frames, ${stack.skipped} left out")
        Merged(frame, shots.first(), note, StackPipeline.Output(frame, 0, stack.frames, 1f, note))
    }

    /** Focus stack: each part of the photo from the frame where it is sharpest. */
    private suspend fun focusStack(shots: List<Shot>, progress: (String) -> Unit): Merged = withContext(Dispatchers.Default) {
        val stack = FocusStack(decode(shots.first()))
        shots.drop(1).forEachIndexed { n, shot ->
            progress("Merging ${n + 2}/${shots.size}")
            stack.add(decode(shot))
        }
        val frame = stack.result()
        val note = if (stack.skipped > 0) "${stack.skipped} frames could not be used" else null
        diagnostics.event(TAG, "Focus stack merged ${stack.frames} frames")
        Merged(frame, shots.first(), note, StackPipeline.Output(frame, 0, stack.frames, 1f, note))
    }

    private data class Merged(val frame: ArgbFrame, val reference: Shot, val note: String?, val output: StackPipeline.Output)

    private suspend fun stack(mode: MultiFrame, shots: List<Shot>, progress: (String) -> Unit): Merged {
        // The sharpest of the first frames is the reference: it decides the moment and the detail.
        val sharpness = coroutineScope {
            shots.take(StackPipeline.REFERENCE_CANDIDATES).map { async(Dispatchers.Default) { sharpness(it) } }.awaitAll()
        }
        val referenceIndex = StackPipeline.referenceIndex(sharpness)
        if (mode == MultiFrame.SMART && shots.size > 1 && com.presetcam.data.LabFlags(context).superResolution) {
            return superResolve(shots, referenceIndex, progress)
        }
        val out = StackPipeline.stack(mode, shots.size, referenceIndex, THREADS, progress) { decode(shots[it]) }
        diagnostics.event(TAG, "$mode merged ${out.framesMerged} frames, reference #$referenceIndex, used ${(out.acceptance * 100).toInt()}%")
        return Merged(out.frame, shots[referenceIndex], out.note, out)
    }

    /**
     * Spec B-29 (lab): the burst merged by multi-frame super-resolution onto a finer grid, up to
     * [SuperResolution.MAX_OUTPUT_PIXELS]. Frames are aligned at full resolution to the reference.
     */
    private suspend fun superResolve(shots: List<Shot>, referenceIndex: Int, progress: (String) -> Unit): Merged = withContext(Dispatchers.Default) {
        val started = System.currentTimeMillis()
        val reference = decode(shots[referenceIndex])
        progress("Aligning ${shots.size} frames")
        // Each frame is aligned on its own thread (the alignments are independent), but decoded one
        // at a time: a decode briefly holds a 50 MB bitmap and a 50 MB pixel array, and three at
        // once would not fit in the 512 MB heap next to the frames already held.
        val decodeLock = kotlinx.coroutines.sync.Mutex()
        val others = coroutineScope {
            shots.indices.filter { it != referenceIndex }.map { i ->
                async(Dispatchers.Default) {
                    val frame = decodeLock.withLock { decode(shots[i]) }
                    if (frame.width != reference.width || frame.height != reference.height) null else SuperResolution.Aligned(frame, SuperResolution.align(reference, frame))
                }
            }.awaitAll().filterNotNull()
        }
        val aligned = System.currentTimeMillis()
        progress("Super-resolution")
        val sigma = FrameStats.noiseSigma(reference.luma(1)) * 255f
        val scale = SuperResolution.scaleFor(reference.width, reference.height)
        // Four strips at a time: each holds about 12 MB of accumulators, and the heap is capped at 512 MB.
        val result = SuperResolution.merge(reference, others, scale, sigma, threads = min(THREADS, 4))
        val note = String.format(java.util.Locale.US, "Super-resolution %.1f× from %d frames (lab)", scale, result.framesUsed)
        diagnostics.event(
            TAG,
            "$note, agreement ${(result.meanAgreement * 100).toInt()}%, align ${aligned - started} ms, splat ${System.currentTimeMillis() - aligned} ms",
        )
        Merged(result.frame, shots[referenceIndex], note, StackPipeline.Output(result.frame, referenceIndex, result.framesUsed, result.meanAgreement, note))
    }

    private suspend fun fuse(shots: List<Shot>, progress: (String) -> Unit): Merged {
        progress("Merging ${shots.size} exposures")
        // The exposures decode side by side; the bracket is only three frames.
        val exposures = coroutineScope {
            shots.map { shot -> async(Dispatchers.Default) { ExposureFusion.Exposure(decode(shot), shot.ev) } }.awaitAll()
        }
        val out = StackPipeline.fuse(exposures)
        diagnostics.event(TAG, "HDR fused ${shots.size} exposures ${shots.map { it.ev }}")
        return Merged(out.frame, shots[out.referenceIndex], null, out)
    }

    private fun decode(shot: Shot): ArgbFrame {
        val bitmap = BitmapFactory.decodeByteArray(shot.jpeg, 0, shot.jpeg.size, BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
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

    private suspend fun save(frame: ArgbFrame, reference: Shot, target: Target, gainStops: Float): Uri? = withContext(Dispatchers.IO) {
        val pixels = if (target.mirror) mirrored(frame, reference.rotationDegrees) else frame.pixels
        val bitmap = Bitmap.createBitmap(pixels, frame.width, frame.height, Bitmap.Config.ARGB_8888)
        // Merged photos are Ultra HDR like single ones: the gain map lifts their highlights on HDR screens.
        if (target.ultraHdr && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            UltraHdr.attach(bitmap, ArgbFrame(frame.width, frame.height, pixels), gainStops)
        }
        val encoded = ByteArrayOutputStream(reference.jpeg.size).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            out.toByteArray()
        }
        bitmap.recycle()
        val bytes = JpegExif.extract(reference.jpeg)?.let { JpegExif.insert(encoded, it) } ?: encoded
        write(bytes, reference.rotationDegrees, target, frame.width, frame.height)
    }

    private suspend fun saveFallback(shots: List<Shot>, target: Target, note: String): Result = withContext(Dispatchers.IO) {
        val shot = shots.first()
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
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/PresetCam")
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return null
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
        return uri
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
        /** Long exposure keeps static detail crisp after averaging; moving parts stay smooth. */
        const val LONG_EXPOSURE_SHARPEN = 0.15f
        const val ROTATE_90 = 90
        const val ROTATE_180 = 180
        const val ROTATE_270 = 270
        const val FULL_TURN = 360
        val THREADS: Int = max(2, min(8, Runtime.getRuntime().availableProcessors()))
    }
}
