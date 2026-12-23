package com.presetcam.ui.gallery

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.location.Address
import android.location.Geocoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import com.presetcam.diagnostics.DiagnosticsLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/** One photo or video in PresetCam's own gallery. */
data class GalleryItem(
    val id: Long,
    val uri: Uri,
    val isVideo: Boolean,
    val timeMillis: Long,
    val mimeType: String?,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    /** In the phone's Favourites (the heart in the viewer); always false before Android 11. */
    val favourite: Boolean = false,
    /** The album (folder) it sits in, as the phone's gallery names it; for search. */
    val album: String? = null,
    /** The file name; for search. */
    val displayName: String? = null,
)

/** What adding to or taking out of Favourites came to. */
sealed interface FavouriteOutcome {
    data object Done : FavouriteOutcome
    /** Not PresetCam's file: the system asks the user first. */
    data class NeedsConsent(val request: IntentSender) : FavouriteOutcome
    data class Failed(val reason: String) : FavouriteOutcome
}

/** What a delete asked of the system. */
sealed interface TrashOutcome {
    /** Moved to the phone's trash (Android 11+), so Undo can bring it back. */
    data object Trashed : TrashOutcome

    /** Android 10 has no trash: the item is hidden now and deleted once the Undo window closes. */
    data object Deferred : TrashOutcome

    /** The file is not PresetCam's (e.g. after a reinstall): the system has to ask the user. */
    data class NeedsConsent(val request: IntentSender) : TrashOutcome

    data class Failed(val reason: String) : TrashOutcome
}

/**
 * PresetCam's own photos and videos through MediaStore, with no storage permission (UX analysis
 * §B7): the list, thumbnails, screen-size decodes, and delete with Undo through the phone's trash.
 */
class MediaLibrary(context: Context, private val diagnostics: DiagnosticsLog) {
    private val app = context.applicationContext
    private val resolver = app.contentResolver

    /** Thumbnails by uri, sized in kilobytes; an eighth of the app's memory at most. */
    private val thumbnails = object : LruCache<String, Bitmap>(thumbnailCacheKb()) {
        override fun sizeOf(key: String, value: Bitmap): Int = max(1, value.allocationByteCount / 1024)
    }

    /** The largest thumbnail key held for each uri, so the viewer can show it while the photo decodes. */
    private val thumbnailKeys = HashMap<String, String>()

    /** Photos decoded for the viewer: the one on screen and its neighbours, so swiping is instant. */
    private val screens = LruCache<String, Bitmap>(SCREEN_CACHE_COUNT)

    /** At most a few thumbnails decode at once, so a fling doesn't queue dozens behind the visible ones. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val thumbnailDispatcher = Dispatchers.IO.limitedParallelism(THUMBNAIL_PARALLELISM)

    /** A thumbnail already in memory, for drawing a cell on its first frame (no blank flash). */
    fun cachedThumbnail(uri: Uri, sizePx: Int): Bitmap? = thumbnails.get("$uri@$sizePx")

    /** Any thumbnail of [uri] already in memory, the largest made; a stand-in while the photo decodes. */
    fun anyCachedThumbnail(uri: Uri): Bitmap? {
        val key = synchronized(thumbnailKeys) { thumbnailKeys[uri.toString()] } ?: return null
        return thumbnails.get(key)
    }

    /** Drops the viewer's decoded photos, e.g. when the list is reloaded. */
    fun forgetScreens() = screens.evictAll()

    /** A photo already decoded for the viewer at [maxEdge], or null. */
    fun cachedScreen(uri: Uri, maxEdge: Int): Bitmap? = screens.get("$uri@$maxEdge")

    /** [decodeForScreen] through the viewer's small cache: neighbours decoded ahead are shown at once. */
    suspend fun screenPhoto(uri: Uri, maxEdge: Int): Bitmap? {
        val key = "$uri@$maxEdge"
        screens.get(key)?.let { return it }
        return decodeForScreen(uri, maxEdge)?.also { screens.put(key, it) }
    }

