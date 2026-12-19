package com.presetcam.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupArchiveTest {

    private val key1 = "0123456789abcdef0123456789abcdef"
    private val key2 = "fedcba9876543210fedcba9876543210"

    private fun sample(createdAt: Long = 1_000L, config: String = """{"format":"presetcam.config","exportedAtEpochMs":$createdAt}""") = BackupContents(
        manifest = BackupManifest(createdAtEpochMs = createdAt, appVersion = "0.14.0", presets = 3, edits = 2, settings = true, proVideo = true, session = true),
        config = config,
        proVideo = """{"bitrate":"HIGH"}""",
        session = """{"selectedPresetId":"builtin.daily"}""",
        care = """{"powerCare":true}""",
        edits = mapOf(key1 to """{"position":0}""", key2 to """{"position":1}"""),
    )

    @Test
    fun `a backup reads back exactly`() {
        val contents = sample()
        val read = BackupArchive.read(ByteArrayInputStream(BackupArchive.toBytes(contents)))
        assertEquals(BackupReadResult.Success(contents), read)
    }

    @Test
    fun `only known names are read, so an entry cannot point outside the edits folder`() {
        val bytes = zip(
            "manifest.json" to """{"format":"presetcam.backup","version":1,"createdAtEpochMs":1,"appVersion":"x"}""",
            "edits/../../shared_prefs/x.json" to "{}",
            "edits/ABCDEF0123456789ABCDEF0123456789.json" to "{}",
            "edits/$key1.json" to "{}",
            "future-feature.json" to "{}",
        )
        val contents = (BackupArchive.read(ByteArrayInputStream(bytes)) as BackupReadResult.Success).contents
        assertEquals(setOf(key1), contents.edits.keys)
    }

    @Test
    fun `newer backups, other zips and other files are refused with a reason`() {
        val newer = zip("manifest.json" to """{"format":"presetcam.backup","version":99,"createdAtEpochMs":1,"appVersion":"x"}""")
        assertTrue((BackupArchive.read(ByteArrayInputStream(newer)) as BackupReadResult.Failure).message.contains("newer"))
        val otherZip = zip("readme.txt" to "hi")
        assertTrue(BackupArchive.read(ByteArrayInputStream(otherZip)) is BackupReadResult.Failure)
        assertTrue(BackupArchive.read(ByteArrayInputStream("not a zip".encodeToByteArray())) is BackupReadResult.Failure)
        val wrongFormat = zip("manifest.json" to """{"format":"other","version":1,"createdAtEpochMs":1,"appVersion":"x"}""")
        assertTrue(BackupArchive.read(ByteArrayInputStream(wrongFormat)) is BackupReadResult.Failure)
    }

    @Test
    fun `an oversized entry is refused`() {
        val big = zip(
            "manifest.json" to """{"format":"presetcam.backup","version":1,"createdAtEpochMs":1,"appVersion":"x"}""",
            "config.json" to "x".repeat(BackupArchive.MAX_ENTRY_BYTES + 10),
        )
        assertTrue(BackupArchive.read(ByteArrayInputStream(big)) is BackupReadResult.Failure)
    }

    @Test
    fun `the fingerprint ignores when the backup was made and changes with the content`() {
        val a = sample(createdAt = 1_000L)
        val b = sample(createdAt = 99_000L)
        assertEquals(BackupArchive.fingerprint(a), BackupArchive.fingerprint(b))
        assertNotEquals(BackupArchive.fingerprint(a), BackupArchive.fingerprint(a.copy(edits = a.edits - key2)))
        assertNotEquals(BackupArchive.fingerprint(a), BackupArchive.fingerprint(a.copy(proVideo = null)))
    }

    private fun zip(vararg entries: Pair<String, String>): ByteArray = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { z ->
            entries.forEach { (name, text) ->
                z.putNextEntry(ZipEntry(name))
                z.write(text.encodeToByteArray())
                z.closeEntry()
            }
        }
    }.toByteArray()
}
