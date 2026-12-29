package com.presetcam.diagnostics.recorder

/**
 * Takes out of a text everything that could show a photo, a place or the person: content and file
 * URIs, absolute storage paths, names of picture, video and RAW files, coordinate pairs and e-mail
 * addresses (docs/design/crash-reporting.md, 7). It also takes out phone numbers, IMEI and serial-like
 * runs of 14 to 17 digits, MAC addresses, and the value after any key that names a person, a network
 * or a device: Wi-Fi SSIDs, Bluetooth and device names, account names, and EXIF free text (artist,
 * comment, description, copyright). Stack frames ("at com.x.Y.z(Y.kt:12)"), native frames
 * ("#01 pc 0000000000123456") and library names (libfoo.so) are kept, since they are what a crash is
 * read by.
 */
object Scrubber {
    private val uri = Regex("""\b(?:content|file)://[^\s"'<>)\]]+""", RegexOption.IGNORE_CASE)
    private val path = Regex("""(?<![\w.])/(?:storage|sdcard|data|mnt)(?:/[^\s"'<>:;,)\]]*)?""")
    // Each pattern that starts with a run of characters may start only where such a run starts (the
    // look-behind), so a long token is scanned once, not once from every character in it: a 32 KB
    // token took 35 s before, which held an export on a long log line.
    private val media = Regex(
        """(?<![^\s"'<>/\\:;,()\[\]])[^\s"'<>/\\:;,()\[\]]+\.(?:jpe?g|png|heic|heif|webp|gif|bmp|dng|raw|arw|cr2|cr3|nef|orf|rw2|raf|mp4|mov|3gp|mkv|webm|avi)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val coordinate = Regex("""(?<![\w.])(-?\d{1,2}\.\d{4,})\s*[,;/ ]\s*(-?\d{1,3}\.\d{4,})(?![\w.])""")
    private val email = Regex("""(?<![A-Za-z0-9._%+-])[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val tel = Regex("""\btel:[^\s"'<>)\]]+""", RegexOption.IGNORE_CASE)
    private val phone = Regex("""(?<![\w+])\+\d(?:[ ()-]{0,2}\d){7,14}(?![\w])""")
    private val mac = Regex("""(?<![\w:-])(?:[0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}(?![\w:-])""")

    /** 14 to 17 digits on their own (IMEI 15, MEID 14, serials); a native frame's "pc 0000..." is kept. */
    private val digitRun = Regex("""(?<![\w.])(?<!pc )\d{14,17}(?![\w.])""")

    /** A key that names a person, a network or a device, then "=" or ":", then its value. */
    private val namedValue = Regex(
        """(?i)\b(b?ssid|wifi[_ ]?name|network[_ ]?name|bt[_ ]?name|bluetooth[_ ]?(?:device[_ ]?)?name|device[_ ]?name|""" +
            """account(?:[_ ]?name)?|user[_ ]?name|owner(?:[_ ]?name)?|artist|author|copyright|""" +
            """user[_ ]?comment|image[_ ]?description|xp[_ ]?(?:comment|author|title|subject|keywords)|comment)""" +
            """(\s*[=:]\s*)("[^"\n]*"|'[^'\n]*'|[^\s,;}\]]+)""",
    )

    fun clean(text: String): String {
        if (text.isEmpty()) return text
        var out = uri.replace(text, "<uri>")
        out = path.replace(out, "<path>")
        out = media.replace(out, "<file>")
        out = coordinate.replace(out) { m ->
            val lat = m.groupValues[1].toDoubleOrNull()
            val lon = m.groupValues[2].toDoubleOrNull()
            if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) "<location>" else m.value
        }
        out = email.replace(out, "<email>")
        out = namedValue.replace(out) { m -> m.groupValues[1] + m.groupValues[2] + "<removed>" }
        out = tel.replace(out, "<phone>")
        out = phone.replace(out, "<phone>")
        out = mac.replace(out, "<mac>")
        out = digitRun.replace(out, "<id>")
        return out
    }
}
