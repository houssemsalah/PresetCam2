package com.presetcam.domain.geometry

import kotlin.math.max

/**
 * Reads Adobe Lens Profile (.lcp) files, the format Lightroom and the free Adobe Lens Profile
 * Creator write, into a [LensProfile]. Only the user's own files are read; no profiles are bundled.
 *
 * The parser is a small, tolerant XML reader written for this format: it never fetches anything,
 * skips DOCTYPE and entity declarations instead of expanding them (no XXE or entity bombs), and
 * understands both the attribute form (`stCamera:FocalLength="24"`) and the element form
 * (`<stCamera:FocalLength>24</stCamera:FocalLength>`) of the RDF properties.
 *
 * LCP normalises by Dmax = max(image width, image height): the optical centre and focal lengths
 * are fractions of Dmax. The distortion polynomial maps ideal to distorted points with r scaled by
 * the focal length, the same model [LensCalibration] uses. Lateral CA is taken from the red/green
 * and blue/green models' scale factors and first radial term at the frame's middle radius.
 */
object LcpImporter {
    /** Thrown for files that aren't lens profiles or are damaged. */
    class LcpException(message: String) : IllegalArgumentException(message)

    /**
     * Parses [text]. [imageWidth] × [imageHeight] is used as the reference size when the file
     * doesn't name one (any size with the photos' aspect ratio works, since LCP values are relative).
     */
    fun parse(text: String, id: String, imageWidth: Int = 4000, imageHeight: Int = 3000): LensProfile {
        if (text.length > MAX_FILE_CHARS) throw LcpException("The file is too large to be a lens profile")
        val root = MiniXml.parse(text)
        val entries = ArrayList<MiniXml.Node>()
        root.walk { n -> if (n.prop("FocalLength") != null && n.find("PerspectiveModel") != null) entries += n }
        // rdf:li and its rdf:Description both answer for the same entry: keep the innermost.
        entries.removeAll { outer -> entries.any { it !== outer && outer.contains(it) } }
        if (entries.isEmpty()) throw LcpException("No lens calibrations found in this file")

        val first = entries.first()
        val fileW = first.prop("ImageWidth")?.toIntOrNull()
        val fileH = first.prop("ImageLength")?.toIntOrNull()
        val refW = fileW?.takeIf { it > 0 } ?: imageWidth
        val refH = fileH?.takeIf { it > 0 } ?: imageHeight
        val dmax = max(refW, refH).toDouble()

        val calibrations = entries.mapNotNull { e -> calibration(e, refW, refH, dmax) }
        if (calibrations.isEmpty()) throw LcpException("No usable calibrations in this file")
        val make = first.prop("Make").orEmpty()
        val model = first.prop("Model").orEmpty()
        val lens = first.prop("LensPrettyName") ?: first.prop("Lens") ?: first.prop("LensID").orEmpty()
        val name = first.prop("ProfileName")
            ?: listOf(make, model, lens).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Imported lens profile" }
        return LensProfile(
            id = id,
            name = name.take(120),
            cameraMake = make.take(80),
            cameraModel = model.take(80),
            lensModel = lens.take(120),
            source = LensProfileSource.LCP_IMPORT,
            referenceWidth = refW,
            referenceHeight = refH,
            calibrations = calibrations,
        )
    }

