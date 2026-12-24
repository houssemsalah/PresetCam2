package com.presetcam.domain.share

import com.presetcam.domain.share.LocationOnShare.Plan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationOnShareTest {
    @Test
    fun `a photo with a location goes as a copy without it`() {
        assertEquals(Plan.COPY_WITHOUT_LOCATION, LocationOnShare.plan("image/jpeg", isVideo = false, hasLocation = true, keepLocation = false))
        assertEquals(Plan.COPY_WITHOUT_LOCATION, LocationOnShare.plan("IMAGE/PNG", isVideo = false, hasLocation = true, keepLocation = false))
    }

    @Test
    fun `the setting keeps the location, and a photo without one goes as it is`() {
        assertEquals(Plan.ORIGINAL, LocationOnShare.plan("image/jpeg", isVideo = false, hasLocation = true, keepLocation = true))
        assertEquals(Plan.ORIGINAL, LocationOnShare.plan("image/jpeg", isVideo = false, hasLocation = false, keepLocation = false))
        assertEquals(Plan.ORIGINAL, LocationOnShare.plan("video/mp4", isVideo = true, hasLocation = false, keepLocation = false))
    }

    @Test
    fun `videos and file types that cannot be rewritten say the location stays`() {
        assertEquals(Plan.ORIGINAL_LOCATION_KEPT, LocationOnShare.plan("video/mp4", isVideo = true, hasLocation = true, keepLocation = false))
        assertEquals(Plan.ORIGINAL_LOCATION_KEPT, LocationOnShare.plan("image/heic", isVideo = false, hasLocation = true, keepLocation = false))
        assertEquals(Plan.ORIGINAL_LOCATION_KEPT, LocationOnShare.plan(null, isVideo = false, hasLocation = true, keepLocation = false))
    }

    @Test
    fun `the copy keeps the photo's name with a matching extension`() {
        assertEquals("PresetCam_20261224_1854.jpg", LocationOnShare.copyName("PresetCam_20261224_1854.jpg", "image/jpeg", 0))
        assertEquals("my_photo.png", LocationOnShare.copyName("my photo.png", "image/png", 0))
        assertEquals("photo_3.jpg", LocationOnShare.copyName(null, null, 2))
        assertEquals("photo_1.webp", LocationOnShare.copyName("...", "image/webp", 0))
    }

    @Test
    fun `GPS properties leave the XMP packet, everything else stays`() {
        val xmp = """<x:xmpmeta xmlns:x="adobe:ns:meta/"><rdf:RDF><rdf:Description rdf:about="" """ +
            """xmlns:exif="http://ns.adobe.com/exif/1.0/" xmlns:hdrgm="http://ns.adobe.com/hdr-gain-map/1.0/" """ +
            """hdrgm:Version="1.0" exif:GPSLatitude="36,51.75N" exif:GPSLongitude='10,11.73E'>""" +
            """<exif:GPSAltitude>12/1</exif:GPSAltitude><exif:GPSVersionID/><exif:PixelXDimension>4000</exif:PixelXDimension>""" +
            """</rdf:Description></rdf:RDF></x:xmpmeta>"""
        val out = requireNotNull(LocationOnShare.withoutXmpLocation(xmp))
        assertTrue(out, "GPS" !in out)
        assertTrue(out, """hdrgm:Version="1.0"""" in out)
        assertTrue(out, "<exif:PixelXDimension>4000</exif:PixelXDimension>" in out)
        assertTrue(out, "</rdf:Description>" in out)
        assertEquals(null, LocationOnShare.withoutXmpLocation(out))
    }

    @Test
    fun `every GPS tag is removed, and only GPS tags`() {
        assertTrue(LocationOnShare.LOCATION_TAGS.all { it.startsWith("GPS") })
        assertTrue("GPSLatitude" in LocationOnShare.LOCATION_TAGS && "GPSLongitude" in LocationOnShare.LOCATION_TAGS)
        assertEquals(LocationOnShare.LOCATION_TAGS.size, LocationOnShare.LOCATION_TAGS.toSet().size)
    }
}
