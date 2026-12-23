package com.presetcam.ui.gallery

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.exifinterface.media.ExifInterface
import com.presetcam.ui.theme.CamColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * What the viewer's Details sheet shows for a photo or video, as in One UI 9's Gallery: when,
 * the file, the camera and the exposure. Every field is optional: a screenshot or a downloaded
 * picture carries little EXIF, and a row with nothing to say is left out.
 */
data class PhotoDetails(
    val timeMillis: Long,
    val fileName: String?,
    val sizeBytes: Long?,
    val width: Int,
    val height: Int,
    val mimeType: String?,
    val camera: String? = null,
    val lens: String? = null,
    val focalMm: Double? = null,
    val focal35Mm: Int? = null,
    val fNumber: Double? = null,
    val exposureSeconds: Double? = null,
    val iso: Int? = null,
    val exposureBias: Double? = null,
    val flashFired: Boolean? = null,
    val whiteBalanceManual: Boolean? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val software: String? = null,
    val durationMs: Long = 0,
)

/** One labelled line of the sheet. */
data class DetailRow(val label: String, val value: String)

/** Turns [PhotoDetails] into the sheet's lines. Plain Kotlin, so the wording is tested off device. */
object PhotoDetailsFormat {

    fun rows(d: PhotoDetails, locale: Locale = Locale.getDefault()): List<DetailRow> = buildList {
        d.fileName?.let { add(DetailRow("File", it)) }
        val sizeParts = listOfNotNull(
            megapixels(d.width, d.height),
            if (d.width > 0 && d.height > 0) "${d.width} × ${d.height}" else null,
            d.sizeBytes?.takeIf { it > 0 }?.let { fileSize(it, locale) },
        )
        if (sizeParts.isNotEmpty()) add(DetailRow("Size", sizeParts.joinToString("  ·  ")))
        if (d.durationMs > 0) add(DetailRow("Length", duration(d.durationMs)))
        d.mimeType?.let { kind(it) }?.let { add(DetailRow("Type", it)) }
        d.camera?.let { add(DetailRow("Camera", it)) }
        d.lens?.let { add(DetailRow("Lens", it)) }
        val exposure = listOfNotNull(
            d.fNumber?.let { "ƒ/" + trim(it, 1, locale) },
            d.exposureSeconds?.let { shutter(it, locale) },
            d.iso?.let { "ISO $it" },
            focal(d.focalMm, d.focal35Mm, locale),
            d.exposureBias?.takeIf { abs(it) >= 0.05 }?.let { (if (it > 0) "+" else "−") + trim(abs(it), 1, locale) + " EV" },
        )
        if (exposure.isNotEmpty()) add(DetailRow("Exposure", exposure.joinToString("  ·  ")))
        val extras = listOfNotNull(
            d.flashFired?.let { if (it) "Flash fired" else "No flash" },
            d.whiteBalanceManual?.let { if (it) "Manual white balance" else null },
        )
        if (extras.isNotEmpty()) add(DetailRow("Settings", extras.joinToString("  ·  ")))
        if (d.latitude != null && d.longitude != null) add(DetailRow("Location", coordinates(d.latitude, d.longitude, locale)))
        d.software?.takeIf { it.isNotBlank() }?.let { add(DetailRow("Made with", it)) }
    }

    fun megapixels(w: Int, h: Int): String? {
        if (w <= 0 || h <= 0) return null
        val mp = w.toLong() * h / 1_000_000.0
        return if (mp < 1) null else "${mp.roundToInt()} MP"
    }

    fun fileSize(bytes: Long, locale: Locale): String = when {
        bytes >= 1L shl 30 -> String.format(locale, "%.2f GB", bytes / (1L shl 30).toDouble())
        bytes >= 1L shl 20 -> String.format(locale, "%.1f MB", bytes / (1L shl 20).toDouble())
        else -> String.format(locale, "%d KB", (bytes / 1024.0).roundToInt().coerceAtLeast(1))
    }

    /** 1/250 s under a second, 2.5 s and up as seconds: how cameras show shutter speed. */
    fun shutter(seconds: Double, locale: Locale): String? {
        if (seconds <= 0) return null
        if (seconds >= 0.3) return trim(seconds, 1, locale) + " s"
        return "1/${(1 / seconds).roundToInt()} s"
    }

    fun focal(mm: Double?, mm35: Int?, locale: Locale): String? = when {
        mm35 != null && mm35 > 0 && mm != null && mm > 0 && abs(mm35 - mm) >= 1 -> "${trim(mm, 1, locale)} mm (${mm35} mm equiv.)"
        mm35 != null && mm35 > 0 -> "$mm35 mm"
        mm != null && mm > 0 -> "${trim(mm, 1, locale)} mm"
        else -> null
    }