    /**
     * The albums on the phone with their item counts, Camera first. Empty without read access,
     * when MediaStore shows only PresetCam's own files.
     */
    suspend fun albums(includeVideos: Boolean = true): List<Pair<String, Int>> = withContext(Dispatchers.IO) {
        val counts = HashMap<String, Int>()
        try {
            resolver.query(
                MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
                arrayOf(OwnPhotosQuery.COLUMN_BUCKET),
                OwnPhotosQuery.phoneSelection(includeVideos, null),
                null,
                null,
            )?.use { c ->
                val col = c.getColumnIndex(OwnPhotosQuery.COLUMN_BUCKET)
                if (col >= 0) {
                    while (c.moveToNext()) {
                        val name = c.getString(col) ?: continue
                        counts[name] = (counts[name] ?: 0) + 1
                    }
                }
            }
        } catch (e: Exception) {
            diagnostics.warn(TAG, "Album list failed: ${e.message.orEmpty()}")
        }
        OwnPhotosQuery.albums(counts)
    }

    suspend fun loadOwn(includeVideos: Boolean = true, scope: GalleryScope = GalleryScope.Own): List<GalleryItem> = withContext(Dispatchers.IO) {
        val items = ArrayList<GalleryItem>()
        val (selection, args) = when (scope) {
            GalleryScope.Own -> OwnPhotosQuery.selection(includeVideos) to OwnPhotosQuery.selectionArgs(includeVideos)
            GalleryScope.AllPhotos -> OwnPhotosQuery.phoneSelection(includeVideos, null) to null
            is GalleryScope.Album -> OwnPhotosQuery.phoneSelection(includeVideos, scope.name) to OwnPhotosQuery.phoneSelectionArgs(scope.name)
        }
        try {
            resolver.query(
                MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
                OwnPhotosQuery.projectionFor(Build.VERSION.SDK_INT),
                selection,
                args,
                OwnPhotosQuery.SORT_ORDER,
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(OwnPhotosQuery.COLUMN_ID)
                val typeCol = c.getColumnIndexOrThrow(OwnPhotosQuery.COLUMN_MEDIA_TYPE)
                val takenCol = c.getColumnIndex(OwnPhotosQuery.COLUMN_DATE_TAKEN)
                val addedCol = c.getColumnIndexOrThrow(OwnPhotosQuery.COLUMN_DATE_ADDED)
                val mimeCol = c.getColumnIndex(OwnPhotosQuery.COLUMN_MIME_TYPE)
                val widthCol = c.getColumnIndex(OwnPhotosQuery.COLUMN_WIDTH)
                val heightCol = c.getColumnIndex(OwnPhotosQuery.COLUMN_HEIGHT)
                val durationCol = c.getColumnIndex(OwnPhotosQuery.COLUMN_DURATION)
                val favouriteCol = c.getColumnIndex(OwnPhotosQuery.COLUMN_FAVORITE)
                val albumCol = c.getColumnIndex(OwnPhotosQuery.COLUMN_BUCKET)
                val nameCol = c.getColumnIndex(OwnPhotosQuery.COLUMN_DISPLAY_NAME)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val video = c.getInt(typeCol) == OwnPhotosQuery.MEDIA_TYPE_VIDEO
                    val base = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    items += GalleryItem(
                        id = id,
                        uri = ContentUris.withAppendedId(base, id),
                        isVideo = video,
                        timeMillis = OwnPhotosQuery.timeMillis(
                            if (takenCol >= 0 && !c.isNull(takenCol)) c.getLong(takenCol) else 0L,
                            c.getLong(addedCol),
                        ),
                        mimeType = if (mimeCol >= 0) c.getString(mimeCol) else null,
                        width = if (widthCol >= 0) c.getInt(widthCol) else 0,
                        height = if (heightCol >= 0) c.getInt(heightCol) else 0,
                        durationMs = if (durationCol >= 0 && !c.isNull(durationCol)) c.getLong(durationCol) else 0L,
                        favourite = favouriteCol >= 0 && !c.isNull(favouriteCol) && c.getInt(favouriteCol) == 1,
                        album = if (albumCol >= 0) c.getString(albumCol) else null,
                        displayName = if (nameCol >= 0) c.getString(nameCol) else null,
                    )
                }
            }
        } catch (e: Exception) {
            diagnostics.warn(TAG, "Gallery list failed: ${e.message.orEmpty()}")
        }
        items
    }

    /** Preset names read from photos' EXIF, by item id; null when the photo has none. */
    private val presetNames = HashMap<Long, String?>()

    /**
     * The PresetCam preset [item] was taken with, from the EXIF description PresetCam writes, or
     * null. Read once per photo and kept; videos and other apps' photos have none.
     */
    suspend fun presetName(item: GalleryItem): String? = withContext(Dispatchers.IO) {
        synchronized(presetNames) { if (presetNames.containsKey(item.id)) return@withContext presetNames[item.id] }
        val name = if (item.isVideo || item.mimeType?.startsWith("image/jpeg") != true) null else try {
            resolver.openInputStream(item.uri)?.use { stream ->
                GallerySearch.presetFromDescription(androidx.exifinterface.media.ExifInterface(stream).getAttribute(androidx.exifinterface.media.ExifInterface.TAG_IMAGE_DESCRIPTION))
            }
        } catch (e: Exception) {
            null
        }
        synchronized(presetNames) { presetNames[item.id] = name }
        name
    }

    /** What each photo was made with, by address; null when PresetCam wrote nothing into it. */
    private val recipes = HashMap<Uri, PhotoRecipe?>()

    /** What [item] was made with, for the card on the viewer. Read once per photo and kept. */
    internal suspend fun recipe(item: GalleryItem): PhotoRecipe? {
        if (item.isVideo) return PhotoRecipes.ofVideo(item.width, item.height, item.durationMs)
        synchronized(recipes) { if (recipes.containsKey(item.uri)) return recipes[item.uri] }
        val found = withContext(Dispatchers.IO) {
            try {
                resolver.openInputStream(item.uri)?.use { stream ->
                    val exif = androidx.exifinterface.media.ExifInterface(stream)
                    PhotoRecipes.ofPhoto(
                        exif.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_IMAGE_DESCRIPTION),
                        exif.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_SOFTWARE),
                    )
                }
            } catch (e: Exception) {
                diagnostics.warn(TAG, "Photo details not readable: ${e.message.orEmpty()}")
                null
            }
        }
        synchronized(recipes) { recipes[item.uri] = found }
        return found
    }

    /** Places read from photos' GPS tags, by item id; null when the photo has none. */
    private val placeNames = HashMap<Long, String?>()

    /** Place names by rounded position (about 1 km), so a day of photos in one town is looked up once. */
    private val areaNames = HashMap<Long, String?>()

    /**
     * Where [item] was taken ("La Marsa, Tunis, Tunisia"), from its GPS tag and the phone's
     * geocoder, or null. Kept once found; a lookup that failed (no network) is tried again later.
     */
    suspend fun placeName(item: GalleryItem): String? = withContext(Dispatchers.IO) {
        synchronized(placeNames) { if (placeNames.containsKey(item.id)) return@withContext placeNames[item.id] }
        val position = if (item.isVideo || item.mimeType?.startsWith("image/") != true) null else readPosition(item.uri)
        if (position == null) {
            synchronized(placeNames) { placeNames[item.id] = null }
            return@withContext null
        }
        val key = areaKey(position[0], position[1])
        synchronized(areaNames) { if (areaNames.containsKey(key)) return@withContext areaNames[key].also { remember(item, it) } }
        val looked = lookUp(position[0], position[1]) ?: return@withContext null
        val name = looked.firstOrNull()?.let { a -> GallerySearch.placeName(a.locality ?: a.subAdminArea, a.adminArea, a.countryName) }
        synchronized(areaNames) { areaNames[key] = name }
        remember(item, name)
        name
    }

    private fun remember(item: GalleryItem, name: String?) = synchronized(placeNames) { placeNames[item.id] = name }

    /** Latitude and longitude from the photo's EXIF, or null; the original file is read when Android allows it. */
    private fun readPosition(uri: Uri): DoubleArray? = try {
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(app, GalleryAccess.MEDIA_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        val source = if (granted) MediaStore.setRequireOriginal(uri) else uri
        resolver.openInputStream(source)?.use { androidx.exifinterface.media.ExifInterface(it).latLong }
            ?.takeIf { it.size == 2 && !(it[0] == 0.0 && it[1] == 0.0) }
    } catch (e: Exception) {
        null
    }

    /** The geocoder's addresses for a position (empty when it knows none), or null when it failed. */
    private suspend fun lookUp(latitude: Double, longitude: Double): List<Address>? {
        if (!Geocoder.isPresent()) return emptyList()
        val geocoder = Geocoder(app, java.util.Locale.getDefault())
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine<List<Address>?> { cont ->
                    geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) = cont.resume(addresses.toList())
                        override fun onError(errorMessage: String?) = cont.resume(null)
                    })
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1).orEmpty()
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            // A closed gallery stops the look-up; it is not a failed place name.
            throw e
        } catch (e: Exception) {
            null
        }
    }

    /** A key for a position rounded to about 1 km. */
    private fun areaKey(latitude: Double, longitude: Double): Long =
        (latitude * AREA_STEPS).roundToInt().toLong() * AREA_KEY_STRIDE + (longitude * AREA_STEPS).roundToInt()

    /** A square-ish thumbnail for the grid and the strip, cached. Null when the file is gone. */
    suspend fun thumbnail(uri: Uri, sizePx: Int): Bitmap? {
        val key = "$uri@$sizePx"
        thumbnails.get(key)?.let { return it }
        return withContext(thumbnailDispatcher) {
            thumbnails.get(key)?.let { return@withContext it }
            try {
                resolver.loadThumbnail(uri, Size(sizePx, sizePx), null).also {
                    thumbnails.put(key, it)
                    rememberThumbnailKey(uri, key, sizePx)
                }
            } catch (e: Exception) {
                null
            }
        }
    }

    private fun rememberThumbnailKey(uri: Uri, key: String, sizePx: Int) {
        synchronized(thumbnailKeys) {
            val id = uri.toString()
            val held = thumbnailKeys[id]?.substringAfterLast('@')?.toIntOrNull() ?: 0
            if (sizePx >= held || thumbnails.get(thumbnailKeys[id] ?: "") == null) thumbnailKeys[id] = key
        }
    }

    /**
     * The photo decoded for the screen, upright, with its long edge at most [maxEdge] pixels.
     * [mutableSoftware] gives a bitmap the CPU can read and grade (the looks view); otherwise
     * the decoder may use hardware memory, which draws fastest.
     */
    suspend fun decodeForScreen(uri: Uri, maxEdge: Int, mutableSoftware: Boolean = false): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val source = ImageDecoder.createSource(resolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val w = info.size.width
                val h = info.size.height
                val scale = fitScale(w, h, maxEdge)
                if (scale < 1f) decoder.setTargetSize(max(1, (w * scale).roundToInt()), max(1, (h * scale).roundToInt()))
                if (mutableSoftware) {
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                }
            }
        } catch (e: Exception) {
            diagnostics.warn(TAG, "Photo decode failed: ${e.message.orEmpty()}")
            null
        } catch (e: OutOfMemoryError) {
            diagnostics.warn(TAG, "Photo too large to show")
            null
        }
    }

    /**
     * Moves [uri] to the phone's trash. PresetCam's own files go straight there (no dialog, so
     * Undo is one tap); anything else needs the system's consent dialog. On Android 10, which
     * has no trash, the caller hides the item and calls [deleteNow] when the Undo window closes.
     */
    suspend fun trash(uri: Uri): TrashOutcome = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) trashOnR(uri) else TrashOutcome.Deferred
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private fun trashOnR(uri: Uri): TrashOutcome {
        return try {
            val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_TRASHED, 1) }
            if (resolver.update(uri, values, null, null) > 0) TrashOutcome.Trashed else TrashOutcome.Failed("Nothing was deleted")
        } catch (e: SecurityException) {
            try {
                TrashOutcome.NeedsConsent(MediaStore.createTrashRequest(resolver, listOf(uri), true).intentSender)
            } catch (inner: Exception) {
                TrashOutcome.Failed(inner.message ?: "Delete not allowed")
            }
        } catch (e: Exception) {
            TrashOutcome.Failed(e.message ?: "Delete failed")
        }
    }

    /** One system dialog that moves several files that are not PresetCam's to the trash (Android 11+). */
    fun trashRequest(uris: List<Uri>): IntentSender? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { MediaStore.createTrashRequest(resolver, uris, true).intentSender }.getOrNull()
        } else {
            null
        }

    /**
     * Adds [uri] to the phone's Favourites or takes it out (Android 11+). PresetCam's own files
     * change at once; others need the system's dialog, returned as [FavouriteOutcome.NeedsConsent].
     */
    suspend fun setFavourite(uri: Uri, on: Boolean): FavouriteOutcome = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) favouriteOnR(uri, on) else FavouriteOutcome.Failed("Favourites need Android 11")
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private fun favouriteOnR(uri: Uri, on: Boolean): FavouriteOutcome {
        return try {
            val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_FAVORITE, if (on) 1 else 0) }
            if (resolver.update(uri, values, null, null) > 0) FavouriteOutcome.Done else FavouriteOutcome.Failed("Not changed")
        } catch (e: SecurityException) {
            try {
                FavouriteOutcome.NeedsConsent(MediaStore.createFavoriteRequest(resolver, listOf(uri), on).intentSender)
            } catch (inner: Exception) {
                FavouriteOutcome.Failed(inner.message ?: "Not allowed")
            }
        } catch (e: Exception) {
            FavouriteOutcome.Failed(e.message ?: "Not changed")
        }
    }

    /** Undo: takes [uri] back out of the trash. False when it could not (then it stays in the phone's trash). */
    suspend fun restore(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) restoreOnR(uri) else true
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private fun restoreOnR(uri: Uri): Boolean = try {
        val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_TRASHED, 0) }
        resolver.update(uri, values, null, null) > 0
    } catch (e: Exception) {
        diagnostics.warn(TAG, "Undo delete failed: ${e.message.orEmpty()}")
        false
    }

    /** Android 10: the real delete, once Undo is no longer offered. */
    suspend fun deleteNow(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            resolver.delete(uri, null, null) > 0
        } catch (e: Exception) {
            diagnostics.warn(TAG, "Delete failed: ${e.message.orEmpty()}")
            false
        }
    }

    fun forget(uri: Uri) {
        thumbnails.snapshot().keys.filter { it.startsWith("$uri@") }.forEach { thumbnails.remove(it) }
    }

    companion object {
        private const val TAG = "Gallery"
        /** Positions are rounded to 1/100 of a degree, about 1 km. */
        private const val AREA_STEPS = 100.0
        private const val AREA_KEY_STRIDE = 100_000L

        /** The scale that brings a [w]×[h] image's long edge to at most [maxEdge] (never up). */
        fun fitScale(w: Int, h: Int, maxEdge: Int): Float {
            val long = max(w, h)
            return if (long <= 0 || long <= maxEdge) 1f else maxEdge.toFloat() / long
        }

        /** The photo on screen, the ones either side and the last one left. */
        private const val SCREEN_CACHE_COUNT = 4
        private const val THUMBNAIL_PARALLELISM = 4

        private fun thumbnailCacheKb(): Int = (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt().coerceAtLeast(4 * 1024)
    }
}

/** Which photos the gallery lists: PresetCam's own, every photo on the phone, or one album. */
sealed interface GalleryScope {
    data object Own : GalleryScope
    data object AllPhotos : GalleryScope
    data class Album(val name: String) : GalleryScope
}
