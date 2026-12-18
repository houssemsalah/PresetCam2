package com.presetcam.domain

import com.presetcam.domain.probe.DeviceProfile
import com.presetcam.domain.probe.FeatureMatrix
import com.presetcam.domain.probe.FeatureRow
import com.presetcam.domain.probe.FeatureStatus
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regression test against the real Camera Lab export from an SM-S938B on Android 17. */
class GalaxyS25UltraProfileTest {

    private val json = Json { ignoreUnknownKeys = true }

    private val profile: DeviceProfile = run {
        val stream = assertNotNullAndGet(javaClass.classLoader?.getResourceAsStream(FIXTURE))
        stream.use { json.decodeFromString(DeviceProfile.serializer(), it.readBytes().decodeToString()) }
    }

    private val rows: List<FeatureRow> = FeatureMatrix.build(profile)

    private fun status(feature: String): FeatureStatus =
        rows.firstOrNull { it.feature == feature }?.status ?: throw AssertionError("no row '$feature'")

    private fun evidence(feature: String): String =
        rows.firstOrNull { it.feature == feature }?.evidence ?: throw AssertionError("no row '$feature'")

    @Test
    fun `fixture decodes with the expected camera layout`() {
        assertEquals("SM-S938B", profile.model)
        assertEquals(listOf("0", "5", "6", "7", "1", "2", "3"), profile.cameras.map { it.id })
        assertEquals(listOf("2", "5", "6", "7"), profile.cameras.first { it.id == "0" }.physicalIds)
        assertTrue(profile.errors.isEmpty())
    }

    @Test
    fun `4K is 30 fps only and 60 fps needs 1080p`() {
        assertEquals(FeatureStatus.SUPPORTED, status("4K 30 fps"))
        assertEquals(FeatureStatus.NOT_EXPOSED, status("4K 60 fps"))
        assertEquals(FeatureStatus.NOT_EXPOSED, status("8K video"))
        assertEquals(FeatureStatus.SUPPORTED, status("1080p 120 fps"))
        assertEquals(FeatureStatus.SUPPORTED, status("Slow motion 240 fps"))
        assertEquals(FeatureStatus.NOT_EXPOSED, status("Super slow-mo 960 fps"))
    }

    @Test
    fun `OIS is partial because only the physical lenses report it`() {
        assertEquals(FeatureStatus.PARTIAL, status("OIS"))
        assertTrue(evidence("OIS").contains("5, 6, 7"))
    }

    @Test
    fun `long exposure needs stacking on this phone`() {
        assertEquals(FeatureStatus.PARTIAL, status("Long exposure ≥ 1 s (tripod night, light trails)"))
        assertTrue(evidence("Long exposure ≥ 1 s (tripod night, light trails)").contains("176 ms"))
    }

    @Test
    fun `max resolution modes are not exposed`() {
        assertEquals(FeatureStatus.NOT_EXPOSED, status("Max-resolution capture (50 / 200 MP)"))
    }

    @Test
    fun `colour paths match the probe`() {
        assertEquals(FeatureStatus.PARTIAL, status("Kelvin + tint white balance"))
        assertEquals(FeatureStatus.SUPPORTED, status("Ultra HDR JPEG (gain map)"))
        assertEquals(FeatureStatus.PARTIAL, status("HEIF"))
        assertEquals(FeatureStatus.SUPPORTED, status("10-bit HLG"))
        assertEquals(FeatureStatus.NOT_EXPOSED, status("10-bit HDR10"))
    }

    @Test
    fun `extensions are night bokeh and retouch only`() {
        assertEquals(FeatureStatus.SUPPORTED, status("CameraX NIGHT extension"))
        assertEquals(FeatureStatus.SUPPORTED, status("CameraX BOKEH extension"))
        assertEquals(FeatureStatus.NOT_EXPOSED, status("CameraX HDR extension"))
        assertEquals(FeatureStatus.NOT_EXPOSED, status("CameraX AUTO extension"))
        assertTrue(evidence("Zoom range").contains("beyond 10x"))
    }

    private fun <T : Any> assertNotNullAndGet(value: T?): T {
        assertNotNull("missing test resource $FIXTURE", value)
        return value ?: throw AssertionError("missing test resource $FIXTURE")
    }

    private companion object {
        const val FIXTURE = "SM-S938B_android17.json"
    }
}
