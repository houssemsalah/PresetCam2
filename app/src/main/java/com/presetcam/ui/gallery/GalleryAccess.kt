package com.presetcam.ui.gallery

/**
 * The optional read access that lets the gallery show PresetCam photos taken before a reinstall.
 * Android counts a file as an app's own only while the app that saved it stays installed, so
 * after a reinstall the older photos in Pictures/PresetCam and Movies/PresetCam need this.
 * Names are written out so this stays a plain object for the JVM unit tests.
 */
object GalleryAccess {
    const val READ_IMAGES: String = "android.permission.READ_MEDIA_IMAGES"
    const val READ_VIDEO: String = "android.permission.READ_MEDIA_VIDEO"
    const val READ_SELECTED: String = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
    const val READ_STORAGE: String = "android.permission.READ_EXTERNAL_STORAGE"
    /** Lets the gallery read where a photo was taken; Android hides photo locations without it. */
    const val MEDIA_LOCATION: String = "android.permission.ACCESS_MEDIA_LOCATION"

    /**
     * What to ask for on this Android version (13 split photos and videos; 14 added "selected
     * only"). Photo locations come with it, for the gallery's places.
     */
    fun permissions(sdk: Int): Array<String> = when {
        sdk >= 34 -> arrayOf(READ_IMAGES, READ_VIDEO, READ_SELECTED, MEDIA_LOCATION)
        sdk >= 33 -> arrayOf(READ_IMAGES, READ_VIDEO, MEDIA_LOCATION)
        else -> arrayOf(READ_STORAGE, MEDIA_LOCATION)
    }

    /** True when every older PresetCam photo can be listed (not only the ones picked on Android 14). */
    fun hasFullAccess(sdk: Int, granted: (String) -> Boolean): Boolean =
        if (sdk >= 33) granted(READ_IMAGES) else granted(READ_STORAGE)
}
