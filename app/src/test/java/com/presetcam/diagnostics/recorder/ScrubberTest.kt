package com.presetcam.diagnostics.recorder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrubberTest {
    @Test
    fun urisPathsFilesPlacesAndMailAreTakenOut() {
        val dirty = "Save failed for content://media/external/images/media/1234 at /storage/emulated/0/DCIM/Camera " +
            "(IMG_20261228_101112.dng, clip.MP4) near 36.8665, 10.1956 from someone@example.com"
        val clean = Scrubber.clean(dirty)
        assertFalse(clean, clean.contains("content://"))
        assertFalse(clean, clean.contains("/storage"))
        assertFalse(clean, clean.contains("IMG_2026"))
        assertFalse(clean, clean.contains("clip.MP4"))
        assertFalse(clean, clean.contains("36.8665"))
        assertFalse(clean, clean.contains("example.com"))
        assertTrue(clean, clean.contains("<uri>") && clean.contains("<path>") && clean.contains("<file>"))
        assertTrue(clean, clean.contains("<location>") && clean.contains("<email>"))
    }

    @Test
    fun fileUrisAndDataPathsToo() {
        assertEquals("open <uri> failed", Scrubber.clean("open file:///sdcard/Pictures/a.jpg failed"))
        assertEquals("read <path>", Scrubber.clean("read /data/user/0/com.presetcam/files/x.bin"))
    }

    @Test
    fun stackFramesAndLibrariesAreKept() {
        val frames = "java.lang.IllegalStateException: boom\n\tat com.presetcam.camera.CameraEngine.bind(CameraEngine.kt:812)\n" +
            "#01 pc 0000000000a1b2c3  libLiteRt.so (BuildId: 5f2e)\n\tat java.lang.Thread.run(Thread.java:1012)"
        assertEquals(frames, Scrubber.clean(frames))
    }

    @Test
    fun numbersThatAreNoPlaceStay() {
        assertEquals("took 1532 ms, 12.5 %", Scrubber.clean("took 1532 ms, 12.5 %"))
        assertEquals("lens 6.3 mm", Scrubber.clean("lens 6.3 mm"))
        assertEquals("pair 123.45678, 400.12345", Scrubber.clean("pair 123.45678, 400.12345"))
    }

    @Test
    fun phonesDeviceIdsAndMacsAreTakenOut() {
        val dirty = "call +216 98 765 432 or tel:+21698765432; imei 356938035643809 serial 12345678901234 " +
            "bt 3C:5A:B4:01:02:03 wlan a4-c3-f0-11-22-33"
        val clean = Scrubber.clean(dirty)
        listOf("98 765", "21698765432", "356938035643809", "12345678901234", "3C:5A", "a4-c3").forEach {
            assertFalse("$it left in: $clean", clean.contains(it))
        }
        assertTrue(clean, clean.contains("<phone>") && clean.contains("<id>") && clean.contains("<mac>"))
    }

    @Test
    fun namesOfNetworksDevicesAccountsAndExifTextAreTakenOut() {
        val dirty = "WifiInfo{SSID: \"Houssem Home 5G\", BSSID: 02:00:00:00:00:00} btName=Galaxy_Buds_Houssem " +
            "account=houssem.s artist='Houssem S' UserComment: \"for mum\" ImageDescription=beach copyright: Me"
        val clean = Scrubber.clean(dirty)
        listOf("Home 5G", "Galaxy_Buds", "houssem.s", "Houssem S", "for mum", "beach", "Me").forEach {
            assertFalse("$it left in: $clean", Regex("\\b" + Regex.escape(it) + "\\b").containsMatchIn(clean))
        }
        assertTrue(clean, clean.contains("SSID: <removed>") && clean.contains("artist=<removed>"))
    }

    @Test
    fun nativeFramesTimestampsAndShortNumbersStay() {
        val kept = "#00 pc 0000000000123456  /system/lib64/libc.so\n" +
            "at 1767000000000 ms, uptime 98765 s, 4000x3000, iso 1600, +1.5 EV, 10:11:12"
        assertEquals(kept, Scrubber.clean(kept))
    }

    /** Every pattern scans a long token once: a 32 KB run of "a." took 35 s, which held an export. */
    @Test
    fun aLongTokenIsScrubbedInLinearTime() {
        val tokens = listOf("a.".repeat(100_000), "1-".repeat(100_000), "a1".repeat(100_000), "a.jpgx".repeat(30_000) + " IMG_1.jpg")
        val start = System.nanoTime()
        val out = tokens.map { Scrubber.clean(it) }
        val ms = (System.nanoTime() - start) / 1_000_000
        assertTrue("took $ms ms", ms < 5_000)
        assertTrue(out.last().endsWith(" <file>"))
    }
}