    private fun calibration(e: MiniXml.Node, w: Int, h: Int, dmax: Double): LensCalibration? {
        val persp = e.find("PerspectiveModel") ?: return null
        fun d(n: MiniXml.Node?, key: String, def: Double) = n?.prop(key)?.toDoubleOrNull()?.takeIf { it.isFinite() } ?: def
        val fxN = d(persp, "FocalLengthX", 0.0)
        val fyN = d(persp, "FocalLengthY", fxN)
        if (fxN <= 0 || fyN <= 0) return null
        val cxN = d(persp, "ImageXCenter", w / 2.0 / dmax)
        val cyN = d(persp, "ImageYCenter", h / 2.0 / dmax)
        val vig = persp.find("VignetteModel") ?: e.find("VignetteModel")
        val fx = fxN * dmax
        // CA: red/green and blue/green models as a magnification; fold the first radial term in at r = 0.5.
        fun caScale(key: String): Double {
            val m = e.find(key) ?: return 1.0
            val s = d(m, "ScaleFactor", 1.0)
            val k1 = d(m, "RadialDistortParam1", 0.0)
            return (s * (1 + k1 * 0.25)).coerceIn(0.97, 1.03)
        }
        val focus = d(e, "FocusDistance", 0.0)
        return LensCalibration(
            focalMm = d(e, "FocalLength", 0.0).toFloat(),
            focusDistanceM = (if (focus >= 10000) 0.0 else focus).toFloat(),
            aperture = apertureFrom(d(e, "ApertureValue", 0.0)).toFloat(),
            normalization = LensNormalization.FOCAL,
            fx = fx,
            fy = fyN * dmax,
            cx = cxN * dmax,
            cy = cyN * dmax,
            k1 = d(persp, "RadialDistortParam1", 0.0),
            k2 = d(persp, "RadialDistortParam2", 0.0),
            k3 = d(persp, "RadialDistortParam3", 0.0),
            p1 = d(persp, "TangentialDistortParam1", 0.0),
            p2 = d(persp, "TangentialDistortParam2", 0.0),
            v1 = d(vig, "VignetteModelParam1", 0.0),
            v2 = d(vig, "VignetteModelParam2", 0.0),
            v3 = d(vig, "VignetteModelParam3", 0.0),
            caRedScale = caScale("ChromaticRedGreenModel"),
            caBlueScale = caScale("ChromaticBlueGreenModel"),
        )
    }

    /** LCP stores the APEX aperture value; f-number = 2^(Av / 2). */
    private fun apertureFrom(av: Double): Double = if (av <= 0) 0.0 else Math.pow(2.0, av / 2)

    private const val MAX_FILE_CHARS = 4_000_000
}

/** Just enough XML for RDF/XMP lens profiles. Not a general parser; see [LcpImporter]. */
internal object MiniXml {
    class Node(val name: String) {
        val attributes = LinkedHashMap<String, String>()
        val children = ArrayList<Node>()
        val text = StringBuilder()

        val localName: String get() = name.substringAfter(':')

        fun walk(visit: (Node) -> Unit) {
            visit(this)
            children.forEach { it.walk(visit) }
        }

        /** True when [other] is somewhere below this node. */
        fun contains(other: Node): Boolean = children.any { it === other || it.contains(other) }

        /** The first descendant (not self) whose local name is [local]. */
        fun find(local: String): Node? {
            for (c in children) {
                if (c.localName == local) return c
                c.find(local)?.let { return it }
            }
            return null
        }

        /**
         * A property by local name: an attribute here, or on a direct rdf:Description child, or the
         * text of a direct child element (or of that child's rdf:Description).
         */
        fun prop(local: String): String? {
            attrByLocal(local)?.let { return it }
            for (c in children) {
                if (c.localName == "Description") c.attrByLocal(local)?.let { return it }
            }
            for (c in children) {
                if (c.localName == local && c.children.isEmpty()) return c.text.toString().trim().ifEmpty { null }
                if (c.localName == "Description") {
                    for (g in c.children) if (g.localName == local && g.children.isEmpty()) return g.text.toString().trim().ifEmpty { null }
                }
            }
            return null
        }

        private fun attrByLocal(local: String): String? =
            attributes.entries.firstOrNull { it.key.substringAfter(':') == local }?.value
    }

