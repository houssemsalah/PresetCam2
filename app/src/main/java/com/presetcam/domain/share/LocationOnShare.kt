package com.presetcam.domain.share

/**
 * Whether a shared photo goes out with the place it was taken (R-077). Samsung Gallery and the
 * iPhone share sheet both let people leave the location out; here it is left out unless the
 * "Keep location when sharing" setting is on. The saved photo itself always keeps it.
 */
object LocationOnShare {
    /** Photo types whose location tags can be removed from a copy (ExifInterface can write them). */
    val WRITABLE_TYPES: Set<String> = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")

    /** The location tags taken out of a shared copy (EXIF GPS IFD). */
    val LOCATION_TAGS: List<String> = listOf(
        "GPSLatitude", "GPSLatitudeRef", "GPSLongitude", "GPSLongitudeRef",
        "GPSAltitude", "GPSAltitudeRef", "GPSTimeStamp", "GPSDateStamp",
        "GPSProcessingMethod", "GPSSpeed", "GPSSpeedRef", "GPSImgDirection", "GPSImgDirectionRef",
        "GPSDestBearing", "GPSDestBearingRef", "GPSDestLatitude", "GPSDestLatitudeRef",
        "GPSDestLongitude", "GPSDestLongitudeRef", "GPSDestDistance", "GPSDestDistanceRef",
        "GPSHPositioningError", "GPSAreaInformation", "GPSMapDatum", "GPSTrack", "GPSTrackRef",
        "GPSSatellites", "GPSStatus", "GPSMeasureMode", "GPSDOP", "GPSDifferential", "GPSVersionID",
    )

    enum class Plan {
        /** Send the photo or video as saved. */
        ORIGINAL,

        /** Send a copy with the location tags removed. */
        COPY_WITHOUT_LOCATION,

        /** The photo has a location that cannot be removed from this file type: send it as saved and say so. */
        ORIGINAL_LOCATION_KEPT,
    }

    fun plan(mime: String?, isVideo: Boolean, hasLocation: Boolean, keepLocation: Boolean): Plan = when {
        keepLocation || !hasLocation -> Plan.ORIGINAL
        isVideo -> Plan.ORIGINAL_LOCATION_KEPT
        mime?.lowercase() in WRITABLE_TYPES -> Plan.COPY_WITHOUT_LOCATION
        else -> Plan.ORIGINAL_LOCATION_KEPT
    }

    /**
     * The XMP packet without its GPS properties (exif:GPSLatitude and the rest, written as
     * attributes or as elements), or null when it has none. Photos from other apps can carry their
     * location in XMP as well as in EXIF; PresetCam's own photos keep it in EXIF only.
     */
    fun withoutXmpLocation(xmp: String): String? {
        val out = xmp
            .replace(XMP_GPS_ELEMENT, "")
            .replace(XMP_GPS_ATTRIBUTE, "")
        return out.takeIf { it != xmp }
    }

    private val XMP_GPS_ATTRIBUTE = Regex("""\s+exif:GPS[A-Za-z]*\s*=\s*("[^"]*"|'[^']*')""")
    private val XMP_GPS_ELEMENT = Regex("""<exif:(GPS[A-Za-z]*)\b[^>]*?(/>|>.*?</exif:\1\s*>)""", RegexOption.DOT_MATCHES_ALL)

    /** A file name for the copy: the photo's own name, made safe, with an extension that matches its type. */
    fun copyName(displayName: String?, mime: String?, index: Int): String {
        val ext = when (mime?.lowercase()) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        val base = displayName
            ?.substringBeforeLast('.')
            ?.replace(Regex("[^A-Za-z0-9._-]"), "_")
            ?.trim('_', '.')
            ?.takeIf { it.isNotEmpty() }
            ?: "photo_${index + 1}"
        return "$base.$ext"
    }
}
