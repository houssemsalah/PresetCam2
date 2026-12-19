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
import com.presetcam.domain.hdr.HighlightGainMap
import com.presetcam.domain.stack.ArgbFrame
import com.presetcam.domain.stack.ExposureFusion
import com.presetcam.domain.stack.FrameStats
import com.presetcam.domain.stack.MergeReport
import com.presetcam.domain.stack.MultiFrame
import com.presetcam.domain.stack.StackPipeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
    /** One captured frame as the camera delivered it. */
    class Shot(val jpeg: ByteArray, val rotationDegrees: Int, val ev: Float = 0f)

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
            val (merged, reference, note, out) = when (mode) {
                MultiFrame.HDR -> fuse(shots, progress)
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
        }
    }

    private data class Merged(val frame: ArgbFrame, val reference: Shot, val note: String?, val output: StackPipeline.Output)

    private suspend fun stack(mode: MultiFrame, shots: List<Shot>, progress: (String) -> Unit): Merged {
        // The sharpest of the first frames is the reference: it decides the moment and the detail.
        val sharpness = coroutineScope {
            shots.take(StackPipeline.REFERENCE_CANDIDATES).map { async(Dispatchers.Default) { sharpness(it) } }.awaitAll()
        }
        val referenceIndex = StackPipeline.referenceIndex(sharpness)
        val out = StackPipeline.stack(mode, shots.size, referenceIndex, THREADS, progress) { decode(shots[it]) }
        diagnostics.event(TAG, "$mode merged ${out.framesMerged} frames, reference #$referenceIndex, used ${(out.acceptance * 100).toInt()}%")
        return Merged(out.frame, shots[referenceIndex], out.note, out)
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
        write(bytes, reference.rotationDegrees, target)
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

    private fun write(bytes: ByteArray, rotationDegrees: Int, target: Target): Uri? {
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
        const val ROTATE_90 = 90
        const val ROTATE_180 = 180
        const val ROTATE_270 = 270
        const val FULL_TURN = 360
        val THREADS: Int = max(2, min(8, Runtime.getRuntime().availableProcessors()))
    }
}