    fun parse(text: String): Node {
        val root = Node("#document")
        val stack = ArrayDeque<Node>().apply { addLast(root) }
        var i = 0
        val n = text.length
        while (i < n) {
            val lt = text.indexOf('<', i)
            if (lt < 0) {
                stack.last().text.append(decode(text.substring(i)))
                break
            }
            if (lt > i) stack.last().text.append(decode(text.substring(i, lt)))
            when {
                text.startsWith("<!--", lt) -> i = end(text, "-->", lt) + 3
                text.startsWith("<![CDATA[", lt) -> {
                    val e = end(text, "]]>", lt)
                    stack.last().text.append(text, lt + 9, e)
                    i = e + 3
                }
                text.startsWith("<?", lt) -> i = end(text, "?>", lt) + 2
                text.startsWith("<!", lt) -> i = skipDeclaration(text, lt)
                text.startsWith("</", lt) -> {
                    val gt = end(text, ">", lt)
                    val name = text.substring(lt + 2, gt).trim()
                    // Tolerate stray closing tags: pop to the matching element if it is open.
                    if (stack.any { it.name == name }) {
                        while (stack.size > 1 && stack.last().name != name) stack.removeLast()
                        if (stack.size > 1) stack.removeLast()
                    }
                    i = gt + 1
                }
                else -> {
                    val gt = tagEnd(text, lt)
                    val selfClosing = text[gt - 1] == '/'
                    val body = text.substring(lt + 1, if (selfClosing) gt - 1 else gt)
                    val node = openTag(body)
                    if (stack.size > MAX_DEPTH) throw LcpImporter.LcpException("The file is nested too deeply")
                    stack.last().children += node
                    if (!selfClosing) stack.addLast(node)
                    i = gt + 1
                }
            }
        }
        return root
    }

    private fun end(text: String, token: String, from: Int): Int {
        val e = text.indexOf(token, from)
        if (e < 0) throw LcpImporter.LcpException("The file ends in the middle of a tag")
        return e
    }

    /** The '>' closing a start tag, skipping '>' inside quoted attribute values. */
    private fun tagEnd(text: String, from: Int): Int {
        var quote = 0.toChar()
        var j = from + 1
        while (j < text.length) {
            val c = text[j]
            if (quote != 0.toChar()) {
                if (c == quote) quote = 0.toChar()
            } else if (c == '"' || c == '\'') {
                quote = c
            } else if (c == '>') {
                return j
            }
            j++
        }
        throw LcpImporter.LcpException("The file ends in the middle of a tag")
    }

    /** Skips <!DOCTYPE ...> including an internal [...] subset, without interpreting it. */
    private fun skipDeclaration(text: String, from: Int): Int {
        var depth = 0
        var j = from + 2
        while (j < text.length) {
            when (text[j]) {
                '[' -> depth++
                ']' -> depth--
                '>' -> if (depth <= 0) return j + 1
            }
            j++
        }
        throw LcpImporter.LcpException("The file ends in the middle of a declaration")
    }

    private fun openTag(body: String): Node {
        var j = 0
        while (j < body.length && !body[j].isWhitespace()) j++
        val node = Node(body.substring(0, j))
        while (j < body.length) {
            while (j < body.length && body[j].isWhitespace()) j++
            val eq = body.indexOf('=', j)
            if (eq < 0) break
            val key = body.substring(j, eq).trim()
            var k = eq + 1
            while (k < body.length && body[k].isWhitespace()) k++
            if (k >= body.length) break
            val q = body[k]
            if (q != '"' && q != '\'') break
            val close = body.indexOf(q, k + 1)
            if (close < 0) break
            if (key.isNotEmpty()) node.attributes[key] = decode(body.substring(k + 1, close))
            j = close + 1
        }
        return node
    }

    /** The five predefined entities and numeric references only; anything else is left as text. */
    private fun decode(s: String): String {
        if ('&' !in s) return s
        val out = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '&') {
                val semi = s.indexOf(';', i)
                if (semi in (i + 2)..(i + 10)) {
                    val ent = s.substring(i + 1, semi)
                    val rep: String? = when {
                        ent == "lt" -> "<"
                        ent == "gt" -> ">"
                        ent == "amp" -> "&"
                        ent == "quot" -> "\""
                        ent == "apos" -> "'"
                        ent.startsWith("#x") -> ent.substring(2).toIntOrNull(16)?.let { codePoint(it) }
                        ent.startsWith("#") -> ent.substring(1).toIntOrNull()?.let { codePoint(it) }
                        else -> null
                    }
                    if (rep != null) {
                        out.append(rep)
                        i = semi + 1
                        continue
                    }
                }
            }
            out.append(c)
            i++
        }
        return out.toString()
    }

    private fun codePoint(cp: Int): String? =
        if (cp in 1..0x10FFFF && cp !in 0xD800..0xDFFF) String(Character.toChars(cp)) else null

    private const val MAX_DEPTH = 64
}
