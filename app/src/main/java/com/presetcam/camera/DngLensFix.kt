package com.presetcam.camera

import android.content.ContentResolver
import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.params.ColorSpaceTransform
import android.net.Uri
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.raw.DngSensorPatch
import com.presetcam.domain.selftest.DngCheck
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/**
 * Makes each DNG describe the lens that took it (ledger IQ1, see [DngSensorPatch]): CameraX's
 * DngCreator writes the opened logical camera's layout and calibration into every DNG, also when
 * Camera2Interop.setPhysicalCameraId streamed another sensor. Called as each file is saved, before
 * anything reads it, with the lens that was streaming at the shutter press.
 */
internal class DngLensFix(private val context: Context, private val diagnostics: DiagnosticsLog) {
    /** Each physical lens's colour description, read once; null = the lens lists none. */
    private val sensors = HashMap<String, Sensor>()

    /** Lenses whose fix has been logged (one line per lens and app run, not per burst frame). */
    private val logged = HashSet<String>()

    private class Sensor(val value: DngSensorPatch.Sensor?)

    /**
     * Fixes the file at [uri] when it is a DNG from [lensId] that describes another sensor, and says
     * what it found for the self-test (null when the file is no DNG). After the writes the header is
     * read again and planned again: an empty second plan confirms the file now describes the lens.
     */
    fun fix(uri: Uri, lensId: String?): DngCheck? {
        return try {
            if (!isDng(uri)) return null
            withAccess(uri) { file -> check(file, lensId) }
        } catch (e: IOException) {
            diagnostics.warn(TAG, "DNG from lens $lensId keeps the logical camera's colour layout: ${e.message.orEmpty()}")
            DngCheck(lensId, error = e.message ?: "read or write failed")
        } catch (e: SecurityException) {
            diagnostics.warn(TAG, "DNG from lens $lensId keeps the logical camera's colour layout: ${e.message.orEmpty()}")
            DngCheck(lensId, error = e.message ?: "not allowed")
        }
    }

    private fun check(file: Access, lensId: String?): DngCheck? {
        val header = file.read(DngSensorPatch.HEADER_BYTES) ?: return DngCheck(lensId, error = "empty file")
        if (!isTiff(header)) return null
        val size = DngSensorPatch.rawSize(header)
        val base = DngCheck(
            lensId = lensId,
            claimed = DngSensorPatch.claimedLayout(header)?.let(::name),
            rawWidthPx = size?.first ?: 0,
            rawHeightPx = size?.second ?: 0,
        )
        val sensor = lensId?.let(::sensorOf) ?: return base
        val plan = DngSensorPatch.plan(header, sensor)
        if (plan == null) {
            diagnostics.warn(TAG, "DNG from lens $lensId could not be read to check its colour layout")
            return base.copy(error = "header could not be read")
        }
        val checked = base.copy(claimed = name(plan.cfaBefore), lens = name(plan.cfaAfter))
        if (!plan.needed) return checked
        plan.writes.forEach { file.write(it.offset, it.bytes) }
        val again = file.read(DngSensorPatch.HEADER_BYTES)?.let { DngSensorPatch.plan(it, sensor) }
        val verified = again != null && !again.needed
        val first = synchronized(logged) { logged.add(lensId) }
        if (first || !verified) {
            diagnostics.event(
                TAG,
                "DNG from lens $lensId: layout ${name(plan.cfaBefore)} -> ${name(plan.cfaAfter)}, lens's own ${plan.changed.joinToString()}" +
                    if (verified) ", confirmed on reading back" else ", NOT confirmed on reading back",
            )
        }
        return checked.copy(changed = plan.changed, verified = verified)
    }

    private fun sensorOf(lensId: String): DngSensorPatch.Sensor? {
        synchronized(sensors) { sensors[lensId] }?.let { return it.value }
        val read = try {
            context.getSystemService(CameraManager::class.java)?.getCameraCharacteristics(lensId)?.let(::describe)
        } catch (e: IllegalArgumentException) {
            diagnostics.event(TAG, "No colour layout for lens $lensId", e)
            null
        } catch (e: CameraAccessException) {
            diagnostics.event(TAG, "No colour layout for lens $lensId", e)
            null
        }
        synchronized(sensors) { sensors[lensId] = Sensor(read) }
        return read
    }

