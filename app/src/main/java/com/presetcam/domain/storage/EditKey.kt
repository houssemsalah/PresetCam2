package com.presetcam.domain.storage

/**
 * The name a photo's edits are kept under (R-032). The same photo reaches the editor at
 * different addresses: from the app's own gallery, from the system photo picker and from the
 * Files app. Keyed by the raw address, its edits only came back by the route it was first
 * opened from. A photo on the phone itself is known to the media store by one number, so every
 * address that names it by that number gets the same name. Any other address is kept as it is.
 */
object EditKey {
    private const val MEDIA = "content://media/"
    private const val DOCUMENTS = "content://com.android.providers.media.documents/document/"
    private const val LOCAL_PICKER = "com.android.providers.media.photopicker"

    fun canonical(address: String): String {
        val plain = address.substringBefore('?').substringBefore('#')
        mediaStore(plain)?.let { return it }
        if (plain.startsWith(DOCUMENTS)) {
            val id = decode(plain.removePrefix(DOCUMENTS))
            val kind = id.substringBefore(':', "")
            val number = id.substringAfter(':', "")
            if (kind == "image" && number.isNumber()) return "media:image:$number"
        }
        return address
    }

    private fun mediaStore(plain: String): String? {
        if (!plain.startsWith(MEDIA)) return null
        val parts = plain.removePrefix(MEDIA).split('/')
        // external/images/media/123, external_primary/images/media/123, or a named SD card volume.
        if (parts.size == 4 && parts[1] == "images" && parts[2] == "media" && parts[3].isNumber()) return "media:image:${parts[3]}"
        // picker/0/<provider>/media/123: only the phone's own provider uses media store numbers.
        if (parts.size == 5 && parts[0].startsWith("picker") && parts[2] == LOCAL_PICKER && parts[3] == "media" && parts[4].isNumber()) {
            return "media:image:${parts[4]}"
        }
        return null
    }

    private fun String.isNumber(): Boolean = isNotEmpty() && all { it in '0'..'9' }

    private fun decode(s: String): String = java.net.URLDecoder.decode(s.replace("+", "%2B"), "UTF-8")
}
