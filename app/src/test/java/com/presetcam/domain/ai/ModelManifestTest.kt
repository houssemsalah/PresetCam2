package com.presetcam.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelManifestTest {
    private val good = ModelSpec(
        id = "realesrgan-x2-fp16",
        task = ModelTask.SUPER_RESOLUTION_2X,
        name = "Real-ESRGAN x2",
        version = "1",
        url = "https://github.com/houssemsalah/presetcam-models/releases/download/v1/realesrgan-x2-fp16.tflite",
        sha256 = "a".repeat(64),
        sizeBytes = 34_000_000,
        licence = "BSD-3-Clause",
        source = "https://github.com/xinntao/Real-ESRGAN",
        tile = 256,
        pad = 16,
        minRamMb = 8192,
    )

    @Test
    fun aCommerciallyLicensedModelFromGitHubIsAccepted() {
        val check = ModelManifestReader.check(ModelManifest(1, listOf(good)))
        assertEquals(1, check.accepted.size)
        assertEquals(CommercialLicence.BSD_3_CLAUSE, check.accepted.single().licence)
        assertEquals(224, check.accepted.single().core)
    }

    @Test
    fun nonCommercialLicencesAreRefused() {
        listOf("CC-BY-NC-4.0", "S-Lab-1.0", "research-only", "", "GPL-3.0").forEach { licence ->
            val check = ModelManifestReader.check(ModelManifest(1, listOf(good.copy(licence = licence))))
            assertTrue(licence, check.accepted.isEmpty())
            assertTrue(check.rejected.single().reason.contains("commercial"))
        }
    }

    @Test
    fun personalUseLicencesAreOfferedOnlyWhenTurnedOn() {
        val nc = good.copy(licence = "CC-BY-NC-4.0")
        assertTrue(ModelManifestReader.check(ModelManifest(1, listOf(nc))).accepted.isEmpty())
        val on = ModelManifestReader.check(ModelManifest(1, listOf(nc)), allowPersonal = true).accepted.single()
        assertEquals(PersonalLicence.CC_BY_NC_4_0, on.personal)
        assertNull(on.licence)
        assertTrue(on.personalUseOnly)
        assertEquals("CC-BY-NC-4.0", on.licenceSpdx)
        // Research-only and unknown terms stay refused even then.
        listOf("research-only", "", "S-Lab-1.0").forEach { licence ->
            assertTrue(licence, ModelManifestReader.check(ModelManifest(1, listOf(good.copy(licence = licence))), allowPersonal = true).accepted.isEmpty())
        }
        // A commercial licence is never marked personal.
        val mit = ModelManifestReader.check(ModelManifest(1, listOf(good)), allowPersonal = true).accepted.single()
        assertTrue(!mit.personalUseOnly)
    }

    @Test
    fun downloadsOnlyComeFromGitHubOverHttps() {
        listOf(
            "http://github.com/x/y.tflite",
            "https://evil.example/github.com/y.tflite",
            "https://github.com@evil.example/y.tflite",
            "https://github.com:8443/y.tflite",
            "https://github.com.evil.example/y.tflite",
        ).forEach { url ->
            val check = ModelManifestReader.check(ModelManifest(1, listOf(good.copy(url = url))))
            assertTrue(url, check.accepted.isEmpty())
        }
    }

    @Test
    fun badChecksumsSizesTilesAndDuplicatesAreRefused() {
        val bad = listOf(
            good.copy(id = "a1x", sha256 = "A".repeat(64)),
            good.copy(id = "a2x", sha256 = "a".repeat(63)),
            good.copy(id = "a3x", sizeBytes = 0),
            good.copy(id = "a4x", sizeBytes = ModelManifestReader.MAX_MODEL_BYTES + 1),
            good.copy(id = "a5x", tile = 32),
            good.copy(id = "a6x", pad = 120),
            good.copy(id = "../x"),
        )
        val check = ModelManifestReader.check(ModelManifest(1, bad + good + good))
        assertEquals(1, check.accepted.size)
        assertEquals(bad.size + 1, check.rejected.size)
    }

    @Test
    fun aNewerSchemaOrBrokenJsonIsRefusedWhole() {
        assertTrue(ModelManifestReader.check(ModelManifest(ModelManifestReader.SCHEMA + 1, listOf(good))).accepted.isEmpty())
        assertTrue(ModelManifestReader.parse("{not json").accepted.isEmpty())
        val parsed = ModelManifestReader.parse(
            """{"schema":1,"models":[{"id":"nafnet-sidd","task":"denoise","name":"NAFNet","version":"1",
               "url":"https://github.com/o/r/releases/download/v1/n.tflite","sha256":"${"b".repeat(64)}",
               "sizeBytes":1000,"licence":"MIT","source":"https://github.com/megvii-research/NAFNet",
               "tile":256,"pad":32,"minRamMb":6144,"future":"ignored"}]}""",
        )
        assertEquals(ModelTask.DENOISE, parsed.accepted.single().spec.task)
        assertNull(ModelManifestReader.problem(parsed.accepted.single().spec))
    }
}