    private fun describe(c: CameraCharacteristics): DngSensorPatch.Sensor? {
        val cfa = c.get(CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT)?.let(DngSensorPatch::cfaOf) ?: return null
        fun matrix(key: CameraCharacteristics.Key<ColorSpaceTransform>): IntArray? =
            c.get(key)?.let { t -> IntArray(MATRIX_INTS).also { t.copyElements(it, 0) } }
        return DngSensorPatch.Sensor(
            cfa = cfa,
            colorMatrix1 = matrix(CameraCharacteristics.SENSOR_COLOR_TRANSFORM1),
            colorMatrix2 = matrix(CameraCharacteristics.SENSOR_COLOR_TRANSFORM2),
            forwardMatrix1 = matrix(CameraCharacteristics.SENSOR_FORWARD_MATRIX1),
            forwardMatrix2 = matrix(CameraCharacteristics.SENSOR_FORWARD_MATRIX2),
            calibration1 = matrix(CameraCharacteristics.SENSOR_CALIBRATION_TRANSFORM1),
            calibration2 = matrix(CameraCharacteristics.SENSOR_CALIBRATION_TRANSFORM2),
            illuminant1 = c.get(CameraCharacteristics.SENSOR_REFERENCE_ILLUMINANT1),
            illuminant2 = c.get(CameraCharacteristics.SENSOR_REFERENCE_ILLUMINANT2)?.toInt(),
        )
    }

    /** Positional reads and writes on a saved photo, a cache file or a gallery entry. */
    private class Access(private val reader: FileChannel, private val writer: FileChannel) {
        fun read(max: Int): ByteArray? {
            val size = reader.size()
            if (size <= 0L) return null
            val buffer = ByteBuffer.allocate(minOf(max.toLong(), size).toInt())
            while (buffer.hasRemaining()) {
                if (reader.read(buffer, buffer.position().toLong()) < 0) break
            }
            return buffer.array().copyOf(buffer.position())
        }

        /**
         * Positional: neither channel's own position moves, so the two never disagree. No fsync: this
         * runs on the callback's (main) thread, and every later reader goes through the same page cache.
         */
        fun write(offset: Long, bytes: ByteArray) {
            val buffer = ByteBuffer.wrap(bytes)
            var at = offset
            while (buffer.hasRemaining()) at += writer.write(buffer, at)
        }
    }

    /** Runs [block] on [uri] opened for reading and writing; null when it can't be opened that way. */
    private inline fun <T> withAccess(uri: Uri, block: (Access) -> T): T? = when (uri.scheme) {
        ContentResolver.SCHEME_FILE -> uri.path?.let { path ->
            RandomAccessFile(path, "rw").use { file -> block(Access(file.channel, file.channel)) }
        }
        ContentResolver.SCHEME_CONTENT -> context.contentResolver.openFileDescriptor(uri, "rw")?.use { pfd ->
            // A FileOutputStream made from a descriptor does not truncate the file.
            FileInputStream(pfd.fileDescriptor).use { input ->
                FileOutputStream(pfd.fileDescriptor).use { output -> block(Access(input.channel, output.channel)) }
            }
        }
        else -> null
    }

    /** By name or type, before any byte is read: most saved photos are JPEGs. */
    private fun isDng(uri: Uri): Boolean = when (uri.scheme) {
        ContentResolver.SCHEME_FILE -> uri.path?.endsWith(".dng", ignoreCase = true) == true
        ContentResolver.SCHEME_CONTENT -> context.contentResolver.getType(uri) == MIME_DNG
        else -> false
    }

    private fun isTiff(b: ByteArray): Boolean = b.size >= 4 &&
        ((b[0] == II && b[1] == II && b[2] == MAGIC && b[3] == ZERO) || (b[0] == MM && b[1] == MM && b[2] == ZERO && b[3] == MAGIC))

    private fun name(cfa: IntArray): String = cfa.joinToString("") { "RGB"[it].toString() }

    private companion object {
        const val TAG = "CameraEngine"
        const val MATRIX_INTS = 18
        const val MIME_DNG = "image/x-adobe-dng"
        const val II: Byte = 'I'.code.toByte()
        const val MM: Byte = 'M'.code.toByte()
        const val MAGIC: Byte = 42
        const val ZERO: Byte = 0
    }
}