    fun duration(ms: Long): String {
        val total = (ms / 1000).toInt()
        val h = total / 3600
        val m = total % 3600 / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(Locale.US, h, m, s) else "%d:%02d".format(Locale.US, m, s)
    }

    fun kind(mime: String): String? = when (mime.lowercase(Locale.US)) {
        "image/jpeg" -> "JPEG"
        "image/heic", "image/heif" -> "HEIF"
        "image/png" -> "PNG"
        "image/webp" -> "WebP"
        "image/x-adobe-dng", "image/dng" -> "RAW (DNG)"
        "image/avif" -> "AVIF"
        "video/mp4" -> "MP4 video"
        "video/quicktime" -> "MOV video"
        else -> mime.substringAfter('/').uppercase(Locale.US).takeIf { it.isNotBlank() }
    }

    fun coordinates(lat: Double, lon: Double, locale: Locale): String {
        val ns = if (lat >= 0) "N" else "S"
        val ew = if (lon >= 0) "E" else "W"
        return String.format(locale, "%.5f° %s, %.5f° %s", abs(lat), ns, abs(lon), ew)
    }

    private fun trim(v: Double, decimals: Int, locale: Locale): String {
        val s = String.format(locale, "%.${decimals}f", v)
        val sep = java.text.DecimalFormatSymbols.getInstance(locale).decimalSeparator
        return s.trimEnd('0').trimEnd(sep)
    }
}

/** Reads [PhotoDetails] for [item] from the file's EXIF and the media store's name and size. Off the main thread. */
internal object PhotoDetailsReader {

    suspend fun read(context: Context, item: GalleryItem): PhotoDetails = withContext(Dispatchers.IO) {
        val (name, size) = nameAndSize(context, item.uri)
        val base = PhotoDetails(
            timeMillis = item.timeMillis,
            fileName = name,
            sizeBytes = size,
            width = item.width,
            height = item.height,
            mimeType = item.mimeType,
            durationMs = if (item.isVideo) item.durationMs else 0,
        )
        if (item.isVideo) return@withContext base
        val exif = try {
            context.contentResolver.openInputStream(item.uri)?.use { ExifInterface(it) }
        } catch (e: Exception) {
            null
        } ?: return@withContext base
        val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
        val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
        val camera = when {
            model.isEmpty() -> make.ifEmpty { null }
            make.isEmpty() || model.startsWith(make, ignoreCase = true) -> model
            else -> "$make $model"
        }
        val latLong = exif.latLong
        base.copy(
            width = if (base.width > 0) base.width else exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0),
            height = if (base.height > 0) base.height else exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0),
            camera = camera,
            lens = exif.getAttribute(ExifInterface.TAG_LENS_MODEL)?.trim()?.ifEmpty { null },
            focalMm = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, 0.0).takeIf { it > 0 },
            focal35Mm = exif.getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, 0).takeIf { it > 0 },
            fNumber = exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, 0.0).takeIf { it > 0 },
            exposureSeconds = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, 0.0).takeIf { it > 0 },
            iso = exif.getAttributeInt(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, 0).takeIf { it > 0 },
            exposureBias = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_BIAS_VALUE, 0.0),
            flashFired = exif.getAttribute(ExifInterface.TAG_FLASH)?.toIntOrNull()?.let { it and 1 == 1 },
            whiteBalanceManual = exif.getAttribute(ExifInterface.TAG_WHITE_BALANCE)?.toIntOrNull()?.let { it == 1 },
            latitude = latLong?.getOrNull(0),
            longitude = latLong?.getOrNull(1),
            software = exif.getAttribute(ExifInterface.TAG_SOFTWARE)?.trim(),
        )
    }

    private fun nameAndSize(context: Context, uri: Uri): Pair<String?, Long?> {
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { c.getString(it) }
                    val s = c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !c.isNull(it) }?.let { c.getLong(it) }
                    return n to s
                }
            }
        } catch (e: Exception) {
            // A file the provider will not describe: the sheet shows what EXIF has.
        }
        return null to null
    }
}

/** The viewer's Details sheet for [item]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PhotoDetailsSheet(item: GalleryItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var details by remember(item.uri) { mutableStateOf<PhotoDetails?>(null) }
    LaunchedEffect(item.uri) { details = PhotoDetailsReader.read(context, item) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF1C1C1E),
        contentColor = Color.White,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
            Text(
                DateFormat.getDateTimeInstance(DateFormat.FULL, DateFormat.SHORT).format(Date(item.timeMillis)),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(16.dp))
            val d = details
            if (d == null) {
                CircularProgressIndicator(color = Color.White)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    PhotoDetailsFormat.rows(d).forEach { row ->
                        Row {
                            Text(row.label, color = CamColors.Secondary, fontSize = 14.sp, modifier = Modifier.width(96.dp))
                            Text(row.value, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}
