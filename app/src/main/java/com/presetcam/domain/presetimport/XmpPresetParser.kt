package com.presetcam.domain.presetimport

import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource

/** A file that could not be read as a preset, with the reason in words the editor can show. */
class PresetParseException(message: String) : Exception(message)

/**
 * Reads the develop settings of a Lightroom / Camera Raw XMP preset (or a photo's XMP sidecar).
 *
 * Lightroom writes each simple setting as a `crs:` attribute of the top-level `rdf:Description`
 * (`crs:Exposure2012="+0.35"`), and some tools write the same as child elements. Curves are
 * `rdf:Seq` lists of "x, y" points, the name and group are `rdf:Alt` lists, and structures
 * (local corrections, the profile's look) are nested descriptions. Only the top-level
 * descriptions are read as settings: a look's own parameters live in a nested description and
 * describe the profile, not the preset.
 *
 * XMP never needs a DOCTYPE, so any file with one is refused before parsing: that closes the
 * door on entity expansion attacks on every XML parser, Android's included.
 */
object XmpPresetParser {
    const val CRS_NS: String = "http://ns.adobe.com/camera-raw-settings/1.0/"
    const val RDF_NS: String = "http://www.w3.org/1999/02/22-rdf-syntax-ns#"

    /** Settings that name the preset rather than change the photo. */
    private val NAME_FIELDS = setOf("Name", "Group", "UUID", "ShortName", "SortName", "Description", "Copyright", "ContactInfo")

    fun parse(xml: String, format: PresetFormat = PresetFormat.XMP): RawPreset {
        if (DOCTYPE.containsMatchIn(xml)) throw PresetParseException("The file declares a DOCTYPE, which an XMP preset never does.")
        val root = readDocument(xml)
        val rdf = findRdf(root) ?: throw PresetParseException("The file has no XMP settings (no rdf:RDF).")

        val values = LinkedHashMap<String, String>()
        val curves = LinkedHashMap<String, List<CurvePoint>>()
        val nested = LinkedHashSet<String>()
        val names = HashMap<String, String>()
        var lookName: String? = null

        for (description in childElements(rdf).filter { localName(it) == "Description" && isRdf(it) }) {
            val attrs = description.attributes
            for (i in 0 until attrs.length) {
                val attr = attrs.item(i)
                if (!isCrs(attr)) continue
                val name = localName(attr)
                if (name in NAME_FIELDS) names[name] = attr.nodeValue else values[name] = attr.nodeValue
            }
            for (child in childElements(description).filter(::isCrs)) {
                val name = localName(child)
                val kids = childElements(child)
                val seq = kids.firstOrNull { localName(it) == "Seq" || localName(it) == "Bag" }
                val alt = kids.firstOrNull { localName(it) == "Alt" }
                when {
                    seq != null && isCurveField(name) -> curves[name] = cleanCurve(childElements(seq).mapNotNull { parsePoint(it.textContent) })
                    alt != null -> {
                        val text = childElements(alt).firstOrNull()?.textContent?.trim().orEmpty()
                        if (name in NAME_FIELDS) names[name] = text else values[name] = text
                    }
                    name == "Look" -> {
                        nested.add(name)
                        lookName = readLookName(child)
                    }
                    kids.isNotEmpty() || seq != null -> nested.add(name)
                    name in NAME_FIELDS -> names[name] = child.textContent.trim()
                    else -> values[name] = child.textContent.trim()
                }
            }
        }

        return RawPreset(
            format = format,
            name = cleanPresetName(names["Name"]),
            group = cleanPresetName(names["Group"]),
            uuid = names["UUID"]?.trim()?.ifEmpty { null },
            values = values,
            curves = curves.filterValues { it.isNotEmpty() },
            nested = nested,
            lookName = cleanPresetName(lookName),
        )
    }

    /** A curve's points are "x, y" strings; anything else in the list is skipped. */
    internal fun parsePoint(text: String): CurvePoint? {
        val parts = text.split(',').map { it.trim() }
        if (parts.size != 2) return null
        val x = parseLightroomNumber(parts[0]) ?: return null
        val y = parseLightroomNumber(parts[1]) ?: return null
        return CurvePoint(x.toFloat(), y.toFloat())
    }

    internal fun isCurveField(name: String): Boolean = name.startsWith("ToneCurve") && !name.startsWith("ToneCurveName")

    private fun readLookName(look: Element): String? {
        look.getAttributeNS(CRS_NS, "Name").takeIf { it.isNotBlank() }?.let { return it }
        for (d in childElements(look)) {
            d.getAttributeNS(CRS_NS, "Name").takeIf { it.isNotBlank() }?.let { return it }
            childElements(d).firstOrNull { isCrs(it) && localName(it) == "Name" }?.let { return it.textContent.trim() }
        }
        return null
    }

    private fun readDocument(xml: String): Element {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        // Not every parser knows every hardening switch: Android's DocumentBuilderFactory throws
        // UnsupportedOperationException from setXIncludeAware even for false (it never does
        // XInclude). The DOCTYPE refusal above already covers what these would.
        runCatching { factory.isExpandEntityReferences = false }
        runCatching { factory.isXIncludeAware = false }
        runCatching { factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
        runCatching { factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { factory.setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        val document = try {
            factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
        } catch (e: org.xml.sax.SAXException) {
            throw PresetParseException("The XMP isn't well-formed XML (${e.message ?: "parse error"}).")
        } catch (e: java.io.IOException) {
            throw PresetParseException("The XMP couldn't be read (${e.message ?: "read error"}).")
        }
        return document.documentElement ?: throw PresetParseException("The XMP is empty.")
    }

    private fun findRdf(element: Element): Element? {
        if (localName(element) == "RDF" && isRdf(element)) return element
        for (child in childElements(element)) findRdf(child)?.let { return it }
        return null
    }

    private fun childElements(node: Node): List<Element> {
        val list = node.childNodes
        return (0 until list.length).mapNotNull { list.item(it) as? Element }
    }

    private fun localName(node: Node): String = node.localName ?: node.nodeName.substringAfter(':')

    private fun isCrs(node: Node): Boolean = node.namespaceURI == CRS_NS || (node.namespaceURI == null && node.nodeName.startsWith("crs:"))

    private fun isRdf(node: Node): Boolean = node.namespaceURI == RDF_NS || (node.namespaceURI == null && node.nodeName.startsWith("rdf:"))

    private val DOCTYPE = Regex("<!\\s*(DOCTYPE|ENTITY)", RegexOption.IGNORE_CASE)
}
