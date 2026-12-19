package com.presetcam.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ManifestV2Test {
    private fun entry(id: String, task: String, pad: Int = 16, extra: String = "") = """
        {"id":"$id","task":"$task","name":"$id","version":"1",
         "url":"https://github.com/houssemsalah/PresetCam2/releases/download/models/$id.tflite",
         "sha256":"${"a".repeat(64)}","sizeBytes":1000,"licence":"MIT","source":"https://github.com/x/y",
         "tile":${if (task == "inpaint") 512 else 256},"pad":$pad,"minRamMb":6144$extra}
    """.trimIndent()

    @Test
    fun readsTheEraserAndValueRange() {
        val text = """{"schema":2,"models":[${entry("migan-512", "inpaint", 0, ",\"range\":\"signed\",\"runtime\":\"litert-1.4.0\"")},${entry("nafnet", "denoise")}]}"""
        val check = ModelManifestReader.parse(text)
        assertTrue(check.rejected.toString(), check.rejected.isEmpty())
        val eraser = check.accepted.first { it.spec.task == ModelTask.INPAINT }
        assertEquals(ValueRange.SIGNED, eraser.spec.range)
        assertEquals(1, eraser.scale)
        assertEquals(ValueRange.UNIT, check.accepted.first { it.spec.task == ModelTask.DENOISE }.spec.range)
    }

    @Test
    fun aModelFromTheFutureIsLeftOutAlone() {
        val text = """{"schema":2,"models":[${entry("future", "relight")},${entry("nafnet", "denoise")}]}"""
        val check = ModelManifestReader.parse(text)
        assertEquals(listOf("nafnet"), check.accepted.map { it.spec.id })
        assertEquals("future", check.rejected.single().id)
    }

    @Test
    fun eraserMustUseTheWholeTile() {
        val check = ModelManifestReader.parse("""{"schema":2,"models":[${entry("migan-512", "inpaint", 16)}]}""")
        assertTrue(check.accepted.isEmpty())
    }

    @Test
    fun schemaOneStillReads() {
        val check = ModelManifestReader.parse("""{"schema":1,"models":[${entry("nafnet", "denoise")}]}""")
        assertEquals(1, check.accepted.size)
        assertTrue(ModelManifestReader.parse("""{"schema":3,"models":[]}""").rejected.isNotEmpty())
    }
}
