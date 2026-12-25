package com.presetcam.ui.gallery

/**
 * The MediaStore query for PresetCam's own photos and videos (UX analysis §B7, option A). It needs
 * no storage permission: since Android 10 an app always sees the files it saved itself, and the
 * folders below are where the camera and the editor save. Photos from other apps come through
 * the system photo picker instead, which needs no permission either.
 *
 * Column names are written out (they are MediaStore's documented names) so this stays a pure
 * object that the JVM unit tests can check.
 */
object OwnPhotosQuery {
    const val COLUMN_ID: String = "_id"
    const val COLUMN_MEDIA_TYPE: String = "media_type"
    const val COLUMN_RELATIVE_PATH: String = "relative_path"
    const val COLUMN_DATE_TAKEN: String = "datetaken"
    const val COLUMN_DATE_ADDED: String = "date_added"
    const val COLUMN_MIME_TYPE: String = "mime_type"
    const val COLUMN_WIDTH: String = "width"
    const val COLUMN_HEIGHT: String = "height"
    const val COLUMN_DURATION: String = "duration"
    const val COLUMN_DISPLAY_NAME: String = "_display_name"

    /** MediaStore.MediaColumns.IS_FAVORITE: Android 11 and later only (see [projectionFor]). */
    const val COLUMN_FAVORITE: String = "is_favorite"

    /** MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE and MEDIA_TYPE_VIDEO. */
    const val MEDIA_TYPE_IMAGE: Int = 1
    const val MEDIA_TYPE_VIDEO: Int = 3

    /** Where the app saves: photos (camera and editor copies) and videos. */
    const val PHOTO_FOLDER: String = "Pictures/Lumora"
    const val VIDEO_FOLDER: String = "Movies/Lumora"

    /** Where it saved before the rename from PresetCam (1.23.16); those photos stay in the gallery. */
    const val OLD_PHOTO_FOLDER: String = "Pictures/PresetCam"
    const val OLD_VIDEO_FOLDER: String = "Movies/PresetCam"

    val projection: Array<String> = arrayOf(
        COLUMN_ID, COLUMN_MEDIA_TYPE, COLUMN_DATE_TAKEN, COLUMN_DATE_ADDED, COLUMN_MIME_TYPE,
        COLUMN_WIDTH, COLUMN_HEIGHT, COLUMN_DURATION, COLUMN_BUCKET, COLUMN_DISPLAY_NAME,
    )

    /** [projection], plus the favourite flag where the phone has it (Android 11+). */
    fun projectionFor(sdk: Int): Array<String> = if (sdk >= 30) projection + COLUMN_FAVORITE else projection

    /**
     * Images and videos in PresetCam's folders. The trailing "%" also takes sub-folders and the
     * "/" MediaStore adds to the end of every relative path.
     */
    fun selection(includeVideos: Boolean): String {
        val types = if (includeVideos) "$COLUMN_MEDIA_TYPE IN ($MEDIA_TYPE_IMAGE, $MEDIA_TYPE_VIDEO)" else "$COLUMN_MEDIA_TYPE = $MEDIA_TYPE_IMAGE"
        val folders = selectionArgs(includeVideos).joinToString(" OR ", "(", ")") { "$COLUMN_RELATIVE_PATH LIKE ?" }
        return "$types AND $folders"
    }

    fun selectionArgs(includeVideos: Boolean): Array<String> =
        if (includeVideos) {
            arrayOf("$PHOTO_FOLDER%", "$VIDEO_FOLDER%", "$OLD_PHOTO_FOLDER%", "$OLD_VIDEO_FOLDER%")
        } else {
            arrayOf("$PHOTO_FOLDER%", "$OLD_PHOTO_FOLDER%")
        }

    /** The folder a photo sits in, as the phone's own gallery names its albums (Camera, Screenshots...). */
    const val COLUMN_BUCKET: String = "bucket_display_name"

    /**
     * Photos (and videos) anywhere on the phone, or only in the album [album] when given. Needs
     * read access ([GalleryAccess]); without it MediaStore returns only PresetCam's own files.
     */
    fun phoneSelection(includeVideos: Boolean, album: String?): String {
        val types = if (includeVideos) "$COLUMN_MEDIA_TYPE IN ($MEDIA_TYPE_IMAGE, $MEDIA_TYPE_VIDEO)" else "$COLUMN_MEDIA_TYPE = $MEDIA_TYPE_IMAGE"
        return if (album == null) types else "$types AND $COLUMN_BUCKET = ?"
    }

    fun phoneSelectionArgs(album: String?): Array<String>? = album?.let { arrayOf(it) }

    /**
     * Albums from (album name, item count) pairs: the biggest first, with the names the stock
     * gallery puts on top (Camera, then Screenshots) ahead of the rest. Blank names are dropped.
     */
    fun albums(counts: Map<String, Int>): List<Pair<String, Int>> =
        counts.filterKeys { it.isNotBlank() }.entries
            .sortedWith(compareBy<Map.Entry<String, Int>> { TOP_ALBUMS.indexOf(it.key).let { i -> if (i < 0) TOP_ALBUMS.size else i } }.thenByDescending { it.value }.thenBy { it.key })
            .map { it.key to it.value }

    private val TOP_ALBUMS = listOf("Camera", "Lumora", "PresetCam", "Screenshots")

    /** Newest first; photos taken in the same second keep the order they were added. */
    const val SORT_ORDER: String = "$COLUMN_DATE_ADDED DESC, $COLUMN_ID DESC"

    /** A photo's time for the date headers: when it was taken, else when it was saved. */
    fun timeMillis(dateTakenMs: Long, dateAddedSeconds: Long): Long =
        if (dateTakenMs > 0L) dateTakenMs else dateAddedSeconds * 1_000L
}
