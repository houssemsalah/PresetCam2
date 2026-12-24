package com.presetcam.ui.share

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.presetcam.PresetCamApp
import com.presetcam.domain.share.LocationOnShare
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * The one way photos and videos leave the app through the share sheet. Unless "Keep location when
 * sharing" is on, a photo that carries a location goes out as a copy without it (R-077); the saved
 * photo is left as it is.
 */
object ShareSheet {
    data class Item(val uri: Uri, val mime: String?, val isVideo: Boolean)

    /** Prepares [items] off the main thread, then opens the share sheet. */
    fun open(context: Context, scope: CoroutineScope, items: List<Item>) {
        if (items.isEmpty()) return
        scope.launch {
            val keep = runCatching {
                (context.applicationContext as PresetCamApp).container.settingsRepository.settings.first().shareLocation
            }.getOrDefault(false)
            val prepared = withContext(Dispatchers.IO) { prepare(context.applicationContext, items, keep) }
            if (prepared.locationKept > 0) {
                val what = if (items.size == 1) "This file" else "${prepared.locationKept} of these files"
                Toast.makeText(context, "$what can't have its location removed, so it is shared with it", Toast.LENGTH_LONG).show()
            }
            launch(context, prepared.uris, items)
        }
    }

    internal data class Prepared(val uris: List<Uri>, val locationKept: Int)

    internal fun prepare(context: Context, items: List<Item>, keepLocation: Boolean): Prepared {
        val dir = File(context.cacheDir, "share/no-location")
        clearOld(dir)
        var kept = 0
        val uris = items.mapIndexed { index, item ->
            val mime = item.mime ?: context.contentResolver.getType(item.uri)
            val hasLocation = !keepLocation && hasLocation(context, item)
            when (LocationOnShare.plan(mime, item.isVideo, hasLocation, keepLocation)) {
                LocationOnShare.Plan.ORIGINAL -> item.uri
                LocationOnShare.Plan.ORIGINAL_LOCATION_KEPT -> {
                    kept++
                    item.uri
                }
                LocationOnShare.Plan.COPY_WITHOUT_LOCATION ->
                    copyWithoutLocation(context, item.uri, dir, LocationOnShare.copyName(displayName(context, item.uri), mime, index))
                        ?: item.uri.also { kept++ }
            }
        }
        return Prepared(uris, kept)
    }

    /** Photos: EXIF GPS. Videos: the location MediaStore read from the file (Android does not let apps remove it). */
    private fun hasLocation(context: Context, item: Item): Boolean = runCatching {
        if (item.isVideo) {
            val r = android.media.MediaMetadataRetriever()
            try {
                r.setDataSource(context, item.uri)
                !r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_LOCATION).isNullOrBlank()
            } finally {
                r.release()
            }
        } else {
            context.contentResolver.openInputStream(item.uri)?.use { ExifInterface(it).latLong != null } ?: false
        }
    }.getOrDefault(false)

    /** A copy in the app's cache with every location tag removed, or null when it cannot be made. */
    internal fun copyWithoutLocation(context: Context, source: Uri, dir: File, name: String): Uri? = try {
        dir.mkdirs()
        val file = uniqueFile(dir, name)
        val input = context.contentResolver.openInputStream(source) ?: throw IOException("cannot open $source")
        input.use { i -> file.outputStream().use { o -> i.copyTo(o) } }
        val exif = ExifInterface(file)
        LocationOnShare.LOCATION_TAGS.forEach { exif.setAttribute(it, null) }
        exif.getAttribute(ExifInterface.TAG_XMP)?.let { xmp ->
            LocationOnShare.withoutXmpLocation(xmp)?.let { exif.setAttribute(ExifInterface.TAG_XMP, it) }
        }
        exif.saveAttributes()
        check(ExifInterface(file).latLong == null) { "location still present" }
        FileProvider.getUriForFile(context, context.packageName + AUTHORITY_SUFFIX, file)
    } catch (e: Exception) {
        Log.w(TAG, "Could not make a copy without location", e)
        null
    }

    private fun uniqueFile(dir: File, name: String): File {
        var file = File(dir, name)
        var n = 2
        while (file.exists()) {
            file = File(dir, name.substringBeforeLast('.') + "_$n." + name.substringAfterLast('.'))
            n++
        }
        return file
    }

    /** Copies older than a day are gone; the receiving app has long since read them. */
    private fun clearOld(dir: File) {
        val before = System.currentTimeMillis() - KEEP_COPIES_MS
        dir.listFiles()?.filter { it.lastModified() < before }?.forEach { it.delete() }
    }

    private fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun launch(context: Context, uris: List<Uri>, items: List<Item>) {
        val type = when {
            items.size == 1 -> items[0].mime ?: context.contentResolver.getType(items[0].uri) ?: if (items[0].isVideo) "video/*" else "image/*"
            items.none { it.isVideo } -> "image/*"
            items.all { it.isVideo } -> "video/*"
            else -> "*/*"
        }
        val send = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uris[0])
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).setType(type).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
        // The clip carries the read grant to the app chosen in the sheet, not only to the sheet.
        send.clipData = ClipData.newRawUri(null, uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val chooser = Intent.createChooser(send, null).apply {
            if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(chooser)
        } catch (e: ActivityNotFoundException) {
            // Nothing to share with; the chooser itself is always there on a phone.
        }
    }

    /** The FileProvider declared in the manifest; its paths include cache/share. */
    private const val AUTHORITY_SUFFIX = ".probe"
    private const val KEEP_COPIES_MS = 24L * 60 * 60 * 1000
    private const val TAG = "ShareSheet"
}
