package com.presetcam.domain.presetimport

import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class StyleImportTest {
    private fun fixture(name: String): ByteArray =
        requireNotNull(javaClass.getResourceAsStream("/presetimport/$name")) { "missing fixture $name" }.use { it.readBytes() }

    private fun single(name: String, bytes: ByteArray = fixture(name)): ImportItem {
        val items = StyleImporter.parse(ImportSource(name, bytes))
        assertEquals(1, items.size)
        return items[0]
    }

    private fun style(name: String, bytes: ByteArray = fixture(name)): StyleCandidate =
        when (val item = single(name, bytes)) {
            is ImportItem.Style -> item.candidate
            else -> fail("Expected a style from $name, got $item") as Nothing
        }

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            for ((name, bytes) in entries) {
                z.putNextEntry(ZipEntry(name))
                z.write(bytes)
                z.closeEntry()
            }
        }
        return out.toByteArray()
    }

    // --- Lightroom formats ---

    @Test
    fun xmpFixtureBecomesALightroomStyle() {
        val c = style("punchy-day.xmp")
        assertEquals("Punchy Day", c.name)
        assertEquals(StyleSource.LIGHTROOM, c.source)
        assertEquals(35f, c.settings[DevelopParam.CONTRAST], 0f)
        assertEquals(30f, c.settings[DevelopParam.VIBRANCE], 0f)
        assertEquals("11112222333344445555666677778888", c.uuid)
        assertEquals(StyleGroup.VIVID, c.group)
        assertNull(c.lut)
        assertTrue(c.contentHash.isNotEmpty())
    }

    @Test
    fun lrtemplateFixtureBecomesALightroomStyle() {
        val c = style("quiet-matte.lrtemplate")
        assertEquals(StyleSource.LIGHTROOM, c.source)
        assertEquals(-35f, c.settings[DevelopParam.SATURATION], 0f)
        assertEquals(StyleGroup.SOFT, c.group)
    }

    @Test
    fun dngWithAnEmbeddedPresetIsRead() {
        val header = byteArrayOf('I'.code.toByte(), 'I'.code.toByte(), 42, 0, 8, 0, 0, 0)
        val junk = ByteArray(200) { (it * 13).toByte() }
        val c = style("Punchy.dng", header + junk + fixture("punchy-day.xmp") + junk)
        assertEquals(PresetFormat.DNG, c.lightroom?.format)
        assertEquals(35f, c.settings[DevelopParam.CONTRAST], 0f)
    }

    @Test
    fun amountOnlyReduces() {
        val c = style("punchy-day.xmp")
        // 35 × 50 % = 17.5, snapped to contrast's whole-number step.
        assertEquals(18f, c.settingsAt(0.5f)[DevelopParam.CONTRAST], 1e-4f)
        assertEquals(35f, c.settingsAt(1.8f)[DevelopParam.CONTRAST], 1e-4f)
    }

    @Test
    fun unknownFileIsAPerFileError() {
        val item = single("notes.txt", "hello".toByteArray())
        assertTrue(item is ImportItem.Failed)
    }

    @Test
    fun jsonIsHandedToPresetCam() {
        val item = single("my-presets.json", """{"presets":[]}""".toByteArray())
        assertTrue(item is ImportItem.PresetCamFile)
    }

    // --- .cube ---

    @Test
    fun identityCubeParsesAndMapsColoursToThemselves() {
        val result = CubeLutParser.parse(fixture("identity-2.cube"), "identity-2.cube")
        val lut = (result as CubeParseResult.Ok).lut
        assertEquals(2, lut.size)
        assertEquals("Identity Two", lut.title)
        val out = FloatArray(3)
        lut.apply(0.3f, 0.6f, 0.9f, out)
        assertEquals(0.3f, out[0], 1e-5f)
        assertEquals(0.6f, out[1], 1e-5f)
        assertEquals(0.9f, out[2], 1e-5f)
    }

    @Test
    fun cubeIsResampledTo33AndStaysFaithful() {
        val c = style("warm-2.cube")
        assertEquals(StyleSource.CUBE, c.source)
        val lut = assertNotNullAndGet(c.lut)
        assertEquals(CubeLut.STORAGE_SIZE, lut.size)
        val original = (CubeLutParser.parse(fixture("warm-2.cube")) as CubeParseResult.Ok).lut
        val a = FloatArray(3)
        val b = FloatArray(3)
        for (v in listOf(0f, 0.25f, 0.5f, 0.77f, 1f)) {
            original.apply(v, 1f - v, v * 0.5f, a)
            lut.apply(v, 1f - v, v * 0.5f, b)
            for (i in 0 until 3) assertEquals(a[i], b[i], 1e-4f)
        }
        assertEquals("Golden Shift", c.name)
    }

    @Test
    fun cubeRoundTripsThrough16BitStorage() {
        val lut = (CubeLutParser.parse(fixture("warm-2.cube")) as CubeParseResult.Ok).lut.resample()
        val back = assertNotNullAndGet(CubeLut.fromBytes(lut.toBytes()))
        assertEquals(lut.size, back.size)
        for (i in lut.data.indices) assertEquals(lut.data[i], back.data[i], 1f / 65535f)
        assertEquals(lut.contentHash(), back.contentHash())
    }

    @Test
    fun oneDimensionalCubeIsRefusedClearly() {
        val r = CubeLutParser.parse(fixture("one-d.cube"))
        assertTrue(r is CubeParseResult.Failed)
        assertTrue((r as CubeParseResult.Failed).message.contains("1D"))
        assertTrue(single("one-d.cube") is ImportItem.Failed)
    }

    @Test
    fun shortCubeIsMalformed() {
        val r = CubeLutParser.parse(fixture("short.cube"))
        assertEquals(ImportFailure.MALFORMED, (r as CubeParseResult.Failed).reason)
    }

    @Test
    fun logDomainCubeIsRefused() {
        val r = CubeLutParser.parse(fixture("log-domain.cube"))
        assertTrue(r is CubeParseResult.Failed)
    }

    @Test
    fun cubeWithoutExtensionIsStillFound() {
        val c = style("download", fixture("identity-2.cube"))
        assertEquals(StyleSource.CUBE, c.source)
    }

    @Test
    fun badCubeSizeAndJunkValuesFail() {
        assertTrue(CubeLutParser.parse("LUT_3D_SIZE 1\n0 0 0\n") is CubeParseResult.Failed)
        assertTrue(CubeLutParser.parse("LUT_3D_SIZE 99\n") is CubeParseResult.Failed)
        assertTrue(CubeLutParser.parse("LUT_3D_SIZE 2\n0 0 x\n") is CubeParseResult.Failed)
        assertTrue(CubeLutParser.parse("0 0 0\nLUT_3D_SIZE 2\n") is CubeParseResult.Failed)
        assertTrue(CubeLutParser.parse(ByteArray(0)) is CubeParseResult.Failed)
    }

    // --- zip ---

    @Test
    fun zipIsUnpackedAndEachFileParsed() {
        val bytes = zip(
            "Pack/punchy-day.xmp" to fixture("punchy-day.xmp"),
            "Pack/warm.cube" to fixture("warm-2.cube"),
            "Pack/readme.txt" to "hi".toByteArray(),
            "__MACOSX/Pack/._warm.cube" to "junk".toByteArray(),
            "Pack/.hidden.xmp" to "junk".toByteArray(),
        )
        assertTrue(ImportArchive.isZip(bytes))
        val items = StyleImporter.parse(ImportSource("pack.zip", bytes))
        val styles = items.filterIsInstance<ImportItem.Style>()
        assertEquals(2, styles.size)
        val failed = items.filterIsInstance<ImportItem.Failed>()
        assertEquals(1, failed.size) // readme.txt; macOS metadata and dotfiles are skipped quietly
        assertTrue(failed[0].fileName.endsWith("readme.txt"))
    }

    @Test
    fun zipPathTraversalIsRejected() {
        val bytes = zip(
            "../evil.xmp" to fixture("punchy-day.xmp"),
            "ok/../../evil2.xmp" to fixture("punchy-day.xmp"),
            "/abs.xmp" to fixture("punchy-day.xmp"),
            "C:/win.xmp" to fixture("punchy-day.xmp"),
            "good.xmp" to fixture("punchy-day.xmp"),
        )
        val r = ImportArchive.extract(bytes)
        assertEquals(listOf("good.xmp"), r.entries.map { it.name })
        assertEquals(4, r.skipped.size)
        assertFalse(ImportArchive.isSafePath("a\\..\\b.xmp"))
        assertTrue(ImportArchive.isSafePath("folder/sub/preset.xmp"))
    }

    @Test
    fun zipWithTooManyEntriesStops() {
        val entries = (0..ImportArchive.MAX_ENTRIES + 5).map { "p$it.cube" to "x".toByteArray() }.toTypedArray()
        val r = ImportArchive.extract(zip(*entries))
        assertEquals(ImportArchive.MAX_ENTRIES, r.entries.size)
        assertNotNull(r.error)
    }

    @Test
    fun zipBombIsCapped() {
        val big = ByteArray(15 * 1024 * 1024) // compresses to almost nothing
        val r = ImportArchive.extract(zip("a.cube" to big, "b.cube" to big, "c.cube" to big, "d.cube" to big, "e.cube" to big))
        assertTrue(r.entries.sumOf { it.bytes.size.toLong() } <= ImportArchive.MAX_TOTAL_BYTES)
        assertNotNull(r.error)
    }

    @Test
    fun oversizedEntryIsSkipped() {
        val r = ImportArchive.extract(zip("huge.cube" to ByteArray(CubeLutParser.MAX_BYTES + 1), "ok.cube" to fixture("identity-2.cube")))
        assertEquals(listOf("ok.cube"), r.entries.map { it.name })
        assertEquals(1, r.skipped.size)
    }

    @Test
    fun damagedZipIsAnErrorNotACrash() {
        val bytes = zip("a.xmp" to fixture("punchy-day.xmp")).copyOf(40)
        val items = StyleImporter.parse(ImportSource("broken.zip", bytes))
        assertTrue(items.all { it is ImportItem.Failed })
    }

    // --- duplicates ---

    private fun saved(name: String, uuid: String? = null, hash: String = "h-$name") =
        UserStyle(id = "id-$name", name = name, uuid = uuid, contentHash = hash)

    @Test
    fun sameUuidIsAlreadyImported() {
        val m = DuplicateRules.decide("Other name", "ABC", "x", listOf(saved("Mine", uuid = "abc")))
        assertEquals(DuplicateStatus.ALREADY_IMPORTED, m.status)
        assertEquals(ImportChoice.SKIP, DuplicateRules.defaultChoice(m.status))
    }

    @Test
    fun sameContentIsAlreadyImported() {
        val m = DuplicateRules.decide("Renamed", null, "h-Mine", listOf(saved("Mine")))
        assertEquals(DuplicateStatus.ALREADY_IMPORTED, m.status)
    }

    @Test
    fun sameNameDifferentLookIsAClashDefaultingToKeepBoth() {
        val m = DuplicateRules.decide(" mine ", null, "different", listOf(saved("Mine")))
        assertEquals(DuplicateStatus.NAME_CLASH, m.status)
        assertEquals("id-Mine", m.existing?.id)
        assertEquals(ImportChoice.KEEP_BOTH, DuplicateRules.defaultChoice(m.status))
    }

    @Test
    fun newStyleIsNew() {
        assertEquals(DuplicateStatus.NEW, DuplicateRules.decide("Fresh", null, "new", listOf(saved("Mine"))).status)
    }

    @Test
    fun uniqueNameCountsUp() {
        assertEquals("Fresh", DuplicateRules.uniqueName("Fresh", listOf("Mine")))
        assertEquals("Mine 2", DuplicateRules.uniqueName("Mine", listOf("mine")))
        assertEquals("Mine 3", DuplicateRules.uniqueName("Mine", listOf("Mine", "Mine 2")))
        assertEquals("Mine 3", DuplicateRules.uniqueName("Mine 2", listOf("Mine", "Mine 2")))
        assertEquals("Imported style", DuplicateRules.uniqueName("  ", emptyList()))
    }

    @Test
    fun reviewFlagsTheSameFileTwiceInOneBatch() {
        val a = style("punchy-day.xmp")
        val b = style("copy.xmp", fixture("punchy-day.xmp"))
        val review = StyleImporter.review(listOf(a, b), emptyList())
        assertEquals(DuplicateStatus.NEW, review[0].match.status)
        assertEquals(DuplicateStatus.ALREADY_IMPORTED, review[1].match.status)
        assertEquals(ImportChoice.SKIP, review[1].choice)
    }

    @Test
    fun reviewAgainstSavedStyles() {
        val a = style("punchy-day.xmp")
        val existing = listOf(UserStyle(id = "s1", name = "Punchy Day", contentHash = "other"))
        val review = StyleImporter.review(listOf(a), existing)
        assertEquals(DuplicateStatus.NAME_CLASH, review[0].match.status)
        assertEquals(ImportChoice.KEEP_BOTH, review[0].choice)
    }

    // --- categories ---

    @Test
    fun groupFromNameWins() {
        assertEquals(StyleGroup.BW, StyleCategorizer.fromName("Moody B&W"))
        assertEquals(StyleGroup.FILM, StyleCategorizer.fromName("Portra 400 look"))
        assertEquals(StyleGroup.COOL, StyleCategorizer.fromName("Cinematic Teal"))
        assertEquals(StyleGroup.WARM, StyleCategorizer.fromName("Golden hour"))
        assertEquals(StyleGroup.PORTRAIT, StyleCategorizer.fromName("Wedding portraits"))
        assertNull(StyleCategorizer.fromName("Preset 12"))
        assertNull(StyleCategorizer.fromName(null))
    }

    @Test
    fun groupFromSettings() {
        val base = DevelopSettings()
        assertEquals(StyleGroup.BW, StyleCategorizer.fromSettings(base.with(DevelopParam.BW, 1f)))
        assertEquals(StyleGroup.WARM, StyleCategorizer.fromSettings(base.with(DevelopParam.TEMPERATURE, 15f)))
        assertEquals(StyleGroup.COOL, StyleCategorizer.fromSettings(base.with(DevelopParam.TEMPERATURE, -15f)))
        assertEquals(StyleGroup.SOFT, StyleCategorizer.fromSettings(base.with(DevelopParam.SATURATION, -40f)))
        assertEquals(StyleGroup.VIVID, StyleCategorizer.fromSettings(base.with(DevelopParam.CONTRAST, 30f)))
        assertEquals(StyleGroup.FILM, StyleCategorizer.fromSettings(base.with(DevelopParam.GRAIN, 20f)))
        assertEquals(StyleGroup.NATURAL, StyleCategorizer.fromSettings(base))
        val faded = ImportedToneCurve(master = PointCurve(listOf(CurvePoint(0f, 40f), CurvePoint(255f, 255f))))
        assertEquals(StyleGroup.SOFT, StyleCategorizer.fromSettings(base, faded))
    }

    @Test
    fun groupFromLut() {
        assertEquals(StyleGroup.NATURAL, StyleCategorizer.fromLut(CubeLut.identity(17)))
        val warm = (CubeLutParser.parse(fixture("warm-2.cube")) as CubeParseResult.Ok).lut
        assertEquals(StyleGroup.WARM, StyleCategorizer.fromLut(warm))
        val n = 5
        val grey = FloatArray(n * n * n * 3)
        var i = 0
        for (b in 0 until n) for (g in 0 until n) for (r in 0 until n) {
            val y = (0.3f * r + 0.6f * g + 0.1f * b) / (n - 1)
            grey[i++] = y; grey[i++] = y; grey[i++] = y
        }
        assertEquals(StyleGroup.BW, StyleCategorizer.fromLut(CubeLut(n, null, grey)))
    }

    @Test
    fun userStyleDecodesFromAnOlderSmallerFile() {
        val json = """{"version":1,"styles":[{"id":"a","name":"Old","futureField":3}]}"""
        val file = com.presetcam.data.StyleRepository.JSON.decodeFromString(com.presetcam.data.StyleFile.serializer(), json)
        assertEquals("Old", file.styles.single().name)
        assertEquals(StyleGroup.NATURAL, file.styles.single().group)
        assertEquals(1f, file.styles.single().amount, 0f)
    }

    private fun <T> assertNotNullAndGet(value: T?): T {
        assertNotNull(value)
        return value!!
    }
}
